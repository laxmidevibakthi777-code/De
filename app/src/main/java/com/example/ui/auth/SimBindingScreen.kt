package com.example.ui.auth

import android.app.Activity
import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import java.util.Locale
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.ui.components.DesiRideTopAppBar
import com.example.ui.state.LocalizedCopy
import com.example.ui.state.localizedCopy
import com.example.ui.legal.LegalPolicies
import com.example.ui.legal.PrivacyPolicyScreen
import com.example.ui.legal.SingleConsentCheckbox
import com.example.ui.legal.TermsAndConditionsScreen
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.util.BiometricHelper
import com.example.util.ImageCompressionHelper
import com.example.util.PhoneNumberHintHelper
import com.example.util.PhoneValidationResult
import kotlinx.coroutines.launch

@Composable
fun SimBindingScreen(
  uiState: SimBindingUiState,
  language: AppLanguage,
  onToggleLanguage: () -> Unit,
  onPhoneNumberChanged: (String) -> Unit,
  onRequestHintStarted: () -> Unit,
  onPhoneHintSelected: (String?) -> Unit,
  onPhoneHintUnavailable: () -> Unit,
  onPhoneHintCancelled: () -> Unit,
  onConfirmPhoneClick: () -> Unit,
  onBackToPhoneStep: () -> Unit,
  onFullNameChanged: (String) -> Unit,
  onSelfieCaptured: (Bitmap) -> Unit,
  onSetupPinChanged: (String) -> Unit,
  onBiometricToggleChanged: (Boolean) -> Unit,
  onRoleSelected: (String) -> Unit,
  onCompleteProfileSetup: () -> Unit,
  onTermsAcceptedChanged: (Boolean) -> Unit = {},
  onSwitchGoogleAccount: (() -> Unit)? = null,
  onRetryExistingAccountCheck: (() -> Unit)? = null,
  onStartMissedCallClick: () -> Unit = {},
  onCheckMissedCallStatusClick: () -> Unit = {},
  onDismissMissedCallClick: () -> Unit = {},
  onResetPhoneVerification: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val ctx = LocalContext.current
  val activity = remember(ctx) { BiometricHelper.findFragmentActivity(ctx) }
  val copy = localizedCopy(language)
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var openLegalDoc by remember { mutableStateOf<LegalPolicies.LegalDocumentType?>(null) }
  var showManualConfirmDialog by remember { mutableStateOf(false) }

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

  val phoneHintLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
      val host = activity
      if (result.resultCode == Activity.RESULT_OK && host != null) {
        val number = PhoneNumberHintHelper.extractPhoneNumber(host, result.data)
        if (number != null) {
          onPhoneHintSelected(number)
        } else {
          onPhoneHintUnavailable()
        }
      } else {
        onPhoneHintCancelled()
      }
    }

  val launchPhoneHintPicker = {
    val host = activity
    if (host == null) {
      onPhoneHintUnavailable()
    } else {
      onRequestHintStarted()
      PhoneNumberHintHelper.requestHintIntent(
        activity = host,
        onSuccess = { intentSenderRequest ->
          try {
            phoneHintLauncher.launch(intentSenderRequest)
          } catch (_: Exception) {
            onPhoneHintUnavailable()
          }
        },
        onFailure = { onPhoneHintUnavailable() },
      )
    }
  }

  BackHandler(enabled = uiState.stage == AuthLockStage.STAGE_A_PROFILE_SETUP) {
    onBackToPhoneStep()
  }

  LaunchedEffect(uiState.errorMessage) {
    val msg = uiState.errorMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("sim_binding_screen"),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      DesiRideTopAppBar(
        language = language,
        copy = copy,
        onToggleLanguage = onToggleLanguage,
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .imePadding()
          .verticalScroll(rememberScrollState()),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        SetupStepProgressHeader(
          currentStep = if (uiState.stage == AuthLockStage.STAGE_A_PROFILE_SETUP) 2 else 1,
          label =
            if (uiState.stage == AuthLockStage.STAGE_A_PROFILE_SETUP) copy.stepTwoOfTwoLabel
            else copy.stepOneOfTwoLabel,
        )

        when (uiState.stage) {
          AuthLockStage.STAGE_A_PROFILE_SETUP -> {
            StageAProfileSecuritySetupContent(
              uiState = uiState,
              language = language,
              copy = copy,
              onBackClick = onBackToPhoneStep,
              onFullNameChanged = onFullNameChanged,
              onSelfieCaptured = onSelfieCaptured,
              onCameraUnavailable = {
                scope.launch { snackbarHostState.showSnackbar(copy.setupCameraUnavailableError) }
              },
              onSetupPinChanged = onSetupPinChanged,
              onBiometricToggleChanged = onBiometricToggleChanged,
              onRoleSelected = onRoleSelected,
              onTermsAcceptedChanged = onTermsAcceptedChanged,
              onOpenTerms = { openLegalDoc = LegalPolicies.LegalDocumentType.TERMS },
              onOpenPrivacy = { openLegalDoc = LegalPolicies.LegalDocumentType.PRIVACY },
              onCompleteProfileSetup = onCompleteProfileSetup,
            )
          }

          else -> {
            StageAPhoneHintContent(
              uiState = uiState,
              language = language,
              copy = copy,
              onPickFromDeviceClick = launchPhoneHintPicker,
              onPhoneNumberChanged = onPhoneNumberChanged,
              onConfirmPhoneClick = {
                if (!uiState.isCurrentNumberVerified && !uiState.isMissedCallAvailable && uiState.isPhoneValid) {
                  showManualConfirmDialog = true
                } else {
                  onConfirmPhoneClick()
                }
              },
              onSwitchGoogleAccount = onSwitchGoogleAccount,
              onRetryExistingAccountCheck = onRetryExistingAccountCheck,
              onStartMissedCallClick = onStartMissedCallClick,
              onResetPhoneVerification = onResetPhoneVerification,
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }

  if (showManualConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showManualConfirmDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Rounded.PhoneAndroid,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(28.dp),
        )
      },
      title = {
        Text(
          text = copy.manualPhoneConfirmTitle,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
        )
      },
      text = {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.fillMaxWidth().testTag("manual_phone_confirm_dialog"),
        ) {
          Text(
            text = copy.manualPhoneConfirmBody,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = PhoneNumberHintHelper.formatIndianDisplay(uiState.phoneNumberInput),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showManualConfirmDialog = false
            onConfirmPhoneClick()
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_manual_phone_button"),
        ) {
          Text(copy.manualPhoneConfirmAction, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showManualConfirmDialog = false },
          modifier = Modifier.heightIn(min = 48.dp).testTag("cancel_manual_phone_button"),
        ) {
          Text(copy.dialogCancel, fontWeight = FontWeight.Bold)
        }
      },
    )
  }

  if (uiState.missedCallDialogVisible) {
    MissedCallVerificationDialog(
      uiState = uiState,
      copy = copy,
      onDialDid = { dialNumber ->
        val intent =
          android.content.Intent(
            android.content.Intent.ACTION_DIAL,
            android.net.Uri.parse("tel:$dialNumber"),
          )
        try {
          ctx.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
          scope.launch { snackbarHostState.showSnackbar(copy.dialerErrorText) }
        }
      },
      onCheckStatusClick = onCheckMissedCallStatusClick,
      onRetryClick = onStartMissedCallClick,
      onDismiss = onDismissMissedCallClick,
    )
  }
}

