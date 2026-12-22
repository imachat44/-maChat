package com.example.features.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import com.example.core.model.ChatMessage
import com.example.core.model.MessageType

fun extractCopyableMessageText(message: ChatMessage): String {
    if (message.deletedForEveryone) return ""
    val primary = message.text.trim()
    if (primary.isNotEmpty()) return primary

    return when (message.messageType) {
        MessageType.POLL.name -> {
            val q = message.pollQuestion.trim()
            val opts = message.pollOptions.mapIndexedNotNull { idx, opt ->
                opt.trim().takeIf { it.isNotEmpty() }?.let { "${idx + 1}. $it" }
            }
            listOfNotNull(q.takeIf { it.isNotEmpty() }, opts.takeIf { it.isNotEmpty() }?.joinToString("\n"))
                .joinToString("\n")
        }
        MessageType.LOCATION.name -> {
            listOf(message.locationTitle.trim(), message.locationAddress.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" - ")
        }
        MessageType.POST_SHARE.name -> {
            listOf(message.sharedPostTitle.trim(), message.sharedPostDescription.trim())
                .filter { it.isNotEmpty() }
                .joinToString("\n")
        }
        MessageType.PROFILE_SHARE.name -> {
            val handle = message.sharedProfileUsername.trim().takeIf { it.isNotEmpty() }?.let { "@$it" }.orEmpty()
            listOf(message.sharedProfileDisplayName.trim(), handle, message.sharedProfileBio.trim())
                .filter { it.isNotEmpty() }
                .joinToString("\n")
        }
        MessageType.FILE.name -> message.mediaName.trim()
        else -> ""
    }
}

fun buildMultiMessageCopyText(messages: List<ChatMessage>): String {
    val entries = messages.mapNotNull { msg ->
        val body = extractCopyableMessageText(msg)
        if (body.isBlank()) null else msg to body
    }
    if (entries.isEmpty()) return ""
    if (entries.size == 1) return entries.first().second
    return entries.joinToString("\n") { (msg, body) ->
        val sender = msg.senderName.trim()
        if (sender.isNotEmpty()) "$sender: $body" else body
    }
}

fun copyTextToClipboard(
    context: Context,
    text: String,
    toastMessage: String = "Mesaj kopyalandı"
): Boolean {
    val clean = text.trim()
    if (clean.isEmpty()) return false
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return false
    clipboard.setPrimaryClip(ClipData.newPlainText("İmaChat", clean))
    Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    return true
}
