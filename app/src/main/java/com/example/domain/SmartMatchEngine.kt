package com.example.domain

import com.example.data.model.AppLanguage
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RidePost
import com.example.data.model.VehicleType
import kotlin.math.roundToInt

enum class SmartMatchReason {
  CLOSEST,
  FASTEST,
  MOVING_NOW,
  BEST_VALUE,
  EXACT_ROUTE,
  NEAREST_FALLBACK,
}

data class SmartScoreBreakdown(
  val proximityScore: Int,      // 0..30
  val corridorFitScore: Int,    // 0..25
  val speedFreshnessScore: Int, // 0..15
  val timeEfficiencyScore: Int, // 0..15
  val valueSeatsScore: Int,     // 0..10
  val readinessScore: Int,      // 0..5
) {
  val totalScore: Int
    get() =
      (proximityScore +
        corridorFitScore +
        speedFreshnessScore +
        timeEfficiencyScore +
        valueSeatsScore +
        readinessScore)
        .coerceIn(0, 100)
}

data class SmartMatchedRide(
  val matchedRide: MatchedRide,
  val score: Int,
  val breakdown: SmartScoreBreakdown,
  val pickupDistanceKm: Double,
  val pickupEtaMinutes: Int,
  val estimatedSpeedKmh: Double,
  val isLiveGpsFresh: Boolean,
  val isMovingNow: Boolean,
  val matchedSegmentLabel: String?,
  val reason: SmartMatchReason,
  val isBestMatch: Boolean = false,
) {
  val ride: RidePost get() = matchedRide.ride
  val isNearestFallback: Boolean get() = matchedRide.isNearestFallback
  val offPathDetourKm: Double get() = matchedRide.offPathDetourKm

  fun formattedSpeedLabel(language: AppLanguage, stationaryLabel: String): String =
    when {
      isLiveGpsFresh && estimatedSpeedKmh >= 5.0 -> {
        val rounded = estimatedSpeedKmh.roundToInt()
        if (language == AppLanguage.HINDI) "$rounded किमी/घं" else "$rounded km/h"
      }
      isLiveGpsFresh -> stationaryLabel
      else -> {
        val avg = estimatedSpeedKmh.roundToInt()
        if (language == AppLanguage.HINDI) "~$avg किमी/घं" else "~$avg km/h"
      }
    }

  fun formattedEtaLabel(language: AppLanguage): String =
    when {
      pickupEtaMinutes <= 1 -> if (language == AppLanguage.HINDI) "1 मि" else "1 min"
      else -> if (language == AppLanguage.HINDI) "$pickupEtaMinutes मि" else "$pickupEtaMinutes min"
    }
}

/**
 * Objective, deterministic shared-ride matching engine (zero 5-star ratings).
 * Ranks drivers strictly on real measurable metrics:
 * - Pickup distance & approach time (30 pts)
 * - Route corridor & auto-detected intermediate stop fit (25 pts)
 * - Live GPS speed & freshness (15 pts)
 * - Total trip time efficiency (15 pts)
 * - Fare efficiency & open seat headroom (10 pts)
 * - Driver verification & departure readiness (5 pts)
 */
object SmartMatchEngine {
  private const val LIVE_FRESH_THRESHOLD_MS = 120_000L
  private const val LIVE_STALE_THRESHOLD_MS = 300_000L

  fun defaultCruisingSpeedKmh(vehicleType: VehicleType): Double =
    when (vehicleType) {
      VehicleType.BOLERO -> 38.0
      VehicleType.BIKE -> 32.0
      VehicleType.AUTO -> 24.0
      VehicleType.E_RICKSHAW -> 18.0
    }

