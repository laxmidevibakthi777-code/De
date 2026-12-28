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

class InvalidBookingDataException(
  message: String = "Booking details are invalid or incomplete.",
) : Exception(message)

class BookingNotCancellableException(
  message: String = "Only pending or accepted bookings can be cancelled.",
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
    acceptDeadlineMs: Long? = null,
    reassignAttempt: Int = 0,
    reassignedFromDriverName: String = "",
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
                effectiveRideDistanceKm(center.latitude, center.longitude, ride) <= radiusKm
            }
            .sortedBy { effectiveRideDistanceKm(center.latitude, center.longitude, it) }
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
            .limit(MAX_RIDES_PER_BOUND)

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
      val query =
        db.collection(path)
          .whereEqualTo("passengerUserId", riderUserId)
          .limit(MAX_MY_BOOKINGS_LIMIT)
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
    acceptDeadlineMs: Long?,
    reassignAttempt: Int,
    reassignedFromDriverName: String,
  ): Result<UserBookingDoc> {
    val bookingId = SecureRandomIds.generateBookingId()
    val path = "$COLLECTION_RIDES/${ride.id}/$SUBCOLLECTION_BOOKINGS/$bookingId"
    return try {
      val uid = requireUserId()
      if (ride.id.isBlank()) {
        throw InvalidBookingDataException("Ride identifier is missing.")
      }
      val cleanRiderPhone = normalizeIndianPhoneE164(riderPhone)
      if (!isValidE164Phone(cleanRiderPhone)) {
        throw InvalidBookingDataException("Verified rider mobile number is required.")
      }
      val cleanRiderName = ensureMinLength(riderName, minLen = 2, maxLen = 80, fallback = "DesiRide Passenger")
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
      val safeAcceptDeadlineMs = acceptDeadlineMs?.takeIf { it > 0L }
      val safeReassignAttempt = reassignAttempt.coerceIn(0, 5)
      val cleanReassignedFrom = reassignedFromDriverName.trim().take(80)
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
            val rawDriverPhone = rideSnap.getString("driverPhone").orEmpty().ifBlank { ride.driverPhone }
            val driverPhone = normalizeIndianPhoneE164(rawDriverPhone)
            if (!isValidE164Phone(driverPhone)) {
              throw InvalidBookingDataException("Driver contact number is invalid.")
            }
            val driverName =
              ensureMinLength(
                rideSnap.getString("driverName").orEmpty().ifBlank { ride.driverName },
                minLen = 2,
                maxLen = 80,
                fallback = "DesiRide Driver",
              )
            val vehicleNumber =
              ensureMinLength(
                rideSnap.getString("vehicleNumber").orEmpty().ifBlank { ride.vehicleNumber },
                minLen = 4,
                maxLen = 24,
                fallback = "BR0000",
              )
            val rawVehicleType =
              rideSnap.getString("vehicleType").orEmpty().ifBlank { ride.vehicleType.name }
            val vehicleType =
              if (rawVehicleType in VALID_VEHICLE_TYPES) rawVehicleType else ride.vehicleType.name
            val fromName =
              ensureMinLength(
                rideSnap.getString("fromName").orEmpty().ifBlank { ride.pickupLocation.name },
                minLen = 2,
                maxLen = 120,
                fallback = "Pickup",
              )
            val toName =
              ensureMinLength(
                rideSnap.getString("toName").orEmpty().ifBlank { ride.dropLocation.name },
                minLen = 2,
                maxLen = 120,
                fallback = "Drop",
              )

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
                if (safeAcceptDeadlineMs != null) {
                  put("acceptDeadlineMs", safeAcceptDeadlineMs)
                }
                if (safeReassignAttempt > 0) {
                  put("reassignAttempt", safeReassignAttempt)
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
                put("driverPhone", driverPhone)
                put("driverName", driverName)
                put("vehicleNumber", vehicleNumber)
                put("vehicleType", vehicleType)
                put("fromName", fromName)
                put("toName", toName)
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
                if (safeAcceptDeadlineMs != null) {
                  put("acceptDeadlineMs", safeAcceptDeadlineMs)
                }
                if (safeReassignAttempt > 0) {
                  put("reassignAttempt", safeReassignAttempt)
                }
                if (cleanReassignedFrom.isNotBlank()) {
                  put("reassignedFromDriverName", cleanReassignedFrom)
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
              driverPhone = driverPhone,
              driverName = driverName,
              vehicleNumber = vehicleNumber,
              vehicleType = vehicleType,
              fromName = fromName,
              toName = toName,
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
              acceptDeadlineMs = safeAcceptDeadlineMs ?: 0L,
              reassignAttempt = safeReassignAttempt,
              reassignedFromDriverName = cleanReassignedFrom,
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
    } catch (e: InvalidBookingDataException) {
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
      if (!isValidE164Phone(cleanRiderPhone)) {
        throw InvalidBookingDataException("Verified rider mobile number is required.")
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
            throw BookingNotCancellableException("Only pending or accepted bookings can be cancelled.")
          }

          transaction.update(
            userBookingRef,
            mapOf(
              "status" to BookingStatus.CANCELLED.value,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )

          val rideBookingStatus = rideBookingSnap.getString("status").orEmpty()
          val shouldCancelManifestAndRestore =
            shouldRestoreSeatsOnCancel(
              rideBookingExists = rideBookingSnap.exists(),
              rideBookingStatus = rideBookingStatus,
            )
          if (shouldCancelManifestAndRestore) {
            transaction.update(
              rideBookingRef,
              mapOf(
                "status" to BookingStatus.CANCELLED.value,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }

          val rideStatus = rideSnap.getString("status").orEmpty()
          if (shouldCancelManifestAndRestore &&
            rideSnap.exists() &&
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

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: BookingNotCancellableException) {
      Result.failure(e)
    } catch (e: InvalidBookingDataException) {
      Result.failure(e)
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
    const val DEFAULT_RADIUS_METERS = 25_000.0
    const val MAX_RIDES_PER_BOUND = 15L
    const val MAX_MY_BOOKINGS_LIMIT = 25L
    private val VALID_VEHICLE_TYPES = setOf("AUTO", "BIKE")

    fun normalizeIndianPhoneE164(raw: String): String {
      val digits = raw.filter { it.isDigit() }
      return when {
        digits.length == 10 -> "+91$digits"
        digits.length == 12 && digits.startsWith("91") -> "+$digits"
        raw.trim().startsWith("+") && digits.length in 10..15 -> "+$digits"
        else -> ""
      }
    }

    fun isValidE164Phone(phone: String): Boolean =
      phone.startsWith("+") && phone.length in 10..16 && phone.drop(1).all { it.isDigit() }

    internal fun ensureMinLength(
      raw: String,
      minLen: Int,
      maxLen: Int,
      fallback: String,
    ): String {
      val cleaned = raw.trim()
      return if (cleaned.length >= minLen) cleaned.take(maxLen) else fallback.take(maxLen)
    }

    internal fun shouldRestoreSeatsOnCancel(
      rideBookingExists: Boolean,
      rideBookingStatus: String,
    ): Boolean =
      rideBookingExists &&
        (rideBookingStatus == BookingStatus.CONFIRMED.value ||
          rideBookingStatus == BookingStatus.ACCEPTED.value)

    internal fun effectiveRideDistanceKm(
      centerLat: Double,
      centerLng: Double,
      ride: RideDoc,
    ): Double {
      val startDist =
        RideMatcherAlgorithm.haversineKm(centerLat, centerLng, ride.fromLat, ride.fromLng)
      val liveDist =
        ride.liveDriverPoint()?.let {
          RideMatcherAlgorithm.haversineKm(centerLat, centerLng, it.latitude, it.longitude)
        } ?: Double.MAX_VALUE
      val stopDist =
        ride.stopLocations
          .filter { it.lat in -90.0..90.0 && it.lng in -180.0..180.0 && !(it.lat == 0.0 && it.lng == 0.0) }
          .minOfOrNull { RideMatcherAlgorithm.haversineKm(centerLat, centerLng, it.lat, it.lng) }
          ?: Double.MAX_VALUE
      return minOf(startDist, liveDist, stopDist)
    }
  }
}
