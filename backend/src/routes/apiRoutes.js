const express = require("express");
const crypto = require("node:crypto");
const { pool } = require("../config/db");
const { authenticateFirebase } = require("../middleware/auth");
const { encryptToken, decryptToken } = require("../utils/tokenCrypto");
const { buildYouTubeAuthUrl, exchangeYouTubeCode, fetchYouTubeChannel } = require("../integrations/youtube/youtubeService");
const { buildMetaAuthUrl, exchangeMetaCode, publishFacebookPagePost, publishInstagramMediaContainer } = require("../integrations/meta/metaService");

const router = express.Router();

router.get("/health", async (_req, res) => {
  let postgresConnected = false;
  try {
    await pool.query("SELECT 1");
    postgresConnected = true;
  } catch (_) {
    postgresConnected = false;
  }
  res.json({
    status: "ok",
    service: "socialpilot-ai-backend",
    version: "1.0.0",
    postgresConnected,
  });
});

router.get("/oauth/:platform/authorize-url", authenticateFirebase, async (req, res) => {
  const platform = String(req.params.platform || "").toUpperCase();
  if (!["YOUTUBE", "INSTAGRAM", "FACEBOOK"].includes(platform)) {
    return res.status(400).json({ error: "Unsupported platform." });
  }
  const redirectUri = String(req.query.redirect_uri || `${process.env.PUBLIC_BASE_URL}/api/v1/oauth/${platform.toLowerCase()}/callback`);
  const state = crypto.randomBytes(24).toString("hex");
  const expiresAt = new Date(Date.now() + 10 * 60 * 1000);

  try {
    await pool.query(
      `INSERT INTO oauth_states (state_token, user_id, platform, redirect_uri, expires_at)
       VALUES ($1, $2, $3, $4, $5)`,
      [state, req.user.id, platform, redirectUri, expiresAt]
    );

    const result = platform === "YOUTUBE"
      ? buildYouTubeAuthUrl({ state, redirectUri })
      : buildMetaAuthUrl({ platform, state, redirectUri });

    return res.json({
      authorizationUrl: result.authorizationUrl,
      state,
      platform,
      requiredScopes: result.requiredScopes,
    });
  } catch (err) {
    return res.status(503).json({ error: err.message || "OAuth configuration unavailable." });
  }
});

router.get("/oauth/:platform/callback", async (req, res) => {
  const platform = String(req.params.platform || "").toUpperCase();
  const { code, state } = req.query;
  if (!code || !state) {
    return res.status(400).json({ error: "Missing OAuth code or state parameter." });
  }

  try {
    const stateRes = await pool.query(
      `DELETE FROM oauth_states WHERE state_token = $1 AND platform = $2 AND expires_at > NOW() RETURNING user_id, redirect_uri`,
      [String(state), platform]
    );
    if (!stateRes.rows.length) {
      return res.status(403).json({ error: "Invalid or expired OAuth state parameter." });
    }

    const { user_id: userId, redirect_uri: redirectUri } = stateRes.rows[0];
    if (platform === "YOUTUBE") {
      const tokenData = await exchangeYouTubeCode({ code: String(code), redirectUri });
      const channel = await fetchYouTubeChannel(tokenData.access_token);
      if (!channel) {
        return res.status(404).json({ error: "No YouTube channel found on authorizing Google account." });
      }
      const accRes = await pool.query(
        `INSERT INTO connected_accounts (user_id, platform, external_account_id, account_handle, display_name, status, followers_count, views_count)
         VALUES ($1, 'YOUTUBE', $2, $3, $4, 'CONFIGURED', $5, $6)
         ON CONFLICT (user_id, platform, external_account_id) DO UPDATE
         SET status = 'CONFIGURED', display_name = EXCLUDED.display_name, followers_count = EXCLUDED.followers_count, views_count = EXCLUDED.views_count, updated_at = NOW()
         RETURNING id`,
        [
          userId,
          channel.id,
          channel.snippet?.customUrl || channel.id,
          channel.snippet?.title || "YouTube Channel",
          Number(channel.statistics?.subscriberCount || 0),
          Number(channel.statistics?.viewCount || 0),
        ]
      );
      const encAccess = encryptToken(tokenData.access_token);
      const encRefresh = tokenData.refresh_token ? encryptToken(tokenData.refresh_token).ciphertext : null;
      await pool.query(
        `INSERT INTO oauth_tokens (connected_account_id, encrypted_access_token, encrypted_refresh_token, iv_hex, auth_tag_hex, expires_at)
         VALUES ($1, $2, $3, $4, $5, $6)
         ON CONFLICT (connected_account_id) DO UPDATE
         SET encrypted_access_token = EXCLUDED.encrypted_access_token, iv_hex = EXCLUDED.iv_hex, auth_tag_hex = EXCLUDED.auth_tag_hex, expires_at = EXCLUDED.expires_at, updated_at = NOW()`,
        [accRes.rows[0].id, encAccess.ciphertext, encRefresh, encAccess.ivHex, encAccess.authTagHex, new Date(Date.now() + (tokenData.expires_in || 3600) * 1000)]
      );
      return res.send("YouTube channel authorized. You may return to SocialPilot AI.");
    }

    await exchangeMetaCode({ code: String(code), redirectUri });
    return res.send(`${platform} OAuth code exchanged. Return to SocialPilot AI.`);
  } catch (err) {
    return res.status(500).json({ error: err.message || "OAuth callback failed." });
  }
});

