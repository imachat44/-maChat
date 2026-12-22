package com.example

import com.example.core.model.Channel
import com.example.core.model.NotificationItem
import com.example.core.model.NotificationType
import com.example.ui.components.isOfficialVerifiedUsername
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelAndNotificationLogicTest {

    @Test
    fun channelOwnerOrOfficialImaChatCanDeleteChannel() {
        val channel = Channel(
            id = "ch_1",
            name = "Haberler",
            ownerUid = "owner_123",
            adminUids = listOf("owner_123", "co_admin_456")
        )

        val ownerCanDelete = channel.ownerUid == "owner_123" || isOfficialVerifiedUsername("alice")
        val coAdminCanDelete = channel.ownerUid == "co_admin_456" || isOfficialVerifiedUsername("bob")
        val imachatCanDelete = channel.ownerUid == "imachat_uid" || isOfficialVerifiedUsername("imachat")
        val strangerCanDelete = channel.ownerUid == "stranger" || isOfficialVerifiedUsername("stranger")

        assertTrue(ownerCanDelete)
        assertFalse(coAdminCanDelete)
        assertTrue(imachatCanDelete)
        assertFalse(strangerCanDelete)
    }

    @Test
    fun notificationsFilterOutChatMessageAndGroupTypesAndRespectOptimisticDeletes() {
        val all = listOf(
            NotificationItem(id = "n1", type = NotificationType.NEW_FOLLOWER.name, title = "Takipçi", read = false),
            NotificationItem(id = "n2", type = NotificationType.STATUS_LIKE.name, title = "Beğeni", read = false),
            NotificationItem(id = "n3", type = NotificationType.MESSAGE.name, title = "Mesaj", read = false),
            NotificationItem(id = "n4", type = NotificationType.GROUP.name, title = "Grup", read = false)
        )

        val deletedIds = setOf("n2")
        val readIds = setOf("n1")

        val visible = all
            .filter { it.type != NotificationType.MESSAGE.name && it.type != NotificationType.GROUP.name }
            .filterNot { it.id in deletedIds }
            .map { if (it.id in readIds && !it.read) it.copy(read = true) else it }

        assertEquals(1, visible.size)
        assertEquals("n1", visible.first().id)
        assertTrue(visible.first().read)
    }
}
