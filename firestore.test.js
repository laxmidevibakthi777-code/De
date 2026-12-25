const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const ADMIN_UID = "admin_uid_999";
const VALID_TOKEN = "482910";
const ALICE_PHONE = "+919835012345";
const SAMPLE_JPEG_B64 = "/9j/4AAQSkZJRgABAQAAAQABAAD/";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write pending_verifications, users, or driver_kyc_applications", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("pending_verifications").doc(VALID_TOKEN).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_PHONE).get());
  await assertFails(unauthDb.collection("driver_kyc_applications").doc(ALICE_PHONE).get());
  await assertFails(
    unauthDb.collection("pending_verifications").doc(VALID_TOKEN).set({
      token: VALID_TOKEN,
      userId: ALICE_UID,
      deviceId: "device-1",
      simSubscriptionId: 1,
      status: "pending",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create pending_verification, transition to verified once, and create/update user profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const createdAt = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("pending_verifications").doc(VALID_TOKEN).set({
      token: VALID_TOKEN,
      userId: ALICE_UID,
      deviceId: "android-id-001",
      simSubscriptionId: 101,
      status: "pending",
      createdAt,
    })
  );

  await assertSucceeds(aliceDb.collection("pending_verifications").doc(VALID_TOKEN).get());
  await assertSucceeds(
    aliceDb.collection("pending_verifications").where("userId", "==", ALICE_UID).get()
  );

  await assertSucceeds(
    aliceDb.collection("pending_verifications").doc(VALID_TOKEN).update({
      status: "verified",
      verifiedPhoneNumber: ALICE_PHONE,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("pending_verifications").doc(VALID_TOKEN).update({
      status: "verified",
      verifiedPhoneNumber: "+919999988888",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").where("userId", "==", ALICE_UID).get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_PHONE).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      fullName: "Ramesh Kumar",
      selfiePhotoData: SAMPLE_JPEG_B64,
      biometricEnabled: true,
      boundSubscriptionId: 101,
      deviceId: "android-id-001",
      role: "rider",
      driverStatus: "none",
      createdAt,
      updatedAt: createdAt,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_PHONE).update({
      fullName: "Ramesh Kumar Yadav",
      biometricEnabled: false,
      boundSubscriptionId: 202,
      deviceId: "android-id-001",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Driver KYC submission, non-admin escalation denial, and verified-email admin approval succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const spoofAdminDb = testEnv
    .authenticatedContext(BOB_UID, {
      email: "laxmirasoi56@gmail.com",
      email_verified: false,
    })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "laxmirasoi56@gmail.com",
      email_verified: true,
    })
    .firestore();
  const createdAt = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_PHONE).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      boundSubscriptionId: 101,
      deviceId: "android-id-001",
      role: "rider",
      driverStatus: "none",
      createdAt,
      updatedAt: createdAt,
    })
  );

  // Alice submits KYC and moves driverStatus -> pending
  await assertSucceeds(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      driverName: "Ramesh Thakur",
      villageName: "Rahika",
      vehicleType: "E_RICKSHAW",
      vehicleNumber: "BR-32 ER 4108",
      licenseNumber: "BR32-2024-9911",
      selfiePhotoData: SAMPLE_JPEG_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_B64,
      idCardPhotoData: SAMPLE_JPEG_B64,
      status: "pending",
      createdAt,
      updatedAt: createdAt,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_PHONE).update({
      driverStatus: "pending",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Alice cannot self-approve or self-escalate to verified/driver
  await assertFails(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).update({
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_PHONE).update({
      role: "driver",
      driverStatus: "verified",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob & unverified-email spoof cannot read or approve KYC
  await assertFails(bobDb.collection("driver_kyc_applications").doc(ALICE_PHONE).get());
  await assertFails(bobDb.collection("driver_kyc_applications").get());
  await assertFails(
    spoofAdminDb.collection("driver_kyc_applications").doc(ALICE_PHONE).update({
      status: "approved",
      reviewedBy: "spoof",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified admin can list and approve KYC + promote user to driver/verified
  await assertSucceeds(adminDb.collection("driver_kyc_applications").get());
  await assertSucceeds(
    adminDb.collection("driver_kyc_applications").doc(ALICE_PHONE).update({
      status: "approved",
      reviewedBy: "laxmirasoi56@gmail.com",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_PHONE).update({
      role: "driver",
      driverStatus: "verified",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Approved driver can publish Pan-India ride with 9-char geohashes, manage lifecycle, and verify passenger boarding", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext("carol_uid_789").firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "laxmirasoi56@gmail.com",
      email_verified: true,
    })
    .firestore();
  const createdAt = new Date(Date.now() - 10000);
  const rideId = "ride_mdbn_001";
  const bookingId = "bkg_mdbn_001";

  const baseRidePayload = {
    rideId,
    userId: ALICE_UID,
    driverPhone: ALICE_PHONE,
    driverName: "Ramesh Thakur",
    driverPhotoUrl: SAMPLE_JPEG_B64,
    driverVillage: "Rahika",
    isVerified: true,
    vehicleType: "E_RICKSHAW",
    vehicleNumber: "BR-32 ER 4108",
    fromName: "Madhubani Railway Station",
    fromLat: 26.3537,
    fromLng: 86.0717,
    pickupGeohash: "tuwq3v4x8",
    toName: "Rahika Chowk",
    toLat: 26.3792,
    toLng: 86.0124,
    dropGeohash: "tuwq1r9k2",
    landmarkNote: "Near Station Chowk",
    routePolylinePoints: [
      { lat: 26.3537, lng: 86.0717 },
      { lat: 26.3792, lng: 86.0124 },
    ],
    distanceKm: 7.4,
    durationMins: 19,
    departureTimestamp: Date.now() + 900000,
    pricePerSeat: 25,
    totalSeats: 4,
    availableSeats: 4,
    status: "active",
    createdAt,
    updatedAt: createdAt,
  };

  // Unauthenticated cannot read/write rides
  await assertFails(unauthDb.collection("rides").doc(rideId).get());
  await assertFails(unauthDb.collection("rides").doc(rideId).set(baseRidePayload));

  // Unapproved Alice cannot publish ride yet
  await assertFails(aliceDb.collection("rides").doc(rideId).set(baseRidePayload));

  // Submit and approve Alice's KYC
  await assertSucceeds(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      driverName: "Ramesh Thakur",
      villageName: "Rahika",
      vehicleType: "E_RICKSHAW",
      vehicleNumber: "BR-32 ER 4108",
      licenseNumber: "BR32-2024-9911",
      selfiePhotoData: SAMPLE_JPEG_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_B64,
      idCardPhotoData: SAMPLE_JPEG_B64,
      status: "pending",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertSucceeds(
    adminDb.collection("driver_kyc_applications").doc(ALICE_PHONE).update({
      status: "approved",
      reviewedBy: "laxmirasoi56@gmail.com",
      updatedAt: new Date(Date.now() - 5000),
    })
  );

  // Invalid geohash (too short) is rejected
  await assertFails(
    aliceDb.collection("rides").doc(rideId).set({
      ...baseRidePayload,
      pickupGeohash: "tuwq3",
    })
  );

  // Valid approved driver ride publish succeeds
  await assertSucceeds(aliceDb.collection("rides").doc(rideId).set(baseRidePayload));

  // Signed-in driver can query active rides by userId, and riders can query active rides
  await assertSucceeds(
    aliceDb.collection("rides").where("userId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("rides").where("status", "==", "active").get()
  );

  // Passenger Bob creates booking
  const bookingPayload = {
    bookingId,
    rideId,
    driverUserId: ALICE_UID,
    passengerUserId: BOB_UID,
    passengerName: "Sita Devi",
    passengerPhone: "+919801122334",
    pickupNote: "Near Temple Gate",
    seatsBooked: 2,
    totalFare: 50,
    boardingPin: "4821",
    status: "confirmed",
    createdAt,
    updatedAt: createdAt,
  };
  await assertSucceeds(
    bobDb.collection("rides").doc(rideId).collection("bookings").doc(bookingId).set(bookingPayload)
  );

  // Unrelated user Carol cannot read Bob's booking
  await assertFails(
    carolDb.collection("rides").doc(rideId).collection("bookings").doc(bookingId).get()
  );

  // Driver Alice can stream passenger manifest with driverUserId filter
  await assertSucceeds(
    aliceDb
      .collection("rides")
      .doc(rideId)
      .collection("bookings")
      .where("driverUserId", "==", ALICE_UID)
      .get()
  );

  // Driver Alice accepts Bob's booking, then marks Bob onboard after PIN check
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).collection("bookings").doc(bookingId).update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 2500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).collection("bookings").doc(bookingId).update({
      status: "onboard",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Bob cannot cancel once already onboard
  await assertFails(
    bobDb.collection("rides").doc(rideId).collection("bookings").doc(bookingId).update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Driver cannot cancel/edit immutable fields; Bob cannot edit ride status
  await assertFails(
    bobDb.collection("rides").doc(rideId).update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("rides").doc(rideId).update({
      pricePerSeat: 99,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Lifecycle: active -> live GPS update -> in_progress -> rider read -> completed
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).update({
      driverLiveLat: 26.3602,
      driverLiveLng: 86.0651,
      driverLiveUpdatedAt: Date.now(),
      updatedAt: new Date(Date.now() - 1800),
    })
  );
  // Passenger or stranger cannot spoof driver's live GPS location
  await assertFails(
    bobDb.collection("rides").doc(rideId).update({
      driverLiveLat: 26.3611,
      driverLiveLng: 86.0644,
      driverLiveUpdatedAt: Date.now(),
      updatedAt: new Date(Date.now() - 1700),
    })
  );
  // Invalid latitude out of range rejected
  await assertFails(
    aliceDb.collection("rides").doc(rideId).update({
      driverLiveLat: 120.0,
      driverLiveLng: 86.0651,
      driverLiveUpdatedAt: Date.now(),
      updatedAt: new Date(Date.now() - 1650),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).update({
      status: "in_progress",
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  // Booked passenger Bob can read live location while ride is in_progress
  await assertSucceeds(bobDb.collection("rides").doc(rideId).get());
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).update({
      driverLiveLat: 26.3705,
      driverLiveLng: 86.0402,
      driverLiveUpdatedAt: Date.now(),
      updatedAt: new Date(Date.now() - 1200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).update({
      status: "completed",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Driver cannot update live GPS once trip is completed
  await assertFails(
    aliceDb.collection("rides").doc(rideId).update({
      driverLiveLat: 26.3792,
      driverLiveLng: 86.0124,
      driverLiveUpdatedAt: Date.now(),
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).collection("bookings").doc(bookingId).update({
      status: "completed",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Phase 6: FCM token save, atomic seat booking dual-write, geohash query, cross-user privacy, and cancel rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext("carol_uid_789").firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "laxmirasoi56@gmail.com",
      email_verified: true,
    })
    .firestore();
  const createdAt = new Date(Date.now() - 10000);
  const bobPhone = "+919801122334";
  const rideId = "ride_phase6_001";
  const bookingId = "bkg_phase6_001";

  // Bob creates profile and saves FCM token
  await assertSucceeds(
    bobDb.collection("users").doc(bobPhone).set({
      userId: BOB_UID,
      verifiedPhoneNumber: bobPhone,
      fullName: "Sita Devi",
      boundSubscriptionId: 2,
      deviceId: "dev-bob",
      role: "rider",
      driverStatus: "none",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(bobPhone).update({
      fcmToken: "fcm_sample_token_abc123",
      updatedAt: new Date(Date.now() - 5000),
    })
  );

  // Carol cannot update Bob's FCM token
  await assertFails(
    carolDb.collection("users").doc(bobPhone).update({
      fcmToken: "evil_token",
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // Approve Alice as driver and publish ride
  await assertSucceeds(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      driverName: "Ramesh Thakur",
      villageName: "Rahika",
      vehicleType: "AUTO",
      vehicleNumber: "BR-32 AU 2201",
      licenseNumber: "BR32-2024-8822",
      selfiePhotoData: SAMPLE_JPEG_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_B64,
      idCardPhotoData: SAMPLE_JPEG_B64,
      status: "pending",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertSucceeds(
    adminDb.collection("driver_kyc_applications").doc(ALICE_PHONE).update({
      status: "approved",
      reviewedBy: "laxmirasoi56@gmail.com",
      updatedAt: new Date(Date.now() - 8000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).set({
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
      createdAt,
      updatedAt: createdAt,
    })
  );

  // Geohash range query with status == active succeeds for riders
  await assertSucceeds(
    bobDb
      .collection("rides")
      .where("status", "==", "active")
      .orderBy("pickupGeohash")
      .startAt("tuwq0")
      .endAt("tuwqz~")
      .get()
  );

  // Passenger Bob decrements availableSeats and writes dual bookings
  await assertSucceeds(
    bobDb.collection("rides").doc(rideId).update({
      availableSeats: 1,
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  // Passenger cannot tamper with immutable fields on ride
  await assertFails(
    bobDb.collection("rides").doc(rideId).update({
      availableSeats: 1,
      pricePerSeat: 1,
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  // Passenger cannot exceed totalSeats
  await assertFails(
    bobDb.collection("rides").doc(rideId).update({
      availableSeats: 5,
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  await assertSucceeds(
    bobDb.collection("rides").doc(rideId).collection("bookings").doc(bookingId).set({
      bookingId,
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      passengerName: "Sita Devi",
      passengerPhone: bobPhone,
      pickupNote: "Near Shiv Mandir Chowk",
      seatsBooked: 2,
      totalFare: 80,
      boardingPinHash: "a".repeat(64),
      status: "confirmed",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(bobPhone).collection("bookings").doc(bookingId).set({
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
      pickupNote: "Near Shiv Mandir Chowk",
      seatsBooked: 2,
      totalFare: 80,
      boardingPin: "4829",
      status: "confirmed",
      createdAt,
      updatedAt: createdAt,
    })
  );

  // Carol and Driver Alice cannot read Bob's private user booking (contains plaintext boarding PIN)
  await assertFails(
    carolDb.collection("users").doc(bobPhone).collection("bookings").doc(bookingId).get()
  );
  await assertFails(
    carolDb.collection("users").doc(bobPhone).collection("bookings").where("passengerUserId", "==", BOB_UID).get()
  );
  await assertFails(
    aliceDb.collection("users").doc(bobPhone).collection("bookings").doc(bookingId).get()
  );
  await assertFails(
    aliceDb.collection("users").doc(bobPhone).collection("bookings").where("driverUserId", "==", ALICE_UID).get()
  );

  // Bob can query own bookings
  await assertSucceeds(
    bobDb.collection("users").doc(bobPhone).collection("bookings").where("passengerUserId", "==", BOB_UID).get()
  );

  // Bob can cancel while confirmed and restore seats
  await assertSucceeds(
    bobDb.collection("users").doc(bobPhone).collection("bookings").doc(bookingId).update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("rides").doc(rideId).collection("bookings").doc(bookingId).update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("rides").doc(rideId).update({
      availableSeats: 3,
      updatedAt: new Date(Date.now() - 2000),
    })
  );
});

test("v1.1.0: multi-seat remaining bookings, exact pickup pin, phoneVerifiedViaHint, validation, and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext("carol_uid_789").firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "laxmirasoi56@gmail.com",
      email_verified: true,
    })
    .firestore();
  const createdAt = new Date(Date.now() - 10000);
  const bobPhone = "+919801122334";
  const carolPhone = "+919801122335";
  const rideId = "ride_v110_6seats";

  // Approve Alice as 6-seat Auto driver and publish ride
  await assertSucceeds(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      driverName: "Ramesh Thakur",
      villageName: "Rahika",
      vehicleType: "AUTO",
      vehicleNumber: "BR-32 AU 6001",
      licenseNumber: "BR32-2024-6001",
      selfiePhotoData: SAMPLE_JPEG_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_B64,
      idCardPhotoData: SAMPLE_JPEG_B64,
      status: "pending",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertSucceeds(
    adminDb.collection("driver_kyc_applications").doc(ALICE_PHONE).update({
      status: "approved",
      reviewedBy: "laxmirasoi56@gmail.com",
      updatedAt: new Date(Date.now() - 8000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).set({
      rideId,
      userId: ALICE_UID,
      driverPhone: ALICE_PHONE,
      driverName: "Ramesh Thakur",
      driverVillage: "Rahika",
      isVerified: true,
      vehicleType: "AUTO",
      vehicleNumber: "BR-32 AU 6001",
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
      totalSeats: 6,
      availableSeats: 6,
      status: "active",
      createdAt,
      updatedAt: createdAt,
    })
  );

  // Bob books 2 seats with exact pickup pin + phoneVerifiedViaHint = true -> 4 seats remain open
  const b1 = "bkg_v110_bob_1";
  await assertSucceeds(
    bobDb.collection("rides").doc(rideId).update({
      availableSeats: 4,
      updatedAt: new Date(Date.now() - 4000),
    })
  );
  await assertSucceeds(
    bobDb.collection("rides").doc(rideId).collection("bookings").doc(b1).set({
      bookingId: b1,
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      passengerName: "Bob Kumar",
      passengerPhone: bobPhone,
      pickupNote: "Near Bus Stand",
      pickupLat: 26.3591,
      pickupLng: 86.0688,
      pickupLabel: "Ghoghardiha More",
      phoneVerifiedViaHint: true,
      seatsBooked: 2,
      totalFare: 80,
      boardingPinHash: "b".repeat(64),
      status: "confirmed",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(bobPhone).collection("bookings").doc(b1).set({
      bookingId: b1,
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      driverPhone: ALICE_PHONE,
      driverName: "Ramesh Thakur",
      vehicleNumber: "BR-32 AU 6001",
      vehicleType: "AUTO",
      fromName: "Madhubani Station",
      toName: "Benipatti",
      pickupNote: "Near Bus Stand",
      pickupLat: 26.3591,
      pickupLng: 86.0688,
      pickupLabel: "Ghoghardiha More",
      phoneVerifiedViaHint: true,
      seatsBooked: 2,
      totalFare: 80,
      boardingPin: "5123",
      status: "confirmed",
      createdAt,
      updatedAt: createdAt,
    })
  );

  // Carol books 3 of the remaining 4 seats while ride is still active -> 1 seat remains
  const b2 = "bkg_v110_carol_1";
  await assertSucceeds(
    carolDb.collection("rides").doc(rideId).update({
      availableSeats: 1,
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  await assertSucceeds(
    carolDb.collection("rides").doc(rideId).collection("bookings").doc(b2).set({
      bookingId: b2,
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: "carol_uid_789",
      passengerName: "Carol Devi",
      passengerPhone: carolPhone,
      pickupLat: 26.3652,
      pickupLng: 86.0541,
      pickupLabel: "Kalikapur Chowk",
      phoneVerifiedViaHint: false,
      seatsBooked: 3,
      totalFare: 120,
      boardingPinHash: "c".repeat(64),
      status: "confirmed",
      createdAt,
      updatedAt: createdAt,
    })
  );

  // Validation rejects out-of-range pickupLat or oversized pickupLabel
  await assertFails(
    bobDb.collection("rides").doc(rideId).collection("bookings").doc("bkg_bad_lat").set({
      bookingId: "bkg_bad_lat",
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      passengerName: "Bob Kumar",
      passengerPhone: bobPhone,
      pickupLat: 95.0,
      pickupLng: 86.0688,
      seatsBooked: 1,
      totalFare: 40,
      boardingPinHash: "d".repeat(64),
      status: "confirmed",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(bobPhone).collection("bookings").doc("bkg_bad_lbl").set({
      bookingId: "bkg_bad_lbl",
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      driverPhone: ALICE_PHONE,
      driverName: "Ramesh Thakur",
      vehicleNumber: "BR-32 AU 6001",
      vehicleType: "AUTO",
      fromName: "Madhubani Station",
      toName: "Benipatti",
      pickupLabel: "x".repeat(121),
      seatsBooked: 1,
      totalFare: 40,
      boardingPin: "9812",
      status: "confirmed",
      createdAt,
      updatedAt: createdAt,
    })
  );

  // Pickup coordinates & phoneVerifiedViaHint are immutable after booking creation
  await assertFails(
    bobDb.collection("rides").doc(rideId).collection("bookings").doc(b1).update({
      pickupLat: 26.9999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(bobPhone).collection("bookings").doc(b1).update({
      phoneVerifiedViaHint: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

