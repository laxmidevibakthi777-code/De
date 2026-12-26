package com.example.data.model

import androidx.annotation.Keep
import com.firebase.geofire.GeoFireUtils
import com.firebase.geofire.GeoLocation
import com.google.firebase.Timestamp
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class RideLifecycleStatus(val value: String) {
  ACTIVE("active"),
  IN_PROGRESS("in_progress"),
  COMPLETED("completed"),
  CANCELLED("cancelled");

  companion object {
    fun fromValue(raw: String): RideLifecycleStatus =
      entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: ACTIVE
  }
}

enum class BookingStatus(val value: String) {
  CONFIRMED("confirmed"),
  ACCEPTED("accepted"),
  ONBOARD("onboard"),
  COMPLETED("completed"),
  CANCELLED("cancelled");

  companion object {
    fun fromValue(raw: String): BookingStatus =
      entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: CONFIRMED
  }
}

enum class DeparturePreset(val offsetMinutes: Int?) {
  NOW(0),
  IN_15_MIN(15),
  IN_30_MIN(30),
  IN_1_HOUR(60),
  CUSTOM(null),
}

@Keep
@IgnoreExtraProperties
data class RidePolylinePoint(
  val lat: Double = 0.0,
  val lng: Double = 0.0,
) {
  fun toGeoPointData(): GeoPointData = GeoPointData(latitude = lat, longitude = lng)
  fun toFirestoreMap(): Map<String, Double> = mapOf("lat" to lat, "lng" to lng)
}

@Keep
@IgnoreExtraProperties
data class RideStopLocation(
  val name: String = "",
  val lat: Double = 0.0,
  val lng: Double = 0.0,
) {
  fun toPlaceLocation(index: Int, rideId: String): PlaceLocation =
    PlaceLocation(
      id = "stop_${rideId}_$index",
      name = name,
      nameHindi = name,
      latitude = lat,
      longitude = lng,
    )

  fun toFirestoreMap(): Map<String, Any> =
    mapOf(
      "name" to name.trim().take(120),
      "lat" to lat,
      "lng" to lng,
    )
}

enum class RideRequestStatus(val value: String) {
  SEARCHING("searching"),
  ACCEPTED("accepted"),
  CANCELLED("cancelled"),
  EXPIRED("expired");

  companion object {
    fun fromValue(raw: String): RideRequestStatus =
      entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: SEARCHING
  }
}

enum class VehiclePreference(val firestoreValue: String) {
  ANY("ANY"),
  E_RICKSHAW(VehicleType.E_RICKSHAW.name),
  AUTO(VehicleType.AUTO.name),
  BIKE(VehicleType.BIKE.name),
  BOLERO(VehicleType.BOLERO.name);

  fun toVehicleTypeOrNull(): VehicleType? =
    VehicleType.entries.firstOrNull { it.name == firestoreValue }

  companion object {
    fun fromValue(raw: String): VehiclePreference =
      entries.firstOrNull { it.firestoreValue.equals(raw, ignoreCase = true) } ?: ANY
  }
}

