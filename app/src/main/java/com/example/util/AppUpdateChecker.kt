package com.example.util

import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class AppUpdateInfo(
  val versionCode: Int,
  val versionName: String,
  val apkUrl: String,
  val notes: String = "",
  val forceUpdate: Boolean = false,
) {
  val latestVersionCode: Int get() = versionCode
  val latestVersionName: String get() = versionName
  val phonepeStoreUrl: String get() = apkUrl
  val whatsNew: String get() = notes
}

/**
 * Policy-compliant, zero-permission update checker for PhonePe Appstore (Indus Appstore).
 *
 * Fetches a lightweight HTTPS JSON manifest hosted on GitHub Raw, GitHub Releases, or Firebase
 * Hosting. Primary schema:
 * ```json
 * {
 *   "latestVersionCode": 2,
 *   "latestVersionName": "1.1.0",
 *   "forceUpdate": false,
 *   "phonepeStoreUrl": "https://www.phonepeappstore.com",
 *   "whatsNew": "Bug fixes and performance improvements."
 * }
 * ```
 * Also remains backwards compatible with the legacy GitHub Releases `version.json` schema
 * (`versionCode`, `versionName`, `apkUrl`, `notes`).
 *
 * Never downloads or executes remote code (no DCL / no REQUEST_INSTALL_PACKAGES): tapping
 * "Update on PhonePe Appstore" safely opens the verified HTTPS store URL in the browser/store app.
 */
object AppUpdateChecker {
  private const val TAG = "AppUpdate"
  const val DEFAULT_PHONEPE_STORE_URL = "https://www.phonepeappstore.com"

  private val allowedExactHosts =
    setOf(
      "www.phonepeappstore.com",
      "phonepeappstore.com",
      "www.indusappstore.com",
      "indusappstore.com",
      "github.com",
      "raw.githubusercontent.com",
      "objects.githubusercontent.com",
    )

  private val allowedHostSuffixes = setOf(".web.app", ".firebaseapp.com")

  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()
  }

  internal fun isSafeUpdateUrl(rawUrl: String): Boolean {
    val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    if (uri.rawUserInfo != null) return false
    val host = uri.host?.lowercase().orEmpty()
    if (host.isBlank()) return false
    return host in allowedExactHosts || allowedHostSuffixes.any { host.endsWith(it) }
  }

  internal fun parseUpdateManifest(
    rawJson: String,
    currentVersionCode: Int,
  ): AppUpdateInfo? {
    val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
    val remoteCode =
      if (obj.has("latestVersionCode")) obj.optInt("latestVersionCode", -1)
      else obj.optInt("versionCode", -1)
    if (remoteCode <= currentVersionCode) return null

    val versionName =
      obj.optString("latestVersionName", obj.optString("versionName", "")).trim()
    val storeUrl =
      obj.optString("phonepeStoreUrl", obj.optString("apkUrl", "")).trim()
    val whatsNew =
      obj.optString("whatsNew", obj.optString("notes", "")).trim().take(320)
    val forceUpdate = obj.optBoolean("forceUpdate", false)

    if (versionName.isBlank() || !isSafeUpdateUrl(storeUrl)) return null
    return AppUpdateInfo(
      versionCode = remoteCode,
      versionName = versionName,
      apkUrl = storeUrl,
      notes = whatsNew,
      forceUpdate = forceUpdate,
    )
  }

  suspend fun checkForUpdate(
    manifestUrl: String,
    currentVersionCode: Int,
  ): AppUpdateInfo? {
    if (manifestUrl.isBlank() || !isSafeUpdateUrl(manifestUrl)) return null
    return withContext(Dispatchers.IO) {
      try {
        val request =
          Request.Builder()
            .url(manifestUrl)
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .build()
        httpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) return@withContext null
          val body = SafeUriHelper.readBoundedString(response.body)
          parseUpdateManifest(body, currentVersionCode)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        SafeLogger.w(TAG, "Update check skipped: ${e::class.java.simpleName}")
        null
      }
    }
  }
}
