package com.example.features.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.ChatRoom
import com.example.core.model.ChatType
import com.example.core.model.PublicProfile
import com.example.features.chat.copyTextToClipboard
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.imeAwareModalSheetProperties
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.Turquoise

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileShareSheet(
    profile: PublicProfile,
    currentUserId: String,
    chats: List<ChatRoom>,
    directoryProfiles: List<PublicProfile>,
    blockedUids: Set<String> = emptySet(),
    sendingTargetKey: String? = null,
    errorMessage: String? = null,
    onShareToChat: (ChatRoom, String) -> Unit,
    onShareToUser: (PublicProfile, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    var searchQuery by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val writableChats = remember(chats, currentUserId, directoryProfiles, blockedUids) {
        chats.filter { room ->
            if (currentUserId !in room.memberUids) return@filter false
            if (room.chatType == ChatType.GROUP.name) {
                !room.onlyAdminsCanMessage || currentUserId in room.adminUids
            } else {
                val partnerUid = room.memberUids.firstOrNull { it != currentUserId }
                if (partnerUid == null) {
                    true
                } else {
                    partnerUid !in blockedUids &&
                        directoryProfiles.firstOrNull { it.uid == partnerUid }?.accountFrozen != true
                }
            }
        }
    }
    val filteredChats = remember(writableChats, searchQuery, currentUserId, directoryProfiles) {
        val q = searchQuery.trim().lowercase()
        writableChats.filter { room ->
            val label = resolveProfileShareRoomTitle(room, currentUserId, directoryProfiles).lowercase()
            q.isEmpty() || label.contains(q)
        }
    }
    val directPartnerUids = remember(chats, currentUserId) {
        chats.filter { it.chatType == ChatType.DIRECT.name }
            .flatMap { it.memberUids }
            .filter { it != currentUserId }
            .toSet()
    }
    val filteredUsers = remember(directoryProfiles, searchQuery, currentUserId, directPartnerUids, blockedUids) {
        val q = searchQuery.trim().lowercase()
        directoryProfiles.filter { user ->
            user.uid != currentUserId &&
                user.uid !in blockedUids &&
                !user.accountFrozen &&
                user.uid !in directPartnerUids &&
                (q.isEmpty() ||
                    user.displayName.lowercase().contains(q) ||
                    user.username.lowercase().contains(q))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        properties = imeAwareModalSheetProperties(),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        ImeDismissOnBackEffect()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
                .testTag("profile_share_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (profile.uid == currentUserId) "Profilimi Paylaş" else "Profili Paylaş",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        photoUrl = profile.photoUrl.takeIf { it.isNotBlank() },
                        displayName = profile.displayName.ifBlank { profile.username },
                        size = 42.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = profile.displayName.ifBlank { profile.username },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            VerifiedAccountBadge(username = profile.username, iconSize = 14.dp)
                        }
                        if (profile.username.isNotBlank()) {
                            Text(
                                text = "@${profile.username}",
                                style = MaterialTheme.typography.bodySmall,
                                color = PrimaryBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (profile.username.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        copyTextToClipboard(
                            context = context,
                            text = "@${profile.username}",
                            toastMessage = "@${profile.username} kopyalandı"
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("profile_copy_username_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Kullanıcı Adını Kopyala (@${profile.username})")
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 240) note = it },
                placeholder = { Text("İsteğe bağlı mesaj ekle...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Sohbet veya kişi ara...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }

            if (filteredChats.isEmpty() && filteredUsers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.Share,
                        title = "Sohbet veya kişi bulunamadı",
                        subtitle = "Farklı bir isimle aramayı deneyebilirsiniz."
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .lazyListScrollbar(listState),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filteredChats.isNotEmpty()) {
                        item {
                            Text(
                                text = "Sohbetler",
                                style = MaterialTheme.typography.labelLarge,
                                color = PrimaryBlue,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(filteredChats, key = { "chat_${it.id}" }) { room ->
                            val rowKey = "chat_${room.id}"
                            val isSendingThis = sendingTargetKey == rowKey
                            val title = resolveProfileShareRoomTitle(room, currentUserId, directoryProfiles)
                            val partnerUid = room.memberUids.firstOrNull { it != currentUserId }
                            val photo = if (room.chatType == ChatType.GROUP.name) {
                                room.groupPhotoUrl
                            } else {
                                partnerUid?.let { uid ->
                                    directoryProfiles.firstOrNull { it.uid == uid }?.photoUrl
                                        ?: (room.memberSummaries[uid]?.get("photoUrl") as? String)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(photoUrl = photo, displayName = title, size = 38.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = { onShareToChat(room, note.trim()) },
                                        enabled = sendingTargetKey == null,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                                    ) {
                                        if (isSendingThis) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        } else {
                                            Text("Gönder")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (filteredUsers.isNotEmpty()) {
                        item {
                            Text(
                                text = "Kişiler",
                                style = MaterialTheme.typography.labelLarge,
                                color = Turquoise,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(filteredUsers, key = { "user_${it.uid}" }) { user ->
                            val rowKey = "user_${user.uid}"
                            val isSendingThis = sendingTargetKey == rowKey
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(
                                        photoUrl = user.photoUrl,
                                        displayName = user.displayName.ifBlank { user.username },
                                        size = 38.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = user.displayName.ifBlank { user.username },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            VerifiedAccountBadge(username = user.username, iconSize = 14.dp)
                                        }
                                        Text(
                                            text = "@${user.username}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = { onShareToUser(user, note.trim()) },
                                        enabled = sendingTargetKey == null,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Turquoise)
                                    ) {
                                        if (isSendingThis) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        } else {
                                            Text("Gönder")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun resolveProfileShareRoomTitle(
    room: ChatRoom,
    currentUid: String,
    directoryProfiles: List<PublicProfile>
): String {
    if (room.chatType == ChatType.GROUP.name) {
        return room.groupName.ifBlank { "Grup" }
    }
    val partnerUid = room.memberUids.firstOrNull { it != currentUid }
    if (partnerUid == null) {
        return "Kendime Not"
    }
    val dir = directoryProfiles.firstOrNull { it.uid == partnerUid }
    if (dir != null) {
        return dir.displayName.ifBlank { "@${dir.username}" }
    }
    val summary = room.memberSummaries[partnerUid]
    val sName = (summary?.get("displayName") as? String)?.trim().orEmpty()
    val sUser = (summary?.get("username") as? String)?.trim().orEmpty()
    return sName.ifBlank { if (sUser.isNotBlank()) "@$sUser" else "Sohbet" }
}
