package com.example.domain

import com.example.data.model.AppLanguage
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RidePost
import com.example.data.model.RideRequestDoc
import com.example.data.model.RideRequestStatus
import com.example.data.model.VehicleType
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class CorridorProjection(
  val distanceKm: Double,
  val progress: Double,
)

data class MatchedRide(
  val ride: RidePost,
  val pickupDistanceKm: Double,
  val dropCorridorDistanceKm: Double,
  val matchedAlongRoute: Boolean = false,
  val pickupSegmentProgress: Double = 0.0,
  val dropSegmentProgress: Double = 1.0,
) {
  fun formattedPickupDistance(language: AppLanguage): String {
    val meters = (pickupDistanceKm * 1000.0).roundToInt()
    return when {
      meters < 100 ->
        if (language == AppLanguage.HINDI) "पास ही" else "Nearby"
      meters < 1000 -> {
        val roundedMeters = ((meters + 25) / 50) * 50
        if (language == AppLanguage.HINDI) "${roundedMeters}मी दूर" else "${roundedMeters}m away"
      }
      else -> {
        val formattedKm = "%.1f".format(pickupDistanceKm)
        if (language == AppLanguage.HINDI) "$formattedKm किमी दूर" else "$formattedKm km away"
      }
    }
  }

  fun formattedRouteMatchBadge(language: AppLanguage): String? {
    if (!matchedAlongRoute) return null
    val distText = formattedPickupDistance(language)
    return if (language == AppLanguage.HINDI) {
      "रास्ते में स्टॉप • $distText"
    } else {
      "Along route • $distText"
    }
  }
}

data class CorridorRequestMatch(
  val request: RideRequestDoc,
  val pickupDistanceFromDriverKm: Double,
  val routeDetourKm: Double = 0.0,
  val isOnActiveRoute: Boolean = false,
) {
  fun formattedDistanceLabel(language: AppLanguage): String {
    val distKm = pickupDistanceFromDriverKm
    val meters = (distKm * 1000.0).roundToInt()
    return when {
      meters < 100 -> if (language == AppLanguage.HINDI) "पास ही" else "Nearby"
      meters < 1000 -> {
        val rounded = ((meters + 25) / 50) * 50
        if (language == AppLanguage.HINDI) "${rounded}मी दूर" else "${rounded}m away"
      }
      else -> {
        val km = "%.1f".format(distKm)
        if (language == AppLanguage.HINDI) "$km किमी दूर" else "$km km away"
      }
    }
  }

  fun formattedCorridorBadge(language: AppLanguage): String? {
    if (!isOnActiveRoute) return null
    val detour =
      if (routeDetourKm < 0.15) {
        if (language == AppLanguage.HINDI) "बिल्कुल रास्ते में" else "Exact route match"
      } else {
        val km = "%.1f".format(routeDetourKm)
        if (language == AppLanguage.HINDI) "रास्ते में • +$km किमी" else "On your route • +$km km"
      }
    return detour
  }
}

object RideMatcherAlgorithm {
  const val DEFAULT_CORRIDOR_RADIUS_KM = 4.0
  const val DEFAULT_IDLE_DISPATCH_RADIUS_KM = 15.0
  private const val LOCAL_BROWSE_RADIUS_KM = 50.0
  private const val EARTH_RADIUS_KM = 6371.0

