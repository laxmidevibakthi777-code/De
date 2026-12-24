package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.local.NotificationPreferencesStore
import com.example.data.local.NotificationPrefs
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.UserBookingDoc
import com.example.ui.components.SessionProfileDialog
import com.example.ui.rider.MyBookingsScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class NotificationUiTest {

  @get:Rule val composeTestRule = createComposeRule()
  private val testDispatcher = StandardTestDispatcher()

  private class FakePrefsStore : NotificationPreferencesStore {
    val prefs = MutableStateFlow(NotificationPrefs())

    override val prefsFlow: Flow<NotificationPrefs> = prefs

    override suspend fun setAlertsEnabled(enabled: Boolean) {
      prefs.value = prefs.value.copy(alertsEnabled = enabled)
    }

    override suspend fun setSoundEnabled(enabled: Boolean) {
      prefs.value = prefs.value.copy(soundEnabled = enabled)
    }

    override suspend fun setVibrationEnabled(enabled: Boolean) {
      prefs.value = prefs.value.copy(vibrationEnabled = enabled)
    }

    override suspend fun setDriverUpiId(upiId: String) {
      prefs.value = prefs.value.copy(driverUpiId = upiId)
    }

    override suspend fun setDarkTheme(enabled: Boolean) {
      prefs.value = prefs.value.copy(isDarkTheme = enabled)
    }

    override suspend fun setEmergencyContacts(contacts: List<String>) {
      prefs.value = prefs.value.copy(emergencyContacts = contacts)
    }
  }

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun myBookingsScreen_showsWaitingAndAcceptedBadgesWithPinGuidance() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    val waiting =
      UserBookingDoc(
        bookingId = "b_wait",
        rideId = "r1",
        driverName = "Ramesh",
        fromName = "Rahika",
        toName = "Station",
        seatsBooked = 1,
        totalFare = 25,
        boardingPin = "1122",
        status = BookingStatus.CONFIRMED.value,
      )
    val accepted =
      UserBookingDoc(
        bookingId = "b_acc",
        rideId = "r2",
        driverName = "Suresh",
        fromName = "Town",
        toName = "Hospital",
        seatsBooked = 2,
        totalFare = 50,
        boardingPin = "3344",
        status = BookingStatus.ACCEPTED.value,
      )

    composeTestRule.setContent {
      DesiRideTheme {
        MyBookingsScreen(
          bookings = listOf(waiting, accepted),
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

    composeTestRule.onNodeWithText(copy.statusWaitingForDriverLabel).assertIsDisplayed()
    composeTestRule.onNodeWithText(copy.pinWaitForAcceptInstruction).assertIsDisplayed()
    composeTestRule.onNodeWithText(copy.statusAcceptedByDriverLabel).assertIsDisplayed()
    composeTestRule.onNodeWithText(copy.pinAcceptedShareInstruction).assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("my_bookings_list")
      .performScrollToNode(hasTestTag("my_booking_cancel_b_wait"))
    composeTestRule.onNodeWithTag("my_booking_cancel_b_wait").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("my_bookings_list")
      .performScrollToNode(hasTestTag("my_booking_cancel_b_acc"))
    composeTestRule.onNodeWithTag("my_booking_cancel_b_acc").assertIsDisplayed()
  }

  @Test
  fun sessionProfileDialog_notificationTogglesWorkAndDisableDependentSwitches() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    var prefs by mutableStateOf(NotificationPrefs())

    composeTestRule.setContent {
      DesiRideTheme {
        SessionProfileDialog(
          phoneNumber = "+919801122334",
          fullName = "Priya",
          carrierName = "Jio",
          notificationPrefs = prefs,
          onSetAlertsEnabled = { prefs = prefs.copy(alertsEnabled = it) },
          onSetSoundEnabled = { prefs = prefs.copy(soundEnabled = it) },
          onSetVibrationEnabled = { prefs = prefs.copy(vibrationEnabled = it) },
          copy = copy,
          onDismiss = {},
          onLogoutRebindSim = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("notification_settings_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notif_sound_switch").assertIsEnabled()
    composeTestRule.onNodeWithTag("notif_vibration_switch").assertIsEnabled()
    composeTestRule.onNodeWithTag("notif_test_button").assertIsEnabled()

    // Toggle master alerts switch off -> disables Sound, Vibration, and Test button
    composeTestRule.onNodeWithTag("notif_alerts_switch").performClick()
    composeTestRule.waitForIdle()
    assertEquals(false, prefs.alertsEnabled)
    composeTestRule.onNodeWithTag("notif_sound_switch").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("notif_vibration_switch").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("notif_test_button").assertIsNotEnabled()
  }

  @Test
  fun mainViewModel_updatesThemeContactsAndPersistsDriverUpiId() = runTest(testDispatcher) {
    val store = FakePrefsStore()
    val vm = MainViewModel(notificationPreferencesStore = store)
    advanceUntilIdle()

    vm.toggleTheme()
    vm.addEmergencyContact("+91 9876543210")
    vm.setDriverUpiId("ramesh@okicici")
    advanceUntilIdle()

    assertTrue(vm.uiState.value.isDarkTheme)
    assertTrue(vm.uiState.value.emergencyContacts.contains("+91 9876543210"))
    assertEquals("ramesh@okicici", store.prefs.value.driverUpiId)
    assertEquals("ramesh@okicici", vm.uiState.value.driverUpiId)

    vm.removeEmergencyContact("+91 9876543210")
    advanceUntilIdle()
    assertTrue(!vm.uiState.value.emergencyContacts.contains("+91 9876543210"))
  }
}
