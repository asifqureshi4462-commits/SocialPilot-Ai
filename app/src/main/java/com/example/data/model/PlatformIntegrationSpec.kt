package com.example.data.model

data class PlatformIntegrationSpec(
    val platform: SocialPlatform,
    val officialApiName: String,
    val requiredScopes: List<String>,
    val eligibilityRequirements: List<String>,
    val appReviewAndQuotaNotes: String,
    val supportedActions: List<String>,
    val unavailableWithoutBackendOrReview: List<String>
)

object OfficialPlatformSpecs {
    val specs: Map<SocialPlatform, PlatformIntegrationSpec> = mapOf(
        SocialPlatform.YOUTUBE to PlatformIntegrationSpec(
            platform = SocialPlatform.YOUTUBE,
            officialApiName = "YouTube Data API v3 + YouTube Analytics API",
            requiredScopes = listOf(
                "https://www.googleapis.com/auth/youtube.readonly",
                "https://www.googleapis.com/auth/youtube.upload",
                "https://www.googleapis.com/auth/youtube.force-ssl",
                "https://www.googleapis.com/auth/yt-analytics.readonly"
            ),
            eligibilityRequirements = listOf(
                "Google Cloud project with YouTube Data API v3 enabled",
                "OAuth 2.0 consent screen verified for sensitive/restricted scopes",
                "Active YouTube channel linked to the authorizing Google account"
            ),
            appReviewAndQuotaNotes = "Default quota is 10,000 units/day (video.insert costs 1,600 units). Unverified apps upload videos as private until Google API audit approval.",
            supportedActions = listOf(
                "Fetch authorized channel profile & subscriber metrics",
                "Upload videos & Shorts (via backend resumable upload)",
                "Schedule publishAt timestamps on private scheduled uploads",
                "List & reply to comment threads where channel moderation permits"
            ),
            unavailableWithoutBackendOrReview = listOf(
                "Public video uploads before Google OAuth Verification",
                "Token refresh without backend OAuth client secret"
            )
        ),
        SocialPlatform.INSTAGRAM to PlatformIntegrationSpec(
            platform = SocialPlatform.INSTAGRAM,
            officialApiName = "Instagram Graph API (via Meta for Developers)",
            requiredScopes = listOf(
                "instagram_basic",
                "instagram_content_publish",
                "instagram_manage_comments",
                "instagram_manage_insights",
                "pages_show_list"
            ),
            eligibilityRequirements = listOf(
                "Instagram Professional Account (Business or Creator — personal accounts are unsupported by Meta)",
                "Instagram account linked to a Facebook Page",
                "Meta App Review approval for instagram_content_publish & instagram_manage_comments"
            ),
            appReviewAndQuotaNotes = "Publishing uses a 2-step media container flow (POST /media -> POST /media_publish) with a limit of 50 API-published posts per 24 hours. Media URLs must be publicly reachable HTTPS URLs.",
            supportedActions = listOf(
                "Publish single photos, videos, and Reels (container workflow)",
                "Read & reply to media comments",
                "Retrieve account & media insights (reach, impressions, likes, comments)"
            ),
            unavailableWithoutBackendOrReview = listOf(
                "Personal Instagram accounts (blocked by Meta API)",
                "Stories publishing for non-approved apps or direct local file upload without HTTPS media hosting"
            )
        ),
        SocialPlatform.FACEBOOK to PlatformIntegrationSpec(
            platform = SocialPlatform.FACEBOOK,
            officialApiName = "Facebook Pages Graph API (v21.0+)",
            requiredScopes = listOf(
                "pages_show_list",
                "pages_read_engagement",
                "pages_manage_posts",
                "pages_manage_engagement"
            ),
            eligibilityRequirements = listOf(
                "Facebook Page admin/editor role (personal profile timeline posting is deprecated)",
                "Meta Business Verification & App Review for pages_manage_posts"
            ),
            appReviewAndQuotaNotes = "Scheduled posts require published=false and scheduled_publish_time (Unix epoch 10 min to 30 days ahead). Token exchange and Page Access Token encryption must happen on the backend.",
            supportedActions = listOf(
                "Connect managed Facebook Pages",
                "Publish & schedule Page text/photo/video posts",
                "Read & reply to Page post comments",
                "Fetch Page insights (impressions, engaged users, fan count)"
            ),
            unavailableWithoutBackendOrReview = listOf(
                "Personal Facebook Profile posting (removed by Meta)",
                "Live production publishing before Meta App Review"
            )
        )
    )
}
