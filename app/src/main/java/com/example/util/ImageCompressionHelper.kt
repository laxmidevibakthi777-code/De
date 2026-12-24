package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ImageCompressionHelper {
  private const val MAX_DIMENSION_PX = 640
  private const val JPEG_QUALITY = 72
  private const val MAX_BASE64_LENGTH = 180_000

  suspend fun encodeUriToBase64Jpeg(
    context: Context,
    uri: Uri,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        val resolver = context.applicationContext.contentResolver
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { input ->
          BitmapFactory.decodeStream(input, null, boundsOptions)
        }

        val sampleSize =
          calculateInSampleSize(
            width = boundsOptions.outWidth,
            height = boundsOptions.outHeight,
            reqSize = MAX_DIMENSION_PX,
          )
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap =
          resolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOptions)
          } ?: return@withContext Result.failure(IllegalStateException("Unable to decode selected photo"))

        val encoded = compressBitmapToBase64(bitmap)
        bitmap.recycle()
        encoded
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun encodeBitmapToBase64Jpeg(bitmap: Bitmap): Result<String> =
    withContext(Dispatchers.IO) {
      compressBitmapToBase64(bitmap)
    }

  fun decodeBase64ToBitmap(base64: String): Bitmap? {
    if (base64.isBlank()) return null
    return try {
      val clean = base64.substringAfter("base64,", base64)
      val bytes = Base64.decode(clean, Base64.DEFAULT)
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
      null
    }
  }

  private fun compressBitmapToBase64(source: Bitmap): Result<String> {
    val scaled = scaleDownIfNeeded(source, MAX_DIMENSION_PX)
    return try {
      var quality = JPEG_QUALITY
      var encoded = ""
      val output = ByteArrayOutputStream()
      while (quality >= 35) {
        output.reset()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
        encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        if (encoded.length <= MAX_BASE64_LENGTH) {
          return Result.success(encoded)
        }
        quality -= 12
      }
      if (encoded.length <= MAX_BASE64_LENGTH) {
        Result.success(encoded)
      } else {
        Result.failure(IllegalArgumentException("Photo is too large even after compression"))
      }
    } finally {
      if (scaled !== source) {
        scaled.recycle()
      }
    }
  }

  private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= maxDim && height <= maxDim) return bitmap
    val ratio = width.toFloat() / height.toFloat()
    val targetW: Int
    val targetH: Int
    if (width >= height) {
      targetW = maxDim
      targetH = (maxDim / ratio).toInt().coerceAtLeast(1)
    } else {
      targetH = maxDim
      targetW = (maxDim * ratio).toInt().coerceAtLeast(1)
    }
    return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
  }

  private fun calculateInSampleSize(width: Int, height: Int, reqSize: Int): Int {
    var inSampleSize = 1
    if (width > reqSize || height > reqSize) {
      val halfW = width / 2
      val halfH = height / 2
      while (halfW / inSampleSize >= reqSize && halfH / inSampleSize >= reqSize) {
        inSampleSize *= 2
      }
    }
    return inSampleSize
  }
}
