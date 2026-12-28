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
const SAMPLE_JPEG_SELFIE_B64 = "/9j/4AAQSkZJRgABAQAAAQABAAD/" + "A".repeat(1600);
const SAMPLE_JPEG_PLATE_B64 = "/9j/4AAQSkZJRgABAQAAAQABAAD/" + "B".repeat(1600);
const SAMPLE_JPEG_ID_B64 = "/9j/4AAQSkZJRgABAQAAAQABAAD/" + "C".repeat(1600);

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
      vehicleType: "AUTO",
      vehicleNumber: "BR-32 ER 4108",
      licenseNumber: "BR3220240009911",
      selfiePhotoData: SAMPLE_JPEG_SELFIE_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_PLATE_B64,
      idCardPhotoData: SAMPLE_JPEG_ID_B64,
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
    vehicleType: "AUTO",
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
      vehicleType: "AUTO",
      vehicleNumber: "BR-32 ER 4108",
      licenseNumber: "BR3220240009911",
      selfiePhotoData: SAMPLE_JPEG_SELFIE_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_PLATE_B64,
      idCardPhotoData: SAMPLE_JPEG_ID_B64,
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
      licenseNumber: "BR3220240008822",
      selfiePhotoData: SAMPLE_JPEG_SELFIE_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_PLATE_B64,
      idCardPhotoData: SAMPLE_JPEG_ID_B64,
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
      licenseNumber: "BR3220240006001",
      selfiePhotoData: SAMPLE_JPEG_SELFIE_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_PLATE_B64,
      idCardPhotoData: SAMPLE_JPEG_ID_B64,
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

