package com.example.features.status

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.ChatRoom
import com.example.core.model.ChatType
import com.example.core.model.PublicProfile
import com.example.core.model.StatusStory
import com.example.ui.components.ModalSheetImeBackHandler
import com.example.ui.components.UserAvatar
import com.example.ui.components.nonDismissingModalSheetProperties
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.Turquoise

@Composable
fun StatusPollCard(
    question: String,
    options: List<String>,
    votes: Map<String, String>,
    currentUid: String,
    interactive: Boolean,
    onVote: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val myVoteIndex = votes[currentUid]?.toIntOrNull()
    val totalVotes = votes.size
    val showResults = myVoteIndex != null || !interactive

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF101828).copy(alpha = 0.88f),
        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.28f)),
        shadowElevation = 8.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Poll,
                    contentDescription = null,
                    tint = Turquoise,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = question,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            options.forEachIndexed { index, optionText ->
                val optionVotes = votes.values.count { it == index.toString() }
                val targetRatio = if (totalVotes > 0) optionVotes.toFloat() / totalVotes.toFloat() else 0f
                val animatedRatio by animateFloatAsState(
                    targetValue = if (showResults) targetRatio else 0f,
                    label = "status_poll_ratio_$index"
                )
                val isSelected = myVoteIndex == index
                val pct = if (totalVotes > 0) (optionVotes * 100) / totalVotes else 0

                Surface(
                    onClick = { if (interactive) onVote(index) },
                    enabled = interactive,
                    shape = RoundedCornerShape(13.dp),
                    color = Color.White.copy(alpha = if (isSelected) 0.22f else 0.12f),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) Turquoise else Color.White.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("status_poll_option_card_$index")
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (showResults && animatedRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(animatedRatio.coerceIn(0f, 1f))
                                    .background(
                                        if (isSelected) Turquoise.copy(alpha = 0.42f)
                                        else PrimaryBlue.copy(alpha = 0.32f)
                                    )
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Seçildi",
                                        tint = Turquoise,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = optionText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (showResults && totalVotes > 0) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "%$pct",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Turquoise else Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }
            }

            if (totalVotes > 0) {
                Text(
                    text = "$totalVotes oy • Değiştirmek için dokunun",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusShareToChatSheet(
    story: StatusStory,
    chats: List<ChatRoom>,
    currentUid: String,
    directoryProfiles: List<PublicProfile>,
    onSendToChat: (ChatRoom, String) -> Unit,
    onSendToUser: (PublicProfile, String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    var note by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var sendingTargetKey by remember { mutableStateOf<String?>(null) }
    val profileByUid = remember(directoryProfiles) { directoryProfiles.associateBy { it.uid } }

    val directChatPeerUids = remember(chats, currentUid) {
        chats.filter { it.chatType != ChatType.GROUP.name }
            .mapNotNull { room -> room.memberUids.firstOrNull { it != currentUid } }
            .toSet()
    }

    val query = searchQuery.trim()
    val filteredChats = remember(chats, query, profileByUid, currentUid) {
        chats.filter { room ->
            val isGroup = room.chatType == ChatType.GROUP.name
            val isSelf = !isGroup && room.memberUids.size == 1 && room.memberUids.firstOrNull() == currentUid
            val otherUid = room.memberUids.firstOrNull { it != currentUid }
            val otherProfile = otherUid?.let { profileByUid[it] }
            val summary = otherUid?.let { room.memberSummaries[it] }
            val title = when {
                isGroup -> room.groupName.ifBlank { "Grup" }
                isSelf -> room.groupName.ifBlank { "Siz" }
                else -> otherProfile?.displayName?.ifBlank { otherProfile.username }
                    ?: (summary?.get("displayName") as? String)?.ifBlank { null }
                    ?: (summary?.get("username") as? String)
                    ?: "Sohbet"
            }
            val username = otherProfile?.username ?: (summary?.get("username") as? String).orEmpty()
            query.isEmpty() ||
                title.contains(query, ignoreCase = true) ||
                username.contains(query, ignoreCase = true)
        }
    }

    val extraUsers = remember(directoryProfiles, directChatPeerUids, currentUid, query) {
        directoryProfiles
            .filter { it.uid != currentUid && it.uid !in directChatPeerUids && !it.accountFrozen }
            .filter { user ->
                query.isEmpty() ||
                    user.displayName.contains(query, ignoreCase = true) ||
                    user.username.contains(query, ignoreCase = true)
            }
            .sortedBy { it.displayName.ifBlank { it.username }.lowercase() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        contentWindowInsets = { WindowInsets(0) },
        properties = nonDismissingModalSheetProperties()
    ) {
        ModalSheetImeBackHandler(onDismiss = onDismiss)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Durumu Paylaş",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(300) },
                label = { Text("Mesaj ekle (isteğe bağlı)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it.take(80) },
                placeholder = { Text("Sohbet veya kişi ara...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (filteredChats.isEmpty() && extraUsers.isEmpty()) {
                Text(
                    text = "Paylaşılacak sohbet veya kişi bulunamadı.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 120.dp, max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filteredChats.isNotEmpty()) {
                        item(key = "share_header_chats") {
                            Text(
                                text = "Sohbetler",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                        items(filteredChats, key = { "chat_${it.id}" }) { room ->
                            val isGroup = room.chatType == ChatType.GROUP.name
                            val isSelf = !isGroup && room.memberUids.size == 1 && room.memberUids.firstOrNull() == currentUid
                            val otherUid = room.memberUids.firstOrNull { it != currentUid }
                            val otherProfile = otherUid?.let { profileByUid[it] }
                            val summary = otherUid?.let { room.memberSummaries[it] }
                            val title = when {
                                isGroup -> room.groupName.ifBlank { "Grup" }
                                isSelf -> room.groupName.ifBlank { "Siz" }
                                else -> otherProfile?.displayName?.ifBlank { otherProfile.username }
                                    ?: (summary?.get("displayName") as? String)?.ifBlank { null }
                                    ?: (summary?.get("username") as? String)
                                    ?: "Sohbet"
                            }
                            val avatar = when {
                                isGroup || isSelf -> room.groupPhotoUrl
                                else -> otherProfile?.photoUrl?.takeIf { it.isNotBlank() }
                                    ?: (summary?.get("photoUrl") as? String).orEmpty()
                            }
                            val itemKey = "chat_${room.id}"
                            val isSending = sendingTargetKey == itemKey

                            Surface(
                                onClick = {
                                    if (sendingTargetKey == null) {
                                        sendingTargetKey = itemKey
                                        onSendToChat(room, note)
                                    }
                                },
                                enabled = sendingTargetKey == null,
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("share_status_chat_${room.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(photoUrl = avatar, displayName = title, size = 42.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = PrimaryBlue,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = "Gönder",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (isSending) "Gönderiliyor" else "Gönder",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (extraUsers.isNotEmpty()) {
                        item(key = "share_header_people") {
                            Text(
                                text = "Kişiler",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Turquoise,
                                modifier = Modifier.padding(top = if (filteredChats.isNotEmpty()) 6.dp else 2.dp, bottom = 2.dp)
                            )
                        }
                        items(extraUsers, key = { "user_${it.uid}" }) { user ->
                            val itemKey = "user_${user.uid}"
                            val isSending = sendingTargetKey == itemKey
                            val displayTitle = user.displayName.ifBlank { user.username }

                            Surface(
                                onClick = {
                                    if (sendingTargetKey == null) {
                                        sendingTargetKey = itemKey
                                        onSendToUser(user, note)
                                    }
                                },
                                enabled = sendingTargetKey == null,
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("share_status_user_${user.uid}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(photoUrl = user.photoUrl, displayName = displayTitle, size = 42.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (user.username.isNotBlank()) {
                                            Text(
                                                text = "@${user.username}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Surface(
                                        color = PrimaryBlue,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = "Gönder",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (isSending) "Gönderiliyor" else "Gönder",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
