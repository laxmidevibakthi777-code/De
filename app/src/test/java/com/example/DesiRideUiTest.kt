package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.MainViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class DesiRideUiTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `launches Pan-India map dashboard in Hindi, toggles English, books live ride, and views Boarding PIN in My Bookings`() {
    val fakeGateway = TestRideGateway(TestRideFixtures.rides())
    val mainViewModel =
      MainViewModel(
        rideGateway = fakeGateway,
        onlineChecker = { true },
      )
    mainViewModel.startObservingLiveRides(26.3537, 86.0717)

    composeTestRule.setContent {
      DesiRideTheme {
        DesiRideApp(
          mainViewModel = mainViewModel,
          userId = "uid_test",
          isAdmin = true,
          boundPhoneNumber = "+919835012345",
          boundFullName = "Ramesh",
        )
      }
    }
    composeTestRule.waitForIdle()

    // Floating Top Bar, Map canvas, Floating Map Buttons, Search bars & Vehicle chips visible
    composeTestRule.onNodeWithTag("osmdroid_map_view").assertIsDisplayed()
    composeTestRule.onNodeWithTag("detected_city_pill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("my_location_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pick_on_map_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pickup_search_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("drop_search_bar").assertIsDisplayed()

    // Toggle to English
    composeTestRule.onNodeWithTag("language_toggle_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("My Location").assertIsDisplayed()
    composeTestRule.onNodeWithText("Pick on Map").assertIsDisplayed()

    // Expand BottomSheet, verify Quick/Instant Ride is removed and Best Match card appears
    composeTestRule
      .onNodeWithTag("rider_rides_list")
      .performTouchInput { swipeUp(startY = 250f, endY = -1200f) }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("mode_tab_instant").assertDoesNotExist()
    composeTestRule.onNodeWithTag("booking_mode_switcher").assertDoesNotExist()
    composeTestRule
      .onNodeWithTag("rider_rides_list")
      .performScrollToNode(hasTestTag("best_match_ride_card"))
    composeTestRule.onNodeWithTag("best_match_ride_card").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("rider_rides_list")
      .performScrollToNode(hasTestTag("book_seat_ride_mdbn_01"))
    composeTestRule.onNodeWithTag("book_seat_ride_mdbn_01").performClick()
    composeTestRule.waitForIdle()

    // Fill optional pickup landmark note & confirm booking bottom sheet
    composeTestRule.onNodeWithTag("booking_pickup_note_input").performScrollTo().performTextInput("Near Shiv Mandir")
    composeTestRule.onNodeWithTag("confirm_booking_button").performScrollTo().performClick()
    composeTestRule.mainClock.advanceTimeBy(600L)
    composeTestRule.waitForIdle()

    // Automatically navigates to My Bookings showing Boarding PIN 4829 & 3 action buttons
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      try {
        composeTestRule.onNodeWithTag("my_bookings_list").assertIsDisplayed()
        true
      } catch (_: Throwable) {
        false
      }
    }
    composeTestRule.onNodeWithText("4829").assertIsDisplayed()
    composeTestRule.onNodeWithTag("my_booking_call_bkg_test_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("my_booking_whatsapp_bkg_test_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("my_booking_cancel_bkg_test_1").performScrollTo().assertIsDisplayed()

    // Switch to Driver Gate screen
    composeTestRule.onNodeWithTag("nav_tab_driver").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("driver_gate_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("start_driver_kyc_button").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `opening Pickup search sheet allows searching Connaught Place across India and picking on map`() {
    composeTestRule.setContent {
      DesiRideTheme {
        DesiRideApp()
      }
    }
    composeTestRule.waitForIdle()

    // Switch to English
    composeTestRule.onNodeWithTag("language_toggle_button").performClick()
    composeTestRule.waitForIdle()

    // Open Pickup search overlay
    composeTestRule.onNodeWithTag("pickup_search_bar").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("location_search_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("use_current_gps_button").assertIsDisplayed()

    // Search for Connaught Place (Delhi) via debounced search
    composeTestRule.onNodeWithTag("location_search_input").performTextInput("Connaught")
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      try {
        composeTestRule
          .onNodeWithTag("location_search_results_list")
          .performScrollToNode(hasTestTag("search_result_in_del_cp"))
        true
      } catch (_: Throwable) {
        false
      }
    }
    composeTestRule.onNodeWithTag("search_result_in_del_cp").performClick()
    composeTestRule.waitForIdle()

    // Open Pick-on-Map flow from floating button
    composeTestRule.onNodeWithTag("pick_on_map_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("map_pin_confirm_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_map_pin_button").performClick()
    composeTestRule.waitForIdle()
  }
}
