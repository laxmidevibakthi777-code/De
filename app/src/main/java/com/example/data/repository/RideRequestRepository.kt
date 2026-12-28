package com.example.data.repository

import android.content.Context
import com.example.data.model.BookingStatus
import com.example.data.model.DriverRideUtils
import com.example.data.model.GeoPointData
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.RidePolylinePoint
import com.example.data.model.RideRequestDoc
import com.example.data.model.RideRequestDraft
import com.example.data.model.RideRequestStatus
import com.example.data.model.UserBookingDoc
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.util.BoardingPinSecurity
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

class RequestNoLongerAvailableException(
  message: String = "Another driver already accepted this ride request.",
) : Exception(message)

/**
 * Local-only store for plaintext 4-digit boarding PINs while an instant ride request
 * is waiting for a nearby driver to accept. Only the SHA-256 hash is sent to Firestore
 * on ride_requests and rides/{rideId}/bookings, preserving zero-trust PIN privacy.
 */
interface DispatchPinStore {
  fun savePin(requestId: String, boardingPin: String)
  fun getPin(requestId: String): String?
  fun clearPin(requestId: String)
}

class PendingDispatchPinStore(context: Context) : DispatchPinStore {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  override fun savePin(requestId: String, boardingPin: String) {
    if (requestId.isBlank() || boardingPin.length != 4) return
    prefs.edit().putString(keyFor(requestId), boardingPin).apply()
  }

  override fun getPin(requestId: String): String? {
    if (requestId.isBlank()) return null
    return prefs.getString(keyFor(requestId), null)?.takeIf { it.length == 4 && it.all(Char::isDigit) }
  }

  override fun clearPin(requestId: String) {
    if (requestId.isBlank()) return
    prefs.edit().remove(keyFor(requestId)).apply()
  }

  private fun keyFor(requestId: String): String = "pin_${requestId.trim()}"

  companion object {
    private const val PREFS_NAME = "desiride_pending_dispatch_pins"
  }
}

class InMemoryDispatchPinStore : DispatchPinStore {
  private val map = mutableMapOf<String, String>()
  override fun savePin(requestId: String, boardingPin: String) {
    map[requestId] = boardingPin
  }
  override fun getPin(requestId: String): String? = map[requestId]
  override fun clearPin(requestId: String) {
    map.remove(requestId)
  }
}

interface RideRequestGateway {
  fun observeActiveRiderRequest(riderUserId: String): Flow<RideRequestDoc?>

  fun observeSearchingRequests(): Flow<List<RideRequestDoc>>

  suspend fun createRideRequest(draft: RideRequestDraft): Result<RideRequestDoc>

  suspend fun cancelRideRequest(requestId: String): Result<Unit>

  suspend fun expireRideRequest(requestId: String): Result<Unit>

  suspend fun acceptRideRequestTransaction(
    request: RideRequestDoc,
    driverKyc: DriverKycApplicationDoc,
    activeRide: RideDoc?,
    driverLocation: GeoPointData?,
  ): Result<String>

  suspend fun syncAcceptedRequestToUserBooking(
    request: RideRequestDoc,
    riderPhone: String,
    boardingPin: String,
  ): Result<UserBookingDoc>
}

