package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TripOrigin
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.PlaceLocation
import com.example.data.model.RouteEstimate
import com.example.data.model.SearchFieldTarget
import com.example.data.model.VehicleType
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.SeatFullRed
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.util.ImageCompressionHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FloatingRiderTopBar(
  language: AppLanguage,
  copy: LocalizedCopy,
  detectedCityDistrict: String,
  boundPhoneNumber: String?,
  boundFullName: String?,
  boundSelfieBase64: String?,
  onToggleLanguage: () -> Unit,
  onOpenProfile: (() -> Unit)?,
  modifier: Modifier = Modifier,
  hasRealGpsFix: Boolean = false,
  gpsAccuracyMeters: Float? = null,
  isFetchingGps: Boolean = false,
  onAccuracyChipClick: (() -> Unit)? = null,
) {
  val selfieBitmap =
    remember(boundSelfieBase64) {
      if (boundSelfieBase64.isNullOrBlank()) null
      else ImageCompressionHelper.decodeBase64ToBitmap(boundSelfieBase64)?.asImageBitmap()
    }
  val toggleCd = stringResource(R.string.cd_language_toggle)

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shadowElevation = 6.dp,
    modifier = modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      val identityModifier =
        if (!boundPhoneNumber.isNullOrBlank() && onOpenProfile != null) {
          Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onOpenProfile)
            .padding(4.dp)
            .testTag("verified_session_header")
        } else {
          Modifier.weight(1f).padding(4.dp)
        }

      Row(
        modifier = identityModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (selfieBitmap != null) {
          Image(
            bitmap = selfieBitmap,
            contentDescription = stringResource(R.string.cd_user_selfie),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(40.dp).clip(CircleShape),
          )
        } else {
          Box(
            modifier =
              Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Person,
              contentDescription = stringResource(R.string.cd_user_selfie),
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          val greetingText =
            if (!boundFullName.isNullOrBlank()) {
              "${copy.riderGreetingPrefix} $boundFullName"
            } else {
              copy.appTitle
            }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = greetingText,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (!boundPhoneNumber.isNullOrBlank() && onOpenProfile != null) {
              Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.LocationCity,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(12.dp),
                )
                Text(
                  text = detectedCityDistrict,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.testTag("detected_city_pill"),
                )
              }
            }

            if (hasRealGpsFix && gpsAccuracyMeters != null && gpsAccuracyMeters > 0f) {
              val isCrisp = gpsAccuracyMeters <= 25f
              val isWeak = gpsAccuracyMeters > 60f
              val chipBg =
                when {
                  isCrisp -> VerifiedBadgeBg
                  isWeak -> MaterialTheme.colorScheme.errorContainer
                  else -> MaterialTheme.colorScheme.secondaryContainer
                }
              val chipFg =
                when {
                  isCrisp -> VerifiedBadgeFg
                  isWeak -> MaterialTheme.colorScheme.onErrorContainer
                  else -> MaterialTheme.colorScheme.onSecondaryContainer
                }
              val meters = gpsAccuracyMeters.toInt().coerceAtLeast(1)
              val chipModifier =
                if (onAccuracyChipClick != null && isWeak) {
                  Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onAccuracyChipClick)
                    .testTag("gps_accuracy_chip")
                } else {
                  Modifier.testTag("gps_accuracy_chip")
                }
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = chipBg,
                modifier = chipModifier,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  if (isFetchingGps) {
                    CircularProgressIndicator(
                      strokeWidth = 1.5.dp,
                      color = chipFg,
                      modifier = Modifier.size(9.dp),
                    )
                  }
                  Text(
                    text = copy.gpsAccuracyChip(meters),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = chipFg,
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.width(6.dp))

      // High-contrast compact pill wrapping the language toggle cleanly on light surface
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primary,
      ) {
        LanguageToggleChip(
          language = language,
          contentDesc = toggleCd,
          onClick = onToggleLanguage,
        )
      }
    }
  }
}

