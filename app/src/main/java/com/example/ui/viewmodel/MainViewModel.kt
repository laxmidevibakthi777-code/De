package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DataStoreNotificationPreferencesStore
import com.example.data.local.NotificationPreferencesStore
import com.example.data.local.NotificationPrefs
import com.example.data.local.RecentRoute
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.DriverRideUtils
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RideDoc
import com.example.data.model.RidePost
import com.example.data.model.RideRequestDoc
import com.example.data.model.RideRequestDraft
import com.example.data.model.RideRequestStatus
import com.example.data.model.RouteEstimate
import com.example.data.model.SearchFieldTarget
import com.example.data.model.UserBookingDoc
import com.example.data.model.VehiclePreference
import com.example.data.model.VehicleType
import com.example.data.remote.GeocodingGateway
import com.example.data.remote.GeocodingService
import com.example.data.remote.OsrmRoutingService
import com.example.data.remote.RoutingGateway
import com.example.data.repository.BookingNotCancellableException
import com.example.data.repository.DispatchPinStore
import com.example.data.repository.InvalidBookingDataException
import com.example.data.repository.PendingDispatchPinStore
import com.example.data.repository.RideGateway
import com.example.data.repository.RideRepository
import com.example.data.repository.RideRequestGateway
import com.example.data.repository.RideRequestRepository
import com.example.data.repository.RideSoldOutException
import com.example.data.repository.SelfBookingNotAllowedException
import com.example.domain.MatchedRide
import com.example.domain.RideMatcherAlgorithm
import com.example.domain.SmartMatchEngine
import com.example.ui.state.localizedCopy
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

enum class MainTab {
  RIDER,
  DRIVER,
  BOOKINGS,
}

enum class RiderBookingMode {
  INSTANT,
  SHARED,
}

enum class GpsErrorType {
  PERMISSION_DENIED,
  GPS_DISABLED,
  UNAVAILABLE,
}

sealed class AutoReassignNotice {
  data class Reassigned(
    val previousDriverName: String,
    val newDriverName: String,
    val boardingPin: String,
    val isFallbackMatch: Boolean,
    val attemptNumber: Int,
  ) : AutoReassignNotice()

  data class Exhausted(
    val previousDriverName: String,
    val reasonExhaustedAttempts: Boolean,
  ) : AutoReassignNotice()
}

data class DesiRideUiState(
  val selectedLanguage: AppLanguage = AppLanguage.HINDI,
  val activeTab: MainTab = MainTab.RIDER,
  val userGpsLocation: GeoPointData = LocationHelper.DEFAULT_MADHUBANI_CENTER,
  val userGpsAccuracyMeters: Float? = null,
  val hasRealGpsFix: Boolean = false,
  val isFetchingGps: Boolean = false,
  val gpsErrorType: GpsErrorType? = null,
  val gpsErrorEventId: Int = 0,
  val detectedCityDistrict: String = "",
  val hasLocationPermission: Boolean = false,
  val isApproximateLocationOnly: Boolean = false,
  val mapRecenterEventId: Int = 0,
  val pickupLocation: PlaceLocation? = null,
  val dropLocation: PlaceLocation? = null,
  val pickupAutoFilledFromGps: Boolean = false,
  val userClearedPickup: Boolean = false,
  val intermediateStops: List<PlaceLocation> = emptyList(),
  val activeStopEditIndex: Int? = null,
  val vehicleTypeFilter: VehicleType? = null,
  val routeEstimate: RouteEstimate? = null,
  val isLoadingRoute: Boolean = false,
  // Pick-on-map mode
  val mapPickTarget: SearchFieldTarget? = null,
  val mapPickerCenter: GeoPointData = LocationHelper.DEFAULT_MADHUBANI_CENTER,
  val mapPickerResolvedPlace: PlaceLocation? = null,
  val isReverseGeocoding: Boolean = false,
  // Full-screen autocomplete search sheet
  val searchSheetTarget: SearchFieldTarget? = null,
  val searchQuery: String = "",
  val searchResults: List<PlaceLocation> = emptyList(),
  val isSearchingPlaces: Boolean = false,
  // Live rides & atomic bookings
  val allRides: List<RidePost> = emptyList(),
  val isLoadingLiveRides: Boolean = false,
  val liveRidesError: String? = null,
  val selectedRideId: String? = null,
  val selectedRidePolyline: List<GeoPointData> = emptyList(),
  val bookedSeatsByRideId: Map<String, Int> = emptyMap(),
  val bookingDialogRide: RidePost? = null,
  val isBookingInProgress: Boolean = false,
  val bookingSoldOutError: String? = null,
  val myBookings: List<UserBookingDoc> = emptyList(),
  val trackedRidesById: Map<String, RideDoc> = emptyMap(),
  val isLoadingBookings: Boolean = false,
  val bookingsError: String? = null,
  val cancellingBookingId: String? = null,
  val savedPlaces: List<PlaceLocation> = defaultSavedPlaces(),
  val recentRoutes: List<RecentRoute> = emptyList(),
  val isDarkTheme: Boolean = false,
  val notificationPrefs: NotificationPrefs = NotificationPrefs(),
  val driverUpiId: String? = null,
  val emergencyContacts: List<String> = listOf("112"),
  val sameLocationError: Boolean = false,
  val isSearchError: Boolean = false,
  // Instant ride dispatch (Rapido/Uber/Ola model)
  val bookingMode: RiderBookingMode = RiderBookingMode.INSTANT,
  val activeRideRequest: RideRequestDoc? = null,
  val dispatchVehiclePreference: VehiclePreference = VehiclePreference.ANY,
  val dispatchSeats: Int = 1,
  val dispatchPickupNote: String = "",
  val isSendingRideRequest: Boolean = false,
  val rideRequestError: String? = null,
  val acceptedDispatchEventId: Int = 0,
  // Driver accept timer & auto-reassignment
  val isAutoReassigning: Boolean = false,
  val autoReassignNotice: AutoReassignNotice? = null,
  val autoReassignEventId: Int = 0,
  // Live online idle drivers visible on rider map (within 30 km, <= 5 min fresh)
  val onlineDrivers: List<com.example.data.repository.DriverPresenceDoc> = emptyList(),
) {
  fun nearbyOnlineDrivers(nowMs: Long = System.currentTimeMillis()): List<com.example.data.repository.DriverPresenceDoc> =
    onlineDrivers.filter { driver ->
      val pt = driver.point() ?: return@filter false
      driver.isOnline &&
        driver.isFresh(nowMs) &&
        (vehicleTypeFilter == null || driver.resolvedVehicleType() == vehicleTypeFilter) &&
        RideMatcherAlgorithm.haversineKm(
          userGpsLocation.latitude,
          userGpsLocation.longitude,
          pt.latitude,
          pt.longitude,
        ) <= RideMatcherAlgorithm.DEFAULT_ONLINE_PRESENCE_RADIUS_KM
    }
  val routeMatchedRides: List<MatchedRide>
    get() =
      RideMatcherAlgorithm.matchAndRankRides(
        rides = allRides.filter { it.availableSeats > 0 },
        pickupFilter = pickupLocation,
        dropFilter = dropLocation,
        userReferencePoint = userGpsLocation,
        vehicleTypeFilter = null,
      )

  val matchedRides: List<MatchedRide>
    get() =
      if (vehicleTypeFilter == null) {
        routeMatchedRides
      } else {
        routeMatchedRides.filter { it.ride.vehicleType == vehicleTypeFilter }
      }

  val nearestFallbackRides: List<MatchedRide>
    get() {
      if (pickupLocation == null && dropLocation == null) return emptyList()
      if (matchedRides.isNotEmpty()) return emptyList()
      return RideMatcherAlgorithm.findNearestFallbackRides(
        rides = allRides,
        pickupFilter = pickupLocation,
        dropFilter = dropLocation,
        userReferencePoint = userGpsLocation,
        vehicleTypeFilter = vehicleTypeFilter,
      )
    }

  val isShowingNearestFallback: Boolean
    get() = matchedRides.isEmpty() && nearestFallbackRides.isNotEmpty()

  val effectiveDisplayedRides: List<MatchedRide>
    get() = if (matchedRides.isNotEmpty()) matchedRides else nearestFallbackRides

  val activeBookingDialogRide: RidePost?
    get() {
      val opened = bookingDialogRide ?: return null
      return allRides.firstOrNull { it.id == opened.id }
        ?: if (isBookingInProgress) opened else opened.copy(availableSeats = 0)
    }

  val isBookingDialogRideUnavailable: Boolean
    get() {
      val opened = bookingDialogRide ?: return false
      if (isBookingInProgress) return false
      return allRides.none { it.id == opened.id }
    }

  val vehicleCounts: Map<VehicleType, Int>
    get() = VehicleType.entries.associateWith { type ->
      routeMatchedRides.count { it.ride.vehicleType == type }
    }

  val totalSessionBookedSeats: Int
    get() = bookedSeatsByRideId.values.sum()
}

