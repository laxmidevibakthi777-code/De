package com.example.data.repository

import android.content.Context
import com.example.data.model.BookingStatus
import com.example.data.model.PlaceLocation
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.RidePost
import com.example.data.model.UserBookingDoc
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.RideMatcherAlgorithm
import com.example.util.BoardingPinSecurity
import com.example.util.SecureRandomIds
import com.firebase.geofire.GeoFireUtils
import com.firebase.geofire.GeoLocation
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.tasks.await

class RideSoldOutException(message: String = "Seat just sold out") : Exception(message)

class SelfBookingNotAllowedException(
  message: String = "Drivers cannot book seats on their own ride.",
) : Exception(message)

interface RideGateway {
  fun observeNearbyActiveRides(
    centerLat: Double,
    centerLng: Double,
    radiusMeters: Double = RideRepository.DEFAULT_RADIUS_METERS,
  ): Flow<List<RidePost>>

  fun observeMyBookings(
    riderPhone: String,
    riderUserId: String,
  ): Flow<List<UserBookingDoc>>

  suspend fun bookSeatTransaction(
    ride: RidePost,
    riderPhone: String,
    riderName: String,
    seatsRequested: Int,
    pickupNote: String,
    pickupLocation: PlaceLocation? = null,
    phoneVerifiedViaHint: Boolean? = null,
    dropLocation: PlaceLocation? = null,
  ): Result<UserBookingDoc>

  suspend fun cancelSeatTransaction(
    booking: UserBookingDoc,
    riderPhone: String,
  ): Result<Unit>

  fun observeRideById(rideId: String): Flow<RideDoc?> = emptyFlow()
}

class RideRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) : RideGateway {

  constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

  private fun requireUserId(): String =
    auth.currentUser?.uid?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("Please sign in to access live rides and bookings.")

  override fun observeNearbyActiveRides(
    centerLat: Double,
    centerLng: Double,
    radiusMeters: Double,
  ): Flow<List<RidePost>> =
    callbackFlow {
      val uid = auth.currentUser?.uid
      if (uid.isNullOrBlank()) {
        trySend(emptyList())
        close()
        return@callbackFlow
      }

      val center = GeoLocation(centerLat.coerceIn(-90.0, 90.0), centerLng.coerceIn(-180.0, 180.0))
      val bounds = GeoFireUtils.getGeoHashQueryBounds(center, radiusMeters)
      val radiusKm = radiusMeters / 1000.0
      val buckets = mutableMapOf<Int, List<RideDoc>>()
      val registrations = mutableListOf<ListenerRegistration>()

      fun emitMerged() {
        val merged =
          buckets.values
            .flatten()
            .distinctBy { it.rideId }
            .filter { ride ->
              ride.rideId.isNotBlank() &&
                (ride.status == RideLifecycleStatus.ACTIVE.value ||
                  ride.status == RideLifecycleStatus.IN_PROGRESS.value) &&
                ride.availableSeats > 0 &&
                RideMatcherAlgorithm.haversineKm(
                  center.latitude,
                  center.longitude,
                  ride.fromLat,
                  ride.fromLng,
                ) <= radiusKm
            }
            .sortedBy {
              RideMatcherAlgorithm.haversineKm(
                center.latitude,
                center.longitude,
                it.fromLat,
                it.fromLng,
              )
            }
            .map { it.toRidePost() }
        trySend(merged)
      }

      bounds.forEachIndexed { index, bound ->
        val query =
          db.collection(COLLECTION_RIDES)
            .whereIn(
              "status",
              listOf(RideLifecycleStatus.ACTIVE.value, RideLifecycleStatus.IN_PROGRESS.value),
            )
            .orderBy("pickupGeohash")
            .startAt(bound.startHash)
            .endAt(bound.endHash)

        val reg =
          query.addSnapshotListener { snapshot, error ->
            if (error != null) {
              if (auth.currentUser?.uid == uid) {
                handleFirestoreError(error, OperationType.LIST, COLLECTION_RIDES)
              }
              close(error)
              return@addSnapshotListener
            }

            val docs =
              snapshot?.documents
                ?.mapNotNull { doc ->
                  doc.toObject(
                    RideDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                  )?.let { parsed ->
                    if (parsed.rideId.isBlank()) parsed.copy(rideId = doc.id) else parsed
                  }
                }
                .orEmpty()
            synchronized(buckets) {
              buckets[index] = docs
              emitMerged()
            }
          }
        registrations.add(reg)
      }

      if (bounds.isEmpty()) {
        trySend(emptyList())
      }

      awaitClose {
        registrations.forEach { it.remove() }
      }
    }

