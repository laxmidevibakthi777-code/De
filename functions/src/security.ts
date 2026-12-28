import * as crypto from "crypto";

export const INDIAN_PHONE_E164_REGEX = /^\+91[6-9]\d{9}$/;
export const E164_REGEX = /^\+[1-9]\d{9,14}$/;
export const IDEMPOTENCY_KEY_REGEX = /^[a-zA-Z0-9_-]{8,80}$/;

export const PIN_MAX_ATTEMPTS = 5;
export const OTP_MAX_ATTEMPTS = 5;
export const OTP_TTL_MS = 5 * 60 * 1000;
export const OTP_RESEND_COOLDOWN_MS = 30 * 1000;
export const OTP_MAX_REQUESTS_PER_HOUR = 5;

const LOCKOUT_LADDER_MS = [30_000, 120_000, 300_000];

export function normalizeIndianPhoneE164(raw: string): string {
  const trimmed = (raw ?? "").trim();
  const digits = trimmed.replace(/\D/g, "");
  if (digits.length === 10 && /^[6-9]/.test(digits)) {
    return `+91${digits}`;
  }
  if (digits.length === 11 && digits.startsWith("0") && /^0[6-9]/.test(digits)) {
    return `+91${digits.slice(1)}`;
  }
  if (digits.length === 12 && digits.startsWith("91") && /^91[6-9]/.test(digits)) {
    return `+${digits}`;
  }
  if (trimmed.startsWith("+") && E164_REGEX.test(`+${digits}`)) {
    return `+${digits}`;
  }
  return "";
}

export function isValidIdempotencyKey(key: string): boolean {
  return typeof key === "string" && IDEMPOTENCY_KEY_REGEX.test(key.trim());
}

export function generateSecurePin4(): string {
  const num = crypto.randomInt(0, 10_000);
  return num.toString().padStart(4, "0");
}

export function generateSecureOtp6(): string {
  const num = crypto.randomInt(0, 1_000_000);
  return num.toString().padStart(6, "0");
}

export function generateBookingId(): string {
  return `bk_${crypto.randomBytes(9).toString("base64url")}`;
}

export function hashSecretWithSalt(scope: string, secret: string): string {
  const salt = crypto.randomBytes(16).toString("hex");
  const derived = crypto.scryptSync(`${scope}:${secret}`, salt, 32).toString("hex");
  return `scrypt$${salt}$${derived}`;
}

export function verifySecretHash(scope: string, candidate: string, storedHash: string): boolean {
  if (typeof candidate !== "string" || typeof storedHash !== "string") {
    return false;
  }
  const parts = storedHash.split("$");
  if (parts.length !== 3 || parts[0] !== "scrypt") {
    return false;
  }
  const [, salt, expectedHex] = parts;
  if (!salt || !expectedHex) {
    return false;
  }
  const actualBuf = crypto.scryptSync(`${scope}:${candidate}`, salt, 32);
  const expectedBuf = Buffer.from(expectedHex, "hex");
  if (actualBuf.length !== expectedBuf.length) {
    return false;
  }
  return crypto.timingSafeEqual(actualBuf, expectedBuf);
}

/**
 * Legacy SHA-256 compatibility check for boarding PINs written by pre-Cloud-Function clients.
 * Format on client: SHA-256("<bookingId>:<pin>") hex digest.
 */
export function verifyLegacyBoardingPinHash(
  bookingId: string,
  candidatePin: string,
  storedHash: string,
): boolean {
  if (!/^[a-f0-9]{64}$/i.test(storedHash)) {
    return false;
  }
  const actualHex = crypto
    .createHash("sha256")
    .update(`${bookingId}:${candidatePin}`, "utf8")
    .digest("hex");
  const actualBuf = Buffer.from(actualHex, "hex");
  const expectedBuf = Buffer.from(storedHash, "hex");
  if (actualBuf.length !== expectedBuf.length) {
    return false;
  }
  return crypto.timingSafeEqual(actualBuf, expectedBuf);
}

export function verifyBoardingPinAny(
  bookingId: string,
  candidatePin: string,
  storedHash: string,
): boolean {
  if (!/^\d{4}$/.test(candidatePin)) {
    return false;
  }
  if (storedHash.startsWith("scrypt$")) {
    return verifySecretHash(`boarding:${bookingId}`, candidatePin, storedHash);
  }
  return verifyLegacyBoardingPinHash(bookingId, candidatePin, storedHash);
}

export interface LockoutState {
  failedAttempts: number;
  lockoutLevel: number;
  lockedUntilMs: number;
}

export function evaluateLockoutAfterFailure(
  prev: Partial<LockoutState> | undefined,
  nowMs: number,
  maxAttempts: number = PIN_MAX_ATTEMPTS,
): LockoutState {
  const prevAttempts = Math.max(0, Number(prev?.failedAttempts ?? 0));
  const prevLevel = Math.max(0, Number(prev?.lockoutLevel ?? 0));
  const nextAttempts = prevAttempts + 1;
  if (nextAttempts >= maxAttempts) {
    const duration = LOCKOUT_LADDER_MS[Math.min(prevLevel, LOCKOUT_LADDER_MS.length - 1)];
    return {
      failedAttempts: 0,
      lockoutLevel: Math.min(prevLevel + 1, LOCKOUT_LADDER_MS.length),
      lockedUntilMs: nowMs + duration,
    };
  }
  return {
    failedAttempts: nextAttempts,
    lockoutLevel: prevLevel,
    lockedUntilMs: 0,
  };
}

export function validateBookingMath(input: {
  rideStatus: string;
  driverUserId: string;
  passengerUserId: string;
  availableSeats: number;
  seatsRequested: number;
  pricePerSeat: number;
}): { ok: true; totalFare: number; nextAvailableSeats: number } | { ok: false; code: string; message: string } {
  if (input.rideStatus !== "active") {
    return { ok: false, code: "failed-precondition", message: "This ride is no longer accepting bookings." };
  }
  if (!input.driverUserId || input.driverUserId === input.passengerUserId) {
    return { ok: false, code: "failed-precondition", message: "Drivers cannot book seats on their own ride." };
  }
  const seats = Math.trunc(input.seatsRequested);
  if (!Number.isFinite(input.seatsRequested) || seats < 1 || seats > 10) {
    return { ok: false, code: "invalid-argument", message: "Seats booked must be between 1 and 10." };
  }
  const price = Math.trunc(input.pricePerSeat);
  if (!Number.isFinite(input.pricePerSeat) || price < 1 || price > 10_000) {
    return { ok: false, code: "failed-precondition", message: "Invalid ride fare configuration." };
  }
  if (input.availableSeats < seats) {
    return { ok: false, code: "resource-exhausted", message: "Not enough seats remaining on this ride." };
  }
  const totalFare = price * seats;
  if (totalFare < 1 || totalFare > 100_000) {
    return { ok: false, code: "failed-precondition", message: "Computed fare is out of bounds." };
  }
  return {
    ok: true,
    totalFare,
    nextAvailableSeats: input.availableSeats - seats,
  };
}

export function hashPhoneIdentifier(phoneE164: string): string {
  return crypto.createHash("sha256").update(`phone:${phoneE164}`, "utf8").digest("hex").slice(0, 32);
}

export function sanitizeText(raw: unknown, maxLength: number): string {
  if (typeof raw !== "string") return "";
  return raw
    .replace(/[\u0000-\u001F\u007F]/g, "")
    .trim()
    .slice(0, maxLength);
}
