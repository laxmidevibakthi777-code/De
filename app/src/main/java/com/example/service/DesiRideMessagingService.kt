package com.example.service

import com.example.util.FcmTokenHelper
import com.example.util.RideNotificationCenter
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DesiRideMessagingService : FirebaseMessagingService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
  override fun onNewToken(token: String) {
    super.onNewToken(token)
    serviceScope.launch {
      FcmTokenHelper.pushTokenForCachedUser(applicationContext, token)
    }
  }

  override fun onMessageReceived(message: RemoteMessage) {
    super.onMessageReceived(message)
    val title =
      message.notification?.title
        ?: message.data["title"]
        ?: "Desiride Update / सवारी अपडेट"
    val body =
      message.notification?.body
        ?: message.data["body"]
        ?: return
    val category = RideNotificationCenter.categoryFromFcmType(message.data["type"])
    val id = (System.currentTimeMillis() and 0x7FFFFFFF).toInt()
    FcmTokenHelper.showLocalRideNotification(
      context = applicationContext,
      notificationId = id,
      title = title,
      body = body,
      category = category,
    )
  }

  override fun onDestroy() {
    serviceScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
    super.onDestroy()
  }
}
