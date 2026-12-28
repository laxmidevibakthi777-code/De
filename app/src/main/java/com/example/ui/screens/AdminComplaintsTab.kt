package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import com.example.data.model.AppLanguage
import com.example.data.model.ComplaintDoc
import com.example.data.model.ComplaintSeverity
import com.example.data.model.ComplaintStatus
import com.example.ui.components.IndianNumberPlateBadge
import com.example.ui.components.displayLabel
import com.example.ui.components.formatComplaintTimestamp
import com.example.ui.components.icon
import com.example.ui.theme.SeatLowAmber
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.ui.viewmodel.AdminComplaintFilter
import com.example.ui.viewmodel.AdminPortalUiState
import com.example.util.SafeUriHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminComplaintsTab(
  portalState: AdminPortalUiState,
  language: AppLanguage,
  isHindi: Boolean,
  onFilterChange: (AdminComplaintFilter) -> Unit,
  onSearchChange: (String) -> Unit,
  onUpdateStatus: (complaint: ComplaintDoc, status: ComplaintStatus, adminNote: String) -> Unit,
  onJumpToUsersForPhone: (String) -> Unit,
) {
  val context = LocalContext.current
  var reviewTarget by remember { mutableStateOf<ComplaintDoc?>(null) }
  var selectedStatus by remember { mutableStateOf(ComplaintStatus.REVIEWING) }
  var noteDraft by remember { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize().widthIn(max = 720.dp).testTag("admin_complaints_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(key = "complaints_header_search") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AdminComplaintStatChip(
            label = if (isHindi) "खुली" else "Open",
            value = portalState.openComplaintsCount,
            isAlert = portalState.openComplaintsCount > 0,
            modifier = Modifier.weight(1f),
          )
          AdminComplaintStatChip(
            label = if (isHindi) "अति आवश्यक" else "Urgent",
            value = portalState.urgentComplaintsCount,
            isAlert = portalState.urgentComplaintsCount > 0,
            modifier = Modifier.weight(1f),
          )
          AdminComplaintStatChip(
            label = if (isHindi) "कुल" else "Total",
            value = portalState.complaints.size,
            isAlert = false,
            modifier = Modifier.weight(1f),
          )
        }

        OutlinedTextField(
          value = portalState.complaintSearchQuery,
          onValueChange = onSearchChange,
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          placeholder = {
            Text(
              if (isHindi) "नाम, फ़ोन, रूट, गाड़ी नंबर या ID खोजें…"
              else "Search name, phone, route, plate, or ID…",
            )
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("admin_complaints_search"),
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(AdminComplaintFilter.entries) { filter ->
            val label =
              when (filter) {
                AdminComplaintFilter.ALL -> if (isHindi) "सभी" else "All"
                AdminComplaintFilter.OPEN -> if (isHindi) "खुली" else "Open"
                AdminComplaintFilter.URGENT -> if (isHindi) "अति आवश्यक" else "Urgent"
                AdminComplaintFilter.REVIEWING -> if (isHindi) "जांच में" else "Reviewing"
                AdminComplaintFilter.RESOLVED -> if (isHindi) "हल/बंद" else "Resolved"
              }
            FilterChip(
              selected = portalState.complaintFilter == filter,
              onClick = { onFilterChange(filter) },
              label = { Text(label) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("admin_complaint_filter_${filter.name.lowercase()}"),
            )
          }
        }
      }
    }

    if (portalState.isLoadingComplaints && portalState.complaints.isEmpty()) {
      item(key = "loading_admin_complaints") {
        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
    } else if (portalState.filteredComplaints.isEmpty()) {
      item(key = "empty_admin_complaints") {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = if (isHindi) "कोई शिकायत नहीं मिली।" else "No complaints match this filter.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(24.dp),
          )
        }
      }
    } else {
      items(items = portalState.filteredComplaints, key = { it.complaintId }) { item ->
        val status = item.resolvedStatus()
        val severity = item.resolvedSeverity()
        val category = item.resolvedCategory()
        val isBusy = portalState.busyComplaintId == item.complaintId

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
          modifier = Modifier.fillMaxWidth().testTag("admin_complaint_card_${item.complaintId}"),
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
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = category.icon(),
                  contentDescription = null,
                  tint = if (severity == ComplaintSeverity.URGENT) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(19.dp),
                )
                Text(
                  text = category.displayLabel(language),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Surface(
                shape = RoundedCornerShape(8.dp),
                color =
                  when (status) {
                    ComplaintStatus.OPEN -> MaterialTheme.colorScheme.errorContainer
                    ComplaintStatus.REVIEWING -> MaterialTheme.colorScheme.secondaryContainer
                    ComplaintStatus.RESOLVED -> VerifiedBadgeBg
                    ComplaintStatus.DISMISSED -> MaterialTheme.colorScheme.surfaceVariant
                  },
              ) {
                Text(
                  text = "${severity.displayLabel(language)} • ${status.displayLabel(language)}",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color =
                    when (status) {
                      ComplaintStatus.OPEN -> MaterialTheme.colorScheme.onErrorContainer
                      ComplaintStatus.REVIEWING -> MaterialTheme.colorScheme.onSecondaryContainer
                      ComplaintStatus.RESOLVED -> VerifiedBadgeFg
                      ComplaintStatus.DISMISSED -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }

            // Route & vehicle
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "${item.resolvedTargetType().displayLabel(language)} • ${item.rideSummary}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
              )
              if (item.vehicleNumber.isNotBlank()) {
                IndianNumberPlateBadge(vehicleNumber = item.vehicleNumber)
              }
            }

            // Description
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = item.description,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(10.dp),
              )
            }

            // Reporter & Reported Against contact rows
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text =
                    if (isHindi) "शिकायतकर्ता (${item.reporterRole}): ${item.reporterName}"
                    else "Reporter (${item.reporterRole}): ${item.reporterName}",
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = item.reporterPhone,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              OutlinedButton(
                onClick = {
                  val clean = SafeUriHelper.sanitizePhoneForDial(item.reporterPhone)
                  if (clean.isNotBlank()) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, "tel:$clean".toUri())) }
                  }
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isHindi) "कॉल" else "Call")
              }
            }

            if (item.againstName.isNotBlank() || item.againstPhone.isNotBlank()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text =
                      if (isHindi) "आरोपी (${item.againstRole}): ${item.againstName.ifBlank { item.againstPhone }}"
                      else "Reported (${item.againstRole}): ${item.againstName.ifBlank { item.againstPhone }}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                  )
                  if (item.againstPhone.isNotBlank()) {
                    Text(
                      text = item.againstPhone,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  if (item.againstPhone.isNotBlank()) {
                    OutlinedButton(
                      onClick = {
                        val clean = SafeUriHelper.sanitizePhoneForDial(item.againstPhone)
                        if (clean.isNotBlank()) {
                          runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, "tel:$clean".toUri())) }
                        }
                      },
                      shape = RoundedCornerShape(10.dp),
                      modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                      Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                      onClick = { onJumpToUsersForPhone(item.againstPhone) },
                      shape = RoundedCornerShape(10.dp),
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                      modifier = Modifier.heightIn(min = 48.dp).testTag("admin_complaint_block_user_${item.complaintId}"),
                    ) {
                      Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                  }
                }
              }
            }

            if (item.adminNote.isNotBlank()) {
              Text(
                text = (if (isHindi) "एडमिन नोट: " else "Admin Note: ") + item.adminNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
              )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (item.hasIncidentLocation()) {
                OutlinedButton(
                  onClick = {
                    val lat = item.incidentLat ?: 0.0
                    val lng = item.incidentLng ?: 0.0
                    runCatching {
                      context.startActivity(
                        Intent(Intent.ACTION_VIEW, "https://maps.google.com/?q=$lat,$lng".toUri())
                      )
                    }
                  },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(if (isHindi) "मैप" else "Map")
                }
              }
              Button(
                enabled = !isBusy,
                onClick = {
                  selectedStatus =
                    if (status == ComplaintStatus.OPEN) ComplaintStatus.REVIEWING else ComplaintStatus.RESOLVED
                  noteDraft = item.adminNote
                  reviewTarget = item
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_complaint_review_${item.complaintId}"),
              ) {
                if (isBusy) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                  Text(if (isHindi) "स्थिति और नोट अपडेट करें" else "Review / Update Status", fontWeight = FontWeight.Bold)
                }
              }
            }

            Text(
              text = "${item.complaintId} • ${formatComplaintTimestamp(item.createdAt?.toDate()?.time ?: item.incidentTimeMs, language)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }

  val target = reviewTarget
  if (target != null) {
    AlertDialog(
      onDismissRequest = { reviewTarget = null },
      properties = DialogProperties(usePlatformDefaultWidth = false),
      modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 440.dp),
      title = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.ReportProblem, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text(if (isHindi) "शिकायत पर कार्रवाई करें" else "Update Complaint", fontWeight = FontWeight.Bold)
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            ComplaintStatus.entries.forEach { st ->
              FilterChip(
                selected = selectedStatus == st,
                onClick = { selectedStatus = st },
                label = { Text(st.displayLabel(language)) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("admin_set_complaint_status_${st.value}"),
              )
            }
          }
          OutlinedTextField(
            value = noteDraft,
            onValueChange = { noteDraft = it.take(500) },
            label = { Text(if (isHindi) "जवाब / नोट (यूज़र को दिखेगा)" else "Response note (visible to user)") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth().testTag("admin_complaint_note_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateStatus(target, selectedStatus, noteDraft)
            reviewTarget = null
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("admin_confirm_complaint_update"),
        ) {
          Text(if (isHindi) "सेव करें" else "Save", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { reviewTarget = null },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(if (isHindi) "रद्द करें" else "Cancel")
        }
      },
    )
  }
}

@Composable
private fun AdminComplaintStatChip(
  label: String,
  value: Int,
  isAlert: Boolean,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = if (isAlert) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
    border =
      BorderStroke(
        1.dp,
        if (isAlert) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value.toString(),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = if (isAlert) MaterialTheme.colorScheme.error else SeatLowAmber,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (isAlert) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}
