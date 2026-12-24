package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.NotificationPrefs
import com.example.data.model.BookingStatus
import com.example.data.model.RideBookingDoc
import com.example.data.model.UserBookingDoc
import com.example.data.repository.DriverKycApplicationDoc
import kotlin.math.abs

enum class RideNotificationCategory(
  val channelId: String,
  val channelNameEn: String,
  val channelNameHi: String,
  val description: String,
  val vibrationPattern: LongArray,
  val ringtoneType: Int,
  val fallbackRingtoneType: Int,
) {
  NEW_BOOKING(
    channelId = "desiride_bookings_v2",
    channelNameEn = "New Seat Bookings",
    channelNameHi = "नई सीट बुकिंग",
    description = "Incoming passenger booking requests for drivers",
    vibrationPattern = longArrayOf(0, 350, 150, 350),
    ringtoneType = RingtoneManager.TYPE_RINGTONE,
    fallbackRingtoneType = RingtoneManager.TYPE_NOTIFICATION,
  ),
  BOOKING_ACCEPTED(
    channelId = "desiride_accepted_v2",
    channelNameEn = "Driver Confirmations",
    channelNameHi = "ड्राइवर स्वीकृति",
    description = "When a driver accepts your seat and boarding status updates",
    vibrationPattern = longArrayOf(0, 180, 100, 300),
    ringtoneType = RingtoneManager.TYPE_NOTIFICATION,
    fallbackRingtoneType = RingtoneManager.TYPE_NOTIFICATION,
  ),
  TRIP_UPDATE(
    channelId = "desiride_trip_updates_v2",
    channelNameEn = "Trip & KYC Updates",
    channelNameHi = "यात्रा और KYC अपडेट",
    description = "Boarding confirmed, trip completion, and KYC approval updates",
    vibrationPattern = longArrayOf(0, 220),
    ringtoneType = RingtoneManager.TYPE_NOTIFICATION,
    fallbackRingtoneType = RingtoneManager.TYPE_NOTIFICATION,
  ),
  URGENT_ALERT(
    channelId = "desiride_urgent_v2",
    channelNameEn = "Cancellations & Urgent Alerts",
    channelNameHi = "रद्दीकरण और जरूरी अलर्ट",
    description = "Cancelled seats, declined requests, KYC rejections, and pending admin reviews",
    vibrationPattern = longArrayOf(0, 300, 120, 300, 120, 300),
    ringtoneType = RingtoneManager.TYPE_ALARM,
    fallbackRingtoneType = RingtoneManager.TYPE_NOTIFICATION,
  ),
}

data class RideNotificationEvent(
  val id: Int,
  val dedupKey: String,
  val category: RideNotificationCategory,
  val title: String,
  val body: String,
  val snackbarMessage: String = body,
)

class NotificationDiffTracker {
  private var driverRideId: String? = null
  private var driverBaselineReady: Boolean = false
  private var driverStatuses: Map<String, BookingStatus> = emptyMap()

  private var riderBaselineReady: Boolean = false
  private var riderStatuses: Map<String, BookingStatus> = emptyMap()

  private var myKycBaselineReady: Boolean = false
  private var lastMyKycStatus: String? = null
  private var lastMyKycPhone: String? = null

  private var adminKycBaselineReady: Boolean = false
  private var adminPendingPhones: Set<String> = emptySet()

  private val emittedKeys = mutableSetOf<String>()

  fun reset() {
    driverRideId = null
    driverBaselineReady = false
    driverStatuses = emptyMap()
    riderBaselineReady = false
    riderStatuses = emptyMap()
    myKycBaselineReady = false
    lastMyKycStatus = null
    lastMyKycPhone = null
    adminKycBaselineReady = false
    adminPendingPhones = emptySet()
    emittedKeys.clear()
  }