  fun matchAndRankRides(
    rides: List<RidePost>,
    pickupFilter: PlaceLocation?,
    dropFilter: PlaceLocation?,
    userReferencePoint: GeoPointData,
    vehicleTypeFilter: VehicleType? = null,
    corridorRadiusKm: Double = DEFAULT_CORRIDOR_RADIUS_KM,
  ): List<MatchedRide> {
    val vehicleFiltered =
      if (vehicleTypeFilter == null) rides
      else rides.filter { it.vehicleType == vehicleTypeFilter }

    val matched =
      vehicleFiltered.mapNotNull { ride ->
        val corridorPoints = rideCorridorPoints(ride)

        val pickupProj =
          if (pickupFilter != null) {
            projectPointOntoCorridor(corridorPoints, pickupFilter.latitude, pickupFilter.longitude)
          } else {
            val directDist =
              haversineKm(
                userReferencePoint.latitude,
                userReferencePoint.longitude,
                ride.pickupLocation.latitude,
                ride.pickupLocation.longitude,
              )
            CorridorProjection(distanceKm = directDist, progress = 0.0)
          }

        val startDistKm =
          if (pickupFilter != null) {
            haversineKm(
              pickupFilter.latitude,
              pickupFilter.longitude,
              ride.pickupLocation.latitude,
              ride.pickupLocation.longitude,
            )
          } else {
            pickupProj.distanceKm
          }

        // Also match explicit intermediate stop pins even if slightly off the straight line
        val nearestStopPickup =
          if (pickupFilter != null && ride.intermediateStops.isNotEmpty()) {
            ride.intermediateStops.minOfOrNull { stop ->
              haversineKm(pickupFilter.latitude, pickupFilter.longitude, stop.latitude, stop.longitude)
            } ?: Double.MAX_VALUE
          } else {
            Double.MAX_VALUE
          }
        val effectivePickupDistKm = minOf(pickupProj.distanceKm, nearestStopPickup)

        val dropProj =
          if (dropFilter != null) {
            projectPointOntoCorridor(corridorPoints, dropFilter.latitude, dropFilter.longitude)
          } else {
            CorridorProjection(distanceKm = 0.0, progress = corridorPoints.lastIndex.toDouble().coerceAtLeast(1.0))
          }

        val nearestStopDrop =
          if (dropFilter != null && ride.intermediateStops.isNotEmpty()) {
            ride.intermediateStops.minOfOrNull { stop ->
              haversineKm(dropFilter.latitude, dropFilter.longitude, stop.latitude, stop.longitude)
            } ?: Double.MAX_VALUE
          } else {
            Double.MAX_VALUE
          }
        val effectiveDropDistKm = if (dropFilter != null) minOf(dropProj.distanceKm, nearestStopDrop) else 0.0

        val passesPickup = pickupFilter == null || effectivePickupDistKm <= corridorRadiusKm
        val passesDrop =
          if (dropFilter == null) {
            true
          } else {
            val withinRadius = effectiveDropDistKm <= corridorRadiusKm
            val forwardOk =
              if (pickupFilter != null) {
                isForwardAlongCorridor(
                  pickupProj = pickupProj,
                  dropProj = dropProj,
                  riderPickup = pickupFilter,
                  riderDrop = dropFilter,
                  ridePickup = ride.pickupLocation,
                  rideDrop = ride.dropLocation,
                )
              } else {
                true
              }
            withinRadius && forwardOk
          }

        if (passesPickup && passesDrop) {
          val alongIntermediateRoute =
            pickupFilter != null &&
              (effectivePickupDistKm + 0.35 < startDistKm || pickupProj.progress > 0.15)
          MatchedRide(
            ride = ride,
            pickupDistanceKm = effectivePickupDistKm,
            dropCorridorDistanceKm = effectiveDropDistKm,
            matchedAlongRoute = alongIntermediateRoute,
            pickupSegmentProgress = pickupProj.progress,
            dropSegmentProgress = dropProj.progress,
          )
        } else {
          null
        }
      }

    // In browse mode (no Pickup filter selected), prioritize local region rides first (< 50 km)
    // before ranking strictly by: (1) Verified Driver, (2) Pickup Proximity, (3) Lowest Fare.
    return if (pickupFilter == null && dropFilter == null) {
      matched.sortedWith(
        compareBy<MatchedRide> { it.pickupDistanceKm > LOCAL_BROWSE_RADIUS_KM }
          .thenByDescending { it.ride.isVerified }
          .thenBy { it.pickupDistanceKm }
          .thenBy { it.ride.pricePerSeat }
      )
    } else {
      matched.sortedWith(
        compareByDescending<MatchedRide> { it.ride.isVerified }
          .thenBy { it.pickupDistanceKm + it.dropCorridorDistanceKm }
          .thenBy { it.pickupDistanceKm }
          .thenBy { it.ride.pricePerSeat }
      )
    }
  }

