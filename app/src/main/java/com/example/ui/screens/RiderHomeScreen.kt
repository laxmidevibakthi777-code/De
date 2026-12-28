package com.example.ui.screens

import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.util.LocationSettingsCheckResult
import kotlinx.coroutines.launch
import com.example.data.model.AppLanguage
import com.example.data.model.PlaceLocation
import com.example.data.model.RidePost
import com.example.data.model.SearchFieldTarget
import com.example.data.model.VehicleType
import com.example.ui.components.BestMatchRideCard
import com.example.ui.components.FloatingRiderTopBar
import com.example.ui.components.LocationSearchOverlay
import com.example.ui.components.MapCenterPinConfirmationOverlay
import com.example.ui.components.MapFloatingControls
import com.example.ui.components.OsmdroidMapView
import com.example.ui.components.RideCard
import com.example.ui.components.SearchBarsCard
import com.example.ui.components.SessionProfileDialog
import com.example.ui.components.SuggestedSharedFareCard
import com.example.data.local.RecentRoute
import com.example.ui.components.VehicleFilterChipsRow
import com.example.domain.RideBadgeSet
import com.example.domain.SmartMatchEngine
import com.example.domain.SmartRideBadgeCalculator
import com.example.ui.state.LocalizedCopy
import com.example.ui.viewmodel.DesiRideUiState
import com.example.util.LocationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiderHomeScreen(
  uiState: DesiRideUiState,
  language: AppLanguage,
  copy: LocalizedCopy,
  boundPhoneNumber: String? = null,
  boundFullName: String? = null,
  boundSelfieBase64: String? = null,
  boundCarrierName: String? = null,
  boundRole: String = "rider",
  currentUserId: String = "",
  onToggleLanguage: () -> Unit = {},
  onToggleTheme: () -> Unit = {},
  onSetAlertsEnabled: (Boolean) -> Unit = {},
  onSetSoundEnabled: (Boolean) -> Unit = {},
  onSetVibrationEnabled: (Boolean) -> Unit = {},
  onAddEmergencyContact: (String) -> Unit = {},
  onRemoveEmergencyContact: (String) -> Unit = {},
  onLogoutRebindSim: (() -> Unit)? = null,
  onSwitchGoogleAccount: (() -> Unit)? = null,
  onUpgradeToDriver: (() -> Unit)? = null,
  onSecretAdminTrigger: (() -> Unit)? = null,
  onOpenComplaints: (() -> Unit)? = null,
  onRefreshGpsLocation: (Boolean) -> Unit = {},
  onRecenterMap: () -> Unit = {},
  onOpenSearchSheet: (SearchFieldTarget) -> Unit = {},
  onCloseSearchSheet: () -> Unit = {},
  onSearchQueryChanged: (String) -> Unit = {},
  onRetrySearch: () -> Unit = {},
  onUseTypedSearchPlace: (String) -> Unit = {},
  onSelectSearchPlace: (PlaceLocation) -> Unit = {},
  onUseCurrentGpsForSearch: () -> Unit = {},
  onEnterMapPickMode: (SearchFieldTarget?) -> Unit = {},
  onMapCenterChanged: (Double, Double) -> Unit = { _, _ -> },
  onConfirmMapPin: () -> Unit = {},
  onCancelMapPin: () -> Unit = {},
  onSwapLocations: () -> Unit = {},
  onClearFilters: () -> Unit = {},
  onSelectVehicleFilter: (VehicleType?) -> Unit = {},
  onSelectRideCard: (RidePost) -> Unit = {},
  onClearSelectedRidePreview: () -> Unit = {},
  onRefreshLiveRides: () -> Unit = {},
  onOpenDriverMode: (() -> Unit)? = null,
  onBookClick: (RidePost) -> Unit = {},
  onCallClick: (RidePost) -> Unit = {},
  onToggleSavePlace: (PlaceLocation) -> Unit = {},
  onRemoveSavedPlace: (String) -> Unit = {},
  onApplyRecentRoute: (RecentRoute) -> Unit = {},
  onApplyQuickDestination: (PlaceLocation) -> Unit = {},
  onAddStopClick: () -> Unit = {},
  onEditStopClick: (Int) -> Unit = {},
  onRemoveStopClick: (Int) -> Unit = {},
  onMoveStopClick: (Int, Int) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val scaffoldState = rememberBottomSheetScaffoldState()
  var showProfileDialog by remember { mutableStateOf(false) }
  var pendingUseCurrentGps by remember { mutableStateOf(false) }
  var isApproximateOnly by remember { mutableStateOf(LocationHelper.isApproximateOnly(context)) }
  var promptedHighAccuracyOnce by remember { mutableStateOf(false) }

  val locationSettingsLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
      val shouldApplyToSearch = pendingUseCurrentGps
      pendingUseCurrentGps = false
      if (result.resultCode == Activity.RESULT_OK || LocationHelper.isLocationEnabled(context)) {
        if (shouldApplyToSearch) {
          onUseCurrentGpsForSearch()
        } else {
          onRecenterMap()
        }
      }
    }

  fun fetchWithHighAccuracyPrompt(applyToSearch: Boolean, userInitiated: Boolean) {
    isApproximateOnly = LocationHelper.isApproximateOnly(context)
    if (applyToSearch) {
      onUseCurrentGpsForSearch()
    } else if (userInitiated) {
      onRecenterMap()
    } else {
      onRefreshGpsLocation(true)
    }
    if (!LocationHelper.hasFineLocationPermission(context)) return
    if (!userInitiated && promptedHighAccuracyOnce) return
    promptedHighAccuracyOnce = true
    coroutineScope.launch {
      val check = LocationHelper.checkHighAccuracySettings(context)
      if (check is LocationSettingsCheckResult.ResolutionRequired) {
        pendingUseCurrentGps = applyToSearch
        runCatching { locationSettingsLauncher.launch(check.intentSenderRequest) }
      }
    }
  }

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grantedMap ->
      val anyGranted = grantedMap.values.any { it } || LocationHelper.hasLocationPermission(context)
      val shouldApplyToSearch = pendingUseCurrentGps
      pendingUseCurrentGps = false
      isApproximateOnly = LocationHelper.isApproximateOnly(context)
      if (anyGranted) {
        fetchWithHighAccuracyPrompt(applyToSearch = shouldApplyToSearch, userInitiated = true)
      }
    }

  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    val wasApprox = isApproximateOnly
    val nowApprox = LocationHelper.isApproximateOnly(context)
    isApproximateOnly = nowApprox
    if (LocationHelper.hasLocationPermission(context) &&
      ((wasApprox && !nowApprox) || !uiState.hasRealGpsFix)
    ) {
      fetchWithHighAccuracyPrompt(applyToSearch = false, userInitiated = false)
    }
  }

  LaunchedEffect(Unit) {
    if (LocationHelper.hasLocationPermission(context)) {
      fetchWithHighAccuracyPrompt(applyToSearch = false, userInitiated = false)
    } else if (!Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
      locationPermissionLauncher.launch(LocationHelper.LOCATION_PERMISSIONS)
    }
  }

  val matchedRides = uiState.effectiveDisplayedRides
  val isShowingFallback = uiState.isShowingNearestFallback
  val rideBadges = remember(matchedRides) { SmartRideBadgeCalculator.computeBadges(matchedRides) }
  val riderRefPointForMatch =
    remember(uiState.pickupLocation, uiState.userGpsLocation) {
      uiState.pickupLocation?.let {
        com.example.data.model.GeoPointData(it.latitude, it.longitude)
      } ?: uiState.userGpsLocation
    }
  val smartRankedRides =
    remember(matchedRides, uiState.pickupLocation, uiState.dropLocation, riderRefPointForMatch, language) {
      SmartMatchEngine.rankRides(
        matchedRides = matchedRides,
        riderPickup = uiState.pickupLocation,
        riderDrop = uiState.dropLocation,
        riderReferencePoint = riderRefPointForMatch,
        language = language,
      )
    }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val activeSheetPeekHeight =
      if (uiState.mapPickTarget != null) {
        (maxHeight * 0.16f).coerceIn(64.dp, 88.dp)
      } else {
        (maxHeight * 0.44f).coerceIn(190.dp, 310.dp)
      }

    BottomSheetScaffold(
      scaffoldState = scaffoldState,
      sheetPeekHeight = activeSheetPeekHeight,
      sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
      sheetContainerColor = MaterialTheme.colorScheme.background,
      sheetShadowElevation = 12.dp,
      sheetDragHandle = { BottomSheetDefaults.DragHandle() },
      sheetContent = {
        Box(
          modifier = Modifier.fillMaxWidth(),
          contentAlignment = Alignment.TopCenter,
        ) {
          LazyColumn(
            modifier =
              Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .testTag("rider_rides_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            item(key = "pickup_drop_search_card") {
              SearchBarsCard(
                pickupLocation = uiState.pickupLocation,
                dropLocation = uiState.dropLocation,
                intermediateStops = uiState.intermediateStops,
                language = language,
                copy = copy,
                onOpenPickupSearch = { onOpenSearchSheet(SearchFieldTarget.PICKUP) },
                onOpenDropSearch = { onOpenSearchSheet(SearchFieldTarget.DROP) },
                onAddStopClick = onAddStopClick,
                onEditStopClick = onEditStopClick,
                onRemoveStopClick = onRemoveStopClick,
                onMoveStopClick = onMoveStopClick,
                onSwapLocations = onSwapLocations,
                onClearFilters = onClearFilters,
              )
            }

            if (uiState.dropLocation == null && uiState.savedPlaces.isNotEmpty()) {
              item(key = "quick_places_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = copy.quickPlacesTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp),
                  )
                  LazyRow(
                    modifier = Modifier.fillMaxWidth().testTag("quick_places_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                  ) {
                    items(items = uiState.savedPlaces, key = { it.id }) { place ->
                      val icon =
                        when {
                          place.id.contains("home", ignoreCase = true) -> Icons.Rounded.Home
                          place.id.contains("station", ignoreCase = true) -> Icons.Rounded.Train
                          place.id.contains("market", ignoreCase = true) -> Icons.Rounded.Storefront
                          place.id.contains("work", ignoreCase = true) -> Icons.Rounded.Work
                          else -> Icons.Rounded.Place
                        }
                      Surface(
                        onClick = { onApplyQuickDestination(place) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier =
                          Modifier
                            .heightIn(min = 48.dp)
                            .testTag("quick_place_chip_${place.id}"),
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                          Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                          )
                          Text(
                            text = place.displayName(language),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                          )
                        }
                      }
                    }
                  }
                }
              }
            }

            if (uiState.recentRoutes.isNotEmpty()) {
              item(key = "recent_routes_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = copy.recentRoutesTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp),
                  )
                  LazyRow(
                    modifier = Modifier.fillMaxWidth().testTag("recent_routes_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                  ) {
                    items(items = uiState.recentRoutes, key = { it.routeKey }) { route ->
                      Surface(
                        onClick = { onApplyRecentRoute(route) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier =
                          Modifier
                            .heightIn(min = 48.dp)
                            .testTag("recent_route_chip_${route.from.id}_${route.to.id}"),
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                          Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                          )
                          Text(
                            text = "${route.from.displayName(language)} → ${route.to.displayName(language)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                          )
                        }
                      }
                    }
                  }
                }
              }
            }

            if (uiState.sameLocationError) {
              item(key = "same_location_error") {
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.errorContainer,
                  border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                  modifier = Modifier.fillMaxWidth().testTag("rider_same_location_error"),
                ) {
                  Text(
                    text = copy.samePickupDropError,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(14.dp),
                  )
                }
              }
            } else if (uiState.isLoadingRoute || uiState.routeEstimate != null) {
              item(key = "suggested_shared_fare") {
                SuggestedSharedFareCard(
                  routeEstimate = uiState.routeEstimate,
                  isLoadingRoute = uiState.isLoadingRoute,
                  copy = copy,
                )
              }
            }

            item(key = "vehicle_filter_chips") {
              VehicleFilterChipsRow(
                selectedFilter = uiState.vehicleTypeFilter,
                vehicleCounts = uiState.vehicleCounts,
                totalCount = uiState.routeMatchedRides.size,
                routeEstimate = uiState.routeEstimate,
                language = language,
                copy = copy,
                onSelectFilter = onSelectVehicleFilter,
              )
            }

            item(key = "rides_count_header") {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = copy.availableRidesHeader,
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onBackground,
                  modifier = Modifier.weight(1f),
                )
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                  Text(
                    text = "${matchedRides.size}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                  )
                }
              }
            }

            if (uiState.selectedRideId != null) {
              item(key = "selected_route_banner") {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.secondaryContainer,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = copy.showingRideRouteBadge,
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier = Modifier.weight(1f),
                    )
                    TextButton(
                      onClick = onClearSelectedRidePreview,
                      modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                      Text(
                        text = copy.clearRoutePreviewButton,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                }
              }
            }

            if (uiState.isLoadingLiveRides && matchedRides.isEmpty()) {
              item(key = "loading_live_rides") {
                Card(
                  shape = RoundedCornerShape(18.dp),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(22.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                  ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 3.dp)
                    Spacer(modifier = Modifier.size(12.dp))
                    Text(
                      text = copy.liveRidesLoadingLabel,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }
              }
            } else if (uiState.liveRidesError != null && matchedRides.isEmpty()) {
              item(key = "offline_live_rides") {
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = MaterialTheme.colorScheme.errorContainer,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Text(
                      text = copy.liveRidesOfflineHint,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.SemiBold,
                      color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Button(
                      onClick = onRefreshLiveRides,
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.size(8.dp))
                      Text(copy.driverRefreshStatusButton, fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            } else if (matchedRides.isEmpty()) {
              item(key = "empty_rides_state") {
                EmptyFilterStateCard(
                  copy = copy,
                  isFilterApplied = uiState.pickupLocation != null || uiState.dropLocation != null || uiState.vehicleTypeFilter != null,
                  onClearFilters = onClearFilters,
                  onRefreshLiveRides = onRefreshLiveRides,
                  onOpenDriverMode = onOpenDriverMode,
                )
              }
            } else {
              if (isShowingFallback) {
                item(key = "nearest_driver_fallback_banner") {
                  Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = com.example.ui.theme.SeatLowAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, com.example.ui.theme.SeatLowAmber.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().testTag("nearest_driver_fallback_banner"),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                      verticalAlignment = Alignment.Top,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Icon(
                        imageVector = Icons.AutoMirrored.Rounded.AltRoute,
                        contentDescription = null,
                        tint = com.example.ui.theme.SeatLowAmber,
                        modifier = Modifier.size(20.dp).padding(top = 2.dp),
                      )
                      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                          text = copy.nearestFallbackBannerTitle,
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.Bold,
                          color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                          text = copy.nearestFallbackBannerBody,
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                }
              }

              val bestMatch = smartRankedRides.first()
              val otherMatches = smartRankedRides.drop(1)
              item(key = "best_match_${bestMatch.ride.id}") {
                val riderRefPoint =
                  uiState.pickupLocation?.let {
                    com.example.data.model.GeoPointData(it.latitude, it.longitude)
                  } ?: if (uiState.hasRealGpsFix) uiState.userGpsLocation else null
                val liveDriverPoint = bestMatch.ride.liveDriverPoint()
                val useLiveDist = liveDriverPoint != null && riderRefPoint != null
                val distanceLabel =
                  if (useLiveDist) {
                    val liveKm =
                      com.example.domain.RideMatcherAlgorithm.haversineKm(
                        riderRefPoint.latitude,
                        riderRefPoint.longitude,
                        liveDriverPoint.latitude,
                        liveDriverPoint.longitude,
                      )
                    copy.liveDriverDistanceText(formatCompactDistanceKm(liveKm, language))
                  } else {
                    copy.standDistanceText(formatCompactDistanceKm(bestMatch.pickupDistanceKm, language))
                  }
                val isOwn = currentUserId.isNotBlank() && bestMatch.ride.driverUserId == currentUserId
                BestMatchRideCard(
                  smartMatch = bestMatch,
                  distanceLabel = distanceLabel,
                  bookedSeatsCount = uiState.bookedSeatsByRideId[bestMatch.ride.id] ?: 0,
                  isOwnRide = isOwn,
                  language = language,
                  copy = copy,
                  onCardClick = { onSelectRideCard(bestMatch.ride) },
                  onBookClick = { onBookClick(bestMatch.ride) },
                  onCallClick = { onCallClick(bestMatch.ride) },
                )
              }

              if (otherMatches.isNotEmpty()) {
                item(key = "more_ranked_rides_header") {
                  Text(
                    text = if (isShowingFallback) copy.nearestFallbackListHeader else copy.smartRankedRidesHeader,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                  )
                }
              }

              items(items = otherMatches, key = { it.ride.id }) { smart ->
                val matched = smart.matchedRide
                val riderRefPoint =
                  uiState.pickupLocation?.let {
                    com.example.data.model.GeoPointData(it.latitude, it.longitude)
                  } ?: if (uiState.hasRealGpsFix) uiState.userGpsLocation else null
                val liveDriverPoint = matched.ride.liveDriverPoint()
                val useLiveDist = liveDriverPoint != null && riderRefPoint != null
                val distanceLabel =
                  if (useLiveDist) {
                    val liveKm =
                      com.example.domain.RideMatcherAlgorithm.haversineKm(
                        riderRefPoint.latitude,
                        riderRefPoint.longitude,
                        liveDriverPoint.latitude,
                        liveDriverPoint.longitude,
                      )
                    copy.liveDriverDistanceText(formatCompactDistanceKm(liveKm, language))
                  } else {
                    copy.standDistanceText(formatCompactDistanceKm(matched.pickupDistanceKm, language))
                  }
                val isOwn = currentUserId.isNotBlank() && matched.ride.driverUserId == currentUserId
                val combinedBadge =
                  if (smart.isNearestFallback) {
                    "${copy.offPathDetourBadge(smart.offPathDetourKm)} • ${smart.formattedEtaLabel(language)}"
                  } else {
                    val suffix = copy.smartMatchScoreSuffix.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
                    val scoreTag = "${smart.score}%$suffix • ${smart.formattedEtaLabel(language)}"
                    val fullRouteLabel =
                      "${matched.ride.pickupLocation.displayName(language)} → ${matched.ride.dropLocation.displayName(language)}"
                    val distinctSeg =
                      smart.matchedSegmentLabel?.takeIf { !it.equals(fullRouteLabel, ignoreCase = true) }
                    distinctSeg?.let { "$scoreTag • $it" } ?: scoreTag
                  }
                RideCard(
                  ride = matched.ride,
                  language = language,
                  copy = copy,
                  bookedSeatsCount = uiState.bookedSeatsByRideId[matched.ride.id] ?: 0,
                  pickupDistanceLabel = distanceLabel,
                  isLiveDistance = useLiveDist,
                  isOwnRide = isOwn,
                  isSelected = matched.ride.id == uiState.selectedRideId,
                  badges = rideBadges[matched.ride.id] ?: RideBadgeSet(),
                  routeMatchBadge = combinedBadge,
                  onCardClick = { onSelectRideCard(matched.ride) },
                  onBookClick = { onBookClick(matched.ride) },
                  onCallClick = { onCallClick(matched.ride) },
                )
              }
            }

            item(key = "bottom_spacer") {
              Spacer(modifier = Modifier.height(12.dp))
            }
          }
        }
      },
    ) { _ ->
      // Full-screen interactive OpenStreetMap background
      Box(modifier = Modifier.fillMaxSize()) {
        OsmdroidMapView(
          userGpsLocation = uiState.userGpsLocation,
          pickupLocation = uiState.pickupLocation,
          dropLocation = uiState.dropLocation,
          intermediateStops = uiState.intermediateStops,
          routeEstimate = uiState.routeEstimate,
          matchedRides = matchedRides,
          language = language,
          recenterEventId = uiState.mapRecenterEventId,
          mapPickModeActive = uiState.mapPickTarget != null,
          onMapCenterChanged = onMapCenterChanged,
          selectedRideId = uiState.selectedRideId,
          selectedRidePolyline = uiState.selectedRidePolyline,
          onRideMarkerClick = onSelectRideCard,
          hasRealGpsFix = uiState.hasRealGpsFix,
          userGpsAccuracyMeters = uiState.userGpsAccuracyMeters,
          initialCenter =
            if (uiState.mapPickTarget != null) uiState.mapPickerCenter
            else uiState.userGpsLocation,
          onlineDrivers = uiState.nearbyOnlineDrivers(),
          isDarkTheme = uiState.isDarkTheme,
          modifier = Modifier.fillMaxSize(),
        )

        val cityBadgeText =
          when {
            uiState.detectedCityDistrict.isNotBlank() -> uiState.detectedCityDistrict
            uiState.isFetchingGps -> copy.gpsLocatingLabel
            else -> copy.defaultCityWaitingLabel
          }

        // Floating Rapido-style Top Bar + optional Approximate-only warning banner
        Column(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
          FloatingRiderTopBar(
            language = language,
            copy = copy,
            detectedCityDistrict = cityBadgeText,
            boundPhoneNumber = boundPhoneNumber,
            boundFullName = boundFullName,
            boundSelfieBase64 = boundSelfieBase64,
            onToggleLanguage = onToggleLanguage,
            onOpenProfile =
              if (!boundPhoneNumber.isNullOrBlank() && onLogoutRebindSim != null) {
                { showProfileDialog = true }
              } else null,
            hasRealGpsFix = uiState.hasRealGpsFix,
            gpsAccuracyMeters = uiState.userGpsAccuracyMeters,
            isFetchingGps = uiState.isFetchingGps,
            onAccuracyChipClick = {
              if (LocationHelper.hasLocationPermission(context)) {
                fetchWithHighAccuracyPrompt(applyToSearch = false, userInitiated = true)
              } else {
                pendingUseCurrentGps = false
                locationPermissionLauncher.launch(LocationHelper.LOCATION_PERMISSIONS)
              }
            },
          )

          if (isApproximateOnly || uiState.isApproximateLocationOnly) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.errorContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
              shadowElevation = 4.dp,
              modifier =
                Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 2.dp)
                  .testTag("approximate_location_banner"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.GpsFixed,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = copy.gpsApproximateBannerTitle,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.weight(1f),
                )
                TextButton(
                  onClick = {
                    pendingUseCurrentGps = false
                    locationPermissionLauncher.launch(LocationHelper.LOCATION_PERMISSIONS)
                  },
                  modifier = Modifier.heightIn(min = 48.dp).testTag("turn_on_precise_button"),
                ) {
                  Text(
                    text = copy.gpsApproximateBannerAction,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                  )
                }
              }
            }
          }
        }

        val activeMapPickTarget = uiState.mapPickTarget
        if (activeMapPickTarget != null) {
          MapCenterPinConfirmationOverlay(
            target = activeMapPickTarget,
            resolvedPlace = uiState.mapPickerResolvedPlace,
            isReverseGeocoding = uiState.isReverseGeocoding,
            language = language,
            copy = copy,
            onConfirmPin = onConfirmMapPin,
            onCancelPin = onCancelMapPin,
            modifier = Modifier.fillMaxSize().padding(bottom = activeSheetPeekHeight + 4.dp),
          )
        } else {
          MapFloatingControls(
            copy = copy,
            isFetchingGps = uiState.isFetchingGps,
            onMyLocationClick = {
              if (LocationHelper.hasLocationPermission(context)) {
                fetchWithHighAccuracyPrompt(applyToSearch = false, userInitiated = true)
              } else {
                pendingUseCurrentGps = false
                locationPermissionLauncher.launch(LocationHelper.LOCATION_PERMISSIONS)
              }
            },
            onPickOnMapClick = { onEnterMapPickMode(null) },
            modifier =
              Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = activeSheetPeekHeight + 12.dp),
          )
        }
      }
    }

    // Full-screen smooth Pan-India Autocomplete Search Sheet
    if (uiState.searchSheetTarget != null) {
      val target = uiState.searchSheetTarget
      LocationSearchOverlay(
        target = target,
        query = uiState.searchQuery,
        results = uiState.searchResults,
        isSearching = uiState.isSearchingPlaces,
        language = language,
        copy = copy,
        onQueryChanged = onSearchQueryChanged,
        onSelectPlace = onSelectSearchPlace,
        onUseCurrentGps = {
          if (LocationHelper.hasLocationPermission(context)) {
            fetchWithHighAccuracyPrompt(applyToSearch = true, userInitiated = true)
          } else {
            pendingUseCurrentGps = true
            locationPermissionLauncher.launch(LocationHelper.LOCATION_PERMISSIONS)
          }
        },
        onPickOnMap = { onEnterMapPickMode(target) },
        savedPlaces = uiState.savedPlaces,
        onSelectSavedPlace = onSelectSearchPlace,
        onToggleSavePlace = onToggleSavePlace,
        onRemoveSavedPlace = onRemoveSavedPlace,
        onRetrySearch = onRetrySearch,
        onUseTypedPlace = onUseTypedSearchPlace,
        onClose = onCloseSearchSheet,
        modifier = Modifier.zIndex(20f),
      )
    }
  }

  if (showProfileDialog && !boundPhoneNumber.isNullOrBlank() && onLogoutRebindSim != null) {
    SessionProfileDialog(
      phoneNumber = boundPhoneNumber,
      fullName = boundFullName.orEmpty(),
      carrierName = boundCarrierName.orEmpty(),
      role = boundRole,
      isDarkTheme = uiState.isDarkTheme,
      onToggleTheme = onToggleTheme,
      notificationPrefs = uiState.notificationPrefs,
      onSetAlertsEnabled = onSetAlertsEnabled,
      onSetSoundEnabled = onSetSoundEnabled,
      onSetVibrationEnabled = onSetVibrationEnabled,
      emergencyContacts = uiState.emergencyContacts,
      onAddEmergencyContact = onAddEmergencyContact,
      onRemoveEmergencyContact = onRemoveEmergencyContact,
      userGpsLocation = uiState.userGpsLocation,
      language = language,
      copy = copy,
      onDismiss = { showProfileDialog = false },
      onLogoutRebindSim = {
        showProfileDialog = false
        onLogoutRebindSim()
      },
      onSwitchGoogleAccount =
        onSwitchGoogleAccount?.let { action ->
          {
            showProfileDialog = false
            action()
          }
        },
      onUpgradeToDriver =
        onUpgradeToDriver?.let { action ->
          {
            showProfileDialog = false
            action()
          }
        },
      onSecretAdminTrigger =
        onSecretAdminTrigger?.let { action ->
          {
            showProfileDialog = false
            action()
          }
        },
      onOpenComplaints =
        onOpenComplaints?.let { action ->
          {
            showProfileDialog = false
            action()
          }
        },
    )
  }
}

