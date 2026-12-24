package com.example.ui.auth

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.ui.components.DesiRideTopAppBar
import com.example.ui.state.LocalizedCopy
import com.example.ui.state.localizedCopy
import com.example.util.NetworkHelper
import com.example.util.PhoneNumberHintHelper
import com.example.util.SafeLogger
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val PHONE_AUTH_TAG = "PhoneAuth"
private const val OTP_LENGTH = 6
private const val RESEND_COOLDOWN_SECONDS = 60

enum class PhoneAuthFailureKind {
  OPERATION_NOT_ALLOWED,
  SHA1_OR_APP_AUTH_ERROR,
  INVALID_PHONE_NUMBER,
  INVALID_OTP_CODE,
  QUOTA_OR_RATE_LIMITED,
  NETWORK_ERROR,
  GENERIC_ERROR,
}

data class PhoneAuthDiagnostic(
  val kind: PhoneAuthFailureKind,
  val message: String,
  val technicalDetail: String? = null,
)

internal fun normalizePhoneAuthDigits(raw: String): String =
  raw.filter { it.isDigit() }.take(10)

internal fun normalizeOtpDigits(raw: String): String =
  raw.filter { it.isDigit() }.take(OTP_LENGTH)

internal fun isValidOtpCode(raw: String): Boolean =
  raw.length == OTP_LENGTH && raw.all { it.isDigit() }

internal fun classifyPhoneAuthError(
  errorCode: String?,
  rawMessage: String?,
  copy: LocalizedCopy,
): PhoneAuthDiagnostic {
  val code = errorCode.orEmpty().uppercase()
  val msg = rawMessage.orEmpty().trim()
  val lower = msg.lowercase()

  return when {
    code == "ERROR_OPERATION_NOT_ALLOWED" ||
      lower.contains("operation is not allowed") ||
      lower.contains("sign-in provider is disabled") ->
      PhoneAuthDiagnostic(
        kind = PhoneAuthFailureKind.OPERATION_NOT_ALLOWED,
        message = copy.phoneFallbackNotEnabledError,
        technicalDetail = code.ifBlank { msg }.takeIf { it.isNotBlank() },
      )
    code == "ERROR_APP_NOT_AUTHORIZED" ||
      code == "ERROR_INVALID_CERT_HASH" ||
      code == "ERROR_MISSING_CLIENT_IDENTIFIER" ||
      lower.contains("not authorized to use firebase authentication") ||
      lower.contains("sha") ||
      lower.contains("play integrity") ||
      lower.contains("recaptcha") && lower.contains("not authorized") ->
      PhoneAuthDiagnostic(
        kind = PhoneAuthFailureKind.SHA1_OR_APP_AUTH_ERROR,
        message = copy.phoneFallbackSha1Error,
        technicalDetail = listOfNotNull(code.ifBlank { null }, msg.ifBlank { null }).joinToString(": ").ifBlank { null },
      )
    code == "ERROR_INVALID_PHONE_NUMBER" || lower.contains("format of the phone number") ->
      PhoneAuthDiagnostic(
        kind = PhoneAuthFailureKind.INVALID_PHONE_NUMBER,
        message = copy.phoneFallbackInvalidPhoneError,
        technicalDetail = code.ifBlank { null },
      )
    code == "ERROR_INVALID_VERIFICATION_CODE" ||
      code == "ERROR_SESSION_EXPIRED" ||
      lower.contains("verification code") ->
      PhoneAuthDiagnostic(
        kind = PhoneAuthFailureKind.INVALID_OTP_CODE,
        message = copy.phoneFallbackInvalidOtpError,
        technicalDetail = code.ifBlank { null },
      )
    code == "ERROR_QUOTA_EXCEEDED" ||
      code == "ERROR_TOO_MANY_REQUESTS" ||
      lower.contains("blocked all requests") ||
      lower.contains("quota") ->
      PhoneAuthDiagnostic(
        kind = PhoneAuthFailureKind.QUOTA_OR_RATE_LIMITED,
        message = copy.phoneFallbackQuotaExceededError,
        technicalDetail = code.ifBlank { null },
      )
    lower.contains("network") || lower.contains("timeout") || lower.contains("offline") ->
      PhoneAuthDiagnostic(
        kind = PhoneAuthFailureKind.NETWORK_ERROR,
        message = copy.authNetworkErrorDetail,
        technicalDetail = msg.ifBlank { null },
      )
    else ->
      PhoneAuthDiagnostic(
        kind = PhoneAuthFailureKind.GENERIC_ERROR,
        message = msg.ifBlank { copy.phoneFallbackInvalidPhoneError },
        technicalDetail = code.ifBlank { null },
      )
  }
}