  fun onDriverBookingsSnapshot(
    activeRideId: String?,
    bookings: List<RideBookingDoc>,
    isHindi: Boolean,
  ): List<RideNotificationEvent> {
    if (activeRideId.isNullOrBlank()) {
      driverRideId = null
      driverBaselineReady = false
      driverStatuses = emptyMap()
      return emptyList()
    }

    if (driverRideId != activeRideId) {
      driverRideId = activeRideId
      driverStatuses = bookings.associate { it.bookingId to it.resolvedStatus() }
      driverBaselineReady = true
      return emptyList()
    }

    if (!driverBaselineReady) {
      driverStatuses = bookings.associate { it.bookingId to it.resolvedStatus() }
      driverBaselineReady = true
      return emptyList()
    }

    val events = mutableListOf<RideNotificationEvent>()
    val currentMap = bookings.associate { it.bookingId to it.resolvedStatus() }

    bookings.forEach { booking ->
      val prevStatus = driverStatuses[booking.bookingId]
      val newStatus = booking.resolvedStatus()
      val passenger = booking.passengerName.ifBlank { if (isHindi) "यात्री" else "Passenger" }

      if (prevStatus == null && newStatus == BookingStatus.CONFIRMED) {
        val key = "drv_new_${booking.bookingId}"
        if (emittedKeys.add(key)) {
          val seats = booking.seatsBooked
          val title = if (isHindi) "नई सीट बुकिंग!" else "New Seat Booking!"
          val body =
            if (isHindi) {
              "$passenger ने $seats सीट बुक की है। स्वीकार करने के लिए टैप करें।"
            } else {
              "$passenger requested $seats seat${if (seats == 1) "" else "s"}. Tap to accept."
            }
          events.add(
            RideNotificationEvent(
              id = stableId(key),
              dedupKey = key,
              category = RideNotificationCategory.NEW_BOOKING,
              title = title,
              body = body,
              snackbarMessage = "$title $body",
            )
          )
        }
      } else if (prevStatus != null && prevStatus != newStatus && newStatus == BookingStatus.CANCELLED) {
        val key = "drv_cancel_${booking.bookingId}"
        if (emittedKeys.add(key)) {
          val title = if (isHindi) "बुकिंग रद्द हुई" else "Booking Cancelled"
          val body =
            if (isHindi) {
              "$passenger ने अपनी सीट बुकिंग रद्द कर दी। सीट वापस उपलब्ध है।"
            } else {
              "$passenger cancelled their seat booking. Seats are restored."
            }
          events.add(
            RideNotificationEvent(
              id = stableId(key),
              dedupKey = key,
              category = RideNotificationCategory.URGENT_ALERT,
              title = title,
              body = body,
              snackbarMessage = "$title: $passenger",
            )
          )
        }
      }
    }

    driverStatuses = currentMap
    return events
  }

  fun onRiderBookingsSnapshot(
    bookings: List<UserBookingDoc>,
    isHindi: Boolean,
  ): List<RideNotificationEvent> {
    if (!riderBaselineReady) {
      riderStatuses = bookings.associate { it.bookingId to it.resolvedStatus() }
      riderBaselineReady = true
      return emptyList()
    }

    val events = mutableListOf<RideNotificationEvent>()
    val currentMap = bookings.associate { it.bookingId to it.resolvedStatus() }

    bookings.forEach { booking ->
      val prevStatus = riderStatuses[booking.bookingId]
      val newStatus = booking.resolvedStatus()
      if (prevStatus == null || prevStatus == newStatus) return@forEach

      val driverName = booking.driverName.ifBlank { if (isHindi) "ड्राइवर" else "Driver" }
      val route =
        listOf(booking.fromName, booking.toName)
          .filter { it.isNotBlank() }
          .joinToString(" → ")
      val routeSuffix = if (route.isNotBlank()) " ($route)" else ""

      val key = "rider_${booking.bookingId}_${newStatus.value}"
      val event =
        when (newStatus) {
          BookingStatus.ACCEPTED -> {
            val title = if (isHindi) "ड्राइवर ने सवारी स्वीकार की!" else "Driver Accepted Your Ride!"
            val body =
              if (isHindi) {
                "$driverName तैयार हैं$routeSuffix। बैठते समय PIN ${booking.boardingPin} बताएं।"
              } else {
                "$driverName accepted your seat$routeSuffix. Share PIN ${booking.boardingPin} when boarding."
              }
            RideNotificationEvent(
              id = stableId(key),
              dedupKey = key,
              category = RideNotificationCategory.BOOKING_ACCEPTED,
              title = title,
              body = body,
              snackbarMessage = title,
            )
          }

          BookingStatus.ONBOARD -> {
            val title = if (isHindi) "बोर्डिंग सत्यापित" else "Boarding Verified"
            val body =
              if (isHindi) {
                "आप $driverName की गाड़ी में सवार हैं। सुरक्षित यात्रा!"
              } else {
                "You are onboard with $driverName. Have a safe trip!"
              }
            RideNotificationEvent(
              id = stableId(key),
              dedupKey = key,
              category = RideNotificationCategory.TRIP_UPDATE,
              title = title,
              body = body,
              snackbarMessage = title,
            )
          }

          BookingStatus.COMPLETED -> {
            val title = if (isHindi) "यात्रा पूरी हुई" else "Trip Completed"
            val body =
              if (isHindi) {
                "आपकी यात्रा पूरी हो गई$routeSuffix। देसीराइड चुनने के लिए धन्यवाद!"
              } else {
                "Your trip is complete$routeSuffix. Total cash/UPI fare: ₹${booking.totalFare}."
              }
            RideNotificationEvent(
              id = stableId(key),
              dedupKey = key,
              category = RideNotificationCategory.TRIP_UPDATE,
              title = title,
              body = body,
              snackbarMessage = title,
            )
          }

          BookingStatus.CANCELLED -> {
            val title = if (isHindi) "बुकिंग रद्द हो गई" else "Booking Cancelled"
            val body =
              if (isHindi) {
                "$driverName की यह सवारी रद्द हो गई$routeSuffix। कृपया दूसरी सवारी देखें।"
              } else {
                "Your booking with $driverName was cancelled$routeSuffix."
              }
            RideNotificationEvent(
              id = stableId(key),
              dedupKey = key,
              category = RideNotificationCategory.URGENT_ALERT,
              title = title,
              body = body,
              snackbarMessage = title,
            )
          }

          BookingStatus.CONFIRMED -> null
        }

      if (event != null && emittedKeys.add(key)) {
        events.add(event)
      }
    }

    riderStatuses = currentMap
    return events
  }

