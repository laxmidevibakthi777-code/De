package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ElectricRickshaw
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppLanguage {
  HINDI,
  ENGLISH,
}

data class GeoPointData(
  val latitude: Double,
  val longitude: Double,
)

data class PlaceLocation(
  val id: String = "",
  val name: String,
  val nameHindi: String = name,
  val locality: String = "",
  val district: String = "",
  val state: String = "",
  val latitude: Double,
  val longitude: Double,
  val isCurrentGps: Boolean = false,
) {
  fun displayName(language: AppLanguage): String =
    when (language) {
      AppLanguage.HINDI -> nameHindi.ifBlank { name }
      AppLanguage.ENGLISH -> name
    }

  fun formattedSubtitle(): String {
    val parts = listOf(locality, district, state).map { it.trim() }.filter { it.isNotBlank() }
    val distinctParts = mutableListOf<String>()
    for (part in parts) {
      if (!part.equals(name, ignoreCase = true) && distinctParts.none { it.equals(part, ignoreCase = true) }) {
        distinctParts.add(part)
      }
    }
    return distinctParts.joinToString(", ").ifBlank { "India" }
  }

  fun cityDistrictBadge(): String =
    listOf(district.ifBlank { locality }, state)
      .filter { it.isNotBlank() }
      .distinct()
      .joinToString(", ")
      .ifBlank { "India" }
}

enum class VehicleType(
  val englishLabel: String,
  val hindiLabel: String,
  val bilingualLabel: String,
  val icon: ImageVector,
) {
  E_RICKSHAW(
    englishLabel = "E-Rickshaw",
    hindiLabel = "टोटो",
    bilingualLabel = "E-Rickshaw / टोटो",
    icon = Icons.Rounded.ElectricRickshaw,
  ),
  AUTO(
    englishLabel = "Auto",
    hindiLabel = "ऑटो",
    bilingualLabel = "Auto / ऑटो",
    icon = Icons.Rounded.LocalTaxi,
  ),
  BIKE(
    englishLabel = "Bike",
    hindiLabel = "बाइक",
    bilingualLabel = "Bike / बाइक",
    icon = Icons.Rounded.TwoWheeler,
  ),
  BOLERO(
    englishLabel = "Car / Bolero",
    hindiLabel = "बोलेरो / कार",
    bilingualLabel = "Car / बोलेरो",
    icon = Icons.Rounded.DirectionsCar,
  );

  fun label(language: AppLanguage): String =
    when (language) {
      AppLanguage.HINDI -> "$hindiLabel ($englishLabel)"
      AppLanguage.ENGLISH -> "$englishLabel ($hindiLabel)"
    }

  fun shortChipLabel(language: AppLanguage): String =
    when (language) {
      AppLanguage.HINDI -> hindiLabel
      AppLanguage.ENGLISH -> englishLabel
    }

  fun estimateFareRupees(distanceKm: Double, stopCount: Int = 0): Int {
    val safeKm = distanceKm.coerceAtLeast(1.0)
    val stopFee = stopCount.coerceAtLeast(0) * STOPOVER_FEE_RUPEES
    val raw =
      when (this) {
        E_RICKSHAW -> 5.0 + 2.5 * safeKm
        AUTO -> 5.0 + 2.5 * safeKm
        BIKE -> 4.0 * safeKm
        BOLERO -> 3.0 * safeKm
      }
    return (kotlin.math.ceil(raw).toInt() + stopFee).coerceAtLeast(10)
  }

  companion object {
    const val STOPOVER_FEE_RUPEES = 5
  }
}

data class RidePost(
  val id: String,
  val driverName: String,
  val driverVillage: String,
  val isVerified: Boolean,
  val vehicleType: VehicleType,
  val vehicleNumber: String,
  val pickupLocation: PlaceLocation,
  val dropLocation: PlaceLocation,
  val intermediateStops: List<PlaceLocation> = emptyList(),
  val departureTime: String,
  val pricePerSeat: Int,
  val totalSeats: Int,
  val availableSeats: Int,
  val driverPhone: String,
  val driverSelfieBase64: String = "",
  val driverNameHindi: String = driverName,
  val driverVillageHindi: String = driverVillage,
  val departureTimeHindi: String = departureTime,
  val driverUserId: String = "",
  val landmarkNote: String = "",
  val departureTimestamp: Long = 0L,
  val routePolylinePoints: List<GeoPointData> = emptyList(),
  val driverLiveLat: Double? = null,
  val driverLiveLng: Double? = null,
  val driverLiveUpdatedAt: Long = 0L,
  val driverSpeedKmh: Double? = null,
  val isInProgress: Boolean = false,
) {
  fun displayDriverName(language: AppLanguage): String =
    when (language) {
      AppLanguage.HINDI -> driverNameHindi
      AppLanguage.ENGLISH -> driverName
    }

  fun displayDriverVillage(language: AppLanguage): String =
    when (language) {
      AppLanguage.HINDI -> driverVillageHindi
      AppLanguage.ENGLISH -> driverVillage
    }

  fun displayDepartureTime(language: AppLanguage): String =
    when (language) {
      AppLanguage.HINDI -> departureTimeHindi
      AppLanguage.ENGLISH -> departureTime
    }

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

  fun allRoutePoints(): List<PlaceLocation> =
    listOf(pickupLocation) + intermediateStops + listOf(dropLocation)
}

enum class SearchFieldTarget {
  PICKUP,
  DROP,
  VIA_STOP,
}

data class RouteEstimate(
  val polylinePoints: List<GeoPointData>,
  val distanceKm: Double,
  val durationMinutes: Int,
  val isOfflineFallback: Boolean = false,
  val stopCount: Int = 0,
) {
  fun stopoverFeeRupees(): Int = stopCount.coerceAtLeast(0) * VehicleType.STOPOVER_FEE_RUPEES

  fun fareFor(vehicleType: VehicleType): Int =
    vehicleType.estimateFareRupees(distanceKm = distanceKm, stopCount = stopCount)
}
