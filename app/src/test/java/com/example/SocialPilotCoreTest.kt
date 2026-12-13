package com.example

import com.example.data.model.OfficialPlatformSpecs
import com.example.data.model.PostStatus
import com.example.data.model.SocialPlatform
import com.example.data.model.TeamRole
import com.example.data.model.safeEnum
import com.example.data.remote.BackendSyncClient
import com.example.ui.screens.formatCompactNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialPilotCoreTest {

    @Test
    fun `backend client enforces https urls`() {
        val client = BackendSyncClient()
        assertFalse(client.isValidHttpsUrl(""))
        assertFalse(client.isValidHttpsUrl("http://insecure.example.com"))
        assertTrue(client.isValidHttpsUrl("https://api.socialpilot.example.com"))
    }

    @Test
    fun `official platform specs cover YouTube Instagram and Facebook`() {
        SocialPlatform.entries.forEach { platform ->
            val spec = OfficialPlatformSpecs.specs[platform]
            requireNotNull(spec) { "Missing spec for $platform" }
            assertTrue(spec.requiredScopes.isNotEmpty())
            assertTrue(spec.eligibilityRequirements.isNotEmpty())
            assertTrue(spec.appReviewAndQuotaNotes.isNotBlank())
        }
    }

    @Test
    fun `safeEnum falls back cleanly on unknown values`() {
        assertEquals(PostStatus.DRAFT, safeEnum("UNKNOWN_STATUS", PostStatus.DRAFT))
        assertEquals(PostStatus.SCHEDULED, safeEnum("scheduled", PostStatus.DRAFT))
        assertEquals(TeamRole.APPROVER, safeEnum("APPROVER", TeamRole.VIEWER))
    }

    @Test
    fun `compact number formatter handles K and M bounds`() {
        assertEquals("850", formatCompactNumber(850))
        assertEquals("2.5K", formatCompactNumber(2500))
        assertEquals("1.2M", formatCompactNumber(1_200_000))
    }
}
