package com.example.ui.auth

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Commute
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.data.model.AppLanguage
import com.example.ui.components.DesiRideTopAppBar
import com.example.ui.state.LocalizedCopy
import com.example.ui.state.localizedCopy
import com.example.util.NetworkHelper
import com.example.util.SafeLogger
import com.google.android.gms.auth.api.identity.GetSignInIntentRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

enum class AuthFailureKind {
  USER_CANCELLED,
  CONFIG_OR_SHA1_ERROR,
  NETWORK_ERROR,
  CONSENT_OR_PROVIDER_ERROR,
  NO_GOOGLE_ACCOUNT,
  GENERIC_ERROR,
}

data class AuthDiagnosticError(
  val kind: AuthFailureKind,
  val message: String,
  val technicalDetail: String? = null,
)

internal tailrec fun Context?.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

internal fun shouldAutoRedirectToPhoneFallback(
  @Suppress("UNUSED_PARAMETER") error: AuthDiagnosticError
): Boolean = false

@Suppress("DiscouragedApi")
internal fun resolveDefaultWebClientId(context: Context): String? {
  val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
  if (resId == 0) return null
  return runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
}

internal fun formatBytesAsSha1(bytes: ByteArray): String =
  MessageDigest.getInstance("SHA-1")
    .digest(bytes)
    .joinToString(":") { "%02X".format(it) }

@Suppress("DEPRECATION")
internal fun readAppSigningSha1(context: Context): String? =
  runCatching {
    val pm = context.packageManager
    val pkg = context.packageName
    val certBytes: ByteArray? =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        val signingInfo = info.signingInfo
        val sig =
          if (signingInfo?.hasMultipleSigners() == true) {
            signingInfo.apkContentsSigners.firstOrNull()
          } else {
            signingInfo?.signingCertificateHistory?.firstOrNull()
          }
        sig?.toByteArray()
      } else {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
        info.signatures?.firstOrNull()?.toByteArray()
      }
    certBytes?.let { formatBytesAsSha1(it) }
  }.getOrNull()

/**
 * Classifies [GetCredentialCancellationException] messages so real Play Services / SHA-1 /
 * HyperOS failures are never silently swallowed as plain user cancellations.
 */
internal fun classifyCredentialCancellation(
  rawMessage: String?,
  copy: LocalizedCopy,
): AuthDiagnosticError {
  val msg = rawMessage.orEmpty().trim()
  val lower = msg.lowercase()
  val isConfigError =
    lower.contains("28444") ||
      lower.contains("developer") ||
      lower.contains("console") ||
      lower.contains("sha") ||
      lower.contains("signature") ||
      lower.contains("misconfig") ||
      lower.contains("cannot find a matching") ||
      lower.contains("reauth") ||
      lower.contains("credential manager") ||
      lower.contains("10:") ||
      lower.contains("[10]") ||
      lower.contains("28436") ||
      lower.contains("16:")

  if (isConfigError) {
    return AuthDiagnosticError(
      kind = AuthFailureKind.CONFIG_OR_SHA1_ERROR,
      message = copy.authDeveloperErrorDetail,
      technicalDetail = msg.ifBlank { null },
    )
  }

  if (lower.contains("network") || lower.contains("timeout") || lower.contains("offline")) {
    return AuthDiagnosticError(
      kind = AuthFailureKind.NETWORK_ERROR,
      message = copy.authNetworkErrorDetail,
      technicalDetail = msg.ifBlank { null },
    )
  }

  return AuthDiagnosticError(
    kind = AuthFailureKind.USER_CANCELLED,
    message = copy.authCancelDiagnosticHint,
    technicalDetail = msg.ifBlank { null },
  )
}

internal fun describeGoogleApiStatusCode(
  statusCode: Int,
  rawMessage: String?,
  copy: LocalizedCopy,
): AuthDiagnosticError =
  when (statusCode) {
    CommonStatusCodes.DEVELOPER_ERROR,
    10 ->
      AuthDiagnosticError(
        kind = AuthFailureKind.CONFIG_OR_SHA1_ERROR,
        message = copy.authDeveloperErrorDetail,
        technicalDetail = "ApiException code=$statusCode ${rawMessage.orEmpty()}".trim(),
      )
    12500 ->
      AuthDiagnosticError(
        kind = AuthFailureKind.CONSENT_OR_PROVIDER_ERROR,
        message = copy.authConsentErrorDetail,
        technicalDetail = "ApiException code=$statusCode ${rawMessage.orEmpty()}".trim(),
      )
    12501 ->
      AuthDiagnosticError(
        kind = AuthFailureKind.USER_CANCELLED,
        message = copy.authCancelDiagnosticHint,
        technicalDetail = "ApiException code=12501 (cancelled)",
      )
    CommonStatusCodes.NETWORK_ERROR,
    CommonStatusCodes.TIMEOUT ->
      AuthDiagnosticError(
        kind = AuthFailureKind.NETWORK_ERROR,
        message = copy.authNetworkErrorDetail,
        technicalDetail = "ApiException code=$statusCode ${rawMessage.orEmpty()}".trim(),
      )
    else ->
      AuthDiagnosticError(
        kind = AuthFailureKind.GENERIC_ERROR,
        message = rawMessage?.takeIf { it.isNotBlank() } ?: "Google Sign-In failed (code $statusCode)",
        technicalDetail = "ApiException code=$statusCode",
      )
  }

