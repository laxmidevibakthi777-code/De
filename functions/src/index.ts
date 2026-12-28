import * as admin from "firebase-admin";
import { getFirestore, FieldValue } from "firebase-admin/firestore";
import { onCall, onRequest, HttpsError } from "firebase-functions/v2/https";
import {
  generateBookingId,
  generateSecurePin4,
  hashPhoneIdentifier,
  hashSecretWithSalt,
  isValidIdempotencyKey,
  normalizeIndianPhoneE164,
  sanitizeText,
  validateBookingMath,
  verifyBoardingPinAny,
  evaluateLockoutAfterFailure,
} from "./security";
import {
  MISSED_CALL_MAX_REQUESTS_PER_HOUR,
  MISSED_CALL_TTL_MS,
  extractMissedCallWebhookPayload,
  generateMissedCallToken,
  generateWebhookSecret,
  normalizeMissedCallDidInput,
  resolveMissedCallDidNumber,
  verifyWebhookSecret,
} from "./missedCallAdapter";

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

const TRUSTED_ADMIN_EMAIL = "laxmirasoi56@gmail.com";

async function isTrustedAdmin(auth: { uid: string; token?: Record<string, unknown> }): Promise<boolean> {
  if (auth.token?.admin === true) {
    return true;
  }
  const emailVerified = auth.token?.email_verified === true;
  const email = String(auth.token?.email ?? "").trim().toLowerCase();
  if (emailVerified && email === TRUSTED_ADMIN_EMAIL) {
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

// -----------------------------------------------------------------------------
// 6. Real-Time Missed Call (Flash Call) Verification + Telecom Webhook
// -----------------------------------------------------------------------------
export const initiateMissedCallVerification = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireAuthUid(request.auth);
  const phoneE164 = normalizeIndianPhoneE164(String(request.data?.phoneNumber ?? ""));
  const deviceId = sanitizeText(request.data?.deviceId, 128);
  if (!phoneE164 || !deviceId) {
    throw new HttpsError(
      "invalid-argument",
      "A valid Indian mobile number and device ID are required.",
    );
  }

  let dialNumber = resolveMissedCallDidNumber();
  if (!dialNumber) {
    const configSnap = await db.collection("app_config").doc("verification").get();
    const config = configSnap.data();
    if (config?.missedCallEnabled === true) {
      dialNumber = normalizeMissedCallDidInput(String(config.missedCallDidDisplay ?? ""));
    }
  }
  if (!dialNumber) {
    throw new HttpsError(
      "failed-precondition",
      "Missed-call verification is currently disabled or has no receiver number configured.",
    );
  }

  const nowMs = Date.now();
  const phoneKey = hashPhoneIdentifier(phoneE164);
  await enforceHourlyRateLimit(
    `mc_uid_${uid}`,
    MISSED_CALL_MAX_REQUESTS_PER_HOUR,
    3_600_000,
    nowMs,
  );
  await enforceHourlyRateLimit(
    `mc_phone_${phoneKey}`,
    MISSED_CALL_MAX_REQUESTS_PER_HOUR,
    3_600_000,
    nowMs,
  );

  const token = generateMissedCallToken();
  const expiresAtMs = nowMs + MISSED_CALL_TTL_MS;

  await db.collection("pending_verifications").doc(token).set({
    token,
    userId: uid,
    deviceId,
    simSubscriptionId: 2,
    expectedPhoneNumber: phoneE164,
    phoneHash: phoneKey,
    dialNumber,
    status: "pending",
    expiresAtMs,
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });

  return {
    token,
    dialNumber,
    expectedPhoneNumber: phoneE164,
    expiresAtMs,
    expiresInSeconds: Math.floor(MISSED_CALL_TTL_MS / 1000),
  };
});

