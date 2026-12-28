package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.repository.DriverKycApplicationDoc
import com.example.ui.components.IndianNumberPlateBadge
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.SeatAvailableGreen
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.ui.viewmodel.AdminFilterTab
import com.example.ui.viewmodel.DriverUiState
import com.example.util.ImageCompressionHelper

private data class ExpandablePhotoRequest(
  val title: String,
  val base64Data: String,
)

@Composable
fun AdminApprovalScreen(
  uiState: DriverUiState,
  language: AppLanguage,
  copy: LocalizedCopy,
  onBackClick: () -> Unit,
  onSelectFilter: (AdminFilterTab) -> Unit,
  onApprove: (String) -> Unit,
  onReject: (String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expandedPhoto by remember { mutableStateOf<ExpandablePhotoRequest?>(null) }
  var rejectTargetPhone by remember { mutableStateOf<String?>(null) }
  var rejectionReasonInput by remember { mutableStateOf("") }

  Box(
    modifier = modifier.fillMaxSize().testTag("admin_approval_screen"),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("admin_apps_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("admin_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = copy.adminTitle,
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = copy.adminSubtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (uiState.isOfflineError) {
        item {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
              )
              Text(
                text = copy.offlineErrorMessage,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AdminFilterChip(
            label =
              "${copy.adminFilterPending} (${uiState.adminApplications.count { it.status == "pending" }})",
            selected = uiState.adminFilter == AdminFilterTab.PENDING,
            onClick = { onSelectFilter(AdminFilterTab.PENDING) },
            testTag = "admin_filter_pending",
            modifier = Modifier.weight(1f),
          )
          AdminFilterChip(
            label =
              "${copy.adminFilterApproved} (${uiState.adminApplications.count { it.status == "approved" }})",
            selected = uiState.adminFilter == AdminFilterTab.APPROVED,
            onClick = { onSelectFilter(AdminFilterTab.APPROVED) },
            testTag = "admin_filter_approved",
            modifier = Modifier.weight(1f),
          )
          AdminFilterChip(
            label =
              "${copy.adminFilterRejected} (${uiState.adminApplications.count { it.status == "rejected" }})",
            selected = uiState.adminFilter == AdminFilterTab.REJECTED,
            onClick = { onSelectFilter(AdminFilterTab.REJECTED) },
            testTag = "admin_filter_rejected",
            modifier = Modifier.weight(1f),
          )
        }
      }

      val list = uiState.filteredAdminApplications
      if (list.isEmpty()) {
        item {
          Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("admin_empty_state"),
          ) {
            Text(
              text =
                if (uiState.adminFilter == AdminFilterTab.PENDING) copy.adminEmptyPending
                else copy.adminEmptyFiltered,
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth().padding(28.dp),
            )
          }
        }
      } else {
        items(items = list, key = { it.verifiedPhoneNumber }) { application ->
          AdminKycApplicationCard(
            application = application,
            language = language,
            copy = copy,
            isReviewing = uiState.isReviewingPhone == application.verifiedPhoneNumber,
            anyReviewInFlight = uiState.isReviewingPhone != null,
            onExpandPhoto = { title, base64 ->
              expandedPhoto = ExpandablePhotoRequest(title = title, base64Data = base64)
            },
            onApprove = { onApprove(application.verifiedPhoneNumber) },
            onRejectClick = {
              rejectionReasonInput = ""
              rejectTargetPhone = application.verifiedPhoneNumber
            },
          )
        }
      }

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }
  }

  val activePhoto = expandedPhoto
  if (activePhoto != null) {
    FullScreenPhotoPreviewDialog(
      request = activePhoto,
      onDismiss = { expandedPhoto = null },
    )
  }

  val targetPhone = rejectTargetPhone
  if (targetPhone != null) {
    AlertDialog(
      onDismissRequest = { rejectTargetPhone = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = copy.adminRejectDialogTitle,
          style = MaterialTheme.typography.titleLarge,
        )
      },
      text = {
        OutlinedTextField(
          value = rejectionReasonInput,
          onValueChange = { rejectionReasonInput = it.take(300) },
          label = { Text(copy.adminRejectReasonLabel) },
          minLines = 2,
          modifier = Modifier.fillMaxWidth().testTag("admin_reject_reason_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val phone = targetPhone
            val reason = rejectionReasonInput
            rejectTargetPhone = null
            onReject(phone, reason)
          },
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.heightIn(min = 52.dp).testTag("admin_confirm_reject_button"),
        ) {
          Text(
            text = copy.adminConfirmRejectButton,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      },
      dismissButton = {
        OutlinedButton(
          onClick = { rejectTargetPhone = null },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.heightIn(min = 52.dp),
        ) {
          Text(
            text = copy.dialogCancel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      },
    )
  }
}

@Composable
private fun AdminFilterChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    },
    colors =
      FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.primary,
      ),
    modifier = modifier.heightIn(min = 48.dp).testTag(testTag),
  )
}

