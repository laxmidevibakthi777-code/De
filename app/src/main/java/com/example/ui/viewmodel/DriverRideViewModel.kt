package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.BookingStatus
import com.example.data.model.DeparturePreset
import com.example.data.model.DriverRideUtils
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.PostRideDraft
import com.example.data.model.RideBookingDoc
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.RideRequestDoc
import com.example.data.model.RouteEstimate
import com.example.data.model.SearchFieldTarget
import com.example.data.model.VehicleType
import com.example.data.remote.GeocodingGateway
import com.example.data.remote.GeocodingService
import com.example.data.remote.OsrmRoutingService
import com.example.data.remote.RoutingGateway
import com.example.data.repository.DriverKycApplicationDoc
import com.example.data.repository.DriverRideGateway
import com.example.data.repository.DriverRideRepository
import com.example.data.repository.PendingDispatchPinStore
import com.example.data.repository.RequestNoLongerAvailableException
import com.example.data.repository.RideRequestGateway
import com.example.data.repository.RideRequestRepository
import com.example.domain.CorridorRequestMatch
import com.example.domain.RideMatcherAlgorithm
import com.example.util.BoardingPinSecurity
import com.example.util.LocationFetchResult
import com.example.util.LocationHelper
import com.example.util.NetworkHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MapsReturnPhase {
  TO_PICKUP,
  TO_DROP,
}

data class PendingMapsReturnState(
  val rideId: String,
  val bookingId: String?,
  val phase: MapsReturnPhase,
  val label: String,
)

enum class DriverRideToastType {
  RIDE_PUBLISHED,
  BOOKING_ACCEPTED,
  BOOKING_DECLINED,
  PASSENGER_ONBOARD,
  TRIP_STARTED,
  TRIP_COMPLETED,
  RIDE_CANCELLED,
  REQUEST_ACCEPTED,
  REQUEST_ALREADY_TAKEN,
  BOOKING_TIMED_OUT,
}

data class DriverRideUiState(
  val isLoadingActiveRide: Boolean = false,
  val activeRide: RideDoc? = null,
  val bookings: List<RideBookingDoc> = emptyList(),
  val isUpdatingLifecycle: Boolean = false,
  val acceptingBookingId: String? = null,
  val decliningBookingId: String? = null,
  val verifyingBookingId: String? = null,
  // Post-Ride Creator
  val pickupLocation: PlaceLocation? = null,
  val dropLocation: PlaceLocation? = null,
  val intermediateStops: List<PlaceLocation> = emptyList(),
  val autoDetectedStops: List<PlaceLocation> = emptyList(),
  val isDiscoveringStops: Boolean = false,
  val activeStopEditIndex: Int? = null,
  val landmarkNote: String = "",
  val routeEstimate: RouteEstimate? = null,
  val isCalculatingRoute: Boolean = false,
  val userGpsLocation: GeoPointData = LocationHelper.DEFAULT_MADHUBANI_CENTER,
  val userGpsAccuracyMeters: Float? = null,
  val hasRealGpsFix: Boolean = false,
  val isFetchingGps: Boolean = false,
  val gpsErrorType: GpsErrorType? = null,
  val gpsErrorEventId: Int = 0,
  val pricePerSeatInput: String = "",
  val fareAutoSynced: Boolean = true,
  val departurePreset: DeparturePreset = DeparturePreset.NOW,
  val customDepartureTimestamp: Long? = null,
  val selectedSeats: Int = 4,
  val isPublishing: Boolean = false,
  // Search & Pick on Map
  val searchTarget: SearchFieldTarget? = null,
  val searchQuery: String = "",
  val searchResults: List<PlaceLocation> = emptyList(),
  val isSearchingPlaces: Boolean = false,
  val mapPickTarget: SearchFieldTarget? = null,
  val mapPickCenter: GeoPointData = LocationHelper.DEFAULT_MADHUBANI_CENTER,
  val mapPickResolvedPlace: PlaceLocation? = null,
  val isReverseGeocoding: Boolean = false,
  val mapRecenterEventId: Int = 0,
  // Errors & Toasts
  val isOfflineError: Boolean = false,
  val errorMessage: String? = null,
  val pinDialogError: String? = null,
  val pinLockoutRemainingSeconds: Int = 0,
  val validationError: Boolean = false,
  val sameLocationError: Boolean = false,
  val toastEventId: Int = 0,
  val toastType: DriverRideToastType? = null,
  // Live GPS Broadcast
  val isLiveLocationSharingEnabled: Boolean = true,
  val isLiveLocationBroadcasting: Boolean = false,
  val lastBroadcastLocation: GeoPointData? = null,
  val lastBroadcastTimestampMs: Long = 0L,
  // Instant ride request radar & Google Maps return-to-app prompt
  val isDutyOnline: Boolean = false,
  val isTogglingDuty: Boolean = false,
  val incomingRequests: List<RideRequestDoc> = emptyList(),
  val skippedRequestIds: Set<String> = emptySet(),
  val acceptingRequestId: String? = null,
  val pendingMapsReturn: PendingMapsReturnState? = null,
  val showMapsReturnBanner: Boolean = false,
) {
  val hasOnboardPassenger: Boolean
    get() = bookings.any { it.resolvedStatus() == BookingStatus.ONBOARD }

  val totalCashToCollect: Int
    get() =
      bookings
        .filter { it.resolvedStatus() != BookingStatus.CANCELLED }
        .sumOf { it.totalFare }

  val resolvedDepartureTimestamp: Long
    get() =
      when (departurePreset) {
        DeparturePreset.CUSTOM ->
          (customDepartureTimestamp ?: System.currentTimeMillis()).coerceAtLeast(
            System.currentTimeMillis()
          )
        else -> System.currentTimeMillis() + (departurePreset.offsetMinutes ?: 0) * 60_000L
      }

  val parsedPricePerSeat: Int
    get() = pricePerSeatInput.trim().toIntOrNull() ?: 0

  val isPostRideValid: Boolean
    get() =
      pickupLocation != null &&
        dropLocation != null &&
        !sameLocationError &&
        routeEstimate != null &&
        parsedPricePerSeat in 1..10_000 &&
        selectedSeats in 1..10 &&
        activeRide == null &&
        !isPublishing

  fun matchedIncomingRequests(
    driverUserId: String?,
    vehicleType: VehicleType?,
  ): List<CorridorRequestMatch> {
    if (!isDutyOnline) return emptyList()
    val activePost = activeRide?.toRidePost()
    val driverPt =
      activeRide?.liveDriverPoint()
        ?: if (hasRealGpsFix) userGpsLocation else null
    return RideMatcherAlgorithm.matchRequestsForDriver(
      requests = incomingRequests,
      driverUserId = driverUserId,
      driverLocation = driverPt,
      activeRide = activePost,
      vehicleType = vehicleType,
      skippedRequestIds = skippedRequestIds,
      maxIdlePickupRadiusKm = RideMatcherAlgorithm.DEFAULT_IDLE_DISPATCH_RADIUS_KM,
    )
  }
}

