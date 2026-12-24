package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DataStoreNotificationPreferencesStore
import com.example.data.local.RecentRoute
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.PlaceLocation
import com.example.data.model.RideBookingDoc
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.VehicleType
import com.example.ui.driver.DriverDashboardScreen
import com.example.ui.screens.RiderHomeScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.DesiRideUiState
import com.example.ui.viewmodel.DriverRideUiState
import com.example.ui.viewmodel.DriverRideViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.util.BoardingPinSecurity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BoardingPinPrivacyAndCleanupTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun boardingPinSecurityHashesAndVerifiesWithLegacyFallback() {
    val bookingId = "bk_privacy_101"
    val pin = "4829"
    val hash = BoardingPinSecurity.hashPin(bookingId, pin)

    assertTrue(BoardingPinSecurity.isValidHash(hash))
    assertTrue(BoardingPinSecurity.verifyPin(bookingId, pin, hash))
    assertFalse(BoardingPinSecurity.verifyPin(bookingId, "1111", hash))
    assertFalse(BoardingPinSecurity.verifyPin("other_booking", pin, hash))
    assertFalse(BoardingPinSecurity.verifyPin(bookingId, "482", hash))

    // Legacy active booking created before hashing still verifies cleanly.
    assertTrue(BoardingPinSecurity.verifyPin(bookingId, pin, "", legacyPlaintextPin = pin))
    assertFalse(BoardingPinSecurity.verifyPin(bookingId, "0000", "", legacyPlaintextPin = pin))
  }

  @Test
  fun driverDashboardHidesBoardingPinAndShowsCompactStatsStrip() {
    val secretPin = "7392"
    val activeRide =
      RideDoc(
        rideId = "ride_driver_1",
        userId = "driver_uid",
        driverPhone = "+919800000001",
        driverName = "Ramesh",
        vehicleType = VehicleType.AUTO.name,
        vehicleNumber = "BR-32 AU 2201",
        fromName = "Station",
        toName = "Benipatti",
        pricePerSeat = 40,
        totalSeats = 4,
        availableSeats = 2,
        status = RideLifecycleStatus.ACTIVE.value,
      )
    val bookings =
      listOf(
        RideBookingDoc(
          bookingId = "bk_1",
          rideId = "ride_driver_1",
          driverUserId = "driver_uid",
          passengerUserId = "pax_1",
          passengerName = "Sita Devi",
          passengerPhone = "+919811111111",
          seatsBooked = 1,
          totalFare = 40,
          boardingPin = secretPin,
          boardingPinHash = BoardingPinSecurity.hashPin("bk_1", secretPin),
          status = BookingStatus.ACCEPTED.value,
        ),
        RideBookingDoc(
          bookingId = "bk_2",
          rideId = "ride_driver_1",
          driverUserId = "driver_uid",
          passengerUserId = "pax_2",
          passengerName = "Mohan",
          passengerPhone = "+919822222222",
          seatsBooked = 1,
          totalFare = 40,
          boardingPinHash = BoardingPinSecurity.hashPin("bk_2", "1234"),
          status = BookingStatus.ONBOARD.value,
        ),
      )

    composeTestRule.setContent {
      DesiRideTheme {
        DriverDashboardScreen(
          driverName = "Ramesh",
          vehicleType = VehicleType.AUTO,
          vehicleNumber = "BR-32 AU 2201",
          uiState =
            DriverRideUiState(
              activeRide = activeRide,
              bookings = bookings,
            ),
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
        )
      }
    }

    composeTestRule.onNodeWithTag("driver_stats_strip").assertIsDisplayed()
    composeTestRule.onNodeWithText("2/4").assertIsDisplayed()
    composeTestRule.onNodeWithText("₹80").assertIsDisplayed()
    composeTestRule.onNodeWithText("1").assertIsDisplayed()

    // Passenger boarding PIN must NEVER appear anywhere on the driver screen.
    assertEquals(
      0,
      composeTestRule.onAllNodesWithText(secretPin, substring = true).fetchSemanticsNodes().size,
    )
    assertEquals(
      0,
      composeTestRule.onAllNodesWithText("Boarding PIN", substring = true).fetchSemanticsNodes().size,
    )
  }

  @Test
  fun driverRideViewModelVerifiesHashedPinWithoutPlaintext() = runTest {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val vm = DriverRideViewModel(repository = null)
    val secretPin = "5618"
    val booking =
      RideBookingDoc(
        bookingId = "bk_hash_only",
        rideId = "ride_1",
        driverUserId = "driver_1",
        passengerUserId = "pax_1",
        passengerName = "Asha",
        passengerPhone = "+919833333333",
        seatsBooked = 1,
        totalFare = 50,
        boardingPin = "",
        boardingPinHash = BoardingPinSecurity.hashPin("bk_hash_only", secretPin),
        status = BookingStatus.ACCEPTED.value,
      )

    var verified = false
    vm.verifyBoardingPin(context, booking, "9999") { verified = true }
    assertFalse(verified)
    assertEquals("WRONG_PIN", vm.uiState.value.pinDialogError)

    vm.clearPinError()
    vm.verifyBoardingPin(context, booking, secretPin) { verified = true }
    // Without an activeRide in memory, verifyBoardingPin returns safely without erroring.
    assertNull(vm.uiState.value.pinDialogError)
  }

  @Test
  fun recentRoutesRoundTripAndApplyDeduplicates() = runTest {
    val from = PlaceLocation("p1", "Madhubani", "मधुबनी", "Station", "Madhubani", "Bihar", 26.35, 86.07)
    val to = PlaceLocation("p2", "Benipatti", "बेनीपट्टी", "Chowk", "Madhubani", "Bihar", 26.44, 85.91)
    val route = RecentRoute(from = from, to = to, lastUsedAt = 1_700_000_000_000L)

    val encoded = DataStoreNotificationPreferencesStore.encodeRecentRoutesJson(listOf(route))
    val decoded = DataStoreNotificationPreferencesStore.decodeRecentRoutesJson(encoded)
    assertEquals(1, decoded.size)
    assertEquals("Madhubani", decoded.first().from.name)
    assertEquals("Benipatti", decoded.first().to.name)

    val vm = MainViewModel()
    vm.applyRecentRoute(route)
    assertEquals("Madhubani", vm.uiState.value.pickupLocation?.name)
    assertEquals("Benipatti", vm.uiState.value.dropLocation?.name)
    assertEquals(1, vm.uiState.value.recentRoutes.size)

    // Re-applying the same route keeps list deduplicated.
    vm.applyRecentRoute(route)
    assertEquals(1, vm.uiState.value.recentRoutes.size)
  }

  @Test
  fun riderHomeScreenShowsRecentRoutesAndRemovesZeroCommissionBanner() {
    val from = PlaceLocation("p1", "Madhubani", "मधुबनी", "Station", "Madhubani", "Bihar", 26.35, 86.07)
    val to = PlaceLocation("p2", "Darbhanga", "दरभंगा", "Bus Stand", "Darbhanga", "Bihar", 26.15, 85.89)
    val route = RecentRoute(from = from, to = to, lastUsedAt = 1_700_000_000_000L)

    composeTestRule.setContent {
      DesiRideTheme {
        RiderHomeScreen(
          uiState =
            DesiRideUiState(
              selectedLanguage = AppLanguage.ENGLISH,
              recentRoutes = listOf(route),
            ),
          language = AppLanguage.ENGLISH,
          copy = localizedCopy(AppLanguage.ENGLISH),
        )
      }
    }

    composeTestRule
      .onNodeWithTag("rider_rides_list")
      .performTouchInput { swipeUp(startY = 250f, endY = -1200f) }
    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithTag("rider_rides_list")
      .performScrollToNode(hasTestTag("recent_routes_row"))
    composeTestRule.onNodeWithTag("recent_routes_row").assertIsDisplayed()
    assertEquals(
      0,
      composeTestRule.onAllNodesWithTag("zero_commission_banner").fetchSemanticsNodes().size,
    )
    composeTestRule.onNodeWithText("Madhubani → Darbhanga").assertIsDisplayed()
  }
}
