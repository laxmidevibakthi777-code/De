package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import com.example.data.local.LocalConsentMetadata
import com.example.data.local.PinSecurity
import com.example.data.local.SimBindingRecord
import com.example.data.local.SimBindingStore
import com.example.data.model.AppLanguage
import com.example.data.model.VehicleType
import com.example.data.repository.ConsentGateway
import com.example.data.repository.DriverKycApplicationDoc
import com.example.data.repository.DriverKycGateway
import com.example.data.repository.DriverKycSubmission
import com.example.data.repository.UserProfileGateway
import com.example.ui.auth.AuthLockStage
import com.example.ui.auth.SimBindingViewModel
import com.example.ui.legal.LegalPolicies
import com.example.ui.legal.PrivacyPolicyScreen
import com.example.ui.legal.SingleConsentCheckbox
import com.example.ui.legal.TermsAndConditionsScreen
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.DriverSubRoute
import com.example.ui.viewmodel.DriverViewModel
import com.example.ui.viewmodel.KycPhotoSlot
import com.example.util.Pbkdf2Hasher
import com.example.util.PinLockoutState
import com.example.util.SafeLogger
import com.example.util.SafeUriHelper
import com.example.util.SecureRandomIds
import java.io.ByteArrayInputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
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
class SecurityAndConsentTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val testDispatcher = StandardTestDispatcher()
  private lateinit var context: Context

  private fun texturedBitmap(seed: Int, width: Int = 300, height: Int = 300): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(width * height)
    for (y in 0 until height) {
      for (x in 0 until width) {
        val checker = ((x / (7 + seed * 2)) + (y / (7 + seed * 3))) % 2
        val noise = ((x * 13 + y * (seed + 5)) * 19) % 100
        val r = if (checker == 0) 35 + noise else 210 - (noise / 2)
        val g = if (checker == 0) 50 + ((seed * 31 + x) % 100) else 220 - ((y + seed * 17) % 85)
        val b = if (checker == 0) 70 + ((y * 3 + seed * 29) % 120) else 230 - ((x * 5) % 95)
        pixels[y * width + x] = android.graphics.Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
      }
    }
    bmp.setPixels(pixels, 0, width, 0, 0, width, height)
    return bmp
  }

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    context = RuntimeEnvironment.getApplication()
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `Pbkdf2Hasher produces unique salted hashes, verifies correctly, and PinSecurity upgrades legacy SHA-256`() {
    val hash1 = Pbkdf2Hasher.hash("2580", "dev-1|+919835012345")
    val hash2 = Pbkdf2Hasher.hash("2580", "dev-1|+919835012345")

    assertTrue(hash1.startsWith("pbkdf2$"))
    assertNotEquals(hash1, hash2)
    assertTrue(Pbkdf2Hasher.verify("2580", "dev-1|+919835012345", hash1))
    assertFalse(Pbkdf2Hasher.verify("9999", "dev-1|+919835012345", hash1))
    assertFalse(Pbkdf2Hasher.verify("2580", "dev-2|+919835012345", hash1))

    val legacy = PinSecurity.legacySha256Hash("dev-1", "+919835012345", "1357")
    assertTrue(PinSecurity.needsUpgrade(legacy))
    assertTrue(PinSecurity.verifyPin("dev-1", "+919835012345", "1357", legacy))
    assertFalse(PinSecurity.verifyPin("dev-1", "+919835012345", "0000", legacy))
    assertFalse(PinSecurity.needsUpgrade(hash1))
  }

  @Test
  fun `PinLockoutState applies exponential backoff after 5 failures`() {
    var state = PinLockoutState()
    val t0 = 1_000_000L

    repeat(4) {
      state = state.registerFailure(t0)
      assertFalse(state.isLockedOut(t0))
    }

    // 5th failure -> 30s lockout
    state = state.registerFailure(t0)
    assertTrue(state.isLockedOut(t0))
    assertEquals(30, state.remainingLockoutSeconds(t0))

    // 6th failure -> 120s lockout
    state = state.registerFailure(t0 + 31_000L)
    assertEquals(120, state.remainingLockoutSeconds(t0 + 31_000L))

    // 7th failure -> 300s cap
    state = state.registerFailure(t0 + 200_000L)
    assertEquals(300, state.remainingLockoutSeconds(t0 + 200_000L))
  }

  @Test
  fun `SimBindingViewModel enforces PIN lockout and transparently upgrades legacy SHA-256 hash`() =
    runTest(testDispatcher) {
      var nowMs = 5_000_000L
      val legacyHash = PinSecurity.legacySha256Hash("dev-lock-1", "+919835012345", "1357")
      val store =
        InMemorySimBindingStore(
          SimBindingRecord(
            phoneNumber = "+919835012345",
            fullName = "Ramesh",
            selfieBase64 = "ZmFrZQ==",
            appPinHash = legacyHash,
            biometricEnabled = false,
            boundSubscriptionId = 0,
            deviceId = "dev-lock-1",
            carrierName = "Google Phone Hint",
            isEmulatorSim = false,
            role = "driver",
          )
        )
      val viewModel =
        SimBindingViewModel(
          simStore = store,
          biometricChecker = { false },
          deviceIdProvider = { "dev-lock-1" },
          nowMillisProvider = { nowMs },
        )

      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()
      assertEquals(AuthLockStage.STAGE_B_UNLOCK, viewModel.uiState.value.stage)

      // 5 wrong attempts trigger lockout
      repeat(5) {
        viewModel.onUnlockPinChanged("0000")
        advanceUntilIdle()
      }
      assertTrue(viewModel.uiState.value.isPinLockedOut)
      assertEquals(30, viewModel.uiState.value.pinLockoutRemainingSeconds)

      // Even the right PIN is rejected while locked out
      viewModel.onUnlockPinChanged("1357")
      advanceUntilIdle()
      assertEquals(AuthLockStage.STAGE_B_UNLOCK, viewModel.uiState.value.stage)

      // After cooldown expires, correct PIN unlocks and upgrades hash to PBKDF2
      nowMs += TimeUnit.SECONDS.toMillis(31)
      viewModel.onUnlockPinChanged("1357")
      advanceUntilIdle()
      assertEquals(AuthLockStage.UNLOCKED_MAIN_APP, viewModel.uiState.value.stage)
      assertTrue(store.getBindingRecord()!!.appPinHash.startsWith("pbkdf2$"))
      assertEquals(0, store.lockoutState.failedAttempts)
      assertEquals(0L, store.lockoutState.lockoutUntilMs)
    }

  @Test
  fun `SecureRandomIds, SafeLogger redaction, and SafeUriHelper protections work as expected`() {
    val pins = (1..25).map { SecureRandomIds.generateBoardingPin() }
    pins.forEach { pin ->
      assertEquals(4, pin.length)
      val numeric = pin.toInt()
      assertTrue(numeric in 1000..9999)
    }
    assertTrue(SecureRandomIds.generateRideId().startsWith("ride_"))
    assertTrue(SecureRandomIds.generateBookingId().startsWith("bkg_"))
    assertTrue(SecureRandomIds.generateConsentId().startsWith("cns_"))

    val redacted = SafeLogger.redactPii("users/+919835012345 failed for admin@example.com")
    assertFalse(redacted.contains("9835012345"))
    assertFalse(redacted.contains("admin@example.com"))
    assertTrue(redacted.contains("[REDACTED_PHONE]"))
    assertTrue(redacted.contains("[REDACTED_EMAIL]"))

    assertEquals("+919835012345", SafeUriHelper.sanitizePhoneForDial("+91 98350-12345#123*"))
    assertEquals("112", SafeUriHelper.sanitizePhoneForDial("112;tel:999"))

    val smallBody = "{\"ok\":true}".toResponseBody("application/json".toMediaType())
    assertEquals("{\"ok\":true}", SafeUriHelper.readBoundedString(smallBody, maxBytes = 64))

    val oversizedBody = ByteArray(128) { 'x'.code.toByte() }
      .let { ByteArrayInputStream(it).readBytes() }
      .toResponseBody("text/plain".toMediaType())
    var threwOnOversize = false
    try {
      SafeUriHelper.readBoundedString(oversizedBody, maxBytes = 32)
    } catch (_: IllegalStateException) {
      threwOnOversize = true
    }
    assertTrue(threwOnOversize)
  }

  @Test
  fun `Registration and Driver KYC block submission without consent and record consent when accepted`() =
    runTest(testDispatcher) {
      val recorded = mutableListOf<Triple<String, String, Boolean>>()
      val consentGateway =
        object : ConsentGateway {
          override suspend fun recordConsent(
            role: String,
            surface: String,
            termsAccepted: Boolean,
            termsVersion: String,
            privacyPolicyVersion: String,
          ): Result<String> {
            recorded.add(Triple(role, surface, termsAccepted))
            return Result.success("cns_test_001")
          }
        }
      val fakeStore = InMemorySimBindingStore()
      val userRepo =
        object : UserProfileGateway {
          override suspend fun upsertVerifiedUserProfile(
            verifiedPhoneNumber: String,
            fullName: String,
            selfiePhotoData: String,
            biometricEnabled: Boolean,
            boundSubscriptionId: Int,
            deviceId: String,
            role: String,
          ): Result<Unit> = Result.success(Unit)
        }
      val regVm =
        SimBindingViewModel(
          simStore = fakeStore,
          userRepository = userRepo,
          consentRepository = consentGateway,
          deviceIdProvider = { "dev-consent-1" },
        )
      regVm.checkHardwareLockAndSims(context)
      advanceUntilIdle()
      regVm.onPhoneHintSelected("+919835012345")
      regVm.confirmPhoneNumber(context)
      advanceUntilIdle()
      regVm.onFullNameChanged("Raju Yadav")
      regVm.onSetupPinChanged("2580")
      val regBmp = texturedBitmap(seed = 5, width = 300, height = 300)
      regVm.onSelfieBitmapCaptured(regBmp)
      var tries = 0
      while (regVm.uiState.value.selfieBase64.isBlank() && tries < 35) {
        Thread.sleep(30)
        advanceUntilIdle()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        tries++
      }

      // Blocked when unchecked
      assertFalse(regVm.uiState.value.termsAccepted)
      assertFalse(regVm.uiState.value.isProfileSetupValid)
      regVm.completeProfileSetup(context)
      advanceUntilIdle()
      assertEquals(AuthLockStage.STAGE_A_PROFILE_SETUP, regVm.uiState.value.stage)
      assertTrue(recorded.isEmpty())

      // Succeeds when checked
      regVm.onTermsAcceptedChanged(true)
      assertTrue(regVm.uiState.value.isProfileSetupValid)
      regVm.completeProfileSetup(context)
      advanceUntilIdle()
      assertEquals(AuthLockStage.UNLOCKED_MAIN_APP, regVm.uiState.value.stage)
      assertEquals(1, recorded.size)
      assertEquals(Triple("rider", "registration", true), recorded.first())
      assertNotNull(fakeStore.lastConsent)
      assertEquals("1.0", fakeStore.lastConsent?.termsVersion)
      assertEquals("1.0", fakeStore.lastConsent?.privacyPolicyVersion)

      // Driver KYC consent enforcement
      val kycRepo =
        object : DriverKycGateway {
          override fun observeMyKycApplication(userId: String): Flow<DriverKycApplicationDoc?> =
            MutableStateFlow(null)

          override fun observeAllKycApplications(): Flow<List<DriverKycApplicationDoc>> =
            MutableStateFlow(emptyList())

          override suspend fun submitKycApplication(submission: DriverKycSubmission): Result<Unit> =
            Result.success(Unit)

          override suspend fun reviewKycApplication(
            verifiedPhoneNumber: String,
            approve: Boolean,
            rejectionReason: String,
          ): Result<Unit> = Result.success(Unit)
        }
      val driverVm =
        DriverViewModel(
          repository = kycRepo,
          onlineChecker = { true },
          consentRepository = consentGateway,
        )
      driverVm.openKycForm()
      driverVm.onDriverNameChanged("Ramesh")
      driverVm.onVillageNameChanged("Rahika")
      driverVm.onVehicleTypeSelected(VehicleType.AUTO)
      driverVm.onVehicleNumberChanged("BR-32 PA 4108")
      driverVm.onLicenseNumberChanged("BR3220210004567")
      val bmp1 = texturedBitmap(seed = 10, width = 300, height = 300)
      val bmp2 = texturedBitmap(seed = 20, width = 300, height = 300)
      val bmp3 = texturedBitmap(seed = 30, width = 300, height = 300)
      driverVm.attachPhotoFromBitmap(KycPhotoSlot.SELFIE, bmp1)
      driverVm.attachPhotoFromBitmap(KycPhotoSlot.VEHICLE_PLATE, bmp2)
      driverVm.attachPhotoFromBitmap(KycPhotoSlot.ID_CARD, bmp3)
      var photoTries = 0
      while (
        (driverVm.uiState.value.encodingSlot != null ||
          driverVm.uiState.value.selfiePhotoBase64.isBlank() ||
          driverVm.uiState.value.vehiclePlatePhotoBase64.isBlank() ||
          driverVm.uiState.value.idCardPhotoBase64.isBlank()) &&
          photoTries < 50
      ) {
        Thread.sleep(40)
        advanceUntilIdle()
        photoTries++
      }

      assertFalse(driverVm.uiState.value.isFormValid)
      driverVm.submitKyc(context, "+919835012345")
      advanceUntilIdle()
      assertEquals(DriverSubRoute.KYC_FORM, driverVm.uiState.value.subRoute)
      assertEquals(1, recorded.size)

      driverVm.onTermsAcceptedChanged(true)
      assertTrue(driverVm.uiState.value.isFormValid)
      driverVm.submitKyc(context, "+919835012345")
      advanceUntilIdle()
      assertEquals(DriverSubRoute.GATE, driverVm.uiState.value.subRoute)
      assertEquals(2, recorded.size)
      assertEquals(Triple("driver", "driver_kyc", true), recorded[1])
    }

  @Test
  fun `SingleConsentCheckbox has exact verbatim text, starts unchecked, and opens Terms and Privacy screens separately`() {
    var checked by mutableStateOf(false)
    var openDoc by mutableStateOf<String?>(null)

    composeTestRule.setContent {
      DesiRideTheme {
        when (openDoc) {
          "terms" ->
            TermsAndConditionsScreen(language = AppLanguage.ENGLISH, onBack = { openDoc = null })
          "privacy" ->
            PrivacyPolicyScreen(language = AppLanguage.ENGLISH, onBack = { openDoc = null })
          else ->
            SingleConsentCheckbox(
              checked = checked,
              language = AppLanguage.ENGLISH,
              onCheckedChange = { checked = it },
              onOpenTerms = { openDoc = "terms" },
              onOpenPrivacy = { openDoc = "privacy" },
            )
        }
      }
    }
    composeTestRule.waitForIdle()

    // Exactly one checkbox rendered and unchecked by default
    composeTestRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState))
      .assertCountEquals(1)
    composeTestRule.onNodeWithTag("legal_consent_checkbox").assertIsOff()

    // Exact verbatim consent copy
    val textNode = composeTestRule.onNodeWithTag("legal_consent_text")
    val annotated =
      textNode.fetchSemanticsNode().config[SemanticsProperties.Text].first()
    assertEquals(LegalPolicies.CONSENT_TEXT_EN, annotated.text)

    // Verify exactly two separate clickable LinkAnnotation ranges exist
    val links = annotated.getLinkAnnotations(0, annotated.length)
    assertEquals(2, links.size)
    val termsLink =
      links.first {
        annotated.text.substring(it.start, it.end) == "Terms & Conditions"
      }
    val privacyLink =
      links.first {
        annotated.text.substring(it.start, it.end) == "Privacy Policy"
      }

    // Invoke "Terms & Conditions" link opens Terms screen without toggling checkbox
    composeTestRule.runOnUiThread {
      val clickable = termsLink.item as androidx.compose.ui.text.LinkAnnotation.Clickable
      assertEquals("terms_link", clickable.tag)
      clickable.linkInteractionListener?.onClick(clickable)
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("terms_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("legal_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("legal_consent_checkbox").assertIsOff()

    // Invoke "Privacy Policy" link opens Privacy screen separately without toggling checkbox
    composeTestRule.runOnUiThread {
      val clickable = privacyLink.item as androidx.compose.ui.text.LinkAnnotation.Clickable
      assertEquals("privacy_link", clickable.tag)
      clickable.linkInteractionListener?.onClick(clickable)
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("privacy_policy_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("legal_back_button").performClick()
    composeTestRule.waitForIdle()

    // Checking the box toggles cleanly
    composeTestRule.onNodeWithTag("legal_consent_checkbox").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("legal_consent_checkbox").assertIsOn()
  }

  private class InMemorySimBindingStore(initial: SimBindingRecord? = null) : SimBindingStore {
    private val state = MutableStateFlow(initial)
    var lockoutState: PinLockoutState = PinLockoutState()
    var lastConsent: LocalConsentMetadata? = null

    override val bindingRecordFlow: Flow<SimBindingRecord?> = state

    override suspend fun getBindingRecord(): SimBindingRecord? = state.value

    override suspend fun saveBinding(record: SimBindingRecord) {
      state.value = record
    }

    override suspend fun clearBinding() {
      state.value = null
      lockoutState = PinLockoutState()
    }

    override suspend fun getPinLockoutState(): PinLockoutState = lockoutState

    override suspend fun savePinLockoutState(state: PinLockoutState) {
      lockoutState = state
    }

    override suspend fun saveConsentMetadata(metadata: LocalConsentMetadata) {
      lastConsent = metadata
    }

    override suspend fun getConsentMetadata(): LocalConsentMetadata? = lastConsent
  }

  @Test
  fun `Legal policies contain DesiRide Madhubani details with zero placeholders and cutover flags stay safe`() {
    val allSections =
      LegalPolicies.termsSections(AppLanguage.ENGLISH) +
        LegalPolicies.termsSections(AppLanguage.HINDI) +
        LegalPolicies.privacySections(AppLanguage.ENGLISH) +
        LegalPolicies.privacySections(AppLanguage.HINDI)
    allSections.forEach { section ->
      assertFalse("Placeholder bracket found in ${section.title}", section.body.contains("["))
      assertFalse("Placeholder bracket found in ${section.title}", section.body.contains("]"))
    }
    val enTerms = LegalPolicies.termsSections(AppLanguage.ENGLISH).joinToString(" ") { it.body }
    val hiPrivacy = LegalPolicies.privacySections(AppLanguage.HINDI).joinToString(" ") { it.body }
    assertTrue(enTerms.contains("DesiRide, Madhubani, Bihar, India"))
    assertTrue(enTerms.contains("laxmirasoi56@gmail.com"))
    assertTrue(hiPrivacy.contains("मधुबनी, बिहार, भारत"))
    assertTrue(hiPrivacy.contains("laxmirasoi56@gmail.com"))

    // Verify zero-downtime defaults stay off until Cloud Functions & proposed rules are deployed
    assertFalse(com.example.data.remote.BackendCutoverConfig.USE_HARDENED_SCHEMA_INLINE_CONSENT)
    assertFalse(com.example.data.remote.BackendCutoverConfig.USE_CLOUD_FUNCTIONS_BACKEND)
    assertFalse(com.example.data.remote.BackendCutoverConfig.USE_PRIVATE_TELEMETRY_SUBDOC)
  }
}