@Composable
fun PhoneOtpFallbackScreen(
  language: AppLanguage,
  onToggleLanguage: () -> Unit,
  onBackToGoogleSignIn: () -> Unit,
  onAuthSuccess: () -> Unit,
  googleFailureReason: AuthDiagnosticError? = null,
  onTryClassicGoogleSignIn: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val activity = remember(context) { context.findActivity() }
  val copy = remember(language) { localizedCopy(language) }
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val appSha1 = remember(context) { readAppSigningSha1(context) }

  var phoneInput by remember { mutableStateOf("") }
  var otpInput by remember { mutableStateOf("") }
  var verificationId by remember { mutableStateOf<String?>(null) }
  var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
  var isSendingOtp by remember { mutableStateOf(false) }
  var isVerifyingOtp by remember { mutableStateOf(false) }
  var resendCountdown by remember { mutableIntStateOf(0) }
  var diagnostic by remember { mutableStateOf<PhoneAuthDiagnostic?>(null) }

  val isOtpStep = verificationId != null
  val isPhoneValid = PhoneNumberHintHelper.isValidIndianMobile(phoneInput)

  BackHandler {
    if (isOtpStep && !isVerifyingOtp) {
      verificationId = null
      otpInput = ""
      diagnostic = null
    } else {
      onBackToGoogleSignIn()
    }
  }

  LaunchedEffect(resendCountdown) {
    if (resendCountdown > 0) {
      delay(1000L)
      resendCountdown -= 1
    }
  }

  val phoneHintLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
      if (result.resultCode == Activity.RESULT_OK && activity != null) {
        val picked = PhoneNumberHintHelper.extractPhoneNumber(activity, result.data)
        if (!picked.isNullOrBlank()) {
          phoneInput = normalizePhoneAuthDigits(picked)
          diagnostic = null
        }
      }
    }

  fun signInWithPhoneCredential(credential: PhoneAuthCredential) {
    isVerifyingOtp = true
    diagnostic = null
    scope.launch {
      try {
        Firebase.auth.signInWithCredential(credential).await()
        isVerifyingOtp = false
        snackbarHostState.showSnackbar(copy.phoneFallbackVerifiedToast)
        onAuthSuccess()
      } catch (e: CancellationException) {
        throw e
      } catch (e: FirebaseAuthException) {
        isVerifyingOtp = false
        SafeLogger.w(PHONE_AUTH_TAG, "Phone OTP sign-in failed (${e.errorCode}): ${e.message}", e)
        diagnostic = classifyPhoneAuthError(e.errorCode, e.localizedMessage ?: e.message, copy)
      } catch (e: Exception) {
        isVerifyingOtp = false
        SafeLogger.e(PHONE_AUTH_TAG, "Phone OTP sign-in unexpected error", e)
        diagnostic = classifyPhoneAuthError(null, e.localizedMessage ?: e.message, copy)
      }
    }
  }

  fun startPhoneVerification(isResend: Boolean = false) {
    if (!isPhoneValid) {
      diagnostic =
        PhoneAuthDiagnostic(
          kind = PhoneAuthFailureKind.INVALID_PHONE_NUMBER,
          message = copy.phoneFallbackInvalidPhoneError,
        )
      return
    }
    if (!NetworkHelper.isOnline(context)) {
      diagnostic =
        PhoneAuthDiagnostic(
          kind = PhoneAuthFailureKind.NETWORK_ERROR,
          message = copy.offlineErrorMessage,
        )
      return
    }
    val hostActivity = activity
    if (hostActivity == null) {
      diagnostic =
        PhoneAuthDiagnostic(
          kind = PhoneAuthFailureKind.GENERIC_ERROR,
          message = "Unable to launch phone verification without an Activity context.",
        )
      return
    }

    isSendingOtp = true
    diagnostic = null
    val phoneE164 = "+91$phoneInput"
    val callbacks =
      object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
          isSendingOtp = false
          signInWithPhoneCredential(credential)
        }

        override fun onVerificationFailed(e: FirebaseException) {
          isSendingOtp = false
          val errCode =
            when (e) {
              is FirebaseAuthInvalidCredentialsException -> e.errorCode
              is FirebaseAuthException -> e.errorCode
              is FirebaseTooManyRequestsException -> "ERROR_TOO_MANY_REQUESTS"
              else -> null
            }
          SafeLogger.w(PHONE_AUTH_TAG, "Phone verification failed ($errCode): ${e.message}", e)
          diagnostic = classifyPhoneAuthError(errCode, e.localizedMessage ?: e.message, copy)
        }

        override fun onCodeSent(
          sentVerificationId: String,
          token: PhoneAuthProvider.ForceResendingToken,
        ) {
          isSendingOtp = false
          verificationId = sentVerificationId
          resendToken = token
          otpInput = ""
          resendCountdown = RESEND_COOLDOWN_SECONDS
          scope.launch { snackbarHostState.showSnackbar(copy.phoneFallbackCodeSentToast) }
        }
      }

    val optionsBuilder =
      PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(phoneE164)
        .setTimeout(RESEND_COOLDOWN_SECONDS.toLong(), TimeUnit.SECONDS)
        .setActivity(hostActivity)
        .setCallbacks(callbacks)
    if (isResend && resendToken != null) {
      optionsBuilder.setForceResendingToken(resendToken!!)
    }
    PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
  }

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("phone_otp_fallback_screen"),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      DesiRideTopAppBar(
        language = language,
        copy = copy,
        onToggleLanguage = onToggleLanguage,
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .imePadding()
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
      contentAlignment = Alignment.Center,
    ) {
      Card(
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          if (googleFailureReason != null) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
              modifier = Modifier.fillMaxWidth().testTag("phone_fallback_google_notice"),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Info,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.size(18.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = copy.phoneFallbackBannerTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                  if (!googleFailureReason.technicalDetail.isNullOrBlank()) {
                    Text(
                      text = googleFailureReason.technicalDetail,
                      style = MaterialTheme.typography.labelSmall,
                      fontFamily = FontFamily.Monospace,
                      color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    )
                  }
                }
              }
            }
          }

          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(72.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = if (isOtpStep) Icons.Rounded.Sms else Icons.Rounded.PhoneAndroid,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp),
              )
            }
          }

          Text(
            text = if (isOtpStep) copy.phoneFallbackOtpTitle else copy.phoneFallbackTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
          )

          Text(
            text =
              if (isOtpStep) {
                "${copy.phoneFallbackOtpSubtitlePrefix} ${PhoneNumberHintHelper.formatIndianDisplay(phoneInput)}"
              } else {
                copy.phoneFallbackSubtitle
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )

          val activeError = diagnostic
          if (activeError != null) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
              modifier = Modifier.fillMaxWidth().testTag("phone_auth_error_card"),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ErrorOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(20.dp).align(Alignment.CenterHorizontally),
                )
                Text(
                  text = activeError.message,
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.fillMaxWidth(),
                )
                if (!activeError.technicalDetail.isNullOrBlank()) {
                  Text(
                    text = activeError.technicalDetail,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
                if (
                  appSha1 != null &&
                    (activeError.kind == PhoneAuthFailureKind.SHA1_OR_APP_AUTH_ERROR ||
                      activeError.kind == PhoneAuthFailureKind.OPERATION_NOT_ALLOWED)
                ) {
                  OutlinedButton(
                    onClick = {
                      val clipboard =
                        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                      clipboard?.setPrimaryClip(ClipData.newPlainText("Desiride SHA-1", appSha1))
                      scope.launch { snackbarHostState.showSnackbar(copy.authSha1CopiedToast) }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("phone_copy_sha1_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.ContentCopy,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(copy.authSha1CopyButton, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }

          if (!isOtpStep) {
            OutlinedTextField(
              value = phoneInput,
              onValueChange = { next ->
                phoneInput = normalizePhoneAuthDigits(next)
                diagnostic = null
              },
              singleLine = true,
              label = { Text("+91 • 10-digit Mobile") },
              prefix = { Text("+91 ", fontWeight = FontWeight.Bold) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.PhoneAndroid,
                  contentDescription = null,
                )
              },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("phone_fallback_input"),
            )

            if (activity != null) {
              OutlinedButton(
                onClick = {
                  PhoneNumberHintHelper.requestHintIntent(
                    activity = activity,
                    onSuccess = { intentSender ->
                      runCatching { phoneHintLauncher.launch(intentSender) }
                    },
                    onFailure = {},
                  )
                },
                enabled = !isSendingOtp,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("phone_hint_picker_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ContactPhone,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(copy.phoneFallbackHintButton, fontWeight = FontWeight.SemiBold)
              }
            }

            Button(
              onClick = { startPhoneVerification(isResend = false) },
              enabled = !isSendingOtp && isPhoneValid,
              shape = RoundedCornerShape(16.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("send_otp_button"),
            ) {
              if (isSendingOtp) {
                CircularProgressIndicator(
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.5.dp,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(copy.phoneFallbackSendingOtpLabel, fontWeight = FontWeight.Bold)
              } else {
                Text(copy.phoneFallbackSendOtpButton, fontWeight = FontWeight.Bold)
              }
            }
          } else {
            OutlinedTextField(
              value = otpInput,
              onValueChange = { next ->
                otpInput = normalizeOtpDigits(next)
                diagnostic = null
              },
              singleLine = true,
              label = { Text(copy.phoneFallbackOtpPlaceholder) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.Sms,
                  contentDescription = null,
                )
              },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("otp_code_input"),
            )

            Button(
              onClick = {
                val activeId = verificationId
                if (activeId == null || !isValidOtpCode(otpInput)) {
                  diagnostic =
                    PhoneAuthDiagnostic(
                      kind = PhoneAuthFailureKind.INVALID_OTP_CODE,
                      message = copy.phoneFallbackInvalidOtpError,
                    )
                  return@Button
                }
                val credential = PhoneAuthProvider.getCredential(activeId, otpInput)
                signInWithPhoneCredential(credential)
              },
              enabled = !isVerifyingOtp && isValidOtpCode(otpInput),
              shape = RoundedCornerShape(16.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("verify_otp_button"),
            ) {
              if (isVerifyingOtp) {
                CircularProgressIndicator(
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.5.dp,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(copy.phoneFallbackVerifyingOtpLabel, fontWeight = FontWeight.Bold)
              } else {
                Text(copy.phoneFallbackVerifyOtpButton, fontWeight = FontWeight.Bold)
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              TextButton(
                onClick = {
                  verificationId = null
                  otpInput = ""
                  diagnostic = null
                },
                enabled = !isVerifyingOtp && !isSendingOtp,
                modifier = Modifier.heightIn(min = 48.dp).testTag("change_phone_button"),
              ) {
                Text(copy.phoneFallbackChangeNumberButton)
              }

              TextButton(
                onClick = { startPhoneVerification(isResend = true) },
                enabled = resendCountdown == 0 && !isSendingOtp && !isVerifyingOtp,
                modifier = Modifier.heightIn(min = 48.dp).testTag("resend_otp_button"),
              ) {
                Text(
                  text =
                    if (resendCountdown > 0) {
                      "${copy.phoneFallbackResendInPrefix} ${resendCountdown}s"
                    } else {
                      copy.phoneFallbackResendOtpButton
                    }
                )
              }
            }
          }

          if (onTryClassicGoogleSignIn != null && googleFailureReason != null) {
            OutlinedButton(
              onClick = onTryClassicGoogleSignIn,
              enabled = !isSendingOtp && !isVerifyingOtp,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("fallback_classic_google_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.AccountCircle,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(copy.authClassicGoogleButton, fontWeight = FontWeight.SemiBold)
            }
          }

          Spacer(modifier = Modifier.height(2.dp))

          TextButton(
            onClick = onBackToGoogleSignIn,
            enabled = !isSendingOtp && !isVerifyingOtp,
            modifier = Modifier.heightIn(min = 48.dp).testTag("back_to_google_sign_in_button"),
          ) {
            Text(copy.phoneFallbackBackToGoogleButton, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}
