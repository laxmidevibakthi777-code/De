package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.ui.components.IndianNumberPlateBadge
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.ui.viewmodel.DriverUiState

@Composable
fun DriverGateScreen(
  uiState: DriverUiState,
  language: AppLanguage,
  copy: LocalizedCopy,
  onStartOrEditKyc: () -> Unit,
  onRefreshStatus: () -> Unit,
  onOpenAdminApproval: () -> Unit,
  onOpenDriverDashboard: () -> Unit = {},
  onOpenPostRide: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("driver_gate_screen"),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      if (uiState.isLoadingApplication && uiState.myApplication == null) {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(
              text = copy.driverGateTitle,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      } else {
        val application = uiState.myApplication
        when (application?.status) {
          null -> {
            DriverNotAppliedCard(
              copy = copy,
              onStartKyc = onStartOrEditKyc,
            )
          }

          "pending" -> {
            DriverPendingCard(
              driverName = application.driverName,
              villageName = application.villageName,
              vehicleType = application.resolvedVehicleType().label(language),
              vehicleNumber = application.vehicleNumber,
              resolvedVehicleType = application.resolvedVehicleType(),
              copy = copy,
              onRefreshStatus = onRefreshStatus,
              onEditKyc = onStartOrEditKyc,
            )
          }

          "rejected" -> {
            DriverRejectedCard(
              driverName = application.driverName,
              rejectionReason = application.rejectionReason.orEmpty(),
              copy = copy,
              onResubmitKyc = onStartOrEditKyc,
            )
          }

          "approved" -> {
            DriverVerifiedCard(
              driverName = application.driverName,
              villageName = application.villageName,
              vehicleTypeLabel = application.resolvedVehicleType().label(language),
              vehicleNumber = application.vehicleNumber,
              resolvedVehicleType = application.resolvedVehicleType(),
              copy = copy,
              onOpenDriverDashboard = onOpenDriverDashboard,
              onOpenPostRide = onOpenPostRide,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@Composable
private fun DriverNotAppliedCard(
  copy: LocalizedCopy,
  onStartKyc: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    modifier = Modifier.fillMaxWidth().testTag("driver_not_applied_card"),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(72.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.LocalTaxi,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp),
          )
        }
      }

      Text(
        text = copy.driverGateTitle,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )

      Text(
        text = copy.driverGateSubtitle,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      Button(
        onClick = onStartKyc,
        shape = RoundedCornerShape(16.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag("start_driver_kyc_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Badge,
          contentDescription = null,
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = copy.driverStartKycButton,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun DriverPendingCard(
  driverName: String,
  villageName: String,
  vehicleType: String,
  vehicleNumber: String,
  resolvedVehicleType: com.example.data.model.VehicleType,
  copy: LocalizedCopy,
  onRefreshStatus: () -> Unit,
  onEditKyc: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, SeatLowAmber),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    modifier = Modifier.fillMaxWidth().testTag("driver_pending_card"),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.size(68.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.HourglassTop,
            contentDescription = null,
            tint = SeatLowAmber,
            modifier = Modifier.size(34.dp),
          )
        }
      }

      Text(
        text = copy.driverPendingTitle,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )

      Text(
        text = copy.driverPendingSubtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.Start,
      ) {
        Text(
          text = "$driverName • $villageName",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = vehicleType,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        IndianNumberPlateBadge(
          vehicleNumber = vehicleNumber,
          vehicleType = resolvedVehicleType,
        )
      }

      Button(
        onClick = onRefreshStatus,
        shape = RoundedCornerShape(14.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("refresh_kyc_status_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Refresh,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = copy.driverRefreshStatusButton,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
        )
      }

      OutlinedButton(
        onClick = onEditKyc,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("update_kyc_details_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.EditNote,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = copy.driverUpdateKycButton,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun DriverRejectedCard(
  driverName: String,
  rejectionReason: String,
  copy: LocalizedCopy,
  onResubmitKyc: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
    modifier = Modifier.fillMaxWidth().testTag("driver_rejected_card"),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.size(64.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.ReportProblem,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(32.dp),
          )
        }
      }

      Text(
        text = copy.driverRejectedTitle,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
      )

      if (rejectionReason.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "$driverName: $rejectionReason",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      Button(
        onClick = onResubmitKyc,
        shape = RoundedCornerShape(14.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag("resubmit_kyc_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.EditNote,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = copy.driverResubmitKycButton,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun DriverVerifiedCard(
  driverName: String,
  villageName: String,
  vehicleTypeLabel: String,
  vehicleNumber: String,
  resolvedVehicleType: com.example.data.model.VehicleType,
  copy: LocalizedCopy,
  onOpenDriverDashboard: () -> Unit,
  onOpenPostRide: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(22.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(2.dp, VerifiedBadgeFg),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    modifier = Modifier.fillMaxWidth().testTag("driver_verified_card"),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = VerifiedBadgeBg,
        modifier = Modifier.size(72.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.VerifiedUser,
            contentDescription = copy.verifiedDriverBadge,
            tint = VerifiedBadgeFg,
            modifier = Modifier.size(38.dp),
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(20.dp),
        color = VerifiedBadgeBg,
        border = BorderStroke(1.dp, VerifiedBadgeFg.copy(alpha = 0.35f)),
      ) {
        Text(
          text = copy.driverVerifiedTitle,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = VerifiedBadgeFg,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
      }

      Text(
        text = copy.driverVerifiedSubtitle,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = "$driverName • $villageName",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = vehicleTypeLabel,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        IndianNumberPlateBadge(
          vehicleNumber = vehicleNumber,
          vehicleType = resolvedVehicleType,
        )
      }

      Button(
        onClick = onOpenDriverDashboard,
        shape = RoundedCornerShape(16.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag("open_driver_dashboard_button"),
      ) {
        Icon(Icons.Rounded.LocalTaxi, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = copy.driverOpenDashboardButton,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      }

      OutlinedButton(
        onClick = onOpenPostRide,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("verified_card_post_ride_button"),
      ) {
        Text(
          text = copy.driverPostRideButton,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}
