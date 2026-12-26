package com.example.ui.driver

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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.TripOrigin
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.RideRequestDoc
import com.example.domain.CorridorRequestMatch
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.ui.viewmodel.MapsReturnPhase
import com.example.ui.viewmodel.PendingMapsReturnState

@Composable
fun WelcomeBackFromMapsBanner(
  returnState: PendingMapsReturnState,
  copy: LocalizedCopy,
  onPrimaryAction: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = VerifiedBadgeBg),
    border = BorderStroke(1.5.dp, VerifiedBadgeFg.copy(alpha = 0.6f)),
    modifier = modifier.fillMaxWidth().testTag("welcome_back_maps_banner"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector =
          if (returnState.phase == MapsReturnPhase.TO_PICKUP) Icons.Rounded.Lock
          else Icons.Rounded.CheckCircle,
        contentDescription = null,
        tint = VerifiedBadgeFg,
        modifier = Modifier.size(24.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = copy.welcomeBackMapsTitle,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.ExtraBold,
          color = VerifiedBadgeFg,
        )
        Text(
          text = returnState.label,
          style = MaterialTheme.typography.bodySmall,
          color = VerifiedBadgeFg.copy(alpha = 0.9f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Button(
        onClick = onPrimaryAction,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier.heightIn(min = 48.dp).testTag("welcome_back_maps_action"),
      ) {
        Text(
          text =
            if (returnState.phase == MapsReturnPhase.TO_PICKUP) copy.welcomeBackPickupAction
            else copy.welcomeBackDropAction,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
        )
      }
      IconButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("welcome_back_maps_dismiss"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = copy.dismissBannerButton,
          tint = VerifiedBadgeFg,
        )
      }
    }
  }
}

@Composable
fun NearbyRequestsHeader(
  count: Int,
  isCorridorMode: Boolean,
  copy: LocalizedCopy,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().padding(top = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.weight(1f),
    ) {
      Icon(
        imageVector = if (isCorridorMode) Icons.Rounded.Route else Icons.Rounded.Radar,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Column {
        Text(
          text = "${copy.nearbyRequestsSectionTitle} ($count)",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = if (isCorridorMode) copy.nearbyRequestsOnRouteBadge else copy.alongRouteStopsHint,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IncomingRideRequestCard(
  match: CorridorRequestMatch,
  language: AppLanguage,
  copy: LocalizedCopy,
  isAccepting: Boolean,
  onAccept: (RideRequestDoc) -> Unit,
  onSkip: (RideRequestDoc) -> Unit,
  onOpenMaps: (RideRequestDoc) -> Unit,
  modifier: Modifier = Modifier,
) {
  val req = match.request
  val corridorBadge = match.formattedCorridorBadge(language)
  val distLabel = match.formattedDistanceLabel(language)

  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border =
      BorderStroke(
        width = 1.5.dp,
        color =
          if (match.isOnActiveRoute) VerifiedBadgeFg.copy(alpha = 0.55f)
          else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
      ),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    modifier = modifier.fillMaxWidth().testTag("incoming_request_card_${req.requestId}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = req.passengerName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Text(
                text = distLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
            if (corridorBadge != null) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = VerifiedBadgeBg,
                border = BorderStroke(1.dp, VerifiedBadgeFg.copy(alpha = 0.4f)),
              ) {
                Text(
                  text = corridorBadge,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = VerifiedBadgeFg,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondary,
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = "₹${req.estimatedFare}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.onSecondary,
            )
            Text(
              text = "${req.seatsRequested} ${copy.postRideSeatsBookedSuffix}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondary,
            )
          }
        }
      }

      // Route summary
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Icon(
            imageVector = Icons.Rounded.TripOrigin,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = req.fromName,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
          )
        }
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
          contentDescription = null,
          modifier = Modifier.size(16.dp).align(Alignment.CenterVertically),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Icon(
            imageVector = Icons.Rounded.LocationOn,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = req.toName,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      if (req.pickupNote.isNotBlank()) {
        Text(
          text = "${copy.postRidePickupNotePrefix} ${req.pickupNote}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = { onSkip(req) },
          enabled = !isAccepting,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("skip_request_${req.requestId}"),
        ) {
          Text(copy.skipRideRequestButton, fontWeight = FontWeight.Bold)
        }

        FilledTonalButton(
          onClick = { onOpenMaps(req) },
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("maps_request_${req.requestId}"),
        ) {
          Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(copy.navigatePickupButton, fontWeight = FontWeight.Bold, maxLines = 1)
        }

        Button(
          onClick = { onAccept(req) },
          enabled = !isAccepting,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("accept_request_${req.requestId}"),
        ) {
          if (isAccepting) {
            CircularProgressIndicator(
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(copy.acceptingRequestLabel, fontWeight = FontWeight.Bold, maxLines = 1)
          } else {
            Text(
              text = copy.acceptRideRequestButton,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.ExtraBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}
