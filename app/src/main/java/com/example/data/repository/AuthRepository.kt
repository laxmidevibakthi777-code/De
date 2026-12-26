package com.example.data.repository

import android.content.Context
import androidx.annotation.Keep
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

class PhoneAlreadyLinkedException :
  IllegalStateException(
    "Unable to link this mobile number right now. Please try another number or sign in to your existing account."
  )

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
  val userId: String = "",
  val verifiedPhoneNumber: String = "",
  val fullName: String = "",
  val selfiePhotoData: String = "",
  val biometricEnabled: Boolean = false,
  val fcmToken: String = "",
  val boundSubscriptionId: Long = 0L,
  val deviceId: String = "",
  val role: String = "rider",
  val driverStatus: String = "none",
  val accountStatus: String = "active",
  val blockReason: String = "",
  val blockedBy: String = "",
  @ServerTimestamp val blockedAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun isAccountBlocked(): Boolean = accountStatus == "blocked"
}

data class AccountBlockStatus(
  val blocked: Boolean = false,
  val reason: String = "",
  val verifiedPhoneNumber: String = "",
)

interface UserProfileGateway {
  suspend fun upsertVerifiedUserProfile(
    verifiedPhoneNumber: String,
    fullName: String,
    selfiePhotoData: String,
    biometricEnabled: Boolean,
    boundSubscriptionId: Int,
    deviceId: String,
    role: String = "rider",
  ): Result<Unit>

  suspend fun upgradeRoleToDriver(verifiedPhoneNumber: String): Result<Unit> = Result.success(Unit)

  suspend fun saveFcmToken(
    verifiedPhoneNumber: String,
    token: String,
  ): Result<Unit> = Result.success(Unit)

  suspend fun findExistingUserProfileForCurrentUser(): Result<UserProfileDoc?> =
    Result.success(null)

  suspend fun findAllUserProfilesForCurrentUser(): Result<List<UserProfileDoc>> =
    findExistingUserProfileForCurrentUser().map { listOfNotNull(it) }

  fun observeAccountBlockStatus(userId: String): Flow<AccountBlockStatus> =
    flowOf(AccountBlockStatus())
}

class AuthRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) : UserProfileGateway {

  constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

  private fun requireUserId(): String {
    return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("User must be signed in with Google before profile sync.")
  }

