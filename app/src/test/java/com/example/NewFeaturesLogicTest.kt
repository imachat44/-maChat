package com.example

import com.example.core.model.ChatMessage
import com.example.core.model.ChatRoom
import com.example.core.model.ChatType
import com.example.core.model.DELETED_MESSAGE_PLACEHOLDER
import com.example.core.model.MessageType
import com.example.core.model.NotificationItem
import com.example.core.model.NotificationType
import com.example.core.model.UserSettings
import com.example.core.model.effectiveLastMessageText
import com.example.core.util.ImaChatNotificationHelper
import com.example.core.util.PostShareLinkUtils
import com.example.features.auth.AccountClosureLifecycle
import com.example.features.auth.ClosedAccountStatus
import com.example.features.auth.MultiAccountCodec
import com.example.features.auth.MultiAccountManager
import com.example.features.auth.SavedAccountEntry
import com.example.features.chat.ChatLinkUtils
import com.example.features.chat.ChatMediaControlsHelper
import com.example.features.chat.ChatPreviewHelper
import com.example.features.chat.buildMultiMessageCopyText
import com.example.features.chat.extractCopyableMessageText
import com.example.features.chat.resolveForwardedFromLabel
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class NewFeaturesLogicTest {

    @Test
    fun extractCopyableMessageText_returnsTextAndIgnoresDeleted() {
        val textMsg = ChatMessage(
            id = "m1",
            messageType = MessageType.TEXT.name,
            text = "  Merhaba nasılsın?  "
        )
        assertEquals("Merhaba nasılsın?", extractCopyableMessageText(textMsg))

        val deletedMsg = textMsg.copy(deletedForEveryone = true)
        assertEquals("", extractCopyableMessageText(deletedMsg))
    }

    @Test
    fun extractCopyableMessageText_handlesPollLocationSharedPostAndFile() {
        val pollMsg = ChatMessage(
            id = "m2",
            messageType = MessageType.POLL.name,
            pollQuestion = "Akşam buluşalım mı?",
            pollOptions = listOf("Evet", "Yarın")
        )
        assertEquals(
            "Akşam buluşalım mı?\n1. Evet\n2. Yarın",
            extractCopyableMessageText(pollMsg)
        )

        val locationMsg = ChatMessage(
            id = "m3",
            messageType = MessageType.LOCATION.name,
            locationTitle = "Kadıköy İskele",
            locationAddress = "İstanbul"
        )
        assertEquals("Kadıköy İskele - İstanbul", extractCopyableMessageText(locationMsg))

        val postShareMsg = ChatMessage(
            id = "m4",
            messageType = MessageType.POST_SHARE.name,
            sharedPostTitle = "Yeni Gönderi",
            sharedPostDescription = "Harika bir gün"
        )
        assertEquals("Yeni Gönderi\nHarika bir gün", extractCopyableMessageText(postShareMsg))

        val fileMsg = ChatMessage(
            id = "m5",
            messageType = MessageType.FILE.name,
            mediaName = "rapor.pdf"
        )
        assertEquals("rapor.pdf", extractCopyableMessageText(fileMsg))
    }

    @Test
    fun buildMultiMessageCopyText_formatsMultipleMessagesWithSenders() {
        val m1 = ChatMessage(id = "1", senderName = "Ali", text = "Selam")
        val m2 = ChatMessage(id = "2", senderName = "Ayşe", text = "Selam Ali!", deletedForEveryone = true)
        val m3 = ChatMessage(id = "3", senderName = "Ayşe", text = "Nasılsın?")

        assertEquals("Selam", buildMultiMessageCopyText(listOf(m1)))
        assertEquals(
            "Ali: Selam\nAyşe: Nasılsın?",
            buildMultiMessageCopyText(listOf(m1, m2, m3))
        )
    }

    @Test
    fun evaluateIncomingUserNotification_respectsPreferencesAndSuppressesDuplicateOrSelf() {
        val followReq = NotificationItem(
            id = "n1",
            recipientUid = "u1",
            actorUid = "u2",
            actorDisplayName = "Ahmet",
            type = NotificationType.FOLLOW_REQUEST.name,
            title = "Takip İsteği",
            body = "Ahmet seni takip etmek istiyor.",
            read = false
        )
        val defaultSettings = UserSettings(uid = "u1")

        val allowed = ImaChatNotificationHelper.evaluateIncomingUserNotification(
            currentUid = "u1",
            item = followReq,
            blockedUids = emptySet(),
            settings = defaultSettings,
            isViewingNotifications = false,
            isAppInForeground = false
        )
        assertNotNull(allowed)
        assertEquals("Takip İsteği", allowed?.title)

        val suppressedWhenDisabled = ImaChatNotificationHelper.evaluateIncomingUserNotification(
            currentUid = "u1",
            item = followReq,
            blockedUids = emptySet(),
            settings = defaultSettings.copy(followRequestNotifications = false),
            isViewingNotifications = false,
            isAppInForeground = false
        )
        assertNull(suppressedWhenDisabled)

        val suppressedWhenBlocked = ImaChatNotificationHelper.evaluateIncomingUserNotification(
            currentUid = "u1",
            item = followReq,
            blockedUids = setOf("u2"),
            settings = defaultSettings,
            isViewingNotifications = false,
            isAppInForeground = false
        )
        assertNull(suppressedWhenBlocked)

        val suppressedWhenViewingScreen = ImaChatNotificationHelper.evaluateIncomingUserNotification(
            currentUid = "u1",
            item = followReq,
            blockedUids = emptySet(),
            settings = defaultSettings,
            isViewingNotifications = true,
            isAppInForeground = true
        )
        assertNull(suppressedWhenViewingScreen)

        val suppressedWhenMessageType = ImaChatNotificationHelper.evaluateIncomingUserNotification(
            currentUid = "u1",
            item = followReq.copy(type = NotificationType.MESSAGE.name),
            blockedUids = emptySet(),
            settings = defaultSettings,
            isViewingNotifications = false,
            isAppInForeground = false
        )
        assertNull(suppressedWhenMessageType)
    }

    @Test
    fun multiAccountCodec_roundTripsSpecialCharactersAndDeduplicatesByUid() {
        val entries = listOf(
            SavedAccountEntry(
                uid = "uid_1",
                username = "ali.yilmaz",
                displayName = "Ali | Yılmaz\\nTest",
                email = "ali@imachat.app",
                photoUrl = "https://example.com/a.jpg?x=1|2",
                lastActiveAtMs = 1_000L,
                hasSavedCredential = true
            ),
            SavedAccountEntry(
                uid = "uid_2",
                username = "ayse",
                displayName = "Ayşe",
                email = "ayse@imachat.app",
                photoUrl = "",
                lastActiveAtMs = 2_000L,
                hasSavedCredential = false
            ),
            SavedAccountEntry(
                uid = "uid_1",
                username = "ali.yilmaz",
                displayName = "Ali Güncel",
                email = "ali@imachat.app",
                photoUrl = "",
                lastActiveAtMs = 3_000L,
                hasSavedCredential = true
            )
        )

        val encoded = MultiAccountCodec.encodeAccounts(entries)
        val decoded = MultiAccountCodec.decodeAccounts(encoded)

        assertEquals(2, decoded.size)
        assertEquals("uid_1", decoded[0].uid)
        assertEquals("Ali Güncel", decoded[0].displayName)
        assertTrue(decoded[0].hasSavedCredential)
        assertEquals("uid_2", decoded[1].uid)

        val specialRoundTrip = MultiAccountCodec.decodeAccounts(
            MultiAccountCodec.encodeAccounts(listOf(entries[0]))
        )
        assertEquals("Ali | Yılmaz\\nTest", specialRoundTrip.first().displayName)
        assertEquals("https://example.com/a.jpg?x=1|2", specialRoundTrip.first().photoUrl)
    }

    @Test
    fun multiAccountCodec_enforcesMaxThreeProfilesLimit() {
        val three = listOf("u1", "u2", "u3").mapIndexed { idx, id ->
            SavedAccountEntry(
                uid = id,
                username = "user$idx",
                displayName = "User $idx",
                email = "user$idx@imachat.app",
                lastActiveAtMs = (idx + 1) * 1000L
            )
        }
        val four = three + SavedAccountEntry(
            uid = "u4",
            username = "user3",
            displayName = "User 3",
            email = "user3@imachat.app",
            lastActiveAtMs = 4000L
        )

        assertEquals(3, MultiAccountManager.MAX_SAVED_ACCOUNTS)
        assertEquals(3, MultiAccountCodec.decodeAccounts(MultiAccountCodec.encodeAccounts(four)).size)
        assertTrue(MultiAccountCodec.canAddAccount(three.take(2), candidateUid = "u3"))
        assertTrue(MultiAccountCodec.canAddAccount(three, candidateUid = "u2"))
        assertFalse(MultiAccountCodec.canAddAccount(three, candidateUid = "u4"))
        assertFalse(MultiAccountCodec.canAddAccount(three, candidateUid = null))
    }

    @Test
    fun chatPreviewHelper_completelyHidesDeletedMessagesAndComputesPerUserFallback() {
        val m1 = ChatMessage(
            id = "m1",
            senderId = "u1",
            text = "İlk mesaj",
            createdAt = Timestamp(Date(1_000L))
        )
        val m2 = ChatMessage(
            id = "m2",
            senderId = "u2",
            text = "Son mesaj",
            deletedForUids = listOf("u1"),
            createdAt = Timestamp(Date(2_000L))
        )
        val room = ChatRoom(
            id = "c1",
            chatType = ChatType.DIRECT.name,
            memberUids = listOf("u1", "u2"),
            lastMessageText = DELETED_MESSAGE_PLACEHOLDER
        )

        assertEquals("", room.effectiveLastMessageText("u1"))
        assertEquals("", ChatPreviewHelper.formatMessagePreview(m1.copy(deletedForEveryone = true)))
        assertEquals("", ChatPreviewHelper.formatMessagePreview(m1.copy(text = DELETED_MESSAGE_PLACEHOLDER)))

        val computed = ChatPreviewHelper.recomputePreviews(room, listOf(m1, m2))
        assertEquals("Son mesaj", computed.lastMessageText)
        assertEquals("İlk mesaj", computed.perUserLastMessageText["u1"])
        assertNull(computed.perUserLastMessageText["u2"])

        val allDeleted = ChatPreviewHelper.recomputePreviews(
            room,
            listOf(m1.copy(deletedForEveryone = true), m2.copy(deletedForEveryone = true))
        )
        assertEquals("", allDeleted.lastMessageText)
        assertTrue(allDeleted.perUserLastMessageText.isEmpty())

        val roomWithPerUser = room.copy(
            lastMessageText = computed.lastMessageText,
            perUserLastMessageText = computed.perUserLastMessageText
        )
        assertEquals("İlk mesaj", roomWithPerUser.effectiveLastMessageText("u1"))
        assertEquals("Son mesaj", roomWithPerUser.effectiveLastMessageText("u2"))
    }

    @Test
    fun accountClosureLifecycle_evaluates30DayWindowAndExpiry() {
        val now = 1_700_000_000_000L
        val thirtyDaysLater = AccountClosureLifecycle.computeScheduledDeletionMs(now)

        val fresh = AccountClosureLifecycle.evaluate(
            closedAtMs = now,
            scheduledDeletionAtMs = thirtyDaysLater,
            nowMs = now + 1_000L
        )
        assertEquals(ClosedAccountStatus.WITHIN_GRACE_PERIOD, fresh.status)
        assertEquals(30, fresh.remainingDays)

        val lastDay = AccountClosureLifecycle.evaluate(
            closedAtMs = now,
            scheduledDeletionAtMs = thirtyDaysLater,
            nowMs = thirtyDaysLater - (2L * 60L * 60L * 1000L)
        )
        assertEquals(ClosedAccountStatus.WITHIN_GRACE_PERIOD, lastDay.status)
        assertEquals(1, lastDay.remainingDays)

        val expiredExact = AccountClosureLifecycle.evaluate(
            closedAtMs = now,
            scheduledDeletionAtMs = thirtyDaysLater,
            nowMs = thirtyDaysLater
        )
        assertEquals(ClosedAccountStatus.EXPIRED, expiredExact.status)
        assertEquals(0, expiredExact.remainingDays)

        val fallbackNull = AccountClosureLifecycle.evaluate(
            closedAtMs = null,
            scheduledDeletionAtMs = null,
            nowMs = now
        )
        assertEquals(ClosedAccountStatus.WITHIN_GRACE_PERIOD, fallbackNull.status)
        assertEquals(30, fallbackNull.remainingDays)
    }

    @Test
    fun resolveForwardedFromLabel_alwaysProducesNonBlankForwardedTag() {
        assertEquals(
            "Ayşe",
            resolveForwardedFromLabel(ChatMessage(id = "f1", senderName = "Ayşe", forwardedFrom = ""))
        )
        assertEquals(
            "Ali",
            resolveForwardedFromLabel(ChatMessage(id = "f2", senderName = "Ayşe", forwardedFrom = "Ali"))
        )
        assertEquals(
            "Kullanıcı",
            resolveForwardedFromLabel(ChatMessage(id = "f3", senderName = " ", forwardedFrom = ""))
        )
    }

    @Test
    fun chatMediaControlsHelper_clampsManualZoomPanAndVideoSeekSpeed() {
        val (zoomedScale, panX, panY) = ChatMediaControlsHelper.applyManualPhotoTransform(
            currentScale = 2f,
            currentOffsetX = 10f,
            currentOffsetY = -5f,
            zoomChange = 4f,
            panX = 25f,
            panY = 15f
        )
        assertEquals(ChatMediaControlsHelper.MAX_PHOTO_SCALE, zoomedScale, 0.001f)
        assertEquals(35f, panX, 0.001f)
        assertEquals(10f, panY, 0.001f)

        val (resetScale, resetX, resetY) = ChatMediaControlsHelper.applyManualPhotoTransform(
            currentScale = 1.2f,
            currentOffsetX = 50f,
            currentOffsetY = 30f,
            zoomChange = 0.5f,
            panX = 10f,
            panY = 10f
        )
        assertEquals(1f, resetScale, 0.001f)
        assertEquals(0f, resetX, 0.001f)
        assertEquals(0f, resetY, 0.001f)

        assertEquals(15_000L, ChatMediaControlsHelper.seekByDelta(5_000L, 10_000L, 60_000L))
        assertEquals(0L, ChatMediaControlsHelper.seekByDelta(5_000L, -10_000L, 60_000L))
        assertEquals(60_000L, ChatMediaControlsHelper.seekByDelta(55_000L, 10_000L, 60_000L))
        assertEquals("1.5x", ChatMediaControlsHelper.formatSpeedLabel(1.5f))
        assertTrue(ChatMediaControlsHelper.VIDEO_SPEED_OPTIONS.containsAll(listOf(0.5f, 1.0f, 1.5f, 2.0f)))
    }

    @Test
    fun postShareLinkUtils_buildsAndExtractsPostLinks() {
        assertEquals("https://imachat.app/post/post_123-abc", PostShareLinkUtils.buildPostUrl("post_123-abc"))
        assertEquals("imachat://post/post_123-abc", PostShareLinkUtils.buildDeepLinkUrl("post_123-abc"))
        assertEquals("", PostShareLinkUtils.buildPostUrl("invalid id with spaces"))
        assertEquals("post_123-abc", PostShareLinkUtils.extractPostId("https://imachat.app/post/post_123-abc"))
        assertEquals("post_123-abc", PostShareLinkUtils.extractPostId("imachat://post/post_123-abc?ref=share"))
        assertNull(PostShareLinkUtils.extractPostId("https://imachat.app/join/AbCdEf12"))
        assertNull(PostShareLinkUtils.extractPostId("düz yazı gönderi açıklaması"))
    }

    @Test
    fun chatLinkUtils_detectsAndNormalizesWebLinks() {
        val sample = "Bak: https://example.com/haber?id=5, ayrıca www.google.com! (http://test.org/a)"
        val links = ChatLinkUtils.findLinks(sample)
        assertEquals(3, links.size)
        assertEquals("https://example.com/haber?id=5", links[0].normalizedUrl)
        assertEquals("https://www.google.com", links[1].normalizedUrl)
        assertEquals("http://test.org/a", links[2].normalizedUrl)
        assertNull(ChatLinkUtils.normalizeWebUrl("javascript:alert(1)"))
        assertNull(ChatLinkUtils.normalizeWebUrl("file:///etc/passwd"))
        assertTrue(ChatLinkUtils.findLinks("Burada bağlantı yok").isEmpty())
    }
}
