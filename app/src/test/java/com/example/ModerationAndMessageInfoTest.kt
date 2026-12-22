package com.example

import com.example.core.model.Channel
import com.example.core.model.OFFICIAL_IMACHAT_CHANNEL_ID
import com.example.core.model.StatusStory
import com.example.core.model.UserModerationRecord
import com.example.core.model.isModerationRestricted
import com.example.core.model.isOfficialImaChatChannel
import com.example.core.util.DateFormatUtils
import com.example.features.admin.isUserModerationActive
import com.example.features.status.StatusRepository
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class ModerationAndMessageInfoTest {

    @Test
    fun `user moderation active handles unlimited, timed, expired, and deleted records`() {
        val nowMs = 1_750_000_000_000L

        assertFalse(isUserModerationActive(null, nowMs))
        assertFalse(
            isUserModerationActive(
                UserModerationRecord(uid = "u1", status = "ACTIVE"),
                nowMs
            )
        )
        assertTrue(
            isUserModerationActive(
                UserModerationRecord(
                    uid = "u1",
                    status = "SUSPENDED",
                    durationLabel = "Sınırsız",
                    suspendedUntil = null
                ),
                nowMs
            )
        )
        assertTrue(
            isUserModerationActive(
                UserModerationRecord(
                    uid = "u1",
                    status = "SUSPENDED",
                    durationLabel = "1 Gün",
                    suspendedUntil = Timestamp(Date(nowMs + 60_000L))
                ),
                nowMs
            )
        )
        assertFalse(
            isUserModerationActive(
                UserModerationRecord(
                    uid = "u1",
                    status = "SUSPENDED",
                    durationLabel = "1 Gün",
                    suspendedUntil = Timestamp(Date(nowMs - 60_000L))
                ),
                nowMs
            )
        )
        assertTrue(
            isUserModerationActive(
                UserModerationRecord(
                    uid = "u1",
                    status = "DELETED",
                    durationLabel = "Kalıcı Silme"
                ),
                nowMs
            )
        )
    }

    @Test
    fun `channel moderation restricted handles active, closed, unlimited, timed, and expired`() {
        val nowMs = 1_750_000_000_000L

        assertFalse(Channel(id = "c1", moderationStatus = "ACTIVE").isModerationRestricted(nowMs))
        assertTrue(Channel(id = "c1", moderationStatus = "CLOSED").isModerationRestricted(nowMs))
        assertTrue(
            Channel(
                id = "c1",
                moderationStatus = "SUSPENDED",
                moderationDurationLabel = "Sınırsız",
                moderatedUntil = null
            ).isModerationRestricted(nowMs)
        )
        assertTrue(
            Channel(
                id = "c1",
                moderationStatus = "SUSPENDED",
                moderationDurationLabel = "3 Gün",
                moderatedUntil = Timestamp(Date(nowMs + 120_000L))
            ).isModerationRestricted(nowMs)
        )
        assertFalse(
            Channel(
                id = "c1",
                moderationStatus = "SUSPENDED",
                moderationDurationLabel = "3 Gün",
                moderatedUntil = Timestamp(Date(nowMs - 120_000L))
            ).isModerationRestricted(nowMs)
        )
    }

    @Test
    fun `status expires strictly after 24 hours`() {
        val createdAtMs = 1_750_000_000_000L
        val ttl = StatusRepository.STATUS_TTL_MS
        val storyWithExpires = StatusStory(
            id = "s1",
            createdAt = Timestamp(Date(createdAtMs)),
            expiresAt = Timestamp(Date(createdAtMs + ttl))
        )
        assertFalse(StatusRepository.isStatusExpired(storyWithExpires, createdAtMs + ttl - 1_000L))
        assertTrue(StatusRepository.isStatusExpired(storyWithExpires, createdAtMs + ttl))
        assertTrue(StatusRepository.isStatusExpired(storyWithExpires, createdAtMs + ttl + 60_000L))

        val legacyStory = StatusStory(
            id = "s2",
            createdAt = Timestamp(Date(createdAtMs)),
            expiresAt = null
        )
        assertFalse(StatusRepository.isStatusExpired(legacyStory, createdAtMs + ttl - 500L))
        assertTrue(StatusRepository.isStatusExpired(legacyStory, createdAtMs + ttl))
    }

    @Test
    fun `formatFullDateTime handles null and valid timestamps`() {
        assertEquals("Henüz kaydedilmedi", DateFormatUtils.formatFullDateTime(null))
        val formattedToday = DateFormatUtils.formatFullDateTime(Timestamp(Date()))
        assertTrue(formattedToday.startsWith("Bugün, "))
    }

    @Test
    fun `official ImaChat channel identifier matches strictly`() {
        assertTrue(Channel(id = OFFICIAL_IMACHAT_CHANNEL_ID).isOfficialImaChatChannel())
        assertFalse(Channel(id = "other_channel").isOfficialImaChatChannel())
    }
}