class MainViewModel(
  private val geocodingGateway: GeocodingGateway = GeocodingService,
  private val routingGateway: RoutingGateway = OsrmRoutingService,
  private val rideGateway: RideGateway? = null,
  private val rideRequestGateway: RideRequestGateway? = null,
  private val presenceGateway: com.example.data.repository.DriverPresenceGateway? = null,
  private val dispatchPinStore: DispatchPinStore? = null,
  private val notificationPreferencesStore: NotificationPreferencesStore? = null,
  private val searchDebounceMs: Long = 400L,
  private val locationFetcher: suspend (Context) -> LocationFetchResult = {
    LocationHelper.fetchCurrentLocationResult(it)
  },
  private val freshLocationFetcher: (suspend (Context, Boolean) -> LocationFetchResult)? = null,
  private val progressiveLocationFlow: ((Context, Boolean) -> kotlinx.coroutines.flow.Flow<LocationFetchResult>)? = null,
  private val onlineChecker: (Context) -> Boolean = { NetworkHelper.isOnline(it) },
  private val clockMs: () -> Long = { System.currentTimeMillis() },
  private val autoReassignEnabled: Boolean = true,
) : ViewModel() {

  fun isNetworkAvailable(context: Context): Boolean = onlineChecker(context)

  private val _uiState =
    MutableStateFlow(
      DesiRideUiState(
        selectedLanguage = AppLanguage.HINDI,
        activeTab = MainTab.RIDER,
        allRides = emptyList(),
        searchResults =
          GeocodingService.localPopularHubsNear(
            LocationHelper.DEFAULT_MADHUBANI_CENTER.latitude,
            LocationHelper.DEFAULT_MADHUBANI_CENTER.longitude,
          ).take(8),
      )
    )
  val uiState: StateFlow<DesiRideUiState> = _uiState.asStateFlow()

  private var pendingLanguageWrite: AppLanguage? = null

  init {
    notificationPreferencesStore?.let { store ->
      viewModelScope.launch {
        store.prefsFlow.collect { prefs ->
          val resolvedLanguage =
            when (val pending = pendingLanguageWrite) {
              null -> prefs.selectedLanguage
              prefs.selectedLanguage -> {
                pendingLanguageWrite = null
                prefs.selectedLanguage
              }
              else -> pending
            }
          _uiState.update {
            it.copy(
              selectedLanguage = resolvedLanguage,
              notificationPrefs = prefs,
              driverUpiId = prefs.driverUpiId,
              isDarkTheme = prefs.isDarkTheme,
              emergencyContacts = prefs.emergencyContacts,
              savedPlaces = prefs.savedPlaces ?: it.savedPlaces,
              recentRoutes = prefs.recentRoutes,
            )
          }
        }
      }
    }
  }

  private var searchJob: Job? = null
  private var routeJob: Job? = null
  private var reverseGeocodeJob: Job? = null
  private var gpsRefreshJob: Job? = null
  private var liveRidesJob: Job? = null
  private var onlineDriversJob: Job? = null
  private var myBookingsJob: Job? = null
  private var bookingTimerJob: Job? = null
  private var myRideRequestJob: Job? = null
  private val rideTrackingJobs = mutableMapOf<String, Job>()
  private var isForegroundActive: Boolean = true
  private var lastRequestedRidesCenter: GeoPointData? = null
  private var wantsOnlineDrivers: Boolean = false
  private var lastRequestRiderUid: String = ""
  private var lastRequestRiderPhone: String = ""
  private var lastQueriedCenter: GeoPointData? = null
  private var lastBookingsKey: String? = null
  private var lastRideRequestKey: String? = null
  private val syncedAcceptedRequestIds = mutableSetOf<String>()
  private val manuallyCancelledBookingIds = mutableSetOf<String>()
  private val inFlightAutoCancelIds = mutableSetOf<String>()
  private val handledExpiredOrDeclinedIds = mutableSetOf<String>()
  private val reassignContextByBookingId = mutableMapOf<String, ReassignContext>()
  private var previousBookingsById: Map<String, UserBookingDoc> = emptyMap()
  private var lastObservedRiderPhone: String = ""
  private var lastObservedRiderUid: String = ""
  private var lastObservedRiderName: String = ""

  private data class ReassignContext(
    val attemptedRideIds: Set<String>,
    val seatsRequested: Int,
    val pickupNote: String,
    val pickupLocation: PlaceLocation?,
    val dropLocation: PlaceLocation?,
    val riderPhone: String,
    val riderName: String,
    val phoneVerifiedViaHint: Boolean?,
    val currentUserId: String,
    val attemptCount: Int,
    val vehicleTypeFilter: VehicleType?,
    val userGpsLocation: GeoPointData,
  )

  fun toggleLanguage() {
    var nextLanguage = AppLanguage.HINDI
    _uiState.update { state ->
      nextLanguage =
        if (state.selectedLanguage == AppLanguage.HINDI) AppLanguage.ENGLISH
        else AppLanguage.HINDI
      pendingLanguageWrite = nextLanguage
      state.copy(selectedLanguage = nextLanguage)
    }
    notificationPreferencesStore?.let { store ->
      viewModelScope.launch { store.setSelectedLanguage(nextLanguage) }
    }
  }

  fun selectLanguage(language: AppLanguage) {
    pendingLanguageWrite = language
    _uiState.update { it.copy(selectedLanguage = language) }
    notificationPreferencesStore?.let { store ->
      viewModelScope.launch { store.setSelectedLanguage(language) }
    }
  }

  fun selectTab(tab: MainTab) {
    val previousTab = _uiState.value.activeTab
    if (previousTab == tab) return
    _uiState.update { it.copy(activeTab = tab) }
    if (tab == MainTab.RIDER && isForegroundActive) {
      lastRequestedRidesCenter?.let { center ->
        startObservingLiveRides(center.latitude, center.longitude, forceRestart = true)
      }
      if (wantsOnlineDrivers) {
        startObservingOnlineDrivers()
      }
    } else if (tab != MainTab.RIDER) {
      // Detach Rider discovery listeners while browsing Bookings or Driver dashboard;
      // cached allRides & onlineDrivers remain in memory for instant return.
      liveRidesJob?.cancel()
      liveRidesJob = null
      onlineDriversJob?.cancel()
      onlineDriversJob = null
    }
  }

  fun setForegroundActive(isForeground: Boolean) {
    if (isForegroundActive == isForeground) return
    isForegroundActive = isForeground
    if (!isForeground) {
      liveRidesJob?.cancel()
      liveRidesJob = null
      onlineDriversJob?.cancel()
      onlineDriversJob = null
      myBookingsJob?.cancel()
      myBookingsJob = null
      myRideRequestJob?.cancel()
      myRideRequestJob = null
      rideTrackingJobs.values.forEach { it.cancel() }
      rideTrackingJobs.clear()
      return
    }

    if (_uiState.value.activeTab == MainTab.RIDER) {
      lastRequestedRidesCenter?.let { center ->
        startObservingLiveRides(center.latitude, center.longitude, forceRestart = true)
      }
      if (wantsOnlineDrivers) {
        startObservingOnlineDrivers()
      }
    }
    if (lastObservedRiderPhone.isNotBlank() && lastObservedRiderUid.isNotBlank()) {
      startObservingMyBookings(
        riderPhone = lastObservedRiderPhone,
        riderUserId = lastObservedRiderUid,
        forceRestart = true,
      )
    }
    if (lastRequestRiderUid.isNotBlank() && lastRequestRiderPhone.isNotBlank()) {
      startObservingMyRideRequest(
        riderUserId = lastRequestRiderUid,
        riderPhone = lastRequestRiderPhone,
        forceRestart = true,
      )
    }
  }

  fun refreshGpsLocation(
    context: Context,
    recenterMap: Boolean = true,
    showErrorOnFailure: Boolean = false,
    forceFresh: Boolean = false,
  ) {
    gpsRefreshJob?.cancel()
    gpsRefreshJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isFetchingGps = true) }
        val flowProvider = progressiveLocationFlow
        if (flowProvider != null) {
          var receivedSuccess = false
          var latestSuccess: LocationFetchResult.Success? = null
          var lastGeocodedPoint: GeoPointData? = null
          flowProvider(context, forceFresh).collect { result ->
            when (result) {
              is LocationFetchResult.Success -> {
                receivedSuccess = true
                latestSuccess = result
                val point = result.point
                _uiState.update { state ->
                  state.copy(
                    userGpsLocation = point,
                    userGpsAccuracyMeters = result.accuracyMeters,
                    hasRealGpsFix = true,
                    hasLocationPermission = true,
                    isApproximateLocationOnly = result.isApproximateOnly,
                    gpsErrorType = null,
                    mapRecenterEventId =
                      if (recenterMap && (lastGeocodedPoint == null || !state.hasRealGpsFix)) {
                        state.mapRecenterEventId + 1
                      } else {
                        state.mapRecenterEventId
                      },
                  )
                }
                val movedFarEnough =
                  lastGeocodedPoint == null ||
                    RideMatcherAlgorithm.haversineKm(
                      lastGeocodedPoint!!.latitude,
                      lastGeocodedPoint!!.longitude,
                      point.latitude,
                      point.longitude,
                    ) * 1000.0 >= 25.0
                if (movedFarEnough) {
                  lastGeocodedPoint = point
                  applyResolvedGpsPickup(
                    point = point,
                    allowReplaceAutoFill = recenterMap || forceFresh || _uiState.value.pickupAutoFilledFromGps,
                    recenterMap = recenterMap,
                  )
                }
              }

              else -> {
                if (!receivedSuccess) {
                  handleGpsFailure(result, showErrorOnFailure)
                }
              }
            }
          }
          latestSuccess?.let { finalFix ->
            _uiState.update { state ->
              state.copy(
                userGpsLocation = finalFix.point,
                userGpsAccuracyMeters = finalFix.accuracyMeters,
                hasRealGpsFix = true,
                hasLocationPermission = true,
                isApproximateLocationOnly = finalFix.isApproximateOnly,
                isFetchingGps = false,
                gpsErrorType = null,
                mapRecenterEventId =
                  if (recenterMap) state.mapRecenterEventId + 1 else state.mapRecenterEventId,
              )
            }
            val alreadyGeocoded =
              lastGeocodedPoint != null &&
                RideMatcherAlgorithm.haversineKm(
                  lastGeocodedPoint!!.latitude,
                  lastGeocodedPoint!!.longitude,
                  finalFix.point.latitude,
                  finalFix.point.longitude,
                ) * 1000.0 < 15.0
            if (!alreadyGeocoded) {
              applyResolvedGpsPickup(
                point = finalFix.point,
                allowReplaceAutoFill = recenterMap || forceFresh || _uiState.value.pickupAutoFilledFromGps,
                recenterMap = recenterMap,
              )
            }
          } ?: run {
            _uiState.update { it.copy(isFetchingGps = false) }
          }
        } else {
          val fetcher = freshLocationFetcher
          val result =
            if (fetcher != null) fetcher(context, forceFresh) else locationFetcher(context)
          when (result) {
            is LocationFetchResult.Success -> {
              val point = result.point
              _uiState.update { state ->
                state.copy(
                  userGpsLocation = point,
                  userGpsAccuracyMeters = result.accuracyMeters,
                  hasRealGpsFix = true,
                  hasLocationPermission = true,
                  isApproximateLocationOnly = result.isApproximateOnly,
                  isFetchingGps = false,
                  gpsErrorType = null,
                  mapRecenterEventId =
                    if (recenterMap) state.mapRecenterEventId + 1 else state.mapRecenterEventId,
                )
              }
              applyResolvedGpsPickup(
                point = point,
                allowReplaceAutoFill = recenterMap || forceFresh,
                recenterMap = recenterMap,
              )
            }

            else -> handleGpsFailure(result, showErrorOnFailure)
          }
        }
      }
  }

  private suspend fun applyResolvedGpsPickup(
    point: GeoPointData,
    allowReplaceAutoFill: Boolean,
    recenterMap: Boolean,
  ) {
    val resolved = geocodingGateway.reverseGeocode(point.latitude, point.longitude)
    var shouldObserveFromGps = false
    _uiState.update { state ->
      val shouldAutoFill =
        !state.userClearedPickup &&
          (state.pickupLocation == null || (allowReplaceAutoFill && state.pickupAutoFilledFromGps))
      shouldObserveFromGps = shouldAutoFill || state.pickupLocation == null || recenterMap
      state.copy(
        detectedCityDistrict = resolved.cityDistrictBadge(),
        pickupLocation =
          if (shouldAutoFill) resolved.copy(isCurrentGps = true) else state.pickupLocation,
        pickupAutoFilledFromGps =
          if (shouldAutoFill) true else state.pickupAutoFilledFromGps,
      )
    }
    if (shouldObserveFromGps) {
      recomputeRouteIfReady()
      startObservingLiveRides(point.latitude, point.longitude)
    }
  }

  private fun handleGpsFailure(
    result: LocationFetchResult,
    showErrorOnFailure: Boolean,
  ) {
    when (result) {
      LocationFetchResult.PermissionDenied -> {
        _uiState.update { state ->
          state.copy(
            hasLocationPermission = false,
            isApproximateLocationOnly = false,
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
            hasLocationPermission = true,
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
            hasLocationPermission = true,
            isFetchingGps = false,
            gpsErrorType = if (showErrorOnFailure) GpsErrorType.UNAVAILABLE else state.gpsErrorType,
            gpsErrorEventId =
              if (showErrorOnFailure) state.gpsErrorEventId + 1 else state.gpsErrorEventId,
          )
        }
      }

      is LocationFetchResult.Success -> Unit
    }
  }

  fun clearGpsError() {
    _uiState.update { it.copy(gpsErrorType = null) }
  }

  fun startObservingLiveRides(
    centerLat: Double,
    centerLng: Double,
    forceRestart: Boolean = false,
  ) {
    val gateway = rideGateway ?: return
    lastRequestedRidesCenter = GeoPointData(centerLat, centerLng)
    if (!isForegroundActive || _uiState.value.activeTab != MainTab.RIDER) {
      return
    }
    val prev = lastQueriedCenter
    if (
      !forceRestart &&
        liveRidesJob?.isActive == true &&
        prev != null &&
        RideMatcherAlgorithm.haversineKm(prev.latitude, prev.longitude, centerLat, centerLng) < 3.0
    ) {
      return
    }
    lastQueriedCenter = GeoPointData(centerLat, centerLng)
    liveRidesJob?.cancel()
    _uiState.update { it.copy(isLoadingLiveRides = true, liveRidesError = null) }

    liveRidesJob =
      viewModelScope.launch {
        gateway
          .observeNearbyActiveRides(centerLat, centerLng)
          .catch { error ->
            val fsError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            _uiState.update {
              it.copy(
                isLoadingLiveRides = false,
                liveRidesError = (fsError ?: error).localizedMessage ?: "offline",
              )
            }
          }
          .collect { rides ->
            _uiState.update { state ->
              val keepSelected = rides.firstOrNull { it.id == state.selectedRideId }
              state.copy(
                allRides = rides,
                isLoadingLiveRides = false,
                liveRidesError = null,
                selectedRideId = keepSelected?.id,
                selectedRidePolyline =
                  keepSelected?.routePolylinePoints.orEmpty(),
              )
            }
          }
      }
  }

  fun startObservingOnlineDrivers() {
    val gateway = presenceGateway ?: return
    wantsOnlineDrivers = true
    if (!isForegroundActive || _uiState.value.activeTab != MainTab.RIDER) return
    if (onlineDriversJob?.isActive == true) return
    onlineDriversJob =
      viewModelScope.launch {
        gateway
          .observeOnlineDrivers()
          .catch { error ->
            val fsError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
          }
          .collect { drivers ->
            _uiState.update { it.copy(onlineDrivers = drivers) }
          }
      }
  }

  fun syncRiderIdentity(
    riderPhone: String,
    riderName: String,
    riderUserId: String,
  ) {
    val cleanPhone = RideRepository.normalizeIndianPhoneE164(riderPhone)
    if (cleanPhone.isNotBlank()) lastObservedRiderPhone = cleanPhone
    if (riderName.isNotBlank()) lastObservedRiderName = riderName.trim()
    if (riderUserId.isNotBlank()) lastObservedRiderUid = riderUserId.trim()
  }

  fun clearAutoReassignNotice() {
    _uiState.update { it.copy(autoReassignNotice = null) }
  }

  fun startObservingMyBookings(
    riderPhone: String,
    riderUserId: String,
    forceRestart: Boolean = false,
  ) {
    val gateway = rideGateway ?: return
    val cleanPhone = riderPhone.trim()
    val cleanUid = riderUserId.trim()
    if (cleanPhone.isBlank() || cleanUid.isBlank()) return
    lastObservedRiderPhone = RideRepository.normalizeIndianPhoneE164(cleanPhone).ifBlank { cleanPhone }
    lastObservedRiderUid = cleanUid
    if (!isForegroundActive) return
    val key = "$cleanPhone|$cleanUid"
    if (!forceRestart && lastBookingsKey == key && myBookingsJob?.isActive == true) {
      return
    }
    lastBookingsKey = key
    myBookingsJob?.cancel()
    _uiState.update { it.copy(isLoadingBookings = true, bookingsError = null) }

    myBookingsJob =
      viewModelScope.launch {
        gateway
          .observeMyBookings(cleanPhone, cleanUid)
          .catch { error ->
            val fsError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            _uiState.update {
              it.copy(
                isLoadingBookings = false,
                bookingsError = (fsError ?: error).localizedMessage ?: "offline",
              )
            }
          }
          .collect { bookings ->
            val prevById = previousBookingsById
            previousBookingsById = bookings.associateBy { it.bookingId }

            val remotelyDeclinedOrExpired =
              if (autoReassignEnabled) {
                bookings.firstOrNull { current ->
                  val prev = prevById[current.bookingId]
                  prev != null &&
                    prev.resolvedStatus() == BookingStatus.CONFIRMED &&
                    current.resolvedStatus() == BookingStatus.CANCELLED &&
                    current.bookingId !in manuallyCancelledBookingIds &&
                    current.bookingId !in inFlightAutoCancelIds &&
                    current.bookingId !in handledExpiredOrDeclinedIds
                }
              } else {
                null
              }

            val activeSeatCounts = computeActiveBookedSeats(bookings)
            _uiState.update {
              it.copy(
                myBookings = bookings,
                bookedSeatsByRideId = activeSeatCounts,
                isLoadingBookings = false,
                bookingsError = null,
              )
            }
            syncRideTrackingListeners(bookings)
            scheduleRiderAcceptTimers(bookings)

            if (remotelyDeclinedOrExpired != null) {
              viewModelScope.launch {
                performAutoReassign(
                  oldBooking = remotelyDeclinedOrExpired,
                  cancelOldBookingFirst = false,
                )
              }
            }
          }
      }
  }

  private fun syncRideTrackingListeners(bookings: List<UserBookingDoc>) {
    val gateway = rideGateway ?: return
    val activeRideIds =
      bookings
        .filter {
          it.status == "confirmed" || it.status == "accepted" || it.status == "onboard"
        }
        .map { it.rideId.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .take(5)
        .toSet()

    val toRemove = rideTrackingJobs.keys.filter { it !in activeRideIds }
    if (toRemove.isNotEmpty()) {
      toRemove.forEach { rideId ->
        rideTrackingJobs.remove(rideId)?.cancel()
      }
      _uiState.update { state ->
        state.copy(trackedRidesById = state.trackedRidesById.filterKeys { it in activeRideIds })
      }
    }

    activeRideIds.forEach { rideId ->
      if (rideTrackingJobs[rideId]?.isActive == true) return@forEach
      rideTrackingJobs[rideId] =
        viewModelScope.launch {
          gateway
            .observeRideById(rideId)
            .catch { error ->
              val fsError =
                generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
              if (fsError == null && error is CancellationException) throw error
              // Avoid crashing the rider screen if a ride finishes/becomes unreadable mid-stream
            }
            .collect { rideDoc ->
              _uiState.update { state ->
                val nextMap =
                  if (rideDoc == null) state.trackedRidesById - rideId
                  else state.trackedRidesById + (rideId to rideDoc)
                state.copy(trackedRidesById = nextMap)
              }
            }
        }
    }
  }

  fun selectRideCard(ride: RidePost) {
    _uiState.update { state ->
      if (state.selectedRideId == ride.id) {
        state.copy(selectedRideId = null, selectedRidePolyline = emptyList())
      } else {
        val polyline =
          if (ride.routePolylinePoints.size >= 2) {
            ride.routePolylinePoints
          } else {
            listOf(
              GeoPointData(ride.pickupLocation.latitude, ride.pickupLocation.longitude),
              GeoPointData(ride.dropLocation.latitude, ride.dropLocation.longitude),
            )
          }
        state.copy(selectedRideId = ride.id, selectedRidePolyline = polyline)
      }
    }
  }

  fun clearSelectedRidePreview() {
    _uiState.update { it.copy(selectedRideId = null, selectedRidePolyline = emptyList()) }
  }

  fun requestMapRecenter(context: Context) {
    refreshGpsLocation(
      context = context,
      recenterMap = true,
      showErrorOnFailure = true,
      forceFresh = true,
    )
  }

  fun openSearchSheet(target: SearchFieldTarget) {
    val state = _uiState.value
    val gps = state.userGpsLocation
    val stopIndex = if (target == SearchFieldTarget.VIA_STOP) state.activeStopEditIndex else null
    val rawName =
      when (target) {
        SearchFieldTarget.PICKUP -> state.pickupLocation?.name.orEmpty()
        SearchFieldTarget.DROP -> state.dropLocation?.name.orEmpty()
        SearchFieldTarget.VIA_STOP ->
          stopIndex?.let { state.intermediateStops.getOrNull(it)?.name }.orEmpty()
      }
    val initialQuery = sanitizeInitialSearchQuery(rawName)
    _uiState.update {
      it.copy(
        searchSheetTarget = target,
        activeStopEditIndex = stopIndex,
        searchQuery = initialQuery,
        isSearchingPlaces = false,
        isSearchError = false,
        searchResults = GeocodingService.localPopularHubsNear(gps.latitude, gps.longitude).take(8),
      )
    }
    if (initialQuery.length >= 2) {
      onSearchQueryChanged(initialQuery)
    }
  }

  private fun sanitizeInitialSearchQuery(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val lower = trimmed.lowercase()
    val isSynthetic =
      lower.startsWith("pinned location") ||
        lower.startsWith("pin (") ||
        lower.startsWith("पिन") ||
        lower == "current gps" ||
        lower == "वर्तमान gps" ||
        lower == "map pin"
    return if (isSynthetic) "" else trimmed
  }

  fun openAddStopSearch() {
    _uiState.update { it.copy(activeStopEditIndex = null) }
    openSearchSheet(SearchFieldTarget.VIA_STOP)
  }

  fun openEditStopSearch(index: Int) {
    if (index !in _uiState.value.intermediateStops.indices) return
    _uiState.update { it.copy(activeStopEditIndex = index) }
    openSearchSheet(SearchFieldTarget.VIA_STOP)
  }

  fun removeIntermediateStop(index: Int) {
    _uiState.update { state ->
      if (index !in state.intermediateStops.indices) return@update state
      state.copy(
        intermediateStops = state.intermediateStops.toMutableList().apply { removeAt(index) },
        activeStopEditIndex = null,
      )
    }
    recomputeRouteIfReady()
  }

  fun moveIntermediateStop(fromIndex: Int, toIndex: Int) {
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
    recomputeRouteIfReady()
  }

  fun closeSearchSheet() {
    searchJob?.cancel()
    _uiState.update {
      it.copy(
        searchSheetTarget = null,
        activeStopEditIndex = null,
        isSearchingPlaces = false,
      )
    }
  }

  fun onSearchQueryChanged(rawQuery: String) {
    _uiState.update { it.copy(searchQuery = rawQuery, isSearchError = false) }
    searchJob?.cancel()

    val trimmed = rawQuery.trim()
    val gps = _uiState.value.userGpsLocation
    if (trimmed.length < 2) {
      _uiState.update {
        it.copy(
          isSearchingPlaces = false,
          isSearchError = false,
          searchResults = GeocodingService.localPopularHubsNear(gps.latitude, gps.longitude).take(8),
        )
      }
      return
    }

    searchJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isSearchingPlaces = true, isSearchError = false) }
        delay(searchDebounceMs)
        var failed = false
        val results =
          try {
            geocodingGateway.searchIndiaPlaces(
              query = trimmed,
              biasLat = gps.latitude,
              biasLon = gps.longitude,
            )
          } catch (e: CancellationException) {
            throw e
          } catch (_: Exception) {
            failed = true
            emptyList()
          }
        _uiState.update {
          it.copy(
            isSearchingPlaces = false,
            isSearchError = failed,
            searchResults = results,
          )
        }
      }
  }

  fun retrySearch() {
    val currentQuery = _uiState.value.searchQuery
    if (currentQuery.trim().length >= 2) {
      onSearchQueryChanged(currentQuery)
    }
  }

  fun useTypedSearchPlace(rawName: String) {
    val cleanName = rawName.trim().take(80)
    if (cleanName.length < 2) return
    val state = _uiState.value
    val target = state.searchSheetTarget ?: return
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
        locality = state.detectedCityDistrict,
        latitude = anchor.latitude,
        longitude = anchor.longitude,
      )
    selectSearchPlace(typedPlace)
  }

  fun selectSearchPlace(place: PlaceLocation) {
    val target = _uiState.value.searchSheetTarget ?: return
    setPlaceForTarget(target, place)
    _uiState.update { it.copy(searchSheetTarget = null, isSearchingPlaces = false, isSearchError = false) }
  }

  fun useCurrentGpsForActiveSearch(context: Context) {
    val target = _uiState.value.searchSheetTarget ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isSearchingPlaces = true, isFetchingGps = true) }
      val fetcher = freshLocationFetcher
      val result =
        if (fetcher != null) fetcher(context, true) else locationFetcher(context)
      when (result) {
        is LocationFetchResult.Success -> {
          val point = result.point
          val resolved =
            geocodingGateway.reverseGeocode(point.latitude, point.longitude).copy(isCurrentGps = true)
          _uiState.update { state ->
            state.copy(
              userGpsLocation = point,
              userGpsAccuracyMeters = result.accuracyMeters,
              hasRealGpsFix = true,
              hasLocationPermission = true,
              isApproximateLocationOnly = result.isApproximateOnly,
              isFetchingGps = false,
              gpsErrorType = null,
              detectedCityDistrict = resolved.cityDistrictBadge(),
              mapRecenterEventId = state.mapRecenterEventId + 1,
              searchSheetTarget = null,
              isSearchingPlaces = false,
            )
          }
          setPlaceForTarget(target, resolved)
        }

        LocationFetchResult.PermissionDenied -> {
          _uiState.update { state ->
            state.copy(
              hasLocationPermission = false,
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
              hasLocationPermission = true,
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
              hasLocationPermission = true,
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

  fun setPickupLocation(place: PlaceLocation?) {
    setPlaceForTarget(SearchFieldTarget.PICKUP, place)
  }

  fun setDropLocation(place: PlaceLocation?) {
    setPlaceForTarget(SearchFieldTarget.DROP, place)
  }

  internal fun setPlaceForTarget(target: SearchFieldTarget, place: PlaceLocation?) {
    _uiState.update { state ->
      when (target) {
        SearchFieldTarget.PICKUP ->
          state.copy(
            pickupLocation = place,
            activeStopEditIndex = null,
            pickupAutoFilledFromGps = place?.isCurrentGps == true,
            userClearedPickup = (place == null),
          )
        SearchFieldTarget.DROP -> state.copy(dropLocation = place, activeStopEditIndex = null)
        SearchFieldTarget.VIA_STOP -> {
          if (place == null) {
            state.copy(activeStopEditIndex = null)
          } else {
            val editIdx = state.activeStopEditIndex
            val nextStops =
              if (editIdx != null && editIdx in state.intermediateStops.indices) {
                state.intermediateStops.toMutableList().apply { set(editIdx, place) }
              } else {
                state.intermediateStops + place
              }
            state.copy(intermediateStops = nextStops, activeStopEditIndex = null)
          }
        }
      }
    }
    recomputeRouteIfReady()
    val current = _uiState.value
    val from = current.pickupLocation
    val to = current.dropLocation
    if (from != null && to != null && !from.name.equals(to.name, ignoreCase = true)) {
      recordRecentRoute(from, to)
    }
    if (target == SearchFieldTarget.PICKUP && place != null) {
      startObservingLiveRides(place.latitude, place.longitude)
    }
  }

  fun applyRecentRoute(route: RecentRoute) {
    _uiState.update { state ->
      state.copy(
        pickupLocation = route.from,
        dropLocation = route.to,
        pickupAutoFilledFromGps = false,
        userClearedPickup = false,
      )
    }
    recomputeRouteIfReady()
    recordRecentRoute(route.from, route.to)
    startObservingLiveRides(route.from.latitude, route.from.longitude)
  }

  fun applyQuickDestination(place: PlaceLocation) {
    setPlaceForTarget(SearchFieldTarget.DROP, place)
  }

  fun quickRebookFromBooking(booking: UserBookingDoc) {
    val state = _uiState.value
    val matchingRide = state.allRides.firstOrNull { it.id == booking.rideId }
    val trackedRide = state.trackedRidesById[booking.rideId]
    val matchingRecent =
      state.recentRoutes.firstOrNull { route ->
        (route.from.name.equals(booking.fromName, ignoreCase = true) ||
          route.from.nameHindi.equals(booking.fromName, ignoreCase = true)) &&
          (route.to.name.equals(booking.toName, ignoreCase = true) ||
            route.to.nameHindi.equals(booking.toName, ignoreCase = true))
      }

    val immediateFrom =
      matchingRide?.pickupLocation
        ?: trackedRide?.toPickupPlace()
        ?: matchingRecent?.from
    val immediateTo =
      matchingRide?.dropLocation
        ?: trackedRide?.toDropPlace()
        ?: matchingRecent?.to

    if (immediateFrom != null && immediateTo != null) {
      applyQuickRebookPlaces(immediateFrom, immediateTo)
      return
    }

    val bias = state.userGpsLocation
    viewModelScope.launch {
      val resolvedFrom =
        immediateFrom
          ?: geocodingGateway
            .searchIndiaPlaces(booking.fromName, bias.latitude, bias.longitude)
            .firstOrNull()
      val resolvedTo =
        immediateTo
          ?: geocodingGateway
            .searchIndiaPlaces(booking.toName, bias.latitude, bias.longitude)
            .firstOrNull()
      applyQuickRebookPlaces(resolvedFrom, resolvedTo)
    }
  }

  private fun applyQuickRebookPlaces(from: PlaceLocation?, to: PlaceLocation?) {
    _uiState.update { state ->
      state.copy(
        activeTab = MainTab.RIDER,
        pickupLocation = from ?: state.pickupLocation,
        dropLocation = to ?: state.dropLocation,
        pickupAutoFilledFromGps = false,
        userClearedPickup = false,
        activeStopEditIndex = null,
      )
    }
    recomputeRouteIfReady()
    if (from != null && to != null && !from.name.equals(to.name, ignoreCase = true)) {
      recordRecentRoute(from, to)
    }
    val observeCenter = from?.let { GeoPointData(it.latitude, it.longitude) } ?: _uiState.value.userGpsLocation
    startObservingLiveRides(observeCenter.latitude, observeCenter.longitude)
  }

  private fun recordRecentRoute(from: PlaceLocation, to: PlaceLocation) {
    val entry = RecentRoute(from = from, to = to, lastUsedAt = System.currentTimeMillis())
    var nextRoutes: List<RecentRoute> = emptyList()
    _uiState.update { state ->
      nextRoutes =
        (listOf(entry) + state.recentRoutes.filterNot { it.routeKey == entry.routeKey })
          .take(DataStoreNotificationPreferencesStore.MAX_RECENT_ROUTES)
      state.copy(recentRoutes = nextRoutes)
    }
    notificationPreferencesStore?.let { store ->
      viewModelScope.launch { store.setRecentRoutes(nextRoutes) }
    }
  }

  fun swapLocations() {
    _uiState.update { state ->
      state.copy(
        pickupLocation = state.dropLocation,
        dropLocation = state.pickupLocation,
        intermediateStops = state.intermediateStops.reversed(),
        activeStopEditIndex = null,
      )
    }
    recomputeRouteIfReady()
    val newPickup = _uiState.value.pickupLocation
    val center =
      newPickup?.let { GeoPointData(it.latitude, it.longitude) } ?: _uiState.value.userGpsLocation
    startObservingLiveRides(center.latitude, center.longitude)
  }

  fun selectVehicleFilter(type: VehicleType?) {
    _uiState.update { state ->
      val next = if (state.vehicleTypeFilter == type) null else type
      state.copy(vehicleTypeFilter = next)
    }
  }

  fun clearFilters() {
    routeJob?.cancel()
    val gps = _uiState.value.userGpsLocation
    _uiState.update {
      it.copy(
        pickupLocation = null,
        dropLocation = null,
        pickupAutoFilledFromGps = false,
        userClearedPickup = true,
        intermediateStops = emptyList(),
        activeStopEditIndex = null,
        vehicleTypeFilter = null,
        routeEstimate = null,
        isLoadingRoute = false,
        selectedRideId = null,
        selectedRidePolyline = emptyList(),
        sameLocationError = false,
      )
    }
    startObservingLiveRides(gps.latitude, gps.longitude)
  }

  // --- Pick on Map Mode ---

  fun enterMapPickMode(target: SearchFieldTarget? = null) {
    val state = _uiState.value
    val activeTarget =
      target
        ?: state.searchSheetTarget
        ?: if (state.pickupLocation == null) SearchFieldTarget.PICKUP else SearchFieldTarget.DROP
    val editIdx = if (activeTarget == SearchFieldTarget.VIA_STOP) state.activeStopEditIndex else null

    val seedPoint =
      when (activeTarget) {
        SearchFieldTarget.PICKUP ->
          state.pickupLocation?.let { GeoPointData(it.latitude, it.longitude) }
            ?: state.userGpsLocation
        SearchFieldTarget.DROP ->
          state.dropLocation?.let { GeoPointData(it.latitude, it.longitude) }
            ?: state.userGpsLocation
        SearchFieldTarget.VIA_STOP ->
          editIdx
            ?.let { state.intermediateStops.getOrNull(it) }
            ?.let { GeoPointData(it.latitude, it.longitude) }
            ?: state.pickupLocation?.let { GeoPointData(it.latitude, it.longitude) }
            ?: state.userGpsLocation
      }

    _uiState.update {
      it.copy(
        searchSheetTarget = null,
        mapPickTarget = activeTarget,
        activeStopEditIndex = editIdx,
        mapPickerCenter = seedPoint,
        mapPickerResolvedPlace = null,
      )
    }
    onMapCenterChanged(seedPoint.latitude, seedPoint.longitude)
  }

  fun cancelMapPickMode() {
    reverseGeocodeJob?.cancel()
    _uiState.update {
      it.copy(
        mapPickTarget = null,
        activeStopEditIndex = null,
        mapPickerResolvedPlace = null,
        isReverseGeocoding = false,
      )
    }
  }

  fun onMapCenterChanged(latitude: Double, longitude: Double) {
    if (_uiState.value.mapPickTarget == null) return
    _uiState.update { it.copy(mapPickerCenter = GeoPointData(latitude, longitude)) }
    reverseGeocodeJob?.cancel()
    reverseGeocodeJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isReverseGeocoding = true) }
        delay(280L)
        val place = geocodingGateway.reverseGeocode(latitude, longitude)
        _uiState.update {
          it.copy(
            mapPickerResolvedPlace = place,
            isReverseGeocoding = false,
          )
        }
      }
  }

  fun confirmMapPickedLocation() {
    val target = _uiState.value.mapPickTarget ?: return
    val center = _uiState.value.mapPickerCenter
    val resolved =
      _uiState.value.mapPickerResolvedPlace
        ?: PlaceLocation(
          id = "pin_${center.latitude}_${center.longitude}",
          name = "Pin (%.4f, %.4f)".format(center.latitude, center.longitude),
          nameHindi = "पिन (%.4f, %.4f)".format(center.latitude, center.longitude),
          locality = "Map Pin",
          district = _uiState.value.detectedCityDistrict,
          latitude = center.latitude,
          longitude = center.longitude,
        )
    setPlaceForTarget(target, resolved)
    _uiState.update {
      it.copy(
        mapPickTarget = null,
        mapPickerResolvedPlace = null,
        isReverseGeocoding = false,
      )
    }
  }

  private fun recomputeRouteIfReady() {
    routeJob?.cancel()
    val state = _uiState.value
    val pickup = state.pickupLocation
    val drop = state.dropLocation
    val stops = state.intermediateStops
    if (pickup == null || drop == null) {
      _uiState.update { it.copy(routeEstimate = null, isLoadingRoute = false, sameLocationError = false) }
      return
    }

    val straightKm =
      RideMatcherAlgorithm.haversineKm(
        pickup.latitude,
        pickup.longitude,
        drop.latitude,
        drop.longitude,
      )
    if (stops.isEmpty() && straightKm < 0.1) {
      _uiState.update {
        it.copy(
          routeEstimate = null,
          isLoadingRoute = false,
          sameLocationError = true,
        )
      }
      return
    }

    _uiState.update { it.copy(sameLocationError = false) }
    routeJob =
      viewModelScope.launch {
        _uiState.update { it.copy(isLoadingRoute = true) }
        val estimate = routingGateway.fetchDrivingRoute(pickup, drop, stops)
        _uiState.update {
          it.copy(
            routeEstimate = estimate,
            isLoadingRoute = false,
          )
        }
      }
  }

  fun openBookingDialog(ride: RidePost, currentUserId: String = "") {
    if (currentUserId.isNotBlank() && ride.driverUserId == currentUserId) {
      return
    }
    if (ride.availableSeats > 0) {
      _uiState.update {
        it.copy(
          bookingDialogRide = ride,
          bookingSoldOutError = null,
          isBookingInProgress = false,
        )
      }
    }
  }

  fun dismissBookingDialog() {
    if (_uiState.value.isBookingInProgress) return
    _uiState.update { it.copy(bookingDialogRide = null, bookingSoldOutError = null) }
  }

  fun clearBookingSoldOutError() {
    _uiState.update { it.copy(bookingSoldOutError = null) }
  }

  fun confirmSeatBookingAsync(
    ride: RidePost,
    riderPhone: String,
    riderName: String,
    seatCount: Int,
    pickupNote: String,
    pickupLocation: PlaceLocation? = null,
    phoneVerifiedViaHint: Boolean? = null,
    currentUserId: String = "",
    isOnline: Boolean = true,
    onSuccess: (UserBookingDoc) -> Unit,
    onError: (String) -> Unit,
  ) {
    if (_uiState.value.isBookingInProgress) return
    val copy = localizedCopy(_uiState.value.selectedLanguage)
    if (!isOnline) {
      val msg = copy.bookingOfflineError
      _uiState.update { it.copy(bookingSoldOutError = msg) }
      onError(msg)
      return
    }
    if (currentUserId.isNotBlank() && ride.driverUserId == currentUserId) {
      val msg = copy.ownRideBookingBlockedError
      _uiState.update { it.copy(bookingSoldOutError = msg) }
      onError(msg)
      return
    }
    val liveRide = _uiState.value.allRides.firstOrNull { it.id == ride.id }
    val effectiveRide = liveRide ?: ride
    if (liveRide == null && _uiState.value.allRides.isNotEmpty() && _uiState.value.bookingDialogRide?.id == ride.id) {
      val msg = copy.bookingRideUnavailableAlert
      _uiState.update { it.copy(bookingSoldOutError = msg) }
      onError(msg)
      return
    }
    if (seatCount <= 0 || seatCount > effectiveRide.availableSeats) {
      val msg = copy.bookingSoldOutAlert
      _uiState.update { it.copy(bookingSoldOutError = msg) }
      onError(msg)
      return
    }
    val cleanPhone = RideRepository.normalizeIndianPhoneE164(riderPhone)
    if (!RideRepository.isValidE164Phone(cleanPhone)) {
      val msg = copy.bookingPhoneMissingError
      _uiState.update { it.copy(bookingSoldOutError = msg) }
      onError(msg)
      return
    }
    val gateway = rideGateway ?: run {
      onError(copy.bookingGenericError)
      return
    }
    val preTxAvailableSeats = liveRide?.availableSeats
    lastObservedRiderPhone = cleanPhone
    if (riderName.isNotBlank()) lastObservedRiderName = riderName.trim()
    if (currentUserId.isNotBlank()) lastObservedRiderUid = currentUserId.trim()
    val deadlineMs = clockMs() + DriverRideUtils.DRIVER_ACCEPT_TIMEOUT_MS
    val effectivePickup = pickupLocation ?: _uiState.value.pickupLocation
    val effectiveDrop = _uiState.value.dropLocation

    _uiState.update {
      it.copy(
        isBookingInProgress = true,
        bookingSoldOutError = null,
        autoReassignNotice = null,
      )
    }
    viewModelScope.launch {
      val result =
        gateway.bookSeatTransaction(
          ride = effectiveRide,
          riderPhone = cleanPhone,
          riderName = riderName,
          seatsRequested = seatCount,
          pickupNote = pickupNote,
          pickupLocation = effectivePickup,
          phoneVerifiedViaHint = phoneVerifiedViaHint,
          dropLocation = effectiveDrop,
          acceptDeadlineMs = deadlineMs,
          reassignAttempt = 0,
          reassignedFromDriverName = "",
        )
      result
        .onSuccess { confirmed ->
          val currentSnapshot = _uiState.value
          reassignContextByBookingId[confirmed.bookingId] =
            ReassignContext(
              attemptedRideIds = setOf(effectiveRide.id),
              seatsRequested = seatCount,
              pickupNote = pickupNote,
              pickupLocation = effectivePickup,
              dropLocation = effectiveDrop,
              riderPhone = cleanPhone,
              riderName = riderName,
              phoneVerifiedViaHint = phoneVerifiedViaHint,
              currentUserId = currentUserId.ifBlank { confirmed.passengerUserId },
              attemptCount = 0,
              vehicleTypeFilter = currentSnapshot.vehicleTypeFilter,
              userGpsLocation = currentSnapshot.userGpsLocation,
            )
          _uiState.update { state ->
            val nextBookings =
              listOf(confirmed) + state.myBookings.filterNot { it.bookingId == confirmed.bookingId }
            previousBookingsById = nextBookings.associateBy { it.bookingId }
            val updatedRides =
              state.allRides.map { existing ->
                if (existing.id == effectiveRide.id &&
                  (preTxAvailableSeats == null || existing.availableSeats == preTxAvailableSeats)
                ) {
                  existing.copy(
                    availableSeats = (existing.availableSeats - confirmed.seatsBooked).coerceAtLeast(0)
                  )
                } else {
                  existing
                }
              }
            state.copy(
              isBookingInProgress = false,
              bookingDialogRide = null,
              bookingSoldOutError = null,
              allRides = updatedRides,
              myBookings = nextBookings,
              bookedSeatsByRideId = computeActiveBookedSeats(nextBookings),
            )
          }
          scheduleRiderAcceptTimers(_uiState.value.myBookings)
          onSuccess(confirmed)
        }
        .onFailure { error ->
          val latestCopy = localizedCopy(_uiState.value.selectedLanguage)
          val msg = mapBookingError(error, latestCopy)
          _uiState.update {
            it.copy(
              isBookingInProgress = false,
              bookingSoldOutError = msg,
            )
          }
          onError(msg)
        }
    }
  }

  fun cancelBookingAsync(
    booking: UserBookingDoc,
    riderPhone: String,
    isOnline: Boolean = true,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) {
    if (_uiState.value.cancellingBookingId != null) return
    val copy = localizedCopy(_uiState.value.selectedLanguage)
    if (!isOnline) {
      onError(copy.bookingOfflineError)
      return
    }
    val cleanPhone = RideRepository.normalizeIndianPhoneE164(riderPhone)
    if (!RideRepository.isValidE164Phone(cleanPhone)) {
      onError(copy.bookingPhoneMissingError)
      return
    }
    val gateway = rideGateway ?: return
    val preTxAvailableSeats = _uiState.value.allRides.firstOrNull { it.id == booking.rideId }?.availableSeats
    manuallyCancelledBookingIds.add(booking.bookingId)
    _uiState.update { it.copy(cancellingBookingId = booking.bookingId) }
    viewModelScope.launch {
      val result = gateway.cancelSeatTransaction(booking = booking, riderPhone = cleanPhone)
      result
        .onSuccess {
          _uiState.update { state ->
            val updatedList =
              state.myBookings.map {
                if (it.bookingId == booking.bookingId) it.copy(status = "cancelled") else it
              }
            previousBookingsById = updatedList.associateBy { it.bookingId }
            val restoredRides =
              state.allRides.map { existing ->
                if (existing.id == booking.rideId &&
                  (preTxAvailableSeats == null || existing.availableSeats == preTxAvailableSeats)
                ) {
                  existing.copy(
                    availableSeats =
                      (existing.availableSeats + booking.seatsBooked).coerceAtMost(existing.totalSeats)
                  )
                } else {
                  existing
                }
              }
            state.copy(
              allRides = restoredRides,
              myBookings = updatedList,
              bookedSeatsByRideId = computeActiveBookedSeats(updatedList),
              cancellingBookingId = null,
            )
          }
          scheduleRiderAcceptTimers(_uiState.value.myBookings)
          onSuccess()
        }
        .onFailure { error ->
          manuallyCancelledBookingIds.remove(booking.bookingId)
          _uiState.update { it.copy(cancellingBookingId = null) }
          onError(mapBookingError(error, localizedCopy(_uiState.value.selectedLanguage)))
        }
    }
  }

  private fun scheduleRiderAcceptTimers(bookings: List<UserBookingDoc>) {
    bookingTimerJob?.cancel()
    if (!autoReassignEnabled || rideGateway == null) return

    val earliestPending =
      bookings
        .filter { booking ->
          booking.resolvedStatus() == BookingStatus.CONFIRMED &&
            booking.effectiveAcceptDeadlineMs() > 0L &&
            booking.bookingId !in manuallyCancelledBookingIds &&
            booking.bookingId !in inFlightAutoCancelIds &&
            booking.bookingId !in handledExpiredOrDeclinedIds
        }
        .minByOrNull { it.effectiveAcceptDeadlineMs() }
        ?: return

    val deadlineMs = earliestPending.effectiveAcceptDeadlineMs()
    bookingTimerJob =
      viewModelScope.launch {
        val waitMs = (deadlineMs - clockMs()).coerceAtLeast(0L)
        if (waitMs > 0L) {
          delay(waitMs)
        }
        // Protect virtual-clock tests where coroutine delay completes without real clock advancing.
        if (clockMs() + 150L < deadlineMs) return@launch

        val latest =
          _uiState.value.myBookings.firstOrNull { it.bookingId == earliestPending.bookingId }
            ?: return@launch
        if (latest.resolvedStatus() != BookingStatus.CONFIRMED) return@launch
        if (latest.bookingId in manuallyCancelledBookingIds) return@launch

        performAutoReassign(oldBooking = latest, cancelOldBookingFirst = true)
      }
  }

  private suspend fun performAutoReassign(
    oldBooking: UserBookingDoc,
    cancelOldBookingFirst: Boolean,
  ) {
    val gateway = rideGateway ?: return
    if (oldBooking.bookingId in manuallyCancelledBookingIds) return
    if (!handledExpiredOrDeclinedIds.add(oldBooking.bookingId)) return

    val currentState = _uiState.value
    val ctx = reassignContextByBookingId[oldBooking.bookingId]
    val attempted = ((ctx?.attemptedRideIds ?: emptySet()) + oldBooking.rideId).toMutableSet()
    val nextAttempt = maxOf(ctx?.attemptCount ?: 0, oldBooking.reassignAttempt) + 1
    val rawPhone = ctx?.riderPhone?.takeIf { it.isNotBlank() } ?: lastObservedRiderPhone
    val cleanPhone = RideRepository.normalizeIndianPhoneE164(rawPhone)
    val riderName =
      ctx?.riderName?.takeIf { it.isNotBlank() }
        ?: lastObservedRiderName.ifBlank { "DesiRide Passenger" }
    val currentUid =
      ctx?.currentUserId?.takeIf { it.isNotBlank() }
        ?: oldBooking.passengerUserId.ifBlank { lastObservedRiderUid }
    val pickupLoc =
      ctx?.pickupLocation ?: oldBooking.toPickupPlaceOrNull() ?: currentState.pickupLocation
    val dropLoc =
      ctx?.dropLocation
        ?: oldBooking.dropGeoPoint()?.let { pt ->
          val lbl = oldBooking.dropLabel.ifBlank { oldBooking.toName }
          PlaceLocation(
            id = "booking_drop_${oldBooking.bookingId}",
            name = lbl,
            nameHindi = lbl,
            latitude = pt.latitude,
            longitude = pt.longitude,
          )
        }
        ?: currentState.dropLocation
    val pickupNote = ctx?.pickupNote ?: oldBooking.pickupNote
    val seatsReq = (ctx?.seatsRequested ?: oldBooking.seatsBooked).coerceAtLeast(1)
    val verifiedHint = ctx?.phoneVerifiedViaHint ?: oldBooking.phoneVerifiedViaHint
    val vehicleFilter = ctx?.vehicleTypeFilter ?: currentState.vehicleTypeFilter
    val gpsRef = ctx?.userGpsLocation ?: currentState.userGpsLocation

    if (!RideRepository.isValidE164Phone(cleanPhone)) {
      return
    }

    _uiState.update { it.copy(isAutoReassigning = true) }

    if (cancelOldBookingFirst) {
      inFlightAutoCancelIds.add(oldBooking.bookingId)
      val cancelRes =
        try {
          gateway.cancelSeatTransaction(oldBooking, cleanPhone)
        } finally {
          inFlightAutoCancelIds.remove(oldBooking.bookingId)
        }
      if (cancelRes.isFailure) {
        val latest =
          _uiState.value.myBookings.firstOrNull { it.bookingId == oldBooking.bookingId }
        val latestStatus = latest?.resolvedStatus()
        if (latestStatus != BookingStatus.CANCELLED) {
          // Driver likely accepted right as the timer expired — abort reassignment cleanly.
          _uiState.update { it.copy(isAutoReassigning = false) }
          return
        }
      } else {
        _uiState.update { state ->
          val updated =
            state.myBookings.map { item ->
              if (item.bookingId == oldBooking.bookingId) item.copy(status = BookingStatus.CANCELLED.value)
              else item
            }
          previousBookingsById = updated.associateBy { it.bookingId }
          val restoredRides =
            state.allRides.map { r ->
              if (r.id == oldBooking.rideId) {
                r.copy(availableSeats = (r.availableSeats + oldBooking.seatsBooked).coerceAtMost(r.totalSeats))
              } else {
                r
              }
            }
          state.copy(
            allRides = restoredRides,
            myBookings = updated,
            bookedSeatsByRideId = computeActiveBookedSeats(updated),
          )
        }
      }
    }

    if (nextAttempt > DriverRideUtils.MAX_AUTO_REASSIGN_ATTEMPTS) {
      _uiState.update { s ->
        s.copy(
          isAutoReassigning = false,
          autoReassignNotice =
            AutoReassignNotice.Exhausted(
              previousDriverName = oldBooking.driverName,
              reasonExhaustedAttempts = true,
            ),
          autoReassignEventId = s.autoReassignEventId + 1,
        )
      }
      scheduleRiderAcceptTimers(_uiState.value.myBookings)
      return
    }

    repeat(3) {
      val snapshot = _uiState.value
      val selection =
        SmartMatchEngine.selectNextBestReassignCandidate(
          allActiveRides = snapshot.allRides,
          excludedRideIds = attempted,
          riderPickup = pickupLoc,
          riderDrop = dropLoc,
          riderReferencePoint = gpsRef,
          seatsRequested = seatsReq,
          vehicleTypeFilter = vehicleFilter,
          currentUserId = currentUid,
          language = snapshot.selectedLanguage,
          nowMs = clockMs(),
        )
      val candidateMatch = selection.nextCandidate
      if (candidateMatch == null) {
        _uiState.update { s ->
          s.copy(
            isAutoReassigning = false,
            autoReassignNotice =
              AutoReassignNotice.Exhausted(
                previousDriverName = oldBooking.driverName,
                reasonExhaustedAttempts = false,
              ),
            autoReassignEventId = s.autoReassignEventId + 1,
          )
        }
        scheduleRiderAcceptTimers(_uiState.value.myBookings)
        return
      }

      val candidateRide = candidateMatch.ride
      attempted.add(candidateRide.id)
      val nextDeadlineMs = clockMs() + DriverRideUtils.DRIVER_ACCEPT_TIMEOUT_MS
      val bookRes =
        gateway.bookSeatTransaction(
          ride = candidateRide,
          riderPhone = cleanPhone,
          riderName = riderName,
          seatsRequested = seatsReq,
          pickupNote = pickupNote,
          pickupLocation = pickupLoc,
          phoneVerifiedViaHint = verifiedHint,
          dropLocation = dropLoc,
          acceptDeadlineMs = nextDeadlineMs,
          reassignAttempt = nextAttempt,
          reassignedFromDriverName = oldBooking.driverName,
        )
      val newBooking = bookRes.getOrNull()
      if (newBooking != null) {
        reassignContextByBookingId[newBooking.bookingId] =
          ReassignContext(
            attemptedRideIds = attempted.toSet(),
            seatsRequested = seatsReq,
            pickupNote = pickupNote,
            pickupLocation = pickupLoc,
            dropLocation = dropLoc,
            riderPhone = cleanPhone,
            riderName = riderName,
            phoneVerifiedViaHint = verifiedHint,
            currentUserId = currentUid.ifBlank { newBooking.passengerUserId },
            attemptCount = nextAttempt,
            vehicleTypeFilter = vehicleFilter,
            userGpsLocation = gpsRef,
          )
        _uiState.update { s ->
          val nextBookings =
            listOf(newBooking) + s.myBookings.filterNot { it.bookingId == newBooking.bookingId }
          previousBookingsById = nextBookings.associateBy { it.bookingId }
          val updatedRides =
            s.allRides.map { existing ->
              if (existing.id == candidateRide.id) {
                existing.copy(
                  availableSeats = (existing.availableSeats - newBooking.seatsBooked).coerceAtLeast(0)
                )
              } else {
                existing
              }
            }
          s.copy(
            isAutoReassigning = false,
            allRides = updatedRides,
            myBookings = nextBookings,
            bookedSeatsByRideId = computeActiveBookedSeats(nextBookings),
            autoReassignNotice =
              AutoReassignNotice.Reassigned(
                previousDriverName = oldBooking.driverName,
                newDriverName = newBooking.driverName,
                boardingPin = newBooking.boardingPin,
                isFallbackMatch = selection.isFallbackMatch,
                attemptNumber = nextAttempt,
              ),
            autoReassignEventId = s.autoReassignEventId + 1,
          )
        }
        scheduleRiderAcceptTimers(_uiState.value.myBookings)
        return
      }
      val err = bookRes.exceptionOrNull()
      if (err !is RideSoldOutException && err !is SelfBookingNotAllowedException) {
        _uiState.update { s ->
          s.copy(
            isAutoReassigning = false,
            autoReassignNotice =
              AutoReassignNotice.Exhausted(
                previousDriverName = oldBooking.driverName,
                reasonExhaustedAttempts = false,
              ),
            autoReassignEventId = s.autoReassignEventId + 1,
          )
        }
        scheduleRiderAcceptTimers(_uiState.value.myBookings)
        return
      }
    }

    _uiState.update { s ->
      s.copy(
        isAutoReassigning = false,
        autoReassignNotice =
          AutoReassignNotice.Exhausted(
            previousDriverName = oldBooking.driverName,
            reasonExhaustedAttempts = false,
          ),
        autoReassignEventId = s.autoReassignEventId + 1,
      )
    }
    scheduleRiderAcceptTimers(_uiState.value.myBookings)
  }

  private fun mapBookingError(
    error: Throwable,
    copy: com.example.ui.state.LocalizedCopy,
  ): String {
    val fsError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    return when {
      error is RideSoldOutException -> copy.bookingSoldOutAlert
      error is SelfBookingNotAllowedException -> copy.ownRideBookingBlockedError
      error is InvalidBookingDataException -> {
        if (error.message?.contains("mobile", ignoreCase = true) == true) {
          copy.bookingPhoneMissingError
        } else {
          copy.bookingRideUnavailableAlert
        }
      }
      error is BookingNotCancellableException -> copy.bookingNotCancellableError
      fsError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
        copy.bookingPermissionDeniedError
      fsError?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
        fsError?.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
        copy.bookingServerUnavailableError
      fsError?.code == FirebaseFirestoreException.Code.ABORTED ||
        fsError?.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
        copy.bookingSoldOutAlert
      else -> copy.bookingGenericError
    }
  }

  fun confirmSeatBooking(rideId: String, seatCount: Int): RidePost? {
    var updatedRide: RidePost? = null
    _uiState.update { state ->
      val updatedList =
        state.allRides.map { ride ->
          if (ride.id == rideId && seatCount in 1..ride.availableSeats) {
            val next = ride.copy(availableSeats = ride.availableSeats - seatCount)
            updatedRide = next
            next
          } else {
            ride
          }
        }
      val previousSeats = state.bookedSeatsByRideId[rideId] ?: 0
      val nextBookedMap =
        if (updatedRide != null) {
          state.bookedSeatsByRideId + (rideId to (previousSeats + seatCount))
        } else {
          state.bookedSeatsByRideId
        }
      state.copy(
        allRides = updatedList,
        bookedSeatsByRideId = nextBookedMap,
        bookingDialogRide = null,
      )
    }
    return updatedRide
  }

  fun saveFavoritePlace(place: PlaceLocation) {
    var nextPlaces: List<PlaceLocation> = emptyList()
    _uiState.update { state ->
      val existing =
        state.savedPlaces.filter {
          it.id != place.id && !it.name.equals(place.name, ignoreCase = true)
        }
      nextPlaces = (listOf(place) + existing).take(12)
      state.copy(savedPlaces = nextPlaces)
    }
    notificationPreferencesStore?.let { store ->
      viewModelScope.launch { store.setSavedPlaces(nextPlaces) }
    }
  }

  fun toggleFavoritePlace(place: PlaceLocation) {
    val alreadySaved =
      _uiState.value.savedPlaces.any {
        it.id == place.id || it.name.equals(place.name, ignoreCase = true)
      }
    if (alreadySaved) {
      val matchingId =
        _uiState.value.savedPlaces.firstOrNull {
          it.id == place.id || it.name.equals(place.name, ignoreCase = true)
        }?.id ?: place.id
      removeFavoritePlace(matchingId)
    } else {
      saveFavoritePlace(place)
    }
  }

  fun removeFavoritePlace(placeId: String) {
    var nextPlaces: List<PlaceLocation> = emptyList()
    _uiState.update { state ->
      nextPlaces = state.savedPlaces.filter { it.id != placeId }
      state.copy(savedPlaces = nextPlaces)
    }
    notificationPreferencesStore?.let { store ->
      viewModelScope.launch { store.setSavedPlaces(nextPlaces) }
    }
  }

  private fun computeActiveBookedSeats(bookings: List<UserBookingDoc>): Map<String, Int> =
    bookings
      .filter {
        it.status == "confirmed" || it.status == "accepted" || it.status == "onboard"
      }
      .groupBy { it.rideId }
      .mapValues { (_, list) -> list.sumOf { it.seatsBooked } }

  fun toggleTheme() {
    val next = !_uiState.value.isDarkTheme
    _uiState.update { it.copy(isDarkTheme = next) }
    notificationPreferencesStore?.let { store ->
      viewModelScope.launch { store.setDarkTheme(next) }
    }
  }

  fun setAlertsEnabled(enabled: Boolean) {
    _uiState.update { it.copy(notificationPrefs = it.notificationPrefs.copy(alertsEnabled = enabled)) }
    notificationPreferencesStore?.let { store ->
      viewModelScope.launch { store.setAlertsEnabled(enabled) }
    }
  }

  fun setSoundEnabled(enabled: Boolean) {
    _uiState.update { it.copy(notificationPrefs = it.notificationPrefs.copy(soundEnabled = enabled)) }
    notificationPreferencesStore?.let { store ->
      viewModelScope.launch { store.setSoundEnabled(enabled) }
    }
  }

  fun setVibrationEnabled(enabled: Boolean) {
    _uiState.update { it.copy(notificationPrefs = it.notificationPrefs.copy(vibrationEnabled = enabled)) }
    notificationPreferencesStore?.let { store ->
      viewModelScope.launch { store.setVibrationEnabled(enabled) }
    }
  }

  fun setDriverUpiId(upiId: String) {
    val clean = upiId.trim()
    _uiState.update { it.copy(driverUpiId = clean.ifBlank { null }) }
    notificationPreferencesStore?.let { store ->
      viewModelScope.launch { store.setDriverUpiId(clean) }
    }
  }

  fun addEmergencyContact(phone: String) {
    val trimmed = phone.trim()
    val digitCount = trimmed.count { it.isDigit() }
    if (digitCount >= 3 && trimmed.length in 3..20) {
      var updated: List<String>? = null
      _uiState.update { state ->
        if (trimmed in state.emergencyContacts) state
        else {
          val next = state.emergencyContacts + trimmed
          updated = next
          state.copy(emergencyContacts = next)
        }
      }
      updated?.let { next ->
        notificationPreferencesStore?.let { store ->
          viewModelScope.launch { store.setEmergencyContacts(next) }
        }
      }
    }
  }

  fun removeEmergencyContact(phone: String) {
    val next = _uiState.value.emergencyContacts.filter { it != phone }
    _uiState.update { state -> state.copy(emergencyContacts = next) }
    notificationPreferencesStore?.let { store ->
      viewModelScope.launch { store.setEmergencyContacts(next) }
    }
  }

  fun selectBookingMode(mode: RiderBookingMode) {
    _uiState.update { it.copy(bookingMode = mode, rideRequestError = null) }
  }

  fun setDispatchVehiclePreference(pref: VehiclePreference) {
    val maxSeats = pref.toVehicleTypeOrNull()?.let { com.example.data.model.DriverRideUtils.maxSeatsForVehicle(it) } ?: 6
    _uiState.update { state ->
      state.copy(
        dispatchVehiclePreference = pref,
        dispatchSeats = state.dispatchSeats.coerceIn(1, maxSeats),
      )
    }
  }

  fun setDispatchSeats(seats: Int) {
    val maxSeats =
      _uiState.value.dispatchVehiclePreference.toVehicleTypeOrNull()?.let {
        com.example.data.model.DriverRideUtils.maxSeatsForVehicle(it)
      } ?: 6
    _uiState.update { it.copy(dispatchSeats = seats.coerceIn(1, maxSeats)) }
  }

  fun setDispatchPickupNote(note: String) {
    _uiState.update { it.copy(dispatchPickupNote = note.take(120)) }
  }

  fun clearRideRequestError() {
    _uiState.update { it.copy(rideRequestError = null) }
  }

  fun startObservingMyRideRequest(
    riderUserId: String,
    riderPhone: String,
    forceRestart: Boolean = false,
  ) {
    val gateway = rideRequestGateway ?: return
    val cleanUid = riderUserId.trim()
    val cleanPhone = riderPhone.trim()
    if (cleanUid.isBlank() || cleanPhone.isBlank()) return
    lastRequestRiderUid = cleanUid
    lastRequestRiderPhone = cleanPhone
    if (!isForegroundActive) return
    val key = "$cleanUid|$cleanPhone"
    if (!forceRestart && lastRideRequestKey == key && myRideRequestJob?.isActive == true) {
      return
    }
    lastRideRequestKey = key
    myRideRequestJob?.cancel()
    myRideRequestJob =
      viewModelScope.launch {
        gateway
          .observeActiveRiderRequest(cleanUid)
          .catch { error ->
            val fsError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
          }
          .collect { req ->
            if (req != null && req.resolvedStatus() == RideRequestStatus.ACCEPTED) {
              val pin = dispatchPinStore?.getPin(req.requestId)
              if (pin != null && syncedAcceptedRequestIds.add(req.requestId)) {
                gateway
                  .syncAcceptedRequestToUserBooking(
                    request = req,
                    riderPhone = cleanPhone,
                    boardingPin = pin,
                  )
                  .onSuccess { confirmed ->
                    _uiState.update { state ->
                      val nextBookings =
                        listOf(confirmed) + state.myBookings.filterNot { it.bookingId == confirmed.bookingId }
                      state.copy(
                        activeRideRequest = null,
                        myBookings = nextBookings,
                        bookedSeatsByRideId = computeActiveBookedSeats(nextBookings),
                        activeTab = MainTab.BOOKINGS,
                        acceptedDispatchEventId = state.acceptedDispatchEventId + 1,
                        rideRequestError = null,
                      )
                    }
                  }
                  .onFailure {
                    syncedAcceptedRequestIds.remove(req.requestId)
                  }
              } else {
                _uiState.update { it.copy(activeRideRequest = null) }
              }
            } else {
              _uiState.update { it.copy(activeRideRequest = req) }
            }
          }
      }
  }

  fun sendInstantRideRequest(
    riderPhone: String,
    riderName: String,
    phoneVerifiedViaHint: Boolean? = null,
    onError: (String) -> Unit = {},
  ) {
    val state = _uiState.value
    val copy = localizedCopy(state.selectedLanguage)
    if (state.isSendingRideRequest) return
    val pickup = state.pickupLocation
    val drop = state.dropLocation
    if (pickup == null || drop == null || state.sameLocationError) {
      val msg = copy.requestNeedRouteHint
      _uiState.update { it.copy(rideRequestError = msg) }
      onError(msg)
      return
    }
    val gateway = rideRequestGateway ?: run {
      onError(copy.bookingGenericError)
      return
    }
    val distKm =
      state.routeEstimate?.distanceKm
        ?: RideMatcherAlgorithm.haversineKm(
          pickup.latitude,
          pickup.longitude,
          drop.latitude,
          drop.longitude,
        ).coerceAtLeast(0.5)
    val durationMins =
      state.routeEstimate?.durationMinutes
        ?: com.example.data.model.DriverRideUtils.estimateEtaMinutes(
          distKm,
          state.dispatchVehiclePreference.toVehicleTypeOrNull() ?: VehicleType.AUTO,
        )
    val fareVehicle = state.dispatchVehiclePreference.toVehicleTypeOrNull() ?: VehicleType.AUTO
    val unitFare = com.example.data.model.DriverRideUtils.suggestedPerSeatFare(fareVehicle, distKm)
    val totalFare = (unitFare * state.dispatchSeats).coerceAtLeast(10)

    _uiState.update { it.copy(isSendingRideRequest = true, rideRequestError = null) }
    viewModelScope.launch {
      gateway
        .createRideRequest(
          RideRequestDraft(
            passengerPhone = riderPhone,
            passengerName = riderName,
            pickup = pickup,
            drop = drop,
            pickupNote = state.dispatchPickupNote,
            vehiclePreference = state.dispatchVehiclePreference,
            seatsRequested = state.dispatchSeats,
            distanceKm = distKm,
            durationMins = durationMins,
            estimatedFare = totalFare,
            phoneVerifiedViaHint = phoneVerifiedViaHint,
          )
        )
        .onSuccess { created ->
          _uiState.update {
            it.copy(
              isSendingRideRequest = false,
              activeRideRequest = created,
              rideRequestError = null,
            )
          }
        }
        .onFailure { error ->
          val msg = error.localizedMessage?.takeIf { it.isNotBlank() } ?: copy.bookingGenericError
          _uiState.update { it.copy(isSendingRideRequest = false, rideRequestError = msg) }
          onError(msg)
        }
    }
  }

  fun cancelActiveRideRequest(
    onCancelled: () -> Unit = {},
    onError: (String) -> Unit = {},
  ) {
    val active = _uiState.value.activeRideRequest ?: return
    val gateway = rideRequestGateway ?: return
    viewModelScope.launch {
      gateway
        .cancelRideRequest(active.requestId)
        .onSuccess {
          _uiState.update { it.copy(activeRideRequest = null, rideRequestError = null) }
          onCancelled()
        }
        .onFailure {
          val msg = localizedCopy(_uiState.value.selectedLanguage).bookingGenericError
          onError(msg)
        }
    }
  }

  override fun onCleared() {
    liveRidesJob?.cancel()
    onlineDriversJob?.cancel()
    myBookingsJob?.cancel()
    bookingTimerJob?.cancel()
    myRideRequestJob?.cancel()
    rideTrackingJobs.values.forEach { it.cancel() }
    rideTrackingJobs.clear()
    super.onCleared()
  }

  companion object {
    fun factory(context: Context): androidx.lifecycle.ViewModelProvider.Factory {
      val appContext = context.applicationContext
      return object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          val pinStore = PendingDispatchPinStore(appContext)
          return MainViewModel(
            rideGateway = com.example.data.repository.RideRepository(appContext),
            rideRequestGateway = RideRequestRepository(appContext, pinStore),
            presenceGateway = com.example.data.repository.DriverPresenceRepository(appContext),
            dispatchPinStore = pinStore,
            notificationPreferencesStore = DataStoreNotificationPreferencesStore(appContext),
            freshLocationFetcher = { ctx, forceFresh ->
              LocationHelper.fetchCurrentLocationResult(ctx, forceFresh = forceFresh)
            },
            progressiveLocationFlow = { ctx, forceFresh ->
              LocationHelper.fetchCurrentLocationFlow(ctx, forceFresh = forceFresh)
            },
          ) as T
        }
      }
    }
  }
}

fun defaultSavedPlaces(): List<PlaceLocation> =
  listOf(
    PlaceLocation(
      id = "saved_home",
      name = "Home",
      nameHindi = "घर (Home)",
      locality = "Madhubani Town",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.3537,
      longitude = 86.0717,
    ),
    PlaceLocation(
      id = "saved_station",
      name = "Railway Station",
      nameHindi = "रेलवे स्टेशन",
      locality = "Madhubani Junction",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.3580,
      longitude = 86.0790,
    ),
    PlaceLocation(
      id = "saved_market",
      name = "Local Market Hub",
      nameHindi = "मुख्य बाज़ार चौक",
      locality = "Station Road Market",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.3510,
      longitude = 86.0680,
    ),
    PlaceLocation(
      id = "saved_work",
      name = "Office / Workplace",
      nameHindi = "कार्यालय / दुकान",
      locality = "Town Commercial Area",
      district = "Madhubani",
      state = "Bihar",
      latitude = 26.3600,
      longitude = 86.0750,
    ),
  )
