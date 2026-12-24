package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SimBindingRecord
import com.example.data.model.AppLanguage
import com.example.ui.components.DesiRideTopAppBar
import com.example.ui.state.localizedCopy
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.util.BiometricHelper
import com.example.util.ImageCompressionHelper

@Composable
fun UnlockScreen(
  record: SimBindingRecord,
  uiState: SimBindingUiState,
  language: AppLanguage,
  onToggleLanguage: () -> Unit,
  onBiometricPromptLaunched: () -> Unit,
  onBiometricSuccess: () -> Unit,
  onBiometricError: (String?) -> Unit,
  onPinDigitClick: (Char) -> Unit,
  onPinBackspace: () -> Unit,
  onPinTextChanged: (String) -> Unit,
  onVerifyPinClick: () -> Unit,
  onRebindSimClick: () -> Unit,
  onContinueWithGoogleAccount: (() -> Unit)? = null,
  onSwitchGoogleAccount: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val copy = localizedCopy(language)
  val isHindi = language == AppLanguage.HINDI
  val hasLocalPin = record.appPinHash.isNotBlank()
  val activity = remember(context) { BiometricHelper.findFragmentActivity(context) }

  val triggerBiometric = {
    val hostActivity = activity
    if (hostActivity != null && uiState.canUseBiometric) {
      BiometricHelper.showUnlockPrompt(
        activity = hostActivity,
        title = copy.unlockScreenTitle,
        subtitle = "${record.fullName} • ${record.maskedPhoneNumber()}",
        onSuccess = onBiometricSuccess,
        onErrorOrCancel = onBiometricError,
      )
    }
  }

  LaunchedEffect(record.phoneNumber, record.biometricEnabled, uiState.canUseBiometric) {
    if (record.biometricEnabled &&
      uiState.canUseBiometric &&
      !uiState.biometricPromptAttempted &&
      activity != null
    ) {
      onBiometricPromptLaunched()
      triggerBiometric()
    }
  }

  val selfieBitmap = remember(record.selfieBase64) {
    ImageCompressionHelper.decodeBase64ToBitmap(record.selfieBase64)?.asImageBitmap()
  }

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("stage_b_unlock_screen"),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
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
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // User Identity Card (Selfie + Name + Masked Phone + Verified SIM Shield)
        Card(
          shape = RoundedCornerShape(22.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (selfieBitmap != null) {
              Image(
                bitmap = selfieBitmap,
                contentDescription = stringResource(R.string.cd_user_selfie),
                contentScale = ContentScale.Crop,
                modifier =
                  Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .border(2.5.dp, VerifiedBadgeFg, CircleShape)
                    .testTag("unlock_selfie_avatar"),
              )
            } else {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(88.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = stringResource(R.string.cd_user_selfie),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp),
                  )
                }
              }
            }

            Text(
              text = record.fullName.ifBlank { copy.appTitle },
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
              modifier = Modifier.testTag("unlock_user_name"),
            )

            Text(
              text = record.maskedPhoneNumber(),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.testTag("unlock_masked_phone"),
            )

            Surface(
              shape = RoundedCornerShape(16.dp),
              color = VerifiedBadgeBg,
              border = BorderStroke(1.dp, VerifiedBadgeFg.copy(alpha = 0.35f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.VerifiedUser,
                  contentDescription = null,
                  tint = VerifiedBadgeFg,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text =
                    "${copy.unlockSimLockedBadge} • ${record.carrierName.ifBlank { "Google Account" }}",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = VerifiedBadgeFg,
                )
              }
            }
          }
        }

        if (record.biometricEnabled || (!hasLocalPin && uiState.canUseBiometric)) {
          Button(
            onClick = { triggerBiometric() },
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
                .testTag("unlock_biometric_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Fingerprint,
              contentDescription = stringResource(R.string.cd_biometric_unlock),
              modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = copy.unlockBiometricButton,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        if (!hasLocalPin) {
          Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("cloud_restored_signin_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text =
                  if (isHindi) "वापसी पर स्वागत है! आपका खाता पहले से मौजूद है"
                  else "Welcome back! Your account already exists",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (isHindi) {
                    "दोबारा खाता बनाने की ज़रूरत नहीं है। अपने सत्यापित Google खाते से सीधे साइन इन करें।"
                  } else {
                    "No need to create an account again. Sign in directly with your verified Google account."
                  },
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Button(
                onClick = { onContinueWithGoogleAccount?.invoke() ?: onBiometricSuccess() },
                shape = RoundedCornerShape(14.dp),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("unlock_google_continue_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.LockOpen,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text =
                    if (isHindi) "${record.fullName.ifBlank { "Desiride" }} के रूप में साइन इन करें"
                    else "Sign In as ${record.fullName.ifBlank { "Desiride User" }}",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        } else {
        // 4-Digit App PIN Card & Numeric Keypad
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = copy.unlockEnterPinPrompt,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )

            // 4-dot PIN indicator
            Row(
              horizontalArrangement = Arrangement.spacedBy(16.dp),
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.testTag("unlock_pin_input"),
            ) {
              for (index in 0 until 4) {
                val filled = index < uiState.unlockPinInput.length
                Box(
                  modifier =
                    Modifier
                      .size(18.dp)
                      .clip(CircleShape)
                      .background(
                        if (filled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant
                      )
                      .border(
                        width = 1.5.dp,
                        color =
                          if (uiState.wrongPinError) MaterialTheme.colorScheme.error
                          else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        shape = CircleShape,
                      )
                )
              }
            }

            if (uiState.isPinLockedOut) {
              Text(
                text =
                  if (isHindi) {
                    "कई गलत प्रयास। कृपया ${uiState.pinLockoutRemainingSeconds} सेकंड बाद पुनः प्रयास करें।"
                  } else {
                    "Too many wrong attempts. Try again in ${uiState.pinLockoutRemainingSeconds}s."
                  },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("unlock_lockout_error"),
              )
            } else if (uiState.wrongPinError) {
              Text(
                text = copy.unlockWrongPinError,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("unlock_wrong_pin_error"),
              )
            }

            // Numeric Keypad 1..9, Backspace, 0, Unlock
            val keypadRows =
              listOf(
                listOf('1', '2', '3'),
                listOf('4', '5', '6'),
                listOf('7', '8', '9'),
              )
            Column(
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              keypadRows.forEach { rowDigits ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  rowDigits.forEach { digit ->
                    OutlinedButton(
                      onClick = { onPinDigitClick(digit) },
                      enabled = !uiState.isPinLockedOut,
                      shape = RoundedCornerShape(12.dp),
                      contentPadding = PaddingValues(0.dp),
                      modifier =
                        Modifier
                          .weight(1f)
                          .heightIn(min = 52.dp)
                          .testTag("pin_key_$digit"),
                    ) {
                      Text(
                        text = digit.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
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
                  onClick = onPinBackspace,
                  enabled = !uiState.isPinLockedOut,
                  shape = RoundedCornerShape(12.dp),
                  contentPadding = PaddingValues(0.dp),
                  modifier =
                    Modifier
                      .weight(1f)
                      .heightIn(min = 52.dp)
                      .testTag("pin_key_backspace"),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = stringResource(R.string.cd_backspace),
                  )
                }

                OutlinedButton(
                  onClick = { onPinDigitClick('0') },
                  enabled = !uiState.isPinLockedOut,
                  shape = RoundedCornerShape(12.dp),
                  contentPadding = PaddingValues(0.dp),
                  modifier =
                    Modifier
                      .weight(1f)
                      .heightIn(min = 52.dp)
                      .testTag("pin_key_0"),
                ) {
                  Text(
                    text = "0",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                  )
                }

                Button(
                  onClick = onVerifyPinClick,
                  enabled = !uiState.isPinLockedOut && uiState.unlockPinInput.length == 4,
                  shape = RoundedCornerShape(12.dp),
                  contentPadding = PaddingValues(0.dp),
                  modifier =
                    Modifier
                      .weight(1f)
                      .heightIn(min = 52.dp)
                      .testTag("unlock_pin_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = copy.unlockConfirmButton,
                  )
                }
              }
            }
          }
        }
        }

        if (onSwitchGoogleAccount != null) {
          OutlinedButton(
            onClick = onSwitchGoogleAccount,
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("unlock_switch_google_button"),
          ) {
            Text(
              text = copy.switchGoogleAccountButton,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        TextButton(
          onClick = onRebindSimClick,
          modifier = Modifier.heightIn(min = 48.dp).testTag("unlock_rebind_sim_button"),
        ) {
          Text(
            text = copy.unlockRebindButton,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }
}