  override fun observeMyBookings(
    riderPhone: String,
    riderUserId: String,
  ): Flow<List<UserBookingDoc>> =
    callbackFlow {
      val cleanPhone = normalizeIndianPhoneE164(riderPhone)
      if (cleanPhone.isBlank() || riderUserId.isBlank()) {
        trySend(emptyList())
        close()
        return@callbackFlow
      }

      val path = "$COLLECTION_USERS/$cleanPhone/$SUBCOLLECTION_BOOKINGS"
      val query = db.collection(path).whereEqualTo("passengerUserId", riderUserId)
      val registration =
        query.addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (auth.currentUser?.uid == riderUserId) {
              handleFirestoreError(error, OperationType.LIST, path)
            }
            close(error)
            return@addSnapshotListener
          }

          val bookings =
            snapshot?.documents
              ?.mapNotNull { doc ->
                doc.toObject(
                  UserBookingDoc::class.java,
                  DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )?.let { parsed ->
                  if (parsed.bookingId.isBlank()) parsed.copy(bookingId = doc.id) else parsed
                }
              }
              ?.sortedWith(
                compareBy<UserBookingDoc> {
                  when (it.resolvedStatus()) {
                    BookingStatus.CONFIRMED -> 0
                    BookingStatus.ACCEPTED -> 1
                    BookingStatus.ONBOARD -> 2
                    BookingStatus.COMPLETED -> 3
                    BookingStatus.CANCELLED -> 4
                  }
                }.thenByDescending { it.createdAt?.seconds ?: 0L }
              )
              .orEmpty()

