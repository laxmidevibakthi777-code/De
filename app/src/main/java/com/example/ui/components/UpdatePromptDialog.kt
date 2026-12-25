package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import com.example.ui.state.LocalizedCopy
import com.example.util.AppUpdateChecker
import com.example.util.AppUpdateInfo

@Composable
fun UpdatePromptDialog(
  update: AppUpdateInfo,
  copy: LocalizedCopy,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val isForced = update.forceUpdate

  AlertDialog(
    onDismissRequest = { if (!isForced) onDismiss() },
    properties =
      DialogProperties(
        dismissOnBackPress = !isForced,
        dismissOnClickOutside = !isForced,
      ),
    shape = RoundedCornerShape(20.dp),
    icon = {
      Icon(
        imageVector = Icons.Rounded.SystemUpdate,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(32.dp),
      )
    },
    title = {
      Text(
        text = copy.updateAvailableTitle,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "${copy.updateAvailableSubtitlePrefix} v${update.latestVersionName}",
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (update.whatsNew.isNotBlank()) {
          Text(
            text = update.whatsNew,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (isForced) {
          Text(
            text = copy.updateForceNotice,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (AppUpdateChecker.isSafeUpdateUrl(update.phonepeStoreUrl)) {
            val intent = Intent(Intent.ACTION_VIEW, update.phonepeStoreUrl.toUri())
            try {
              context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
              // No store app or browser installed to handle the link.
            }
          }
          if (!isForced) onDismiss()
        },
        modifier = Modifier.heightIn(min = 48.dp).testTag("update_download_button"),
      ) {
        Text(copy.updateOnPhonePeButton, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton =
      if (isForced) null
      else {
        {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.heightIn(min = 48.dp).testTag("update_later_button"),
          ) {
            Text(copy.updateLaterButton)
          }
        }
      },
    modifier = Modifier.testTag("update_available_dialog"),
  )
}
