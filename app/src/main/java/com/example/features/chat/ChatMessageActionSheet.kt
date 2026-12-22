package com.example.features.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AddReaction
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.AppStrings
import com.example.core.model.ChatMessage
import com.example.core.model.MessageType
import com.example.core.util.DateFormatUtils
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.imeAwareDialogProperties
import com.example.ui.components.imeAwareModalSheetProperties
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.Turquoise

private data class MessageQuickActionItem(
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val containerColor: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatMessageActionSheet(
    message: ChatMessage,
    currentUid: String,
    isLeftGroupMember: Boolean,
    canSendMessages: Boolean,
    copyableText: String,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onOpenInfo: () -> Unit,
    onForward: () -> Unit,
    onOpenFile: () -> Unit,
    onCopy: () -> Unit,
    onDownloadMedia: () -> Unit,
    onOpenReactions: () -> Unit,
    onReply: () -> Unit,
    onToggleStar: () -> Unit,
    onSelectMessages: () -> Unit,
    onEdit: () -> Unit,
    onReport: () -> Unit
) {
    val isMine = message.senderId == currentUid
    val isStarred = currentUid in message.starredByUids
    val myReactions = parseUserReactionEmojis(message.reactions[currentUid])
    val otherReaders = message.readByUids.filter { it != message.senderId }
    val otherDelivered = message.deliveredToUids.filter { it != message.senderId }
    val canDownloadMedia = !message.deletedForEveryone &&
        message.mediaUrl.isNotBlank() &&
        (message.messageType == MessageType.IMAGE.name ||
            message.messageType == MessageType.VIDEO.name ||
            message.messageType == MessageType.GIF.name)
    val canOpenFile = !message.deletedForEveryone &&
        message.messageType == MessageType.FILE.name &&
        message.mediaUrl.isNotBlank()
    val canEdit = !isLeftGroupMember &&
        isMine &&
        !message.deletedForEveryone &&
        message.messageType == MessageType.TEXT.name

    val quickStatusText = when {
        otherReaders.isNotEmpty() -> {
            val ts = otherReaders.mapNotNull { message.readAtBy[it] }.maxByOrNull { it.seconds }
            if (ts != null) "Görüldü · ${DateFormatUtils.formatFullDateTime(ts)}"
            else "Görüldü (${otherReaders.size})"
        }
        otherDelivered.isNotEmpty() -> {
            val ts = otherDelivered.mapNotNull { message.deliveredAtBy[it] }.maxByOrNull { it.seconds }
            if (ts != null) "İletildi · ${DateFormatUtils.formatFullDateTime(ts)}"
            else "İletildi (${otherDelivered.size})"
        }
        else -> "Gönderildi · ${DateFormatUtils.formatFullDateTime(message.createdAt)}"
    }

    val quickActions = buildList {
        if (canSendMessages) {
            add(
                MessageQuickActionItem(
                    label = strings.reply,
                    icon = Icons.AutoMirrored.Rounded.Reply,
                    tint = PrimaryBlue,
                    containerColor = PrimaryBlue.copy(alpha = 0.12f),
                    testTag = "message_reply_menu_item",
                    onClick = onReply
                )
            )
        }
        if (!message.deletedForEveryone) {
            add(
                MessageQuickActionItem(
                    label = strings.forward,
                    icon = Icons.AutoMirrored.Rounded.Forward,
                    tint = PrimaryBlue,
                    containerColor = PrimaryBlue.copy(alpha = 0.12f),
                    testTag = "message_forward_menu_item",
                    onClick = onForward
                )
            )
        }
        if (copyableText.isNotEmpty()) {
            add(
                MessageQuickActionItem(
                    label = "Kopyala",
                    icon = Icons.Rounded.ContentCopy,
                    tint = MaterialTheme.colorScheme.onSurface,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    testTag = "message_copy_menu_item",
                    onClick = onCopy
                )
            )
        }
        if (!message.deletedForEveryone) {
            add(
                MessageQuickActionItem(
                    label = if (isStarred) "Yıldızı Kaldır" else "Yıldızla",
                    icon = if (isStarred) Icons.Rounded.StarOutline else Icons.Rounded.Star,
                    tint = Color(0xFFD97706),
                    containerColor = Color(0xFFF59E0B).copy(alpha = 0.15f),
                    testTag = "message_star_menu_item",
                    onClick = onToggleStar
                )
            )
        }
        if (canEdit) {
            add(
                MessageQuickActionItem(
                    label = strings.edit,
                    icon = Icons.Rounded.Edit,
                    tint = PrimaryBlue,
                    containerColor = PrimaryBlue.copy(alpha = 0.12f),
                    testTag = "message_edit_menu_item",
                    onClick = onEdit
                )
            )
        }
        if (canDownloadMedia) {
            add(
                MessageQuickActionItem(
                    label = "İndir",
                    icon = Icons.Rounded.Download,
                    tint = Turquoise,
                    containerColor = Turquoise.copy(alpha = 0.14f),
                    testTag = "message_download_menu_item",
                    onClick = onDownloadMedia
                )
            )
        }
        if (canOpenFile) {
            add(
                MessageQuickActionItem(
                    label = "Dosyayı Aç",
                    icon = Icons.Rounded.FolderOpen,
                    tint = PrimaryBlue,
                    containerColor = PrimaryBlue.copy(alpha = 0.12f),
                    testTag = "message_open_file_menu_item",
                    onClick = onOpenFile
                )
            )
        }
        if (message.reactions.isNotEmpty()) {
            add(
                MessageQuickActionItem(
                    label = strings.reactionsTitle,
                    icon = Icons.Rounded.AddReaction,
                    tint = PrimaryBlue,
                    containerColor = PrimaryBlue.copy(alpha = 0.12f),
                    testTag = "message_reactions_menu_item",
                    onClick = onOpenReactions
                )
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        properties = imeAwareModalSheetProperties()
    ) {
        ImeDismissOnBackEffect()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!isLeftGroupMember) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("👍", "❤️", "😂", "😮", "😢", "🔥", "👏").forEach { emoji ->
                            val reacted = emoji in myReactions
                            Surface(
                                onClick = { onToggleReaction(emoji) },
                                shape = CircleShape,
                                color = Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (reacted) PrimaryBlue.copy(alpha = 0.18f) else Color.Transparent,
                                        border = if (reacted) BorderStroke(1.5.dp, PrimaryBlue) else null,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(text = emoji, fontSize = 21.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                onClick = onOpenInfo,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("message_info_summary_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (otherReaders.isNotEmpty() || otherDelivered.isNotEmpty()) {
                            Icons.Rounded.DoneAll
                        } else {
                            Icons.Rounded.Done
                        },
                        contentDescription = null,
                        tint = if (otherReaders.isNotEmpty()) Turquoise else PrimaryBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = quickStatusText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Mesaj bilgisini ve zamanları gör",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Mesaj Bilgisi",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (quickActions.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        quickActions.chunked(4).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowItems.forEach { action ->
                                    Surface(
                                        onClick = action.onClick,
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 72.dp)
                                            .testTag(action.testTag)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = action.containerColor,
                                                modifier = Modifier.size(40.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = action.icon,
                                                        contentDescription = null,
                                                        tint = action.tint,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = action.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                                repeat(4 - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = onSelectMessages,
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("message_select_menu_item")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = PrimaryBlue.copy(alpha = 0.12f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircleOutline,
                                        contentDescription = null,
                                        tint = PrimaryBlue,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.selectMessages,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Sil (Herkesten / Benden) veya toplu işlem yap",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (!isMine) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        Surface(
                            onClick = onReport,
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("message_report_menu_item")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = ErrorRed.copy(alpha = 0.12f),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Flag,
                                            contentDescription = null,
                                            tint = ErrorRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = strings.report,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = ErrorRed,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BatchDeleteMessagesDialog(
    selectedCount: Int,
    mineDeletableCount: Int,
    strings: AppStrings,
    onDeleteForEveryone: () -> Unit,
    onDeleteForMe: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = imeAwareDialogProperties(),
        title = {
            Text(
                text = strings.deleteSelected,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (mineDeletableCount in 1 until selectedCount) {
                        "$selectedCount mesaj seçildi. Yalnızca size ait $mineDeletableCount mesaj herkesten silinebilir."
                    } else {
                        "$selectedCount mesaj seçildi. Nasıl silmek istersiniz?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (mineDeletableCount > 0) {
                        Button(
                            onClick = onDeleteForEveryone,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ErrorRed,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("batch_delete_for_everyone_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (mineDeletableCount == selectedCount) {
                                    strings.deleteForEveryone
                                } else {
                                    "${strings.deleteForEveryone} ($mineDeletableCount)"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onDeleteForMe,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("batch_delete_for_me_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.deleteForMe,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("batch_delete_cancel_button")
            ) {
                Text(strings.cancel)
            }
        }
    )
}
