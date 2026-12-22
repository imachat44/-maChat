package com.example

import com.example.core.model.ChatRoom
import com.example.core.model.ChatType
import com.example.core.model.PublicProfile
import com.example.core.util.ImaChatNotificationHelper
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class IncomingChatNotificationTest {

    private val me = "user_me"
    private val sender = PublicProfile(
        uid = "user_ali",
        username = "ali",
        usernameLower = "ali",
        displayName = "Ali Yılmaz"
    )
    private val sessionStartMs = 1_700_000_000_000L

    private fun directRoom(
        lastMessageText: String = "Selam, nasılsın?",
        senderId: String = sender.uid,
        unread: Long = 1L,
        mutedBy: List<String> = emptyList(),
        msgTimeMs: Long = sessionStartMs + 5_000L
    ) = ChatRoom(
        id = "dm_user_ali_user_me",
        chatType = ChatType.DIRECT.name,
        memberUids = listOf(me, sender.uid),
        mutedByUids = mutedBy,
        unreadCounts = mapOf(me to unread),
        lastMessageText = lastMessageText,
        lastMessageSenderId = senderId,
        lastMessageAt = Timestamp(Date(msgTimeMs))
    )

    @Test
    fun `notifies with sender and message when not in that chat screen and not muted`() {
        val result = ImaChatNotificationHelper.evaluateIncomingChatNotification(
            currentUid = me,
            room = directRoom(),
            directoryProfiles = listOf(sender),
            blockedUids = emptySet(),
            activeOpenChatId = null,
            isAppInForeground = true,
            sessionStartMs = sessionStartMs
        )

        assertNotNull(result)
        assertEquals("Ali Yılmaz", result?.title)
        assertEquals("Selam, nasılsın?", result?.body)
    }

    @Test
    fun `notifies when user is viewing a different chat screen`() {
        val result = ImaChatNotificationHelper.evaluateIncomingChatNotification(
            currentUid = me,
            room = directRoom(),
            directoryProfiles = listOf(sender),
            blockedUids = emptySet(),
            activeOpenChatId = "dm_other_chat",
            isAppInForeground = true,
            sessionStartMs = sessionStartMs
        )

        assertNotNull(result)
        assertEquals("Ali Yılmaz", result?.title)
    }

    @Test
    fun `notifies when user is in that chat screen but app is in background`() {
        val result = ImaChatNotificationHelper.evaluateIncomingChatNotification(
            currentUid = me,
            room = directRoom(),
            directoryProfiles = listOf(sender),
            blockedUids = emptySet(),
            activeOpenChatId = "dm_user_ali_user_me",
            isAppInForeground = false,
            sessionStartMs = sessionStartMs
        )

        assertNotNull(result)
        assertEquals("Ali Yılmaz", result?.title)
    }

    @Test
    fun `suppresses notification when user is actively viewing that chat in foreground`() {
        val result = ImaChatNotificationHelper.evaluateIncomingChatNotification(
            currentUid = me,
            room = directRoom(),
            directoryProfiles = listOf(sender),
            blockedUids = emptySet(),
            activeOpenChatId = "dm_user_ali_user_me",
            isAppInForeground = true,
            sessionStartMs = sessionStartMs
        )

        assertNull(result)
    }

    @Test
    fun `suppresses notification when chat or user is muted`() {
        val result = ImaChatNotificationHelper.evaluateIncomingChatNotification(
            currentUid = me,
            room = directRoom(mutedBy = listOf(me)),
            directoryProfiles = listOf(sender),
            blockedUids = emptySet(),
            activeOpenChatId = null,
            isAppInForeground = false,
            sessionStartMs = sessionStartMs
        )

        assertNull(result)
    }

    @Test
    fun `suppresses historical message on initial sync and own messages`() {
        val historical = ImaChatNotificationHelper.evaluateIncomingChatNotification(
            currentUid = me,
            room = directRoom(msgTimeMs = sessionStartMs - 120_000L),
            directoryProfiles = listOf(sender),
            blockedUids = emptySet(),
            activeOpenChatId = null,
            isAppInForeground = true,
            sessionStartMs = sessionStartMs
        )
        assertNull(historical)

        val ownMessage = ImaChatNotificationHelper.evaluateIncomingChatNotification(
            currentUid = me,
            room = directRoom(senderId = me, unread = 0L),
            directoryProfiles = listOf(sender),
            blockedUids = emptySet(),
            activeOpenChatId = null,
            isAppInForeground = false,
            sessionStartMs = sessionStartMs
        )
        assertNull(ownMessage)
    }

    @Test
    fun `group chat formats group title with sender name and message`() {
        val groupRoom = ChatRoom(
            id = "grp_1",
            chatType = ChatType.GROUP.name,
            groupName = "Ekip Sohbeti",
            memberUids = listOf(me, sender.uid),
            unreadCounts = mapOf(me to 2L),
            lastMessageText = "Toplantı 14:00'te",
            lastMessageSenderId = sender.uid,
            lastMessageAt = Timestamp(Date(sessionStartMs + 8_000L))
        )

        val result = ImaChatNotificationHelper.evaluateIncomingChatNotification(
            currentUid = me,
            room = groupRoom,
            directoryProfiles = listOf(sender),
            blockedUids = emptySet(),
            activeOpenChatId = null,
            isAppInForeground = false,
            sessionStartMs = sessionStartMs
        )

        assertNotNull(result)
        assertEquals("Ekip Sohbeti", result?.title)
        assertEquals("Ali Yılmaz: Toplantı 14:00'te", result?.body)
    }
}
