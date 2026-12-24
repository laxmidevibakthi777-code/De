package com.example.util

import java.security.MessageDigest

/**
 * Hashes and verifies 4-digit ride-start boarding PINs so plaintext PINs are never stored
 * on the driver-readable ride manifest or shown in the driver UI.
 */
object BoardingPinSecurity {
  private val HEX_64_REGEX = Regex("^[a-f0-9]{64}$")

  fun hashPin(bookingId: String, rawPin: String): String {
    val cleanPin = rawPin.trim()
    val payload = "${bookingId.trim()}|$cleanPin".toByteArray(Charsets.UTF_8)
    val digest = MessageDigest.getInstance("SHA-256").digest(payload)
    return digest.joinToString("") { byte -> "%02x".format(byte) }
  }

  fun isValidHash(candidate: String): Boolean = HEX_64_REGEX.matches(candidate.trim())

  /**
   * Verifies [enteredPin] against [boardingPinHash] (preferred). Falls back to
   * [legacyPlaintextPin] only when verifying an older in-flight booking created before hashing.
   */
  fun verifyPin(
    bookingId: String,
    enteredPin: String,
    boardingPinHash: String,
    legacyPlaintextPin: String = "",
  ): Boolean {
    val cleanPin = enteredPin.trim()
    if (cleanPin.length != 4 || !cleanPin.all { it.isDigit() }) return false
    val cleanHash = boardingPinHash.trim().lowercase()
    if (cleanHash.isNotBlank()) {
      if (!isValidHash(cleanHash)) return false
      val computed = hashPin(bookingId, cleanPin)
      return MessageDigest.isEqual(
        computed.toByteArray(Charsets.UTF_8),
        cleanHash.toByteArray(Charsets.UTF_8),
      )
    }
    val legacy = legacyPlaintextPin.trim()
    return legacy.length == 4 &&
      MessageDigest.isEqual(
        cleanPin.toByteArray(Charsets.UTF_8),
        legacy.toByteArray(Charsets.UTF_8),
      )
  }
}