class RideRequestRepository(
  private val db: FirebaseFirestore,
  private val pinStore: DispatchPinStore,
  private val auth: FirebaseAuth = Firebase.auth,
) : RideRequestGateway {

  constructor(context: Context, pinStore: DispatchPinStore = PendingDispatchPinStore(context)) : this(
    db = FirestoreProvider.getDatabase(context),
    pinStore = pinStore,
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("Please sign in to request or accept rides.")

  override fun observeActiveRiderRequest(riderUserId: String): Flow<RideRequestDoc?> =
    callbackFlow {
      if (riderUserId.isBlank()) {
        trySend(null)
        close()
        return@callbackFlow
      }

      val query =
        db.collection(COLLECTION_RIDE_REQUESTS)
          .whereEqualTo("passengerUserId", riderUserId)
          .limit(MAX_RIDER_REQUESTS_LIMIT)
      val reg =
        query.addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (auth.currentUser?.uid == riderUserId) {
              handleFirestoreError(error, OperationType.LIST, COLLECTION_RIDE_REQUESTS)
            }
            close(error)
            return@addSnapshotListener
          }

          val nowMs = System.currentTimeMillis()
          val latest =
            snapshot?.documents
              ?.mapNotNull { doc ->
                doc.toObject(
                  RideRequestDoc::class.java,
                  DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )?.let { parsed ->
                  if (parsed.requestId.isBlank()) parsed.copy(requestId = doc.id) else parsed
                }
              }
              ?.filter { req ->
                val st = req.resolvedStatus()
                (st == RideRequestStatus.SEARCHING && !req.isExpired(nowMs)) ||
                  st == RideRequestStatus.ACCEPTED
              }
              ?.sortedByDescending { it.createdAt?.seconds ?: (it.expiresAtMs / 1000L) }
              ?.firstOrNull()

          trySend(latest)
        }

      awaitClose { reg.remove() }
    }

  /**
   * Uses a single-field whereEqualTo("status", "searching") query so no custom composite
   * Firestore index is needed on live devices; distance/corridor/expiry filtering runs locally.
   */
  override fun observeSearchingRequests(): Flow<List<RideRequestDoc>> =
    callbackFlow {
      val uid = auth.currentUser?.uid
      if (uid.isNullOrBlank()) {
        trySend(emptyList())
        close()
        return@callbackFlow
      }

      val query =
        db.collection(COLLECTION_RIDE_REQUESTS)
          .whereEqualTo("status", RideRequestStatus.SEARCHING.value)
          .limit(MAX_SEARCHING_REQUESTS_LIMIT)

      val reg =
        query.addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (auth.currentUser?.uid == uid) {
              handleFirestoreError(error, OperationType.LIST, COLLECTION_RIDE_REQUESTS)
            }
            close(error)
            return@addSnapshotListener
          }

          val nowMs = System.currentTimeMillis()
          val active =
            snapshot?.documents
              ?.mapNotNull { doc ->
                doc.toObject(
                  RideRequestDoc::class.java,
                  DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )?.let { parsed ->
                  if (parsed.requestId.isBlank()) parsed.copy(requestId = doc.id) else parsed
                }
              }
              ?.filter { it.resolvedStatus() == RideRequestStatus.SEARCHING && !it.isExpired(nowMs) }
              ?.sortedByDescending { it.createdAt?.seconds ?: 0L }
              .orEmpty()

          trySend(active)
        }

      awaitClose { reg.remove() }
    }

  override suspend fun createRideRequest(draft: RideRequestDraft): Result<RideRequestDoc> {
    val requestId = SecureRandomIds.generateRequestId()
    val bookingId = SecureRandomIds.generateBookingId()
    val path = "$COLLECTION_RIDE_REQUESTS/$requestId"
    return try {
      val uid = requireUserId()
      val cleanPhone = RideRepository.normalizeIndianPhoneE164(draft.passengerPhone)
      require(cleanPhone.startsWith("+") && cleanPhone.length in 10..16) {
        "Verified rider mobile number is required."
      }
      val cleanName = draft.passengerName.trim().ifBlank { "DesiRide Passenger" }.take(80)
      val cleanFrom = draft.pickup.name.trim().take(120)
      val cleanTo = draft.drop.name.trim().take(120)
      require(cleanFrom.length >= 2 && cleanTo.length >= 2) {
        "Please select both Pickup and Drop locations."
      }
      val cleanNote = draft.pickupNote.trim().take(160)
      val safeSeats = draft.seatsRequested.coerceIn(1, 10)
      val safeDistanceKm = draft.distanceKm.coerceIn(0.1, 3500.0)
      val safeDurationMins = draft.durationMins.coerceIn(1, 6000)
      val safeFare = draft.estimatedFare.coerceIn(1, 100_000)
      val pickupHash = DriverRideUtils.computeGeohash9(draft.pickup.latitude, draft.pickup.longitude)
      val dropHash = DriverRideUtils.computeGeohash9(draft.drop.latitude, draft.drop.longitude)
      val boardingPin = SecureRandomIds.generateBoardingPin()
      val pinHash = BoardingPinSecurity.hashPin(bookingId, boardingPin)
      val expiresAtMs = System.currentTimeMillis() + draft.ttlMillis.coerceIn(60_000L, 30 * 60_000L)

      pinStore.savePin(requestId, boardingPin)

      val payload =
        buildMap<String, Any> {
          put("requestId", requestId)
          put("bookingId", bookingId)
          put("passengerUserId", uid)
          put("passengerName", cleanName)
          put("passengerPhone", cleanPhone)
          if (draft.phoneVerifiedViaHint != null) {
            put("phoneVerifiedViaHint", draft.phoneVerifiedViaHint)
          }
          put("fromName", cleanFrom)
          put("fromLat", draft.pickup.latitude)
          put("fromLng", draft.pickup.longitude)
          put("pickupGeohash", pickupHash)
          put("toName", cleanTo)
          put("toLat", draft.drop.latitude)
          put("toLng", draft.drop.longitude)
          put("dropGeohash", dropHash)
          if (cleanNote.isNotBlank()) {
            put("pickupNote", cleanNote)
          }
          put("vehiclePreference", draft.vehiclePreference.firestoreValue)
          put("seatsRequested", safeSeats)
          put("distanceKm", safeDistanceKm)
          put("durationMins", safeDurationMins)
          put("estimatedFare", safeFare)
          put("boardingPinHash", pinHash)
          put("status", RideRequestStatus.SEARCHING.value)
          put("expiresAtMs", expiresAtMs)
          put("createdAt", FieldValue.serverTimestamp())
          put("updatedAt", FieldValue.serverTimestamp())
        }

      db.collection(COLLECTION_RIDE_REQUESTS).document(requestId).set(payload).await()

      Result.success(
        RideRequestDoc(
          requestId = requestId,
          bookingId = bookingId,
          passengerUserId = uid,
          passengerName = cleanName,
          passengerPhone = cleanPhone,
          phoneVerifiedViaHint = draft.phoneVerifiedViaHint,
          fromName = cleanFrom,
          fromLat = draft.pickup.latitude,
          fromLng = draft.pickup.longitude,
          pickupGeohash = pickupHash,
          toName = cleanTo,
          toLat = draft.drop.latitude,
          toLng = draft.drop.longitude,
          dropGeohash = dropHash,
          pickupNote = cleanNote,
          vehiclePreference = draft.vehiclePreference.firestoreValue,
          seatsRequested = safeSeats,
          distanceKm = safeDistanceKm,
          durationMins = safeDurationMins,
          estimatedFare = safeFare,
          boardingPinHash = pinHash,
          status = RideRequestStatus.SEARCHING.value,
          expiresAtMs = expiresAtMs,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      pinStore.clearPin(requestId)
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  override suspend fun cancelRideRequest(requestId: String): Result<Unit> =
    transitionOwnerRequestStatus(requestId, RideRequestStatus.CANCELLED)

  override suspend fun expireRideRequest(requestId: String): Result<Unit> =
    transitionOwnerRequestStatus(requestId, RideRequestStatus.EXPIRED)

  private suspend fun transitionOwnerRequestStatus(
    requestId: String,
    targetStatus: RideRequestStatus,
  ): Result<Unit> {
    val cleanId = requestId.trim()
    val path = "$COLLECTION_RIDE_REQUESTS/$cleanId"
    return try {
      requireUserId()
      if (cleanId.isBlank()) return Result.success(Unit)
      val ref = db.collection(COLLECTION_RIDE_REQUESTS).document(cleanId)
      val snap = ref.get().await()
      if (snap.exists() && snap.getString("status") == RideRequestStatus.SEARCHING.value) {
        ref
          .update(
            mapOf(
              "status" to targetStatus.value,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      pinStore.clearPin(cleanId)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  /**
   * Atomically accepts a searching instant ride request (first driver wins):
   * - If the driver already has an active ride with enough seats, decrements availableSeats.
   * - Otherwise creates a new ride with full vehicle capacity minus seatsRequested so other
   *   riders along the route can still book the remaining seats!
   * - Writes rides/{targetRideId}/bookings/{bookingId} with status="accepted", hashed PIN,
   *   and exact pickup + drop pins.
   * - Transitions ride_requests/{requestId} -> status="accepted".
   */
  override suspend fun acceptRideRequestTransaction(
    request: RideRequestDoc,
    driverKyc: DriverKycApplicationDoc,
    activeRide: RideDoc?,
    driverLocation: GeoPointData?,
  ): Result<String> {
    val path = "$COLLECTION_RIDE_REQUESTS/${request.requestId}"
    return try {
      val driverUid = requireUserId()
      require(driverUid != request.passengerUserId) {
        "You cannot accept your own ride request."
      }
      val driverPhone = RideRepository.normalizeIndianPhoneE164(driverKyc.verifiedPhoneNumber)
      require(driverPhone.startsWith("+") && driverPhone.length in 10..16) {
        "Verified driver phone number is required."
      }
      val vehicleType = driverKyc.resolvedVehicleType()
      val vehicleNumber = driverKyc.vehicleNumber.trim().uppercase().take(24)
      val driverName = driverKyc.driverName.trim().ifBlank { "DesiRide Driver" }.take(80)
      val driverVillage = driverKyc.villageName.trim().ifBlank { "Local" }.take(80)

      val reqRef = db.collection(COLLECTION_RIDE_REQUESTS).document(request.requestId)
      val reusingActiveRide =
        activeRide != null &&
          activeRide.status == RideLifecycleStatus.ACTIVE.value &&
          activeRide.availableSeats >= request.seatsRequested
      val targetRideId =
        if (reusingActiveRide) activeRide.rideId else DriverRideUtils.generateRideId()
      val rideRef = db.collection(COLLECTION_RIDES).document(targetRideId)
      val bookingRef = rideRef.collection(SUBCOLLECTION_BOOKINGS).document(request.bookingId)

      val acceptedRideId =
        db.runTransaction { tx ->
            val reqSnap = tx.get(reqRef)
            if (!reqSnap.exists()) {
              throw RequestNoLongerAvailableException("Ride request no longer exists.")
            }
            val currentStatus = reqSnap.getString("status").orEmpty()
            val expiresAtMs = reqSnap.getLong("expiresAtMs") ?: 0L
            if (currentStatus != RideRequestStatus.SEARCHING.value ||
              (expiresAtMs > 0L && System.currentTimeMillis() >= expiresAtMs)
            ) {
              throw RequestNoLongerAvailableException()
            }

            if (reusingActiveRide) {
              val rideSnap = tx.get(rideRef)
              if (!rideSnap.exists() ||
                rideSnap.getString("status") != RideLifecycleStatus.ACTIVE.value
              ) {
                throw IllegalStateException("Your active ride is no longer accepting seats.")
              }
              val availableSeats = (rideSnap.getLong("availableSeats") ?: 0L).toInt()
              if (availableSeats < request.seatsRequested) {
                throw IllegalStateException("Not enough open seats left on your active ride.")
              }
              tx.update(
                rideRef,
                mapOf(
                  "availableSeats" to (availableSeats - request.seatsRequested).coerceAtLeast(0),
                  "updatedAt" to FieldValue.serverTimestamp(),
                ),
              )
            } else {
              val maxSeats = DriverRideUtils.maxSeatsForVehicle(vehicleType)
              val remainingSeats = (maxSeats - request.seatsRequested).coerceAtLeast(0)
              val pricePerSeat =
                (request.estimatedFare / request.seatsRequested.coerceAtLeast(1)).coerceIn(1, 10_000)
              val points =
                listOf(
                  RidePolylinePoint(lat = request.fromLat, lng = request.fromLng).toFirestoreMap(),
                  RidePolylinePoint(lat = request.toLat, lng = request.toLng).toFirestoreMap(),
                )
              val ridePayload =
                buildMap<String, Any> {
                  put("rideId", targetRideId)
                  put("sourceRequestId", request.requestId)
                  put("userId", driverUid)
                  put("driverPhone", driverPhone)
                  put("driverName", driverName)
                  if (driverKyc.selfiePhotoData.isNotBlank() && driverKyc.selfiePhotoData.length <= 200_000) {
                    put("driverPhotoUrl", driverKyc.selfiePhotoData)
                  }
                  put("driverVillage", driverVillage)
                  put("isVerified", true)
                  put("vehicleType", vehicleType.name)
                  put("vehicleNumber", vehicleNumber)
                  put("fromName", request.fromName.take(120))
                  put("fromLat", request.fromLat)
                  put("fromLng", request.fromLng)
                  put("pickupGeohash", request.pickupGeohash)
                  put("toName", request.toName.take(120))
                  put("toLat", request.toLat)
                  put("toLng", request.toLng)
                  put("dropGeohash", request.dropGeohash)
                  if (request.pickupNote.isNotBlank()) {
                    put("landmarkNote", request.pickupNote.take(120))
                  }
                  put("routePolylinePoints", points)
                  put("distanceKm", request.distanceKm.coerceIn(0.1, 3500.0))
                  put("durationMins", request.durationMins.coerceIn(1, 6000))
                  put("departureTimestamp", System.currentTimeMillis() + 60_000L)
                  put("pricePerSeat", pricePerSeat)
                  put("totalSeats", maxSeats)
                  put("availableSeats", remainingSeats)
                  put("status", RideLifecycleStatus.ACTIVE.value)
                  if (driverLocation != null) {
                    put("driverLiveLat", driverLocation.latitude)
                    put("driverLiveLng", driverLocation.longitude)
                    put("driverLiveUpdatedAt", System.currentTimeMillis())
                  }
                  put("createdAt", FieldValue.serverTimestamp())
                  put("updatedAt", FieldValue.serverTimestamp())
                }
              tx.set(rideRef, ridePayload)
            }

            val bookingPayload =
              buildMap<String, Any> {
                put("bookingId", request.bookingId)
                put("rideId", targetRideId)
                put("sourceRequestId", request.requestId)
                put("driverUserId", driverUid)
                put("passengerUserId", request.passengerUserId)
                put("passengerName", request.passengerName.take(80))
                put("passengerPhone", request.passengerPhone)
                if (request.pickupNote.isNotBlank()) {
                  put("pickupNote", request.pickupNote.take(160))
                }
                put("pickupLat", request.fromLat)
                put("pickupLng", request.fromLng)
                put("pickupLabel", request.fromName.take(120))
                put("dropLat", request.toLat)
                put("dropLng", request.toLng)
                put("dropLabel", request.toName.take(120))
                if (request.phoneVerifiedViaHint != null) {
                  put("phoneVerifiedViaHint", request.phoneVerifiedViaHint)
                }
                put("seatsBooked", request.seatsRequested)
                put("totalFare", request.estimatedFare)
                put("boardingPinHash", request.boardingPinHash)
                put("status", BookingStatus.ACCEPTED.value)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
              }
            tx.set(bookingRef, bookingPayload)

            val requestUpdate =
              mapOf(
                "status" to RideRequestStatus.ACCEPTED.value,
                "acceptedDriverUserId" to driverUid,
                "acceptedDriverName" to driverName,
                "acceptedDriverPhone" to driverPhone,
                "acceptedDriverVillage" to driverVillage,
                "acceptedVehicleType" to vehicleType.name,
                "acceptedVehicleNumber" to vehicleNumber,
                "acceptedRideId" to targetRideId,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            tx.update(reqRef, requestUpdate)

            targetRideId
          }
          .await()

      Result.success(acceptedRideId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: RequestNoLongerAvailableException) {
      Result.failure(e)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  /**
   * Called by the rider device as soon as its active ride_request transitions to "accepted".
   * Mirrors the accepted booking into users/{riderPhone}/bookings/{bookingId} with the
   * plaintext 4-digit boarding PIN recovered from the local DispatchPinStore.
   */
  override suspend fun syncAcceptedRequestToUserBooking(
    request: RideRequestDoc,
    riderPhone: String,
    boardingPin: String,
  ): Result<UserBookingDoc> {
    val cleanPhone = RideRepository.normalizeIndianPhoneE164(riderPhone)
    val path = "$COLLECTION_USERS/$cleanPhone/$SUBCOLLECTION_BOOKINGS/${request.bookingId}"
    return try {
      val uid = requireUserId()
      require(request.acceptedRideId.isNotBlank() && request.acceptedDriverUserId.isNotBlank()) {
        "Accepted driver metadata missing."
      }
      require(boardingPin.length == 4 && boardingPin.all(Char::isDigit)) {
        "Valid 4-digit boarding PIN not found locally."
      }

      val docRef =
        db.collection(COLLECTION_USERS)
          .document(cleanPhone)
          .collection(SUBCOLLECTION_BOOKINGS)
          .document(request.bookingId)

      val existing = docRef.get().await()
      val resultingDoc =
        if (existing.exists()) {
          existing.toObject(
            UserBookingDoc::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
            ?: UserBookingDoc(
              bookingId = request.bookingId,
              rideId = request.acceptedRideId,
              boardingPin = boardingPin,
              status = BookingStatus.ACCEPTED.value,
            )
        } else {
          val payload =
            buildMap<String, Any> {
              put("bookingId", request.bookingId)
              put("rideId", request.acceptedRideId)
              put("sourceRequestId", request.requestId)
              put("driverUserId", request.acceptedDriverUserId)
              put("passengerUserId", uid)
              put("driverPhone", request.acceptedDriverPhone)
              put("driverName", request.acceptedDriverName.take(80))
              put("vehicleNumber", request.acceptedVehicleNumber.take(24))
              put("vehicleType", request.acceptedVehicleType.ifBlank { "AUTO" })
              put("fromName", request.fromName.take(120))
              put("toName", request.toName.take(120))
              if (request.pickupNote.isNotBlank()) {
                put("pickupNote", request.pickupNote.take(160))
              }
              put("pickupLat", request.fromLat)
              put("pickupLng", request.fromLng)
              put("pickupLabel", request.fromName.take(120))
              put("dropLat", request.toLat)
              put("dropLng", request.toLng)
              put("dropLabel", request.toName.take(120))
              if (request.phoneVerifiedViaHint != null) {
                put("phoneVerifiedViaHint", request.phoneVerifiedViaHint)
              }
              put("seatsBooked", request.seatsRequested)
              put("totalFare", request.estimatedFare)
              put("boardingPin", boardingPin)
              put("status", BookingStatus.ACCEPTED.value)
              put("createdAt", FieldValue.serverTimestamp())
              put("updatedAt", FieldValue.serverTimestamp())
            }
          docRef.set(payload).await()
          UserBookingDoc(
            bookingId = request.bookingId,
            rideId = request.acceptedRideId,
            sourceRequestId = request.requestId,
            driverUserId = request.acceptedDriverUserId,
            passengerUserId = uid,
            driverPhone = request.acceptedDriverPhone,
            driverName = request.acceptedDriverName,
            vehicleNumber = request.acceptedVehicleNumber,
            vehicleType = request.acceptedVehicleType.ifBlank { "AUTO" },
            fromName = request.fromName,
            toName = request.toName,
            pickupNote = request.pickupNote,
            pickupLat = request.fromLat,
            pickupLng = request.fromLng,
            pickupLabel = request.fromName,
            dropLat = request.toLat,
            dropLng = request.toLng,
            dropLabel = request.toName,
            phoneVerifiedViaHint = request.phoneVerifiedViaHint,
            seatsBooked = request.seatsRequested,
            totalFare = request.estimatedFare,
            boardingPin = boardingPin,
            status = BookingStatus.ACCEPTED.value,
          )
        }

      pinStore.clearPin(request.requestId)
      Result.success(resultingDoc)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  companion object {
    const val COLLECTION_RIDE_REQUESTS = "ride_requests"
    const val COLLECTION_RIDES = "rides"
    const val COLLECTION_USERS = "users"
    const val SUBCOLLECTION_BOOKINGS = "bookings"
    const val MAX_RIDER_REQUESTS_LIMIT = 10L
    const val MAX_SEARCHING_REQUESTS_LIMIT = 25L
  }
}
