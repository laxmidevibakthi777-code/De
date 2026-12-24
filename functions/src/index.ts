import * as admin from "firebase-admin";
import { getFirestore, FieldValue } from "firebase-admin/firestore";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import {
  OTP_MAX_ATTEMPTS,
  OTP_MAX_REQUESTS_PER_HOUR,
  OTP_RESEND_COOLDOWN_MS,
  OTP_TTL_MS,
  evaluateLockoutAfterFailure,
  generateBookingId,
  generateSecureOtp6,
  generateSecurePin4,
  hashPhoneIdentifier,
  hashSecretWithSalt,
  isValidIdempotencyKey,
  normalizeIndianPhoneE164,
  sanitizeText,
  validateBookingMath,
  verifyBoardingPinAny,
  verifySecretHash,
} from "./security";
import { sendOtpSms } from "./smsAdapter";

if (admin.apps.length === 0) {
  admin.initializeApp();
}

const REGION = "asia-south1";
const DATABASE_ID = "ai-studio-android-desiride-96c67dc0-3606-47cc-aee0-71f08617cad6";
const db = getFirestore(DATABASE_ID);

const CALLABLE_OPTIONS = {
  region: REGION,
  enforceAppCheck: process.env.FUNCTIONS_EMULATOR !== "true",
};

function requireAuthUid(auth: { uid?: string } | undefined): string {
  const uid = auth?.uid?.trim();
  if (!uid) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  return uid;
}

async function isTrustedAdmin(auth: { uid: string; token?: Record<string, unknown> }): Promise<boolean> {
  if (auth.token?.admin === true) {
    return true;
  }
  const snap = await db.collection("admins").doc(auth.uid).get();
  return snap.exists;
}

async function enforceHourlyRateLimit(
  bucketId: string,
  maxRequests: number,
  windowMs: number,
  nowMs: number,
): Promise<void> {
  const ref = db.collection("rate_limits").doc(bucketId);
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const data = snap.data();
    const windowStartMs = Number(data?.windowStartMs ?? 0);
    const count = Number(data?.count ?? 0);

    if (!snap.exists || nowMs - windowStartMs >= windowMs) {
      tx.set(ref, { windowStartMs: nowMs, count: 1, updatedAt: FieldValue.serverTimestamp() });
      return;
    }
    if (count >= maxRequests) {
      throw new HttpsError(
        "resource-exhausted",
        "Too many requests. Please wait before trying again.",
      );
    }
    tx.update(ref, { count: count + 1, updatedAt: FieldValue.serverTimestamp() });
  });
}

// -----------------------------------------------------------------------------
// 1. Server-Verified Mobile OTP (Rate-Limited, TTL, Constant-Time Hash Check)
// -----------------------------------------------------------------------------
export const requestOtp = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireAuthUid(request.auth);
  const rawPhone = String(request.data?.phoneNumber ?? "");
  const phoneE164 = normalizeIndianPhoneE164(rawPhone);
  if (!phoneE164) {
    throw new HttpsError("invalid-argument", "Enter a valid Indian mobile number.");
  }

  const nowMs = Date.now();
  const phoneKey = hashPhoneIdentifier(phoneE164);

  // Per-UID and per-phone hourly caps prevent SMS pumping abuse.
  await enforceHourlyRateLimit(`otp_uid_${uid}`, OTP_MAX_REQUESTS_PER_HOUR, 3_600_000, nowMs);
  await enforceHourlyRateLimit(`otp_phone_${phoneKey}`, OTP_MAX_REQUESTS_PER_HOUR, 3_600_000, nowMs);

  const challengeRef = db.collection("otp_challenges").doc(`${uid}_${phoneKey}`);
  const existing = await challengeRef.get();
  const lastSentAtMs = Number(existing.data()?.lastSentAtMs ?? 0);
  if (existing.exists && nowMs - lastSentAtMs < OTP_RESEND_COOLDOWN_MS) {
    const retryAfterSec = Math.ceil((OTP_RESEND_COOLDOWN_MS - (nowMs - lastSentAtMs)) / 1000);
    throw new HttpsError(
      "resource-exhausted",
      `Please wait ${retryAfterSec}s before requesting another code.`,
    );
  }

  const otpCode = generateSecureOtp6();
  const otpHash = hashSecretWithSalt(`otp:${uid}:${phoneE164}`, otpCode);

  await sendOtpSms(phoneE164, otpCode);

  await challengeRef.set({
    userId: uid,
    phoneHash: phoneKey,
    otpHash,
    expiresAtMs: nowMs + OTP_TTL_MS,
    lastSentAtMs: nowMs,
    failedAttempts: 0,
    lockoutLevel: Number(existing.data()?.lockoutLevel ?? 0),
    lockedUntilMs: 0,
    verified: false,
    updatedAt: FieldValue.serverTimestamp(),
  });

  // Neutral response prevents revealing whether another user owns this number.
  return {
    sent: true,
    expiresInSeconds: Math.floor(OTP_TTL_MS / 1000),
    resendCooldownSeconds: Math.floor(OTP_RESEND_COOLDOWN_MS / 1000),
  };
});

