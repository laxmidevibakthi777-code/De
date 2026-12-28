package com.example.data.repository

import android.content.Context
import androidx.annotation.Keep
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.remote.BackendCutoverConfig
import com.example.data.remote.CloudFunctionsClient
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.util.PhoneNumberHintHelper
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class AdminUserDoc(
  val userId: String = "",
  val verifiedPhoneNumber: String = "",
  val fullName: String = "",
  val selfiePhotoData: String? = null,
  val biometricEnabled: Boolean = false,
  val boundSubscriptionId: Int = 0,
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

interface AdminPortalGateway {
  fun observeAllUsers(): Flow<List<AdminUserDoc>>

  fun observeAllRides(): Flow<List<RideDoc>>

  suspend fun updateUserRoleAndStatus(
    verifiedPhoneNumber: String,
    role: String,
    driverStatus: String,
  ): Result<Unit>

  suspend fun setUserBlocked(
    verifiedPhoneNumber: String,
    targetUserId: String,
    blocked: Boolean,
    reason: String = "",
  ): Result<Unit> = Result.success(Unit)

  suspend fun updateRideStatus(
    rideId: String,
    newStatus: RideLifecycleStatus,
  ): Result<Unit>

  fun observeVerificationConfig(): Flow<VerificationPublicConfig> =
    flowOf(VerificationPublicConfig())

  suspend fun saveVerificationConfig(
    missedCallEnabled: Boolean,
    rawDidNumber: String,
  ): Result<VerificationPublicConfig> =
    Result.success(VerificationPublicConfig(missedCallEnabled, rawDidNumber))

  suspend fun rotateMissedCallWebhookSecret(): Result<RotatedWebhookSecretResult> =
    Result.failure(UnsupportedOperationException("Secret rotation requires Firebase backend."))
}

class AdminPortalRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
  private val functionsClient: CloudFunctionsClient = CloudFunctionsClient(),
) : AdminPortalGateway {

  constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

  private fun requireSignedInAdmin(): String {
    val user = auth.currentUser
      ?: throw IllegalStateException("Admin must be signed in.")
    val email = user.email.orEmpty()
    if (!user.isEmailVerified || !email.equals(DriverKycRepository.ADMIN_EMAIL, ignoreCase = true)) {
      throw SecurityException("Unauthorized admin access attempt.")
    }
    return user.uid
  }

  override fun observeAllUsers(): Flow<List<AdminUserDoc>> = callbackFlow {
    val user = auth.currentUser
    if (user == null || !user.isEmailVerified || !user.email.orEmpty().equals(DriverKycRepository.ADMIN_EMAIL, ignoreCase = true)) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }

    val registration =
      db.collection(DriverKycRepository.COLLECTION_USERS)
        .limit(MAX_ADMIN_DOCS_LIMIT)
        .addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (auth.currentUser != null) {
              handleFirestoreError(error, OperationType.LIST, DriverKycRepository.COLLECTION_USERS)
            }
            close(error)
            return@addSnapshotListener
          }

          val users =
            snapshot?.documents
              ?.mapNotNull { doc ->
                runCatching {
                  doc.toObject(AdminUserDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.getOrNull()
                  ?.let { u ->
                    if (u.verifiedPhoneNumber.isBlank()) u.copy(verifiedPhoneNumber = doc.id)
                    else u
                  }
              }
              ?.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
              .orEmpty()
          trySend(users)
        }

    awaitClose { registration.remove() }
  }

  override fun observeAllRides(): Flow<List<RideDoc>> = callbackFlow {
    val user = auth.currentUser
    if (user == null || !user.isEmailVerified || !user.email.orEmpty().equals(DriverKycRepository.ADMIN_EMAIL, ignoreCase = true)) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }

    val registration =
      db.collection(RideRepository.COLLECTION_RIDES)
        .limit(MAX_ADMIN_DOCS_LIMIT)
        .addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (auth.currentUser != null) {
              handleFirestoreError(error, OperationType.LIST, RideRepository.COLLECTION_RIDES)
            }
            close(error)
            return@addSnapshotListener
          }

          val rides =
            snapshot?.documents
              ?.mapNotNull { doc ->
                runCatching {
                  doc.toObject(RideDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.getOrNull()
                  ?.let { ride ->
                    if (ride.rideId.isBlank()) ride.copy(rideId = doc.id) else ride
                  }
              }
              ?.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.departureTimestamp }
              .orEmpty()
          trySend(rides)
        }

    awaitClose { registration.remove() }
  }

  override suspend fun updateUserRoleAndStatus(
    verifiedPhoneNumber: String,
    role: String,
    driverStatus: String,
  ): Result<Unit> {
    val cleanPhone = verifiedPhoneNumber.trim()
    val path = "${DriverKycRepository.COLLECTION_USERS}/$cleanPhone"
    return try {
      requireSignedInAdmin()
      require(role in VALID_ROLES) { "Invalid role: $role" }
      require(driverStatus in VALID_DRIVER_STATUSES) { "Invalid driver status: $driverStatus" }
      require(cleanPhone.matches(Regex("^\\+[0-9]{10,15}$"))) { "Invalid phone ID." }

      db.collection(DriverKycRepository.COLLECTION_USERS)
        .document(cleanPhone)
        .update(
          mapOf(
            "role" to role,
            "driverStatus" to driverStatus,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun setUserBlocked(
    verifiedPhoneNumber: String,
    targetUserId: String,
    blocked: Boolean,
    reason: String,
  ): Result<Unit> {
    val cleanPhone = verifiedPhoneNumber.trim()
    val path = "${DriverKycRepository.COLLECTION_USERS}/$cleanPhone"
    return try {
      val adminUid = requireSignedInAdmin()
      require(cleanPhone.matches(Regex("^\\+[0-9]{10,15}$"))) { "Invalid phone ID." }

      val userRef = db.collection(DriverKycRepository.COLLECTION_USERS).document(cleanPhone)
      val resolvedTargetUid =
        targetUserId.trim().ifBlank {
          userRef.get().await().getString("userId").orEmpty().trim()
        }
      require(!(blocked && resolvedTargetUid.isNotBlank() && resolvedTargetUid == adminUid)) {
        "Cannot block your own active admin account."
      }

      val adminIdentifier =
        auth.currentUser?.email?.takeIf { it.isNotBlank() } ?: adminUid
      val cleanReason = if (blocked) reason.trim().take(300) else ""

      val batch = db.batch()
      if (blocked) {
        batch.update(
          userRef,
          mapOf(
            "accountStatus" to ACCOUNT_STATUS_BLOCKED,
            "blockReason" to cleanReason,
            "blockedBy" to adminIdentifier,
            "blockedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        if (resolvedTargetUid.isNotBlank()) {
          val blockedRef = db.collection(COLLECTION_BLOCKED_USERS).document(resolvedTargetUid)
          batch.set(
            blockedRef,
            mapOf(
              "userId" to resolvedTargetUid,
              "verifiedPhoneNumber" to cleanPhone,
              "reason" to cleanReason,
              "blockedBy" to adminIdentifier,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
      } else {
        batch.update(
          userRef,
          mapOf(
            "accountStatus" to ACCOUNT_STATUS_ACTIVE,
            "blockReason" to "",
            "blockedBy" to "",
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        if (resolvedTargetUid.isNotBlank()) {
          val otherBlockedProfile =
            db.collection(DriverKycRepository.COLLECTION_USERS)
              .whereEqualTo("userId", resolvedTargetUid)
              .limit(5L)
              .get()
              .await()
              .documents
              .any { doc ->
                doc.id != cleanPhone && doc.getString("accountStatus") == ACCOUNT_STATUS_BLOCKED
              }
          if (!otherBlockedProfile) {
            batch.delete(db.collection(COLLECTION_BLOCKED_USERS).document(resolvedTargetUid))
          }
        }
      }

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun updateRideStatus(
    rideId: String,
    newStatus: RideLifecycleStatus,
  ): Result<Unit> {
    val cleanId = rideId.trim()
    val path = "${RideRepository.COLLECTION_RIDES}/$cleanId"
    return try {
      requireSignedInAdmin()
      require(cleanId.isNotBlank()) { "Invalid ride ID." }
      require(newStatus == RideLifecycleStatus.CANCELLED || newStatus == RideLifecycleStatus.COMPLETED) {
        "Unsupported admin ride transition: ${newStatus.value}"
      }

      val rideRef = db.collection(RideRepository.COLLECTION_RIDES).document(cleanId)
      val currentStatus = rideRef.get().await().getString("status").orEmpty()
      if (newStatus == RideLifecycleStatus.COMPLETED && currentStatus == RideLifecycleStatus.ACTIVE.value) {
        rideRef
          .update(
            mapOf(
              "status" to RideLifecycleStatus.IN_PROGRESS.value,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }

      if (currentStatus != newStatus.value) {
        rideRef
          .update(
            mapOf(
              "status" to newStatus.value,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }

      val bookingsSnap = rideRef.collection(RideRepository.SUBCOLLECTION_BOOKINGS).get().await()
      val updates =
        bookingsSnap.documents.mapNotNull { doc ->
          val st = doc.getString("status").orEmpty()
          val targetStatus =
            when {
              st == "confirmed" || st == "accepted" -> "cancelled"
              newStatus == RideLifecycleStatus.COMPLETED && st == "onboard" -> "completed"
              else -> null
            }
          targetStatus?.let { Triple(doc.reference, doc.id, it to doc.getString("passengerPhone")?.trim().orEmpty()) }
        }

      if (updates.isNotEmpty()) {
        val batch = db.batch()
        updates.forEach { (ref, _, pair) ->
          batch.update(
            ref,
            mapOf(
              "status" to pair.first,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        batch.commit().await()

        updates.forEach { (_, bookingId, pair) ->
          val (targetStatus, phone) = pair
          if (phone.startsWith("+") && phone.length in 10..16) {
            runCatching {
              db.collection(DriverKycRepository.COLLECTION_USERS)
                .document(phone)
                .collection(RideRepository.SUBCOLLECTION_BOOKINGS)
                .document(bookingId)
                .update(
                  mapOf(
                    "status" to targetStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                  )
                )
                .await()
            }
          }
        }
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override fun observeVerificationConfig(): Flow<VerificationPublicConfig> = callbackFlow {
    val user = auth.currentUser
    if (user == null || !user.isEmailVerified || !user.email.orEmpty().equals(DriverKycRepository.ADMIN_EMAIL, ignoreCase = true)) {
      trySend(VerificationPublicConfig())
      close()
      return@callbackFlow
    }

    val reg =
      db.collection(PhoneVerificationRepository.COLLECTION_APP_CONFIG)
        .document(PhoneVerificationRepository.DOC_VERIFICATION)
        .addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (auth.currentUser != null) {
              handleFirestoreError(
                error,
                OperationType.GET,
                "${PhoneVerificationRepository.COLLECTION_APP_CONFIG}/${PhoneVerificationRepository.DOC_VERIFICATION}",
              )
            }
            trySend(VerificationPublicConfig())
            return@addSnapshotListener
          }
          if (snapshot == null || !snapshot.exists()) {
            trySend(VerificationPublicConfig())
            return@addSnapshotListener
          }
          val enabled = snapshot.getBoolean("missedCallEnabled") == true
          val did =
            PhoneNumberHintHelper.normalizeMissedCallDidInput(
              snapshot.getString("missedCallDidDisplay").orEmpty()
            )
          trySend(
            VerificationPublicConfig(
              missedCallEnabled = enabled,
              missedCallDidDisplay = did,
            )
          )
        }

    awaitClose { reg.remove() }
  }

  override suspend fun saveVerificationConfig(
    missedCallEnabled: Boolean,
    rawDidNumber: String,
  ): Result<VerificationPublicConfig> {
    val path =
      "${PhoneVerificationRepository.COLLECTION_APP_CONFIG}/${PhoneVerificationRepository.DOC_VERIFICATION}"
    return try {
      val adminUid = requireSignedInAdmin()
      val normalizedDid = PhoneNumberHintHelper.normalizeMissedCallDidInput(rawDidNumber)
      require(!missedCallEnabled || normalizedDid.isNotBlank()) {
        "Enter a valid 10-digit Indian mobile or 1800 number to enable Missed Call verification."
      }

      db.collection(PhoneVerificationRepository.COLLECTION_APP_CONFIG)
        .document(PhoneVerificationRepository.DOC_VERIFICATION)
        .set(
          mapOf(
            "missedCallEnabled" to missedCallEnabled,
            "missedCallDidDisplay" to normalizedDid,
            "updatedBy" to adminUid,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      Result.success(
        VerificationPublicConfig(
          missedCallEnabled = missedCallEnabled,
          missedCallDidDisplay = normalizedDid,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override suspend fun rotateMissedCallWebhookSecret(): Result<RotatedWebhookSecretResult> {
    return try {
      requireSignedInAdmin()
      functionsClient.adminRotateMissedCallSecret().mapCatching { json ->
        val secret = json.optString("secret").trim()
        require(secret.isNotBlank()) { "Server did not return a webhook secret." }
        val projectId =
          runCatching { db.app.options.projectId }.getOrNull().orEmpty().trim()
        val serverUrl = json.optString("webhookUrl").trim()
        val fallbackUrl =
          if (projectId.isNotBlank()) {
            "https://${BackendCutoverConfig.CLOUD_FUNCTIONS_REGION}-$projectId.cloudfunctions.net/missedCallWebhook?secret=$secret"
          } else {
            ""
          }
        RotatedWebhookSecretResult(
          secret = secret,
          webhookUrl = serverUrl.ifBlank { fallbackUrl },
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private companion object {
    const val COLLECTION_BLOCKED_USERS = "blocked_users"
    const val ACCOUNT_STATUS_ACTIVE = "active"
    const val ACCOUNT_STATUS_BLOCKED = "blocked"
    const val MAX_ADMIN_DOCS_LIMIT = 100L
    val VALID_ROLES = setOf("rider", "driver")
    val VALID_DRIVER_STATUSES = setOf("none", "pending", "verified")
  }
}
