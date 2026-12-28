package com.example.data.repository

import android.content.Context
import androidx.annotation.Keep
import com.example.data.model.VehicleType
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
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
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class DriverKycApplicationDoc(
  val userId: String = "",
  val verifiedPhoneNumber: String = "",
  val driverName: String = "",
  val villageName: String = "",
  val vehicleType: String = VehicleType.AUTO.name,
  val vehicleNumber: String = "",
  val licenseNumber: String = "",
  val selfiePhotoData: String = "",
  val vehiclePlatePhotoData: String = "",
  val idCardPhotoData: String = "",
  val status: String = "pending",
  val rejectionReason: String? = null,
  val reviewedBy: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun resolvedVehicleType(): VehicleType =
    VehicleType.entries.firstOrNull { it.name == vehicleType } ?: VehicleType.AUTO
}

data class DriverKycSubmission(
  val verifiedPhoneNumber: String,
  val driverName: String,
  val villageName: String,
  val vehicleType: VehicleType,
  val vehicleNumber: String,
  val licenseNumber: String,
  val selfiePhotoData: String,
  val vehiclePlatePhotoData: String,
  val idCardPhotoData: String,
)

interface DriverKycGateway {
  fun observeMyKycApplication(userId: String): Flow<DriverKycApplicationDoc?>

  fun observeAllKycApplications(): Flow<List<DriverKycApplicationDoc>>

  suspend fun submitKycApplication(submission: DriverKycSubmission): Result<Unit>

  suspend fun reviewKycApplication(
    verifiedPhoneNumber: String,
    approve: Boolean,
    rejectionReason: String = "",
  ): Result<Unit>
}

class DriverKycRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) : DriverKycGateway {

  constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

  private fun requireUserId(): String =
    auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("User must be signed in before accessing Driver KYC.")

  override fun observeMyKycApplication(userId: String): Flow<DriverKycApplicationDoc?> =
    callbackFlow {
      if (userId.isBlank()) {
        trySend(null)
        close()
        return@callbackFlow
      }

      val query = db.collection(COLLECTION_DRIVER_KYC).whereEqualTo("userId", userId)
      val registration =
        query.addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (auth.currentUser?.uid == userId) {
              handleFirestoreError(error, OperationType.LIST, COLLECTION_DRIVER_KYC)
            }
            close(error)
            return@addSnapshotListener
          }

          val doc =
            snapshot?.documents?.firstOrNull()?.toObject(
              DriverKycApplicationDoc::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          trySend(doc)
        }

