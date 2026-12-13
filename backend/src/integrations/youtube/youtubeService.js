const axios = require("axios");

const YOUTUBE_SCOPES = [
  "https://www.googleapis.com/auth/youtube.readonly",
  "https://www.googleapis.com/auth/youtube.upload",
  "https://www.googleapis.com/auth/youtube.force-ssl",
  "https://www.googleapis.com/auth/yt-analytics.readonly",
];

function buildYouTubeAuthUrl({ state, redirectUri }) {
  const clientId = process.env.GOOGLE_OAUTH_CLIENT_ID;
  if (!clientId) {
    throw new Error("GOOGLE_OAUTH_CLIENT_ID is not configured on the backend.");
  }
  const params = new URLSearchParams({
    client_id: clientId,
    redirect_uri: redirectUri,
    response_type: "code",
    access_type: "offline",
    prompt: "consent",
    scope: YOUTUBE_SCOPES.join(" "),
    state,
  });
  return {
    authorizationUrl: `https://accounts.google.com/o/oauth2/v2/auth?${params.toString()}`,
    requiredScopes: YOUTUBE_SCOPES,
  };
}

async function exchangeYouTubeCode({ code, redirectUri }) {
  const { GOOGLE_OAUTH_CLIENT_ID, GOOGLE_OAUTH_CLIENT_SECRET } = process.env;
  if (!GOOGLE_OAUTH_CLIENT_ID || !GOOGLE_OAUTH_CLIENT_SECRET) {
    throw new Error("Google OAuth client credentials are not configured.");
  }
  const res = await axios.post(
    "https://oauth2.googleapis.com/token",
    new URLSearchParams({
      code,
      client_id: GOOGLE_OAUTH_CLIENT_ID,
      client_secret: GOOGLE_OAUTH_CLIENT_SECRET,
      redirect_uri: redirectUri,
      grant_type: "authorization_code",
    }).toString(),
    { headers: { "Content-Type": "application/x-www-form-urlencoded" } }
  );
  return res.data;
}

async function fetchYouTubeChannel(accessToken) {
  const res = await axios.get("https://www.googleapis.com/youtube/v3/channels", {
    params: { part: "snippet,statistics", mine: true },
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  return res.data.items?.[0] || null;
}

async function replyToYouTubeComment(accessToken, parentId, textOriginal) {
  const res = await axios.post(
    "https://www.googleapis.com/youtube/v3/comments",
    { snippet: { parentId, textOriginal } },
    {
      params: { part: "snippet" },
      headers: { Authorization: `Bearer ${accessToken}` },
    }
  );
  return res.data;
}

module.exports = {
  YOUTUBE_SCOPES,
  buildYouTubeAuthUrl,
  exchangeYouTubeCode,
  fetchYouTubeChannel,
  replyToYouTubeComment,
};
