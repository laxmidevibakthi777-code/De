package com.example.ui.driver

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TripOrigin
import androidx.compose.material.icons.rounded.VerifiedUser
import com.example.util.UpiPaymentHelper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.DriverRideUtils
import com.example.data.model.RideBookingDoc
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.VehicleType
import com.example.ui.components.IndianNumberPlateBadge
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.ui.viewmodel.DriverRideUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriverDashboardScreen(
  uiState: DriverRideUiState,
  driverName: String,
  vehicleType: VehicleType,
  vehicleNumber: String,
  language: AppLanguage,
  copy: LocalizedCopy,
  onBackClick: () -> Unit,
  onOpenPostRide: () -> Unit,
  onCallPassenger: (String) -> Unit,
  onAcceptBooking: (RideBookingDoc) -> Unit = {},
  onDeclineBooking: (RideBookingDoc, () -> Unit) -> Unit = { _, _ -> },
  onVerifyBoardingPin: (RideBookingDoc, String, () -> Unit) -> Unit,
  onClearPinError: () -> Unit,
  onStartTrip: () -> Unit,
  onCompleteTrip: () -> Unit,
  onCancelRide: () -> Unit,
  driverUpiId: String? = null,
  onSaveDriverUpiId: ((String) -> Unit)? = null,
  onToggleLiveLocationSharing: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  var pinDialogBooking by remember { mutableStateOf<RideBookingDoc?>(null) }
  var declineDialogBooking by remember { mutableStateOf<RideBookingDoc?>(null) }
  var enteredPin by remember { mutableStateOf("") }
  var showCompleteDialog by remember { mutableStateOf(false) }
  var showCancelDialog by remember { mutableStateOf(false) }
  var qrDialogAmount by remember { mutableStateOf<Int?>(null) }
  var qrDialogSubtitle by remember { mutableStateOf("") }

  Box(
    modifier = modifier.fillMaxSize().testTag("driver_dashboard_screen"),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
      // Header bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        IconButton(
          onClick = onBackClick,
          modifier = Modifier.testTag("driver_dashboard_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.cd_back),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = copy.driverDashboardTitle,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "$driverName • ${vehicleType.shortChipLabel(language)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IndianNumberPlateBadge(vehicleNumber = vehicleNumber, vehicleType = vehicleType)
      }

      if (uiState.isLoadingActiveRide && uiState.activeRide == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
      } else {
        val activeRide = uiState.activeRide
        LazyColumn(
          modifier = Modifier.weight(1f).fillMaxWidth().testTag("driver_dashboard_list"),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (activeRide == null) {
            item(key = "empty_active_ride") {
              NoActiveRideCard(copy = copy, onPostRide = onOpenPostRide)
            }
          } else {
            item(key = "active_ride_summary") {
              val onboardCount =
                uiState.bookings.count { it.resolvedStatus() == BookingStatus.ONBOARD }
              ActiveRideHeroCard(
                ride = activeRide,
                totalCashToCollect = uiState.totalCashToCollect,
                onboardCount = onboardCount,
                isLiveSharingEnabled = uiState.isLiveLocationSharingEnabled,
                lastBroadcastTimestampMs = uiState.lastBroadcastTimestampMs,
                language = language,
                copy = copy,
                onToggleLiveSharing = onToggleLiveLocationSharing,
                onShowPaymentQr = {
                  qrDialogAmount = uiState.totalCashToCollect
                  qrDialogSubtitle = "${activeRide.fromName} → ${activeRide.toName}"
                },
              )
            }

            item(key = "manifest_header") {
              Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.People,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                  Text(
                    text = "${copy.passengerManifestTitle} (${uiState.bookings.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }

            if (uiState.bookings.isEmpty()) {
              item(key = "empty_manifest") {
                Card(
                  shape = RoundedCornerShape(16.dp),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = copy.passengerManifestEmptyTitle,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      textAlign = TextAlign.Center,
                    )
                    Text(
                      text = copy.passengerManifestEmptySubtitle,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      textAlign = TextAlign.Center,
                    )
                  }
                }
              }
            } else {
              items(items = uiState.bookings, key = { it.bookingId }) { booking ->
                PassengerManifestCard(
                  booking = booking,
                  isAccepting = uiState.acceptingBookingId == booking.bookingId,
                  isDeclining = uiState.decliningBookingId == booking.bookingId,
                  isVerifying = uiState.verifyingBookingId == booking.bookingId,
                  copy = copy,
                  onCallClick = { onCallPassenger(booking.passengerPhone) },
                  onShowQrClick = {
                    qrDialogAmount = booking.totalFare
                    qrDialogSubtitle = "${booking.passengerName} (${booking.seatsBooked} ${copy.postRideSeatsBookedSuffix})"
                  },
                  onAcceptClick = { onAcceptBooking(booking) },
                  onDeclineClick = { declineDialogBooking = booking },
                  onVerifyPinClick = {
                    onClearPinError()
                    enteredPin = ""
                    pinDialogBooking = booking
                  },
                )
              }
            }

            item(key = "bottom_spacer") {
              Spacer(modifier = Modifier.height(8.dp))
            }
          }
        }

        // Lifecycle Controls pinned at bottom when active ride exists
        if (activeRide != null) {
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (uiState.hasOnboardPassenger && activeRide.resolvedStatus() == RideLifecycleStatus.ACTIVE) {
                Text(
                  text = copy.cancelBlockedOnboardNote,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = SeatLowAmber,
                  modifier = Modifier.testTag("cancel_blocked_note"),
                )
              }

              when (activeRide.resolvedStatus()) {
                RideLifecycleStatus.ACTIVE -> {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    OutlinedButton(
                      onClick = { showCancelDialog = true },
                      enabled = !uiState.hasOnboardPassenger && !uiState.isUpdatingLifecycle,
                      shape = RoundedCornerShape(14.dp),
                      border =
                        BorderStroke(
                          1.5.dp,
                          if (!uiState.hasOnboardPassenger) MaterialTheme.colorScheme.error
                          else MaterialTheme.colorScheme.outlineVariant,
                        ),
                      colors =
                        ButtonDefaults.outlinedButtonColors(
                          contentColor = MaterialTheme.colorScheme.error,
                        ),
                      modifier =
                        Modifier
                          .weight(0.85f)
                          .heightIn(min = 52.dp)
                          .testTag("cancel_ride_button"),
                    ) {
                      Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(
                        text = copy.cancelRideButton,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }

                    Button(
                      onClick = onStartTrip,
                      enabled = !uiState.isUpdatingLifecycle,
                      shape = RoundedCornerShape(14.dp),
                      modifier =
                        Modifier
                          .weight(1.25f)
                          .heightIn(min = 52.dp)
                          .testTag("start_trip_button"),
                    ) {
                      if (uiState.isUpdatingLifecycle) {
                        CircularProgressIndicator(
                          strokeWidth = 2.dp,
                          color = MaterialTheme.colorScheme.onPrimary,
                          modifier = Modifier.size(18.dp),
                        )
                      } else {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                          text = copy.startTripButton,
                          style = MaterialTheme.typography.labelLarge,
                          fontWeight = FontWeight.Bold,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }
                }

                RideLifecycleStatus.IN_PROGRESS -> {
                  Button(
                    onClick = { showCompleteDialog = true },
                    enabled = !uiState.isUpdatingLifecycle,
                    shape = RoundedCornerShape(14.dp),
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = VerifiedBadgeFg,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                      ),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("complete_trip_button"),
                  ) {
                    if (uiState.isUpdatingLifecycle) {
                      CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp),
                      )
                    } else {
                      Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(
                        text = copy.completeTripButton,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                }

                else -> Unit
              }
            }
          }
        }
      }
    }
  }

  // Verify 4-digit Boarding PIN Dialog
  val dialogTarget = pinDialogBooking
  if (dialogTarget != null) {
    AlertDialog(
      onDismissRequest = { pinDialogBooking = null },
      modifier = Modifier.testTag("verify_pin_dialog"),
      title = { Text(copy.pinDialogTitle, fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "${dialogTarget.passengerName} • ${copy.pinDialogSubtitle}",
            style = MaterialTheme.typography.bodyMedium,
          )
          OutlinedTextField(
            value = enteredPin,
            onValueChange = { raw ->
              enteredPin = raw.filter { it.isDigit() }.take(4)
              onClearPinError()
            },
            singleLine = true,
            label = { Text(copy.pinDialogInputLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            isError = uiState.pinDialogError != null,
            supportingText = {
              when (uiState.pinDialogError) {
                "ACCEPT_FIRST" ->
                  Text(
                    text =
                      if (language == AppLanguage.HINDI) "पहले बुकिंग स्वीकार करें"
                      else "Accept booking before verifying PIN.",
                    color = MaterialTheme.colorScheme.error,
                  )
                "LOCKED_OUT" ->
                  Text(
                    text =
                      if (language == AppLanguage.HINDI) {
                        "कई गलत प्रयास। कृपया ${uiState.pinLockoutRemainingSeconds} सेकंड बाद पुनः प्रयास करें।"
                      } else {
                        "Too many wrong attempts. Try again in ${uiState.pinLockoutRemainingSeconds}s."
                      },
                    color = MaterialTheme.colorScheme.error,
                  )
                null -> Unit
                else -> Text(copy.pinDialogWrongError, color = MaterialTheme.colorScheme.error)
              }
            },
            modifier = Modifier.fillMaxWidth().testTag("verify_pin_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onVerifyBoardingPin(dialogTarget, enteredPin) {
              pinDialogBooking = null
            }
          },
          enabled = enteredPin.length == 4,
          modifier = Modifier.heightIn(min = 48.dp).testTag("verify_pin_confirm_button"),
        ) {
          Text(copy.pinDialogConfirmButton, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { pinDialogBooking = null }) {
          Text(copy.dialogCancel)
        }
      },
    )
  }

  if (showCompleteDialog) {
    AlertDialog(
      onDismissRequest = { showCompleteDialog = false },
      title = { Text(copy.confirmCompleteTitle, fontWeight = FontWeight.Bold) },
      text = {
        Text("${copy.confirmCompleteBody}\n\n${copy.expectedCollectionLabel}: ₹${uiState.totalCashToCollect}")
      },
      confirmButton = {
        Button(
          onClick = {
            showCompleteDialog = false
            onCompleteTrip()
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_complete_trip_button"),
        ) {
          Text(copy.completeTripButton, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showCompleteDialog = false }) { Text(copy.dialogCancel) }
      },
    )
  }

  if (showCancelDialog) {
    AlertDialog(
      onDismissRequest = { showCancelDialog = false },
      title = { Text(copy.confirmCancelTitle, fontWeight = FontWeight.Bold) },
      text = { Text(copy.confirmCancelBody) },
      confirmButton = {
        Button(
          onClick = {
            showCancelDialog = false
            onCancelRide()
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_cancel_ride_button"),
        ) {
          Text(copy.cancelRideButton, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showCancelDialog = false }) { Text(copy.dialogCancel) }
      },
    )
  }

  val targetDecline = declineDialogBooking
  if (targetDecline != null) {
    AlertDialog(
      onDismissRequest = { declineDialogBooking = null },
      title = { Text(copy.declineDialogTitle, fontWeight = FontWeight.Bold) },
      text = {
        Text("${targetDecline.passengerName} (${targetDecline.seatsBooked}) — ${copy.declineDialogBody}")
      },
      confirmButton = {
        Button(
          onClick = {
            onDeclineBooking(targetDecline) { declineDialogBooking = null }
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_decline_booking_button"),
        ) {
          Text(copy.declineDialogConfirm, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { declineDialogBooking = null },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(copy.dialogCancel)
        }
      },
    )
  }

  val showQrAmount = qrDialogAmount
  val currentActiveRide = uiState.activeRide
  if (showQrAmount != null && currentActiveRide != null) {
    DriverCollectionQrDialog(
      driverPhone = currentActiveRide.driverPhone,
      driverName = driverName,
      amount = showQrAmount,
      subtitle = qrDialogSubtitle,
      customVpa = driverUpiId,
      copy = copy,
      onSaveCustomVpa = onSaveDriverUpiId,
      onDismiss = { qrDialogAmount = null },
    )
  }
}

@Composable
private fun NoActiveRideCard(
  copy: LocalizedCopy,
  onPostRide: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    modifier = Modifier.fillMaxWidth().testTag("no_active_ride_card"),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(68.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.Route,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(34.dp),
          )
        }
      }
      Text(
        text = copy.noActiveRideTitle,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
      Text(
        text = copy.noActiveRideSubtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Button(
        onClick = onPostRide,
        shape = RoundedCornerShape(16.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag("dashboard_post_ride_button"),
      ) {
        Icon(Icons.Rounded.AddCircle, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = copy.driverPostRideButton,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveRideHeroCard(
  ride: RideDoc,
  totalCashToCollect: Int,
  onboardCount: Int = 0,
  isLiveSharingEnabled: Boolean = true,
  lastBroadcastTimestampMs: Long = 0L,
  language: AppLanguage,
  copy: LocalizedCopy,
  onToggleLiveSharing: (() -> Unit)? = null,
  onShowPaymentQr: () -> Unit = {},
) {
  val isLive = ride.resolvedStatus() == RideLifecycleStatus.ACTIVE
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(2.dp, if (isLive) VerifiedBadgeFg else SeatLowAmber),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    modifier = Modifier.fillMaxWidth().testTag("active_ride_hero_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = if (isLive) VerifiedBadgeBg else MaterialTheme.colorScheme.secondaryContainer,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = if (isLive) Icons.Rounded.VerifiedUser else Icons.Rounded.PlayArrow,
              contentDescription = null,
              tint = if (isLive) VerifiedBadgeFg else SeatLowAmber,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = if (isLive) copy.liveOnMapBadge else copy.tripInProgressBadge,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = if (isLive) VerifiedBadgeFg else SeatLowAmber,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondary,
        ) {
          Text(
            text = "₹${ride.pricePerSeat} ${copy.perSeatSuffix}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Icon(Icons.Rounded.TripOrigin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
          Text(ride.fromName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp).align(Alignment.CenterVertically))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
          Text(ride.toName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
      }

      if (ride.landmarkNote.isNotBlank()) {
        Text(
          text = ride.landmarkNote,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
          Text(
            text = DriverRideUtils.formatDepartureTime(ride.departureTimestamp, language),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Text(
          text = copy.routeDurationSummary(ride.distanceKm, ride.durationMins),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Compact 3-metric earnings & trip status strip
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth().testTag("driver_stats_strip"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 8.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = "${ride.bookedSeatsCount()}/${ride.totalSeats}",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = copy.driverStatBookedLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
          Box(
            modifier =
              Modifier
                .width(1.dp)
                .height(28.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
          )
          Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = "₹$totalCashToCollect",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.ExtraBold,
              color = VerifiedBadgeFg,
            )
            Text(
              text = copy.driverStatFareLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
          Box(
            modifier =
              Modifier
                .width(1.dp)
                .height(28.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
          )
          Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = "$onboardCount",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = copy.driverStatOnboardLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
        }
      }

      Surface(
        onClick = { onToggleLiveSharing?.invoke() },
        enabled = onToggleLiveSharing != null,
        shape = RoundedCornerShape(12.dp),
        color =
          if (isLiveSharingEnabled) VerifiedBadgeBg
          else MaterialTheme.colorScheme.surfaceVariant,
        border =
          BorderStroke(
            1.dp,
            if (isLiveSharingEnabled) VerifiedBadgeFg.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant,
          ),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("driver_live_gps_toggle"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector =
              if (isLiveSharingEnabled) Icons.Rounded.MyLocation else Icons.Rounded.LocationOff,
            contentDescription = null,
            tint =
              if (isLiveSharingEnabled) VerifiedBadgeFg
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text =
                if (isLiveSharingEnabled) copy.driverLiveGpsActiveLabel
                else copy.driverLiveGpsPausedLabel,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color =
                if (isLiveSharingEnabled) VerifiedBadgeFg
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text =
                if (isLiveSharingEnabled) {
                  if (lastBroadcastTimestampMs > 0L) {
                    "${copy.liveTrackingUpdatedPrefix} ${DriverRideUtils.formatTrackingFreshness(lastBroadcastTimestampMs, System.currentTimeMillis(), language)}"
                  } else {
                    copy.driverLiveGpsToggleOnDesc
                  }
                } else {
                  copy.driverLiveGpsToggleOffDesc
                },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Surface(
            shape = RoundedCornerShape(8.dp),
            color =
              if (isLiveSharingEnabled) VerifiedBadgeFg
              else MaterialTheme.colorScheme.outline,
          ) {
            Text(
              text = if (isLiveSharingEnabled) "ON" else "OFF",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
      }

      if (totalCashToCollect > 0) {
        Button(
          onClick = onShowPaymentQr,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("show_total_qr_button"),
        ) {
          Icon(Icons.Rounded.QrCode, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "${copy.showQrCodeButton} (₹$totalCashToCollect)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PassengerManifestCard(
  booking: RideBookingDoc,
  isAccepting: Boolean,
  isDeclining: Boolean,
  isVerifying: Boolean,
  copy: LocalizedCopy,
  onCallClick: () -> Unit,
  onShowQrClick: () -> Unit,
  onAcceptClick: () -> Unit,
  onDeclineClick: () -> Unit,
  onVerifyPinClick: () -> Unit,
) {
  val status = booking.resolvedStatus()
  val statusLabel =
    when (status) {
      BookingStatus.CONFIRMED -> copy.boardingStatusWaiting
      BookingStatus.ACCEPTED -> copy.boardingStatusAccepted
      BookingStatus.ONBOARD -> copy.boardingStatusOnboard
      BookingStatus.COMPLETED -> copy.boardingStatusCompleted
      BookingStatus.CANCELLED -> copy.boardingStatusCancelled
    }
  val statusBg =
    when (status) {
      BookingStatus.ONBOARD, BookingStatus.COMPLETED -> VerifiedBadgeBg
      BookingStatus.ACCEPTED -> MaterialTheme.colorScheme.primaryContainer
      BookingStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer
      BookingStatus.CONFIRMED -> MaterialTheme.colorScheme.secondaryContainer
    }
  val statusFg =
    when (status) {
      BookingStatus.ONBOARD, BookingStatus.COMPLETED -> VerifiedBadgeFg
      BookingStatus.ACCEPTED -> MaterialTheme.colorScheme.onPrimaryContainer
      BookingStatus.CANCELLED -> MaterialTheme.colorScheme.error
      BookingStatus.CONFIRMED -> MaterialTheme.colorScheme.onSecondaryContainer
    }

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth().testTag("passenger_card_${booking.bookingId}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = booking.passengerName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = booking.passengerPhone,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(shape = RoundedCornerShape(12.dp), color = statusBg) {
          Text(
            text = statusLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = statusFg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      if (booking.pickupNote.isNotBlank()) {
        Text(
          text = "${copy.postRidePickupNotePrefix} ${booking.pickupNote}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        ) {
          Text(
            text = "${booking.seatsBooked} ${copy.postRideSeatsBookedSuffix}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
          Text(
            text = "${copy.postRideCollectFarePrefix} ₹${booking.totalFare}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onCallClick,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("call_passenger_${booking.bookingId}"),
        ) {
          Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = copy.callPassengerButton,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (status == BookingStatus.ACCEPTED) {
          Button(
            onClick = onVerifyPinClick,
            enabled = !isVerifying,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            modifier =
              Modifier
                .weight(1.25f)
                .heightIn(min = 48.dp)
                .testTag("verify_pin_${booking.bookingId}"),
          ) {
            if (isVerifying) {
              CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp),
              )
            } else {
              Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = copy.verifyBoardingPinButton,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      if (status == BookingStatus.CONFIRMED) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onDeclineClick,
            enabled = !isAccepting && !isDeclining,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            modifier =
              Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("decline_booking_${booking.bookingId}"),
          ) {
            if (isDeclining) {
              CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
              )
            } else {
              Text(
                text = copy.declineBookingButton,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Button(
            onClick = onAcceptClick,
            enabled = !isAccepting && !isDeclining,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            modifier =
              Modifier
                .weight(1.35f)
                .heightIn(min = 48.dp)
                .testTag("accept_booking_${booking.bookingId}"),
          ) {
            if (isAccepting) {
              CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp),
              )
            } else {
              Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = copy.acceptBookingButton,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      if (booking.totalFare > 0 && status != BookingStatus.CANCELLED) {
        OutlinedButton(
          onClick = onShowQrClick,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("show_booking_qr_${booking.bookingId}"),
        ) {
          Icon(Icons.Rounded.QrCode, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "${copy.showQrCodeButton} (₹${booking.totalFare})",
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
private fun DriverCollectionQrDialog(
  driverPhone: String,
  driverName: String,
  amount: Int,
  subtitle: String,
  customVpa: String?,
  copy: LocalizedCopy,
  onSaveCustomVpa: ((String) -> Unit)?,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val resolvedVpa =
    remember(driverPhone, customVpa) {
      UpiPaymentHelper.resolveDriverVpa(driverPhone, customVpa)
    }
  var isEditingVpa by remember { mutableStateOf(false) }
  var vpaInput by remember(resolvedVpa) { mutableStateOf(resolvedVpa) }
  var vpaCopiedNotice by remember { mutableStateOf(false) }

  val qrBitmap =
    remember(resolvedVpa, driverPhone, driverName, amount) {
      UpiPaymentHelper.generateUpiQrBitmap(
        driverPhone = driverPhone,
        driverName = driverName,
        amount = amount,
        customVpa = resolvedVpa,
        sizePx = 512,
      )
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(copy.driverQrDialogTitle, fontWeight = FontWeight.Bold)
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (subtitle.isNotBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
          modifier = Modifier.size(180.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().padding(12.dp),
          ) {
            if (qrBitmap != null) {
              Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = copy.driverQrDialogTitle,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Text(
                text = resolvedVpa,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
              )
            }
          }
        }

        Text(
          text = "₹$amount",
          style = MaterialTheme.typography.headlineLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = copy.driverVpaLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (isEditingVpa) {
                OutlinedTextField(
                  value = vpaInput,
                  onValueChange = { vpaInput = it },
                  singleLine = true,
                  textStyle = MaterialTheme.typography.bodyMedium,
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .padding(top = 4.dp)
                      .testTag("driver_vpa_input"),
                )
              } else {
                Text(
                  text = resolvedVpa,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }

            if (onSaveCustomVpa != null) {
              IconButton(
                onClick = {
                  if (isEditingVpa) {
                    val trimmed = vpaInput.trim()
                    if (trimmed.contains("@") && trimmed.length >= 5) {
                      onSaveCustomVpa(trimmed)
                    }
                    isEditingVpa = false
                  } else {
                    isEditingVpa = true
                  }
                },
                modifier = Modifier.size(48.dp).testTag("edit_save_vpa_button"),
              ) {
                Icon(
                  imageVector = if (isEditingVpa) Icons.Rounded.CheckCircle else Icons.Rounded.Edit,
                  contentDescription = if (isEditingVpa) "Save UPI ID" else "Edit UPI ID",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }

        OutlinedButton(
          onClick = {
            if (UpiPaymentHelper.copyToClipboard(context, "Driver UPI ID", resolvedVpa)) {
              vpaCopiedNotice = true
            }
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("copy_vpa_button"),
        ) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (vpaCopiedNotice) copy.upiCopiedToast else copy.copyUpiIdButton,
            fontWeight = FontWeight.Bold,
          )
        }

      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.heightIn(min = 48.dp).testTag("close_qr_dialog_button"),
      ) {
        Text(copy.dialogClose, fontWeight = FontWeight.Bold)
      }
    },
  )
}
