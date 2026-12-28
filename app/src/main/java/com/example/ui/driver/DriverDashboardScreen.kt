package com.example.ui.driver

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import com.example.ui.theme.OnPrimaryWhite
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
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReportProblem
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.DriverRideUtils
import com.example.data.model.GeoPointData
import com.example.data.model.RideBookingDoc
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.VehicleType
import com.example.domain.BookingPathAlignment
import com.example.domain.LiveArrivalTracker
import com.example.domain.OffPathReason
import com.example.domain.RideMatcherAlgorithm
import com.example.ui.components.IndianNumberPlateBadge
import com.example.ui.components.OsmdroidMapView
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.ui.viewmodel.DriverRideUiState
import com.example.ui.viewmodel.MapsReturnPhase
import com.example.util.MapsNavigationHelper
import kotlin.math.roundToInt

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
  onNavigationUnavailable: (() -> Unit)? = null,
  onMapsNavigationLaunched: (rideId: String, bookingId: String?, phase: MapsReturnPhase, label: String) -> Unit = { _, _, _, _ -> },
  onDismissMapsReturnBanner: () -> Unit = {},
  driverUserId: String = "",
  isAdmin: Boolean = false,
  onOpenAdminApproval: (() -> Unit)? = null,
  onSetDutyOnline: ((Boolean) -> Unit)? = null,
  onAcceptIncomingRequest: ((com.example.data.model.RideRequestDoc) -> Unit)? = null,
  onSkipIncomingRequest: ((String) -> Unit)? = null,
  onOpenComplaints: () -> Unit = {},
  onReportPassenger: (rideId: String, passengerUserId: String) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var pinDialogBooking by remember { mutableStateOf<RideBookingDoc?>(null) }
  var declineDialogBooking by remember { mutableStateOf<RideBookingDoc?>(null) }
  var pickupMapBooking by remember { mutableStateOf<RideBookingDoc?>(null) }
  var callCheckedBookingIds by remember { mutableStateOf(emptySet<String>()) }
  var enteredPin by remember { mutableStateOf("") }
  var showStartTripDialog by remember { mutableStateOf(false) }
  var showCompleteDialog by remember { mutableStateOf(false) }
  var showCancelDialog by remember { mutableStateOf(false) }
  var showGoOfflineDialog by remember { mutableStateOf(false) }
  var qrDialogAmount by remember { mutableStateOf<Int?>(null) }
  var qrDialogSubtitle by remember { mutableStateOf("") }
  val matchedRequests =
    remember(
      uiState.isDutyOnline,
      uiState.incomingRequests,
      uiState.skippedRequestIds,
      uiState.activeRide,
      uiState.userGpsLocation,
      uiState.hasRealGpsFix,
      driverUserId,
      vehicleType,
    ) {
      uiState.matchedIncomingRequests(driverUserId = driverUserId.ifBlank { null }, vehicleType = vehicleType)
    }
  var radarNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(matchedRequests.isNotEmpty()) {
    while (matchedRequests.isNotEmpty()) {
      radarNowMs = System.currentTimeMillis()
      delay(1_000L)
    }
  }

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
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "$driverName • $vehicleNumber",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = onOpenComplaints,
          modifier = Modifier.testTag("driver_dashboard_complaints_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.ReportProblem,
            contentDescription = if (language == AppLanguage.HINDI) "शिकायत दर्ज करें" else "Report issue",
            tint = MaterialTheme.colorScheme.error,
          )
        }
        if (isAdmin && onOpenAdminApproval != null) {
          IconButton(
            onClick = onOpenAdminApproval,
            modifier = Modifier.testTag("driver_dashboard_admin_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.AdminPanelSettings,
              contentDescription = copy.dutyAdminShortcutCd,
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
        if (onSetDutyOnline != null) {
          DriverDutyPillSwitch(
            isOnline = uiState.isDutyOnline,
            isUpdating = uiState.isTogglingDuty,
            copy = copy,
            onToggle = {
              if (uiState.isDutyOnline && uiState.activeRide != null) {
                showGoOfflineDialog = true
              } else {
                onSetDutyOnline(!uiState.isDutyOnline)
              }
            },
          )
        } else {
          IndianNumberPlateBadge(vehicleNumber = vehicleNumber, vehicleType = vehicleType)
        }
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
          val returnState = uiState.pendingMapsReturn
          if (uiState.showMapsReturnBanner && returnState != null && activeRide != null) {
            item(key = "welcome_back_maps_banner") {
              WelcomeBackFromMapsBanner(
                returnState = returnState,
                copy = copy,
                onPrimaryAction = {
                  onDismissMapsReturnBanner()
                  if (returnState.phase == MapsReturnPhase.TO_PICKUP) {
                    val targetBooking =
                      uiState.bookings.firstOrNull { it.bookingId == returnState.bookingId }
                        ?: uiState.bookings.firstOrNull { it.resolvedStatus() == BookingStatus.ACCEPTED }
                    if (targetBooking != null) {
                      onClearPinError()
                      enteredPin = ""
                      pinDialogBooking = targetBooking
                    }
                  } else {
                    showCompleteDialog = true
                  }
                },
                onDismiss = onDismissMapsReturnBanner,
              )
            }
          }

          if (activeRide == null) {
            if (!uiState.isDutyOnline && onSetDutyOnline != null) {
              item(key = "driver_offline_state") {
                DriverOfflineStateCard(
                  vehicleType = vehicleType,
                  copy = copy,
                  onGoOnline = { onSetDutyOnline(true) },
                  onPostRoute = onOpenPostRide,
                )
              }
            } else if (onSetDutyOnline != null) {
              item(key = "online_radar_strip") {
                DriverOnlineRadarStrip(
                  copy = copy,
                  requestCount = matchedRequests.size,
                )
              }
              if (matchedRequests.isEmpty()) {
                item(key = "online_waiting_card") {
                  DriverOnlineWaitingCard(
                    copy = copy,
                    onPostRoute = onOpenPostRide,
                  )
                }
              } else {
                item(key = "nearby_requests_header") {
                  Text(
                    text = "${copy.dutyRequestsHeader} (${matchedRequests.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                  )
                }
                items(items = matchedRequests, key = { "req_${it.request.requestId}" }) { reqMatch ->
                  IncomingRideRequestCard(
                    match = reqMatch,
                    isAccepting = uiState.acceptingRequestId == reqMatch.request.requestId,
                    nowMs = radarNowMs,
                    language = language,
                    copy = copy,
                    onAccept = { onAcceptIncomingRequest?.invoke(reqMatch.request) },
                    onSkip = { onSkipIncomingRequest?.invoke(reqMatch.request.requestId) },
                  )
                }
              }
            } else {
              item(key = "empty_active_ride") {
                NoActiveRideCard(copy = copy, onPostRide = onOpenPostRide)
              }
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
                onOpenFullRouteMaps = {
                  val launched = MapsNavigationHelper.openRouteOverview(context, activeRide.toRidePost())
                  if (launched) {
                    onMapsNavigationLaunched(
                      activeRide.rideId,
                      null,
                      MapsReturnPhase.TO_DROP,
                      "${activeRide.fromName} → ${activeRide.toName}",
                    )
                  } else {
                    onNavigationUnavailable?.invoke()
                  }
                },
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
              val driverRefPoint =
                activeRide.liveDriverPoint()
                  ?: if (uiState.hasRealGpsFix) uiState.userGpsLocation
                  else GeoPointData(activeRide.fromLat, activeRide.fromLng)
              items(items = uiState.bookings, key = { it.bookingId }) { booking ->
                val pathAlignment =
                  remember(activeRide.rideId, activeRide.stopLocations, activeRide.routePolylinePoints, booking.bookingId, booking.pickupLat, booking.pickupLng, booking.dropLat, booking.dropLng) {
                    RideMatcherAlgorithm.assessBookingPathAlignment(activeRide, booking)
                  }
                PassengerManifestCard(
                  booking = booking,
                  pathAlignment = pathAlignment,
                  driverRefPoint = driverRefPoint,
                  vehicleType = vehicleType,
                  language = language,
                  isCallVerified = booking.bookingId in callCheckedBookingIds,
                  isAccepting = uiState.acceptingBookingId == booking.bookingId,
                  isDeclining = uiState.decliningBookingId == booking.bookingId,
                  isVerifying = uiState.verifyingBookingId == booking.bookingId,
                  copy = copy,
                  onCallClick = { onCallPassenger(booking.passengerPhone) },
                  onVerifyByCallClick = {
                    callCheckedBookingIds = callCheckedBookingIds + booking.bookingId
                    onCallPassenger(booking.passengerPhone)
                  },
                  onViewPickupMapClick = { pickupMapBooking = booking },
                  onNavigatePickupClick = {
                    val lat = booking.pickupLat
                    val lng = booking.pickupLng
                    if (lat != null && lng != null) {
                      val label = booking.pickupLabel.ifBlank { booking.passengerName }
                      val launched =
                        launchMapsNavigation(
                          context = context,
                          lat = lat,
                          lng = lng,
                          label = label,
                          vehicleType = vehicleType,
                          onUnavailable = onNavigationUnavailable,
                        )
                      if (launched) {
                        onMapsNavigationLaunched(
                          activeRide.rideId,
                          booking.bookingId,
                          MapsReturnPhase.TO_PICKUP,
                          label,
                        )
                      }
                    }
                  },
                  onNavigateDropClick = {
                    val lat = booking.dropLat ?: activeRide.toLat
                    val lng = booking.dropLng ?: activeRide.toLng
                    val label = booking.dropLabel.ifBlank { activeRide.toName }
                    val launched =
                      launchMapsNavigation(
                        context = context,
                        lat = lat,
                        lng = lng,
                        label = label,
                        vehicleType = vehicleType,
                        onUnavailable = onNavigationUnavailable,
                      )
                    if (launched) {
                      onMapsNavigationLaunched(
                        activeRide.rideId,
                        booking.bookingId,
                        MapsReturnPhase.TO_DROP,
                        label,
                      )
                    }
                  },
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
                  onReportPassengerClick = {
                    onReportPassenger(activeRide.rideId, booking.passengerUserId)
                  },
                )
              }
            }

            if (matchedRequests.isNotEmpty() && activeRide.availableSeats > 0 && onAcceptIncomingRequest != null) {
              item(key = "on_route_requests_header") {
                Text(
                  text = "${copy.dutyOnRouteRequestsHeader} (${matchedRequests.size})",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = VerifiedBadgeFg,
                  modifier = Modifier.padding(top = 8.dp),
                )
              }
              items(items = matchedRequests, key = { "corridor_req_${it.request.requestId}" }) { reqMatch ->
                IncomingRideRequestCard(
                  match = reqMatch,
                  isAccepting = uiState.acceptingRequestId == reqMatch.request.requestId,
                  nowMs = radarNowMs,
                  language = language,
                  copy = copy,
                  onAccept = { onAcceptIncomingRequest(reqMatch.request) },
                  onSkip = { onSkipIncomingRequest?.invoke(reqMatch.request.requestId) },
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
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                      modifier =
                        Modifier
                          .weight(1f)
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
                      onClick = { showStartTripDialog = true },
                      enabled = !uiState.isUpdatingLifecycle,
                      shape = RoundedCornerShape(14.dp),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                      modifier =
                        Modifier
                          .weight(1.15f)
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
                        contentColor = OnPrimaryWhite,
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
                        color = OnPrimaryWhite,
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

  val currentActiveForDialogs = uiState.activeRide
  if (showStartTripDialog && currentActiveForDialogs != null) {
    AlertDialog(
      onDismissRequest = { showStartTripDialog = false },
      title = { Text(copy.startTripConfirmTitle, fontWeight = FontWeight.Bold) },
      text = {
        Text(
          text = copy.startTripConfirmBody(currentActiveForDialogs.availableSeats),
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showStartTripDialog = false
            onStartTrip()
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_start_trip_button"),
        ) {
          Text(copy.startTripConfirmConfirmButton, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showStartTripDialog = false },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(copy.dialogCancel)
        }
      },
    )
  }

  if (showCompleteDialog) {
    val unboardedCount =
      uiState.bookings.count {
        val st = it.resolvedStatus()
        st == BookingStatus.CONFIRMED || st == BookingStatus.ACCEPTED
      }
    AlertDialog(
      onDismissRequest = { showCompleteDialog = false },
      title = { Text(copy.confirmCompleteTitle, fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("${copy.confirmCompleteBody}\n\n${copy.expectedCollectionLabel}: ₹${uiState.totalCashToCollect}")
          if (unboardedCount > 0) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.errorContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth().testTag("complete_trip_unboarded_warning"),
            ) {
              Text(
                text = copy.completeTripUnboardedWarning(unboardedCount),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(10.dp),
              )
            }
          }
        }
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

  if (showGoOfflineDialog && onSetDutyOnline != null) {
    AlertDialog(
      onDismissRequest = { showGoOfflineDialog = false },
      title = { Text(copy.dutyGoOfflineConfirmTitle, fontWeight = FontWeight.Bold) },
      text = { Text(copy.dutyGoOfflineConfirmBody) },
      confirmButton = {
        Button(
          onClick = {
            showGoOfflineDialog = false
            onSetDutyOnline(false)
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_go_offline_button"),
        ) {
          Text(copy.dutyGoOfflineConfirmAction, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showGoOfflineDialog = false },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(copy.dialogCancel)
        }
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

  val targetPickupMapBooking = pickupMapBooking
  if (targetPickupMapBooking != null && currentActiveRide != null && targetPickupMapBooking.hasPickupPin()) {
    val driverRef =
      currentActiveRide.liveDriverPoint()
        ?: if (uiState.hasRealGpsFix) uiState.userGpsLocation
        else GeoPointData(currentActiveRide.fromLat, currentActiveRide.fromLng)
    DriverPickupMapDialog(
      booking = targetPickupMapBooking,
      ride = currentActiveRide,
      driverLocation = driverRef,
      vehicleType = vehicleType,
      language = language,
      copy = copy,
      onCallPassenger = { onCallPassenger(targetPickupMapBooking.passengerPhone) },
      onNavigate = {
        val lat = targetPickupMapBooking.pickupLat
        val lng = targetPickupMapBooking.pickupLng
        if (lat != null && lng != null) {
          launchMapsNavigation(
            context = context,
            lat = lat,
            lng = lng,
            label = targetPickupMapBooking.pickupLabel.ifBlank { targetPickupMapBooking.passengerName },
            onUnavailable = onNavigationUnavailable,
          )
        }
      },
      onDismiss = { pickupMapBooking = null },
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
  onOpenFullRouteMaps: (() -> Unit)? = null,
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

      if (ride.stopLocations.isNotEmpty()) {
        val stopNames = remember(ride.stopLocations) { ride.stopLocations.mapNotNull { it.name.takeIf(String::isNotBlank) } }
        var showAllStops by remember(ride.rideId) { mutableStateOf(false) }
        if (stopNames.isNotEmpty()) {
          Surface(
            onClick = { showAllStops = !showAllStops },
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("driver_saved_stops_strip"),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Route,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text =
                    if (stopNames.size <= 2 || showAllStops) stopNames.joinToString(" • ")
                    else "${stopNames.take(2).joinToString(" • ")} +${stopNames.size - 2}",
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.Medium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = if (showAllStops) 4 else 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
          text = "${DriverRideUtils.formatDepartureTime(ride.departureTimestamp, language)} • ${copy.routeDurationSummary(ride.distanceKm, ride.durationMins)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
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

      if (isLive && ride.availableSeats > 0) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = VerifiedBadgeBg,
          border = BorderStroke(1.dp, VerifiedBadgeFg.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("driver_open_seats_banner"),
        ) {
          Text(
            text =
              copy.driverOpenSeatsBanner(
                bookedSeats = ride.bookedSeatsCount(),
                totalSeats = ride.totalSeats,
                availableSeats = ride.availableSeats,
              ),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = VerifiedBadgeFg,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
          )
        }
      }

      if (onOpenFullRouteMaps != null) {
        FilledTonalButton(
          onClick = onOpenFullRouteMaps,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_full_route_maps_button"),
        ) {
          Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = copy.openGoogleMapsRouteButton,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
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
            val liveSpeedSuffix =
              ride.driverSpeedKmh
                ?.takeIf { isLiveSharingEnabled && it >= 5.0 }
                ?.let { " • ${it.roundToInt()} km/h" }
                .orEmpty()
            Text(
              text =
                if (isLiveSharingEnabled) {
                  if (lastBroadcastTimestampMs > 0L) {
                    "${copy.liveTrackingUpdatedPrefix} ${DriverRideUtils.formatTrackingFreshness(lastBroadcastTimestampMs, System.currentTimeMillis(), language)}$liveSpeedSuffix"
                  } else {
                    "${copy.driverLiveGpsToggleOnDesc}$liveSpeedSuffix"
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
  pathAlignment: BookingPathAlignment = BookingPathAlignment(isOffPath = false, reason = OffPathReason.ON_PATH, detourKm = 0.0),
  driverRefPoint: GeoPointData? = null,
  vehicleType: VehicleType = VehicleType.AUTO,
  language: AppLanguage = AppLanguage.HINDI,
  isCallVerified: Boolean = false,
  isAccepting: Boolean,
  isDeclining: Boolean,
  isVerifying: Boolean,
  copy: LocalizedCopy,
  onCallClick: () -> Unit,
  onVerifyByCallClick: () -> Unit = onCallClick,
  onViewPickupMapClick: () -> Unit = {},
  onNavigatePickupClick: () -> Unit = {},
  onNavigateDropClick: () -> Unit = {},
  onShowQrClick: () -> Unit,
  onAcceptClick: () -> Unit,
  onDeclineClick: () -> Unit,
  onVerifyPinClick: () -> Unit,
  onReportPassengerClick: () -> Unit = {},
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

  val riderPickupEta =
    remember(driverRefPoint, booking.pickupLat, booking.pickupLng, vehicleType) {
      val lat = booking.pickupLat
      val lng = booking.pickupLng
      if (driverRefPoint != null && booking.hasPickupPin() && lat != null && lng != null) {
        LiveArrivalTracker.estimateArrival(
          driverLat = driverRefPoint.latitude,
          driverLng = driverRefPoint.longitude,
          riderLat = lat,
          riderLng = lng,
          vehicleType = vehicleType,
        )
      } else {
        null
      }
    }

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border =
      BorderStroke(
        if (pathAlignment.isOffPath) 2.dp else 1.5.dp,
        if (pathAlignment.isOffPath) SeatLowAmber.copy(alpha = 0.8f)
        else MaterialTheme.colorScheme.outlineVariant,
      ),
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
        IconButton(
          onClick = onReportPassengerClick,
          modifier = Modifier.testTag("driver_report_passenger_${booking.bookingId}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.ReportProblem,
            contentDescription = if (language == AppLanguage.HINDI) "यात्री की शिकायत करें" else "Report passenger",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(19.dp),
          )
        }
      }

      if (pathAlignment.isOffPath) {
        val offPathReasonText =
          when (pathAlignment.reason) {
            OffPathReason.PICKUP_OFF_PATH -> copy.driverOffPathDetailPickup
            OffPathReason.DROP_OFF_PATH -> copy.driverOffPathDetailDrop
            OffPathReason.BOTH_OFF_PATH -> copy.driverOffPathDetailBoth
            OffPathReason.WRONG_DIRECTION -> copy.driverOffPathDetailDirection
            OffPathReason.ON_PATH -> ""
          }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = SeatLowAmber.copy(alpha = 0.16f),
          border = BorderStroke(1.dp, SeatLowAmber.copy(alpha = 0.65f)),
          modifier = Modifier.fillMaxWidth().testTag("driver_off_path_badge_${booking.bookingId}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.AltRoute,
              contentDescription = null,
              tint = SeatLowAmber,
              modifier = Modifier.size(18.dp).padding(top = 1.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "${copy.driverOffPathAlertTitle} • ${copy.offPathDetourBadge(pathAlignment.detourKm)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (offPathReasonText.isNotBlank()) {
                Text(
                  text = offPathReasonText,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      if (booking.pickupLabel.isNotBlank()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(
            imageVector = Icons.Rounded.LocationOn,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "${copy.bookedPickupPrefix} ${booking.pickupLabel}",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("driver_passenger_pickup_label_${booking.bookingId}"),
          )
        }
      }

      if (booking.dropLabel.isNotBlank()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(
            imageVector = Icons.Rounded.TripOrigin,
            contentDescription = null,
            tint = if (pathAlignment.isOffPath) SeatLowAmber else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = "${copy.bookedDropPrefix} ${booking.dropLabel}",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("driver_passenger_drop_label_${booking.bookingId}"),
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

        val simVerified = booking.phoneVerifiedViaHint == true
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (simVerified || isCallVerified) VerifiedBadgeBg else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
          modifier =
            Modifier.testTag(
              when {
                simVerified -> "passenger_sim_verified_${booking.bookingId}"
                isCallVerified -> "passenger_call_verified_${booking.bookingId}"
                else -> "passenger_call_needed_${booking.bookingId}"
              }
            ),
        ) {
          Text(
            text =
              when {
                simVerified -> copy.simPickedVerifiedChip
                isCallVerified -> copy.callVerifiedDoneBadge
                else -> copy.verifyByCallChip
              },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (simVerified || isCallVerified) VerifiedBadgeFg else MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }

        if (riderPickupEta != null && status != BookingStatus.CANCELLED && status != BookingStatus.COMPLETED) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.testTag("driver_rider_eta_${booking.bookingId}"),
          ) {
            Text(
              text =
                copy.riderDistanceAwayEtaText(
                  distanceLabel = LiveArrivalTracker.formatDistance(riderPickupEta.distanceMeters),
                  etaMinutes = riderPickupEta.etaMinutes,
                ),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }
      }

      if (status == BookingStatus.CONFIRMED) {
        val acceptDeadlineMs = booking.effectiveAcceptDeadlineMs()
        if (acceptDeadlineMs > 0L) {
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
          val timerTextColor =
            if (isUrgent) MaterialTheme.colorScheme.onErrorContainer
            else MaterialTheme.colorScheme.onSecondaryContainer

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = timerBg,
            border = BorderStroke(1.dp, timerAccent.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth().testTag("driver_accept_countdown_${booking.bookingId}"),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = timerAccent,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = copy.driverAcceptTimerLabel(remainingSecs),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = timerTextColor,
                  )
                }
                if (isUrgent) {
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.error,
                  ) {
                    Text(
                      text = copy.urgentAcceptLabel,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.ExtraBold,
                      color = MaterialTheme.colorScheme.onError,
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                  }
                }
              }
              LinearProgressIndicator(
                progress = { progress },
                color = timerAccent,
                trackColor = timerAccent.copy(alpha = 0.2f),
                modifier = Modifier.fillMaxWidth().height(5.dp),
              )
            }
          }
        }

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

      if (booking.hasPickupPin() && status != BookingStatus.CANCELLED && status != BookingStatus.COMPLETED) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledTonalButton(
            onClick = onViewPickupMapClick,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            modifier =
              Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("view_pickup_pin_${booking.bookingId}"),
          ) {
            Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = copy.viewPickupPinButton,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          OutlinedButton(
            onClick = onNavigatePickupClick,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            modifier =
              Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("navigate_pickup_${booking.bookingId}"),
          ) {
            Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = copy.navigatePickupButton,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      if (status == BookingStatus.ONBOARD) {
        Button(
          onClick = onNavigateDropClick,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("navigate_drop_${booking.bookingId}"),
        ) {
          Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = copy.navigateDropButton,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (booking.phoneVerifiedViaHint != true && !isCallVerified && status != BookingStatus.CANCELLED && status != BookingStatus.COMPLETED) {
        OutlinedButton(
          onClick = onVerifyByCallClick,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("verify_by_call_${booking.bookingId}"),
        ) {
          Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = copy.verifyByCallButton,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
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

@Composable
private fun DriverPickupMapDialog(
  booking: RideBookingDoc,
  ride: RideDoc,
  driverLocation: GeoPointData,
  vehicleType: VehicleType,
  language: AppLanguage,
  copy: LocalizedCopy,
  onCallPassenger: () -> Unit,
  onNavigate: () -> Unit,
  onDismiss: () -> Unit,
) {
  val pickupPlace = remember(booking.bookingId, booking.pickupLat, booking.pickupLng, booking.pickupLabel) {
    booking.toPickupPlaceOrNull()
  }
  val dropPlace = remember(ride.rideId, ride.toLat, ride.toLng) { ride.toDropPlace() }
  val eta =
    remember(driverLocation, booking.pickupLat, booking.pickupLng, vehicleType) {
      val lat = booking.pickupLat
      val lng = booking.pickupLng
      if (lat != null && lng != null) {
        LiveArrivalTracker.estimateArrival(
          driverLat = driverLocation.latitude,
          driverLng = driverLocation.longitude,
          riderLat = lat,
          riderLng = lng,
          vehicleType = vehicleType,
        )
      } else {
        null
      }
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxSize().testTag("driver_pickup_pin_dialog"),
      color = MaterialTheme.colorScheme.background,
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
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
              modifier = Modifier.testTag("close_pickup_pin_dialog_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = copy.dialogClose,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${copy.riderPickupPinTitle}: ${booking.passengerName}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (booking.pickupLabel.isNotBlank()) {
                Text(
                  text = booking.pickupLabel,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          OsmdroidMapView(
            userGpsLocation = pickupPlace?.let { GeoPointData(it.latitude, it.longitude) } ?: driverLocation,
            pickupLocation = pickupPlace,
            dropLocation = dropPlace,
            routeEstimate = null,
            matchedRides = emptyList(),
            language = language,
            recenterEventId = 0,
            mapPickModeActive = false,
            onMapCenterChanged = { _, _ -> },
            selectedRideId = ride.rideId,
            selectedRidePolyline = ride.routePolylinePoints.map { it.toGeoPointData() },
            hasRealGpsFix = false,
            initialCenter = pickupPlace?.let { GeoPointData(it.latitude, it.longitude) } ?: driverLocation,
            trackedDriverLocation = driverLocation,
            trackedDriverVehicleType = vehicleType,
            trackedDriverTitle = ride.driverName,
          )
        }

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
            if (eta != null) {
              Text(
                text =
                  copy.riderDistanceAwayEtaText(
                    distanceLabel = LiveArrivalTracker.formatDistance(eta.distanceMeters),
                    etaMinutes = eta.etaMinutes,
                  ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            if (booking.pickupNote.isNotBlank()) {
              Text(
                text = "${copy.postRidePickupNotePrefix} ${booking.pickupNote}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = onCallPassenger,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
              ) {
                Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(copy.callPassengerButton, fontWeight = FontWeight.Bold)
              }
              Button(
                onClick = onNavigate,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1.2f).heightIn(min = 48.dp),
              ) {
                Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(copy.navigatePickupButton, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }
  }
}

private fun launchMapsNavigation(
  context: Context,
  lat: Double,
  lng: Double,
  label: String,
  vehicleType: VehicleType? = null,
  onUnavailable: (() -> Unit)?,
): Boolean {
  val launched =
    MapsNavigationHelper.openTurnByTurnNavigation(
      context = context,
      lat = lat,
      lng = lng,
      label = label,
      vehicleType = vehicleType,
    )
  if (!launched) {
    onUnavailable?.invoke()
  }
  return launched
}

