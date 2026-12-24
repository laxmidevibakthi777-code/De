package com.example.domain

import com.example.data.model.AppLanguage
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RidePost
import com.example.data.model.VehicleType
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class MatchedRide(
  val ride: RidePost,
  val pickupDistanceKm: Double,
  val dropCorridorDistanceKm: Double,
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
}

object RideMatcherAlgorithm {
  const val DEFAULT_CORRIDOR_RADIUS_KM = 3.0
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

    val refLat = pickupFilter?.latitude ?: userReferencePoint.latitude
    val refLon = pickupFilter?.longitude ?: userReferencePoint.longitude

    val matched =
      vehicleFiltered.mapNotNull { ride ->
        val pickupDistKm =
          haversineKm(
            refLat,
            refLon,
            ride.pickupLocation.latitude,
            ride.pickupLocation.longitude,
          )

        val dropCorridorDistKm =
          if (dropFilter != null) {
            minRouteCorridorDistanceKm(ride = ride, targetDrop = dropFilter)
          } else {
            0.0
          }

        val passesPickup = pickupFilter == null || pickupDistKm <= corridorRadiusKm
        val passesDrop =
          if (dropFilter == null) {
            true
          } else {
            val withinRadius = dropCorridorDistKm <= corridorRadiusKm
            val forwardOk =
              if (pickupFilter != null) {
                isForwardTravelDirection(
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
          MatchedRide(
            ride = ride,
            pickupDistanceKm = pickupDistKm,
            dropCorridorDistanceKm = dropCorridorDistKm,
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
          .thenBy { it.pickupDistanceKm }
          .thenBy { it.ride.pricePerSeat }
      )
    }
  }

  fun minRouteCorridorDistanceKm(
    ride: RidePost,
    targetDrop: PlaceLocation,
  ): Double {
    val points: List<GeoPointData> =
      if (ride.routePolylinePoints.size >= 2) {
        ride.routePolylinePoints
      } else {
        ride.allRoutePoints().map { GeoPointData(it.latitude, it.longitude) }
      }
    if (points.size < 2) {
      return haversineKm(
        targetDrop.latitude,
        targetDrop.longitude,
        ride.dropLocation.latitude,
        ride.dropLocation.longitude,
      )
    }

    var minDistance = Double.MAX_VALUE
    for (i in 0 until points.lastIndex) {
      val segDist =
        distancePointToSegmentKm(
          pLat = targetDrop.latitude,
          pLon = targetDrop.longitude,
          aLat = points[i].latitude,
          aLon = points[i].longitude,
          bLat = points[i + 1].latitude,
          bLon = points[i + 1].longitude,
        )
      if (segDist < minDistance) {
        minDistance = segDist
      }
    }
    return minDistance
  }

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
    return 2.0 * EARTH_RADIUS_KM * atan2(sqrt(a), sqrt(1.0 - a))
  }

  private fun hypotSafe(dx: Double, dy: Double): Double = sqrt(dx * dx + dy * dy)
}
