package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.launch
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.VehicleType
import com.example.ui.components.IndianNumberPlateBadge
import com.example.ui.driver.KycChecklistCard
import com.example.ui.driver.KycExampleGuideDialog
import com.example.ui.driver.KycPhotoSlotCard
import com.example.ui.driver.kycFieldErrorMessage
import com.example.ui.legal.LegalPolicies
import com.example.ui.legal.PrivacyPolicyScreen
import com.example.ui.legal.SingleConsentCheckbox
import com.example.ui.legal.TermsAndConditionsScreen
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.VerifiedBadgeFg
import com.example.ui.viewmodel.DriverUiState
import com.example.ui.viewmodel.KycPhotoSlot

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriverKycScreen(
  uiState: DriverUiState,
  language: AppLanguage,
  copy: LocalizedCopy,
  onBackClick: () -> Unit,
  onDriverNameChanged: (String) -> Unit,
  onVillageNameChanged: (String) -> Unit,
  onVehicleTypeSelected: (VehicleType) -> Unit,
  onVehicleNumberChanged: (String) -> Unit,
  onLicenseNumberChanged: (String) -> Unit,
  onAttachPhotoUri: (KycPhotoSlot, android.net.Uri) -> Unit,
  onAttachPhotoBitmap: (KycPhotoSlot, android.graphics.Bitmap) -> Unit,
  onSubmitKyc: () -> Unit,
  onTermsAcceptedChanged: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var openLegalDoc by remember { mutableStateOf<LegalPolicies.LegalDocumentType?>(null) }
  var exampleGuideSlot by remember { mutableStateOf<KycPhotoSlot?>(null) }
  val fieldValidation = uiState.fieldValidation

  when (openLegalDoc) {
    LegalPolicies.LegalDocumentType.TERMS -> {
      TermsAndConditionsScreen(
        language = language,
        onBack = { openLegalDoc = null },
        modifier = modifier,
      )
      return
    }
    LegalPolicies.LegalDocumentType.PRIVACY -> {
      PrivacyPolicyScreen(
        language = language,
        onBack = { openLegalDoc = null },
        modifier = modifier,
      )
      return
    }
    null -> Unit
  }
  val selfiePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onAttachPhotoUri(KycPhotoSlot.SELFIE, uri)
    }
  val platePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onAttachPhotoUri(KycPhotoSlot.VEHICLE_PLATE, uri)
    }
  val idPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onAttachPhotoUri(KycPhotoSlot.ID_CARD, uri)
    }

  val selfieCamera =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
      if (bitmap != null) onAttachPhotoBitmap(KycPhotoSlot.SELFIE, bitmap)
    }
  val plateCamera =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
      if (bitmap != null) onAttachPhotoBitmap(KycPhotoSlot.VEHICLE_PLATE, bitmap)
    }
  val idCamera =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
      if (bitmap != null) onAttachPhotoBitmap(KycPhotoSlot.ID_CARD, bitmap)
    }

  exampleGuideSlot?.let { guideSlot ->
    KycExampleGuideDialog(
      slot = guideSlot,
      language = language,
      copy = copy,
      onDismiss = { exampleGuideSlot = null },
      onTakePhoto = {
        when (guideSlot) {
          KycPhotoSlot.SELFIE -> selfieCamera.launch()
          KycPhotoSlot.VEHICLE_PLATE -> plateCamera.launch()
          KycPhotoSlot.ID_CARD -> idCamera.launch()
        }
      },
      onPickFromGallery = {
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        when (guideSlot) {
          KycPhotoSlot.SELFIE -> selfiePicker.launch(request)
          KycPhotoSlot.VEHICLE_PLATE -> platePicker.launch(request)
          KycPhotoSlot.ID_CARD -> idPicker.launch(request)
        }
      },
    )
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .testTag("driver_kyc_screen"),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        IconButton(
          onClick = onBackClick,
          modifier = Modifier.testTag("kyc_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.cd_back),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = copy.kycScreenTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = copy.kycScreenSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (uiState.isOfflineError) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
          modifier = Modifier.fillMaxWidth().testTag("kyc_offline_banner"),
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

      // Personal & Vehicle details card
      Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          val nameErr = fieldValidation.nameError
          val showNameError =
            nameErr != null &&
              (uiState.driverName.isNotEmpty() || uiState.hasAttemptedSubmit)
          OutlinedTextField(
            value = uiState.driverName,
            onValueChange = onDriverNameChanged,
            enabled = !uiState.isSubmitting,
            singleLine = true,
            isError = showNameError,
            label = { Text(copy.kycDriverNameLabel) },
            supportingText = if (showNameError) {
              { Text(kycFieldErrorMessage(nameErr, language)) }
            } else null,
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = if (showNameError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
              )
            },
            trailingIcon = if (fieldValidation.nameError == null && uiState.driverName.isNotBlank()) {
              {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = VerifiedBadgeFg,
                )
              }
            } else null,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("kyc_driver_name_input"),
          )

          val villageErr = fieldValidation.villageError
          val showVillageError =
            villageErr != null &&
              (uiState.villageName.isNotEmpty() || uiState.hasAttemptedSubmit)
          OutlinedTextField(
            value = uiState.villageName,
            onValueChange = onVillageNameChanged,
            enabled = !uiState.isSubmitting,
            singleLine = true,
            isError = showVillageError,
            label = { Text(copy.kycVillageLabel) },
            supportingText = if (showVillageError) {
              { Text(kycFieldErrorMessage(villageErr, language)) }
            } else null,
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.LocationCity,
                contentDescription = null,
                tint = if (showVillageError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
              )
            },
            trailingIcon = if (fieldValidation.villageError == null && uiState.villageName.isNotBlank()) {
              {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = VerifiedBadgeFg,
                )
              }
            } else null,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("kyc_village_input"),
          )

          Text(
            text = copy.kycVehicleTypeLabel,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            VehicleType.entries.forEach { type ->
              val selected = uiState.vehicleType == type
              FilterChip(
                selected = selected,
                onClick = { onVehicleTypeSelected(type) },
                enabled = !uiState.isSubmitting,
                label = {
                  Text(
                    text = type.label(language),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  )
                },
                leadingIcon = {
                  Icon(
                    imageVector = type.icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                  ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("kyc_vehicle_${type.name}"),
              )
            }
          }

          val plateErr = fieldValidation.vehicleNumberError
          val showPlateError =
            plateErr != null &&
              (uiState.vehicleNumber.isNotEmpty() || uiState.hasAttemptedSubmit)
          OutlinedTextField(
            value = uiState.vehicleNumber,
            onValueChange = onVehicleNumberChanged,
            enabled = !uiState.isSubmitting,
            singleLine = true,
            isError = showPlateError,
            label = { Text(copy.kycVehicleNumberLabel) },
            placeholder = { Text(copy.kycVehicleNumberHint) },
            supportingText = if (showPlateError) {
              { Text(kycFieldErrorMessage(plateErr, language)) }
            } else {
              {
                Text(
                  if (language == AppLanguage.HINDI) "उदा: BR-32 AB 1234 या BR32AB1234"
                  else "e.g. BR-32 AB 1234 or BR32AB1234",
                )
              }
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.DirectionsCar,
                contentDescription = null,
                tint = if (showPlateError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
              )
            },
            trailingIcon = if (fieldValidation.vehicleNumberError == null && uiState.vehicleNumber.isNotBlank()) {
              {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = VerifiedBadgeFg,
                )
              }
            } else null,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("kyc_vehicle_number_input"),
          )

          if (uiState.vehicleNumber.isNotBlank()) {
            IndianNumberPlateBadge(
              vehicleNumber = uiState.vehicleNumber,
              vehicleType = uiState.vehicleType,
            )
          }

          val licenseErr = fieldValidation.licenseNumberError
          val showLicenseError =
            licenseErr != null &&
              (uiState.licenseNumber.isNotEmpty() || uiState.hasAttemptedSubmit)
          OutlinedTextField(
            value = uiState.licenseNumber,
            onValueChange = onLicenseNumberChanged,
            enabled = !uiState.isSubmitting,
            singleLine = true,
            isError = showLicenseError,
            label = { Text(copy.kycLicenseNumberLabel) },
            placeholder = { Text("BR32 20200012345") },
            supportingText = if (showLicenseError) {
              { Text(kycFieldErrorMessage(licenseErr, language)) }
            } else {
              {
                Text(
                  if (language == AppLanguage.HINDI) "15 अक्षर: राज्य + RTO + साल + 7 अंक"
                  else "Format: State + RTO + Year + 7 digits",
                )
              }
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Badge,
                contentDescription = null,
                tint = if (showLicenseError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
              )
            },
            trailingIcon = if (fieldValidation.licenseNumberError == null && uiState.licenseNumber.isNotBlank()) {
              {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = VerifiedBadgeFg,
                )
              }
            } else null,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("kyc_license_number_input"),
          )
        }
      }

      // 3 Photo slots with example reference guide photos & live quality checks
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "${copy.kycPhotoSectionTitle} (${uiState.uploadedPhotoCount}/3)",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = if (language == AppLanguage.HINDI) {
            "उदाहरण पर टैप करके देखें कि सही फ़ोटो कैसी होनी चाहिए।"
          } else {
            "Tap any example photo to see Do's & Don'ts before uploading."
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      KycPhotoSlotCard(
        slot = KycPhotoSlot.SELFIE,
        title = copy.kycSelfieLabel,
        base64Data = uiState.selfiePhotoBase64,
        issue = uiState.selfiePhotoIssue,
        isEncoding = uiState.encodingSlot == KycPhotoSlot.SELFIE,
        isDisabled = uiState.isSubmitting,
        language = language,
        copy = copy,
        onPickFromGallery = {
          selfiePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onTakePhoto = { selfieCamera.launch() },
        onViewExample = { exampleGuideSlot = KycPhotoSlot.SELFIE },
      )

      KycPhotoSlotCard(
        slot = KycPhotoSlot.VEHICLE_PLATE,
        title = copy.kycPlatePhotoLabel,
        base64Data = uiState.vehiclePlatePhotoBase64,
        issue = uiState.vehiclePlatePhotoIssue,
        isEncoding = uiState.encodingSlot == KycPhotoSlot.VEHICLE_PLATE,
        isDisabled = uiState.isSubmitting,
        language = language,
        copy = copy,
        onPickFromGallery = {
          platePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onTakePhoto = { plateCamera.launch() },
        onViewExample = { exampleGuideSlot = KycPhotoSlot.VEHICLE_PLATE },
      )

      KycPhotoSlotCard(
        slot = KycPhotoSlot.ID_CARD,
        title = copy.kycIdPhotoLabel,
        base64Data = uiState.idCardPhotoBase64,
        issue = uiState.idCardPhotoIssue,
        isEncoding = uiState.encodingSlot == KycPhotoSlot.ID_CARD,
        isDisabled = uiState.isSubmitting,
        language = language,
        copy = copy,
        onPickFromGallery = {
          idPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onTakePhoto = { idCamera.launch() },
        onViewExample = { exampleGuideSlot = KycPhotoSlot.ID_CARD },
      )

      KycChecklistCard(uiState = uiState, language = language)

      if (uiState.isSubmitting) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.fillMaxWidth().testTag("kyc_upload_progress_card"),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "${copy.kycSubmittingLabel} (${(uiState.uploadProgress * 100).toInt()}%)",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            LinearProgressIndicator(
              progress = { uiState.uploadProgress.coerceIn(0.1f, 1f) },
              color = MaterialTheme.colorScheme.primary,
              trackColor = MaterialTheme.colorScheme.surface,
              modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            )
          }
        }
      }

      if (uiState.errorMessage != null) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = uiState.errorMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      SingleConsentCheckbox(
        checked = uiState.termsAccepted,
        language = language,
        enabled = !uiState.isSubmitting,
        onCheckedChange = onTermsAcceptedChanged,
        onOpenTerms = { openLegalDoc = LegalPolicies.LegalDocumentType.TERMS },
        onOpenPrivacy = { openLegalDoc = LegalPolicies.LegalDocumentType.PRIVACY },
      )

      Button(
        onClick = onSubmitKyc,
        enabled = uiState.isFormValid && !uiState.isSubmitting && uiState.encodingSlot == null,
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
            .testTag("submit_kyc_button"),
      ) {
        if (uiState.isSubmitting) {
          CircularProgressIndicator(
            color = MaterialTheme.colorScheme.onPrimary,
            strokeWidth = 2.5.dp,
            modifier = Modifier.size(20.dp),
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.CloudUpload,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = if (uiState.isSubmitting) copy.kycSubmittingLabel else copy.kycSubmitButton,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}
