package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ComplaintTargetType(val value: String) {
  CURRENT_RIDE("current_ride"),
  PREVIOUS_RIDE("previous_ride"),
  GENERAL("general");

  companion object {
    fun fromValue(raw: String): ComplaintTargetType =
      entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: GENERAL
  }
}

enum class ComplaintSeverity(val value: String) {
  URGENT("urgent"),
  HIGH("high"),
  NORMAL("normal");

  companion object {
    fun fromValue(raw: String): ComplaintSeverity =
      entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: NORMAL
  }
}

enum class ComplaintStatus(val value: String) {
  OPEN("open"),
  REVIEWING("reviewing"),
  RESOLVED("resolved"),
  DISMISSED("dismissed");

  companion object {
    fun fromValue(raw: String): ComplaintStatus =
      entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: OPEN
  }
}

enum class ComplaintCategory(
  val value: String,
  val defaultSeverity: ComplaintSeverity,
  val isEmergency: Boolean = false,
) {
  FIGHT_ASSAULT("fight_assault", ComplaintSeverity.URGENT, isEmergency = true),
  HARASSMENT("harassment", ComplaintSeverity.URGENT, isEmergency = true),
  RECKLESS_DRIVING("reckless_driving", ComplaintSeverity.HIGH),
  OVERCHARGING_FARE("overcharging_fare", ComplaintSeverity.NORMAL),
  WRONG_ROUTE("wrong_route", ComplaintSeverity.NORMAL),
  MISBEHAVIOR("misbehavior", ComplaintSeverity.HIGH),
  LOST_ITEM("lost_item", ComplaintSeverity.NORMAL),
  OTHER("other", ComplaintSeverity.NORMAL);

  companion object {
    fun fromValue(raw: String): ComplaintCategory =
      entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: OTHER
  }
}

@Keep
@IgnoreExtraProperties
data class ComplaintDoc(
  val complaintId: String = "",
  val reporterUserId: String = "",
  val reporterRole: String = "rider",
  val reporterName: String = "",
  val reporterPhone: String = "",
  val targetType: String = ComplaintTargetType.GENERAL.value,
  val rideId: String = "",
  val bookingId: String = "",
  val rideSummary: String = "",
  val rideStatusSnapshot: String = "general",
  val vehicleNumber: String = "",
  val againstUserId: String = "",
  val againstName: String = "",
  val againstPhone: String = "",
  val againstRole: String = "none",
  val category: String = ComplaintCategory.OTHER.value,
  val severity: String = ComplaintSeverity.NORMAL.value,
  val description: String = "",
  val incidentLat: Double? = null,
  val incidentLng: Double? = null,
  val incidentTimeMs: Long = 0L,
  val status: String = ComplaintStatus.OPEN.value,
  val adminNote: String = "",
  val reviewedBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun resolvedTargetType(): ComplaintTargetType = ComplaintTargetType.fromValue(targetType)

  fun resolvedCategory(): ComplaintCategory = ComplaintCategory.fromValue(category)

  fun resolvedSeverity(): ComplaintSeverity = ComplaintSeverity.fromValue(severity)

  fun resolvedStatus(): ComplaintStatus = ComplaintStatus.fromValue(status)

  fun hasIncidentLocation(): Boolean {
    val lat = incidentLat ?: return false
    val lng = incidentLng ?: return false
    return lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)
  }
}

data class ComplaintParticipantOption(
  val userId: String,
  val name: String,
  val phone: String,
  val role: String,
)

data class ComplaintRideOption(
  val key: String,
  val targetType: ComplaintTargetType,
  val rideId: String,
  val bookingId: String = "",
  val summary: String,
  val statusSnapshot: String,
  val vehicleNumber: String = "",
  val timestampMs: Long = 0L,
  val againstUserId: String = "",
  val againstName: String = "",
  val againstPhone: String = "",
  val againstRole: String = "none",
  val isLive: Boolean = false,
)

data class ComplaintDraft(
  val reporterRole: String,
  val reporterName: String,
  val reporterPhone: String,
  val targetType: ComplaintTargetType,
  val rideId: String = "",
  val bookingId: String = "",
  val rideSummary: String,
  val rideStatusSnapshot: String,
  val vehicleNumber: String = "",
  val againstUserId: String = "",
  val againstName: String = "",
  val againstPhone: String = "",
  val againstRole: String = "none",
  val category: ComplaintCategory,
  val severity: ComplaintSeverity,
  val description: String,
  val incidentLat: Double? = null,
  val incidentLng: Double? = null,
  val incidentTimeMs: Long = System.currentTimeMillis(),
)

object ComplaintValidation {
  const val MIN_DESCRIPTION_LENGTH = 10
  const val MAX_DESCRIPTION_LENGTH = 1000
  const val MAX_ADMIN_NOTE_LENGTH = 500
  private val PHONE_REGEX = Regex("^\\+[0-9]{10,15}$")
  private val RIDE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{4,64}$")

  fun isValidPhone(phone: String): Boolean = PHONE_REGEX.matches(phone.trim())

  fun isValidRideId(id: String): Boolean = RIDE_ID_REGEX.matches(id.trim())

  fun validateDescription(raw: String): String? {
    val clean = raw.trim()
    return when {
      clean.length < MIN_DESCRIPTION_LENGTH -> "TOO_SHORT"
      clean.length > MAX_DESCRIPTION_LENGTH -> "TOO_LONG"
      else -> null
    }
  }
}
