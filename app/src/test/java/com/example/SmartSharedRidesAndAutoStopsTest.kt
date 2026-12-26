package com.example

import com.example.data.model.AppLanguage
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RidePost
import com.example.data.model.VehicleType
import com.example.data.remote.GeocodingGateway
import com.example.domain.RideMatcherAlgorithm
import com.example.domain.RouteStopDiscoveryService
import com.example.domain.SmartMatchEngine
import com.example.ui.state.localizedCopy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartSharedRidesAndAutoStopsTest {

  private val madhubani = PlaceLocation("p_mdb", "Madhubani Station", "मधुबनी स्टेशन", latitude = 26.3483, longitude = 86.0712)
  private val rahika = PlaceLocation("p_rhk", "Rahika", "रहिका", latitude = 26.3510, longitude = 86.0150)
  private val kalikapur = PlaceLocation("p_klk", "Kalikapur", "कालिकापुर", latitude = 26.3525, longitude = 85.9700)
  private val benipatti = PlaceLocation("p_bnp", "Benipatti", "बेनीपट्टी", latitude = 26.4470, longitude = 85.9010)

  private val corridorPolyline =
    listOf(
      GeoPointData(madhubani.latitude, madhubani.longitude),
      GeoPointData(rahika.latitude, rahika.longitude),
      GeoPointData(kalikapur.latitude, kalikapur.longitude),
      GeoPointData(benipatti.latitude, benipatti.longitude),
    )

  @Test
  fun autoStopDiscoveryFindsDeduplicatesAndOrdersIntermediateStops() = runTest {
    val fakeGeocoder =
      object : GeocodingGateway {
        override suspend fun searchIndiaPlaces(
          query: String,
          biasLat: Double,
          biasLon: Double,
        ): List<PlaceLocation> = emptyList()

        override suspend fun reverseGeocode(latitude: Double, longitude: Double): PlaceLocation {
          return when {
            longitude > 86.05 -> madhubani // duplicate of start -> must be excluded
            longitude > 86.00 -> rahika
            longitude > 85.94 -> kalikapur
            else -> benipatti // duplicate of end -> must be excluded
          }
        }
      }

    val stops =
      RouteStopDiscoveryService.discoverStopsAlongRoute(
        pickup = madhubani,
        drop = benipatti,
        polylinePoints = corridorPolyline,
        totalDistanceKm = 24.0,
        geocodingGateway = fakeGeocoder,
        localHubCandidates = listOf(kalikapur),
      )

    assertEquals(listOf("Rahika", "Kalikapur"), stops.map { it.name })
  }

  @Test
  fun autoStopDiscoveryMergesManualAndAutoStopsWithoutDuplicates() {
    val extraStop = PlaceLocation("p_extra", "Bishfi Chowk", "बिस्फी चौक", latitude = 26.4010, longitude = 85.9350)
    val merged =
      RouteStopDiscoveryService.mergeManualAndAutoStops(
        pickup = madhubani,
        drop = benipatti,
        polylinePoints = corridorPolyline,
        manualStops = listOf(extraStop),
        autoDetectedStops = listOf(rahika, kalikapur, extraStop),
      )
    assertEquals(listOf("Rahika", "Kalikapur", "Bishfi Chowk"), merged.map { it.name })
  }

  @Test
  fun smartMatchEngineRanksCloseMovingExactCorridorDriverFirstWithoutStarRatings() {
    val nowMs = 1_000_000L
    val bestRide =
      RidePost(
        id = "ride_best",
        driverName = "Suresh Live",
        driverVillage = "Madhubani",
        isVerified = true,
        vehicleType = VehicleType.AUTO,
        vehicleNumber = "BR32AA1111",
        pickupLocation = madhubani,
        dropLocation = benipatti,
        intermediateStops = listOf(rahika, kalikapur),
        routePolylinePoints = corridorPolyline,
        departureTime = "Now",
        pricePerSeat = 30,
        totalSeats = 6,
        availableSeats = 4,
        driverPhone = "+919900000001",
        driverLiveLat = rahika.latitude,
        driverLiveLng = rahika.longitude,
        driverLiveUpdatedAt = nowMs - 15_000L, // fresh 15s ago
        driverSpeedKmh = 28.0, // moving live
        isInProgress = true,
      )
    val slowerFartherRide =
      RidePost(
        id = "ride_far",
        driverName = "Delayed Stand",
        driverVillage = "Benipatti",
        isVerified = false,
        vehicleType = VehicleType.E_RICKSHAW,
        vehicleNumber = "BR32BB2222",
        pickupLocation = PlaceLocation("p_alt", "Alt Stand", "स्टैंड", latitude = 26.3650, longitude = 86.0500),
        dropLocation = benipatti,
        intermediateStops = listOf(kalikapur),
        departureTime = "Later",
        pricePerSeat = 55,
        totalSeats = 4,
        availableSeats = 1,
        driverPhone = "+919900000002",
        departureTimestamp = nowMs + 60 * 60_000L,
      )

    val matched =
      RideMatcherAlgorithm.matchAndRankRides(
        rides = listOf(slowerFartherRide, bestRide),
        pickupFilter = rahika,
        dropFilter = kalikapur,
        userReferencePoint = GeoPointData(rahika.latitude, rahika.longitude),
      )

    val ranked =
      SmartMatchEngine.rankRides(
        matchedRides = matched,
        riderPickup = rahika,
        riderDrop = kalikapur,
        riderReferencePoint = GeoPointData(rahika.latitude, rahika.longitude),
        language = AppLanguage.ENGLISH,
        nowMs = nowMs,
      )

    assertEquals(2, ranked.size)
    assertEquals("ride_best", ranked.first().ride.id)
    assertTrue(ranked.first().isBestMatch)
    assertFalse(ranked[1].isBestMatch)
    assertTrue(ranked.first().score > ranked[1].score)
    assertTrue(ranked.first().isMovingNow)
    assertEquals("Rahika → Kalikapur", ranked.first().matchedSegmentLabel)
  }

  @Test
  fun startTripConfirmationKeepsRemainingSeatsOpenInBothLanguages() {
    val enBody = localizedCopy(AppLanguage.ENGLISH).startTripConfirmBody(6)
    val hiBody = localizedCopy(AppLanguage.HINDI).startTripConfirmBody(6)

    assertFalse("English dialog must never say seats are locked", enBody.contains("lock", ignoreCase = true))
    assertTrue(enBody.contains("stay open", ignoreCase = true))
    assertTrue(hiBody.contains("खुली रहेंगी"))
  }
}
