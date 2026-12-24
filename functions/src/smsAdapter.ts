import * as https from "https";

export interface SmsDispatchResult {
  sent: boolean;
  provider: string;
}

/**
 * Pluggable SMS OTP dispatcher.
 *
 * Production secrets MUST be stored in Firebase / Google Cloud Secret Manager and bound via
 * Cloud Functions `secrets: [...]` — NEVER hardcoded here or inside the Android app.
 *
 * Supported providers controlled by `DESIRIDE_SMS_PROVIDER`:
 *  - "msg91": Uses MSG91 Flow API (requires `MSG91_AUTH_KEY` + DLT-registered `MSG91_TEMPLATE_ID`)
 *  - "twilio": Uses Twilio Verify/Messages API (requires `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_FROM_NUMBER`)
 *  - "emulator_only": Allowed strictly when `FUNCTIONS_EMULATOR === "true"` (no SMS sent externally)
 *
 * Fails closed in production if no provider is configured.
 */
export async function sendOtpSms(phoneE164: string, otpCode: string): Promise<SmsDispatchResult> {
  const provider = (process.env.DESIRIDE_SMS_PROVIDER ?? "").trim().toLowerCase();
  const isEmulator = process.env.FUNCTIONS_EMULATOR === "true";

  if (provider === "emulator_only" && isEmulator) {
    // Never log OTP in production; only indicate dispatch in local emulator tests.
    return { sent: true, provider: "emulator_only" };
  }

  if (provider === "msg91") {
    const authKey = process.env.MSG91_AUTH_KEY ?? "";
    const templateId = process.env.MSG91_TEMPLATE_ID ?? "";
    if (!authKey || !templateId) {
      throw new Error("SMS provider MSG91 is missing required secrets.");
    }
    const mobile = phoneE164.replace(/^\+/, "");
    const payload = JSON.stringify({
      template_id: templateId,
      recipients: [{ mobiles: mobile, OTP: otpCode }],
    });
    await postJsonHttps("control.msg91.com", "/api/v5/flow/", payload, {
      authkey: authKey,
      "content-type": "application/json",
    });
    return { sent: true, provider: "msg91" };
  }

  if (provider === "twilio") {
    const sid = process.env.TWILIO_ACCOUNT_SID ?? "";
    const token = process.env.TWILIO_AUTH_TOKEN ?? "";
    const from = process.env.TWILIO_FROM_NUMBER ?? "";
    if (!sid || !token || !from) {
      throw new Error("SMS provider Twilio is missing required secrets.");
    }
    const body = new URLSearchParams({
      To: phoneE164,
      From: from,
      Body: `Your DesiRide verification code is ${otpCode}. Do not share it with anyone.`,
    }).toString();
    const basicAuth = Buffer.from(`${sid}:${token}`).toString("base64");
    await postRawHttps("api.twilio.com", `/2010-04-01/Accounts/${sid}/Messages.json`, body, {
      Authorization: `Basic ${basicAuth}`,
      "Content-Type": "application/x-www-form-urlencoded",
    });
    return { sent: true, provider: "twilio" };
  }

  throw new Error("No production SMS OTP provider configured.");
}

function postJsonHttps(
  hostname: string,
  path: string,
  payload: string,
  headers: Record<string, string>,
): Promise<void> {
  return postRawHttps(hostname, path, payload, headers);
}

function postRawHttps(
  hostname: string,
  path: string,
  body: string,
  headers: Record<string, string>,
): Promise<void> {
  return new Promise((resolve, reject) => {
    const req = https.request(
      {
        hostname,
        path,
        method: "POST",
        timeout: 8000,
        headers: {
          ...headers,
          "Content-Length": Buffer.byteLength(body),
        },
      },
      (res) => {
        res.resume();
        if (res.statusCode && res.statusCode >= 200 && res.statusCode < 300) {
          resolve();
        } else {
          reject(new Error(`SMS gateway responded with HTTP ${res.statusCode ?? 0}`));
        }
      },
    );
    req.on("timeout", () => req.destroy(new Error("SMS gateway timeout")));
    req.on("error", reject);
    req.write(body);
    req.end();
  });
}