@Composable
private fun AdminKycApplicationCard(
  application: DriverKycApplicationDoc,
  language: AppLanguage,
  copy: LocalizedCopy,
  isReviewing: Boolean,
  anyReviewInFlight: Boolean,
  onExpandPhoto: (String, String) -> Unit,
  onApprove: () -> Unit,
  onRejectClick: () -> Unit,
) {
  val statusColor =
    when (application.status) {
      "approved" -> VerifiedBadgeFg
      "rejected" -> MaterialTheme.colorScheme.error
      else -> SeatLowAmber
    }

  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, statusColor.copy(alpha = 0.6f)),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    modifier = Modifier.fillMaxWidth().testTag("admin_app_card_${application.verifiedPhoneNumber}"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = application.driverName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "${application.verifiedPhoneNumber} • ${application.villageName}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text =
              "${application.resolvedVehicleType().label(language)} • ID: ${application.licenseNumber}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color =
            if (application.status == "approved") VerifiedBadgeBg
            else MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (application.status == "approved") {
              Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = VerifiedBadgeFg,
                modifier = Modifier.size(15.dp),
              )
            }
            Text(
              text = application.status.uppercase(),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = statusColor,
            )
          }
        }
      }

      val autoCheck = remember(application) {
        com.example.domain.KycValidationRules.validateAllFields(
          driverName = application.driverName,
          villageName = application.villageName,
          vehicleType = application.resolvedVehicleType(),
          vehicleNumber = application.vehicleNumber,
          licenseNumber = application.licenseNumber,
        )
      }
      val photosDistinct = remember(application) {
        application.selfiePhotoData != application.vehiclePlatePhotoData &&
          application.selfiePhotoData != application.idCardPhotoData &&
          application.vehiclePlatePhotoData != application.idCardPhotoData &&
          com.example.domain.KycValidationRules.isValidJpegBase64Prefix(application.selfiePhotoData) &&
          com.example.domain.KycValidationRules.isValidJpegBase64Prefix(application.vehiclePlatePhotoData) &&
          com.example.domain.KycValidationRules.isValidJpegBase64Prefix(application.idCardPhotoData)
      }
      val allChecksPassed = autoCheck.isAllValid && photosDistinct

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        IndianNumberPlateBadge(
          vehicleNumber = application.vehicleNumber,
          vehicleType = application.resolvedVehicleType(),
        )
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (allChecksPassed) VerifiedBadgeBg else MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.testTag("admin_auto_check_${application.verifiedPhoneNumber}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = if (allChecksPassed) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
              contentDescription = null,
              tint = if (allChecksPassed) VerifiedBadgeFg else MaterialTheme.colorScheme.error,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = when {
                allChecksPassed && language == AppLanguage.HINDI -> "नियम पास"
                allChecksPassed -> "Checks Passed"
                language == AppLanguage.HINDI -> "जाँचें (अमान्य डेटा)"
                else -> "Flagged"
              },
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (allChecksPassed) VerifiedBadgeFg else MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      if (!application.rejectionReason.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = application.rejectionReason,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(10.dp),
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Text(
        text = copy.adminTapToExpandHint,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AdminPhotoThumbnail(
          label = copy.kycSelfieLabel,
          base64Data = application.selfiePhotoData,
          testTag = "admin_photo_${application.verifiedPhoneNumber}_selfie",
          onClick = { onExpandPhoto(copy.kycSelfieLabel, application.selfiePhotoData) },
          modifier = Modifier.weight(1f),
        )
        AdminPhotoThumbnail(
          label = copy.kycPlatePhotoLabel,
          base64Data = application.vehiclePlatePhotoData,
          testTag = "admin_photo_${application.verifiedPhoneNumber}_plate",
          onClick = { onExpandPhoto(copy.kycPlatePhotoLabel, application.vehiclePlatePhotoData) },
          modifier = Modifier.weight(1f),
        )
        AdminPhotoThumbnail(
          label = copy.kycIdPhotoLabel,
          base64Data = application.idCardPhotoData,
          testTag = "admin_photo_${application.verifiedPhoneNumber}_id",
          onClick = { onExpandPhoto(copy.kycIdPhotoLabel, application.idCardPhotoData) },
          modifier = Modifier.weight(1f),
        )
      }

      if (application.status != "approved") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onRejectClick,
            enabled = !anyReviewInFlight,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
            colors =
              ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier =
              Modifier
                .weight(0.9f)
                .heightIn(min = 52.dp)
                .testTag("admin_reject_${application.verifiedPhoneNumber}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = copy.adminRejectButton,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Button(
            onClick = onApprove,
            enabled = !anyReviewInFlight,
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = SeatAvailableGreen,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            modifier =
              Modifier
                .weight(1.2f)
                .heightIn(min = 52.dp)
                .testTag("admin_approve_${application.verifiedPhoneNumber}"),
          ) {
            if (isReviewing) {
              CircularProgressIndicator(
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(18.dp),
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = copy.adminApproveButton,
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

@Composable
private fun AdminPhotoThumbnail(
  label: String,
  base64Data: String,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bitmap = remember(base64Data) {
    ImageCompressionHelper.decodeBase64ToBitmap(base64Data)?.asImageBitmap()
  }

  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surfaceVariant,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier =
        Modifier
          .fillMaxWidth()
          .height(92.dp)
          .clip(RoundedCornerShape(12.dp))
          .clickable(enabled = bitmap != null, onClick = onClick)
          .testTag(testTag),
    ) {
      if (bitmap != null) {
        Box(modifier = Modifier.fillMaxSize()) {
          Image(
            bitmap = bitmap,
            contentDescription = "$label ${stringResource(R.string.cd_kyc_photo_preview)}",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.55f),
            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.ZoomIn,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.padding(4.dp).size(14.dp),
            )
          }
        }
      } else {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          Text(
            text = "—",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun FullScreenPhotoPreviewDialog(
  request: ExpandablePhotoRequest,
  onDismiss: () -> Unit,
) {
  val bitmap = remember(request.base64Data) {
    ImageCompressionHelper.decodeBase64ToBitmap(request.base64Data)?.asImageBitmap()
  }
  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = Color.Black.copy(alpha = 0.94f),
      modifier = Modifier.fillMaxSize().testTag("fullscreen_photo_dialog"),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = request.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.weight(1f),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
              onClick = {
                scale = (scale - 0.5f).coerceIn(1f, 4f)
                if (scale == 1f) offset = Offset.Zero
              },
              modifier = Modifier.background(Color.White.copy(alpha = 0.14f), CircleShape),
            ) {
              Icon(
                imageVector = Icons.Rounded.ZoomOut,
                contentDescription = stringResource(R.string.cd_zoom_out),
                tint = Color.White,
              )
            }
            IconButton(
              onClick = { scale = (scale + 0.5f).coerceIn(1f, 4f) },
              modifier = Modifier.background(Color.White.copy(alpha = 0.14f), CircleShape),
            ) {
              Icon(
                imageVector = Icons.Rounded.ZoomIn,
                contentDescription = stringResource(R.string.cd_zoom_in),
                tint = Color.White,
              )
            }
            IconButton(
              onClick = onDismiss,
              modifier =
                Modifier
                  .background(Color.White.copy(alpha = 0.18f), CircleShape)
                  .testTag("close_fullscreen_photo_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_close_preview),
                tint = Color.White,
              )
            }
          }
        }

        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .padding(16.dp)
              .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                  val newScale = (scale * zoom).coerceIn(1f, 4f)
                  scale = newScale
                  offset = if (newScale > 1f) offset + pan else Offset.Zero
                }
              },
          contentAlignment = Alignment.Center,
        ) {
          if (bitmap != null) {
            Image(
              bitmap = bitmap,
              contentDescription = request.title,
              contentScale = ContentScale.Fit,
              modifier =
                Modifier
                  .fillMaxSize()
                  .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y,
                  ),
            )
          }
        }
      }
    }
  }
}
