const admin = require("firebase-admin");
const { pool } = require("../config/db");

if (!admin.apps.length) {
  admin.initializeApp({
    projectId: process.env.FIREBASE_PROJECT_ID,
  });
}

async function authenticateFirebase(req, res, next) {
  const authHeader = req.headers.authorization || "";
  if (!authHeader.startsWith("Bearer ")) {
    return res.status(401).json({ error: "Missing Bearer authorization token." });
  }
  const idToken = authHeader.slice(7).trim();
  if (!idToken) {
    return res.status(401).json({ error: "Empty authorization token." });
  }

  try {
    const decoded = await admin.auth().verifyIdToken(idToken);
    const { rows } = await pool.query(
      `INSERT INTO users (firebase_uid, email, email_verified)
       VALUES ($1, $2, $3)
       ON CONFLICT (firebase_uid) DO UPDATE
       SET email = EXCLUDED.email, email_verified = EXCLUDED.email_verified, updated_at = NOW()
       RETURNING id, firebase_uid, email`,
      [decoded.uid, decoded.email || `${decoded.uid}@users.local`, Boolean(decoded.email_verified)]
    );
    req.user = rows[0];
    return next();
  } catch (err) {
    return res.status(401).json({ error: "Invalid or expired Firebase ID token." });
  }
}

module.exports = { authenticateFirebase };
