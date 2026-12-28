package com.example.ui.auth

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DataStoreSimBindingStore
import com.example.data.local.LocalConsentMetadata
import com.example.data.local.PinSecurity
import com.example.data.local.SimBindingRecord
import com.example.data.local.SimBindingStore
import com.example.data.model.AppLanguage
import com.example.data.repository.AuthRepository
import com.example.data.repository.ConsentGateway
import com.example.data.repository.ConsentRepository
import com.example.data.repository.MissedCallStatus
import com.example.data.repository.PhoneAlreadyLinkedException
import com.example.data.repository.PhoneVerificationGateway
import com.example.data.repository.PhoneVerificationRepository
import com.example.data.repository.UserProfileGateway
import com.example.ui.legal.LegalPolicies
import com.example.ui.state.localizedCopy
import com.example.util.BiometricHelper
import com.example.util.ImageCompressionHelper
import com.example.util.PhoneNumberHintHelper
import com.example.util.PhoneValidationResult
import com.example.util.PinLockoutState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class AuthLockStage {
  CHECKING,
  STAGE_A_PHONE_HINT,
  STAGE_A_PROFILE_SETUP,
  STAGE_B_UNLOCK,
  UNLOCKED_MAIN_APP,
}

enum class PhoneVerificationMethod {
  NONE,
  GOOGLE_HINT,
  MISSED_CALL,
}

data class SimBindingUiState(
  val stage: AuthLockStage = AuthLockStage.CHECKING,
  val boundRecord: SimBindingRecord? = null,
  val canUseBiometric: Boolean = false,
  val phoneNumberInput: String = "",
  val phoneHintSelected: Boolean = false,
  val verificationMethod: PhoneVerificationMethod = PhoneVerificationMethod.NONE,
  val verifiedPhoneNumber: String = "",
  val isRequestingPhoneHint: Boolean = false,
  val phoneHintUnavailableNotice: Boolean = false,
  val phoneValidationError: Boolean = false,
  val verificationRequiredError: Boolean = false,
  val deviceMismatchReset: Boolean = false,
  val phoneAlreadyLinkedError: Boolean = false,
  // Dynamic Missed-Call availability configured by Admin in /app_config/verification
  val isMissedCallAvailable: Boolean = false,
  val missedCallConfiguredDid: String = "",
  // Live Missed-Call verification state
  val missedCallDialogVisible: Boolean = false,
  val isStartingMissedCall: Boolean = false,
  val isCheckingMissedCall: Boolean = false,
  val missedCallToken: String? = null,
  val missedCallDialNumber: String? = null,
  val missedCallRemainingSeconds: Int = 0,
  val missedCallExpired: Boolean = false,
  val missedCallErrorMessage: String? = null,
  // Stage A Step 2: Profile & Security setup
  val fullNameInput: String = "",
  val selfieBase64: String = "",
  val isEncodingSelfie: Boolean = false,
  val setupPinInput: String = "",
  val biometricToggleEnabled: Boolean = true,
  val termsAccepted: Boolean = false,
  val isSavingProfile: Boolean = false,
  // Stage B: Returning user unlock
  val unlockPinInput: String = "",
  val wrongPinError: Boolean = false,
  val pinLockoutRemainingSeconds: Int = 0,
  val biometricPromptAttempted: Boolean = false,
  val selectedRole: String = "rider",
  val isCloudRestoredAccount: Boolean = false,
  val accountLookupFailed: Boolean = false,
  val isCheckingExistingAccount: Boolean = false,
  val errorMessage: String? = null,
) {
  val phoneValidationResult: PhoneValidationResult
    get() = PhoneNumberHintHelper.validateIndianMobile(phoneNumberInput)

  val isPhoneValid: Boolean
    get() = phoneValidationResult is PhoneValidationResult.Valid

  val isCurrentNumberVerified: Boolean
    get() =
      isPhoneValid &&
        (phoneHintSelected ||
          (verificationMethod != PhoneVerificationMethod.NONE &&
            verifiedPhoneNumber == phoneNumberInput))

  val isNameValid: Boolean
    get() = fullNameInput.trim().length >= 2

  val isDriverRole: Boolean
    get() = selectedRole == "driver"

  val isPinValid: Boolean
    get() = setupPinInput.length == 4 && setupPinInput.all { it.isDigit() }

  val isPinLockedOut: Boolean
    get() = pinLockoutRemainingSeconds > 0

  val isProfileSetupValid: Boolean
    get() =
      isPhoneValid &&
        isNameValid &&
        selfieBase64.isNotBlank() &&
        (!isDriverRole || isPinValid) &&
        termsAccepted

  val isVerified: Boolean
    get() = stage == AuthLockStage.UNLOCKED_MAIN_APP
}