@Keep
@IgnoreExtraProperties
data class RideDoc(
  val rideId: String = "",
  val userId: String = "",
  val driverPhone: String = "",
  val driverName: String = "",
  val driverPhotoUrl: String = "",
  val driverVillage: String = "",
  @get:PropertyName("isVerified") @PropertyName("isVerified") val isVerified: Boolean = true,
  val vehicleType: String = VehicleType.E_RICKSHAW.name,
  val vehicleNumber: String = "",
  val fromName: String = "",
  val fromLat: Double = 0.0,
  val fromLng: Double = 0.0,
  val pickupGeohash: String = "",
  val toName: String = "",
  val toLat: Double = 0.0,
  val toLng: Double = 0.0,
  val dropGeohash: String = "",
  val landmarkNote: String = "",
  val stopLocations: List<RideStopLocation> = emptyList(),
  val sourceRequestId: String = "",
  val routePolylinePoints: List<RidePolylinePoint> = emptyList(),
  val distanceKm: Double = 0.0,
  val durationMins: Int = 0,
  val departureTimestamp: Long = 0L,
  val pricePerSeat: Int = 0,
  val totalSeats: Int = 1,
  val availableSeats: Int = 1,
  val status: String = RideLifecycleStatus.ACTIVE.value,
  val driverLiveLat: Double? = null,
  val driverLiveLng: Double? = null,
  val driverLiveUpdatedAt: Long = 0L,
  val driverSpeedKmh: Double? = null,
  val bookedPassengerUids: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
  @get:Exclude val intermediateStops: List<PlaceLocation> = emptyList(),
) {
  fun resolvedVehicleType(): VehicleType =
    VehicleType.entries.firstOrNull { it.name == vehicleType } ?: VehicleType.E_RICKSHAW

  fun resolvedStatus(): RideLifecycleStatus = RideLifecycleStatus.fromValue(status)

  fun hasLiveDriverLocation(): Boolean {
    val lat = driverLiveLat ?: return false
    val lng = driverLiveLng ?: return false
    return lat in -90.0..90.0 &&
      lng in -180.0..180.0 &&
      !(lat == 0.0 && lng == 0.0) &&
      driverLiveUpdatedAt > 0L
  }

  fun liveDriverPoint(): GeoPointData? {
    if (!hasLiveDriverLocation()) return null
    val lat = driverLiveLat ?: return null
    val lng = driverLiveLng ?: return null
    return GeoPointData(lat, lng)
  }

  fun toPickupPlace(): PlaceLocation =
    PlaceLocation(
      id = "pickup_$rideId",
      name = fromName,
      nameHindi = fromName,
      locality = landmarkNote.ifBlank { driverVillage },
      district = driverVillage,
      state = "",
      latitude = fromLat,
      longitude = fromLng,
    )

  fun toDropPlace(): PlaceLocation =
    PlaceLocation(
      id = "drop_$rideId",
      name = toName,
      nameHindi = toName,
      locality = "",
      district = "",
      state = "",
      latitude = toLat,
      longitude = toLng,
    )

  fun toRouteEstimate(): RouteEstimate =
    RouteEstimate(
      polylinePoints = routePolylinePoints.map { it.toGeoPointData() },
      distanceKm = distanceKm,
      durationMinutes = durationMins,
      isOfflineFallback = false,
    )

  fun bookedSeatsCount(): Int = (totalSeats - availableSeats).coerceAtLeast(0)

  fun toRidePost(): RidePost {
    val pickup = toPickupPlace()
    val drop = toDropPlace()
    val depEn = DriverRideUtils.formatDepartureTime(departureTimestamp, AppLanguage.ENGLISH)
    val depHi = DriverRideUtils.formatDepartureTime(departureTimestamp, AppLanguage.HINDI)
    val resolvedStops =
      if (intermediateStops.isNotEmpty()) {
        intermediateStops
      } else {
        stopLocations
          .filter { it.name.isNotBlank() && !(it.lat == 0.0 && it.lng == 0.0) }
          .mapIndexed { idx, stop -> stop.toPlaceLocation(idx, rideId) }
      }
    return RidePost(
      id = rideId,
      driverName = driverName,
      driverVillage = driverVillage,
      isVerified = isVerified,
      vehicleType = resolvedVehicleType(),
      vehicleNumber = vehicleNumber,
      pickupLocation = pickup,
      dropLocation = drop,
      intermediateStops = resolvedStops,
      departureTime = depEn,
      pricePerSeat = pricePerSeat,
      totalSeats = totalSeats,
      availableSeats = availableSeats,
      driverPhone = driverPhone,
      driverSelfieBase64 = driverPhotoUrl,
      driverNameHindi = driverName,
      driverVillageHindi = driverVillage,
      departureTimeHindi = depHi,
      driverUserId = userId,
      landmarkNote = landmarkNote,
      departureTimestamp = departureTimestamp,
      routePolylinePoints = routePolylinePoints.map { it.toGeoPointData() },
      driverLiveLat = driverLiveLat,
      driverLiveLng = driverLiveLng,
      driverLiveUpdatedAt = driverLiveUpdatedAt,
      driverSpeedKmh = driverSpeedKmh,
      isInProgress = resolvedStatus() == RideLifecycleStatus.IN_PROGRESS,
    )
  }
}

