package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.BookingStatus
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintDoc
import com.example.data.model.ComplaintDraft
import com.example.data.model.ComplaintParticipantOption
import com.example.data.model.ComplaintRideOption
import com.example.data.model.ComplaintSeverity
import com.example.data.model.ComplaintTargetType
import com.example.data.model.ComplaintValidation
import com.example.data.model.GeoPointData
import com.example.data.model.RideBookingDoc
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.UserBookingDoc
import com.example.data.repository.ComplaintGateway
import com.example.data.repository.ComplaintRepository
import com.example.data.repository.DriverRideGateway
import com.example.data.repository.DriverRideRepository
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

enum class ComplaintSheetTab {
  FILE,
  HISTORY,
}

data class ComplaintUiState(
  val isVisible: Boolean = false,
  val activeTab: ComplaintSheetTab = ComplaintSheetTab.FILE,
  val reporterRole: String = "rider",
  val myComplaints: List<ComplaintDoc> = emptyList(),
  val isLoadingComplaints: Boolean = false,
  val driverRideHistory: List<RideDoc> = emptyList(),
  val rideOptions: List<ComplaintRideOption> = emptyList(),
  val selectedOptionKey: String = GENERAL_OPTION_KEY,
  val participantOptions: List<ComplaintParticipantOption> = emptyList(),
  val selectedParticipantUserId: String? = null,
  val isLoadingParticipants: Boolean = false,
  val selectedCategory: ComplaintCategory = ComplaintCategory.FIGHT_ASSAULT,
  val selectedSeverity: ComplaintSeverity = ComplaintSeverity.URGENT,
  val description: String = "",
  val attachLiveLocation: Boolean = true,
  val isSubmitting: Boolean = false,
  val hasAttemptedSubmit: Boolean = false,
  val lastSubmittedTicketId: String? = null,
  val errorMessage: String? = null,
) {
  val selectedRideOption: ComplaintRideOption?
    get() = rideOptions.firstOrNull { it.key == selectedOptionKey }

  val selectedParticipant: ComplaintParticipantOption?
    get() = participantOptions.firstOrNull { it.userId == selectedParticipantUserId }

  val descriptionErrorCode: String?
    get() = ComplaintValidation.validateDescription(description)

  val canSubmit: Boolean
    get() = !isSubmitting && descriptionErrorCode == null

  val openComplaintsCount: Int
    get() = myComplaints.count { it.status == "open" || it.status == "reviewing" }

  companion object {
    const val GENERAL_OPTION_KEY = "general_issue"
  }
}

