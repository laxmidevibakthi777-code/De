package com.example.util

import android.content.Context
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.appCheck
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Safe runtime initializer for Firebase App Check.
 *
 * - Debug builds: reflectively loads `DebugAppCheckProviderFactory` (present only in
 *   `debugImplementation`) so release APKs never contain or reference the debug provider.
 * - Release builds: installs the configured release App Check provider factory reflectively
 *   (Play Integrity / reCAPTCHA Enterprise when configured) without crashing if unconfigured.
 * - Never throws during Robolectric JVM unit tests or offline cold starts.
 */
object AppCheckInitializer {
  private val initialized = AtomicBoolean(false)

  fun initializeSafely(context: Context, recaptchaSiteKey: String = "") {
    if (!initialized.compareAndSet(false, true)) return
    if (android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return
    val appContext = context.applicationContext
    val hasFirebase =
      com.google.firebase.FirebaseApp.getApps(appContext).isNotEmpty() ||
        runCatching { com.google.firebase.FirebaseApp.initializeApp(appContext) != null }
          .getOrDefault(false)
    if (!hasFirebase) return

    runCatching {
      val appCheck: FirebaseAppCheck = Firebase.appCheck
      if (BuildConfig.DEBUG) {
        val factory = loadSingletonFactory(
          "com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory"
        )
        if (factory != null) {
          appCheck.installAppCheckProviderFactory(factory)
        }
      } else {
        val siteKey = recaptchaSiteKey.trim()
        val playIntegrity = loadSingletonFactory(
          "com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory"
        )
        if (playIntegrity != null) {
          appCheck.installAppCheckProviderFactory(playIntegrity)
        } else if (siteKey.isNotEmpty()) {
          val recaptchaFactory = loadRecaptchaFactory(siteKey)
          if (recaptchaFactory != null) {
            appCheck.installAppCheckProviderFactory(recaptchaFactory)
          } else {
            SafeLogger.w("AppCheck", "Release App Check provider unavailable in this build.")
          }
        } else {
          SafeLogger.w("AppCheck", "Release App Check skipped: provider not configured.")
        }
      }
    }.onFailure { err ->
      SafeLogger.w("AppCheck", "App Check initialization skipped: ${err::class.java.simpleName}")
    }
  }

  private fun loadSingletonFactory(className: String): AppCheckProviderFactory? =
    runCatching {
      val cls = Class.forName(className)
      cls.getMethod("getInstance").invoke(null) as? AppCheckProviderFactory
    }.getOrNull()

  private fun loadRecaptchaFactory(siteKey: String): AppCheckProviderFactory? =
    runCatching {
      val cls =
        runCatching {
          Class.forName("com.google.firebase.appcheck.recaptcha.RecaptchaV3Provider")
        }.getOrElse {
          Class.forName("com.google.firebase.appcheck.recaptcha.ReCaptchaV3Provider")
        }
      cls.getConstructor(String::class.java).newInstance(siteKey) as? AppCheckProviderFactory
    }.getOrNull()
}
