package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RideDoc
import com.example.data.model.RouteEstimate
import com.example.data.model.UserBookingDoc
import com.example.data.model.VehicleType
import com.example.data.remote.GeocodingGateway
import com.example.data.remote.RoutingGateway
import com.example.domain.LiveArrivalTracker
import com.example.domain.MatchedRide
import com.example.domain.SmartRideBadgeCalculator
import com.example.domain.TripShareFormatter
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MainViewModel
import com.example.util.LocationFetchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RiderEnhancementsTest {

  private val testDispatcher = StandardTestDispatcher()

  private val stationPlace =
    PlaceLocation(
      id = "station",
      name = "Madhubani Station",
      nameHindi = "मधुबनी स्टेशन",
      locality = "Station Road",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.3580,
      longitude = 86.0790,
    )

  private val darbhangaPlace =
    PlaceLocation(
      id = "darbhanga",
      name = "Darbhanga Tower",
      nameHindi = "दरभंगा टावर",
      locality = "Tower Chowk",
      district = "Darbhanga",
      state = "Bihar",
      latitude = 26.1542,
      longitude = 85.8918,
    )

  private val manualPickup =
    PlaceLocation(
      id = "manual_chowk",
      name = "Pandaul Chowk",
      nameHindi = "पंडौल चौक",
      locality = "NH-57",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.2500,
      longitude = 86.0600,
    )

  private val fakeGeocoder =
    object : GeocodingGateway {
      override suspend fun searchIndiaPlaces(
        query: String,
        biasLat: Double,
        biasLon: Double,
      ): List<PlaceLocation> =
        when {
          query.contains("Madhubani", ignoreCase = true) -> listOf(stationPlace)
          query.contains("Darbhanga", ignoreCase = true) -> listOf(darbhangaPlace)
          else -> emptyList()
        }

      override suspend fun reverseGeocode(latitude: Double, longitude: Double): PlaceLocation =
        stationPlace.copy(latitude = latitude, longitude = longitude)
    }

  private val fakeRouter =
    object : RoutingGateway {
      override suspend fun fetchDrivingRoute(
        pickup: PlaceLocation,
        drop: PlaceLocation,
      ): RouteEstimate =
        RouteEstimate(
          polylinePoints =
            listOf(
              GeoPointData(pickup.latitude, pickup.longitude),
              GeoPointData(drop.latitude, drop.longitude),
            ),
          distanceKm = 32.0,
          durationMinutes = 55,
        )
    }

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun sampleMatchedRide(
    id: String,
    price: Int,
    departureTimestamp: Long,
    pickupDistanceKm: Double,
  ): MatchedRide {
    val ridePost =
      RideDoc(
        rideId = id,
        userId = "driver_$id",
        driverPhone = "9876543210",
        driverName = "Driver $id",
        vehicleType = VehicleType.AUTO.name,
        vehicleNumber = "BR-32 PA 1001",
        fromName = stationPlace.name,
        fromLat = stationPlace.latitude,
        fromLng = stationPlace.longitude,
        toName = darbhangaPlace.name,
        toLat = darbhangaPlace.latitude,
        toLng = darbhangaPlace.longitude,
        departureTimestamp = departureTimestamp,
        pricePerSeat = price,
        totalSeats = 4,
        availableSeats = 3,
      ).toRidePost()
    return MatchedRide(
      ride = ridePost,
      pickupDistanceKm = pickupDistanceKm,
      dropCorridorDistanceKm = 0.2,
    )
  }

  @Test
  fun `smart badges stay empty for single ride and assign cheapest fastest closest for multiple rides`() {
    val single = listOf(sampleMatchedRide("r1", price = 50, departureTimestamp = 2000L, pickupDistanceKm = 1.0))
    assertTrue(SmartRideBadgeCalculator.computeBadges(single).isEmpty())

    val multiple =
      listOf(
        sampleMatchedRide("cheap", price = 30, departureTimestamp = 5000L, pickupDistanceKm = 2.0),
        sampleMatchedRide("fast", price = 70, departureTimestamp = 1000L, pickupDistanceKm = 3.0),
        sampleMatchedRide("close", price = 60, departureTimestamp = 4000L, pickupDistanceKm = 0.3),
      )

    val badges = SmartRideBadgeCalculator.computeBadges(multiple)
    assertTrue(badges["cheap"]!!.isCheapest)
    assertFalse(badges["cheap"]!!.isFastest)
    assertFalse(badges["cheap"]!!.isClosest)

    assertTrue(badges["fast"]!!.isFastest)
    assertFalse(badges["fast"]!!.isCheapest)

    assertTrue(badges["close"]!!.isClosest)
    assertFalse(badges["close"]!!.isCheapest)
  }

  @Test
  fun `live arrival tracker detects arriving soon within 500m and formats distance units`() {
    val nearby =
      LiveArrivalTracker.estimateArrival(
        driverLat = 26.3580,
        driverLng = 86.0790,
        riderLat = 26.3590,
        riderLng = 86.0795,
        vehicleType = VehicleType.E_RICKSHAW,
      )
    assertTrue(nearby.isArrivingSoon)
    assertTrue(nearby.distanceMeters < LiveArrivalTracker.ARRIVING_SOON_RADIUS_METERS)
    assertTrue(LiveArrivalTracker.formatDistance(nearby.distanceMeters).endsWith(" m"))

    val far =
      LiveArrivalTracker.estimateArrival(
        driverLat = 26.3580,
        driverLng = 86.0790,
        riderLat = 26.3980,
        riderLng = 86.0790,
        vehicleType = VehicleType.AUTO,
      )
    assertFalse(far.isArrivingSoon)
    assertTrue(far.etaMinutes > 5)
    assertTrue(LiveArrivalTracker.formatDistance(far.distanceMeters).endsWith(" km"))
  }

  @Test
  fun `trip share formatter includes osm map link and respects language`() {
    val booking =
      UserBookingDoc(
        bookingId = "bkg_1",
        rideId = "ride_1",
        driverName = "Ramesh",
        driverPhone = "9876543210",
        vehicleNumber = "BR-32 ER 4108",
        fromName = "Madhubani Station",
        toName = "Darbhanga Tower",
        seatsBooked = 2,
        totalFare = 120,
        status = BookingStatus.ACCEPTED.value,
      )
    val trackedRide =
      RideDoc(
        rideId = "ride_1",
        driverLiveLat = 26.35801,
        driverLiveLng = 86.07902,
      )
    val eta =
      LiveArrivalTracker.estimateArrival(
        driverLat = 26.35801,
        driverLng = 86.07902,
        riderLat = 26.36500,
        riderLng = 86.07902,
        vehicleType = VehicleType.E_RICKSHAW,
      )

    val english = TripShareFormatter.formatTripSummary(booking, trackedRide, AppLanguage.ENGLISH, eta)
    assertTrue(english.contains("Desiride Trip Details"))
    assertTrue(english.contains("https://www.openstreetmap.org/?mlat=26.35801&mlon=86.07902"))
    assertTrue(english.contains("Arriving in ~${eta.etaMinutes} min"))

    val hindi = TripShareFormatter.formatTripSummary(booking, trackedRide, AppLanguage.HINDI, eta)
    assertTrue(hindi.contains("Desiride यात्रा विवरण"))
    assertTrue(hindi.contains("लाइव मैप:"))
  }

  @Test
  fun `auto gps pickup fills once and respects manual override and clearFilters`() =
    runTest(testDispatcher) {
      val context = ApplicationProvider.getApplicationContext<android.content.Context>()
      val vm =
        MainViewModel(
          geocodingGateway = fakeGeocoder,
          routingGateway = fakeRouter,
          rideGateway = TestRideGateway(),
          locationFetcher = {
            LocationFetchResult.Success(
              point = GeoPointData(26.3580, 86.0790),
              accuracyMeters = 12f,
            )
          },
        )

      vm.refreshGpsLocation(context)
      advanceUntilIdle()
      assertNotNull(vm.uiState.value.pickupLocation)
      assertTrue(vm.uiState.value.pickupLocation!!.isCurrentGps)
      assertTrue(vm.uiState.value.pickupAutoFilledFromGps)

      // Manual selection should never be overwritten by a later GPS refresh
      vm.setPickupLocation(manualPickup)
      vm.refreshGpsLocation(context)
      advanceUntilIdle()
      assertEquals(manualPickup.id, vm.uiState.value.pickupLocation?.id)
      assertFalse(vm.uiState.value.pickupAutoFilledFromGps)

      // Explicit clear prevents automatic GPS re-fill
      vm.clearFilters()
      assertNull(vm.uiState.value.pickupLocation)
      assertTrue(vm.uiState.value.userClearedPickup)
      vm.refreshGpsLocation(context)
      advanceUntilIdle()
      assertNull(vm.uiState.value.pickupLocation)
    }

  @Test
  fun `quickRebookFromBooking switches to rider tab and restores pickup and drop via geocoder fallback`() =
    runTest(testDispatcher) {
      val vm =
        MainViewModel(
          geocodingGateway = fakeGeocoder,
          routingGateway = fakeRouter,
          rideGateway = TestRideGateway(),
        )
      vm.selectTab(MainTab.BOOKINGS)
      assertEquals(MainTab.BOOKINGS, vm.uiState.value.activeTab)

      val pastBooking =
        UserBookingDoc(
          bookingId = "bkg_past",
          rideId = "ride_old",
          fromName = "Madhubani Station",
          toName = "Darbhanga Tower",
          status = BookingStatus.COMPLETED.value,
        )

      vm.quickRebookFromBooking(pastBooking)
      advanceUntilIdle()

      assertEquals(MainTab.RIDER, vm.uiState.value.activeTab)
      assertEquals(stationPlace.id, vm.uiState.value.pickupLocation?.id)
      assertEquals(darbhangaPlace.id, vm.uiState.value.dropLocation?.id)
      assertNotNull(vm.uiState.value.routeEstimate)
      assertFalse(vm.uiState.value.userClearedPickup)
    }
}
