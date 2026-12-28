package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.VehicleType
import com.example.data.repository.ConsentGateway
import com.example.data.repository.ConsentRepository
import com.example.data.repository.DriverKycApplicationDoc
import com.example.data.repository.DriverKycGateway
import com.example.data.repository.DriverKycRepository
import com.example.data.repository.DriverKycSubmission
import com.example.domain.KycFieldValidationResult
import com.example.domain.KycValidationRules
import com.example.ui.legal.LegalPolicies
import com.example.util.ImageCompressionHelper
import com.example.util.KycPhotoIssue
import com.example.util.KycPhotoValidator
import com.example.util.NetworkHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DriverSubRoute {
  GATE,
  KYC_FORM,
  ADMIN_APPROVAL,
  DRIVER_DASHBOARD,
  POST_RIDE,
}

enum class KycPhotoSlot {
  SELFIE,
  VEHICLE_PLATE,
  ID_CARD,
}

enum class AdminFilterTab {
  PENDING,
  APPROVED,
  REJECTED,
}

data class DriverUiState(
  val subRoute: DriverSubRoute = DriverSubRoute.GATE,
  val isAdmin: Boolean = false,
  val isLoadingApplication: Boolean = false,
  val myApplication: DriverKycApplicationDoc? = null,
  val adminApplications: List<DriverKycApplicationDoc> = emptyList(),
  val adminFilter: AdminFilterTab = AdminFilterTab.PENDING,
  val isReviewingPhone: String? = null,
  // KYC form inputs
  val driverName: String = "",
  val villageName: String = "",
  val vehicleType: VehicleType = VehicleType.AUTO,
  val vehicleNumber: String = "",
  val licenseNumber: String = "",
  val selfiePhotoBase64: String = "",
  val vehiclePlatePhotoBase64: String = "",
  val idCardPhotoBase64: String = "",
  val selfiePhotoHash: String = "",
  val vehiclePlatePhotoHash: String = "",
  val idCardPhotoHash: String = "",
  val selfiePhotoIssue: KycPhotoIssue? = null,
  val vehiclePlatePhotoIssue: KycPhotoIssue? = null,
  val idCardPhotoIssue: KycPhotoIssue? = null,
  val hasAttemptedSubmit: Boolean = false,
  val termsAccepted: Boolean = false,
  val encodingSlot: KycPhotoSlot? = null,
  val isSubmitting: Boolean = false,
  val uploadProgress: Float = 0f,
  val isOfflineError: Boolean = false,
  val errorMessage: String? = null,
  val successEventId: Int = 0,
  val successMessageType: DriverSuccessType? = null,
) {
  val fieldValidation: KycFieldValidationResult
    get() =
      KycValidationRules.validateAllFields(
        driverName = driverName,
        villageName = villageName,
        vehicleType = vehicleType,
        vehicleNumber = vehicleNumber,
        licenseNumber = licenseNumber,
      )

  val allPhotosValidAndUnique: Boolean
    get() =
      selfiePhotoBase64.isNotBlank() &&
        vehiclePlatePhotoBase64.isNotBlank() &&
        idCardPhotoBase64.isNotBlank() &&
        selfiePhotoIssue == null &&
        vehiclePlatePhotoIssue == null &&
        idCardPhotoIssue == null &&
        selfiePhotoBase64 != vehiclePlatePhotoBase64 &&
        selfiePhotoBase64 != idCardPhotoBase64 &&
        vehiclePlatePhotoBase64 != idCardPhotoBase64

  val isFormValid: Boolean
    get() = fieldValidation.isAllValid && allPhotosValidAndUnique && termsAccepted

  val uploadedPhotoCount: Int
    get() =
      listOf(
        selfiePhotoBase64.isNotBlank() && selfiePhotoIssue == null,
        vehiclePlatePhotoBase64.isNotBlank() && vehiclePlatePhotoIssue == null,
        idCardPhotoBase64.isNotBlank() && idCardPhotoIssue == null,
      ).count { it }

  val filteredAdminApplications: List<DriverKycApplicationDoc>
    get() =
      when (adminFilter) {
        AdminFilterTab.PENDING -> adminApplications.filter { it.status == "pending" }
        AdminFilterTab.APPROVED -> adminApplications.filter { it.status == "approved" }
        AdminFilterTab.REJECTED -> adminApplications.filter { it.status == "rejected" }
      }
}

