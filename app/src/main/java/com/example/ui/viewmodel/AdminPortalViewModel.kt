package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.ComplaintDoc
import com.example.data.model.ComplaintSeverity
import com.example.data.model.ComplaintStatus
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.repository.AdminPortalGateway
import com.example.data.repository.AdminPortalRepository
import com.example.data.repository.AdminUserDoc
import com.example.data.repository.ComplaintGateway
import com.example.data.repository.ComplaintRepository
import com.example.data.repository.RotatedWebhookSecretResult
import com.example.data.repository.VerificationPublicConfig
import com.example.util.NetworkHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminPortalTab {
  OVERVIEW,
  KYC,
  RIDES,
  USERS,
  COMPLAINTS,
}

enum class AdminComplaintFilter {
  ALL,
  OPEN,
  URGENT,
  REVIEWING,
  RESOLVED,
}

enum class AdminUserFilter {
  ALL,
  DRIVERS,
  RIDERS,
  BLOCKED,
}

enum class AdminRideFilter {
  ALL,
  ACTIVE,
  IN_PROGRESS,
  ENDED,
}

data class AdminPortalUiState(
  val isVisible: Boolean = false,
  val isVaultUnlocked: Boolean = false,
  val vaultError: String? = null,
  val activeTab: AdminPortalTab = AdminPortalTab.OVERVIEW,
  val isLoadingUsers: Boolean = false,
  val isLoadingRides: Boolean = false,
  val users: List<AdminUserDoc> = emptyList(),
  val rides: List<RideDoc> = emptyList(),
  val complaints: List<ComplaintDoc> = emptyList(),
  val isLoadingComplaints: Boolean = false,
  val complaintFilter: AdminComplaintFilter = AdminComplaintFilter.ALL,
  val complaintSearchQuery: String = "",
  val busyComplaintId: String? = null,
  val userFilter: AdminUserFilter = AdminUserFilter.ALL,
  val userSearchQuery: String = "",
  val rideFilter: AdminRideFilter = AdminRideFilter.ALL,
  val rideSearchQuery: String = "",
  val busyUserPhone: String? = null,
  val busyRideId: String? = null,
  val verificationConfig: VerificationPublicConfig = VerificationPublicConfig(),
  val isSavingVerificationConfig: Boolean = false,
  val isRotatingWebhookSecret: Boolean = false,
  val generatedWebhookSecret: RotatedWebhookSecretResult? = null,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
) {
  val openComplaintsCount: Int
    get() = complaints.count { it.resolvedStatus() == ComplaintStatus.OPEN || it.resolvedStatus() == ComplaintStatus.REVIEWING }
  val urgentComplaintsCount: Int
    get() = complaints.count {
      it.resolvedSeverity() == ComplaintSeverity.URGENT &&
        (it.resolvedStatus() == ComplaintStatus.OPEN || it.resolvedStatus() == ComplaintStatus.REVIEWING)
    }
  val filteredComplaints: List<ComplaintDoc>
    get() {
      val q = complaintSearchQuery.trim().lowercase()
      return complaints.filter { c ->
        val st = c.resolvedStatus()
        val matchesFilter =
          when (complaintFilter) {
            AdminComplaintFilter.ALL -> true
            AdminComplaintFilter.OPEN -> st == ComplaintStatus.OPEN
            AdminComplaintFilter.URGENT -> c.resolvedSeverity() == ComplaintSeverity.URGENT && st != ComplaintStatus.RESOLVED && st != ComplaintStatus.DISMISSED
            AdminComplaintFilter.REVIEWING -> st == ComplaintStatus.REVIEWING
            AdminComplaintFilter.RESOLVED -> st == ComplaintStatus.RESOLVED || st == ComplaintStatus.DISMISSED
          }
        val matchesQuery =
          q.isBlank() ||
            c.reporterName.lowercase().contains(q) ||
            c.reporterPhone.lowercase().contains(q) ||
            c.againstName.lowercase().contains(q) ||
            c.againstPhone.lowercase().contains(q) ||
            c.rideSummary.lowercase().contains(q) ||
            c.vehicleNumber.lowercase().contains(q) ||
            c.description.lowercase().contains(q) ||
            c.complaintId.lowercase().contains(q)
        matchesFilter && matchesQuery
      }
    }
  val totalDrivers: Int get() = users.count { it.role == "driver" }
  val totalRiders: Int get() = users.count { it.role == "rider" }
  val blockedUsersCount: Int get() = users.count { it.isAccountBlocked() }
  val verifiedDriversCount: Int get() = users.count { it.driverStatus == "verified" }
  val activeRidesCount: Int get() = rides.count { it.resolvedStatus() == RideLifecycleStatus.ACTIVE }
  val inProgressRidesCount: Int get() = rides.count { it.resolvedStatus() == RideLifecycleStatus.IN_PROGRESS }
  val completedRidesCount: Int get() = rides.count { it.resolvedStatus() == RideLifecycleStatus.COMPLETED }
  val estimatedGrossFareVolume: Int
    get() =
      rides
        .filter { it.resolvedStatus() != RideLifecycleStatus.CANCELLED }
        .sumOf { (it.totalSeats - it.availableSeats).coerceAtLeast(0) * it.pricePerSeat }

  val filteredUsers: List<AdminUserDoc>
    get() {
      val q = userSearchQuery.trim().lowercase()
      return users.filter { user ->
        val matchesRole =
          when (userFilter) {
            AdminUserFilter.ALL -> true
            AdminUserFilter.DRIVERS -> user.role == "driver"
            AdminUserFilter.RIDERS -> user.role == "rider"
            AdminUserFilter.BLOCKED -> user.isAccountBlocked()
          }
        val matchesQuery =
          q.isBlank() ||
            user.fullName.lowercase().contains(q) ||
            user.verifiedPhoneNumber.lowercase().contains(q) ||
            user.blockReason.lowercase().contains(q)
        matchesRole && matchesQuery
      }
    }

  val filteredRides: List<RideDoc>
    get() {
      val q = rideSearchQuery.trim().lowercase()
      return rides.filter { ride ->
        val status = ride.resolvedStatus()
        val matchesStatus =
          when (rideFilter) {
            AdminRideFilter.ALL -> true
            AdminRideFilter.ACTIVE -> status == RideLifecycleStatus.ACTIVE
            AdminRideFilter.IN_PROGRESS -> status == RideLifecycleStatus.IN_PROGRESS
            AdminRideFilter.ENDED ->
              status == RideLifecycleStatus.COMPLETED || status == RideLifecycleStatus.CANCELLED
          }
        val matchesQuery =
          q.isBlank() ||
            ride.driverName.lowercase().contains(q) ||
            ride.fromName.lowercase().contains(q) ||
            ride.toName.lowercase().contains(q) ||
            ride.vehicleNumber.lowercase().contains(q)
        matchesStatus && matchesQuery
      }
    }
}