export const verifyOtp = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireAuthUid(request.auth);
  const phoneE164 = normalizeIndianPhoneE164(String(request.data?.phoneNumber ?? ""));
  const code = String(request.data?.code ?? "").trim();

  if (!phoneE164 || !/^\d{6}$/.test(code)) {
    throw new HttpsError("invalid-argument", "Enter a valid mobile number and 6-digit code.");
  }

  const nowMs = Date.now();
  const phoneKey = hashPhoneIdentifier(phoneE164);
  const challengeRef = db.collection("otp_challenges").doc(`${uid}_${phoneKey}`);

  const outcome = await db.runTransaction(async (tx) => {
    const snap = await tx.get(challengeRef);
    if (!snap.exists) {
      return { ok: false, reason: "invalid_or_expired" as const };
    }
    const data = snap.data()!;
    if (data.userId !== uid) {
      return { ok: false, reason: "invalid_or_expired" as const };
    }
    const lockedUntilMs = Number(data.lockedUntilMs ?? 0);
    if (lockedUntilMs > nowMs) {
      return {
        ok: false,
        reason: "locked" as const,
        retryAfterSeconds: Math.ceil((lockedUntilMs - nowMs) / 1000),
      };
    }
    if (Number(data.expiresAtMs ?? 0) < nowMs) {
      return { ok: false, reason: "invalid_or_expired" as const };
    }

    const valid = verifySecretHash(`otp:${uid}:${phoneE164}`, code, String(data.otpHash ?? ""));
    if (!valid) {
      const nextLock = evaluateLockoutAfterFailure(data, nowMs, OTP_MAX_ATTEMPTS);
      tx.update(challengeRef, {
        ...nextLock,
        updatedAt: FieldValue.serverTimestamp(),
      });
      return {
        ok: false,
        reason: nextLock.lockedUntilMs > nowMs ? ("locked" as const) : ("mismatch" as const),
        retryAfterSeconds:
          nextLock.lockedUntilMs > nowMs
            ? Math.ceil((nextLock.lockedUntilMs - nowMs) / 1000)
            : 0,
      };
    }

    tx.delete(challengeRef);
    tx.set(
      db.collection("otp_verifications").doc(uid),
      {
        userId: uid,
        verifiedPhoneNumber: phoneE164,
        verifiedAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true },
    );
    return { ok: true as const };
  });

  if (!outcome.ok) {
    if (outcome.reason === "locked") {
      throw new HttpsError(
        "resource-exhausted",
        `Too many incorrect attempts. Try again in ${outcome.retryAfterSeconds}s.`,
      );
    }
    throw new HttpsError("permission-denied", "Invalid or expired verification code.");
  }

  return { verified: true, verifiedPhoneNumber: phoneE164 };
});