  fun onMyKycSnapshot(
    application: DriverKycApplicationDoc?,
    isHindi: Boolean,
  ): List<RideNotificationEvent> {
    if (application == null) {
      myKycBaselineReady = false
      lastMyKycStatus = null
      lastMyKycPhone = null
      return emptyList()
    }

    val status = application.status.lowercase()
    val phone = application.verifiedPhoneNumber

    if (!myKycBaselineReady || lastMyKycPhone != phone) {
      myKycBaselineReady = true
      lastMyKycPhone = phone
      lastMyKycStatus = status
      return emptyList()
    }

    if (lastMyKycStatus == status) return emptyList()
    lastMyKycStatus = status

    val key = "kyc_${phone}_$status"
    if (!emittedKeys.add(key)) return emptyList()

    return when (status) {
      "approved" ->
        listOf(
          RideNotificationEvent(
            id = stableId(key),
            dedupKey = key,
            category = RideNotificationCategory.TRIP_UPDATE,
            title = if (isHindi) "ड्राइवर KYC मंजूर!" else "Driver KYC Approved!",
            body =
              if (isHindi) {
                "बधाई हो! अब आप सवारी पोस्ट कर सकते हैं और बुकिंग स्वीकार कर सकते हैं।"
              } else {
                "Congratulations! You can now post rides and accept passengers."
              },
          )
        )

      "rejected" -> {
        val reason =
          application.rejectionReason.orEmpty().ifBlank {
            if (isHindi) "कृपया दस्तावेज़ दोबारा अपलोड करें।" else "Please re-submit clear documents."
          }
        listOf(
          RideNotificationEvent(
            id = stableId(key),
            dedupKey = key,
            category = RideNotificationCategory.URGENT_ALERT,
            title = if (isHindi) "ड्राइवर KYC अस्वीकृत" else "Driver KYC Rejected",
            body = reason,
          )
        )
      }

      else -> emptyList()
    }
  }

  fun onAdminApplicationsSnapshot(
    applications: List<DriverKycApplicationDoc>,
    isHindi: Boolean,
  ): List<RideNotificationEvent> {
    val currentPending =
      applications
        .filter { it.status.equals("pending", ignoreCase = true) }
        .map { it.verifiedPhoneNumber }
        .toSet()

    if (!adminKycBaselineReady) {
      adminPendingPhones = currentPending
      adminKycBaselineReady = true
      return emptyList()
    }

    val events = mutableListOf<RideNotificationEvent>()
    val newPending = currentPending - adminPendingPhones
    newPending.forEach { phone ->
      val doc = applications.firstOrNull { it.verifiedPhoneNumber == phone }
      val name = doc?.driverName?.ifBlank { phone } ?: phone
      val key = "admin_kyc_${phone}_${doc?.createdAt?.seconds ?: 0L}"
      if (emittedKeys.add(key)) {
        val title = if (isHindi) "नया ड्राइवर KYC आवेदन" else "New Driver KYC Request"
        val body =
          if (isHindi) {
            "$name ने सत्यापन के लिए दस्तावेज़ भेजे हैं।"
          } else {
            "$name submitted documents for driver verification."
          }
        events.add(
          RideNotificationEvent(
            id = stableId(key),
            dedupKey = key,
            category = RideNotificationCategory.URGENT_ALERT,
            title = title,
            body = body,
            snackbarMessage = "$title: $name",
          )
        )
      }
    }

    adminPendingPhones = currentPending
    return events
  }

  private fun stableId(key: String): Int = abs(key.hashCode()).coerceAtLeast(1001)
}

object RideNotificationCenter {
  const val CHANNEL_ID_SILENT = "desiride_silent_v2"
  private const val MAX_MANUAL_RINGTONE_MS = 1_800L
  private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

