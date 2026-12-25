package com.example.domain

import com.example.data.model.AppLanguage
import com.example.data.model.GeoPointData
import com.example.data.model.RideDoc
import com.example.data.model.UserBookingDoc
import com.example.data.model.VehicleType
import kotlin.math.ceil
import kotlin.math.roundToInt

data class RideBadgeSet(
  val isCheapest: Boolean = false,
  val isFastest: Boolean = false,
  val isClosest: Boolean = false,
) {
  val hasAny: Boolean get() = isCheapest || isFastest || isClosest
}

object SmartRideBadgeCalculator {
  /**
   * Assigns deterministic comparison badges across matched rides.
   * Only assigns badges when there are at least 2 rides so single results stay uncluttered.
   */
  fun computeBadges(matchedRides: List<MatchedRide>): Map<String, RideBadgeSet> {
    if (matchedRides.size < 2) return emptyMap()
    val cheapest =
      matchedRides.minWithOrNull(
        compareBy<MatchedRide> { it.ride.pricePerSeat }.thenBy { it.pickupDistanceKm }
      )?.ride?.id
    val fastest =
      matchedRides.minWithOrNull(
        compareBy<MatchedRide> { it.ride.departureTimestamp }.thenBy { it.pickupDistanceKm }
      )?.ride?.id
    val closest =
      matchedRides.minWithOrNull(
        compareBy<MatchedRide> { it.pickupDistanceKm }.thenBy { it.ride.pricePerSeat }
      )?.ride?.id

    return matchedRides.associate { matched ->
      val id = matched.ride.id
      id to
        RideBadgeSet(
          isCheapest = id == cheapest,
          isFastest = id == fastest,
          isClosest = id == closest,
        )
    }
  }
}

data class LiveArrivalEta(
  val distanceMeters: Int,
  val etaMinutes: Int,
  val isArrivingSoon: Boolean,
)

object LiveArrivalTracker {
  const val ARRIVING_SOON_RADIUS_METERS = 500
  const val ARRIVING_SOON_MINUTES = 2
  private const val ROAD_WINDING_FACTOR = 1.22

  fun averageSpeedKmh(vehicleType: VehicleType): Double =
    when (vehicleType) {
      VehicleType.E_RICKSHAW -> 20.0
      VehicleType.AUTO -> 26.0
      VehicleType.BIKE -> 30.0
      VehicleType.BOLERO -> 34.0
    }

  fun estimateArrival(
    driverLat: Double,
    driverLng: Double,
    riderLat: Double,
    riderLng: Double,
    vehicleType: VehicleType,
  ): LiveArrivalEta {
    val straightKm = RideMatcherAlgorithm.haversineKm(driverLat, driverLng, riderLat, riderLng)
    val roadKm = (straightKm * ROAD_WINDING_FACTOR).coerceAtLeast(0.0)
    val distanceMeters = (roadKm * 1000.0).roundToInt()
    val speedKmh = averageSpeedKmh(vehicleType)
    val etaMins =
      if (distanceMeters <= 80) 0
      else ceil((roadKm / speedKmh) * 60.0).toInt().coerceAtLeast(1)
    val arrivingSoon =
      distanceMeters <= ARRIVING_SOON_RADIUS_METERS || etaMins <= ARRIVING_SOON_MINUTES
    return LiveArrivalEta(
      distanceMeters = distanceMeters,
      etaMinutes = etaMins,
      isArrivingSoon = arrivingSoon,
    )
  }

  fun formatDistance(distanceMeters: Int): String =
    if (distanceMeters < 1000) "$distanceMeters m"
    else "${"%.1f".format(distanceMeters / 1000.0)} km"
}

data class PickupNotePreset(
  val id: String,
  val hindi: String,
  val english: String,
) {
  fun label(language: AppLanguage): String =
    if (language == AppLanguage.HINDI) hindi else english
}

object PickupNotePresets {
  val items: List<PickupNotePreset> =
    listOf(
      PickupNotePreset("main_gate", "मुख्य गेट", "Main Gate"),
      PickupNotePreset("petrol_pump", "पेट्रोल पंप के पास", "Near Petrol Pump"),
      PickupNotePreset("waiting_road", "सड़क पर इंतज़ार", "Waiting on Road"),
      PickupNotePreset("call_arrival", "पहुंचने पर कॉल करें", "Call on Arrival"),
    )
}

object TripShareFormatter {
  fun formatTripSummary(
    booking: UserBookingDoc,
    trackedRide: RideDoc?,
    language: AppLanguage,
    arrivalEta: LiveArrivalEta? = null,
  ): String {
    val liveLat = trackedRide?.driverLiveLat
    val liveLng = trackedRide?.driverLiveLng
    val hasLiveCoords =
      liveLat != null && liveLng != null && (liveLat != 0.0 || liveLng != 0.0)
    val mapLink =
      if (hasLiveCoords) {
        val lat = "%.5f".format(liveLat)
        val lng = "%.5f".format(liveLng)
        "https://www.openstreetmap.org/?mlat=$lat&mlon=$lng#map=16/$lat/$lng"
      } else {
        null
      }

    val lines = mutableListOf<String>()
    if (language == AppLanguage.HINDI) {
      lines += "Desiride यात्रा विवरण"
      lines += "रूट: ${booking.fromName} → ${booking.toName}"
      lines += "ड्राइवर: ${booking.driverName} (${booking.driverPhone})"
      lines += "वाहन: ${booking.vehicleNumber}"
      lines += "सीटें: ${booking.seatsBooked} • किराया: ₹${booking.totalFare}"
      if (arrivalEta != null) {
        val dist = LiveArrivalTracker.formatDistance(arrivalEta.distanceMeters)
        lines +=
          if (arrivalEta.etaMinutes == 0) "स्थिति: ड्राइवर पहुंच चुके हैं ($dist)"
          else "स्थिति: लगभग ${arrivalEta.etaMinutes} मिनट में पहुंच रहे हैं ($dist)"
      }
      if (mapLink != null) {
        lines += "लाइव मैप: $mapLink"
      }
    } else {
      lines += "Desiride Trip Details"
      lines += "Route: ${booking.fromName} → ${booking.toName}"
      lines += "Driver: ${booking.driverName} (${booking.driverPhone})"
      lines += "Vehicle: ${booking.vehicleNumber}"
      lines += "Seats: ${booking.seatsBooked} • Fare: ₹${booking.totalFare}"
      if (arrivalEta != null) {
        val dist = LiveArrivalTracker.formatDistance(arrivalEta.distanceMeters)
        lines +=
          if (arrivalEta.etaMinutes == 0) "Status: Driver has arrived ($dist)"
          else "Status: Arriving in ~${arrivalEta.etaMinutes} min ($dist)"
      }
      if (mapLink != null) {
        lines += "Live Map: $mapLink"
      }
    }
    return lines.joinToString("\n")
  }
}

fun RideDoc.liveDriverGeoPoint(): GeoPointData? {
  val lat = driverLiveLat ?: return null
  val lng = driverLiveLng ?: return null
  if (lat == 0.0 && lng == 0.0) return null
  return GeoPointData(lat, lng)
}
