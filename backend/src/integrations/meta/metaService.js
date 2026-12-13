const axios = require("axios");

const GRAPH_VERSION = process.env.META_GRAPH_VERSION || "v21.0";

const INSTAGRAM_SCOPES = [
  "instagram_basic",
  "instagram_content_publish",
  "instagram_manage_comments",
  "instagram_manage_insights",
  "pages_show_list",
];

const FACEBOOK_SCOPES = [
  "pages_show_list",
  "pages_read_engagement",
  "pages_manage_posts",
  "pages_manage_engagement",
];

function buildMetaAuthUrl({ platform, state, redirectUri }) {
  const appId = process.env.META_APP_ID;
  if (!appId) {
    throw new Error("META_APP_ID is not configured on the backend.");
  }
  const scopes = platform === "INSTAGRAM" ? INSTAGRAM_SCOPES : FACEBOOK_SCOPES;
  const params = new URLSearchParams({
    client_id: appId,
    redirect_uri: redirectUri,
    response_type: "code",
    scope: scopes.join(","),
    state,
  });
  return {
    authorizationUrl: `https://www.facebook.com/${GRAPH_VERSION}/dialog/oauth?${params.toString()}`,
    requiredScopes: scopes,
  };
}

async function exchangeMetaCode({ code, redirectUri }) {
  const { META_APP_ID, META_APP_SECRET } = process.env;
  if (!META_APP_ID || !META_APP_SECRET) {
    throw new Error("Meta App ID/Secret are not configured.");
  }
  const res = await axios.get(`https://graph.facebook.com/${GRAPH_VERSION}/oauth/access_token`, {
    params: {
      client_id: META_APP_ID,
      client_secret: META_APP_SECRET,
      redirect_uri: redirectUri,
      code,
    },
  });
  return res.data;
}

async function publishFacebookPagePost({ pageId, pageAccessToken, message, scheduledEpochSec }) {
  const payload = { message, access_token: pageAccessToken };
  if (scheduledEpochSec && scheduledEpochSec > Math.floor(Date.now() / 1000) + 600) {
    payload.published = false;
    payload.scheduled_publish_time = scheduledEpochSec;
  }
  const res = await axios.post(`https://graph.facebook.com/${GRAPH_VERSION}/${pageId}/feed`, payload);
  return res.data;
}

async function publishInstagramMediaContainer({ igUserId, accessToken, imageUrl, videoUrl, caption, mediaType }) {
  if (!imageUrl && !videoUrl) {
    throw new Error("Instagram Graph API requires a publicly reachable HTTPS image_url or video_url.");
  }
  const createParams = { caption, access_token: accessToken };
  if (mediaType === "REELS" && videoUrl) {
    createParams.media_type = "REELS";
    createParams.video_url = videoUrl;
  } else if (imageUrl) {
    createParams.image_url = imageUrl;
  }
  const container = await axios.post(
    `https://graph.facebook.com/${GRAPH_VERSION}/${igUserId}/media`,
    null,
    { params: createParams }
  );
  const creationId = container.data.id;
  const publishRes = await axios.post(
    `https://graph.facebook.com/${GRAPH_VERSION}/${igUserId}/media_publish`,
    null,
    { params: { creation_id: creationId, access_token: accessToken } }
  );
  return publishRes.data;
}

module.exports = {
  INSTAGRAM_SCOPES,
  FACEBOOK_SCOPES,
  buildMetaAuthUrl,
  exchangeMetaCode,
  publishFacebookPagePost,
  publishInstagramMediaContainer,
};
