package com.example

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.DriverRideUtils
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.PostRideDraft
import com.example.data.model.RideBookingDoc
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.RouteEstimate
import com.example.data.model.SearchFieldTarget
import com.example.data.model.VehicleType
import com.example.data.remote.GeocodingGateway
import com.example.data.remote.PanIndiaPlacesDirectory
import com.example.data.remote.RoutingGateway
import com.example.data.repository.DriverKycApplicationDoc
import com.example.data.repository.DriverRideGateway
import com.example.ui.driver.DriverDashboardScreen
import com.example.ui.driver.PostRideScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.DriverRideViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DriverRidePhase5Test {

  @get:Rule val composeTestRule = createComposeRule()

  private class FakeDriverRideGateway(
    initialRide: RideDoc? = null,
    initialBookings: List<RideBookingDoc> = emptyList(),
  ) : DriverRideGateway {
    val activeRideFlow = MutableStateFlow(initialRide)
    val bookingsFlow = MutableStateFlow(initialBookings)
    var lastPublishedDraft: PostRideDraft? = null
    var lastStatus: RideLifecycleStatus? = null

    override fun observeActiveDriverRide(driverUserId: String): Flow<RideDoc?> = activeRideFlow

    override fun observeRideBookings(
      rideId: String,
      driverUserId: String,
    ): Flow<List<RideBookingDoc>> = bookingsFlow.map { list -> list.filter { it.rideId == rideId } }

    override suspend fun publishRide(draft: PostRideDraft): Result<RideDoc> {
      lastPublishedDraft = draft
      val doc =
        RideDoc(
          rideId = "ride_test_123",
          userId = "uid_driver",
          driverPhone = draft.driverPhone,
          driverName = draft.driverName,
          driverVillage = draft.driverVillage,
          isVerified = true,
          vehicleType = draft.vehicleType.name,
          vehicleNumber = draft.vehicleNumber,
          fromName = draft.pickup.name,
          fromLat = draft.pickup.latitude,
          fromLng = draft.pickup.longitude,
          pickupGeohash = DriverRideUtils.computeGeohash9(draft.pickup.latitude, draft.pickup.longitude),
          toName = draft.drop.name,
          toLat = draft.drop.latitude,
          toLng = draft.drop.longitude,
          dropGeohash = DriverRideUtils.computeGeohash9(draft.drop.latitude, draft.drop.longitude),
          landmarkNote = draft.landmarkNote,
          routePolylinePoints = DriverRideUtils.downsamplePolyline(draft.routeEstimate.polylinePoints),
          distanceKm = draft.routeEstimate.distanceKm,
          durationMins = draft.routeEstimate.durationMinutes,
          departureTimestamp = draft.departureTimestamp,
          pricePerSeat = draft.pricePerSeat,
          totalSeats = draft.totalSeats,
          availableSeats = draft.totalSeats,
          status = RideLifecycleStatus.ACTIVE.value,
        )
      activeRideFlow.value = doc
      return Result.success(doc)
    }

    override suspend fun updateRideStatus(
      rideId: String,
      newStatus: RideLifecycleStatus,
    ): Result<Unit> {
      lastStatus = newStatus
      val current = activeRideFlow.value
      activeRideFlow.value =
        if (newStatus == RideLifecycleStatus.COMPLETED || newStatus == RideLifecycleStatus.CANCELLED) null
        else current?.copy(status = newStatus.value)
      return Result.success(Unit)
    }

    override suspend fun acceptBooking(
      rideId: String,
      booking: RideBookingDoc,
    ): Result<Unit> {
      bookingsFlow.value =
        bookingsFlow.value.map {
          if (it.bookingId == booking.bookingId) it.copy(status = BookingStatus.ACCEPTED.value)
          else it
        }
      return Result.success(Unit)
    }

    override suspend fun declineBooking(
      rideId: String,
      booking: RideBookingDoc,
    ): Result<Unit> {
      bookingsFlow.value =
        bookingsFlow.value.map {
          if (it.bookingId == booking.bookingId) it.copy(status = BookingStatus.CANCELLED.value)
          else it
        }
      val current = activeRideFlow.value
      if (current != null) {
        activeRideFlow.value =
          current.copy(
            availableSeats = (current.availableSeats + booking.seatsBooked).coerceAtMost(current.totalSeats)
          )
      }
      return Result.success(Unit)
    }

    override suspend fun verifyAndMarkPassengerOnboard(
      rideId: String,
      bookingId: String,
    ): Result<Unit> {
      bookingsFlow.value =
        bookingsFlow.value.map {
          if (it.bookingId == bookingId) it.copy(status = BookingStatus.ONBOARD.value) else it
        }
      return Result.success(Unit)
    }

    override suspend fun completeAllOnboardBookings(
      rideId: String,
      bookings: List<RideBookingDoc>,
    ): Result<Unit> {
      bookingsFlow.value =
        bookingsFlow.value.map {
          if (it.status == BookingStatus.ONBOARD.value) it.copy(status = BookingStatus.COMPLETED.value)
          else it
        }
      return Result.success(Unit)
    }
  }

  private val fakeGeocoder =
    object : GeocodingGateway {
      override suspend fun searchIndiaPlaces(
        query: String,
        biasLat: Double,
        biasLon: Double,
      ): List<PlaceLocation> =
        listOf(
          PanIndiaPlacesDirectory.madhubaniRailwayStation,
          PanIndiaPlacesDirectory.rahika,
        )

      override suspend fun reverseGeocode(latitude: Double, longitude: Double): PlaceLocation =
        PanIndiaPlacesDirectory.madhubaniRailwayStation.copy(latitude = latitude, longitude = longitude)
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
              GeoPointData((pickup.latitude + drop.latitude) / 2.0, (pickup.longitude + drop.longitude) / 2.0),
              GeoPointData(drop.latitude, drop.longitude),
            ),
          distanceKm = 8.0,
          durationMinutes = 18,
          isOfflineFallback = false,
        )
    }

  @Test
  fun `geohash helper generates valid 9-char strings and smart fare scales by vehicle type`() {
    val pickupHash = DriverRideUtils.computeGeohash9(26.3537, 86.0717)
    val dropHash = DriverRideUtils.computeGeohash9(28.6315, 77.2167)
    assertEquals(9, pickupHash.length)
    assertEquals(9, dropHash.length)
    assertTrue(pickupHash.matches(Regex("^[0-9b-hjkmnp-z]{9}$")))

    assertEquals(20, DriverRideUtils.suggestedPerSeatFare(VehicleType.E_RICKSHAW, 8.0))
    assertEquals(32, DriverRideUtils.suggestedPerSeatFare(VehicleType.BIKE, 8.0))
    assertEquals(24, DriverRideUtils.suggestedPerSeatFare(VehicleType.BOLERO, 8.0))
    assertEquals(2, DriverRideUtils.maxSeatsForVehicle(VehicleType.BIKE))
    assertEquals(10, DriverRideUtils.maxSeatsForVehicle(VehicleType.BOLERO))
  }

  @Test
  fun `post ride screen selects pickup drop, applies smart fare, steps seats, and publishes geohashed ride`() {
    val context = RuntimeEnvironment.getApplication()
    val fakeGateway = FakeDriverRideGateway()
    val viewModel =
      DriverRideViewModel(
        repository = fakeGateway,
        geocodingService = fakeGeocoder,
        routingService = fakeRouter,
        onlineChecker = { true },
      )
    val approvedDriver =
      DriverKycApplicationDoc(
        userId = "uid_driver",
        verifiedPhoneNumber = "+919835012345",
        driverName = "Ramesh Thakur",
        villageName = "Rahika",
        vehicleType = VehicleType.BOLERO.name,
        vehicleNumber = "BR-32 PA 4108",
        status = "approved",
      )
    var publishedCallbackCalled = false

    composeTestRule.setContent {
      DesiRideTheme {
        LaunchedEffect(Unit) {
          viewModel.startObserving("uid_driver", VehicleType.BOLERO)
        }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val copy = localizedCopy(AppLanguage.ENGLISH)
        PostRideScreen(
          uiState = uiState,
          driverName = approvedDriver.driverName,
          vehicleType = VehicleType.BOLERO,
          vehicleNumber = approvedDriver.vehicleNumber,
          language = AppLanguage.ENGLISH,
          copy = copy,
          onBackClick = {},
          onOpenSearch = viewModel::openSearch,
          onCloseSearch = viewModel::closeSearch,
          onSearchQueryChanged = viewModel::onSearchQueryChanged,
          onSelectSearchPlace = { viewModel.selectPlace(it, VehicleType.BOLERO) },
          onUseCurrentGpsForSearch = {},
          onEnterMapPickMode = viewModel::enterMapPickMode,
          onMapCenterChanged = viewModel::onMapCenterChanged,
          onConfirmMapPick = { viewModel.confirmMapPick(VehicleType.BOLERO) },
          onCancelMapPick = viewModel::cancelMapPick,
          onLandmarkChanged = viewModel::onLandmarkChanged,
          onFareInputChanged = viewModel::onFareInputChanged,
          onApplyQuickFare = viewModel::applyQuickFare,
          onApplySuggestedFare = { viewModel.applySuggestedFare(VehicleType.BOLERO) },
          onSelectDeparturePreset = viewModel::selectDeparturePreset,
          onSetCustomDepartureTimestamp = viewModel::setCustomDepartureTimestamp,
          onStepSeats = { viewModel.stepSeats(it, VehicleType.BOLERO) },
          onPublishRide = {
            viewModel.publishRide(context, approvedDriver) { publishedCallbackCalled = true }
          },
        )
      }
    }
    composeTestRule.waitForIdle()

    // Select pickup & drop via ViewModel / search overlay
    composeTestRule.onNodeWithTag("post_ride_pickup_selector").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 3_000L) {
      viewModel.uiState.value.searchResults.isNotEmpty()
    }
    composeTestRule.onNodeWithTag("search_result_${PanIndiaPlacesDirectory.madhubaniRailwayStation.id}").performClick()
    composeTestRule.waitForIdle()

    viewModel.openSearch(SearchFieldTarget.DROP)
    composeTestRule.waitUntil(timeoutMillis = 3_000L) {
      viewModel.uiState.value.searchResults.isNotEmpty()
    }
    viewModel.selectPlace(PanIndiaPlacesDirectory.rahika, VehicleType.BOLERO)
    composeTestRule.waitUntil(timeoutMillis = 3_000L) {
      viewModel.uiState.value.routeEstimate != null
    }

    composeTestRule.onNodeWithTag("post_ride_landmark_input").performScrollTo().performTextInput("Near Station Chowk")
    composeTestRule.onNodeWithTag("fare_chip_50").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("post_ride_seats_plus").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("publish_ride_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertTrue(publishedCallbackCalled)
    assertNotNull(fakeGateway.lastPublishedDraft)
    assertEquals(50, fakeGateway.lastPublishedDraft?.pricePerSeat)
    assertEquals(8, fakeGateway.lastPublishedDraft?.totalSeats)
    assertEquals(9, fakeGateway.activeRideFlow.value?.pickupGeohash?.length)
    assertEquals(9, fakeGateway.activeRideFlow.value?.dropGeohash?.length)
  }

  @Test
  fun `driver dashboard verifies boarding PIN, blocks cancel when passenger onboard, and completes trip`() {
    val context = RuntimeEnvironment.getApplication()
    val liveRide =
      RideDoc(
        rideId = "ride_live_1",
        userId = "uid_driver",
        driverPhone = "+919835012345",
        driverName = "Ramesh Thakur",
        driverVillage = "Rahika",
        isVerified = true,
        vehicleType = VehicleType.AUTO.name,
        vehicleNumber = "BR-32 PA 4108",
        fromName = "Madhubani Station",
        toName = "Rahika Chowk",
        pickupGeohash = "tuwq3v4x8",
        dropGeohash = "tuwq1r9k2",
        distanceKm = 7.2,
        durationMins = 18,
        departureTimestamp = System.currentTimeMillis() + 600_000L,
        pricePerSeat = 25,
        totalSeats = 4,
        availableSeats = 2,
        status = RideLifecycleStatus.ACTIVE.value,
      )
    val booking =
      RideBookingDoc(
        bookingId = "bkg_1",
        rideId = "ride_live_1",
        driverUserId = "uid_driver",
        passengerUserId = "uid_rider",
        passengerName = "Sita Devi",
        passengerPhone = "+919801122334",
        pickupNote = "Near Temple Gate",
        seatsBooked = 2,
        totalFare = 50,
        boardingPin = "4821",
        status = BookingStatus.CONFIRMED.value,
      )
    val fakeGateway = FakeDriverRideGateway(initialRide = liveRide, initialBookings = listOf(booking))
    val viewModel = DriverRideViewModel(repository = fakeGateway, onlineChecker = { true })

    composeTestRule.setContent {
      DesiRideTheme {
        LaunchedEffect(Unit) {
          viewModel.startObserving("uid_driver", VehicleType.AUTO)
        }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val copy = localizedCopy(AppLanguage.ENGLISH)
        DriverDashboardScreen(
          uiState = uiState,
          driverName = "Ramesh Thakur",
          vehicleType = VehicleType.AUTO,
          vehicleNumber = "BR-32 PA 4108",
          language = AppLanguage.ENGLISH,
          copy = copy,
          onBackClick = {},
          onOpenPostRide = {},
          onCallPassenger = {},
          onAcceptBooking = { b -> viewModel.acceptBooking(context, b) },
          onDeclineBooking = { b, onSuccess -> viewModel.declineBooking(context, b, onSuccess) },
          onVerifyBoardingPin = { b, pin, onSuccess ->
            viewModel.verifyBoardingPin(context, b, pin, onSuccess)
          },
          onClearPinError = viewModel::clearPinError,
          onStartTrip = { viewModel.startTrip(context) },
          onCompleteTrip = { viewModel.completeTrip(context) },
          onCancelRide = { viewModel.cancelRide(context) },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("active_ride_hero_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Live on Map").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("driver_dashboard_list")
      .performScrollToNode(hasTestTag("passenger_card_bkg_1"))
    composeTestRule.onNodeWithTag("accept_booking_bkg_1").performClick()
    composeTestRule.waitForIdle()
    assertEquals(BookingStatus.ACCEPTED.value, fakeGateway.bookingsFlow.value.first().status)

    composeTestRule.onNodeWithTag("verify_pin_bkg_1").performClick()
    composeTestRule.waitForIdle()

    // Wrong PIN shows error
    composeTestRule.onNodeWithTag("verify_pin_input").performTextInput("0000")
    composeTestRule.onNodeWithTag("verify_pin_confirm_button").performClick()
    composeTestRule.waitForIdle()
    assertNotNull(viewModel.uiState.value.pinDialogError)

    // Correct PIN marks passenger onboard and disables Cancel Ride button
    viewModel.verifyBoardingPin(context, booking, "4821") {}
    composeTestRule.waitForIdle()
    assertEquals(BookingStatus.ONBOARD.value, fakeGateway.bookingsFlow.value.first().status)
    assertTrue(viewModel.uiState.value.hasOnboardPassenger)
    composeTestRule.onNodeWithTag("cancel_ride_button").assertIsNotEnabled()

    // Start & complete trip
    viewModel.startTrip(context)
    composeTestRule.waitForIdle()
    assertEquals(RideLifecycleStatus.IN_PROGRESS, fakeGateway.lastStatus)

    viewModel.completeTrip(context)
    composeTestRule.waitForIdle()
    assertEquals(RideLifecycleStatus.COMPLETED, fakeGateway.lastStatus)
    assertFalse(viewModel.uiState.value.hasOnboardPassenger)
    assertEquals(BookingStatus.COMPLETED.value, fakeGateway.bookingsFlow.value.first().status)
  }

  @Test
  fun `verifyBoardingPin rejects CONFIRMED booking before driver accepts it`() {
    val context = RuntimeEnvironment.getApplication()
    val liveRide =
      RideDoc(
        rideId = "ride_live_2",
        userId = "uid_driver",
        driverPhone = "+919835012345",
        driverName = "Ramesh Thakur",
        driverVillage = "Rahika",
        isVerified = true,
        vehicleType = VehicleType.AUTO.name,
        vehicleNumber = "BR-32 PA 4108",
        fromName = "Madhubani Station",
        toName = "Rahika Chowk",
        pickupGeohash = "tuwq3v4x8",
        dropGeohash = "tuwq1r9k2",
        distanceKm = 7.2,
        durationMins = 18,
        departureTimestamp = System.currentTimeMillis() + 600_000L,
        pricePerSeat = 25,
        totalSeats = 4,
        availableSeats = 2,
        status = RideLifecycleStatus.ACTIVE.value,
      )
    val confirmedBooking =
      RideBookingDoc(
        bookingId = "bkg_wait_1",
        rideId = "ride_live_2",
        driverUserId = "uid_driver",
        passengerUserId = "uid_rider",
        passengerName = "Sita Devi",
        passengerPhone = "+919801122334",
        seatsBooked = 1,
        totalFare = 25,
        boardingPin = "4821",
        status = BookingStatus.CONFIRMED.value,
      )
    val fakeGateway =
      FakeDriverRideGateway(initialRide = liveRide, initialBookings = listOf(confirmedBooking))
    val viewModel = DriverRideViewModel(repository = fakeGateway, onlineChecker = { true })

    viewModel.startObserving("uid_driver", VehicleType.AUTO)
    composeTestRule.waitUntil(timeoutMillis = 3_000L) {
      viewModel.uiState.value.bookings.isNotEmpty()
    }

    var onSuccessCalled = false
    viewModel.verifyBoardingPin(context, confirmedBooking, "4821") { onSuccessCalled = true }
    composeTestRule.waitForIdle()

    assertFalse(onSuccessCalled)
    assertNotNull(viewModel.uiState.value.pinDialogError)
    assertEquals(BookingStatus.CONFIRMED.value, fakeGateway.bookingsFlow.value.first().status)
  }
}
