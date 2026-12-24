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
import com.example.data.repository.AuthRepository
import com.example.data.repository.ConsentGateway
import com.example.data.repository.ConsentRepository
import com.example.data.repository.PhoneAlreadyLinkedException
import com.example.data.repository.UserProfileGateway
import com.example.ui.legal.LegalPolicies
import com.example.util.BiometricHelper
import com.example.util.PinLockoutState
import com.example.util.ImageCompressionHelper
import com.example.util.PhoneNumberHintHelper
import com.example.util.PhoneValidationResult
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

data class SimBindingUiState(
  val stage: AuthLockStage = AuthLockStage.CHECKING,
  val boundRecord: SimBindingRecord? = null,
  val canUseBiometric: Boolean = false,
  val phoneNumberInput: String = "",
  val phoneHintSelected: Boolean = false,
  val isRequestingPhoneHint: Boolean = false,
  val phoneHintUnavailableNotice: Boolean = false,
  val phoneValidationError: Boolean = false,
  val deviceMismatchReset: Boolean = false,
  val phoneAlreadyLinkedError: Boolean = false,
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
  private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

  private val _uiState = MutableStateFlow(SimBindingUiState())
  val uiState: StateFlow<SimBindingUiState> = _uiState.asStateFlow()

  private val checkMutex = Mutex()
  // Prevents an explicit "Change number" action from immediately bouncing back to unlock.
  private var skipCloudRestoreForSession: Boolean = false
  private var checkedCloudForUid: String? = null
  private var pinLockoutState: PinLockoutState = PinLockoutState()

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
      // Riders skip Fingerprint & PIN lock and go straight into the app.
      AuthLockStage.UNLOCKED_MAIN_APP
    }
  }

  /**
   * Restores saved binding on app launch/resume.
   * Never wipes the user's session on airplane mode, weak signal, or SIM ID changes.
   * Returning riders unlock automatically; returning drivers land on Fingerprint/PIN unlock.
   * If local data is missing or belongs to another Google UID, checks Firestore so an existing
   * account is restored automatically instead of showing profile creation again.
   */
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
                isCloudRestoredAccount = resolvedRecord.role == "driver" && resolvedRecord.appPinHash.isBlank(),
                pinLockoutRemainingSeconds = lockoutRemaining,
                accountLookupFailed = false,
                deviceMismatchReset = false,
                errorMessage = null,
              )
            }
            return@withLock
          } else {
            // Different Google account or restored backup onto a different device.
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
            _uiState.update {
              SimBindingUiState(
                stage = AuthLockStage.STAGE_A_PHONE_HINT,
                boundRecord = null,
                canUseBiometric = canBiometric,
                biometricToggleEnabled = canBiometric,
                accountLookupFailed = lookupResult?.isFailure == true,
                deviceMismatchReset = isDeviceMismatch,
              )
            }
            return@withLock
          }
        }

        // No local record: check Firestore once per UID session before showing signup.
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

        val prefilledPhone =
          PhoneNumberHintHelper.normalizeToTenDigits(currentUserPhoneProvider())
        _uiState.update { state ->
          val nextStage =
            when {
              state.stage == AuthLockStage.UNLOCKED_MAIN_APP && state.boundRecord != null ->
                AuthLockStage.UNLOCKED_MAIN_APP
              state.stage == AuthLockStage.STAGE_A_PROFILE_SETUP && state.isPhoneValid ->
                AuthLockStage.STAGE_A_PROFILE_SETUP
              else -> AuthLockStage.STAGE_A_PHONE_HINT
            }
          val resolvedPhoneInput =
            if (nextStage == AuthLockStage.STAGE_A_PHONE_HINT &&
              state.phoneNumberInput.isBlank() &&
              !prefilledPhone.isNullOrBlank()
            ) {
              prefilledPhone
            } else {
              state.phoneNumberInput
            }
          state.copy(
            stage = nextStage,
            boundRecord = if (nextStage == AuthLockStage.UNLOCKED_MAIN_APP) state.boundRecord else null,
            phoneNumberInput = resolvedPhoneInput,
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
        if (cloudProfile.boundSubscriptionId.toInt() == VERIFICATION_SOURCE_GOOGLE_HINT) {
          "Google Phone Hint"
        } else {
          "Google Account"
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
      _uiState.update {
        it.copy(
          phoneNumberInput = normalized,
          phoneHintSelected = true,
          isRequestingPhoneHint = false,
          phoneHintUnavailableNotice = false,
          phoneValidationError = false,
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
    val digits = raw.filter { it.isDigit() }.take(10)
    _uiState.update {
      it.copy(
        phoneNumberInput = digits,
        phoneHintSelected = it.phoneHintSelected && digits == it.phoneNumberInput,
        phoneValidationError = false,
        phoneAlreadyLinkedError = false,
        errorMessage = null,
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
      _uiState.update {
        it.copy(
          stage = AuthLockStage.STAGE_A_PROFILE_SETUP,
          phoneValidationError = false,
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
          phoneAlreadyLinkedError = false,
          errorMessage = null,
        )
      }
      val currentUid = currentUserIdProvider()
      val deviceId = context?.let { deviceIdProvider(it) }
      val canBiometric = context?.let { biometricChecker(it) } ?: current.canUseBiometric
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
            isCloudRestoredAccount = matchingLocal.role == "driver" && matchingLocal.appPinHash.isBlank(),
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
            isCloudRestoredAccount = restoredRecord.role == "driver" && restoredRecord.appPinHash.isBlank(),
            accountLookupFailed = false,
            isCheckingExistingAccount = false,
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
      if (current.phoneHintSelected) VERIFICATION_SOURCE_GOOGLE_HINT
      else VERIFICATION_SOURCE_MANUAL
    val sourceLabel =
      if (current.phoneHintSelected) "Google Phone Hint" else "Manual Entry"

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
        // Attempt immutable backend audit write; compatible with both pre- and post-rule deployment.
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

  /** Allows an already-created account restored from Firestore to sign in via its verified Google session. */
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
    viewModelScope.launch {
      simStore.clearBinding()
      _uiState.update { state ->
        SimBindingUiState(
          stage = AuthLockStage.STAGE_A_PHONE_HINT,
          boundRecord = null,
          canUseBiometric = state.canUseBiometric,
          biometricToggleEnabled = state.canUseBiometric,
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

  companion object {
    const val PHONE_HINT_SUBSCRIPTION_ID: Int = 0
    const val VERIFICATION_SOURCE_MANUAL: Int = 0
    const val VERIFICATION_SOURCE_GOOGLE_HINT: Int = 1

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
          ) as T
        }
      }
  }
}
