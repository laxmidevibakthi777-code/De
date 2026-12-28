package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.LocalTaxi
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.net.toUri
import com.example.data.remote.BackendCutoverConfig
import com.example.data.remote.CloudFunctionsClient
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import com.example.R
import com.example.data.model.AppLanguage
import com.example.ui.legal.LegalPolicies
import com.example.ui.legal.PrivacyPolicyScreen
import com.example.ui.legal.TermsAndConditionsScreen
import com.example.data.model.GeoPointData
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.ui.viewmodel.MainTab
import com.example.util.LocationHelper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import com.example.data.local.NotificationPrefs
import com.example.util.RideNotificationCategory
import com.example.util.RideNotificationCenter
import com.example.util.RideNotificationEvent
import com.example.util.SafeUriHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesiRideTopAppBar(
  language: AppLanguage,
  copy: LocalizedCopy,
  onToggleLanguage: () -> Unit,
  boundPhoneNumber: String? = null,
  boundFullName: String? = null,
  boundCarrierName: String? = null,
  boundRole: String = "rider",
  isDarkTheme: Boolean = false,
  onToggleTheme: () -> Unit = {},
  notificationPrefs: NotificationPrefs = NotificationPrefs(),
  onSetAlertsEnabled: (Boolean) -> Unit = {},
  onSetSoundEnabled: (Boolean) -> Unit = {},
  onSetVibrationEnabled: (Boolean) -> Unit = {},
  emergencyContacts: List<String> = emptyList(),
  onAddEmergencyContact: (String) -> Unit = {},
  onRemoveEmergencyContact: (String) -> Unit = {},
  userGpsLocation: GeoPointData = LocationHelper.DEFAULT_MADHUBANI_CENTER,
  onLogoutRebindSim: (() -> Unit)? = null,
  onSwitchGoogleAccount: (() -> Unit)? = null,
  onUpgradeToDriver: (() -> Unit)? = null,
  onSecretAdminTrigger: (() -> Unit)? = null,
  onOpenComplaints: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val toggleCd = stringResource(R.string.cd_language_toggle)
  var showProfileDialog by remember { mutableStateOf(false) }

  Column(modifier = modifier) {
    TopAppBar(
      colors =
        TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.primary,
          titleContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
      title = {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.desiride_logo_mark),
            contentDescription = copy.appTitle,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier =
              Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.5.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
          )
          Text(
            text = copy.appTitle,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      },
      actions = {
        var showSosDialog by remember { mutableStateOf(false) }
        IconButton(
          onClick = { showSosDialog = true },
          modifier = Modifier.testTag("top_bar_sos_button").padding(end = 4.dp),
        ) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
            modifier = Modifier.size(34.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.ReportProblem,
                contentDescription = copy.sosButtonLabel,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(19.dp),
              )
            }
          }
        }
        if (showSosDialog) {
          EmergencySosDialog(
            copy = copy,
            userGpsLocation = userGpsLocation,
            emergencyContacts = emergencyContacts,
            onAddContact = onAddEmergencyContact,
            onRemoveContact = onRemoveEmergencyContact,
            onDismiss = { showSosDialog = false },
          )
        }
        LanguageToggleChip(
          language = language,
          contentDesc = toggleCd,
          onClick = onToggleLanguage,
          modifier = Modifier.padding(end = 12.dp),
        )
      },
    )

    if (!boundPhoneNumber.isNullOrBlank() && onLogoutRebindSim != null) {
      VerifiedSessionHeaderStrip(
        phoneNumber = boundPhoneNumber,
        copy = copy,
        onOpenProfile = { showProfileDialog = true },
      )
    }
  }

  if (showProfileDialog && !boundPhoneNumber.isNullOrBlank() && onLogoutRebindSim != null) {
    SessionProfileDialog(
      phoneNumber = boundPhoneNumber,
      fullName = boundFullName.orEmpty(),
      carrierName = boundCarrierName.orEmpty(),
      role = boundRole,
      isDarkTheme = isDarkTheme,
      onToggleTheme = onToggleTheme,
      notificationPrefs = notificationPrefs,
      onSetAlertsEnabled = onSetAlertsEnabled,
      onSetSoundEnabled = onSetSoundEnabled,
      onSetVibrationEnabled = onSetVibrationEnabled,
      emergencyContacts = emergencyContacts,
      onAddEmergencyContact = onAddEmergencyContact,
      onRemoveEmergencyContact = onRemoveEmergencyContact,
      userGpsLocation = userGpsLocation,
      language = language,
      copy = copy,
      onDismiss = { showProfileDialog = false },
      onLogoutRebindSim = {
        showProfileDialog = false
        onLogoutRebindSim()
      },
      onSwitchGoogleAccount =
        onSwitchGoogleAccount?.let { action ->
          {
            showProfileDialog = false
            action()
          }
        },
      onUpgradeToDriver =
        onUpgradeToDriver?.let { action ->
          {
            showProfileDialog = false
            action()
          }
        },
      onSecretAdminTrigger =
        onSecretAdminTrigger?.let { action ->
          {
            showProfileDialog = false
            action()
          }
        },
      onOpenComplaints =
        onOpenComplaints?.let { action ->
          {
            showProfileDialog = false
            action()
          }
        },
    )
  }
}