router.get("/accounts", authenticateFirebase, async (req, res) => {
  const { rows } = await pool.query(
    `SELECT id, platform, account_handle AS "accountHandle", display_name AS "displayName",
            external_account_id AS "externalAccountId", status, granted_scopes AS "grantedScopes",
            api_access_level AS "apiAccessLevel", followers_count AS "followersCount", views_count AS "viewsCount"
     FROM connected_accounts WHERE user_id = $1 ORDER BY created_at DESC`,
    [req.user.id]
  );
  res.json(rows);
});

router.post("/posts/publish", authenticateFirebase, async (req, res) => {
  const { platform, contentType, targetAccountId, caption, mediaUrl, scheduledForEpochMs } = req.body || {};
  if (!platform || !caption) {
    return res.status(400).json({ accepted: false, status: "FAILED", message: "platform and caption are required." });
  }
  if (!targetAccountId) {
    return res.status(400).json({
      accepted: false,
      status: "FAILED",
      message: "targetAccountId is required. Connect and authorize an account first.",
    });
  }

  try {
    const accRes = await pool.query(
      `SELECT ca.id, ca.external_account_id, ot.encrypted_access_token, ot.iv_hex, ot.auth_tag_hex
       FROM connected_accounts ca
       JOIN oauth_tokens ot ON ot.connected_account_id = ca.id
       WHERE ca.user_id = $1 AND ca.id = $2 AND ot.revoked_at IS NULL`,
      [req.user.id, targetAccountId]
    );
    if (!accRes.rows.length) {
      return res.status(403).json({
        accepted: false,
        status: "FAILED",
        message: "No active encrypted OAuth token found for this account.",
      });
    }
    const row = accRes.rows[0];
    const accessToken = decryptToken(row.encrypted_access_token, row.iv_hex, row.auth_tag_hex);

    if (platform === "FACEBOOK") {
      const fb = await publishFacebookPagePost({
        pageId: row.external_account_id,
        pageAccessToken: accessToken,
        message: caption,
        scheduledEpochSec: scheduledForEpochMs ? Math.floor(scheduledForEpochMs / 1000) : 0,
      });
      return res.json({ accepted: true, externalPostId: fb.id, status: "PUBLISHED", message: "Published to Facebook Page." });
    }
    if (platform === "INSTAGRAM") {
      const ig = await publishInstagramMediaContainer({
        igUserId: row.external_account_id,
        accessToken,
        imageUrl: contentType === "INSTAGRAM_POST" ? mediaUrl : null,
        videoUrl: contentType === "INSTAGRAM_REEL" ? mediaUrl : null,
        caption,
        mediaType: contentType === "INSTAGRAM_REEL" ? "REELS" : "IMAGE",
      });
      return res.json({ accepted: true, externalPostId: ig.id, status: "PUBLISHED", message: "Published to Instagram." });
    }
    return res.status(501).json({
      accepted: false,
      status: "FAILED",
      message: "YouTube video uploads require multipart resumable upload stream via Google API.",
    });
  } catch (err) {
    return res.status(502).json({
      accepted: false,
      status: "FAILED",
      message: err.message || "Platform API publishing error.",
    });
  }
});

module.exports = router;