@Keep
@IgnoreExtraProperties
data class RideBookingDoc(
  val bookingId: String = "",
  val rideId: String = "",
  val driverUserId: String = "",
  val passengerUserId: String = "",
  val passengerName: String = "",
  val passengerPhone: String = "",
  val pickupNote: String = "",
  val pickupLat: Double? = null,
  val pickupLng: Double? = null,
  val pickupLabel: String = "",
  val dropLat: Double? = null,
  val dropLng: Double? = null,
  val dropLabel: String = "",
  val sourceRequestId: String = "",
  val phoneVerifiedViaHint: Boolean? = null,
  val seatsBooked: Int = 1,
  val totalFare: Int = 0,
  val boardingPin: String = "",
  val boardingPinHash: String = "",
  val acceptDeadlineMs: Long = 0L,
  val reassignAttempt: Int = 0,
  val status: String = BookingStatus.CONFIRMED.value,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun resolvedStatus(): BookingStatus = BookingStatus.fromValue(status)

  fun effectiveAcceptDeadlineMs(): Long = acceptDeadlineMs.takeIf { it > 0L } ?: 0L

  fun hasPickupPin(): Boolean {
    val lat = pickupLat ?: return false
    val lng = pickupLng ?: return false
    return lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)
  }

  fun hasDropPin(): Boolean {
    val lat = dropLat ?: return false
    val lng = dropLng ?: return false
    return lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)
  }

  fun pickupGeoPoint(): GeoPointData? {
    if (!hasPickupPin()) return null
    val lat = pickupLat ?: return null
    val lng = pickupLng ?: return null
    return GeoPointData(lat, lng)
  }

  fun dropGeoPoint(): GeoPointData? {
    if (!hasDropPin()) return null
    val lat = dropLat ?: return null
    val lng = dropLng ?: return null
    return GeoPointData(lat, lng)
  }

  fun toPickupPlaceOrNull(): PlaceLocation? {
    val point = pickupGeoPoint() ?: return null
    val cleanLabel = pickupLabel.trim().ifBlank { passengerName.ifBlank { "Pickup Pin" } }
    return PlaceLocation(
      id = "rider_pickup_$bookingId",
      name = cleanLabel,
      nameHindi = cleanLabel,
      latitude = point.latitude,
      longitude = point.longitude,
    )
  }

  fun toDropPlaceOrNull(): PlaceLocation? {
    val point = dropGeoPoint() ?: return null
    val cleanLabel = dropLabel.trim().ifBlank { "Drop Pin" }
    return PlaceLocation(
      id = "rider_drop_$bookingId",
      name = cleanLabel,
      nameHindi = cleanLabel,
      latitude = point.latitude,
      longitude = point.longitude,
    )
  }
}

@Keep
@IgnoreExtraProperties
data class UserBookingDoc(
  val bookingId: String = "",
  val rideId: String = "",
  val driverUserId: String = "",
  val passengerUserId: String = "",
  val driverPhone: String = "",
  val driverName: String = "",
  val vehicleNumber: String = "",
  val vehicleType: String = VehicleType.E_RICKSHAW.name,
  val fromName: String = "",
  val toName: String = "",
  val pickupNote: String = "",
  val pickupLat: Double? = null,
  val pickupLng: Double? = null,
  val pickupLabel: String = "",
  val dropLat: Double? = null,
  val dropLng: Double? = null,
  val dropLabel: String = "",
  val sourceRequestId: String = "",
  val phoneVerifiedViaHint: Boolean? = null,
  val seatsBooked: Int = 1,
  val totalFare: Int = 0,
  val boardingPin: String = "",
  val acceptDeadlineMs: Long = 0L,
  val reassignAttempt: Int = 0,
  val reassignedFromDriverName: String = "",
  val status: String = BookingStatus.CONFIRMED.value,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun resolvedStatus(): BookingStatus = BookingStatus.fromValue(status)

  fun effectiveAcceptDeadlineMs(): Long = acceptDeadlineMs.takeIf { it > 0L } ?: 0L

  fun resolvedVehicleType(): VehicleType =
    VehicleType.entries.firstOrNull { it.name == vehicleType } ?: VehicleType.E_RICKSHAW

  fun hasPickupPin(): Boolean {
    val lat = pickupLat ?: return false
    val lng = pickupLng ?: return false
    return lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)
  }

  fun hasDropPin(): Boolean {
    val lat = dropLat ?: return false
    val lng = dropLng ?: return false
    return lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)
  }

  fun pickupGeoPoint(): GeoPointData? {
    if (!hasPickupPin()) return null
    val lat = pickupLat ?: return null
    val lng = pickupLng ?: return null
    return GeoPointData(lat, lng)
  }

  fun dropGeoPoint(): GeoPointData? {
    if (!hasDropPin()) return null
    val lat = dropLat ?: return null
    val lng = dropLng ?: return null
    return GeoPointData(lat, lng)
  }

  fun toPickupPlaceOrNull(): PlaceLocation? {
    val point = pickupGeoPoint() ?: return null
    val cleanLabel = pickupLabel.trim().ifBlank { fromName.ifBlank { "Pickup Pin" } }
    return PlaceLocation(
      id = "booking_pickup_$bookingId",
      name = cleanLabel,
      nameHindi = cleanLabel,
      latitude = point.latitude,
      longitude = point.longitude,
    )
  }
}