  fun categoryFromFcmType(type: String?): RideNotificationCategory =
    when (type?.trim()?.lowercase()) {
      "new_booking", "booking_requested" -> RideNotificationCategory.NEW_BOOKING
      "booking_accepted", "driver_accepted" -> RideNotificationCategory.BOOKING_ACCEPTED
      "booking_cancelled", "booking_declined", "kyc_rejected", "admin_kyc_new", "urgent" ->
        RideNotificationCategory.URGENT_ALERT
      else -> RideNotificationCategory.TRIP_UPDATE
    }

  fun ensureAllChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    val audioAttrs =
      AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    RideNotificationCategory.entries.forEach { category ->
      if (manager.getNotificationChannel(category.channelId) == null) {
        val soundUri = resolveRingtoneUri(category)
        val channel =
          NotificationChannel(
            category.channelId,
            "${category.channelNameEn} / ${category.channelNameHi}",
            NotificationManager.IMPORTANCE_HIGH,
          ).apply {
            description = category.description
            enableVibration(true)
            vibrationPattern = category.vibrationPattern
            enableLights(true)
            if (soundUri != null) {
              setSound(soundUri, audioAttrs)
            }
          }
        manager.createNotificationChannel(channel)
      }
    }

    if (manager.getNotificationChannel(CHANNEL_ID_SILENT) == null) {
      val silentChannel =
        NotificationChannel(
          CHANNEL_ID_SILENT,
          "Silent Ride Updates / शांत अपडेट",
          NotificationManager.IMPORTANCE_HIGH,
        ).apply {
          description = "Updates shown without sound or vibration based on your in-app preferences"
          enableVibration(false)
          setSound(null, null)
        }
      manager.createNotificationChannel(silentChannel)
    }
  }

  fun hasNotificationPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

  fun dispatch(
    context: Context,
    event: RideNotificationEvent,
    prefs: NotificationPrefs = NotificationPrefs(),
  ) {
    if (!prefs.alertsEnabled) return
    if (!hasNotificationPermission(context)) {
      // Still play subtle foreground sound/vibration cue if user enabled alerts & sound
      if (prefs.soundEnabled) playCategorySound(context, event.category)
      if (prefs.vibrationEnabled) triggerVibration(context, event.category)
      return
    }

    ensureAllChannels(context)

    val useFullChannel = prefs.soundEnabled && prefs.vibrationEnabled
    val targetChannelId = if (useFullChannel) event.category.channelId else CHANNEL_ID_SILENT

    val launchIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        event.id,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val builder =
      NotificationCompat.Builder(context, targetChannelId)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(event.title)
        .setContentText(event.body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(event.body))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setCategory(
          when (event.category) {
            RideNotificationCategory.NEW_BOOKING,
            RideNotificationCategory.URGENT_ALERT -> NotificationCompat.CATEGORY_STATUS
            else -> NotificationCompat.CATEGORY_EVENT
          }
        )
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
      if (prefs.soundEnabled) {
        resolveRingtoneUri(event.category)?.let { builder.setSound(it) }
      }
      if (prefs.vibrationEnabled) {
        builder.setVibrate(event.category.vibrationPattern)
      }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      return
    }

    try {
      NotificationManagerCompat.from(context).notify(event.id, builder.build())
    } catch (_: SecurityException) {
      // Permission revoked while dispatching
    }

    // When posted on silent channel to honor partial toggle combinations, play only the enabled cue.
    if (!useFullChannel && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      if (prefs.soundEnabled) {
        playCategorySound(context, event.category)
      }
      if (prefs.vibrationEnabled) {
        triggerVibration(context, event.category)
      }
    }
  }

  fun playCategorySound(
    context: Context,
    category: RideNotificationCategory,
  ) {
    runCatching {
      val uri = resolveRingtoneUri(category) ?: return@runCatching
      val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri) ?: return@runCatching
      ringtone.audioAttributes =
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_NOTIFICATION)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()
      ringtone.play()
      mainHandler.postDelayed(
        { runCatching { if (ringtone.isPlaying) ringtone.stop() } },
        MAX_MANUAL_RINGTONE_MS,
      )
    }
  }

  fun triggerVibration(
    context: Context,
    category: RideNotificationCategory,
  ) {
    runCatching {
      val vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
          manager?.defaultVibrator
        } else {
          @Suppress("DEPRECATION")
          context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return@runCatching

      if (!vibrator.hasVibrator()) return@runCatching
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(VibrationEffect.createWaveform(category.vibrationPattern, -1))
      } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(category.vibrationPattern, -1)
      }
    }
  }

  private fun resolveRingtoneUri(category: RideNotificationCategory): Uri? =
    runCatching {
      RingtoneManager.getDefaultUri(category.ringtoneType)
        ?: RingtoneManager.getDefaultUri(category.fallbackRingtoneType)
    }.getOrNull()
}
