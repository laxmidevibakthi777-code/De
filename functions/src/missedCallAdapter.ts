import * as crypto from "crypto";
import { normalizeIndianPhoneE164 } from "./security";

export const MISSED_CALL_TTL_MS = 3 * 60 * 1000;
export const MISSED_CALL_MAX_REQUESTS_PER_HOUR = 6;

export interface ParsedMissedCallWebhook {
  callerE164: string;
  dialedNumber: string;
  providerCallSid: string;
}

export function generateMissedCallToken(): string {
  return `mc_${crypto.randomBytes(9).toString("hex")}`;
}

export function normalizeMissedCallDidInput(rawInput: string): string {
  const raw = rawInput.trim();
  if (!raw) return "";
  const normalizedMobile = normalizeIndianPhoneE164(raw);
  if (normalizedMobile) return normalizedMobile;
  const digits = raw.replace(/\D/g, "");
  if (digits.length >= 10 && digits.length <= 15) {
    if (digits.startsWith("91") && digits.length >= 12) return `+${digits}`;
    if (digits.startsWith("1800") && digits.length >= 10) return `+91${digits}`;
    if (raw.startsWith("+")) return `+${digits}`;
    return `+91${digits}`;
  }
  return "";
}

export function resolveMissedCallDidNumber(): string {
  return normalizeMissedCallDidInput(process.env.MISSED_CALL_DID_NUMBER ?? "");
}

export function generateWebhookSecret(): string {
  return crypto.randomBytes(32).toString("hex");
}

export function verifyWebhookSecret(providedSecret: string, expectedSecret: string): boolean {
  const a = Buffer.from(providedSecret.trim(), "utf8");
  const b = Buffer.from(expectedSecret.trim(), "utf8");
  if (a.length === 0 || b.length === 0 || a.length !== b.length) {
    return false;
  }
  return crypto.timingSafeEqual(a, b);
}

export function extractMissedCallWebhookPayload(
  body: Record<string, unknown> | undefined,
  query: Record<string, unknown> | undefined,
): ParsedMissedCallWebhook {
  const merged: Record<string, unknown> = { ...(query ?? {}), ...(body ?? {}) };
  const rawCaller = String(
    merged.CallFrom ??
      merged.From ??
      merged.caller ??
      merged.caller_id ??
      merged.callerNumber ??
      merged.from ??
      "",
  );
  const rawTo = String(
    merged.CallTo ?? merged.To ?? merged.did ?? merged.to ?? merged.dialedNumber ?? "",
  );
  const callSid = String(
    merged.CallSid ?? merged.call_id ?? merged.request_id ?? merged.callId ?? "",
  )
    .trim()
    .slice(0, 128);

  return {
    callerE164: normalizeIndianPhoneE164(rawCaller),
    dialedNumber: rawTo.trim().slice(0, 32),
    providerCallSid: callSid,
  };
}