@Composable
private fun EmptyFilterStateCard(
  copy: LocalizedCopy,
  isFilterApplied: Boolean,
  onClearFilters: () -> Unit,
  onRefreshLiveRides: () -> Unit,
  onOpenDriverMode: (() -> Unit)? = null,
) {
  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.SearchOff,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(44.dp),
      )
      Text(
        text = if (isFilterApplied) copy.emptyFilterTitle else copy.liveRidesEmptyTitle,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Text(
        text = if (isFilterApplied) copy.emptyFilterSubtitle else copy.liveRidesEmptySubtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (isFilterApplied) {
        Button(
          onClick = onClearFilters,
          shape = RoundedCornerShape(14.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 52.dp)
              .testTag("empty_show_all_rides_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.size(8.dp))
          Text(
            text = copy.showAllRidesButton,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      } else {
        Button(
          onClick = onRefreshLiveRides,
          shape = RoundedCornerShape(14.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 52.dp)
              .testTag("empty_refresh_live_rides_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.size(8.dp))
          Text(
            text = copy.driverRefreshStatusButton,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
        if (onOpenDriverMode != null) {
          OutlinedButton(
            onClick = onOpenDriverMode,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("empty_offer_ride_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DirectionsCar,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
              text = copy.driverPlaceholderAction,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}

private fun formatCompactDistanceKm(
  distanceKm: Double,
  language: AppLanguage,
): String {
  val meters = (distanceKm * 1000.0).toInt().coerceAtLeast(0)
  return when {
    meters < 100 -> if (language == AppLanguage.HINDI) "< 100 मी" else "< 100 m"
    meters < 1000 -> if (language == AppLanguage.HINDI) "$meters मी" else "$meters m"
    else -> {
      val km = "%.1f".format(distanceKm)
      if (language == AppLanguage.HINDI) "$km किमी" else "$km km"
    }
  }
}

