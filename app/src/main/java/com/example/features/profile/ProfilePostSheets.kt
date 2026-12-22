package com.example.features.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ModeComment
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.ChatRoom
import com.example.core.model.ChatType
import com.example.core.model.PostComment
import com.example.core.model.PostLike
import com.example.core.model.ProfilePost
import com.example.core.model.PublicProfile
import com.example.core.util.DateFormatUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.imeAwareModalSheetProperties
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise

@Composable
fun PostPhotoViewerDialog(
    post: ProfilePost,
    initialPage: Int,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val photos = post.imageUrls
    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, (photos.size - 1).coerceAtLeast(0)),
        pageCount = { photos.size.coerceAtLeast(1) }
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (photos.isNotEmpty()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    AsyncImage(
                        model = photos[page],
                        contentDescription = post.title.ifBlank { strings.photo },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (photos.size > 1) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${photos.size}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = Color.White)
                }
            }

            if (post.title.isNotBlank() || post.description.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (post.title.isNotBlank()) {
                        Text(
                            text = post.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    if (post.description.isNotBlank()) {
                        Text(
                            text = post.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostLikesSheet(
    likes: List<PostLike>,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp)
                .testTag("post_likes_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Beğeniler (${likes.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (likes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.Favorite,
                        title = "Henüz beğeni yok",
                        subtitle = "Bu gönderiyi beğenen ilk kişi sen ol."
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .lazyListScrollbar(listState),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(likes, key = { it.likerUid }) { like ->
                        val name = like.likerDisplayName.ifBlank { like.likerUsername.ifBlank { "Kullanıcı" } }
                        Surface(
                            onClick = { onUserClick(like.likerUid) },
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
                                    photoUrl = like.likerPhotoUrl,
                                    displayName = name,
                                    size = 40.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (like.likerUsername.isNotBlank()) {
                                            VerifiedAccountBadge(username = like.likerUsername, iconSize = 14.dp)
                                        }
                                    }
                                    if (like.likerUsername.isNotBlank()) {
                                        Text(
                                            text = "@${like.likerUsername}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = DateFormatUtils.formatChatListTime(like.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostCommentsSheet(
    post: ProfilePost,
    isOwner: Boolean,
    currentUserId: String,
    comments: List<PostComment>,
    onSendComment: (String) -> Unit,
    onDeleteComment: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    var commentText by remember { mutableStateOf("") }
    val showNumericCount = isOwner || !post.hideCommentCount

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
                .imePadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 16.dp)
                .testTag("post_comments_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.ModeComment,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (showNumericCount) "Yorumlar (${comments.size})" else "Yorumlar",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                }
            }

            if (!post.allowComments) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PurpleAccent.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, PurpleAccent.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = PurpleAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Bu gönderide yorum yapma gönderi sahibi tarafından kapatılmış.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PurpleAccent,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (comments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.ModeComment,
                        title = "Henüz yorum yok",
                        subtitle = if (post.allowComments) "İlk yorumu sen bırak." else "Yorum yapma şu an kapalı."
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 330.dp)
                        .lazyListScrollbar(listState),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(comments, key = { it.id }) { comment ->
                        val authorLabel = comment.commenterDisplayName.ifBlank {
                            comment.commenterUsername.ifBlank { "Kullanıcı" }
                        }
                        val canDelete = isOwner || comment.commenterUid == currentUserId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier.clickable {
                                        if (comment.commenterUid.isNotBlank()) {
                                            onUserClick(comment.commenterUid)
                                        }
                                    }
                                ) {
                                    UserAvatar(
                                        photoUrl = comment.commenterPhotoUrl,
                                        displayName = authorLabel,
                                        size = 36.dp
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = authorLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .clickable {
                                                    if (comment.commenterUid.isNotBlank()) {
                                                        onUserClick(comment.commenterUid)
                                                    }
                                                }
                                        )
                                        if (comment.commenterUsername.isNotBlank()) {
                                            VerifiedAccountBadge(
                                                username = comment.commenterUsername,
                                                iconSize = 14.dp
                                            )
                                        }
                                        Text(
                                            text = DateFormatUtils.formatChatListTime(comment.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = comment.text,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (post.allowComments && comment.commenterUsername.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Yanıtla",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PrimaryBlue,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable {
                                                val prefix = "@${comment.commenterUsername} "
                                                if (!commentText.startsWith(prefix)) {
                                                    commentText = prefix + commentText
                                                }
                                            }
                                        )
                                    }
                                }
                                if (canDelete) {
                                    IconButton(
                                        onClick = { onDeleteComment(comment.id) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("delete_post_comment_${comment.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Yorumu sil",
                                            tint = ErrorRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (post.allowComments) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { if (it.length <= 500) commentText = it },
                        placeholder = { Text("Yorum yaz...") },
                        singleLine = false,
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("post_comment_input")
                    )
                    Button(
                        onClick = {
                            val clean = commentText.trim()
                            if (clean.isNotEmpty()) {
                                onSendComment(clean)
                                commentText = ""
                            }
                        },
                        enabled = commentText.isNotBlank(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("post_comment_send_button"),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Yorum gönder",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostShareSheet(
    post: ProfilePost,
    currentUserId: String,
    chats: List<ChatRoom>,
    directoryProfiles: List<PublicProfile>,
    blockedUids: Set<String> = emptySet(),
    sendingTargetKey: String? = null,
    errorMessage: String? = null,
    onShareToChat: (ChatRoom, String) -> Unit,
    onShareToUser: (PublicProfile, String) -> Unit,
    onSystemShare: () -> Unit,
    onDismiss: () -> Unit
) {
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
            val label = resolveRoomShareTitle(room, currentUserId, directoryProfiles).lowercase()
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
                .testTag("post_share_sheet"),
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
                        text = "Gönderiyi Paylaş",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                }
            }

            OutlinedButton(
                onClick = onSystemShare,
                enabled = sendingTargetKey == null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("post_system_share_button")
            ) {
                Icon(Icons.Rounded.IosShare, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Bağlantıyı Diğer Uygulamalarda Paylaş")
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
                        subtitle = "Diğer uygulamalarda paylaş seçeneğini kullanabilirsiniz."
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
                            val title = resolveRoomShareTitle(room, currentUserId, directoryProfiles)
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
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { onShareToUser(user, note.trim()) },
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
                }
            }
        }
    }
}

private fun resolveRoomShareTitle(
    room: ChatRoom,
    currentUserId: String,
    directoryProfiles: List<PublicProfile>
): String {
    if (room.chatType == ChatType.GROUP.name) {
        return room.groupName.ifBlank { "Grup Sohbeti" }
    }
    val partnerUid = room.memberUids.firstOrNull { it != currentUserId }
    if (partnerUid == null) {
        return room.groupName.ifBlank { "Siz" }
    }
    val profile = directoryProfiles.firstOrNull { it.uid == partnerUid }
    val summaryName = room.memberSummaries[partnerUid]?.get("displayName") as? String
    val summaryUser = room.memberSummaries[partnerUid]?.get("username") as? String
    return profile?.displayName?.ifBlank { profile.username }
        ?: summaryName?.takeIf { it.isNotBlank() }
        ?: summaryUser?.takeIf { it.isNotBlank() }
        ?: "Sohbet"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostControlsSheet(
    post: ProfilePost,
    onSaveControls: (
        hideLikeCount: Boolean,
        hideCommentCount: Boolean,
        hideShareCount: Boolean,
        allowComments: Boolean,
        allowShare: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    var hideLikeCount by remember(post.id, post.hideLikeCount) { mutableStateOf(post.hideLikeCount) }
    var hideCommentCount by remember(post.id, post.hideCommentCount) { mutableStateOf(post.hideCommentCount) }
    var hideShareCount by remember(post.id, post.hideShareCount) { mutableStateOf(post.hideShareCount) }
    var allowComments by remember(post.id, post.allowComments) { mutableStateOf(post.allowComments) }
    var allowShare by remember(post.id, post.allowShare) { mutableStateOf(post.allowShare) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp)
                .testTag("post_controls_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Gönderi Gizlilik & Etkileşim",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                }
            }

            PostControlsCard(
                hideLikeCount = hideLikeCount,
                hideCommentCount = hideCommentCount,
                hideShareCount = hideShareCount,
                allowComments = allowComments,
                allowShare = allowShare,
                onHideLikeCountChange = { hideLikeCount = it },
                onHideCommentCountChange = { hideCommentCount = it },
                onHideShareCountChange = { hideShareCount = it },
                onAllowCommentsChange = { allowComments = it },
                onAllowShareChange = { allowShare = it }
            )

            Button(
                onClick = {
                    onSaveControls(hideLikeCount, hideCommentCount, hideShareCount, allowComments, allowShare)
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("post_controls_save_button")
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ayarları Kaydet", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun PostControlsCard(
    hideLikeCount: Boolean,
    hideCommentCount: Boolean,
    hideShareCount: Boolean,
    allowComments: Boolean,
    allowShare: Boolean,
    onHideLikeCountChange: (Boolean) -> Unit,
    onHideCommentCountChange: (Boolean) -> Unit,
    onHideShareCountChange: (Boolean) -> Unit,
    onAllowCommentsChange: (Boolean) -> Unit,
    onAllowShareChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Etkileşim & Sayaç Kontrolleri",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = PrimaryBlue,
                modifier = Modifier.padding(vertical = 4.dp)
            )
            PostControlSwitchRow(
                icon = Icons.Rounded.ModeComment,
                title = "Yorumlara izin ver",
                subtitle = "Kapatıldığında yeni yorum yazılamaz",
                checked = allowComments,
                onCheckedChange = onAllowCommentsChange,
                tag = "control_allow_comments"
            )
            PostControlSwitchRow(
                icon = Icons.Rounded.Share,
                title = "Paylaşıma izin ver",
                subtitle = "Kapatıldığında ziyaretçiler bu gönderiyi paylaşamaz",
                checked = allowShare,
                onCheckedChange = onAllowShareChange,
                tag = "control_allow_share"
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
            PostControlSwitchRow(
                icon = Icons.Rounded.VisibilityOff,
                title = "Beğeni sayısını gizle",
                subtitle = "Ziyaretçiler toplam beğeni sayısını görmez",
                checked = hideLikeCount,
                onCheckedChange = onHideLikeCountChange,
                tag = "control_hide_likes"
            )
            PostControlSwitchRow(
                icon = Icons.Rounded.VisibilityOff,
                title = "Yorum sayısını gizle",
                subtitle = "Ziyaretçiler toplam yorum sayısını görmez",
                checked = hideCommentCount,
                onCheckedChange = onHideCommentCountChange,
                tag = "control_hide_comments"
            )
            PostControlSwitchRow(
                icon = Icons.Rounded.VisibilityOff,
                title = "Paylaşım sayısını gizle",
                subtitle = "Ziyaretçiler toplam paylaşım sayısını görmez",
                checked = hideShareCount,
                onCheckedChange = onHideShareCountChange,
                tag = "control_hide_shares"
            )
        }
    }
}

@Composable
private fun PostControlSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = PrimaryBlue,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
