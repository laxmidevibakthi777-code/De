package com.example.domain

import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.remote.GeocodingGateway
import com.example.data.remote.PanIndiaPlacesDirectory
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Automatically discovers meaningful intermediate villages, towns, and stops
 * lying along a driver's road polyline between Pickup (A) and Drop (B).
 *
 * Uses adaptive distance sampling + cached reverse-geocoding with a zero-latency
 * fallback to known directory hubs along the corridor when offline or sparse.
 */
object RouteStopDiscoveryService {
  const val DEFAULT_MAX_AUTO_STOPS = 10
  private const val MIN_ENDPOINT_BUFFER_KM = 0.8
  private const val MIN_INTER_STOP_GAP_KM = 0.65
  private const val HUB_CORRIDOR_RADIUS_KM = 2.5
  private const val REVERSE_GEOCODE_TIMEOUT_MS = 2_500L

  private val GENERIC_LABELS =
    setOf(
      "current location",
      "selected location",
      "picked location",
      "unknown",
      "unnamed road",
      "pinned location",
      "वर्तमान स्थान",
    )

  /**
   * Samples evenly-spaced points along [polylinePoints], skipping small buffers
   * near the start and end endpoints.
   */
  fun samplePolylinePoints(
    polylinePoints: List<GeoPointData>,
    totalDistanceKm: Double,
    maxSamples: Int = 8,
  ): List<GeoPointData> {
    if (polylinePoints.size < 2 || maxSamples <= 0) return emptyList()
    val effectiveDistance =
      if (totalDistanceKm > 0.1) totalDistanceKm
      else computePolylineLengthKm(polylinePoints)
    val desiredCount =
      when {
        effectiveDistance < 3.5 -> 0
        effectiveDistance < 10.0 -> 3
        effectiveDistance < 25.0 -> 5
        effectiveDistance < 60.0 -> 7
        else -> 8
      }.coerceAtMost(maxSamples)
    if (desiredCount == 0) return emptyList()

    val cumulative = DoubleArray(polylinePoints.size)
    cumulative[0] = 0.0
    for (i in 1 until polylinePoints.size) {
      val prev = polylinePoints[i - 1]
      val curr = polylinePoints[i]
      cumulative[i] =
        cumulative[i - 1] +
          RideMatcherAlgorithm.haversineKm(prev.latitude, prev.longitude, curr.latitude, curr.longitude)
    }
    val polyLen = cumulative.last()
    if (polyLen < 2.0) return emptyList()

    val edgeBuffer = maxOf(MIN_ENDPOINT_BUFFER_KM, polyLen * 0.09).coerceAtMost(polyLen * 0.35)
    val usableSpan = (polyLen - 2.0 * edgeBuffer).coerceAtLeast(0.0)
    if (usableSpan < 0.5) return emptyList()

    val samples = mutableListOf<GeoPointData>()
    for (s in 1..desiredCount) {
      val fraction = s.toDouble() / (desiredCount + 1).toDouble()
      val targetKm = edgeBuffer + usableSpan * fraction
      val pt = interpolateAtDistance(polylinePoints, cumulative, targetKm)
      samples.add(pt)
    }
    return samples
  }

  /**
   * Discovers ordered intermediate places between [pickup] and [drop] along [polylinePoints].
   * Always returns places sorted strictly in forward travel order along the corridor.
   */
  suspend fun discoverStopsAlongRoute(
    pickup: PlaceLocation,
    drop: PlaceLocation,
    polylinePoints: List<GeoPointData>,
    totalDistanceKm: Double,
    geocodingGateway: GeocodingGateway?,
    localHubCandidates: List<PlaceLocation> = PanIndiaPlacesDirectory.allHubs,
    maxStops: Int = DEFAULT_MAX_AUTO_STOPS,
  ): List<PlaceLocation> {
    if (polylinePoints.size < 2 || maxStops <= 0) return emptyList()

    val discovered = mutableListOf<PlaceLocation>()

    // 1. Offline-friendly local corridor hubs first (zero network cost)
    val corridorHubs =
      findLocalHubsAlongCorridor(
        pickup = pickup,
        drop = drop,
        polylinePoints = polylinePoints,
        candidates = localHubCandidates,
      )
    discovered.addAll(corridorHubs)

    // 2. Sample real road points and reverse-geocode villages/towns along the way
    if (geocodingGateway != null) {
      val samplePoints = samplePolylinePoints(polylinePoints, totalDistanceKm, maxSamples = 8)
      for ((idx, point) in samplePoints.withIndex()) {
        val resolved =
          withTimeoutOrNull(REVERSE_GEOCODE_TIMEOUT_MS) {
            try {
              geocodingGateway.reverseGeocode(point.latitude, point.longitude)
            } catch (ce: kotlinx.coroutines.CancellationException) {
              throw ce
            } catch (_: Exception) {
              null
            }
          } ?: continue
        if (!isUsefulPlaceLabel(resolved.name)) continue
        discovered.add(
          resolved.copy(
            id = resolved.id.ifBlank { "auto_stop_${idx}_${(point.latitude * 1000).toInt()}" },
          )
        )
      }
    }

    return deduplicateAndOrderStops(
      pickup = pickup,
      drop = drop,
      polylinePoints = polylinePoints,
      candidates = discovered,
      maxStops = maxStops,
    )
  }

