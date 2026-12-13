# SocialPilot AI

**Owner:** Asif Qureshi  
**Brand:** AI Content Studio  
**Product:** SocialPilot AI — Unified Social Media Management & AI Automation

## Overview
SocialPilot AI is an Android application (Kotlin + Jetpack Compose + Material 3) paired with a Node.js + Express + PostgreSQL backend architecture and Firebase (Authentication, Firestore, App Check, and Firebase AI Logic / Gemini).

## Project Structure
- `app/` — Native Android Jetpack Compose application (`com.aistudio.socialpilot.aqxkmv`)
- `backend/` — Node.js + Express REST API, PostgreSQL schema & migrations, AES-256-GCM OAuth token vault, YouTube Data API v3 & Meta Graph API integrations
- `firestore.rules` & `firebase-blueprint.json` — Zero-trust Firestore security rules & schema blueprint
- `firestore.test.js` — Automated Firestore rules test suite
- `documentation/` — REST API docs (`API_DOCS.md`) and official platform API eligibility & quota limits (`API_LIMITATIONS.md`)

## Setup Instructions
### Android App
1. Firebase Authentication (Google Sign-In via Credential Manager), Firestore, App Check, and Firebase AI Logic (`gemini-4-hydrogen` with `gemini-3.5-flash-lite` failover) are provisioned in `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml`.
2. Build Debug APK: `./gradlew :app:assembleDebug`
3. Run JVM + Robolectric Tests: `./gradlew :app:testDebugUnitTest`
4. Run Firestore Rules Tests: `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`

### Backend (Optional Self-Hosted Node.js + PostgreSQL)
1. `cd backend && npm install`
2. Copy `backend/.env.example` to `backend/.env` and fill `DATABASE_URL`, `TOKEN_ENCRYPTION_KEY` (`openssl rand -hex 32`), `GOOGLE_OAUTH_CLIENT_ID/SECRET`, and `META_APP_ID/SECRET`.
3. Run PostgreSQL migrations: `npm run migrate`
4. Run security tests: `npm test`
5. Start server over HTTPS behind a reverse proxy: `npm start`
6. Enter the HTTPS backend URL in the Android app under **Profile -> Backend & OAuth Server**.

## Release APK Build Instructions
1. Configure signing keystore environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`).
2. Add your production `recaptcha_site_key` in `app/src/main/res/values/firebase_applet_config.xml`.
3. Run `./gradlew :app:assembleRelease` or `./gradlew :app:bundleRelease`.