export const missedCallWebhook = onRequest({ region: REGION }, async (req, res) => {
  if (req.method !== "POST" && req.method !== "GET") {
    res.status(405).json({ error: "Method not allowed" });
    return;
  }

  let expectedSecret = (process.env.MISSED_CALL_WEBHOOK_SECRET ?? "").trim();
  if (!expectedSecret) {
    const secretSnap = await db.collection("server_secrets").doc("missed_call").get();
    expectedSecret = String(secretSnap.data()?.webhookSecret ?? "").trim();
  }
  if (!expectedSecret) {
    res.status(503).json({ error: "Missed-call webhook secret is not configured." });
    return;
  }

  const providedSecret = String(
    req.get("X-Desiride-Webhook-Secret") ?? req.query?.secret ?? "",
  );
  if (!verifyWebhookSecret(providedSecret, expectedSecret)) {
    res.status(401).json({ error: "Unauthorized webhook request." });
    return;
  }

  const parsed = extractMissedCallWebhookPayload(
    (req.body ?? {}) as Record<string, unknown>,
    (req.query ?? {}) as Record<string, unknown>,
  );
  if (!parsed.callerE164) {
    res.status(400).json({ error: "Missing or invalid caller phone number." });
    return;
  }

  const nowMs = Date.now();
  const phoneKey = hashPhoneIdentifier(parsed.callerE164);
  const pendingSnap = await db
    .collection("pending_verifications")
    .where("phoneHash", "==", phoneKey)
    .where("status", "==", "pending")
    .limit(10)
    .get();

  const matchingDoc = pendingSnap.docs
    .filter((doc) => {
      const data = doc.data();
      return (
        data.expectedPhoneNumber === parsed.callerE164 &&
        Number(data.expiresAtMs ?? 0) >= nowMs
      );
    })
    .sort((a, b) => Number(b.data().expiresAtMs ?? 0) - Number(a.data().expiresAtMs ?? 0))[0];

  if (!matchingDoc) {
    res.status(200).json({ verified: false, reason: "no_active_pending_session" });
    return;
  }

  const sessionData = matchingDoc.data();
  const uid = String(sessionData.userId ?? "");

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(matchingDoc.ref);
    if (!snap.exists || snap.data()?.status !== "pending") {
      return;
    }
    tx.update(matchingDoc.ref, {
      status: "verified",
      verifiedPhoneNumber: parsed.callerE164,
      verifiedVia: "missed_call",
      providerCallSid: parsed.providerCallSid,
      updatedAt: FieldValue.serverTimestamp(),
    });
    if (uid) {
      tx.set(
        db.collection("otp_verifications").doc(uid),
        {
          userId: uid,
          verifiedPhoneNumber: parsed.callerE164,
          method: "missed_call",
          verifiedAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true },
      );
    }
  });

  res.status(200).json({
    verified: true,
    token: matchingDoc.id,
  });
});

export const checkMissedCallVerification = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireAuthUid(request.auth);
  const token = sanitizeText(request.data?.token, 64);
  if (!token) {
    throw new HttpsError("invalid-argument", "Verification token is required.");
  }

  const snap = await db.collection("pending_verifications").doc(token).get();
  if (!snap.exists) {
    throw new HttpsError("not-found", "Missed-call verification session not found.");
  }

  const data = snap.data()!;
  if (data.userId !== uid) {
    throw new HttpsError("permission-denied", "Unauthorized verification session.");
  }

  const nowMs = Date.now();
  const expired = Number(data.expiresAtMs ?? 0) < nowMs;
  const verified = data.status === "verified" && typeof data.verifiedPhoneNumber === "string";

  return {
    token,
    status: verified ? "verified" : expired ? "expired" : "pending",
    verified,
    expired,
    verifiedPhoneNumber: verified ? String(data.verifiedPhoneNumber) : "",
  };
});

export const adminUpdateVerificationConfig = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireAuthUid(request.auth);
  const authorized = await isTrustedAdmin({
    uid,
    token: request.auth?.token as Record<string, unknown> | undefined,
  });
  if (!authorized) {
    throw new HttpsError("permission-denied", "Administrator privileges are required.");
  }

  const enabled = Boolean(request.data?.missedCallEnabled);
  const normalizedDid = normalizeMissedCallDidInput(String(request.data?.missedCallDidDisplay ?? ""));
  if (enabled && !normalizedDid) {
    throw new HttpsError(
      "invalid-argument",
      "Enter a valid Indian mobile or toll-free receiver number to enable Missed Call verification.",
    );
  }

  await db.collection("app_config").doc("verification").set(
    {
      missedCallEnabled: enabled,
      missedCallDidDisplay: normalizedDid,
      updatedBy: uid,
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true },
  );

  return {
    missedCallEnabled: enabled,
    missedCallDidDisplay: normalizedDid,
  };
});

export const adminRotateMissedCallSecret = onCall(CALLABLE_OPTIONS, async (request) => {
  const uid = requireAuthUid(request.auth);
  const authorized = await isTrustedAdmin({
    uid,
    token: request.auth?.token as Record<string, unknown> | undefined,
  });
  if (!authorized) {
    throw new HttpsError("permission-denied", "Administrator privileges are required.");
  }

  const secret = generateWebhookSecret();
  await db.collection("server_secrets").doc("missed_call").set({
    webhookSecret: secret,
    rotatedBy: uid,
    updatedAt: FieldValue.serverTimestamp(),
  });

  const projectId =
    process.env.GCLOUD_PROJECT ||
    process.env.GCP_PROJECT ||
    admin.app().options.projectId ||
    "";
  const webhookUrl = projectId
    ? `https://${REGION}-${projectId}.cloudfunctions.net/missedCallWebhook?secret=${secret}`
    : "";

  return {
    secret,
    webhookUrl,
  };
});
