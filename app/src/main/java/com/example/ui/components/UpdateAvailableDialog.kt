package com.example.ui.components

import androidx.compose.runtime.Composable
import com.example.ui.state.LocalizedCopy
import com.example.util.AppUpdateInfo

@Composable
fun UpdateAvailableDialog(
  update: AppUpdateInfo,
  copy: LocalizedCopy,
  onDismiss: () -> Unit,
) {
  UpdatePromptDialog(
    update = update,
    copy = copy,
    onDismiss = onDismiss,
  )
}