@Composable
private fun SetupStepProgressHeader(
  currentStep: Int,
  label: String,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier
            .weight(1f)
            .height(6.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(MaterialTheme.colorScheme.primary),
      )
      Box(
        modifier =
          Modifier
            .weight(1f)
            .height(6.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(
              if (currentStep >= 2) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant,
            ),
      )
    }
  }
}

@Composable
private fun StageAPhoneHintContent(
  uiState: SimBindingUiState,
  language: AppLanguage,
  copy: LocalizedCopy,
  onPickFromDeviceClick: () -> Unit,
  onPhoneNumberChanged: (String) -> Unit,
  onConfirmPhoneClick: () -> Unit,
  onResetPhoneVerification: () -> Unit = {},
  onSwitchGoogleAccount: (() -> Unit)? = null,
  onRetryExistingAccountCheck: (() -> Unit)? = null,
  onStartMissedCallClick: () -> Unit = {},
) {
  val isHindi = language == AppLanguage.HINDI
  HeroSecurityCard(copy = copy)

  AnimatedVisibility(visible = uiState.accountLookupFailed && onRetryExistingAccountCheck != null) {
    Card(
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
      border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
      modifier = Modifier.fillMaxWidth().testTag("account_lookup_retry_card"),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text =
            if (isHindi) {
              "आपका पुराना खाता जांचने में नेटवर्क त्रुटि हुई। यदि आपका खाता पहले से है तो पुनः प्रयास करें।"
            } else {
              "Could not check your existing account online. If you already created an account, retry below."
            },
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        OutlinedButton(
          onClick = { onRetryExistingAccountCheck?.invoke() },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("retry_existing_account_check_button"),
        ) {
          Text(
            text = if (isHindi) "मौजूदा खाता दोबारा जांचें" else "Retry Existing Account Check",
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }

  AnimatedVisibility(visible = uiState.deviceMismatchReset) {
    Card(
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
      border = BorderStroke(1.5.dp, SeatLowAmber),
      modifier = Modifier.fillMaxWidth().testTag("device_reset_banner"),
    ) {
      Row(
        modifier = Modifier.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Info,
          contentDescription = null,
          tint = SeatLowAmber,
          modifier = Modifier.size(24.dp),
        )
        Text(
          text = copy.simSwapLockedNotice,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }
    }
  }

  // Unified 100% Free Phone Verification Card (Google Phone Hint + Optional Admin-Enabled Missed Call)
  val verifiedMethodLabel =
    if (uiState.verificationMethod == PhoneVerificationMethod.MISSED_CALL) {
      copy.missedCallVerifiedBadge
    } else {
      copy.phoneVerifiedViaGoogleChip
    }
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border =
      BorderStroke(
        1.5.dp,
        if (uiState.isCurrentNumberVerified) VerifiedBadgeFg
        else MaterialTheme.colorScheme.outlineVariant,
      ),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      if (uiState.isCurrentNumberVerified) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = VerifiedBadgeBg,
          border = BorderStroke(1.2.dp, VerifiedBadgeFg.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("phone_hint_selected_badge"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = VerifiedBadgeFg,
                modifier = Modifier.size(24.dp),
              )
              Column {
                Text(
                  text = verifiedMethodLabel,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = VerifiedBadgeFg,
                )
                Text(
                  text = PhoneNumberHintHelper.formatIndianDisplay(uiState.phoneNumberInput),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.ExtraBold,
                  color = VerifiedBadgeFg,
                )
              }
            }
            TextButton(
              onClick = onResetPhoneVerification,
              modifier = Modifier.heightIn(min = 48.dp).testTag("pick_phone_hint_button"),
            ) {
              Text(
                text = copy.changeNumberInlineButton,
                fontWeight = FontWeight.Bold,
                color = VerifiedBadgeFg,
              )
            }
          }
        }
      } else {
        Button(
          onClick = onPickFromDeviceClick,
          enabled = !uiState.isRequestingPhoneHint && !uiState.isCheckingExistingAccount,
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 52.dp)
              .testTag("pick_phone_hint_button"),
        ) {
          if (uiState.isRequestingPhoneHint) {
            CircularProgressIndicator(
              color = MaterialTheme.colorScheme.primary,
              strokeWidth = 2.5.dp,
              modifier = Modifier.size(20.dp),
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.ContactPhone,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = copy.simPermissionButton,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }

        AnimatedVisibility(visible = uiState.phoneHintUnavailableNotice) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth().testTag("phone_hint_unavailable_note"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = copy.simSlotNoSimLabel,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
          Text(
            text = copy.orEnterManuallyLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        }

        PhoneInputSection(
          phoneNumber = uiState.phoneNumberInput,
          validationResult = uiState.phoneValidationResult,
          showValidationError = uiState.phoneValidationError,
          copy = copy,
          onPhoneNumberChanged = onPhoneNumberChanged,
        )

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = VerifiedBadgeBg.copy(alpha = 0.7f),
          border = BorderStroke(1.dp, VerifiedBadgeFg.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth().testTag("sim_binding_zero_cost_note"),
        ) {
          Text(
            text = copy.zeroCostVerificationNote,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = VerifiedBadgeFg,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }

        AnimatedVisibility(
          visible = uiState.isPhoneValid && uiState.isMissedCallAvailable,
        ) {
          OutlinedButton(
            onClick = onStartMissedCallClick,
            enabled = !uiState.isStartingMissedCall && !uiState.isCheckingExistingAccount,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
            colors =
              ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.secondary,
              ),
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("missed_call_verify_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Call,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(copy.missedCallVerifyButton, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }

  val inlineErrorText =
    when (uiState.phoneValidationResult) {
      is PhoneValidationResult.Incomplete -> copy.phoneErrorIncomplete
      PhoneValidationResult.InvalidStartDigit -> copy.phoneErrorStartDigit
      PhoneValidationResult.RepeatingOrDummy -> copy.phoneErrorDummy
      else -> copy.simNotVerifiedError
    }

  AnimatedVisibility(visible = uiState.phoneValidationError) {
    Card(
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
      border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
      modifier = Modifier.fillMaxWidth().testTag("phone_error_card"),
    ) {
      Row(
        modifier = Modifier.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.ErrorOutline,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(24.dp),
        )
        Text(
          text = inlineErrorText,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onErrorContainer,
        )
      }
    }
  }

  AnimatedVisibility(visible = uiState.verificationRequiredError && !uiState.isCurrentNumberVerified) {
    Card(
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
      border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
      modifier = Modifier.fillMaxWidth().testTag("phone_verification_required_card"),
    ) {
      Row(
        modifier = Modifier.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.ErrorOutline,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(24.dp),
        )
        Text(
          text = copy.verificationRequiredNote,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onErrorContainer,
        )
      }
    }
  }

  Button(
    onClick = onConfirmPhoneClick,
    enabled = uiState.isPhoneValid && !uiState.isCheckingExistingAccount,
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
        .testTag("verify_sim_button"),
  ) {
    if (uiState.isCheckingExistingAccount) {
      CircularProgressIndicator(
        color = MaterialTheme.colorScheme.onPrimary,
        strokeWidth = 2.5.dp,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = copy.checkingExistingAccountLabel,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
      )
    } else {
      Text(
        text = copy.verifySimActionButton,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
      )
      Spacer(modifier = Modifier.width(8.dp))
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
        contentDescription = null,
        modifier = Modifier.size(22.dp),
      )
    }
  }

  if (onSwitchGoogleAccount != null) {
    TextButton(
      onClick = onSwitchGoogleAccount,
      shape = RoundedCornerShape(14.dp),
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("stage_a_sign_in_existing_button"),
    ) {
      Text(
        text =
          if (isHindi) "दूसरा Google खाता उपयोग करें"
          else "Use a different Google Account",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun StageAProfileSecuritySetupContent(
  uiState: SimBindingUiState,
  language: AppLanguage,
  copy: LocalizedCopy,
  onBackClick: () -> Unit,
  onFullNameChanged: (String) -> Unit,
  onSelfieCaptured: (Bitmap) -> Unit,
  onCameraUnavailable: () -> Unit,
  onSetupPinChanged: (String) -> Unit,
  onBiometricToggleChanged: (Boolean) -> Unit,
  onRoleSelected: (String) -> Unit,
  onTermsAcceptedChanged: (Boolean) -> Unit,
  onOpenTerms: () -> Unit,
  onOpenPrivacy: () -> Unit,
  onCompleteProfileSetup: () -> Unit,
) {
  var pinVisible by remember { mutableStateOf(false) }

  val selfieCameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
      if (bitmap != null) {
        onSelfieCaptured(bitmap)
      }
    }

  val previewBitmap = remember(uiState.selfieBase64) {
    ImageCompressionHelper.decodeBase64ToBitmap(uiState.selfieBase64)?.asImageBitmap()
  }

  Column(
    modifier = Modifier.fillMaxWidth().testTag("stage_a_profile_setup"),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      IconButton(
        onClick = onBackClick,
        modifier = Modifier.testTag("setup_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = stringResource(R.string.cd_back),
          tint = MaterialTheme.colorScheme.primary,
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = if (uiState.isDriverRole) copy.setupDriverTitle else copy.setupRiderTitle,
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = if (uiState.isDriverRole) copy.setupDriverSubtitle else copy.setupRiderSubtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Confirmed phone pill with single concise Edit button
    val isPhoneVerified = uiState.isCurrentNumberVerified
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = if (isPhoneVerified) VerifiedBadgeBg else MaterialTheme.colorScheme.secondaryContainer,
      border =
        BorderStroke(
          1.dp,
          if (isPhoneVerified) VerifiedBadgeFg.copy(alpha = 0.4f)
          else MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f),
        ),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = if (isPhoneVerified) Icons.Rounded.VerifiedUser else Icons.Rounded.PhoneAndroid,
            contentDescription = null,
            tint = if (isPhoneVerified) VerifiedBadgeFg else MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = PhoneNumberHintHelper.formatIndianDisplay(uiState.phoneNumberInput),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = if (isPhoneVerified) VerifiedBadgeFg else MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
        TextButton(
          onClick = onBackClick,
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(text = copy.changeNumberInlineButton, fontWeight = FontWeight.Bold)
        }
      }
    }

    AnimatedVisibility(visible = uiState.phoneAlreadyLinkedError) {
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth().testTag("phone_already_linked_card"),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.ErrorOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(24.dp),
            )
            Text(
              text = copy.phoneAlreadyLinkedError,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
          OutlinedButton(
            onClick = onBackClick,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(text = copy.changeNumberInlineButton, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    // Account Role Selection Card first so form fields immediately adapt to Rider vs Driver
    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.fillMaxWidth().testTag("account_role_selection_card"),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = copy.accountRoleTitle,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val isRider = !uiState.isDriverRole
          Surface(
            onClick = { onRoleSelected("rider") },
            shape = RoundedCornerShape(14.dp),
            color = if (isRider) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.5.dp, if (isRider) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.weight(1f).heightIn(min = 72.dp).testTag("role_option_rider"),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = if (isRider) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = copy.roleBadgeRider,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isRider) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (isRider) {
                  Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
              Text(
                text = copy.accountRoleRiderSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
              )
            }
          }

          val isDriver = uiState.isDriverRole
          Surface(
            onClick = { onRoleSelected("driver") },
            shape = RoundedCornerShape(14.dp),
            color = if (isDriver) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.5.dp, if (isDriver) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.weight(1f).heightIn(min = 72.dp).testTag("role_option_driver"),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.LocalTaxi,
                    contentDescription = null,
                    tint = if (isDriver) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = copy.roleBadgeDriver,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isDriver) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (isDriver) {
                  Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
              Text(
                text = copy.accountRoleDriverSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
              )
            }
          }
        }
      }
    }

    // Combined Identity Card: Full Name + Selfie
    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border =
        BorderStroke(
          1.5.dp,
          if (previewBitmap != null && uiState.isNameValid) VerifiedBadgeFg.copy(alpha = 0.7f)
          else MaterialTheme.colorScheme.outlineVariant,
        ),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        OutlinedTextField(
          value = uiState.fullNameInput,
          onValueChange = onFullNameChanged,
          enabled = !uiState.isSavingProfile,
          singleLine = true,
          label = { Text(copy.setupFullNameLabel) },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Person,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
          },
          colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("setup_full_name_input"),
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          if (uiState.isEncodingSelfie) {
            Box(
              modifier = Modifier.size(64.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
              )
            }
          } else if (previewBitmap != null) {
            Image(
              bitmap = previewBitmap,
              contentDescription = stringResource(R.string.cd_user_selfie),
              contentScale = ContentScale.Crop,
              modifier =
                Modifier
                  .size(68.dp)
                  .clip(CircleShape)
                  .testTag("setup_selfie_preview"),
            )
          } else {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
              modifier = Modifier.size(68.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.CameraAlt,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(28.dp),
                )
              }
            }
          }

          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = copy.setupSelfieTitle,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (previewBitmap != null) {
              OutlinedButton(
                onClick = {
                  try {
                    selfieCameraLauncher.launch()
                  } catch (_: ActivityNotFoundException) {
                    onCameraUnavailable()
                  }
                },
                enabled = !uiState.isSavingProfile && !uiState.isEncodingSelfie,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("retake_selfie_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = copy.setupRetakeSelfieButton,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                )
              }
            } else {
              Button(
                onClick = {
                  try {
                    selfieCameraLauncher.launch()
                  } catch (_: ActivityNotFoundException) {
                    onCameraUnavailable()
                  }
                },
                enabled = !uiState.isSavingProfile && !uiState.isEncodingSelfie,
                shape = RoundedCornerShape(12.dp),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("capture_selfie_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.CameraAlt,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = copy.setupCaptureSelfieButton,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }
    }

    // Driver-ONLY Security Lock Card (4-Digit PIN & Fingerprint) — hidden completely for Riders
    AnimatedVisibility(visible = uiState.isDriverRole) {
      Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().testTag("driver_security_lock_card"),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = copy.setupDriverLockTitle,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }

          OutlinedTextField(
            value = uiState.setupPinInput,
            onValueChange = onSetupPinChanged,
            enabled = !uiState.isSavingProfile,
            singleLine = true,
            label = { Text(copy.setupPinLabel) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Pin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
            },
            trailingIcon = {
              IconButton(onClick = { pinVisible = !pinVisible }) {
                Icon(
                  imageVector =
                    if (pinVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = stringResource(R.string.cd_toggle_pin_visibility),
                )
              }
            },
            visualTransformation =
              if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            isError = uiState.setupPinInput.isNotEmpty() && !uiState.isPinValid,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("setup_pin_input"),
          )

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Fingerprint,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(26.dp),
                )
                Column {
                  Text(
                    text = copy.setupBiometricTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = copy.setupBiometricSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Switch(
                checked = uiState.biometricToggleEnabled,
                onCheckedChange = onBiometricToggleChanged,
                enabled = !uiState.isSavingProfile,
                colors =
                  SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                  ),
                modifier = Modifier.testTag("biometric_toggle"),
              )
            }
          }
        }
      }
    }

    // Live completion checklist tailored to Rider vs Driver
    if (!uiState.isProfileSetupValid) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth().testTag("setup_checklist_card"),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = copy.setupMissingChecklistTitle,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          ChecklistRow(label = copy.setupCheckNameItem, done = uiState.isNameValid)
          ChecklistRow(label = copy.setupCheckSelfieItem, done = uiState.selfieBase64.isNotBlank())
          if (uiState.isDriverRole) {
            ChecklistRow(label = copy.setupCheckPinItem, done = uiState.isPinValid)
          }
          ChecklistRow(
            label = if (language == AppLanguage.HINDI) "नियम और गोपनीयता सहमति" else "Terms & Privacy consent",
            done = uiState.termsAccepted,
          )
        }
      }
    }

    SingleConsentCheckbox(
      checked = uiState.termsAccepted,
      language = language,
      enabled = !uiState.isSavingProfile,
      onCheckedChange = onTermsAcceptedChanged,
      onOpenTerms = onOpenTerms,
      onOpenPrivacy = onOpenPrivacy,
    )

    Button(
      onClick = onCompleteProfileSetup,
      enabled = uiState.isProfileSetupValid && !uiState.isSavingProfile && !uiState.isEncodingSelfie,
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
          .testTag("complete_setup_button"),
    ) {
      if (uiState.isSavingProfile) {
        CircularProgressIndicator(
          color = MaterialTheme.colorScheme.onPrimary,
          strokeWidth = 2.5.dp,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = copy.setupSavingLabel,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      } else {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = null,
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = if (uiState.isDriverRole) copy.setupDriverCompleteButton else copy.setupRiderCompleteButton,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun ChecklistRow(
  label: String,
  done: Boolean,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
      contentDescription = null,
      tint = if (done) VerifiedBadgeFg else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(16.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      fontWeight = if (done) FontWeight.Bold else FontWeight.Normal,
      color = if (done) VerifiedBadgeFg else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun HeroSecurityCard(copy: LocalizedCopy) {
  val gradient =
    Brush.linearGradient(
      colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
    )
  Surface(
    shape = RoundedCornerShape(18.dp),
    shadowElevation = 3.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.background(gradient).padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
        modifier = Modifier.size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.Security,
            contentDescription = stringResource(R.string.cd_sim_security),
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(24.dp),
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = copy.simBindingHeroTitle,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onPrimary,
        )
        Text(
          text = copy.simBindingHeroSubtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f),
        )
      }
    }
  }
}

@Composable
private fun PhoneInputSection(
  phoneNumber: String,
  validationResult: PhoneValidationResult,
  showValidationError: Boolean,
  copy: LocalizedCopy,
  onPhoneNumberChanged: (String) -> Unit,
) {
  val isValid = validationResult is PhoneValidationResult.Valid
  val hasError =
    showValidationError || (phoneNumber.length == 10 && !isValid) ||
      validationResult is PhoneValidationResult.InvalidStartDigit

  val helperText =
    when {
      isValid -> PhoneNumberHintHelper.formatIndianDisplay(phoneNumber)
      validationResult is PhoneValidationResult.InvalidStartDigit -> copy.phoneErrorStartDigit
      validationResult is PhoneValidationResult.RepeatingOrDummy -> copy.phoneErrorDummy
      else -> ""
    }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = copy.phoneInputTitle,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
    )
    OutlinedTextField(
      value = phoneNumber,
      onValueChange = onPhoneNumberChanged,
      singleLine = true,
      prefix = {
        Text(
          text = "+91 ",
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
      },
      leadingIcon = {
        Icon(
          imageVector = Icons.Rounded.PhoneAndroid,
          contentDescription = null,
          tint = if (isValid) VerifiedBadgeFg else MaterialTheme.colorScheme.primary,
        )
      },
      trailingIcon = {
        if (isValid) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = VerifiedBadgeFg,
          )
        } else if (phoneNumber.isNotEmpty()) {
          IconButton(onClick = { onPhoneNumberChanged("") }) {
            Icon(
              imageVector = Icons.Rounded.Clear,
              contentDescription = stringResource(R.string.cd_clear_filters),
            )
          }
        }
      },
      supportingText = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = helperText,
            color =
              when {
                isValid -> VerifiedBadgeFg
                hasError -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              },
            fontWeight = if (isValid || hasError) FontWeight.Bold else FontWeight.Normal,
          )
          if (phoneNumber.isNotEmpty() && !isValid && !hasError) {
            Text(
              text = "${phoneNumber.length}/10",
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      },
      placeholder = { Text("98350 12345") },
      isError = hasError,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedBorderColor = if (isValid) VerifiedBadgeFg else MaterialTheme.colorScheme.primary,
          unfocusedBorderColor = if (isValid) VerifiedBadgeFg else MaterialTheme.colorScheme.outline,
          focusedContainerColor = MaterialTheme.colorScheme.background,
          unfocusedContainerColor = MaterialTheme.colorScheme.background,
        ),
      shape = RoundedCornerShape(14.dp),
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 56.dp)
          .testTag("phone_number_input"),
    )
  }
}

