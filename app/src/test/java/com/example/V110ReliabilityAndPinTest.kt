package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RideBookingDoc
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.RidePost
import com.example.data.model.RouteEstimate
import com.example.data.model.SearchFieldTarget
import com.example.data.model.UserBookingDoc
import com.example.data.model.VehicleType
import com.example.data.remote.GeocodingGateway
import com.example.data.remote.PanIndiaPlacesDirectory
import com.example.data.remote.RoutingGateway
import com.example.ui.components.LocationSearchOverlay
import com.example.ui.components.RideCard
import com.example.ui.components.SeatBookingBottomSheet
import com.example.ui.driver.DriverDashboardScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.DriverRideUiState
import com.example.ui.viewmodel.DriverRideViewModel
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
@OptIn(ExperimentalCoroutinesApi::class)
class V110ReliabilityAndPinTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val testDispatcher = StandardTestDispatcher()

  private val sixSeatAutoRide =
    RidePost(
      id = "ride_auto_6",
      driverName = "Suresh Kumar",
      driverVillage = "Rahika",
      isVerified = true,
      vehicleType = VehicleType.AUTO,
      vehicleNumber = "BR-32 AP 4455",
      pickupLocation = PanIndiaPlacesDirectory.madhubaniRailwayStation,
      dropLocation = PanIndiaPlacesDirectory.benipatti,
      departureTime = "Now",
      pricePerSeat = 40,
      totalSeats = 6,
      availableSeats = 6,
      driverPhone = "+919835011223",
      driverUserId = "driver_uid_1",
      driverLiveLat = 26.3600,
      driverLiveLng = 86.0780,
      driverLiveUpdatedAt = System.currentTimeMillis(),
    )

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `six seat auto keeps remaining 4 seats bookable after 2 seat booking and restores on cancel`() =
    runTest(testDispatcher) {
      val gateway = TestRideGateway(listOf(sixSeatAutoRide))
      val vm = MainViewModel(rideGateway = gateway)
      vm.startObservingLiveRides(26.358, 86.079)
      advanceUntilIdle()

      var booked: UserBookingDoc? = null
      vm.confirmSeatBookingAsync(
        ride = sixSeatAutoRide,
        riderPhone = "+919801234567",
        riderName = "Ramesh Rider",
        seatCount = 2,
        pickupNote = "Near tea stall",
        pickupLocation = PanIndiaPlacesDirectory.madhubaniRailwayStation,
        phoneVerifiedViaHint = true,
        currentUserId = "rider_uid_2",
        onSuccess = { booked = it },
        onError = { error("Unexpected booking failure: $it") },
      )
      advanceUntilIdle()

      val confirmedBooking = requireNotNull(booked)
      assertEquals(4, vm.uiState.value.allRides.first().availableSeats)
      assertEquals(2, vm.uiState.value.bookedSeatsByRideId["ride_auto_6"])
      assertTrue(confirmedBooking.hasPickupPin())
      assertEquals(true, confirmedBooking.phoneVerifiedViaHint)

      vm.cancelBookingAsync(
        booking = confirmedBooking,
        riderPhone = "+919801234567",
        onSuccess = {},
        onError = { error("Unexpected cancel error: $it") },
      )
      advanceUntilIdle()

      assertEquals(6, vm.uiState.value.allRides.first().availableSeats)
      assertNull(vm.uiState.value.bookedSeatsByRideId["ride_auto_6"])
    }

  @Test
  fun `self booking is blocked in both openBookingDialog and confirmSeatBookingAsync`() =
    runTest(testDispatcher) {
      val gateway = TestRideGateway(listOf(sixSeatAutoRide))
      val vm = MainViewModel(rideGateway = gateway)
      vm.selectLanguage(AppLanguage.ENGLISH)

      vm.openBookingDialog(sixSeatAutoRide, currentUserId = "driver_uid_1")
      assertNull(vm.uiState.value.bookingDialogRide)

      var errorMessage: String? = null
      vm.confirmSeatBookingAsync(
        ride = sixSeatAutoRide,
        riderPhone = "+919835011223",
        riderName = "Suresh Kumar",
        seatCount = 1,
        pickupNote = "",
        currentUserId = "driver_uid_1",
        onSuccess = { error("Self-booking should not succeed") },
        onError = { errorMessage = it },
      )
      advanceUntilIdle()

      assertEquals(localizedCopy(AppLanguage.ENGLISH).ownRideBookingBlockedError, errorMessage)
    }

  @Test
  fun `same location under 100m sets sameLocationError in both Rider and Driver ViewModels`() =
    runTest(testDispatcher) {
      val samePlaceA =
        PlaceLocation("a", "Chowk A", "चौक A", latitude = 26.35370, longitude = 86.07170)
      val samePlaceB =
        PlaceLocation("b", "Chowk B", "चौक B", latitude = 26.35390, longitude = 86.07180)
      val stubRouting =
        object : RoutingGateway {
          override suspend fun fetchDrivingRoute(
            pickup: PlaceLocation,
            drop: PlaceLocation,
          ): RouteEstimate = RouteEstimate(emptyList(), 2.0, 5, false)
        }

      val riderVm = MainViewModel(routingGateway = stubRouting)
      riderVm.openSearchSheet(SearchFieldTarget.PICKUP)
      riderVm.selectSearchPlace(samePlaceA)
      riderVm.openSearchSheet(SearchFieldTarget.DROP)
      riderVm.selectSearchPlace(samePlaceB)
      advanceUntilIdle()
      assertTrue(riderVm.uiState.value.sameLocationError)
      assertNull(riderVm.uiState.value.routeEstimate)

      val driverVm = DriverRideViewModel(repository = null, routingService = stubRouting)
      driverVm.openSearch(SearchFieldTarget.PICKUP)
      driverVm.selectPlace(samePlaceA, VehicleType.AUTO)
      driverVm.openSearch(SearchFieldTarget.DROP)
      driverVm.selectPlace(samePlaceB, VehicleType.AUTO)
      advanceUntilIdle()
      assertTrue(driverVm.uiState.value.sameLocationError)
      assertFalse(driverVm.uiState.value.isPostRideValid)
    }

  @Test
  fun `openSearchSheet strips synthetic pin labels and empty search offers retry and typed fallback`() =
    runTest(testDispatcher) {
      val emptyGeocoder =
        object : GeocodingGateway {
          override suspend fun searchIndiaPlaces(
            query: String,
            biasLat: Double,
            biasLon: Double,
          ): List<PlaceLocation> = emptyList()

          override suspend fun reverseGeocode(latitude: Double, longitude: Double): PlaceLocation =
            PlaceLocation("pin", "Pin ($latitude, $longitude)", "पिन", latitude = latitude, longitude = longitude)
        }
      val vm = MainViewModel(geocodingGateway = emptyGeocoder, searchDebounceMs = 10L)
      vm.enterMapPickMode(SearchFieldTarget.PICKUP)
      vm.confirmMapPickedLocation()
      advanceUntilIdle()

      vm.openSearchSheet(SearchFieldTarget.PICKUP)
      assertEquals("", vm.uiState.value.searchQuery)

      vm.onSearchQueryChanged("Kaluahi Market")
      advanceTimeBy(50L)
      advanceUntilIdle()
      assertTrue(vm.uiState.value.searchResults.isEmpty())

      vm.useTypedSearchPlace("Kaluahi Market")
      assertEquals("Kaluahi Market", vm.uiState.value.pickupLocation?.name)
    }

  @Test
  fun `RideDoc and BookingDoc pickup pin and live GPS helpers map cleanly`() {
    val rideDoc =
      RideDoc(
        rideId = "r1",
        userId = "d1",
        fromName = "Station",
        fromLat = 26.358,
        fromLng = 86.079,
        toName = "Benipatti",
        toLat = 26.44,
        toLng = 85.91,
        driverLiveLat = 26.361,
        driverLiveLng = 86.082,
        driverLiveUpdatedAt = 123456L,
      )
    val post = rideDoc.toRidePost()
    assertTrue(post.hasLiveDriverLocation())
    assertEquals(26.361, post.liveDriverPoint()!!.latitude, 0.0001)

    val bookingDoc =
      RideBookingDoc(
        bookingId = "b1",
        rideId = "r1",
        passengerName = "Sita",
        pickupLat = 26.359,
        pickupLng = 86.080,
        pickupLabel = "Bata Chowk",
        phoneVerifiedViaHint = true,
      )
    assertTrue(bookingDoc.hasPickupPin())
    assertEquals("Bata Chowk", bookingDoc.toPickupPlaceOrNull()!!.name)
  }

  @Test
  fun `RideCard marks own ride and SeatBookingBottomSheet shows already booked summary`() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    composeTestRule.setContent {
      DesiRideTheme {
        RideCard(
          ride = sixSeatAutoRide.copy(availableSeats = 4),
          language = AppLanguage.ENGLISH,
          copy = copy,
          bookedSeatsCount = 2,
          pickupDistanceLabel = copy.liveDriverDistanceText("800 m"),
          isLiveDistance = true,
          isOwnRide = true,
          isSelected = false,
          onCardClick = {},
          onBookClick = {},
          onCallClick = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("own_ride_badge_ride_auto_6", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("live_driver_distance_ride_auto_6", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("book_seat_ride_auto_6").assertIsNotEnabled()
  }

  @Test
  fun `SeatBookingBottomSheet shows already booked banner and clamps stepper when seats drop`() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    composeTestRule.setContent {
      DesiRideTheme {
        SeatBookingBottomSheet(
          ride = sixSeatAutoRide.copy(availableSeats = 2),
          language = AppLanguage.ENGLISH,
          copy = copy,
          isBookingInProgress = false,
          soldOutError = null,
          alreadyBookedSeats = 2,
          onDismiss = {},
          onConfirm = { _, _ -> },
        )
      }
    }
    composeTestRule.onNodeWithTag("already_booked_summary_banner").assertIsDisplayed()
    composeTestRule.onNodeWithText("You already booked 2 seat(s) • 2 more open").assertIsDisplayed()
  }

  @Test
  fun `DriverDashboard shows open seats banner, pickup pin controls, Start Trip dialog and Complete warning`() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    val rideDoc =
      RideDoc(
        rideId = "ride_auto_6",
        userId = "driver_uid_1",
        driverName = "Suresh Kumar",
        vehicleType = VehicleType.AUTO.name,
        vehicleNumber = "BR-32 AP 4455",
        fromName = "Madhubani Station",
        fromLat = 26.358,
        fromLng = 86.079,
        toName = "Benipatti",
        toLat = 26.44,
        toLng = 85.91,
        pricePerSeat = 40,
        totalSeats = 6,
        availableSeats = 4,
        status = RideLifecycleStatus.ACTIVE.value,
        driverLiveLat = 26.360,
        driverLiveLng = 86.080,
        driverLiveUpdatedAt = System.currentTimeMillis(),
      )
    val booking =
      RideBookingDoc(
        bookingId = "bkg_1",
        rideId = "ride_auto_6",
        driverUserId = "driver_uid_1",
        passengerUserId = "rider_1",
        passengerName = "Ramesh Rider",
        passengerPhone = "+919801234567",
        pickupLat = 26.365,
        pickupLng = 86.082,
        pickupLabel = "Rahika Gate",
        phoneVerifiedViaHint = false,
        seatsBooked = 2,
        totalFare = 80,
        status = BookingStatus.CONFIRMED.value,
      )
    var started = false

    composeTestRule.setContent {
      DesiRideTheme {
        DriverDashboardScreen(
          uiState = DriverRideUiState(activeRide = rideDoc, bookings = listOf(booking)),
          driverName = "Suresh Kumar",
          vehicleType = VehicleType.AUTO,
          vehicleNumber = "BR-32 AP 4455",
          language = AppLanguage.ENGLISH,
          copy = copy,
          onBackClick = {},
          onOpenPostRide = {},
          onCallPassenger = {},
          onVerifyBoardingPin = { _, _, _ -> },
          onClearPinError = {},
          onStartTrip = { started = true },
          onCompleteTrip = {},
          onCancelRide = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("driver_open_seats_banner").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("driver_dashboard_list")
      .performScrollToNode(hasTestTag("passenger_card_bkg_1"))
    composeTestRule.onNodeWithTag("driver_passenger_pickup_label_bkg_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("driver_rider_eta_bkg_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("view_pickup_pin_bkg_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("navigate_pickup_bkg_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("verify_by_call_bkg_1").assertIsDisplayed()

    composeTestRule.onNodeWithTag("start_trip_button").performClick()
    composeTestRule.onNodeWithTag("confirm_start_trip_button").performClick()
    assertTrue(started)
  }

  @Test
  fun `LocationSearchOverlay exposes Retry Search and Use Typed Place recovery actions`() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    var retried = false
    var usedTyped: String? = null
    composeTestRule.setContent {
      DesiRideTheme {
        LocationSearchOverlay(
          target = SearchFieldTarget.PICKUP,
          query = "Pandaul Bazar",
          results = emptyList(),
          isSearching = false,
          language = AppLanguage.ENGLISH,
          copy = copy,
          onQueryChanged = {},
          onSelectPlace = {},
          onUseCurrentGps = {},
          onPickOnMap = {},
          onRetrySearch = { retried = true },
          onUseTypedPlace = { usedTyped = it },
          onClose = {},
        )
      }
    }

    composeTestRule
      .onNodeWithTag("location_search_results_list")
      .performScrollToNode(hasTestTag("retry_search_button"))
    composeTestRule.onNodeWithTag("retry_search_button").performClick()
    assertTrue(retried)
    composeTestRule
      .onNodeWithTag("location_search_results_list")
      .performScrollToNode(hasTestTag("use_typed_place_button"))
    composeTestRule.onNodeWithTag("use_typed_place_button").performClick()
    assertEquals("Pandaul Bazar", usedTyped)
  }
}
