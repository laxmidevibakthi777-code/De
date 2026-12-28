package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PhoneForwarded
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AppLanguage
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.repository.AdminUserDoc
import com.example.ui.components.IndianNumberPlateBadge
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.SeatAvailableGreen
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.util.UpiPaymentHelper
import com.example.data.model.ComplaintDoc
import com.example.data.model.ComplaintStatus
import com.example.ui.viewmodel.AdminComplaintFilter
import com.example.ui.viewmodel.AdminFilterTab
import com.example.ui.viewmodel.AdminPortalTab
import com.example.ui.viewmodel.AdminPortalUiState
import com.example.ui.viewmodel.AdminRideFilter
import com.example.ui.viewmodel.AdminUserFilter
import com.example.ui.viewmodel.DriverUiState

@Composable
fun AdminPortalScreen(
  portalState: AdminPortalUiState,
  driverUiState: DriverUiState,
  adminEmail: String,
  language: AppLanguage,
  copy: LocalizedCopy,
  onSelectTab: (AdminPortalTab) -> Unit,
  onRefresh: () -> Unit,
  onLockAndExit: () -> Unit,
  onSelectKycFilter: (AdminFilterTab) -> Unit,
  onApproveKyc: (String) -> Unit,
  onRejectKyc: (String, String) -> Unit,
  onRideFilterChange: (AdminRideFilter) -> Unit,
  onRideSearchChange: (String) -> Unit,
  onModerateRide: (RideDoc, RideLifecycleStatus) -> Unit,
  onUserFilterChange: (AdminUserFilter) -> Unit,
  onUserSearchChange: (String) -> Unit,
  onUpdateUserRole: (AdminUserDoc, String, String) -> Unit,
  currentAdminUid: String = "",
  onBlockOrUnblockUser: (AdminUserDoc, Boolean, String) -> Unit = { _, _, _ -> },
  onComplaintFilterChange: (AdminComplaintFilter) -> Unit = {},
  onComplaintSearchChange: (String) -> Unit = {},
  onUpdateComplaintStatus: (ComplaintDoc, ComplaintStatus, String) -> Unit = { _, _, _ -> },
  onSaveVerificationConfig: (Boolean, String) -> Unit = { _, _ -> },
  onRotateWebhookSecret: () -> Unit = {},
  onDismissGeneratedSecret: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  BackHandler { onLockAndExit() }

  val isHindi = language == AppLanguage.HINDI
  val pendingKycCount = driverUiState.adminApplications.count { it.status == "pending" }
  var pendingRideAction by remember { mutableStateOf<Pair<RideDoc, RideLifecycleStatus>?>(null) }
  var pendingUserAction by remember { mutableStateOf<Triple<AdminUserDoc, String, String>?>(null) }
  var pendingBlockAction by remember { mutableStateOf<Pair<AdminUserDoc, Boolean>?>(null) }
  var blockReasonDraft by remember { mutableStateOf("") }

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = modifier.fillMaxSize().testTag("admin_portal_screen"),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
    // Executive Top Header
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 3.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(44.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.AdminPanelSettings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
              )
            }
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (isHindi) "Desiride कमांड सेंटर" else "Desiride Command Center",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = adminEmail,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(
            onClick = onRefresh,
            modifier = Modifier.testTag("admin_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = if (isHindi) "रीफ्रेश" else "Refresh",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          IconButton(
            onClick = onLockAndExit,
            modifier = Modifier.testTag("admin_lock_exit_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Lock,
              contentDescription = if (isHindi) "लॉक करें और बाहर निकलें" else "Lock and Exit",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }

        val tabs = AdminPortalTab.entries
        PrimaryTabRow(
          selectedTabIndex = tabs.indexOf(portalState.activeTab),
          containerColor = MaterialTheme.colorScheme.surface,
        ) {
          tabs.forEach { tab ->
            val selected = portalState.activeTab == tab
            val label =
              when (tab) {
                AdminPortalTab.OVERVIEW -> if (isHindi) "ओवरव्यू" else "Overview"
                AdminPortalTab.KYC ->
                  if (pendingKycCount > 0) "KYC ($pendingKycCount)" else "KYC"
                AdminPortalTab.RIDES -> if (isHindi) "सवारियाँ" else "Rides"
                AdminPortalTab.USERS -> if (isHindi) "यूज़र्स" else "Users"
                AdminPortalTab.COMPLAINTS -> {
                  val open = portalState.openComplaintsCount
                  if (isHindi) {
                    if (open > 0) "शिकायत ($open)" else "शिकायत"
                  } else {
                    if (open > 0) "Reports ($open)" else "Reports"
                  }
                }
              }
            val icon =
              when (tab) {
                AdminPortalTab.OVERVIEW -> Icons.Rounded.SpaceDashboard
                AdminPortalTab.KYC -> Icons.Rounded.VerifiedUser
                AdminPortalTab.RIDES -> Icons.Rounded.DirectionsCar
                AdminPortalTab.USERS -> Icons.Rounded.People
                AdminPortalTab.COMPLAINTS -> Icons.Rounded.ReportProblem
              }
            Tab(
              selected = selected,
              onClick = { onSelectTab(tab) },
              icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
              text = {
                Text(
                  text = label,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
              },
              modifier = Modifier.heightIn(min = 48.dp).testTag("admin_tab_${tab.name.lowercase()}"),
            )
          }
        }
      }
    }

    // Inline feedback banners
    if (!portalState.statusMessage.isNullOrBlank()) {
      Surface(
        color = VerifiedBadgeBg,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(10.dp),
      ) {
        Text(
          text = portalState.statusMessage,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Bold,
          color = VerifiedBadgeFg,
          modifier = Modifier.padding(10.dp),
        )
      }
    }
    if (!portalState.errorMessage.isNullOrBlank()) {
      Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(10.dp),
      ) {
        Text(
          text = portalState.errorMessage,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.padding(10.dp),
        )
      }
    }

    // Active Tab Body
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when (portalState.activeTab) {
        AdminPortalTab.OVERVIEW ->
          AdminOverviewTab(
            portalState = portalState,
            pendingKycCount = pendingKycCount,
            totalKycCount = driverUiState.adminApplications.size,
            adminEmail = adminEmail,
            isHindi = isHindi,
            copy = copy,
            onJumpTab = onSelectTab,
            onSaveVerificationConfig = onSaveVerificationConfig,
            onRotateWebhookSecret = onRotateWebhookSecret,
            onDismissGeneratedSecret = onDismissGeneratedSecret,
          )

        AdminPortalTab.KYC ->
          AdminApprovalScreen(
            uiState = driverUiState,
            language = language,
            copy = copy,
            onBackClick = { onSelectTab(AdminPortalTab.OVERVIEW) },
            onSelectFilter = onSelectKycFilter,
            onApprove = onApproveKyc,
            onReject = onRejectKyc,
          )

        AdminPortalTab.RIDES ->
          AdminRidesTab(
            portalState = portalState,
            language = language,
            isHindi = isHindi,
            onFilterChange = onRideFilterChange,
            onSearchChange = onRideSearchChange,
            onRequestStatusChange = { ride, targetStatus ->
              pendingRideAction = ride to targetStatus
            },
          )

        AdminPortalTab.USERS ->
          AdminUsersTab(
            portalState = portalState,
            currentAdminUid = currentAdminUid,
            isHindi = isHindi,
            onFilterChange = onUserFilterChange,
            onSearchChange = onUserSearchChange,
            onRequestRoleChange = { user, role, driverStatus ->
              pendingUserAction = Triple(user, role, driverStatus)
            },
            onRequestBlockToggle = { user, shouldBlock ->
              blockReasonDraft = ""
              pendingBlockAction = user to shouldBlock
            },
          )

        AdminPortalTab.COMPLAINTS ->
          AdminComplaintsTab(
            portalState = portalState,
            language = language,
            isHindi = isHindi,
            onFilterChange = onComplaintFilterChange,
            onSearchChange = onComplaintSearchChange,
            onUpdateStatus = onUpdateComplaintStatus,
            onJumpToUsersForPhone = { phone ->
              onUserFilterChange(AdminUserFilter.ALL)
              onUserSearchChange(phone)
              onSelectTab(AdminPortalTab.USERS)
            },
          )
      }
    }
  }
  }

  pendingRideAction?.let { (ride, targetStatus) ->
    val isCancel = targetStatus == RideLifecycleStatus.CANCELLED
    AlertDialog(
      onDismissRequest = { pendingRideAction = null },
      title = {
        Text(
          text =
            if (isCancel) {
              if (isHindi) "सवारी रद्द करें?" else "Force Cancel Ride?"
            } else {
              if (isHindi) "सवारी पूरी चिह्नित करें?" else "Mark Ride Completed?"
            },
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Text("${ride.driverName} • ${ride.fromName} → ${ride.toName} (${ride.vehicleNumber})")
      },
      confirmButton = {
        Button(
          onClick = {
            onModerateRide(ride, targetStatus)
            pendingRideAction = null
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor =
                if (isCancel) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            ),
          modifier = Modifier.heightIn(min = 48.dp).testTag("admin_confirm_ride_action"),
        ) {
          Text(if (isHindi) "पुष्टि करें" else "Confirm", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingRideAction = null },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(copy.dialogCancel)
        }
      },
    )
  }

  pendingUserAction?.let { (user, newRole, newDriverStatus) ->
    AlertDialog(
      onDismissRequest = { pendingUserAction = null },
      title = {
        Text(
          text = if (isHindi) "यूज़र एक्सेस बदलें?" else "Update User Access?",
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Text(
          "${user.fullName.ifBlank { user.verifiedPhoneNumber }} (${user.verifiedPhoneNumber}) → $newRole / $newDriverStatus"
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateUserRole(user, newRole, newDriverStatus)
            pendingUserAction = null
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("admin_confirm_user_action"),
        ) {
          Text(if (isHindi) "अपडेट करें" else "Update", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingUserAction = null },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(copy.dialogCancel)
        }
      },
    )
  }

  pendingBlockAction?.let { (targetUser, shouldBlock) ->
    val displayName = targetUser.fullName.ifBlank { targetUser.verifiedPhoneNumber }
    val roleLabel =
      if (targetUser.role == "driver") {
        if (isHindi) "ड्राइवर" else "Driver"
      } else {
        if (isHindi) "यात्री" else "Rider"
      }
    AlertDialog(
      onDismissRequest = {
        pendingBlockAction = null
        blockReasonDraft = ""
      },
      properties = DialogProperties(usePlatformDefaultWidth = false),
      modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 440.dp),
      title = {
        Text(
          text =
            if (shouldBlock) {
              if (isHindi) "खाता ब्लॉक करें?" else "Block Account?"
            } else {
              if (isHindi) "खाता अनब्लॉक करें?" else "Unblock Account?"
            },
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text =
              if (shouldBlock) {
                if (isHindi) {
                  "$displayName (${targetUser.verifiedPhoneNumber} • $roleLabel) ब्लॉक हो जाएगा और जब तक अनब्लॉक न किया जाए, ऐप का उपयोग नहीं कर सकेगा।"
                } else {
                  "$displayName (${targetUser.verifiedPhoneNumber} • $roleLabel) will be immediately locked out of their account until unblocked."
                }
              } else {
                if (isHindi) {
                  "$displayName (${targetUser.verifiedPhoneNumber} • $roleLabel) का खाता फिर से सक्रिय किया जाएगा ताकि वे ऐप का उपयोग कर सकें।"
                } else {
                  "$displayName (${targetUser.verifiedPhoneNumber} • $roleLabel) will regain full access to use their Desiride account."
                }
              },
            style = MaterialTheme.typography.bodyMedium,
          )
          if (shouldBlock) {
            OutlinedTextField(
              value = blockReasonDraft,
              onValueChange = { blockReasonDraft = it.take(300) },
              label = {
                Text(if (isHindi) "कारण (वैकल्पिक)" else "Reason (optional)")
              },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("admin_block_reason_input"),
            )
          } else if (targetUser.blockReason.isNotBlank()) {
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "${if (isHindi) "पिछला कारण:" else "Previous reason:"} ${targetUser.blockReason}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp),
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onBlockOrUnblockUser(targetUser, shouldBlock, blockReasonDraft.trim())
            pendingBlockAction = null
            blockReasonDraft = ""
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = if (shouldBlock) MaterialTheme.colorScheme.error else SeatAvailableGreen,
            ),
          modifier =
            Modifier
              .heightIn(min = 48.dp)
              .testTag(if (shouldBlock) "admin_confirm_block_user" else "admin_confirm_unblock_user"),
        ) {
          Text(
            text =
              if (shouldBlock) {
                if (isHindi) "ब्लॉक करें" else "Block Account"
              } else {
                if (isHindi) "अनब्लॉक करें" else "Unblock Account"
              },
            fontWeight = FontWeight.Bold,
          )
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            pendingBlockAction = null
            blockReasonDraft = ""
          },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(copy.dialogCancel)
        }
      },
    )
  }
}

