package com.example.ui.driver

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.VehicleType
import com.example.domain.CorridorRequestMatch
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg

@Composable
fun DriverDutyPillSwitch(
  isOnline: Boolean,
  isUpdating: Boolean,
  copy: LocalizedCopy,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bgColor by
    animateColorAsState(
      targetValue = if (isOnline) VerifiedBadgeBg else MaterialTheme.colorScheme.surfaceVariant,
      animationSpec = tween(220),
      label = "duty_pill_bg",
    )
  val borderColor by
    animateColorAsState(
      targetValue = if (isOnline) VerifiedBadgeFg else MaterialTheme.colorScheme.outlineVariant,
      animationSpec = tween(220),
      label = "duty_pill_border",
    )
  val contentColor by
    animateColorAsState(
      targetValue = if (isOnline) VerifiedBadgeFg else MaterialTheme.colorScheme.onSurfaceVariant,
      animationSpec = tween(220),
      label = "duty_pill_fg",
    )

  Surface(
    onClick = onToggle,
    enabled = !isUpdating,
    shape = RoundedCornerShape(24.dp),
    color = bgColor,
    border = BorderStroke(1.5.dp, borderColor),
    modifier = modifier.heightIn(min = 48.dp).testTag("driver_duty_toggle_pill"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      if (isUpdating) {
        CircularProgressIndicator(
          modifier = Modifier.size(12.dp),
          strokeWidth = 2.dp,
          color = contentColor,
        )
      } else {
        Box(
          modifier =
            Modifier
              .size(10.dp)
              .clip(CircleShape)
              .background(contentColor),
        )
      }
      Text(
        text = if (isOnline) copy.dutyOnlineLabel else copy.dutyOfflineLabel,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        color = contentColor,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun DriverOfflineStateCard(
  vehicleType: VehicleType,
  copy: LocalizedCopy,
  onGoOnline: () -> Unit,
  onPostRoute: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = modifier.fillMaxWidth().testTag("driver_offline_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.size(72.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector =
              if (vehicleType == VehicleType.BIKE) Icons.Rounded.DirectionsBike
              else Icons.Rounded.LocalTaxi,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(34.dp),
          )
        }
      }
      Text(
        text = copy.dutyOfflineTitle,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Text(
        text = copy.dutyOfflineSubtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Button(
        onClick = onGoOnline,
        shape = RoundedCornerShape(16.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("driver_go_online_button"),
      ) {
        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = copy.dutyGoOnlineButton,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      }
      OutlinedButton(
        onClick = onPostRoute,
        shape = RoundedCornerShape(14.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("driver_offline_post_route_button"),
      ) {
        Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = copy.dutyPostRouteSecondary,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

@Composable
fun DriverOnlineRadarStrip(
  copy: LocalizedCopy,
  requestCount: Int,
  modifier: Modifier = Modifier,
) {
  val pulseTransition = rememberInfiniteTransition(label = "online_radar_pulse")
  val dotAlpha by
    pulseTransition.animateFloat(
      initialValue = 1f,
      targetValue = 0.35f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(900, easing = LinearEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "radar_dot_alpha",
    )

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = VerifiedBadgeBg,
    border = BorderStroke(1.dp, VerifiedBadgeFg.copy(alpha = 0.35f)),
    modifier = modifier.fillMaxWidth().testTag("driver_online_radar_strip"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f),
      ) {
        Box(
          modifier =
            Modifier
              .size(10.dp)
              .alpha(dotAlpha)
              .clip(CircleShape)
              .background(VerifiedBadgeFg),
        )
        Text(
          text = copy.dutyRadarStripLabel,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = VerifiedBadgeFg,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (requestCount > 0) {
        Surface(
          shape = CircleShape,
          color = VerifiedBadgeFg,
        ) {
          Text(
            text = "$requestCount",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = VerifiedBadgeBg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
          )
        }
      }
    }
  }
}

@Composable
fun DriverOnlineWaitingCard(
  copy: LocalizedCopy,
  onPostRoute: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().testTag("driver_online_waiting_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = VerifiedBadgeBg,
        modifier = Modifier.size(60.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.Radar,
            contentDescription = null,
            tint = VerifiedBadgeFg,
            modifier = Modifier.size(30.dp),
          )
        }
      }
      Text(
        text = copy.dutyWaitingTitle,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
      Text(
        text = copy.dutyWaitingSubtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      OutlinedButton(
        onClick = onPostRoute,
        shape = RoundedCornerShape(14.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("dashboard_post_ride_button"),
      ) {
        Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = copy.dutyPostRouteSecondary,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
fun IncomingRideRequestCard(
  match: CorridorRequestMatch,
  isAccepting: Boolean,
  nowMs: Long,
  language: AppLanguage,
  copy: LocalizedCopy,
  onAccept: () -> Unit,
  onSkip: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val req = match.request
  val remainingSeconds = ((req.expiresAtMs - nowMs) / 1000L).toInt().coerceAtLeast(0)
  val isUrgent = remainingSeconds in 1..20

  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, if (isUrgent) SeatLowAmber else MaterialTheme.colorScheme.primary),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = modifier.fillMaxWidth().testTag("incoming_request_card_${req.requestId}"),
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
        Text(
          text = req.passengerName,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = "₹${req.estimatedFare}",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.ExtraBold,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Text(
        text = "${req.fromName} → ${req.toName}",
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        RequestChip(
          icon = Icons.Rounded.NearMe,
          text = match.formattedDistanceLabel(language),
        )
        RequestChip(
          icon = Icons.Rounded.EventSeat,
          text = "${req.seatsRequested}",
        )
        if (remainingSeconds > 0) {
          RequestChip(
            icon = Icons.Rounded.Timer,
            text = "${remainingSeconds}s",
            highlight = isUrgent,
          )
        }
        match.formattedCorridorBadge(language)?.let { badge ->
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = VerifiedBadgeBg,
          ) {
            Text(
              text = badge,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = VerifiedBadgeFg,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onSkip,
          enabled = !isAccepting,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("skip_request_${req.requestId}"),
        ) {
          Text(copy.dutySkipButton, fontWeight = FontWeight.SemiBold)
        }
        Button(
          onClick = onAccept,
          enabled = !isAccepting,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("accept_request_${req.requestId}"),
        ) {
          if (isAccepting) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          } else {
            Text(copy.dutyAcceptButton, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun RequestChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  text: String,
  highlight: Boolean = false,
) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = if (highlight) SeatLowAmber.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (highlight) SeatLowAmber else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = if (highlight) SeatLowAmber else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}