fun attemptAutoSignIn(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: () -> Unit,
  onUnauthenticated: () -> Unit,
  scope: CoroutineScope,
): Job? {
  if (Firebase.auth.currentUser != null) {
    onAuthSuccess()
    return null
  }
  val activity =
    context.findActivity()
      ?: run {
        onUnauthenticated()
        return null
      }
  val clientId =
    resolveDefaultWebClientId(context)
      ?: run {
        onUnauthenticated()
        return null
      }

  val googleIdOption =
    GetGoogleIdOption.Builder()
      .setFilterByAuthorizedAccounts(true)
      .setServerClientId(clientId)
      .setAutoSelectEnabled(true)
      .build()

  val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
  return scope.launch {
    try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onAuthSuccess()
      } else {
        onUnauthenticated()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: NoCredentialException) {
      onUnauthenticated()
    } catch (_: Exception) {
      onUnauthenticated()
    }
  }
}

fun onGoogleSignInClicked(
  context: Context,
  credentialManager: CredentialManager,
  copy: LocalizedCopy,
  onAuthSuccess: () -> Unit,
  onAuthError: (AuthDiagnosticError) -> Unit,
  scope: CoroutineScope,
  onAuthCancelled: (AuthDiagnosticError) -> Unit = {},
) {
  val activity =
    context.findActivity()
      ?: run {
        onAuthError(
          AuthDiagnosticError(
            kind = AuthFailureKind.GENERIC_ERROR,
            message = "Unable to launch Google Sign-In without an Activity context",
          )
        )
        return
      }
  val clientId =
    resolveDefaultWebClientId(context)
      ?: run {
        onAuthError(
          AuthDiagnosticError(
            kind = AuthFailureKind.CONFIG_OR_SHA1_ERROR,
            message = "Google Sign-In configuration missing: default_web_client_id not found",
          )
        )
        return
      }

  val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
  val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
  scope.launch {
    try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onAuthSuccess()
      } else {
        onAuthError(
          AuthDiagnosticError(
            kind = AuthFailureKind.GENERIC_ERROR,
            message = "Unexpected credential type: ${cred.type}",
          )
        )
      }
    } catch (e: GetCredentialCancellationException) {
      SafeLogger.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
      val diag = classifyCredentialCancellation(e.message, copy)
      if (diag.kind == AuthFailureKind.USER_CANCELLED) {
        onAuthCancelled(diag)
      } else {
        onAuthError(diag)
      }
    } catch (e: NoCredentialException) {
      SafeLogger.w(TAG, "No Google account available on device: ${e.message}", e)
      onAuthError(
        AuthDiagnosticError(
          kind = AuthFailureKind.NO_GOOGLE_ACCOUNT,
          message = "No Google account found on this device. Please add one in Settings.",
          technicalDetail = e.message,
        )
      )
    } catch (e: FirebaseAuthException) {
      SafeLogger.e(TAG, "Firebase Auth failed (${e.errorCode}): ${e.message}", e)
      onAuthError(
        AuthDiagnosticError(
          kind = AuthFailureKind.CONSENT_OR_PROVIDER_ERROR,
          message = e.localizedMessage ?: "Firebase Sign-In failed (${e.errorCode})",
          technicalDetail = "FirebaseAuthException: ${e.errorCode}",
        )
      )
    } catch (e: GetCredentialException) {
      SafeLogger.e(TAG, "Credential Manager failed: ${e.type} - ${e.message}", e)
      val diag = classifyCredentialCancellation(e.message, copy)
      onAuthError(
        if (diag.kind == AuthFailureKind.USER_CANCELLED) {
          AuthDiagnosticError(
            kind = AuthFailureKind.CONFIG_OR_SHA1_ERROR,
            message = e.localizedMessage ?: copy.authCancelDiagnosticHint,
            technicalDetail = "${e.type}: ${e.message.orEmpty()}".trim(),
          )
        } else {
          diag
        }
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      SafeLogger.e(TAG, "Google Sign-In failed", e)
      onAuthError(
        AuthDiagnosticError(
          kind = AuthFailureKind.GENERIC_ERROR,
          message = e.localizedMessage ?: "Sign in failed",
          technicalDetail = e::class.java.simpleName,
        )
      )
    }
  }
}