@Composable
private fun AdminOverviewTab(
  portalState: AdminPortalUiState,
  pendingKycCount: Int,
  totalKycCount: Int,
  adminEmail: String,
  isHindi: Boolean,
  copy: LocalizedCopy,
  onJumpTab: (AdminPortalTab) -> Unit,
  onSaveVerificationConfig: (Boolean, String) -> Unit,
  onRotateWebhookSecret: () -> Unit,
  onDismissGeneratedSecret: () -> Unit,
) {
  val context = LocalContext.current
  var missedCallToggleDraft by remember(portalState.verificationConfig.missedCallEnabled) {
    mutableStateOf(portalState.verificationConfig.missedCallEnabled)
  }
  var missedCallDidDraft by remember(portalState.verificationConfig.missedCallDidDisplay) {
    mutableStateOf(portalState.verificationConfig.missedCallDidDisplay)
  }
  var copiedFeedbackLabel by remember(portalState.generatedWebhookSecret) {
    mutableStateOf<String?>(null)
  }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().testTag("admin_overview_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          KpiStatCard(
            title = if (isHindi) "लंबित KYC" else "Pending KYC",
            value = "$pendingKycCount",
            subtitle = if (isHindi) "कुल $totalKycCount आवेदन" else "$totalKycCount total apps",
            icon = Icons.Rounded.VerifiedUser,
            highlight = pendingKycCount > 0,
            onClick = { onJumpTab(AdminPortalTab.KYC) },
            modifier = Modifier.weight(1f).testTag("kpi_pending_kyc"),
          )
          KpiStatCard(
            title = if (isHindi) "लाइव सवारियाँ" else "Live Rides",
            value = "${portalState.activeRidesCount + portalState.inProgressRidesCount}",
            subtitle =
              if (isHindi) {
                "${portalState.completedRidesCount} पूर्ण"
              } else {
                "${portalState.completedRidesCount} completed"
              },
            icon = Icons.Rounded.DirectionsCar,
            highlight = false,
            onClick = { onJumpTab(AdminPortalTab.RIDES) },
            modifier = Modifier.weight(1f).testTag("kpi_live_rides"),
          )
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          KpiStatCard(
            title = if (isHindi) "कुल यूज़र्स" else "Registered Users",
            value = "${portalState.users.size}",
            subtitle =
              buildString {
                append("${portalState.totalDrivers} ${if (isHindi) "ड्राइवर" else "drivers"} • ")
                append("${portalState.totalRiders} ${if (isHindi) "यात्री" else "riders"}")
                if (portalState.blockedUsersCount > 0) {
                  append(" • ${portalState.blockedUsersCount} ${if (isHindi) "ब्लॉक" else "blocked"}")
                }
              },
            icon = Icons.Rounded.People,
            highlight = portalState.blockedUsersCount > 0,
            onClick = { onJumpTab(AdminPortalTab.USERS) },
            modifier = Modifier.weight(1f).testTag("kpi_users"),
          )
          KpiStatCard(
            title = if (isHindi) "सीधा किराया (₹)" else "Direct Fare Volume",
            value = "₹${portalState.estimatedGrossFareVolume}",
            subtitle = if (isHindi) "0% कमीशन • नकद/UPI" else "0% fee • Cash/UPI",
            icon = Icons.Rounded.CheckCircle,
            highlight = false,
            onClick = { onJumpTab(AdminPortalTab.RIDES) },
            modifier = Modifier.weight(1f).testTag("kpi_fare_volume"),
          )
        }
      }

      item {
        KpiStatCard(
          title = if (isHindi) "सुरक्षा शिकायतें" else "Safety Complaints",
          value = "${portalState.openComplaintsCount}",
          subtitle =
            if (isHindi) {
              "${portalState.urgentComplaintsCount} अति आवश्यक • कुल ${portalState.complaints.size}"
            } else {
              "${portalState.urgentComplaintsCount} urgent • ${portalState.complaints.size} total"
            },
          icon = Icons.Rounded.ReportProblem,
          highlight = portalState.openComplaintsCount > 0,
          onClick = { onJumpTab(AdminPortalTab.COMPLAINTS) },
          modifier = Modifier.fillMaxWidth().testTag("kpi_complaints"),
        )
      }

      item {
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = if (isHindi) "त्वरित प्रबंधन" else "Quick Actions",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Button(
              onClick = { onJumpTab(AdminPortalTab.KYC) },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
              Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text =
                  if (isHindi) "ड्राइवर KYC जांचें ($pendingKycCount)" else "Review Driver KYC ($pendingKycCount)",
                fontWeight = FontWeight.Bold,
              )
            }
            OutlinedButton(
              onClick = { onJumpTab(AdminPortalTab.RIDES) },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
              Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = if (isHindi) "सभी सवारियाँ मॉनिटर करें" else "Monitor All Live Rides",
                fontWeight = FontWeight.Bold,
              )
            }
            OutlinedButton(
              onClick = { onJumpTab(AdminPortalTab.USERS) },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
              Icon(Icons.Rounded.People, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = if (isHindi) "यूज़र डायरेक्टरी और भूमिकाएं" else "Manage Users & Roles",
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }

      item {
        val isMissedCallReady = portalState.verificationConfig.isMissedCallReady
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("admin_verification_settings_card"),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.PhoneForwarded,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = copy.adminVerificationTitle,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
              }
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isMissedCallReady) VerifiedBadgeBg else MaterialTheme.colorScheme.secondaryContainer,
              ) {
                Text(
                  text =
                    if (isMissedCallReady) {
                      if (isHindi) "मिस कॉल चालू" else "Missed Call Active"
                    } else {
                      if (isHindi) "100% फ्री मोड" else "100% Free Active"
                    },
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = if (isMissedCallReady) VerifiedBadgeFg else MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }

            Text(
              text = copy.adminVerificationSubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = copy.adminMissedCallSwitchLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(end = 12.dp),
              )
              Switch(
                checked = missedCallToggleDraft,
                onCheckedChange = { missedCallToggleDraft = it },
                modifier = Modifier.testTag("admin_missed_call_toggle"),
              )
            }

            OutlinedTextField(
              value = missedCallDidDraft,
              onValueChange = { missedCallDidDraft = it.take(24) },
              label = { Text(copy.adminMissedCallDidLabel) },
              placeholder = { Text("+91 80456 78901 / 1800...") },
              singleLine = true,
              enabled = !portalState.isSavingVerificationConfig,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("admin_missed_call_did_input"),
            )

            Button(
              onClick = {
                onSaveVerificationConfig(missedCallToggleDraft, missedCallDidDraft.trim())
              },
              enabled = !portalState.isSavingVerificationConfig,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_save_missed_call_button"),
            ) {
              if (portalState.isSavingVerificationConfig) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
              }
              Text(
                text = copy.adminSaveVerificationButton,
                fontWeight = FontWeight.Bold,
              )
            }

            HorizontalDivider()

            OutlinedButton(
              onClick = onRotateWebhookSecret,
              enabled = !portalState.isRotatingWebhookSecret,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_rotate_webhook_secret_button"),
            ) {
              if (portalState.isRotatingWebhookSecret) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
              } else {
                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
              }
              Text(
                text = copy.adminGenerateWebhookSecretButton,
                fontWeight = FontWeight.Bold,
              )
            }

            portalState.generatedWebhookSecret?.let { generated ->
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("admin_generated_secret_card"),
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
                    Text(
                      text = if (isHindi) "नया वेबहुक कॉन्फ़िग (अभी कॉपी करें)" else "New Webhook Credentials (Copy Now)",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.weight(1f),
                    )
                    IconButton(
                      onClick = onDismissGeneratedSecret,
                      modifier = Modifier.testTag("admin_dismiss_secret_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = copy.dialogClose,
                      )
                    }
                  }

                  Text(
                    text = if (isHindi) "Webhook URL:" else "Webhook URL:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = generated.webhookUrl,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.testTag("admin_generated_webhook_url"),
                  )
                  OutlinedButton(
                    onClick = {
                      if (UpiPaymentHelper.copyToClipboard(context, "Missed Call Webhook URL", generated.webhookUrl)) {
                        copiedFeedbackLabel = if (isHindi) "Webhook URL कॉपी हुआ" else "Webhook URL copied"
                      }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_copy_webhook_url_button"),
                  ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isHindi) "Webhook URL कॉपी करें" else "Copy Webhook URL", fontWeight = FontWeight.SemiBold)
                  }

                  Text(
                    text = if (isHindi) "Webhook Secret (x-desiride-secret):" else "Webhook Secret (x-desiride-secret):",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = generated.secret,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.testTag("admin_generated_webhook_secret"),
                  )
                  OutlinedButton(
                    onClick = {
                      if (UpiPaymentHelper.copyToClipboard(context, "Missed Call Webhook Secret", generated.secret)) {
                        copiedFeedbackLabel = if (isHindi) "Webhook Secret कॉपी हुआ" else "Webhook Secret copied"
                      }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_copy_webhook_secret_button"),
                  ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isHindi) "Webhook Secret कॉपी करें" else "Copy Webhook Secret", fontWeight = FontWeight.SemiBold)
                  }

                  copiedFeedbackLabel?.let { note ->
                    Text(
                      text = note,
                      style = MaterialTheme.typography.labelSmall,
                      color = VerifiedBadgeFg,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun KpiStatCard(
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  highlight: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = RoundedCornerShape(18.dp),
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (highlight) MaterialTheme.colorScheme.secondaryContainer
          else MaterialTheme.colorScheme.surface
      ),
    border =
      BorderStroke(
        width = if (highlight) 1.5.dp else 1.dp,
        color =
          if (highlight) SeatLowAmber else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier = modifier.clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (highlight) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = value,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun AdminRidesTab(
  portalState: AdminPortalUiState,
  language: AppLanguage,
  isHindi: Boolean,
  onFilterChange: (AdminRideFilter) -> Unit,
  onSearchChange: (String) -> Unit,
  onRequestStatusChange: (RideDoc, RideLifecycleStatus) -> Unit,
) {
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().testTag("admin_rides_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        OutlinedTextField(
          value = portalState.rideSearchQuery,
          onValueChange = onSearchChange,
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          placeholder = {
            Text(
              if (isHindi) "ड्राइवर, रूट या गाड़ी नंबर खोजें..." else "Search driver, route, or plate..."
            )
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("admin_ride_search_input"),
        )
      }
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(AdminRideFilter.entries) { filter ->
            val label =
              when (filter) {
                AdminRideFilter.ALL -> if (isHindi) "सभी" else "All"
                AdminRideFilter.ACTIVE -> if (isHindi) "लाइव" else "Active"
                AdminRideFilter.IN_PROGRESS -> if (isHindi) "यात्रा में" else "In Progress"
                AdminRideFilter.ENDED -> if (isHindi) "समाप्त" else "Ended"
              }
            FilterChip(
              selected = portalState.rideFilter == filter,
              onClick = { onFilterChange(filter) },
              label = { Text(label) },
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
        }
      }

      if (portalState.isLoadingRides && portalState.rides.isEmpty()) {
        item {
          Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
      } else if (portalState.filteredRides.isEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = if (isHindi) "कोई सवारी नहीं मिली।" else "No matching rides found.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(24.dp),
            )
          }
        }
      } else {
        items(portalState.filteredRides, key = { it.rideId }) { ride ->
          val status = ride.resolvedStatus()
          val isBusy = portalState.busyRideId == ride.rideId
          Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("admin_ride_card_${ride.rideId}"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "${ride.fromName} → ${ride.toName}",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color =
                    when (status) {
                      RideLifecycleStatus.ACTIVE -> VerifiedBadgeBg
                      RideLifecycleStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primaryContainer
                      RideLifecycleStatus.COMPLETED -> MaterialTheme.colorScheme.surfaceVariant
                      RideLifecycleStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer
                    },
                ) {
                  Text(
                    text = status.value.replace('_', ' ').uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color =
                      when (status) {
                        RideLifecycleStatus.ACTIVE -> VerifiedBadgeFg
                        RideLifecycleStatus.IN_PROGRESS -> MaterialTheme.colorScheme.onPrimaryContainer
                        RideLifecycleStatus.COMPLETED -> MaterialTheme.colorScheme.onSurfaceVariant
                        RideLifecycleStatus.CANCELLED -> MaterialTheme.colorScheme.onErrorContainer
                      },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${ride.driverName} • ${ride.resolvedVehicleType().shortChipLabel(language)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "₹${ride.pricePerSeat}/seat • ${ride.totalSeats - ride.availableSeats}/${ride.totalSeats} booked",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                  )
                }
                IndianNumberPlateBadge(
                  vehicleNumber = ride.vehicleNumber,
                  vehicleType = ride.resolvedVehicleType(),
                )
              }

              if (status == RideLifecycleStatus.ACTIVE || status == RideLifecycleStatus.IN_PROGRESS) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (status == RideLifecycleStatus.ACTIVE) {
                  OutlinedButton(
                    onClick = { onRequestStatusChange(ride, RideLifecycleStatus.CANCELLED) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_cancel_ride_${ride.rideId}"),
                  ) {
                    Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = if (isHindi) "सवारी रद्द करें (एडमिन)" else "Force Cancel Ride",
                      fontWeight = FontWeight.Bold,
                    )
                  }
                } else {
                  Button(
                    onClick = { onRequestStatusChange(ride, RideLifecycleStatus.COMPLETED) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SeatAvailableGreen),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_complete_ride_${ride.rideId}"),
                  ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = if (isHindi) "पूर्ण चिह्नित करें" else "Mark Completed",
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AdminUsersTab(
  portalState: AdminPortalUiState,
  currentAdminUid: String,
  isHindi: Boolean,
  onFilterChange: (AdminUserFilter) -> Unit,
  onSearchChange: (String) -> Unit,
  onRequestRoleChange: (AdminUserDoc, String, String) -> Unit,
  onRequestBlockToggle: (AdminUserDoc, Boolean) -> Unit,
) {
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().testTag("admin_users_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        OutlinedTextField(
          value = portalState.userSearchQuery,
          onValueChange = onSearchChange,
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          placeholder = {
            Text(if (isHindi) "नाम या मोबाइल नंबर खोजें..." else "Search name or phone number...")
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("admin_user_search_input"),
        )
      }
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(AdminUserFilter.entries) { filter ->
            val label =
              when (filter) {
                AdminUserFilter.ALL -> if (isHindi) "सभी" else "All"
                AdminUserFilter.DRIVERS -> if (isHindi) "ड्राइवर" else "Drivers"
                AdminUserFilter.RIDERS -> if (isHindi) "यात्री" else "Riders"
                AdminUserFilter.BLOCKED ->
                  if (portalState.blockedUsersCount > 0) {
                    if (isHindi) "ब्लॉक (${portalState.blockedUsersCount})" else "Blocked (${portalState.blockedUsersCount})"
                  } else {
                    if (isHindi) "ब्लॉक" else "Blocked"
                  }
              }
            FilterChip(
              selected = portalState.userFilter == filter,
              onClick = { onFilterChange(filter) },
              label = { Text(label) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("admin_user_filter_${filter.name.lowercase()}"),
            )
          }
        }
      }

      if (portalState.isLoadingUsers && portalState.users.isEmpty()) {
        item {
          Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
      } else if (portalState.filteredUsers.isEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = if (isHindi) "कोई यूज़र नहीं मिला।" else "No matching users found.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(24.dp),
            )
          }
        }
      } else {
        items(portalState.filteredUsers, key = { it.verifiedPhoneNumber }) { user ->
          val isBusy = portalState.busyUserPhone == user.verifiedPhoneNumber
          val isBlocked = user.isAccountBlocked()
          val isSelfAdmin = currentAdminUid.isNotBlank() && user.userId == currentAdminUid
          Card(
            shape = RoundedCornerShape(16.dp),
            colors =
              CardDefaults.cardColors(
                containerColor =
                  if (isBlocked) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.22f)
                  else MaterialTheme.colorScheme.surface
              ),
            border =
              BorderStroke(
                width = if (isBlocked) 1.5.dp else 1.dp,
                color =
                  if (isBlocked) MaterialTheme.colorScheme.error
                  else MaterialTheme.colorScheme.outlineVariant,
              ),
            modifier = Modifier.fillMaxWidth().testTag("admin_user_card_${user.verifiedPhoneNumber}"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Surface(
                  shape = CircleShape,
                  color =
                    when {
                      isBlocked -> MaterialTheme.colorScheme.errorContainer
                      user.role == "driver" -> MaterialTheme.colorScheme.primaryContainer
                      else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                  modifier = Modifier.size(40.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector =
                        when {
                          isBlocked -> Icons.Rounded.Block
                          user.role == "driver" -> Icons.Rounded.DirectionsCar
                          else -> Icons.Rounded.People
                        },
                      contentDescription = null,
                      tint =
                        if (isBlocked) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = user.fullName.ifBlank { if (isHindi) "Desiride यूज़र" else "Desiride User" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = user.verifiedPhoneNumber,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  val isGoogleHintVerified = user.boundSubscriptionId == 1
                  Text(
                    text =
                      if (isGoogleHintVerified) {
                        if (isHindi) "✓ Google फ़ोन हिंट" else "✓ Google Phone Hint"
                      } else {
                        if (isHindi) "मैनुअल नंबर" else "Manual entry"
                      },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color =
                      if (isGoogleHintVerified) VerifiedBadgeFg
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Column(
                  horizontalAlignment = Alignment.End,
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color =
                      if (user.driverStatus == "verified") VerifiedBadgeBg
                      else MaterialTheme.colorScheme.surfaceVariant,
                  ) {
                    Text(
                      text = "${user.role.uppercase()} • ${user.driverStatus}",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color =
                        if (user.driverStatus == "verified") VerifiedBadgeFg
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                  }
                  if (isBlocked) {
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                      Text(
                        text = if (isHindi) "ब्लॉक" else "BLOCKED",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier =
                          Modifier
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("admin_user_blocked_badge_${user.verifiedPhoneNumber}"),
                      )
                    }
                  }
                }
              }

              if (isBlocked && user.blockReason.isNotBlank()) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = "${if (isHindi) "कारण:" else "Reason:"} ${user.blockReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                if (!isBlocked && (user.role != "driver" || user.driverStatus != "verified")) {
                  Button(
                    onClick = { onRequestRoleChange(user, "driver", "verified") },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    modifier =
                      Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_verify_driver_${user.verifiedPhoneNumber}"),
                  ) {
                    Text(
                      text = if (isHindi) "ड्राइवर सत्यापित करें" else "Verify Driver",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                    )
                  }
                }
                if (!isBlocked && user.role == "driver") {
                  OutlinedButton(
                    onClick = { onRequestRoleChange(user, "rider", "none") },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    modifier =
                      Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_demote_rider_${user.verifiedPhoneNumber}"),
                  ) {
                    Text(
                      text = if (isHindi) "राइडर बनाएं" else "Set Rider",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                    )
                  }
                }
              }

              if (!isSelfAdmin) {
                if (isBlocked) {
                  Button(
                    onClick = { onRequestBlockToggle(user, false) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SeatAvailableGreen),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_unblock_user_${user.verifiedPhoneNumber}"),
                  ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = if (isHindi) "खाता अनब्लॉक करें" else "Unblock Account",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                } else {
                  OutlinedButton(
                    onClick = { onRequestBlockToggle(user, true) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_block_user_${user.verifiedPhoneNumber}"),
                  ) {
                    Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text =
                        if (user.role == "driver") {
                          if (isHindi) "ड्राइवर खाता ब्लॉक करें" else "Block Driver Account"
                        } else {
                          if (isHindi) "यूज़र खाता ब्लॉक करें" else "Block User Account"
                        },
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
          }
        }
      }
      item { Spacer(modifier = Modifier.height(12.dp)) }
    }
  }
}
