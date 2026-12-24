import * as admin from "firebase-admin";
import { getFirestore, FieldValue } from "firebase-admin/firestore";

/**
 * Operator-only Admin SDK bootstrap script to grant or revoke DesiRide admin privileges.
 *
 * Usage (run locally with GOOGLE_APPLICATION_CREDENTIALS pointing to a protected service account):
 *   npm run build
 *   ADMIN_UID="<firebase-auth-uid>" ADMIN_EMAIL="laxmirasoi56@gmail.com" ADMIN_GRANT="true" npm run set-admin
 *
 * After confirming Admin Vault access with the custom claim, remove the legacy email fallback
 * from firestore.rules.proposed before final production deployment.
 */
const DATABASE_ID = "ai-studio-android-desiride-96c67dc0-3606-47cc-aee0-71f08617cad6";

async function main() {
  const uid = (process.env.ADMIN_UID ?? "").trim();
  const email = (process.env.ADMIN_EMAIL ?? "").trim();
  const grant = (process.env.ADMIN_GRANT ?? "true").toLowerCase() !== "false";

  if (!uid) {
    throw new Error("ADMIN_UID environment variable is required.");
  }

  admin.initializeApp();
  const db = getFirestore(DATABASE_ID);

  await admin.auth().setCustomUserClaims(uid, grant ? { admin: true } : { admin: false });

  const adminDoc = db.collection("admins").doc(uid);
  if (grant) {
    await adminDoc.set(
      {
        uid,
        ...(email ? { email } : {}),
        role: "admin",
        grantedAt: FieldValue.serverTimestamp(),
      },
      { merge: true },
    );
  } else {
    await adminDoc.delete();
  }

  console.log(`Admin claim ${grant ? "GRANTED" : "REVOKED"} for UID: ${uid}`);
}

main().catch((err) => {
  console.error("Failed to update admin claim:", err.message);
  process.exit(1);
});
