package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.util.BiometricHelper

@Composable
fun AdminVaultGateScreen(
  adminEmail: String,
  language: AppLanguage,
  errorMessage: String?,
  onUnlockSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onCancel() }

  val context = LocalContext.current
  val canUseBiometric = remember(context) { BiometricHelper.canAuthenticate(context) }
  var showNoBiometricConfirm by remember { mutableStateOf(false) }
  val isHindi = language == AppLanguage.HINDI

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier =
      modifier
        .fillMaxSize()
        .testTag("admin_vault_gate_screen"),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(20.dp),
      contentAlignment = Alignment.Center,
    ) {
    Card(
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
      elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
      modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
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
              imageVector = Icons.Rounded.AdminPanelSettings,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(38.dp),
            )
          }
        }

        Text(
          text = if (isHindi) "Desiride कमांड सेंटर" else "Desiride Command Center",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          color = MaterialTheme.colorScheme.onSurface,
        )

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.VerifiedUser,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (isHindi) "सत्यापित एडमिन खाता" else "Verified Admin Account",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = adminEmail,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Icon(
              imageVector = Icons.Rounded.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
          }
        }

        if (!errorMessage.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Button(
          onClick = {
            val activity = BiometricHelper.findFragmentActivity(context)
            if (canUseBiometric && activity != null) {
              BiometricHelper.showUnlockPrompt(
                activity = activity,
                title = if (isHindi) "एडमिन वॉल्ट खोलें" else "Unlock Admin Vault",
                subtitle =
                  if (isHindi) {
                    "Desiride कमांड सेंटर के लिए फ़िंगरप्रिंट या स्क्रीन लॉक सत्यापित करें"
                  } else {
                    "Verify fingerprint or device lock for Desiride Command Center"
                  },
                onSuccess = onUnlockSuccess,
                onErrorOrCancel = { err ->
                  if (!err.isNullOrBlank()) onAuthError(err)
                },
              )
            } else {
              showNoBiometricConfirm = true
            }
          },
          shape = RoundedCornerShape(14.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 52.dp)
              .testTag("admin_vault_unlock_button"),
        ) {
          Icon(
            imageVector = if (canUseBiometric) Icons.Rounded.Fingerprint else Icons.Rounded.Shield,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text =
              if (canUseBiometric) {
                if (isHindi) "बायोमेट्रिक से खोलें" else "Verify & Unlock Vault"
              } else {
                if (isHindi) "कमांड सेंटर खोलें" else "Enter Command Center"
              },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }

        OutlinedButton(
          onClick = onCancel,
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("admin_vault_cancel_button"),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (isHindi) "रद्द करें और वापस जाएं" else "Cancel & Exit",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
    }
  }

  if (showNoBiometricConfirm) {
    AlertDialog(
      onDismissRequest = { showNoBiometricConfirm = false },
      title = {
        Text(
          text = if (isHindi) "डिवाइस लॉक उपलब्ध नहीं है" else "No Device Lock Detected",
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Text(
          text =
            if (isHindi) {
              "इस डिवाइस पर फ़िंगरप्रिंट या स्क्रीन लॉक सेट नहीं है। क्या आप केवल सत्यापित Google एडमिन खाते ($adminEmail) से आगे बढ़ना चाहते हैं?"
            } else {
              "No fingerprint or screen lock is set on this device. Proceed into Command Center using your verified Google admin session ($adminEmail)?"
            }
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showNoBiometricConfirm = false
            onUnlockSuccess()
          },
          modifier = Modifier.testTag("admin_vault_confirm_no_biometric_button"),
        ) {
          Text(if (isHindi) "हाँ, खोलें" else "Proceed")
        }
      },
      dismissButton = {
        TextButton(onClick = { showNoBiometricConfirm = false }) {
          Text(if (isHindi) "रद्द करें" else "Cancel")
        }
      },
    )
  }
}
