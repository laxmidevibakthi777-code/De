package com.example

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RidePost
import com.example.data.model.SearchFieldTarget
import com.example.data.model.VehicleType
import com.example.data.remote.GeocodingGateway
import com.example.data.remote.GeocodingService
import com.example.data.remote.OsrmRoutingService
import com.example.data.remote.PanIndiaPlacesDirectory
import com.example.domain.RideMatcherAlgorithm
import com.example.ui.viewmodel.GpsErrorType
import com.example.ui.viewmodel.MainViewModel
import com.example.util.LocationFetchResult
import com.example.util.LocationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PanIndiaGeoServicesTest {

  @Test
  fun `Photon parser filters for India countrycode IN and extracts locality, district, state`() {
    val sampleJson =
      """
      {
        "type": "FeatureCollection",
        "features": [
          {
            "type": "Feature",
            "geometry": { "type": "Coordinates", "coordinates": [86.0717, 26.3537] },
            "properties": {
              "osm_id": 1001,
              "name": "Madhubani Railway Station",
              "locality": "Station Road",
              "county": "Madhubani",
              "state": "Bihar",
              "countrycode": "IN",
              "country": "India"
            }
          },
          {
            "type": "Feature",
            "geometry": { "type": "Point", "coordinates": [85.3240, 27.7172] },
            "properties": {
              "osm_id": 2002,
              "name": "Kathmandu Durbar",
              "county": "Kathmandu",
              "countrycode": "NP",
              "country": "Nepal"
            }
          }
        ]
      }
      """.trimIndent()

    val parsed = GeocodingService.parsePhotonFeatureCollection(sampleJson)
    assertEquals(1, parsed.size)
    assertEquals("Madhubani Railway Station", parsed.first().name)
    assertEquals("Station Road, Madhubani, Bihar", parsed.first().formattedSubtitle())
  }

  @Test
  fun `OSRM parser extracts road polyline distance and duration and computes dynamic shared fares`() {
    val osrmJson =
      """
      {
        "code": "Ok",
        "routes": [
          {
            "distance": 12000.0,
            "duration": 1680.0,
            "geometry": {
              "type": "LineString",
              "coordinates": [
                [86.0717, 26.3537],
                [86.0400, 26.3650],
                [86.0124, 26.3792]
              ]
            }
          }
        ]
      }
      """.trimIndent()

    val estimate = OsrmRoutingService.parseOsrmRouteJson(osrmJson)
    assertNotNull(estimate)
    assertEquals(12.0, estimate!!.distanceKm, 0.01)
    assertEquals(28, estimate.durationMinutes)
    assertEquals(3, estimate.polylinePoints.size)
    // E-Rickshaw / Auto = 5 + 2.5*12 = 35, Bike = 4*12 = 48, Bolero = 3*12 = 36
    assertEquals(35, estimate.fareFor(VehicleType.AUTO))
    assertEquals(35, estimate.fareFor(VehicleType.AUTO))
    assertEquals(48, estimate.fareFor(VehicleType.BIKE))
    assertEquals(35, estimate.fareFor(VehicleType.AUTO))
  }

  @Test
  fun `RideMatcherAlgorithm matches 3km corridor in forward direction and ranks Verified, Proximity, Fare`() {
    val pickup = PanIndiaPlacesDirectory.madhubaniRailwayStation
    // Near Rahika (~0.4 km from Rahika stop along Madhubani -> Benipatti route)
    val dropNearCorridor =
      PlaceLocation(
        id = "near_rahika",
        name = "Rahika Bazaar",
        district = "Madhubani",
        state = "Bihar",
        latitude = 26.3801,
        longitude = 86.0131,
      )

    val rides =
      listOf(
        RidePost(
          id = "unverified_close_cheap",
          driverName = "Unverified Driver",
          driverVillage = "Station",
          isVerified = false,
          vehicleType = VehicleType.AUTO,
          vehicleNumber = "BR-32 AA 0001",
          pickupLocation = pickup,
          dropLocation = PanIndiaPlacesDirectory.benipatti,
          intermediateStops = listOf(PanIndiaPlacesDirectory.rahika),
          departureTime = "09:00 AM",
          pricePerSeat = 20,
          totalSeats = 3,
          availableSeats = 2,
          driverPhone = "+919800000001",
        ),
        RidePost(
          id = "verified_slightly_further",
          driverName = "Verified Further",
          driverVillage = "Station",
          isVerified = true,
          vehicleType = VehicleType.AUTO,
          vehicleNumber = "BR-32 ER 1111",
          pickupLocation = pickup.copy(latitude = pickup.latitude + 0.008),
          dropLocation = PanIndiaPlacesDirectory.benipatti,
          intermediateStops = listOf(PanIndiaPlacesDirectory.rahika),
          departureTime = "09:05 AM",
          pricePerSeat = 30,
          totalSeats = 4,
          availableSeats = 2,
          driverPhone = "+919800000002",
        ),
        RidePost(
          id = "verified_closest_higher_fare",
          driverName = "Verified Closest Higher",
          driverVillage = "Station",
          isVerified = true,
          vehicleType = VehicleType.AUTO,
          vehicleNumber = "BR-32 PA 2222",
          pickupLocation = pickup,
          dropLocation = PanIndiaPlacesDirectory.benipatti,
          intermediateStops = listOf(PanIndiaPlacesDirectory.rahika),
          departureTime = "09:10 AM",
          pricePerSeat = 55,
          totalSeats = 3,
          availableSeats = 2,
          driverPhone = "+919800000003",
        ),
        RidePost(
          id = "verified_closest_lower_fare",
          driverName = "Verified Closest Lower",
          driverVillage = "Station",
          isVerified = true,
          vehicleType = VehicleType.AUTO,
          vehicleNumber = "BR-32 ER 3333",
          pickupLocation = pickup,
          dropLocation = PanIndiaPlacesDirectory.benipatti,
          intermediateStops = listOf(PanIndiaPlacesDirectory.rahika),
          departureTime = "09:15 AM",
          pricePerSeat = 35,
          totalSeats = 4,
          availableSeats = 2,
          driverPhone = "+919800000004",
        ),
      )

    val ranked =
      RideMatcherAlgorithm.matchAndRankRides(
        rides = rides,
        pickupFilter = pickup,
        dropFilter = dropNearCorridor,
        userReferencePoint = GeoPointData(pickup.latitude, pickup.longitude),
      )

    assertEquals(4, ranked.size)
    // Priority: (1) Verified Driver, (2) Proximity to Pickup, (3) Lowest fare
    assertEquals("verified_closest_lower_fare", ranked[0].ride.id)
    assertEquals("verified_closest_higher_fare", ranked[1].ride.id)
    assertEquals("verified_slightly_further", ranked[2].ride.id)
    assertEquals("unverified_close_cheap", ranked[3].ride.id)
  }

  @Test
  fun `Pan-India Delhi NCR corridor matches Connaught Place to Anand Vihar intermediate stop`() {
    val sampleRides = TestRideFixtures.rides()
    val matched =
      RideMatcherAlgorithm.matchAndRankRides(
        rides = sampleRides,
        pickupFilter = PanIndiaPlacesDirectory.connaughtPlaceDelhi,
        dropFilter = PanIndiaPlacesDirectory.anandViharDelhi,
        userReferencePoint = GeoPointData(28.6315, 77.2167),
      )

    assertEquals(1, matched.size)
    assertEquals("ride_del_01", matched.first().ride.id)
    assertEquals("DL-01 AB 4321", matched.first().ride.vehicleNumber)
  }

  @Test
  fun `LocationHelper rejects invalid coordinates and stale or inaccurate cached fixes`() {
    assertFalse(LocationHelper.isValidCoordinate(0.0, 0.0))
    assertFalse(LocationHelper.isValidCoordinate(Double.NaN, 86.0))
    assertFalse(LocationHelper.isValidCoordinate(95.0, 86.0))
    assertTrue(LocationHelper.isValidCoordinate(28.6315, 77.2167))

    // Reject stale fix (3 minutes old when max is 2 minutes)
    assertFalse(LocationHelper.isUsableLocation(ageMillis = 180_000L, accuracyMeters = 15f, maxAgeMs = 120_000L, maxAccuracyMeters = 250f))
    // Reject inaccurate tower/IP fix (1800m when fine max is 250m)
    assertFalse(LocationHelper.isUsableLocation(ageMillis = 5_000L, accuracyMeters = 1_800f, maxAgeMs = 120_000L, maxAccuracyMeters = 250f))
    // Accept fresh accurate GPS fix
    assertTrue(LocationHelper.isUsableLocation(ageMillis = 4_000L, accuracyMeters = 18f, maxAgeMs = 120_000L, maxAccuracyMeters = 250f))
  }

  @Test
  fun `GeocodingService rejects distant Photon reverse matches and parses Nominatim Indian addresses`() {
    val farAwayPlace =
      PlaceLocation(
        id = "far_1",
        name = "Far Town",
        district = "Other District",
        state = "Bihar",
        latitude = 25.6031,
        longitude = 85.1376,
      )
    // User is in New Delhi (~850 km away) — must NOT reuse Far Town!
    assertNull(
      GeocodingService.selectClosestPhotonMatch(
        places = listOf(farAwayPlace),
        requestLat = 28.6315,
        requestLon = 77.2167,
        maxDistanceKm = 15.0,
      )
    )

    val nearbyPlace =
      farAwayPlace.copy(
        id = "near_1",
        name = "Rajiv Chowk Metro",
        latitude = 28.6328,
        longitude = 77.2197,
      )
    val selected =
      GeocodingService.selectClosestPhotonMatch(
        places = listOf(farAwayPlace, nearbyPlace),
        requestLat = 28.6315,
        requestLon = 77.2167,
        maxDistanceKm = 15.0,
      )
    assertNotNull(selected)
    assertEquals("Rajiv Chowk Metro", selected?.name)
    assertEquals(28.6315, selected!!.latitude, 0.0001)

    val nominatimJson =
      """
      {
        "osm_id": 556677,
        "lat": "25.6152",
        "lon": "85.1149",
        "name": "Boring Road",
        "address": {
          "road": "Boring Road",
          "suburb": "Sri Krishnapuri",
          "state_district": "Patna",
          "state": "Bihar",
          "country_code": "in"
        }
      }
      """.trimIndent()
    val parsedNominatim = GeocodingService.parseNominatimReverseJson(nominatimJson, 25.6150, 85.1150)
    assertNotNull(parsedNominatim)
    assertEquals("Boring Road", parsedNominatim?.name)
    assertEquals("Patna, Bihar", parsedNominatim?.cityDistrictBadge())
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun `MainViewModel useCurrentGps does not silently fall back to Madhubani on GPS error`() =
    runTest {
      val dispatcher = StandardTestDispatcher(testScheduler)
      Dispatchers.setMain(dispatcher)
      try {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fakeGeocoder =
          object : GeocodingGateway {
            override suspend fun searchIndiaPlaces(query: String, biasLat: Double, biasLon: Double): List<PlaceLocation> =
              emptyList()

            override suspend fun reverseGeocode(latitude: Double, longitude: Double): PlaceLocation =
              PanIndiaPlacesDirectory.connaughtPlaceDelhi.copy(latitude = latitude, longitude = longitude)
          }

        val disabledVm =
          MainViewModel(
            geocodingGateway = fakeGeocoder,
            locationFetcher = { LocationFetchResult.GpsDisabled },
          )
        disabledVm.openSearchSheet(SearchFieldTarget.PICKUP)
        disabledVm.useCurrentGpsForActiveSearch(context)
        advanceUntilIdle()

        assertNull(disabledVm.uiState.value.pickupLocation)
        assertFalse(disabledVm.uiState.value.hasRealGpsFix)
        assertEquals(GpsErrorType.GPS_DISABLED, disabledVm.uiState.value.gpsErrorType)
        assertTrue(disabledVm.uiState.value.gpsErrorEventId > 0)

        val liveDelhiVm =
          MainViewModel(
            geocodingGateway = fakeGeocoder,
            locationFetcher = {
              LocationFetchResult.Success(point = GeoPointData(28.6315, 77.2167), accuracyMeters = 12f)
            },
          )
        liveDelhiVm.openSearchSheet(SearchFieldTarget.PICKUP)
        liveDelhiVm.useCurrentGpsForActiveSearch(context)
        advanceUntilIdle()

        val pickup = liveDelhiVm.uiState.value.pickupLocation
        assertNotNull(pickup)
        assertTrue(pickup!!.isCurrentGps)
        assertEquals(28.6315, pickup.latitude, 0.0001)
        assertEquals(77.2167, pickup.longitude, 0.0001)
        assertTrue(liveDelhiVm.uiState.value.hasRealGpsFix)
        assertEquals(12f, liveDelhiVm.uiState.value.userGpsAccuracyMeters)
        assertEquals("New Delhi, Delhi", liveDelhiVm.uiState.value.detectedCityDistrict)
      } finally {
        Dispatchers.resetMain()
      }
    }

  @Test
  fun `LocationHelper weighted scoring prefers crisp GNSS fix and rejects cell-tower teleport jumps`() {
    val uncalibratedFix =
      com.example.util.ScoredLocationCandidate(
        point = GeoPointData(28.6315, 77.2167),
        accuracyMeters = 0f,
        ageMillis = 1_000L,
        providerTag = "network",
        isGpsProvider = false,
        observedAtElapsedMs = 1_000L,
      )
    val crispGpsFix =
      com.example.util.ScoredLocationCandidate(
        point = GeoPointData(28.6320, 77.2170),
        accuracyMeters = 11f,
        ageMillis = 2_000L,
        providerTag = "gps",
        isGpsProvider = true,
        observedAtElapsedMs = 2_000L,
      )
    val cellJumpSpike =
      com.example.util.ScoredLocationCandidate(
        point = GeoPointData(28.7500, 77.3500),
        accuracyMeters = 220f,
        ageMillis = 1_500L,
        providerTag = "network",
        isGpsProvider = false,
        observedAtElapsedMs = 3_000L,
      )

    val pickedOverZero =
      LocationHelper.chooseBetterCandidate(
        currentBest = uncalibratedFix,
        candidate = crispGpsFix,
        maxAgeMs = LocationHelper.MAX_CACHED_FIX_AGE_MS,
        maxAccuracyMeters = LocationHelper.MAX_FINE_ACCURACY_METERS,
      )
    assertEquals(crispGpsFix.point, pickedOverZero?.point)
    assertEquals(11f, pickedOverZero?.accuracyMeters ?: 0f, 0.01f)

    // Noisy 220m cell-tower fix > 15 km away within 1s of crisp 11m GPS lock must be rejected
    assertTrue(LocationHelper.isImplausibleJump(crispGpsFix, cellJumpSpike))
    val afterSpike =
      LocationHelper.chooseBetterCandidate(
        currentBest = crispGpsFix,
        candidate = cellJumpSpike,
        maxAgeMs = LocationHelper.MAX_CACHED_FIX_AGE_MS,
        maxAccuracyMeters = LocationHelper.MAX_FINE_ACCURACY_METERS,
      )
    assertEquals(crispGpsFix.point, afterSpike?.point)
  }

  @Test
  fun `GeocodingService enriches incomplete Photon matches with Nominatim district and state`() {
    val photonPartial =
      PlaceLocation(
        id = "photon_1",
        name = "Rahika Road",
        locality = "Rahika",
        district = "",
        state = "",
        latitude = 26.3792,
        longitude = 86.0124,
      )
    val nominatimFull =
      PlaceLocation(
        id = "osm_1",
        name = "Rahika Bazaar",
        locality = "Rahika",
        district = "Madhubani",
        state = "Bihar",
        latitude = 26.3792,
        longitude = 86.0124,
      )

    val merged = GeocodingService.mergeReverseMatches(photonPartial, nominatimFull)
    assertNotNull(merged)
    assertEquals("Rahika Road", merged?.name)
    assertEquals("Madhubani", merged?.district)
    assertEquals("Bihar", merged?.state)
  }

  @Test
  fun `SavedPlaces JSON encoder and decoder preserve place metadata across restarts`() {
    val input =
      listOf(
        PanIndiaPlacesDirectory.connaughtPlaceDelhi,
        PanIndiaPlacesDirectory.patnaJunction,
      )
    val encoded = com.example.data.local.DataStoreNotificationPreferencesStore.encodeSavedPlacesJson(input)
    val decoded = com.example.data.local.DataStoreNotificationPreferencesStore.decodeSavedPlacesJson(encoded)

    assertNotNull(decoded)
    assertEquals(2, decoded!!.size)
    assertEquals("Connaught Place", decoded[0].name)
    assertEquals("Patna Junction", decoded[1].name)
    assertEquals(25.6031, decoded[1].latitude, 0.0001)
  }

  @Test
  fun `LocationHelper weightedClusterAverage reduces jitter and ignores outliers and uncalibrated fixes`() {
    val highAcc =
      com.example.util.ScoredLocationCandidate(
        point = GeoPointData(26.35370, 86.07170),
        accuracyMeters = 5f,
        ageMillis = 1_000L,
        providerTag = "gps",
        isGpsProvider = true,
      )
    val mediumAcc =
      com.example.util.ScoredLocationCandidate(
        point = GeoPointData(26.35380, 86.07180),
        accuracyMeters = 20f,
        ageMillis = 1_200L,
        providerTag = "fused_live",
        isGpsProvider = true,
      )
    val farOutlier =
      com.example.util.ScoredLocationCandidate(
        point = GeoPointData(26.36000, 86.08000),
        accuracyMeters = 150f,
        ageMillis = 1_000L,
        providerTag = "network",
        isGpsProvider = false,
      )
    val uncalibrated =
      com.example.util.ScoredLocationCandidate(
        point = GeoPointData(26.35390, 86.07190),
        accuracyMeters = 0f,
        ageMillis = 500L,
        providerTag = "passive",
        isGpsProvider = false,
      )

    val avg = LocationHelper.weightedClusterAverage(listOf(highAcc, mediumAcc, farOutlier, uncalibrated))
    assertNotNull(avg)
    // Weight ratio is (1/25) vs (1/400) = 16:1, so centroid must sit very close to highAcc
    assertEquals(26.353706, avg!!.point.latitude, 0.00001)
    assertEquals(86.071706, avg.point.longitude, 0.00001)
    assertTrue(avg.accuracyMeters in 3.5f..5.0f)
  }

  @Test
  fun `LocationHelper isCrispLock rejects stale and uncalibrated fixes`() {
    val uncalibrated =
      com.example.util.ScoredLocationCandidate(
        point = GeoPointData(26.3537, 86.0717),
        accuracyMeters = 0f,
        ageMillis = 500L,
        providerTag = "gps",
        isGpsProvider = true,
      )
    val stale = uncalibrated.copy(accuracyMeters = 8f, ageMillis = 12_000L)
    val crisp = uncalibrated.copy(accuracyMeters = 9f, ageMillis = 1_500L)

    assertFalse(LocationHelper.isCrispLock(uncalibrated, 15f))
    assertFalse(LocationHelper.isCrispLock(stale, 15f))
    assertTrue(LocationHelper.isCrispLock(crisp, 15f))
  }

  @Test
  fun `GeocodingService skips Plus Codes and bare house numbers and prefers Android place name over OSM`() {
    val extracted =
      GeocodingService.extractPlaceFromAddressFields(
        featureName = "933C+GPJ",
        thoroughfare = "Station Road",
        subLocality = "Sadar Bazaar",
        locality = "Madhubani",
        subAdminArea = "Madhubani",
        adminArea = "Bihar",
        countryCode = "IN",
        requestLat = 26.3537,
        requestLon = 86.0717,
        addressId = "ggeo_test",
      )
    assertNotNull(extracted)
    assertEquals("Station Road", extracted!!.name)
    assertEquals("Madhubani, Bihar", extracted.cityDistrictBadge())

    val houseOnly =
      GeocodingService.extractPlaceFromAddressFields(
        featureName = "12/4",
        thoroughfare = null,
        subLocality = "Rahika",
        locality = "Madhubani",
        subAdminArea = "",
        adminArea = "",
        countryCode = "IN",
        requestLat = 26.3792,
        requestLon = 86.0124,
        addressId = "ggeo_house",
      )
    assertNotNull(houseOnly)
    assertEquals("Rahika", houseOnly!!.name)

    val osmFill =
      PlaceLocation(
        id = "osm_99",
        name = "Unknown Way",
        locality = "Rahika",
        district = "Madhubani",
        state = "Bihar",
        latitude = 26.3792,
        longitude = 86.0124,
      )
    val merged = GeocodingService.mergeAndroidWithOsm(houseOnly, osmFill)
    assertEquals("Rahika", merged?.name)
    assertEquals("Madhubani", merged?.district)
    assertEquals("Bihar", merged?.state)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun `MainViewModel requestMapRecenter replaces stale auto-filled pickup without overwriting manual choice`() =
    runTest {
      val dispatcher = StandardTestDispatcher(testScheduler)
      Dispatchers.setMain(dispatcher)
      try {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var currentFix = LocationFetchResult.Success(GeoPointData(26.3500, 86.0700), accuracyMeters = 190f)
        val fakeGeocoder =
          object : GeocodingGateway {
            override suspend fun searchIndiaPlaces(query: String, biasLat: Double, biasLon: Double): List<PlaceLocation> =
              emptyList()

            override suspend fun reverseGeocode(latitude: Double, longitude: Double): PlaceLocation =
              if (latitude > 26.352) {
                PanIndiaPlacesDirectory.madhubaniRailwayStation.copy(latitude = latitude, longitude = longitude)
              } else {
                PanIndiaPlacesDirectory.townHallChowk.copy(latitude = latitude, longitude = longitude)
              }
          }

        val vm =
          MainViewModel(
            geocodingGateway = fakeGeocoder,
            locationFetcher = { currentFix },
            freshLocationFetcher = { _, _ -> currentFix },
          )
        // Cold launch gets rough 190m fix
        vm.refreshGpsLocation(context, recenterMap = true)
        advanceUntilIdle()
        assertEquals("Town Hall Chowk", vm.uiState.value.pickupLocation?.name)
        assertTrue(vm.uiState.value.pickupAutoFilledFromGps)

        // User taps My Location -> crisp 7m fix updates auto-filled pickup!
        currentFix = LocationFetchResult.Success(GeoPointData(26.3537, 86.0717), accuracyMeters = 7f)
        vm.requestMapRecenter(context)
        advanceUntilIdle()
        assertEquals("Madhubani Railway Station", vm.uiState.value.pickupLocation?.name)
        assertEquals(7f, vm.uiState.value.userGpsAccuracyMeters)

        // User manually picks Benipatti -> tapping My Location must NOT overwrite it
        vm.openSearchSheet(SearchFieldTarget.PICKUP)
        vm.selectSearchPlace(PanIndiaPlacesDirectory.benipatti)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.pickupAutoFilledFromGps)

        currentFix = LocationFetchResult.Success(GeoPointData(26.3489, 86.0751), accuracyMeters = 5f)
        vm.requestMapRecenter(context)
        advanceUntilIdle()
        assertEquals("Benipatti Bus Stand", vm.uiState.value.pickupLocation?.name)
      } finally {
        Dispatchers.resetMain()
      }
    }
}
