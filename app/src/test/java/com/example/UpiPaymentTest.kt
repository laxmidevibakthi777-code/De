package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.RideBookingDoc
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.UserBookingDoc
import com.example.data.model.VehicleType
import com.example.ui.driver.DriverDashboardScreen
import com.example.ui.rider.MyBookingsScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.DriverRideUiState
import com.example.util.QrCodeGenerator
import com.example.util.UpiPaymentHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class UpiPaymentTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun resolveDriverVpa_prefersValidCustomVpaElsePhone() {
    assertEquals(
      "ramesh.kumar@okaxis",
      UpiPaymentHelper.resolveDriverVpa("+91 9876543210", "ramesh.kumar@okaxis"),
    )
    assertEquals(
      "9876543210@upi",
      UpiPaymentHelper.resolveDriverVpa("+91 98765 43210", null),
    )
    assertEquals(
      "9876543210@upi",
      UpiPaymentHelper.resolveDriverVpa("9876543210", "invalid"),
    )
    assertEquals(
      "desiride.driver@upi",
      UpiPaymentHelper.resolveDriverVpa("", ""),
    )
  }

  @Test
  fun buildUpiUri_formatsStandardIndianUpiParameters() {
    val uri =
      UpiPaymentHelper.buildUpiUri(
        driverPhone = "+919876543210",
        driverName = "Ramesh Yadav",
        amount = 45,
        customVpa = "ramesh@ybl",
      )
    assertEquals("upi", uri.scheme)
    assertEquals("pay", uri.host)
    assertEquals("ramesh@ybl", uri.getQueryParameter("pa"))
    assertEquals("Ramesh Yadav", uri.getQueryParameter("pn"))
    assertEquals("45.00", uri.getQueryParameter("am"))
    assertEquals("INR", uri.getQueryParameter("cu"))
    assertEquals("Desiride Fare", uri.getQueryParameter("tn"))
  }

  @Test
  fun generateQrBitmap_returnsBitmapForUpiPayload() {
    assertNull(QrCodeGenerator.generateQrBitmap("   "))
    val bitmap =
      UpiPaymentHelper.generateUpiQrBitmap(
        driverPhone = "9876543210",
        driverName = "Suresh",
        amount = 60,
        sizePx = 256,
      )
    assertNotNull(bitmap)
    assertEquals(256, bitmap!!.width)
    assertEquals(256, bitmap.height)
  }

  @Test
  fun myBookingsScreen_showsPayViaUpiButtonForActiveBooking() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    val booking =
      UserBookingDoc(
        bookingId = "bk_upi_1",
        rideId = "ride_1",
        driverPhone = "9876543210",
        driverName = "Ramesh",
        vehicleNumber = "BR32AA1234",
        vehicleType = VehicleType.E_RICKSHAW.name,
        fromName = "Madhubani",
        toName = "Darbhanga",
        seatsBooked = 2,
        totalFare = 80,
        boardingPin = "4821",
        status = BookingStatus.ACCEPTED.value,
      )

    composeTestRule.setContent {
      DesiRideTheme {
        MyBookingsScreen(
          bookings = listOf(booking),
          isLoading = false,
          cancellingBookingId = null,
          language = AppLanguage.ENGLISH,
          copy = copy,
          onToggleLanguage = {},
          onCallDriver = {},
          onCancelBooking = {},
          onFindRideClick = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("my_booking_pay_upi_bk_upi_1").assertIsDisplayed()
    composeTestRule.onNodeWithText("Pay via UPI • ₹80").assertIsDisplayed()
  }

  @Test
  fun driverDashboardScreen_opensQrCollectionDialogWithCustomVpa() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    val activeRide =
      RideDoc(
        rideId = "ride_qr_1",
        userId = "driver_1",
        driverPhone = "9876543210",
        driverName = "Ramesh",
        vehicleNumber = "BR32AA1234",
        vehicleType = VehicleType.E_RICKSHAW.name,
        fromName = "Madhubani",
        toName = "Sakri",
        pricePerSeat = 40,
        totalSeats = 4,
        availableSeats = 2,
        status = RideLifecycleStatus.ACTIVE.value,
      )
    val booking =
      RideBookingDoc(
        bookingId = "bk_qr_1",
        rideId = "ride_qr_1",
        passengerName = "Asha",
        passengerPhone = "9999911111",
        seatsBooked = 2,
        totalFare = 80,
        boardingPin = "1234",
        status = BookingStatus.ACCEPTED.value,
      )
    var savedVpa: String? = null

    composeTestRule.setContent {
      DesiRideTheme {
        DriverDashboardScreen(
          uiState =
            DriverRideUiState(
              activeRide = activeRide,
              bookings = listOf(booking),
            ),
          driverName = "Ramesh",
          vehicleType = VehicleType.E_RICKSHAW,
          vehicleNumber = "BR32AA1234",
          language = AppLanguage.ENGLISH,
          copy = copy,
          onBackClick = {},
          onOpenPostRide = {},
          onCallPassenger = {},
          onAcceptBooking = {},
          onDeclineBooking = { _, _ -> },
          onVerifyBoardingPin = { _, _, _ -> },
          onClearPinError = {},
          onStartTrip = {},
          onCompleteTrip = {},
          onCancelRide = {},
          driverUpiId = "ramesh@okicici",
          onSaveDriverUpiId = { savedVpa = it },
        )
      }
    }

    composeTestRule.onNodeWithTag("show_total_qr_button").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithText(copy.driverQrDialogTitle).assertIsDisplayed()
    composeTestRule.onNodeWithText("ramesh@okicici").assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithText("₹80").fetchSemanticsNodes().isNotEmpty())
    composeTestRule.onNodeWithTag("copy_vpa_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("close_qr_dialog_button").performClick()
    assertTrue(savedVpa == null)
  }
}
