package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.Base64
import com.example.domain.KycValidationRules
import com.example.ui.viewmodel.KycPhotoSlot
import java.security.MessageDigest
import kotlin.math.sqrt

enum class KycPhotoIssue {
  INVALID_FORMAT,
  TOO_SMALL_FILE,
  TOO_LOW_RESOLUTION,
  BAD_ASPECT_RATIO,
  TOO_DARK,
  TOO_BRIGHT,
  BLANK_OR_FLAT,
  TOO_BLURRY,
  DUPLICATE_PHOTO,
}

data class KycPhotoQualityResult(
  val isValid: Boolean,
  val issue: KycPhotoIssue? = null,
  val sha256Hash: String = "",
  val widthPx: Int = 0,
  val heightPx: Int = 0,
  val sharpnessScore: Double = 0.0,
  val avgBrightness: Double = 0.0,
  val contrastStdDev: Double = 0.0,
)

object KycPhotoValidator {
  private const val ANALYSIS_GRID = 48
  private const val MIN_BRIGHTNESS = 28.0
  private const val MAX_BRIGHTNESS = 238.0
  private const val MIN_CONTRAST_STD_DEV = 16.0
  private const val MIN_LAPLACIAN_VARIANCE = 35.0

  fun validateBase64Photo(
    slot: KycPhotoSlot,
    base64: String,
    otherSlotHashes: Set<String> = emptySet(),
  ): KycPhotoQualityResult {
    val trimmed = base64.trim()
    if (trimmed.isBlank() || !KycValidationRules.isValidJpegBase64Prefix(trimmed)) {
      return KycPhotoQualityResult(isValid = false, issue = KycPhotoIssue.INVALID_FORMAT)
    }

    val cleanPayload = trimmed.substringAfter("base64,", trimmed)
    if (cleanPayload.length < KycValidationRules.MIN_PHOTO_BASE64_LENGTH ||
      trimmed.length > KycValidationRules.MAX_PHOTO_BASE64_LENGTH
    ) {
      return KycPhotoQualityResult(isValid = false, issue = KycPhotoIssue.TOO_SMALL_FILE)
    }

    val bytes = try {
      Base64.decode(cleanPayload, Base64.DEFAULT)
    } catch (_: IllegalArgumentException) {
      return KycPhotoQualityResult(isValid = false, issue = KycPhotoIssue.INVALID_FORMAT)
    }

    val hash = sha256Hex(bytes)
    if (hash in otherSlotHashes) {
      return KycPhotoQualityResult(
        isValid = false,
        issue = KycPhotoIssue.DUPLICATE_PHOTO,
        sha256Hash = hash,
      )
    }

    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
      ?: return KycPhotoQualityResult(isValid = false, issue = KycPhotoIssue.INVALID_FORMAT)

    return try {
      validateBitmapQuality(slot = slot, bitmap = bitmap, hash = hash)
    } finally {
      bitmap.recycle()
    }
  }

  fun validateBitmap(
    slot: KycPhotoSlot,
    bitmap: Bitmap,
    encodedBase64: String,
    otherSlotHashes: Set<String> = emptySet(),
  ): KycPhotoQualityResult {
    if (!KycValidationRules.isValidJpegBase64Prefix(encodedBase64)) {
      return KycPhotoQualityResult(isValid = false, issue = KycPhotoIssue.INVALID_FORMAT)
    }
    val cleanPayload = encodedBase64.trim().substringAfter("base64,", encodedBase64.trim())
    if (cleanPayload.length < KycValidationRules.MIN_PHOTO_BASE64_LENGTH) {
      return KycPhotoQualityResult(isValid = false, issue = KycPhotoIssue.TOO_SMALL_FILE)
    }
    val bytes = try {
      Base64.decode(cleanPayload, Base64.DEFAULT)
    } catch (_: IllegalArgumentException) {
      return KycPhotoQualityResult(isValid = false, issue = KycPhotoIssue.INVALID_FORMAT)
    }
    val hash = sha256Hex(bytes)
    if (hash in otherSlotHashes) {
      return KycPhotoQualityResult(
        isValid = false,
        issue = KycPhotoIssue.DUPLICATE_PHOTO,
        sha256Hash = hash,
      )
    }
    return validateBitmapQuality(slot = slot, bitmap = bitmap, hash = hash)
  }

