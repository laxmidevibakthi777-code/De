package com.example

import com.example.data.model.AppLanguage
import com.example.ui.auth.AuthFailureKind
import com.example.ui.auth.classifyCredentialCancellation
import com.example.ui.auth.describeGoogleApiStatusCode
import com.example.ui.auth.formatBytesAsSha1
import com.example.ui.state.localizedCopy
import com.google.android.gms.common.api.CommonStatusCodes
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthDiagnosticsTest {

  private val enCopy = localizedCopy(AppLanguage.ENGLISH)
  private val hiCopy = localizedCopy(AppLanguage.HINDI)

  @Test
  fun classifyCredentialCancellation_detectsDeveloperAndSha1Errors() {
    val result =
      classifyCredentialCancellation(
        rawMessage = "[28444] Developer console is not set up correctly.",
        copy = enCopy,
      )
    assertEquals(AuthFailureKind.CONFIG_OR_SHA1_ERROR, result.kind)
    assertEquals(enCopy.authDeveloperErrorDetail, result.message)
    assertEquals("[28444] Developer console is not set up correctly.", result.technicalDetail)
  }

  @Test
  fun classifyCredentialCancellation_detectsCode10AndReauthErrors() {
    val code10 = classifyCredentialCancellation("10: Developer error", enCopy)
    assertEquals(AuthFailureKind.CONFIG_OR_SHA1_ERROR, code10.kind)

    val reauth = classifyCredentialCancellation("[16] Account reauth failed.", hiCopy)
    assertEquals(AuthFailureKind.CONFIG_OR_SHA1_ERROR, reauth.kind)
    assertEquals(hiCopy.authDeveloperErrorDetail, reauth.message)
  }

  @Test
  fun classifyCredentialCancellation_detectsNetworkErrors() {
    val result = classifyCredentialCancellation("A network error occurred while signing in", enCopy)
    assertEquals(AuthFailureKind.NETWORK_ERROR, result.kind)
    assertEquals(enCopy.authNetworkErrorDetail, result.message)
  }

  @Test
  fun classifyCredentialCancellation_plainCancelReturnsUserCancelledWithHint() {
    val result = classifyCredentialCancellation("activity is cancelled by the user.", enCopy)
    assertEquals(AuthFailureKind.USER_CANCELLED, result.kind)
    assertEquals(enCopy.authCancelDiagnosticHint, result.message)
    assertEquals("activity is cancelled by the user.", result.technicalDetail)
  }

  @Test
  fun describeGoogleApiStatusCode_mapsAllCommonFailureCodes() {
    val devErr = describeGoogleApiStatusCode(10, "DEVELOPER_ERROR", enCopy)
    assertEquals(AuthFailureKind.CONFIG_OR_SHA1_ERROR, devErr.kind)
    assertEquals(enCopy.authDeveloperErrorDetail, devErr.message)

    val consentErr = describeGoogleApiStatusCode(12500, "Sign in failed", enCopy)
    assertEquals(AuthFailureKind.CONSENT_OR_PROVIDER_ERROR, consentErr.kind)
    assertEquals(enCopy.authConsentErrorDetail, consentErr.message)

    val cancelled = describeGoogleApiStatusCode(12501, null, enCopy)
    assertEquals(AuthFailureKind.USER_CANCELLED, cancelled.kind)
    assertEquals(enCopy.authCancelDiagnosticHint, cancelled.message)

    val network = describeGoogleApiStatusCode(CommonStatusCodes.NETWORK_ERROR, "No connection", enCopy)
    assertEquals(AuthFailureKind.NETWORK_ERROR, network.kind)
    assertEquals(enCopy.authNetworkErrorDetail, network.message)

    val timeout = describeGoogleApiStatusCode(CommonStatusCodes.TIMEOUT, "Timed out", enCopy)
    assertEquals(AuthFailureKind.NETWORK_ERROR, timeout.kind)
  }

  @Test
  fun formatBytesAsSha1_formatsUppercaseColonSeparatedHex() {
    val input = "desiride-cert-check".toByteArray(Charsets.UTF_8)
    val expected =
      MessageDigest.getInstance("SHA-1")
        .digest(input)
        .joinToString(":") { "%02X".format(it) }

    val formatted = formatBytesAsSha1(input)
    assertEquals(expected, formatted)
    assertEquals(59, formatted.length)
    assertTrue(formatted.matches(Regex("^([0-9A-F]{2}:){19}[0-9A-F]{2}$")))
  }

  @Test
  fun authBilingualDiagnosticStrings_arePopulatedInBothLanguages() {
    val enValues =
      listOf(
        enCopy.authClassicGoogleButton,
        enCopy.authCancelDiagnosticHint,
        enCopy.authSha1MismatchTitle,
        enCopy.authSha1CopyButton,
        enCopy.authSha1CopiedToast,
        enCopy.authDeveloperErrorDetail,
        enCopy.authNetworkErrorDetail,
        enCopy.authConsentErrorDetail,
        enCopy.authRetryHint,
      )
    val hiValues =
      listOf(
        hiCopy.authClassicGoogleButton,
        hiCopy.authCancelDiagnosticHint,
        hiCopy.authSha1MismatchTitle,
        hiCopy.authSha1CopyButton,
        hiCopy.authSha1CopiedToast,
        hiCopy.authDeveloperErrorDetail,
        hiCopy.authNetworkErrorDetail,
        hiCopy.authConsentErrorDetail,
        hiCopy.authRetryHint,
      )
    assertTrue(enValues.all { it.isNotBlank() })
    assertTrue(hiValues.all { it.isNotBlank() })
    assertFalse(enCopy.authClassicGoogleButton == hiCopy.authClassicGoogleButton)
  }

  @Test
  fun resolveDefaultWebClientId_readsGoogleServicesWebClientFromResources() {
    val context = org.robolectric.RuntimeEnvironment.getApplication()
    val clientId = com.example.ui.auth.resolveDefaultWebClientId(context)
    assertTrue(!clientId.isNullOrBlank())
    assertTrue(clientId!!.endsWith(".apps.googleusercontent.com"))
  }
}
