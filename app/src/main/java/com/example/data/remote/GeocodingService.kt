package com.example.data.remote

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.example.data.model.PlaceLocation
import com.example.util.LocationHelper
import com.example.util.SafeUriHelper
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

interface GeocodingGateway {
  suspend fun searchIndiaPlaces(
    query: String,
    biasLat: Double,
    biasLon: Double,
  ): List<PlaceLocation>

  suspend fun reverseGeocode(
    latitude: Double,
    longitude: Double,
  ): PlaceLocation
}

object GeocodingService : GeocodingGateway {
  private const val PHOTON_API_URL = "https://photon.komoot.io/api/"
  private const val PHOTON_REVERSE_URL = "https://photon.komoot.io/reverse"
  private const val NOMINATIM_REVERSE_URL = "https://nominatim.openstreetmap.org/reverse"
  private const val MAX_REVERSE_GEOCODE_DISTANCE_KM = 15.0
  private const val MAX_PHOTON_REVERSE_DISTANCE_KM = 2.5
  private const val MAX_ANDROID_GEOCODER_DISTANCE_KM = 2.5
  private const val REVERSE_CACHE_GRID_DEG = 0.0002 // ~22m spatial bucket
  private const val REVERSE_CACHE_MAX_SIZE = 96

  @Volatile
  private var appContext: Context? = null

  fun setApplicationContext(context: Context) {
    appContext = context.applicationContext
  }

