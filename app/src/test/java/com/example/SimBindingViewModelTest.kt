package com.example

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import com.example.data.local.PinSecurity
import com.example.data.local.SimBindingRecord
import com.example.data.local.SimBindingStore
import com.example.data.model.AppLanguage
import com.example.data.repository.MissedCallSession
import com.example.data.repository.MissedCallStatus
import com.example.data.repository.PhoneAlreadyLinkedException
import com.example.data.repository.PhoneVerificationGateway
import com.example.data.repository.UserProfileGateway
import com.example.data.repository.VerificationPublicConfig
import com.example.ui.auth.AuthLockStage
import com.example.ui.auth.PhoneVerificationMethod
import com.example.ui.auth.SimBindingViewModel
import com.example.util.PhoneNumberHintHelper
import com.example.util.PhoneValidationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SimBindingViewModelTest {

  private val testDispatcher = StandardTestDispatcher()
  private lateinit var context: Context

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
  fun `PhoneNumberHintHelper normalizes raw numbers and validates Indian mobile digits`() {
    assertEquals("9835012345", PhoneNumberHintHelper.normalizeToTenDigits("+91 98350-12345"))
    assertEquals("7001234567", PhoneNumberHintHelper.normalizeToTenDigits("07001234567"))
    assertNull(PhoneNumberHintHelper.normalizeToTenDigits("12345"))
    assertEquals("+91 98350 12345", PhoneNumberHintHelper.formatIndianDisplay("9835012345"))

    assertTrue(PhoneNumberHintHelper.isValidIndianMobile("9835012345"))
    assertTrue(PhoneNumberHintHelper.isValidIndianMobile("6123456789"))
    assertFalse(PhoneNumberHintHelper.isValidIndianMobile("5123456789"))
    assertFalse(PhoneNumberHintHelper.isValidIndianMobile("98350"))
    assertEquals(
      PhoneValidationResult.InvalidStartDigit,
      PhoneNumberHintHelper.validateIndianMobile("5123456789"),
    )
    assertEquals(
      PhoneValidationResult.RepeatingOrDummy,
      PhoneNumberHintHelper.validateIndianMobile("9999999999"),
    )
    assertEquals(
      PhoneValidationResult.RepeatingOrDummy,
      PhoneNumberHintHelper.validateIndianMobile("9876543210"),
    )
    assertTrue(PhoneNumberHintHelper.validateIndianMobile("98350") is PhoneValidationResult.Incomplete)

    assertEquals("9835012345", PhoneNumberHintHelper.normalizePhoneInputDigits("+91 98350-12345"))
    assertEquals("9835012345", PhoneNumberHintHelper.normalizePhoneInputDigits("00919835012345"))
    assertEquals("9835012345", PhoneNumberHintHelper.normalizePhoneInputDigits("09835012345"))
    assertEquals("+919835012345", PhoneNumberHintHelper.normalizeMissedCallDidInput("98350 12345"))
    assertEquals("+9118001234567", PhoneNumberHintHelper.normalizeMissedCallDidInput("1800-123-4567"))
  }

  @Test
  fun `Stage A accepts Google Phone Number Hint selection and advances to profile setup`() =
    runTest(testDispatcher) {
      val fakeStore = FakeSimBindingStore()
      val viewModel =
        SimBindingViewModel(
          simStore = fakeStore,
          deviceIdProvider = { "dev-hint-01" },
        )

      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()

      assertEquals(AuthLockStage.STAGE_A_PHONE_HINT, viewModel.uiState.value.stage)

      viewModel.onPhoneHintSelected("+91 98350 12345")
      assertEquals("9835012345", viewModel.uiState.value.phoneNumberInput)
      assertTrue(viewModel.uiState.value.phoneHintSelected)
      assertFalse(viewModel.uiState.value.phoneHintUnavailableNotice)

      viewModel.confirmPhoneNumber()
      assertEquals(AuthLockStage.STAGE_A_PROFILE_SETUP, viewModel.uiState.value.stage)
    }

  @Test
  fun `Stage A allows manual entry in 100 percent free mode and requires Missed Call only when admin enables it`() =
    runTest(testDispatcher) {
      val fakeStore = FakeSimBindingStore()
      val configFlow = MutableStateFlow(VerificationPublicConfig(missedCallEnabled = false, missedCallDidDisplay = ""))
      val fakeGateway =
        object : PhoneVerificationGateway {
          override fun observeVerificationConfig(): Flow<VerificationPublicConfig> = configFlow

          override suspend fun initiateMissedCall(
            phoneE164: String,
            deviceId: String,
          ): Result<MissedCallSession> = Result.failure(IllegalStateException("Unused"))

          override suspend fun checkMissedCallStatus(token: String): Result<MissedCallStatus> =
            Result.success(MissedCallStatus.Pending)

          override fun observeMissedCallSession(token: String): Flow<MissedCallStatus> =
            MutableStateFlow(MissedCallStatus.Pending)
        }
      val viewModel =
        SimBindingViewModel(
          simStore = fakeStore,
          deviceIdProvider = { "dev-manual-01" },
          phoneVerificationRepository = fakeGateway,
        )

      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()

      assertFalse(viewModel.uiState.value.isMissedCallAvailable)
      viewModel.onPhoneHintUnavailable()
      assertTrue(viewModel.uiState.value.phoneHintUnavailableNotice)

      // Invalid Indian number starting with 2 stays on phone step with error
      viewModel.onPhoneNumberChanged("2123456789")
      viewModel.confirmPhoneNumber()
      assertTrue(viewModel.uiState.value.phoneValidationError)
      assertEquals(AuthLockStage.STAGE_A_PHONE_HINT, viewModel.uiState.value.stage)

      // In 100% free mode (missedCallEnabled = false), valid manual entry advances cleanly
      viewModel.onPhoneNumberChanged("8765432109")
      viewModel.confirmPhoneNumber()
      assertFalse(viewModel.uiState.value.phoneValidationError)
      assertFalse(viewModel.uiState.value.verificationRequiredError)
      assertEquals(AuthLockStage.STAGE_A_PROFILE_SETUP, viewModel.uiState.value.stage)

      // When Admin enables Missed Call + configures DID, unverified manual number requires Missed Call or SIM Pick
      viewModel.backToPhoneStep()
      configFlow.value =
        VerificationPublicConfig(
          missedCallEnabled = true,
          missedCallDidDisplay = "+91 80456 78901",
        )
      advanceUntilIdle()
      assertTrue(viewModel.uiState.value.isMissedCallAvailable)

      viewModel.confirmPhoneNumber()
      assertTrue(viewModel.uiState.value.verificationRequiredError)
      assertEquals(AuthLockStage.STAGE_A_PHONE_HINT, viewModel.uiState.value.stage)
    }

  @Test
  fun `Stage A missed call session verifies via live observer, saves source, and handles expiry or failure`() =
    runTest(testDispatcher) {
      val fakeStore = FakeSimBindingStore()
      val statusFlow = MutableStateFlow<MissedCallStatus>(MissedCallStatus.Pending)
      var shouldFailInitiate = false
      var checkCount = 0
      val fakeGateway =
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
            if (shouldFailInitiate) {
              Result.failure(IllegalStateException("Missed-call DID is not configured"))
            } else {
              Result.success(
                MissedCallSession(
                  token = "mc_token_live_1",
                  dialNumber = "+91 80456 78901",
                  expectedPhoneNumber = phoneE164,
                  expiresAtMs = 180_000L,
                  expiresInSeconds = 180,
                )
              )
            }

          override suspend fun checkMissedCallStatus(token: String): Result<MissedCallStatus> {
            checkCount++
            return Result.success(statusFlow.value)
          }

          override fun observeMissedCallSession(token: String): Flow<MissedCallStatus> = statusFlow
        }

      var syncedSubId: Int? = null
      val fakeRepo =
        object : UserProfileGateway {
          override suspend fun upsertVerifiedUserProfile(
            verifiedPhoneNumber: String,
            fullName: String,
            selfiePhotoData: String,
            biometricEnabled: Boolean,
            boundSubscriptionId: Int,
            deviceId: String,
            role: String,
          ): Result<Unit> {
            syncedSubId = boundSubscriptionId
            return Result.success(Unit)
          }
        }

      val viewModel =
        SimBindingViewModel(
          simStore = fakeStore,
          userRepository = fakeRepo,
          deviceIdProvider = { "dev-mc-01" },
          phoneVerificationRepository = fakeGateway,
        )
      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()

      viewModel.onPhoneNumberChanged("9835012345")

      // Initiate failure surfaces real error without fake DID
      shouldFailInitiate = true
      viewModel.startMissedCallVerification(context, AppLanguage.ENGLISH)
      advanceUntilIdle()
      assertTrue(viewModel.uiState.value.missedCallDialogVisible)
      assertNull(viewModel.uiState.value.missedCallDialNumber)
      assertNotNull(viewModel.uiState.value.missedCallErrorMessage)

      // Initiate success starts timer and observer
      shouldFailInitiate = false
      viewModel.startMissedCallVerification(context, AppLanguage.ENGLISH)
      runCurrent()
      assertEquals("mc_token_live_1", viewModel.uiState.value.missedCallToken)
      assertEquals("+91 80456 78901", viewModel.uiState.value.missedCallDialNumber)
      assertEquals(180, viewModel.uiState.value.missedCallRemainingSeconds)
      assertFalse(viewModel.uiState.value.missedCallExpired)

      // Timer ticks down and expires cleanly if user never calls
      advanceTimeBy(180_000L)
      runCurrent()
      assertTrue(viewModel.uiState.value.missedCallExpired)
      assertEquals(0, viewModel.uiState.value.missedCallRemainingSeconds)
      assertNotNull(viewModel.uiState.value.missedCallErrorMessage)

      // Retry restarts session and cancels timer upon live verification
      viewModel.startMissedCallVerification(context, AppLanguage.ENGLISH)
      runCurrent()
      assertFalse(viewModel.uiState.value.missedCallExpired)

      // Explicit status check works
      viewModel.checkMissedCallStatusNow(AppLanguage.ENGLISH)
      runCurrent()
      assertEquals(1, checkCount)

      // Live webhook update transitions to verified and dismisses dialog
      statusFlow.value = MissedCallStatus.Verified("+919835012345")
      runCurrent()
      assertFalse(viewModel.uiState.value.missedCallDialogVisible)
      assertEquals(PhoneVerificationMethod.MISSED_CALL, viewModel.uiState.value.verificationMethod)
      assertTrue(viewModel.uiState.value.isCurrentNumberVerified)

      // Editing digits clears verified state
      viewModel.onPhoneNumberChanged("9835012346")
      assertEquals(PhoneVerificationMethod.NONE, viewModel.uiState.value.verificationMethod)
      assertFalse(viewModel.uiState.value.isCurrentNumberVerified)

      // Re-verify via Missed Call -> complete Rider setup saves VERIFICATION_SOURCE_MISSED_CALL
      viewModel.onPhoneNumberChanged("9835012345")
      statusFlow.value = MissedCallStatus.Pending
      viewModel.startMissedCallVerification(context, AppLanguage.ENGLISH)
      runCurrent()
      statusFlow.value = MissedCallStatus.Verified("+919835012345")
      runCurrent()

      viewModel.confirmPhoneNumber(context)
      advanceUntilIdle()
      assertEquals(AuthLockStage.STAGE_A_PROFILE_SETUP, viewModel.uiState.value.stage)

      viewModel.onFullNameChanged("Sunita Devi")
      viewModel.onTermsAcceptedChanged(true)
      val bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
      viewModel.onSelfieBitmapCaptured(bitmap)
      var tries = 0
      while (viewModel.uiState.value.selfieBase64.isBlank() && tries < 25) {
        Thread.sleep(40)
        advanceUntilIdle()
        tries++
      }
      viewModel.completeProfileSetup(context)
      advanceUntilIdle()

      assertEquals(AuthLockStage.UNLOCKED_MAIN_APP, viewModel.uiState.value.stage)
      assertEquals(SimBindingViewModel.VERIFICATION_SOURCE_MISSED_CALL, syncedSubId)
      assertEquals("Missed Call Verified", fakeStore.getBindingRecord()?.carrierName)
    }

  @Test
  fun `Stage A Step 2 rider setup succeeds without PIN or biometric and fails loudly when Firestore sync fails`() =
    runTest(testDispatcher) {
      val fakeStore = FakeSimBindingStore()
      var shouldFailSync = true
      var syncedPhone: String? = null
      var syncedName: String? = null
      var syncedSubId: Int? = null
      var syncedBiometric: Boolean? = null
      var syncedRole: String? = null
      val fakeRepo =
        object : UserProfileGateway {
          override suspend fun upsertVerifiedUserProfile(
            verifiedPhoneNumber: String,
            fullName: String,
            selfiePhotoData: String,
            biometricEnabled: Boolean,
            boundSubscriptionId: Int,
            deviceId: String,
            role: String,
          ): Result<Unit> {
            return if (shouldFailSync) {
              Result.failure(RuntimeException("Network timeout"))
            } else {
              syncedPhone = verifiedPhoneNumber
              syncedName = fullName
              syncedSubId = boundSubscriptionId
              syncedBiometric = biometricEnabled
              syncedRole = role
              Result.success(Unit)
            }
          }
        }

      val viewModel =
        SimBindingViewModel(
          simStore = fakeStore,
          userRepository = fakeRepo,
          biometricChecker = { true },
          deviceIdProvider = { "device-mdbn-01" },
        )

      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()
      viewModel.onPhoneHintSelected("+919835012345")
      viewModel.confirmPhoneNumber(context)
      advanceUntilIdle()

      viewModel.onFullNameChanged("Raju Yadav")
      viewModel.onTermsAcceptedChanged(true)

      val bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
      viewModel.onSelfieBitmapCaptured(bitmap)
      var waitTries = 0
      while (viewModel.uiState.value.selfieBase64.isBlank() && waitTries < 25) {
        Thread.sleep(40)
        advanceUntilIdle()
        waitTries++
      }
      // Rider does NOT need a PIN
      assertTrue(viewModel.uiState.value.isProfileSetupValid)

      // Firestore failure must NOT falsely unlock or save locally
      viewModel.completeProfileSetup(context)
      advanceUntilIdle()
      assertEquals(AuthLockStage.STAGE_A_PROFILE_SETUP, viewModel.uiState.value.stage)
      assertNotNull(viewModel.uiState.value.errorMessage)
      assertNull(fakeStore.getBindingRecord())

      // Retry succeeds
      shouldFailSync = false
      viewModel.completeProfileSetup(context)
      advanceUntilIdle()

      assertEquals(AuthLockStage.UNLOCKED_MAIN_APP, viewModel.uiState.value.stage)
      assertEquals("+919835012345", syncedPhone)
      assertEquals("Raju Yadav", syncedName)
      assertEquals(SimBindingViewModel.VERIFICATION_SOURCE_GOOGLE_HINT, syncedSubId)
      assertEquals(false, syncedBiometric)
      assertEquals("rider", syncedRole)

      val saved = fakeStore.getBindingRecord()
      assertNotNull(saved)
      assertEquals("+919835012345", saved!!.phoneNumber)
      assertEquals("Google Phone Hint", saved.carrierName)
      assertEquals("", saved.appPinHash)
      assertFalse(saved.biometricEnabled)
    }

  @Test
  fun `Stage B keeps saved driver session across resume and resets only on device mismatch`() =
    runTest(testDispatcher) {
      val pinHash = PinSecurity.hashPin("device-abc-123", "+919835012345", "1357")
      val fakeStore =
        FakeSimBindingStore(
          initial =
            SimBindingRecord(
              phoneNumber = "+919835012345",
              fullName = "Sita Devi",
              selfieBase64 = "ZmFrZQ==",
              appPinHash = pinHash,
              biometricEnabled = true,
              boundSubscriptionId = 0,
              deviceId = "device-abc-123",
              carrierName = "Google Phone Hint",
              isEmulatorSim = false,
              role = "driver",
            )
        )
      var currentDeviceId = "device-abc-123"

      val viewModel =
        SimBindingViewModel(
          simStore = fakeStore,
          biometricChecker = { true },
          deviceIdProvider = { currentDeviceId },
        )
      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()

      assertEquals(AuthLockStage.STAGE_B_UNLOCK, viewModel.uiState.value.stage)
      assertFalse(viewModel.uiState.value.deviceMismatchReset)

      // Wrong PIN keeps locked
      viewModel.onUnlockPinChanged("9999")
      assertEquals(AuthLockStage.STAGE_B_UNLOCK, viewModel.uiState.value.stage)
      assertTrue(viewModel.uiState.value.wrongPinError)

      // Correct PIN unlocks main app
      viewModel.onUnlockPinChanged("1357")
      assertEquals(AuthLockStage.UNLOCKED_MAIN_APP, viewModel.uiState.value.stage)
      assertFalse(viewModel.uiState.value.wrongPinError)

      // Re-checking on resume on the same device keeps user unlocked (never wiped by airplane mode / SIM change)
      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()
      assertEquals(AuthLockStage.UNLOCKED_MAIN_APP, viewModel.uiState.value.stage)
      assertNotNull(fakeStore.getBindingRecord())

      // Different device ID (backup restored to a new phone) resets cleanly
      currentDeviceId = "different-device-999"
      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()
      assertEquals(AuthLockStage.STAGE_A_PHONE_HINT, viewModel.uiState.value.stage)
      assertTrue(viewModel.uiState.value.deviceMismatchReset)
      assertNull(fakeStore.getBindingRecord())
    }

  @Test
  fun `Stage A Step 2 sets phoneAlreadyLinkedError when number belongs to another Google account`() =
    runTest(testDispatcher) {
      val fakeStore = FakeSimBindingStore()
      val conflictRepo =
        object : UserProfileGateway {
          override suspend fun upsertVerifiedUserProfile(
            verifiedPhoneNumber: String,
            fullName: String,
            selfiePhotoData: String,
            biometricEnabled: Boolean,
            boundSubscriptionId: Int,
            deviceId: String,
            role: String,
          ): Result<Unit> = Result.failure(PhoneAlreadyLinkedException())
        }
      val viewModel =
        SimBindingViewModel(
          simStore = fakeStore,
          userRepository = conflictRepo,
          biometricChecker = { true },
          deviceIdProvider = { "dev-conflict-01" },
        )
      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()
      viewModel.onPhoneHintSelected("+919835012345")
      viewModel.confirmPhoneNumber(context)
      advanceUntilIdle()
      viewModel.onFullNameChanged("Raju Yadav")
      viewModel.onSetupPinChanged("2580")
      viewModel.onTermsAcceptedChanged(true)
      val bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
      viewModel.onSelfieBitmapCaptured(bitmap)
      var tries = 0
      while (viewModel.uiState.value.selfieBase64.isBlank() && tries < 25) {
        Thread.sleep(40)
        advanceUntilIdle()
        tries++
      }

      viewModel.completeProfileSetup(context)
      advanceUntilIdle()

      assertEquals(AuthLockStage.STAGE_A_PROFILE_SETUP, viewModel.uiState.value.stage)
      assertTrue(viewModel.uiState.value.phoneAlreadyLinkedError)
      assertNull(viewModel.uiState.value.errorMessage)
      assertNull(fakeStore.getBindingRecord())

      viewModel.backToPhoneStep()
      assertFalse(viewModel.uiState.value.phoneAlreadyLinkedError)
    }

  @Test
  fun `account role defaults to rider and updating role updates selectedRole`() =
    runTest(testDispatcher) {
      val viewModel = SimBindingViewModel(simStore = FakeSimBindingStore())
      assertEquals("rider", viewModel.uiState.value.selectedRole)
      viewModel.onRoleSelected("driver")
      assertEquals("driver", viewModel.uiState.value.selectedRole)
      viewModel.onRoleSelected("rider")
      assertEquals("rider", viewModel.uiState.value.selectedRole)
    }

  @Test
  fun `Stage A Step 2 with driver role saves driver role in local store and calls repository with driver role`() =
    runTest(testDispatcher) {
      val fakeStore = FakeSimBindingStore()
      var syncedRole: String? = null
      val fakeRepo =
        object : UserProfileGateway {
          override suspend fun upsertVerifiedUserProfile(
            verifiedPhoneNumber: String,
            fullName: String,
            selfiePhotoData: String,
            biometricEnabled: Boolean,
            boundSubscriptionId: Int,
            deviceId: String,
            role: String,
          ): Result<Unit> {
            syncedRole = role
            return Result.success(Unit)
          }
        }
      val viewModel =
        SimBindingViewModel(
          simStore = fakeStore,
          userRepository = fakeRepo,
          deviceIdProvider = { "dev-driver-test" },
        )
      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()
      viewModel.onPhoneHintSelected("+919835012345")
      viewModel.confirmPhoneNumber(context)
      advanceUntilIdle()
      viewModel.onFullNameChanged("Driver Sitaram")
      viewModel.onSetupPinChanged("1357")
      viewModel.onBiometricToggleChanged(true)
      viewModel.onRoleSelected("driver")
      viewModel.onTermsAcceptedChanged(true)
      val bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
      viewModel.onSelfieBitmapCaptured(bitmap)
      var tries = 0
      while (viewModel.uiState.value.selfieBase64.isBlank() && tries < 25) {
        Thread.sleep(40)
        advanceUntilIdle()
        tries++
      }
      viewModel.completeProfileSetup(context)
      advanceUntilIdle()

      val saved = fakeStore.getBindingRecord()
      assertNotNull(saved)
      assertEquals("driver", saved?.role)
      assertEquals("driver", syncedRole)
      assertTrue(PinSecurity.verifyPin("dev-driver-test", "+919835012345", "1357", saved!!.appPinHash))
      assertEquals(AuthLockStage.UNLOCKED_MAIN_APP, viewModel.uiState.value.stage)
    }

  @Test
  fun `upgradeRoleToDriver updates local store role to driver and calls gateway upgrade`() =
    runTest(testDispatcher) {
      val initialRecord =
        SimBindingRecord(
          phoneNumber = "+919835012345",
          fullName = "Rider Ramesh",
          selfieBase64 = "selfie",
          appPinHash = "hash",
          biometricEnabled = false,
          boundSubscriptionId = 1,
          deviceId = "dev-1",
          carrierName = "Airtel",
          isEmulatorSim = false,
          role = "rider",
        )
      val fakeStore = FakeSimBindingStore(initialRecord)
      var upgradePhoneCalled: String? = null
      val fakeRepo =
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

          override suspend fun upgradeRoleToDriver(verifiedPhoneNumber: String): Result<Unit> {
            upgradePhoneCalled = verifiedPhoneNumber
            return Result.success(Unit)
          }
        }

      val viewModel =
        SimBindingViewModel(
          simStore = fakeStore,
          userRepository = fakeRepo,
          deviceIdProvider = { "dev-1" },
        )
      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()
      assertEquals("rider", viewModel.uiState.value.boundRecord?.role)

      viewModel.upgradeRoleToDriver(context)
      advanceUntilIdle()

      assertEquals("+919835012345", upgradePhoneCalled)
      assertEquals("driver", fakeStore.getBindingRecord()?.role)
      assertEquals("driver", viewModel.uiState.value.boundRecord?.role)
    }

  @Test
  fun `existing cloud account skips account creation and opens sign-in unlock when local storage is empty`() =
    runTest(testDispatcher) {
      val fakeStore = FakeSimBindingStore(initial = null)
      val existingCloudProfile =
        com.example.data.repository.UserProfileDoc(
          userId = "uid-returning-1",
          verifiedPhoneNumber = "+919835099999",
          fullName = "Anita Devi",
          selfiePhotoData = "",
          biometricEnabled = true,
          boundSubscriptionId = SimBindingViewModel.VERIFICATION_SOURCE_GOOGLE_HINT.toLong(),
          deviceId = "old-device",
          role = "driver",
          driverStatus = "verified",
        )
      val fakeRepo =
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

          override suspend fun findExistingUserProfileForCurrentUser() =
            Result.success(existingCloudProfile)
        }

      val viewModel =
        SimBindingViewModel(
          simStore = fakeStore,
          userRepository = fakeRepo,
          biometricChecker = { true },
          deviceIdProvider = { "new-device-2" },
        )

      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()

      assertEquals(AuthLockStage.STAGE_B_UNLOCK, viewModel.uiState.value.stage)
      assertTrue(viewModel.uiState.value.isCloudRestoredAccount)
      assertEquals("+919835099999", viewModel.uiState.value.boundRecord?.phoneNumber)
      assertEquals("Anita Devi", viewModel.uiState.value.boundRecord?.fullName)
      assertEquals("driver", viewModel.uiState.value.boundRecord?.role)
      assertEquals("new-device-2", fakeStore.getBindingRecord()?.deviceId)

      viewModel.onVerifiedGoogleSignInUnlock()
      assertEquals(AuthLockStage.UNLOCKED_MAIN_APP, viewModel.uiState.value.stage)
    }

  @Test
  fun `checkHardwareLockAndSims deduplicates cloud lookup per uid and retry resets it`() =
    runTest(testDispatcher) {
      val fakeStore = FakeSimBindingStore(initial = null)
      var lookupCount = 0
      val fakeRepo =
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

          override suspend fun findExistingUserProfileForCurrentUser() =
            Result.success<com.example.data.repository.UserProfileDoc?>(null).also {
              lookupCount++
            }
        }

      val viewModel =
        SimBindingViewModel(
          simStore = fakeStore,
          userRepository = fakeRepo,
          currentUserIdProvider = { "uid-dedup-1" },
          deviceIdProvider = { "dev-dedup-1" },
        )

      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()
      assertEquals(1, lookupCount)

      // Repeated ON_RESUME for same UID should not re-query cloud
      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()
      assertEquals(1, lookupCount)

      // Explicit retry resets the cache and queries again
      viewModel.retryExistingAccountCheck(context)
      advanceUntilIdle()
      assertEquals(2, lookupCount)
    }

  @Test
  fun `returning rider signs in automatically straight to main app without PIN or fingerprint`() =
    runTest(testDispatcher) {
      val fakeStore = FakeSimBindingStore(initial = null)
      val existingRider =
        com.example.data.repository.UserProfileDoc(
          userId = "uid-rider-1",
          verifiedPhoneNumber = "+919835077777",
          fullName = "Kiran Kumari",
          selfiePhotoData = "ZmFrZQ==",
          biometricEnabled = false,
          boundSubscriptionId = SimBindingViewModel.VERIFICATION_SOURCE_GOOGLE_HINT.toLong(),
          deviceId = "old-phone",
          role = "rider",
        )
      val fakeRepo =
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

          override suspend fun findExistingUserProfileForCurrentUser() =
            Result.success(existingRider)
        }

      val viewModel =
        SimBindingViewModel(
          simStore = fakeStore,
          userRepository = fakeRepo,
          biometricChecker = { true },
          currentUserIdProvider = { "uid-rider-1" },
          deviceIdProvider = { "new-phone" },
        )

      viewModel.checkHardwareLockAndSims(context)
      advanceUntilIdle()

      // Skips Stage A setup AND skips Stage B PIN/Fingerprint screen
      assertEquals(AuthLockStage.UNLOCKED_MAIN_APP, viewModel.uiState.value.stage)
      assertEquals("+919835077777", viewModel.uiState.value.boundRecord?.phoneNumber)
      assertEquals("rider", viewModel.uiState.value.boundRecord?.role)
      assertFalse(viewModel.uiState.value.boundRecord?.biometricEnabled == true)
    }

  @Test
  fun `re-entering the same phone number after logout automatically restores existing account without setup screen`() =
    runTest(testDispatcher) {
      val fakeStore = FakeSimBindingStore(initial = null)
      val existingRider =
        com.example.data.repository.UserProfileDoc(
          userId = "uid-reenter-1",
          verifiedPhoneNumber = "+919835055555",
          fullName = "Manoj Kumar",
          selfiePhotoData = "ZmFrZQ==",
          biometricEnabled = false,
          boundSubscriptionId = SimBindingViewModel.VERIFICATION_SOURCE_MANUAL.toLong(),
          deviceId = "dev-reenter-1",
          role = "rider",
        )
      val fakeRepo =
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

          override suspend fun findExistingUserProfileForCurrentUser() =
            Result.success(existingRider)
        }

      val viewModel =
        SimBindingViewModel(
          simStore = fakeStore,
          userRepository = fakeRepo,
          currentUserIdProvider = { "uid-reenter-1" },
          deviceIdProvider = { "dev-reenter-1" },
        )

      viewModel.logoutAndRebindSim()
      advanceUntilIdle()
      assertEquals(AuthLockStage.STAGE_A_PHONE_HINT, viewModel.uiState.value.stage)

      // Enter the exact same number again -> automatically logs in without showing Name/Selfie screen
      viewModel.onPhoneNumberChanged("9835055555")
      viewModel.confirmPhoneNumber(context)
      advanceUntilIdle()

      assertEquals(AuthLockStage.UNLOCKED_MAIN_APP, viewModel.uiState.value.stage)
      assertEquals("+919835055555", viewModel.uiState.value.boundRecord?.phoneNumber)
      assertEquals("Manoj Kumar", viewModel.uiState.value.boundRecord?.fullName)
    }

  private class FakeSimBindingStore(initial: SimBindingRecord? = null) : SimBindingStore {
    private val state = MutableStateFlow(initial)
    override val bindingRecordFlow: Flow<SimBindingRecord?> = state

    override suspend fun getBindingRecord(): SimBindingRecord? = state.value

    override suspend fun saveBinding(record: SimBindingRecord) {
      state.value = record
    }

    override suspend fun clearBinding() {
      state.value = null
    }
  }
}
