# Official Social Media API Limitations & Eligibility Requirements

SocialPilot AI strictly adheres to official developer policies and **never simulates publishing, fake metrics, or unauthorized scraping**.

## 1. YouTube Data API v3
- **Scopes:** `youtube.readonly`, `youtube.upload`, `youtube.force-ssl`, `yt-analytics.readonly`
- **Limitations:**
  - Default quota is **10,000 units/day** (`videos.insert` consumes 1,600 units).
  - Projects that have not completed **Google OAuth App Verification / YouTube API Audit** are restricted to uploading **private** videos only.
  - Resumable video upload requires streaming bytes from the backend or an authorized Google OAuth client.

## 2. Instagram Graph API (Meta for Developers)
- **Scopes:** `instagram_basic`, `instagram_content_publish`, `instagram_manage_comments`, `instagram_manage_insights`, `pages_show_list`
- **Eligibility & Limitations:**
  - **Personal Instagram accounts are NOT supported** by Meta's Graph API. Only **Instagram Professional (Business or Creator)** accounts linked to a Facebook Page are eligible.
  - Publishing uses a 2-step media container flow (`POST /{ig-user-id}/media` -> `POST /{ig-user-id}/media_publish`) and requires a **publicly reachable HTTPS media URL** (local `content://` device URIs must first be uploaded to cloud object storage).
  - Rate limit: 50 API-published posts per rolling 24-hour window.
  - Live publishing requires **Meta App Review** approval.

## 3. Facebook Pages Graph API
- **Scopes:** `pages_show_list`, `pages_read_engagement`, `pages_manage_posts`, `pages_manage_engagement`
- **Eligibility & Limitations:**
  - Posting to personal Facebook profiles is deprecated by Meta; only **Facebook Pages** where the authorizing user is an Admin/Editor are supported.
  - Scheduled posts require `published=false` and `scheduled_publish_time` between 10 minutes and 30 days in the future.
  - Requires **Meta App Review** and Business Verification for live production access.