enum class DriverSuccessType {
  KYC_SUBMITTED,
  ADMIN_APPROVED,
  ADMIN_REJECTED,
}

class DriverViewModel(
  private val repository: DriverKycGateway?,
  private val onlineChecker: (Context) -> Boolean = { NetworkHelper.isOnline(it) },
  private val consentRepository: ConsentGateway? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(DriverUiState())
  val uiState: StateFlow<DriverUiState> = _uiState.asStateFlow()

  private var myAppJob: Job? = null
  private var adminAppsJob: Job? = null
  private var observedUserId: String? = null
  private var observedAdmin: Boolean = false
  private var prefilledFromDoc: Boolean = false
  private var hasAutoRoutedToDashboard: Boolean = false

  fun startObserving(userId: String, isAdmin: Boolean) {
    if (repository == null) {
      _uiState.update { it.copy(isAdmin = isAdmin, isLoadingApplication = false) }
      return
    }
    if (observedUserId == userId && observedAdmin == isAdmin && myAppJob?.isActive == true) {
      return
    }

    observedUserId = userId
    observedAdmin = isAdmin
    _uiState.update { it.copy(isAdmin = isAdmin, isLoadingApplication = true) }

    myAppJob?.cancel()
    myAppJob =
      viewModelScope.launch {
        repository
          .observeMyKycApplication(userId)
          .catch { error ->
            val firestoreError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            _uiState.update {
              it.copy(
                isLoadingApplication = false,
                errorMessage = (firestoreError ?: error).localizedMessage,
              )
            }
          }
          .collect { doc ->
            _uiState.update { state ->
              val prefill =
                if (doc != null && !prefilledFromDoc) {
                  prefilledFromDoc = true
                  doc
                } else {
                  null
                }
              val autoRouteDashboard =
                doc != null &&
                  doc.status == "approved" &&
                  !hasAutoRoutedToDashboard &&
                  state.subRoute == DriverSubRoute.GATE
              if (autoRouteDashboard) {
                hasAutoRoutedToDashboard = true
              }
              state.copy(
                subRoute = if (autoRouteDashboard) DriverSubRoute.DRIVER_DASHBOARD else state.subRoute,
                isLoadingApplication = false,
                myApplication = doc,
                driverName = prefill?.driverName ?: state.driverName,
                villageName = prefill?.villageName ?: state.villageName,
                vehicleType = prefill?.resolvedVehicleType() ?: state.vehicleType,
                vehicleNumber = prefill?.vehicleNumber ?: state.vehicleNumber,
                licenseNumber = prefill?.licenseNumber ?: state.licenseNumber,
                selfiePhotoBase64 = prefill?.selfiePhotoData ?: state.selfiePhotoBase64,
                vehiclePlatePhotoBase64 =
                  prefill?.vehiclePlatePhotoData ?: state.vehiclePlatePhotoBase64,
                idCardPhotoBase64 = prefill?.idCardPhotoData ?: state.idCardPhotoBase64,
                selfiePhotoHash =
                  if (prefill != null) KycPhotoValidator.computeHash(prefill.selfiePhotoData)
                  else state.selfiePhotoHash,
                vehiclePlatePhotoHash =
                  if (prefill != null) KycPhotoValidator.computeHash(prefill.vehiclePlatePhotoData)
                  else state.vehiclePlatePhotoHash,
                idCardPhotoHash =
                  if (prefill != null) KycPhotoValidator.computeHash(prefill.idCardPhotoData)
                  else state.idCardPhotoHash,
              )
            }
          }
      }

    adminAppsJob?.cancel()
    if (isAdmin) {
      adminAppsJob =
        viewModelScope.launch {
          repository
            .observeAllKycApplications()
            .catch { error ->
              val firestoreError =
                generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
              if (firestoreError == null && error is CancellationException) throw error
              _uiState.update {
                it.copy(errorMessage = (firestoreError ?: error).localizedMessage)
              }
            }
            .collect { docs ->
              _uiState.update { it.copy(adminApplications = docs) }
            }
        }
    }
  }

  fun refreshStatus(userId: String, isAdmin: Boolean) {
    observedUserId = null
    startObserving(userId = userId, isAdmin = isAdmin)
  }

  fun openKycForm() {
    val existing = _uiState.value.myApplication
    _uiState.update { state ->
      if (existing != null && state.driverName.isBlank()) {
        state.copy(
          subRoute = DriverSubRoute.KYC_FORM,
          driverName = existing.driverName,
          villageName = existing.villageName,
          vehicleType = existing.resolvedVehicleType(),
          vehicleNumber = existing.vehicleNumber,
          licenseNumber = existing.licenseNumber,
          selfiePhotoBase64 = existing.selfiePhotoData,
          vehiclePlatePhotoBase64 = existing.vehiclePlatePhotoData,
          idCardPhotoBase64 = existing.idCardPhotoData,
          isOfflineError = false,
          errorMessage = null,
        )
      } else {
        state.copy(
          subRoute = DriverSubRoute.KYC_FORM,
          isOfflineError = false,
          errorMessage = null,
        )
      }
    }
  }

  fun openAdminApproval() {
    _uiState.update {
      it.copy(
        subRoute = DriverSubRoute.ADMIN_APPROVAL,
        isOfflineError = false,
        errorMessage = null,
      )
    }
  }

  fun openDriverDashboard() {
    _uiState.update {
      it.copy(
        subRoute = DriverSubRoute.DRIVER_DASHBOARD,
        isOfflineError = false,
        errorMessage = null,
      )
    }
  }

  fun openPostRide() {
    _uiState.update {
      it.copy(
        subRoute = DriverSubRoute.POST_RIDE,
        isOfflineError = false,
        errorMessage = null,
      )
    }
  }

  fun backToGate() {
    _uiState.update {
      it.copy(
        subRoute = DriverSubRoute.GATE,
        isOfflineError = false,
        errorMessage = null,
      )
    }
  }

  fun setAdminFilter(filter: AdminFilterTab) {
    _uiState.update { it.copy(adminFilter = filter) }
  }

  fun onDriverNameChanged(value: String) {
    _uiState.update { it.copy(driverName = value.take(80), isOfflineError = false, errorMessage = null) }
  }

  fun onVillageNameChanged(value: String) {
    _uiState.update { it.copy(villageName = value.take(80), isOfflineError = false, errorMessage = null) }
  }

  fun onVehicleTypeSelected(type: VehicleType) {
    _uiState.update { it.copy(vehicleType = type, isOfflineError = false, errorMessage = null) }
  }

  fun onVehicleNumberChanged(value: String) {
    _uiState.update {
      it.copy(
        vehicleNumber = value.uppercase().take(24),
        isOfflineError = false,
        errorMessage = null,
      )
    }
  }

  fun onLicenseNumberChanged(value: String) {
    _uiState.update {
      it.copy(
        licenseNumber = value.uppercase().take(32),
        isOfflineError = false,
        errorMessage = null,
      )
    }
  }

  fun attachPhotoFromUri(context: Context, slot: KycPhotoSlot, uri: Uri) {
    viewModelScope.launch {
      _uiState.update { it.copy(encodingSlot = slot, errorMessage = null) }
      val encodedResult = ImageCompressionHelper.encodeUriToBase64Jpeg(context, uri)
      applyEncodedPhoto(slot, encodedResult)
    }
  }

  fun attachPhotoFromBitmap(slot: KycPhotoSlot, bitmap: Bitmap) {
    viewModelScope.launch {
      _uiState.update { it.copy(encodingSlot = slot, errorMessage = null) }
      val encodedResult = ImageCompressionHelper.encodeBitmapToBase64Jpeg(bitmap)
      applyEncodedPhoto(slot, encodedResult)
    }
  }

  private fun applyEncodedPhoto(slot: KycPhotoSlot, encodedResult: Result<String>) {
    encodedResult.fold(
      onSuccess = { base64 ->
        val stateBefore = _uiState.value
        val otherHashes = buildSet {
          if (slot != KycPhotoSlot.SELFIE && stateBefore.selfiePhotoHash.isNotBlank()) {
            add(stateBefore.selfiePhotoHash)
          }
          if (slot != KycPhotoSlot.VEHICLE_PLATE && stateBefore.vehiclePlatePhotoHash.isNotBlank()) {
            add(stateBefore.vehiclePlatePhotoHash)
          }
          if (slot != KycPhotoSlot.ID_CARD && stateBefore.idCardPhotoHash.isNotBlank()) {
            add(stateBefore.idCardPhotoHash)
          }
        }
        val quality = KycPhotoValidator.validateBase64Photo(slot, base64, otherHashes)
        _uiState.update { state ->
          if (quality.isValid) {
            when (slot) {
              KycPhotoSlot.SELFIE ->
                state.copy(
                  selfiePhotoBase64 = base64,
                  selfiePhotoHash = quality.sha256Hash,
                  selfiePhotoIssue = null,
                  encodingSlot = null,
                  errorMessage = null,
                )
              KycPhotoSlot.VEHICLE_PLATE ->
                state.copy(
                  vehiclePlatePhotoBase64 = base64,
                  vehiclePlatePhotoHash = quality.sha256Hash,
                  vehiclePlatePhotoIssue = null,
                  encodingSlot = null,
                  errorMessage = null,
                )
              KycPhotoSlot.ID_CARD ->
                state.copy(
                  idCardPhotoBase64 = base64,
                  idCardPhotoHash = quality.sha256Hash,
                  idCardPhotoIssue = null,
                  encodingSlot = null,
                  errorMessage = null,
                )
            }
          } else {
            when (slot) {
              KycPhotoSlot.SELFIE ->
                state.copy(
                  selfiePhotoBase64 = "",
                  selfiePhotoHash = "",
                  selfiePhotoIssue = quality.issue,
                  encodingSlot = null,
                )
              KycPhotoSlot.VEHICLE_PLATE ->
                state.copy(
                  vehiclePlatePhotoBase64 = "",
                  vehiclePlatePhotoHash = "",
                  vehiclePlatePhotoIssue = quality.issue,
                  encodingSlot = null,
                )
              KycPhotoSlot.ID_CARD ->
                state.copy(
                  idCardPhotoBase64 = "",
                  idCardPhotoHash = "",
                  idCardPhotoIssue = quality.issue,
                  encodingSlot = null,
                )
            }
          }
        }
      },
      onFailure = { error ->
        _uiState.update { state ->
          val issue = KycPhotoIssue.INVALID_FORMAT
          when (slot) {
            KycPhotoSlot.SELFIE ->
              state.copy(selfiePhotoIssue = issue, encodingSlot = null, errorMessage = error.localizedMessage)
            KycPhotoSlot.VEHICLE_PLATE ->
              state.copy(vehiclePlatePhotoIssue = issue, encodingSlot = null, errorMessage = error.localizedMessage)
            KycPhotoSlot.ID_CARD ->
              state.copy(idCardPhotoIssue = issue, encodingSlot = null, errorMessage = error.localizedMessage)
          }
        }
      },
    )
  }

  fun submitKyc(context: Context, verifiedPhoneNumber: String) {
    val current = _uiState.value
    if (current.isSubmitting || current.encodingSlot != null) return

    if (!current.isFormValid) {
      _uiState.update {
        it.copy(
          hasAttemptedSubmit = true,
          errorMessage = "Please fix all highlighted details and upload 3 clear, different photos.",
        )
      }
      return
    }

    if (repository == null) {
      _uiState.update {
        it.copy(
          subRoute = DriverSubRoute.GATE,
          myApplication =
            DriverKycApplicationDoc(
              userId = "local-test-user",
              verifiedPhoneNumber = verifiedPhoneNumber,
              driverName = current.driverName.trim(),
              villageName = current.villageName.trim(),
              vehicleType = current.vehicleType.name,
              vehicleNumber = current.vehicleNumber.trim().uppercase(),
              licenseNumber = current.licenseNumber.trim().uppercase(),
              selfiePhotoData = current.selfiePhotoBase64,
              vehiclePlatePhotoData = current.vehiclePlatePhotoBase64,
              idCardPhotoData = current.idCardPhotoBase64,
              status = "pending",
            ),
          uploadProgress = 1f,
          isSubmitting = false,
          successEventId = it.successEventId + 1,
          successMessageType = DriverSuccessType.KYC_SUBMITTED,
        )
      }
      return
    }

    if (!onlineChecker(context)) {
      _uiState.update {
        it.copy(isOfflineError = true, isSubmitting = false, errorMessage = null)
      }
      return
    }

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isSubmitting = true,
          uploadProgress = 0.35f,
          isOfflineError = false,
          errorMessage = null,
        )
      }

      val submission =
        DriverKycSubmission(
          verifiedPhoneNumber = verifiedPhoneNumber,
          driverName = current.driverName,
          villageName = current.villageName,
          vehicleType = current.vehicleType,
          vehicleNumber = current.vehicleNumber,
          licenseNumber = current.licenseNumber,
          selfiePhotoData = current.selfiePhotoBase64,
          vehiclePlatePhotoData = current.vehiclePlatePhotoBase64,
          idCardPhotoData = current.idCardPhotoBase64,
        )

      _uiState.update { it.copy(uploadProgress = 0.72f) }
      val result = repository.submitKycApplication(submission)

      result.fold(
        onSuccess = {
          if (consentRepository != null) {
            consentRepository.recordConsent(
              role = "driver",
              surface = "driver_kyc",
              termsAccepted = true,
              termsVersion = LegalPolicies.TERMS_VERSION,
              privacyPolicyVersion = LegalPolicies.PRIVACY_POLICY_VERSION,
            )
          }
          _uiState.update {
            it.copy(
              isSubmitting = false,
              uploadProgress = 1f,
              subRoute = DriverSubRoute.GATE,
              errorMessage = null,
              successEventId = it.successEventId + 1,
              successMessageType = DriverSuccessType.KYC_SUBMITTED,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isSubmitting = false,
              uploadProgress = 0f,
              isOfflineError = !onlineChecker(context),
              errorMessage = error.localizedMessage ?: "KYC submission failed",
            )
          }
        },
      )
    }
  }

  fun reviewApplication(
    context: Context,
    verifiedPhoneNumber: String,
    approve: Boolean,
    rejectionReason: String = "",
  ) {
    val current = _uiState.value
    if (current.isReviewingPhone != null) return

    if (repository != null && !onlineChecker(context)) {
      _uiState.update { it.copy(isOfflineError = true, errorMessage = null) }
      return
    }

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isReviewingPhone = verifiedPhoneNumber,
          isOfflineError = false,
          errorMessage = null,
        )
      }

      if (repository == null) {
        _uiState.update { state ->
          val updated =
            state.adminApplications.map { app ->
              if (app.verifiedPhoneNumber == verifiedPhoneNumber) {
                app.copy(
                  status = if (approve) "approved" else "rejected",
                  rejectionReason = if (approve) "" else rejectionReason.trim(),
                )
              } else {
                app
              }
            }
          state.copy(
            adminApplications = updated,
            isReviewingPhone = null,
            successEventId = state.successEventId + 1,
            successMessageType =
              if (approve) DriverSuccessType.ADMIN_APPROVED else DriverSuccessType.ADMIN_REJECTED,
          )
        }
        return@launch
      }

      val result =
        repository.reviewKycApplication(
          verifiedPhoneNumber = verifiedPhoneNumber,
          approve = approve,
          rejectionReason = rejectionReason,
        )

      result.fold(
        onSuccess = {
          _uiState.update {
            it.copy(
              isReviewingPhone = null,
              errorMessage = null,
              successEventId = it.successEventId + 1,
              successMessageType =
                if (approve) DriverSuccessType.ADMIN_APPROVED else DriverSuccessType.ADMIN_REJECTED,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isReviewingPhone = null,
              isOfflineError = !onlineChecker(context),
              errorMessage = error.localizedMessage ?: "Failed to update KYC review status",
            )
          }
        },
      )
    }
  }

  fun onTermsAcceptedChanged(accepted: Boolean) {
    _uiState.update { it.copy(termsAccepted = accepted, errorMessage = null) }
  }

  fun clearError() {
    _uiState.update { it.copy(isOfflineError = false, errorMessage = null) }
  }

  override fun onCleared() {
    myAppJob?.cancel()
    adminAppsJob?.cancel()
    super.onCleared()
  }

  companion object {
    fun factory(context: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          val appContext = context.applicationContext
          return DriverViewModel(
            repository = DriverKycRepository(appContext),
            consentRepository = ConsentRepository(appContext),
          ) as T
        }
      }
  }
}
