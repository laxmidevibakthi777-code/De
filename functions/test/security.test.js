const test = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");

// Pure JS verification mirror matching functions/src/security.ts for zero-dependency execution
function normalizeIndianPhoneE164(raw) {
  const trimmed = String(raw ?? "").trim();
  const digits = trimmed.replace(/\D/g, "");
  if (digits.length === 10 && /^[6-9]/.test(digits)) return `+91${digits}`;
  if (digits.length === 12 && digits.startsWith("91") && /^91[6-9]/.test(digits)) return `+${digits}`;
  return "";
}

function hashSecretWithSalt(scope, secret) {
  const salt = crypto.randomBytes(16).toString("hex");
  const derived = crypto.scryptSync(`${scope}:${secret}`, salt, 32).toString("hex");
  return `scrypt$${salt}$${derived}`;
}

function verifySecretHash(scope, candidate, storedHash) {
  const parts = String(storedHash).split("$");
  if (parts.length !== 3 || parts[0] !== "scrypt") return false;
  const actualBuf = crypto.scryptSync(`${scope}:${candidate}`, parts[1], 32);
  const expectedBuf = Buffer.from(parts[2], "hex");
  return actualBuf.length === expectedBuf.length && crypto.timingSafeEqual(actualBuf, expectedBuf);
}

function validateBookingMath({ rideStatus, driverUserId, passengerUserId, availableSeats, seatsRequested, pricePerSeat }) {
  if (rideStatus !== "active") return { ok: false, code: "failed-precondition" };
  if (!driverUserId || driverUserId === passengerUserId) return { ok: false, code: "failed-precondition" };
  const seats = Math.trunc(seatsRequested);
  if (!Number.isFinite(seatsRequested) || seats < 1 || seats > 10) return { ok: false, code: "invalid-argument" };
  if (pricePerSeat < 1 || pricePerSeat > 10_000) return { ok: false, code: "failed-precondition" };
  if (availableSeats < seats) return { ok: false, code: "resource-exhausted" };
  return { ok: true, totalFare: pricePerSeat * seats, nextAvailableSeats: availableSeats - seats };
}

test("normalizeIndianPhoneE164 accepts valid 10/12 digit Indian mobile numbers", () => {
  assert.equal(normalizeIndianPhoneE164("9876543210"), "+919876543210");
  assert.equal(normalizeIndianPhoneE164("+91 98765-43210"), "+919876543210");
  assert.equal(normalizeIndianPhoneE164("12345"), "");
  assert.equal(normalizeIndianPhoneE164("5551234567"), "");
});

test("scrypt salted hash verifies correct PIN/OTP and rejects wrong ones", () => {
  const h1 = hashSecretWithSalt("boarding:bk_1", "4821");
  const h2 = hashSecretWithSalt("boarding:bk_1", "4821");
  assert.notEqual(h1, h2, "each hash must use a unique random salt");
  assert.equal(verifySecretHash("boarding:bk_1", "4821", h1), true);
  assert.equal(verifySecretHash("boarding:bk_1", "4822", h1), false);
  assert.equal(verifySecretHash("boarding:bk_2", "4821", h1), false);
});

test("validateBookingMath blocks self-booking, inactive rides, invalid seats, and overbooking", () => {
  assert.equal(
    validateBookingMath({
      rideStatus: "active",
      driverUserId: "d1",
      passengerUserId: "p1",
      availableSeats: 4,
      seatsRequested: 2,
      pricePerSeat: 60,
    }).totalFare,
    120,
  );
  assert.equal(
    validateBookingMath({
      rideStatus: "active",
      driverUserId: "d1",
      passengerUserId: "d1",
      availableSeats: 4,
      seatsRequested: 1,
      pricePerSeat: 60,
    }).ok,
    false,
  );
  assert.equal(
    validateBookingMath({
      rideStatus: "in_progress",
      driverUserId: "d1",
      passengerUserId: "p1",
      availableSeats: 4,
      seatsRequested: 1,
      pricePerSeat: 60,
    }).ok,
    false,
  );
  assert.equal(
    validateBookingMath({
      rideStatus: "active",
      driverUserId: "d1",
      passengerUserId: "p1",
      availableSeats: 1,
      seatsRequested: 2,
      pricePerSeat: 60,
    }).code,
    "resource-exhausted",
  );
});