@Composable
private fun VerifiedSessionHeaderStrip(
  phoneNumber: String,
  copy: LocalizedCopy,
  onOpenProfile: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.primaryContainer,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onOpenProfile)
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("verified_session_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f).padding(end = 8.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = VerifiedBadgeBg,
            border = BorderStroke(1.dp, VerifiedBadgeFg.copy(alpha = 0.3f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = stringResource(R.string.cd_sim_security),
                tint = VerifiedBadgeFg,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = copy.simVerifiedBadgeText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = VerifiedBadgeFg,
                maxLines = 1,
              )
            }
          }

          Text(
            text = phoneNumber,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Text(
          text = copy.profileRebindLabel,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
        )
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
  }
}

@Composable
fun SessionProfileDialog(
  phoneNumber: String,
  fullName: String,
  carrierName: String,
  role: String = "rider",
  isDarkTheme: Boolean = false,
  onToggleTheme: () -> Unit = {},
  notificationPrefs: NotificationPrefs = NotificationPrefs(),
  onSetAlertsEnabled: (Boolean) -> Unit = {},
  onSetSoundEnabled: (Boolean) -> Unit = {},
  onSetVibrationEnabled: (Boolean) -> Unit = {},
  emergencyContacts: List<String> = emptyList(),
  onAddEmergencyContact: (String) -> Unit = {},
  onRemoveEmergencyContact: (String) -> Unit = {},
  userGpsLocation: GeoPointData = LocationHelper.DEFAULT_MADHUBANI_CENTER,
  language: AppLanguage = AppLanguage.ENGLISH,
  copy: LocalizedCopy,
  onDismiss: () -> Unit,
  onLogoutRebindSim: () -> Unit,
  onSwitchGoogleAccount: (() -> Unit)? = null,
  onUpgradeToDriver: (() -> Unit)? = null,
  onSecretAdminTrigger: (() -> Unit)? = null,
  onOpenComplaints: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val hasNotificationPermission = RideNotificationCenter.hasNotificationPermission(context)
  var showUpgradeConfirm by remember { mutableStateOf(false) }
  var showSosDialog by remember { mutableStateOf(false) }
  var showDeleteAccountDialog by remember { mutableStateOf(false) }
  var isDeletingAccount by remember { mutableStateOf(false) }
  var deleteAccountError by remember { mutableStateOf<String?>(null) }
  var openLegalDoc by remember { mutableStateOf<String?>(null) }
  var versionTapCount by remember { mutableIntStateOf(0) }
  var lastVersionTapMs by remember { mutableLongStateOf(0L) }
  val dialogScope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.VerifiedUser,
          contentDescription = null,
          tint = VerifiedBadgeFg,
        )
        Text(
          text = copy.sessionDialogTitle,
          style = MaterialTheme.typography.titleLarge,
        )
      }
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.verticalScroll(rememberScrollState()),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = VerifiedBadgeBg,
          border = BorderStroke(1.dp, VerifiedBadgeFg.copy(alpha = 0.25f)),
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
              tint = VerifiedBadgeFg,
              modifier = Modifier.size(20.dp),
            )
            Column {
              if (fullName.isNotBlank()) {
                Text(
                  text = fullName,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = VerifiedBadgeFg,
                )
              }
              if (phoneNumber.isNotBlank()) {
                Text(
                  text = phoneNumber,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = VerifiedBadgeFg,
                )
              }
              val roleLabel = if (role == "driver") copy.roleBadgeDriver else copy.roleBadgeRider
              Text(
                text = "${copy.simVerifiedBadgeText} • $roleLabel",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = VerifiedBadgeFg,
              )
              if (carrierName.isNotBlank()) {
                Text(
                  text = carrierName,
                  style = MaterialTheme.typography.bodyMedium,
                  color = VerifiedBadgeFg,
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = if (isDarkTheme) copy.darkModeLabel else copy.lightModeLabel,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
          )
          Switch(
            checked = isDarkTheme,
            onCheckedChange = { onToggleTheme() },
            modifier = Modifier.testTag("dark_theme_switch"),
          )
        }

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("notification_settings_card"),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = copy.notifSettingsTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }

            if (!hasNotificationPermission) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              ) {
                Column(
                  modifier = Modifier.padding(10.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = copy.notifPermissionHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                  Button(
                    onClick = {
                      val intent =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                          Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                          }
                        } else {
                          Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            "package:${context.packageName}".toUri(),
                          )
                        }
                      runCatching { context.startActivity(intent) }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier =
                      Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_notif_settings_button"),
                  ) {
                    Text(copy.notifOpenSettingsButton, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = copy.notifAlertsToggle,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
              )
              Switch(
                checked = notificationPrefs.alertsEnabled,
                onCheckedChange = onSetAlertsEnabled,
                modifier = Modifier.testTag("notif_alerts_switch"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = copy.notifSoundToggle,
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
              Switch(
                checked = notificationPrefs.soundEnabled,
                enabled = notificationPrefs.alertsEnabled,
                onCheckedChange = onSetSoundEnabled,
                modifier = Modifier.testTag("notif_sound_switch"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Vibration,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = copy.notifVibrationToggle,
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
              Switch(
                checked = notificationPrefs.vibrationEnabled,
                enabled = notificationPrefs.alertsEnabled,
                onCheckedChange = onSetVibrationEnabled,
                modifier = Modifier.testTag("notif_vibration_switch"),
              )
            }

            OutlinedButton(
              onClick = {
                RideNotificationCenter.dispatch(
                  context = context,
                  event =
                    RideNotificationEvent(
                      id = 9901,
                      dedupKey = "test_${System.currentTimeMillis()}",
                      category = RideNotificationCategory.BOOKING_ACCEPTED,
                      title = copy.notifTestTitle,
                      body = copy.notifTestBody,
                    ),
                  prefs = notificationPrefs,
                )
              },
              enabled = notificationPrefs.alertsEnabled,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("notif_test_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(copy.notifTestButton, fontWeight = FontWeight.Bold)
            }
          }
        }

        Button(
          onClick = { showSosDialog = true },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("profile_sos_button"),
        ) {
          Icon(imageVector = Icons.Rounded.ReportProblem, contentDescription = null, tint = MaterialTheme.colorScheme.onError)
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = copy.sosButtonLabel, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onError)
        }

        if (onOpenComplaints != null) {
          OutlinedButton(
            onClick = onOpenComplaints,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("profile_complaints_button"),
          ) {
            Icon(imageVector = Icons.Rounded.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text =
                if (language == AppLanguage.HINDI) "शिकायत / यात्रा की रिपोर्ट करें"
                else "Complaints / Report Ride Issue",
              fontWeight = FontWeight.Bold,
            )
          }
        }

        if (showSosDialog) {
          EmergencySosDialog(
            copy = copy,
            userGpsLocation = userGpsLocation,
            emergencyContacts = emergencyContacts,
            onAddContact = onAddEmergencyContact,
            onRemoveContact = onRemoveEmergencyContact,
            onDismiss = { showSosDialog = false },
          )
        }

        if (role == "rider" && onUpgradeToDriver != null) {
          Button(
            onClick = { showUpgradeConfirm = true },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("upgrade_to_driver_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.LocalTaxi,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = copy.profileUpgradeToDriver,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        if (onSwitchGoogleAccount != null) {
          OutlinedButton(
            onClick = onSwitchGoogleAccount,
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("switch_google_account_button"),
          ) {
            Text(
              text = copy.switchGoogleAccountButton,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = { openLegalDoc = "terms" },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_terms_button"),
          ) {
            Text(
              text = LegalPolicies.termsLinkText(language),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          OutlinedButton(
            onClick = { openLegalDoc = "privacy" },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_privacy_button"),
          ) {
            Text(
              text = LegalPolicies.privacyLinkText(language),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        TextButton(
          onClick = {
            deleteAccountError = null
            showDeleteAccountDialog = true
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_delete_account_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteForever,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text =
              if (language == AppLanguage.HINDI) "खाता और डेटा हटाएँ"
              else "Delete Account & Data",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error,
          )
        }

        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {
                val now = System.currentTimeMillis()
                val nextCount = if (now - lastVersionTapMs <= 4_000L) versionTapCount + 1 else 1
                lastVersionTapMs = now
                if (nextCount >= 7) {
                  versionTapCount = 0
                  onSecretAdminTrigger?.invoke()
                } else {
                  versionTapCount = nextCount
                }
              }
              .testTag("secret_admin_version_footer"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "${copy.appTitle} • v1.0",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onLogoutRebindSim,
        shape = RoundedCornerShape(14.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        modifier = Modifier.heightIn(min = 52.dp).testTag("logout_rebind_sim_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.Logout,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = copy.logoutRebindSimButton,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
        )
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.heightIn(min = 52.dp),
      ) {
        Text(
          text = copy.closeButton,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
        )
      }
    },
  )

  if (showUpgradeConfirm && onUpgradeToDriver != null) {
    AlertDialog(
      onDismissRequest = { showUpgradeConfirm = false },
      title = { Text(copy.profileUpgradePromptTitle) },
      text = { Text(copy.profileUpgradePromptBody) },
      confirmButton = {
        Button(
          onClick = {
            showUpgradeConfirm = false
            onUpgradeToDriver()
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("confirm_upgrade_driver_button"),
        ) {
          Text(copy.profileUpgradeConfirmButton)
        }
      },
      dismissButton = {
        OutlinedButton(
          onClick = { showUpgradeConfirm = false },
          shape = RoundedCornerShape(12.dp),
        ) {
          Text(copy.closeButton)
        }
      },
    )
  }

  if (showDeleteAccountDialog) {
    val isHindi = language == AppLanguage.HINDI
    val currentUid = runCatching { Firebase.auth.currentUser?.uid.orEmpty() }.getOrDefault("")
    val useServerDeletion = BackendCutoverConfig.USE_CLOUD_FUNCTIONS_BACKEND
    AlertDialog(
      onDismissRequest = { if (!isDeletingAccount) showDeleteAccountDialog = false },
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = if (isHindi) "खाता और व्यक्तिगत डेटा हटाएँ?" else "Delete Account & Data?",
          color = MaterialTheme.colorScheme.error,
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text =
              if (isHindi) {
                "DPDP अधिनियम 2023 के अनुसार आपका प्रोफ़ाइल, मोबाइल नंबर, सेल्फ़ी/KYC फ़ोटो और सूचना टोकन स्थायी रूप से हटा दिया जाएगा। कानूनी ऑडिट के लिए केवल पहचान-रहित सहमति रिकॉर्ड सुरक्षित रहते हैं।"
              } else {
                "Under India's DPDP Act 2023, your profile, phone binding, selfie/KYC photos, active bookings, and notification token will be deleted. Only de-identified legal consent audit timestamps are retained."
              },
            style = MaterialTheme.typography.bodyMedium,
          )
          if (!useServerDeletion) {
            Text(
              text =
                if (isHindi) {
                  "स्वचालित सर्वर डिलीट अभी सक्रिय नहीं है। अपना अनुरोध ${LegalPolicies.GRIEVANCE_EMAIL} पर ईमेल करें या इस फ़ोन से स्थानीय डेटा तुरंत साफ़ करें।"
                } else {
                  "Instant server erasure is pending backend activation. Send a verified deletion email to ${LegalPolicies.GRIEVANCE_EMAIL}, or clear local app data and sign out now."
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (deleteAccountError != null) {
            Text(
              text = deleteAccountError.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      },
      confirmButton = {
        Button(
          enabled = !isDeletingAccount,
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_delete_account_button"),
          onClick = {
            if (useServerDeletion) {
              isDeletingAccount = true
              deleteAccountError = null
              dialogScope.launch {
                val res = CloudFunctionsClient().deleteUserAccount(confirm = true)
                isDeletingAccount = false
                res.fold(
                  onSuccess = {
                    showDeleteAccountDialog = false
                    onLogoutRebindSim()
                  },
                  onFailure = { err ->
                    deleteAccountError =
                      err.localizedMessage ?: if (isHindi) "खाता हटाने में समस्या आई।" else "Could not delete account."
                  },
                )
              }
            } else {
              val subject = Uri.encode("DesiRide Account & Data Deletion Request")
              val body =
                Uri.encode(
                  "Please permanently delete my DesiRide account and personal data under DPDP Act 2023.\n" +
                    "UID: $currentUid\nPhone: $phoneNumber\n",
                )
              val mailIntent =
                Intent(Intent.ACTION_SENDTO, "mailto:${LegalPolicies.GRIEVANCE_EMAIL}?subject=$subject&body=$body".toUri())
              runCatching { context.startActivity(mailIntent) }
              showDeleteAccountDialog = false
              onLogoutRebindSim()
            }
          },
        ) {
          if (isDeletingAccount) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onError,
            )
          } else {
            Text(
              text =
                if (useServerDeletion) {
                  if (isHindi) "स्थायी रूप से हटाएँ" else "Delete Permanently"
                } else {
                  if (isHindi) "ईमेल भेजें और साफ़ करें" else "Email Request & Sign Out"
                },
              fontWeight = FontWeight.Bold,
            )
          }
        }
      },
      dismissButton = {
        OutlinedButton(
          enabled = !isDeletingAccount,
          onClick = { showDeleteAccountDialog = false },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(copy.closeButton)
        }
      },
    )
  }

  if (openLegalDoc != null) {
    Dialog(
      onDismissRequest = { openLegalDoc = null },
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      if (openLegalDoc == "terms") {
        TermsAndConditionsScreen(
          language = language,
          onBack = { openLegalDoc = null },
        )
      } else {
        PrivacyPolicyScreen(
          language = language,
          onBack = { openLegalDoc = null },
        )
      }
    }
  }
}

@Composable
fun LanguageToggleChip(
  language: AppLanguage,
  contentDesc: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f)),
    modifier =
      modifier
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(24.dp))
        .clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = contentDesc }
        .testTag("language_toggle_button"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      LanguageSegment(
        text = "हिंदी",
        isSelected = language == AppLanguage.HINDI,
      )
      LanguageSegment(
        text = "EN",
        isSelected = language == AppLanguage.ENGLISH,
      )
    }
  }
}

@Composable
private fun LanguageSegment(
  text: String,
  isSelected: Boolean,
) {
  val isBrightPrimary = MaterialTheme.colorScheme.primary.luminance() > 0.4f
  val bgColor =
    when {
      !isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0f)
      isBrightPrimary -> MaterialTheme.colorScheme.onPrimary
      else -> MaterialTheme.colorScheme.secondary
    }
  val textColor =
    when {
      !isSelected -> MaterialTheme.colorScheme.onPrimary
      isBrightPrimary -> MaterialTheme.colorScheme.primary
      else -> MaterialTheme.colorScheme.onSecondary
    }
  Box(
    modifier =
      Modifier
        .background(color = bgColor, shape = RoundedCornerShape(18.dp))
        .padding(horizontal = 10.dp, vertical = 6.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Bold,
      color = textColor,
    )
  }
}

@Composable
fun DesiRideBottomBar(
  activeTab: MainTab,
  role: String = "rider",
  copy: LocalizedCopy,
  onSelectTab: (MainTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    color = MaterialTheme.colorScheme.surface,
    shadowElevation = 8.dp,
  ) {
    Column {
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
      ) {
        val navColors =
          NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onSecondary,
            selectedTextColor = MaterialTheme.colorScheme.onSurface,
            indicatorColor = MaterialTheme.colorScheme.secondary,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
          )

        NavigationBarItem(
          selected = activeTab == MainTab.RIDER,
          onClick = { onSelectTab(MainTab.RIDER) },
          icon = {
            Icon(
              imageVector =
                if (activeTab == MainTab.RIDER) Icons.Filled.DirectionsBus
                else Icons.Outlined.DirectionsBus,
              contentDescription = copy.riderTab,
            )
          },
          label = {
            Text(
              text = copy.riderTab,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = if (activeTab == MainTab.RIDER) FontWeight.Bold else FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          colors = navColors,
          modifier = Modifier.testTag("nav_tab_rider"),
        )

        if (role == "driver") {
          NavigationBarItem(
            selected = activeTab == MainTab.DRIVER,
            onClick = { onSelectTab(MainTab.DRIVER) },
            icon = {
              Icon(
                imageVector =
                  if (activeTab == MainTab.DRIVER) Icons.Filled.LocalTaxi
                  else Icons.Outlined.LocalTaxi,
                contentDescription = copy.driverTab,
              )
            },
            label = {
              Text(
                text = copy.driverTab,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (activeTab == MainTab.DRIVER) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            colors = navColors,
            modifier = Modifier.testTag("nav_tab_driver"),
          )
        }

        NavigationBarItem(
          selected = activeTab == MainTab.BOOKINGS,
          onClick = { onSelectTab(MainTab.BOOKINGS) },
          icon = {
            Icon(
              imageVector =
                if (activeTab == MainTab.BOOKINGS) Icons.Filled.ConfirmationNumber
                else Icons.Outlined.ConfirmationNumber,
              contentDescription = copy.bookingsTab,
            )
          },
          label = {
            Text(
              text = copy.bookingsTab,
              style = MaterialTheme.typography.labelMedium,
              fontWeight =
                if (activeTab == MainTab.BOOKINGS) FontWeight.Bold else FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          colors = navColors,
          modifier = Modifier.testTag("nav_tab_bookings"),
        )
      }
    }
  }
}

@Composable
fun EmergencySosDialog(
  copy: LocalizedCopy,
  userGpsLocation: GeoPointData,
  emergencyContacts: List<String>,
  onAddContact: (String) -> Unit,
  onRemoveContact: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var newContactInput by remember { mutableStateOf("") }
  val mapsUrl = "https://maps.google.com/?q=${userGpsLocation.latitude},${userGpsLocation.longitude}"
  val sosMessage = "URGENT SOS! I need emergency assistance. My live GPS location is: $mapsUrl - Sent via Desiride Safety"

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(imageVector = Icons.Rounded.ReportProblem, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Text(text = copy.sosDialogTitle, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error)
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = copy.sosDialogBody, style = MaterialTheme.typography.bodyMedium)

        Button(
          onClick = {
            runCatching {
              val intent = Intent(Intent.ACTION_DIAL, "tel:112".toUri())
              context.startActivity(intent)
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("sos_call_112_button"),
        ) {
          Icon(imageVector = Icons.Rounded.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.onError)
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = copy.call112Button, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onError)
        }

        OutlinedButton(
          onClick = {
            val intent = Intent(Intent.ACTION_VIEW, "https://api.whatsapp.com/send?text=${Uri.encode(sosMessage)}".toUri())
            try {
              context.startActivity(intent)
            } catch (_: Exception) {
              runCatching {
                val targetPhone =
                  SafeUriHelper.sanitizePhoneForDial(emergencyContacts.firstOrNull().orEmpty())
                    .ifBlank { "112" }
                val smsIntent = Intent(Intent.ACTION_SENDTO, "smsto:$targetPhone".toUri())
                smsIntent.putExtra("sms_body", sosMessage)
                context.startActivity(smsIntent)
              }
            }
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("sos_whatsapp_button"),
        ) {
          Text(text = copy.sendWhatsAppSosButton, fontWeight = FontWeight.Bold)
        }

        HorizontalDivider()

        Text(text = copy.emergencyContactsHeader, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        emergencyContacts.forEach { contact ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(text = contact, style = MaterialTheme.typography.bodyMedium)
            IconButton(onClick = { onRemoveContact(contact) }) {
              Icon(
                imageVector = Icons.Rounded.Clear,
                contentDescription = stringResource(R.string.cd_clear_filters),
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = newContactInput,
            onValueChange = { newContactInput = it },
            placeholder = { Text("Phone number") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("new_emergency_contact_input"),
            shape = RoundedCornerShape(10.dp),
          )
          Button(
            onClick = {
              if (newContactInput.isNotBlank()) {
                onAddContact(newContactInput)
                newContactInput = ""
              }
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("add_emergency_contact_button"),
          ) {
            Text(copy.addContactButton)
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss, shape = RoundedCornerShape(10.dp)) {
        Text(copy.closeButton)
      }
    },
  )
}
