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
import com.example.ui.legal.LegalPolicies
import com.example.util.ImageCompressionHelper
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
  val vehicleType: VehicleType = VehicleType.E_RICKSHAW,
  val vehicleNumber: String = "",
  val licenseNumber: String = "",
  val selfiePhotoBase64: String = "",
  val vehiclePlatePhotoBase64: String = "",
  val idCardPhotoBase64: String = "",
  val termsAccepted: Boolean = false,
  val encodingSlot: KycPhotoSlot? = null,
  val isSubmitting: Boolean = false,
  val uploadProgress: Float = 0f,
  val isOfflineError: Boolean = false,
  val errorMessage: String? = null,
  val successEventId: Int = 0,
  val successMessageType: DriverSuccessType? = null,
) {
  val isFormValid: Boolean
    get() =
      driverName.trim().length >= 2 &&
        villageName.trim().length >= 2 &&
        vehicleNumber.trim().length >= 4 &&
        licenseNumber.trim().length >= 4 &&
        selfiePhotoBase64.isNotBlank() &&
        vehiclePlatePhotoBase64.isNotBlank() &&
        idCardPhotoBase64.isNotBlank() &&
        termsAccepted

  val uploadedPhotoCount: Int
    get() =
      listOf(selfiePhotoBase64, vehiclePlatePhotoBase64, idCardPhotoBase64)
        .count { it.isNotBlank() }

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
              state.copy(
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
        _uiState.update { state ->
          when (slot) {
            KycPhotoSlot.SELFIE -> state.copy(selfiePhotoBase64 = base64, encodingSlot = null)
            KycPhotoSlot.VEHICLE_PLATE ->
              state.copy(vehiclePlatePhotoBase64 = base64, encodingSlot = null)
            KycPhotoSlot.ID_CARD -> state.copy(idCardPhotoBase64 = base64, encodingSlot = null)
          }
        }
      },
      onFailure = { error ->
        _uiState.update {
          it.copy(
            encodingSlot = null,
            errorMessage = error.localizedMessage ?: "Failed to process selected image",
          )
        }
      },
    )
  }

  fun submitKyc(context: Context, verifiedPhoneNumber: String) {
    val current = _uiState.value
    if (current.isSubmitting || current.encodingSlot != null) return

    if (!current.isFormValid) {
      _uiState.update {
        it.copy(errorMessage = "Please fill all details and upload all 3 photos.")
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