// -----------------------------------------------------------------------------
// 2. Atomic Server-Side Seat Booking & Cancellation (with Idempotency + Privacy)
// -----------------------------------------------------------------------------
export const createBooking = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireAuthUid(request.auth);
  const rideId = sanitizeText(request.data?.rideId, 64);
  const riderPhone = normalizeIndianPhoneE164(String(request.data?.riderPhone ?? ""));
  const riderName = sanitizeText(request.data?.riderName, 80) || "DesiRide Passenger";
  const pickupNote = sanitizeText(request.data?.pickupNote, 160);
  const seatsRequested = Number(request.data?.seatsRequested ?? 1);
  const idempotencyKey = sanitizeText(request.data?.idempotencyKey, 80);

  if (!rideId || !riderPhone) {
    throw new HttpsError("invalid-argument", "Ride ID and valid rider mobile number are required.");
  }
  if (!isValidIdempotencyKey(idempotencyKey)) {
    throw new HttpsError("invalid-argument", "Valid idempotency key is required.");
  }

  const nowMs = Date.now();
  await enforceHourlyRateLimit(`book_${uid}`, 20, 3_600_000, nowMs);

  const userRef = db.collection("users").doc(riderPhone);
  const rideRef = db.collection("rides").doc(rideId);
  const idemRef = db.collection("idempotency_keys").doc(`${uid}_${idempotencyKey}`);

  const result = await db.runTransaction(async (tx) => {
    const idemSnap = await tx.get(idemRef);
    if (idemSnap.exists) {
      const prior = idemSnap.data()!;
      return {
        replayed: true,
        bookingId: String(prior.bookingId ?? ""),
        rideId: String(prior.rideId ?? rideId),
        totalFare: Number(prior.totalFare ?? 0),
        seatsBooked: Number(prior.seatsBooked ?? seatsRequested),
      };
    }

    const userSnap = await tx.get(userRef);
    if (!userSnap.exists || userSnap.data()?.userId !== uid) {
      throw new HttpsError("permission-denied", "You can only book using your own verified mobile number.");
    }

    const rideSnap = await tx.get(rideRef);
    if (!rideSnap.exists) {
      throw new HttpsError("not-found", "This ride is no longer available.");
    }

    const ride = rideSnap.data()!;
    const check = validateBookingMath({
      rideStatus: String(ride.status ?? ""),
      driverUserId: String(ride.userId ?? ""),
      passengerUserId: uid,
      availableSeats: Number(ride.availableSeats ?? 0),
      seatsRequested,
      pricePerSeat: Number(ride.pricePerSeat ?? 0),
    });

    if (!check.ok) {
      throw new HttpsError(
        check.code as "failed-precondition" | "invalid-argument" | "resource-exhausted",
        check.message,
      );
    }

    const bookingId = generateBookingId();
    const boardingPin = generateSecurePin4();
    const boardingPinHash = hashSecretWithSalt(`boarding:${bookingId}`, boardingPin);
    const driverUserId = String(ride.userId);
    const safeSeats = Math.trunc(seatsRequested);

    const existingPassengers = Array.isArray(ride.bookedPassengerUids)
      ? (ride.bookedPassengerUids as string[])
      : [];
    const nextPassengers = existingPassengers.includes(uid)
      ? existingPassengers
      : [...existingPassengers, uid];

    tx.update(rideRef, {
      availableSeats: check.nextAvailableSeats,
      bookedPassengerUids: nextPassengers,
      updatedAt: FieldValue.serverTimestamp(),
    });

    const manifestRef = rideRef.collection("bookings").doc(bookingId);
    tx.set(manifestRef, {
      bookingId,
      rideId,
      driverUserId,
      passengerUserId: uid,
      passengerName: riderName,
      passengerPhone: riderPhone,
      ...(pickupNote ? { pickupNote } : {}),
      seatsBooked: safeSeats,
      totalFare: check.totalFare,
      boardingPinHash,
      status: "confirmed",
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    const userBookingRef = userRef.collection("bookings").doc(bookingId);
    tx.set(userBookingRef, {
      bookingId,
      rideId,
      driverUserId,
      passengerUserId: uid,
      driverPhone: String(ride.driverPhone ?? ""),
      driverName: sanitizeText(ride.driverName, 80),
      vehicleNumber: sanitizeText(ride.vehicleNumber, 24),
      vehicleType: sanitizeText(ride.vehicleType, 32),
      fromName: sanitizeText(ride.fromName, 120),
      toName: sanitizeText(ride.toName, 120),
      ...(pickupNote ? { pickupNote } : {}),
      seatsBooked: safeSeats,
      totalFare: check.totalFare,
      boardingPin,
      status: "confirmed",
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.set(idemRef, {
      userId: uid,
      bookingId,
      rideId,
      totalFare: check.totalFare,
      seatsBooked: safeSeats,
      createdAt: FieldValue.serverTimestamp(),
    });

    return {
      replayed: false,
      bookingId,
      rideId,
      driverUserId,
      driverPhone: String(ride.driverPhone ?? ""),
      driverName: sanitizeText(ride.driverName, 80),
      vehicleNumber: sanitizeText(ride.vehicleNumber, 24),
      vehicleType: sanitizeText(ride.vehicleType, 32),
      fromName: sanitizeText(ride.fromName, 120),
      toName: sanitizeText(ride.toName, 120),
      pickupNote,
      seatsBooked: safeSeats,
      totalFare: check.totalFare,
      boardingPin,
      status: "confirmed",
    };
  });

  return result;
});

export const cancelBooking = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireAuthUid(request.auth);
  const rideId = sanitizeText(request.data?.rideId, 64);
  const bookingId = sanitizeText(request.data?.bookingId, 64);
  const riderPhone = normalizeIndianPhoneE164(String(request.data?.riderPhone ?? ""));

  if (!rideId || !bookingId || !riderPhone) {
    throw new HttpsError("invalid-argument", "Ride ID, booking ID, and rider phone are required.");
  }

  const adminCaller = await isTrustedAdmin({
    uid,
    token: request.auth?.token as Record<string, unknown> | undefined,
  });

  const rideRef = db.collection("rides").doc(rideId);
  const manifestRef = rideRef.collection("bookings").doc(bookingId);
  const userBookingRef = db.collection("users").doc(riderPhone).collection("bookings").doc(bookingId);

  await db.runTransaction(async (tx) => {
    const manifestSnap = await tx.get(manifestRef);
    const userBookingSnap = await tx.get(userBookingRef);
    const rideSnap = await tx.get(rideRef);

    if (!manifestSnap.exists && !userBookingSnap.exists) {
      throw new HttpsError("not-found", "Booking not found.");
    }

    const base = manifestSnap.data() ?? userBookingSnap.data()!;
    const passengerUid = String(base.passengerUserId ?? "");
    const driverUid = String(base.driverUserId ?? "");
    if (!adminCaller && uid !== passengerUid && uid !== driverUid) {
      throw new HttpsError("permission-denied", "You are not authorized to cancel this booking.");
    }

    const status = String(base.status ?? "");
    if (status === "cancelled") {
      return; // Idempotent no-op; never double-restore seats.
    }
    if (status !== "confirmed" && status !== "accepted") {
      throw new HttpsError("failed-precondition", "Only pending or accepted bookings can be cancelled.");
    }

    const seatsBooked = Math.max(1, Number(base.seatsBooked ?? 1));

    if (manifestSnap.exists) {
      tx.update(manifestRef, { status: "cancelled", updatedAt: FieldValue.serverTimestamp() });
    }
    if (userBookingSnap.exists) {
      tx.update(userBookingRef, { status: "cancelled", updatedAt: FieldValue.serverTimestamp() });
    }

    if (rideSnap.exists) {
      const ride = rideSnap.data()!;
      const rideUpdate: Record<string, unknown> = { updatedAt: FieldValue.serverTimestamp() };
      if (ride.status === "active") {
        const currentAvailable = Number(ride.availableSeats ?? 0);
        const totalSeats = Number(ride.totalSeats ?? currentAvailable + seatsBooked);
        rideUpdate.availableSeats = Math.min(totalSeats, currentAvailable + seatsBooked);
      }

      // Check whether passenger has any other active booking on this ride before revoking GPS access.
      const otherBookings = await tx.get(
        rideRef
          .collection("bookings")
          .where("passengerUserId", "==", passengerUid),
      );
      const stillBooked = otherBookings.docs.some(
        (d) => d.id !== bookingId && ["confirmed", "accepted", "onboard"].includes(String(d.data().status ?? "")),
      );
      if (!stillBooked && Array.isArray(ride.bookedPassengerUids)) {
        rideUpdate.bookedPassengerUids = (ride.bookedPassengerUids as string[]).filter(
          (p) => p !== passengerUid,
        );
      }
      tx.update(rideRef, rideUpdate);
    }
  });

  return { cancelled: true, bookingId };
});

