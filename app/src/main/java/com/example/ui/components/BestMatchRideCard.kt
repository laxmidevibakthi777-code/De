package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.domain.SmartMatchReason
import com.example.domain.SmartMatchedRide
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BestMatchRideCard(
  smartMatch: SmartMatchedRide,
  distanceLabel: String,
  bookedSeatsCount: Int,
  isOwnRide: Boolean,
  language: AppLanguage,
  copy: LocalizedCopy,
  onCardClick: () -> Unit,
  onBookClick: () -> Unit,
  onCallClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ride = smartMatch.ride
  val isFallback = smartMatch.isNearestFallback
  val reasonLabel =
    when (smartMatch.reason) {
      SmartMatchReason.MOVING_NOW -> copy.smartReasonMovingNow
      SmartMatchReason.EXACT_ROUTE -> copy.smartReasonExactCorridor
      SmartMatchReason.FASTEST -> copy.smartReasonFastest
      SmartMatchReason.BEST_VALUE -> copy.smartReasonBestValue
      SmartMatchReason.CLOSEST -> copy.smartReasonClosest
      SmartMatchReason.NEAREST_FALLBACK -> copy.smartReasonNearestFallback
    }
  val accentColor = if (isFallback) SeatLowAmber else MaterialTheme.colorScheme.primary
  val containerBg =
    if (isFallback) SeatLowAmber.copy(alpha = 0.10f)
    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)

  Card(
    onClick = onCardClick,
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = containerBg),
    border = BorderStroke(2.dp, accentColor),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    modifier = modifier.fillMaxWidth().testTag("best_match_ride_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Top badge row: Auto-Picked Best Match (or Nearest Off-Path Fallback) + Score/Detour pill
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (isFallback) SeatLowAmber.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primary,
          border = if (isFallback) BorderStroke(1.dp, SeatLowAmber.copy(alpha = 0.6f)) else null,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = if (isFallback) Icons.AutoMirrored.Rounded.AltRoute else Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = if (isFallback) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = if (isFallback) copy.nearestFallbackBestMatchBadge else copy.smartBestMatchBadge,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (isFallback) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (isFallback) SeatLowAmber.copy(alpha = 0.16f) else VerifiedBadgeBg,
        ) {
          Text(
            text =
              if (isFallback) copy.offPathDetourBadge(smartMatch.offPathDetourKm)
              else "${smartMatch.score}% ${copy.smartMatchScoreSuffix}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = if (isFallback) MaterialTheme.colorScheme.onSurface else VerifiedBadgeFg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      // Driver identity & fare
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = ride.displayDriverName(language),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (ride.isVerified) {
              Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = VerifiedBadgeFg,
                modifier = Modifier.size(16.dp),
              )
            }
          }
          Text(
            text = "${ride.vehicleType.shortChipLabel(language)} • ${ride.vehicleNumber}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = "₹${ride.pricePerSeat}",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
          )
          if (ride.isInProgress) {
            Text(
              text = copy.smartTripLiveBadge,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = VerifiedBadgeFg,
            )
          }
        }
      }

      // Route endpoints + matched intermediate segment
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "${ride.pickupLocation.displayName(language)} → ${ride.dropLocation.displayName(language)}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          smartMatch.matchedSegmentLabel?.let { segment ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Route,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = "${copy.smartAlongSegmentPrefix} $segment",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      // Objective auto-calculated metrics: ETA, distance, speed, seats, reason
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        SmartMetricChip(
          icon = Icons.Rounded.Schedule,
          text = "${copy.smartEtaPickupPrefix}: ${smartMatch.formattedEtaLabel(language)}",
        )
        SmartMetricChip(
          icon = Icons.Rounded.NearMe,
          text = distanceLabel,
        )
        if ((ride.driverSpeedKmh ?: 0.0) >= 5.0) {
          SmartMetricChip(
            icon = Icons.Rounded.Speed,
            text = smartMatch.formattedSpeedLabel(language, copy.smartStationaryLabel),
          )
        }
        SmartMetricChip(
          icon = Icons.Rounded.EventSeat,
          text = "${ride.availableSeats}/${ride.totalSeats}",
        )
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
          Text(
            text = reasonLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      if (bookedSeatsCount > 0) {
        Text(
          text = copy.alreadyBookedSummary(bookedSeatsCount, ride.availableSeats),
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = VerifiedBadgeFg,
        )
      }

      // Action row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onCallClick,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("best_match_call_${ride.id}"),
        ) {
          Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(copy.callDriverButton, fontWeight = FontWeight.Bold)
        }
        Button(
          onClick = onBookClick,
          enabled = !isOwnRide && ride.availableSeats > 0,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("book_seat_${ride.id}"),
        ) {
          Text(
            text = if (isOwnRide) copy.ownRideBadgeLabel else copy.smartBookBestMatchButton,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun SmartMetricChip(
  icon: ImageVector,
  text: String,
) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
