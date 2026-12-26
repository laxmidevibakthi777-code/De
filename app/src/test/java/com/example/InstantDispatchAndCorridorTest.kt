package com.example

import com.example.data.model.AppLanguage
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RidePost
import com.example.data.model.RideRequestDoc
import com.example.data.model.RideRequestStatus
import com.example.data.model.VehicleType
import com.example.domain.RideMatcherAlgorithm
import com.example.util.MapsNavigationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstantDispatchAndCorridorTest {

  // Approximate real corridor coordinates in Madhubani region (westward progression)
  private val madhubani = PlaceLocation("p_mdb", "Madhubani Station", "मधुबनी स्टेशन", latitude = 26.3483, longitude = 86.0712)
  private val rahika = PlaceLocation("p_rhk", "Rahika", "रहिका", latitude = 26.3510, longitude = 86.0150)
  private val kalikapur = PlaceLocation("p_klk", "Kalikapur", "कालिकापुर", latitude = 26.3525, longitude = 85.9700)
  private val benipatti = PlaceLocation("p_bnp", "Benipatti", "बेनीपट्टी", latitude = 26.4470, longitude = 85.9010)
  private val farOffTown = PlaceLocation("p_far", "Jhanjharpur", "झंझारपुर", latitude = 26.2650, longitude = 86.2800)

  private fun corridorRide(
    id: String = "ride_corridor",
    availableSeats: Int = 4,
    vehicleType: VehicleType = VehicleType.AUTO,
    driverUserId: String = "driver_1",
  ): RidePost =
    RidePost(
      id = id,
      driverName = "Ramesh Auto",
      driverVillage = "Madhubani",
      isVerified = true,
      vehicleType = vehicleType,
      vehicleNumber = "BR32AB1234",
      pickupLocation = madhubani,
      dropLocation = benipatti,
      intermediateStops = listOf(rahika, kalikapur),
      departureTime = "Now",
      pricePerSeat = 35,
      totalSeats = 6,
      availableSeats = availableSeats,
      driverPhone = "+919900112233",
      driverUserId = driverUserId,
    )

  private fun sampleRequest(
    id: String,
    from: PlaceLocation,
    to: PlaceLocation,
    passengerUserId: String = "rider_1",
    vehiclePreference: String = "ANY",
    seatsRequested: Int = 1,
    status: String = RideRequestStatus.SEARCHING.value,
    expiresAtMs: Long = 10_000L,
    estimatedFare: Int = 40,
  ): RideRequestDoc =
    RideRequestDoc(
      requestId = id,
      bookingId = "bk_$id",
      passengerUserId = passengerUserId,
      passengerName = "Rider $id",
      passengerPhone = "+919876543210",
      fromName = from.name,
      fromLat = from.latitude,
      fromLng = from.longitude,
      toName = to.name,
      toLat = to.latitude,
      toLng = to.longitude,
      vehiclePreference = vehiclePreference,
      seatsRequested = seatsRequested,
      estimatedFare = estimatedFare,
      status = status,
      expiresAtMs = expiresAtMs,
    )

  @Test
  fun riderSearchMatchesIntermediateSmallStopsForwardOnly() {
    val ride = corridorRide()

    val forwardMatches =
      RideMatcherAlgorithm.matchAndRankRides(
        rides = listOf(ride),
        pickupFilter = rahika,
        dropFilter = kalikapur,
        userReferencePoint = GeoPointData(rahika.latitude, rahika.longitude),
      )

    assertEquals(1, forwardMatches.size)
    assertTrue(forwardMatches.first().matchedAlongRoute)
    assertNotNull(forwardMatches.first().formattedRouteMatchBadge(AppLanguage.ENGLISH))
    assertNotNull(forwardMatches.first().formattedRouteMatchBadge(AppLanguage.HINDI))

    val reverseMatches =
      RideMatcherAlgorithm.matchAndRankRides(
        rides = listOf(ride),
        pickupFilter = kalikapur,
        dropFilter = rahika,
        userReferencePoint = GeoPointData(kalikapur.latitude, kalikapur.longitude),
      )

    assertTrue("Reverse direction along route must not match", reverseMatches.isEmpty())
  }

  @Test
  fun activeRideDriverRadarMatchesForwardCorridorAndEnforcesSeats() {
    val ride = corridorRide(availableSeats = 2)
    val nowMs = 1_000L

    val matchingBetweenStops = sampleRequest("req_mid", rahika, kalikapur, seatsRequested = 2)
    val reverseDirection = sampleRequest("req_rev", benipatti, madhubani, seatsRequested = 1)
    val offRoute = sampleRequest("req_off", madhubani, farOffTown, seatsRequested = 1)
    val tooManySeats = sampleRequest("req_big", rahika, benipatti, seatsRequested = 3)
    val selfReq = sampleRequest("req_self", rahika, kalikapur, passengerUserId = "driver_1")

    val matches =
      RideMatcherAlgorithm.matchRequestsForDriver(
        requests = listOf(matchingBetweenStops, reverseDirection, offRoute, tooManySeats, selfReq),
        driverUserId = "driver_1",
        driverLocation = GeoPointData(madhubani.latitude, madhubani.longitude),
        activeRide = ride,
        vehicleType = VehicleType.AUTO,
        nowMs = nowMs,
      )

    assertEquals(listOf("req_mid"), matches.map { it.request.requestId })
    assertTrue(matches.first().isOnActiveRoute)
    assertNotNull(matches.first().formattedCorridorBadge(AppLanguage.ENGLISH))

    val fullRideMatches =
      RideMatcherAlgorithm.matchRequestsForDriver(
        requests = listOf(matchingBetweenStops),
        driverUserId = "driver_1",
        driverLocation = GeoPointData(madhubani.latitude, madhubani.longitude),
        activeRide = corridorRide(availableSeats = 0),
        vehicleType = VehicleType.AUTO,
        nowMs = nowMs,
      )
    assertTrue("Full auto must receive no incoming requests", fullRideMatches.isEmpty())
  }

  @Test
  fun idleDriverRadarFiltersByRadiusVehicleSkipAndExpiry() {
    val nowMs = 5_000L
    val nearAny = sampleRequest("req_near", rahika, kalikapur, vehiclePreference = "ANY", expiresAtMs = 9_000L)
    val nearAuto = sampleRequest("req_auto", madhubani, rahika, vehiclePreference = "AUTO", expiresAtMs = 9_000L)
    val nearBikeOnly = sampleRequest("req_bike", madhubani, rahika, vehiclePreference = "BIKE", expiresAtMs = 9_000L)
    val skipped = sampleRequest("req_skip", madhubani, rahika, expiresAtMs = 9_000L)
    val expired = sampleRequest("req_exp", madhubani, rahika, expiresAtMs = 4_000L)
    val tooFar = sampleRequest("req_far", farOffTown, madhubani, expiresAtMs = 9_000L)

    val matches =
      RideMatcherAlgorithm.matchRequestsForDriver(
        requests = listOf(nearAny, nearAuto, nearBikeOnly, skipped, expired, tooFar),
        driverUserId = "driver_idle",
        driverLocation = GeoPointData(madhubani.latitude, madhubani.longitude),
        activeRide = null,
        vehicleType = VehicleType.AUTO,
        skippedRequestIds = setOf("req_skip"),
        maxIdlePickupRadiusKm = 15.0,
        nowMs = nowMs,
      )

    assertEquals(listOf("req_auto", "req_near"), matches.map { it.request.requestId })
    assertFalse(matches.first().isOnActiveRoute)
    assertNull(matches.first().formattedCorridorBadge(AppLanguage.ENGLISH))
  }

  @Test
  fun mapsNavigationHelperBuildsTurnByTurnAndOverviewUris() {
    val autoNav = MapsNavigationHelper.buildTurnByTurnUri(26.3483, 86.0712, VehicleType.AUTO)
    assertEquals("google.navigation:q=26.348300,86.071200&mode=d", autoNav)

    val bikeNav = MapsNavigationHelper.buildTurnByTurnUri(26.3483, 86.0712, VehicleType.BIKE)
    assertEquals("google.navigation:q=26.348300,86.071200&mode=l", bikeNav)

    val webUrl =
      MapsNavigationHelper.buildDirectionsWebUrl(
        destLat = 26.4470,
        destLng = 85.9010,
        originLat = 26.3483,
        originLng = 86.0712,
        vehicleType = VehicleType.BIKE,
      )
    assertTrue(webUrl.contains("https://www.google.com/maps/dir/?api=1"))
    assertTrue(webUrl.contains("origin=26.348300,86.071200"))
    assertTrue(webUrl.contains("destination=26.447000,85.901000"))
    assertTrue(webUrl.contains("travelmode=two-wheeler"))

    val geoUri = MapsNavigationHelper.buildGeoFallbackUri(26.3483, 86.0712, "Madhubani Station")
    assertTrue(geoUri.startsWith("geo:26.348300,86.071200?q=26.348300,86.071200("))

    val overviewUrl = MapsNavigationHelper.buildRouteOverviewUrl(corridorRide())
    assertTrue(overviewUrl.contains("waypoints="))
    assertTrue(overviewUrl.contains("travelmode=driving"))
  }
}
