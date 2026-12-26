package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.RidePost
import com.example.data.model.VehicleType
import java.net.URLEncoder

/**
 * Play-Policy compliant Google Maps turn-by-turn navigation & route overview launcher.
 * Builds direct navigation links using standard Android Intents without overlays.
 */
object MapsNavigationHelper {
  private const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"

  fun travelModeCode(vehicleType: VehicleType?): String =
    when (vehicleType) {
      VehicleType.BIKE -> "l" // two-wheeler mode in google.navigation
      else -> "d"
    }

  fun webTravelMode(vehicleType: VehicleType?): String =
    when (vehicleType) {
      VehicleType.BIKE -> "two-wheeler"
      else -> "driving"
    }

  fun buildTurnByTurnUri(
    lat: Double,
    lng: Double,
    vehicleType: VehicleType? = null,
  ): String {
    val mode = travelModeCode(vehicleType)
    return "google.navigation:q=${formatCoord(lat)},${formatCoord(lng)}&mode=$mode"
  }

  fun buildDirectionsWebUrl(
    destLat: Double,
    destLng: Double,
    originLat: Double? = null,
    originLng: Double? = null,
    vehicleType: VehicleType? = null,
  ): String {
    val dest = "${formatCoord(destLat)},${formatCoord(destLng)}"
    val mode = webTravelMode(vehicleType)
    val originPart =
      if (originLat != null && originLng != null) {
        "&origin=${formatCoord(originLat)},${formatCoord(originLng)}"
      } else {
        ""
      }
    return "https://www.google.com/maps/dir/?api=1$originPart&destination=$dest&travelmode=$mode"
  }

  fun buildGeoFallbackUri(
    lat: Double,
    lng: Double,
    label: String,
  ): String {
    val encodedLabel = URLEncoder.encode(label.ifBlank { "Location" }, "UTF-8")
    return "geo:${formatCoord(lat)},${formatCoord(lng)}?q=${formatCoord(lat)},${formatCoord(lng)}($encodedLabel)"
  }

  fun buildRouteOverviewUrl(ride: RidePost): String {
    val origin = "${formatCoord(ride.pickupLocation.latitude)},${formatCoord(ride.pickupLocation.longitude)}"
    val dest = "${formatCoord(ride.dropLocation.latitude)},${formatCoord(ride.dropLocation.longitude)}"
    val mode = webTravelMode(ride.vehicleType)
    val waypoints =
      ride.intermediateStops
        .take(6)
        .joinToString("|") { "${formatCoord(it.latitude)},${formatCoord(it.longitude)}" }
    val waypointPart =
      if (waypoints.isNotBlank()) {
        "&waypoints=${URLEncoder.encode(waypoints, "UTF-8")}"
      } else {
        ""
      }
    return "https://www.google.com/maps/dir/?api=1&origin=$origin&destination=$dest$waypointPart&travelmode=$mode"
  }

  fun openTurnByTurnNavigation(
    context: Context,
    lat: Double,
    lng: Double,
    label: String,
    vehicleType: VehicleType? = null,
  ): Boolean {
    // 1. Direct Google Maps turn-by-turn navigation
    val navUri = Uri.parse(buildTurnByTurnUri(lat = lat, lng = lng, vehicleType = vehicleType))
    val navIntent =
      Intent(Intent.ACTION_VIEW, navUri).apply {
        setPackage(GOOGLE_MAPS_PACKAGE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    if (tryStartActivity(context, navIntent)) return true

    // 2. Google Maps web directions fallback (opens Maps app or browser cleanly)
    val webUri = Uri.parse(buildDirectionsWebUrl(destLat = lat, destLng = lng, vehicleType = vehicleType))
    val webIntent =
      Intent(Intent.ACTION_VIEW, webUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    if (tryStartActivity(context, webIntent)) return true

    // 3. Generic geo: fallback
    val geoUri = Uri.parse(buildGeoFallbackUri(lat = lat, lng = lng, label = label))
    val geoIntent =
      Intent(Intent.ACTION_VIEW, geoUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return tryStartActivity(context, geoIntent)
  }

  fun openRouteOverview(
    context: Context,
    ride: RidePost,
  ): Boolean {
    val url = buildRouteOverviewUrl(ride)
    val mapsIntent =
      Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        setPackage(GOOGLE_MAPS_PACKAGE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    if (tryStartActivity(context, mapsIntent)) return true

    val browserIntent =
      Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return tryStartActivity(context, browserIntent)
  }

  private fun tryStartActivity(context: Context, intent: Intent): Boolean =
    try {
      context.startActivity(intent)
      true
    } catch (_: ActivityNotFoundException) {
      false
    } catch (_: Exception) {
      false
    }

  private fun formatCoord(value: Double): String = "%.6f".format(java.util.Locale.US, value)
}