  fun findLocalHubsAlongCorridor(
    pickup: PlaceLocation,
    drop: PlaceLocation,
    polylinePoints: List<GeoPointData>,
    candidates: List<PlaceLocation> = PanIndiaPlacesDirectory.allHubs,
    corridorRadiusKm: Double = HUB_CORRIDOR_RADIUS_KM,
  ): List<PlaceLocation> {
    if (polylinePoints.size < 2 || candidates.isEmpty()) return emptyList()
    val maxProgress = polylinePoints.lastIndex.toDouble()
    return candidates.filter { hub ->
      val proj = RideMatcherAlgorithm.projectPointOntoCorridor(polylinePoints, hub.latitude, hub.longitude)
      val distPickup = RideMatcherAlgorithm.haversineKm(hub.latitude, hub.longitude, pickup.latitude, pickup.longitude)
      val distDrop = RideMatcherAlgorithm.haversineKm(hub.latitude, hub.longitude, drop.latitude, drop.longitude)
      proj.distanceKm <= corridorRadiusKm &&
        proj.progress > 0.02 &&
        proj.progress < maxProgress - 0.02 &&
        distPickup >= MIN_ENDPOINT_BUFFER_KM &&
        distDrop >= MIN_ENDPOINT_BUFFER_KM
    }
  }

  fun deduplicateAndOrderStops(
    pickup: PlaceLocation,
    drop: PlaceLocation,
    polylinePoints: List<GeoPointData>,
    candidates: List<PlaceLocation>,
    maxStops: Int = DEFAULT_MAX_AUTO_STOPS,
  ): List<PlaceLocation> {
    if (candidates.isEmpty() || polylinePoints.size < 2 || maxStops <= 0) return emptyList()

    val pickupNorm = normalizeName(pickup.name)
    val dropNorm = normalizeName(drop.name)

    val ordered =
      candidates
        .filter { isUsefulPlaceLabel(it.name) }
        .filter { stop ->
          val norm = normalizeName(stop.name)
          norm != pickupNorm && norm != dropNorm
        }
        .filter { stop ->
          val dStart = RideMatcherAlgorithm.haversineKm(stop.latitude, stop.longitude, pickup.latitude, pickup.longitude)
          val dEnd = RideMatcherAlgorithm.haversineKm(stop.latitude, stop.longitude, drop.latitude, drop.longitude)
          dStart >= MIN_ENDPOINT_BUFFER_KM && dEnd >= MIN_ENDPOINT_BUFFER_KM
        }
        .map { stop ->
          val proj = RideMatcherAlgorithm.projectPointOntoCorridor(polylinePoints, stop.latitude, stop.longitude)
          stop to proj
        }
        .sortedBy { it.second.progress }

    val accepted = mutableListOf<PlaceLocation>()
    val seenNames = mutableSetOf<String>()
    for ((stop, _) in ordered) {
      if (accepted.size >= maxStops) break
      val norm = normalizeName(stop.name)
      if (norm in seenNames) continue
      val tooClose =
        accepted.any { existing ->
          RideMatcherAlgorithm.haversineKm(existing.latitude, existing.longitude, stop.latitude, stop.longitude) <
            MIN_INTER_STOP_GAP_KM
        }
      if (tooClose) continue
      seenNames.add(norm)
      accepted.add(stop)
    }
    return accepted
  }

  /**
   * Merges driver-added manual stops and auto-detected road stops into a single ordered
   * route list (preserving travel order along the polyline, capped at [maxTotal]).
   */
  fun mergeManualAndAutoStops(
    pickup: PlaceLocation,
    drop: PlaceLocation,
    polylinePoints: List<GeoPointData>,
    manualStops: List<PlaceLocation>,
    autoDetectedStops: List<PlaceLocation>,
    maxTotal: Int = 15,
  ): List<PlaceLocation> {
    if (manualStops.isEmpty()) return autoDetectedStops.take(maxTotal)
    if (autoDetectedStops.isEmpty()) return manualStops.take(maxTotal)
    if (polylinePoints.size < 2) return (manualStops + autoDetectedStops).distinctBy { normalizeName(it.name) }.take(maxTotal)
    return deduplicateAndOrderStops(
      pickup = pickup,
      drop = drop,
      polylinePoints = polylinePoints,
      candidates = manualStops + autoDetectedStops,
      maxStops = maxTotal,
    )
  }

  private fun isUsefulPlaceLabel(raw: String): Boolean {
    val clean = raw.trim()
    if (clean.length < 2) return false
    val lower = clean.lowercase()
    if (lower in GENERIC_LABELS) return false
    // Reject bare coordinate strings like "26.3512, 86.0150"
    if (Regex("""^-?\d+(\.\d+)?\s*,\s*-?\d+(\.\d+)?$""").matches(clean)) return false
    return true
  }

  private fun normalizeName(raw: String): String =
    raw.trim().lowercase().replace(Regex("""\s+"""), " ")

  private fun computePolylineLengthKm(points: List<GeoPointData>): Double {
    var sum = 0.0
    for (i in 1 until points.size) {
      sum +=
        RideMatcherAlgorithm.haversineKm(
          points[i - 1].latitude,
          points[i - 1].longitude,
          points[i].latitude,
          points[i].longitude,
        )
    }
    return sum
  }

  private fun interpolateAtDistance(
    points: List<GeoPointData>,
    cumulativeKm: DoubleArray,
    targetKm: Double,
  ): GeoPointData {
    for (i in 1 until points.size) {
      val prevDist = cumulativeKm[i - 1]
      val currDist = cumulativeKm[i]
      if (targetKm <= currDist) {
        val seg = (currDist - prevDist).coerceAtLeast(1e-6)
        val t = ((targetKm - prevDist) / seg).coerceIn(0.0, 1.0)
        val a = points[i - 1]
        val b = points[i]
        return GeoPointData(
          latitude = a.latitude + t * (b.latitude - a.latitude),
          longitude = a.longitude + t * (b.longitude - a.longitude),
        )
      }
    }
    return points.last()
  }
}
