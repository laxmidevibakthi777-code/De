package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.RidePost
import com.example.domain.PickupNotePresets
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SeatBookingBottomSheet(
  ride: RidePost,
  language: AppLanguage,
  copy: LocalizedCopy,
  isBookingInProgress: Boolean,
  soldOutError: String?,
  alreadyBookedSeats: Int = 0,
  isOffPathBooking: Boolean = false,
  offPathDetourKm: Double = 0.0,
  hasPickupLocation: Boolean = true,
  isRideUnavailable: Boolean = false,
  onRefreshRides: (() -> Unit)? = null,
  onDismiss: () -> Unit,
  onConfirm: (seatCount: Int, pickupNote: String) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedSeats by remember(ride.id) { mutableIntStateOf(1) }
  var pickupNote by remember(ride.id) { mutableStateOf("") }
  val canBookNow = !isRideUnavailable && ride.availableSeats > 0
  val maxSeats = ride.availableSeats.coerceAtLeast(1)
  LaunchedEffect(ride.availableSeats) {
    val clampMax = ride.availableSeats.coerceAtLeast(1)
    if (selectedSeats > clampMax) {
      selectedSeats = clampMax
    }
  }
  val totalFare = selectedSeats * ride.pricePerSeat

  ModalBottomSheet(
    onDismissRequest = { if (!isBookingInProgress) onDismiss() },
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .imePadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp)
          .testTag("seat_booking_bottom_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Title + Verified Driver Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = copy.dialogTitle,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "${ride.displayDriverName(language)} • ${ride.vehicleNumber}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (ride.isVerified) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = VerifiedBadgeBg,
            border = BorderStroke(1.dp, VerifiedBadgeFg.copy(alpha = 0.35f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = stringResource(R.string.cd_verified_driver),
                tint = VerifiedBadgeFg,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = copy.verifiedDriverBadge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = VerifiedBadgeFg,
              )
            }
          }
        }
      }

      // Route summary card
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = ride.pickupLocation.displayName(language),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = ride.dropLocation.displayName(language),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // Sold-out / unavailable / transaction error banner
      val effectiveErrorText =
        soldOutError
          ?: when {
            isRideUnavailable -> copy.bookingRideUnavailableAlert
            ride.availableSeats <= 0 -> copy.bookingSoldOutAlert
            else -> null
          }
      if (!effectiveErrorText.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
          modifier = Modifier.fillMaxWidth().testTag("booking_sold_out_alert"),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(24.dp),
              )
              Text(
                text = effectiveErrorText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
            if (!canBookNow && onRefreshRides != null) {
              OutlinedButton(
                onClick = onRefreshRides,
                shape = RoundedCornerShape(12.dp),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("booking_refresh_rides_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = copy.bookingRefreshRidesButton,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }

      if (alreadyBookedSeats > 0 && ride.availableSeats > 0) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = VerifiedBadgeBg,
          border = BorderStroke(1.dp, VerifiedBadgeFg.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth().testTag("already_booked_summary_banner"),
        ) {
          Text(
            text = copy.alreadyBookedSummary(alreadyBookedSeats, ride.availableSeats),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = VerifiedBadgeFg,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Seat count stepper
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = copy.dialogSelectSeats,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = copy.seatsAvailableLabel(ride.availableSeats, ride.totalSeats),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          FilledTonalIconButton(
            onClick = { if (selectedSeats > 1) selectedSeats -= 1 },
            enabled = !isBookingInProgress && canBookNow && selectedSeats > 1,
            modifier = Modifier.size(48.dp).testTag("decrease_seat_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Remove,
              contentDescription = stringResource(R.string.cd_decrease_seats),
            )
          }
          Text(
            text = "$selectedSeats",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.testTag("selected_seat_count_text"),
          )
          FilledTonalIconButton(
            onClick = { if (selectedSeats < maxSeats) selectedSeats += 1 },
            enabled = !isBookingInProgress && canBookNow && selectedSeats < maxSeats,
            modifier = Modifier.size(48.dp).testTag("increase_seat_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = stringResource(R.string.cd_increase_seats),
            )
          }
        }
      }

      if (!hasPickupLocation && canBookNow) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = SeatLowAmber.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, SeatLowAmber.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth().testTag("booking_no_pickup_pin_warning"),
        ) {
          Text(
            text = copy.bookingNoPickupPinWarning,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
          )
        }
      }

      // Optional pickup landmark note
      OutlinedTextField(
        value = pickupNote,
        onValueChange = { if (it.length <= 160) pickupNote = it },
        enabled = !isBookingInProgress && canBookNow,
        label = { Text(copy.bookingPickupNoteLabel) },
        placeholder = { Text(copy.bookingPickupNoteHint) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.EditLocationAlt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("booking_pickup_note_input"),
      )

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = copy.pickupNotePresetsLabel,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          PickupNotePresets.items.forEach { preset ->
            val label = preset.label(language)
            val isSelected = pickupNote.equals(label, ignoreCase = true)
            FilterChip(
              selected = isSelected,
              onClick = { pickupNote = if (isSelected) "" else label },
              enabled = !isBookingInProgress,
              label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
              modifier =
                Modifier
                  .heightIn(min = 48.dp)
                  .testTag("pickup_note_preset_${preset.id}"),
            )
          }
        }
      }

      if (isOffPathBooking) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = SeatLowAmber.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, SeatLowAmber.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth().testTag("booking_off_path_warning"),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.AltRoute,
              contentDescription = null,
              tint = SeatLowAmber,
              modifier = Modifier.size(20.dp).padding(top = 2.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = copy.bookingOffPathWarningTitle,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = copy.bookingOffPathWarningBody(offPathDetourKm),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Exact Cash / UPI payable amount banner
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.CurrencyRupee,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = copy.dialogTotalFare,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
              Text(
                text = "₹${ride.pricePerSeat} × $selectedSeats",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f),
              )
            }
            Text(
              text = "₹$totalFare",
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.testTag("booking_total_fare_text"),
            )
          }
          Text(
            text = copy.bookingPayCashUpiNote,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f),
          )
        }
      }

      // Action buttons (54.dp tall for outdoor rural tapping)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onDismiss,
          enabled = !isBookingInProgress,
          shape = RoundedCornerShape(14.dp),
          modifier =
            Modifier
              .weight(0.8f)
              .heightIn(min = 52.dp)
              .testTag("cancel_booking_button"),
        ) {
          Text(
            text = copy.dialogCancel,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Button(
          onClick = { onConfirm(selectedSeats, pickupNote.trim()) },
          enabled = !isBookingInProgress && canBookNow,
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier =
            Modifier
              .weight(1.35f)
              .heightIn(min = 54.dp)
              .testTag("confirm_booking_button"),
        ) {
          if (isBookingInProgress) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.5.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = copy.bookingConfirmingLabel,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.ConfirmationNumber,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = copy.dialogConfirm,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}