  private val reverseCache =
    object : LinkedHashMap<String, PlaceLocation>(REVERSE_CACHE_MAX_SIZE, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PlaceLocation>?): Boolean =
        size > REVERSE_CACHE_MAX_SIZE
    }

  private fun cacheKeyFor(latitude: Double, longitude: Double): String {
    val latBucket = (latitude / REVERSE_CACHE_GRID_DEG).roundToInt()
    val lonBucket = (longitude / REVERSE_CACHE_GRID_DEG).roundToInt()
    return "$latBucket,$lonBucket"
  }

  internal fun clearReverseCacheForTesting() {
    synchronized(reverseCache) { reverseCache.clear() }
  }

  private val client: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(5, TimeUnit.SECONDS)
      .readTimeout(7, TimeUnit.SECONDS)
      .build()
  }

  override suspend fun searchIndiaPlaces(
    query: String,
    biasLat: Double,
    biasLon: Double,
  ): List<PlaceLocation> =
    withContext(Dispatchers.IO) {
      val cleanQuery = query.trim()
      val safeLat =
        if (LocationHelper.isValidCoordinate(biasLat, biasLon)) biasLat
        else LocationHelper.DEFAULT_MADHUBANI_CENTER.latitude
      val safeLon =
        if (LocationHelper.isValidCoordinate(biasLat, biasLon)) biasLon
        else LocationHelper.DEFAULT_MADHUBANI_CENTER.longitude

      if (cleanQuery.length < 2) {
        return@withContext localPopularHubsNear(safeLat, safeLon).take(8)
      }

      val localMatches = matchCuratedIndiaHubs(cleanQuery, safeLat, safeLon)

      val remoteMatches =
        try {
          val url =
            PHOTON_API_URL.toHttpUrl()
              .newBuilder()
              .addQueryParameter("q", cleanQuery)
              .addQueryParameter("lat", safeLat.toString())
              .addQueryParameter("lon", safeLon.toString())
              .addQueryParameter("limit", "15")
              .addQueryParameter("lang", "en")
              .build()

          val request =
            Request.Builder()
              .url(url)
              .header("User-Agent", "DesiRideIndia/1.0 (Rural Shared Mobility)")
              .build()

          client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
              emptyList()
            } else {
              val body = SafeUriHelper.readBoundedString(response.body)
              parsePhotonFeatureCollection(body)
            }
          }
        } catch (_: Exception) {
          emptyList()
        }

      mergeDeduplicatedPlaces(localMatches + remoteMatches).take(10)
    }

  override suspend fun reverseGeocode(
    latitude: Double,
    longitude: Double,
  ): PlaceLocation =
    withContext(Dispatchers.IO) {
      if (!LocationHelper.isValidCoordinate(latitude, longitude)) {
        return@withContext PlaceLocation(
          id = "pin_invalid",
          name = "Pinned Location",
          nameHindi = "पिन लोकेशन",
          locality = "India",
          latitude = LocationHelper.DEFAULT_MADHUBANI_CENTER.latitude,
          longitude = LocationHelper.DEFAULT_MADHUBANI_CENTER.longitude,
        )
      }

      val key = cacheKeyFor(latitude, longitude)
      synchronized(reverseCache) {
        reverseCache[key]
      }?.let { cached ->
        return@withContext cached.copy(latitude = latitude, longitude = longitude)
      }

      // 1. Primary (FREE, zero API key): Android built-in Geocoder backed by Google Play Services
      val androidResult =
        appContext?.let { ctx ->
          androidGeocoderLookup(ctx, latitude, longitude)
        }
      if (androidResult != null &&
        androidResult.name.isNotBlank() &&
        androidResult.district.isNotBlank() &&
        androidResult.state.isNotBlank()
      ) {
        synchronized(reverseCache) { reverseCache[key] = androidResult }
        return@withContext androidResult
      }

      // 2. OpenStreetMap Nominatim (stronger village/road/district hierarchy across rural India)
      val nominatimResult =
        try {
          val url =
            NOMINATIM_REVERSE_URL.toHttpUrl()
              .newBuilder()
              .addQueryParameter("format", "jsonv2")
              .addQueryParameter("lat", latitude.toString())
              .addQueryParameter("lon", longitude.toString())
              .addQueryParameter("zoom", "18")
              .addQueryParameter("addressdetails", "1")
              .addQueryParameter("accept-language", "en")
              .build()

          val request =
            Request.Builder()
              .url(url)
              .header("User-Agent", "DesiRideIndia/1.0 (Rural Shared Mobility)")
              .build()

          client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
              null
            } else {
              val body = SafeUriHelper.readBoundedString(response.body)
              parseNominatimReverseJson(body, latitude, longitude)
            }
          }
        } catch (_: Exception) {
          null
        }

      // 3. Photon reverse geocoding (strict 2.5 km radius to avoid snapping to distant towns)
      val photonResult =
        if (androidResult == null &&
          (nominatimResult == null ||
            nominatimResult.name.isBlank() ||
            nominatimResult.district.isBlank() ||
            nominatimResult.state.isBlank())
        ) {
          try {
            val url =
              PHOTON_REVERSE_URL.toHttpUrl()
                .newBuilder()
                .addQueryParameter("lat", latitude.toString())
                .addQueryParameter("lon", longitude.toString())
                .addQueryParameter("limit", "5")
                .addQueryParameter("lang", "en")
                .addQueryParameter("distance_sort", "true")
                .build()

            val request =
              Request.Builder()
                .url(url)
                .header("User-Agent", "DesiRideIndia/1.0 (Rural Shared Mobility)")
                .build()

            client.newCall(request).execute().use { response ->
              if (!response.isSuccessful) {
                null
              } else {
                val body = SafeUriHelper.readBoundedString(response.body)
                selectClosestPhotonMatch(
                  places = parsePhotonFeatureCollection(body),
                  requestLat = latitude,
                  requestLon = longitude,
                  maxDistanceKm = MAX_PHOTON_REVERSE_DISTANCE_KM,
                )
              }
            }
          } catch (_: Exception) {
            null
          }
        } else {
          null
        }

      val osmMerged = mergeReverseMatches(photonResult, nominatimResult)
      val resolvedOnline = mergeAndroidWithOsm(androidResult, osmMerged)

      if (resolvedOnline != null) {
        synchronized(reverseCache) { reverseCache[key] = resolvedOnline }
        return@withContext resolvedOnline
      }

      // 4. Offline / fallback: match nearest hub only if within 3.5 km, else formatted coordinates
      val nearestHub =
        PanIndiaPlacesDirectory.allHubs.minByOrNull {
          haversineKm(latitude, longitude, it.latitude, it.longitude)
        }
      if (nearestHub != null &&
        haversineKm(latitude, longitude, nearestHub.latitude, nearestHub.longitude) <= 3.5
      ) {
        val hubResolved = nearestHub.copy(latitude = latitude, longitude = longitude)
        synchronized(reverseCache) { reverseCache[key] = hubResolved }
        return@withContext hubResolved
      }

      val coordText = String.format(Locale.US, "%.4f, %.4f", latitude, longitude)
      PlaceLocation(
        id = "pin_${latitude}_${longitude}",
        name = "Pinned Location ($coordText)",
        nameHindi = "पिन लोकेशन ($coordText)",
        locality = "Map Pin",
        district = if (nearestHub != null &&
          haversineKm(latitude, longitude, nearestHub.latitude, nearestHub.longitude) <= 40.0
        ) nearestHub.district else "",
        state = if (nearestHub != null &&
          haversineKm(latitude, longitude, nearestHub.latitude, nearestHub.longitude) <= 40.0
        ) nearestHub.state else "",
        latitude = latitude,
        longitude = longitude,
      )
    }

  private val plusCodeRegex = Regex("^[A-Z0-9]{2,8}\\+[A-Z0-9]{2,4}$", RegexOption.IGNORE_CASE)
  private val bareNumberRegex = Regex("^[0-9\\-/\\sA-Za-z]{1,6}$")

  internal fun extractPlaceFromAddressFields(
    featureName: String?,
    thoroughfare: String?,
    subLocality: String?,
    locality: String?,
    subAdminArea: String?,
    adminArea: String?,
    countryCode: String?,
    requestLat: Double,
    requestLon: Double,
    addressId: String,
  ): PlaceLocation? {
    val cc = countryCode?.trim().orEmpty()
    if (cc.isNotBlank() && !cc.equals("IN", ignoreCase = true)) return null

    fun clean(raw: String?): String = raw?.trim().orEmpty()
    fun isMeaningfulFeature(raw: String): Boolean {
      if (raw.length < 3) return false
      if (plusCodeRegex.matches(raw.substringBefore(' '))) return false
      if (raw.all { it.isDigit() || it == '-' || it == '/' || it == ' ' }) return false
      if (bareNumberRegex.matches(raw) && raw.any { it.isDigit() }) return false
      return true
    }

    val feat = clean(featureName).takeIf { isMeaningfulFeature(it) }.orEmpty()
    val road = clean(thoroughfare).takeIf { isMeaningfulFeature(it) }.orEmpty()
    val subLoc = clean(subLocality).takeIf { isMeaningfulFeature(it) }.orEmpty()
    val city = clean(locality)
    val district = clean(subAdminArea).ifBlank { city }
    val state = clean(adminArea)

    val primaryName =
      feat
        .ifBlank { road }
        .ifBlank { subLoc }
        .ifBlank { city }
        .ifBlank { district }
    if (primaryName.isBlank()) return null

    val resolvedLocality =
      subLoc
        .ifBlank { road }
        .ifBlank { city }

    return PlaceLocation(
      id = addressId,
      name = primaryName,
      nameHindi = primaryName,
      locality = resolvedLocality,
      district = district,
      state = state,
      latitude = requestLat,
      longitude = requestLon,
    )
  }

  private suspend fun androidGeocoderLookup(
    context: Context,
    latitude: Double,
    longitude: Double,
  ): PlaceLocation? {
    if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return null
    val present =
      try {
        Geocoder.isPresent()
      } catch (_: Exception) {
        false
      }
    if (!present) return null

    val geocoder =
      try {
        Geocoder(context, Locale("en", "IN"))
      } catch (_: Exception) {
        return null
      }

    val addresses: List<Address> =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        withTimeoutOrNull(4_000L) {
          suspendCancellableCoroutine { continuation ->
            try {
              geocoder.getFromLocation(
                latitude,
                longitude,
                3,
                object : Geocoder.GeocodeListener {
                  override fun onGeocode(results: MutableList<Address>) {
                    if (continuation.isActive) continuation.resume(results)
                  }

                  override fun onError(errorMessage: String?) {
                    if (continuation.isActive) continuation.resume(emptyList())
                  }
                },
              )
            } catch (_: Exception) {
              if (continuation.isActive) continuation.resume(emptyList())
            }
          }
        }.orEmpty()
      } else {
        try {
          @Suppress("DEPRECATION")
          geocoder.getFromLocation(latitude, longitude, 3).orEmpty()
        } catch (_: Exception) {
          emptyList()
        }
      }

    val closest =
      addresses
        .filter { addr ->
          if (!addr.hasLatitude() || !addr.hasLongitude()) true
          else haversineKm(latitude, longitude, addr.latitude, addr.longitude) <= MAX_ANDROID_GEOCODER_DISTANCE_KM
        }
        .minByOrNull { addr ->
          if (!addr.hasLatitude() || !addr.hasLongitude()) 0.5
          else haversineKm(latitude, longitude, addr.latitude, addr.longitude)
        } ?: return null

    return extractPlaceFromAddressFields(
      featureName = closest.featureName,
      thoroughfare = closest.thoroughfare,
      subLocality = closest.subLocality,
      locality = closest.locality,
      subAdminArea = closest.subAdminArea,
      adminArea = closest.adminArea,
      countryCode = closest.countryCode,
      requestLat = latitude,
      requestLon = longitude,
      addressId = "ggeo_${latitude}_${longitude}",
    )
  }

  fun mergeAndroidWithOsm(
    androidPlace: PlaceLocation?,
    osmPlace: PlaceLocation?,
  ): PlaceLocation? {
    if (androidPlace == null) return osmPlace
    if (osmPlace == null) return androidPlace
    return androidPlace.copy(
      name = androidPlace.name.ifBlank { osmPlace.name },
      nameHindi = androidPlace.nameHindi.ifBlank { osmPlace.nameHindi },
      locality = androidPlace.locality.ifBlank { osmPlace.locality },
      district = androidPlace.district.ifBlank { osmPlace.district },
      state = androidPlace.state.ifBlank { osmPlace.state },
    )
  }

  fun mergeReverseMatches(
    photon: PlaceLocation?,
    nominatim: PlaceLocation?,
  ): PlaceLocation? {
    if (photon == null) return nominatim
    if (nominatim == null) return photon
    val preferredName =
      if (photon.name.isNotBlank() && photon.name.length >= 3) photon.name else nominatim.name
    val preferredNameHindi =
      if (photon.nameHindi.isNotBlank() && photon.nameHindi != photon.name) photon.nameHindi
      else preferredName
    return photon.copy(
      name = preferredName,
      nameHindi = preferredNameHindi,
      locality = photon.locality.ifBlank { nominatim.locality },
      district = photon.district.ifBlank { nominatim.district },
      state = photon.state.ifBlank { nominatim.state },
    )
  }

  fun selectClosestPhotonMatch(
    places: List<PlaceLocation>,
    requestLat: Double,
    requestLon: Double,
    maxDistanceKm: Double = MAX_REVERSE_GEOCODE_DISTANCE_KM,
  ): PlaceLocation? {
    val closest =
      places.minByOrNull { haversineKm(requestLat, requestLon, it.latitude, it.longitude) }
        ?: return null
    val distanceKm = haversineKm(requestLat, requestLon, closest.latitude, closest.longitude)
    if (distanceKm > maxDistanceKm) return null
    return closest.copy(latitude = requestLat, longitude = requestLon)
  }

  fun parseNominatimReverseJson(
    jsonString: String,
    requestLat: Double,
    requestLon: Double,
  ): PlaceLocation? {
    if (jsonString.isBlank()) return null
    return try {
      val root = JSONObject(jsonString)
      val address = root.optJSONObject("address") ?: return null
      val countryCode = address.optString("country_code", "").trim()
      if (countryCode.isNotBlank() && !countryCode.equals("in", ignoreCase = true)) {
        return null
      }

      val resultLat = root.optString("lat", "").toDoubleOrNull() ?: requestLat
      val resultLon = root.optString("lon", "").toDoubleOrNull() ?: requestLon
      if (haversineKm(requestLat, requestLon, resultLat, resultLon) > MAX_REVERSE_GEOCODE_DISTANCE_KM) {
        return null
      }

      val name =
        root.optString("name", "").trim()
          .ifBlank { address.optString("road", "").trim() }
          .ifBlank { address.optString("neighbourhood", "").trim() }
          .ifBlank { address.optString("suburb", "").trim() }
          .ifBlank { address.optString("village", "").trim() }
          .ifBlank { address.optString("town", "").trim() }
          .ifBlank { address.optString("city", "").trim() }
          .ifBlank { address.optString("county", "").trim() }
      if (name.isBlank()) return null

      val locality =
        address.optString("village", "").trim()
          .ifBlank { address.optString("neighbourhood", "").trim() }
          .ifBlank { address.optString("suburb", "").trim() }
          .ifBlank { address.optString("town", "").trim() }
          .ifBlank { address.optString("road", "").trim() }
      val district =
        address.optString("state_district", "").trim()
          .ifBlank { address.optString("county", "").trim() }
          .ifBlank { address.optString("city", "").trim() }
      val state = address.optString("state", "").trim()
      val osmId = root.optLong("osm_id", 0L)

      PlaceLocation(
        id = if (osmId > 0L) "osm_$osmId" else "osm_${requestLat}_${requestLon}",
        name = name,
        nameHindi = name,
        locality = locality,
        district = district,
        state = state,
        latitude = requestLat,
        longitude = requestLon,
      )
    } catch (_: Exception) {
      null
    }
  }

  fun parsePhotonFeatureCollection(jsonString: String): List<PlaceLocation> {
    if (jsonString.isBlank()) return emptyList()
    return try {
      val root = JSONObject(jsonString)
      val features = root.optJSONArray("features") ?: return emptyList()
      val parsed = mutableListOf<PlaceLocation>()

      for (i in 0 until features.length()) {
        val feature = features.optJSONObject(i) ?: continue
        val geometry = feature.optJSONObject("geometry") ?: continue
        val coords = geometry.optJSONArray("coordinates") ?: continue
        if (coords.length() < 2) continue

        val lon = coords.optDouble(0, Double.NaN)
        val lat = coords.optDouble(1, Double.NaN)
        if (lat.isNaN() || lon.isNaN()) continue

        val props = feature.optJSONObject("properties") ?: continue
        val countryCode = props.optString("countrycode", "").trim()
        val country = props.optString("country", "").trim()
        val isIndia =
          when {
            countryCode.isNotBlank() -> countryCode.equals("IN", ignoreCase = true)
            country.isNotBlank() -> country.equals("India", ignoreCase = true)
            else -> isInsideIndiaBounds(lat, lon)
          }
        if (!isIndia) continue

        val street = props.optString("street", "").trim()
        val name =
          props.optString("name", "").trim()
            .ifBlank { street }
            .ifBlank { props.optString("locality", "").trim() }
            .ifBlank { props.optString("city", "").trim() }
            .ifBlank { props.optString("county", "").trim() }
        if (name.isBlank()) continue

        val locality =
          props.optString("locality", "").trim()
            .ifBlank { props.optString("district", "").trim() }
            .ifBlank { street }
        val district =
          props.optString("county", "").trim()
            .ifBlank { props.optString("city", "").trim() }
            .ifBlank { props.optString("state_district", "").trim() }
        val state = props.optString("state", "").trim()
        val osmId = props.optLong("osm_id", i.toLong())

        parsed.add(
          PlaceLocation(
            id = "photon_$osmId",
            name = name,
            nameHindi = name,
            locality = locality,
            district = district,
            state = state,
            latitude = lat,
            longitude = lon,
          )
        )
      }
      parsed
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun isInsideIndiaBounds(lat: Double, lon: Double): Boolean =
    lat in 6.5..37.6 && lon in 68.0..97.5

  private fun matchCuratedIndiaHubs(
    query: String,
    biasLat: Double,
    biasLon: Double,
  ): List<PlaceLocation> {
    val q = query.lowercase()
    return PanIndiaPlacesDirectory.allHubs
      .filter { place ->
        place.name.lowercase().contains(q) ||
          place.nameHindi.lowercase().contains(q) ||
          place.locality.lowercase().contains(q) ||
          place.district.lowercase().contains(q) ||
          place.state.lowercase().contains(q)
      }
      .sortedBy { haversineKm(biasLat, biasLon, it.latitude, it.longitude) }
  }

  fun localPopularHubsNear(biasLat: Double, biasLon: Double): List<PlaceLocation> =
    PanIndiaPlacesDirectory.allHubs.sortedBy {
      haversineKm(biasLat, biasLon, it.latitude, it.longitude)
    }

  private fun mergeDeduplicatedPlaces(places: List<PlaceLocation>): List<PlaceLocation> {
    val result = mutableListOf<PlaceLocation>()
    for (candidate in places) {
      val duplicate =
        result.any { existing ->
          existing.name.equals(candidate.name, ignoreCase = true) &&
            haversineKm(
              existing.latitude,
              existing.longitude,
              candidate.latitude,
              candidate.longitude,
            ) < 0.8
        }
      if (!duplicate) {
        result.add(candidate)
      }
    }
    return result
  }

  private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a =
      sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * r * atan2(sqrt(a), sqrt(1 - a))
  }
}

