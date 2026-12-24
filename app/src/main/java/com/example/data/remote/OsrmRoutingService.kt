package com.example.data.remote

import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RouteEstimate
import com.example.domain.RideMatcherAlgorithm
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

interface RoutingGateway {
  suspend fun fetchDrivingRoute(
    pickup: PlaceLocation,
    drop: PlaceLocation,
  ): RouteEstimate
}

object OsrmRoutingService : RoutingGateway {
  private val client: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .build()
  }

  override suspend fun fetchDrivingRoute(
    pickup: PlaceLocation,
    drop: PlaceLocation,
  ): RouteEstimate =
    withContext(Dispatchers.IO) {
      val url =
        "https://router.project-osrm.org/route/v1/driving/" +
          "${pickup.longitude},${pickup.latitude};${drop.longitude},${drop.latitude}" +
          "?overview=full&geometries=geojson"

      val parsed =
        try {
          val request =
            Request.Builder()
              .url(url)
              .header("User-Agent", "DesiRideIndia/1.0")
              .build()
          client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
              null
            } else {
              parseOsrmRouteJson(com.example.util.SafeUriHelper.readBoundedString(response.body))
            }
          }
        } catch (_: Exception) {
          null
        }

      parsed ?: buildOfflineFallbackEstimate(pickup, drop)
    }

  fun parseOsrmRouteJson(jsonString: String): RouteEstimate? {
    if (jsonString.isBlank()) return null
    return try {
      val root = JSONObject(jsonString)
      if (root.optString("code") != "Ok") return null
      val routes = root.optJSONArray("routes") ?: return null
      if (routes.length() == 0) return null

      val route = routes.getJSONObject(0)
      val distanceMeters = route.optDouble("distance", -1.0)
      val durationSeconds = route.optDouble("duration", -1.0)
      val geometry = route.optJSONObject("geometry") ?: return null
      val coordinates = geometry.optJSONArray("coordinates") ?: return null

      val points = mutableListOf<GeoPointData>()
      for (i in 0 until coordinates.length()) {
        val pair = coordinates.optJSONArray(i) ?: continue
        if (pair.length() < 2) continue
        val lon = pair.optDouble(0, Double.NaN)
        val lat = pair.optDouble(1, Double.NaN)
        if (!lat.isNaN() && !lon.isNaN()) {
          points.add(GeoPointData(latitude = lat, longitude = lon))
        }
      }

      if (points.size < 2 || distanceMeters < 0.0) return null

      val km = (distanceMeters / 1000.0).coerceAtLeast(0.2)
      val mins = (durationSeconds / 60.0).roundToInt().coerceAtLeast(2)
      RouteEstimate(
        polylinePoints = points,
        distanceKm = km,
        durationMinutes = mins,
        isOfflineFallback = false,
      )
    } catch (_: Exception) {
      null
    }
  }

  fun buildOfflineFallbackEstimate(
    pickup: PlaceLocation,
    drop: PlaceLocation,
  ): RouteEstimate {
    val straightKm =
      RideMatcherAlgorithm.haversineKm(
        pickup.latitude,
        pickup.longitude,
        drop.latitude,
        drop.longitude,
      )
    // Typical Indian road detour factor ~1.22x over Haversine line
    val estimatedRoadKm = (straightKm * 1.22).coerceAtLeast(0.5)
    val estimatedMins = ((estimatedRoadKm / 26.0) * 60.0).roundToInt().coerceAtLeast(3)
    return RouteEstimate(
      polylinePoints =
        listOf(
          GeoPointData(pickup.latitude, pickup.longitude),
          GeoPointData(drop.latitude, drop.longitude),
        ),
      distanceKm = estimatedRoadKm,
      durationMinutes = estimatedMins,
      isOfflineFallback = true,
    )
  }
}
