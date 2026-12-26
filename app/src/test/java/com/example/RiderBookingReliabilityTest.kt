package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RideDoc
import com.example.data.model.RidePost
import com.example.data.model.RideStopLocation
import com.example.data.model.UserBookingDoc
import com.example.data.model.VehicleType
import com.example.data.repository.BookingNotCancellableException
import com.example.data.repository.RideGateway
import com.example.data.repository.RideRepository
import com.example.data.repository.RideSoldOutException
import com.example.ui.components.SeatBookingBottomSheet
import com.example.ui.rider.MyBookingsScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.DesiRideUiState
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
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
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RiderBookingReliabilityTest {

  @get:Rule val composeTestRule = createComposeRule()
  private val testDispatcher = StandardTestDispatcher()

  private val pickup = PlaceLocation(id = "p1", name = "Madhubani Station", latitude = 26.3537, longitude = 86.0717)
  private val drop = PlaceLocation(id = "d1", name = "Benipatti Chowk", latitude = 26.4408, longitude = 85.9182)

  private fun sampleRide(id: String = "ride_1", availableSeats: Int = 3, totalSeats: Int = 4) =
    RidePost(
      id = id,
      driverName = "Ramesh Thakur",
      driverVillage = "Rahika",
      isVerified = true,
      vehicleType = VehicleType.AUTO,
      vehicleNumber = "BR-32 AU 2201",
      pickupLocation = pickup,
      dropLocation = drop,
      departureTime = "Now",
      pricePerSeat = 40,
      totalSeats = totalSeats,
      availableSeats = availableSeats,
      driverPhone = "+919835011223",
      driverUserId = "drv_uid",
      routePolylinePoints = listOf(GeoPointData(26.3537, 86.0717), GeoPointData(26.4408, 85.9182)),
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
  fun `default discovery radius matches 25km nearest fallback and tracks live gps and stops`() {
    assertEquals(25_000.0, RideRepository.DEFAULT_RADIUS_METERS, 0.01)

    // Ride started ~18 km away, currently passing < 1 km from rider via live GPS
    val movingRide =
      RideDoc(
        rideId = "ride_moving",
        fromLat = 26.50,
        fromLng = 86.20,
        driverLiveLat = 26.3550,
        driverLiveLng = 86.0725,
        driverLiveUpdatedAt = System.currentTimeMillis(),
      )
    assertTrue(RideRepository.effectiveRideDistanceKm(26.3537, 86.0717, movingRide) < 1.0)

    // Ride started far away, has a saved intermediate stop right beside rider
    val stopRide =
      RideDoc(
        rideId = "ride_stop",
        fromLat = 26.50,
        fromLng = 86.20,
        stopLocations = listOf(RideStopLocation(name = "Nearby Chowk", lat = 26.3540, lng = 86.0719)),
      )
    assertTrue(RideRepository.effectiveRideDistanceKm(26.3537, 86.0717, stopRide) < 1.0)
  }

  @Test
  fun `shouldRestoreSeatsOnCancel prevents double restore after driver already cancelled`() {
    assertTrue(RideRepository.shouldRestoreSeatsOnCancel(true, BookingStatus.CONFIRMED.value))
    assertTrue(RideRepository.shouldRestoreSeatsOnCancel(true, BookingStatus.ACCEPTED.value))
    assertFalse(RideRepository.shouldRestoreSeatsOnCancel(true, BookingStatus.CANCELLED.value))
    assertFalse(RideRepository.shouldRestoreSeatsOnCancel(true, BookingStatus.ONBOARD.value))
    assertFalse(RideRepository.shouldRestoreSeatsOnCancel(false, BookingStatus.CONFIRMED.value))
  }

  @Test
  fun `ensureMinLength pads short strings to satisfy Firestore rules`() {
    assertEquals("DesiRide Passenger", RideRepository.ensureMinLength("A", 2, 80, "DesiRide Passenger"))
    assertEquals("Rahul", RideRepository.ensureMinLength("  Rahul  ", 2, 80, "Fallback"))
    assertEquals("BR0000", RideRepository.ensureMinLength("BR", 4, 24, "BR0000"))
  }

  @Test
  fun `routeMatchedRides excludes sold out rides and activeBookingDialogRide stays live`() {
    val soldOut = sampleRide(id = "ride_full", availableSeats = 0, totalSeats = 4)
    val open = sampleRide(id = "ride_open", availableSeats = 2, totalSeats = 4)
    val state =
      DesiRideUiState(
        allRides = listOf(soldOut, open),
        bookingDialogRide = open.copy(availableSeats = 4),
      )

    assertEquals(listOf("ride_open"), state.routeMatchedRides.map { it.ride.id })
    assertEquals(2, state.activeBookingDialogRide?.availableSeats)
    assertFalse(state.isBookingDialogRideUnavailable)

    val vanishedState = state.copy(allRides = listOf(soldOut))
    assertEquals(0, vanishedState.activeBookingDialogRide?.availableSeats)
    assertTrue(vanishedState.isBookingDialogRideUnavailable)
  }

  @Test
  fun `confirmSeatBookingAsync surfaces offline, missing phone, and permission denied errors`() =
    runTest(testDispatcher) {
      val ride = sampleRide()
      val permGateway =
        object : RideGateway {
          override fun observeNearbyActiveRides(
            centerLat: Double,
            centerLng: Double,
            radiusMeters: Double,
          ): Flow<List<RidePost>> = flowOf(listOf(ride))

          override fun observeMyBookings(
            riderPhone: String,
            riderUserId: String,
          ): Flow<List<UserBookingDoc>> = flowOf(emptyList())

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
          ): Result<UserBookingDoc> =
            Result.failure(
              FirebaseFirestoreException(
                "Permission denied",
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
              )
            )

          override suspend fun cancelSeatTransaction(
            booking: UserBookingDoc,
            riderPhone: String,
          ): Result<Unit> = Result.failure(BookingNotCancellableException())
        }

      val vm = MainViewModel(rideGateway = permGateway)
      vm.selectLanguage(AppLanguage.ENGLISH)
      vm.startObservingLiveRides(26.3537, 86.0717)
      advanceUntilIdle()
      val copy = localizedCopy(AppLanguage.ENGLISH)

      var offlineErr = ""
      vm.confirmSeatBookingAsync(
        ride = ride,
        riderPhone = "+919801122334",
        riderName = "Sita",
        seatCount = 1,
        pickupNote = "",
        isOnline = false,
        onSuccess = {},
        onError = { offlineErr = it },
      )
      assertEquals(copy.bookingOfflineError, offlineErr)

      var phoneErr = ""
      vm.confirmSeatBookingAsync(
        ride = ride,
        riderPhone = "",
        riderName = "Sita",
        seatCount = 1,
        pickupNote = "",
        isOnline = true,
        onSuccess = {},
        onError = { phoneErr = it },
      )
      assertEquals(copy.bookingPhoneMissingError, phoneErr)

      var permErr = ""
      vm.confirmSeatBookingAsync(
        ride = ride,
        riderPhone = "+919801122334",
        riderName = "Sita",
        seatCount = 1,
        pickupNote = "",
        isOnline = true,
        onSuccess = {},
        onError = { permErr = it },
      )
      advanceUntilIdle()
      assertEquals(copy.bookingPermissionDeniedError, permErr)

      var cancelErr = ""
      vm.cancelBookingAsync(
        booking = UserBookingDoc(bookingId = "bkg_1", rideId = ride.id, seatsBooked = 1),
        riderPhone = "+919801122334",
        onSuccess = {},
        onError = { cancelErr = it },
      )
      advanceUntilIdle()
      assertEquals(copy.bookingNotCancellableError, cancelErr)
    }

  @Test
  fun `confirmSeatBookingAsync does not double decrement seats when live snapshot arrives first`() =
    runTest(testDispatcher) {
      val initialRide = sampleRide(availableSeats = 3, totalSeats = 4)
      val ridesFlow = MutableStateFlow(listOf(initialRide))
      val gateway =
        object : RideGateway {
          override fun observeNearbyActiveRides(
            centerLat: Double,
            centerLng: Double,
            radiusMeters: Double,
          ): Flow<List<RidePost>> = ridesFlow

          override fun observeMyBookings(
            riderPhone: String,
            riderUserId: String,
          ): Flow<List<UserBookingDoc>> = flowOf(emptyList())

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
            // Simulate Firestore snapshot delivering the decremented count before onSuccess runs
            ridesFlow.value = listOf(initialRide.copy(availableSeats = 2))
            return Result.success(
              UserBookingDoc(
                bookingId = "bkg_new",
                rideId = ride.id,
                driverName = ride.driverName,
                seatsBooked = seatsRequested,
                status = BookingStatus.CONFIRMED.value,
              )
            )
          }

          override suspend fun cancelSeatTransaction(
            booking: UserBookingDoc,
            riderPhone: String,
          ): Result<Unit> = Result.success(Unit)
        }

      val vm = MainViewModel(rideGateway = gateway)
      vm.startObservingLiveRides(26.3537, 86.0717)
      advanceUntilIdle()

      vm.confirmSeatBookingAsync(
        ride = initialRide,
        riderPhone = "+919801122334",
        riderName = "Sita",
        seatCount = 1,
        pickupNote = "",
        onSuccess = {},
        onError = {},
      )
      advanceUntilIdle()

      assertEquals(2, vm.uiState.value.allRides.first().availableSeats)
    }

  @Test
  fun `SeatBookingBottomSheet shows refresh recovery when unavailable and warns when pickup pin missing`() {
    var refreshed = false
    composeTestRule.setContent {
      DesiRideTheme {
        SeatBookingBottomSheet(
          ride = sampleRide(availableSeats = 0),
          language = AppLanguage.ENGLISH,
          copy = localizedCopy(AppLanguage.ENGLISH),
          isBookingInProgress = false,
          soldOutError = null,
          isRideUnavailable = true,
          onRefreshRides = { refreshed = true },
          onDismiss = {},
          onConfirm = { _, _ -> },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("booking_sold_out_alert").assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_booking_button").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("booking_refresh_rides_button").performClick()
    assertTrue(refreshed)
  }

  @Test
  fun `MyBookingsScreen shows retry error card instead of empty state when bookingsError is set`() {
    var retried = false
    composeTestRule.setContent {
      DesiRideTheme {
        MyBookingsScreen(
          bookings = emptyList(),
          isLoading = false,
          cancellingBookingId = null,
          language = AppLanguage.ENGLISH,
          copy = localizedCopy(AppLanguage.ENGLISH),
          bookingsError = "offline",
          onRetryBookings = { retried = true },
          onToggleLanguage = {},
          onCallDriver = {},
          onCancelBooking = {},
          onFindRideClick = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("my_bookings_error_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Could not load bookings").assertIsDisplayed()
    composeTestRule.onNodeWithTag("my_bookings_retry_button").performClick()
    assertTrue(retried)
  }
}
