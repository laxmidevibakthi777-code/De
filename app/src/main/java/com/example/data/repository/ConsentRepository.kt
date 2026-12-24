package com.example.data.repository

import android.content.Context
import androidx.annotation.Keep
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.ui.legal.LegalPolicies
import com.example.util.SecureRandomIds
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

@Keep
@IgnoreExtraProperties
data class ConsentRecordDoc(
  val consentId: String = "",
  val userId: String = "",
  val role: String = "rider",
  val surface: String = "registration",
  val termsAccepted: Boolean = false,
  val termsVersion: String = LegalPolicies.TERMS_VERSION,
  val privacyPolicyVersion: String = LegalPolicies.PRIVACY_POLICY_VERSION,
  @ServerTimestamp val consentTimestamp: Timestamp? = null,
)

interface ConsentGateway {
  suspend fun recordConsent(
    role: String,
    surface: String,
    termsAccepted: Boolean,
    termsVersion: String = LegalPolicies.TERMS_VERSION,
    privacyPolicyVersion: String = LegalPolicies.PRIVACY_POLICY_VERSION,
  ): Result<String>
}

class ConsentRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) : ConsentGateway {

  constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

  private fun requireUserId(): String =
    auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("User must be signed in before recording consent.")

  override suspend fun recordConsent(
    role: String,
    surface: String,
    termsAccepted: Boolean,
    termsVersion: String,
    privacyPolicyVersion: String,
  ): Result<String> {
    val consentId = SecureRandomIds.generateConsentId()
    val path = "$COLLECTION_CONSENT_RECORDS/$consentId"
    return try {
      require(termsAccepted) {
        "Terms & Conditions and Privacy Policy consent is mandatory."
      }
      require(role == "rider" || role == "driver") { "Invalid consent role." }
      require(surface == "registration" || surface == "driver_kyc") { "Invalid consent surface." }
      require(termsVersion.isNotBlank() && privacyPolicyVersion.isNotBlank()) {
        "Policy version identifiers are required."
      }
      val uid = requireUserId()
      val payload =
        mapOf(
          "consentId" to consentId,
          "userId" to uid,
          "role" to role,
          "surface" to surface,
          "termsAccepted" to true,
          "termsVersion" to termsVersion,
          "privacyPolicyVersion" to privacyPolicyVersion,
          "consentTimestamp" to FieldValue.serverTimestamp(),
        )
      withTimeout(CONSENT_TIMEOUT_MS) {
        db.collection(COLLECTION_CONSENT_RECORDS).document(consentId).set(payload).await()
      }
      Result.success(consentId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  companion object {
    const val COLLECTION_CONSENT_RECORDS = "consent_records"
    const val CONSENT_TIMEOUT_MS = 10_000L
  }
}
