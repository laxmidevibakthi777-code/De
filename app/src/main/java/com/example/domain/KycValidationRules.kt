package com.example.domain

import com.example.data.model.VehicleType

enum class KycFieldError {
  NAME_TOO_SHORT,
  NAME_INVALID_CHARS,
  NAME_PLACEHOLDER,
  VILLAGE_TOO_SHORT,
  VILLAGE_INVALID_CHARS,
  VEHICLE_TYPE_UNSUPPORTED,
  VEHICLE_NUMBER_FORMAT,
  VEHICLE_STATE_INVALID,
  LICENSE_NUMBER_FORMAT,
  LICENSE_STATE_INVALID,
  LICENSE_YEAR_INVALID,
}

data class KycFieldValidationResult(
  val nameError: KycFieldError? = null,
  val villageError: KycFieldError? = null,
  val vehicleTypeError: KycFieldError? = null,
  val vehicleNumberError: KycFieldError? = null,
  val licenseNumberError: KycFieldError? = null,
) {
  val isAllValid: Boolean
    get() =
      nameError == null &&
        villageError == null &&
        vehicleTypeError == null &&
        vehicleNumberError == null &&
        licenseNumberError == null
}

object KycValidationRules {
  const val MIN_NAME_LENGTH = 3
  const val MAX_NAME_LENGTH = 80
  const val MIN_VILLAGE_LENGTH = 3
  const val MAX_VILLAGE_LENGTH = 80
  const val MIN_PHOTO_BASE64_LENGTH = 4_000
  const val MAX_PHOTO_BASE64_LENGTH = 200_000
  const val MIN_DL_YEAR = 1970
  const val MAX_DL_YEAR = 2030

  val VALID_INDIAN_STATE_CODES: Set<String> = setOf(
    "AN", "AP", "AR", "AS", "BR", "CG", "CH", "DD", "DL", "DN",
    "GA", "GJ", "HP", "HR", "JH", "JK", "KA", "KL", "LA", "LD",
    "MH", "ML", "MN", "MP", "MZ", "NL", "OD", "OR", "PB", "PY",
    "RJ", "SK", "TN", "TR", "TS", "UK", "UA", "UP", "WB",
  )

  private val BLOCKED_PLACEHOLDER_WORDS: Set<String> = setOf(
    "test", "testing", "demo", "sample", "fake", "asdf", "qwerty",
    "abc", "abcd", "xyz", "name", "driver", "user", "none", "null", "na",
  )

  // Standard Indian RTO plate: BR-32 ER 4108, BR32AA1234, DL-01 AB 4321, UP-32 Z 1234
  private val STANDARD_PLATE_REGEX =
    Regex("^([A-Z]{2})[ -]?([0-9]{1,2})[ -]?([A-Z]{1,3})[ -]?([0-9]{4})$")

  // Bharat (BH) series plate: 22-BH-1234-AA
  private val BH_PLATE_REGEX =
    Regex("^([0-9]{2})[ -]?BH[ -]?([0-9]{4})[ -]?([A-HJ-NP-Z]{1,2})$")

  // Official Indian Driving Licence (Sarathi/Parivahan): SSRRYYYYNNNNNNN (15 chars normalized)
  private val DRIVING_LICENSE_REGEX =
    Regex("^([A-Z]{2})[ -]?([0-9]{2})[ -]?([0-9]{4})[ -]?([0-9]{7})$")

  private val ALLOWED_NAME_CHARS_REGEX =
    Regex("^[\\p{L}\\p{M} .']+$")

  private val ALLOWED_VILLAGE_CHARS_REGEX =
    Regex("^[\\p{L}\\p{M}0-9 .,\\-']+$")

  private val WHITESPACE_REGEX = Regex("\\s+")
  private val REPEATED_CHAR_REGEX = Regex("^(.)\\1+$")

  fun normalizeSpaces(raw: String): String =
    raw.trim().replace(WHITESPACE_REGEX, " ")

  fun normalizeVehicleNumber(raw: String): String =
    raw.trim().uppercase().replace(WHITESPACE_REGEX, " ")

  fun normalizeLicenseNumber(raw: String): String =
    raw.trim().uppercase().replace(WHITESPACE_REGEX, " ")

  fun validateDriverName(raw: String): KycFieldError? {
    val clean = normalizeSpaces(raw)
    if (clean.length < MIN_NAME_LENGTH) return KycFieldError.NAME_TOO_SHORT
    if (clean.length > MAX_NAME_LENGTH) return KycFieldError.NAME_INVALID_CHARS
    if (!ALLOWED_NAME_CHARS_REGEX.matches(clean)) return KycFieldError.NAME_INVALID_CHARS
    val lettersOnly = clean.filter { it.isLetter() }
    if (lettersOnly.length < 3) return KycFieldError.NAME_TOO_SHORT
    if (REPEATED_CHAR_REGEX.matches(lettersOnly.lowercase())) return KycFieldError.NAME_PLACEHOLDER
    if (clean.lowercase() in BLOCKED_PLACEHOLDER_WORDS) return KycFieldError.NAME_PLACEHOLDER
    val words = clean.lowercase().split(' ')
    if (words.all { it in BLOCKED_PLACEHOLDER_WORDS }) return KycFieldError.NAME_PLACEHOLDER
    return null
  }