object PanIndiaPlacesDirectory {
  val madhubaniRailwayStation =
    PlaceLocation(
      id = "in_mdbn_station",
      name = "Madhubani Railway Station",
      nameHindi = "मधुबनी रेलवे स्टेशन",
      locality = "Station Road",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.3537,
      longitude = 86.0717,
    )
  val townHallChowk =
    PlaceLocation(
      id = "in_mdbn_town_hall",
      name = "Town Hall Chowk",
      nameHindi = "टाउन हॉल चौक",
      locality = "Madhubani Bazaar",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.3489,
      longitude = 86.0751,
    )
  val rahika =
    PlaceLocation(
      id = "in_mdbn_rahika",
      name = "Rahika Chowk",
      nameHindi = "रहिका चौक",
      locality = "Rahika",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.3792,
      longitude = 86.0124,
    )
  val benipatti =
    PlaceLocation(
      id = "in_mdbn_benipatti",
      name = "Benipatti Bus Stand",
      nameHindi = "बेनीपट्टी बस स्टैंड",
      locality = "Benipatti",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.4472,
      longitude = 85.9102,
    )
  val pandaul =
    PlaceLocation(
      id = "in_mdbn_pandaul",
      name = "Pandaul Chowk",
      nameHindi = "पंडौल चौक",
      locality = "Pandaul",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.2712,
      longitude = 86.0914,
    )
  val sakri =
    PlaceLocation(
      id = "in_mdbn_sakri",
      name = "Sakri Junction",
      nameHindi = "सकरी जंक्शन",
      locality = "Sakri",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.2169,
      longitude = 86.0853,
    )
  val jhanjharpur =
    PlaceLocation(
      id = "in_mdbn_jhanjharpur",
      name = "Jhanjharpur Market",
      nameHindi = "झंझारपुर बाजार",
      locality = "Jhanjharpur",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.2651,
      longitude = 86.2804,
    )
  val rajnagar =
    PlaceLocation(
      id = "in_mdbn_rajnagar",
      name = "Rajnagar Palace Gate",
      nameHindi = "राजनगर राजमहल गेट",
      locality = "Rajnagar",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.3945,
      longitude = 86.1614,
    )
  val jainagar =
    PlaceLocation(
      id = "in_mdbn_jainagar",
      name = "Jainagar Station",
      nameHindi = "जयनगर स्टेशन",
      locality = "Jainagar",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.5889,
      longitude = 86.1404,
    )
  val darbhangaTower =
    PlaceLocation(
      id = "in_dbg_tower",
      name = "Darbhanga Tower Chowk",
      nameHindi = "दरभंगा टावर चौक",
      locality = "Lalbagh",
      district = "Darbhanga",
      state = "Bihar",
      latitude = 26.1542,
      longitude = 85.8918,
    )
  val patnaJunction =
    PlaceLocation(
      id = "in_pat_junction",
      name = "Patna Junction",
      nameHindi = "पटना जंक्शन",
      locality = "Fraser Road",
      district = "Patna",
      state = "Bihar",
      latitude = 25.6031,
      longitude = 85.1376,
    )
  val boringRoadPatna =
    PlaceLocation(
      id = "in_pat_boring",
      name = "Boring Road Crossing",
      nameHindi = "बोरिंग रोड चौराहा",
      locality = "Sri Krishnapuri",
      district = "Patna",
      state = "Bihar",
      latitude = 25.6152,
      longitude = 85.1149,
    )
  val danapurPatna =
    PlaceLocation(
      id = "in_pat_danapur",
      name = "Danapur Station",
      nameHindi = "दानापुर स्टेशन",
      locality = "Saguna More",
      district = "Patna",
      state = "Bihar",
      latitude = 25.6224,
      longitude = 85.0439,
    )
  val connaughtPlaceDelhi =
    PlaceLocation(
      id = "in_del_cp",
      name = "Connaught Place",
      nameHindi = "कनॉट प्लेस",
      locality = "Rajiv Chowk",
      district = "New Delhi",
      state = "Delhi",
      latitude = 28.6315,
      longitude = 77.2167,
    )
  val anandViharDelhi =
    PlaceLocation(
      id = "in_del_anand_vihar",
      name = "Anand Vihar ISBT",
      nameHindi = "आनंद विहार बस अड्डा",
      locality = "East Delhi",
      district = "Delhi",
      state = "Delhi",
      latitude = 28.6469,
      longitude = 77.3160,
    )
  val noidaSector62 =
    PlaceLocation(
      id = "in_ncr_noida62",
      name = "Noida Sector 62 Metro",
      nameHindi = "नोएडा सेक्टर 62 मेट्रो",
      locality = "Sector 62",
      district = "Gautam Buddha Nagar",
      state = "Uttar Pradesh",
      latitude = 28.6279,
      longitude = 77.3649,
    )
  val charbaghLucknow =
    PlaceLocation(
      id = "in_lko_charbagh",
      name = "Charbagh Railway Station",
      nameHindi = "चारबाग रेलवे स्टेशन",
      locality = "Charbagh",
      district = "Lucknow",
      state = "Uttar Pradesh",
      latitude = 26.8318,
      longitude = 80.9206,
    )
  val gomtiNagarLucknow =
    PlaceLocation(
      id = "in_lko_gomtinagar",
      name = "Gomti Nagar Patrakarpuram",
      nameHindi = "गोमती नगर पत्रकारपुरम",
      locality = "Gomti Nagar",
      district = "Lucknow",
      state = "Uttar Pradesh",
      latitude = 26.8542,
      longitude = 80.9964,
    )
  val sindhiCampJaipur =
    PlaceLocation(
      id = "in_jpr_sindhicamp",
      name = "Sindhi Camp Bus Stand",
      nameHindi = "सिंधी कैंप बस स्टैंड",
      locality = "Station Road",
      district = "Jaipur",
      state = "Rajasthan",
      latitude = 26.9225,
      longitude = 75.7998,
    )
  val hawaMahalJaipur =
    PlaceLocation(
      id = "in_jpr_hawamahal",
      name = "Badi Chaupar / Hawa Mahal",
      nameHindi = "बड़ी चौपड़ / हवा महल",
      locality = "Pink City",
      district = "Jaipur",
      state = "Rajasthan",
      latitude = 26.9239,
      longitude = 75.8267,
    )

  val allHubs: List<PlaceLocation> =
    listOf(
      madhubaniRailwayStation,
      townHallChowk,
      rahika,
      benipatti,
      pandaul,
      sakri,
      jhanjharpur,
      rajnagar,
      jainagar,
      darbhangaTower,
      patnaJunction,
      boringRoadPatna,
      danapurPatna,
      connaughtPlaceDelhi,
      anandViharDelhi,
      noidaSector62,
      charbaghLucknow,
      gomtiNagarLucknow,
      sindhiCampJaipur,
      hawaMahalJaipur,
    )
}
