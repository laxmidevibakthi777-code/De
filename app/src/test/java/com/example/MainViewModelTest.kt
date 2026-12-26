package com.example

import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RidePost
import com.example.data.model.RouteEstimate
import com.example.data.model.SearchFieldTarget
import com.example.data.model.UserBookingDoc
import com.example.data.model.VehicleType
import com.example.data.remote.GeocodingGateway
import com.example.data.remote.PanIndiaPlacesDirectory
import com.example.data.remote.RoutingGateway
import com.example.data.repository.RideGateway
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

internal class TestRideGateway(initialRides: List<RidePost> = emptyList()) : RideGateway {
  val ridesFlow = MutableStateFlow(initialRides)
  val bookingsFlow = MutableStateFlow<List<UserBookingDoc>>(emptyList())
  var lastObservedLatLng: Pair<Double, Double>? = null

  override fun observeNearbyActiveRides(
    centerLat: Double,
    centerLng: Double,
    radiusMeters: Double,
  ): Flow<List<RidePost>> {
    lastObservedLatLng = centerLat to centerLng
    return ridesFlow
  }

  override fun observeMyBookings(
    riderPhone: String,
    riderUserId: String,
  ): Flow<List<UserBookingDoc>> = bookingsFlow

  override suspend fun bookSeatTransaction(
    ride: RidePost,
    riderPhone: String,
    riderName: String,
    seatsRequested: Int,
    pickupNote: String,
    pickupLocation: PlaceLocation?,
    phoneVerifiedViaHint: Boolean?,
    dropLocation: PlaceLocation?,
    acceptDeadlineMs: Long?,
    reassignAttempt: Int,
    reassignedFromDriverName: String,
  ): Result<UserBookingDoc> {
    val doc =
      UserBookingDoc(
        bookingId = "bkg_test_1",
        rideId = ride.id,
        driverUserId = ride.driverUserId,
        passengerUserId = "uid_test",
        driverPhone = ride.driverPhone,
        driverName = ride.driverName,
        vehicleNumber = ride.vehicleNumber,
        vehicleType = ride.vehicleType.name,
        fromName = ride.pickupLocation.name,
        toName = ride.dropLocation.name,
        pickupNote = pickupNote,
        pickupLat = pickupLocation?.latitude,
        pickupLng = pickupLocation?.longitude,
        pickupLabel = pickupLocation?.name.orEmpty(),
        dropLat = dropLocation?.latitude,
        dropLng = dropLocation?.longitude,
        dropLabel = dropLocation?.name.orEmpty(),
        phoneVerifiedViaHint = phoneVerifiedViaHint,
        seatsBooked = seatsRequested,
        totalFare = seatsRequested * ride.pricePerSeat,
        boardingPin = "4829",
        status = BookingStatus.CONFIRMED.value,
        acceptDeadlineMs = acceptDeadlineMs ?: 0L,
        reassignAttempt = reassignAttempt,
        reassignedFromDriverName = reassignedFromDriverName,
      )
    ridesFlow.value =
      ridesFlow.value.map {
        if (it.id == ride.id) it.copy(availableSeats = (it.availableSeats - seatsRequested).coerceAtLeast(0))
        else it
      }
    bookingsFlow.value = listOf(doc) + bookingsFlow.value
    return Result.success(doc)
  }