class DriverRideViewModel(
  private val repository: DriverRideGateway?,
  private val rideRequestGateway: RideRequestGateway? = null,
  private val presenceGateway: com.example.data.repository.DriverPresenceGateway? = null,
  private val dutyPrefsStore: com.example.data.local.DriverDutyPreferencesStore? = null,
  private val geocodingService: GeocodingGateway = GeocodingService,
  private val routingService: RoutingGateway = OsrmRoutingService,
  private val onlineChecker: (Context) -> Boolean = { NetworkHelper.isOnline(it) },
  private val locationFetcher: suspend (Context) -> LocationFetchResult = {
    LocationHelper.fetchCurrentLocationResult(it)
  },
  private val freshLocationFetcher: (suspend (Context, Boolean) -> LocationFetchResult)? = null,
  private val liveBroadcastPollIntervalMs: Long = 12_000L,
  private val clockMs: () -> Long = { System.currentTimeMillis() },
  private val autoExpireEnabled: Boolean = true,
) : ViewModel() {

  private val _uiState = MutableStateFlow(DriverRideUiState())
  val uiState: StateFlow<DriverRideUiState> = _uiState.asStateFlow()

  private var activeRideJob: Job? = null
  private var bookingsJob: Job? = null
  private var bookingExpiryJob: Job? = null
  private var searchingRequestsJob: Job? = null
  private var dutyPrefJob: Job? = null
  private var idlePresenceJob: Job? = null
  private var searchDebounceJob: Job? = null
  private var reverseGeocodeJob: Job? = null
  private var routeJob: Job? = null
  private var stopDiscoveryJob: Job? = null
  private var liveBroadcastJob: Job? = null
  private var broadcastingRideId: String? = null
  private var broadcastAppContext: Context? = null
  private var approvedDriverKyc: com.example.data.repository.DriverKycApplicationDoc? = null
  private var isAppForegrounded: Boolean = true
  private var lastPushedPoint: GeoPointData? = null
  private var lastPushedAccuracyMeters: Float = Float.MAX_VALUE
  private var lastPushedTimestampMs: Long = 0L
  private var lastIdlePresencePoint: GeoPointData? = null
  private var lastIdlePresenceTimestampMs: Long = 0L
  private var observedDriverUid: String? = null
  private var observedVehicleType: VehicleType = VehicleType.AUTO
  private var observedBookingsRideId: String? = null
  private var initializedVehicleSeats: Boolean = false
  private val autoExpiringBookingIds = mutableSetOf<String>()

  fun startObserving(driverUserId: String, vehicleType: VehicleType) {
    observedVehicleType = vehicleType
    if (!initializedVehicleSeats) {
      initializedVehicleSeats = true
      _uiState.update {
        it.copy(selectedSeats = DriverRideUtils.defaultSeatsForVehicle(vehicleType))
      }
    }

    if (repository == null) {
      _uiState.update { it.copy(isLoadingActiveRide = false) }
      return
    }
    if (observedDriverUid == driverUserId && activeRideJob?.isActive == true) {
      return
    }
    observedDriverUid = driverUserId
    _uiState.update { it.copy(isLoadingActiveRide = true) }

    activeRideJob?.cancel()
    activeRideJob =
      viewModelScope.launch {
        repository
          .observeActiveDriverRide(driverUserId)
          .catch { error ->
            val fsError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            _uiState.update {
              it.copy(
                isLoadingActiveRide = false,
                errorMessage = (fsError ?: error).localizedMessage,
              )
            }
          }
          .collect { ride ->
            _uiState.update { it.copy(isLoadingActiveRide = false, activeRide = ride) }
            if (ride != null) {
              observeBookingsForRide(ride.rideId, driverUserId)
            } else {
              bookingsJob?.cancel()
              bookingExpiryJob?.cancel()
              observedBookingsRideId = null
              _uiState.update { it.copy(bookings = emptyList()) }
            }
            syncLiveBroadcastLoop()
            syncIdlePresenceLoop()
          }
      }

    dutyPrefJob?.cancel()
    dutyPrefsStore?.let { store ->
      dutyPrefJob =
        viewModelScope.launch {
          store.observeDutyOnline(driverUserId).collect { savedOnline ->
            _uiState.update { it.copy(isDutyOnline = savedOnline) }
            if (savedOnline) {
              startObservingSearchingRequests()
            } else {
              stopObservingSearchingRequests()
            }
            syncIdlePresenceLoop()
          }
        }
    }
  }

  fun syncApprovedDriverKyc(kyc: com.example.data.repository.DriverKycApplicationDoc?) {
    approvedDriverKyc = kyc
    syncIdlePresenceLoop()
  }

  fun setDutyOnline(
    context: Context,
    online: Boolean,
    driverKyc: com.example.data.repository.DriverKycApplicationDoc?,
  ) {
    broadcastAppContext = context.applicationContext
    if (driverKyc != null) {
      approvedDriverKyc = driverKyc
    }
    val uid = observedDriverUid ?: driverKyc?.userId.orEmpty()
    _uiState.update { it.copy(isDutyOnline = online, isTogglingDuty = true, errorMessage = null) }

    viewModelScope.launch {
      try {
        if (uid.isNotBlank()) {
          dutyPrefsStore?.setDutyOnline(uid, online)
        }
        if (online) {
          startObservingSearchingRequests()
          syncIdlePresenceLoop(forceImmediate = true)
        } else {
          stopObservingSearchingRequests()
          syncIdlePresenceLoop()
          val kyc = approvedDriverKyc
          val pt =
            if (_uiState.value.hasRealGpsFix) _uiState.value.userGpsLocation
            else lastIdlePresencePoint
          if (kyc != null && pt != null && onlineChecker(context)) {
            presenceGateway?.setOffline(
              userId = kyc.userId,
              driverName = kyc.driverName,
              vehicleType = kyc.resolvedVehicleType(),
              vehicleNumber = kyc.vehicleNumber,
              latitude = pt.latitude,
              longitude = pt.longitude,
            )
          }
        }
      } finally {
        _uiState.update { it.copy(isTogglingDuty = false) }
      }
    }
  }

  private fun stopObservingSearchingRequests() {
    searchingRequestsJob?.cancel()
    searchingRequestsJob = null
    _uiState.update { it.copy(incomingRequests = emptyList()) }
  }

  private fun syncIdlePresenceLoop(forceImmediate: Boolean = false) {
    val state = _uiState.value
    val kyc = approvedDriverKyc
    val gateway = presenceGateway
    val shouldBroadcastIdle =
      gateway != null &&
        kyc != null &&
        kyc.status == "approved" &&
        broadcastAppContext != null &&
        isAppForegrounded &&
        state.isDutyOnline &&
        state.activeRide == null

    if (!shouldBroadcastIdle) {
      idlePresenceJob?.cancel()
      idlePresenceJob = null
      return
    }
    if (idlePresenceJob?.isActive == true && !forceImmediate) return
    if (forceImmediate) {
      lastIdlePresencePoint = null
      lastIdlePresenceTimestampMs = 0L
      idlePresenceJob?.cancel()
    }

    idlePresenceJob =
      viewModelScope.launch {
        try {
          while (true) {
            val cur = _uiState.value
            val curKyc = approvedDriverKyc
            val ctx = broadcastAppContext
            if (
              !isAppForegrounded ||
                !cur.isDutyOnline ||
                cur.activeRide != null ||
                curKyc == null ||
                curKyc.status != "approved"
            ) {
              break
            }
            if (ctx != null && onlineChecker(ctx)) {
              when (val locResult = locationFetcher(ctx)) {
                is LocationFetchResult.Success -> {
                  val pt = locResult.point
                  val nowMs = clockMs().coerceAtLeast(1L)
                  _uiState.update {
                    it.copy(
                      userGpsLocation = pt,
                      userGpsAccuracyMeters = locResult.accuracyMeters,
                      hasRealGpsFix = true,
                    )
                  }
                  val prev = lastIdlePresencePoint
                  val movedMeters =
                    if (prev == null) Double.MAX_VALUE
                    else DriverRideUtils.haversineKm(prev.latitude, prev.longitude, pt.latitude, pt.longitude) * 1000.0
                  val elapsedMs = nowMs - lastIdlePresenceTimestampMs
                  if (prev == null || movedMeters >= 50.0 || elapsedMs >= 120_000L) {
                    val speedKmh =
                      if (prev != null && elapsedMs > 1_000L && movedMeters >= 5.0) {
                        ((movedMeters / 1000.0) / (elapsedMs / 3_600_000.0)).coerceIn(0.0, 120.0)
                      } else if (prev != null && elapsedMs >= 120_000L && movedMeters < 5.0) {
                        0.0
                      } else {
                        null
                      }
                    val res =
                      gateway.upsertPresence(
                        driverKyc = curKyc,
                        isOnline = true,
                        latitude = pt.latitude,
                        longitude = pt.longitude,
                        speedKmh = speedKmh,
                      )
                    if (res.isSuccess) {
                      lastIdlePresencePoint = pt
                      lastIdlePresenceTimestampMs = nowMs
                    }
                  }
                }
                else -> Unit
              }
            }
            val idleDelayMs =
              if (liveBroadcastPollIntervalMs >= 10_000L) {
                (liveBroadcastPollIntervalMs * 2L).coerceAtLeast(20_000L)
              } else {
                liveBroadcastPollIntervalMs.coerceAtLeast(5_000L)
              }
            kotlinx.coroutines.delay(idleDelayMs)
          }
        } catch (ce: CancellationException) {
          throw ce
        }
      }
  }

  private fun startObservingSearchingRequests() {
    val gateway = rideRequestGateway ?: return
    if (searchingRequestsJob?.isActive == true) return
    searchingRequestsJob =
      viewModelScope.launch {
        gateway
          .observeSearchingRequests()
          .catch { error ->
            val fsError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
          }
          .collect { list ->
            _uiState.update { it.copy(incomingRequests = list) }
          }
      }
  }

  fun skipIncomingRequest(requestId: String) {
    if (requestId.isBlank()) return
    _uiState.update { it.copy(skippedRequestIds = it.skippedRequestIds + requestId) }
  }

  fun acceptIncomingRequest(
    context: Context,
    request: RideRequestDoc,
    driverKyc: com.example.data.repository.DriverKycApplicationDoc,
    onAccepted: () -> Unit = {},
  ) {
    val gateway = rideRequestGateway ?: return
    val state = _uiState.value
    if (state.acceptingRequestId != null) return
    if (!onlineChecker(context)) {
      _uiState.update { it.copy(isOfflineError = true) }
      return
    }
    val driverLoc =
      state.activeRide?.liveDriverPoint()
        ?: if (state.hasRealGpsFix) state.userGpsLocation else null

    viewModelScope.launch {
      _uiState.update { it.copy(acceptingRequestId = request.requestId, errorMessage = null) }
      gateway
        .acceptRideRequestTransaction(
          request = request,
          driverKyc = driverKyc,
          activeRide = state.activeRide,
          driverLocation = driverLoc,
        )
        .fold(
          onSuccess = {
            _uiState.update {
              it.copy(
                acceptingRequestId = null,
                toastEventId = it.toastEventId + 1,
                toastType = DriverRideToastType.REQUEST_ACCEPTED,
              )
            }
            onAccepted()
          },
          onFailure = { error ->
            val isTaken = error is RequestNoLongerAvailableException
            _uiState.update {
              it.copy(
                acceptingRequestId = null,
                skippedRequestIds =
                  if (isTaken) it.skippedRequestIds + request.requestId
                  else it.skippedRequestIds,
                toastEventId = if (isTaken) it.toastEventId + 1 else it.toastEventId,
                toastType = if (isTaken) DriverRideToastType.REQUEST_ALREADY_TAKEN else it.toastType,
                errorMessage = if (isTaken) null else (error.localizedMessage ?: "Failed to accept ride"),
              )
            }
          },
        )
    }
  }

  fun recordMapsNavigationLaunch(
    rideId: String,
    bookingId: String?,
    phase: MapsReturnPhase,
    label: String,
  ) {
    _uiState.update {
      it.copy(
        pendingMapsReturn =
          PendingMapsReturnState(
            rideId = rideId,
            bookingId = bookingId,
            phase = phase,
            label = label.ifBlank { "Trip" },
          ),
        showMapsReturnBanner = false,
      )
    }
  }

  fun onAppResumedFromMaps() {
    _uiState.update { state ->
      if (state.pendingMapsReturn != null && state.activeRide != null) {
        state.copy(showMapsReturnBanner = true)
      } else {
        state.copy(pendingMapsReturn = null, showMapsReturnBanner = false)
      }
    }
  }

  fun dismissMapsReturnBanner() {
    _uiState.update { it.copy(pendingMapsReturn = null, showMapsReturnBanner = false) }
  }

  fun setLiveLocationForegroundContext(context: Context, isForeground: Boolean) {
    broadcastAppContext = context.applicationContext
    val changed = isAppForegrounded != isForeground
    isAppForegrounded = isForeground
    if (!isForeground) {
      // Pause real-time searching request listener when backgrounded so Spark connection & read limits stay low.
      searchingRequestsJob?.cancel()
      searchingRequestsJob = null
    } else if (changed && _uiState.value.isDutyOnline) {
      startObservingSearchingRequests()
    }
    syncLiveBroadcastLoop()
    syncIdlePresenceLoop()
  }

  fun toggleLiveLocationSharing(context: Context? = null) {
    if (context != null) {
      broadcastAppContext = context.applicationContext
    }
    _uiState.update { state ->
      val next = !state.isLiveLocationSharingEnabled
      if (next) {
        lastPushedPoint = null
        lastPushedTimestampMs = 0L
      }
      state.copy(isLiveLocationSharingEnabled = next)
    }
    syncLiveBroadcastLoop()
  }

  private fun syncLiveBroadcastLoop() {
    val state = _uiState.value
    val active = state.activeRide
    val repo = repository
    val status = active?.resolvedStatus()
    if (
      repo == null ||
        broadcastAppContext == null ||
        !isAppForegrounded ||
        !state.isLiveLocationSharingEnabled ||
        active == null ||
        (status != RideLifecycleStatus.ACTIVE && status != RideLifecycleStatus.IN_PROGRESS)
    ) {
      liveBroadcastJob?.cancel()
      liveBroadcastJob = null
      broadcastingRideId = null
      if (state.isLiveLocationBroadcasting) {
        _uiState.update { it.copy(isLiveLocationBroadcasting = false) }
      }
      return
    }

    if (liveBroadcastJob?.isActive == true && broadcastingRideId == active.rideId) {
      return
    }

    liveBroadcastJob?.cancel()
    broadcastingRideId = active.rideId
    lastPushedPoint = null
    lastPushedAccuracyMeters = Float.MAX_VALUE
    lastPushedTimestampMs = 0L

    liveBroadcastJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isLiveLocationBroadcasting = true) }
        val targetRideId = active.rideId
        try {
          while (true) {
            val currentState = _uiState.value
            val currentRide = currentState.activeRide
            val currentStatus = currentRide?.resolvedStatus()
            if (
              !isAppForegrounded ||
                !currentState.isLiveLocationSharingEnabled ||
                currentRide == null ||
                currentRide.rideId != targetRideId ||
                (currentStatus != RideLifecycleStatus.ACTIVE &&
                  currentStatus != RideLifecycleStatus.IN_PROGRESS)
            ) {
              break
            }

            val ctx = broadcastAppContext
            if (ctx != null && onlineChecker(ctx)) {
              when (val locResult = locationFetcher(ctx)) {
                is LocationFetchResult.Success -> {
                  val pt = locResult.point
                  val incomingAcc = locResult.accuracyMeters
                  val prev = lastPushedPoint
                  val ignoreNoisyJump =
                    prev != null &&
                      lastPushedAccuracyMeters in 0.1f..40f &&
                      incomingAcc > 120f
                  if (!ignoreNoisyJump) {
                    val nowMs = clockMs().coerceAtLeast(1L)
                    _uiState.update {
                      it.copy(
                        userGpsLocation = pt,
                        userGpsAccuracyMeters = incomingAcc,
                        hasRealGpsFix = true,
                      )
                    }
                    val movedMeters =
                      if (prev == null) {
                        Double.MAX_VALUE
                      } else {
                        DriverRideUtils.haversineKm(
                          prev.latitude,
                          prev.longitude,
                          pt.latitude,
                          pt.longitude,
                        ) * 1000.0
                      }
                    val elapsedMs = nowMs - lastPushedTimestampMs
                    if (prev == null || movedMeters >= 25.0 || elapsedMs >= 60_000L) {
                      val computedSpeedKmh =
                        if (prev != null && elapsedMs > 1_000L && movedMeters >= 5.0) {
                          ((movedMeters / 1000.0) / (elapsedMs / 3_600_000.0)).coerceIn(0.0, 120.0)
                        } else if (prev != null && elapsedMs >= 60_000L && movedMeters < 5.0) {
                          0.0
                        } else {
                          null
                        }
                      val pushResult =
                      repo.updateDriverLiveLocationWithSpeed(
                        rideId = targetRideId,
                        latitude = pt.latitude,
                        longitude = pt.longitude,
                        updatedAtMillis = nowMs,
                        speedKmh = computedSpeedKmh,
                      )
                    if (pushResult.isSuccess) {
                      lastPushedPoint = pt
                      if (incomingAcc > 0f) lastPushedAccuracyMeters = incomingAcc
                      lastPushedTimestampMs = nowMs
                      _uiState.update { s ->
                        val updatedRide =
                          s.activeRide?.let { r ->
                            if (r.rideId == targetRideId) {
                              r.copy(
                                driverLiveLat = pt.latitude,
                                driverLiveLng = pt.longitude,
                                driverLiveUpdatedAt = nowMs,
                                driverSpeedKmh = computedSpeedKmh ?: r.driverSpeedKmh,
                              )
                            } else {
                              r
                            }
                          }
                        s.copy(
                          activeRide = updatedRide,
                          lastBroadcastLocation = pt,
                          lastBroadcastTimestampMs = nowMs,
                        )
                      }
                    }
                  }
                  }
                }
                else -> Unit
              }
            }
            delay(liveBroadcastPollIntervalMs)
          }
        } finally {
          if (broadcastingRideId == targetRideId) {
            _uiState.update { it.copy(isLiveLocationBroadcasting = false) }
          }
        }
      }
  }

  private fun observeBookingsForRide(rideId: String, driverUserId: String) {
    if (repository == null || observedBookingsRideId == rideId) return
    observedBookingsRideId = rideId
    bookingsJob?.cancel()
    bookingsJob =
      viewModelScope.launch {
        repository
          .observeRideBookings(rideId, driverUserId)
          .catch { error ->
            val fsError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            _uiState.update { it.copy(errorMessage = (fsError ?: error).localizedMessage) }
          }
          .collect { list ->
            _uiState.update { it.copy(bookings = list) }
            scheduleBookingExpiryCheck(list)
          }
      }
  }

  private fun scheduleBookingExpiryCheck(bookings: List<RideBookingDoc>) {
    bookingExpiryJob?.cancel()
    val repo = repository ?: return
    if (!autoExpireEnabled) return

    val earliestPending =
      bookings
        .filter {
          it.resolvedStatus() == BookingStatus.CONFIRMED &&
            it.effectiveAcceptDeadlineMs() > 0L &&
            it.bookingId !in autoExpiringBookingIds
        }
        .minByOrNull { it.effectiveAcceptDeadlineMs() }
        ?: return

    val deadlineMs = earliestPending.effectiveAcceptDeadlineMs()
    bookingExpiryJob =
      viewModelScope.launch {
        val waitMs = (deadlineMs - clockMs()).coerceAtLeast(0L)
        if (waitMs > 0L) {
          delay(waitMs)
        }
        // Protect virtual-clock tests where coroutine delay completes without wall-clock advancing.
        if (clockMs() + 150L < deadlineMs) return@launch

        val activeRide = _uiState.value.activeRide ?: return@launch
        val latest =
          _uiState.value.bookings.firstOrNull { it.bookingId == earliestPending.bookingId }
            ?: return@launch
        if (latest.resolvedStatus() != BookingStatus.CONFIRMED) return@launch
        if (_uiState.value.acceptingBookingId == latest.bookingId ||
          _uiState.value.decliningBookingId == latest.bookingId
        ) {
          return@launch
        }
        if (!autoExpiringBookingIds.add(latest.bookingId)) return@launch

        try {
          repo
            .expirePendingBooking(activeRide.rideId, latest)
            .onSuccess {
              _uiState.update { state ->
                val updatedBookings =
                  state.bookings.map { item ->
                    if (item.bookingId == latest.bookingId) {
                      item.copy(status = BookingStatus.CANCELLED.value)
                    } else {
                      item
                    }
                  }
                state.copy(
                  bookings = updatedBookings,
                  toastEventId = state.toastEventId + 1,
                  toastType = DriverRideToastType.BOOKING_TIMED_OUT,
                )
              }
              val remaining =
                _uiState.value.bookings.filter { it.bookingId != latest.bookingId }
              scheduleBookingExpiryCheck(remaining)
            }
        } finally {
          autoExpiringBookingIds.remove(latest.bookingId)
        }
      }
  }

  fun refreshGpsLocation(
    context: Context,
    recenterMap: Boolean = false,
    showErrorOnFailure: Boolean = false,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isFetchingGps = true) }
      val fetcher = freshLocationFetcher
      val result =
        if (fetcher != null) fetcher(context, recenterMap || showErrorOnFailure)
        else locationFetcher(context)
      when (result) {
        is LocationFetchResult.Success -> {
          val point = result.point
          _uiState.update { state ->
            state.copy(
              userGpsLocation = point,
              userGpsAccuracyMeters = result.accuracyMeters,
              hasRealGpsFix = true,
              isFetchingGps = false,
              gpsErrorType = null,
              mapPickCenter = if (state.mapPickTarget != null) state.mapPickCenter else point,
              mapRecenterEventId =
                if (recenterMap) state.mapRecenterEventId + 1 else state.mapRecenterEventId,
            )
          }
        }

        LocationFetchResult.PermissionDenied -> {
          _uiState.update { state ->
            state.copy(
              isFetchingGps = false,
              gpsErrorType = if (showErrorOnFailure) GpsErrorType.PERMISSION_DENIED else state.gpsErrorType,
              gpsErrorEventId =
                if (showErrorOnFailure) state.gpsErrorEventId + 1 else state.gpsErrorEventId,
            )
          }
        }

        LocationFetchResult.GpsDisabled -> {
          _uiState.update { state ->
            state.copy(
              isFetchingGps = false,
              gpsErrorType = if (showErrorOnFailure) GpsErrorType.GPS_DISABLED else state.gpsErrorType,
              gpsErrorEventId =
                if (showErrorOnFailure) state.gpsErrorEventId + 1 else state.gpsErrorEventId,
            )
          }
        }

        LocationFetchResult.Unavailable -> {
          _uiState.update { state ->
            state.copy(
              isFetchingGps = false,
              gpsErrorType = if (showErrorOnFailure) GpsErrorType.UNAVAILABLE else state.gpsErrorType,
              gpsErrorEventId =
                if (showErrorOnFailure) state.gpsErrorEventId + 1 else state.gpsErrorEventId,
            )
          }
        }
      }
    }
  }

  fun seedGpsLocation(point: GeoPointData, accuracyMeters: Float?) {
    if (_uiState.value.hasRealGpsFix) return
    _uiState.update { state ->
      state.copy(
        userGpsLocation = point,
        userGpsAccuracyMeters = accuracyMeters,
        hasRealGpsFix = true,
        mapPickCenter = if (state.mapPickTarget != null) state.mapPickCenter else point,
      )
    }
  }

  fun clearGpsError() {
    _uiState.update { it.copy(gpsErrorType = null) }
  }

  fun openSearch(target: SearchFieldTarget) {
    val state = _uiState.value
    val stopIndex = if (target == SearchFieldTarget.VIA_STOP) state.activeStopEditIndex else null
    val rawName =
      when (target) {
        SearchFieldTarget.PICKUP -> state.pickupLocation?.name.orEmpty()
        SearchFieldTarget.DROP -> state.dropLocation?.name.orEmpty()
        SearchFieldTarget.VIA_STOP ->
          stopIndex?.let { state.intermediateStops.getOrNull(it)?.name }.orEmpty()
      }
    val initialQuery = sanitizeInitialQuery(rawName)
    _uiState.update {
      it.copy(
        searchTarget = target,
        activeStopEditIndex = stopIndex,
        searchQuery = initialQuery,
        searchResults = emptyList(),
        isSearchingPlaces = true,
        errorMessage = null,
      )
    }
    triggerDebouncedSearch(initialQuery, immediate = true)
  }

  private fun sanitizeInitialQuery(raw: String): String {
    val trimmed = raw.trim()
    val lower = trimmed.lowercase()
    val isSynthetic =
      lower.startsWith("pinned location") ||
        lower.startsWith("पिन की गई जगह") ||
        lower.startsWith("pin (") ||
        lower.startsWith("पिन") ||
        lower == "current gps" ||
        lower == "वर्तमान gps" ||
        lower == "map pin"
    return if (isSynthetic) "" else trimmed
  }

  fun openAddStopSearch() {
    _uiState.update { it.copy(activeStopEditIndex = null) }
    openSearch(SearchFieldTarget.VIA_STOP)
  }

  fun openEditStopSearch(index: Int) {
    if (index !in _uiState.value.intermediateStops.indices) return
    _uiState.update { it.copy(activeStopEditIndex = index) }
    openSearch(SearchFieldTarget.VIA_STOP)
  }

  fun openEditStopMapPick(index: Int) {
    if (index !in _uiState.value.intermediateStops.indices) return
    _uiState.update { it.copy(activeStopEditIndex = index) }
    enterMapPickMode(SearchFieldTarget.VIA_STOP)
  }

  fun removeIntermediateStop(index: Int, vehicleType: VehicleType) {
    _uiState.update { state ->
      if (index !in state.intermediateStops.indices) return@update state
      state.copy(
        intermediateStops = state.intermediateStops.toMutableList().apply { removeAt(index) },
        activeStopEditIndex = null,
      )
    }
    val updated = _uiState.value
    if (updated.pickupLocation != null && updated.dropLocation != null) {
      fetchRoute(updated.pickupLocation, updated.dropLocation, vehicleType, updated.intermediateStops)
    }
  }

  fun moveIntermediateStop(fromIndex: Int, toIndex: Int, vehicleType: VehicleType) {
    _uiState.update { state ->
      val list = state.intermediateStops
      if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
        return@update state
      }
      val mutable = list.toMutableList()
      val item = mutable.removeAt(fromIndex)
      mutable.add(toIndex, item)
      state.copy(intermediateStops = mutable)
    }
    val updated = _uiState.value
    if (updated.pickupLocation != null && updated.dropLocation != null) {
      fetchRoute(updated.pickupLocation, updated.dropLocation, vehicleType, updated.intermediateStops)
    }
  }

  fun closeSearch() {
    searchDebounceJob?.cancel()
    _uiState.update {
      it.copy(
        searchTarget = null,
        activeStopEditIndex = null,
        isSearchingPlaces = false,
      )
    }
  }

  fun onSearchQueryChanged(query: String) {
    _uiState.update { it.copy(searchQuery = query, isSearchingPlaces = true) }
    triggerDebouncedSearch(query, immediate = false)
  }

  private fun triggerDebouncedSearch(query: String, immediate: Boolean) {
    searchDebounceJob?.cancel()
    searchDebounceJob =
      viewModelScope.launch {
        if (!immediate) delay(400L)
        val bias = _uiState.value.userGpsLocation
        val results = geocodingService.searchIndiaPlaces(query, bias.latitude, bias.longitude)
        _uiState.update { it.copy(searchResults = results, isSearchingPlaces = false) }
      }
  }

  fun retrySearch() {
    val q = _uiState.value.searchQuery
    if (q.trim().length >= 2) {
      _uiState.update { it.copy(isSearchingPlaces = true) }
      triggerDebouncedSearch(q, immediate = true)
    }
  }

  fun useTypedSearchPlace(rawName: String, vehicleType: VehicleType) {
    val cleanName = rawName.trim().take(80)
    if (cleanName.length < 2) return
    val state = _uiState.value
    val target = state.searchTarget ?: return
    val anchor =
      when (target) {
        SearchFieldTarget.DROP ->
          state.dropLocation?.let { GeoPointData(it.latitude, it.longitude) }
            ?: state.pickupLocation?.let { GeoPointData(it.latitude, it.longitude) }
            ?: state.userGpsLocation
        else ->
          state.pickupLocation?.let { GeoPointData(it.latitude, it.longitude) }
            ?: state.userGpsLocation
      }
    val typedPlace =
      PlaceLocation(
        id = "typed_${cleanName.lowercase().hashCode()}_${anchor.latitude}_${anchor.longitude}",
        name = cleanName,
        nameHindi = cleanName,
        latitude = anchor.latitude,
        longitude = anchor.longitude,
      )
    selectPlace(typedPlace, vehicleType)
  }

  fun selectPlace(place: PlaceLocation, vehicleType: VehicleType) {
    val target = _uiState.value.searchTarget ?: SearchFieldTarget.PICKUP
    applyPickedPlace(target, place, vehicleType)
    _uiState.update { it.copy(searchTarget = null, isSearchingPlaces = false) }
  }

  fun useCurrentGpsForActiveSearch(context: Context, vehicleType: VehicleType) {
    val target = _uiState.value.searchTarget ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isSearchingPlaces = true, isFetchingGps = true) }
      val fetcher = freshLocationFetcher
      val result =
        if (fetcher != null) fetcher(context, true) else locationFetcher(context)
      when (result) {
        is LocationFetchResult.Success -> {
          val point = result.point
          val resolved = geocodingService.reverseGeocode(point.latitude, point.longitude)
          applyPickedPlace(target, resolved.copy(isCurrentGps = true), vehicleType)
          _uiState.update { state ->
            state.copy(
              userGpsLocation = point,
              userGpsAccuracyMeters = result.accuracyMeters,
              hasRealGpsFix = true,
              isFetchingGps = false,
              gpsErrorType = null,
              mapRecenterEventId = state.mapRecenterEventId + 1,
              searchTarget = null,
              isSearchingPlaces = false,
            )
          }
        }

        LocationFetchResult.PermissionDenied -> {
          _uiState.update { state ->
            state.copy(
              isFetchingGps = false,
              isSearchingPlaces = false,
              gpsErrorType = GpsErrorType.PERMISSION_DENIED,
              gpsErrorEventId = state.gpsErrorEventId + 1,
            )
          }
        }

        LocationFetchResult.GpsDisabled -> {
          _uiState.update { state ->
            state.copy(
              isFetchingGps = false,
              isSearchingPlaces = false,
              gpsErrorType = GpsErrorType.GPS_DISABLED,
              gpsErrorEventId = state.gpsErrorEventId + 1,
            )
          }
        }

        LocationFetchResult.Unavailable -> {
          _uiState.update { state ->
            state.copy(
              isFetchingGps = false,
              isSearchingPlaces = false,
              gpsErrorType = GpsErrorType.UNAVAILABLE,
              gpsErrorEventId = state.gpsErrorEventId + 1,
            )
          }
        }
      }
    }
  }

  fun enterMapPickMode(target: SearchFieldTarget? = null) {
    val current = _uiState.value
    val activeTarget = target ?: current.searchTarget ?: SearchFieldTarget.PICKUP
    val editIdx = if (activeTarget == SearchFieldTarget.VIA_STOP) current.activeStopEditIndex else null
    val startPoint =
      when (activeTarget) {
        SearchFieldTarget.PICKUP ->
          current.pickupLocation?.let { GeoPointData(it.latitude, it.longitude) } ?: current.userGpsLocation
        SearchFieldTarget.DROP ->
          current.dropLocation?.let { GeoPointData(it.latitude, it.longitude) } ?: current.userGpsLocation
        SearchFieldTarget.VIA_STOP ->
          editIdx
            ?.let { current.intermediateStops.getOrNull(it) }
            ?.let { GeoPointData(it.latitude, it.longitude) }
            ?: current.pickupLocation?.let { GeoPointData(it.latitude, it.longitude) }
            ?: current.userGpsLocation
      }
    _uiState.update {
      it.copy(
        searchTarget = null,
        mapPickTarget = activeTarget,
        activeStopEditIndex = editIdx,
        mapPickCenter = startPoint,
        mapPickResolvedPlace = null,
        isReverseGeocoding = true,
      )
    }
    onMapCenterChanged(startPoint.latitude, startPoint.longitude)
  }

  fun onMapCenterChanged(lat: Double, lng: Double) {
    _uiState.update {
      it.copy(
        mapPickCenter = GeoPointData(lat, lng),
        isReverseGeocoding = true,
      )
    }
    reverseGeocodeJob?.cancel()
    reverseGeocodeJob =
      viewModelScope.launch {
        delay(350L)
        val place = geocodingService.reverseGeocode(lat, lng)
        _uiState.update {
          it.copy(
            mapPickResolvedPlace = place,
            isReverseGeocoding = false,
          )
        }
      }
  }

  fun confirmMapPick(vehicleType: VehicleType) {
    val state = _uiState.value
    val target = state.mapPickTarget ?: return
    val place =
      state.mapPickResolvedPlace
        ?: PlaceLocation(
          id = "pin_${state.mapPickCenter.latitude}_${state.mapPickCenter.longitude}",
          name = "Pin (%.4f, %.4f)".format(state.mapPickCenter.latitude, state.mapPickCenter.longitude),
          nameHindi = "पिन (%.4f, %.4f)".format(state.mapPickCenter.latitude, state.mapPickCenter.longitude),
          locality = "Map Pin",
          latitude = state.mapPickCenter.latitude,
          longitude = state.mapPickCenter.longitude,
        )
    applyPickedPlace(target, place, vehicleType)
    _uiState.update { it.copy(mapPickTarget = null, isReverseGeocoding = false) }
  }

  fun cancelMapPick() {
    reverseGeocodeJob?.cancel()
    _uiState.update {
      it.copy(
        mapPickTarget = null,
        activeStopEditIndex = null,
        isReverseGeocoding = false,
      )
    }
  }

  private fun applyPickedPlace(
    target: SearchFieldTarget,
    place: PlaceLocation,
    vehicleType: VehicleType,
  ) {
    _uiState.update { state ->
      val nextPickup = if (target == SearchFieldTarget.PICKUP) place else state.pickupLocation
      val nextDrop = if (target == SearchFieldTarget.DROP) place else state.dropLocation
      val nextStops =
        if (target == SearchFieldTarget.VIA_STOP) {
          val editIdx = state.activeStopEditIndex
          if (editIdx != null && editIdx in state.intermediateStops.indices) {
            state.intermediateStops.toMutableList().apply { set(editIdx, place) }
          } else {
            state.intermediateStops + place
          }
        } else {
          state.intermediateStops
        }
      state.copy(
        pickupLocation = nextPickup,
        dropLocation = nextDrop,
        intermediateStops = nextStops,
        activeStopEditIndex = null,
        validationError = false,
        errorMessage = null,
      )
    }
    val updated = _uiState.value
    if (updated.pickupLocation != null && updated.dropLocation != null) {
      fetchRoute(
        pickup = updated.pickupLocation,
        drop = updated.dropLocation,
        vehicleType = vehicleType,
        intermediateStops = updated.intermediateStops,
      )
    }
  }

  fun fetchRoute(
    pickup: PlaceLocation,
    drop: PlaceLocation,
    vehicleType: VehicleType,
    intermediateStops: List<PlaceLocation> = _uiState.value.intermediateStops,
  ) {
    routeJob?.cancel()
    stopDiscoveryJob?.cancel()
    val straightKm =
      DriverRideUtils.haversineKm(
        pickup.latitude,
        pickup.longitude,
        drop.latitude,
        drop.longitude,
      )
    if (intermediateStops.isEmpty() && straightKm < 0.1) {
      _uiState.update {
        it.copy(
          routeEstimate = null,
          autoDetectedStops = emptyList(),
          isDiscoveringStops = false,
          isCalculatingRoute = false,
          sameLocationError = true,
        )
      }
      return
    }
    _uiState.update { it.copy(sameLocationError = false) }
    routeJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isCalculatingRoute = true) }
        val estimate = routingService.fetchDrivingRoute(pickup, drop, intermediateStops)
        val suggestedFare =
          DriverRideUtils.suggestedPerSeatFare(
            vehicleType = vehicleType,
            distanceKm = estimate.distanceKm,
            stopCount = estimate.stopCount,
          )
        _uiState.update { state ->
          state.copy(
            routeEstimate = estimate,
            isCalculatingRoute = false,
            isDiscoveringStops = true,
            pricePerSeatInput =
              if (state.pricePerSeatInput.isBlank() || state.fareAutoSynced) {
                suggestedFare.toString()
              } else {
                state.pricePerSeatInput
              },
          )
        }
        stopDiscoveryJob?.cancel()
        stopDiscoveryJob =
          viewModelScope.launch {
            val discovered =
              com.example.domain.RouteStopDiscoveryService.discoverStopsAlongRoute(
                pickup = pickup,
                drop = drop,
                polylinePoints = estimate.polylinePoints,
                totalDistanceKm = estimate.distanceKm,
                geocodingGateway = geocodingService,
              )
            _uiState.update { state ->
              state.copy(
                autoDetectedStops = discovered,
                isDiscoveringStops = false,
              )
            }
          }
      }
  }

  fun onLandmarkChanged(note: String) {
    _uiState.update { it.copy(landmarkNote = note.take(120)) }
  }

  fun onFareInputChanged(raw: String) {
    val digitsOnly = raw.filter { it.isDigit() }.take(5)
    _uiState.update {
      it.copy(
        pricePerSeatInput = digitsOnly,
        fareAutoSynced = false,
        validationError = false,
      )
    }
  }

  fun applyQuickFare(fareRupees: Int) {
    _uiState.update {
      it.copy(
        pricePerSeatInput = fareRupees.coerceIn(1, 10_000).toString(),
        fareAutoSynced = false,
        validationError = false,
      )
    }
  }

  fun applySuggestedFare(vehicleType: VehicleType) {
    val estimate = _uiState.value.routeEstimate ?: return
    val suggested =
      DriverRideUtils.suggestedPerSeatFare(
        vehicleType = vehicleType,
        distanceKm = estimate.distanceKm,
        stopCount = estimate.stopCount,
      )
    _uiState.update {
      it.copy(
        pricePerSeatInput = suggested.coerceIn(1, 10_000).toString(),
        fareAutoSynced = true,
        validationError = false,
      )
    }
  }

  fun selectDeparturePreset(preset: DeparturePreset) {
    _uiState.update { it.copy(departurePreset = preset) }
  }

  fun setCustomDepartureTimestamp(timestampMillis: Long) {
    _uiState.update {
      it.copy(
        departurePreset = DeparturePreset.CUSTOM,
        customDepartureTimestamp = timestampMillis,
      )
    }
  }

  fun stepSeats(delta: Int, vehicleType: VehicleType) {
    val maxSeats = DriverRideUtils.maxSeatsForVehicle(vehicleType)
    _uiState.update { state ->
      state.copy(selectedSeats = (state.selectedSeats + delta).coerceIn(1, maxSeats))
    }
  }

  fun clearError() {
    _uiState.update {
      it.copy(
        errorMessage = null,
        isOfflineError = false,
        validationError = false,
        sameLocationError = false,
      )
    }
  }

  private val boardingPinLockouts = mutableMapOf<String, com.example.util.PinLockoutState>()

  fun clearPinError() {
    _uiState.update { it.copy(pinDialogError = null, pinLockoutRemainingSeconds = 0) }
  }

  fun publishRide(
    context: Context,
    driverKyc: DriverKycApplicationDoc,
    onPublished: () -> Unit,
  ) {
    val state = _uiState.value
    if (state.isPublishing) return
    if (state.activeRide != null) {
      _uiState.update {
        it.copy(errorMessage = "Active ride already exists")
      }
      return
    }
    val pickup = state.pickupLocation
    val drop = state.dropLocation
    val route = state.routeEstimate
    val fare = state.parsedPricePerSeat
    if (pickup != null && drop != null && state.intermediateStops.isEmpty()) {
      val straightKm =
        DriverRideUtils.haversineKm(pickup.latitude, pickup.longitude, drop.latitude, drop.longitude)
      if (straightKm < 0.1) {
        _uiState.update { it.copy(sameLocationError = true, routeEstimate = null) }
        return
      }
    }
    if (pickup == null || drop == null || route == null || fare !in 1..10_000) {
      _uiState.update { it.copy(validationError = true) }
      return
    }

    if (repository != null && !onlineChecker(context)) {
      _uiState.update { it.copy(isOfflineError = true, errorMessage = null) }
      return
    }

    val mergedStops =
      com.example.domain.RouteStopDiscoveryService.mergeManualAndAutoStops(
        pickup = pickup,
        drop = drop,
        polylinePoints = route.polylinePoints,
        manualStops = state.intermediateStops,
        autoDetectedStops = state.autoDetectedStops,
      )

    val draft =
      PostRideDraft(
        driverPhone = driverKyc.verifiedPhoneNumber,
        driverName = driverKyc.driverName,
        driverPhotoUrl = driverKyc.selfiePhotoData,
        driverVillage = driverKyc.villageName,
        vehicleType = driverKyc.resolvedVehicleType(),
        vehicleNumber = driverKyc.vehicleNumber,
        pickup = pickup,
        drop = drop,
        landmarkNote = state.landmarkNote.trim(),
        routeEstimate = route,
        departureTimestamp = state.resolvedDepartureTimestamp,
        pricePerSeat = fare,
        totalSeats = state.selectedSeats.coerceIn(1, DriverRideUtils.maxSeatsForVehicle(driverKyc.resolvedVehicleType())),
        intermediateStops = mergedStops,
      )

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isPublishing = true,
          isOfflineError = false,
          errorMessage = null,
          validationError = false,
        )
      }

      if (repository == null) {
        val localDoc =
          RideDoc(
            rideId = DriverRideUtils.generateRideId(),
            userId = "local_driver",
            driverPhone = draft.driverPhone,
            driverName = draft.driverName,
            driverPhotoUrl = draft.driverPhotoUrl,
            driverVillage = draft.driverVillage,
            isVerified = true,
            vehicleType = draft.vehicleType.name,
            vehicleNumber = draft.vehicleNumber,
            fromName = draft.pickup.name,
            fromLat = draft.pickup.latitude,
            fromLng = draft.pickup.longitude,
            pickupGeohash = DriverRideUtils.computeGeohash9(draft.pickup.latitude, draft.pickup.longitude),
            toName = draft.drop.name,
            toLat = draft.drop.latitude,
            toLng = draft.drop.longitude,
            dropGeohash = DriverRideUtils.computeGeohash9(draft.drop.latitude, draft.drop.longitude),
            landmarkNote = draft.landmarkNote,
            routePolylinePoints = DriverRideUtils.downsamplePolyline(draft.routeEstimate.polylinePoints),
            distanceKm = draft.routeEstimate.distanceKm,
            durationMins = draft.routeEstimate.durationMinutes,
            departureTimestamp = draft.departureTimestamp,
            pricePerSeat = draft.pricePerSeat,
            totalSeats = draft.totalSeats,
            availableSeats = draft.totalSeats,
            status = RideLifecycleStatus.ACTIVE.value,
            intermediateStops = draft.intermediateStops,
          )
        _uiState.update {
          it.copy(
            isPublishing = false,
            activeRide = localDoc,
            intermediateStops = emptyList(),
            autoDetectedStops = emptyList(),
            isDiscoveringStops = false,
            activeStopEditIndex = null,
            fareAutoSynced = true,
            toastEventId = it.toastEventId + 1,
            toastType = DriverRideToastType.RIDE_PUBLISHED,
          )
        }
        onPublished()
        return@launch
      }

      val result = repository.publishRide(draft)
      result.fold(
        onSuccess = { published ->
          _uiState.update {
            it.copy(
              isPublishing = false,
              activeRide = published.copy(intermediateStops = draft.intermediateStops),
              pickupLocation = null,
              dropLocation = null,
              intermediateStops = emptyList(),
              autoDetectedStops = emptyList(),
              isDiscoveringStops = false,
              activeStopEditIndex = null,
              landmarkNote = "",
              routeEstimate = null,
              pricePerSeatInput = "",
              fareAutoSynced = true,
              departurePreset = DeparturePreset.NOW,
              customDepartureTimestamp = null,
              toastEventId = it.toastEventId + 1,
              toastType = DriverRideToastType.RIDE_PUBLISHED,
            )
          }
          syncLiveBroadcastLoop()
          onPublished()
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isPublishing = false,
              isOfflineError = !onlineChecker(context),
              errorMessage = error.localizedMessage ?: "Failed to publish ride",
            )
          }
        },
      )
    }
  }

  fun acceptBooking(
    context: Context,
    booking: RideBookingDoc,
  ) {
    val ride = _uiState.value.activeRide ?: return
    if (_uiState.value.acceptingBookingId != null || _uiState.value.decliningBookingId != null) return
    if (repository != null && !onlineChecker(context)) {
      _uiState.update { it.copy(isOfflineError = true) }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(acceptingBookingId = booking.bookingId, errorMessage = null) }
      if (repository == null) {
        _uiState.update { state ->
          state.copy(
            acceptingBookingId = null,
            bookings =
              state.bookings.map {
                if (it.bookingId == booking.bookingId) it.copy(status = BookingStatus.ACCEPTED.value)
                else it
              },
            toastEventId = state.toastEventId + 1,
            toastType = DriverRideToastType.BOOKING_ACCEPTED,
          )
        }
        return@launch
      }

      val result = repository.acceptBooking(ride.rideId, booking)
      result.fold(
        onSuccess = {
          _uiState.update {
            it.copy(
              acceptingBookingId = null,
              toastEventId = it.toastEventId + 1,
              toastType = DriverRideToastType.BOOKING_ACCEPTED,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              acceptingBookingId = null,
              isOfflineError = !onlineChecker(context),
              errorMessage = error.localizedMessage ?: "Failed to accept booking",
            )
          }
        },
      )
    }
  }

  fun declineBooking(
    context: Context,
    booking: RideBookingDoc,
    onSuccess: () -> Unit = {},
  ) {
    val ride = _uiState.value.activeRide ?: return
    if (_uiState.value.acceptingBookingId != null || _uiState.value.decliningBookingId != null) return
    if (repository != null && !onlineChecker(context)) {
      _uiState.update { it.copy(isOfflineError = true) }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(decliningBookingId = booking.bookingId, errorMessage = null) }
      if (repository == null) {
        _uiState.update { state ->
          val updatedRide =
            state.activeRide?.let { active ->
              active.copy(
                availableSeats =
                  (active.availableSeats + booking.seatsBooked).coerceAtMost(active.totalSeats)
              )
            }
          state.copy(
            decliningBookingId = null,
            activeRide = updatedRide,
            bookings =
              state.bookings.map {
                if (it.bookingId == booking.bookingId) it.copy(status = BookingStatus.CANCELLED.value)
                else it
              },
            toastEventId = state.toastEventId + 1,
            toastType = DriverRideToastType.BOOKING_DECLINED,
          )
        }
        onSuccess()
        return@launch
      }

      val result = repository.declineBooking(ride.rideId, booking)
      result.fold(
        onSuccess = {
          _uiState.update {
            it.copy(
              decliningBookingId = null,
              toastEventId = it.toastEventId + 1,
              toastType = DriverRideToastType.BOOKING_DECLINED,
            )
          }
          onSuccess()
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              decliningBookingId = null,
              isOfflineError = !onlineChecker(context),
              errorMessage = error.localizedMessage ?: "Failed to decline booking",
            )
          }
        },
      )
    }
  }

  fun verifyBoardingPin(
    context: Context,
    booking: RideBookingDoc,
    enteredPin: String,
    onSuccess: () -> Unit,
  ) {
    val latestBooking =
      _uiState.value.bookings.firstOrNull { it.bookingId == booking.bookingId } ?: booking
    if (latestBooking.resolvedStatus() != BookingStatus.ACCEPTED) {
      _uiState.update {
        it.copy(
          pinDialogError = "ACCEPT_FIRST",
          errorMessage = "Accept booking before verifying boarding PIN.",
        )
      }
      return
    }
    val nowMs = clockMs()
    val currentLockout = boardingPinLockouts[latestBooking.bookingId] ?: com.example.util.PinLockoutState()
    if (currentLockout.isLockedOut(nowMs)) {
      val remainingSec = currentLockout.remainingLockoutSeconds(nowMs)
      _uiState.update {
        it.copy(
          pinDialogError = "LOCKED_OUT",
          pinLockoutRemainingSeconds = remainingSec,
        )
      }
      return
    }
    val cleanPin = enteredPin.trim()
    val pinMatches =
      BoardingPinSecurity.verifyPin(
        bookingId = latestBooking.bookingId,
        enteredPin = cleanPin,
        boardingPinHash = latestBooking.boardingPinHash,
        legacyPlaintextPin = latestBooking.boardingPin,
      )
    if (!pinMatches) {
      val nextLockout = currentLockout.registerFailure(nowMs)
      boardingPinLockouts[latestBooking.bookingId] = nextLockout
      if (nextLockout.isLockedOut(nowMs)) {
        _uiState.update {
          it.copy(
            pinDialogError = "LOCKED_OUT",
            pinLockoutRemainingSeconds = nextLockout.remainingLockoutSeconds(nowMs),
          )
        }
      } else {
        _uiState.update { it.copy(pinDialogError = "WRONG_PIN", pinLockoutRemainingSeconds = 0) }
      }
      return
    }
    boardingPinLockouts.remove(latestBooking.bookingId)
    val ride = _uiState.value.activeRide ?: return
    if (repository != null && !onlineChecker(context)) {
      _uiState.update { it.copy(isOfflineError = true) }
      return
    }

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          verifyingBookingId = booking.bookingId,
          pinDialogError = null,
          pinLockoutRemainingSeconds = 0,
        )
      }
      if (repository == null) {
        _uiState.update { state ->
          state.copy(
            verifyingBookingId = null,
            bookings =
              state.bookings.map {
                if (it.bookingId == booking.bookingId) it.copy(status = BookingStatus.ONBOARD.value)
                else it
              },
            toastEventId = state.toastEventId + 1,
            toastType = DriverRideToastType.PASSENGER_ONBOARD,
          )
        }
        onSuccess()
        return@launch
      }

      val result = repository.verifyAndMarkPassengerOnboard(ride.rideId, booking.bookingId)
      result.fold(
        onSuccess = {
          _uiState.update {
            it.copy(
              verifyingBookingId = null,
              toastEventId = it.toastEventId + 1,
              toastType = DriverRideToastType.PASSENGER_ONBOARD,
            )
          }
          onSuccess()
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              verifyingBookingId = null,
              isOfflineError = !onlineChecker(context),
              errorMessage = error.localizedMessage ?: "Failed to update boarding status",
            )
          }
        },
      )
    }
  }

  fun startTrip(context: Context) {
    val ride = _uiState.value.activeRide ?: return
    transitionRideStatus(
      context = context,
      ride = ride,
      newStatus = RideLifecycleStatus.IN_PROGRESS,
      toastType = DriverRideToastType.TRIP_STARTED,
    )
  }

  fun completeTrip(context: Context) {
    val state = _uiState.value
    val ride = state.activeRide ?: return
    if (state.isUpdatingLifecycle) return
    if (repository != null && !onlineChecker(context)) {
      _uiState.update { it.copy(isOfflineError = true) }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isUpdatingLifecycle = true, errorMessage = null) }
      if (repository == null) {
        _uiState.update {
          it.copy(
            isUpdatingLifecycle = false,
            activeRide = null,
            bookings = emptyList(),
            toastEventId = it.toastEventId + 1,
            toastType = DriverRideToastType.TRIP_COMPLETED,
          )
        }
        return@launch
      }

      val completeBookingsResult =
        repository.completeAllOnboardBookings(ride.rideId, state.bookings)
      if (completeBookingsResult.isFailure) {
        val error = completeBookingsResult.exceptionOrNull()
        _uiState.update {
          it.copy(
            isUpdatingLifecycle = false,
            isOfflineError = !onlineChecker(context),
            errorMessage = error?.localizedMessage ?: "Failed to complete passenger bookings",
          )
        }
        return@launch
      }
      val result = repository.updateRideStatus(ride.rideId, RideLifecycleStatus.COMPLETED)
      result.fold(
        onSuccess = {
          _uiState.update {
            it.copy(
              isUpdatingLifecycle = false,
              activeRide = null,
              bookings = emptyList(),
              toastEventId = it.toastEventId + 1,
              toastType = DriverRideToastType.TRIP_COMPLETED,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isUpdatingLifecycle = false,
              isOfflineError = !onlineChecker(context),
              errorMessage = error.localizedMessage ?: "Failed to complete trip",
            )
          }
        },
      )
    }
  }

  fun cancelRide(context: Context) {
    val state = _uiState.value
    val ride = state.activeRide ?: return
    if (state.hasOnboardPassenger) {
      _uiState.update { it.copy(errorMessage = "CANNOT_CANCEL_ONBOARD") }
      return
    }
    transitionRideStatus(
      context = context,
      ride = ride,
      newStatus = RideLifecycleStatus.CANCELLED,
      toastType = DriverRideToastType.RIDE_CANCELLED,
    )
  }

  private fun transitionRideStatus(
    context: Context,
    ride: RideDoc,
    newStatus: RideLifecycleStatus,
    toastType: DriverRideToastType,
  ) {
    if (_uiState.value.isUpdatingLifecycle) return
    if (repository != null && !onlineChecker(context)) {
      _uiState.update { it.copy(isOfflineError = true) }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isUpdatingLifecycle = true, errorMessage = null) }
      if (repository == null) {
        _uiState.update {
          it.copy(
            isUpdatingLifecycle = false,
            activeRide =
              if (newStatus == RideLifecycleStatus.CANCELLED || newStatus == RideLifecycleStatus.COMPLETED) null
              else ride.copy(status = newStatus.value),
            bookings =
              if (newStatus == RideLifecycleStatus.CANCELLED || newStatus == RideLifecycleStatus.COMPLETED) emptyList()
              else it.bookings,
            toastEventId = it.toastEventId + 1,
            toastType = toastType,
          )
        }
        return@launch
      }

      val result = repository.updateRideStatus(ride.rideId, newStatus)
      result.fold(
        onSuccess = {
          _uiState.update {
            it.copy(
              isUpdatingLifecycle = false,
              activeRide =
                if (newStatus == RideLifecycleStatus.CANCELLED || newStatus == RideLifecycleStatus.COMPLETED) null
                else ride.copy(status = newStatus.value),
              bookings =
                if (newStatus == RideLifecycleStatus.CANCELLED || newStatus == RideLifecycleStatus.COMPLETED) emptyList()
                else it.bookings,
              toastEventId = it.toastEventId + 1,
              toastType = toastType,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isUpdatingLifecycle = false,
              isOfflineError = !onlineChecker(context),
              errorMessage = error.localizedMessage ?: "Failed to update ride status",
            )
          }
        },
      )
    }
  }

  override fun onCleared() {
    activeRideJob?.cancel()
    bookingsJob?.cancel()
    bookingExpiryJob?.cancel()
    searchingRequestsJob?.cancel()
    dutyPrefJob?.cancel()
    idlePresenceJob?.cancel()
    searchDebounceJob?.cancel()
    reverseGeocodeJob?.cancel()
    routeJob?.cancel()
    stopDiscoveryJob?.cancel()
    liveBroadcastJob?.cancel()
    super.onCleared()
  }

  companion object {
    fun factory(context: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          val appContext = context.applicationContext
          return DriverRideViewModel(
            repository = DriverRideRepository(appContext),
            rideRequestGateway = RideRequestRepository(appContext, PendingDispatchPinStore(appContext)),
            presenceGateway = com.example.data.repository.DriverPresenceRepository(appContext),
            dutyPrefsStore = com.example.data.local.DataStoreDriverDutyPreferencesStore(appContext),
            freshLocationFetcher = { ctx, forceFresh ->
              LocationHelper.fetchCurrentLocationResult(ctx, forceFresh = forceFresh)
            },
          ) as T
        }
      }
  }
}