  fun rankRides(
    matchedRides: List<MatchedRide>,
    riderPickup: PlaceLocation?,
    riderDrop: PlaceLocation?,
    riderReferencePoint: GeoPointData,
    language: AppLanguage = AppLanguage.ENGLISH,
    nowMs: Long = System.currentTimeMillis(),
  ): List<SmartMatchedRide> {
    if (matchedRides.isEmpty()) return emptyList()

    val minFare = matchedRides.minOf { it.ride.pricePerSeat }.coerceAtLeast(1)
    val maxFare = matchedRides.maxOf { it.ride.pricePerSeat }.coerceAtLeast(minFare)

    val prelim =
      matchedRides.map { matched ->
        val ride = matched.ride
        val livePoint = ride.liveDriverPoint()
        val liveAgeMs =
          if (livePoint != null && ride.driverLiveUpdatedAt > 0L) (nowMs - ride.driverLiveUpdatedAt).coerceAtLeast(0L)
          else Long.MAX_VALUE
        val isFresh = livePoint != null && liveAgeMs <= LIVE_FRESH_THRESHOLD_MS
        val isRecent = livePoint != null && liveAgeMs <= LIVE_STALE_THRESHOLD_MS

        // Use real rider pickup pin/GPS to measure distance to live vehicle or route boarding point
        val pickupRefLat = riderPickup?.latitude ?: riderReferencePoint.latitude
        val pickupRefLng = riderPickup?.longitude ?: riderReferencePoint.longitude
        val approachDistanceKm =
          if (livePoint != null && isRecent) {
            RideMatcherAlgorithm.haversineKm(
              pickupRefLat,
              pickupRefLng,
              livePoint.latitude,
              livePoint.longitude,
            )
          } else {
            matched.pickupDistanceKm
          }

        val typicalSpeed = defaultCruisingSpeedKmh(ride.vehicleType)
        val liveSpeed = ride.driverSpeedKmh?.takeIf { it.isFinite() && it in 0.0..120.0 }
        val isMovingNow = isFresh && ((liveSpeed ?: 0.0) >= 6.0 || ride.isInProgress)
        val effectiveSpeed =
          when {
            isFresh && liveSpeed != null && liveSpeed >= 8.0 -> liveSpeed.coerceIn(8.0, 85.0)
            isFresh && liveSpeed != null && liveSpeed < 8.0 -> 0.0
            else -> typicalSpeed
          }

        val etaSpeedForApproach = if (effectiveSpeed >= 8.0) effectiveSpeed else typicalSpeed
        val pickupEtaMins =
          ((approachDistanceKm / etaSpeedForApproach) * 60.0)
            .roundToInt()
            .coerceIn(1, 180)

        // 1. Proximity & approach distance (0..30)
        val proximityScore =
          when {
            approachDistanceKm <= 0.4 -> 30
            approachDistanceKm >= 15.0 -> 2
            else -> (30.0 * (1.0 - (approachDistanceKm - 0.4) / 14.6)).roundToInt().coerceIn(2, 30)
          }

        // 2. Route corridor & auto-detected stop fit (0..25)
        val combinedDetourKm = matched.pickupDistanceKm + matched.dropCorridorDistanceKm
        val corridorFitScore =
          if (riderPickup == null && riderDrop == null) {
            20
          } else {
            (25.0 * (1.0 - (combinedDetourKm / 8.0).coerceIn(0.0, 1.0)))
              .roundToInt()
              .coerceIn(2, 25)
          }

        // 3. Live speed & freshness (0..15)
        val speedFreshnessScore =
          when {
            isFresh && (liveSpeed ?: 0.0) >= 10.0 -> 15
            isFresh && ride.isInProgress -> 14
            isFresh -> 11
            isRecent -> 8
            ride.isInProgress -> 10
            else -> 9
          }

        // 4. Time efficiency (0..15)
        val timeEfficiencyScore =
          when {
            pickupEtaMins <= 3 -> 15
            pickupEtaMins >= 40 -> 2
            else -> (15.0 * (1.0 - (pickupEtaMins - 3).toDouble() / 37.0)).roundToInt().coerceIn(2, 15)
          }

        // 5. Fare efficiency & open seats (0..10)
        val farePart =
          if (maxFare == minFare) 6
          else (6.0 * (1.0 - (ride.pricePerSeat - minFare).toDouble() / (maxFare - minFare).toDouble())).roundToInt()
        val seatsPart =
          when {
            ride.availableSeats >= 4 -> 4
            ride.availableSeats >= 2 -> 3
            ride.availableSeats == 1 -> 2
            else -> 0
          }
        val valueSeatsScore = (farePart + seatsPart).coerceIn(0, 10)

        // 6. Verification & departure readiness (0..5)
        val verifiedPts = if (ride.isVerified) 3 else 0
        val departsSoon =
          ride.isInProgress ||
            (ride.departureTimestamp > 0L && ride.departureTimestamp - nowMs <= 20 * 60_000L)
        val readinessScore = (verifiedPts + if (departsSoon) 2 else 1).coerceIn(0, 5)

        val breakdown =
          SmartScoreBreakdown(
            proximityScore = proximityScore,
            corridorFitScore = corridorFitScore,
            speedFreshnessScore = speedFreshnessScore,
            timeEfficiencyScore = timeEfficiencyScore,
            valueSeatsScore = valueSeatsScore,
            readinessScore = readinessScore,
          )

        val segmentLabel =
          if (matched.isNearestFallback) null
          else buildMatchedSegmentLabel(ride, riderPickup, riderDrop, language)

        val reason =
          when {
            matched.isNearestFallback -> SmartMatchReason.NEAREST_FALLBACK
            isMovingNow && corridorFitScore >= 20 -> SmartMatchReason.MOVING_NOW
            corridorFitScore >= 22 && riderPickup != null && riderDrop != null -> SmartMatchReason.EXACT_ROUTE
            approachDistanceKm <= 1.2 -> SmartMatchReason.CLOSEST
            pickupEtaMins <= 6 -> SmartMatchReason.FASTEST
            ride.pricePerSeat == minFare && matchedRides.size > 1 -> SmartMatchReason.BEST_VALUE
            else -> SmartMatchReason.CLOSEST
          }

        SmartMatchedRide(
          matchedRide = matched,
          score = breakdown.totalScore,
          breakdown = breakdown,
          pickupDistanceKm = approachDistanceKm,
          pickupEtaMinutes = pickupEtaMins,
          estimatedSpeedKmh = effectiveSpeed,
          isLiveGpsFresh = isFresh,
          isMovingNow = isMovingNow,
          matchedSegmentLabel = segmentLabel,
          reason = reason,
          isBestMatch = false,
        )
      }

    val sorted =
      if (matchedRides.all { it.isNearestFallback }) {
        prelim.sortedWith(
          compareBy<SmartMatchedRide> { it.pickupDistanceKm }
            .thenBy { it.pickupEtaMinutes }
            .thenBy { it.offPathDetourKm }
            .thenByDescending { it.score }
        )
      } else {
        prelim.sortedWith(
          compareByDescending<SmartMatchedRide> { it.score }
            .thenBy { it.pickupEtaMinutes }
            .thenBy { it.pickupDistanceKm }
            .thenBy { it.ride.pricePerSeat }
        )
      }

    return sorted.mapIndexed { idx, item ->
      item.copy(isBestMatch = idx == 0)
    }
  }