  override suspend fun cancelSeatTransaction(
    booking: UserBookingDoc,
    riderPhone: String,
  ): Result<Unit> {
    bookingsFlow.value =
      bookingsFlow.value.map {
        if (it.bookingId == booking.bookingId) it.copy(status = BookingStatus.CANCELLED.value) else it
      }
    ridesFlow.value =
      ridesFlow.value.map {
        if (it.id == booking.rideId) it.copy(availableSeats = it.availableSeats + booking.seatsBooked) else it
      }
    return Result.success(Unit)
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `initial state starts empty without mock rides until live RideGateway emits`() =
    runTest(testDispatcher) {
      val gateway = TestRideGateway(TestRideFixtures.rides())
      val viewModel = MainViewModel(rideGateway = gateway)

      assertEquals(AppLanguage.HINDI, viewModel.uiState.value.selectedLanguage)
      assertEquals(MainTab.RIDER, viewModel.uiState.value.activeTab)
      assertTrue(viewModel.uiState.value.allRides.isEmpty())

      viewModel.startObservingLiveRides(26.3537, 86.0717)
      advanceUntilIdle()

      val state = viewModel.uiState.value
      assertEquals(5, state.allRides.size)
      assertEquals(state.allRides.size, state.matchedRides.size)
      assertTrue(
        state.allRides.map { it.vehicleType }.toSet() ==
          setOf(VehicleType.E_RICKSHAW, VehicleType.BOLERO, VehicleType.AUTO, VehicleType.BIKE)
      )
    }

  @Test
  fun `toggleLanguage switches between Hindi and English`() {
    val viewModel = MainViewModel()
    assertEquals(AppLanguage.HINDI, viewModel.uiState.value.selectedLanguage)

    viewModel.toggleLanguage()
    assertEquals(AppLanguage.ENGLISH, viewModel.uiState.value.selectedLanguage)

    viewModel.toggleLanguage()
    assertEquals(AppLanguage.HINDI, viewModel.uiState.value.selectedLanguage)
  }

  @Test
  fun `selecting English persists to preferences store and restores on next launch`() =
    runTest(testDispatcher) {
      val backingPrefs =
        kotlinx.coroutines.flow.MutableStateFlow(
          com.example.data.local.NotificationPrefs()
        )
      val store =
        object : com.example.data.local.NotificationPreferencesStore {
          override val prefsFlow: Flow<com.example.data.local.NotificationPrefs> = backingPrefs

          override suspend fun setAlertsEnabled(enabled: Boolean) {}

          override suspend fun setSoundEnabled(enabled: Boolean) {}

          override suspend fun setVibrationEnabled(enabled: Boolean) {}

          override suspend fun setDriverUpiId(upiId: String) {}

          override suspend fun setSelectedLanguage(language: AppLanguage) {
            backingPrefs.value = backingPrefs.value.copy(selectedLanguage = language)
          }
        }

      val firstSessionVm = MainViewModel(notificationPreferencesStore = store)
      advanceUntilIdle()
      assertEquals(AppLanguage.HINDI, firstSessionVm.uiState.value.selectedLanguage)

      firstSessionVm.toggleLanguage()
      advanceUntilIdle()
      assertEquals(AppLanguage.ENGLISH, firstSessionVm.uiState.value.selectedLanguage)
      assertEquals(AppLanguage.ENGLISH, backingPrefs.value.selectedLanguage)

      // Simulate app restart with a brand-new MainViewModel reading the same store
      val restartedVm = MainViewModel(notificationPreferencesStore = store)
      advanceUntilIdle()
      assertEquals(AppLanguage.ENGLISH, restartedVm.uiState.value.selectedLanguage)
    }

  @Test
  fun `debounced search waits 400ms, calls GeocodingGateway, and selects Pickup and Drop with OSRM route`() =
    runTest(testDispatcher) {
      var searchCalls = 0
      val fakeGeocoder =
        object : GeocodingGateway {
          override suspend fun searchIndiaPlaces(
            query: String,
            biasLat: Double,
            biasLon: Double,
          ): List<PlaceLocation> {
            searchCalls++
            return listOf(PanIndiaPlacesDirectory.connaughtPlaceDelhi)
          }

          override suspend fun reverseGeocode(latitude: Double, longitude: Double): PlaceLocation =
            PanIndiaPlacesDirectory.connaughtPlaceDelhi
        }

      val fakeRouter =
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
              distanceKm = 18.0,
              durationMinutes = 35,
            )
        }

      val gateway = TestRideGateway(TestRideFixtures.rides())
      val viewModel =
        MainViewModel(
          geocodingGateway = fakeGeocoder,
          routingGateway = fakeRouter,
          rideGateway = gateway,
          searchDebounceMs = 400L,
        )
      viewModel.startObservingLiveRides(28.6315, 77.2167)
      advanceUntilIdle()

      viewModel.openSearchSheet(SearchFieldTarget.PICKUP)
      viewModel.onSearchQueryChanged("Conn")
      viewModel.onSearchQueryChanged("Connaught")
      advanceTimeBy(300L)
      assertEquals(0, searchCalls)