class AdminPortalViewModel(
  private val repository: AdminPortalGateway?,
  private val complaintRepository: ComplaintGateway? = null,
  private val onlineChecker: (Context) -> Boolean = { NetworkHelper.isOnline(it) },
  private val currentAdminUidProvider: () -> String? = {
    runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
  },
) : ViewModel() {

  private val _uiState = MutableStateFlow(AdminPortalUiState())
  val uiState: StateFlow<AdminPortalUiState> = _uiState.asStateFlow()

  private var usersJob: Job? = null
  private var ridesJob: Job? = null
  private var complaintsJob: Job? = null
  private var verificationConfigJob: Job? = null

  /**
   * Secret entry trigger. Only opens the vault re-auth gate when the signed-in
   * Firebase account is verified as Admin. Silently ignores non-admins.
   */
  fun openSecretVaultGate(isAdmin: Boolean) {
    if (!isAdmin) return
    _uiState.update {
      it.copy(
        isVisible = true,
        isVaultUnlocked = false,
        vaultError = null,
        errorMessage = null,
        statusMessage = null,
      )
    }
  }

  /** Unlocks the portal after Admin confirms biometric / shield check and starts live streams. */
  fun unlockVault(isAdmin: Boolean) {
    if (!isAdmin) {
      closeAndLock()
      return
    }
    _uiState.update {
      it.copy(
        isVisible = true,
        isVaultUnlocked = true,
        vaultError = null,
        activeTab = AdminPortalTab.OVERVIEW,
      )
    }
    startObservingAll()
  }

  fun setVaultError(message: String) {
    _uiState.update { it.copy(vaultError = message) }
  }

  /** Immediately locks the vault, hides the portal, and cancels all privileged Firestore listeners. */
  fun closeAndLock() {
    usersJob?.cancel()
    ridesJob?.cancel()
    complaintsJob?.cancel()
    verificationConfigJob?.cancel()
    usersJob = null
    ridesJob = null
    complaintsJob = null
    verificationConfigJob = null
    _uiState.update {
      AdminPortalUiState(
        isVisible = false,
        isVaultUnlocked = false,
      )
    }
  }

  fun selectTab(tab: AdminPortalTab) {
    _uiState.update { it.copy(activeTab = tab, errorMessage = null, statusMessage = null) }
  }

  fun setUserFilter(filter: AdminUserFilter) {
    _uiState.update { it.copy(userFilter = filter) }
  }

  fun onUserSearchChanged(query: String) {
    _uiState.update { it.copy(userSearchQuery = query) }
  }

  fun setRideFilter(filter: AdminRideFilter) {
    _uiState.update { it.copy(rideFilter = filter) }
  }

  fun onRideSearchChanged(query: String) {
    _uiState.update { it.copy(rideSearchQuery = query) }
  }

  fun setComplaintFilter(filter: AdminComplaintFilter) {
    _uiState.update { it.copy(complaintFilter = filter) }
  }

  fun onComplaintSearchChanged(query: String) {
    _uiState.update { it.copy(complaintSearchQuery = query) }
  }

  fun clearMessages() {
    _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
  }

  fun refreshData() {
    if (!_uiState.value.isVaultUnlocked) return
    startObservingAll()
  }

  private fun startObservingAll() {
    val repo = repository ?: return
    usersJob?.cancel()
    ridesJob?.cancel()
    complaintsJob?.cancel()
    verificationConfigJob?.cancel()

    _uiState.update {
      it.copy(
        isLoadingUsers = true,
        isLoadingRides = true,
        isLoadingComplaints = complaintRepository != null,
        errorMessage = null,
      )
    }

    usersJob =
      viewModelScope.launch {
        repo.observeAllUsers()
          .catch { error ->
            if (error is CancellationException) throw error
            _uiState.update {
              it.copy(
                isLoadingUsers = false,
                errorMessage = error.localizedMessage ?: "Failed to load users.",
              )
            }
          }
          .collect { users ->
            _uiState.update { it.copy(users = users, isLoadingUsers = false) }
          }
      }

    ridesJob =
      viewModelScope.launch {
        repo.observeAllRides()
          .catch { error ->
            if (error is CancellationException) throw error
            _uiState.update {
              it.copy(
                isLoadingRides = false,
                errorMessage = error.localizedMessage ?: "Failed to load rides.",
              )
            }
          }
          .collect { rides ->
            _uiState.update { it.copy(rides = rides, isLoadingRides = false) }
          }
      }

    complaintRepository?.let { cRepo ->
      complaintsJob =
        viewModelScope.launch {
          cRepo.observeAllComplaints()
            .catch { error ->
              if (error is CancellationException) throw error
              _uiState.update {
                it.copy(
                  isLoadingComplaints = false,
                  errorMessage = error.localizedMessage ?: "Failed to load complaints.",
                )
              }
            }
            .collect { docs ->
              _uiState.update { it.copy(complaints = docs, isLoadingComplaints = false) }
            }
        }
    }

    verificationConfigJob =
      viewModelScope.launch {
        repo.observeVerificationConfig()
          .catch { error ->
            if (error is CancellationException) throw error
          }
          .collect { cfg ->
            _uiState.update { it.copy(verificationConfig = cfg) }
          }
      }
  }

  fun updateUserRole(
    context: Context,
    phoneNumber: String,
    newRole: String,
    newDriverStatus: String,
    successNotice: String,
  ) {
    val repo = repository ?: return
    if (!onlineChecker(context)) {
      _uiState.update { it.copy(errorMessage = "Offline — please reconnect to update user access.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(busyUserPhone = phoneNumber, errorMessage = null, statusMessage = null) }
      val result = repo.updateUserRoleAndStatus(phoneNumber, newRole, newDriverStatus)
      result
        .onSuccess {
          _uiState.update { it.copy(busyUserPhone = null, statusMessage = successNotice) }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              busyUserPhone = null,
              errorMessage = err.localizedMessage ?: "Could not update user.",
            )
          }
        }
    }
  }

  fun setUserBlocked(
    context: Context,
    user: AdminUserDoc,
    blocked: Boolean,
    reason: String,
    successNotice: String,
    selfBlockNotice: String = "You cannot block your own active admin account.",
  ) {
    val repo = repository ?: return
    val currentAdminUid = currentAdminUidProvider()?.trim().orEmpty()
    if (blocked && user.userId.isNotBlank() && currentAdminUid.isNotBlank() && user.userId == currentAdminUid) {
      _uiState.update { it.copy(errorMessage = selfBlockNotice, statusMessage = null) }
      return
    }
    if (!onlineChecker(context)) {
      _uiState.update { it.copy(errorMessage = "Offline — please reconnect to update account block status.") }
      return
    }
    val phoneNumber = user.verifiedPhoneNumber
    viewModelScope.launch {
      _uiState.update { it.copy(busyUserPhone = phoneNumber, errorMessage = null, statusMessage = null) }
      val result = repo.setUserBlocked(phoneNumber, user.userId, blocked, reason)
      result
        .onSuccess {
          _uiState.update { it.copy(busyUserPhone = null, statusMessage = successNotice) }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              busyUserPhone = null,
              errorMessage = err.localizedMessage ?: "Could not update account block status.",
            )
          }
        }
    }
  }

  fun updateRideStatus(
    context: Context,
    rideId: String,
    newStatus: RideLifecycleStatus,
    successNotice: String,
  ) {
    val repo = repository ?: return
    if (!onlineChecker(context)) {
      _uiState.update { it.copy(errorMessage = "Offline — please reconnect to moderate rides.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(busyRideId = rideId, errorMessage = null, statusMessage = null) }
      val result = repo.updateRideStatus(rideId, newStatus)
      result
        .onSuccess {
          _uiState.update { it.copy(busyRideId = null, statusMessage = successNotice) }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              busyRideId = null,
              errorMessage = err.localizedMessage ?: "Could not update ride status.",
            )
          }
        }
    }
  }

  fun updateComplaintStatus(
    context: Context,
    complaintId: String,
    newStatus: ComplaintStatus,
    adminNote: String,
    successNotice: String,
  ) {
    val repo = complaintRepository ?: return
    if (!onlineChecker(context)) {
      _uiState.update { it.copy(errorMessage = "Offline — please reconnect to update complaints.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(busyComplaintId = complaintId, errorMessage = null, statusMessage = null) }
      val result = repo.updateComplaintStatus(complaintId, newStatus, adminNote)
      result
        .onSuccess {
          _uiState.update { it.copy(busyComplaintId = null, statusMessage = successNotice) }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              busyComplaintId = null,
              errorMessage = err.localizedMessage ?: "Could not update complaint.",
            )
          }
        }
    }
  }

  fun saveVerificationConfig(
    context: Context,
    enabled: Boolean,
    rawDidNumber: String,
    successNotice: String,
  ) {
    val repo = repository ?: return
    if (!onlineChecker(context)) {
      _uiState.update { it.copy(errorMessage = "Offline — please reconnect to save verification settings.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingVerificationConfig = true, errorMessage = null, statusMessage = null) }
      val result = repo.saveVerificationConfig(enabled, rawDidNumber)
      result
        .onSuccess { updated ->
          _uiState.update {
            it.copy(
              isSavingVerificationConfig = false,
              verificationConfig = updated,
              statusMessage = successNotice,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSavingVerificationConfig = false,
              errorMessage = err.localizedMessage ?: "Could not save verification settings.",
            )
          }
        }
    }
  }

  fun rotateWebhookSecret(
    context: Context,
    successNotice: String,
  ) {
    val repo = repository ?: return
    if (!onlineChecker(context)) {
      _uiState.update { it.copy(errorMessage = "Offline — please reconnect to generate webhook secret.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isRotatingWebhookSecret = true, errorMessage = null, statusMessage = null) }
      val result = repo.rotateMissedCallWebhookSecret()
      result
        .onSuccess { rotated ->
          _uiState.update {
            it.copy(
              isRotatingWebhookSecret = false,
              generatedWebhookSecret = rotated,
              statusMessage = successNotice,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isRotatingWebhookSecret = false,
              errorMessage = err.localizedMessage ?: "Could not generate webhook secret.",
            )
          }
        }
    }
  }

  fun dismissGeneratedWebhookSecret() {
    _uiState.update { it.copy(generatedWebhookSecret = null) }
  }

  override fun onCleared() {
    usersJob?.cancel()
    ridesJob?.cancel()
    complaintsJob?.cancel()
    verificationConfigJob?.cancel()
    super.onCleared()
  }

  companion object {
    fun factory(context: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return AdminPortalViewModel(
            repository = AdminPortalRepository(context.applicationContext),
            complaintRepository = ComplaintRepository(context.applicationContext),
          ) as T
        }
      }
  }
}
