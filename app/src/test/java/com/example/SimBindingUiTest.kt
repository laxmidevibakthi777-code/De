package com.example

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.PinSecurity
import com.example.data.local.SimBindingRecord
import com.example.data.local.SimBindingStore
import com.example.data.model.AppLanguage
import com.example.data.repository.MissedCallSession
import com.example.data.repository.MissedCallStatus
import com.example.data.repository.PhoneVerificationGateway
import com.example.data.repository.VerificationPublicConfig
import com.example.ui.auth.AuthLockStage
import com.example.ui.auth.SimBindingScreen
import com.example.ui.auth.SimBindingViewModel
import com.example.ui.auth.UnlockScreen
import com.example.ui.theme.DesiRideTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SimBindingUiTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `Stage A displays Google Phone Hint picker, accepts picked number, and transitions to Step 2`() {
    val context = RuntimeEnvironment.getApplication()
    val fakeStore = FakeStore()
    val viewModel =
      SimBindingViewModel(
        simStore = fakeStore,
        deviceIdProvider = { "emu-device-1" },
      )
    viewModel.checkHardwareLockAndSims(context)

    composeTestRule.setContent {
      DesiRideTheme {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        SimBindingScreen(
          uiState = uiState,
          language = AppLanguage.ENGLISH,
          onToggleLanguage = {},
          onPhoneNumberChanged = viewModel::onPhoneNumberChanged,
          onRequestHintStarted = { viewModel.setRequestingPhoneHint(true) },
          onPhoneHintSelected = viewModel::onPhoneHintSelected,
          onPhoneHintUnavailable = viewModel::onPhoneHintUnavailable,
          onPhoneHintCancelled = viewModel::onPhoneHintCancelled,
          onConfirmPhoneClick = { viewModel.confirmPhoneNumber() },
          onBackToPhoneStep = viewModel::backToPhoneStep,
          onFullNameChanged = viewModel::onFullNameChanged,
          onSelfieCaptured = viewModel::onSelfieBitmapCaptured,
          onSetupPinChanged = viewModel::onSetupPinChanged,
          onBiometricToggleChanged = viewModel::onBiometricToggleChanged,
          onRoleSelected = viewModel::onRoleSelected,
          onCompleteProfileSetup = { viewModel.completeProfileSetup(context) },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("pick_phone_hint_button").performScrollTo().assertIsDisplayed()

    // Simulate unavailable hint -> friendly manual guidance note shown
    viewModel.onPhoneHintUnavailable()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("phone_hint_unavailable_note").performScrollTo().assertIsDisplayed()

    // Simulate Phone Number Hint result -> green selected badge shown and Continue moves to Step 2
    viewModel.onPhoneHintSelected("+91 98350 12345")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("phone_hint_selected_badge").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("verify_sim_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("stage_a_profile_setup").assertIsDisplayed()
    composeTestRule.onNodeWithTag("account_role_selection_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("role_option_rider").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("role_option_driver").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("setup_full_name_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("capture_selfie_button").performScrollTo().assertIsDisplayed()
    // Rider does NOT require or show 4-digit PIN or Fingerprint lock
    composeTestRule.onNodeWithTag("setup_pin_input").assertDoesNotExist()
    composeTestRule.onNodeWithTag("biometric_toggle").assertDoesNotExist()
    composeTestRule.onNodeWithTag("setup_checklist_card").performScrollTo().assertIsDisplayed()

    // Selecting Driver reveals 4-digit PIN and Fingerprint lock
    composeTestRule.onNodeWithTag("role_option_driver").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("setup_pin_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("biometric_toggle").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `Stage A 100 percent free mode hides OTP and unconfigured Missed Call and confirms manual number`() {
    val context = RuntimeEnvironment.getApplication()
    val viewModel =
      SimBindingViewModel(
        simStore = FakeStore(),
        deviceIdProvider = { "emu-device-manual" },
      )
    viewModel.checkHardwareLockAndSims(context)

    composeTestRule.setContent {
      DesiRideTheme {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        SimBindingScreen(
          uiState = uiState,
          language = AppLanguage.ENGLISH,
          onToggleLanguage = {},
          onPhoneNumberChanged = viewModel::onPhoneNumberChanged,
          onRequestHintStarted = { viewModel.setRequestingPhoneHint(true) },
          onPhoneHintSelected = viewModel::onPhoneHintSelected,
          onPhoneHintUnavailable = viewModel::onPhoneHintUnavailable,
          onPhoneHintCancelled = viewModel::onPhoneHintCancelled,
          onConfirmPhoneClick = { viewModel.confirmPhoneNumber() },
          onBackToPhoneStep = viewModel::backToPhoneStep,
          onFullNameChanged = viewModel::onFullNameChanged,
          onSelfieCaptured = viewModel::onSelfieBitmapCaptured,
          onSetupPinChanged = viewModel::onSetupPinChanged,
          onBiometricToggleChanged = viewModel::onBiometricToggleChanged,
          onRoleSelected = viewModel::onRoleSelected,
          onCompleteProfileSetup = { viewModel.completeProfileSetup(context) },
        )
      }
    }
    composeTestRule.waitForIdle()

    // Zero OTP buttons anywhere, and Missed Call hidden while admin DID is unconfigured
    composeTestRule.onNodeWithTag("send_phone_otp_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("otp_verification_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("missed_call_verify_button").assertDoesNotExist()

    viewModel.onPhoneNumberChanged("9835012345")
    composeTestRule.waitForIdle()

    // Tapping Continue opens zero-cost manual confirmation dialog and proceeds to Step 2
    composeTestRule.onNodeWithTag("verify_sim_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("manual_phone_confirm_dialog").assertIsDisplayed()

    composeTestRule.onNodeWithTag("confirm_manual_phone_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("stage_a_profile_setup").assertIsDisplayed()
  }

  @Test
  fun `Stage A Missed Call dialog displays server DID, live countdown, and unlocks badge on verification`() {
    val context = RuntimeEnvironment.getApplication()
    val statusFlow = MutableStateFlow<MissedCallStatus>(MissedCallStatus.Pending)
    val fakeMissedCallGateway =
      object : PhoneVerificationGateway {
        override fun observeVerificationConfig(): Flow<VerificationPublicConfig> =
          MutableStateFlow(
            VerificationPublicConfig(
              missedCallEnabled = true,
              missedCallDidDisplay = "+91 80456 78901",
            )
          )

        override suspend fun initiateMissedCall(
          phoneE164: String,
          deviceId: String,
        ): Result<MissedCallSession> =
          Result.success(
            MissedCallSession(
              token = "mc_test_session_1",
              dialNumber = "+91 80456 78901",
              expectedPhoneNumber = phoneE164,
              expiresAtMs = System.currentTimeMillis() + 180_000L,
              expiresInSeconds = 180,
            )
          )

        override suspend fun checkMissedCallStatus(token: String): Result<MissedCallStatus> =
          Result.success(statusFlow.value)

        override fun observeMissedCallSession(token: String): Flow<MissedCallStatus> = statusFlow
      }

    val viewModel =
      SimBindingViewModel(
        simStore = FakeStore(),
        deviceIdProvider = { "emu-device-mc" },
        phoneVerificationRepository = fakeMissedCallGateway,
      )
    viewModel.checkHardwareLockAndSims(context)

    composeTestRule.setContent {
      DesiRideTheme {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        SimBindingScreen(
          uiState = uiState,
          language = AppLanguage.ENGLISH,
          onToggleLanguage = {},
          onPhoneNumberChanged = viewModel::onPhoneNumberChanged,
          onRequestHintStarted = { viewModel.setRequestingPhoneHint(true) },
          onPhoneHintSelected = viewModel::onPhoneHintSelected,
          onPhoneHintUnavailable = viewModel::onPhoneHintUnavailable,
          onPhoneHintCancelled = viewModel::onPhoneHintCancelled,
          onConfirmPhoneClick = { viewModel.confirmPhoneNumber() },
          onBackToPhoneStep = viewModel::backToPhoneStep,
          onFullNameChanged = viewModel::onFullNameChanged,
          onSelfieCaptured = viewModel::onSelfieBitmapCaptured,
          onSetupPinChanged = viewModel::onSetupPinChanged,
          onBiometricToggleChanged = viewModel::onBiometricToggleChanged,
          onRoleSelected = viewModel::onRoleSelected,
          onCompleteProfileSetup = { viewModel.completeProfileSetup(context) },
          onStartMissedCallClick = {
            viewModel.startMissedCallVerification(context, AppLanguage.ENGLISH)
          },
          onCheckMissedCallStatusClick = {
            viewModel.checkMissedCallStatusNow(AppLanguage.ENGLISH)
          },
          onDismissMissedCallClick = viewModel::dismissMissedCallDialog,
        )
      }
    }
    composeTestRule.waitForIdle()

    viewModel.onPhoneNumberChanged("9835012345")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("missed_call_verify_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("missed_call_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("missed_call_did_text").assertIsDisplayed()
    composeTestRule.onNodeWithText("+91 80456 78901").assertIsDisplayed()
    composeTestRule.onNodeWithTag("missed_call_countdown_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("missed_call_dial_button").assertIsDisplayed()

    // Telecom webhook updates /pending_verifications status -> Verified
    statusFlow.value = MissedCallStatus.Verified("+919835012345")
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("missed_call_dialog").assertDoesNotExist()
    composeTestRule.onNodeWithTag("phone_hint_selected_badge").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("verify_sim_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("stage_a_profile_setup").assertIsDisplayed()
  }

  @Test
  fun `Stage B UnlockScreen displays name, masked number, and unlocks on 4-digit PIN keypad entry`() {
    val pinHash = PinSecurity.hashPin("dev-1", "+919835012345", "2468")
    val record =
      SimBindingRecord(
        phoneNumber = "+919835012345",
        fullName = "Raju Yadav",
        selfieBase64 = "",
        appPinHash = pinHash,
        biometricEnabled = true,
        boundSubscriptionId = 0,
        deviceId = "dev-1",
        carrierName = "Google Phone Hint",
        isEmulatorSim = false,
        role = "driver",
      )
    val viewModel =
      SimBindingViewModel(
        simStore = FakeStore(record),
        biometricChecker = { true },
        deviceIdProvider = { "dev-1" },
      )
    val context = RuntimeEnvironment.getApplication()
    viewModel.checkHardwareLockAndSims(context)

    composeTestRule.setContent {
      DesiRideTheme {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val activeRecord = uiState.boundRecord
        if (activeRecord != null) {
          UnlockScreen(
            record = activeRecord,
            uiState = uiState,
            language = AppLanguage.ENGLISH,
            onToggleLanguage = {},
            onBiometricPromptLaunched = viewModel::markBiometricPromptLaunched,
            onBiometricSuccess = viewModel::onBiometricUnlockSuccess,
            onBiometricError = viewModel::onBiometricUnlockError,
            onPinDigitClick = viewModel::appendUnlockPinDigit,
            onPinBackspace = viewModel::backspaceUnlockPin,
            onPinTextChanged = viewModel::onUnlockPinChanged,
            onVerifyPinClick = { viewModel.verifyUnlockPin() },
            onRebindSimClick = viewModel::logoutAndRebindSim,
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Raju Yadav").assertIsDisplayed()
    composeTestRule.onNodeWithText("+91 XXXXXX2345").assertIsDisplayed()
    composeTestRule.onNodeWithTag("unlock_biometric_button").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("pin_key_2").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("pin_key_4").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("pin_key_6").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("pin_key_8").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(AuthLockStage.UNLOCKED_MAIN_APP, viewModel.uiState.value.stage)
  }

  @Test
  fun `verified session header displays +91 number, full name in dialog, Google Verified badge, and logout triggers re-bind`() {
    var logoutClicked = false

    composeTestRule.setContent {
      DesiRideTheme {
        DesiRideApp(
          boundPhoneNumber = "+919835012345",
          boundFullName = "Raju Yadav",
          boundCarrierName = "Google Phone Hint",
          onLogoutRebindSim = { logoutClicked = true },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("verified_session_header").assertIsDisplayed()

    composeTestRule.onNodeWithTag("language_toggle_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("verified_session_header").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Raju Yadav").assertIsDisplayed()
    composeTestRule.onNodeWithText("+919835012345").assertIsDisplayed()

    composeTestRule.onNodeWithTag("logout_rebind_sim_button").performClick()
    composeTestRule.waitForIdle()

    assertTrue(logoutClicked)
  }

  @Test
  fun `UnlockScreen shows Google Sign In card instead of PIN keypad for cloud-restored account`() {
    val record =
      SimBindingRecord(
        phoneNumber = "+919835099999",
        fullName = "Anita Devi",
        selfieBase64 = "",
        appPinHash = "",
        biometricEnabled = true,
        boundSubscriptionId = SimBindingViewModel.VERIFICATION_SOURCE_GOOGLE_HINT,
        deviceId = "new-device-2",
        carrierName = "Google Phone Hint (₹0)",
        role = "driver",
      )
    val viewModel =
      SimBindingViewModel(
        simStore = FakeStore(record),
        biometricChecker = { false },
        deviceIdProvider = { "new-device-2" },
      )
    var continued = false

    composeTestRule.setContent {
      DesiRideTheme {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        UnlockScreen(
          record = record,
          uiState = uiState.copy(stage = AuthLockStage.STAGE_B_UNLOCK, boundRecord = record, isCloudRestoredAccount = true),
          language = AppLanguage.ENGLISH,
          onToggleLanguage = {},
          onBiometricPromptLaunched = {},
          onBiometricSuccess = {},
          onBiometricError = {},
          onPinDigitClick = {},
          onPinBackspace = {},
          onPinTextChanged = {},
          onVerifyPinClick = {},
          onContinueWithGoogleAccount = { continued = true },
          onRebindSimClick = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("cloud_restored_signin_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("unlock_pin_input").assertDoesNotExist()
    composeTestRule.onNodeWithTag("unlock_google_continue_button").performScrollTo().performClick()
    assertTrue(continued)
  }

  private class FakeStore(initial: SimBindingRecord? = null) : SimBindingStore {
    private val flow = MutableStateFlow(initial)
    override val bindingRecordFlow: Flow<SimBindingRecord?> = flow

    override suspend fun getBindingRecord(): SimBindingRecord? = flow.value

    override suspend fun saveBinding(record: SimBindingRecord) {
      flow.value = record
    }

    override suspend fun clearBinding() {
      flow.value = null
    }
  }
}
