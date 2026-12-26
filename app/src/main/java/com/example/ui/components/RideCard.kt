package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.TripOrigin
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Savings
import com.example.data.model.AppLanguage
import com.example.data.model.RidePost
import com.example.domain.RideBadgeSet
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.SeatAvailableGreen
import com.example.ui.theme.SeatEmptyDot
import com.example.ui.theme.SeatFullRed
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.util.ImageCompressionHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RideCard(
  ride: RidePost,
  language: AppLanguage,
  copy: LocalizedCopy,
  bookedSeatsCount: Int,
  pickupDistanceLabel: String? = null,
  isLiveDistance: Boolean = false,
  isOwnRide: Boolean = false,
  isSelected: Boolean = false,
  badges: RideBadgeSet = RideBadgeSet(),
  routeMatchBadge: String? = null,
  onCardClick: () -> Unit = {},
  onBookClick: () -> Unit,
  onCallClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val borderColor =
    when {
      isSelected -> MaterialTheme.colorScheme.secondary
      bookedSeatsCount > 0 -> MaterialTheme.colorScheme.primary
      else -> MaterialTheme.colorScheme.outlineVariant
    }

  val driverAvatarBitmap =
    remember(ride.driverSelfieBase64) {
      ImageCompressionHelper.decodeBase64ToBitmap(ride.driverSelfieBase64)?.asImageBitmap()
    }

  Card(
    onClick = onCardClick,
    modifier = modifier.fillMaxWidth().testTag("ride_card_${ride.id}"),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(if (isSelected || bookedSeatsCount > 0) 2.5.dp else 1.5.dp, borderColor),
    elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 6.dp else 3.dp),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Top row: Driver Selfie + Name + Verified Shield + Pickup Distance vs Amber Fare Pill
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f).padding(end = 10.dp),
        ) {
          if (driverAvatarBitmap != null) {
            Image(
              bitmap = driverAvatarBitmap,
              contentDescription = ride.displayDriverName(language),
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(46.dp).clip(CircleShape),
            )
          } else {
            Box(
              modifier =
                Modifier
                  .size(46.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primaryContainer),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp),
              )
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
              text = ride.displayDriverName(language),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val villageText = ride.displayDriverVillage(language).trim()
            if (villageText.isNotBlank()) {
              Text(
                text = villageText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              if (ride.isVerified) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = VerifiedBadgeBg,
                  border = BorderStroke(1.dp, VerifiedBadgeFg.copy(alpha = 0.35f)),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.VerifiedUser,
                      contentDescription = stringResource(R.string.cd_verified_driver),
                      tint = VerifiedBadgeFg,
                      modifier = Modifier.size(13.dp),
                    )
                    Text(
                      text = copy.verifiedDriverBadge,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = VerifiedBadgeFg,
                      maxLines = 1,
                    )
                  }
                }
              }

              if (isOwnRide) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.secondaryContainer,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                  modifier = Modifier.testTag("own_ride_badge_${ride.id}"),
                ) {
                  Text(
                    text = copy.ownRideBadgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }

              if (!pickupDistanceLabel.isNullOrBlank()) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color =
                    if (isLiveDistance) VerifiedBadgeBg
                    else MaterialTheme.colorScheme.primaryContainer,
                  border =
                    if (isLiveDistance) BorderStroke(1.dp, VerifiedBadgeFg.copy(alpha = 0.35f))
                    else null,
                  modifier =
                    Modifier.testTag(
                      if (isLiveDistance) "live_driver_distance_${ride.id}"
                      else "stand_distance_${ride.id}"
                    ),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.NearMe,
                      contentDescription = null,
                      tint =
                        if (isLiveDistance) VerifiedBadgeFg
                        else MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(12.dp),
                    )
                    Text(
                      text = pickupDistanceLabel,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color =
                        if (isLiveDistance) VerifiedBadgeFg
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                      maxLines = 1,
                    )
                  }
                }
              }

              if (badges.isCheapest) {
                SmartRideBadgePill(
                  label = copy.badgeCheapest,
                  icon = Icons.Rounded.Savings,
                  containerColor = VerifiedBadgeBg,
                  contentColor = VerifiedBadgeFg,
                  testTag = "badge_cheapest_${ride.id}",
                )
              }
              if (badges.isFastest) {
                SmartRideBadgePill(
                  label = copy.badgeFastest,
                  icon = Icons.Rounded.Bolt,
                  containerColor = MaterialTheme.colorScheme.secondaryContainer,
                  contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                  testTag = "badge_fastest_${ride.id}",
                )
              }
              if (badges.isClosest) {
                SmartRideBadgePill(
                  label = copy.badgeClosest,
                  icon = Icons.Rounded.NearMe,
                  containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                  contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                  testTag = "badge_closest_${ride.id}",
                )
              }
              if (!routeMatchBadge.isNullOrBlank()) {
                SmartRideBadgePill(
                  label = routeMatchBadge,
                  icon = Icons.Rounded.TripOrigin,
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  testTag = "route_match_badge_${ride.id}",
                )
              }
            }
          }
        }

        // Bold Amber ₹ Per-Seat Fare Pill
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.secondary,
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.25f)),
          shadowElevation = 2.dp,
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = "₹${ride.pricePerSeat}",
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.onSecondary,
            )
            Text(
              text = copy.perSeatSuffix,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSecondary,
            )
          }
        }
      }

      // Vehicle type chip + Authentic Indian Number Plate
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = ride.vehicleType.icon,
              contentDescription = stringResource(R.string.cd_vehicle_icon),
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = ride.vehicleType.label(language),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        IndianNumberPlateBadge(
          vehicleNumber = ride.vehicleNumber,
          vehicleType = ride.vehicleType,
        )
      }

      // Highlighted Pan-India Route Corridor (Pickup -> Drop)
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.TripOrigin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp),
              )
              Text(
                text = ride.pickupLocation.displayName(language),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }

            ride.intermediateStops.forEachIndexed { idx, stop ->
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(15.dp).align(Alignment.CenterVertically),
              )
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("ride_card_stop_${ride.id}_$idx"),
              ) {
                Text(
                  text = "${idx + 1}. ${stop.displayName(language)}",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
              }
            }

            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(17.dp).align(Alignment.CenterVertically),
            )

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(19.dp),
              )
              Text(
                text = ride.dropLocation.displayName(language),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.AccessTime,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = ride.displayDepartureTime(language),
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Seat availability bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        SeatIndicator(
          availableSeats = ride.availableSeats,
          totalSeats = ride.totalSeats,
          label = copy.seatsAvailableLabel(ride.availableSeats, ride.totalSeats),
        )

        if (bookedSeatsCount > 0) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = "${copy.bookedSessionBadge}: $bookedSeatsCount",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
      }

      // Primary action buttons (minimum 52.dp height for outdoor tapping)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onCallClick,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
          colors =
            ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
          modifier =
            Modifier
              .weight(0.9f)
              .heightIn(min = 52.dp)
              .testTag("call_driver_${ride.id}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Call,
            contentDescription = stringResource(R.string.cd_call_driver),
            modifier = Modifier.size(19.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = copy.callDriverButton,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Button(
          onClick = onBookClick,
          enabled = ride.availableSeats > 0 && !isOwnRide,
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
          modifier =
            Modifier
              .weight(1.25f)
              .heightIn(min = 52.dp)
              .testTag("book_seat_${ride.id}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.ConfirmationNumber,
            contentDescription = stringResource(R.string.cd_book_seat),
            modifier = Modifier.size(19.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text =
              when {
                isOwnRide -> copy.ownRideBadgeLabel
                ride.availableSeats > 0 -> copy.bookSeatButton
                else -> copy.fullSeatsLabel
              },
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

@Composable
private fun SeatIndicator(
  availableSeats: Int,
  totalSeats: Int,
  label: String,
) {
  val activeColor =
    when {
      availableSeats <= 0 -> SeatFullRed
      availableSeats == 1 -> SeatLowAmber
      else -> SeatAvailableGreen
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      for (index in 0 until totalSeats.coerceAtMost(7)) {
        val isOpen = index < availableSeats
        Box(
          modifier =
            Modifier
              .size(11.dp)
              .clip(CircleShape)
              .background(if (isOpen) activeColor else SeatEmptyDot)
        )
      }
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
      color = activeColor,
    )
  }
}

@Composable
private fun SmartRideBadgePill(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  containerColor: androidx.compose.ui.graphics.Color,
  contentColor: androidx.compose.ui.graphics.Color,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = containerColor,
    border = BorderStroke(1.dp, contentColor.copy(alpha = 0.3f)),
    modifier = Modifier.testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(12.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = contentColor,
        maxLines = 1,
      )
    }
  }
}
