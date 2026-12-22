package com.example.features.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.ChatMessage
import com.example.core.model.ChatRoom
import com.example.core.model.MessageType
import com.example.core.model.PublicProfile
import com.example.core.util.DateFormatUtils
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.Turquoise

private data class RecipientReceiptRow(
    val uid: String,
    val displayName: String,
    val username: String,
    val photoUrl: String?,
    val deliveredText: String?,
    val readText: String?,
    val isRead: Boolean,
    val isDelivered: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatMessageInfoSheet(
    message: ChatMessage,
    room: ChatRoom?,
    currentUid: String,
    myProfile: PublicProfile?,
    directoryProfiles: List<PublicProfile>,
    onOpenProfile: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val recipientUids = (room?.memberUids ?: message.memberUids)
        .filter { it.isNotBlank() && it != message.senderId }
        .distinct()

    val senderSummary = room?.memberSummaries?.get(message.senderId)
    val senderProfile = if (message.senderId == currentUid) {
        myProfile
    } else {
        directoryProfiles.firstOrNull { it.uid == message.senderId }
    }
    val senderName = senderProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: message.senderName.ifBlank { (senderSummary?.get("displayName") as? String) ?: "Kullanıcı" }

    val recipientRows = recipientUids.map { uid ->
        val profile = if (uid == currentUid) myProfile else directoryProfiles.firstOrNull { it.uid == uid }
        val summary = room?.memberSummaries?.get(uid)
        val displayName = profile?.displayName?.takeIf { it.isNotBlank() }
            ?: (summary?.get("displayName") as? String)?.takeIf { it.isNotBlank() }
            ?: "Kullanıcı"
        val username = profile?.username?.takeIf { it.isNotBlank() }
            ?: (summary?.get("username") as? String).orEmpty()
        val photoUrl = profile?.photoUrl?.takeIf { it.isNotBlank() }
            ?: (summary?.get("photoUrl") as? String)

        val readTs = message.readAtBy[uid]
        val isRead = uid in message.readByUids || readTs != null
        val deliveredTs = message.deliveredAtBy[uid] ?: readTs
        val isDelivered = isRead || uid in message.deliveredToUids || deliveredTs != null

        val readText = when {
            readTs != null -> DateFormatUtils.formatFullDateTime(readTs)
            isRead -> "Görüldü"
            else -> null
        }
        val deliveredText = when {
            deliveredTs != null -> DateFormatUtils.formatFullDateTime(deliveredTs)
            isDelivered -> "İletildi"
            else -> null
        }
        RecipientReceiptRow(
            uid = uid,
            displayName = displayName,
            username = username,
            photoUrl = photoUrl,
            deliveredText = deliveredText,
            readText = readText,
            isRead = isRead,
            isDelivered = isDelivered
        )
    }

    val readRows = recipientRows.filter { it.isRead }
    val deliveredOnlyRows = recipientRows.filter { !it.isRead && it.isDelivered }
    val pendingRows = recipientRows.filter { !it.isRead && !it.isDelivered }

    val previewText = when {
        message.deletedForEveryone -> "Bu mesaj silindi"
        message.text.isNotBlank() -> message.text
        message.messageType == MessageType.IMAGE.name -> "📷 Fotoğraf"
        message.messageType == MessageType.VIDEO.name -> "🎥 Video"
        message.messageType == MessageType.AUDIO.name -> "🎤 Sesli mesaj"
        message.messageType == MessageType.FILE.name -> "📎 ${message.mediaName.ifBlank { "Dosya" }}"
        message.messageType == MessageType.POLL.name -> "📊 ${message.pollQuestion}"
        message.messageType == MessageType.LOCATION.name -> "📍 ${message.locationTitle.ifBlank { "Konum" }}"
        message.messageType == MessageType.GIF.name -> "🎞️ GIF"
        message.messageType == MessageType.STATUS_SHARE.name -> "📖 Paylaşılan durum"
        message.messageType == MessageType.STATUS_REPLY.name -> "💬 Durum yanıtı"
        message.messageType == MessageType.POST_SHARE.name -> "🖼️ Paylaşılan gönderi"
        message.messageType == MessageType.PROFILE_SHARE.name -> "👤 Paylaşılan profil"
        message.messageType == MessageType.CALL.name -> "📞 ${message.text.ifBlank { "Sesli arama" }}"
        else -> "Mesaj"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("chat_message_info_sheet")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = PrimaryBlue,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Mesaj Bilgisi",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Gönderen: $senderName",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Gönderildi: ${DateFormatUtils.formatFullDateTime(message.createdAt)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (recipientRows.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Kişisel not sohbeti — gönderildi: ${DateFormatUtils.formatFullDateTime(message.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (readRows.isNotEmpty()) {
                        item {
                            ReceiptSectionHeader(
                                icon = Icons.Rounded.DoneAll,
                                title = "Görüldü (${readRows.size})",
                                tint = Turquoise
                            )
                        }
                        items(readRows, key = { "read_${it.uid}" }) { row ->
                            ReceiptUserCard(
                                row = row,
                                onClick = { onOpenProfile(row.uid) }
                            )
                        }
                    }

                    if (deliveredOnlyRows.isNotEmpty()) {
                        item {
                            ReceiptSectionHeader(
                                icon = Icons.Rounded.DoneAll,
                                title = "İletildi (${deliveredOnlyRows.size})",
                                tint = PrimaryBlue
                            )
                        }
                        items(deliveredOnlyRows, key = { "del_${it.uid}" }) { row ->
                            ReceiptUserCard(
                                row = row,
                                onClick = { onOpenProfile(row.uid) }
                            )
                        }
                    }

                    if (pendingRows.isNotEmpty()) {
                        item {
                            ReceiptSectionHeader(
                                icon = Icons.Rounded.Schedule,
                                title = "Bekleniyor (${pendingRows.size})",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(pendingRows, key = { "pend_${it.uid}" }) { row ->
                            ReceiptUserCard(
                                row = row,
                                onClick = { onOpenProfile(row.uid) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ReceiptSectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = tint
        )
    }
}

@Composable
private fun ReceiptUserCard(
    row: RecipientReceiptRow,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                photoUrl = row.photoUrl,
                displayName = row.displayName,
                size = 38.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = row.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (row.username.isNotBlank()) {
                        VerifiedAccountBadge(username = row.username, iconSize = 14.dp)
                    }
                }
                if (row.readText != null) {
                    Text(
                        text = "Görüldü: ${row.readText}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Turquoise,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (row.deliveredText != null) {
                    Text(
                        text = "İletildi: ${row.deliveredText}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (!row.isDelivered && !row.isRead) {
                    Text(
                        text = "Henüz iletilmedi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = if (row.isRead || row.isDelivered) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                contentDescription = null,
                tint = when {
                    row.isRead -> Turquoise
                    row.isDelivered -> PrimaryBlue
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
