package com.example.util

import android.util.Log
import com.example.BuildConfig
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import okhttp3.ResponseBody

object SecureRandomIds {
  private val secureRandom = SecureRandom()

  fun generateBoardingPin(): String = (1000 + secureRandom.nextInt(9000)).toString()

  fun generateSuffix(): Int = 1000 + secureRandom.nextInt(9000)

  fun generateTokenHex(byteLength: Int = 8): String {
    val bytes = ByteArray(byteLength.coerceIn(4, 32))
    secureRandom.nextBytes(bytes)
    return bytes.joinToString("") { b -> "%02x".format(b) }
  }

  fun generateRideId(): String = "ride_${System.currentTimeMillis()}_${generateTokenHex(4)}"

  fun generateBookingId(): String = "bkg_${System.currentTimeMillis()}_${generateTokenHex(4)}"

  fun generateRequestId(): String = "req_${System.currentTimeMillis()}_${generateTokenHex(4)}"

  fun generateConsentId(): String = "cns_${System.currentTimeMillis()}_${generateTokenHex(6)}"

  fun generateComplaintId(): String = "cmp_${System.currentTimeMillis()}_${generateTokenHex(4)}"
}

/**
 * PBKDF2-HMAC-SHA256 helper for slow, salted local credential hashing.
 */
object Pbkdf2Hasher {
  const val PREFIX = "pbkdf2"
  const val DEFAULT_ITERATIONS = 120_000
  const val SALT_BYTES = 16
  const val KEY_BITS = 256

  private val secureRandom = SecureRandom()

  fun hash(secret: String, contextBinding: String, iterations: Int = DEFAULT_ITERATIONS): String {
    val salt = ByteArray(SALT_BYTES)
    secureRandom.nextBytes(salt)
    val derived = derive(secret, contextBinding, salt, iterations)
    return "$PREFIX$$iterations$${salt.toHex()}$${derived.toHex()}"
  }

  fun verify(secret: String, contextBinding: String, encodedHash: String): Boolean {
    val parts = encodedHash.split('$')
    if (parts.size != 4 || parts[0] != PREFIX) return false
    val iterations = parts[1].toIntOrNull() ?: return false
    if (iterations < 10_000 || iterations > 1_000_000) return false
    val salt = parts[2].hexToBytesOrNull() ?: return false
    val expected = parts[3].hexToBytesOrNull() ?: return false
    val actual = derive(secret, contextBinding, salt, iterations)
    return java.security.MessageDigest.isEqual(actual, expected)
  }

  private fun derive(
    secret: String,
    contextBinding: String,
    salt: ByteArray,
    iterations: Int,
  ): ByteArray {
    val boundChars = "${contextBinding}|${secret.trim()}".toCharArray()
    val spec = PBEKeySpec(boundChars, salt, iterations, KEY_BITS)
    return try {
      SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
      boundChars.fill('\u0000')
    }
  }

  private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

  private fun String.hexToBytesOrNull(): ByteArray? {
    if (isEmpty() || length % 2 != 0) return null
    return try {
      ByteArray(length / 2) { i ->
        substring(i * 2, i * 2 + 2).toInt(16).toByte()
      }
    } catch (_: NumberFormatException) {
      null
    }
  }
}

/**
 * Exponential-backoff lockout calculator for 4-digit PIN entry (app unlock & boarding PIN).
 */
data class PinLockoutState(
  val failedAttempts: Int = 0,
  val lockoutUntilMs: Long = 0L,
) {
  fun isLockedOut(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs < lockoutUntilMs

  fun remainingLockoutSeconds(nowMs: Long = System.currentTimeMillis()): Int {
    val remainingMs = (lockoutUntilMs - nowMs).coerceAtLeast(0L)
    return if (remainingMs == 0L) 0 else ((remainingMs + 999L) / 1000L).toInt()
  }

  fun registerFailure(nowMs: Long = System.currentTimeMillis()): PinLockoutState {
    val nextAttempts = failedAttempts + 1
    val cooldownMs =
      when {
        nextAttempts < MAX_ATTEMPTS_BEFORE_LOCK -> 0L
        nextAttempts == MAX_ATTEMPTS_BEFORE_LOCK -> FIRST_LOCKOUT_MS
        nextAttempts == MAX_ATTEMPTS_BEFORE_LOCK + 1 -> SECOND_LOCKOUT_MS
        else -> MAX_LOCKOUT_MS
      }
    return PinLockoutState(
      failedAttempts = nextAttempts,
      lockoutUntilMs = if (cooldownMs > 0L) nowMs + cooldownMs else 0L,
    )
  }

  companion object {
    const val MAX_ATTEMPTS_BEFORE_LOCK = 5
    const val FIRST_LOCKOUT_MS = 30_000L
    const val SECOND_LOCKOUT_MS = 120_000L
    const val MAX_LOCKOUT_MS = 300_000L
  }
}

/**
 * Release-safe logger: suppresses verbose exception/PII logs outside debug builds.
 */
object SafeLogger {
  fun w(tag: String, message: String, throwable: Throwable? = null) {
    if (!BuildConfig.DEBUG) return
    if (throwable != null) Log.w(tag, message, throwable) else Log.w(tag, message)
  }

  fun e(tag: String, message: String, throwable: Throwable? = null) {
    if (!BuildConfig.DEBUG) return
    if (throwable != null) Log.e(tag, message, throwable) else Log.e(tag, message)
  }

  /** Strips phone numbers (+91...) and email addresses from paths/messages before logging. */
  fun redactPii(input: String?): String {
    if (input.isNullOrBlank()) return ""
    return input
      .replace(Regex("\\+[0-9]{10,15}"), "[REDACTED_PHONE]")
      .replace(Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}"), "[REDACTED_EMAIL]")
  }
}

object SafeUriHelper {
  const val DEFAULT_MAX_HTTP_BYTES = 1_048_576 // 1 MB

  /** Keeps only an optional leading '+' and ASCII digits for safe `tel:` URIs. */
  fun sanitizePhoneForDial(raw: String): String {
    val trimmed =
      raw
        .trim()
        .substringBefore(';')
        .substringBefore(',')
        .substringBefore('#')
        .substringBefore('*')
    val hasPlus = trimmed.startsWith("+")
    val digits = trimmed.filter { it in '0'..'9' }.take(15)
    if (digits.isEmpty()) return ""
    return if (hasPlus) "+$digits" else digits
  }

  /** Reads an OkHttp response body up to [maxBytes] to guard against oversized responses. */
  fun readBoundedString(body: ResponseBody?, maxBytes: Int = DEFAULT_MAX_HTTP_BYTES): String {
    if (body == null) return ""
    val stream = body.byteStream()
    val buffer = ByteArray(8192)
    val out = ByteArrayOutputStream()
    var total = 0
    stream.use { input ->
      while (true) {
        val read = input.read(buffer)
        if (read == -1) break
        total += read
        if (total > maxBytes) {
          throw IllegalStateException("HTTP response exceeded maximum allowed size ($maxBytes bytes).")
        }
        out.write(buffer, 0, read)
      }
    }
    return out.toString(Charsets.UTF_8.name())
  }
}