      advanceTimeBy(150L)
      advanceUntilIdle()
      assertEquals(1, searchCalls)
      assertEquals("Connaught Place", viewModel.uiState.value.searchResults.first().name)

      viewModel.selectSearchPlace(PanIndiaPlacesDirectory.connaughtPlaceDelhi)
      viewModel.setDropLocation(PanIndiaPlacesDirectory.anandViharDelhi)
      advanceUntilIdle()

      val estimate = viewModel.uiState.value.routeEstimate
      assertNotNull(estimate)
      assertEquals(18.0, estimate!!.distanceKm, 0.01)
      assertTrue(viewModel.uiState.value.matchedRides.any { it.ride.id == "ride_del_01" })

      viewModel.swapLocations()
      advanceUntilIdle()
      assertEquals(0, viewModel.uiState.value.matchedRides.size)

      viewModel.clearFilters()
      advanceUntilIdle()
      assertNull(viewModel.uiState.value.routeEstimate)
      assertEquals(viewModel.uiState.value.allRides.size, viewModel.uiState.value.matchedRides.size)
    }

  @Test
  fun `vehicle filter narrows matched rides and confirmSeatBooking decrements availableSeats`() =
    runTest(testDispatcher) {
      val gateway = TestRideGateway(TestRideFixtures.rides())
      val viewModel = MainViewModel(rideGateway = gateway)
      viewModel.startObservingLiveRides(26.3537, 86.0717)
      advanceUntilIdle()

      viewModel.selectVehicleFilter(VehicleType.E_RICKSHAW)
      assertTrue(viewModel.uiState.value.matchedRides.all { it.ride.vehicleType == VehicleType.E_RICKSHAW })

      viewModel.selectVehicleFilter(null)
      val firstRide = viewModel.uiState.value.allRides.first { it.id == "ride_mdbn_01" }
      val initialSeats = firstRide.availableSeats

      val updated = viewModel.confirmSeatBooking("ride_mdbn_01", 1)
      assertNotNull(updated)
      assertEquals(initialSeats - 1, updated?.availableSeats)
      assertEquals(1, viewModel.uiState.value.bookedSeatsByRideId["ride_mdbn_01"])
      assertEquals(1, viewModel.uiState.value.totalSessionBookedSeats)

      val invalid = viewModel.confirmSeatBooking("ride_mdbn_01", 99)
      assertNull(invalid)
    }

  @Test
  fun `swapLocations re-observes rides around swapped pickup and addEmergencyContact requires digits`() =
    runTest(testDispatcher) {
      val gateway = TestRideGateway(TestRideFixtures.rides())
      val offlineRouter =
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
              distanceKm = 12.0,
              durationMinutes = 25,
              isOfflineFallback = true,
            )
        }
      val viewModel =
        MainViewModel(
          routingGateway = offlineRouter,
          rideGateway = gateway,
        )

      viewModel.setPickupLocation(PanIndiaPlacesDirectory.connaughtPlaceDelhi)
      viewModel.setDropLocation(PanIndiaPlacesDirectory.anandViharDelhi)
      advanceUntilIdle()

      viewModel.swapLocations()
      advanceUntilIdle()

      assertEquals(
        PanIndiaPlacesDirectory.anandViharDelhi.latitude to PanIndiaPlacesDirectory.anandViharDelhi.longitude,
        gateway.lastObservedLatLng,
      )

      viewModel.addEmergencyContact("abcd")
      assertEquals(listOf("112"), viewModel.uiState.value.emergencyContacts)

      viewModel.addEmergencyContact("+91 98350 12345")
      assertEquals(listOf("112", "+91 98350 12345"), viewModel.uiState.value.emergencyContacts)
    }

  @Test
  fun `toggleFavoritePlace adds and removes favorite places`() {
    val viewModel = MainViewModel()
    val delhiStop = PanIndiaPlacesDirectory.connaughtPlaceDelhi

    viewModel.toggleFavoritePlace(delhiStop)
    assertTrue(viewModel.uiState.value.savedPlaces.any { it.id == delhiStop.id })
    assertEquals(delhiStop.name, viewModel.uiState.value.savedPlaces.first().name)

    viewModel.toggleFavoritePlace(delhiStop)
    assertTrue(viewModel.uiState.value.savedPlaces.none { it.id == delhiStop.id })
  }
}