          trySend(bookings)
        }

      awaitClose { registration.remove() }
    }

  override suspend fun bookSeatTransaction(
    ride: RidePost,
    riderPhone: String,
    riderName: String,
    seatsRequested: Int,
    pickupNote: String,
    pickupLocation: PlaceLocation?,
    phoneVerifiedViaHint: Boolean?,
    dropLocation: PlaceLocation?,
  ): Result<UserBookingDoc> {
    val bookingId = SecureRandomIds.generateBookingId()
    val path = "$COLLECTION_RIDES/${ride.id}/$SUBCOLLECTION_BOOKINGS/$bookingId"
    return try {
      val uid = requireUserId()
      val cleanRiderPhone = normalizeIndianPhoneE164(riderPhone)
      require(cleanRiderPhone.startsWith("+") && cleanRiderPhone.length in 10..16) {
        "Verified rider mobile number is required"
      }
      val cleanRiderName = riderName.trim().ifBlank { "DesiRide Passenger" }.take(80)
      val cleanNote = pickupNote.trim().take(160)
      val validPickup =
        pickupLocation?.takeIf {
          it.latitude in -90.0..90.0 &&
            it.longitude in -180.0..180.0 &&
            !(it.latitude == 0.0 && it.longitude == 0.0)
        }
      val cleanPickupLabel = validPickup?.name?.trim()?.take(120).orEmpty()
      val validDrop =
        dropLocation?.takeIf {
          it.latitude in -90.0..90.0 &&
            it.longitude in -180.0..180.0 &&
            !(it.latitude == 0.0 && it.longitude == 0.0)
        }
      val cleanDropLabel = validDrop?.name?.trim()?.take(120).orEmpty()
      val safeSeatsRequested = seatsRequested.coerceIn(1, 10)
      val boardingPin = SecureRandomIds.generateBoardingPin()

      val rideRef = db.collection(COLLECTION_RIDES).document(ride.id)
      val rideBookingRef = rideRef.collection(SUBCOLLECTION_BOOKINGS).document(bookingId)
      val userBookingRef =
        db.collection(COLLECTION_USERS)
          .document(cleanRiderPhone)
          .collection(SUBCOLLECTION_BOOKINGS)
          .document(bookingId)

      val confirmedBooking =
        db.runTransaction { transaction ->
            val rideSnap = transaction.get(rideRef)
            if (!rideSnap.exists()) {
              throw RideSoldOutException("This ride is no longer available.")
            }

            val currentStatus = rideSnap.getString("status").orEmpty()
            val currentAvailable = (rideSnap.getLong("availableSeats") ?: 0L).toInt()
            val pricePerSeat = (rideSnap.getLong("pricePerSeat") ?: ride.pricePerSeat.toLong()).toInt()
            val driverUserId = rideSnap.getString("userId").orEmpty().ifBlank { ride.driverUserId }
            if (driverUserId == uid) {
              throw SelfBookingNotAllowedException()
            }
            val driverPhone = rideSnap.getString("driverPhone").orEmpty().ifBlank { ride.driverPhone }
            val driverName = rideSnap.getString("driverName").orEmpty().ifBlank { ride.driverName }
            val vehicleNumber =
              rideSnap.getString("vehicleNumber").orEmpty().ifBlank { ride.vehicleNumber }
            val vehicleType =
              rideSnap.getString("vehicleType").orEmpty().ifBlank { ride.vehicleType.name }
            val fromName = rideSnap.getString("fromName").orEmpty().ifBlank { ride.pickupLocation.name }
            val toName = rideSnap.getString("toName").orEmpty().ifBlank { ride.dropLocation.name }

            val isBookableStatus =
              currentStatus == RideLifecycleStatus.ACTIVE.value ||
                currentStatus == RideLifecycleStatus.IN_PROGRESS.value
            if (!isBookableStatus || currentAvailable < safeSeatsRequested) {
              throw RideSoldOutException("Maaf karein, seat abhi book ho gayi hai / Seat just sold out")
            }

            val totalFare = (safeSeatsRequested * pricePerSeat).coerceIn(1, 100_000)
            val updatedSeats = (currentAvailable - safeSeatsRequested).coerceAtLeast(0)

            transaction.update(
              rideRef,
              mapOf(
                "availableSeats" to updatedSeats,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )

            val manifestPayload =
              buildMap<String, Any> {
                put("bookingId", bookingId)
                put("rideId", ride.id)
                put("driverUserId", driverUserId)
                put("passengerUserId", uid)
                put("passengerName", cleanRiderName)
                put("passengerPhone", cleanRiderPhone)
                if (cleanNote.isNotBlank()) {
                  put("pickupNote", cleanNote)
                }
                if (validPickup != null) {
                  put("pickupLat", validPickup.latitude)
                  put("pickupLng", validPickup.longitude)
                  if (cleanPickupLabel.isNotBlank()) {
                    put("pickupLabel", cleanPickupLabel)
                  }
                }
                if (validDrop != null) {
                  put("dropLat", validDrop.latitude)
                  put("dropLng", validDrop.longitude)
                  if (cleanDropLabel.isNotBlank()) {
                    put("dropLabel", cleanDropLabel)
                  }
                }
                if (phoneVerifiedViaHint != null) {
                  put("phoneVerifiedViaHint", phoneVerifiedViaHint)
                }
                put("seatsBooked", safeSeatsRequested)
                put("totalFare", totalFare)
                put("boardingPinHash", BoardingPinSecurity.hashPin(bookingId, boardingPin))
                put("status", BookingStatus.CONFIRMED.value)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
              }
            transaction.set(rideBookingRef, manifestPayload)

            val userBookingPayload =
              buildMap<String, Any> {
                put("bookingId", bookingId)
                put("rideId", ride.id)
                put("driverUserId", driverUserId)
                put("passengerUserId", uid)
                put("driverPhone", normalizeIndianPhoneE164(driverPhone).ifBlank { driverPhone })
                put("driverName", driverName.take(80))
                put("vehicleNumber", vehicleNumber.take(24))
                put("vehicleType", vehicleType)
                put("fromName", fromName.take(120))
                put("toName", toName.take(120))
                if (cleanNote.isNotBlank()) {
                  put("pickupNote", cleanNote)
                }
                if (validPickup != null) {
                  put("pickupLat", validPickup.latitude)
                  put("pickupLng", validPickup.longitude)
                  if (cleanPickupLabel.isNotBlank()) {
                    put("pickupLabel", cleanPickupLabel)
                  }
                }
                if (validDrop != null) {
                  put("dropLat", validDrop.latitude)
                  put("dropLng", validDrop.longitude)
                  if (cleanDropLabel.isNotBlank()) {
                    put("dropLabel", cleanDropLabel)
                  }
                }
                if (phoneVerifiedViaHint != null) {
                  put("phoneVerifiedViaHint", phoneVerifiedViaHint)
                }
                put("seatsBooked", safeSeatsRequested)
                put("totalFare", totalFare)
                put("boardingPin", boardingPin)
                put("status", BookingStatus.CONFIRMED.value)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
              }
            transaction.set(userBookingRef, userBookingPayload)

            UserBookingDoc(
              bookingId = bookingId,
              rideId = ride.id,
              driverUserId = driverUserId,
              passengerUserId = uid,
              driverPhone = normalizeIndianPhoneE164(driverPhone).ifBlank { driverPhone },
              driverName = driverName.take(80),
              vehicleNumber = vehicleNumber.take(24),
              vehicleType = vehicleType,
              fromName = fromName.take(120),
              toName = toName.take(120),
              pickupNote = cleanNote,
              pickupLat = validPickup?.latitude,
              pickupLng = validPickup?.longitude,
              pickupLabel = cleanPickupLabel,
              dropLat = validDrop?.latitude,
              dropLng = validDrop?.longitude,
              dropLabel = cleanDropLabel,
              phoneVerifiedViaHint = phoneVerifiedViaHint,
              seatsBooked = safeSeatsRequested,
              totalFare = totalFare,
              boardingPin = boardingPin,
              status = BookingStatus.CONFIRMED.value,
            )
          }
          .await()

      Result.success(confirmedBooking)
    } catch (e: CancellationException) {
      throw e
    } catch (e: RideSoldOutException) {
      Result.failure(e)
    } catch (e: SelfBookingNotAllowedException) {
      Result.failure(e)
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override suspend fun cancelSeatTransaction(
    booking: UserBookingDoc,
    riderPhone: String,
  ): Result<Unit> {
    val cleanRiderPhone = normalizeIndianPhoneE164(riderPhone)
    val path = "$COLLECTION_USERS/$cleanRiderPhone/$SUBCOLLECTION_BOOKINGS/${booking.bookingId}"
    return try {
      requireUserId()
      require(cleanRiderPhone.startsWith("+") && cleanRiderPhone.length in 10..16) {
        "Verified rider mobile number is required"
      }

      val userBookingRef =
        db.collection(COLLECTION_USERS)
          .document(cleanRiderPhone)
          .collection(SUBCOLLECTION_BOOKINGS)
          .document(booking.bookingId)
      val rideRef = db.collection(COLLECTION_RIDES).document(booking.rideId)
      val rideBookingRef = rideRef.collection(SUBCOLLECTION_BOOKINGS).document(booking.bookingId)

      db.runTransaction { transaction ->
          val userBookingSnap = transaction.get(userBookingRef)
          val rideBookingSnap = transaction.get(rideBookingRef)
          val rideSnap = transaction.get(rideRef)

          val currentStatus = userBookingSnap.getString("status").orEmpty()
          if (currentStatus != BookingStatus.CONFIRMED.value &&
            currentStatus != BookingStatus.ACCEPTED.value
          ) {
            throw IllegalStateException("Only pending or accepted bookings can be cancelled.")
          }

          transaction.update(
            userBookingRef,
            mapOf(
              "status" to BookingStatus.CANCELLED.value,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )

          val rideBookingStatus = rideBookingSnap.getString("status").orEmpty()
          if (rideBookingSnap.exists() &&
            (rideBookingStatus == BookingStatus.CONFIRMED.value ||
              rideBookingStatus == BookingStatus.ACCEPTED.value)
          ) {
            transaction.update(
              rideBookingRef,
              mapOf(
                "status" to BookingStatus.CANCELLED.value,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }

          val rideStatus = rideSnap.getString("status").orEmpty()
          if (rideSnap.exists() &&
            (rideStatus == RideLifecycleStatus.ACTIVE.value ||
              rideStatus == RideLifecycleStatus.IN_PROGRESS.value)
          ) {
            val currentAvailable = (rideSnap.getLong("availableSeats") ?: 0L).toInt()
            val totalSeats = (rideSnap.getLong("totalSeats") ?: (currentAvailable + booking.seatsBooked).toLong()).toInt()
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

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override fun observeRideById(rideId: String): Flow<RideDoc?> =
    callbackFlow {
      val uid = auth.currentUser?.uid
      val cleanRideId = rideId.trim()
      if (uid.isNullOrBlank() || cleanRideId.isBlank()) {
        trySend(null)
        close()
        return@callbackFlow
      }

      val path = "$COLLECTION_RIDES/$cleanRideId"
      val registration =
        db.collection(COLLECTION_RIDES)
          .document(cleanRideId)
          .addSnapshotListener { snapshot, error ->
            if (error != null) {
              if (auth.currentUser?.uid == uid) {
                handleFirestoreError(error, OperationType.GET, path)
              }
              close(error)
              return@addSnapshotListener
            }

            if (snapshot == null || !snapshot.exists()) {
              trySend(null)
              return@addSnapshotListener
            }

            val parsed =
              snapshot
                .toObject(
                  RideDoc::class.java,
                  DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
                ?.let { doc ->
                  if (doc.rideId.isBlank()) doc.copy(rideId = snapshot.id) else doc
                }
            trySend(parsed)
          }

      awaitClose { registration.remove() }
    }

  companion object {
    const val COLLECTION_RIDES = "rides"
    const val COLLECTION_USERS = "users"
    const val SUBCOLLECTION_BOOKINGS = "bookings"
    const val DEFAULT_RADIUS_METERS = 10_000.0

    fun normalizeIndianPhoneE164(raw: String): String {
      val digits = raw.filter { it.isDigit() }
      return when {
        digits.length == 10 -> "+91$digits"
        digits.length == 12 && digits.startsWith("91") -> "+$digits"
        raw.trim().startsWith("+") && digits.length in 10..15 -> "+$digits"
        else -> ""
      }
    }
  }
}