@Keep
@IgnoreExtraProperties
data class RideRequestDoc(
  val requestId: String = "",
  val bookingId: String = "",
  val passengerUserId: String = "",
  val passengerName: String = "",
  val passengerPhone: String = "",
  val phoneVerifiedViaHint: Boolean? = null,
  val fromName: String = "",
  val fromLat: Double = 0.0,
  val fromLng: Double = 0.0,
  val pickupGeohash: String = "",
  val toName: String = "",
  val toLat: Double = 0.0,
  val toLng: Double = 0.0,
  val dropGeohash: String = "",
  val pickupNote: String = "",
  val vehiclePreference: String = VehiclePreference.ANY.firestoreValue,
  val seatsRequested: Int = 1,
  val distanceKm: Double = 0.0,
  val durationMins: Int = 1,
  val estimatedFare: Int = 10,
  val boardingPinHash: String = "",
  val status: String = RideRequestStatus.SEARCHING.value,
  val acceptedDriverUserId: String = "",
  val acceptedDriverName: String = "",
  val acceptedDriverPhone: String = "",
  val acceptedDriverVillage: String = "",
  val acceptedVehicleType: String = "",
  val acceptedVehicleNumber: String = "",
  val acceptedRideId: String = "",
  val expiresAtMs: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun resolvedStatus(): RideRequestStatus = RideRequestStatus.fromValue(status)
  fun resolvedVehiclePreference(): VehiclePreference = VehiclePreference.fromValue(vehiclePreference)
  fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
    expiresAtMs > 0L && nowMs >= expiresAtMs

  fun toPickupPlace(): PlaceLocation =
    PlaceLocation(
      id = "req_pickup_$requestId",
      name = fromName,
      nameHindi = fromName,
      latitude = fromLat,
      longitude = fromLng,
    )

  fun toDropPlace(): PlaceLocation =
    PlaceLocation(
      id = "req_drop_$requestId",
      name = toName,
      nameHindi = toName,
      latitude = toLat,
      longitude = toLng,
    )
}

data class RideRequestDraft(
  val passengerPhone: String,
  val passengerName: String,
  val pickup: PlaceLocation,
  val drop: PlaceLocation,
  val pickupNote: String = "",
  val vehiclePreference: VehiclePreference = VehiclePreference.ANY,
  val seatsRequested: Int = 1,
  val distanceKm: Double,
  val durationMins: Int,
  val estimatedFare: Int,
  val phoneVerifiedViaHint: Boolean? = null,
  val ttlMillis: Long = DEFAULT_DISPATCH_TTL_MS,
) {
  companion object {
    const val DEFAULT_DISPATCH_TTL_MS = 5 * 60 * 1000L // 5 minutes
  }
}

data class PostRideDraft(
  val driverPhone: String,
  val driverName: String,
  val driverPhotoUrl: String,
  val driverVillage: String,
  val vehicleType: VehicleType,
  val vehicleNumber: String,
  val pickup: PlaceLocation,
  val drop: PlaceLocation,
  val landmarkNote: String,
  val routeEstimate: RouteEstimate,
  val departureTimestamp: Long,
  val pricePerSeat: Int,
  val totalSeats: Int,
  val intermediateStops: List<PlaceLocation> = emptyList(),
)

object DriverRideUtils {
  const val GEOHASH_PRECISION = 9
  const val MAX_POLYLINE_POINTS = 100
  const val DRIVER_ACCEPT_TIMEOUT_MS = 45_000L
  const val MAX_AUTO_REASSIGN_ATTEMPTS = 3
  val QUICK_FARE_OPTIONS: List<Int> = listOf(10, 20, 30, 50, 100)

  fun remainingAcceptSeconds(deadlineMs: Long, nowMs: Long = System.currentTimeMillis()): Int {
    if (deadlineMs <= 0L) return -1
    val remainingMs = (deadlineMs - nowMs).coerceAtLeast(0L)
    if (remainingMs == 0L) return 0
    return ceil(remainingMs / 1000.0).toInt().coerceAtLeast(1)
  }