@Composable
private fun MissedCallVerificationDialog(
  uiState: SimBindingUiState,
  copy: LocalizedCopy,
  onDialDid: (String) -> Unit,
  onCheckStatusClick: () -> Unit,
  onRetryClick: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Rounded.Call,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(28.dp),
      )
    },
    title = {
      Text(
        text = copy.missedCallDialogTitle,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().testTag("missed_call_dialog"),
      ) {
        if (uiState.isStartingMissedCall) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(vertical = 8.dp),
          ) {
            CircularProgressIndicator(
              color = MaterialTheme.colorScheme.primary,
              strokeWidth = 2.5.dp,
              modifier = Modifier.size(24.dp),
            )
            Text(
              text = copy.missedCallStartingLabel,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
        } else {
          Text(
            text = copy.missedCallDialogBody,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          val dialNumber = uiState.missedCallDialNumber
          if (!dialNumber.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = dialNumber,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(14.dp).testTag("missed_call_did_text"),
              )
            }
          }
          if (!dialNumber.isNullOrBlank() && !uiState.missedCallExpired) {
            val mins = (uiState.missedCallRemainingSeconds.coerceAtLeast(0)) / 60
            val secs = (uiState.missedCallRemainingSeconds.coerceAtLeast(0)) % 60
            val timerLabel = String.format(Locale.US, "%02d:%02d", mins, secs)
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = VerifiedBadgeBg,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Text(
                  text = "${copy.missedCallWaitingStatus} ($timerLabel)",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = VerifiedBadgeFg,
                  modifier = Modifier.testTag("missed_call_countdown_text"),
                )
              }
            }
          }
          if (!uiState.missedCallErrorMessage.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.errorContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = uiState.missedCallErrorMessage,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(10.dp).testTag("missed_call_error_text"),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      val dialNumber = uiState.missedCallDialNumber
      if (!uiState.isStartingMissedCall && !uiState.missedCallExpired && !dialNumber.isNullOrBlank()) {
        Button(
          onClick = { onDialDid(dialNumber) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("missed_call_dial_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Call,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(copy.missedCallDialButton, fontWeight = FontWeight.Bold)
        }
      } else if (!uiState.isStartingMissedCall && (uiState.missedCallExpired || !uiState.missedCallErrorMessage.isNullOrBlank())) {
        Button(
          onClick = onRetryClick,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("missed_call_retry_button"),
        ) {
          Text(copy.missedCallVerifyButton, fontWeight = FontWeight.Bold)
        }
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!uiState.isStartingMissedCall && !uiState.missedCallExpired && !uiState.missedCallToken.isNullOrBlank()) {
          TextButton(
            onClick = onCheckStatusClick,
            enabled = !uiState.isCheckingMissedCall,
            modifier = Modifier.heightIn(min = 48.dp).testTag("missed_call_check_button"),
          ) {
            if (uiState.isCheckingMissedCall) {
              CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            } else {
              Text(copy.missedCallCheckStatusButton, fontWeight = FontWeight.Bold)
            }
          }
        }
        TextButton(
          onClick = onDismiss,
          modifier = Modifier.heightIn(min = 48.dp).testTag("missed_call_close_button"),
        ) {
          Text(copy.closeButton, fontWeight = FontWeight.Bold)
        }
      }
    },
  )
}
