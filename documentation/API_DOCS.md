# SocialPilot AI Backend REST API Documentation

Base URL: `https://<your-backend-domain>/api/v1`  
Authentication: `Authorization: Bearer <Firebase_ID_Token>` (verified via `firebase-admin`).

## Endpoints

### `GET /health`
Checks Express API availability and PostgreSQL connectivity.
- **Auth:** Public
- **Response:** `{ "status": "ok", "service": "socialpilot-ai-backend", "version": "1.0.0", "postgresConnected": true }`

### `GET /oauth/:platform/authorize-url`
Generates an OAuth 2.0 consent URL with CSRF `state` persisted in `oauth_states` (10-minute expiry).
- **Params:** `platform` in `youtube | instagram | facebook`
- **Query:** `redirect_uri`
- **Response:** `{ "authorizationUrl": "...", "state": "...", "platform": "YOUTUBE", "requiredScopes": [...] }`

### `GET /oauth/:platform/callback`
Validates CSRF `state`, exchanges `code` for access/refresh tokens server-side, encrypts tokens with AES-256-GCM (`TOKEN_ENCRYPTION_KEY`), and saves the connected account in PostgreSQL (`connected_accounts` + `oauth_tokens`).

### `GET /accounts`
Returns authenticated user's connected social accounts (excluding encrypted OAuth tokens).

### `POST /posts/publish`
Dispatches a post to the official Facebook Pages Graph API or Instagram Graph API using decrypted server-side tokens.
- **Body:** `{ "postId": "...", "platform": "FACEBOOK", "contentType": "FACEBOOK_POST", "targetAccountId": "uuid", "caption": "...", "mediaUrl": "https://...", "scheduledForEpochMs": 0 }`
