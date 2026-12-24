package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.util.Locale

object QrCodeGenerator {

  fun generateQrBitmap(payload: String, sizePx: Int = 512): Bitmap? {
    val clean = payload.trim()
    if (clean.isBlank() || sizePx <= 0) return null
    return runCatching {
      val hints =
        mapOf(
          EncodeHintType.CHARACTER_SET to "UTF-8",
          EncodeHintType.MARGIN to 1,
        )
      val bitMatrix = QRCodeWriter().encode(clean, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
      val width = bitMatrix.width
      val height = bitMatrix.height
      val pixels = IntArray(width * height)
      for (y in 0 until height) {
        val offset = y * width
        for (x in 0 until width) {
          pixels[offset + x] = if (bitMatrix[x, y]) Color.BLACK else Color.WHITE
        }
      }
      Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, width, 0, 0, width, height)
      }
    }.getOrNull()
  }
}

object UpiPaymentHelper {

  private val VPA_REGEX = Regex("^[a-zA-Z0-9._-]{2,}@[a-zA-Z0-9._-]{2,}$")

  fun resolveDriverVpa(driverPhone: String, customVpa: String?): String {
    val trimmedCustom = customVpa?.trim().orEmpty()
    if (VPA_REGEX.matches(trimmedCustom)) {
      return trimmedCustom
    }
    val digits = driverPhone.filter { it.isDigit() }
    val tenDigits = if (digits.length >= 10) digits.takeLast(10) else ""
    return if (tenDigits.length == 10) "$tenDigits@upi" else "desiride.driver@upi"
  }

  fun buildUpiUri(
    driverPhone: String,
    driverName: String,
    amount: Int,
    customVpa: String? = null,
    note: String = "Desiride Fare",
  ): Uri {
    val vpa = resolveDriverVpa(driverPhone, customVpa)
    val safeName = driverName.trim().ifBlank { "Desiride Driver" }
    val formattedAmount = String.format(Locale.US, "%.2f", amount.coerceAtLeast(1).toDouble())
    return Uri.Builder()
      .scheme("upi")
      .authority("pay")
      .appendQueryParameter("pa", vpa)
      .appendQueryParameter("pn", safeName)
      .appendQueryParameter("am", formattedAmount)
      .appendQueryParameter("cu", "INR")
      .appendQueryParameter("tn", note.ifBlank { "Desiride Fare" })
      .build()
  }

  fun generateUpiQrBitmap(
    driverPhone: String,
    driverName: String,
    amount: Int,
    customVpa: String? = null,
    sizePx: Int = 512,
  ): Bitmap? {
    val uri = buildUpiUri(driverPhone, driverName, amount, customVpa)
    return QrCodeGenerator.generateQrBitmap(uri.toString(), sizePx)
  }

  fun launchUpiPayment(
    context: Context,
    driverPhone: String,
    driverName: String,
    amount: Int,
    customVpa: String? = null,
    onFallback: (String) -> Unit = {},
  ) {
    val vpa = resolveDriverVpa(driverPhone, customVpa)
    val uri = buildUpiUri(driverPhone, driverName, amount, customVpa)
    val intent =
      Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    try {
      context.startActivity(intent)
    } catch (_: Exception) {
      copyToClipboard(context, "Driver UPI ID", vpa)
      onFallback(vpa)
    }
  }

  fun copyToClipboard(context: Context, label: String, text: String): Boolean {
    return runCatching {
      val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
      if (clipboard != null) {
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        true
      } else {
        false
      }
    }.getOrDefault(false)
  }
}