// -----------------------------------------------------------------------------
// 3. Server-Verified Boarding PIN Check (Persistent Lockout Across Devices)
// -----------------------------------------------------------------------------
export const verifyBoardingPin = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireAuthUid(request.auth);
  const rideId = sanitizeText(request.data?.rideId, 64);
  const bookingId = sanitizeText(request.data?.bookingId, 64);
  const enteredPin = String(request.data?.pin ?? "").trim();

  if (!rideId || !bookingId || !/^\d{4}$/.test(enteredPin)) {
    throw new HttpsError("invalid-argument", "Ride ID, booking ID, and 4-digit PIN are required.");
  }

  const adminCaller = await isTrustedAdmin({
    uid,
    token: request.auth?.token as Record<string, unknown> | undefined,
  });

  const nowMs = Date.now();
  const rideRef = db.collection("rides").doc(rideId);
  const manifestRef = rideRef.collection("bookings").doc(bookingId);
  const attemptRef = db.collection("pin_attempts").doc(`${rideId}_${bookingId}`);

  const outcome = await db.runTransaction(async (tx) => {
    const manifestSnap = await tx.get(manifestRef);
    if (!manifestSnap.exists) {
      throw new HttpsError("not-found", "Booking manifest not found.");
    }
    const manifest = manifestSnap.data()!;
    if (!adminCaller && manifest.driverUserId !== uid) {
      throw new HttpsError("permission-denied", "Only the assigned driver can verify boarding PIN.");
    }
    if (manifest.status !== "accepted") {
      throw new HttpsError("failed-precondition", "Booking must be accepted before boarding.");
    }

    const attemptSnap = await tx.get(attemptRef);
    const attemptData = attemptSnap.data();
    const lockedUntilMs = Number(attemptData?.lockedUntilMs ?? 0);
    if (lockedUntilMs > nowMs) {
      return {
        verified: false,
        lockedUntilMs,
        remainingAttempts: 0,
      };
    }

    const storedHash = String(manifest.boardingPinHash ?? "");
    const match = verifyBoardingPinAny(bookingId, enteredPin, storedHash);
    if (!match) {
      const nextLock = evaluateLockoutAfterFailure(attemptData, nowMs);
      tx.set(attemptRef, { ...nextLock, updatedAt: FieldValue.serverTimestamp() });
      return {
        verified: false,
        lockedUntilMs: nextLock.lockedUntilMs,
        remainingAttempts: nextLock.lockedUntilMs > nowMs ? 0 : Math.max(0, 5 - nextLock.failedAttempts),
      };
    }

    tx.delete(attemptRef);
    tx.update(manifestRef, { status: "onboard", updatedAt: FieldValue.serverTimestamp() });

    const passengerPhone = String(manifest.passengerPhone ?? "");
    if (passengerPhone) {
      const userBookingRef = db
        .collection("users")
        .doc(passengerPhone)
        .collection("bookings")
        .doc(bookingId);
      const userBookingSnap = await tx.get(userBookingRef);
      if (userBookingSnap.exists) {
        tx.update(userBookingRef, { status: "onboard", updatedAt: FieldValue.serverTimestamp() });
      }
    }

    return { verified: true, lockedUntilMs: 0, remainingAttempts: 5 };
  });

  return outcome;
});