  fun acceptProgressFraction(
    deadlineMs: Long,
    nowMs: Long = System.currentTimeMillis(),
    totalDurationMs: Long = DRIVER_ACCEPT_TIMEOUT_MS,
  ): Float {
    if (deadlineMs <= 0L || totalDurationMs <= 0L) return 0f
    val remainingMs = (deadlineMs - nowMs).coerceIn(0L, totalDurationMs)
    return (remainingMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
  }

  fun computeGeohash9(latitude: Double, longitude: Double): String {
    val safeLat = latitude.coerceIn(-90.0, 90.0)
    val safeLng = longitude.coerceIn(-180.0, 180.0)
    return GeoFireUtils.getGeoHashForLocation(GeoLocation(safeLat, safeLng), GEOHASH_PRECISION)
  }

  fun maxSeatsForVehicle(vehicleType: VehicleType): Int =
    when (vehicleType) {
      VehicleType.BIKE -> 2
      VehicleType.E_RICKSHAW -> 6
      VehicleType.AUTO -> 6
      VehicleType.BOLERO -> 10
    }

  fun defaultSeatsForVehicle(vehicleType: VehicleType): Int =
    when (vehicleType) {
      VehicleType.BIKE -> 1
      VehicleType.E_RICKSHAW -> 4
      VehicleType.AUTO -> 3
      VehicleType.BOLERO -> 7
    }

  fun suggestedPerSeatFare(
    vehicleType: VehicleType,
    distanceKm: Double,
    stopCount: Int = 0,
  ): Int {
    val safeKm = distanceKm.coerceAtLeast(1.0)
    val stopFee = stopCount.coerceAtLeast(0) * VehicleType.STOPOVER_FEE_RUPEES
    val raw =
      when (vehicleType) {
        VehicleType.E_RICKSHAW,
        VehicleType.AUTO -> 2.5 * safeKm
        VehicleType.BIKE -> 4.0 * safeKm
        VehicleType.BOLERO -> 3.0 * safeKm
      }
    return (ceil(raw).toInt() + stopFee).coerceAtLeast(10)
  }

  fun downsamplePolyline(
    points: List<GeoPointData>,
    maxPoints: Int = MAX_POLYLINE_POINTS,
  ): List<RidePolylinePoint> {
    if (points.size <= 1) return emptyList()
    if (points.size <= maxPoints) {
      return points.map { RidePolylinePoint(lat = it.latitude, lng = it.longitude) }
    }
    val sampled = mutableListOf<RidePolylinePoint>()
    val lastIndex = points.lastIndex
    val step = lastIndex.toDouble() / (maxPoints - 1).toDouble()
    for (i in 0 until maxPoints) {
      val idx = (i * step).toInt().coerceIn(0, lastIndex)
      val pt = points[idx]
      sampled.add(RidePolylinePoint(lat = pt.latitude, lng = pt.longitude))
    }
    sampled[sampled.lastIndex] =
      RidePolylinePoint(lat = points.last().latitude, lng = points.last().longitude)
    return sampled
  }

  fun formatDepartureTime(timestampMillis: Long, language: AppLanguage): String {
    if (timestampMillis <= 0L) {
      return if (language == AppLanguage.HINDI) "अभी" else "Now"
    }
    val diffMins = ((timestampMillis - System.currentTimeMillis()) / 60_000L).toInt()
    if (diffMins <= 2 && diffMins >= -5) {
      return if (language == AppLanguage.HINDI) "अभी (तुरंत)" else "Now (Leaving soon)"
    }
    val locale =
      if (language == AppLanguage.HINDI) Locale.forLanguageTag("hi-IN")
      else Locale.forLanguageTag("en-IN")
    val formatter = SimpleDateFormat("dd MMM, hh:mm a", locale)
    return formatter.format(Date(timestampMillis))
  }

  fun generateRideId(): String = com.example.util.SecureRandomIds.generateRideId()

  fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a =
      sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
    val c = 2 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
    return earthRadiusKm * c
  }

  fun estimateEtaMinutes(distanceKm: Double, vehicleType: VehicleType): Int {
    if (distanceKm <= 0.15) return 1
    val avgSpeedKmPerHour =
      when (vehicleType) {
        VehicleType.E_RICKSHAW -> 20.0
        VehicleType.AUTO -> 26.0
        VehicleType.BIKE -> 32.0
        VehicleType.BOLERO -> 36.0
      }
    return ceil((distanceKm / avgSpeedKmPerHour) * 60.0).toInt().coerceIn(1, 999)
  }

  fun formatTrackingFreshness(
    updatedAtMillis: Long,
    nowMillis: Long,
    language: AppLanguage,
  ): String {
    if (updatedAtMillis <= 0L) {
      return if (language == AppLanguage.HINDI) "इंतज़ार" else "Waiting"
    }
    val ageSecs = ((nowMillis - updatedAtMillis) / 1000L).coerceAtLeast(0L)
    return when {
      ageSecs < 12L -> if (language == AppLanguage.HINDI) "अभी लाइव" else "Just now"
      ageSecs < 60L ->
        if (language == AppLanguage.HINDI) "${ageSecs} सेकंड पहले" else "${ageSecs}s ago"
      else -> {
        val mins = (ageSecs / 60L).coerceAtLeast(1L)
        if (language == AppLanguage.HINDI) "${mins} मिनट पहले" else "${mins}m ago"
      }
    }
  }
}