@Composable
fun MapFloatingControls(
  copy: LocalizedCopy,
  onMyLocationClick: () -> Unit,
  onPickOnMapClick: () -> Unit,
  modifier: Modifier = Modifier,
  isFetchingGps: Boolean = false,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
      shadowElevation = 5.dp,
      modifier =
        Modifier
          .heightIn(min = 48.dp)
          .clip(RoundedCornerShape(24.dp))
          .clickable(role = Role.Button, onClick = onPickOnMapClick)
          .testTag("pick_on_map_button"),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.AddLocationAlt,
          contentDescription = stringResource(R.string.cd_pick_on_map),
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = copy.pickOnMapButton,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }

    SmallFloatingActionButton(
      onClick = onMyLocationClick,
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.heightIn(min = 48.dp).testTag("my_location_button"),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (isFetchingGps) {
          CircularProgressIndicator(
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(16.dp),
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.MyLocation,
            contentDescription = stringResource(R.string.cd_my_location),
            modifier = Modifier.size(18.dp),
          )
        }
        Text(
          text = if (isFetchingGps) copy.gpsRefiningLabel else copy.myLocationButton,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
fun MapCenterPinConfirmationOverlay(
  target: SearchFieldTarget,
  resolvedPlace: PlaceLocation?,
  isReverseGeocoding: Boolean,
  language: AppLanguage,
  copy: LocalizedCopy,
  onConfirmPin: () -> Unit,
  onCancelPin: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val pinColor =
    when (target) {
      SearchFieldTarget.PICKUP -> MaterialTheme.colorScheme.primary
      SearchFieldTarget.DROP -> SeatFullRed
      SearchFieldTarget.VIA_STOP -> MaterialTheme.colorScheme.tertiary
    }
  Box(modifier = modifier) {
    // Fixed center pin on map viewport
    Icon(
      imageVector = Icons.Rounded.LocationOn,
      contentDescription = stringResource(R.string.cd_map_pin),
      tint = pinColor,
      modifier = Modifier.align(Alignment.Center).size(48.dp),
    )

    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.5.dp, pinColor),
      elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .testTag("map_pin_confirm_card"),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = copy.dragMapToPinHint,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isReverseGeocoding) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp),
              ) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                Text(
                  text = copy.reverseGeocodingLoading,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                )
              }
            } else {
              Text(
                text = resolvedPlace?.displayName(language) ?: copy.dragMapToPinHint,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (resolvedPlace != null) {
                Text(
                  text = resolvedPlace.formattedSubtitle(),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
          IconButton(
            onClick = onCancelPin,
            modifier = Modifier.testTag("cancel_map_pin_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.cd_close_search),
            )
          }
        }

        Button(
          onClick = onConfirmPin,
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = pinColor),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 52.dp)
              .testTag("confirm_map_pin_button"),
        ) {
          Text(
            text =
              when (target) {
                SearchFieldTarget.PICKUP -> copy.pickPickupPinButton
                SearchFieldTarget.DROP -> copy.pickDropPinButton
                SearchFieldTarget.VIA_STOP -> copy.pickStopPinButton
              },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@Composable
fun SearchBarsCard(
  pickupLocation: PlaceLocation?,
  dropLocation: PlaceLocation?,
  language: AppLanguage,
  copy: LocalizedCopy,
  onOpenPickupSearch: () -> Unit,
  onOpenDropSearch: () -> Unit,
  onSwapLocations: () -> Unit,
  onClearFilters: () -> Unit,
  intermediateStops: List<PlaceLocation> = emptyList(),
  onAddStopClick: () -> Unit = {},
  onEditStopClick: (Int) -> Unit = {},
  onRemoveStopClick: (Int) -> Unit = {},
  onMoveStopClick: (Int, Int) -> Unit = { _, _ -> },
) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (dropLocation == null && intermediateStops.isEmpty()) {
        Text(
          text = copy.searchCardGreeting,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.ExtraBold,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 4.dp),
        )
      }
      if (intermediateStops.isEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = 2.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(10.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primary)
            )
            Box(
              modifier =
                Modifier
                  .width(2.dp)
                  .heightIn(min = 28.dp)
                  .background(MaterialTheme.colorScheme.outlineVariant)
            )
            Box(
              modifier =
                Modifier
                  .size(10.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.secondary)
            )
          }

          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            LocationSelectorField(
              label = copy.fromLabel,
              selectedPlace = pickupLocation,
              placeholder = copy.pickupBarPlaceholder,
              language = language,
              icon = Icons.Rounded.TripOrigin,
              iconTint = MaterialTheme.colorScheme.primary,
              onClick = onOpenPickupSearch,
              testTag = "pickup_search_bar",
              badgeText = if (pickupLocation?.isCurrentGps == true) copy.pickupAutoGpsTag else null,
            )

            val shouldHighlightDrop = pickupLocation != null && dropLocation == null
            LocationSelectorField(
              label = copy.toLabel,
              selectedPlace = dropLocation,
              placeholder = if (shouldHighlightDrop) copy.destinationFocusPrompt else copy.dropBarPlaceholder,
              language = language,
              icon = Icons.Rounded.LocationOn,
              iconTint = MaterialTheme.colorScheme.secondary,
              onClick = onOpenDropSearch,
              testTag = "drop_search_bar",
              isHighlighted = shouldHighlightDrop,
            )
          }

          FilledTonalIconButton(
            onClick = onSwapLocations,
            colors =
              IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            modifier = Modifier.testTag("swap_stops_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.SwapVert,
              contentDescription = stringResource(R.string.cd_swap_stops),
            )
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(modifier = Modifier.weight(1f)) {
            LocationSelectorField(
              label = copy.fromLabel,
              selectedPlace = pickupLocation,
              placeholder = copy.pickupBarPlaceholder,
              language = language,
              icon = Icons.Rounded.TripOrigin,
              iconTint = MaterialTheme.colorScheme.primary,
              onClick = onOpenPickupSearch,
              testTag = "pickup_search_bar",
              badgeText = if (pickupLocation?.isCurrentGps == true) copy.pickupAutoGpsTag else null,
            )
          }

          FilledTonalIconButton(
            onClick = onSwapLocations,
            colors =
              IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            modifier = Modifier.testTag("swap_stops_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.SwapVert,
              contentDescription = stringResource(R.string.cd_swap_stops),
            )
          }
        }

        intermediateStops.forEachIndexed { index, stop ->
          Row(
            modifier = Modifier.fillMaxWidth().testTag("via_stop_row_$index"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Box(modifier = Modifier.weight(1f)) {
              LocationSelectorField(
                label = "${copy.stopLabelPrefix} ${index + 1}",
                selectedPlace = stop,
                placeholder = copy.stopPlaceholder,
                language = language,
                icon = Icons.Rounded.Route,
                iconTint = MaterialTheme.colorScheme.tertiary,
                onClick = { onEditStopClick(index) },
                testTag = "via_stop_field_$index",
              )
            }
            if (intermediateStops.size > 1) {
              IconButton(
                onClick = { onMoveStopClick(index, index - 1) },
                enabled = index > 0,
                modifier = Modifier.testTag("move_stop_up_$index"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ArrowUpward,
                  contentDescription = stringResource(R.string.cd_move_stop_up),
                  modifier = Modifier.size(18.dp),
                )
              }
              IconButton(
                onClick = { onMoveStopClick(index, index + 1) },
                enabled = index < intermediateStops.lastIndex,
                modifier = Modifier.testTag("move_stop_down_$index"),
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
              modifier = Modifier.testTag("remove_stop_button_$index"),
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

        val shouldHighlightDrop = pickupLocation != null && dropLocation == null
        LocationSelectorField(
          label = copy.toLabel,
          selectedPlace = dropLocation,
          placeholder = if (shouldHighlightDrop) copy.destinationFocusPrompt else copy.dropBarPlaceholder,
          language = language,
          icon = Icons.Rounded.LocationOn,
          iconTint = MaterialTheme.colorScheme.secondary,
          onClick = onOpenDropSearch,
          testTag = "drop_search_bar",
          isHighlighted = shouldHighlightDrop,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          onClick = onAddStopClick,
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("add_stop_button"),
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
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (pickupLocation != null || dropLocation != null || intermediateStops.isNotEmpty()) {
          Surface(
            onClick = onClearFilters,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
            modifier =
              Modifier
                .weight(0.75f)
                .heightIn(min = 48.dp)
                .testTag("clear_filters_button"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Clear,
                contentDescription = stringResource(R.string.cd_clear_filters),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = copy.clearFiltersLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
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

@Composable
private fun LocationSelectorField(
  label: String,
  selectedPlace: PlaceLocation?,
  placeholder: String,
  language: AppLanguage,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  iconTint: androidx.compose.ui.graphics.Color,
  onClick: () -> Unit,
  testTag: String,
  isHighlighted: Boolean = false,
  badgeText: String? = null,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color =
      if (isHighlighted) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
      else MaterialTheme.colorScheme.background,
    border =
      BorderStroke(
        width = if (isHighlighted) 2.dp else 1.2.dp,
        color =
          when {
            isHighlighted -> MaterialTheme.colorScheme.secondary
            selectedPlace != null -> iconTint.copy(alpha = 0.7f)
            else -> MaterialTheme.colorScheme.outline
          },
      ),
    modifier =
      Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(14.dp))
        .clickable(role = Role.Button, onClick = onClick)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = iconTint,
        modifier = Modifier.size(20.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color =
              if (isHighlighted) MaterialTheme.colorScheme.secondary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Normal,
          )
          if (!badgeText.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.testTag("${testTag}_auto_badge"),
            ) {
              Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
              )
            }
          }
        }
        Text(
          text = selectedPlace?.displayName(language) ?: placeholder,
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = if (selectedPlace != null || isHighlighted) FontWeight.Bold else FontWeight.Normal,
          color =
            when {
              selectedPlace != null -> MaterialTheme.colorScheme.onSurface
              isHighlighted -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
              else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun SuggestedSharedFareCard(
  routeEstimate: RouteEstimate?,
  isLoadingRoute: Boolean,
  copy: LocalizedCopy,
) {
  if (!isLoadingRoute && routeEstimate == null) return

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth().testTag("suggested_fare_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (isLoadingRoute) {
        Text(
          text = copy.calculatingRouteLabel,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        LinearProgressIndicator(
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.fillMaxWidth(),
        )
      } else if (routeEstimate != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Route,
              contentDescription = stringResource(R.string.cd_route_info),
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
            Column {
              Text(
                text = copy.suggestedFareTitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text =
                  copy.routeDurationSummary(
                    distanceKm = routeEstimate.distanceKm,
                    minutes = routeEstimate.durationMinutes,
                  ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondary,
          ) {
            Text(
              text = "₹${routeEstimate.fareFor(VehicleType.AUTO)}–₹${routeEstimate.fareFor(VehicleType.BIKE)}",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.onSecondary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
          }
        }

        if (routeEstimate.stopCount > 0) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.testTag("stopover_fee_breakdown"),
          ) {
            Text(
              text =
                copy.stopoverFeeSummary(
                  stopCount = routeEstimate.stopCount,
                  totalStopFee = routeEstimate.stopoverFeeRupees(),
                  feePerStop = VehicleType.STOPOVER_FEE_RUPEES,
                ),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        if (routeEstimate.isOfflineFallback) {
          Text(
            text = copy.offlineRouteBadge,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }
    }
  }
}

@Composable
fun VehicleFilterChipsRow(
  selectedFilter: VehicleType?,
  vehicleCounts: Map<VehicleType, Int>,
  totalCount: Int,
  routeEstimate: RouteEstimate?,
  language: AppLanguage,
  copy: LocalizedCopy,
  onSelectFilter: (VehicleType?) -> Unit,
) {
  LazyRow(
    modifier = Modifier.fillMaxWidth().testTag("vehicle_filter_row"),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    contentPadding = PaddingValues(horizontal = 2.dp),
  ) {
    item(key = "filter_all") {
      FilterChip(
        selected = selectedFilter == null,
        onClick = { onSelectFilter(null) },
        label = {
          Text(
            text = "${copy.allVehiclesFilterLabel} ($totalCount)",
            fontWeight = FontWeight.Bold,
          )
        },
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
          ),
        modifier = Modifier.heightIn(min = 48.dp).testTag("filter_vehicle_all"),
      )
    }

    items(items = VehicleType.entries, key = { it.name }) { type ->
      val count = vehicleCounts[type] ?: 0
      val fareSuffix = routeEstimate?.let { " • ₹${it.fareFor(type)}" }.orEmpty()
      FilterChip(
        selected = selectedFilter == type,
        onClick = { onSelectFilter(type) },
        leadingIcon = {
          Icon(
            imageVector = type.icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
        },
        label = {
          Text(
            text = "${type.shortChipLabel(language)} ($count)$fareSuffix",
            fontWeight = FontWeight.Bold,
          )
        },
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
          ),
        modifier = Modifier.heightIn(min = 48.dp).testTag("filter_vehicle_${type.name}"),
      )
    }
  }
}

@Composable
fun ZeroCommissionTrustBanner(copy: LocalizedCopy) {
  Card(
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
    modifier = Modifier.fillMaxWidth().testTag("zero_commission_banner"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.size(28.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.CurrencyRupee,
            contentDescription = stringResource(R.string.cd_zero_commission),
            tint = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier.size(16.dp),
          )
        }
      }
      Text(
        text = copy.zeroCommissionBannerTitle,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    }
  }
}