  override suspend fun upsertVerifiedUserProfile(
    verifiedPhoneNumber: String,
    fullName: String,
    selfiePhotoData: String,
    biometricEnabled: Boolean,
    boundSubscriptionId: Int,
    deviceId: String,
    role: String,
  ): Result<Unit> {
    val path = "$COLLECTION_USERS/$verifiedPhoneNumber"
    return try {
      val uid = requireUserId()
      val cleanName = fullName.trim()
      require(verifiedPhoneNumber.startsWith("+") && verifiedPhoneNumber.length in 10..16) {
        "Verified phone number must be E.164 format"
      }
      require(cleanName.length in 2..80) { "Full name must be 2–80 characters" }
      require(deviceId.isNotBlank()) { "Device ID must not be blank" }

      val docRef = db.collection(COLLECTION_USERS).document(verifiedPhoneNumber)
      val existingDocs =
        withTimeout(FIRESTORE_SYNC_TIMEOUT_MS) {
          db.collection(COLLECTION_USERS).whereEqualTo("userId", uid).get().await()
        }
      val existsForUser = existingDocs.documents.any { it.id == verifiedPhoneNumber }

      if (existsForUser) {
        val updateMap =
          mutableMapOf<String, Any>(
            "fullName" to cleanName,
            "biometricEnabled" to biometricEnabled,
            "boundSubscriptionId" to boundSubscriptionId.toLong(),
            "deviceId" to deviceId,
            "role" to role,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (selfiePhotoData.isNotBlank()) {
          updateMap["selfiePhotoData"] = selfiePhotoData
        }
        withTimeout(FIRESTORE_SYNC_TIMEOUT_MS) {
          docRef.update(updateMap).await()
        }
      } else {
        val createMap =
          mutableMapOf<String, Any>(
            "userId" to uid,
            "verifiedPhoneNumber" to verifiedPhoneNumber,
            "fullName" to cleanName,
            "biometricEnabled" to biometricEnabled,
            "boundSubscriptionId" to boundSubscriptionId.toLong(),
            "deviceId" to deviceId,
            "role" to role,
            "driverStatus" to "none",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (selfiePhotoData.isNotBlank()) {
          createMap["selfiePhotoData"] = selfiePhotoData
        }
        if (com.example.data.remote.BackendCutoverConfig.USE_HARDENED_SCHEMA_INLINE_CONSENT) {
          createMap["termsAccepted"] = true
          createMap["termsVersion"] = com.example.ui.legal.LegalPolicies.TERMS_VERSION
          createMap["privacyPolicyVersion"] =
            com.example.ui.legal.LegalPolicies.PRIVACY_POLICY_VERSION
          createMap["consentTimestamp"] = FieldValue.serverTimestamp()
        }
        withTimeout(FIRESTORE_SYNC_TIMEOUT_MS) {
          docRef.set(createMap).await()
        }
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: FirebaseFirestoreException) {
      handleFirestoreError(e, OperationType.WRITE, path)
      val mapped =
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
          PhoneAlreadyLinkedException()
        } else {
          e
        }
      Result.failure(mapped)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override suspend fun upgradeRoleToDriver(verifiedPhoneNumber: String): Result<Unit> {
    val cleanPhone = verifiedPhoneNumber.trim()
    val path = "$COLLECTION_USERS/$cleanPhone"
    return try {
      requireUserId()
      require(cleanPhone.startsWith("+") && cleanPhone.length in 10..16) {
        "Verified phone number must be E.164 format"
      }
      withTimeout(FIRESTORE_SYNC_TIMEOUT_MS) {
        db.collection(COLLECTION_USERS)
          .document(cleanPhone)
          .update(
            mapOf(
              "role" to "driver",
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun saveFcmToken(
    verifiedPhoneNumber: String,
    token: String,
  ): Result<Unit> {
    val cleanPhone = verifiedPhoneNumber.trim()
    val cleanToken = token.trim().take(512)
    val path = "$COLLECTION_USERS/$cleanPhone"
    return try {
      requireUserId()
      if (!cleanPhone.startsWith("+") || cleanPhone.length !in 10..16 || cleanToken.isBlank()) {
        return Result.success(Unit)
      }
      withTimeout(FIRESTORE_SYNC_TIMEOUT_MS) {
        db.collection(COLLECTION_USERS)
          .document(cleanPhone)
          .update(
            mapOf(
              "fcmToken" to cleanToken,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun findAllUserProfilesForCurrentUser(): Result<List<UserProfileDoc>> {
    return try {
      val uid = requireUserId()
      val query = db.collection(COLLECTION_USERS).whereEqualTo("userId", uid)
      val snapshot =
        try {
          withTimeout(FIRESTORE_SYNC_TIMEOUT_MS) {
            query.get(Source.SERVER).await()
          }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
          withTimeout(CACHE_LOOKUP_TIMEOUT_MS) {
            query.get(Source.CACHE).await()
          }
        } catch (e: FirebaseFirestoreException) {
          if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
          ) {
            withTimeout(CACHE_LOOKUP_TIMEOUT_MS) {
              query.get(Source.CACHE).await()
            }
          } else {
            throw e
          }
        }
      val profiles =
        snapshot.documents
          .mapNotNull { doc ->
            doc.toObject(UserProfileDoc::class.java)?.let { p ->
              if (p.verifiedPhoneNumber.isBlank()) p.copy(verifiedPhoneNumber = doc.id) else p
            }
          }
          .sortedWith(
            compareByDescending<UserProfileDoc> { it.role == "driver" }
              .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
          )
      Result.success(profiles)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, COLLECTION_USERS)
      Result.failure(e)
    }
  }

  override suspend fun findExistingUserProfileForCurrentUser(): Result<UserProfileDoc?> {
    return findAllUserProfilesForCurrentUser().map { it.firstOrNull() }
  }

  override fun observeAccountBlockStatus(
    userId: String,
  ): Flow<AccountBlockStatus> =
    callbackFlow {
      val cleanUid = userId.trim()
      if (cleanUid.isBlank()) {
        trySend(AccountBlockStatus())
        close()
        return@callbackFlow
      }

      val lock = Any()
      var markerBlocked = false
      var markerReason = ""
      var markerPhone = ""
      var userDocBlocked = false
      var userDocReason = ""
      var userDocPhone = ""

      fun emitCombined() {
        val blocked = markerBlocked || userDocBlocked
        val reason =
          when {
            markerReason.isNotBlank() -> markerReason
            userDocReason.isNotBlank() -> userDocReason
            else -> ""
          }
        val phone =
          when {
            userDocPhone.isNotBlank() -> userDocPhone
            markerPhone.isNotBlank() -> markerPhone
            else -> ""
          }
        trySend(
          AccountBlockStatus(
            blocked = blocked,
            reason = reason,
            verifiedPhoneNumber = phone,
          )
        )
      }

      val markerReg =
        db.collection(COLLECTION_BLOCKED_USERS)
          .document(cleanUid)
          .addSnapshotListener { snapshot, error ->
            if (error != null) {
              if (auth.currentUser?.uid == cleanUid) {
                handleFirestoreError(error, OperationType.GET, "$COLLECTION_BLOCKED_USERS/$cleanUid")
              }
              return@addSnapshotListener
            }
            synchronized(lock) {
              markerBlocked = snapshot != null && snapshot.exists()
              markerReason = snapshot?.getString("reason").orEmpty()
              markerPhone = snapshot?.getString("verifiedPhoneNumber").orEmpty()
              emitCombined()
            }
          }

      val userReg =
        db.collection(COLLECTION_USERS)
          .whereEqualTo("userId", cleanUid)
          .addSnapshotListener { snapshot, error ->
            if (error != null) {
              if (auth.currentUser?.uid == cleanUid) {
                handleFirestoreError(error, OperationType.LIST, COLLECTION_USERS)
              }
              return@addSnapshotListener
            }
            synchronized(lock) {
              val blockedDoc =
                snapshot?.documents?.firstOrNull { doc ->
                  doc.getString("accountStatus") == "blocked"
                }
              userDocBlocked = blockedDoc != null
              userDocReason = blockedDoc?.getString("blockReason").orEmpty()
              userDocPhone =
                blockedDoc?.getString("verifiedPhoneNumber").orEmpty().ifBlank {
                  blockedDoc?.id.orEmpty()
                }
              emitCombined()
            }
          }

      awaitClose {
        markerReg.remove()
        userReg.remove()
      }
    }

  private companion object {
    const val COLLECTION_USERS = "users"
    const val COLLECTION_BLOCKED_USERS = "blocked_users"
    const val FIRESTORE_SYNC_TIMEOUT_MS = 10_000L
    const val CACHE_LOOKUP_TIMEOUT_MS = 3_000L
  }
}
