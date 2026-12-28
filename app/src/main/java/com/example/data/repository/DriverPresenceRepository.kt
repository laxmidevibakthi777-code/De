package com.example.data.repository

import android.content.Context
import androidx.annotation.Keep
import com.example.data.model.GeoPointData
import com.example.data.model.VehicleType
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class DriverPresenceDoc(
  @DocumentId val docId: String = "",
  val userId: String = "",
  val driverName: String = "",
  val vehicleType: String = VehicleType.AUTO.name,
  val vehicleNumber: String = "",
  @get:PropertyName("isOnline") @PropertyName("isOnline") val isOnline: Boolean = false,
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  val speedKmh: Double? = null,
  val updatedAt: Timestamp? = null,
) {
  fun resolvedVehicleType(): VehicleType =
    VehicleType.entries.firstOrNull { it.name == vehicleType } ?: VehicleType.AUTO

  fun point(): GeoPointData? {
    if (!latitude.isFinite() || !longitude.isFinite()) return null
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    if (latitude == 0.0 && longitude == 0.0) return null
    return GeoPointData(latitude, longitude)
  }

  fun isFresh(nowMs: Long, maxAgeMs: Long = MAX_PRESENCE_AGE_MS): Boolean {
    val updatedMs = updatedAt?.toDate()?.time ?: return false
    return (nowMs - updatedMs) <= maxAgeMs
  }

  companion object {
    const val MAX_PRESENCE_AGE_MS = 5 * 60_000L
  }
}

interface DriverPresenceGateway {
  fun observeOnlineDrivers(): Flow<List<DriverPresenceDoc>>

  suspend fun ensureApprovedMarker(userId: String, verifiedPhoneNumber: String): Result<Unit>

  suspend fun upsertPresence(
    driverKyc: DriverKycApplicationDoc,
    isOnline: Boolean,
    latitude: Double,
    longitude: Double,
    speedKmh: Double? = null,
  ): Result<Unit>

  suspend fun setOffline(
    userId: String,
    driverName: String,
    vehicleType: VehicleType,
    vehicleNumber: String,
    latitude: Double,
    longitude: Double,
  ): Result<Unit>
}

class DriverPresenceRepository(
  private val context: Context,
  private val db: FirebaseFirestore = FirestoreProvider.getDatabase(context.applicationContext),
  private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) : DriverPresenceGateway {

  private val prefs by lazy {
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  }

  @Volatile private var ensuredMarkerUid: String? = null

  private fun requireUserId(): String =
    auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("Please sign in to update driver duty status.")

  override fun observeOnlineDrivers(): Flow<List<DriverPresenceDoc>> = callbackFlow {
    val uid = auth.currentUser?.uid
    if (uid.isNullOrBlank()) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }

    val query =
      db.collection(COLLECTION_DRIVER_PRESENCE)
        .whereEqualTo("isOnline", true)
        .limit(MAX_ONLINE_DRIVERS_LIMIT)
    val reg =
      query.addSnapshotListener { snapshot, error ->
        if (error != null) {
          if (auth.currentUser?.uid == uid) {
            handleFirestoreError(error, OperationType.LIST, COLLECTION_DRIVER_PRESENCE)
          }
          close(error)
          return@addSnapshotListener
        }

        val drivers =
          snapshot?.documents
            ?.mapNotNull { doc ->
              doc.toObject(
                DriverPresenceDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )?.let { parsed ->
                if (parsed.userId.isBlank()) parsed.copy(userId = doc.id) else parsed
              }
            }
            ?.filter { it.isOnline && it.point() != null }
            .orEmpty()

        trySend(drivers)
      }

    awaitClose { reg.remove() }
  }

  override suspend fun ensureApprovedMarker(
    userId: String,
    verifiedPhoneNumber: String,
  ): Result<Unit> {
    if (ensuredMarkerUid == userId || prefs.getString(KEY_ENSURED_MARKER_UID, "") == userId) {
      ensuredMarkerUid = userId
      return Result.success(Unit)
    }
    val path = "$COLLECTION_APPROVED_DRIVERS/$userId"
    return try {
      val uid = requireUserId()
      if (uid != userId) return Result.failure(IllegalStateException("User mismatch."))
      val ref = db.collection(COLLECTION_APPROVED_DRIVERS).document(uid)
      val snap = ref.get().await()
      if (!snap.exists()) {
        val payload =
          mapOf(
            "userId" to uid,
            "verifiedPhoneNumber" to verifiedPhoneNumber.trim(),
            "createdAt" to FieldValue.serverTimestamp(),
          )
        ref.set(payload).await()
      }
      ensuredMarkerUid = uid
      prefs.edit().putString(KEY_ENSURED_MARKER_UID, uid).apply()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  override suspend fun upsertPresence(
    driverKyc: DriverKycApplicationDoc,
    isOnline: Boolean,
    latitude: Double,
    longitude: Double,
    speedKmh: Double?,
  ): Result<Unit> {
    val path = "$COLLECTION_DRIVER_PRESENCE/${driverKyc.userId}"
    return try {
      val uid = requireUserId()
      if (driverKyc.verifiedPhoneNumber.isNotBlank()) {
        ensureApprovedMarker(uid, driverKyc.verifiedPhoneNumber).getOrThrow()
      }
      val safeLat = latitude.coerceIn(-90.0, 90.0)
      val safeLng = longitude.coerceIn(-180.0, 180.0)
      val payload =
        buildMap<String, Any> {
          put("userId", uid)
          put("driverName", driverKyc.driverName.trim().take(80).ifBlank { "Driver" })
          put("vehicleType", driverKyc.resolvedVehicleType().name)
          put("vehicleNumber", driverKyc.vehicleNumber.trim().take(24).ifBlank { "IND0000" })
          put("isOnline", isOnline)
          put("latitude", safeLat)
          put("longitude", safeLng)
          speedKmh?.takeIf { it.isFinite() && it >= 0.0 }?.let {
            put("speedKmh", it.coerceIn(0.0, 180.0))
          }
          put("updatedAt", FieldValue.serverTimestamp())
        }
      db.collection(COLLECTION_DRIVER_PRESENCE).document(uid).set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override suspend fun setOffline(
    userId: String,
    driverName: String,
    vehicleType: VehicleType,
    vehicleNumber: String,
    latitude: Double,
    longitude: Double,
  ): Result<Unit> {
    val path = "$COLLECTION_DRIVER_PRESENCE/$userId"
    return try {
      val uid = requireUserId()
      val payload =
        mapOf(
          "userId" to uid,
          "driverName" to driverName.trim().take(80).ifBlank { "Driver" },
          "vehicleType" to vehicleType.name,
          "vehicleNumber" to vehicleNumber.trim().take(24).ifBlank { "IND0000" },
          "isOnline" to false,
          "latitude" to latitude.coerceIn(-90.0, 90.0),
          "longitude" to longitude.coerceIn(-180.0, 180.0),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection(COLLECTION_DRIVER_PRESENCE).document(uid).set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  companion object {
    const val COLLECTION_APPROVED_DRIVERS = "approved_drivers"
    const val COLLECTION_DRIVER_PRESENCE = "driver_presence"
    const val MAX_ONLINE_DRIVERS_LIMIT = 40L
    private const val PREFS_NAME = "desiride_driver_presence_prefs"
    private const val KEY_ENSURED_MARKER_UID = "ensured_marker_uid"
  }
}
