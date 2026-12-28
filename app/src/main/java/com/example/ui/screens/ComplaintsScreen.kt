package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SupportAgent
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
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintDoc
import com.example.data.model.ComplaintRideOption
import com.example.data.model.ComplaintSeverity
import com.example.data.model.ComplaintStatus
import com.example.data.model.ComplaintValidation
import com.example.data.model.GeoPointData
import com.example.ui.components.IndianNumberPlateBadge
import com.example.ui.components.displayLabel
import com.example.ui.components.formatComplaintTimestamp
import com.example.ui.components.icon
import com.example.ui.theme.SeatAvailableGreen
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.ui.viewmodel.ComplaintSheetTab
import com.example.ui.viewmodel.ComplaintUiState

@Composable
fun ComplaintsFullScreenDialog(
  uiState: ComplaintUiState,
  language: AppLanguage,
  userGpsLocation: GeoPointData,
  hasRealGpsFix: Boolean,
  onSelectTab: (ComplaintSheetTab) -> Unit,
  onSelectRideOption: (String) -> Unit,
  onSelectParticipant: (String?) -> Unit,
  onSelectCategory: (ComplaintCategory) -> Unit,
  onSelectSeverity: (ComplaintSeverity) -> Unit,
  onDescriptionChanged: (String) -> Unit,
  onToggleAttachLocation: (Boolean) -> Unit,
  onSubmit: () -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
  ) {
    ComplaintsScreen(
      uiState = uiState,
      language = language,
      userGpsLocation = userGpsLocation,
      hasRealGpsFix = hasRealGpsFix,
      onSelectTab = onSelectTab,
      onSelectRideOption = onSelectRideOption,
      onSelectParticipant = onSelectParticipant,
      onSelectCategory = onSelectCategory,
      onSelectSeverity = onSelectSeverity,
      onDescriptionChanged = onDescriptionChanged,
      onToggleAttachLocation = onToggleAttachLocation,
      onSubmit = onSubmit,
      onBackClick = onDismiss,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComplaintsScreen(
  uiState: ComplaintUiState,
  language: AppLanguage,
  userGpsLocation: GeoPointData,
  hasRealGpsFix: Boolean,
  onSelectTab: (ComplaintSheetTab) -> Unit,
  onSelectRideOption: (String) -> Unit,
  onSelectParticipant: (String?) -> Unit,
  onSelectCategory: (ComplaintCategory) -> Unit,
  onSelectSeverity: (ComplaintSeverity) -> Unit,
  onDescriptionChanged: (String) -> Unit,
  onToggleAttachLocation: (Boolean) -> Unit,
  onSubmit: () -> Unit,
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBackClick)
  val isHindi = language == AppLanguage.HINDI
  val context = LocalContext.current

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = modifier.fillMaxSize().testTag("complaints_screen"),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top header
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            IconButton(
              onClick = onBackClick,
              modifier = Modifier.testTag("complaints_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
              )
            }
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.errorContainer,
              modifier = Modifier.size(38.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.SupportAgent,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(21.dp),
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (isHindi) "शिकायत और सुरक्षा सहायता" else "Safety & Complaints",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  if (uiState.reporterRole == "driver") {
                    if (isHindi) "ड्राइवर सहायता • 24x7 रिपोर्टिंग" else "Driver Support • 24x7 Reporting"
                  } else {
                    if (isHindi) "यात्री सहायता • 24x7 रिपोर्टिंग" else "Rider Support • 24x7 Reporting"
                  },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          val tabs = ComplaintSheetTab.entries
          PrimaryTabRow(
            selectedTabIndex = tabs.indexOf(uiState.activeTab),
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            Tab(
              selected = uiState.activeTab == ComplaintSheetTab.FILE,
              onClick = { onSelectTab(ComplaintSheetTab.FILE) },
              text = {
                Text(
                  text = if (isHindi) "शिकायत दर्ज करें" else "File Complaint",
                  fontWeight =
                    if (uiState.activeTab == ComplaintSheetTab.FILE) FontWeight.Bold
                    else FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              },
              modifier = Modifier.heightIn(min = 48.dp).testTag("complaints_tab_file"),
            )
            Tab(
              selected = uiState.activeTab == ComplaintSheetTab.HISTORY,
              onClick = { onSelectTab(ComplaintSheetTab.HISTORY) },
              text = {
                val count = uiState.myComplaints.size
                Text(
                  text =
                    if (isHindi) {
                      if (count > 0) "मेरी शिकायतें ($count)" else "मेरी शिकायतें"
                    } else {
                      if (count > 0) "My Reports ($count)" else "My Reports"
                    },
                  fontWeight =
                    if (uiState.activeTab == ComplaintSheetTab.HISTORY) FontWeight.Bold
                    else FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              },
              modifier = Modifier.heightIn(min = 48.dp).testTag("complaints_tab_history"),
            )
          }
        }
      }

      if (!uiState.errorMessage.isNullOrBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .widthIn(max = 640.dp)
              .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
          Text(
            text = uiState.errorMessage,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      if (uiState.activeTab == ComplaintSheetTab.FILE) {
        val currentRides = uiState.rideOptions.filter { it.isLive }
        val previousRides = uiState.rideOptions.filter { !it.isLive }

        LazyColumn(
          modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 640.dp).testTag("complaint_form_list"),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          // Emergency Call 112 strip when urgent safety incident is chosen
          item(key = "emergency_banner") {
            AnimatedVisibility(visible = uiState.selectedCategory.isEmergency) {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().testTag("complaint_emergency_banner"),
              ) {
                Column(
                  modifier = Modifier.padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.GppMaybe,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                    )
                    Text(
                      text =
                        if (isHindi) "क्या अभी खतरा या झगड़ा हो रहा है?"
                        else "Fight or danger happening right now?",
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.ExtraBold,
                      color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                  }
                  Text(
                    text =
                      if (isHindi) "पहले तुरंत 112 पुलिस हेल्पलाइन पर कॉल करें या लाइव लोकेशन शेयर करें। फिर नीचे रिपोर्ट सबमिट करें।"
                      else "Call 112 police immediately or share your live location first, then submit this report so our team can take action.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Button(
                      onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, "tel:112".toUri())) }
                      },
                      colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("complaint_call_112_button"),
                    ) {
                      Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(if (isHindi) "112 कॉल करें" else "Call 112", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                      onClick = {
                        val mapsUrl =
                          "https://maps.google.com/?q=${userGpsLocation.latitude},${userGpsLocation.longitude}"
                        val msg = "URGENT HELP! Incident during Desiride trip. Live location: $mapsUrl"
                        val wa =
                          Intent(
                            Intent.ACTION_VIEW,
                            "https://api.whatsapp.com/send?text=${Uri.encode(msg)}".toUri(),
                          )
                        runCatching { context.startActivity(wa) }.onFailure {
                          runCatching {
                            context.startActivity(
                              Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, msg)
                              }
                            )
                          }
                        }
                      },
                      shape = RoundedCornerShape(12.dp),
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("complaint_share_location_button"),
                    ) {
                      Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(if (isHindi) "लोकेशन भेजें" else "Share GPS", fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }
          }

          // Step 1: Select Ride (Current / Previous / General)
          item(key = "select_ride_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(
                text =
                  if (isHindi) "1. यात्रा चुनें (अभी या पिछली)"
                  else "1. Select Ride (Current or Previous)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )

              if (currentRides.isNotEmpty()) {
                Text(
                  text = if (isHindi) "अभी चल रही यात्रा" else "Traveling Now",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = SeatAvailableGreen,
                )
                currentRides.forEach { opt ->
                  SelectableRideOptionCard(
                    option = opt,
                    isSelected = uiState.selectedOptionKey == opt.key,
                    language = language,
                    onClick = { onSelectRideOption(opt.key) },
                  )
                }
              }

              if (previousRides.isNotEmpty()) {
                Text(
                  text = if (isHindi) "पिछली यात्राएँ" else "Previous Rides",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                previousRides.take(10).forEach { opt ->
                  SelectableRideOptionCard(
                    option = opt,
                    isSelected = uiState.selectedOptionKey == opt.key,
                    language = language,
                    onClick = { onSelectRideOption(opt.key) },
                  )
                }
              }

              // General / Other issue card
              val isGeneral = uiState.selectedOptionKey == ComplaintUiState.GENERAL_OPTION_KEY
              Surface(
                shape = RoundedCornerShape(14.dp),
                color =
                  if (isGeneral) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surface,
                border =
                  BorderStroke(
                    width = if (isGeneral) 1.5.dp else 1.dp,
                    color = if (isGeneral) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                  ),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(role = Role.RadioButton) {
                      onSelectRideOption(ComplaintUiState.GENERAL_OPTION_KEY)
                    }
                    .testTag("complaint_ride_general"),
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.SupportAgent,
                    contentDescription = null,
                    tint = if (isGeneral) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = if (isHindi) "अन्य / सामान्य शिकायत" else "Other / General Issue",
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Bold,
                    )
                    Text(
                      text =
                        if (isHindi) "ऐप, भुगतान या किसी सामान्य सुरक्षा घटना के लिए"
                        else "For app, fare, or general safety concerns not linked to a ride",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (isGeneral) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                  }
                }
              }

              // Driver can pinpoint a specific passenger on the selected ride
              if (uiState.reporterRole == "driver" &&
                uiState.selectedOptionKey != ComplaintUiState.GENERAL_OPTION_KEY
              ) {
                if (uiState.isLoadingParticipants) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp),
                  ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                      text = if (isHindi) "यात्री सूची लोड हो रही है…" else "Loading passengers on this ride…",
                      style = MaterialTheme.typography.labelSmall,
                    )
                  }
                } else if (uiState.participantOptions.isNotEmpty()) {
                  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                      text =
                        if (isHindi) "किस यात्री की शिकायत है?"
                        else "Which passenger is involved?",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      uiState.participantOptions.forEach { p ->
                        val selected = uiState.selectedParticipantUserId == p.userId
                        FilterChip(
                          selected = selected,
                          onClick = { onSelectParticipant(if (selected) null else p.userId) },
                          label = { Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                          leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                          modifier = Modifier.heightIn(min = 48.dp).testTag("complaint_passenger_${p.userId}"),
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          // Step 2: Category
          item(key = "category_section") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = if (isHindi) "2. क्या हुआ? कारण चुनें" else "2. What Happened?",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                ComplaintCategory.entries.forEach { cat ->
                  val selected = uiState.selectedCategory == cat
                  val chipColors =
                    if (cat.isEmergency) {
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.error,
                      )
                    } else {
                      FilterChipDefaults.filterChipColors()
                    }
                  FilterChip(
                    selected = selected,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(cat.displayLabel(language), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                    leadingIcon = { Icon(cat.icon(), contentDescription = null, modifier = Modifier.size(18.dp)) },
                    colors = chipColors,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("complaint_category_${cat.value}"),
                  )
                }
              }
            }
          }

          // Step 3: Priority + Description + GPS
          item(key = "details_section") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(
                text = if (isHindi) "3. प्राथमिकता और पूरी जानकारी" else "3. Priority & Incident Details",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                ComplaintSeverity.entries.forEach { sev ->
                  val selected = uiState.selectedSeverity == sev
                  val accentColors =
                    when (sev) {
                      ComplaintSeverity.URGENT ->
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                          selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                        )
                      ComplaintSeverity.HIGH ->
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                          selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                      ComplaintSeverity.NORMAL -> FilterChipDefaults.filterChipColors()
                    }
                  FilterChip(
                    selected = selected,
                    onClick = { onSelectSeverity(sev) },
                    label = { Text(sev.displayLabel(language), maxLines = 1) },
                    colors = accentColors,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("complaint_severity_${sev.value}"),
                  )
                }
              }

              val descErr = if (uiState.hasAttemptedSubmit) uiState.descriptionErrorCode else null
              OutlinedTextField(
                value = uiState.description,
                onValueChange = onDescriptionChanged,
                label = {
                  Text(
                    if (isHindi) "क्या हुआ विस्तार से लिखें *"
                    else "Describe what happened *",
                  )
                },
                placeholder = {
                  Text(
                    if (isHindi) "उदाहरण: झगड़ा कहाँ हुआ, क्या कहा गया या कितना किराया माँगा गया…"
                    else "Example: Where it happened, what was said, vehicle/fare details…",
                  )
                },
                isError = descErr != null,
                supportingText = {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                      text =
                        when (descErr) {
                          "TOO_SHORT" ->
                            if (isHindi) "कम से कम 10 अक्षर लिखें।"
                            else "Please enter at least 10 characters."
                          "TOO_LONG" ->
                            if (isHindi) "अधिकतम 1000 अक्षर।"
                            else "Maximum 1000 characters allowed."
                          else -> ""
                        },
                      color = if (descErr != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("${uiState.description.length}/${ComplaintValidation.MAX_DESCRIPTION_LENGTH}")
                  }
                },
                minLines = 4,
                maxLines = 7,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("complaint_description_input"),
              )

              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = if (hasRealGpsFix) SeatAvailableGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text =
                        if (isHindi) "वर्तमान GPS लोकेशन जोड़ें"
                        else "Attach current GPS location",
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                      text =
                        if (hasRealGpsFix) {
                          if (isHindi) "सुरक्षा टीम को घटनास्थल जानने में मदद मिलेगी"
                          else "Helps our safety team locate where the incident happened"
                        } else {
                          if (isHindi) "GPS सिग्नल उपलब्ध नहीं है"
                          else "No live GPS fix available yet"
                        },
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Switch(
                    checked = uiState.attachLiveLocation && hasRealGpsFix,
                    enabled = hasRealGpsFix,
                    onCheckedChange = onToggleAttachLocation,
                    modifier = Modifier.testTag("complaint_gps_switch"),
                  )
                }
              }

              Button(
                onClick = onSubmit,
                enabled = !uiState.isSubmitting,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor =
                      if (uiState.selectedSeverity == ComplaintSeverity.URGENT) MaterialTheme.colorScheme.error
                      else MaterialTheme.colorScheme.primary,
                  ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("submit_complaint_button"),
              ) {
                if (uiState.isSubmitting) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                  text = if (isHindi) "शिकायत सबमिट करें" else "Submit Complaint",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }

          item(key = "complaint_bottom_spacer") {
            Spacer(modifier = Modifier.height(20.dp))
          }
        }
      } else {
        // My Complaints History Tab
        LazyColumn(
          modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 640.dp).testTag("my_complaints_list"),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (!uiState.lastSubmittedTicketId.isNullOrBlank()) {
            item(key = "submitted_banner") {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = VerifiedBadgeBg,
                border = BorderStroke(1.dp, VerifiedBadgeFg.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("complaint_submitted_banner"),
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = VerifiedBadgeFg)
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text =
                        if (isHindi) "शिकायत सफलतापूर्वक दर्ज हो गई"
                        else "Complaint submitted successfully",
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      color = VerifiedBadgeFg,
                    )
                    Text(
                      text = "ID: ${uiState.lastSubmittedTicketId}",
                      style = MaterialTheme.typography.labelSmall,
                      color = VerifiedBadgeFg,
                    )
                  }
                }
              }
            }
          }

          if (uiState.isLoadingComplaints && uiState.myComplaints.isEmpty()) {
            item(key = "loading_complaints") {
              Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
              }
            }
          } else if (uiState.myComplaints.isEmpty()) {
            item(key = "empty_complaints") {
              Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(28.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(36.dp),
                  )
                  Text(
                    text = if (isHindi) "अभी कोई शिकायत दर्ज नहीं है" else "No complaints submitted yet",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text =
                      if (isHindi) "यात्रा के दौरान कोई परेशानी या झगड़ा होने पर यहाँ रिपोर्ट करें।"
                      else "If anything happens during a ride, file a report from the first tab.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          } else {
            items(items = uiState.myComplaints, key = { it.complaintId }) { item ->
              MyComplaintStatusCard(complaint = item, language = language)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SelectableRideOptionCard(
  option: ComplaintRideOption,
  isSelected: Boolean,
  language: AppLanguage,
  onClick: () -> Unit,
) {
  val isHindi = language == AppLanguage.HINDI
  Surface(
    shape = RoundedCornerShape(14.dp),
    color =
      if (isSelected) MaterialTheme.colorScheme.primaryContainer
      else MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = if (isSelected) 1.5.dp else 1.dp,
        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier =
      Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .clickable(role = Role.RadioButton, onClick = onClick)
        .testTag("complaint_ride_${option.key}"),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = if (option.isLive) SeatAvailableGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            text =
              if (option.isLive) {
                if (isHindi) "● चल रही यात्रा" else "● Traveling Now"
              } else {
                option.statusSnapshot.uppercase()
              },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (option.isLive) SeatAvailableGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
        val dateText = formatComplaintTimestamp(option.timestampMs, language)
        if (dateText.isNotBlank()) {
          Text(
            text = dateText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.DirectionsCar,
          contentDescription = null,
          tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(19.dp),
        )
        Text(
          text = option.summary,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (isSelected) {
          Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
      }

      if (option.againstName.isNotBlank() || option.vehicleNumber.isNotBlank()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          if (option.againstName.isNotBlank()) {
            Text(
              text = option.againstName,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )
          }
          if (option.vehicleNumber.isNotBlank()) {
            IndianNumberPlateBadge(vehicleNumber = option.vehicleNumber)
          }
        }
      }
    }
  }
}

@Composable
private fun MyComplaintStatusCard(
  complaint: ComplaintDoc,
  language: AppLanguage,
) {
  val isHindi = language == AppLanguage.HINDI
  val status = complaint.resolvedStatus()
  val severity = complaint.resolvedSeverity()
  val category = complaint.resolvedCategory()
  val statusBg =
    when (status) {
      ComplaintStatus.OPEN -> MaterialTheme.colorScheme.errorContainer
      ComplaintStatus.REVIEWING -> MaterialTheme.colorScheme.secondaryContainer
      ComplaintStatus.RESOLVED -> VerifiedBadgeBg
      ComplaintStatus.DISMISSED -> MaterialTheme.colorScheme.surfaceVariant
    }
  val statusFg =
    when (status) {
      ComplaintStatus.OPEN -> MaterialTheme.colorScheme.onErrorContainer
      ComplaintStatus.REVIEWING -> MaterialTheme.colorScheme.onSecondaryContainer
      ComplaintStatus.RESOLVED -> VerifiedBadgeFg
      ComplaintStatus.DISMISSED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border =
      BorderStroke(
        width = if (severity == ComplaintSeverity.URGENT && status == ComplaintStatus.OPEN) 1.5.dp else 1.dp,
        color =
          if (severity == ComplaintSeverity.URGENT && status == ComplaintStatus.OPEN) MaterialTheme.colorScheme.error
          else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier = Modifier.fillMaxWidth().testTag("my_complaint_card_${complaint.complaintId}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(shape = RoundedCornerShape(8.dp), color = statusBg) {
          Text(
            text = status.displayLabel(language),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = statusFg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
        Surface(
          shape = RoundedCornerShape(8.dp),
          color =
            when (severity) {
              ComplaintSeverity.URGENT -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
              ComplaintSeverity.HIGH -> SeatLowAmber.copy(alpha = 0.18f)
              ComplaintSeverity.NORMAL -> MaterialTheme.colorScheme.surfaceVariant
            },
        ) {
          Text(
            text = severity.displayLabel(language),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color =
              when (severity) {
                ComplaintSeverity.URGENT -> MaterialTheme.colorScheme.error
                ComplaintSeverity.HIGH -> SeatLowAmber
                ComplaintSeverity.NORMAL -> MaterialTheme.colorScheme.onSurfaceVariant
              },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(category.icon(), contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
          text = category.displayLabel(language),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      }

      Text(
        text = "${complaint.resolvedTargetType().displayLabel(language)} • ${complaint.rideSummary}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Text(
        text = complaint.description,
        style = MaterialTheme.typography.bodyMedium,
      )

      if (complaint.adminNote.isNotBlank()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = if (isHindi) "Desiride टीम का जवाब:" else "Support Team Update:",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = complaint.adminNote,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }

      val timeLabel = formatComplaintTimestamp(complaint.createdAt?.toDate()?.time ?: complaint.incidentTimeMs, language)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "ID: ${complaint.complaintId.take(18)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = timeLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
