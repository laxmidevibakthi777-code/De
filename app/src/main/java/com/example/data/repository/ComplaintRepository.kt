package com.example.data.repository

import android.content.Context
import com.example.data.model.ComplaintDoc
import com.example.data.model.ComplaintDraft
import com.example.data.model.ComplaintStatus
import com.example.data.model.ComplaintValidation
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.util.SecureRandomIds
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

interface ComplaintGateway {
  fun observeMyComplaints(userId: String): Flow<List<ComplaintDoc>>

  fun observeAllComplaints(): Flow<List<ComplaintDoc>>

  suspend fun submitComplaint(draft: ComplaintDraft): Result<ComplaintDoc>

  suspend fun updateComplaintStatus(
    complaintId: String,
    newStatus: ComplaintStatus,
    adminNote: String,
  ): Result<Unit>
}

class ComplaintRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) : ComplaintGateway {

  constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

  private fun requireUserId(): String =
    auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("Please sign in before filing or viewing complaints.")

  private fun requireSignedInAdmin(): String {
    val user = auth.currentUser ?: throw IllegalStateException("Admin must be signed in.")
    val email = user.email.orEmpty()
    if (!user.isEmailVerified || !email.equals(DriverKycRepository.ADMIN_EMAIL, ignoreCase = true)) {
      throw SecurityException("Unauthorized admin complaint access.")
    }
    return user.uid
  }

  override fun observeMyComplaints(userId: String): Flow<List<ComplaintDoc>> = callbackFlow {
    if (userId.isBlank()) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }

    val query = db.collection(COLLECTION_COMPLAINTS).whereEqualTo("reporterUserId", userId)
    val registration =
      query.addSnapshotListener { snapshot, error ->
        if (error != null) {
          if (auth.currentUser?.uid == userId) {
            handleFirestoreError(error, OperationType.LIST, COLLECTION_COMPLAINTS)
          }
          close(error)
          return@addSnapshotListener
        }

        val items =
          snapshot?.documents
            ?.mapNotNull { doc ->
              runCatching {
                doc.toObject(
                  ComplaintDoc::class.java,
                  DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
              }.getOrNull()
                ?.let { if (it.complaintId.isBlank()) it.copy(complaintId = doc.id) else it }
            }
            ?.sortedByDescending { it.createdAt?.toDate()?.time ?: it.incidentTimeMs }
            .orEmpty()
        trySend(items)
      }

    awaitClose { registration.remove() }
  }

  override fun observeAllComplaints(): Flow<List<ComplaintDoc>> = callbackFlow {
    val user = auth.currentUser
    if (user == null ||
      !user.isEmailVerified ||
      !user.email.orEmpty().equals(DriverKycRepository.ADMIN_EMAIL, ignoreCase = true)
    ) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }

    val registration =
      db.collection(COLLECTION_COMPLAINTS)
        .addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (auth.currentUser != null) {
              handleFirestoreError(error, OperationType.LIST, COLLECTION_COMPLAINTS)
            }
            close(error)
            return@addSnapshotListener
          }

          val items =
            snapshot?.documents
              ?.mapNotNull { doc ->
                runCatching {
                  doc.toObject(
                    ComplaintDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                  )
                }.getOrNull()
                  ?.let { if (it.complaintId.isBlank()) it.copy(complaintId = doc.id) else it }
              }
              ?.sortedWith(
                compareByDescending<ComplaintDoc> {
                  when (it.resolvedStatus()) {
                    ComplaintStatus.OPEN -> 3
                    ComplaintStatus.REVIEWING -> 2
                    ComplaintStatus.RESOLVED -> 1
                    ComplaintStatus.DISMISSED -> 0
                  }
                }.thenByDescending {
                  when (it.resolvedSeverity().value) {
                    "urgent" -> 3
                    "high" -> 2
                    else -> 1
                  }
                }.thenByDescending { it.createdAt?.toDate()?.time ?: it.incidentTimeMs }
              )
              .orEmpty()
          trySend(items)
        }

    awaitClose { registration.remove() }
  }

  override suspend fun submitComplaint(draft: ComplaintDraft): Result<ComplaintDoc> {
    val complaintId = SecureRandomIds.generateComplaintId()
    val path = "$COLLECTION_COMPLAINTS/$complaintId"
    return try {
      val uid = requireUserId()
      val cleanRole = if (draft.reporterRole == "driver") "driver" else "rider"
      val cleanName = draft.reporterName.trim().ifBlank {
        if (cleanRole == "driver") "Driver" else "Rider"
      }.take(80)
      val cleanPhone = draft.reporterPhone.trim()
      require(ComplaintValidation.isValidPhone(cleanPhone)) {
        "Verified phone number is required to submit a complaint."
      }
      val cleanDesc = draft.description.trim()
      require(cleanDesc.length in ComplaintValidation.MIN_DESCRIPTION_LENGTH..ComplaintValidation.MAX_DESCRIPTION_LENGTH) {
        "Description must be between 10 and 1000 characters."
      }
      val cleanSummary = draft.rideSummary.trim().ifBlank { "General Safety Report" }.take(200)
      val cleanStatusSnapshot = draft.rideStatusSnapshot.trim().ifBlank { "general" }.take(40)
      val cleanAgainstRole =
        when (draft.againstRole) {
          "driver", "rider", "none" -> draft.againstRole
          else -> "none"
        }
      val cleanAgainstPhone = draft.againstPhone.trim().takeIf { ComplaintValidation.isValidPhone(it) }.orEmpty()
      val cleanRideId = draft.rideId.trim().takeIf { ComplaintValidation.isValidRideId(it) }.orEmpty()
      val cleanBookingId = draft.bookingId.trim().takeIf { ComplaintValidation.isValidRideId(it) }.orEmpty()
      val cleanVehicle = draft.vehicleNumber.trim().take(24)
      val cleanAgainstUid = draft.againstUserId.trim().take(128)
      val cleanAgainstName = draft.againstName.trim().take(80)
      val incidentTime = if (draft.incidentTimeMs > 0L) draft.incidentTimeMs else System.currentTimeMillis()

      val payload = mutableMapOf<String, Any>(
        "complaintId" to complaintId,
        "reporterUserId" to uid,
        "reporterRole" to cleanRole,
        "reporterName" to cleanName,
        "reporterPhone" to cleanPhone,
        "targetType" to draft.targetType.value,
        "rideSummary" to cleanSummary,
        "rideStatusSnapshot" to cleanStatusSnapshot,
        "againstRole" to cleanAgainstRole,
        "category" to draft.category.value,
        "severity" to draft.severity.value,
        "description" to cleanDesc,
        "incidentTimeMs" to incidentTime,
        "status" to ComplaintStatus.OPEN.value,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (cleanRideId.isNotEmpty()) payload["rideId"] = cleanRideId
      if (cleanBookingId.isNotEmpty()) payload["bookingId"] = cleanBookingId
      if (cleanVehicle.isNotEmpty()) payload["vehicleNumber"] = cleanVehicle
      if (cleanAgainstUid.isNotEmpty()) payload["againstUserId"] = cleanAgainstUid
      if (cleanAgainstName.isNotEmpty()) payload["againstName"] = cleanAgainstName
      if (cleanAgainstPhone.isNotEmpty()) payload["againstPhone"] = cleanAgainstPhone
      val lat = draft.incidentLat
      val lng = draft.incidentLng
      if (lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)) {
        payload["incidentLat"] = lat
        payload["incidentLng"] = lng
      }

      db.collection(COLLECTION_COMPLAINTS).document(complaintId).set(payload).await()

      Result.success(
        ComplaintDoc(
          complaintId = complaintId,
          reporterUserId = uid,
          reporterRole = cleanRole,
          reporterName = cleanName,
          reporterPhone = cleanPhone,
          targetType = draft.targetType.value,
          rideId = cleanRideId,
          bookingId = cleanBookingId,
          rideSummary = cleanSummary,
          rideStatusSnapshot = cleanStatusSnapshot,
          vehicleNumber = cleanVehicle,
          againstUserId = cleanAgainstUid,
          againstName = cleanAgainstName,
          againstPhone = cleanAgainstPhone,
          againstRole = cleanAgainstRole,
          category = draft.category.value,
          severity = draft.severity.value,
          description = cleanDesc,
          incidentLat = payload["incidentLat"] as? Double,
          incidentLng = payload["incidentLng"] as? Double,
          incidentTimeMs = incidentTime,
          status = ComplaintStatus.OPEN.value,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  override suspend fun updateComplaintStatus(
    complaintId: String,
    newStatus: ComplaintStatus,
    adminNote: String,
  ): Result<Unit> {
    val cleanId = complaintId.trim()
    val path = "$COLLECTION_COMPLAINTS/$cleanId"
    return try {
      val adminUid = requireSignedInAdmin()
      require(cleanId.matches(Regex("^[a-zA-Z0-9_\\-]{6,64}$"))) { "Invalid complaint ID." }
      val adminIdentifier = auth.currentUser?.email?.takeIf { it.isNotBlank() } ?: adminUid
      val cleanNote = adminNote.trim().take(ComplaintValidation.MAX_ADMIN_NOTE_LENGTH)

      db.collection(COLLECTION_COMPLAINTS)
        .document(cleanId)
        .update(
          mapOf(
            "status" to newStatus.value,
            "adminNote" to cleanNote,
            "reviewedBy" to adminIdentifier,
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

  companion object {
    const val COLLECTION_COMPLAINTS = "complaints"
  }
}