class ComplaintViewModel(
  private val complaintRepository: ComplaintGateway?,
  private val driverRideRepository: DriverRideGateway? = null,
  private val onlineChecker: (Context) -> Boolean = { NetworkHelper.isOnline(it) },
) : ViewModel() {

  private val _uiState = MutableStateFlow(ComplaintUiState())
  val uiState: StateFlow<ComplaintUiState> = _uiState.asStateFlow()

  private var myComplaintsJob: Job? = null
  private var driverHistoryJob: Job? = null
  private var participantsJob: Job? = null
  private var observedUserId: String? = null
  private var observedDriverHistoryUid: String? = null
  private var configuredUserId: String = ""
  private var configuredIsDriverOrAdmin: Boolean = false
  private var latestOpenedRiderBookings: List<UserBookingDoc> = emptyList()
  private var latestOpenedDriverActiveRide: RideDoc? = null

  fun configureLazyObservation(userId: String, isDriverOrAdmin: Boolean) {
    configuredUserId = userId.trim()
    configuredIsDriverOrAdmin = isDriverOrAdmin
  }

  fun startObservingMyComplaints(userId: String) {
    if (userId.isBlank() || (observedUserId == userId && myComplaintsJob?.isActive == true)) return
    val repo = complaintRepository ?: return
    observedUserId = userId
    _uiState.update { it.copy(isLoadingComplaints = true) }

    myComplaintsJob?.cancel()
    myComplaintsJob =
      viewModelScope.launch {
        repo.observeMyComplaints(userId)
          .catch { error ->
            val firestoreError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            _uiState.update {
              it.copy(
                isLoadingComplaints = false,
                errorMessage = (firestoreError ?: error).localizedMessage,
              )
            }
          }
          .collect { docs ->
            _uiState.update { it.copy(myComplaints = docs, isLoadingComplaints = false) }
          }
      }
  }

  fun startObservingDriverHistory(driverUserId: String) {
    if (driverUserId.isBlank() || (observedDriverHistoryUid == driverUserId && driverHistoryJob?.isActive == true)) return
    val repo = driverRideRepository ?: return
    observedDriverHistoryUid = driverUserId

    driverHistoryJob?.cancel()
    driverHistoryJob =
      viewModelScope.launch {
        repo.observeDriverRideHistory(driverUserId)
          .catch { error ->
            if (error is CancellationException) throw error
          }
          .collect { rides ->
            _uiState.update { state ->
              val updatedOptions =
                if (state.isVisible && state.reporterRole == "driver") {
                  buildRideOptions(
                    role = "driver",
                    riderBookings = latestOpenedRiderBookings,
                    driverActiveRide = latestOpenedDriverActiveRide,
                    driverHistory = rides,
                  )
                } else {
                  state.rideOptions
                }
              state.copy(driverRideHistory = rides, rideOptions = updatedOptions)
            }
          }
      }
  }

  fun openComplaints(
    reporterRole: String,
    riderBookings: List<UserBookingDoc>,
    driverActiveRide: RideDoc?,
    driverActiveBookings: List<RideBookingDoc>,
    driverUserId: String,
    initialTab: ComplaintSheetTab = ComplaintSheetTab.FILE,
    preselectRideId: String? = null,
    preselectBookingId: String? = null,
    preselectAgainstUserId: String? = null,
  ) {
    val cleanRole = if (reporterRole == "driver") "driver" else "rider"
    latestOpenedRiderBookings = riderBookings
    latestOpenedDriverActiveRide = driverActiveRide

    val effectiveUserId = configuredUserId.ifBlank { driverUserId.trim() }
    if (effectiveUserId.isNotBlank()) {
      startObservingMyComplaints(effectiveUserId)
      if (cleanRole == "driver" || configuredIsDriverOrAdmin) {
        startObservingDriverHistory(driverUserId.trim().ifBlank { effectiveUserId })
      }
    }

    val options =
      buildRideOptions(
        role = cleanRole,
        riderBookings = riderBookings,
        driverActiveRide = driverActiveRide,
        driverHistory = _uiState.value.driverRideHistory,
      )

    val preselectedKey =
      options.firstOrNull { opt ->
        (!preselectBookingId.isNullOrBlank() && opt.bookingId == preselectBookingId) ||
          (!preselectRideId.isNullOrBlank() && opt.rideId == preselectRideId)
      }?.key
        ?: options.firstOrNull { it.isLive }?.key
        ?: options.firstOrNull()?.key
        ?: ComplaintUiState.GENERAL_OPTION_KEY

    _uiState.update {
      it.copy(
        isVisible = true,
        activeTab = initialTab,
        reporterRole = cleanRole,
        rideOptions = options,
        selectedOptionKey = preselectedKey,
        participantOptions = emptyList(),
        selectedParticipantUserId = null,
        hasAttemptedSubmit = false,
        lastSubmittedTicketId = null,
        errorMessage = null,
      )
    }

    val selectedOpt = options.firstOrNull { it.key == preselectedKey }
    if (cleanRole == "driver" && selectedOpt != null && selectedOpt.rideId.isNotBlank()) {
      loadParticipantsForDriverRide(
        rideId = selectedOpt.rideId,
        driverUserId = driverUserId,
        activeRide = driverActiveRide,
        activeBookings = driverActiveBookings,
        preselectPassengerUid = preselectAgainstUserId,
      )
    }
  }

  fun closeComplaints() {
    participantsJob?.cancel()
    participantsJob = null
    myComplaintsJob?.cancel()
    myComplaintsJob = null
    observedUserId = null
    driverHistoryJob?.cancel()
    driverHistoryJob = null
    observedDriverHistoryUid = null
    _uiState.update { it.copy(isVisible = false, isLoadingComplaints = false, errorMessage = null) }
  }

  fun selectTab(tab: ComplaintSheetTab) {
    _uiState.update { it.copy(activeTab = tab, errorMessage = null, lastSubmittedTicketId = null) }
  }

  fun selectRideOption(
    key: String,
    driverUserId: String,
    driverActiveRide: RideDoc?,
    driverActiveBookings: List<RideBookingDoc>,
  ) {
    _uiState.update {
      it.copy(
        selectedOptionKey = key,
        participantOptions = emptyList(),
        selectedParticipantUserId = null,
        errorMessage = null,
      )
    }
    val state = _uiState.value
    val opt = state.rideOptions.firstOrNull { it.key == key }
    if (state.reporterRole == "driver" && opt != null && opt.rideId.isNotBlank()) {
      loadParticipantsForDriverRide(
        rideId = opt.rideId,
        driverUserId = driverUserId,
        activeRide = driverActiveRide,
        activeBookings = driverActiveBookings,
      )
    }
  }

  fun selectParticipant(userId: String?) {
    _uiState.update { it.copy(selectedParticipantUserId = userId) }
  }

  fun selectCategory(category: ComplaintCategory) {
    _uiState.update {
      it.copy(
        selectedCategory = category,
        selectedSeverity = category.defaultSeverity,
        errorMessage = null,
      )
    }
  }

  fun selectSeverity(severity: ComplaintSeverity) {
    _uiState.update { it.copy(selectedSeverity = severity) }
  }

  fun onDescriptionChanged(value: String) {
    _uiState.update {
      it.copy(
        description = value.take(ComplaintValidation.MAX_DESCRIPTION_LENGTH),
        errorMessage = null,
      )
    }
  }

  fun setAttachLiveLocation(attach: Boolean) {
    _uiState.update { it.copy(attachLiveLocation = attach) }
  }

  fun clearMessages() {
    _uiState.update { it.copy(errorMessage = null, lastSubmittedTicketId = null) }
  }

  fun submitComplaint(
    context: Context,
    reporterName: String,
    reporterPhone: String,
    userGpsLocation: GeoPointData,
    hasRealGpsFix: Boolean,
    onSuccess: (ComplaintDoc) -> Unit = {},
  ) {
    val current = _uiState.value
    if (current.isSubmitting) return

    if (current.descriptionErrorCode != null) {
      _uiState.update { it.copy(hasAttemptedSubmit = true) }
      return
    }
    val repo = complaintRepository ?: run {
      _uiState.update { it.copy(errorMessage = "Complaint service unavailable.") }
      return
    }
    if (!onlineChecker(context)) {
      _uiState.update { it.copy(errorMessage = "Offline — please connect to the internet to submit your complaint.") }
      return
    }

    val opt = current.selectedRideOption
    val participant = current.selectedParticipant
    val targetType = opt?.targetType ?: ComplaintTargetType.GENERAL
    val againstUid = participant?.userId ?: opt?.againstUserId.orEmpty()
    val againstName = participant?.name ?: opt?.againstName.orEmpty()
    val againstPhone = participant?.phone ?: opt?.againstPhone.orEmpty()
    val againstRole =
      when {
        participant != null -> participant.role
        opt != null -> opt.againstRole
        else -> "none"
      }

    val draft =
      ComplaintDraft(
        reporterRole = current.reporterRole,
        reporterName = reporterName.trim().ifBlank { if (current.reporterRole == "driver") "Driver" else "Rider" },
        reporterPhone = reporterPhone.trim(),
        targetType = targetType,
        rideId = opt?.rideId.orEmpty(),
        bookingId = opt?.bookingId.orEmpty(),
        rideSummary = opt?.summary ?: "General Safety Report",
        rideStatusSnapshot = opt?.statusSnapshot ?: "general",
        vehicleNumber = opt?.vehicleNumber.orEmpty(),
        againstUserId = againstUid,
        againstName = againstName,
        againstPhone = againstPhone,
        againstRole = againstRole,
        category = current.selectedCategory,
        severity = current.selectedSeverity,
        description = current.description.trim(),
        incidentLat = if (current.attachLiveLocation && hasRealGpsFix) userGpsLocation.latitude else null,
        incidentLng = if (current.attachLiveLocation && hasRealGpsFix) userGpsLocation.longitude else null,
        incidentTimeMs = System.currentTimeMillis(),
      )

    viewModelScope.launch {
      _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
      val result = repo.submitComplaint(draft)
      result.fold(
        onSuccess = { saved ->
          _uiState.update {
            it.copy(
              isSubmitting = false,
              hasAttemptedSubmit = false,
              description = "",
              lastSubmittedTicketId = saved.complaintId,
              activeTab = ComplaintSheetTab.HISTORY,
              errorMessage = null,
            )
          }
          onSuccess(saved)
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(
              isSubmitting = false,
              errorMessage = err.localizedMessage ?: "Failed to submit complaint.",
            )
          }
        },
      )
    }
  }

  private fun loadParticipantsForDriverRide(
    rideId: String,
    driverUserId: String,
    activeRide: RideDoc?,
    activeBookings: List<RideBookingDoc>,
    preselectPassengerUid: String? = null,
  ) {
    participantsJob?.cancel()
    val inMemory =
      if (activeRide?.rideId == rideId && activeBookings.isNotEmpty()) {
        activeBookings.toParticipantOptions()
      } else {
        emptyList()
      }
    if (inMemory.isNotEmpty()) {
      val selectedUid =
        preselectPassengerUid?.takeIf { uid -> inMemory.any { it.userId == uid } }
          ?: inMemory.singleOrNull()?.userId
      _uiState.update {
        it.copy(
          participantOptions = inMemory,
          selectedParticipantUserId = selectedUid,
          isLoadingParticipants = false,
        )
      }
      return
    }

    val repo = driverRideRepository ?: return
    participantsJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isLoadingParticipants = true) }
        val loaded = repo.fetchRideBookingsOnce(rideId, driverUserId).toParticipantOptions()
        val selectedUid =
          preselectPassengerUid?.takeIf { uid -> loaded.any { it.userId == uid } }
            ?: loaded.singleOrNull()?.userId
        _uiState.update {
          it.copy(
            participantOptions = loaded,
            selectedParticipantUserId = selectedUid,
            isLoadingParticipants = false,
          )
        }
      }
  }

  private fun List<RideBookingDoc>.toParticipantOptions(): List<ComplaintParticipantOption> =
    this.filter { it.passengerUserId.isNotBlank() }
      .distinctBy { it.passengerUserId }
      .map { b ->
        ComplaintParticipantOption(
          userId = b.passengerUserId,
          name = b.passengerName.ifBlank { "Passenger" },
          phone = b.passengerPhone,
          role = "rider",
        )
      }

  private fun buildRideOptions(
    role: String,
    riderBookings: List<UserBookingDoc>,
    driverActiveRide: RideDoc?,
    driverHistory: List<RideDoc>,
  ): List<ComplaintRideOption> {
    if (role == "driver") {
      val mergedRides =
        buildList {
          if (driverActiveRide != null && driverActiveRide.rideId.isNotBlank()) {
            add(driverActiveRide)
          }
          addAll(driverHistory)
        }.distinctBy { it.rideId }
          .sortedWith(
            compareByDescending<RideDoc> {
              val st = it.resolvedStatus()
              st == RideLifecycleStatus.IN_PROGRESS || st == RideLifecycleStatus.ACTIVE
            }.thenByDescending { it.updatedAt?.toDate()?.time ?: it.departureTimestamp }
          )

      return mergedRides.map { ride ->
        val st = ride.resolvedStatus()
        val isLive = st == RideLifecycleStatus.ACTIVE || st == RideLifecycleStatus.IN_PROGRESS
        ComplaintRideOption(
          key = "ride_${ride.rideId}",
          targetType = if (isLive) ComplaintTargetType.CURRENT_RIDE else ComplaintTargetType.PREVIOUS_RIDE,
          rideId = ride.rideId,
          summary = "${ride.fromName} → ${ride.toName}",
          statusSnapshot = st.value,
          vehicleNumber = ride.vehicleNumber,
          timestampMs = ride.updatedAt?.toDate()?.time ?: ride.departureTimestamp,
          againstRole = "rider",
          isLive = isLive,
        )
      }
    }

    return riderBookings
      .sortedWith(
        compareByDescending<UserBookingDoc> {
          val st = it.resolvedStatus()
          st == BookingStatus.CONFIRMED || st == BookingStatus.ACCEPTED || st == BookingStatus.ONBOARD
        }.thenByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
      )
      .map { b ->
        val st = b.resolvedStatus()
        val isLive =
          st == BookingStatus.CONFIRMED || st == BookingStatus.ACCEPTED || st == BookingStatus.ONBOARD
        ComplaintRideOption(
          key = "bkg_${b.bookingId}",
          targetType = if (isLive) ComplaintTargetType.CURRENT_RIDE else ComplaintTargetType.PREVIOUS_RIDE,
          rideId = b.rideId,
          bookingId = b.bookingId,
          summary = "${b.fromName} → ${b.toName}",
          statusSnapshot = st.value,
          vehicleNumber = b.vehicleNumber,
          timestampMs = b.updatedAt?.toDate()?.time ?: b.createdAt?.toDate()?.time ?: 0L,
          againstUserId = b.driverUserId,
          againstName = b.driverName,
          againstPhone = b.driverPhone,
          againstRole = "driver",
          isLive = isLive,
        )
      }
  }

  override fun onCleared() {
    myComplaintsJob?.cancel()
    driverHistoryJob?.cancel()
    participantsJob?.cancel()
    super.onCleared()
  }

  companion object {
    fun factory(context: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return ComplaintViewModel(
            complaintRepository = ComplaintRepository(context.applicationContext),
            driverRideRepository = DriverRideRepository(context.applicationContext),
          ) as T
        }
      }
  }
}
