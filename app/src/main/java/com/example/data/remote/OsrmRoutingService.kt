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

  suspend fun fetchDrivingRoute(
    pickup: PlaceLocation,
    drop: PlaceLocation,
    intermediateStops: List<PlaceLocation>,
  ): RouteEstimate = fetchDrivingRoute(pickup, drop)
}

object OsrmRoutingService : RoutingGateway {
  private const val MAX_WAYPOINTS_PER_REQUEST = 25

  private val client: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .build()
  }

  override suspend fun fetchDrivingRoute(
    pickup: PlaceLocation,
    drop: PlaceLocation,
  ): RouteEstimate = fetchDrivingRoute(pickup, drop, emptyList())

  override suspend fun fetchDrivingRoute(
    pickup: PlaceLocation,
    drop: PlaceLocation,
    intermediateStops: List<PlaceLocation>,
  ): RouteEstimate =
    withContext(Dispatchers.IO) {
      val waypoints = listOf(pickup) + intermediateStops + listOf(drop)
      val stopCount = intermediateStops.size

      val stitched = fetchChunkedOsrmRoute(waypoints, stopCount)
      stitched ?: buildOfflineFallbackEstimate(pickup, drop, intermediateStops)
    }

  private fun fetchChunkedOsrmRoute(
    waypoints: List<PlaceLocation>,
    stopCount: Int,
  ): RouteEstimate? {
    if (waypoints.size < 2) return null

    // Overlap adjacent chunks by 1 waypoint so every road leg is continuous
    val chunkStep = MAX_WAYPOINTS_PER_REQUEST - 1
    val allPoints = mutableListOf<GeoPointData>()
    var totalDistanceKm = 0.0
    var totalDurationMinutes = 0
    var anyOffline = false

    var startIndex = 0
    while (startIndex < waypoints.lastIndex) {
      val endIndex = (startIndex + chunkStep).coerceAtMost(waypoints.lastIndex)
      val chunk = waypoints.subList(startIndex, endIndex + 1)
      val legResult = fetchSingleOsrmRequest(chunk)
      if (legResult == null) {
        if (waypoints.size <= MAX_WAYPOINTS_PER_REQUEST) {
          return null
        }
        val fallbackLeg =
          buildOfflineFallbackEstimate(
            pickup = chunk.first(),
            drop = chunk.last(),
            intermediateStops = if (chunk.size > 2) chunk.subList(1, chunk.lastIndex) else emptyList(),
          )
        anyOffline = true
        totalDistanceKm += fallbackLeg.distanceKm
        totalDurationMinutes += fallbackLeg.durationMinutes
        val pts = if (allPoints.isEmpty()) fallbackLeg.polylinePoints else fallbackLeg.polylinePoints.drop(1)
        allPoints.addAll(pts)
      } else {
        totalDistanceKm += legResult.distanceKm
        totalDurationMinutes += legResult.durationMinutes
        val pts = if (allPoints.isEmpty()) legResult.polylinePoints else legResult.polylinePoints.drop(1)
        allPoints.addAll(pts)
      }
      startIndex = endIndex
    }

    if (allPoints.size < 2) return null
    return RouteEstimate(
      polylinePoints = allPoints,
      distanceKm = totalDistanceKm.coerceAtLeast(0.2),
      durationMinutes = totalDurationMinutes.coerceAtLeast(2),
      isOfflineFallback = anyOffline,
      stopCount = stopCount,
    )
  }

  private fun fetchSingleOsrmRequest(waypoints: List<PlaceLocation>): RouteEstimate? {
    val coordsParam = waypoints.joinToString(separator = ";") { "${it.longitude},${it.latitude}" }
    val url =
      "https://router.project-osrm.org/route/v1/driving/$coordsParam?overview=full&geometries=geojson"

    return try {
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
  }

  fun parseOsrmRouteJson(jsonString: String, stopCount: Int = 0): RouteEstimate? {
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
        stopCount = stopCount,
      )
    } catch (_: Exception) {
      null
    }
  }

  fun buildOfflineFallbackEstimate(
    pickup: PlaceLocation,
    drop: PlaceLocation,
  ): RouteEstimate = buildOfflineFallbackEstimate(pickup, drop, emptyList())

  fun buildOfflineFallbackEstimate(
    pickup: PlaceLocation,
    drop: PlaceLocation,
    intermediateStops: List<PlaceLocation>,
  ): RouteEstimate {
    val waypoints = listOf(pickup) + intermediateStops + listOf(drop)
    var totalStraightKm = 0.0
    for (i in 0 until waypoints.lastIndex) {
      val a = waypoints[i]
      val b = waypoints[i + 1]
      totalStraightKm +=
        RideMatcherAlgorithm.haversineKm(a.latitude, a.longitude, b.latitude, b.longitude)
    }
    // Typical Indian road detour factor ~1.22x over summed Haversine segments
    val estimatedRoadKm = (totalStraightKm * 1.22).coerceAtLeast(0.5)
    // Add ~2 min dwell estimate per intermediate stopover
    val stopDwellMins = intermediateStops.size * 2
    val estimatedMins =
      (((estimatedRoadKm / 26.0) * 60.0).roundToInt() + stopDwellMins).coerceAtLeast(3)
    return RouteEstimate(
      polylinePoints = waypoints.map { GeoPointData(it.latitude, it.longitude) },
      distanceKm = estimatedRoadKm,
      durationMinutes = estimatedMins,
      isOfflineFallback = true,
      stopCount = intermediateStops.size,
    )
  }
}
