package com.example.features.profile

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.ChatRoom
import com.example.core.model.ProfilePost
import com.example.core.model.PublicProfile
import com.example.core.util.DateFormatUtils
import com.example.core.util.MediaUtils
import com.example.core.util.PostShareLinkUtils
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.imeAwareModalSheetProperties
import com.example.ui.components.verticalScrollbar
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProfilePostsSection(
    posts: List<ProfilePost>,
    isOwner: Boolean,
    isPrivateLocked: Boolean,
    profileViewModel: ProfileViewModel,
    availableChats: List<ChatRoom> = emptyList(),
    directoryProfiles: List<PublicProfile> = emptyList(),
    onSharePostToChat: (ChatRoom, ProfilePost, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _, cb -> cb(false, "Paylaşım yapılamadı.") },
    onSharePostToUser: (PublicProfile, ProfilePost, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _, cb -> cb(false, "Paylaşım yapılamadı.") },
    onInspectUserProfile: (String) -> Unit = {},
    onAddPostClick: () -> Unit,
    onEditPost: (ProfilePost) -> Unit,
    onDeletePost: (ProfilePost) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val savedPostIds by profileViewModel.savedPostIds.collectAsStateWithLifecycle()
    val blockedUsers by profileViewModel.blockedUsers.collectAsStateWithLifecycle()
    val blockedUids = remember(blockedUsers) { blockedUsers.map { it.blockedUid }.toSet() }

    var viewerPost by remember { mutableStateOf<ProfilePost?>(null) }
    var viewerInitialPage by remember { mutableStateOf(0) }
    var deleteCandidate by remember { mutableStateOf<ProfilePost?>(null) }
    var likesSheetPost by remember { mutableStateOf<ProfilePost?>(null) }
    var commentsSheetPost by remember { mutableStateOf<ProfilePost?>(null) }
    var shareSheetPost by remember { mutableStateOf<ProfilePost?>(null) }
    var sendingShareTargetKey by remember { mutableStateOf<String?>(null) }
    var shareErrorMessage by remember { mutableStateOf<String?>(null) }
    var controlsSheetPost by remember { mutableStateOf<ProfilePost?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Collections,
                    contentDescription = null,
                    tint = PrimaryBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPrivateLocked) strings.postsTitle else "${strings.postsTitle} (${posts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (isOwner) {
                TextButton(
                    onClick = onAddPostClick,
                    modifier = Modifier.testTag("profile_inline_add_post_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.sharePost)
                }
            }
        }

        if (isPrivateLocked) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = PurpleAccent.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, PurpleAccent.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(PurpleAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = PurpleAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = strings.privateAccountBanner,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.privatePostsHidden,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else if (posts.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = PrimaryBlue.copy(alpha = 0.8f),
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = strings.noPostsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isOwner) strings.noPostsSubtitle else strings.otherNoPostsSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            posts.forEach { post ->
                val likes by remember(post.id) {
                    profileViewModel.observePostLikes(post.id)
                }.collectAsStateWithLifecycle(emptyList())
                val isLiked = likes.any { it.likerUid == profileViewModel.currentUserId }
                val isSaved = post.id in savedPostIds

                ProfilePostCard(
                    post = post,
                    isOwner = isOwner,
                    isLiked = isLiked,
                    isSaved = isSaved,
                    onPhotoClick = { pageIndex ->
                        viewerPost = post
                        viewerInitialPage = pageIndex
                    },
                    onLikeClick = { profileViewModel.togglePostLike(post) },
                    onLikesCountClick = {
                        if (isOwner || !post.hideLikeCount) {
                            likesSheetPost = post
                        }
                    },
                    onCommentClick = { commentsSheetPost = post },
                    onShareClick = {
                        if (post.allowShare || isOwner) {
                            sendingShareTargetKey = null
                            shareErrorMessage = null
                            shareSheetPost = post
                        } else {
                            profileViewModel.showFeedback("Bu gönderide paylaşım kapatılmış.")
                        }
                    },
                    onSaveClick = { profileViewModel.toggleSavePost(post) },
                    onControlsClick = { controlsSheetPost = post },
                    onEditClick = { onEditPost(post) },
                    onDeleteClick = { deleteCandidate = post }
                )
            }
        }

        Spacer(modifier = Modifier.height(72.dp))
    }

    viewerPost?.let { post ->
        PostPhotoViewerDialog(
            post = post,
            initialPage = viewerInitialPage,
            onDismiss = { viewerPost = null }
        )
    }

    likesSheetPost?.let { targetPost ->
        val livePost = posts.firstOrNull { it.id == targetPost.id } ?: targetPost
        val likes by remember(livePost.id) {
            profileViewModel.observePostLikes(livePost.id)
        }.collectAsStateWithLifecycle(emptyList())
        PostLikesSheet(
            likes = likes,
            onUserClick = { uid ->
                likesSheetPost = null
                if (uid != profileViewModel.currentUserId) {
                    onInspectUserProfile(uid)
                }
            },
            onDismiss = { likesSheetPost = null }
        )
    }

    commentsSheetPost?.let { targetPost ->
        val livePost = posts.firstOrNull { it.id == targetPost.id } ?: targetPost
        val comments by remember(livePost.id) {
            profileViewModel.observePostComments(livePost.id)
        }.collectAsStateWithLifecycle(emptyList())
        PostCommentsSheet(
            post = livePost,
            isOwner = isOwner,
            currentUserId = profileViewModel.currentUserId,
            comments = comments,
            onSendComment = { text ->
                profileViewModel.addPostComment(livePost, text)
            },
            onDeleteComment = { commentId ->
                profileViewModel.deletePostComment(livePost.id, commentId)
            },
            onUserClick = { uid ->
                commentsSheetPost = null
                if (uid != profileViewModel.currentUserId) {
                    onInspectUserProfile(uid)
                }
            },
            onDismiss = { commentsSheetPost = null }
        )
    }

    shareSheetPost?.let { targetPost ->
        val livePost = posts.firstOrNull { it.id == targetPost.id } ?: targetPost
        PostShareSheet(
            post = livePost,
            currentUserId = profileViewModel.currentUserId,
            chats = availableChats,
            directoryProfiles = directoryProfiles,
            blockedUids = blockedUids,
            sendingTargetKey = sendingShareTargetKey,
            errorMessage = shareErrorMessage,
            onShareToChat = { room, note ->
                sendingShareTargetKey = "chat_${room.id}"
                shareErrorMessage = null
                onSharePostToChat(room, livePost, note) { ok, err ->
                    sendingShareTargetKey = null
                    if (ok) {
                        profileViewModel.recordPostShare(livePost.id)
                        shareSheetPost = null
                    } else {
                        shareErrorMessage = err ?: "Gönderi paylaşılamadı."
                    }
                }
            },
            onShareToUser = { user, note ->
                sendingShareTargetKey = "user_${user.uid}"
                shareErrorMessage = null
                onSharePostToUser(user, livePost, note) { ok, err ->
                    sendingShareTargetKey = null
                    if (ok) {
                        profileViewModel.recordPostShare(livePost.id)
                        shareSheetPost = null
                    } else {
                        shareErrorMessage = err ?: "Gönderi paylaşılamadı."
                    }
                }
            },
            onSystemShare = {
                val postUrl = PostShareLinkUtils.buildPostUrl(livePost.id)
                if (postUrl.isNotBlank()) {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, postUrl)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(sendIntent, "Gönderi Bağlantısını Paylaş"))
                        profileViewModel.recordPostShare(livePost.id)
                    }
                }
                shareSheetPost = null
            },
            onDismiss = {
                sendingShareTargetKey = null
                shareErrorMessage = null
                shareSheetPost = null
            }
        )
    }

    controlsSheetPost?.let { targetPost ->
        val livePost = posts.firstOrNull { it.id == targetPost.id } ?: targetPost
        PostControlsSheet(
            post = livePost,
            onSaveControls = { hideLikes, hideComments, hideShares, allowComments, allowShare ->
                profileViewModel.updatePostControls(
                    postId = livePost.id,
                    hideLikeCount = hideLikes,
                    hideCommentCount = hideComments,
                    hideShareCount = hideShares,
                    allowComments = allowComments,
                    allowShare = allowShare
                ) {
                    controlsSheetPost = null
                }
            },
            onDismiss = { controlsSheetPost = null }
        )
    }

    deleteCandidate?.let { post ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text(strings.deletePost) },
            text = { Text(strings.deletePostConfirm) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePost(post)
                        deleteCandidate = null
                    }
                ) {
                    Text(strings.delete, color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
fun ProfilePostCard(
    post: ProfilePost,
    isOwner: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    onPhotoClick: (Int) -> Unit,
    onAuthorClick: (() -> Unit)? = null,
    onLikeClick: () -> Unit,
    onLikesCountClick: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onSaveClick: () -> Unit,
    onControlsClick: () -> Unit = {},
    onEditClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val photos = post.imageUrls
    val pagerState = rememberPagerState(pageCount = { photos.size.coerceAtLeast(1) })

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_post_card_${post.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Card Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .then(if (onAuthorClick != null) Modifier.clickable(onClick = onAuthorClick) else Modifier)
                ) {
                    UserAvatar(
                        photoUrl = post.authorPhotoUrl,
                        displayName = post.authorDisplayName,
                        size = 36.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = post.authorDisplayName.ifBlank { post.authorUsername },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            VerifiedAccountBadge(username = post.authorUsername, iconSize = 15.dp)
                        }
                        Text(
                            text = DateFormatUtils.formatChatListTime(post.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (isOwner) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onControlsClick,
                            modifier = Modifier.testTag("controls_post_${post.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Gönderi ayarları",
                                tint = Turquoise,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onEditClick,
                            modifier = Modifier.testTag("edit_post_${post.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = strings.editPost,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onDeleteClick,
                            modifier = Modifier.testTag("delete_post_${post.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = strings.deletePost,
                                tint = ErrorRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Single photo or swipeable photo carousel
            if (photos.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        AsyncImage(
                            model = photos[page],
                            contentDescription = post.title.ifBlank { strings.photo },
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { onPhotoClick(page) }
                        )
                    }
                    if (photos.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.62f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1}/${photos.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (photos.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(photos.size) { index ->
                            val active = pagerState.currentPage == index
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(if (active) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) PrimaryBlue
                                        else MaterialTheme.colorScheme.outlineVariant
                                    )
                            )
                        }
                    }
                }
            }

            if (post.title.isNotBlank() || post.description.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (post.title.isNotBlank()) {
                        Text(
                            text = post.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (post.description.isNotBlank()) {
                        Text(
                            text = post.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!post.allowComments || !post.allowShare) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!post.allowComments) {
                        PostLockBadge(text = "Yorumlar kapalı")
                    }
                    if (!post.allowShare) {
                        PostLockBadge(text = "Paylaşım kapalı")
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            // Interactive Action Bar: Like, Comment, Share, Save
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Like
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .padding(end = 4.dp)
                    ) {
                        IconButton(
                            onClick = onLikeClick,
                            modifier = Modifier.testTag("like_post_${post.id}")
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Beğen",
                                tint = if (isLiked) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        val likeText = when {
                            post.hideLikeCount && !isOwner -> null
                            post.hideLikeCount && isOwner -> "Gizli (${post.likesCount})"
                            else -> "${post.likesCount}"
                        }
                        if (likeText != null) {
                            Text(
                                text = likeText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isLiked) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clickable(onClick = onLikesCountClick)
                                    .padding(horizontal = 4.dp, vertical = 8.dp)
                                    .testTag("like_count_post_${post.id}")
                            )
                        }
                    }

                    // Comment
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onCommentClick)
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("comment_post_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubbleOutline,
                            contentDescription = "Yorumlar",
                            tint = if (post.allowComments) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(21.dp)
                        )
                        val commentText = when {
                            post.hideCommentCount && !isOwner -> null
                            post.hideCommentCount && isOwner -> "Gizli (${post.commentsCount})"
                            else -> "${post.commentsCount}"
                        }
                        if (commentText != null) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = commentText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Share
                    val shareAllowed = post.allowShare || isOwner
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .alpha(if (shareAllowed) 1f else 0.45f)
                            .clickable(onClick = onShareClick)
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("share_post_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Paylaş",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        val shareText = when {
                            !shareAllowed -> null
                            post.hideShareCount && !isOwner -> null
                            post.hideShareCount && isOwner -> "Gizli (${post.sharesCount})"
                            else -> "${post.sharesCount}"
                        }
                        if (shareText != null) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = shareText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Save Bookmark
                IconButton(
                    onClick = onSaveClick,
                    modifier = Modifier.testTag("save_post_${post.id}")
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (isSaved) "Kaydedilenlerden çıkar" else "Kaydet",
                        tint = if (isSaved) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PostLockBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = PurpleAccent.copy(alpha = 0.1f),
        border = BorderStroke(0.8.dp, PurpleAccent.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = PurpleAccent,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = PurpleAccent,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostComposerSheet(
    initialImages: List<String>,
    editingPost: ProfilePost? = null,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        images: List<String>,
        hideLikeCount: Boolean,
        hideCommentCount: Boolean,
        hideShareCount: Boolean,
        allowComments: Boolean,
        allowShare: Boolean
    ) -> Unit,
    onDeleteExisting: ((String) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()

    val images = remember(editingPost?.id, initialImages) {
        mutableStateListOf<String>().apply {
            addAll((editingPost?.imageUrls ?: initialImages).take(6))
        }
    }
    var title by remember(editingPost?.id) { mutableStateOf(editingPost?.title ?: "") }
    var description by remember(editingPost?.id) { mutableStateOf(editingPost?.description ?: "") }
    var hideLikeCount by remember(editingPost?.id) { mutableStateOf(editingPost?.hideLikeCount ?: false) }
    var hideCommentCount by remember(editingPost?.id) { mutableStateOf(editingPost?.hideCommentCount ?: false) }
    var hideShareCount by remember(editingPost?.id) { mutableStateOf(editingPost?.hideShareCount ?: false) }
    var allowComments by remember(editingPost?.id) { mutableStateOf(editingPost?.allowComments ?: true) }
    var allowShare by remember(editingPost?.id) { mutableStateOf(editingPost?.allowShare ?: true) }
    var isProcessingImages by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val remainingSlots = (6 - images.size).coerceAtLeast(0)
            val targets = uris.take(remainingSlots)
            if (targets.isNotEmpty()) {
                isProcessingImages = true
                scope.launch {
                    val encodedList = withContext(Dispatchers.IO) {
                        targets.mapNotNull { uri ->
                            MediaUtils.compressImageUriToDataUrl(
                                context = context,
                                uri = uri,
                                maxDimension = 640,
                                quality = 70,
                                maxBytes = 75_000
                            )
                        }
                    }
                    images.addAll(encodedList)
                    isProcessingImages = false
                }
            }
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
                .verticalScrollbar(scrollState)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Brush.linearGradient(listOf(PrimaryBlue, Turquoise))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (editingPost != null) strings.editPost else strings.sharePost,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${images.size}/6 ${strings.photo}",
                            style = MaterialTheme.typography.labelMedium,
                            color = PrimaryBlue
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close)
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                itemsIndexed(images) { index, imgUrl ->
                    Box(
                        modifier = Modifier
                            .size(width = 132.dp, height = 160.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        AsyncImage(
                            model = imgUrl,
                            contentDescription = "${strings.photo} ${index + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                if (index in images.indices) {
                                    images.removeAt(index)
                                }
                            },
                            shape = CircleShape,
                            color = ErrorRed.copy(alpha = 0.9f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(28.dp)
                                .testTag("remove_post_photo_$index")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = strings.delete,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (images.size > 1) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            val item = images.removeAt(index)
                                            images.add(index - 1, item)
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                        contentDescription = null,
                                        tint = Color.White
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (index < images.lastIndex) {
                                            val item = images.removeAt(index)
                                            images.add(index + 1, item)
                                        }
                                    },
                                    enabled = index < images.lastIndex,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                if (images.size < 6) {
                    item {
                        Surface(
                            onClick = {
                                multiPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = PrimaryBlue.copy(alpha = 0.08f),
                            border = BorderStroke(1.5.dp, PrimaryBlue.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .size(width = 120.dp, height = 160.dp)
                                .testTag("post_add_more_photos_button")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (isProcessingImages) {
                                    CircularProgressIndicator(modifier = Modifier.size(26.dp))
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = strings.addMorePhotos,
                                        tint = PrimaryBlue,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (images.isEmpty()) strings.selectPhotosFromGallery else strings.addMorePhotos,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PrimaryBlue,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 140) title = it },
                label = { Text(strings.postTitleLabel) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 1000) description = it },
                label = { Text(strings.postDescriptionLabel) },
                minLines = 3,
                maxLines = 5,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_description_input")
            )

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
                    onSave(
                        title,
                        description,
                        images.toList(),
                        hideLikeCount,
                        hideCommentCount,
                        hideShareCount,
                        allowComments,
                        allowShare
                    )
                },
                enabled = images.isNotEmpty() && !isProcessingImages,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("post_save_button")
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (editingPost != null) strings.save else strings.publish,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (editingPost != null && onDeleteExisting != null) {
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("post_editor_delete_button")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.deletePost, color = ErrorRed)
                }
            }
        }
    }

    if (showDeleteConfirm && editingPost != null && onDeleteExisting != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.deletePost) },
            text = { Text(strings.deletePostConfirm) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteExisting(editingPost.id)
                    }
                ) {
                    Text(strings.delete, color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}
