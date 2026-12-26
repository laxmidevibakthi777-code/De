package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.DriverRideUtils
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.PostRideDraft
import com.example.data.model.RideBookingDoc
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.RidePolylinePoint
import com.example.data.model.RidePost
import com.example.data.model.UserBookingDoc
import com.example.data.model.VehicleType
import com.example.data.repository.DriverRideGateway
import com.example.data.repository.RideGateway
import com.example.ui.driver.DriverDashboardScreen
import com.example.ui.rider.MyBookingsScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.DriverRideUiState
import com.example.ui.viewmodel.DriverRideViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.util.LocationFetchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiveDriverTrackingTest {

  @get:Rule val composeTestRule = createComposeRule()
  private val testDispatcher = StandardTestDispatcher()

  private val sampleRideDoc =
    RideDoc(
      rideId = "ride_track_101",
      userId = "driver_uid_1",
      driverPhone = "+919835011223",
      driverName = "Ramesh Thakur",
      driverVillage = "Rahika",
      isVerified = true,
      vehicleType = VehicleType.AUTO.name,
      vehicleNumber = "BR-32 AU 2201",
      fromName = "Madhubani Station",
      fromLat = 26.3537,
      fromLng = 86.0717,
      pickupGeohash = "tuwq3v4x8",
      toName = "Benipatti Chowk",
      toLat = 26.4408,
      toLng = 85.9182,
      dropGeohash = "tuwp9x2m1",
      routePolylinePoints =
        listOf(
          RidePolylinePoint(26.3537, 86.0717),
          RidePolylinePoint(26.4408, 85.9182),
        ),
      distanceKm = 18.0,
      durationMins = 36,
      departureTimestamp = 1_750_000_000_000L,
      pricePerSeat = 40,
      totalSeats = 3,
      availableSeats = 2,
      status = RideLifecycleStatus.IN_PROGRESS.value,
      driverLiveLat = 26.3650,
      driverLiveLng = 86.0500,
      driverLiveUpdatedAt = System.currentTimeMillis() - 5_000L,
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
  fun `driver live broadcast throttles stationary polls and emits on movement`() =
    runTest(testDispatcher) {
      val context = RuntimeEnvironment.getApplication()
      val activeRideFlow = MutableStateFlow<RideDoc?>(sampleRideDoc.copy(driverLiveLat = null, driverLiveLng = null, driverLiveUpdatedAt = 0L))
      val pushedUpdates = mutableListOf<Triple<String, Double, Double>>()

      val fakeDriverRepo =
        object : DriverRideGateway {
          override fun observeActiveDriverRide(driverUserId: String): Flow<RideDoc?> = activeRideFlow

          override fun observeRideBookings(rideId: String, driverUserId: String): Flow<List<RideBookingDoc>> =
            flowOf(emptyList())

          override suspend fun publishRide(draft: PostRideDraft): Result<RideDoc> = error("unused")

          override suspend fun updateRideStatus(rideId: String, newStatus: RideLifecycleStatus): Result<Unit> =
            Result.success(Unit)

          override suspend fun acceptBooking(rideId: String, booking: RideBookingDoc): Result<Unit> =
            Result.success(Unit)

          override suspend fun declineBooking(rideId: String, booking: RideBookingDoc): Result<Unit> =
            Result.success(Unit)

          override suspend fun verifyAndMarkPassengerOnboard(rideId: String, bookingId: String): Result<Unit> =
            Result.success(Unit)

          override suspend fun completeAllOnboardBookings(rideId: String, bookings: List<RideBookingDoc>): Result<Unit> =
            Result.success(Unit)

          override suspend fun updateDriverLiveLocation(
            rideId: String,
            latitude: Double,
            longitude: Double,
            updatedAtMillis: Long,
          ): Result<Unit> {
            pushedUpdates.add(Triple(rideId, latitude, longitude))
            return Result.success(Unit)
          }
        }

      var currentPoint = GeoPointData(26.3540, 86.0700)
      var clock = 1_750_000_000_000L

      val vm =
        DriverRideViewModel(
          repository = fakeDriverRepo,
          onlineChecker = { true },
          locationFetcher = { LocationFetchResult.Success(currentPoint, accuracyMeters = 12f) },
          liveBroadcastPollIntervalMs = 5_000L,
          clockMs = { clock },
        )

      vm.startObserving(driverUserId = "driver_uid_1", vehicleType = VehicleType.AUTO)
      vm.setLiveLocationForegroundContext(context, isForeground = true)
      runCurrent()

      // First poll pushes immediately
      assertEquals(1, pushedUpdates.size)
      assertTrue(vm.uiState.value.isLiveLocationBroadcasting)

      // Poll 5s later with < 20m movement and < 20s elapsed -> throttled (no extra write)
      clock += 5_000L
      advanceTimeBy(5_000L)
      runCurrent()
      assertEquals(1, pushedUpdates.size)

      // Driver moves ~600m -> triggers new GPS broadcast write
      currentPoint = GeoPointData(26.3595, 86.0650)
      clock += 5_000L
      advanceTimeBy(5_000L)
      runCurrent()
      assertEquals(2, pushedUpdates.size)
      assertEquals(26.3595, pushedUpdates.last().second, 0.0001)

      // Backgrounding stops broadcasting loop (Play Policy foreground-only guarantee)
      vm.setLiveLocationForegroundContext(context, isForeground = false)
      runCurrent()
      assertFalse(vm.uiState.value.isLiveLocationBroadcasting)

      // Clean up coroutine inside VM before runTest exits
      activeRideFlow.value = null
      runCurrent()
    }

  @Test
  fun `MainViewModel observes live RideDoc for active bookings and stops when cancelled`() =
    runTest(testDispatcher) {
      val bookingsFlow =
        MutableStateFlow(
          listOf(
            UserBookingDoc(
              bookingId = "bkg_live_1",
              rideId = "ride_track_101",
              driverUserId = "driver_uid_1",
              passengerUserId = "rider_uid_1",
              driverPhone = "+919835011223",
              driverName = "Ramesh Thakur",
              vehicleNumber = "BR-32 AU 2201",
              vehicleType = VehicleType.AUTO.name,
              fromName = "Madhubani Station",
              toName = "Benipatti Chowk",
              seatsBooked = 1,
              totalFare = 40,
              boardingPin = "4821",
              status = BookingStatus.ACCEPTED.value,
            )
          )
        )
      val rideDocFlow = MutableStateFlow<RideDoc?>(sampleRideDoc)

      val fakeGateway =
        object : RideGateway {
          override fun observeNearbyActiveRides(
            centerLat: Double,
            centerLng: Double,
            radiusMeters: Double,
          ): Flow<List<RidePost>> = flowOf(emptyList())

          override fun observeMyBookings(riderPhone: String, riderUserId: String): Flow<List<UserBookingDoc>> =
            bookingsFlow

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
          ): Result<UserBookingDoc> = error("unused")

          override suspend fun cancelSeatTransaction(
            booking: UserBookingDoc,
            riderPhone: String,
          ): Result<Unit> = Result.success(Unit)

          override fun observeRideById(rideId: String): Flow<RideDoc?> =
            if (rideId == "ride_track_101") rideDocFlow else flowOf(null)
        }

      val vm = MainViewModel(rideGateway = fakeGateway)
      vm.startObservingMyBookings("+919801122334", "rider_uid_1")
      runCurrent()

      val tracked = vm.uiState.value.trackedRidesById["ride_track_101"]
      assertEquals(26.3650, tracked?.driverLiveLat ?: 0.0, 0.0001)

      // Live coordinate updates propagate to state
      rideDocFlow.value = sampleRideDoc.copy(driverLiveLat = 26.3700, driverLiveLng = 86.0400)
      runCurrent()
      assertEquals(26.3700, vm.uiState.value.trackedRidesById["ride_track_101"]?.driverLiveLat ?: 0.0, 0.0001)

      // Booking completion clears tracked ride entry
      bookingsFlow.value = listOf(bookingsFlow.value.first().copy(status = BookingStatus.COMPLETED.value))
      runCurrent()
      assertTrue(vm.uiState.value.trackedRidesById.isEmpty())
    }

  @Test
  fun `MyBookingsScreen shows live ETA panel and opens full screen tracking dialog`() {
    val activeBooking =
      UserBookingDoc(
        bookingId = "bkg_ui_track_1",
        rideId = "ride_track_101",
        driverUserId = "driver_uid_1",
        passengerUserId = "rider_uid_1",
        driverPhone = "+919835011223",
        driverName = "Ramesh Thakur",
        vehicleNumber = "BR-32 AU 2201",
        vehicleType = VehicleType.AUTO.name,
        fromName = "Madhubani Station",
        toName = "Benipatti Chowk",
        seatsBooked = 1,
        totalFare = 40,
        boardingPin = "4821",
        status = BookingStatus.ACCEPTED.value,
      )

    composeTestRule.setContent {
      DesiRideTheme {
        MyBookingsScreen(
          bookings = listOf(activeBooking),
          isLoading = false,
          cancellingBookingId = null,
          language = AppLanguage.ENGLISH,
          copy = localizedCopy(AppLanguage.ENGLISH),
          onToggleLanguage = {},
          onCallDriver = {},
          onCancelBooking = {},
          onFindRideClick = {},
          trackedRidesById = mapOf("ride_track_101" to sampleRideDoc),
        )
      }
    }

    composeTestRule.onNodeWithTag("my_bookings_list")
      .performScrollToNode(hasTestTag("track_driver_button_bkg_ui_track_1"))
    composeTestRule.onNodeWithTag("live_tracking_panel_bkg_ui_track_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("track_driver_button_bkg_ui_track_1").assertIsDisplayed().performClick()

    composeTestRule.onNodeWithTag("live_driver_tracking_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("Live Tracking").assertIsDisplayed()
    composeTestRule.onNodeWithTag("close_live_tracking_button").performClick()
    composeTestRule.onNodeWithTag("live_driver_tracking_dialog").assertDoesNotExist()
  }

  @Test
  fun `DriverDashboardScreen displays live GPS toggle and invokes callback`() {
    var toggled = 0
    composeTestRule.setContent {
      DesiRideTheme {
        DriverDashboardScreen(
          uiState = DriverRideUiState(activeRide = sampleRideDoc, isLiveLocationSharingEnabled = true),
          driverName = "Ramesh Thakur",
          vehicleType = VehicleType.AUTO,
          vehicleNumber = "BR-32 AU 2201",
          language = AppLanguage.ENGLISH,
          copy = localizedCopy(AppLanguage.ENGLISH),
          onBackClick = {},
          onOpenPostRide = {},
          onCallPassenger = {},
          onVerifyBoardingPin = { _, _, _ -> },
          onClearPinError = {},
          onStartTrip = {},
          onCompleteTrip = {},
          onCancelRide = {},
          onToggleLiveLocationSharing = { toggled++ },
        )
      }
    }

    composeTestRule
      .onNodeWithTag("driver_dashboard_list")
      .performScrollToNode(hasTestTag("open_full_route_maps_button"))
    composeTestRule.onNodeWithTag("open_full_route_maps_button").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("driver_dashboard_list")
      .performScrollToNode(hasTestTag("driver_live_gps_toggle"))
    composeTestRule.onNodeWithTag("driver_live_gps_toggle").assertIsDisplayed().performClick()
    assertEquals(1, toggled)
  }

  @Test
  fun `DriverRideUtils ETA and freshness helpers produce sensible results`() {
    val eta = DriverRideUtils.estimateEtaMinutes(distanceKm = 5.0, vehicleType = VehicleType.E_RICKSHAW)
    assertEquals(15, eta)
    val now = 1_750_000_100_000L
    assertEquals("Just now", DriverRideUtils.formatTrackingFreshness(now - 4_000L, now, AppLanguage.ENGLISH))
    assertEquals("45s ago", DriverRideUtils.formatTrackingFreshness(now - 45_000L, now, AppLanguage.ENGLISH))
    assertEquals("2 मिनट पहले", DriverRideUtils.formatTrackingFreshness(now - 130_000L, now, AppLanguage.HINDI))
  }
}
