package com.example.ui.driver

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TripOrigin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.util.LocationSettingsCheckResult
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.DeparturePreset
import com.example.data.model.DriverRideUtils
import com.example.data.model.PlaceLocation
import com.example.data.model.SearchFieldTarget
import com.example.data.model.VehicleType
import com.example.ui.components.IndianNumberPlateBadge
import com.example.ui.components.LocationSearchOverlay
import com.example.ui.components.OsmdroidMapView
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.ui.viewmodel.DriverRideUiState
import com.example.util.LocationHelper
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PostRideScreen(
  uiState: DriverRideUiState,
  driverName: String,
  vehicleType: VehicleType,
  vehicleNumber: String,
  language: AppLanguage,
  copy: LocalizedCopy,
  onBackClick: () -> Unit,
  onOpenSearch: (SearchFieldTarget) -> Unit,
  onCloseSearch: () -> Unit,
  onSearchQueryChanged: (String) -> Unit,
  onSelectSearchPlace: (PlaceLocation) -> Unit,
  onUseCurrentGpsForSearch: () -> Unit,
  onEnterMapPickMode: (SearchFieldTarget?) -> Unit,
  onMapCenterChanged: (Double, Double) -> Unit,
  onConfirmMapPick: () -> Unit,
  onCancelMapPick: () -> Unit,
  onLandmarkChanged: (String) -> Unit,
  onFareInputChanged: (String) -> Unit,
  onApplyQuickFare: (Int) -> Unit,
  onApplySuggestedFare: () -> Unit,
  onSelectDeparturePreset: (DeparturePreset) -> Unit,
  onSetCustomDepartureTimestamp: (Long) -> Unit,
  onStepSeats: (Int) -> Unit,
  onPublishRide: () -> Unit,
  onMyLocationClick: () -> Unit = {},
  onAddStopClick: () -> Unit = {},
  onEditStopClick: (Int) -> Unit = {},
  onEditStopMapPick: (Int) -> Unit = {},
  onRemoveStopClick: (Int) -> Unit = {},
  onMoveStopClick: (Int, Int) -> Unit = { _, _ -> },
  onRetrySearch: () -> Unit = {},
  onUseTypedSearchPlace: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var showDatePicker by remember { mutableStateOf(false) }
  var showTimePicker by remember { mutableStateOf(false) }
  var pendingDateMillis by remember { mutableStateOf<Long?>(null) }
  var pendingUseCurrentGps by remember { mutableStateOf(false) }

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
          onMyLocationClick()
        }
      }
    }

  fun fetchWithHighAccuracyPrompt(applyToSearch: Boolean) {
    if (applyToSearch) {
      onUseCurrentGpsForSearch()
    } else {
      onMyLocationClick()
    }
    if (!LocationHelper.hasFineLocationPermission(context)) return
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
      if (anyGranted) {
        fetchWithHighAccuracyPrompt(applyToSearch = shouldApplyToSearch)
      }
    }

  val maxSeats = remember(vehicleType) { DriverRideUtils.maxSeatsForVehicle(vehicleType) }
  val suggestedFare =
    uiState.routeEstimate?.let {
      DriverRideUtils.suggestedPerSeatFare(vehicleType, it.distanceKm, it.stopCount)
    }

  LaunchedEffect(Unit) {
    if (!uiState.hasRealGpsFix && LocationHelper.hasLocationPermission(context)) {
      onMyLocationClick()
    }
  }

  Box(modifier = modifier.fillMaxSize().testTag("post_ride_screen")) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .imePadding()
          .padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Column(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Header row
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("post_ride_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = copy.postRideTitle,
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "$driverName • ${vehicleType.shortChipLabel(language)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IndianNumberPlateBadge(vehicleNumber = vehicleNumber, vehicleType = vehicleType)
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth().testTag("post_ride_steps_hint"),
        ) {
          Text(
            text = copy.driverStepPostHint,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }

        if (uiState.activeRide != null) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            border = BorderStroke(1.5.dp, SeatLowAmber),
            modifier = Modifier.fillMaxWidth().testTag("duplicate_ride_warning"),
          ) {
            Text(
              text = copy.activeRideAlreadyExistsWarning,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(14.dp),
            )
          }
        }

        // Route selection card (From, To, Pick on Map, Optional Landmark)
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            LocationSelectorRow(
              isPickup = true,
              label = copy.fromLabel,
              value = uiState.pickupLocation?.displayName(language),
              placeholder = copy.pickupBarPlaceholder,
              onClick = { onOpenSearch(SearchFieldTarget.PICKUP) },
              onMapClick = { onEnterMapPickMode(SearchFieldTarget.PICKUP) },
              rowTag = "post_ride_pickup_selector",
              mapTag = "post_ride_pickup_map_button",
            )
            uiState.intermediateStops.forEachIndexed { index, stop ->
              Row(
                modifier = Modifier.fillMaxWidth().testTag("post_ride_via_stop_row_$index"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Box(modifier = Modifier.weight(1f)) {
                  LocationSelectorRow(
                    isPickup = false,
                    label = "${copy.stopLabelPrefix} ${index + 1}",
                    value = stop.displayName(language),
                    placeholder = copy.stopPlaceholder,
                    onClick = { onEditStopClick(index) },
                    onMapClick = { onEditStopMapPick(index) },
                    rowTag = "post_ride_via_stop_$index",
                    mapTag = "post_ride_via_stop_map_$index",
                    isViaStop = true,
                  )
                }
                if (uiState.intermediateStops.size > 1) {
                  IconButton(
                    onClick = { onMoveStopClick(index, index - 1) },
                    enabled = index > 0,
                    modifier = Modifier.testTag("post_ride_move_stop_up_$index"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.ArrowUpward,
                      contentDescription = stringResource(R.string.cd_move_stop_up),
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  IconButton(
                    onClick = { onMoveStopClick(index, index + 1) },
                    enabled = index < uiState.intermediateStops.lastIndex,
                    modifier = Modifier.testTag("post_ride_move_stop_down_$index"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.ArrowDownward,
                      contentDescription = stringResource(R.string.cd_move_stop_down),
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
                IconButton(
                  onClick = { onRemoveStopClick(index) },
                  modifier = Modifier.testTag("post_ride_remove_stop_$index"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_remove_stop),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
            Surface(
              onClick = onAddStopClick,
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("post_ride_add_stop_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Add,
                  contentDescription = stringResource(R.string.cd_add_stop),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = copy.addStopButton,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
            LocationSelectorRow(
              isPickup = false,
              label = copy.toLabel,
              value = uiState.dropLocation?.displayName(language),
              placeholder = copy.dropBarPlaceholder,
              onClick = { onOpenSearch(SearchFieldTarget.DROP) },
              onMapClick = { onEnterMapPickMode(SearchFieldTarget.DROP) },
              rowTag = "post_ride_drop_selector",
              mapTag = "post_ride_drop_map_button",
            )
            OutlinedTextField(
              value = uiState.landmarkNote,
              onValueChange = onLandmarkChanged,
              singleLine = true,
              label = { Text(copy.postRideLandmarkLabel) },
              placeholder = { Text(copy.postRideLandmarkHint) },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("post_ride_landmark_input"),
            )
          }
        }

        // Compact OpenStreetMap route preview + OSRM distance/duration
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Route,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = copy.postRideRoutePreviewTitle,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                )
              }
              if (uiState.routeEstimate?.isOfflineFallback == true) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                  Text(
                    text = copy.offlineRouteBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }
            }

            if (uiState.isCalculatingRoute) {
              LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Box(
              modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)),
            ) {
              OsmdroidMapView(
                userGpsLocation = uiState.userGpsLocation,
                pickupLocation = uiState.pickupLocation,
                dropLocation = uiState.dropLocation,
                intermediateStops =
                  if (uiState.intermediateStops.isNotEmpty()) uiState.intermediateStops
                  else uiState.autoDetectedStops,
                routeEstimate = uiState.routeEstimate,
                matchedRides = emptyList(),
                language = language,
                recenterEventId = uiState.mapRecenterEventId,
                mapPickModeActive = false,
                onMapCenterChanged = { _, _ -> },
                hasRealGpsFix = uiState.hasRealGpsFix,
                userGpsAccuracyMeters = uiState.userGpsAccuracyMeters,
              )
            }

            uiState.routeEstimate?.let { route ->
              Surface(
                color = VerifiedBadgeBg,
                modifier = Modifier.fillMaxWidth().testTag("post_ride_route_summary"),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = copy.routeDurationSummary(route.distanceKm, route.durationMinutes),
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                      color = VerifiedBadgeFg,
                    )
                    Text(
                      text = copy.geohashIndexedLabel,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = VerifiedBadgeFg,
                    )
                  }
                  if (route.stopCount > 0) {
                    Text(
                      text =
                        copy.stopoverFeeSummary(
                          stopCount = route.stopCount,
                          totalStopFee = route.stopoverFeeRupees(),
                          feePerStop = VehicleType.STOPOVER_FEE_RUPEES,
                        ),
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = VerifiedBadgeFg,
                      modifier = Modifier.testTag("post_ride_stopover_fee_summary"),
                    )
                  }
                }
              }
            }

            if (uiState.isDiscoveringStops || uiState.autoDetectedStops.isNotEmpty()) {
              Column(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("post_ride_auto_stops_section"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text =
                      if (uiState.isDiscoveringStops) copy.autoStopsFindingLabel
                      else copy.autoStopsSectionTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  if (!uiState.isDiscoveringStops && uiState.autoDetectedStops.isNotEmpty()) {
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                      Text(
                        text = copy.autoStopsCountBadge(uiState.autoDetectedStops.size),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                      )
                    }
                  }
                }
                if (uiState.isDiscoveringStops) {
                  LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (uiState.autoDetectedStops.isNotEmpty()) {
                  FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    uiState.autoDetectedStops.forEachIndexed { idx, stop ->
                      Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                      ) {
                        Text(
                          text = "${idx + 1}. ${stop.displayName(language)}",
                          style = MaterialTheme.typography.labelSmall,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }

        // Smart Fare Helper
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.CurrencyRupee,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = copy.postRideSmartFareTitle,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                )
              }
              if (suggestedFare != null) {
                TextButton(
                  onClick = onApplySuggestedFare,
                  modifier = Modifier.heightIn(min = 48.dp).testTag("apply_suggested_fare_button"),
                ) {
                  Text(
                    text = "${copy.postRideApplySuggested} ₹$suggestedFare",
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }

            if (suggestedFare != null) {
              Text(
                text = "${copy.postRideSmartFareSubtitle} ₹$suggestedFare ${copy.perSeatSuffix}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              DriverRideUtils.QUICK_FARE_OPTIONS.forEach { amount ->
                val selected = uiState.parsedPricePerSeat == amount
                FilterChip(
                  selected = selected,
                  onClick = { onApplyQuickFare(amount) },
                  label = { Text("₹$amount", fontWeight = FontWeight.Bold) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                  modifier = Modifier.heightIn(min = 48.dp).testTag("fare_chip_$amount"),
                )
              }
            }

            OutlinedTextField(
              value = uiState.pricePerSeatInput,
              onValueChange = onFareInputChanged,
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              label = { Text(copy.postRideCustomFareLabel) },
              leadingIcon = { Text("₹", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("post_ride_fare_input"),
            )
          }
        }

        // Departure Time Selector
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = copy.postRideDepartureTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              val presets =
                listOf(
                  DeparturePreset.NOW to copy.postRideDepartNow,
                  DeparturePreset.IN_15_MIN to copy.postRideDepart15m,
                  DeparturePreset.IN_30_MIN to copy.postRideDepart30m,
                  DeparturePreset.IN_1_HOUR to copy.postRideDepart1h,
                )
              presets.forEach { (preset, label) ->
                FilterChip(
                  selected = uiState.departurePreset == preset,
                  onClick = { onSelectDeparturePreset(preset) },
                  label = { Text(label, fontWeight = FontWeight.Bold) },
                  modifier = Modifier.heightIn(min = 48.dp).testTag("depart_chip_${preset.name}"),
                )
              }
            }

            OutlinedButton(
              onClick = { showDatePicker = true },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("schedule_custom_time_button"),
            ) {
              Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(19.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text =
                  if (uiState.departurePreset == DeparturePreset.CUSTOM && uiState.customDepartureTimestamp != null) {
                    DriverRideUtils.formatDepartureTime(uiState.customDepartureTimestamp, language)
                  } else {
                    copy.postRideScheduleCustom
                  },
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }

        // Seat Stepper (1 to maxSeats based on vehicle type)
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = copy.postRideSeatsTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "${vehicleType.shortChipLabel(language)} (1–$maxSeats)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = { onStepSeats(-1) },
                enabled = uiState.selectedSeats > 1,
                contentPadding = PaddingValues(0.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(48.dp).testTag("post_ride_seats_minus"),
              ) {
                Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.cd_decrease_seats))
              }
              Text(
                text = "${uiState.selectedSeats}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp).testTag("post_ride_seats_value"),
              )
              OutlinedButton(
                onClick = { onStepSeats(1) },
                enabled = uiState.selectedSeats < maxSeats,
                contentPadding = PaddingValues(0.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(48.dp).testTag("post_ride_seats_plus"),
              ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_increase_seats))
              }
            }
          }
        }

        if (uiState.sameLocationError) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().testTag("post_ride_same_location_error"),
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

        if (uiState.validationError) {
          Text(
            text = copy.postRideValidationError,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error,
          )
        }

        // Publish Ride primary CTA (56.dp tall with spinner)
        Button(
          onClick = onPublishRide,
          enabled = !uiState.isPublishing && uiState.activeRide == null,
          shape = RoundedCornerShape(16.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 56.dp)
              .testTag("publish_ride_button"),
        ) {
          if (uiState.isPublishing) {
            CircularProgressIndicator(
              strokeWidth = 2.5.dp,
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = copy.postRidePublishingLabel,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
          } else {
            Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = copy.postRidePublishButton,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        Spacer(modifier = Modifier.height(16.dp))
      }
    }

    // Pan-India Location Search Overlay
    val activeSearchTarget = uiState.searchTarget
    if (activeSearchTarget != null) {
      LocationSearchOverlay(
        target = activeSearchTarget,
        query = uiState.searchQuery,
        results = uiState.searchResults,
        isSearching = uiState.isSearchingPlaces,
        language = language,
        copy = copy,
        onQueryChanged = onSearchQueryChanged,
        onSelectPlace = onSelectSearchPlace,
        onUseCurrentGps = {
          if (LocationHelper.hasLocationPermission(context)) {
            fetchWithHighAccuracyPrompt(applyToSearch = true)
          } else {
            pendingUseCurrentGps = true
            locationPermissionLauncher.launch(LocationHelper.LOCATION_PERMISSIONS)
          }
        },
        onPickOnMap = { onEnterMapPickMode(activeSearchTarget) },
        onRetrySearch = onRetrySearch,
        onUseTypedPlace = onUseTypedSearchPlace,
        onClose = onCloseSearch,
      )
    }

    // Full-screen interactive Pick-on-Map Overlay
    val activeMapTarget = uiState.mapPickTarget
    if (activeMapTarget != null) {
      DriverPickOnMapOverlay(
        target = activeMapTarget,
        uiState = uiState,
        language = language,
        copy = copy,
        onMapCenterChanged = onMapCenterChanged,
        onMyLocationClick = {
          if (LocationHelper.hasLocationPermission(context)) {
            fetchWithHighAccuracyPrompt(applyToSearch = false)
          } else {
            pendingUseCurrentGps = false
            locationPermissionLauncher.launch(LocationHelper.LOCATION_PERMISSIONS)
          }
        },
        onConfirm = onConfirmMapPick,
        onCancel = onCancelMapPick,
      )
    }
  }

  // Native Material 3 DatePickerDialog -> TimePicker dialog
  if (showDatePicker) {
    val datePickerState =
      rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            pendingDateMillis = datePickerState.selectedDateMillis ?: System.currentTimeMillis()
            showDatePicker = false
            showTimePicker = true
          },
        ) { Text(copy.postRideNextTimeButton, fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text(copy.dialogCancel) }
      },
    ) {
      DatePicker(state = datePickerState)
    }
  }

  if (showTimePicker) {
    val nowCal = remember { Calendar.getInstance() }
    val timePickerState =
      rememberTimePickerState(
        initialHour = nowCal.get(Calendar.HOUR_OF_DAY),
        initialMinute = nowCal.get(Calendar.MINUTE),
        is24Hour = false,
      )
    AlertDialog(
      onDismissRequest = { showTimePicker = false },
      title = { Text(copy.postRideConfirmTimeTitle, fontWeight = FontWeight.Bold) },
      text = { TimePicker(state = timePickerState) },
      confirmButton = {
        Button(
          onClick = {
            val utcDate = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            utcDate.timeInMillis = pendingDateMillis ?: System.currentTimeMillis()
            val localCal = Calendar.getInstance()
            localCal.set(
              utcDate.get(Calendar.YEAR),
              utcDate.get(Calendar.MONTH),
              utcDate.get(Calendar.DAY_OF_MONTH),
              timePickerState.hour,
              timePickerState.minute,
              0,
            )
            onSetCustomDepartureTimestamp(localCal.timeInMillis)
            showTimePicker = false
          },
        ) { Text(copy.postRideDoneButton, fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        TextButton(onClick = { showTimePicker = false }) { Text(copy.dialogCancel) }
      },
    )
  }
}

@Composable
private fun LocationSelectorRow(
  isPickup: Boolean,
  label: String,
  value: String?,
  placeholder: String,
  onClick: () -> Unit,
  onMapClick: () -> Unit,
  rowTag: String,
  mapTag: String,
  isViaStop: Boolean = false,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.background,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier =
        Modifier
          .weight(1f)
          .heightIn(min = 52.dp)
          .clip(RoundedCornerShape(12.dp))
          .clickable(role = Role.Button, onClick = onClick)
          .testTag(rowTag),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector =
            when {
              isPickup -> Icons.Rounded.TripOrigin
              isViaStop -> Icons.Rounded.Route
              else -> Icons.Rounded.LocationOn
            },
          contentDescription = null,
          tint =
            when {
              isPickup -> MaterialTheme.colorScheme.primary
              isViaStop -> MaterialTheme.colorScheme.tertiary
              else -> MaterialTheme.colorScheme.secondary
            },
          modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = value ?: placeholder,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (value != null) FontWeight.Bold else FontWeight.Normal,
            color =
              if (value != null) MaterialTheme.colorScheme.onSurface
              else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    OutlinedButton(
      onClick = onMapClick,
      shape = RoundedCornerShape(12.dp),
      contentPadding = PaddingValues(0.dp),
      modifier = Modifier.size(52.dp).testTag(mapTag),
    ) {
      Icon(
        imageVector = Icons.Rounded.Map,
        contentDescription = stringResource(R.string.cd_pick_on_map),
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@Composable
private fun DriverPickOnMapOverlay(
  target: SearchFieldTarget,
  uiState: DriverRideUiState,
  language: AppLanguage,
  copy: LocalizedCopy,
  onMapCenterChanged: (Double, Double) -> Unit,
  onMyLocationClick: () -> Unit,
  onConfirm: () -> Unit,
  onCancel: () -> Unit,
) {
  Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().testTag("driver_map_pick_overlay")) {
    Box(modifier = Modifier.fillMaxSize()) {
      OsmdroidMapView(
        userGpsLocation = uiState.userGpsLocation,
        pickupLocation = uiState.pickupLocation,
        dropLocation = uiState.dropLocation,
        intermediateStops = uiState.intermediateStops,
        routeEstimate = null,
        matchedRides = emptyList(),
        language = language,
        recenterEventId = uiState.mapRecenterEventId,
        mapPickModeActive = true,
        onMapCenterChanged = onMapCenterChanged,
        hasRealGpsFix = uiState.hasRealGpsFix,
        userGpsAccuracyMeters = uiState.userGpsAccuracyMeters,
        initialCenter = uiState.mapPickCenter,
      )

      Icon(
        imageVector = Icons.Rounded.AddLocationAlt,
        contentDescription = stringResource(R.string.cd_map_pin),
        tint =
          when (target) {
            SearchFieldTarget.PICKUP -> MaterialTheme.colorScheme.primary
            SearchFieldTarget.DROP -> MaterialTheme.colorScheme.secondary
            SearchFieldTarget.VIA_STOP -> MaterialTheme.colorScheme.tertiary
          },
        modifier = Modifier.size(44.dp).align(Alignment.Center),
      )

      OutlinedButton(
        onClick = onMyLocationClick,
        shape = RoundedCornerShape(24.dp),
        colors =
          ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
          ),
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .padding(top = 14.dp, end = 14.dp)
            .heightIn(min = 48.dp)
            .testTag("driver_my_location_button"),
      ) {
        if (uiState.isFetchingGps) {
          CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        } else {
          Icon(
            imageVector = Icons.Rounded.MyLocation,
            contentDescription = stringResource(R.string.cd_my_location),
            modifier = Modifier.size(18.dp),
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = if (uiState.isFetchingGps) copy.gpsLocatingLabel else copy.myLocationButton,
          fontWeight = FontWeight.Bold,
        )
      }

      Card(
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = copy.dragMapToPinHint,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text =
              if (uiState.isReverseGeocoding) copy.reverseGeocodingLoading
              else uiState.mapPickResolvedPlace?.displayName(language) ?: "India",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = onCancel,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            ) {
              Text(copy.dialogCancel, fontWeight = FontWeight.Bold)
            }
            Button(
              onClick = onConfirm,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1.4f).heightIn(min = 52.dp).testTag("driver_confirm_map_pin"),
            ) {
              Text(
                text =
                  when (target) {
                    SearchFieldTarget.PICKUP -> copy.pickPickupPinButton
                    SearchFieldTarget.DROP -> copy.pickDropPinButton
                    SearchFieldTarget.VIA_STOP -> copy.pickStopPinButton
                  },
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }
    }
  }
}
