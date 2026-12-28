package com.example.data.repository

import android.content.Context
import com.example.data.model.BookingStatus
import com.example.data.model.DriverRideUtils
import com.example.data.model.PostRideDraft
import com.example.data.model.RideBookingDoc
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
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

interface DriverRideGateway {
  fun observeActiveDriverRide(driverUserId: String): Flow<RideDoc?>

  fun observeDriverRideHistory(driverUserId: String): Flow<List<RideDoc>> = kotlinx.coroutines.flow.emptyFlow()

  fun observeRideBookings(rideId: String, driverUserId: String): Flow<List<RideBookingDoc>>

  suspend fun fetchRideBookingsOnce(rideId: String, driverUserId: String): List<RideBookingDoc> = emptyList()

  suspend fun publishRide(draft: PostRideDraft): Result<RideDoc>

  suspend fun updateRideStatus(
    rideId: String,
    newStatus: RideLifecycleStatus,
  ): Result<Unit>

  suspend fun acceptBooking(
    rideId: String,
    booking: RideBookingDoc,
  ): Result<Unit>

  suspend fun declineBooking(
    rideId: String,
    booking: RideBookingDoc,
  ): Result<Unit>

  suspend fun expirePendingBooking(
    rideId: String,
    booking: RideBookingDoc,
  ): Result<Unit> = declineBooking(rideId, booking)

  suspend fun verifyAndMarkPassengerOnboard(
    rideId: String,
    bookingId: String,
  ): Result<Unit>

  suspend fun completeAllOnboardBookings(
    rideId: String,
    bookings: List<RideBookingDoc>,
  ): Result<Unit>

  suspend fun updateDriverLiveLocation(
    rideId: String,
    latitude: Double,
    longitude: Double,
    updatedAtMillis: Long,
  ): Result<Unit> = Result.success(Unit)

  suspend fun updateDriverLiveLocationWithSpeed(
    rideId: String,
    latitude: Double,
    longitude: Double,
    updatedAtMillis: Long,
    speedKmh: Double?,
  ): Result<Unit> = updateDriverLiveLocation(rideId, latitude, longitude, updatedAtMillis)
}

class DriverRideRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) : DriverRideGateway {

  constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

  private fun requireUserId(): String =
    auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("User must be signed in before managing rides.")

  override fun observeActiveDriverRide(driverUserId: String): Flow<RideDoc?> =
    callbackFlow {
      if (driverUserId.isBlank()) {
        trySend(null)
        close()
        return@callbackFlow
      }

      val query = db.collection(COLLECTION_RIDES).whereEqualTo("userId", driverUserId)
      val registration =
        query.addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (auth.currentUser?.uid == driverUserId) {
              handleFirestoreError(error, OperationType.LIST, COLLECTION_RIDES)
            }
            close(error)
            return@addSnapshotListener
          }

          val activeRide =
            snapshot?.documents
              ?.mapNotNull { doc ->
                doc.toObject(
                  RideDoc::class.java,
                  DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
              }
              ?.filter {
                it.status == RideLifecycleStatus.ACTIVE.value ||
                  it.status == RideLifecycleStatus.IN_PROGRESS.value
              }
              ?.sortedByDescending { it.createdAt?.seconds ?: (it.departureTimestamp / 1000L) }
              ?.firstOrNull()

          trySend(activeRide)
        }