fun signOutFromGoogle(
  credentialManager: CredentialManager,
  scope: CoroutineScope,
  onSignOutComplete: () -> Unit = {},
) {
  scope.launch {
    withContext(NonCancellable) {
      try {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      } catch (_: Exception) {
        SafeLogger.w(TAG, "Failed to clear credential state")
      } finally {
        Firebase.auth.signOut()
        onSignOutComplete()
      }
    }
  }
}

@Suppress("DEPRECATION")
@Composable
fun AuthScreen(
  language: AppLanguage,
  onToggleLanguage: () -> Unit,
  onAuthSuccess: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val copy = remember(language) { localizedCopy(language) }
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val snackbarHostState = remember { SnackbarHostState() }
  val appSha1 = remember(context) { readAppSigningSha1(context) }

  var isLoading by remember { mutableStateOf(false) }
  var autoSignInJob by remember { mutableStateOf<Job?>(null) }
  var diagnosticError by remember { mutableStateOf<AuthDiagnosticError?>(null) }
  var showClassicFallback by remember { mutableStateOf(false) }
  var showPhoneFallback by remember { mutableStateOf(false) }
  var cancelCount by remember { mutableIntStateOf(0) }

  fun handleSignInFailure(err: AuthDiagnosticError, isCancellation: Boolean = false) {
    isLoading = false
    if (isCancellation) {
      cancelCount += 1
    }
    diagnosticError = err
    showClassicFallback = true
    if (shouldAutoRedirectToPhoneFallback(err)) {
      showPhoneFallback = true
    }
  }

  val gisSignInClient = remember(context) { Identity.getSignInClient(context) }

  val classicGoogleSignInLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
      try {
        val credential = gisSignInClient.getSignInCredentialFromIntent(result.data)
        val idToken = credential.googleIdToken
        if (idToken.isNullOrBlank()) {
          handleSignInFailure(
            AuthDiagnosticError(
              kind = AuthFailureKind.CONFIG_OR_SHA1_ERROR,
              message = copy.authDeveloperErrorDetail,
              technicalDetail = "Missing googleIdToken from Google Identity Sign-In",
            )
          )
          return@rememberLauncherForActivityResult
        }
        scope.launch {
          try {
            Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
            isLoading = false
            onAuthSuccess()
          } catch (e: CancellationException) {
            throw e
          } catch (e: FirebaseAuthException) {
            handleSignInFailure(
              AuthDiagnosticError(
                kind = AuthFailureKind.CONSENT_OR_PROVIDER_ERROR,
                message = e.localizedMessage ?: copy.authConsentErrorDetail,
                technicalDetail = "FirebaseAuthException: ${e.errorCode}",
              )
            )
          } catch (e: Exception) {
            handleSignInFailure(
              AuthDiagnosticError(
                kind = AuthFailureKind.GENERIC_ERROR,
                message = e.localizedMessage ?: "Sign in failed",
                technicalDetail = e::class.java.simpleName,
              )
            )
          }
        }
      } catch (e: ApiException) {
        SafeLogger.w(TAG, "Google Identity Sign-In failed (${e.statusCode}): ${e.message}", e)
        val diag = describeGoogleApiStatusCode(e.statusCode, e.message, copy)
        handleSignInFailure(diag, isCancellation = diag.kind == AuthFailureKind.USER_CANCELLED)
      } catch (e: Exception) {
        SafeLogger.e(TAG, "Google Identity Sign-In unexpected error", e)
        handleSignInFailure(
          AuthDiagnosticError(
            kind = AuthFailureKind.GENERIC_ERROR,
            message = e.localizedMessage ?: "Classic Google Sign-In failed",
            technicalDetail = e::class.java.simpleName,
          )
        )
      }
    }

  fun launchClassicGoogleSignIn() {
    val clientId = resolveDefaultWebClientId(context)
    if (clientId == null) {
      diagnosticError =
        AuthDiagnosticError(
          kind = AuthFailureKind.CONFIG_OR_SHA1_ERROR,
          message = "Google Sign-In configuration missing: default_web_client_id not found",
        )
      return
    }
    if (!NetworkHelper.isOnline(context)) {
      diagnosticError =
        AuthDiagnosticError(
          kind = AuthFailureKind.NETWORK_ERROR,
          message = copy.offlineErrorMessage,
        )
      return
    }
    isLoading = true
    diagnosticError = null
    val request =
      GetSignInIntentRequest.builder()
        .setServerClientId(clientId)
        .build()
    gisSignInClient
      .getSignInIntent(request)
      .addOnSuccessListener { pendingIntent ->
        try {
          val intentSenderRequest = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
          classicGoogleSignInLauncher.launch(intentSenderRequest)
        } catch (e: Exception) {
          SafeLogger.e(TAG, "Failed to launch Google Identity Sign-In intent", e)
          handleSignInFailure(
            AuthDiagnosticError(
              kind = AuthFailureKind.GENERIC_ERROR,
              message = e.localizedMessage ?: "Failed to open Google account picker",
              technicalDetail = e::class.java.simpleName,
            )
          )
        }
      }
      .addOnFailureListener { e ->
        if (e is ApiException) {
          SafeLogger.w(TAG, "getSignInIntent failed (${e.statusCode}): ${e.message}", e)
          val diag = describeGoogleApiStatusCode(e.statusCode, e.message, copy)
          handleSignInFailure(diag, isCancellation = diag.kind == AuthFailureKind.USER_CANCELLED)
        } else {
          SafeLogger.e(TAG, "getSignInIntent failed", e)
          handleSignInFailure(
            AuthDiagnosticError(
              kind = AuthFailureKind.GENERIC_ERROR,
              message = e.localizedMessage ?: "Failed to start Google Sign-In",
              technicalDetail = e::class.java.simpleName,
            )
          )
        }
      }
  }

  LaunchedEffect(Unit) {
    autoSignInJob =
      attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = onAuthSuccess,
        onUnauthenticated = {},
        scope = scope,
      )
  }

  if (showPhoneFallback) {
    PhoneOtpFallbackScreen(
      language = language,
      onToggleLanguage = onToggleLanguage,
      onBackToGoogleSignIn = { showPhoneFallback = false },
      onAuthSuccess = onAuthSuccess,
      googleFailureReason = diagnosticError,
      onTryClassicGoogleSignIn = {
        showPhoneFallback = false
        launchClassicGoogleSignIn()
      },
      modifier = modifier,
    )
    return
  }

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("auth_screen"),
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
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(80.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Commute,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
              )
            }
          }

          Text(
            text = copy.authWelcomeTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
          )

          Text(
            text = copy.authWelcomeSubtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )

          val activeError = diagnosticError
          if (activeError != null) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
              modifier = Modifier.fillMaxWidth().testTag("auth_error_card"),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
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
                  style = MaterialTheme.typography.bodyMedium,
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
                    (activeError.kind == AuthFailureKind.CONFIG_OR_SHA1_ERROR ||
                      activeError.kind == AuthFailureKind.CONSENT_OR_PROVIDER_ERROR ||
                      activeError.kind == AuthFailureKind.USER_CANCELLED)
                ) {
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Column(
                      modifier = Modifier.padding(10.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Text(
                        text = copy.authSha1MismatchTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      Text(
                        text = copy.authRetryHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Text(
                        text = appSha1,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("auth_sha1_value"),
                      )
                      OutlinedButton(
                        onClick = {
                          val clipboard =
                            context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                          clipboard?.setPrimaryClip(ClipData.newPlainText("Desiride SHA-1", appSha1))
                          scope.launch { snackbarHostState.showSnackbar(copy.authSha1CopiedToast) }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier =
                          Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("copy_sha1_button"),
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
            }
          }

          Spacer(modifier = Modifier.height(4.dp))

          Button(
            onClick = {
              if (isLoading) return@Button
              // Cancel any background auto-sign-in call so two Credential Manager requests do not collide
              autoSignInJob?.cancel()
              autoSignInJob = null
              if (!NetworkHelper.isOnline(context)) {
                diagnosticError =
                  AuthDiagnosticError(
                    kind = AuthFailureKind.NETWORK_ERROR,
                    message = copy.offlineErrorMessage,
                  )
                scope.launch { snackbarHostState.showSnackbar(copy.offlineErrorMessage) }
                return@Button
              }
              diagnosticError = null
              isLoading = true
              onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                copy = copy,
                onAuthSuccess = {
                  isLoading = false
                  onAuthSuccess()
                },
                onAuthError = { err ->
                  handleSignInFailure(err)
                },
                scope = scope,
                onAuthCancelled = { diag ->
                  handleSignInFailure(diag, isCancellation = true)
                },
              )
            },
            enabled = !isLoading,
            shape = RoundedCornerShape(16.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("google_sign_in_button"),
          ) {
            if (isLoading) {
              CircularProgressIndicator(
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = copy.authSigningInLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.AccountCircle,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = copy.authGoogleButton,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          if (showClassicFallback || cancelCount > 0) {
            OutlinedButton(
              onClick = { if (!isLoading) launchClassicGoogleSignIn() },
              enabled = !isLoading,
              shape = RoundedCornerShape(16.dp),
              border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
              contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .heightIn(min = 50.dp)
                  .testTag("classic_google_sign_in_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.AccountCircle,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = copy.authClassicGoogleButton,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("zero_cost_verification_note"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.PhoneAndroid,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = copy.zeroCostVerificationNote,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}