  /**
   * Matches live on-demand rider requests for a driver.
   * - If [activeRide] is present (with open seats), only requests going between stops/regions
   *   along that active route corridor (in the forward direction) match.
   * - If [activeRide] is null (idle driver), nearby searching requests within [maxIdlePickupRadiusKm]
   *   are returned sorted by pickup distance.
   */
  fun matchRequestsForDriver(
    requests: List<RideRequestDoc>,
    driverUserId: String?,
    driverLocation: GeoPointData?,
    activeRide: RidePost?,
    vehicleType: VehicleType?,
    skippedRequestIds: Set<String> = emptySet(),
    maxIdlePickupRadiusKm: Double = DEFAULT_IDLE_DISPATCH_RADIUS_KM,
    corridorRadiusKm: Double = DEFAULT_CORRIDOR_RADIUS_KM,
    nowMs: Long = System.currentTimeMillis(),
  ): List<CorridorRequestMatch> {
    if (activeRide != null && activeRide.availableSeats <= 0) {
      return emptyList()
    }

    val candidates =
      requests.filter { req ->
        req.requestId.isNotBlank() &&
          req.requestId !in skippedRequestIds &&
          req.resolvedStatus() == RideRequestStatus.SEARCHING &&
          !req.isExpired(nowMs) &&
          (driverUserId.isNullOrBlank() || req.passengerUserId != driverUserId) &&
          isVehicleCompatible(req.vehiclePreference, vehicleType) &&
          (activeRide == null || req.seatsRequested <= activeRide.availableSeats)
      }

    if (activeRide != null) {
      val corridorPoints = rideCorridorPoints(activeRide)
      val refLat = driverLocation?.latitude ?: activeRide.driverLiveLat ?: activeRide.pickupLocation.latitude
      val refLng = driverLocation?.longitude ?: activeRide.driverLiveLng ?: activeRide.pickupLocation.longitude

      return candidates
        .mapNotNull { req ->
          val pickupProj = projectPointOntoCorridor(corridorPoints, req.fromLat, req.fromLng)
          val dropProj = projectPointOntoCorridor(corridorPoints, req.toLat, req.toLng)

          val stopPickupDist =
            activeRide.intermediateStops.minOfOrNull {
              haversineKm(req.fromLat, req.fromLng, it.latitude, it.longitude)
            } ?: Double.MAX_VALUE
          val stopDropDist =
            activeRide.intermediateStops.minOfOrNull {
              haversineKm(req.toLat, req.toLng, it.latitude, it.longitude)
            } ?: Double.MAX_VALUE

          val effPickupDist = minOf(pickupProj.distanceKm, stopPickupDist)
          val effDropDist = minOf(dropProj.distanceKm, stopDropDist)

          val forwardOk =
            isForwardAlongCorridor(
              pickupProj = pickupProj,
              dropProj = dropProj,
              riderPickup = req.toPickupPlace(),
              riderDrop = req.toDropPlace(),
              ridePickup = activeRide.pickupLocation,
              rideDrop = activeRide.dropLocation,
            )

          if (effPickupDist <= corridorRadiusKm && effDropDist <= corridorRadiusKm && forwardOk) {
            val driverDistKm = haversineKm(refLat, refLng, req.fromLat, req.fromLng)
            CorridorRequestMatch(
              request = req,
              pickupDistanceFromDriverKm = driverDistKm,
              routeDetourKm = effPickupDist + effDropDist,
              isOnActiveRoute = true,
            )
          } else {
            null
          }
        }
        .sortedWith(
          compareBy<CorridorRequestMatch> { it.routeDetourKm }
            .thenBy { it.pickupDistanceFromDriverKm }
        )
    }

    return candidates
      .mapNotNull { req ->
        val distKm =
          if (driverLocation != null) {
            haversineKm(driverLocation.latitude, driverLocation.longitude, req.fromLat, req.fromLng)
          } else {
            0.0
          }
        if (driverLocation != null && distKm > maxIdlePickupRadiusKm) {
          null
        } else {
          CorridorRequestMatch(
            request = req,
            pickupDistanceFromDriverKm = distKm,
            routeDetourKm = 0.0,
            isOnActiveRoute = false,
          )
        }
      }
      .sortedWith(
        compareBy<CorridorRequestMatch> { it.pickupDistanceFromDriverKm }
          .thenByDescending { it.request.estimatedFare }
      )
  }

  private fun isVehicleCompatible(preference: String, driverVehicleType: VehicleType?): Boolean {
    val cleanPref = preference.trim().uppercase()
    if (cleanPref.isEmpty() || cleanPref == "ANY" || driverVehicleType == null) return true
    return cleanPref == driverVehicleType.name
  }

  fun rideCorridorPoints(ride: RidePost): List<GeoPointData> {
    if (ride.routePolylinePoints.size >= 2) {
      return ride.routePolylinePoints
    }
    return ride.allRoutePoints().map { GeoPointData(it.latitude, it.longitude) }
  }

