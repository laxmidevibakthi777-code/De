const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-desiride-proposed";
const ALICE_UID = "alice_driver_uid";
const BOB_UID = "bob_rider_uid";
const CAROL_UID = "carol_attacker_uid";
const ADMIN_UID = "admin_uid_999";
const ALICE_PHONE = "+919835012345";
const BOB_PHONE = "+919801122334";
const CAROL_PHONE = "+919700011223";
const SAMPLE_JPEG_B64 = "/9j/4AAQSkZJRgABAQAAAQABAAD/";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function consentFields(now = new Date(Date.now() - 2000)) {
  return {
    termsAccepted: true,
    termsVersion: "1.0",
    privacyPolicyVersion: "1.0",
    consentTimestamp: now,
  };
}

function baseUser(uid, phone, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    verifiedPhoneNumber: phone,
    fullName: "Test User",
    boundSubscriptionId: 101,
    deviceId: "device-001",
    role: "rider",
    driverStatus: "none",
    ...consentFields(now),
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function baseKyc(uid, phone, overrides = {}) {
  const now = new Date(Date.now() - 4000);
  return {
    userId: uid,
    verifiedPhoneNumber: phone,
    driverName: "Ramesh Thakur",
    villageName: "Rahika",
    vehicleType: "AUTO",
    vehicleNumber: "BR-32 AU 2201",
    licenseNumber: "BR32-2024-8822",
    selfiePhotoData: SAMPLE_JPEG_B64,
    vehiclePlatePhotoData: SAMPLE_JPEG_B64,
    idCardPhotoData: SAMPLE_JPEG_B64,
    ...consentFields(now),
    status: "pending",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function baseRide(rideId, overrides = {}) {
  const now = new Date(Date.now() - 3000);
  return {
    rideId,
    userId: ALICE_UID,
    driverPhone: ALICE_PHONE,
    driverName: "Ramesh Thakur",
    driverVillage: "Rahika",
    isVerified: true,
    vehicleType: "AUTO",
    vehicleNumber: "BR-32 AU 2201",
    fromName: "Madhubani Station",
    fromLat: 26.3537,
    fromLng: 86.0717,
    pickupGeohash: "tuwq3v4x8",
    toName: "Benipatti",
    toLat: 26.4408,
    toLng: 85.9182,
    dropGeohash: "tuwp9x2m1",
    routePolylinePoints: [
      { lat: 26.3537, lng: 86.0717 },
      { lat: 26.4408, lng: 85.9182 },
    ],
    distanceKm: 19.2,
    durationMins: 35,
    departureTimestamp: Date.now() + 1800000,
    pricePerSeat: 40,
    totalSeats: 3,
    availableSeats: 3,
    status: "active",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules.proposed", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Consent records are append-only, immutable, owner-scoped, and reject missing consent", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const consentId = "cns_bob_reg_001";

  const validConsent = {
    consentId,
    userId: BOB_UID,
    verifiedPhoneNumber: BOB_PHONE,
    role: "rider",
    surface: "registration",
    language: "en",
    termsAccepted: true,
    termsVersion: "1.0",
    privacyPolicyVersion: "1.0",
    consentTimestamp: now,
  };

  await assertFails(unauthDb.collection("consent_records").doc(consentId).set(validConsent));
  await assertFails(
    bobDb.collection("consent_records").doc("cns_false_001").set({
      ...validConsent,
      consentId: "cns_false_001",
      termsAccepted: false,
    })
  );
  await assertFails(
    carolDb.collection("consent_records").doc("cns_spoof_001").set({
      ...validConsent,
      consentId: "cns_spoof_001",
    })
  );
  await assertSucceeds(bobDb.collection("consent_records").doc(consentId).set(validConsent));
  await assertSucceeds(bobDb.collection("consent_records").doc(consentId).get());
  await assertFails(carolDb.collection("consent_records").doc(consentId).get());
  await assertFails(
    bobDb.collection("consent_records").doc(consentId).update({ termsAccepted: false })
  );
  await assertFails(bobDb.collection("consent_records").doc(consentId).delete());
});

test("User & Driver KYC creation require explicit consent and block premature role escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: "laxmirasoi56@gmail.com", email_verified: true })
    .firestore();

  // Missing consent must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_PHONE).set(baseUser(ALICE_UID, ALICE_PHONE, { termsAccepted: false }))
  );
  // Creating directly as driver must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_PHONE).set(baseUser(ALICE_UID, ALICE_PHONE, { role: "driver" }))
  );
  // Valid rider creation succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_PHONE).set(baseUser(ALICE_UID, ALICE_PHONE)));
  // Self-promoting to driver before KYC approval must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_PHONE).update({
      role: "driver",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // KYC without consent must fail
  await assertFails(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set(
      baseKyc(ALICE_UID, ALICE_PHONE, { termsAccepted: false })
    )
  );
  // Valid KYC succeeds; after admin approval role -> driver succeeds
  await assertSucceeds(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set(baseKyc(ALICE_UID, ALICE_PHONE))
  );
  await assertSucceeds(
    adminDb.collection("driver_kyc_applications").doc(ALICE_PHONE).update({
      status: "approved",
      reviewedBy: "laxmirasoi56@gmail.com",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_PHONE).update({
      role: "driver",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Blocks arbitrary seat tampering, self-booking, fare tampering, plaintext PIN, and cross-user booking injection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: "laxmirasoi56@gmail.com", email_verified: true })
    .firestore();
  const now = new Date(Date.now() - 1000);
  const rideId = "ride_sec_001";
  const bookingId = "bkg_sec_001";

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_PHONE).set(baseUser(ALICE_UID, ALICE_PHONE)));
  await assertSucceeds(bobDb.collection("users").doc(BOB_PHONE).set(baseUser(BOB_UID, BOB_PHONE)));
  await assertSucceeds(carolDb.collection("users").doc(CAROL_PHONE).set(baseUser(CAROL_UID, CAROL_PHONE)));
  await assertSucceeds(aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set(baseKyc(ALICE_UID, ALICE_PHONE)));
  await assertSucceeds(
    adminDb.collection("driver_kyc_applications").doc(ALICE_PHONE).update({
      status: "approved",
      reviewedBy: "laxmirasoi56@gmail.com",
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("rides").doc(rideId).set(baseRide(rideId)));

  // Stranger Carol cannot arbitrarily change availableSeats on active ride
  await assertFails(
    carolDb.collection("rides").doc(rideId).update({
      availableSeats: 0,
      updatedAt: now,
    })
  );

  // Driver Alice cannot self-book her own ride
  await assertFails(
    aliceDb.collection("rides").doc(rideId).collection("bookings").doc("bkg_self_01").set({
      bookingId: "bkg_self_01",
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: ALICE_UID,
      passengerName: "Ramesh Thakur",
      passengerPhone: ALICE_PHONE,
      seatsBooked: 1,
      totalFare: 40,
      boardingPinHash: "a".repeat(64),
      status: "confirmed",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Tampered fare (1 instead of 2 * 40 = 80) must fail
  await assertFails(
    bobDb.collection("rides").doc(rideId).collection("bookings").doc("bkg_fare_01").set({
      bookingId: "bkg_fare_01",
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      passengerName: "Sita Devi",
      passengerPhone: BOB_PHONE,
      seatsBooked: 2,
      totalFare: 1,
      boardingPinHash: "b".repeat(64),
      status: "confirmed",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Plaintext boardingPin on driver-readable booking doc must fail
  await assertFails(
    bobDb.collection("rides").doc(rideId).collection("bookings").doc("bkg_pin_01").set({
      bookingId: "bkg_pin_01",
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      passengerName: "Sita Devi",
      passengerPhone: BOB_PHONE,
      seatsBooked: 1,
      totalFare: 40,
      boardingPin: "1234",
      boardingPinHash: "c".repeat(64),
      status: "confirmed",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Overbooking (> availableSeats) must fail
  await assertFails(
    bobDb.collection("rides").doc(rideId).collection("bookings").doc("bkg_over_01").set({
      bookingId: "bkg_over_01",
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      passengerName: "Sita Devi",
      passengerPhone: BOB_PHONE,
      seatsBooked: 5,
      totalFare: 200,
      boardingPinHash: "d".repeat(64),
      status: "confirmed",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid ride booking succeeds
  await assertSucceeds(
    bobDb.collection("rides").doc(rideId).collection("bookings").doc(bookingId).set({
      bookingId,
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      passengerName: "Sita Devi",
      passengerPhone: BOB_PHONE,
      seatsBooked: 2,
      totalFare: 80,
      boardingPinHash: "e".repeat(64),
      status: "confirmed",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user injection into Bob's private /users/{bobPhone}/bookings must fail
  await assertFails(
    carolDb.collection("users").doc(BOB_PHONE).collection("bookings").doc("bkg_inj_01").set({
      bookingId: "bkg_inj_01",
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: CAROL_UID,
      driverPhone: ALICE_PHONE,
      driverName: "Ramesh Thakur",
      vehicleNumber: "BR-32 AU 2201",
      vehicleType: "AUTO",
      fromName: "Madhubani Station",
      toName: "Benipatti",
      seatsBooked: 1,
      totalFare: 40,
      boardingPin: "5678",
      status: "confirmed",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob's own valid user booking succeeds
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_PHONE).collection("bookings").doc(bookingId).set({
      bookingId,
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      driverPhone: ALICE_PHONE,
      driverName: "Ramesh Thakur",
      vehicleNumber: "BR-32 AU 2201",
      vehicleType: "AUTO",
      fromName: "Madhubani Station",
      toName: "Benipatti",
      seatsBooked: 2,
      totalFare: 80,
      boardingPin: "4829",
      status: "confirmed",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Private live telemetry is restricted to driver, booked riders, and admin; server-only collections deny client writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { admin: true })
    .firestore();
  const now = new Date(Date.now() - 1000);
  const rideId = "ride_gps_001";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const sysDb = ctx.firestore();
    await sysDb.collection("rides").doc(rideId).set(
      baseRide(rideId, {
        status: "in_progress",
        bookedPassengerUids: [BOB_UID],
      })
    );
  });

  // Driver Alice writes live GPS telemetry
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).collection("live").doc("telemetry").set({
      driverUserId: ALICE_UID,
      driverLiveLat: 26.36,
      driverLiveLng: 86.08,
      driverLiveUpdatedAt: Date.now() - 500,
      updatedAt: now,
    })
  );

  // Driver, booked rider Bob, and custom-claim Admin can read telemetry
  await assertSucceeds(aliceDb.collection("rides").doc(rideId).collection("live").doc("telemetry").get());
  await assertSucceeds(bobDb.collection("rides").doc(rideId).collection("live").doc("telemetry").get());
  await assertSucceeds(adminDb.collection("rides").doc(rideId).collection("live").doc("telemetry").get());

  // Non-booked stranger Carol CANNOT read live GPS or spoof telemetry writes
  await assertFails(carolDb.collection("rides").doc(rideId).collection("live").doc("telemetry").get());
  await assertFails(
    carolDb.collection("rides").doc(rideId).collection("live").doc("telemetry").set({
      driverUserId: CAROL_UID,
      driverLiveLat: 26.0,
      driverLiveLng: 86.0,
      driverLiveUpdatedAt: Date.now() - 500,
      updatedAt: now,
    })
  );

  // Server-only security collections strictly block client tampering
  for (const col of ["otp_challenges", "rate_limits", "idempotency_keys", "pin_attempts", "deletion_audit_logs"]) {
    await assertFails(carolDb.collection(col).doc("probe_1").set({ evil: true }));
    await assertFails(bobDb.collection(col).doc("probe_1").get());
  }
  await assertFails(bobDb.collection("otp_verifications").doc(BOB_UID).set({ verifiedPhoneNumber: BOB_PHONE }));
  await assertFails(carolDb.collection("otp_verifications").doc(BOB_UID).get());
  await assertFails(carolDb.collection("admins").doc(CAROL_UID).set({ role: "admin" }));
});

