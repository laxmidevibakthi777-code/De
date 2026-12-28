package com.example.data.remote

import com.example.util.SafeLogger
import com.example.util.SafeUriHelper
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Lightweight HTTPS client for DesiRide Firebase Cloud Functions v2 callable endpoints.
 *
 * Uses OkHttp (already bundled) with strict HTTPS URLs, bounded 1 MB response reads,
 * Firebase Auth ID token, and Firebase App Check attestation header — avoiding extra SDK bloat.
 */
class CloudFunctionsClient(
  private val projectIdProvider: () -> String? = {
    runCatching { Firebase.auth.app.options.projectId }.getOrNull()
  },
  private val region: String = BackendCutoverConfig.CLOUD_FUNCTIONS_REGION,
  private val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .build(),
) {
  suspend fun callFunction(
    functionName: String,
    payload: Map<String, Any?>,
  ): Result<JSONObject> =
    withContext(Dispatchers.IO) {
      runCatching {
        require(functionName.matches(Regex("^[a-zA-Z0-9_]{2,64}$"))) {
          "Invalid Cloud Function name"
        }
        val projectId =
          projectIdProvider()?.trim()?.takeIf { it.isNotBlank() && it != "remixed-project-id" }
            ?: error("Firebase project is not configured for Cloud Functions.")
        val user = Firebase.auth.currentUser ?: error("Authentication required.")
        val idToken = user.getIdToken(false).await().token ?: error("Missing ID token.")
        val appCheckToken =
          runCatching { Firebase.appCheck.getAppCheckToken(false).await().token }
            .getOrNull()
            .orEmpty()

        val url = "https://$region-$projectId.cloudfunctions.net/$functionName"
        val bodyJson = JSONObject().put("data", JSONObject(payload)).toString()
        val builder =
          Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $idToken")
            .addHeader("Content-Type", "application/json; charset=utf-8")
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
        if (appCheckToken.isNotBlank()) {
          builder.addHeader("X-Firebase-AppCheck", appCheckToken)
        }

        httpClient.newCall(builder.build()).execute().use { response ->
          val rawBody = SafeUriHelper.readBoundedString(response.body)
          if (!response.isSuccessful) {
            val serverMsg =
              runCatching { JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty() }
                .getOrDefault("")
            SafeLogger.w("CloudFunctions", "Callable $functionName returned HTTP ${response.code}")
            error(serverMsg.ifBlank { "Server request failed (HTTP ${response.code})." })
          }
          val root = if (rawBody.isBlank()) JSONObject() else JSONObject(rawBody)
          root.optJSONObject("result") ?: root.optJSONObject("data") ?: root
        }
      }
    }

  suspend fun adminRotateMissedCallSecret(): Result<JSONObject> =
    callFunction("adminRotateMissedCallSecret", emptyMap())

  suspend fun initiateMissedCallVerification(
    phoneNumber: String,
    deviceId: String,
  ): Result<JSONObject> =
    callFunction(
      "initiateMissedCallVerification",
      mapOf("phoneNumber" to phoneNumber, "deviceId" to deviceId),
    )

  suspend fun checkMissedCallVerification(token: String): Result<JSONObject> =
    callFunction("checkMissedCallVerification", mapOf("token" to token))

  suspend fun createBooking(
    rideId: String,
    riderPhone: String,
    riderName: String,
    seatsRequested: Int,
    pickupNote: String,
    idempotencyKey: String,
  ): Result<JSONObject> =
    callFunction(
      "createBooking",
      mapOf(
        "rideId" to rideId,
        "riderPhone" to riderPhone,
        "riderName" to riderName,
        "seatsRequested" to seatsRequested,
        "pickupNote" to pickupNote,
        "idempotencyKey" to idempotencyKey,
      ),
    )

  suspend fun cancelBooking(
    rideId: String,
    bookingId: String,
    riderPhone: String,
  ): Result<JSONObject> =
    callFunction(
      "cancelBooking",
      mapOf("rideId" to rideId, "bookingId" to bookingId, "riderPhone" to riderPhone),
    )

  suspend fun verifyBoardingPin(
    rideId: String,
    bookingId: String,
    pin: String,
  ): Result<JSONObject> =
    callFunction(
      "verifyBoardingPin",
      mapOf("rideId" to rideId, "bookingId" to bookingId, "pin" to pin),
    )

  suspend fun approveDriverKyc(
    verifiedPhoneNumber: String,
    approve: Boolean,
    rejectionReason: String = "",
  ): Result<JSONObject> =
    callFunction(
      "approveDriverKyc",
      mapOf(
        "verifiedPhoneNumber" to verifiedPhoneNumber,
        "approve" to approve,
        "rejectionReason" to rejectionReason,
      ),
    )

  suspend fun deleteUserAccount(confirm: Boolean): Result<JSONObject> =
    callFunction("deleteUserAccount", mapOf("confirm" to confirm))

  companion object {
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
  }
}