class SimBindingViewModel(
  private val simStore: SimBindingStore,
  private val userRepository: UserProfileGateway? = null,
  private val biometricChecker: (Context) -> Boolean = { BiometricHelper.canAuthenticate(it) },
  private val deviceIdProvider: (Context) -> String = { PhoneNumberHintHelper.getDeviceId(it) },
  private val currentUserIdProvider: () -> String? = { null },
  private val currentUserPhoneProvider: () -> String? = { null },
  private val consentRepository: ConsentGateway? = null,
  private val phoneVerificationRepository: PhoneVerificationGateway? = null,
  private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
  private val appContext: Context? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(SimBindingUiState())
  val uiState: StateFlow<SimBindingUiState> = _uiState.asStateFlow()

  private val checkMutex = Mutex()
  private var skipCloudRestoreForSession: Boolean = false
  private var checkedCloudForUid: String? = null
  private var pinLockoutState: PinLockoutState = PinLockoutState()
  private var verificationConfigJob: Job? = null
  private var missedCallObserverJob: Job? = null
  private var missedCallTimerJob: Job? = null

  private fun startObservingVerificationConfig() {
    val repo = phoneVerificationRepository ?: return
    if (verificationConfigJob?.isActive == true) return
    verificationConfigJob =
      viewModelScope.launch {
        repo.observeVerificationConfig()
          .catch { emit(com.example.data.repository.VerificationPublicConfig()) }
          .collect { config ->
            _uiState.update {
              it.copy(
                isMissedCallAvailable = config.isMissedCallReady,
                missedCallConfiguredDid = config.missedCallDidDisplay,
              )
            }
          }
      }
  }

  private fun targetStageForExistingRecord(
    record: SimBindingRecord,
    currentStage: AuthLockStage = AuthLockStage.CHECKING,
  ): AuthLockStage {
    if (currentStage == AuthLockStage.UNLOCKED_MAIN_APP) {
      return AuthLockStage.UNLOCKED_MAIN_APP
    }
    return if (record.role == "driver") {
      AuthLockStage.STAGE_B_UNLOCK
    } else {
      AuthLockStage.UNLOCKED_MAIN_APP
    }
  }

  fun checkHardwareLockAndSims(context: Context) {
    viewModelScope.launch {
      checkMutex.withLock {
        val canBiometric = biometricChecker(context)
        val deviceId = deviceIdProvider(context)
        val currentUid = currentUserIdProvider()
        val uidKey = currentUid ?: "__anon__"
        val savedRecord = simStore.getBindingRecord()

        if (savedRecord != null) {
          val matchesCurrentUser =
            savedRecord.userId.isBlank() ||
              currentUid.isNullOrBlank() ||
              savedRecord.userId == currentUid
          if (matchesCurrentUser && savedRecord.deviceId == deviceId) {
            val resolvedRecord =
              if (savedRecord.userId.isBlank() && !currentUid.isNullOrBlank()) {
                savedRecord.copy(userId = currentUid).also { simStore.saveBinding(it) }
              } else {
                savedRecord
              }
            pinLockoutState = simStore.getPinLockoutState()
            val lockoutRemaining = pinLockoutState.remainingLockoutSeconds(nowMillisProvider())
            _uiState.update { state ->
              val nextStage = targetStageForExistingRecord(resolvedRecord, state.stage)
              state.copy(
                stage = nextStage,
                boundRecord = resolvedRecord,
                canUseBiometric = canBiometric,
                isCloudRestoredAccount =
                  resolvedRecord.role == "driver" && resolvedRecord.appPinHash.isBlank(),
                pinLockoutRemainingSeconds = lockoutRemaining,
                accountLookupFailed = false,
                deviceMismatchReset = false,
                errorMessage = null,
              )
            }
            return@withLock
          } else {
            val isDeviceMismatch = matchesCurrentUser && savedRecord.deviceId != deviceId
            if (matchesCurrentUser) {
              simStore.clearBinding()
            }
            val lookupResult =
              if (!skipCloudRestoreForSession && checkedCloudForUid != uidKey) {
                userRepository?.findAllUserProfilesForCurrentUser()
              } else {
                null
              }
            if (lookupResult != null && lookupResult.isSuccess) {
              checkedCloudForUid = uidKey
            }
            val profiles = lookupResult?.getOrNull().orEmpty()
            val cloudProfile = profiles.firstOrNull { it.verifiedPhoneNumber.isNotBlank() }
            if (cloudProfile != null) {
              val restoredRecord =
                buildCloudRestoredRecord(
                  cloudProfile = cloudProfile,
                  deviceId = deviceId,
                  canBiometric = canBiometric,
                  fallbackUid = currentUid.orEmpty(),
                )
              simStore.saveBinding(restoredRecord)
              val nextStage = targetStageForExistingRecord(restoredRecord)
              _uiState.update {
                SimBindingUiState(
                  stage = nextStage,
                  boundRecord = restoredRecord,
                  canUseBiometric = canBiometric,
                  biometricToggleEnabled = canBiometric,
                  isCloudRestoredAccount = restoredRecord.role == "driver",
                  accountLookupFailed = false,
                  deviceMismatchReset = false,
                )
              }
              return@withLock
            }
            startObservingVerificationConfig()
            _uiState.update {
              SimBindingUiState(
                stage = AuthLockStage.STAGE_A_PHONE_HINT,
                boundRecord = null,
                canUseBiometric = canBiometric,
                biometricToggleEnabled = canBiometric,
                accountLookupFailed = lookupResult?.isFailure == true,
                deviceMismatchReset = isDeviceMismatch,
                isMissedCallAvailable = it.isMissedCallAvailable,
                missedCallConfiguredDid = it.missedCallConfiguredDid,
              )
            }
            return@withLock
          }
        }

        var lookupFailed = false
        val currentUi = _uiState.value
        val repo = userRepository
        val shouldCheckCloud =
          !skipCloudRestoreForSession &&
            !currentUi.isRequestingPhoneHint &&
            currentUi.stage != AuthLockStage.STAGE_A_PROFILE_SETUP &&
            checkedCloudForUid != uidKey
        if (shouldCheckCloud && repo != null) {
          val lookupResult = repo.findAllUserProfilesForCurrentUser()
          lookupFailed = lookupResult.isFailure
          if (!lookupFailed) {
            checkedCloudForUid = uidKey
          }
          val cloudProfile =
            lookupResult.getOrNull().orEmpty().firstOrNull { it.verifiedPhoneNumber.isNotBlank() }
          if (cloudProfile != null) {
            val restoredRecord =
              buildCloudRestoredRecord(
                cloudProfile = cloudProfile,
                deviceId = deviceId,
                canBiometric = canBiometric,
                fallbackUid = currentUid.orEmpty(),
              )
            simStore.saveBinding(restoredRecord)
            val nextStage = targetStageForExistingRecord(restoredRecord)
            _uiState.update {
              SimBindingUiState(
                stage = nextStage,
                boundRecord = restoredRecord,
                canUseBiometric = canBiometric,
                biometricToggleEnabled = canBiometric,
                isCloudRestoredAccount = restoredRecord.role == "driver",
                accountLookupFailed = false,
                deviceMismatchReset = false,
              )
            }
            return@withLock
          }
        }

        startObservingVerificationConfig()
        val linkedPhone = PhoneNumberHintHelper.normalizeToTenDigits(currentUserPhoneProvider())
        _uiState.update { state ->
          val nextStage =
            when {
              state.stage == AuthLockStage.UNLOCKED_MAIN_APP && state.boundRecord != null ->
                AuthLockStage.UNLOCKED_MAIN_APP
              state.stage == AuthLockStage.STAGE_A_PROFILE_SETUP && state.isPhoneValid ->
                AuthLockStage.STAGE_A_PROFILE_SETUP
              else -> AuthLockStage.STAGE_A_PHONE_HINT
            }
          val shouldPrefillLinked =
            nextStage == AuthLockStage.STAGE_A_PHONE_HINT &&
              state.phoneNumberInput.isBlank() &&
              !linkedPhone.isNullOrBlank() &&
              PhoneNumberHintHelper.isValidIndianMobile(linkedPhone)
          state.copy(
            stage = nextStage,
            boundRecord = if (nextStage == AuthLockStage.UNLOCKED_MAIN_APP) state.boundRecord else null,
            phoneNumberInput = if (shouldPrefillLinked) linkedPhone else state.phoneNumberInput,
            verificationMethod =
              if (shouldPrefillLinked) PhoneVerificationMethod.GOOGLE_HINT
              else state.verificationMethod,
            verifiedPhoneNumber =
              if (shouldPrefillLinked) linkedPhone else state.verifiedPhoneNumber,
            canUseBiometric = canBiometric,
            isCloudRestoredAccount = false,
            accountLookupFailed = lookupFailed,
            biometricToggleEnabled =
              if (state.stage == AuthLockStage.CHECKING) canBiometric else state.biometricToggleEnabled,
          )
        }
      }
    }
  }

  private fun buildCloudRestoredRecord(
    cloudProfile: com.example.data.repository.UserProfileDoc,
    deviceId: String,
    canBiometric: Boolean,
    fallbackUid: String,
    existingLocalPinHash: String = "",
  ): SimBindingRecord {
    val resolvedRole = cloudProfile.role.ifBlank { "rider" }
    val isDriver = resolvedRole == "driver"
    return SimBindingRecord(
      phoneNumber = cloudProfile.verifiedPhoneNumber,
      fullName = cloudProfile.fullName.ifBlank { "Desiride User" },
      selfieBase64 = cloudProfile.selfiePhotoData,
      appPinHash = if (isDriver) existingLocalPinHash else "",
      biometricEnabled = isDriver && (cloudProfile.biometricEnabled || canBiometric),
      boundSubscriptionId = cloudProfile.boundSubscriptionId.toInt(),
      deviceId = deviceId,
      carrierName =
        when (cloudProfile.boundSubscriptionId.toInt()) {
          VERIFICATION_SOURCE_GOOGLE_HINT -> "Google Phone Hint"
          VERIFICATION_SOURCE_MISSED_CALL -> "Missed Call Verified"
          else -> "Google Account"
        },
      isEmulatorSim = false,
      role = resolvedRole,
      userId = cloudProfile.userId.ifBlank { fallbackUid },
    )
  }

  fun retryExistingAccountCheck(context: Context) {
    skipCloudRestoreForSession = false
    checkedCloudForUid = null
    checkHardwareLockAndSims(context)
  }

  fun setRequestingPhoneHint(requesting: Boolean) {
    _uiState.update { it.copy(isRequestingPhoneHint = requesting) }
  }

  fun onPhoneHintSelected(rawNumber: String?) {
    val normalized = PhoneNumberHintHelper.normalizeToTenDigits(rawNumber)
    if (normalized != null && PhoneNumberHintHelper.isValidIndianMobile(normalized)) {
      cancelActiveMissedCall()
      _uiState.update {
        it.copy(
          phoneNumberInput = normalized,
          phoneHintSelected = true,
          verificationMethod = PhoneVerificationMethod.GOOGLE_HINT,
          verifiedPhoneNumber = normalized,
          isRequestingPhoneHint = false,
          phoneHintUnavailableNotice = false,
          phoneValidationError = false,
          verificationRequiredError = false,
          errorMessage = null,
        )
      }
    } else {
      _uiState.update {
        it.copy(
          isRequestingPhoneHint = false,
          phoneHintUnavailableNotice = true,
          errorMessage = null,
        )
      }
    }
  }

  fun onPhoneHintUnavailable() {
    _uiState.update {
      it.copy(
        isRequestingPhoneHint = false,
        phoneHintUnavailableNotice = true,
      )
    }
  }

  fun onPhoneHintCancelled() {
    _uiState.update { it.copy(isRequestingPhoneHint = false) }
  }

  fun onPhoneNumberChanged(raw: String) {
    val digits = PhoneNumberHintHelper.normalizePhoneInputDigits(raw)
    val changed = digits != _uiState.value.phoneNumberInput
    if (changed) {
      cancelActiveMissedCall()
    }
    _uiState.update { state ->
      val keepVerified = !changed && state.isCurrentNumberVerified
      state.copy(
        phoneNumberInput = digits,
        phoneHintSelected = if (changed) false else state.phoneHintSelected,
        verificationMethod =
          if (keepVerified) state.verificationMethod else PhoneVerificationMethod.NONE,
        verifiedPhoneNumber = if (keepVerified) state.verifiedPhoneNumber else "",
        phoneValidationError = false,
        verificationRequiredError = false,
        phoneAlreadyLinkedError = false,
        errorMessage = null,
      )
    }
  }

  // --- Live Missed Call Verification (Active when Admin configures DID) ---

  fun startMissedCallVerification(context: Context, language: AppLanguage = AppLanguage.ENGLISH) {
    val current = _uiState.value
    if (!current.isPhoneValid) {
      _uiState.update { it.copy(phoneValidationError = true) }
      return
    }
    val gateway = phoneVerificationRepository
    if (gateway == null) {
      _uiState.update {
        it.copy(
          missedCallDialogVisible = true,
          isStartingMissedCall = false,
          missedCallErrorMessage =
            if (language == AppLanguage.HINDI) {
              "मिस कॉल सेवा अभी उपलब्ध नहीं है। कृपया SIM चुनें या नंबर की पुष्टि करके आगे बढ़ें।"
            } else {
              "Missed-call verification gateway is unavailable right now. Please use SIM Pick or continue with your number."
            },
        )
      }
      return
    }

    val targetTen = current.phoneNumberInput
    val phoneE164 = "+91$targetTen"
    val deviceId = deviceIdProvider(context)

    missedCallObserverJob?.cancel()
    missedCallTimerJob?.cancel()

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          missedCallDialogVisible = true,
          isStartingMissedCall = true,
          isCheckingMissedCall = false,
          missedCallToken = null,
          missedCallDialNumber = null,
          missedCallRemainingSeconds = 0,
          missedCallExpired = false,
          missedCallErrorMessage = null,
          phoneValidationError = false,
          verificationRequiredError = false,
        )
      }

      val result = gateway.initiateMissedCall(phoneE164, deviceId)
      result.fold(
        onSuccess = { session ->
          _uiState.update {
            it.copy(
              isStartingMissedCall = false,
              missedCallToken = session.token,
              missedCallDialNumber = session.dialNumber,
              missedCallRemainingSeconds = session.expiresInSeconds,
              missedCallExpired = false,
              missedCallErrorMessage = null,
            )
          }
          startMissedCallTimer(session.expiresInSeconds, language)
          observeMissedCallSession(gateway, session.token, targetTen, language)
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(
              isStartingMissedCall = false,
              missedCallErrorMessage =
                err.localizedMessage
                  ?: if (language == AppLanguage.HINDI) {
                    "मिस कॉल सेशन शुरू नहीं हो सका। कृपया SIM चुनें।"
                  } else {
                    "Could not start missed-call verification. Please use SIM Pick."
                  },
            )
          }
        },
      )
    }
  }

  private fun observeMissedCallSession(
    gateway: PhoneVerificationGateway,
    token: String,
    expectedTenDigits: String,
    language: AppLanguage,
  ) {
    missedCallObserverJob?.cancel()
    missedCallObserverJob =
      viewModelScope.launch {
        gateway.observeMissedCallSession(token).collect { status ->
          handleMissedCallStatusUpdate(status, expectedTenDigits, language)
        }
      }
  }

  fun checkMissedCallStatusNow(language: AppLanguage = AppLanguage.ENGLISH) {
    val current = _uiState.value
    val token = current.missedCallToken ?: return
    val gateway = phoneVerificationRepository ?: return
    if (current.isCheckingMissedCall) return
    val targetTen = current.phoneNumberInput

    viewModelScope.launch {
      _uiState.update { it.copy(isCheckingMissedCall = true, missedCallErrorMessage = null) }
      val result = gateway.checkMissedCallStatus(token)
      result.fold(
        onSuccess = { status ->
          _uiState.update { it.copy(isCheckingMissedCall = false) }
          handleMissedCallStatusUpdate(status, targetTen, language)
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(
              isCheckingMissedCall = false,
              missedCallErrorMessage =
                err.localizedMessage
                  ?: if (language == AppLanguage.HINDI) "स्थिति जांचने में समस्या आई।"
                  else "Unable to check missed-call status.",
            )
          }
        },
      )
    }
  }

  private fun handleMissedCallStatusUpdate(
    status: MissedCallStatus,
    expectedTenDigits: String,
    language: AppLanguage,
  ) {
    val copy = localizedCopy(language)
    when (status) {
      MissedCallStatus.Pending -> Unit
      is MissedCallStatus.Verified -> {
        missedCallObserverJob?.cancel()
        missedCallTimerJob?.cancel()
        val verifiedTen =
          PhoneNumberHintHelper.normalizeToTenDigits(status.phoneE164) ?: expectedTenDigits
        _uiState.update {
          it.copy(
            missedCallDialogVisible = false,
            isStartingMissedCall = false,
            isCheckingMissedCall = false,
            missedCallToken = null,
            missedCallDialNumber = null,
            missedCallRemainingSeconds = 0,
            missedCallExpired = false,
            missedCallErrorMessage = null,
            phoneNumberInput = verifiedTen,
            verificationMethod = PhoneVerificationMethod.MISSED_CALL,
            verifiedPhoneNumber = verifiedTen,
            verificationRequiredError = false,
          )
        }
      }
      MissedCallStatus.Expired -> {
        missedCallObserverJob?.cancel()
        missedCallTimerJob?.cancel()
        _uiState.update {
          it.copy(
            missedCallExpired = true,
            missedCallRemainingSeconds = 0,
            missedCallErrorMessage = copy.missedCallExpiredMessage,
          )
        }
      }
      is MissedCallStatus.Failed -> {
        _uiState.update { it.copy(missedCallErrorMessage = status.message) }
      }
    }
  }

  fun resetPhoneVerification() {
    cancelActiveMissedCall()
    _uiState.update {
      it.copy(
        phoneHintSelected = false,
        verificationMethod = PhoneVerificationMethod.NONE,
        verifiedPhoneNumber = "",
        phoneValidationError = false,
        verificationRequiredError = false,
        phoneAlreadyLinkedError = false,
        errorMessage = null,
      )
    }
  }

  fun dismissMissedCallDialog() {
    missedCallObserverJob?.cancel()
    missedCallTimerJob?.cancel()
    _uiState.update {
      it.copy(
        missedCallDialogVisible = false,
        isStartingMissedCall = false,
        isCheckingMissedCall = false,
        missedCallErrorMessage = null,
      )
    }
  }

  private fun startMissedCallTimer(seconds: Int, language: AppLanguage) {
    val expiredMessage = localizedCopy(language).missedCallExpiredMessage
    missedCallTimerJob?.cancel()
    missedCallTimerJob =
      viewModelScope.launch {
        var remaining = seconds
        while (remaining > 0) {
          delay(1000L)
          remaining -= 1
          _uiState.update { it.copy(missedCallRemainingSeconds = remaining) }
        }
        _uiState.update {
          it.copy(
            missedCallExpired = true,
            missedCallErrorMessage = it.missedCallErrorMessage ?: expiredMessage,
          )
        }
      }
  }

  private fun cancelActiveMissedCall() {
    missedCallObserverJob?.cancel()
    missedCallTimerJob?.cancel()
    _uiState.update {
      it.copy(
        missedCallDialogVisible = false,
        isStartingMissedCall = false,
        isCheckingMissedCall = false,
        missedCallToken = null,
        missedCallDialNumber = null,
        missedCallRemainingSeconds = 0,
        missedCallExpired = false,
        missedCallErrorMessage = null,
      )
    }
  }

  fun confirmPhoneNumber(context: Context? = null) {
    val current = _uiState.value
    if (!current.isPhoneValid) {
      _uiState.update { it.copy(phoneValidationError = true) }
      return
    }
    if (current.isCheckingExistingAccount) return

    val phoneE164 = "+91${current.phoneNumberInput}"
    val repo = userRepository
    if (repo == null) {
      if (current.isMissedCallAvailable && !current.isCurrentNumberVerified) {
        _uiState.update { it.copy(verificationRequiredError = true) }
        return
      }
      _uiState.update {
        it.copy(
          stage = AuthLockStage.STAGE_A_PROFILE_SETUP,
          phoneValidationError = false,
          verificationRequiredError = false,
          errorMessage = null,
        )
      }
      return
    }

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isCheckingExistingAccount = true,
          phoneValidationError = false,
          verificationRequiredError = false,
          phoneAlreadyLinkedError = false,
          errorMessage = null,
        )
      }
      val currentUid = currentUserIdProvider()
      val effectiveContext = context ?: appContext
      val deviceId = effectiveContext?.let { deviceIdProvider(it) }
      val canBiometric = effectiveContext?.let { biometricChecker(it) } ?: current.canUseBiometric
      val localRecord = simStore.getBindingRecord()
      val matchingLocal =
        localRecord?.takeIf {
          it.phoneNumber == phoneE164 &&
            (it.userId.isBlank() || currentUid.isNullOrBlank() || it.userId == currentUid) &&
            (deviceId == null || it.deviceId == deviceId)
        }
      if (matchingLocal != null) {
        val nextStage = targetStageForExistingRecord(matchingLocal)
        _uiState.update {
          it.copy(
            stage = nextStage,
            boundRecord = matchingLocal,
            canUseBiometric = canBiometric,
            isCheckingExistingAccount = false,
            isCloudRestoredAccount =
              matchingLocal.role == "driver" && matchingLocal.appPinHash.isBlank(),
            errorMessage = null,
          )
        }
        return@launch
      }

      val lookupResult = repo.findAllUserProfilesForCurrentUser()
      val profiles = lookupResult.getOrNull().orEmpty()
      val exactPhoneProfile =
        profiles.firstOrNull { it.verifiedPhoneNumber == phoneE164 }
      val fallbackUidProfile =
        if (!skipCloudRestoreForSession) {
          profiles.firstOrNull { it.verifiedPhoneNumber.isNotBlank() }
        } else {
          null
        }
      val matchedProfile = exactPhoneProfile ?: fallbackUidProfile

      if (matchedProfile != null) {
        val resolvedDeviceId =
          deviceId ?: matchedProfile.deviceId.ifBlank { "desiride-device" }
        val existingPinHash =
          localRecord
            ?.takeIf {
              it.phoneNumber == matchedProfile.verifiedPhoneNumber &&
                it.deviceId == resolvedDeviceId &&
                (it.userId.isBlank() || currentUid.isNullOrBlank() || it.userId == currentUid)
            }
            ?.appPinHash
            .orEmpty()
        val restoredRecord =
          buildCloudRestoredRecord(
            cloudProfile = matchedProfile,
            deviceId = resolvedDeviceId,
            canBiometric = canBiometric,
            fallbackUid = currentUid.orEmpty(),
            existingLocalPinHash = existingPinHash,
          )
        simStore.saveBinding(restoredRecord)
        skipCloudRestoreForSession = false
        checkedCloudForUid = currentUid ?: "__anon__"
        val nextStage = targetStageForExistingRecord(restoredRecord)
        _uiState.update {
          SimBindingUiState(
            stage = nextStage,
            boundRecord = restoredRecord,
            canUseBiometric = canBiometric,
            biometricToggleEnabled = canBiometric,
            isCloudRestoredAccount =
              restoredRecord.role == "driver" && restoredRecord.appPinHash.isBlank(),
            accountLookupFailed = false,
            isCheckingExistingAccount = false,
          )
        }
        return@launch
      }

      if (current.isMissedCallAvailable && !current.isCurrentNumberVerified) {
        _uiState.update {
          it.copy(
            isCheckingExistingAccount = false,
            accountLookupFailed = lookupResult.isFailure,
            verificationRequiredError = true,
          )
        }
        return@launch
      }

      _uiState.update {
        it.copy(
          stage = AuthLockStage.STAGE_A_PROFILE_SETUP,
          isCheckingExistingAccount = false,
          accountLookupFailed = lookupResult.isFailure,
          phoneValidationError = false,
          verificationRequiredError = false,
          errorMessage = null,
        )
      }
    }
  }

  fun backToPhoneStep() {
    _uiState.update {
      it.copy(
        stage = AuthLockStage.STAGE_A_PHONE_HINT,
        phoneAlreadyLinkedError = false,
        errorMessage = null,
      )
    }
  }

  fun onFullNameChanged(raw: String) {
    _uiState.update { it.copy(fullNameInput = raw.take(80), errorMessage = null) }
  }

  fun onSetupPinChanged(raw: String) {
    val digits = raw.filter { it.isDigit() }.take(4)
    _uiState.update { it.copy(setupPinInput = digits, errorMessage = null) }
  }

  fun onBiometricToggleChanged(enabled: Boolean) {
    _uiState.update { it.copy(biometricToggleEnabled = enabled, errorMessage = null) }
  }

  fun onSelfieBitmapCaptured(bitmap: Bitmap) {
    viewModelScope.launch {
      _uiState.update { it.copy(isEncodingSelfie = true, errorMessage = null) }
      val result = ImageCompressionHelper.encodeBitmapToBase64Jpeg(bitmap)
      result.fold(
        onSuccess = { base64 ->
          _uiState.update { it.copy(selfieBase64 = base64, isEncodingSelfie = false) }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isEncodingSelfie = false,
              errorMessage = error.localizedMessage ?: "Failed to process captured selfie",
            )
          }
        },
      )
    }
  }

  fun onRoleSelected(role: String) {
    if (role == "rider" || role == "driver") {
      _uiState.update { it.copy(selectedRole = role, errorMessage = null) }
    }
  }

  fun onTermsAcceptedChanged(accepted: Boolean) {
    _uiState.update { it.copy(termsAccepted = accepted, errorMessage = null) }
  }

  fun completeProfileSetup(context: Context) {
    val current = _uiState.value
    if (current.isSavingProfile || current.isEncodingSelfie) return
    if (!current.termsAccepted) {
      _uiState.update {
        it.copy(
          errorMessage =
            "Please agree to DesiRide's Terms & Conditions and Privacy Policy to continue."
        )
      }
      return
    }
    if (!current.isProfileSetupValid) return

    val phoneE164 = "+91${current.phoneNumberInput}"
    val cleanName = current.fullNameInput.trim()
    val deviceId = deviceIdProvider(context)
    val isDriver = current.selectedRole == "driver"
    val pinHash =
      if (isDriver) PinSecurity.hashPin(deviceId, phoneE164, current.setupPinInput) else ""
    val biometricEnabled = if (isDriver) current.biometricToggleEnabled else false
    val verificationSourceId =
      when {
        current.verificationMethod == PhoneVerificationMethod.MISSED_CALL ->
          VERIFICATION_SOURCE_MISSED_CALL
        current.phoneHintSelected || current.verificationMethod == PhoneVerificationMethod.GOOGLE_HINT ->
          VERIFICATION_SOURCE_GOOGLE_HINT
        else -> VERIFICATION_SOURCE_MANUAL
      }
    val sourceLabel =
      when (verificationSourceId) {
        VERIFICATION_SOURCE_MISSED_CALL -> "Missed Call Verified"
        VERIFICATION_SOURCE_GOOGLE_HINT -> "Google Phone Hint"
        else -> "Manual Entry"
      }

    val record =
      SimBindingRecord(
        phoneNumber = phoneE164,
        fullName = cleanName,
        selfieBase64 = current.selfieBase64,
        appPinHash = pinHash,
        biometricEnabled = biometricEnabled,
        boundSubscriptionId = verificationSourceId,
        deviceId = deviceId,
        carrierName = sourceLabel,
        isEmulatorSim = false,
        role = current.selectedRole,
        userId = currentUserIdProvider().orEmpty(),
      )

    viewModelScope.launch {
      _uiState.update { it.copy(isSavingProfile = true, errorMessage = null) }

      if (userRepository != null) {
        val syncResult =
          userRepository.upsertVerifiedUserProfile(
            verifiedPhoneNumber = phoneE164,
            fullName = cleanName,
            selfiePhotoData = current.selfieBase64,
            biometricEnabled = biometricEnabled,
            boundSubscriptionId = verificationSourceId,
            deviceId = deviceId,
            role = current.selectedRole,
          )
        if (syncResult.isFailure) {
          val failure = syncResult.exceptionOrNull()
          val isPhoneConflict = failure is PhoneAlreadyLinkedException
          _uiState.update {
            it.copy(
              isSavingProfile = false,
              phoneAlreadyLinkedError = isPhoneConflict,
              errorMessage =
                if (isPhoneConflict) null
                else failure?.localizedMessage
                  ?: "Could not save profile. Please check your internet connection and retry.",
            )
          }
          return@launch
        }
      }

      val uidForConsent = currentUserIdProvider().orEmpty()
      val consentMeta =
        LocalConsentMetadata(
          userId = uidForConsent,
          role = current.selectedRole,
          termsVersion = LegalPolicies.TERMS_VERSION,
          privacyPolicyVersion = LegalPolicies.PRIVACY_POLICY_VERSION,
          acceptedAtMillis = nowMillisProvider(),
        )
      simStore.saveConsentMetadata(consentMeta)
      if (consentRepository != null) {
        consentRepository.recordConsent(
          role = current.selectedRole,
          surface = "registration",
          termsAccepted = true,
          termsVersion = LegalPolicies.TERMS_VERSION,
          privacyPolicyVersion = LegalPolicies.PRIVACY_POLICY_VERSION,
        )
      }

      pinLockoutState = PinLockoutState()
      simStore.savePinLockoutState(pinLockoutState)
      simStore.saveBinding(record)
      _uiState.update {
        it.copy(
          stage = AuthLockStage.UNLOCKED_MAIN_APP,
          boundRecord = record,
          isSavingProfile = false,
          pinLockoutRemainingSeconds = 0,
          deviceMismatchReset = false,
          errorMessage = null,
        )
      }
    }
  }

  // --- Stage B Unlock methods ---

  fun markBiometricPromptLaunched() {
    _uiState.update { it.copy(biometricPromptAttempted = true) }
  }

  fun onBiometricUnlockSuccess() {
    _uiState.update {
      it.copy(
        stage = AuthLockStage.UNLOCKED_MAIN_APP,
        unlockPinInput = "",
        wrongPinError = false,
        errorMessage = null,
      )
    }
  }

  fun onVerifiedGoogleSignInUnlock() {
    if (_uiState.value.boundRecord == null) return
    _uiState.update {
      it.copy(
        stage = AuthLockStage.UNLOCKED_MAIN_APP,
        unlockPinInput = "",
        wrongPinError = false,
        errorMessage = null,
      )
    }
  }

  fun onBiometricUnlockError(message: String?) {
    if (!message.isNullOrBlank()) {
      _uiState.update { it.copy(errorMessage = message) }
    }
  }

  fun appendUnlockPinDigit(digit: Char) {
    if (!digit.isDigit()) return
    val current = _uiState.value
    if (current.unlockPinInput.length >= 4) return
    onUnlockPinChanged(current.unlockPinInput + digit)
  }

  fun backspaceUnlockPin() {
    _uiState.update {
      it.copy(
        unlockPinInput = it.unlockPinInput.dropLast(1),
        wrongPinError = false,
        errorMessage = null,
      )
    }
  }

  fun onUnlockPinChanged(raw: String) {
    val digits = raw.filter { it.isDigit() }.take(4)
    _uiState.update {
      it.copy(unlockPinInput = digits, wrongPinError = false, errorMessage = null)
    }
    if (digits.length == 4) {
      verifyUnlockPin(digits)
    }
  }

  fun verifyUnlockPin(pinToCheck: String = _uiState.value.unlockPinInput) {
    val record = _uiState.value.boundRecord ?: return
    if (pinToCheck.length != 4) return

    val nowMs = nowMillisProvider()
    if (pinLockoutState.isLockedOut(nowMs)) {
      _uiState.update {
        it.copy(
          unlockPinInput = "",
          wrongPinError = false,
          pinLockoutRemainingSeconds = pinLockoutState.remainingLockoutSeconds(nowMs),
        )
      }
      return
    }

    val isValid =
      PinSecurity.verifyPin(
        deviceId = record.deviceId,
        phoneNumber = record.phoneNumber,
        candidatePin = pinToCheck,
        storedHash = record.appPinHash,
      )

    if (isValid) {
      pinLockoutState = PinLockoutState()
      val needsHashUpgrade = PinSecurity.needsUpgrade(record.appPinHash)
      val updatedRecord =
        if (needsHashUpgrade) {
          record.copy(
            appPinHash = PinSecurity.hashPin(record.deviceId, record.phoneNumber, pinToCheck),
          )
        } else {
          record
        }
      viewModelScope.launch {
        simStore.savePinLockoutState(pinLockoutState)
        if (needsHashUpgrade) {
          simStore.saveBinding(updatedRecord)
        }
      }
      _uiState.update {
        it.copy(
          stage = AuthLockStage.UNLOCKED_MAIN_APP,
          boundRecord = updatedRecord,
          unlockPinInput = "",
          wrongPinError = false,
          pinLockoutRemainingSeconds = 0,
          errorMessage = null,
        )
      }
    } else {
      pinLockoutState = pinLockoutState.registerFailure(nowMs)
      val remaining = pinLockoutState.remainingLockoutSeconds(nowMs)
      viewModelScope.launch { simStore.savePinLockoutState(pinLockoutState) }
      _uiState.update {
        it.copy(
          unlockPinInput = "",
          wrongPinError = remaining == 0,
          pinLockoutRemainingSeconds = remaining,
        )
      }
    }
  }

  fun logoutAndRebindSim(onComplete: () -> Unit = {}) {
    skipCloudRestoreForSession = true
    checkedCloudForUid = null
    cancelActiveMissedCall()
    viewModelScope.launch {
      simStore.clearBinding()
      _uiState.update { state ->
        SimBindingUiState(
          stage = AuthLockStage.STAGE_A_PHONE_HINT,
          boundRecord = null,
          canUseBiometric = state.canUseBiometric,
          biometricToggleEnabled = state.canUseBiometric,
          isMissedCallAvailable = state.isMissedCallAvailable,
          missedCallConfiguredDid = state.missedCallConfiguredDid,
        )
      }
      onComplete()
    }
  }

  fun lockToSignInScreen() {
    val record = _uiState.value.boundRecord ?: return
    if (record.role != "driver") return
    _uiState.update {
      it.copy(
        stage = AuthLockStage.STAGE_B_UNLOCK,
        boundRecord = record,
        unlockPinInput = "",
        wrongPinError = false,
        biometricPromptAttempted = false,
        errorMessage = null,
      )
    }
  }

  fun upgradeRoleToDriver(context: Context) {
    val record = _uiState.value.boundRecord ?: return
    val phone = record.phoneNumber
    viewModelScope.launch {
      val repo = userRepository ?: AuthRepository(context)
      val result = repo.upgradeRoleToDriver(phone)
      if (result.isSuccess) {
        val updatedRecord = record.copy(role = "driver")
        simStore.saveBinding(updatedRecord)
        _uiState.update { it.copy(boundRecord = updatedRecord, errorMessage = null) }
      } else {
        _uiState.update {
          it.copy(
            errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to upgrade account role",
          )
        }
      }
    }
  }

  override fun onCleared() {
    verificationConfigJob?.cancel()
    missedCallObserverJob?.cancel()
    missedCallTimerJob?.cancel()
    super.onCleared()
  }

  companion object {
    const val PHONE_HINT_SUBSCRIPTION_ID: Int = 0
    const val VERIFICATION_SOURCE_MANUAL: Int = 0
    const val VERIFICATION_SOURCE_GOOGLE_HINT: Int = 1
    const val VERIFICATION_SOURCE_MISSED_CALL: Int = 2

    fun factory(context: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          val appContext = context.applicationContext
          return SimBindingViewModel(
            simStore = DataStoreSimBindingStore(appContext),
            userRepository = AuthRepository(appContext),
            currentUserIdProvider = { runCatching { Firebase.auth.currentUser?.uid }.getOrNull() },
            currentUserPhoneProvider = { runCatching { Firebase.auth.currentUser?.phoneNumber }.getOrNull() },
            consentRepository = ConsentRepository(appContext),
            phoneVerificationRepository = PhoneVerificationRepository(appContext),
            appContext = appContext,
          ) as T
        }
      }
  }
}