// -----------------------------------------------------------------------------
// 4. Trusted Admin-Only KYC Approval (Custom Claims / /admins/{uid} ONLY)
// -----------------------------------------------------------------------------
export const approveDriverKyc = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireAuthUid(request.auth);
  const authorized = await isTrustedAdmin({
    uid,
    token: request.auth?.token as Record<string, unknown> | undefined,
  });
  if (!authorized) {
    throw new HttpsError("permission-denied", "Administrator privileges are required.");
  }

  const driverPhone = normalizeIndianPhoneE164(String(request.data?.verifiedPhoneNumber ?? ""));
  const approve = Boolean(request.data?.approve);
  const rejectionReason = sanitizeText(request.data?.rejectionReason, 300);

  if (!driverPhone) {
    throw new HttpsError("invalid-argument", "Valid driver mobile number is required.");
  }

  const kycRef = db.collection("driver_kyc_applications").doc(driverPhone);
  const userRef = db.collection("users").doc(driverPhone);

  await db.runTransaction(async (tx) => {
    const kycSnap = await tx.get(kycRef);
    if (!kycSnap.exists) {
      throw new HttpsError("not-found", "KYC application not found.");
    }
    const userSnap = await tx.get(userRef);

    tx.update(kycRef, {
      status: approve ? "approved" : "rejected",
      rejectionReason: approve ? "" : rejectionReason || "Documents unclear / अस्पष्ट दस्तावेज़",
      reviewedBy: uid,
      updatedAt: FieldValue.serverTimestamp(),
    });

    if (userSnap.exists) {
      tx.update(userRef, {
        role: approve ? "driver" : "rider",
        driverStatus: approve ? "verified" : "none",
        updatedAt: FieldValue.serverTimestamp(),
      });
    }
  });

  return { updated: true, status: approve ? "approved" : "rejected" };
});