  fun validateVillageName(raw: String): KycFieldError? {
    val clean = normalizeSpaces(raw)
    if (clean.length < MIN_VILLAGE_LENGTH) return KycFieldError.VILLAGE_TOO_SHORT
    if (clean.length > MAX_VILLAGE_LENGTH) return KycFieldError.VILLAGE_INVALID_CHARS
    if (!ALLOWED_VILLAGE_CHARS_REGEX.matches(clean)) return KycFieldError.VILLAGE_INVALID_CHARS
    val lettersOnly = clean.filter { it.isLetter() }
    if (lettersOnly.length < 3) return KycFieldError.VILLAGE_INVALID_CHARS
    if (REPEATED_CHAR_REGEX.matches(lettersOnly.lowercase())) return KycFieldError.VILLAGE_INVALID_CHARS
    if (clean.lowercase() in BLOCKED_PLACEHOLDER_WORDS) return KycFieldError.VILLAGE_INVALID_CHARS
    return null
  }

  fun validateVehicleType(type: VehicleType?): KycFieldError? =
    if (type == VehicleType.AUTO || type == VehicleType.BIKE) null
    else KycFieldError.VEHICLE_TYPE_UNSUPPORTED

  fun validateVehicleNumber(raw: String): KycFieldError? {
    val clean = normalizeVehicleNumber(raw)
    if (clean.isBlank()) return KycFieldError.VEHICLE_NUMBER_FORMAT

    val bhMatch = BH_PLATE_REGEX.matchEntire(clean)
    if (bhMatch != null) {
      val digits = bhMatch.groupValues[2]
      if (digits == "0000") return KycFieldError.VEHICLE_NUMBER_FORMAT
      return null
    }

    val stdMatch = STANDARD_PLATE_REGEX.matchEntire(clean) ?: return KycFieldError.VEHICLE_NUMBER_FORMAT
    val stateCode = stdMatch.groupValues[1]
    val rtoCode = stdMatch.groupValues[2].toIntOrNull() ?: return KycFieldError.VEHICLE_NUMBER_FORMAT
    val plateDigits = stdMatch.groupValues[4]

    if (stateCode !in VALID_INDIAN_STATE_CODES) return KycFieldError.VEHICLE_STATE_INVALID
    if (rtoCode <= 0) return KycFieldError.VEHICLE_NUMBER_FORMAT
    if (plateDigits == "0000") return KycFieldError.VEHICLE_NUMBER_FORMAT
    return null
  }

  fun validateLicenseNumber(raw: String): KycFieldError? {
    val clean = normalizeLicenseNumber(raw)
    if (clean.isBlank()) return KycFieldError.LICENSE_NUMBER_FORMAT

    val match = DRIVING_LICENSE_REGEX.matchEntire(clean) ?: return KycFieldError.LICENSE_NUMBER_FORMAT
    val stateCode = match.groupValues[1]
    val rtoCode = match.groupValues[2].toIntOrNull() ?: return KycFieldError.LICENSE_NUMBER_FORMAT
    val year = match.groupValues[3].toIntOrNull() ?: return KycFieldError.LICENSE_YEAR_INVALID
    val serial = match.groupValues[4]

    if (stateCode !in VALID_INDIAN_STATE_CODES) return KycFieldError.LICENSE_STATE_INVALID
    if (rtoCode <= 0) return KycFieldError.LICENSE_NUMBER_FORMAT
    if (year !in MIN_DL_YEAR..MAX_DL_YEAR) return KycFieldError.LICENSE_YEAR_INVALID
    if (serial == "0000000" || REPEATED_CHAR_REGEX.matches(serial)) {
      return KycFieldError.LICENSE_NUMBER_FORMAT
    }
    return null
  }

  fun validateAllFields(
    driverName: String,
    villageName: String,
    vehicleType: VehicleType,
    vehicleNumber: String,
    licenseNumber: String,
  ): KycFieldValidationResult =
    KycFieldValidationResult(
      nameError = validateDriverName(driverName),
      villageError = validateVillageName(villageName),
      vehicleTypeError = validateVehicleType(vehicleType),
      vehicleNumberError = validateVehicleNumber(vehicleNumber),
      licenseNumberError = validateLicenseNumber(licenseNumber),
    )

  fun isValidJpegBase64Prefix(base64: String): Boolean {
    val trimmed = base64.trim()
    return trimmed.startsWith("/9j/") || trimmed.startsWith("data:image/jpeg;base64,/9j/")
  }
}
