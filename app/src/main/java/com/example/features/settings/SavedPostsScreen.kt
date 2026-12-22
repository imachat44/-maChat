package com.example.features.settings

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.ChatRoom
import com.example.core.model.ProfilePost
import com.example.core.model.PublicProfile
import com.example.core.util.PostShareLinkUtils
import com.example.features.profile.PostCommentsSheet
import com.example.features.profile.PostComposerSheet
import com.example.features.profile.PostControlsSheet
import com.example.features.profile.PostLikesSheet
import com.example.features.profile.PostPhotoViewerDialog
import com.example.features.profile.PostShareSheet
import com.example.features.profile.ProfilePostCard
import com.example.features.profile.ProfileViewModel
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GradientIconBadge
import com.example.ui.components.ImeAwareBackHandler
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedPostsScreen(
    profileViewModel: ProfileViewModel,
    availableChats: List<ChatRoom>,
    onSharePostToChat: (ChatRoom, ProfilePost, String, (Boolean, String?) -> Unit) -> Unit,
    onSharePostToUser: (PublicProfile, ProfilePost, String, (Boolean, String?) -> Unit) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    ImeAwareBackHandler { onBack() }
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val listState = rememberLazyListState()

    val savedPosts by profileViewModel.savedPosts.collectAsStateWithLifecycle()
    val savedPostIds by profileViewModel.savedPostIds.collectAsStateWithLifecycle()
    val directoryProfiles by profileViewModel.directoryProfiles.collectAsStateWithLifecycle()
    val blockedUsers by profileViewModel.blockedUsers.collectAsStateWithLifecycle()
    val blockedUids = remember(blockedUsers) { blockedUsers.map { it.blockedUid }.toSet() }

    var viewerPost by remember { mutableStateOf<ProfilePost?>(null) }
    var viewerInitialPage by remember { mutableIntStateOf(0) }
    var likesSheetPost by remember { mutableStateOf<ProfilePost?>(null) }
    var commentsSheetPost by remember { mutableStateOf<ProfilePost?>(null) }
    var shareSheetPost by remember { mutableStateOf<ProfilePost?>(null) }
    var sendingShareTargetKey by remember { mutableStateOf<String?>(null) }
    var shareErrorMessage by remember { mutableStateOf<String?>(null) }
    var controlsSheetPost by remember { mutableStateOf<ProfilePost?>(null) }
    var editingPost by remember { mutableStateOf<ProfilePost?>(null) }
    var deleteCandidate by remember { mutableStateOf<ProfilePost?>(null) }

    Scaffold(
        modifier = modifier.testTag("saved_posts_screen"),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("saved_posts_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.back
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GradientIconBadge(
                            icon = Icons.Rounded.Bookmarks,
                            gradientColors = listOf(Color(0xFFEC4899), PurpleAccent),
                            size = 32.dp,
                            iconSize = 18.dp,
                            cornerRadius = 10.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.catSaved,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${savedPosts.size} gönderi",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (savedPosts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    icon = Icons.Rounded.Bookmarks,
                    title = "Henüz kaydedilen gönderi yok",
                    subtitle = "Profillerde gördüğün gönderilerin altındaki kaydet simgesine dokunarak burada saklayabilirsin."
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .lazyListScrollbar(listState),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(savedPosts, key = { it.postId.ifBlank { it.id } }) { savedItem ->
                    val targetPostId = savedItem.postId.ifBlank { savedItem.id }
                    val livePost by remember(targetPostId) {
                        profileViewModel.observePost(targetPostId)
                    }.collectAsStateWithLifecycle(null)

                    val authorProfile = remember(directoryProfiles, savedItem.authorUid, livePost?.authorUid) {
                        val targetUid = livePost?.authorUid?.ifBlank { savedItem.authorUid } ?: savedItem.authorUid
                        directoryProfiles.firstOrNull { it.uid == targetUid }
                    }
                    val targetAuthorUid = livePost?.authorUid?.ifBlank { savedItem.authorUid } ?: savedItem.authorUid
                    val authorUnavailable = authorProfile?.accountFrozen == true ||
                        (directoryProfiles.isNotEmpty() &&
                            targetAuthorUid != profileViewModel.currentUserId &&
                            authorProfile == null)

                    val activePost = livePost
                    if (activePost == null || authorUnavailable) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.VisibilityOff,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = savedItem.title.ifBlank { "Gönderi artık kullanılamıyor" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (savedItem.authorUsername.isNotBlank()) {
                                                "@${savedItem.authorUsername} • Silinmiş veya gizlenmiş"
                                            } else {
                                                "Bu gönderi silinmiş veya hesaba erişilemiyor."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { profileViewModel.removeSavedPost(targetPostId) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.BookmarkRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Kaydedilenlerden Kaldır")
                                }
                            }
                        }
                    } else {
                        val isOwner = activePost.authorUid == profileViewModel.currentUserId
                        val likes by remember(activePost.id) {
                            profileViewModel.observePostLikes(activePost.id)
                        }.collectAsStateWithLifecycle(emptyList())
                        val isLiked = likes.any { it.likerUid == profileViewModel.currentUserId }
                        val isSaved = activePost.id in savedPostIds

                        ProfilePostCard(
                            post = activePost,
                            isOwner = isOwner,
                            isLiked = isLiked,
                            isSaved = isSaved,
                            onPhotoClick = { pageIndex ->
                                viewerPost = activePost
                                viewerInitialPage = pageIndex
                            },
                            onAuthorClick = {
                                if (activePost.authorUid.isNotBlank() && activePost.authorUid != profileViewModel.currentUserId) {
                                    onOpenUserProfile(activePost.authorUid)
                                }
                            },
                            onLikeClick = { profileViewModel.togglePostLike(activePost) },
                            onLikesCountClick = {
                                if (isOwner || !activePost.hideLikeCount) {
                                    likesSheetPost = activePost
                                }
                            },
                            onCommentClick = { commentsSheetPost = activePost },
                            onShareClick = {
                                if (activePost.allowShare || isOwner) {
                                    sendingShareTargetKey = null
                                    shareErrorMessage = null
                                    shareSheetPost = activePost
                                } else {
                                    profileViewModel.showFeedback("Bu gönderide paylaşım kapatılmış.")
                                }
                            },
                            onSaveClick = { profileViewModel.toggleSavePost(activePost) },
                            onControlsClick = { controlsSheetPost = activePost },
                            onEditClick = { editingPost = activePost },
                            onDeleteClick = { deleteCandidate = activePost }
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    viewerPost?.let { post ->
        PostPhotoViewerDialog(
            post = post,
            initialPage = viewerInitialPage,
            onDismiss = { viewerPost = null }
        )
    }

    likesSheetPost?.let { targetPost ->
        val livePost by remember(targetPost.id) {
            profileViewModel.observePost(targetPost.id)
        }.collectAsStateWithLifecycle(targetPost)
        val effectivePost = livePost ?: targetPost
        val likes by remember(effectivePost.id) {
            profileViewModel.observePostLikes(effectivePost.id)
        }.collectAsStateWithLifecycle(emptyList())
        PostLikesSheet(
            likes = likes,
            onUserClick = { uid ->
                likesSheetPost = null
                if (uid != profileViewModel.currentUserId) {
                    onOpenUserProfile(uid)
                }
            },
            onDismiss = { likesSheetPost = null }
        )
    }

    commentsSheetPost?.let { targetPost ->
        val livePost by remember(targetPost.id) {
            profileViewModel.observePost(targetPost.id)
        }.collectAsStateWithLifecycle(targetPost)
        val effectivePost = livePost ?: targetPost
        val isOwner = effectivePost.authorUid == profileViewModel.currentUserId
        val comments by remember(effectivePost.id) {
            profileViewModel.observePostComments(effectivePost.id)
        }.collectAsStateWithLifecycle(emptyList())
        PostCommentsSheet(
            post = effectivePost,
            isOwner = isOwner,
            currentUserId = profileViewModel.currentUserId,
            comments = comments,
            onSendComment = { text -> profileViewModel.addPostComment(effectivePost, text) },
            onDeleteComment = { commentId -> profileViewModel.deletePostComment(effectivePost.id, commentId) },
            onUserClick = { uid ->
                commentsSheetPost = null
                if (uid != profileViewModel.currentUserId) {
                    onOpenUserProfile(uid)
                }
            },
            onDismiss = { commentsSheetPost = null }
        )
    }

    shareSheetPost?.let { targetPost ->
        val livePost by remember(targetPost.id) {
            profileViewModel.observePost(targetPost.id)
        }.collectAsStateWithLifecycle(targetPost)
        val effectivePost = livePost ?: targetPost
        PostShareSheet(
            post = effectivePost,
            currentUserId = profileViewModel.currentUserId,
            chats = availableChats,
            directoryProfiles = directoryProfiles,
            blockedUids = blockedUids,
            sendingTargetKey = sendingShareTargetKey,
            errorMessage = shareErrorMessage,
            onShareToChat = { room, note ->
                sendingShareTargetKey = "chat_${room.id}"
                shareErrorMessage = null
                onSharePostToChat(room, effectivePost, note) { ok, err ->
                    sendingShareTargetKey = null
                    if (ok) {
                        profileViewModel.recordPostShare(effectivePost.id)
                        shareSheetPost = null
                    } else {
                        shareErrorMessage = err ?: "Gönderi paylaşılamadı."
                    }
                }
            },
            onShareToUser = { user, note ->
                sendingShareTargetKey = "user_${user.uid}"
                shareErrorMessage = null
                onSharePostToUser(user, effectivePost, note) { ok, err ->
                    sendingShareTargetKey = null
                    if (ok) {
                        profileViewModel.recordPostShare(effectivePost.id)
                        shareSheetPost = null
                    } else {
                        shareErrorMessage = err ?: "Gönderi paylaşılamadı."
                    }
                }
            },
            onSystemShare = {
                val postUrl = PostShareLinkUtils.buildPostUrl(effectivePost.id)
                if (postUrl.isNotBlank()) {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, postUrl)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(sendIntent, "Gönderi Bağlantısını Paylaş"))
                        profileViewModel.recordPostShare(effectivePost.id)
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
        val livePost by remember(targetPost.id) {
            profileViewModel.observePost(targetPost.id)
        }.collectAsStateWithLifecycle(targetPost)
        val effectivePost = livePost ?: targetPost
        PostControlsSheet(
            post = effectivePost,
            onSaveControls = { hideLikes, hideComments, hideShares, allowComments, allowShare ->
                profileViewModel.updatePostControls(
                    postId = effectivePost.id,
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

    editingPost?.let { targetEdit ->
        PostComposerSheet(
            initialImages = targetEdit.imageUrls,
            editingPost = targetEdit,
            onDismiss = { editingPost = null },
            onSave = { title, description, images, hideLikes, hideComments, hideShares, allowComments, allowShare ->
                profileViewModel.updatePost(
                    postId = targetEdit.id,
                    title = title,
                    description = description,
                    imageUrls = images,
                    hideLikeCount = hideLikes,
                    hideCommentCount = hideComments,
                    hideShareCount = hideShares,
                    allowComments = allowComments,
                    allowShare = allowShare
                ) {
                    editingPost = null
                }
            },
            onDeleteExisting = { postId ->
                profileViewModel.deletePost(postId) {
                    editingPost = null
                }
            }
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
                        profileViewModel.deletePost(post.id)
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