      awaitClose { registration.remove() }
    }

  override fun observeDriverRideHistory(driverUserId: String): Flow<List<RideDoc>> =
    callbackFlow {
      if (driverUserId.isBlank()) {
        trySend(emptyList())
        close()
        return@callbackFlow
      }

      val query = db.collection(COLLECTION_RIDES).whereEqualTo("userId", driverUserId)
      val registration =
        query.addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (auth.currentUser?.uid == driverUserId) {
              handleFirestoreError(error, OperationType.LIST, COLLECTION_RIDES)
            }
            close(error)
            return@addSnapshotListener
          }

          val rides =
            snapshot?.documents
              ?.mapNotNull { doc ->
                runCatching {
                  doc.toObject(
                    RideDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                  )
                }.getOrNull()
                  ?.let { if (it.rideId.isBlank()) it.copy(rideId = doc.id) else it }
              }
              ?.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: (it.departureTimestamp / 1000L) }
              ?.take(30)
              .orEmpty()

          trySend(rides)
        }

      awaitClose { registration.remove() }
    }

  override suspend fun fetchRideBookingsOnce(
    rideId: String,
    driverUserId: String,
  ): List<RideBookingDoc> {
    if (rideId.isBlank() || driverUserId.isBlank()) return emptyList()
    val path = "$COLLECTION_RIDES/$rideId/$SUBCOLLECTION_BOOKINGS"
    return try {
      db.collection(path)
        .whereEqualTo("driverUserId", driverUserId)
        .get()
        .await()
        .documents
        .mapNotNull { doc ->
          runCatching {
            doc.toObject(
              RideBookingDoc::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          }.getOrNull()
        }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, path)
      emptyList()
    }
  }

  override fun observeRideBookings(
    rideId: String,
    driverUserId: String,
  ): Flow<List<RideBookingDoc>> =
    callbackFlow {
      if (rideId.isBlank() || driverUserId.isBlank()) {
        trySend(emptyList())
        close()
        return@callbackFlow
      }

      val path = "$COLLECTION_RIDES/$rideId/$SUBCOLLECTION_BOOKINGS"
      val query = db.collection(path).whereEqualTo("driverUserId", driverUserId)
      val registration =
        query.addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (auth.currentUser?.uid == driverUserId) {
              handleFirestoreError(error, OperationType.LIST, path)
            }
            close(error)
            return@addSnapshotListener
          }

          val bookings =
            snapshot?.documents
              ?.mapNotNull { doc ->
                doc.toObject(
                  RideBookingDoc::class.java,
                  DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
              }
              ?.sortedWith(
                compareBy<RideBookingDoc> {
                  when (it.resolvedStatus()) {
                    BookingStatus.CONFIRMED -> 0
                    BookingStatus.ACCEPTED -> 1
                    BookingStatus.ONBOARD -> 2
                    BookingStatus.COMPLETED -> 3
                    BookingStatus.CANCELLED -> 4
                  }
                }.thenBy { it.createdAt?.seconds ?: 0L }
              )
              .orEmpty()

          trySend(bookings)
        }

      awaitClose { registration.remove() }
    }

  override suspend fun publishRide(draft: PostRideDraft): Result<RideDoc> {
    val rideId = DriverRideUtils.generateRideId()
    val path = "$COLLECTION_RIDES/$rideId"
    return try {
      val uid = requireUserId()
      val cleanPhone = draft.driverPhone.trim()
      val cleanName = draft.driverName.trim()
      val cleanVillage = draft.driverVillage.trim()
      val cleanVehicleNo = draft.vehicleNumber.trim().uppercase()
      val cleanFrom = draft.pickup.name.trim().take(120)
      val cleanTo = draft.drop.name.trim().take(120)
      val cleanLandmark = draft.landmarkNote.trim().take(120)
      val maxSeats = DriverRideUtils.maxSeatsForVehicle(draft.vehicleType)
      val safeTotalSeats = draft.totalSeats.coerceIn(1, maxSeats)
      val safePrice = draft.pricePerSeat.coerceIn(1, 10000)

      require(cleanPhone.startsWith("+") && cleanPhone.length in 10..16) {
        "Verified driver phone number is required"
      }
      require(cleanFrom.length >= 2 && cleanTo.length >= 2) {
        "Please select both Pickup and Drop locations"
      }

      val pickupGeohash =
        DriverRideUtils.computeGeohash9(draft.pickup.latitude, draft.pickup.longitude)
      val dropGeohash =
        DriverRideUtils.computeGeohash9(draft.drop.latitude, draft.drop.longitude)

      val rawPoints =
        if (draft.routeEstimate.polylinePoints.size >= 2) {
          draft.routeEstimate.polylinePoints
        } else {
          listOf(
            com.example.data.model.GeoPointData(draft.pickup.latitude, draft.pickup.longitude),
            com.example.data.model.GeoPointData(draft.drop.latitude, draft.drop.longitude),
          )
        }
      val compressedPoints = DriverRideUtils.downsamplePolyline(rawPoints)
      val safeDistanceKm = draft.routeEstimate.distanceKm.coerceIn(0.1, 3500.0)
      val safeDurationMins = draft.routeEstimate.durationMinutes.coerceIn(1, 6000)
      val safeDeparture = draft.departureTimestamp.coerceAtLeast(System.currentTimeMillis() - 60_000L)

      val persistedStops =
        draft.intermediateStops
          .filter {
            it.name.isNotBlank() &&
              it.latitude in -90.0..90.0 &&
              it.longitude in -180.0..180.0 &&
              !(it.latitude == 0.0 && it.longitude == 0.0)
          }
          .take(15)
          .map {
            com.example.data.model.RideStopLocation(
              name = it.name.trim().take(120),
              lat = it.latitude,
              lng = it.longitude,
            )
          }

      val payload =
        buildMap<String, Any> {
          put("rideId", rideId)
          put("userId", uid)
          put("driverPhone", cleanPhone)
          put("driverName", cleanName.take(80))
          if (draft.driverPhotoUrl.isNotBlank() && draft.driverPhotoUrl.length <= 200_000) {
            put("driverPhotoUrl", draft.driverPhotoUrl)
          }
          put("driverVillage", cleanVillage.take(80))
          put("isVerified", true)
          put("vehicleType", draft.vehicleType.name)
          put("vehicleNumber", cleanVehicleNo.take(24))
          put("fromName", cleanFrom)
          put("fromLat", draft.pickup.latitude)
          put("fromLng", draft.pickup.longitude)
          put("pickupGeohash", pickupGeohash)
          put("toName", cleanTo)
          put("toLat", draft.drop.latitude)
          put("toLng", draft.drop.longitude)
          put("dropGeohash", dropGeohash)
          if (cleanLandmark.isNotBlank()) {
            put("landmarkNote", cleanLandmark)
          }
          if (persistedStops.isNotEmpty()) {
            put("stopLocations", persistedStops.map { it.toFirestoreMap() })
          }
          put("routePolylinePoints", compressedPoints.map { it.toFirestoreMap() })
          put("distanceKm", safeDistanceKm)
          put("durationMins", safeDurationMins)
          put("departureTimestamp", safeDeparture)
          put("pricePerSeat", safePrice)
          put("totalSeats", safeTotalSeats)
          put("availableSeats", safeTotalSeats)
          put("status", RideLifecycleStatus.ACTIVE.value)
          put("createdAt", FieldValue.serverTimestamp())
          put("updatedAt", FieldValue.serverTimestamp())
        }

      db.collection(COLLECTION_RIDES).document(rideId).set(payload).await()

      Result.success(
        RideDoc(
          rideId = rideId,
          userId = uid,
          driverPhone = cleanPhone,
          driverName = cleanName.take(80),
          driverPhotoUrl = draft.driverPhotoUrl.takeIf { it.length <= 200_000 }.orEmpty(),
          driverVillage = cleanVillage.take(80),
          isVerified = true,
          vehicleType = draft.vehicleType.name,
          vehicleNumber = cleanVehicleNo.take(24),
          fromName = cleanFrom,
          fromLat = draft.pickup.latitude,
          fromLng = draft.pickup.longitude,
          pickupGeohash = pickupGeohash,
          toName = cleanTo,
          toLat = draft.drop.latitude,
          toLng = draft.drop.longitude,
          dropGeohash = dropGeohash,
          landmarkNote = cleanLandmark,
          stopLocations = persistedStops,
          routePolylinePoints = compressedPoints,
          distanceKm = safeDistanceKm,
          durationMins = safeDurationMins,
          departureTimestamp = safeDeparture,
          pricePerSeat = safePrice,
          totalSeats = safeTotalSeats,
          availableSeats = safeTotalSeats,
          status = RideLifecycleStatus.ACTIVE.value,
          intermediateStops = draft.intermediateStops,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  override suspend fun updateRideStatus(
    rideId: String,
    newStatus: RideLifecycleStatus,
  ): Result<Unit> {
    val path = "$COLLECTION_RIDES/$rideId"
    return try {
      val uid = requireUserId()
      val rideRef = db.collection(COLLECTION_RIDES).document(rideId)
      if (newStatus == RideLifecycleStatus.COMPLETED) {
        val currentStatus = rideRef.get().await().getString("status").orEmpty()
        if (currentStatus == RideLifecycleStatus.ACTIVE.value) {
          rideRef
            .update(
              mapOf(
                "status" to RideLifecycleStatus.IN_PROGRESS.value,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
            .await()
        }
      }

      rideRef
        .update(
          mapOf(
            "status" to newStatus.value,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      if (newStatus == RideLifecycleStatus.CANCELLED) {
        val bookingsSnap =
          rideRef
            .collection(SUBCOLLECTION_BOOKINGS)
            .whereEqualTo("driverUserId", uid)
            .get()
            .await()
        val cancellable =
          bookingsSnap.documents.filter { doc ->
            val st = doc.getString("status").orEmpty()
            st == BookingStatus.CONFIRMED.value || st == BookingStatus.ACCEPTED.value
          }
        if (cancellable.isNotEmpty()) {
          val batch = db.batch()
          val payload =
            mapOf(
              "status" to BookingStatus.CANCELLED.value,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          cancellable.forEach { doc -> batch.update(doc.reference, payload) }
          batch.commit().await()

          cancellable.forEach { doc ->
            val phone = doc.getString("passengerPhone")?.trim().orEmpty()
            if (phone.startsWith("+") && phone.length in 10..16) {
              runCatching {
                db.collection(COLLECTION_USERS)
                  .document(phone)
                  .collection(SUBCOLLECTION_BOOKINGS)
                  .document(doc.id)
                  .update(payload)
                  .await()
              }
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

  override suspend fun acceptBooking(
    rideId: String,
    booking: RideBookingDoc,
  ): Result<Unit> {
    val path = "$COLLECTION_RIDES/$rideId/$SUBCOLLECTION_BOOKINGS/${booking.bookingId}"
    return try {
      requireUserId()
      val rideBookingRef =
        db.collection(COLLECTION_RIDES)
          .document(rideId)
          .collection(SUBCOLLECTION_BOOKINGS)
          .document(booking.bookingId)
      val passengerPhone = booking.passengerPhone.trim()

      val payload =
        mapOf(
          "status" to BookingStatus.ACCEPTED.value,
          "updatedAt" to FieldValue.serverTimestamp(),
        )

      rideBookingRef.update(payload).await()

      if (passengerPhone.startsWith("+") && passengerPhone.length in 10..16) {
        runCatching {
          db.collection(COLLECTION_USERS)
            .document(passengerPhone)
            .collection(SUBCOLLECTION_BOOKINGS)
            .document(booking.bookingId)
            .update(payload)
            .await()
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

  override suspend fun declineBooking(
    rideId: String,
    booking: RideBookingDoc,
  ): Result<Unit> =
    cancelDriverBookingInternal(
      rideId = rideId,
      booking = booking,
      confirmedOnly = false,
    )

  override suspend fun expirePendingBooking(
    rideId: String,
    booking: RideBookingDoc,
  ): Result<Unit> =
    cancelDriverBookingInternal(
      rideId = rideId,
      booking = booking,
      confirmedOnly = true,
    )

  private suspend fun cancelDriverBookingInternal(
    rideId: String,
    booking: RideBookingDoc,
    confirmedOnly: Boolean,
  ): Result<Unit> {
    val path = "$COLLECTION_RIDES/$rideId/$SUBCOLLECTION_BOOKINGS/${booking.bookingId}"
    return try {
      requireUserId()
      val rideRef = db.collection(COLLECTION_RIDES).document(rideId)
      val rideBookingRef = rideRef.collection(SUBCOLLECTION_BOOKINGS).document(booking.bookingId)
      val passengerPhone = booking.passengerPhone.trim()
      val hasValidPhone = passengerPhone.startsWith("+") && passengerPhone.length in 10..16
      val userBookingRef =
        if (hasValidPhone) {
          db.collection(COLLECTION_USERS)
            .document(passengerPhone)
            .collection(SUBCOLLECTION_BOOKINGS)
            .document(booking.bookingId)
        } else {
          null
        }

      val cancelPayload =
        mapOf(
          "status" to BookingStatus.CANCELLED.value,
          "updatedAt" to FieldValue.serverTimestamp(),
        )

      db.runTransaction { transaction ->
          val rideBookingSnap = transaction.get(rideBookingRef)
          val rideSnap = transaction.get(rideRef)

          val currentStatus = rideBookingSnap.getString("status").orEmpty()
          val isAllowedStatus =
            if (confirmedOnly) {
              currentStatus == BookingStatus.CONFIRMED.value
            } else {
              currentStatus == BookingStatus.CONFIRMED.value ||
                currentStatus == BookingStatus.ACCEPTED.value
            }
          if (!isAllowedStatus) {
            throw IllegalStateException(
              if (confirmedOnly) "Pending booking is no longer awaiting confirmation."
              else "Only pending or accepted bookings can be declined."
            )
          }

          transaction.update(rideBookingRef, cancelPayload)

          val rideStatus = rideSnap.getString("status").orEmpty()
          if (rideSnap.exists() &&
            (rideStatus == RideLifecycleStatus.ACTIVE.value ||
              rideStatus == RideLifecycleStatus.IN_PROGRESS.value)
          ) {
            val currentAvailable = (rideSnap.getLong("availableSeats") ?: 0L).toInt()
            val totalSeats =
              (rideSnap.getLong("totalSeats") ?: (currentAvailable + booking.seatsBooked).toLong())
                .toInt()
            val restored = (currentAvailable + booking.seatsBooked).coerceAtMost(totalSeats)
            transaction.update(
              rideRef,
              mapOf(
                "availableSeats" to restored,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
        }
        .await()

      if (userBookingRef != null) {
        runCatching {
          userBookingRef.update(cancelPayload).await()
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

  override suspend fun verifyAndMarkPassengerOnboard(
    rideId: String,
    bookingId: String,
  ): Result<Unit> {
    val path = "$COLLECTION_RIDES/$rideId/$SUBCOLLECTION_BOOKINGS/$bookingId"
    return try {
      requireUserId()
      val bookingRef =
        db.collection(COLLECTION_RIDES)
          .document(rideId)
          .collection(SUBCOLLECTION_BOOKINGS)
          .document(bookingId)
      val snap = bookingRef.get().await()
      val currentStatus = snap.getString("status").orEmpty()
      if (currentStatus != BookingStatus.ACCEPTED.value) {
        throw IllegalStateException("Accept booking before verifying boarding PIN.")
      }
      val passengerPhone = snap.getString("passengerPhone")?.trim().orEmpty()

      bookingRef
        .update(
          mapOf(
            "status" to BookingStatus.ONBOARD.value,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      if (passengerPhone.startsWith("+") && passengerPhone.length in 10..16) {
        runCatching {
          db.collection(COLLECTION_USERS)
            .document(passengerPhone)
            .collection(SUBCOLLECTION_BOOKINGS)
            .document(bookingId)
            .update(
              mapOf(
                "status" to BookingStatus.ONBOARD.value,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
            .await()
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

  override suspend fun completeAllOnboardBookings(
    rideId: String,
    bookings: List<RideBookingDoc>,
  ): Result<Unit> {
    val path = "$COLLECTION_RIDES/$rideId/$SUBCOLLECTION_BOOKINGS"
    return try {
      requireUserId()
      val onboard = bookings.filter { it.resolvedStatus() == BookingStatus.ONBOARD }
      val unboardedActive =
        bookings.filter {
          val st = it.resolvedStatus()
          st == BookingStatus.CONFIRMED || st == BookingStatus.ACCEPTED
        }
      if (onboard.isNotEmpty() || unboardedActive.isNotEmpty()) {
        val batch = db.batch()
        val rideBookingsCol = db.collection(COLLECTION_RIDES).document(rideId).collection(SUBCOLLECTION_BOOKINGS)
        val completePayload =
          mapOf(
            "status" to BookingStatus.COMPLETED.value,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        val cancelPayload =
          mapOf(
            "status" to BookingStatus.CANCELLED.value,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        onboard.forEach { booking ->
          batch.update(rideBookingsCol.document(booking.bookingId), completePayload)
        }
        unboardedActive.forEach { booking ->
          batch.update(rideBookingsCol.document(booking.bookingId), cancelPayload)
        }
        batch.commit().await()

        onboard.forEach { booking ->
          val phone = booking.passengerPhone.trim()
          if (phone.startsWith("+") && phone.length in 10..16) {
            runCatching {
              db.collection(COLLECTION_USERS)
                .document(phone)
                .collection(SUBCOLLECTION_BOOKINGS)
                .document(booking.bookingId)
                .update(completePayload)
                .await()
            }
          }
        }
        unboardedActive.forEach { booking ->
          val phone = booking.passengerPhone.trim()
          if (phone.startsWith("+") && phone.length in 10..16) {
            runCatching {
              db.collection(COLLECTION_USERS)
                .document(phone)
                .collection(SUBCOLLECTION_BOOKINGS)
                .document(booking.bookingId)
                .update(cancelPayload)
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

  override suspend fun updateDriverLiveLocation(
    rideId: String,
    latitude: Double,
    longitude: Double,
    updatedAtMillis: Long,
  ): Result<Unit> =
    updateDriverLiveLocationWithSpeed(
      rideId = rideId,
      latitude = latitude,
      longitude = longitude,
      updatedAtMillis = updatedAtMillis,
      speedKmh = null,
    )

  override suspend fun updateDriverLiveLocationWithSpeed(
    rideId: String,
    latitude: Double,
    longitude: Double,
    updatedAtMillis: Long,
    speedKmh: Double?,
  ): Result<Unit> {
    val cleanRideId = rideId.trim()
    val path = "$COLLECTION_RIDES/$cleanRideId"
    return try {
      requireUserId()
      require(cleanRideId.isNotBlank()) { "Ride ID is required for live GPS update" }
      require(latitude in -90.0..90.0 && longitude in -180.0..180.0) {
        "Live GPS coordinates out of range"
      }
      val safeTimestamp = updatedAtMillis.coerceAtLeast(1L)
      val safeSpeed = speedKmh?.takeIf { it.isFinite() && it in 0.0..180.0 }
      val rideRef = db.collection(COLLECTION_RIDES).document(cleanRideId)
      if (com.example.data.remote.BackendCutoverConfig.USE_PRIVATE_TELEMETRY_SUBDOC) {
        val payload =
          buildMap<String, Any> {
            put("driverUserId", requireUserId())
            put("driverLiveLat", latitude)
            put("driverLiveLng", longitude)
            put("driverLiveUpdatedAt", safeTimestamp)
            if (safeSpeed != null) put("driverSpeedKmh", safeSpeed)
            put("updatedAt", FieldValue.serverTimestamp())
          }
        rideRef.collection("live").document("telemetry").set(payload).await()
      } else {
        val payload =
          buildMap<String, Any> {
            put("driverLiveLat", latitude)
            put("driverLiveLng", longitude)
            put("driverLiveUpdatedAt", safeTimestamp)
            if (safeSpeed != null) put("driverSpeedKmh", safeSpeed)
            put("updatedAt", FieldValue.serverTimestamp())
          }
        rideRef.update(payload).await()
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
    const val COLLECTION_RIDES = "rides"
    const val COLLECTION_USERS = "users"
    const val SUBCOLLECTION_BOOKINGS = "bookings"
    const val MAX_DRIVER_ACTIVE_RIDES_SCAN = 50L
    const val MAX_DRIVER_HISTORY_LIMIT = 30L
    const val MAX_RIDE_BOOKINGS_LIMIT = 30L
  }
}
