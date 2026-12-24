package com.example.data.remote

/**
 * Zero-downtime backend cutover flags for DesiRide Phase 2 security upgrades.
 *
 * IMPORTANT:
 * Keep these flags `false` until:
 *  1) Firebase Cloud Functions (`functions/`) are deployed to your Blaze project, AND
 *  2) You explicitly approve replacing `/firestore.rules` with `/firestore.rules.proposed`.
 *
 * Flipping all three flags to `true` activates:
 *  - Inline consent metadata on `/users/{phone}` and `/driver_kyc_applications/{phone}`
 *  - Trusted Cloud Functions callables for bookings, cancellations, PIN checks, OTP, KYC review,
 *    and DPDP Act 2023 account deletion
 *  - Private `/rides/{rideId}/live/telemetry` GPS scoping limited to driver, booked riders & admin
 */
object BackendCutoverConfig {
  const val CLOUD_FUNCTIONS_REGION = "asia-south1"
  const val USE_HARDENED_SCHEMA_INLINE_CONSENT = false
  const val USE_CLOUD_FUNCTIONS_BACKEND = false
  const val USE_PRIVATE_TELEMETRY_SUBDOC = false
}
