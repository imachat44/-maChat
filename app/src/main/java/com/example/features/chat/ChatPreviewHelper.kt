package com.example.features.chat

import com.example.core.model.ChatMessage
import com.example.core.model.ChatRoom
import com.example.core.model.ChatType
import com.example.core.model.DELETED_MESSAGE_PLACEHOLDER
import com.example.core.model.MessageType
import com.example.core.model.safeEnum
import com.google.firebase.Timestamp

data class ComputedChatPreview(
    val lastMessageText: String,
    val lastMessageType: String,
    val lastMessageSenderId: String,
    val lastMessageAt: Timestamp?,
    val perUserLastMessageText: Map<String, String>
)

object ChatPreviewHelper {

    fun formatMessagePreview(msg: ChatMessage): String {
        if (msg.deletedForEveryone) return ""
        val type = safeEnum(msg.messageType, MessageType.TEXT)
        val preview = when (type) {
            MessageType.TEXT -> msg.text.trim()
            MessageType.IMAGE -> "📷 Fotoğraf"
            MessageType.VIDEO -> "🎥 Video"
            MessageType.AUDIO -> "🎤 Sesli mesaj"
            MessageType.FILE -> "📎 ${msg.mediaName.ifBlank { "Dosya" }}"
            MessageType.POLL -> "📊 Anket: ${msg.pollQuestion}"
            MessageType.LOCATION -> if (msg.locationLive) "📍 Canlı konum" else "📍 ${msg.locationTitle.ifBlank { "Konum" }}"
            MessageType.GIF -> "🎞️ GIF"
            MessageType.STATUS_SHARE -> "📖 ${msg.text.trim().ifBlank { "Durum paylaşıldı" }}"
            MessageType.STATUS_REPLY -> "💬 Duruma yanıt: ${msg.text.trim()}"
            MessageType.POST_SHARE -> "🖼️ ${msg.text.trim().ifBlank { msg.sharedPostTitle.ifBlank { "Gönderi paylaşıldı" } }}"
            MessageType.PROFILE_SHARE -> "👤 ${msg.text.trim().ifBlank { msg.sharedProfileDisplayName.ifBlank { if (msg.sharedProfileUsername.isNotBlank()) "@${msg.sharedProfileUsername}" else "Profil paylaşıldı" } }}"
            MessageType.CALL -> "📞 ${msg.text.trim().ifBlank { "Sesli arama" }}"
        }.take(450)
        return if (preview.trim() == DELETED_MESSAGE_PLACEHOLDER) "" else preview
    }

    fun recomputePreviews(
        chatRoom: ChatRoom,
        messages: List<ChatMessage>
    ): ComputedChatPreview {
        val sortedDesc = messages.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
        val newestGlobal = sortedDesc.firstOrNull { !it.deletedForEveryone }
        val globalText = newestGlobal?.let { formatMessagePreview(it) }
            ?: if (chatRoom.chatType == ChatType.GROUP.name && messages.isEmpty()) chatRoom.lastMessageText else ""
        val globalType = newestGlobal?.messageType ?: MessageType.TEXT.name
        val globalSender = newestGlobal?.senderId ?: ""
        val globalAt = newestGlobal?.createdAt

        val perUserMap = mutableMapOf<String, String>()
        chatRoom.memberUids.forEach { memberUid ->
            val newestForMember = sortedDesc.firstOrNull {
                !it.deletedForEveryone && memberUid !in it.deletedForUids
            }
            val memberPreview = newestForMember?.let { formatMessagePreview(it) } ?: ""
            if (memberPreview != globalText) {
                perUserMap[memberUid] = memberPreview
            }
        }

        return ComputedChatPreview(
            lastMessageText = globalText,
            lastMessageType = globalType,
            lastMessageSenderId = globalSender,
            lastMessageAt = globalAt,
            perUserLastMessageText = perUserMap
        )
    }
}