  private fun buildMatchedSegmentLabel(
    ride: RidePost,
    riderPickup: PlaceLocation?,
    riderDrop: PlaceLocation?,
    language: AppLanguage,
  ): String? {
    if (riderPickup == null && riderDrop == null) return null
    val allStops = listOf(ride.pickupLocation) + ride.intermediateStops + listOf(ride.dropLocation)
    if (allStops.size < 2) return null

    val startStop =
      if (riderPickup != null) {
        allStops.minByOrNull {
          RideMatcherAlgorithm.haversineKm(riderPickup.latitude, riderPickup.longitude, it.latitude, it.longitude)
        }
      } else {
        ride.pickupLocation
      }
    val endStop =
      if (riderDrop != null) {
        allStops.minByOrNull {
          RideMatcherAlgorithm.haversineKm(riderDrop.latitude, riderDrop.longitude, it.latitude, it.longitude)
        }
      } else {
        ride.dropLocation
      }

    if (startStop == null || endStop == null || startStop.name == endStop.name) return null
    return "${startStop.displayName(language)} → ${endStop.displayName(language)}"
  }

  data class ReassignCandidateSelection(
    val nextCandidate: SmartMatchedRide?,
    val isFallbackMatch: Boolean,
    val remainingCandidatesCount: Int,
  )

  fun selectNextBestReassignCandidate(
    allActiveRides: List<RidePost>,
    excludedRideIds: Set<String>,
    riderPickup: PlaceLocation?,
    riderDrop: PlaceLocation?,
    riderReferencePoint: GeoPointData,
    seatsRequested: Int,
    vehicleTypeFilter: VehicleType? = null,
    currentUserId: String = "",
    language: AppLanguage = AppLanguage.ENGLISH,
    nowMs: Long = System.currentTimeMillis(),
  ): ReassignCandidateSelection {
    val cleanUserId = currentUserId.trim()
    val safeSeats = seatsRequested.coerceAtLeast(1)
    val eligiblePool =
      allActiveRides.filter { ride ->
        ride.id.isNotBlank() &&
          ride.id !in excludedRideIds &&
          ride.availableSeats >= safeSeats &&
          (cleanUserId.isEmpty() || ride.driverUserId != cleanUserId)
      }
    if (eligiblePool.isEmpty()) {
      return ReassignCandidateSelection(
        nextCandidate = null,
        isFallbackMatch = false,
        remainingCandidatesCount = 0,
      )
    }

    val searchResult =
      RideMatcherAlgorithm.matchAndRankRidesWithFallback(
        rides = eligiblePool,
        pickupFilter = riderPickup,
        dropFilter = riderDrop,
        userReferencePoint = riderReferencePoint,
        vehicleTypeFilter = vehicleTypeFilter,
      )
    if (searchResult.matches.isEmpty()) {
      return ReassignCandidateSelection(
        nextCandidate = null,
        isFallbackMatch = false,
        remainingCandidatesCount = 0,
      )
    }

    val ranked =
      rankRides(
        matchedRides = searchResult.matches,
        riderPickup = riderPickup,
        riderDrop = riderDrop,
        riderReferencePoint = riderReferencePoint,
        language = language,
        nowMs = nowMs,
      )
    return ReassignCandidateSelection(
      nextCandidate = ranked.firstOrNull(),
      isFallbackMatch = searchResult.isNearestFallback,
      remainingCandidatesCount = ranked.size,
    )
  }
}
