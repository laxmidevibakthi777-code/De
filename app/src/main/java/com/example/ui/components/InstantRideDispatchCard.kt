package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.DriverRideUtils
import com.example.data.model.PlaceLocation
import com.example.data.model.RideRequestDoc
import com.example.data.model.RouteEstimate
import com.example.data.model.VehiclePreference
import com.example.data.model.VehicleType
import com.example.ui.state.LocalizedCopy
import com.example.ui.viewmodel.RiderBookingMode
import kotlinx.coroutines.delay

@Composable
fun BookingModeSwitcher(
  selectedMode: RiderBookingMode,
  sharedRidesCount: Int,
  copy: LocalizedCopy,
  onSelectMode: (RiderBookingMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().testTag("booking_mode_switcher"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      ModeTabButton(
        selected = selectedMode == RiderBookingMode.INSTANT,
        label = copy.bookingModeInstantLabel,
        icon = Icons.Rounded.Bolt,
        testTag = "mode_tab_instant",
        onClick = { onSelectMode(RiderBookingMode.INSTANT) },
        modifier = Modifier.weight(1f),
      )
      ModeTabButton(
        selected = selectedMode == RiderBookingMode.SHARED,
        label = "${copy.bookingModeSharedLabel} ($sharedRidesCount)",
        icon = Icons.Rounded.DirectionsCar,
        testTag = "mode_tab_shared",
        onClick = { onSelectMode(RiderBookingMode.SHARED) },
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun ModeTabButton(
  selected: Boolean,
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier.heightIn(min = 48.dp).testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun InstantRideDispatchCard(
  pickupLocation: PlaceLocation?,
  dropLocation: PlaceLocation?,
  routeEstimate: RouteEstimate?,
  sameLocationError: Boolean,
  selectedVehicle: VehiclePreference,
  seatsRequested: Int,
  pickupNote: String,
  isSending: Boolean,
  errorMessage: String?,
  sharedMatchesCount: Int,
  language: AppLanguage,
  copy: LocalizedCopy,
  onSelectVehicle: (VehiclePreference) -> Unit,
  onSeatsChanged: (Int) -> Unit,
  onPickupNoteChanged: (String) -> Unit,
  onRequestRide: () -> Unit,
  onSwitchToShared: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val readyToRequest = pickupLocation != null && dropLocation != null && !sameLocationError
  val fareVehicle = selectedVehicle.toVehicleTypeOrNull() ?: VehicleType.AUTO
  val distanceKm = routeEstimate?.distanceKm ?: 3.0
  val unitFare = DriverRideUtils.suggestedPerSeatFare(fareVehicle, distanceKm)
  val totalEstimatedFare = (unitFare * seatsRequested).coerceAtLeast(10)
  val maxSeats = selectedVehicle.toVehicleTypeOrNull()?.let { DriverRideUtils.maxSeatsForVehicle(it) } ?: 6

  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = modifier.fillMaxWidth().testTag("instant_dispatch_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(40.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Bolt,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = copy.instantDispatchTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = copy.instantDispatchSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Vehicle preference chips
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        VehiclePreference.entries.forEach { pref ->
          val label =
            when (pref) {
              VehiclePreference.ANY -> copy.instantVehicleAnyLabel
              else -> pref.toVehicleTypeOrNull()?.label(language) ?: pref.firestoreValue
            }
          FilterChip(
            selected = selectedVehicle == pref,
            onClick = { onSelectVehicle(pref) },
            label = {
              Text(
                text = label,
                fontWeight = if (selectedVehicle == pref) FontWeight.Bold else FontWeight.Medium,
              )
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag("dispatch_vehicle_${pref.firestoreValue.lowercase()}"),
          )
        }
      }

      // Seats stepper + Estimated fare readout
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { onSeatsChanged((seatsRequested - 1).coerceAtLeast(1)) },
              enabled = seatsRequested > 1,
              modifier = Modifier.testTag("dispatch_seats_minus"),
            ) {
              Icon(imageVector = Icons.Rounded.Remove, contentDescription = "Decrease seats")
            }
            Text(
              text = "$seatsRequested",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.ExtraBold,
              modifier = Modifier.padding(horizontal = 6.dp),
            )
            IconButton(
              onClick = { onSeatsChanged((seatsRequested + 1).coerceAtMost(maxSeats)) },
              enabled = seatsRequested < maxSeats,
              modifier = Modifier.testTag("dispatch_seats_plus"),
            ) {
              Icon(imageVector = Icons.Rounded.Add, contentDescription = "Increase seats")
            }
          }

          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = if (readyToRequest) "₹$totalEstimatedFare" else "—",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text =
                if (readyToRequest && routeEstimate != null) {
                  "${"%.1f".format(routeEstimate.distanceKm)} km • ~${routeEstimate.durationMinutes} min"
                } else {
                  copy.dialogTotalFare
                },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      OutlinedTextField(
        value = pickupNote,
        onValueChange = { onPickupNoteChanged(it.take(120)) },
        placeholder = { Text(copy.instantPickupNotePlaceholder) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("dispatch_pickup_note_input"),
      )

      if (!errorMessage.isNullOrBlank()) {
        Text(
          text = errorMessage,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.error,
        )
      } else if (!readyToRequest && !sameLocationError) {
        Text(
          text = copy.requestNeedRouteHint,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Button(
        onClick = onRequestRide,
        enabled = readyToRequest && !isSending,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("request_instant_ride_button"),
      ) {
        if (isSending) {
          CircularProgressIndicator(
            color = MaterialTheme.colorScheme.onPrimary,
            strokeWidth = 2.5.dp,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(copy.requestingRideLabel, fontWeight = FontWeight.Bold)
        } else {
          Icon(imageVector = Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text =
              if (readyToRequest) "${copy.requestInstantRideButton} • ₹$totalEstimatedFare"
              else copy.requestInstantRideButton,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
          )
        }
      }

      if (sharedMatchesCount > 0) {
        Surface(
          onClick = onSwitchToShared,
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("switch_to_shared_banner"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Route,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text =
                if (language == AppLanguage.HINDI) {
                  "$sharedMatchesCount शेयर्ड सवारियाँ भी इस रास्ते पर उपलब्ध हैं"
                } else {
                  "$sharedMatchesCount shared ride(s) also go along your route"
                },
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }
  }
}

@Composable
fun FindingDriverRadarCard(
  request: RideRequestDoc,
  copy: LocalizedCopy,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(request.requestId, request.expiresAtMs) {
    while (true) {
      nowMs = System.currentTimeMillis()
      if (request.expiresAtMs > 0L && nowMs >= request.expiresAtMs) break
      delay(1000L)
    }
  }

  val remainingSecs = ((request.expiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
  val mins = remainingSecs / 60L
  val secs = remainingSecs % 60L
  val timerLabel = "%02d:%02d".format(mins, secs)

  val pulse = rememberInfiniteTransition(label = "radar_pulse")
  val scale by pulse.animateFloat(
    initialValue = 0.85f,
    targetValue = 1.35f,
    animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Restart),
    label = "pulse_scale",
  )
  val alpha by pulse.animateFloat(
    initialValue = 0.55f,
    targetValue = 0f,
    animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Restart),
    label = "pulse_alpha",
  )

  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
    modifier = modifier.fillMaxWidth().testTag("finding_driver_radar_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.size(72.dp)) {
        Box(
          modifier =
            Modifier
              .size(60.dp)
              .scale(scale)
              .alpha(alpha)
              .background(MaterialTheme.colorScheme.primary, CircleShape)
        )
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(48.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Radar,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(26.dp),
            )
          }
        }
      }

      Text(
        text = copy.findingDriverTitle,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
      )
      Text(
        text = "${request.fromName} → ${request.toName}",
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = copy.findingDriverSubtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
      )

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surface,
        ) {
          Text(
            text = "${request.seatsRequested} seat • ₹${request.estimatedFare}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surface,
        ) {
          Text(
            text = timerLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }

      OutlinedButton(
        onClick = onCancel,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("cancel_instant_request_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = copy.cancelRequestButton,
          color = MaterialTheme.colorScheme.error,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}
