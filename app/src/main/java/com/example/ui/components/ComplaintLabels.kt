package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AltRoute
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.MoodBad
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.model.AppLanguage
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintSeverity
import com.example.data.model.ComplaintStatus
import com.example.data.model.ComplaintTargetType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun ComplaintCategory.displayLabel(language: AppLanguage): String {
  val hi = language == AppLanguage.HINDI
  return when (this) {
    ComplaintCategory.FIGHT_ASSAULT -> if (hi) "झगड़ा / धमकी" else "Fight / Threat"
    ComplaintCategory.HARASSMENT -> if (hi) "अभद्रता / उत्पीड़न" else "Harassment"
    ComplaintCategory.RECKLESS_DRIVING -> if (hi) "तेज़ / लापरवाह ड्राइविंग" else "Reckless Driving"
    ComplaintCategory.OVERCHARGING_FARE -> if (hi) "अधिक किराया" else "Overcharging"
    ComplaintCategory.WRONG_ROUTE -> if (hi) "गलत रास्ता" else "Wrong Route"
    ComplaintCategory.MISBEHAVIOR -> if (hi) "खराब व्यवहार" else "Misbehavior"
    ComplaintCategory.LOST_ITEM -> if (hi) "खोया सामान" else "Lost Item"
    ComplaintCategory.OTHER -> if (hi) "अन्य समस्या" else "Other Issue"
  }
}

fun ComplaintCategory.icon(): ImageVector =
  when (this) {
    ComplaintCategory.FIGHT_ASSAULT -> Icons.Rounded.GppMaybe
    ComplaintCategory.HARASSMENT -> Icons.Rounded.Report
    ComplaintCategory.RECKLESS_DRIVING -> Icons.Rounded.Speed
    ComplaintCategory.OVERCHARGING_FARE -> Icons.Rounded.CurrencyRupee
    ComplaintCategory.WRONG_ROUTE -> Icons.Rounded.AltRoute
    ComplaintCategory.MISBEHAVIOR -> Icons.Rounded.MoodBad
    ComplaintCategory.LOST_ITEM -> Icons.Rounded.Luggage
    ComplaintCategory.OTHER -> Icons.Rounded.MoreHoriz
  }

fun ComplaintSeverity.displayLabel(language: AppLanguage): String {
  val hi = language == AppLanguage.HINDI
  return when (this) {
    ComplaintSeverity.URGENT -> if (hi) "अति आवश्यक" else "Urgent"
    ComplaintSeverity.HIGH -> if (hi) "उच्च" else "High"
    ComplaintSeverity.NORMAL -> if (hi) "सामान्य" else "Normal"
  }
}

fun ComplaintStatus.displayLabel(language: AppLanguage): String {
  val hi = language == AppLanguage.HINDI
  return when (this) {
    ComplaintStatus.OPEN -> if (hi) "खुली शिकायत" else "Open"
    ComplaintStatus.REVIEWING -> if (hi) "जांच में" else "Reviewing"
    ComplaintStatus.RESOLVED -> if (hi) "हल हो गई" else "Resolved"
    ComplaintStatus.DISMISSED -> if (hi) "बंद की गई" else "Dismissed"
  }
}

fun ComplaintTargetType.displayLabel(language: AppLanguage): String {
  val hi = language == AppLanguage.HINDI
  return when (this) {
    ComplaintTargetType.CURRENT_RIDE -> if (hi) "चल रही यात्रा" else "Current Ride"
    ComplaintTargetType.PREVIOUS_RIDE -> if (hi) "पिछली यात्रा" else "Previous Ride"
    ComplaintTargetType.GENERAL -> if (hi) "अन्य / सामान्य" else "General Issue"
  }
}

fun formatComplaintTimestamp(epochMs: Long, language: AppLanguage): String {
  if (epochMs <= 0L) return ""
  val locale = if (language == AppLanguage.HINDI) Locale.forLanguageTag("hi-IN") else Locale.ENGLISH
  return runCatching {
    SimpleDateFormat("dd MMM, hh:mm a", locale).format(Date(epochMs))
  }.getOrDefault("")
}