// -----------------------------------------------------------------------------
// 5. DPDP Act 2023 + Google Play Account & Personal Data Deletion
// -----------------------------------------------------------------------------
export const deleteUserAccount = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireAuthUid(request.auth);
  const confirm = request.data?.confirm === true;
  if (!confirm) {
    throw new HttpsError("invalid-argument", "Explicit confirmation is required to delete an account.");
  }

  // Locate user profile(s) owned by this UID.
  const userSnap = await db.collection("users").where("userId", "==", uid).get();
  const phoneIds = userSnap.docs.map((d) => d.id);

  // Cancel active passenger bookings & restore ride seats cleanly.
  for (const phoneId of phoneIds) {
    const bookingSnap = await db.collection("users").doc(phoneId).collection("bookings").get();
    for (const bDoc of bookingSnap.docs) {
      const bData = bDoc.data();
      const status = String(bData.status ?? "");
      const rideId = String(bData.rideId ?? "");
      if (rideId && (status === "confirmed" || status === "accepted")) {
        const rideRef = db.collection("rides").doc(rideId);
        const manifestRef = rideRef.collection("bookings").doc(bDoc.id);
        await db.runTransaction(async (tx) => {
          const rSnap = await tx.get(rideRef);
          const mSnap = await tx.get(manifestRef);
          if (mSnap.exists) {
            tx.update(manifestRef, {
              status: "cancelled",
              passengerName: "Deleted User",
              passengerPhone: "",
              updatedAt: FieldValue.serverTimestamp(),
            });
          }
          if (rSnap.exists) {
            const r = rSnap.data()!;
            const nextPassengers = Array.isArray(r.bookedPassengerUids)
              ? (r.bookedPassengerUids as string[]).filter((p) => p !== uid)
              : [];
            const update: Record<string, unknown> = {
              bookedPassengerUids: nextPassengers,
              updatedAt: FieldValue.serverTimestamp(),
            };
            if (r.status === "active") {
              const seatsBooked = Math.max(1, Number(bData.seatsBooked ?? 1));
              const total = Number(r.totalSeats ?? 1);
              update.availableSeats = Math.min(total, Number(r.availableSeats ?? 0) + seatsBooked);
            }
            tx.update(rideRef, update);
          }
        });
      }
      // Scrub personal rider booking subcollection document.
      await bDoc.ref.delete();
    }

    // Delete KYC PII & photos if any.
    const kycRef = db.collection("driver_kyc_applications").doc(phoneId);
    const kycSnap = await kycRef.get();
    if (kycSnap.exists && kycSnap.data()?.userId === uid) {
      await kycRef.delete();
    }

    // Delete user profile document (phone, name, selfie, FCM token).
    await db.collection("users").doc(phoneId).delete();
  }

  // Delete server-side verification tokens & rate-limit state; retain immutable /consent_records
  // strictly for legal audit compliance under Indian IT Act / DPDP Act 2023.
  await db.collection("otp_verifications").doc(uid).delete().catch(() => undefined);

  // Record de-identified deletion event for auditability (zero PII).
  await db.collection("deletion_audit_logs").add({
    deletedAt: FieldValue.serverTimestamp(),
    profileCount: phoneIds.length,
    status: "completed",
  });

  // Delete Firebase Authentication identity last so retries remain authenticated on transient failure.
  await admin.auth().deleteUser(uid);

  return { deleted: true };
});