  private fun validateBitmapQuality(
    slot: KycPhotoSlot,
    bitmap: Bitmap,
    hash: String,
  ): KycPhotoQualityResult {
    val w = bitmap.width
    val h = bitmap.height
    val (minW, minH) = when (slot) {
      KycPhotoSlot.SELFIE -> 220 to 220
      KycPhotoSlot.VEHICLE_PLATE -> 260 to 160
      KycPhotoSlot.ID_CARD -> 260 to 160
    }
    if (w < minW || h < minH) {
      return KycPhotoQualityResult(
        isValid = false,
        issue = KycPhotoIssue.TOO_LOW_RESOLUTION,
        sha256Hash = hash,
        widthPx = w,
        heightPx = h,
      )
    }

    val aspectRatio = w.toDouble() / h.toDouble()
    val (minRatio, maxRatio) = when (slot) {
      KycPhotoSlot.SELFIE -> 0.50 to 1.85
      KycPhotoSlot.VEHICLE_PLATE -> 0.55 to 3.00
      KycPhotoSlot.ID_CARD -> 0.55 to 2.60
    }
    if (aspectRatio < minRatio || aspectRatio > maxRatio) {
      return KycPhotoQualityResult(
        isValid = false,
        issue = KycPhotoIssue.BAD_ASPECT_RATIO,
        sha256Hash = hash,
        widthPx = w,
        heightPx = h,
      )
    }

    val grid = Bitmap.createScaledBitmap(bitmap, ANALYSIS_GRID, ANALYSIS_GRID, true)
    return try {
      val pixels = IntArray(ANALYSIS_GRID * ANALYSIS_GRID)
      grid.getPixels(pixels, 0, ANALYSIS_GRID, 0, 0, ANALYSIS_GRID, ANALYSIS_GRID)

      val luma = DoubleArray(pixels.size)
      var sum = 0.0
      for (i in pixels.indices) {
        val px = pixels[i]
        val r = Color.red(px)
        val g = Color.green(px)
        val b = Color.blue(px)
        val y = 0.299 * r + 0.587 * g + 0.114 * b
        luma[i] = y
        sum += y
      }
      val avg = sum / luma.size

      var sqDiffSum = 0.0
      for (y in luma) {
        val d = y - avg
        sqDiffSum += d * d
      }
      val stdDev = sqrt(sqDiffSum / luma.size)

      // 3x3 discrete Laplacian variance across interior pixels measures edge sharpness / blur
      var lapSum = 0.0
      var lapSqSum = 0.0
      var lapCount = 0
      for (row in 1 until ANALYSIS_GRID - 1) {
        for (col in 1 until ANALYSIS_GRID - 1) {
          val idx = row * ANALYSIS_GRID + col
          val lap =
            luma[idx - ANALYSIS_GRID] +
              luma[idx + ANALYSIS_GRID] +
              luma[idx - 1] +
              luma[idx + 1] -
              4.0 * luma[idx]
          lapSum += lap
          lapSqSum += lap * lap
          lapCount++
        }
      }
      val lapMean = if (lapCount > 0) lapSum / lapCount else 0.0
      val lapVar = if (lapCount > 0) (lapSqSum / lapCount) - (lapMean * lapMean) else 0.0

      val issue = when {
        avg < MIN_BRIGHTNESS -> KycPhotoIssue.TOO_DARK
        avg > MAX_BRIGHTNESS -> KycPhotoIssue.TOO_BRIGHT
        stdDev < MIN_CONTRAST_STD_DEV -> KycPhotoIssue.BLANK_OR_FLAT
        lapVar < MIN_LAPLACIAN_VARIANCE -> KycPhotoIssue.TOO_BLURRY
        else -> null
      }

      KycPhotoQualityResult(
        isValid = issue == null,
        issue = issue,
        sha256Hash = hash,
        widthPx = w,
        heightPx = h,
        sharpnessScore = lapVar,
        avgBrightness = avg,
        contrastStdDev = stdDev,
      )
    } finally {
      if (grid !== bitmap) {
        grid.recycle()
      }
    }
  }

  fun computeHash(base64: String): String {
    val clean = base64.trim().substringAfter("base64,", base64.trim())
    if (clean.isBlank()) return ""
    return try {
      sha256Hex(Base64.decode(clean, Base64.DEFAULT))
    } catch (_: IllegalArgumentException) {
      ""
    }
  }

  private fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
  }
}
