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
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
  modifier: Modifier = Modifier,
) {
  BackHandler { onLockAndExit() }

  val isHindi = language == AppLanguage.HINDI
  val pendingKycCount = driverUiState.adminApplications.count { it.status == "pending" }
  var pendingRideAction by remember { mutableStateOf<Pair<RideDoc, RideLifecycleStatus>?>(null) }
  var pendingUserAction by remember { mutableStateOf<Triple<AdminUserDoc, String, String>?>(null) }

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
              }
            val icon =
              when (tab) {
                AdminPortalTab.OVERVIEW -> Icons.Rounded.SpaceDashboard
                AdminPortalTab.KYC -> Icons.Rounded.VerifiedUser
                AdminPortalTab.RIDES -> Icons.Rounded.DirectionsCar
                AdminPortalTab.USERS -> Icons.Rounded.People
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
            onJumpTab = onSelectTab,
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
            isHindi = isHindi,
            onFilterChange = onUserFilterChange,
            onSearchChange = onUserSearchChange,
            onRequestRoleChange = { user, role, driverStatus ->
              pendingUserAction = Triple(user, role, driverStatus)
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
}

@Composable
private fun AdminOverviewTab(
  portalState: AdminPortalUiState,
  pendingKycCount: Int,
  totalKycCount: Int,
  adminEmail: String,
  isHindi: Boolean,
  onJumpTab: (AdminPortalTab) -> Unit,
) {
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
              "${portalState.totalDrivers} ${if (isHindi) "ड्राइवर" else "drivers"} • ${portalState.totalRiders} ${if (isHindi) "यात्री" else "riders"}",
            icon = Icons.Rounded.People,
            highlight = false,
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
  isHindi: Boolean,
  onFilterChange: (AdminUserFilter) -> Unit,
  onSearchChange: (String) -> Unit,
  onRequestRoleChange: (AdminUserDoc, String, String) -> Unit,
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
              }
            FilterChip(
              selected = portalState.userFilter == filter,
              onClick = { onFilterChange(filter) },
              label = { Text(label) },
              modifier = Modifier.heightIn(min = 48.dp),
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
          Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    if (user.role == "driver") MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                  modifier = Modifier.size(40.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector =
                        if (user.role == "driver") Icons.Rounded.DirectionsCar else Icons.Rounded.People,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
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
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                if (user.role != "driver" || user.driverStatus != "verified") {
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
                if (user.role == "driver") {
                  OutlinedButton(
                    onClick = { onRequestRoleChange(user, "rider", "none") },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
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
            }
          }
        }
      }
      item { Spacer(modifier = Modifier.height(12.dp)) }
    }
  }
}
