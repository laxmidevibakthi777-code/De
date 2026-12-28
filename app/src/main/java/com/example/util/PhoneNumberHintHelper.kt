package com.example.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.GetPhoneNumberHintIntentRequest
import com.google.android.gms.auth.api.identity.Identity

sealed interface PhoneValidationResult {
  data object Valid : PhoneValidationResult
  data object Empty : PhoneValidationResult
  data class Incomplete(val enteredCount: Int) : PhoneValidationResult
  data object InvalidStartDigit : PhoneValidationResult
  data object RepeatingOrDummy : PhoneValidationResult
}

/**
 * Wrapper around Google Play services' zero-permission Phone Number Hint API.
 * Uses no READ_PHONE_STATE or SMS permissions and has no per-user billing.
 */
object PhoneNumberHintHelper {

  private val knownDummyNumbers =
    setOf(
      "9876543210",
      "9000000000",
      "8000000000",
      "7000000000",
      "6000000000",
    )

  /**
   * Normalizes any raw phone string (e.g. "+91 98350-12345", "09835012345") to 10 digits.
   */
  fun normalizeToTenDigits(raw: String?): String? {
    val digits = raw?.filter { it.isDigit() }.orEmpty()
    return when {
      digits.length >= 10 -> digits.takeLast(10)
      else -> null
    }
  }

  /**
   * Strips leading Indian country/trunk prefixes (+91, 91, 0091, 0) cleanly for live input.
   */
  fun normalizePhoneInputDigits(raw: String): String {
    var digits = raw.filter { it.isDigit() }
    while (digits.length > 10) {
      when {
        digits.startsWith("0091") && digits.length >= 14 -> digits = digits.drop(4)
        digits.startsWith("91") && digits.length >= 12 -> digits = digits.drop(2)
        digits.startsWith("0") && digits.length >= 11 -> digits = digits.drop(1)
        else -> break
      }
    }
    return digits.take(10)
  }

  /**
   * Normalizes an admin-configured Indian mobile or 1800 toll-free missed-call receiver DID.
   */
  fun normalizeMissedCallDidInput(rawInput: String): String {
    val raw = rawInput.trim()
    if (raw.isBlank()) return ""
    val tenDigits = normalizePhoneInputDigits(raw)
    if (tenDigits.length == 10 && isValidIndianMobile(tenDigits)) {
      return "+91$tenDigits"
    }
    val digits = raw.filter { it.isDigit() }
    if (digits.length in 10..15) {
      return when {
        digits.startsWith("91") && digits.length >= 12 -> "+$digits"
        digits.startsWith("1800") -> "+91$digits"
        raw.startsWith("+") -> "+$digits"
        else -> "+91$digits"
      }
    }
    return ""
  }

  /**
   * Detailed Indian mobile number validation (10 digits, starts with 6–9, rejects fake repeats).
   */
  fun validateIndianMobile(rawDigits: String): PhoneValidationResult {
    val digits = rawDigits.filter { it.isDigit() }
    return when {
      digits.isEmpty() -> PhoneValidationResult.Empty
      digits.length < 10 -> PhoneValidationResult.Incomplete(digits.length)
      digits.length > 10 -> PhoneValidationResult.Incomplete(digits.length)
      digits[0] !in '6'..'9' -> PhoneValidationResult.InvalidStartDigit
      digits.toSet().size == 1 || digits in knownDummyNumbers ->
        PhoneValidationResult.RepeatingOrDummy
      else -> PhoneValidationResult.Valid
    }
  }

  /**
   * Validates a 10-digit Indian mobile number (must start with 6, 7, 8, or 9).
   */
  fun isValidIndianMobile(digits: String): Boolean =
    validateIndianMobile(digits) is PhoneValidationResult.Valid

  /**
   * Formats a 10-digit or E.164 Indian number into readable grouping: "+91 98350 12345".
   */
  fun formatIndianDisplay(raw: String): String {
    val ten = normalizeToTenDigits(raw)
    return if (ten != null) {
      "+91 ${ten.substring(0, 5)} ${ten.substring(5, 10)}"
    } else {
      val digits = raw.filter { it.isDigit() }
      if (digits.isEmpty()) "+91"
      else if (digits.length <= 5) "+91 $digits"
      else "+91 ${digits.substring(0, 5)} ${digits.substring(5)}"
    }
  }

  /**
   * Requests Google Play services' native Phone Number Hint picker PendingIntent.
   */
  fun requestHintIntent(
    activity: Activity,
    onSuccess: (IntentSenderRequest) -> Unit,
    onFailure: (Exception) -> Unit,
  ) {
    try {
      val request = GetPhoneNumberHintIntentRequest.builder().build()
      Identity.getSignInClient(activity)
        .getPhoneNumberHintIntent(request)
        .addOnSuccessListener { pendingIntent ->
          onSuccess(IntentSenderRequest.Builder(pendingIntent).build())
        }
        .addOnFailureListener { error ->
          onFailure(error)
        }
    } catch (e: Exception) {
      onFailure(e)
    }
  }

  /**
   * Extracts and normalizes the chosen phone number from the Phone Number Hint ActivityResult.
   */
  fun extractPhoneNumber(activity: Activity, data: Intent?): String? {
    if (data == null) return null
    return try {
      val raw = Identity.getSignInClient(activity).getPhoneNumberFromIntent(data)
      normalizeToTenDigits(raw)
    } catch (_: Exception) {
      null
    }
  }

  fun getDeviceId(context: Context): String {
    return Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
      ?.takeIf { it.isNotBlank() }
      ?: "unknown-device"
  }
}
