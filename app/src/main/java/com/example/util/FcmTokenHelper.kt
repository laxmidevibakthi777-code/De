package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.AuthRepository
import com.example.data.repository.RideRepository
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

object FcmTokenHelper {
  const val CHANNEL_ID_RIDES = "desiride_rides"
  private const val PREFS_NAME = "desiride_fcm_prefs"
  private const val KEY_VERIFIED_PHONE = "verified_phone_e164"

  fun rememberVerifiedPhone(context: Context, rawPhone: String) {
    val normalized = RideRepository.normalizeIndianPhoneE164(rawPhone)
    if (normalized.isBlank()) return
    context
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_VERIFIED_PHONE, normalized)
      .apply()
  }

  fun getCachedVerifiedPhone(context: Context): String =
    context
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getString(KEY_VERIFIED_PHONE, "")
      .orEmpty()

  fun clearCachedVerifiedPhone(context: Context) {
    context
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .remove(KEY_VERIFIED_PHONE)
      .apply()
  }

  suspend fun syncCurrentFcmToken(
    context: Context,
    rawPhone: String,
    authRepository: AuthRepository = AuthRepository(context),
  ) {
    val normalizedPhone = RideRepository.normalizeIndianPhoneE164(rawPhone)
    if (normalizedPhone.isBlank()) return
    rememberVerifiedPhone(context, normalizedPhone)
    runCatching {
      @Suppress("DEPRECATION")
      val token = FirebaseMessaging.getInstance().token.await()
      if (token.isNotBlank()) {
        authRepository.saveFcmToken(normalizedPhone, token)
      }
    }
  }

  suspend fun pushTokenForCachedUser(context: Context, token: String) {
    val cachedPhone = getCachedVerifiedPhone(context)
    if (cachedPhone.isBlank() || token.isBlank()) return
    runCatching {
      AuthRepository(context).saveFcmToken(cachedPhone, token)
    }
  }

  fun ensureRideChannel(context: Context) {
    RideNotificationCenter.ensureAllChannels(context)
  }

  fun showLocalRideNotification(
    context: Context,
    notificationId: Int,
    title: String,
    body: String,
    category: RideNotificationCategory = RideNotificationCategory.TRIP_UPDATE,
  ) {
    RideNotificationCenter.dispatch(
      context = context,
      event =
        RideNotificationEvent(
          id = notificationId,
          dedupKey = "fcm_$notificationId",
          category = category,
          title = title,
          body = body,
        ),
    )
  }
}
