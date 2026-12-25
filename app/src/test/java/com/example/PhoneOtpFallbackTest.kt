package com.example

import com.example.data.model.AppLanguage
import com.example.ui.auth.AuthDiagnosticError
import com.example.ui.auth.AuthFailureKind
import com.example.ui.auth.PhoneAuthFailureKind
import com.example.ui.auth.classifyPhoneAuthError
import com.example.ui.auth.isValidOtpCode
import com.example.ui.auth.normalizeOtpDigits
import com.example.ui.auth.normalizePhoneAuthDigits
import com.example.ui.auth.shouldAutoRedirectToPhoneFallback
import com.example.ui.state.localizedCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhoneOtpFallbackTest {

  private val enCopy = localizedCopy(AppLanguage.ENGLISH)
  private val hiCopy = localizedCopy(AppLanguage.HINDI)

  @Test
  fun shouldAutoRedirectToPhoneFallback_staysOnAuthScreenSoDiagnosticsRemainVisible() {
    assertFalse(
      shouldAutoRedirectToPhoneFallback(
        AuthDiagnosticError(AuthFailureKind.CONFIG_OR_SHA1_ERROR, "code 10")
      )
    )
    assertFalse(
      shouldAutoRedirectToPhoneFallback(
        AuthDiagnosticError(AuthFailureKind.USER_CANCELLED, "cancelled")
      )
    )
    assertFalse(
      shouldAutoRedirectToPhoneFallback(
        AuthDiagnosticError(AuthFailureKind.CONSENT_OR_PROVIDER_ERROR, "12500")
      )
    )
    assertFalse(
      shouldAutoRedirectToPhoneFallback(
        AuthDiagnosticError(AuthFailureKind.NO_GOOGLE_ACCOUNT, "none")
      )
    )
    assertFalse(
      shouldAutoRedirectToPhoneFallback(
        AuthDiagnosticError(AuthFailureKind.GENERIC_ERROR, "failed")
      )
    )
    assertFalse(
      shouldAutoRedirectToPhoneFallback(
        AuthDiagnosticError(AuthFailureKind.NETWORK_ERROR, "offline")
      )
    )
  }

  @Test
  fun normalizePhoneAndOtpDigits_stripNonDigitsAndCountryPrefixesCleanly() {
    assertEquals("9835012345", normalizePhoneAuthDigits("98350-12345 999"))
    assertEquals("9835012345", normalizePhoneAuthDigits("+91 98350 12345"))
    assertEquals("9835012345", normalizePhoneAuthDigits("919835012345"))
    assertEquals("9835012345", normalizePhoneAuthDigits("09835012345"))
    assertEquals("9835012345", normalizePhoneAuthDigits("0091 98350 12345"))
    assertEquals("9123456789", normalizePhoneAuthDigits("+91 91234 56789"))
    assertEquals("9123456789", normalizePhoneAuthDigits("9123456789"))
    assertEquals("9123456789", normalizePhoneAuthDigits("91234567890"))
    assertEquals("91234", normalizePhoneAuthDigits("91234"))
    assertEquals("123456", normalizeOtpDigits("12 34-56ab78"))
    assertTrue(isValidOtpCode("482910"))
    assertFalse(isValidOtpCode("48291"))
    assertFalse(isValidOtpCode("48291a"))
  }

  @Test
  fun classifyPhoneAuthError_mapsCommonFirebasePhoneErrorsClearly() {
    val notEnabled =
      classifyPhoneAuthError("ERROR_OPERATION_NOT_ALLOWED", "This operation is not allowed", enCopy)
    assertEquals(PhoneAuthFailureKind.OPERATION_NOT_ALLOWED, notEnabled.kind)
    assertEquals(enCopy.phoneFallbackNotEnabledError, notEnabled.message)

    val shaError =
      classifyPhoneAuthError("ERROR_APP_NOT_AUTHORIZED", "SHA fingerprint mismatch", hiCopy)
    assertEquals(PhoneAuthFailureKind.SHA1_OR_APP_AUTH_ERROR, shaError.kind)
    assertEquals(hiCopy.phoneFallbackSha1Error, shaError.message)

    val quotaError =
      classifyPhoneAuthError("ERROR_TOO_MANY_REQUESTS", "We have blocked all requests", enCopy)
    assertEquals(PhoneAuthFailureKind.QUOTA_OR_RATE_LIMITED, quotaError.kind)
    assertEquals(enCopy.phoneFallbackQuotaExceededError, quotaError.message)

    val invalidOtp =
      classifyPhoneAuthError("ERROR_INVALID_VERIFICATION_CODE", "invalid verification code", enCopy)
    assertEquals(PhoneAuthFailureKind.INVALID_OTP_CODE, invalidOtp.kind)
    assertEquals(enCopy.phoneFallbackInvalidOtpError, invalidOtp.message)

    val invalidPhone =
      classifyPhoneAuthError("ERROR_INVALID_PHONE_NUMBER", "bad format", enCopy)
    assertEquals(PhoneAuthFailureKind.INVALID_PHONE_NUMBER, invalidPhone.kind)
    assertEquals(enCopy.phoneFallbackInvalidPhoneError, invalidPhone.message)

    val networkError =
      classifyPhoneAuthError(null, "A network timeout occurred", enCopy)
    assertEquals(PhoneAuthFailureKind.NETWORK_ERROR, networkError.kind)
    assertEquals(enCopy.authNetworkErrorDetail, networkError.message)
  }

  @Test
  fun phoneFallbackBilingualStrings_arePopulatedInBothLanguages() {
    val enValues =
      listOf(
        enCopy.authUsePhoneButton,
        enCopy.phoneFallbackBannerTitle,
        enCopy.phoneFallbackTitle,
        enCopy.phoneFallbackSubtitle,
        enCopy.phoneFallbackInputLabel,
        enCopy.phoneFallbackHintButton,
        enCopy.phoneFallbackSendOtpButton,
        enCopy.phoneFallbackOtpTitle,
        enCopy.phoneFallbackVerifyOtpButton,
        enCopy.phoneFallbackResendOtpButton,
        enCopy.phoneFallbackChangeNumberButton,
        enCopy.phoneFallbackBackToGoogleButton,
        enCopy.phoneFallbackNotEnabledError,
        enCopy.phoneFallbackSha1Error,
      )
    val hiValues =
      listOf(
        hiCopy.authUsePhoneButton,
        hiCopy.phoneFallbackBannerTitle,
        hiCopy.phoneFallbackTitle,
        hiCopy.phoneFallbackSubtitle,
        hiCopy.phoneFallbackInputLabel,
        hiCopy.phoneFallbackHintButton,
        hiCopy.phoneFallbackSendOtpButton,
        hiCopy.phoneFallbackOtpTitle,
        hiCopy.phoneFallbackVerifyOtpButton,
        hiCopy.phoneFallbackResendOtpButton,
        hiCopy.phoneFallbackChangeNumberButton,
        hiCopy.phoneFallbackBackToGoogleButton,
        hiCopy.phoneFallbackNotEnabledError,
        hiCopy.phoneFallbackSha1Error,
      )
    assertTrue(enValues.all { it.isNotBlank() })
    assertTrue(hiValues.all { it.isNotBlank() })
    assertFalse(enCopy.phoneFallbackTitle == hiCopy.phoneFallbackTitle)
    assertFalse(enCopy.phoneFallbackNotEnabledError.contains("Firebase Console", ignoreCase = true))
    assertFalse(hiCopy.phoneFallbackNotEnabledError.contains("Firebase Console", ignoreCase = true))
    assertFalse(enCopy.phoneFallbackSha1Error.contains("SHA-1", ignoreCase = true))
    assertFalse(hiCopy.phoneFallbackSha1Error.contains("SHA-1", ignoreCase = true))
  }
}
