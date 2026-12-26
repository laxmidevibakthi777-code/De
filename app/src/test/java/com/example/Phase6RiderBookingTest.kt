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
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RidePost
import com.example.data.model.UserBookingDoc
import com.example.data.model.VehicleType
import com.example.data.repository.RideGateway
import com.example.data.repository.RideSoldOutException
import com.example.ui.rider.MyBookingsScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
class Phase6RiderBookingTest {

  @get:Rule val composeTestRule = createComposeRule()
  private val testDispatcher = StandardTestDispatcher()

  private val sampleRide =
    RidePost(
      id = "ride_live_101",
      driverName = "Ramesh Thakur",
      driverVillage = "Rahika",
      isVerified = true,
      vehicleType = VehicleType.AUTO,
      vehicleNumber = "BR-32 AU 2201",
      pickupLocation =
        PlaceLocation(
          id = "p1",
          name = "Madhubani Station",
          latitude = 26.3537,
          longitude = 86.0717,
        ),
      dropLocation =
        PlaceLocation(
          id = "d1",
          name = "Benipatti Chowk",
          latitude = 26.4408,
          longitude = 85.9182,
        ),
      departureTime = "Now",
      pricePerSeat = 40,
      totalSeats = 3,
      availableSeats = 2,
      driverPhone = "+919835011223",
      driverUserId = "drv_uid",
      routePolylinePoints =
        listOf(
          GeoPointData(26.3537, 86.0717),
          GeoPointData(26.3910, 85.9950),
          GeoPointData(26.4408, 85.9182),
        ),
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
  fun `sold out transaction surfaces bilingual error without crashing`() =
    runTest(testDispatcher) {
      val soldOutGateway =
        object : RideGateway {
          override fun observeNearbyActiveRides(
            centerLat: Double,
            centerLng: Double,
            radiusMeters: Double,
          ): Flow<List<RidePost>> = flowOf(listOf(sampleRide))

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
          ): Result<UserBookingDoc> = Result.failure(RideSoldOutException())

          override suspend fun cancelSeatTransaction(
            booking: UserBookingDoc,
            riderPhone: String,
          ): Result<Unit> = Result.success(Unit)
        }

      val vm = MainViewModel(rideGateway = soldOutGateway)
      vm.startObservingLiveRides(26.3537, 86.0717)
      advanceUntilIdle()
      vm.selectLanguage(AppLanguage.ENGLISH)
      vm.openBookingDialog(sampleRide)

      var errorShown: String? = null
      vm.confirmSeatBookingAsync(
        ride = sampleRide,
        riderPhone = "+919801122334",
        riderName = "Sita Devi",
        seatCount = 2,
        pickupNote = "Near Shiv Mandir",
        onSuccess = {},
        onError = { errorShown = it },
      )
      advanceUntilIdle()

      assertNotNull(errorShown)
      assertTrue(errorShown!!.contains("Seat just sold out"))
      assertEquals(errorShown, vm.uiState.value.bookingSoldOutError)
      assertEquals(false, vm.uiState.value.isBookingInProgress)
    }

  @Test
  fun `selecting ride card toggles its saved route polyline preview`() =
    runTest(testDispatcher) {
      val vm = MainViewModel()
      vm.selectRideCard(sampleRide)
      assertEquals(sampleRide.id, vm.uiState.value.selectedRideId)
      assertEquals(3, vm.uiState.value.selectedRidePolyline.size)

      vm.selectRideCard(sampleRide)
      assertEquals(null, vm.uiState.value.selectedRideId)
      assertTrue(vm.uiState.value.selectedRidePolyline.isEmpty())
    }

  @Test
  fun `MyBookingsScreen shows Boarding PIN, Cash UPI banner, and cancel dialog hides cancel when onboard`() {
    val confirmedBooking =
      UserBookingDoc(
        bookingId = "bkg_c1",
        rideId = "ride_1",
        driverUserId = "drv_1",
        passengerUserId = "uid_1",
        driverPhone = "+919835011223",
        driverName = "Ramesh Thakur",
        vehicleNumber = "BR-32 AU 2201",
        vehicleType = VehicleType.AUTO.name,
        fromName = "Madhubani Station",
        toName = "Benipatti Chowk",
        pickupNote = "Near Mandir",
        seatsBooked = 2,
        totalFare = 80,
        boardingPin = "7392",
        status = BookingStatus.CONFIRMED.value,
      )
    val onboardBooking =
      confirmedBooking.copy(
        bookingId = "bkg_o1",
        boardingPin = "5140",
        status = BookingStatus.ONBOARD.value,
      )

    var cancelledId: String? = null

    composeTestRule.setContent {
      DesiRideTheme {
        MyBookingsScreen(
          bookings = listOf(confirmedBooking, onboardBooking),
          isLoading = false,
          cancellingBookingId = null,
          language = AppLanguage.ENGLISH,
          copy = localizedCopy(AppLanguage.ENGLISH),
          onToggleLanguage = {},
          onCallDriver = {},
          onCancelBooking = { cancelledId = it.bookingId },
          onFindRideClick = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("7392").assertIsDisplayed()
    composeTestRule.onNodeWithText("Pay ₹80 Cash or UPI directly to Driver").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("my_bookings_list")
      .performScrollToNode(hasTestTag("my_booking_cancel_bkg_c1"))
    composeTestRule.onNodeWithTag("my_booking_cancel_bkg_c1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("my_booking_cancel_bkg_o1").assertDoesNotExist()

    // Tap Cancel -> confirm dialog
    composeTestRule.onNodeWithTag("my_booking_cancel_bkg_c1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_cancel_seat_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals("bkg_c1", cancelledId)
  }
}
