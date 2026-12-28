package com.example.ui.rider

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TripOrigin
import com.example.util.LocationHelper
import com.example.util.UpiPaymentHelper
import androidx.compose.ui.graphics.luminance
import kotlin.math.roundToInt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import com.example.ui.viewmodel.AutoReassignNotice
import kotlinx.coroutines.delay
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.DriverRideUtils
import com.example.data.model.GeoPointData
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.UserBookingDoc
import com.example.domain.LiveArrivalEta
import com.example.domain.LiveArrivalTracker
import com.example.domain.TripShareFormatter
import com.example.domain.liveDriverGeoPoint
import com.example.ui.components.IndianNumberPlateBadge
import com.example.ui.components.OsmdroidMapView
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.OnPrimaryWhite
import com.example.ui.theme.SeatAvailableGreen
import com.example.ui.theme.SeatFullRed
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg

@Composable
fun MyBookingsScreen(
  bookings: List<UserBookingDoc>,
  isLoading: Boolean,
  cancellingBookingId: String?,
  language: AppLanguage,
  copy: LocalizedCopy,
  onToggleLanguage: () -> Unit,
  onCallDriver: (String) -> Unit,
  onCancelBooking: (UserBookingDoc) -> Unit,
  onFindRideClick: () -> Unit,
  modifier: Modifier = Modifier,
  trackedRidesById: Map<String, RideDoc> = emptyMap(),
  userGpsLocation: GeoPointData = LocationHelper.DEFAULT_MADHUBANI_CENTER,
  hasRealGpsFix: Boolean = false,
  isDarkTheme: Boolean = false,
  bookingsError: String? = null,
  onRetryBookings: () -> Unit = {},
  onQuickRebook: (UserBookingDoc) -> Unit = {},
  onDriverArrivingAlert: (String) -> Unit = {},
  isAutoReassigning: Boolean = false,
  autoReassignNotice: AutoReassignNotice? = null,
  onDismissAutoReassignNotice: () -> Unit = {},
  onOpenComplaints: () -> Unit = {},
  onReportBooking: (UserBookingDoc) -> Unit = {},
) {
  val context = LocalContext.current
  var bookingToCancel by remember { mutableStateOf<UserBookingDoc?>(null) }
  var fallbackUpiVpa by remember { mutableStateOf<String?>(null) }
  var trackingBookingId by remember { mutableStateOf<String?>(null) }
  var alertedArrivingBookingIds by remember { mutableStateOf(emptySet<String>()) }

  val activeBookings =
    remember(bookings) {
      bookings.filter {
        val status = it.resolvedStatus()
        status == BookingStatus.CONFIRMED ||
          status == BookingStatus.ACCEPTED ||
          status == BookingStatus.ONBOARD
      }
    }
  val pastBookings =
    remember(bookings) {
      bookings.filter {
        val status = it.resolvedStatus()
        status == BookingStatus.COMPLETED || status == BookingStatus.CANCELLED
      }
    }

  val arrivalEtasByBookingId =
    remember(activeBookings, trackedRidesById, userGpsLocation, hasRealGpsFix) {
      buildMap {
        activeBookings.forEach { booking ->
          val ride = trackedRidesById[booking.rideId] ?: return@forEach
          val driverPoint = ride.liveDriverGeoPoint() ?: return@forEach
          val isOnboard = booking.resolvedStatus() == BookingStatus.ONBOARD
          val pickupPin = booking.pickupGeoPoint()
          val targetLat =
            when {
              isOnboard -> ride.toLat
              pickupPin != null -> pickupPin.latitude
              hasRealGpsFix -> userGpsLocation.latitude
              else -> ride.fromLat
            }
          val targetLng =
            when {
              isOnboard -> ride.toLng
              pickupPin != null -> pickupPin.longitude
              hasRealGpsFix -> userGpsLocation.longitude
              else -> ride.fromLng
            }
          if (targetLat == 0.0 && targetLng == 0.0) return@forEach
          put(
            booking.bookingId,
            LiveArrivalTracker.estimateArrival(
              driverLat = driverPoint.latitude,
              driverLng = driverPoint.longitude,
              riderLat = targetLat,
              riderLng = targetLng,
              vehicleType = ride.resolvedVehicleType(),
            ),
          )
        }
      }
    }

  LaunchedEffect(arrivalEtasByBookingId, activeBookings, language) {
    activeBookings.forEach { booking ->
      if (booking.resolvedStatus() == BookingStatus.ONBOARD) return@forEach
      val eta = arrivalEtasByBookingId[booking.bookingId] ?: return@forEach
      if (eta.isArrivingSoon && booking.bookingId !in alertedArrivingBookingIds) {
        alertedArrivingBookingIds = alertedArrivingBookingIds + booking.bookingId
        val distLabel = LiveArrivalTracker.formatDistance(eta.distanceMeters)
        onDriverArrivingAlert(
          "${copy.driverArrivingNowTitle} • ${copy.liveEtaBannerText(eta.etaMinutes, distLabel)}"
        )
      }
    }
  }

  Box(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier =
        Modifier
          .fillMaxSize()
          .widthIn(max = 640.dp)
          .statusBarsPadding()
          .testTag("my_bookings_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item(key = "my_bookings_header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = copy.myBookingsTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = onOpenComplaints,
            modifier = Modifier.testTag("bookings_complaints_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.ReportProblem,
              contentDescription = if (language == AppLanguage.HINDI) "शिकायत दर्ज करें" else "Report issue",
              tint = MaterialTheme.colorScheme.error,
            )
          }
          Surface(
            onClick = onToggleLanguage,
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.heightIn(min = 48.dp).testTag("bookings_language_toggle"),
          ) {
            Box(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = if (language == AppLanguage.HINDI) "EN" else "हिंदी",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
      }

      if (isAutoReassigning) {
        item(key = "auto_reassigning_banner") {
          Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            border = BorderStroke(1.5.dp, SeatLowAmber.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth().testTag("auto_reassigning_banner"),
          ) {
            Row(
              modifier = Modifier.padding(14.dp).fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
              Text(
                text = copy.autoReassigningBannerText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      } else if (autoReassignNotice != null) {
        item(key = "auto_reassign_notice_banner") {
          when (autoReassignNotice) {
            is AutoReassignNotice.Reassigned -> {
              Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth().testTag("auto_reassign_status_banner"),
              ) {
                Row(
                  modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp).padding(top = 2.dp),
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = copy.autoReassignedBannerTitle,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.ExtraBold,
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                      text =
                        copy.autoReassignedBannerBody(
                          oldDriverName = autoReassignNotice.previousDriverName,
                          newDriverName = autoReassignNotice.newDriverName,
                          boardingPin = autoReassignNotice.boardingPin,
                        ),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                  IconButton(
                    onClick = onDismissAutoReassignNotice,
                    modifier = Modifier.testTag("dismiss_auto_reassign_notice"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = copy.dismissBannerButton,
                      tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                }
              }
            }
            is AutoReassignNotice.Exhausted -> {
              Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth().testTag("auto_reassign_status_banner"),
              ) {
                Column(
                  modifier = Modifier.padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Schedule,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(22.dp).padding(top = 2.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(
                      modifier = Modifier.weight(1f),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Text(
                        text = copy.autoReassignNoDriverTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                      )
                      Text(
                        text =
                          copy.autoReassignNoDriverBody(
                            oldDriverName = autoReassignNotice.previousDriverName,
                            reachedAttemptLimit = autoReassignNotice.reasonExhaustedAttempts,
                          ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                      )
                    }
                    IconButton(
                      onClick = onDismissAutoReassignNotice,
                      modifier = Modifier.testTag("dismiss_auto_reassign_notice"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = copy.dismissBannerButton,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                      )
                    }
                  }
                  Button(
                    onClick = {
                      onDismissAutoReassignNotice()
                      onFindRideClick()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("auto_reassign_find_ride_button"),
                  ) {
                    Text(
                      text = copy.findAnotherRideButton,
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
          }
        }
      }

      if (isLoading && bookings.isEmpty()) {
        item(key = "loading_bookings") {
          Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(24.dp).fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = copy.myBookingsLoadingLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      } else if (bookingsError != null && bookings.isEmpty()) {
        item(key = "bookings_error_state") {
          Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().testTag("my_bookings_error_card"),
          ) {
            Column(
              modifier = Modifier.padding(20.dp).fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = copy.bookingsLoadErrorTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
              Text(
                text = bookingsError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                textAlign = TextAlign.Center,
              )
              Button(
                onClick = onRetryBookings,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("my_bookings_retry_button"),
              ) {
                Text(copy.driverRefreshStatusButton, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      } else if (bookings.isEmpty()) {
        item(key = "empty_bookings") {
          EmptyBookingsCard(copy = copy, onFindRideClick = onFindRideClick)
        }
      } else {
        if (activeBookings.isNotEmpty()) {
          item(key = "active_section_header") {
            Text(
              text = "${copy.myBookingsActiveSection} (${activeBookings.size})",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          items(items = activeBookings, key = { it.bookingId }) { booking ->
            val trackedRide = trackedRidesById[booking.rideId]
            val arrivalEta = arrivalEtasByBookingId[booking.bookingId]
            BookingTrackerCard(
              booking = booking,
              trackedRide = trackedRide,
              arrivalEta = arrivalEta,
              userGpsLocation = userGpsLocation,
              hasRealGpsFix = hasRealGpsFix,
              isCancelling = cancellingBookingId == booking.bookingId,
              language = language,
              copy = copy,
              onOpenLiveTracking = { trackingBookingId = booking.bookingId },
              onCallDriver = { onCallDriver(booking.driverPhone) },
              onPayViaUpi = {
                UpiPaymentHelper.launchUpiPayment(
                  context = context,
                  driverPhone = booking.driverPhone,
                  driverName = booking.driverName,
                  amount = booking.totalFare,
                  onFallback = { vpa -> fallbackUpiVpa = vpa },
                )
              },
              onShareWhatsApp = {
                shareRideOnWhatsApp(
                  context = context,
                  message =
                    TripShareFormatter.formatTripSummary(
                      booking = booking,
                      trackedRide = trackedRide,
                      language = language,
                      arrivalEta = arrivalEta,
                    ),
                )
              },
              onRequestCancel = { bookingToCancel = booking },
              onReportIssue = { onReportBooking(booking) },
            )
          }
        }

        if (pastBookings.isNotEmpty()) {
          item(key = "past_section_header") {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "${copy.myBookingsPastSection} (${pastBookings.size})",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          items(items = pastBookings, key = { it.bookingId }) { booking ->
            BookingTrackerCard(
              booking = booking,
              isCancelling = false,
              language = language,
              copy = copy,
              onCallDriver = { onCallDriver(booking.driverPhone) },
              onPayViaUpi = {},
              onShareWhatsApp = {
                shareRideOnWhatsApp(
                  context = context,
                  message =
                    TripShareFormatter.formatTripSummary(
                      booking = booking,
                      trackedRide = null,
                      language = language,
                    ),
                )
              },
              onRequestCancel = {},
              onQuickRebook = { onQuickRebook(booking) },
              onReportIssue = { onReportBooking(booking) },
            )
          }
        }
      }

      item(key = "bookings_bottom_spacer") {
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  val pendingCancel = bookingToCancel
  if (pendingCancel != null) {
    AlertDialog(
      onDismissRequest = { bookingToCancel = null },
      title = {
        Text(
          text = copy.cancelSeatDialogTitle,
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Text(
          text = copy.cancelSeatDialogBody,
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            bookingToCancel = null
            onCancelBooking(pendingCancel)
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_cancel_seat_button"),
        ) {
          Text(copy.confirmCancelSeatButton, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { bookingToCancel = null },
          modifier = Modifier.heightIn(min = 48.dp).testTag("keep_seat_button"),
        ) {
          Text(copy.keepSeatButton, fontWeight = FontWeight.Bold)
        }
      },
    )
  }

  val missingAppVpa = fallbackUpiVpa
  if (missingAppVpa != null) {
    AlertDialog(
      onDismissRequest = { fallbackUpiVpa = null },
      title = {
        Text(text = copy.upiFallbackDialogTitle, fontWeight = FontWeight.Bold)
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(text = copy.upiFallbackDialogBody, style = MaterialTheme.typography.bodyMedium)
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = missingAppVpa,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            UpiPaymentHelper.copyToClipboard(context, "Driver UPI ID", missingAppVpa)
            android.widget.Toast.makeText(context, copy.upiCopiedToast, android.widget.Toast.LENGTH_SHORT).show()
            fallbackUpiVpa = null
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("copy_fallback_upi_button"),
        ) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(copy.copyUpiIdButton, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { fallbackUpiVpa = null },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(copy.dialogClose)
        }
      },
    )
  }
  val trackingTargetBooking =
    trackingBookingId?.let { targetId ->
      activeBookings.firstOrNull { it.bookingId == targetId }
    }
  val trackingTargetRide = trackingTargetBooking?.let { trackedRidesById[it.rideId] }
  if (trackingTargetBooking != null && trackingTargetRide != null) {
    LiveDriverTrackingDialog(
      booking = trackingTargetBooking,
      ride = trackingTargetRide,
      userGpsLocation = userGpsLocation,
      hasRealGpsFix = hasRealGpsFix,
      isDarkTheme = isDarkTheme,
      language = language,
      copy = copy,
      onCallDriver = { onCallDriver(trackingTargetBooking.driverPhone) },
      onDismiss = { trackingBookingId = null },
    )
  }
}

@Composable
private fun BookingTrackerCard(
  booking: UserBookingDoc,
  trackedRide: RideDoc? = null,
  arrivalEta: LiveArrivalEta? = null,
  userGpsLocation: GeoPointData = LocationHelper.DEFAULT_MADHUBANI_CENTER,
  hasRealGpsFix: Boolean = false,
  isCancelling: Boolean,
  language: AppLanguage,
  copy: LocalizedCopy,
  onOpenLiveTracking: () -> Unit = {},
  onCallDriver: () -> Unit,
  onPayViaUpi: () -> Unit,
  onShareWhatsApp: () -> Unit,
  onRequestCancel: () -> Unit,
  onQuickRebook: () -> Unit = {},
  onReportIssue: () -> Unit = {},
) {
  val status = booking.resolvedStatus()
  val isActive =
    status == BookingStatus.CONFIRMED ||
      status == BookingStatus.ACCEPTED ||
      status == BookingStatus.ONBOARD
  val (statusText, statusColor, statusBg) =
    when (status) {
      BookingStatus.CONFIRMED ->
        Triple(
          copy.statusWaitingForDriverLabel,
          MaterialTheme.colorScheme.onSecondaryContainer,
          MaterialTheme.colorScheme.secondaryContainer,
        )
      BookingStatus.ACCEPTED ->
        Triple(
          copy.statusAcceptedByDriverLabel,
          MaterialTheme.colorScheme.onPrimaryContainer,
          MaterialTheme.colorScheme.primaryContainer,
        )
      BookingStatus.ONBOARD ->
        Triple(copy.statusOnboardLabel, SeatAvailableGreen, VerifiedBadgeBg)
      BookingStatus.COMPLETED ->
        Triple(
          copy.statusCompletedLabel,
          MaterialTheme.colorScheme.primary,
          MaterialTheme.colorScheme.primaryContainer,
        )
      BookingStatus.CANCELLED ->
        Triple(
          copy.statusCancelledLabel,
          SeatFullRed,
          MaterialTheme.colorScheme.errorContainer,
        )
    }

  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border =
      BorderStroke(
        width = if (isActive) 2.dp else 1.dp,
        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
      ),
    elevation = CardDefaults.cardElevation(defaultElevation = if (isActive) 4.dp else 1.dp),
    modifier = Modifier.fillMaxWidth().testTag("booking_card_${booking.bookingId}"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Status pill + Seats badge
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = statusBg,
          border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector =
                when (status) {
                  BookingStatus.CANCELLED -> Icons.Rounded.Cancel
                  BookingStatus.COMPLETED -> Icons.Rounded.CheckCircle
                  else -> Icons.Rounded.ConfirmationNumber
                },
              contentDescription = null,
              tint = statusColor,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = statusText,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.ExtraBold,
              color = statusColor,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.EventSeat,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "${booking.seatsBooked} ${if (language == AppLanguage.HINDI) "सीट" else "seat(s)"}",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      if (isActive) {
        TripProgressStepStrip(
          currentStatus = status,
          copy = copy,
        )
      }

      if (isActive && booking.reassignedFromDriverName.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          modifier = Modifier.testTag("booking_reassigned_from_${booking.bookingId}"),
        ) {
          Text(
            text = copy.reassignedFromDriverTag(booking.reassignedFromDriverName),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      val acceptDeadlineMs = booking.effectiveAcceptDeadlineMs()
      if (status == BookingStatus.CONFIRMED && acceptDeadlineMs > 0L) {
        var timerNowMs by remember(booking.bookingId, acceptDeadlineMs) {
          mutableLongStateOf(System.currentTimeMillis())
        }
        LaunchedEffect(booking.bookingId, status, acceptDeadlineMs) {
          val initialSecs =
            ((acceptDeadlineMs - timerNowMs).coerceAtLeast(0L) / 1000L).toInt().coerceIn(0, 60)
          repeat(initialSecs) {
            if (timerNowMs >= acceptDeadlineMs) return@LaunchedEffect
            delay(1000L)
            timerNowMs = System.currentTimeMillis()
          }
        }
        val remainingSecs = DriverRideUtils.remainingAcceptSeconds(acceptDeadlineMs, timerNowMs)
        val progress = DriverRideUtils.acceptProgressFraction(acceptDeadlineMs, timerNowMs)
        val isUrgent = remainingSecs in 0..10
        val timerBg =
          if (isUrgent) MaterialTheme.colorScheme.errorContainer
          else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
        val timerAccent =
          if (isUrgent) MaterialTheme.colorScheme.error
          else SeatLowAmber
        val timerFg =
          if (isUrgent) MaterialTheme.colorScheme.onErrorContainer
          else MaterialTheme.colorScheme.onSecondaryContainer

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = timerBg,
          border = BorderStroke(1.dp, timerAccent.copy(alpha = 0.65f)),
          modifier = Modifier.fillMaxWidth().testTag("rider_accept_countdown_${booking.bookingId}"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = timerAccent,
                modifier = Modifier.size(17.dp),
              )
              Text(
                text = copy.riderWaitingAcceptTimerLabel(remainingSecs),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = timerFg,
              )
            }
            Text(
              text = copy.riderAutoReassignHint,
              style = MaterialTheme.typography.bodySmall,
              color = timerFg.copy(alpha = 0.85f),
            )
            LinearProgressIndicator(
              progress = { progress },
              color = timerAccent,
              trackColor = timerAccent.copy(alpha = 0.2f),
              modifier = Modifier.fillMaxWidth().height(5.dp),
            )
          }
        }
      }

      // High-contrast 4-digit Boarding PIN badge (prominent on active rides)
      if (isActive && booking.boardingPin.isNotBlank()) {
        val isBrightPrimaryCard = MaterialTheme.colorScheme.primary.luminance() > 0.4f
        val pinBadgeBg =
          if (isBrightPrimaryCard) MaterialTheme.colorScheme.onPrimary
          else MaterialTheme.colorScheme.secondary
        val pinBadgeText =
          if (isBrightPrimaryCard) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.onSecondary
        val keyIconTint =
          if (isBrightPrimaryCard) MaterialTheme.colorScheme.onPrimary
          else MaterialTheme.colorScheme.secondary
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.fillMaxWidth().testTag("boarding_pin_badge_${booking.bookingId}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Key,
                  contentDescription = null,
                  tint = keyIconTint,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = copy.boardingPinLabel.uppercase(),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.ExtraBold,
                  color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                )
              }
              Text(
                text =
                  when (status) {
                    BookingStatus.CONFIRMED -> copy.pinWaitForAcceptInstruction
                    BookingStatus.ACCEPTED -> copy.pinAcceptedShareInstruction
                    BookingStatus.ONBOARD ->
                      if (language == AppLanguage.HINDI) "सवार • PIN सत्यापित"
                      else "Onboard • PIN verified"
                    BookingStatus.COMPLETED, BookingStatus.CANCELLED -> copy.boardingPinShareInstruction
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f),
              )
            }
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = pinBadgeBg,
            ) {
              Text(
                text = booking.boardingPin,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp,
                color = pinBadgeText,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
              )
            }
          }
        }
      }

      // Cash / UPI direct payment banner
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, SeatLowAmber.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.CurrencyRupee,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(19.dp),
          )
          Text(
            text = copy.payDirectlyBanner(booking.totalFare),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
      }

      // Route summary
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.TripOrigin,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(17.dp),
        )
        Text(
          text = booking.fromName,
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
          modifier = Modifier.size(16.dp),
        )
        Icon(
          imageVector = Icons.Rounded.LocationOn,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = booking.toName,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      // Driver name & vehicle plate
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f).padding(end = 8.dp),
        ) {
          Icon(
            imageVector = booking.resolvedVehicleType().icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = booking.driverName,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IndianNumberPlateBadge(
          vehicleNumber = booking.vehicleNumber,
          vehicleType = booking.resolvedVehicleType(),
        )
      }

      if (booking.pickupLabel.isNotBlank()) {
        Text(
          text = "${copy.bookedPickupPrefix} ${booking.pickupLabel}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.testTag("booked_pickup_label_${booking.bookingId}"),
        )
      }

      if (booking.dropLabel.isNotBlank()) {
        Text(
          text = "${copy.bookedDropPrefix} ${booking.dropLabel}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.testTag("booked_drop_label_${booking.bookingId}"),
        )
      }

      if (booking.pickupNote.isNotBlank()) {
        Text(
          text = "${copy.postRidePickupNotePrefix} ${booking.pickupNote}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontWeight = FontWeight.SemiBold,
        )
      }

      // Live ETA Countdown & Driver Arriving Soon Alert
      if (isActive && arrivalEta != null) {
        val distanceLabel = LiveArrivalTracker.formatDistance(arrivalEta.distanceMeters)
        val isApproachingPickup = status != BookingStatus.ONBOARD
        val highlightAlert = isApproachingPickup && arrivalEta.isArrivingSoon
        Surface(
          shape = RoundedCornerShape(14.dp),
          color =
            if (highlightAlert) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.primaryContainer,
          border =
            BorderStroke(
              width = if (highlightAlert) 1.5.dp else 1.dp,
              color =
                if (highlightAlert) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
            ),
          modifier =
            Modifier
              .fillMaxWidth()
              .testTag(
                if (highlightAlert) "driver_arriving_alert_${booking.bookingId}"
                else "live_eta_banner_${booking.bookingId}"
              ),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector =
                if (highlightAlert) Icons.Rounded.NotificationsActive else Icons.Rounded.Schedule,
              contentDescription = null,
              tint =
                if (highlightAlert) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              if (highlightAlert) {
                Text(
                  text = copy.driverArrivingNowTitle,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.ExtraBold,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
              Text(
                text = copy.liveEtaBannerText(arrivalEta.etaMinutes, distanceLabel),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color =
                  if (highlightAlert) MaterialTheme.colorScheme.onSecondaryContainer
                  else MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
      }

      // Live Driver Tracking panel on active bookings
      if (isActive && trackedRide != null) {
        LiveTrackingStatusPanel(
          booking = booking,
          ride = trackedRide,
          userGpsLocation = userGpsLocation,
          hasRealGpsFix = hasRealGpsFix,
          language = language,
          copy = copy,
          onOpenLiveTracking = onOpenLiveTracking,
        )
      }

      // 3 large action buttons on active bookings (>= 48.dp)
      if (isActive) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (booking.totalFare > 0 && (status == BookingStatus.ACCEPTED || status == BookingStatus.ONBOARD)) {
            Button(
              onClick = onPayViaUpi,
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(containerColor = SeatAvailableGreen),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .heightIn(min = 50.dp)
                  .testTag("my_booking_pay_upi_${booking.bookingId}"),
            ) {
              Icon(
                imageVector = Icons.Rounded.AccountBalanceWallet,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "${copy.payViaUpiButton} • ₹${booking.totalFare}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = onCallDriver,
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
              modifier =
                Modifier
                  .weight(1f)
                  .heightIn(min = 50.dp)
                  .testTag("my_booking_call_${booking.bookingId}"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Call,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = copy.callDriverFullButton,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            OutlinedButton(
              onClick = onShareWhatsApp,
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.5.dp, SeatAvailableGreen),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = SeatAvailableGreen),
              modifier =
                Modifier
                  .weight(1f)
                  .heightIn(min = 50.dp)
                  .testTag("my_booking_whatsapp_${booking.bookingId}"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = copy.shareTripButton,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (status == BookingStatus.CONFIRMED || status == BookingStatus.ACCEPTED) {
            OutlinedButton(
              onClick = onRequestCancel,
              enabled = !isCancelling,
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("my_booking_cancel_${booking.bookingId}"),
            ) {
              if (isCancelling) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.error,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(copy.cancellingSeatLabel, fontWeight = FontWeight.Bold)
              } else {
                Icon(
                  imageVector = Icons.Rounded.Cancel,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(copy.cancelSeatButton, fontWeight = FontWeight.Bold)
              }
            }
          }

          TextButton(
            onClick = onReportIssue,
            shape = RoundedCornerShape(12.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("my_booking_report_${booking.bookingId}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.ReportProblem,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text =
                if (language == AppLanguage.HINDI) "समस्या / शिकायत दर्ज करें"
                else "Report Issue / Complaint",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      } else {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onQuickRebook,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            modifier =
              Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("quick_rebook_button_${booking.bookingId}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Replay,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = copy.quickRebookButton,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          OutlinedButton(
            onClick = onReportIssue,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier =
              Modifier
                .heightIn(min = 48.dp)
                .testTag("my_booking_report_${booking.bookingId}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.ReportProblem,
              contentDescription = null,
              modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (language == AppLanguage.HINDI) "शिकायत" else "Report",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TripProgressStepStrip(
  currentStatus: BookingStatus,
  copy: LocalizedCopy,
) {
  val currentStepIndex =
    when (currentStatus) {
      BookingStatus.CONFIRMED -> 0
      BookingStatus.ACCEPTED -> 1
      BookingStatus.ONBOARD -> 2
      BookingStatus.COMPLETED, BookingStatus.CANCELLED -> 2
    }
  val steps =
    listOf(
      copy.tripStepRequested,
      copy.tripStepAccepted,
      copy.tripStepOnboard,
    )
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    modifier = Modifier.fillMaxWidth().testTag("booking_trip_progress_strip"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      steps.forEachIndexed { idx, label ->
        val isCompleted = idx < currentStepIndex
        val isCurrent = idx == currentStepIndex
        val dotColor =
          when {
            isCompleted -> SeatAvailableGreen
            isCurrent -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outlineVariant
          }
        val textColor =
          when {
            isCompleted -> SeatAvailableGreen
            isCurrent -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.onSurfaceVariant
          }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier =
              Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(dotColor),
            contentAlignment = Alignment.Center,
          ) {
            if (isCompleted) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = OnPrimaryWhite,
                modifier = Modifier.size(12.dp),
              )
            } else {
              Text(
                text = "${idx + 1}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color =
                  if (isCurrent) MaterialTheme.colorScheme.onPrimary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isCurrent || isCompleted) FontWeight.Bold else FontWeight.Normal,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun EmptyBookingsCard(
  copy: LocalizedCopy,
  onFindRideClick: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(28.dp).fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(72.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.DirectionsCar,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp),
          )
        }
      }
      Text(
        text = copy.myBookingsEmptyTitle,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
      Text(
        text = copy.myBookingsEmptySubtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Button(
        onClick = onFindRideClick,
        shape = RoundedCornerShape(14.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("empty_bookings_find_ride_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.ConfirmationNumber,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = copy.bookingsFindRideButton,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

private fun shareRideOnWhatsApp(context: Context, message: String) {
  val whatsappIntent =
    Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, message)
      setPackage("com.whatsapp")
    }
  try {
    context.startActivity(whatsappIntent)
  } catch (_: ActivityNotFoundException) {
    val fallback =
      Intent.createChooser(
        Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_TEXT, message)
        },
        null,
      )
    runCatching { context.startActivity(fallback) }
  }
}

@Composable
private fun LiveTrackingStatusPanel(
  booking: UserBookingDoc,
  ride: RideDoc,
  userGpsLocation: GeoPointData,
  hasRealGpsFix: Boolean,
  language: AppLanguage,
  copy: LocalizedCopy,
  onOpenLiveTracking: () -> Unit,
) {
  val nowMs = System.currentTimeMillis()
  val hasLiveFix = ride.hasLiveDriverLocation()
  val isToDrop = booking.resolvedStatus() == BookingStatus.ONBOARD
  val pickupPin = booking.pickupGeoPoint()
  val targetLat =
    when {
      isToDrop -> ride.toLat
      pickupPin != null -> pickupPin.latitude
      hasRealGpsFix -> userGpsLocation.latitude
      else -> ride.fromLat
    }
  val targetLng =
    when {
      isToDrop -> ride.toLng
      pickupPin != null -> pickupPin.longitude
      hasRealGpsFix -> userGpsLocation.longitude
      else -> ride.fromLng
    }
  val livePoint = ride.liveDriverPoint()
  val distKm =
    if (livePoint != null) {
      DriverRideUtils.haversineKm(livePoint.latitude, livePoint.longitude, targetLat, targetLng)
    } else {
      0.0
    }
  val etaMins =
    if (livePoint != null) {
      DriverRideUtils.estimateEtaMinutes(distKm, ride.resolvedVehicleType())
    } else {
      0
    }
  val isStale = hasLiveFix && (nowMs - ride.driverLiveUpdatedAt) > 120_000L

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (hasLiveFix) VerifiedBadgeBg else MaterialTheme.colorScheme.surfaceVariant,
    border =
      BorderStroke(
        1.dp,
        if (hasLiveFix) VerifiedBadgeFg.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier = Modifier.fillMaxWidth().testTag("live_tracking_panel_${booking.bookingId}"),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Rounded.MyLocation,
            contentDescription = null,
            tint = if (hasLiveFix) VerifiedBadgeFg else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text =
              if (hasLiveFix) {
                copy.liveDistanceEtaSummary(distKm, etaMins, isToDrop)
              } else {
                copy.liveTrackingWaitingGpsLabel
              },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color =
              if (hasLiveFix) VerifiedBadgeFg
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (hasLiveFix) {
          val speedLabel =
            ride.driverSpeedKmh
              ?.takeIf { !isStale && it >= 5.0 }
              ?.let { " • ${it.roundToInt()} km/h" }
              .orEmpty()
          Surface(
            shape = RoundedCornerShape(8.dp),
            color =
              if (isStale) SeatLowAmber.copy(alpha = 0.2f)
              else MaterialTheme.colorScheme.surface,
          ) {
            Text(
              text =
                if (isStale) copy.liveTrackingSignalStaleLabel
                else "${DriverRideUtils.formatTrackingFreshness(ride.driverLiveUpdatedAt, nowMs, language)}$speedLabel",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = if (isStale) SeatLowAmber else VerifiedBadgeFg,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
      }

      val stopNames =
        remember(ride.stopLocations) {
          ride.stopLocations.mapNotNull { it.name.trim().takeIf(String::isNotEmpty) }
        }
      if (stopNames.isNotEmpty()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          modifier = Modifier.fillMaxWidth().testTag("rider_saved_stops_preview_${booking.bookingId}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Route,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = stopNames.joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (hasLiveFix || ride.routePolylinePoints.size >= 2) {
        FilledTonalButton(
          onClick = onOpenLiveTracking,
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("track_driver_button_${booking.bookingId}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Map,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = copy.trackLiveDriverButton,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@Composable
private fun LiveDriverTrackingDialog(
  booking: UserBookingDoc,
  ride: RideDoc,
  userGpsLocation: GeoPointData,
  hasRealGpsFix: Boolean,
  isDarkTheme: Boolean = false,
  language: AppLanguage,
  copy: LocalizedCopy,
  onCallDriver: () -> Unit,
  onDismiss: () -> Unit,
) {
  var recenterCounter by remember { mutableIntStateOf(0) }
  val nowMs = System.currentTimeMillis()
  val livePoint = ride.liveDriverPoint()
  val isToDrop = booking.resolvedStatus() == BookingStatus.ONBOARD
  val pickupPin = booking.pickupGeoPoint()
  val targetLat =
    when {
      isToDrop -> ride.toLat
      pickupPin != null -> pickupPin.latitude
      hasRealGpsFix -> userGpsLocation.latitude
      else -> ride.fromLat
    }
  val targetLng =
    when {
      isToDrop -> ride.toLng
      pickupPin != null -> pickupPin.longitude
      hasRealGpsFix -> userGpsLocation.longitude
      else -> ride.fromLng
    }
  val distKm =
    livePoint?.let {
      DriverRideUtils.haversineKm(it.latitude, it.longitude, targetLat, targetLng)
    } ?: 0.0
  val etaMins =
    livePoint?.let {
      DriverRideUtils.estimateEtaMinutes(distKm, ride.resolvedVehicleType())
    } ?: 0
  val isStale = livePoint != null && (nowMs - ride.driverLiveUpdatedAt) > 120_000L

  val routePoints =
    remember(ride.routePolylinePoints) {
      ride.routePolylinePoints.map { it.toGeoPointData() }
    }
  val pickupPlace =
    remember(booking.bookingId, booking.pickupLat, booking.pickupLng, booking.pickupLabel, ride.rideId, ride.fromLat, ride.fromLng) {
      booking.toPickupPlaceOrNull() ?: ride.toPickupPlace()
    }
  val dropPlace = remember(ride.rideId, ride.toLat, ride.toLng) { ride.toDropPlace() }
  val etaBadgeText =
    if (livePoint != null) {
      copy.liveDistanceEtaSummary(distKm, etaMins, isToDrop)
    } else {
      copy.liveTrackingWaitingGpsLabel
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxSize().testTag("live_driver_tracking_dialog"),
      color = MaterialTheme.colorScheme.background,
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Header Bar
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shadowElevation = 4.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("close_live_tracking_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = copy.dialogClose,
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = copy.liveTrackingTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${booking.driverName} • ${booking.fromName} → ${booking.toName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IndianNumberPlateBadge(
              vehicleNumber = booking.vehicleNumber,
              vehicleType = booking.resolvedVehicleType(),
            )
          }
        }

        // Interactive Live Map
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          OsmdroidMapView(
            userGpsLocation = livePoint ?: userGpsLocation,
            pickupLocation = pickupPlace,
            dropLocation = dropPlace,
            routeEstimate = null,
            matchedRides = emptyList(),
            language = language,
            recenterEventId = recenterCounter,
            mapPickModeActive = false,
            onMapCenterChanged = { _, _ -> },
            selectedRideId = ride.rideId,
            selectedRidePolyline = routePoints,
            hasRealGpsFix = hasRealGpsFix && livePoint == null,
            initialCenter = livePoint ?: GeoPointData(ride.fromLat, ride.fromLng),
            trackedDriverLocation = livePoint,
            trackedDriverVehicleType = booking.resolvedVehicleType(),
            trackedDriverTitle = "${booking.driverName} (${booking.vehicleNumber})",
            trackedDriverSnippet = etaBadgeText,
            isDarkTheme = isDarkTheme,
          )
        }

        // Bottom Live Telemetry & Actions Card
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shadowElevation = 8.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text =
                    if (isToDrop || ride.resolvedStatus() == RideLifecycleStatus.IN_PROGRESS) {
                      copy.liveTrackingSubtitleOnboard
                    } else {
                      copy.liveTrackingSubtitleApproaching
                    },
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = etaBadgeText,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.ExtraBold,
                )
                if (booking.pickupLabel.isNotBlank()) {
                  Text(
                    text = "${copy.bookedPickupPrefix} ${booking.pickupLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                val dialogStopNames =
                  remember(ride.stopLocations) {
                    ride.stopLocations.mapNotNull { it.name.trim().takeIf(String::isNotEmpty) }
                  }
                if (dialogStopNames.isNotEmpty()) {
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
                      text = dialogStopNames.joinToString(" • "),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }

              if (livePoint != null) {
                val dialogSpeedLabel =
                  ride.driverSpeedKmh
                    ?.takeIf { !isStale && it >= 5.0 }
                    ?.let { " • ${it.roundToInt()} km/h" }
                    .orEmpty()
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = if (isStale) SeatLowAmber.copy(alpha = 0.2f) else VerifiedBadgeBg,
                ) {
                  Text(
                    text =
                      if (isStale) copy.liveTrackingSignalStaleLabel
                      else "${copy.liveTrackingUpdatedPrefix} ${DriverRideUtils.formatTrackingFreshness(ride.driverLiveUpdatedAt, nowMs, language)}$dialogSpeedLabel",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isStale) SeatLowAmber else VerifiedBadgeFg,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              if (livePoint != null) {
                OutlinedButton(
                  onClick = { recenterCounter += 1 },
                  shape = RoundedCornerShape(14.dp),
                  modifier =
                    Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("live_tracking_recenter_button"),
                ) {
                  Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = copy.liveTrackingRecenterDriverButton,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              Button(
                onClick = onCallDriver,
                shape = RoundedCornerShape(14.dp),
                modifier =
                  Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("live_tracking_call_driver_button"),
              ) {
                Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = copy.callDriverFullButton,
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
  }
}