test("Admin can block and unblock users/drivers; blocked accounts can read status but cannot write until unblocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "laxmirasoi56@gmail.com",
      email_verified: true,
    })
    .firestore();
  const createdAt = new Date(Date.now() - 10000);
  const bobPhone = "+919801122334";

  // Seed rider Bob and verified driver Alice
  await assertSucceeds(
    bobDb.collection("users").doc(bobPhone).set({
      userId: BOB_UID,
      verifiedPhoneNumber: bobPhone,
      fullName: "Bob Rider",
      boundSubscriptionId: 1,
      deviceId: "dev-bob",
      role: "rider",
      driverStatus: "none",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_PHONE).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      fullName: "Alice Driver",
      boundSubscriptionId: 1,
      deviceId: "dev-alice",
      role: "driver",
      driverStatus: "none",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertSucceeds(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      driverName: "Alice Driver",
      villageName: "Rahika",
      vehicleType: "AUTO",
      vehicleNumber: "BR-32 AU 1111",
      licenseNumber: "BR3220240001111",
      selfiePhotoData: SAMPLE_JPEG_SELFIE_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_PLATE_B64,
      idCardPhotoData: SAMPLE_JPEG_ID_B64,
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
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_PHONE).update({
      role: "driver",
      driverStatus: "verified",
      updatedAt: new Date(Date.now() - 5000),
    })
  );

  // Non-admin cannot block anyone or forge blocked_users
  await assertFails(
    bobDb.collection("blocked_users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      reason: "Fake block",
      blockedBy: "bob",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(bobPhone).update({
      accountStatus: "blocked",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Admin blocks both Bob (rider) and Alice (driver)
  const blockTime = new Date(Date.now() - 2000);
  await assertSucceeds(
    adminDb.collection("users").doc(bobPhone).update({
      accountStatus: "blocked",
      blockReason: "Repeated no-show complaints",
      blockedBy: "laxmirasoi56@gmail.com",
      blockedAt: blockTime,
      updatedAt: blockTime,
    })
  );
  await assertSucceeds(
    adminDb.collection("blocked_users").doc(BOB_UID).set({
      userId: BOB_UID,
      verifiedPhoneNumber: bobPhone,
      reason: "Repeated no-show complaints",
      blockedBy: "laxmirasoi56@gmail.com",
      createdAt: blockTime,
      updatedAt: blockTime,
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_PHONE).update({
      accountStatus: "blocked",
      blockReason: "Misconduct reported",
      blockedBy: "laxmirasoi56@gmail.com",
      blockedAt: blockTime,
      updatedAt: blockTime,
    })
  );
  await assertSucceeds(
    adminDb.collection("blocked_users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      reason: "Misconduct reported",
      blockedBy: "laxmirasoi56@gmail.com",
      createdAt: blockTime,
      updatedAt: blockTime,
    })
  );

  // Blocked users can still read their own block marker & user profile (so client displays lock screen)
  await assertSucceeds(bobDb.collection("blocked_users").doc(BOB_UID).get());
  await assertSucceeds(bobDb.collection("users").where("userId", "==", BOB_UID).get());
  // Cross-user privacy: Bob cannot read Alice's block marker or list all blocked users
  await assertFails(bobDb.collection("blocked_users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("blocked_users").get());

  // Blocked user Bob cannot unblock himself, update profile, or create bookings
  await assertFails(bobDb.collection("blocked_users").doc(BOB_UID).delete());
  await assertFails(
    bobDb.collection("users").doc(bobPhone).update({
      fullName: "New Name",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Blocked driver Alice cannot publish a new ride
  await assertFails(
    aliceDb.collection("rides").doc("ride_blocked_01").set({
      rideId: "ride_blocked_01",
      userId: ALICE_UID,
      driverPhone: ALICE_PHONE,
      driverName: "Alice Driver",
      driverVillage: "Rahika",
      isVerified: true,
      vehicleType: "AUTO",
      vehicleNumber: "BR-32 AU 1111",
      fromName: "Madhubani Station",
      fromLat: 26.3537,
      fromLng: 86.0717,
      pickupGeohash: "tuwq3v4x8",
      toName: "Rahika Chowk",
      toLat: 26.3792,
      toLng: 86.0124,
      dropGeohash: "tuwq1r9k2",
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
    })
  );

  // Admin unblocks Alice & restores her ability to publish rides
  const unblockTime = new Date(Date.now() - 500);
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_PHONE).update({
      accountStatus: "active",
      blockReason: "",
      blockedBy: "",
      updatedAt: unblockTime,
    })
  );
  await assertSucceeds(adminDb.collection("blocked_users").doc(ALICE_UID).delete());

  await assertSucceeds(
    aliceDb.collection("rides").doc("ride_unblocked_01").set({
      rideId: "ride_unblocked_01",
      userId: ALICE_UID,
      driverPhone: ALICE_PHONE,
      driverName: "Alice Driver",
      driverVillage: "Rahika",
      isVerified: true,
      vehicleType: "AUTO",
      vehicleNumber: "BR-32 AU 1111",
      fromName: "Madhubani Station",
      fromLat: 26.3537,
      fromLng: 86.0717,
      pickupGeohash: "tuwq3v4x8",
      toName: "Rahika Chowk",
      toLat: 26.3792,
      toLng: 86.0124,
      dropGeohash: "tuwq1r9k2",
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
      createdAt: unblockTime,
      updatedAt: unblockTime,
    })
  );
});

test("Rapido/Uber/Ola instant dispatch: ride_requests lifecycle, atomic driver accept, stopLocations, drop coords, and security denials", async () => {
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

  const createdAt = new Date(Date.now() - 8000);
  const bobPhone = "+919801122334";
  const carolPhone = "+919801122335";
  const reqId = "req_instant_001";
  const reqId2 = "req_instant_002";
  const bookingId = "bkg_instant_001";
  const rideId = "ride_instant_001";

  // Seed Bob (rider), Alice (approved driver), and Carol (approved driver)
  await assertSucceeds(
    bobDb.collection("users").doc(bobPhone).set({
      userId: BOB_UID,
      verifiedPhoneNumber: bobPhone,
      fullName: "Bob Rider",
      boundSubscriptionId: 1,
      deviceId: "dev-bob",
      role: "rider",
      driverStatus: "none",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertSucceeds(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      driverName: "Alice Auto",
      villageName: "Rahika",
      vehicleType: "AUTO",
      vehicleNumber: "BR-32 AU 4411",
      licenseNumber: "BR3220240004411",
      selfiePhotoData: SAMPLE_JPEG_SELFIE_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_PLATE_B64,
      idCardPhotoData: SAMPLE_JPEG_ID_B64,
      status: "pending",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertSucceeds(
    carolDb.collection("driver_kyc_applications").doc(carolPhone).set({
      userId: "carol_uid_789",
      verifiedPhoneNumber: carolPhone,
      driverName: "Carol Driver",
      villageName: "Benipatti",
      vehicleType: "AUTO",
      vehicleNumber: "BR-32 AU 9988",
      licenseNumber: "BR3220240009988",
      selfiePhotoData: SAMPLE_JPEG_SELFIE_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_PLATE_B64,
      idCardPhotoData: SAMPLE_JPEG_ID_B64,
      status: "pending",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertSucceeds(
    adminDb.collection("driver_kyc_applications").doc(ALICE_PHONE).update({
      status: "approved",
      reviewedBy: "laxmirasoi56@gmail.com",
      updatedAt: new Date(Date.now() - 6000),
    })
  );
  await assertSucceeds(
    adminDb.collection("driver_kyc_applications").doc(carolPhone).update({
      status: "approved",
      reviewedBy: "laxmirasoi56@gmail.com",
      updatedAt: new Date(Date.now() - 6000),
    })
  );

  const reqPayload = {
    requestId: reqId,
    bookingId,
    passengerUserId: BOB_UID,
    passengerName: "Bob Rider",
    passengerPhone: bobPhone,
    fromName: "Rahika Chowk",
    fromLat: 26.3792,
    fromLng: 86.0124,
    pickupGeohash: "tuwq1r9k2",
    toName: "Kalikapur More",
    toLat: 26.4050,
    toLng: 85.9700,
    dropGeohash: "tuwq4d2b8",
    pickupNote: "Opposite tea stall",
    seatsRequested: 2,
    estimatedFare: 60,
    distanceKm: 5.8,
    durationMins: 16,
    vehiclePreference: "ANY",
    boardingPinHash: "e".repeat(64),
    status: "searching",
    expiresAtMs: Date.now() + 300000,
    createdAt,
    updatedAt: createdAt,
  };

  // Unauthenticated cannot read/create ride_requests
  await assertFails(unauthDb.collection("ride_requests").doc(reqId).get());
  await assertFails(unauthDb.collection("ride_requests").doc(reqId).set(reqPayload));

  // Bob creates instant ride request (with hashed PIN only)
  await assertSucceeds(bobDb.collection("ride_requests").doc(reqId).set(reqPayload));

  // Approved drivers can query searching requests (single-field query)
  await assertSucceeds(
    aliceDb.collection("ride_requests").where("status", "==", "searching").get()
  );

  // Bob cannot self-accept his own request
  await assertFails(
    bobDb.collection("ride_requests").doc(reqId).update({
      status: "accepted",
      acceptedDriverUserId: BOB_UID,
      acceptedDriverPhone: bobPhone,
      acceptedDriverName: "Bob Fake",
      acceptedRideId: rideId,
      acceptedVehicleType: "AUTO",
      acceptedVehicleNumber: "BR-00",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Non-driver cannot accept someone else's request
  const danDb = testEnv.authenticatedContext("dan_uid_000").firestore();
  await assertFails(
    danDb.collection("ride_requests").doc(reqId).update({
      status: "accepted",
      acceptedDriverUserId: "dan_uid_000",
      acceptedDriverPhone: "+919800099999",
      acceptedDriverName: "Dan Unapproved",
      acceptedRideId: rideId,
      acceptedVehicleType: "AUTO",
      acceptedVehicleNumber: "BR-32 XX 0000",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Alice atomically accepts request by creating a new 6-seat ride (4 seats remain!),
  // creating the accepted booking with boardingPinHash & drop coords, and updating ride_requests
  const acceptTime = new Date(Date.now() - 1500);
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("rides").doc(rideId), {
    rideId,
    sourceRequestId: reqId,
    userId: ALICE_UID,
    driverPhone: ALICE_PHONE,
    driverName: "Alice Auto",
    driverVillage: "Rahika",
    isVerified: true,
    vehicleType: "AUTO",
    vehicleNumber: "BR-32 AU 4411",
    fromName: "Rahika Chowk",
    fromLat: 26.3792,
    fromLng: 86.0124,
    pickupGeohash: "tuwq1r9k2",
    toName: "Kalikapur More",
    toLat: 26.4050,
    toLng: 85.9700,
    dropGeohash: "tuwq4d2b8",
    stopLocations: [
      { name: "Shiv Mandir Stop", lat: 26.3910, lng: 85.9910 },
    ],
    routePolylinePoints: [
      { lat: 26.3792, lng: 86.0124 },
      { lat: 26.3910, lng: 85.9910 },
      { lat: 26.4050, lng: 85.9700 },
    ],
    distanceKm: 5.8,
    durationMins: 16,
    departureTimestamp: Date.now() + 60000,
    pricePerSeat: 30,
    totalSeats: 6,
    availableSeats: 4,
    status: "active",
    createdAt: acceptTime,
    updatedAt: acceptTime,
  });
  batch.set(
    aliceDb.collection("rides").doc(rideId).collection("bookings").doc(bookingId),
    {
      bookingId,
      rideId,
      sourceRequestId: reqId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      passengerName: "Bob Rider",
      passengerPhone: bobPhone,
      pickupNote: "Opposite tea stall",
      pickupLat: 26.3792,
      pickupLng: 86.0124,
      pickupLabel: "Rahika Chowk",
      dropLat: 26.4050,
      dropLng: 85.9700,
      dropLabel: "Kalikapur More",
      seatsBooked: 2,
      totalFare: 60,
      boardingPinHash: "e".repeat(64),
      status: "accepted",
      createdAt: acceptTime,
      updatedAt: acceptTime,
    }
  );
  batch.update(aliceDb.collection("ride_requests").doc(reqId), {
    status: "accepted",
    acceptedDriverUserId: ALICE_UID,
    acceptedDriverPhone: ALICE_PHONE,
    acceptedDriverName: "Alice Auto",
    acceptedRideId: rideId,
    acceptedVehicleType: "AUTO",
    acceptedVehicleNumber: "BR-32 AU 4411",
    updatedAt: acceptTime,
  });
  await assertSucceeds(batch.commit());

  // Second driver Carol cannot overwrite/steal already accepted request
  await assertFails(
    carolDb.collection("ride_requests").doc(reqId).update({
      status: "accepted",
      acceptedDriverUserId: "carol_uid_789",
      acceptedDriverPhone: carolPhone,
      acceptedDriverName: "Carol Driver",
      acceptedRideId: "ride_steal_001",
      acceptedVehicleType: "AUTO",
      acceptedVehicleNumber: "BR-32 AU 9988",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob mirrors accepted booking into users/{bobPhone}/bookings/{bookingId} with plaintext PIN
  await assertSucceeds(
    bobDb.collection("users").doc(bobPhone).collection("bookings").doc(bookingId).set({
      bookingId,
      rideId,
      sourceRequestId: reqId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      driverPhone: ALICE_PHONE,
      driverName: "Alice Auto",
      vehicleNumber: "BR-32 AU 4411",
      vehicleType: "AUTO",
      fromName: "Rahika Chowk",
      toName: "Kalikapur More",
      pickupNote: "Opposite tea stall",
      pickupLat: 26.3792,
      pickupLng: 86.0124,
      pickupLabel: "Rahika Chowk",
      dropLat: 26.4050,
      dropLng: 85.9700,
      dropLabel: "Kalikapur More",
      seatsBooked: 2,
      totalFare: 60,
      boardingPin: "7412",
      status: "accepted",
      createdAt: acceptTime,
      updatedAt: acceptTime,
    })
  );

  // Owner Bob can cancel a searching request; blocked user cannot create one
  await assertSucceeds(
    bobDb.collection("ride_requests").doc(reqId2).set({
      ...reqPayload,
      requestId: reqId2,
      bookingId: "bkg_instant_002",
    })
  );
  await assertSucceeds(
    bobDb.collection("ride_requests").doc(reqId2).update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    adminDb.collection("blocked_users").doc(BOB_UID).set({
      userId: BOB_UID,
      verifiedPhoneNumber: bobPhone,
      reason: "Spam requests",
      blockedBy: "laxmirasoi56@gmail.com",
      createdAt: new Date(Date.now() - 400),
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    bobDb.collection("ride_requests").doc("req_blocked_001").set({
      ...reqPayload,
      requestId: "req_blocked_001",
      bookingId: "bkg_blocked_001",
    })
  );
});

test("Smart Shared Rides: in_progress open seats remain bookable, 12 auto-detected stops, and driverSpeedKmh", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      driverName: "Alice Auto",
      villageName: "Madhubani",
      vehicleType: "AUTO",
      vehicleNumber: "BR32AA1111",
      licenseNumber: "BR3220260001234",
      selfiePhotoData: SAMPLE_JPEG_SELFIE_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_PLATE_B64,
      idCardPhotoData: SAMPLE_JPEG_ID_B64,
      status: "approved",
      createdAt: new Date(Date.now() - 86400000),
      updatedAt: new Date(Date.now() - 86400000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com" }).firestore();

  const rideId = "ride_smart_open_001";
  const now = new Date(Date.now() - 5000);
  const autoStops = Array.from({ length: 12 }, (_, idx) => ({
    name: `Stop Village ${idx + 1}`,
    lat: 26.35 + idx * 0.008,
    lng: 86.07 - idx * 0.012,
  }));

  // 1. Driver publishes ride with 12 auto-detected intermediate stops (allowed up to 15)
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).set({
      rideId,
      userId: ALICE_UID,
      driverPhone: ALICE_PHONE,
      driverName: "Alice Auto",
      driverVillage: "Madhubani",
      isVerified: true,
      vehicleType: "AUTO",
      vehicleNumber: "BR32AA1111",
      fromName: "Madhubani Station",
      fromLat: 26.3483,
      fromLng: 86.0712,
      pickupGeohash: "tuwq3v4x8",
      toName: "Benipatti",
      toLat: 26.4470,
      toLng: 85.9010,
      dropGeohash: "tuwp9x2m1",
      stopLocations: autoStops,
      routePolylinePoints: [
        { lat: 26.3483, lng: 86.0712 },
        { lat: 26.4470, lng: 85.9010 },
      ],
      distanceKm: 24.5,
      durationMins: 42,
      departureTimestamp: Date.now() + 600000,
      pricePerSeat: 35,
      totalSeats: 6,
      availableSeats: 6,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Driver starts trip at 0/6 booked -> ride becomes in_progress, 6 seats stay open
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).update({
      status: "in_progress",
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // 3. Driver pushes real GPS + driverSpeedKmh telemetry; invalid speed rejected
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).update({
      driverLiveLat: 26.3510,
      driverLiveLng: 86.0150,
      driverLiveUpdatedAt: Date.now() - 3500,
      driverSpeedKmh: 28.5,
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  await assertFails(
    aliceDb.collection("rides").doc(rideId).update({
      driverLiveLat: 26.3510,
      driverLiveLng: 86.0150,
      driverLiveUpdatedAt: Date.now() - 2500,
      driverSpeedKmh: 250,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // 4. Rider Bob lists & books 2 open seats even while the trip is in_progress
  await assertSucceeds(
    bobDb.collection("rides").doc(rideId).get()
  );
  await assertSucceeds(
    bobDb.collection("rides").doc(rideId).update({
      availableSeats: 4,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // 5. Driver completes trip -> further rider seat updates must be denied
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).update({
      status: "completed",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("rides").doc(rideId).update({
      availableSeats: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Driver accept timer & auto-reassign booking fields enforce validation and driver/rider transitions", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      driverName: "Alice Auto",
      villageName: "Madhubani",
      vehicleType: "AUTO",
      vehicleNumber: "BR32AA1111",
      licenseNumber: "BR3220260001234",
      selfiePhotoData: SAMPLE_JPEG_SELFIE_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_PLATE_B64,
      idCardPhotoData: SAMPLE_JPEG_ID_B64,
      status: "approved",
      createdAt: new Date(Date.now() - 86400000),
      updatedAt: new Date(Date.now() - 86400000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com" }).firestore();
  const bobPhone = "+919801122334";
  const rideId = "ride_timer_reassign_001";
  const bookingId = "bkg_timer_001";
  const bookingId2 = "bkg_timer_002";
  const createdAt = new Date(Date.now() - 8000);
  const deadlineMs = Date.now() + 45000;

  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).set({
      rideId,
      userId: ALICE_UID,
      driverPhone: ALICE_PHONE,
      driverName: "Alice Auto",
      driverVillage: "Madhubani",
      isVerified: true,
      vehicleType: "AUTO",
      vehicleNumber: "BR32AA1111",
      fromName: "Madhubani Station",
      fromLat: 26.3483,
      fromLng: 86.0712,
      pickupGeohash: "tuwq3v4x8",
      toName: "Benipatti",
      toLat: 26.4470,
      toLng: 85.9010,
      dropGeohash: "tuwp9x2m1",
      routePolylinePoints: [
        { lat: 26.3483, lng: 86.0712 },
        { lat: 26.4470, lng: 85.9010 },
      ],
      distanceKm: 24.5,
      durationMins: 42,
      departureTimestamp: Date.now() + 600000,
      pricePerSeat: 35,
      totalSeats: 4,
      availableSeats: 4,
      status: "active",
      createdAt,
      updatedAt: createdAt,
    })
  );

  // Rider creates booking with acceptDeadlineMs + reassignAttempt = 1 + reassignedFromDriverName
  await assertSucceeds(
    bobDb.collection("rides").doc(rideId).update({
      availableSeats: 3,
      updatedAt: new Date(Date.now() - 6000),
    })
  );
  await assertSucceeds(
    bobDb.collection("rides").doc(rideId).collection("bookings").doc(bookingId).set({
      bookingId,
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      passengerName: "Bob Kumar",
      passengerPhone: bobPhone,
      acceptDeadlineMs: deadlineMs,
      reassignAttempt: 1,
      seatsBooked: 1,
      totalFare: 35,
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
      driverName: "Alice Auto",
      vehicleNumber: "BR32AA1111",
      vehicleType: "AUTO",
      fromName: "Madhubani Station",
      toName: "Benipatti",
      acceptDeadlineMs: deadlineMs,
      reassignAttempt: 1,
      reassignedFromDriverName: "Ramesh Auto",
      seatsBooked: 1,
      totalFare: 35,
      boardingPin: "4321",
      status: "confirmed",
      createdAt,
      updatedAt: createdAt,
    })
  );

  // Driver auto-expiry cancels confirmed booking & restores seat
  const expireAt = new Date(Date.now() - 3000);
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).collection("bookings").doc(bookingId).update({
      status: "cancelled",
      updatedAt: expireAt,
    })
  );
  await assertSucceeds(
    aliceDb.collection("rides").doc(rideId).update({
      availableSeats: 4,
      updatedAt: expireAt,
    })
  );

  // Invalid negative acceptDeadlineMs or reassignAttempt > 5 must fail
  await assertFails(
    bobDb.collection("rides").doc(rideId).collection("bookings").doc(bookingId2).set({
      bookingId: bookingId2,
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      passengerName: "Bob Kumar",
      passengerPhone: bobPhone,
      acceptDeadlineMs: 0,
      reassignAttempt: 1,
      seatsBooked: 1,
      totalFare: 35,
      boardingPinHash: "b".repeat(64),
      status: "confirmed",
      createdAt,
      updatedAt: createdAt,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(bobPhone).collection("bookings").doc(bookingId2).set({
      bookingId: bookingId2,
      rideId,
      driverUserId: ALICE_UID,
      passengerUserId: BOB_UID,
      driverPhone: ALICE_PHONE,
      driverName: "Alice Auto",
      vehicleNumber: "BR32AA1111",
      vehicleType: "AUTO",
      fromName: "Madhubani Station",
      toName: "Benipatti",
      acceptDeadlineMs: deadlineMs,
      reassignAttempt: 7,
      seatsBooked: 1,
      totalFare: 35,
      boardingPin: "1122",
      status: "confirmed",
      createdAt,
      updatedAt: createdAt,
    })
  );

  // Mutating acceptDeadlineMs after creation must fail
  await assertFails(
    bobDb.collection("users").doc(bobPhone).collection("bookings").doc(bookingId).update({
      acceptDeadlineMs: deadlineMs + 60000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("approved_drivers and driver_presence enforce KYC approval, privacy, and online-only list queries", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const driverDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const riderDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Unauthenticated cannot read or write presence
  await assertFails(unauthDb.collection("driver_presence").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("approved_drivers").doc(ALICE_UID).get());

  // Unapproved rider cannot self-register as approved driver or publish presence
  await assertFails(
    riderDb.collection("approved_drivers").doc(BOB_UID).set({
      userId: BOB_UID,
      verifiedPhoneNumber: "+919800011122",
      createdAt: now,
    })
  );
  await assertFails(
    riderDb.collection("driver_presence").doc(BOB_UID).set({
      userId: BOB_UID,
      driverName: "Bob Rider",
      vehicleType: "AUTO",
      vehicleNumber: "BR32AA9999",
      isOnline: true,
      latitude: 26.35,
      longitude: 86.07,
      updatedAt: now,
    })
  );

  // Seed approved KYC doc for ALICE
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      driverName: "Alice Driver",
      villageName: "Madhubani",
      vehicleType: "AUTO",
      vehicleNumber: "BR32AA1111",
      licenseNumber: "BR32001234",
      selfiePhotoData: SAMPLE_JPEG_B64,
      vehiclePlatePhotoData: SAMPLE_JPEG_B64,
      idCardPhotoData: SAMPLE_JPEG_B64,
      status: "approved",
      createdAt: now,
      updatedAt: now,
    });
  });

  // Approved driver can self-register private approved_drivers/{uid}
  await assertSucceeds(
    driverDb.collection("approved_drivers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      verifiedPhoneNumber: ALICE_PHONE,
      createdAt: now,
    })
  );
  // Private: rider cannot read driver's approved_drivers record
  await assertFails(riderDb.collection("approved_drivers").doc(ALICE_UID).get());
  // Nobody can list approved_drivers
  await assertFails(riderDb.collection("approved_drivers").get());

  // Phone number field must NOT be allowed inside public driver_presence
  await assertFails(
    driverDb.collection("driver_presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      driverName: "Alice Driver",
      driverPhone: ALICE_PHONE,
      vehicleType: "AUTO",
      vehicleNumber: "BR32AA1111",
      isOnline: true,
      latitude: 26.35,
      longitude: 86.07,
      updatedAt: now,
    })
  );

  // Valid online presence succeeds
  await assertSucceeds(
    driverDb.collection("driver_presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      driverName: "Alice Driver",
      vehicleType: "AUTO",
      vehicleNumber: "BR32AA1111",
      isOnline: true,
      latitude: 26.3512,
      longitude: 86.0721,
      speedKmh: 12.5,
      updatedAt: now,
    })
  );

  // Rider can list online drivers and read online doc
  await assertSucceeds(
    riderDb.collection("driver_presence").where("isOnline", "==", true).get()
  );
  await assertSucceeds(riderDb.collection("driver_presence").doc(ALICE_UID).get());

  // Rider cannot spoof driver presence
  await assertFails(
    riderDb.collection("driver_presence").doc(ALICE_UID).update({
      isOnline: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Driver can switch offline; then rider cannot read or list offline presence
  await assertSucceeds(
    driverDb.collection("driver_presence").doc(ALICE_UID).update({
      userId: ALICE_UID,
      driverName: "Alice Driver",
      vehicleType: "AUTO",
      vehicleNumber: "BR32AA1111",
      isOnline: false,
      latitude: 26.3512,
      longitude: 86.0721,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(riderDb.collection("driver_presence").doc(ALICE_UID).get());
  await assertFails(
    riderDb.collection("driver_presence").where("isOnline", "==", false).get()
  );
});

test("Strict Driver KYC rules reject invalid names, fake plates, short DLs, unsupported vehicle types, non-JPEGs, and duplicate photos", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const createdAt = new Date(Date.now() - 5000);
  const validPayload = {
    userId: ALICE_UID,
    verifiedPhoneNumber: ALICE_PHONE,
    driverName: "Ramesh Kumar Yadav",
    villageName: "Rahika Chowk",
    vehicleType: "AUTO",
    vehicleNumber: "BR-32 AB 1234",
    licenseNumber: "BR32 20200012345",
    selfiePhotoData: SAMPLE_JPEG_SELFIE_B64,
    vehiclePlatePhotoData: SAMPLE_JPEG_PLATE_B64,
    idCardPhotoData: SAMPLE_JPEG_ID_B64,
    status: "pending",
    createdAt,
    updatedAt: createdAt,
  };

  // Numeric/symbol driver name rejected
  await assertFails(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      ...validPayload,
      driverName: "Driver123",
    })
  );
  // Pure numeric village rejected
  await assertFails(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      ...validPayload,
      villageName: "847211",
    })
  );
  // Deprecated vehicle type rejected
  await assertFails(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      ...validPayload,
      vehicleType: "E_RICKSHAW",
    })
  );
  // Bogus vehicle plate rejected (e.g. BR529259227)
  await assertFails(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      ...validPayload,
      vehicleNumber: "BR529259227",
    })
  );
  // Plate ending in 0000 rejected
  await assertFails(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      ...validPayload,
      vehicleNumber: "BR-32 AB 0000",
    })
  );
  // Short / fake Driving Licence rejected
  await assertFails(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      ...validPayload,
      licenseNumber: "BR32-2024-9911",
    })
  );
  // Tiny non-JPEG photo string rejected
  await assertFails(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      ...validPayload,
      selfiePhotoData: "not_a_real_photo_at_all",
    })
  );
  // Too-small JPEG payload (<1500 chars) rejected
  await assertFails(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      ...validPayload,
      vehiclePlatePhotoData: SAMPLE_JPEG_B64,
    })
  );
  // Duplicate photo across two slots rejected
  await assertFails(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      ...validPayload,
      idCardPhotoData: SAMPLE_JPEG_SELFIE_B64,
    })
  );
  // Hindi Devanagari name + valid BH plate + valid DL + 3 distinct JPEGs accepted
  await assertSucceeds(
    aliceDb.collection("driver_kyc_applications").doc(ALICE_PHONE).set({
      ...validPayload,
      driverName: "रमेश कुमार यादव",
      villageName: "रहिखा चौक",
      vehicleType: "BIKE",
      vehicleNumber: "22-BH-1234-AA",
      licenseNumber: "BR3220200012345",
    })
  );
});

test("Complaints collection enforces zero-trust privacy, strict validation, blocked denial, admin-only review, and immutability", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const riderDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const driverDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const carolDb = testEnv.authenticatedContext("carol_uid_789").firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "laxmirasoi56@gmail.com",
      email_verified: true,
    })
    .firestore();

  const now = new Date(Date.now() - 3000);
  const bobPhone = "+919801122334";
  const riderComplaintId = "cmp_1735300000001_ab12cd34";
  const driverComplaintId = "cmp_1735300000002_ef56ab78";

  const riderComplaint = {
    complaintId: riderComplaintId,
    reporterUserId: BOB_UID,
    reporterRole: "rider",
    reporterName: "Bob Kumar",
    reporterPhone: bobPhone,
    targetType: "current_ride",
    rideId: "ride_live_001",
    bookingId: "bkg_live_001",
    rideSummary: "Madhubani Station -> Rahika Chowk",
    rideStatusSnapshot: "onboard",
    vehicleNumber: "BR-32 AU 1234",
    againstUserId: ALICE_UID,
    againstName: "Alice Driver",
    againstPhone: ALICE_PHONE,
    againstRole: "driver",
    category: "fight_assault",
    severity: "urgent",
    description: "Driver started arguing aggressively and stopped the auto in the middle of the road.",
    incidentLat: 26.3537,
    incidentLng: 86.0717,
    incidentTimeMs: Date.now() - 1000,
    status: "open",
    createdAt: now,
    updatedAt: now,
  };

  const driverComplaint = {
    complaintId: driverComplaintId,
    reporterUserId: ALICE_UID,
    reporterRole: "driver",
    reporterName: "Alice Driver",
    reporterPhone: ALICE_PHONE,
    targetType: "previous_ride",
    rideId: "ride_past_001",
    bookingId: "bkg_past_001",
    rideSummary: "Benipatti -> Madhubani",
    rideStatusSnapshot: "completed",
    vehicleNumber: "BR-32 AU 1234",
    againstUserId: BOB_UID,
    againstName: "Bob Kumar",
    againstPhone: bobPhone,
    againstRole: "rider",
    category: "misbehavior",
    severity: "high",
    description: "Passenger refused to pay full agreed fare and used abusive language after drop.",
    incidentTimeMs: Date.now() - 60000,
    status: "open",
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated cannot create or read
  await assertFails(unauthDb.collection("complaints").doc(riderComplaintId).set(riderComplaint));
  await assertFails(unauthDb.collection("complaints").doc(riderComplaintId).get());

  // Spoofed reporterUserId or non-open initial status rejected
  await assertFails(
    riderDb.collection("complaints").doc(riderComplaintId).set({
      ...riderComplaint,
      reporterUserId: ALICE_UID,
    })
  );
  await assertFails(
    riderDb.collection("complaints").doc(riderComplaintId).set({
      ...riderComplaint,
      status: "resolved",
    })
  );

  // Too-short description (<10 chars), invalid category, invalid severity, extra fields rejected
  await assertFails(
    riderDb.collection("complaints").doc(riderComplaintId).set({
      ...riderComplaint,
      description: "bad ride",
    })
  );
  await assertFails(
    riderDb.collection("complaints").doc(riderComplaintId).set({
      ...riderComplaint,
      category: "invalid_cat",
    })
  );
  await assertFails(
    riderDb.collection("complaints").doc(riderComplaintId).set({
      ...riderComplaint,
      severity: "critical",
    })
  );
  await assertFails(
    riderDb.collection("complaints").doc(riderComplaintId).set({
      ...riderComplaint,
      adminNote: "Trying to spoof admin note on create",
    })
  );

  // Valid rider complaint (current ride) and valid driver complaint (previous ride) succeed
  await assertSucceeds(riderDb.collection("complaints").doc(riderComplaintId).set(riderComplaint));
  await assertSucceeds(driverDb.collection("complaints").doc(driverComplaintId).set(driverComplaint));

  // Cross-user get/list denied; owner get & scoped list succeed; admin get & full list succeed
  await assertFails(carolDb.collection("complaints").doc(riderComplaintId).get());
  await assertFails(driverDb.collection("complaints").doc(riderComplaintId).get());
  await assertFails(riderDb.collection("complaints").get());
  await assertSucceeds(riderDb.collection("complaints").doc(riderComplaintId).get());
  await assertSucceeds(
    riderDb.collection("complaints").where("reporterUserId", "==", BOB_UID).get()
  );
  await assertSucceeds(adminDb.collection("complaints").get());

  // Non-admin update denied
  await assertFails(
    riderDb.collection("complaints").doc(riderComplaintId).update({
      status: "resolved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin can update status, adminNote, reviewedBy, updatedAt
  await assertSucceeds(
    adminDb.collection("complaints").doc(riderComplaintId).update({
      status: "reviewing",
      adminNote: "Called both parties and escalated to local support team.",
      reviewedBy: "laxmirasoi56@gmail.com",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin cannot mutate immutable report fields (description / reporterUserId)
  await assertFails(
    adminDb.collection("complaints").doc(riderComplaintId).update({
      description: "Tampered complaint description text.",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    adminDb.collection("complaints").doc(riderComplaintId).update({
      reporterUserId: ALICE_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete is always denied even for admin and owner
  await assertFails(riderDb.collection("complaints").doc(riderComplaintId).delete());
  await assertFails(adminDb.collection("complaints").doc(riderComplaintId).delete());

  // Blocked user cannot create new complaints
  await assertSucceeds(
    adminDb.collection("blocked_users").doc(BOB_UID).set({
      userId: BOB_UID,
      verifiedPhoneNumber: bobPhone,
      reason: "Abuse",
      blockedBy: "laxmirasoi56@gmail.com",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    riderDb.collection("complaints").doc("cmp_1735300000003_1234abcd").set({
      ...riderComplaint,
      complaintId: "cmp_1735300000003_1234abcd",
    })
  );
});