      awaitClose { registration.remove() }
    }

  override fun observeAllKycApplications(): Flow<List<DriverKycApplicationDoc>> =
    callbackFlow {
      val uid =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
          ?: run {
            trySend(emptyList())
            close()
            return@callbackFlow
          }

      val registration =
        db.collection(COLLECTION_DRIVER_KYC).addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (auth.currentUser?.uid == uid) {
              handleFirestoreError(error, OperationType.LIST, COLLECTION_DRIVER_KYC)
            }
            close(error)
            return@addSnapshotListener
          }

          val list =
            snapshot?.documents
              ?.mapNotNull { doc ->
                doc.toObject(
                  DriverKycApplicationDoc::class.java,
                  DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
              }
              ?.sortedByDescending { it.updatedAt?.seconds ?: 0L }
              .orEmpty()
          trySend(list)
        }

      awaitClose { registration.remove() }
    }

  override suspend fun submitKycApplication(submission: DriverKycSubmission): Result<Unit> {
    val phone = submission.verifiedPhoneNumber.trim()
    val path = "$COLLECTION_DRIVER_KYC/$phone"
    return try {
      val uid = requireUserId()
      require(phone.startsWith("+") && phone.length in 10..16) {
        "Verified phone number must be E.164 format"
      }

      val cleanName = com.example.domain.KycValidationRules.normalizeSpaces(submission.driverName)
      val cleanVillage = com.example.domain.KycValidationRules.normalizeSpaces(submission.villageName)
      val cleanVehicleNo = com.example.domain.KycValidationRules.normalizeVehicleNumber(submission.vehicleNumber)
      val cleanLicense = com.example.domain.KycValidationRules.normalizeLicenseNumber(submission.licenseNumber)

      val validation =
        com.example.domain.KycValidationRules.validateAllFields(
          driverName = cleanName,
          villageName = cleanVillage,
          vehicleType = submission.vehicleType,
          vehicleNumber = cleanVehicleNo,
          licenseNumber = cleanLicense,
        )
      require(validation.nameError == null) { "Please enter a valid full name (letters only, min 3 characters)." }
      require(validation.villageError == null) { "Please enter a valid village or chowk name." }
      require(validation.vehicleTypeError == null) { "Only Auto and Bike are supported." }
      require(validation.vehicleNumberError == null) { "Enter a valid Indian vehicle plate (e.g. BR-32 AB 1234)." }
      require(validation.licenseNumberError == null) { "Enter a valid Indian Driving Licence (e.g. BR32 20200012345)." }

      val selfie = submission.selfiePhotoData.trim()
      val plate = submission.vehiclePlatePhotoData.trim()
      val idPhoto = submission.idCardPhotoData.trim()
      require(
        com.example.domain.KycValidationRules.isValidJpegBase64Prefix(selfie) &&
          selfie.length >= 1_500 && selfie.length <= com.example.domain.KycValidationRules.MAX_PHOTO_BASE64_LENGTH
      ) { "A valid clear selfie JPEG photo is required." }
      require(
        com.example.domain.KycValidationRules.isValidJpegBase64Prefix(plate) &&
          plate.length >= 1_500 && plate.length <= com.example.domain.KycValidationRules.MAX_PHOTO_BASE64_LENGTH
      ) { "A valid clear vehicle number plate JPEG photo is required." }
      require(
        com.example.domain.KycValidationRules.isValidJpegBase64Prefix(idPhoto) &&
          idPhoto.length >= 1_500 && idPhoto.length <= com.example.domain.KycValidationRules.MAX_PHOTO_BASE64_LENGTH
      ) { "A valid clear Driving Licence JPEG photo is required." }
      require(selfie != plate && selfie != idPhoto && plate != idPhoto) {
        "All 3 KYC photos must be different."
      }

      val existingSnap =
        db.collection(COLLECTION_DRIVER_KYC).whereEqualTo("userId", uid).get().await()
      val existingDoc = existingSnap.documents.firstOrNull { it.id == phone }
      val kycRef = db.collection(COLLECTION_DRIVER_KYC).document(phone)

      if (existingDoc == null) {
        val createPayload =
          buildMap<String, Any> {
            put("userId", uid)
            put("verifiedPhoneNumber", phone)
            put("driverName", cleanName)
            put("villageName", cleanVillage)
            put("vehicleType", submission.vehicleType.name)
            put("vehicleNumber", cleanVehicleNo)
            put("licenseNumber", cleanLicense)
            put("selfiePhotoData", submission.selfiePhotoData)
            put("vehiclePlatePhotoData", submission.vehiclePlatePhotoData)
            put("idCardPhotoData", submission.idCardPhotoData)
            put("status", "pending")
            if (com.example.data.remote.BackendCutoverConfig.USE_HARDENED_SCHEMA_INLINE_CONSENT) {
              put("termsAccepted", true)
              put("termsVersion", com.example.ui.legal.LegalPolicies.TERMS_VERSION)
              put("privacyPolicyVersion", com.example.ui.legal.LegalPolicies.PRIVACY_POLICY_VERSION)
              put("consentTimestamp", FieldValue.serverTimestamp())
            }
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
          }
        kycRef.set(createPayload).await()
      } else if (existingDoc.getString("status") == "approved") {
        return Result.failure(
          IllegalStateException("Your driver KYC is already approved and cannot be overwritten.")
        )
      } else {
        val updatePayload =
          mapOf(
            "driverName" to cleanName,
            "villageName" to cleanVillage,
            "vehicleType" to submission.vehicleType.name,
            "vehicleNumber" to cleanVehicleNo,
            "licenseNumber" to cleanLicense,
            "selfiePhotoData" to submission.selfiePhotoData,
            "vehiclePlatePhotoData" to submission.vehiclePlatePhotoData,
            "idCardPhotoData" to submission.idCardPhotoData,
            "status" to "pending",
            "rejectionReason" to "",
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        kycRef.update(updatePayload).await()
      }

      // Sync user document's driverStatus from 'none' -> 'pending' when applicable
      val userSnap = db.collection(COLLECTION_USERS).whereEqualTo("userId", uid).get().await()
      val userDoc = userSnap.documents.firstOrNull { it.id == phone }
      val currentDriverStatus = userDoc?.getString("driverStatus")
      if (userDoc != null && currentDriverStatus == "none") {
        db.collection(COLLECTION_USERS)
          .document(phone)
          .update(
            mapOf(
              "driverStatus" to "pending",
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override suspend fun reviewKycApplication(
    verifiedPhoneNumber: String,
    approve: Boolean,
    rejectionReason: String,
  ): Result<Unit> {
    val phone = verifiedPhoneNumber.trim()
    val path = "$COLLECTION_DRIVER_KYC/$phone"
    return try {
      val reviewer =
        auth.currentUser?.email?.takeIf { it.isNotBlank() }
          ?: requireUserId()
      val cleanReason =
        if (approve) "" else rejectionReason.trim().take(300).ifBlank { "Documents unclear / अस्पष्ट दस्तावेज़" }
      val newStatus = if (approve) "approved" else "rejected"

      db.collection(COLLECTION_DRIVER_KYC)
        .document(phone)
        .update(
          mapOf(
            "status" to newStatus,
            "rejectionReason" to cleanReason,
            "reviewedBy" to reviewer,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      val userRef = db.collection(COLLECTION_USERS).document(phone)
      val userExists = runCatching { userRef.get().await().exists() }.getOrDefault(false)
      if (userExists) {
        userRef
          .update(
            mapOf(
              "role" to if (approve) "driver" else "rider",
              "driverStatus" to if (approve) "verified" else "none",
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

  companion object {
    const val COLLECTION_DRIVER_KYC = "driver_kyc_applications"
    const val COLLECTION_USERS = "users"
    const val ADMIN_EMAIL = "laxmirasoi56@gmail.com"
  }
}
