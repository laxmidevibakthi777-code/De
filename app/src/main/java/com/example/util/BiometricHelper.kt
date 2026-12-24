package com.example.util

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

object BiometricHelper {
  const val ALLOWED_AUTHENTICATORS =
    BiometricManager.Authenticators.BIOMETRIC_WEAK or
      BiometricManager.Authenticators.BIOMETRIC_STRONG or
      BiometricManager.Authenticators.DEVICE_CREDENTIAL

  fun canAuthenticate(context: Context): Boolean {
    return try {
      val manager = BiometricManager.from(context.applicationContext)
      manager.canAuthenticate(ALLOWED_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
    } catch (_: Exception) {
      false
    }
  }

  fun findFragmentActivity(context: Context): FragmentActivity? {
    var current: Context? = context
    while (current is ContextWrapper) {
      if (current is FragmentActivity) return current
      current = current.baseContext
    }
    return current as? FragmentActivity
  }

  fun showUnlockPrompt(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    onSuccess: () -> Unit,
    onErrorOrCancel: (String?) -> Unit,
  ) {
    val executor = ContextCompat.getMainExecutor(activity)
    val callback =
      object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
          super.onAuthenticationSucceeded(result)
          onSuccess()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
          super.onAuthenticationError(errorCode, errString)
          val message =
            if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
              errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
              errorCode == BiometricPrompt.ERROR_CANCELED
            ) {
              null
            } else {
              errString.toString()
            }
          onErrorOrCancel(message)
        }

        override fun onAuthenticationFailed() {
          super.onAuthenticationFailed()
          // Prompt remains open for retry; no immediate failure navigation.
        }
      }

    // With DEVICE_CREDENTIAL included, negativeButtonText must NOT be set.
    val promptInfo =
      BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
        .build()

    BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
  }
}