  fun projectPointOntoCorridor(
    points: List<GeoPointData>,
    lat: Double,
    lon: Double,
  ): CorridorProjection {
    if (points.isEmpty()) return CorridorProjection(Double.MAX_VALUE, 0.0)
    if (points.size == 1) {
      return CorridorProjection(
        distanceKm = haversineKm(lat, lon, points[0].latitude, points[0].longitude),
        progress = 0.0,
      )
    }

    var bestDistance = Double.MAX_VALUE
    var bestProgress = 0.0
    for (i in 0 until points.lastIndex) {
      val a = points[i]
      val b = points[i + 1]
      val cosLat = cos(Math.toRadians((a.latitude + b.latitude) * 0.5))
      val ax = a.longitude * cosLat
      val ay = a.latitude
      val bx = b.longitude * cosLat
      val by = b.latitude
      val px = lon * cosLat
      val py = lat

      val abx = bx - ax
      val aby = by - ay
      val abLenSq = abx * abx + aby * aby
      val clampedT =
        if (abLenSq < 1e-12) {
          0.0
        } else {
          ((((px - ax) * abx) + ((py - ay) * aby)) / abLenSq).coerceIn(0.0, 1.0)
        }
      val closestLat = a.latitude + clampedT * (b.latitude - a.latitude)
      val closestLon = a.longitude + clampedT * (b.longitude - a.longitude)
      val segDist = haversineKm(lat, lon, closestLat, closestLon)
      if (segDist < bestDistance) {
        bestDistance = segDist
        bestProgress = i.toDouble() + clampedT
      }
    }
    return CorridorProjection(distanceKm = bestDistance, progress = bestProgress)
  }

  private fun isForwardAlongCorridor(
    pickupProj: CorridorProjection,
    dropProj: CorridorProjection,
    riderPickup: PlaceLocation,
    riderDrop: PlaceLocation,
    ridePickup: PlaceLocation,
    rideDrop: PlaceLocation,
  ): Boolean {
    if (pickupProj.progress + 0.005 < dropProj.progress) {
      return true
    }
    if (pickupProj.progress > dropProj.progress + 0.05) {
      return false
    }
    // Nearly same segment progress -> check vector heading cosine similarity
    return isForwardTravelDirection(
      riderPickup = riderPickup,
      riderDrop = riderDrop,
      ridePickup = ridePickup,
      rideDrop = rideDrop,
    )
  }

  fun minRouteCorridorDistanceKm(
    ride: RidePost,
    targetDrop: PlaceLocation,
  ): Double =
    projectPointOntoCorridor(
      points = rideCorridorPoints(ride),
      lat = targetDrop.latitude,
      lon = targetDrop.longitude,
    ).distanceKm

  fun isForwardTravelDirection(
    riderPickup: PlaceLocation,
    riderDrop: PlaceLocation,
    ridePickup: PlaceLocation,
    rideDrop: PlaceLocation,
  ): Boolean {
    val cosLat = cos(Math.toRadians(ridePickup.latitude))
    val riderDx = (riderDrop.longitude - riderPickup.longitude) * cosLat
    val riderDy = riderDrop.latitude - riderPickup.latitude
    val rideDx = (rideDrop.longitude - ridePickup.longitude) * cosLat
    val rideDy = rideDrop.latitude - ridePickup.latitude

    val riderMag = hypotSafe(riderDx, riderDy)
    val rideMag = hypotSafe(rideDx, rideDy)
    if (riderMag < 1e-6 || rideMag < 1e-6) return true

    val dot = (riderDx * rideDx) + (riderDy * rideDy)
    // Cosine similarity > 0.25 ensures same forward corridor direction (within ~75 degrees)
    return (dot / (riderMag * rideMag)) > 0.25
  }

  fun distancePointToSegmentKm(
    pLat: Double,
    pLon: Double,
    aLat: Double,
    aLon: Double,
    bLat: Double,
    bLon: Double,
  ): Double {
    val cosLat = cos(Math.toRadians((aLat + bLat) * 0.5))
    val ax = aLon * cosLat
    val ay = aLat
    val bx = bLon * cosLat
    val by = bLat
    val px = pLon * cosLat
    val py = pLat

    val abx = bx - ax
    val aby = by - ay
    val abLenSq = abx * abx + aby * aby
    if (abLenSq < 1e-12) {
      return haversineKm(pLat, pLon, aLat, aLon)
    }

    val t = (((px - ax) * abx) + ((py - ay) * aby)) / abLenSq
    val clampedT = t.coerceIn(0.0, 1.0)
    val closestLat = aLat + clampedT * (bLat - aLat)
    val closestLon = aLon + clampedT * (bLon - aLon)
    return haversineKm(pLat, pLon, closestLat, closestLon)
  }

  fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a =
      sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2.0 * EARTH_RADIUS_KM * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
  }

  private fun hypotSafe(dx: Double, dy: Double): Double = sqrt(dx * dx + dy * dy)
}
