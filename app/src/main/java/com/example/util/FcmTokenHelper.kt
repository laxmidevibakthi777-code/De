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
import com.example.data.repository.UserProfileGateway
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

object FcmTokenHelper {
  const val CHANNEL_ID_RIDES = "desiride_rides"
  private const val PREFS_NAME = "desiride_fcm_prefs"
  private const val KEY_VERIFIED_PHONE = "verified_phone_e164"
  private const val KEY_LAST_SYNCED_PHONE = "last_synced_fcm_phone"
  private const val KEY_LAST_SYNCED_TOKEN = "last_synced_fcm_token"
  private const val KEY_LAST_SYNCED_AT_MS = "last_synced_fcm_at_ms"
  private const val TOKEN_RESYNC_TTL_MS = 7L * 24L * 60L * 60L * 1000L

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
      .remove(KEY_LAST_SYNCED_PHONE)
      .remove(KEY_LAST_SYNCED_TOKEN)
      .remove(KEY_LAST_SYNCED_AT_MS)
      .apply()
  }

  internal suspend fun syncTokenIfChanged(
    context: Context,
    normalizedPhone: String,
    token: String,
    authRepository: UserProfileGateway,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean {
    if (normalizedPhone.isBlank() || token.isBlank()) return false
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val lastPhone = prefs.getString(KEY_LAST_SYNCED_PHONE, "").orEmpty()
    val lastToken = prefs.getString(KEY_LAST_SYNCED_TOKEN, "").orEmpty()
    val lastSyncedAt = prefs.getLong(KEY_LAST_SYNCED_AT_MS, 0L)
    val isFreshMatch =
      lastPhone == normalizedPhone &&
        lastToken == token &&
        lastSyncedAt > 0L &&
        (nowMs - lastSyncedAt) < TOKEN_RESYNC_TTL_MS
    if (isFreshMatch) return false

    val result = authRepository.saveFcmToken(normalizedPhone, token)
    if (result.isSuccess) {
      prefs.edit()
        .putString(KEY_LAST_SYNCED_PHONE, normalizedPhone)
        .putString(KEY_LAST_SYNCED_TOKEN, token)
        .putLong(KEY_LAST_SYNCED_AT_MS, nowMs)
        .apply()
      return true
    }
    return false
  }

  suspend fun syncCurrentFcmToken(
    context: Context,
    rawPhone: String,
    authRepository: UserProfileGateway = AuthRepository(context),
  ) {
    val normalizedPhone = RideRepository.normalizeIndianPhoneE164(rawPhone)
    if (normalizedPhone.isBlank()) return
    rememberVerifiedPhone(context, normalizedPhone)
    runCatching {
      @Suppress("DEPRECATION")
      val token = FirebaseMessaging.getInstance().token.await()
      if (token.isNotBlank()) {
        syncTokenIfChanged(context, normalizedPhone, token, authRepository)
      }
    }
  }

  suspend fun pushTokenForCachedUser(
    context: Context,
    token: String,
    authRepository: UserProfileGateway = AuthRepository(context),
  ) {
    val cachedPhone = getCachedVerifiedPhone(context)
    if (cachedPhone.isBlank() || token.isBlank()) return
    runCatching {
      syncTokenIfChanged(context, cachedPhone, token, authRepository)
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
