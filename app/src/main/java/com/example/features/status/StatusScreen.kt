package com.example.features.status

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.MusicDisplayStyle
import com.example.core.model.PublicProfile
import com.example.core.model.StatusPrivacy
import com.example.core.model.StatusStory
import com.example.core.model.StatusType
import com.example.core.model.UiState
import com.example.core.model.UserSettings
import com.example.core.model.safeEnum
import com.example.core.util.DateFormatUtils
import com.example.core.util.GifStudioUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GradientIconBadge
import com.example.ui.components.SkeletonListPlaceholder
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise

private enum class StatusFeedFilter(val label: String) {
    ALL("Tümü"),
    UNSEEN("Yeni")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusScreen(
    statusViewModel: StatusViewModel,
    myProfile: PublicProfile?,
    followerUids: List<String>,
    myFollowingUids: Set<String> = emptySet(),
    blockedUids: Set<String> = emptySet(),
    settings: UserSettings,
    directoryProfiles: List<PublicProfile> = emptyList(),
    pendingQuestionReply: com.example.core.model.StatusQuestionResponse? = null,
    onConsumePendingQuestionReply: () -> Unit = {},
    onOpenStatusViewer: (groups: List<StatusAuthorGroup>, authorUid: String, startStoryIndex: Int) -> Unit = { _, _, _ -> },
    onComposerVisibilityChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val statusesState by statusViewModel.statusesState.collectAsStateWithLifecycle()
    val viewedStatusIds by statusViewModel.viewedStatusIds.collectAsStateWithLifecycle()
    val isPublishing by statusViewModel.isPublishing.collectAsStateWithLifecycle()
    val uid = statusViewModel.currentUserId

    var showComposer by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showComposer) {
        onComposerVisibilityChanged(showComposer)
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onComposerVisibilityChanged(false) }
    }
    var composerLaunchActionName by rememberSaveable { mutableStateOf(StatusComposerLaunchAction.NONE.name) }
    var selectedFilter by rememberSaveable { mutableStateOf(StatusFeedFilter.ALL.name) }
    var activeQuestionReply by remember { mutableStateOf<com.example.core.model.StatusQuestionResponse?>(null) }

    LaunchedEffect(pendingQuestionReply?.id) {
        if (pendingQuestionReply != null) {
            activeQuestionReply = pendingQuestionReply
            composerLaunchActionName = StatusComposerLaunchAction.NONE.name
            showComposer = true
            onConsumePendingQuestionReply()
        }
    }

    val allStories = (statusesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(allStories) {
        if (allStories.isNotEmpty()) {
            statusViewModel.syncViewedStates(context, allStories)
        }
    }

    val openComposer: (StatusComposerLaunchAction) -> Unit = { action ->
        composerLaunchActionName = action.name
        showComposer = true
    }

    if (showComposer) {
        val candidateProfiles = remember(directoryProfiles, uid) {
            directoryProfiles.filter { it.uid != uid && !it.accountFrozen }
        }
        VerticalStatusComposerScreen(
            defaultPrivacy = safeEnum(settings.statusPrivacyDefault, StatusPrivacy.PUBLIC),
            initialLaunchAction = safeEnum(composerLaunchActionName, StatusComposerLaunchAction.NONE),
            isPublishing = isPublishing,
            followerUids = followerUids,
            candidateProfiles = candidateProfiles,
            initialQuestionReply = activeQuestionReply,
            onBack = {
                showComposer = false
                activeQuestionReply = null
                composerLaunchActionName = StatusComposerLaunchAction.NONE.name
            },
            onPublishText = { text, fontSize, textColorHex, bgHex, align, pos, privacy, selectedAudienceUids, textScale, textOffsetX, textOffsetY, durationSec, music, overlays, pollQuestion, pollOptions, pollOffsetX, pollOffsetY, pollScale, allowShare, questionDraft ->
                val me = myProfile ?: run {
                    statusViewModel.showFeedback("Profil bilgisi yükleniyor, lütfen tekrar deneyin.")
                    return@VerticalStatusComposerScreen
                }
                statusViewModel.publishTextStatus(
                    author = me,
                    text = text,
                    fontSizeSp = fontSize,
                    textColorHex = textColorHex,
                    backgroundColorHex = bgHex,
                    textAlign = align,
                    textPosition = pos,
                    privacy = privacy,
                    followerUids = followerUids,
                    selectedAudienceUids = selectedAudienceUids,
                    textScale = textScale.toDouble(),
                    textOffsetX = textOffsetX.toDouble(),
                    textOffsetY = textOffsetY.toDouble(),
                    durationSec = durationSec,
                    music = music,
                    overlays = overlays,
                    pollQuestion = pollQuestion,
                    pollOptions = pollOptions,
                    pollOffsetX = pollOffsetX.toDouble(),
                    pollOffsetY = pollOffsetY.toDouble(),
                    pollScale = pollScale.toDouble(),
                    questionBoxPrompt = questionDraft.boxPrompt,
                    questionBoxOffsetX = questionDraft.boxOffsetX.toDouble(),
                    questionBoxOffsetY = questionDraft.boxOffsetY.toDouble(),
                    questionBoxScale = questionDraft.boxScale.toDouble(),
                    questionReplyPrompt = questionDraft.replyPrompt,
                    questionReplyText = questionDraft.replyText,
                    questionReplyAuthorName = questionDraft.replyAuthorName,
                    questionReplyOffsetX = questionDraft.replyOffsetX.toDouble(),
                    questionReplyOffsetY = questionDraft.replyOffsetY.toDouble(),
                    questionReplyScale = questionDraft.replyScale.toDouble(),
                    allowShare = allowShare
                ) {
                    showComposer = false
                    activeQuestionReply = null
                    composerLaunchActionName = StatusComposerLaunchAction.NONE.name
                }
            },
            onPublishMedia = { type, caption, mediaUrl, privacy, selectedAudienceUids, textColorHex, bgHex, fontSize, mediaScale, mediaOffsetX, mediaOffsetY, textScale, textOffsetX, textOffsetY, durationSec, music, overlays, pollQuestion, pollOptions, pollOffsetX, pollOffsetY, pollScale, allowShare, questionDraft ->
                val me = myProfile ?: run {
                    statusViewModel.showFeedback("Profil bilgisi yükleniyor, lütfen tekrar deneyin.")
                    return@VerticalStatusComposerScreen
                }
                statusViewModel.publishMediaStatus(
                    author = me,
                    type = type,
                    caption = caption,
                    mediaUrl = mediaUrl,
                    privacy = privacy,
                    followerUids = followerUids,
                    selectedAudienceUids = selectedAudienceUids,
                    textColorHex = textColorHex,
                    backgroundColorHex = bgHex,
                    fontSizeSp = fontSize,
                    mediaScale = mediaScale.toDouble(),
                    mediaOffsetX = mediaOffsetX.toDouble(),
                    mediaOffsetY = mediaOffsetY.toDouble(),
                    textScale = textScale.toDouble(),
                    textOffsetX = textOffsetX.toDouble(),
                    textOffsetY = textOffsetY.toDouble(),
                    durationSec = durationSec,
                    music = music,
                    overlays = overlays,
                    pollQuestion = pollQuestion,
                    pollOptions = pollOptions,
                    pollOffsetX = pollOffsetX.toDouble(),
                    pollOffsetY = pollOffsetY.toDouble(),
                    pollScale = pollScale.toDouble(),
                    questionBoxPrompt = questionDraft.boxPrompt,
                    questionBoxOffsetX = questionDraft.boxOffsetX.toDouble(),
                    questionBoxOffsetY = questionDraft.boxOffsetY.toDouble(),
                    questionBoxScale = questionDraft.boxScale.toDouble(),
                    questionReplyPrompt = questionDraft.replyPrompt,
                    questionReplyText = questionDraft.replyText,
                    questionReplyAuthorName = questionDraft.replyAuthorName,
                    questionReplyOffsetX = questionDraft.replyOffsetX.toDouble(),
                    questionReplyOffsetY = questionDraft.replyOffsetY.toDouble(),
                    questionReplyScale = questionDraft.replyScale.toDouble(),
                    allowShare = allowShare
                ) {
                    showComposer = false
                    activeQuestionReply = null
                    composerLaunchActionName = StatusComposerLaunchAction.NONE.name
                }
            }
        )
        return
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GradientIconBadge(
                            icon = Icons.Rounded.AutoStories,
                            gradientColors = listOf(Turquoise, PrimaryBlue),
                            size = 32.dp,
                            iconSize = 18.dp,
                            cornerRadius = 10.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.statusTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            Surface(
                onClick = { openComposer(StatusComposerLaunchAction.NONE) },
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 6.dp,
                color = Color.Transparent,
                modifier = Modifier
                    .size(58.dp)
                    .testTag("add_status_fab")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(Turquoise, PrimaryBlue))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddAPhoto,
                        contentDescription = strings.addStatus,
                        tint = Color.White,
                        modifier = Modifier.size(25.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        when (val state = statusesState) {
            is UiState.Loading -> SkeletonListPlaceholder(count = 5, modifier = Modifier.padding(innerPadding))
            is UiState.Error -> {
                EmptyStateView(
                    icon = Icons.Rounded.AutoStories,
                    title = strings.noStatusesTitle,
                    subtitle = state.message,
                    modifier = Modifier.padding(innerPadding)
                )
            }
            is UiState.Success -> {
                val activeProfileByUid = remember(directoryProfiles, myProfile) {
                    (directoryProfiles + listOfNotNull(myProfile))
                        .filter { !it.accountFrozen }
                        .associateBy { it.uid }
                }
                val activeFeedStories = remember(state.data, directoryProfiles, activeProfileByUid, uid) {
                    if (directoryProfiles.isEmpty()) {
                        state.data
                    } else {
                        state.data.filter { it.authorUid == uid || it.authorUid in activeProfileByUid }
                    }
                }
                val authorGroups = remember(
                    activeFeedStories,
                    uid,
                    myFollowingUids,
                    activeProfileByUid,
                    blockedUids,
                    viewedStatusIds
                ) {
                    buildFeedAuthorStatusGroups(
                        stories = activeFeedStories,
                        currentUid = uid,
                        myFollowingUids = myFollowingUids,
                        profileByUid = activeProfileByUid,
                        blockedUids = blockedUids,
                        viewedIds = viewedStatusIds
                    )
                }
                val myGroup = authorGroups.firstOrNull { it.isOwn }
                val otherGroups = authorGroups.filter { !it.isOwn }
                val activeFilter = safeEnum(selectedFilter, StatusFeedFilter.ALL)

                val filteredGroups = remember(otherGroups, activeFilter) {
                    when (activeFilter) {
                        StatusFeedFilter.ALL -> otherGroups
                        StatusFeedFilter.UNSEEN -> otherGroups.filter { it.hasUnseen }
                    }
                }

                val feedListState = rememberLazyListState()

                LazyColumn(
                    state = feedListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .lazyListScrollbar(feedListState),
                    contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 88.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Quick-create Studio Card (GIF, Emoji, Yazı, Fotoğraf, Müzik, Anket)
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (myGroup != null) {
                                                onOpenStatusViewer(authorGroups, uid, myGroup.firstUnseenIndex)
                                            } else {
                                                openComposer(StatusComposerLaunchAction.NONE)
                                            }
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box {
                                        UserAvatar(
                                            photoUrl = myProfile?.photoUrl,
                                            displayName = myProfile?.displayName ?: strings.myStatus,
                                            size = 52.dp,
                                            hasUnseenStory = myGroup?.hasUnseen == true,
                                            hasSeenStory = myGroup != null && !myGroup.hasUnseen
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(PrimaryBlue)
                                                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                                .clickable { openComposer(StatusComposerLaunchAction.NONE) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = strings.addStatus,
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (myGroup == null) strings.myStatus else "${strings.myStatus} (${myGroup.stories.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (myGroup == null) {
                                                "Fotoğraf, GIF, emoji, yazı, müzik veya anket paylaş"
                                            } else if (myGroup.hasUnseen) {
                                                "${myGroup.stories.size} aktif durum • İzlemek için dokun"
                                            } else {
                                                "${myGroup.stories.size} aktif durum • Tümü görüntülendi"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = { openComposer(StatusComposerLaunchAction.NONE) },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.testTag("add_status_header_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddAPhoto,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Tasarla",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Horizontal Story Ring Strip — ONLY own + followed accounts, 1 ring per user
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.recentStories,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (otherGroups.isNotEmpty()) {
                                val unseenAuthorCount = otherGroups.count { it.hasUnseen }
                                Text(
                                    text = if (unseenAuthorCount > 0) "$unseenAuthorCount yeni kişi" else "${otherGroups.size} kişi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (unseenAuthorCount > 0) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            item {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(74.dp)
                                        .clickable {
                                            if (myGroup != null) {
                                                onOpenStatusViewer(authorGroups, uid, myGroup.firstUnseenIndex)
                                            } else {
                                                openComposer(StatusComposerLaunchAction.NONE)
                                            }
                                        }
                                        .testTag("story_ring_own")
                                ) {
                                    Box {
                                        UserAvatar(
                                            photoUrl = myProfile?.photoUrl,
                                            displayName = myProfile?.displayName ?: strings.myStatus,
                                            size = 62.dp,
                                            hasUnseenStory = myGroup?.hasUnseen == true,
                                            hasSeenStory = myGroup != null && !myGroup.hasUnseen
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(PrimaryBlue)
                                                .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                                                .clickable { openComposer(StatusComposerLaunchAction.NONE) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = strings.addStatus,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = strings.myStatus,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            items(otherGroups, key = { it.authorUid }) { group ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(74.dp)
                                        .clickable {
                                            onOpenStatusViewer(authorGroups, group.authorUid, group.firstUnseenIndex)
                                        }
                                        .testTag("story_ring_${group.authorUid}")
                                ) {
                                    Box {
                                        UserAvatar(
                                            photoUrl = group.authorPhotoUrl,
                                            displayName = group.authorDisplayName,
                                            size = 62.dp,
                                            hasUnseenStory = group.hasUnseen,
                                            hasSeenStory = !group.hasUnseen
                                        )
                                        if (group.stories.size > 1) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (group.hasUnseen) PrimaryBlue else MaterialTheme.colorScheme.surfaceVariant,
                                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.background),
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .size(21.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = (if (group.hasUnseen) group.unseenCount else group.stories.size).toString(),
                                                        color = if (group.hasUnseen) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = group.authorDisplayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (group.hasUnseen) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (group.hasUnseen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Two-part Filter Bar (Tümü / Yeni)
                    if (otherGroups.isNotEmpty()) {
                        item {
                            val unseenGroupsCount = remember(otherGroups) { otherGroups.count { it.hasUnseen } }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    StatusFeedFilter.entries.forEach { filter ->
                                        val selected = activeFilter == filter
                                        val count = if (filter == StatusFeedFilter.ALL) otherGroups.size else unseenGroupsCount
                                        Surface(
                                            onClick = { selectedFilter = filter.name },
                                            shape = RoundedCornerShape(11.dp),
                                            color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                            tonalElevation = if (selected) 2.dp else 0.dp,
                                            shadowElevation = if (selected) 1.dp else 0.dp,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("status_filter_${filter.name.lowercase()}")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = filter.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selected) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (count > 0) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = if (selected) PrimaryBlue.copy(alpha = 0.14f)
                                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f)
                                                    ) {
                                                        Text(
                                                            text = count.toString(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (selected) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (authorGroups.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.AutoStories,
                                title = strings.noStatusesTitle,
                                subtitle = strings.noStatusesSubtitle,
                                actionLabel = strings.shareFirstStatus,
                                onActionClick = { openComposer(StatusComposerLaunchAction.NONE) }
                            )
                        }
                    } else if (otherGroups.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.AutoStories,
                                title = "Takip ettiğiniz kişiler henüz durum paylaşmadı",
                                subtitle = "Takip ettiğiniz kişiler durum paylaştığında burada her kişi için tek bir grup halinde görünür.",
                                actionLabel = strings.addStatus,
                                onActionClick = { openComposer(StatusComposerLaunchAction.NONE) }
                            )
                        }
                    } else if (filteredGroups.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.AutoStories,
                                title = "Bu filtrede durum yok",
                                subtitle = "Farklı bir kategori seçebilir veya kendi durumunu oluşturabilirsin."
                            )
                        }
                    } else {
                        item {
                            Text(
                                text = "Takip Edilen Durumlar (${filteredGroups.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(filteredGroups, key = { it.authorUid }) { group ->
                            StatusGroupPreviewCard(
                                group = group,
                                onClick = {
                                    onOpenStatusViewer(authorGroups, group.authorUid, group.firstUnseenIndex)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusGroupPreviewCard(
    group: StatusAuthorGroup,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val latestStory = group.stories.last()
    val totalLikes = group.stories.sumOf { it.likesCount }
    val totalComments = group.stories.sumOf { it.commentsCount }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = if (group.hasUnseen) {
            BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.25f))
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("status_group_card_${group.authorUid}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                photoUrl = group.authorPhotoUrl,
                displayName = group.authorDisplayName,
                size = 52.dp,
                hasUnseenStory = group.hasUnseen,
                hasSeenStory = !group.hasUnseen
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = group.authorDisplayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (group.hasUnseen) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    VerifiedAccountBadge(
                        username = group.authorUsername,
                        iconSize = 16.dp
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val hasPoll = latestStory.pollQuestion.isNotBlank() && latestStory.pollOptions.size >= 2
                    val hasQuestionBox = latestStory.questionBoxPrompt.isNotBlank()
                    val hasQuestionReply = latestStory.questionReplyText.isNotBlank()
                    val hasGifOverlay = latestStory.overlays.any { it.kind == "GIF" }
                    val isGifMedia = latestStory.statusType == StatusType.IMAGE.name &&
                        StatusGifCache.isAnimatedGifDataUrl(latestStory.mediaUrl)
                    val typeIcon = when {
                        hasPoll && latestStory.statusType == StatusType.TEXT.name -> Icons.Rounded.Poll
                        hasGifOverlay || isGifMedia -> Icons.Rounded.GifBox
                        latestStory.statusType == StatusType.IMAGE.name -> Icons.Rounded.PhotoCamera
                        latestStory.statusType == StatusType.VIDEO.name -> Icons.Rounded.Videocam
                        else -> Icons.Rounded.TextFields
                    }
                    GradientIconBadge(
                        icon = typeIcon,
                        gradientColors = if (group.hasUnseen) listOf(PrimaryBlue, Turquoise) else listOf(Color(0xFF94A3B8), Color(0xFF64748B)),
                        size = 20.dp,
                        iconSize = 12.dp,
                        cornerRadius = 6.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val overlayPreview = latestStory.overlays
                        .filter { it.kind != "GIF" }
                        .joinToString(" ") { it.text }
                        .trim()
                    Text(
                        text = when {
                            hasQuestionReply -> "Yanıt: ${latestStory.questionReplyText}"
                            hasQuestionBox -> "Soru: ${latestStory.questionBoxPrompt}"
                            hasPoll -> "Anket: ${latestStory.pollQuestion}"
                            latestStory.textContent.isNotBlank() -> latestStory.textContent
                            overlayPreview.isNotBlank() -> overlayPreview
                            isGifMedia || hasGifOverlay -> "GIF durumu"
                            latestStory.statusType == StatusType.IMAGE.name -> strings.photo
                            latestStory.statusType == StatusType.VIDEO.name -> strings.video
                            else -> strings.statusTitle
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (group.hasUnseen) PrimaryBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = if (group.hasUnseen) {
                                "${group.unseenCount} yeni • ${group.stories.size} durum"
                            } else {
                                "Görüldü • ${group.stories.size} durum"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (group.hasUnseen) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = DateFormatUtils.formatChatListTime(latestStory.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (latestStory.musicVideoId.isNotBlank() && latestStory.musicTitle.isNotBlank()) {
                    val isMusicHidden = latestStory.musicDisplayStyle == MusicDisplayStyle.HIDDEN.name
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isMusicHidden) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = PurpleAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (isMusicHidden) "Sesli durum" else latestStory.musicTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = PurpleAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusMiniThumbnail(story = latestStory, context = context)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = Color(0xFFFF5C7C),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = totalLikes.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = totalComments.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusMiniThumbnail(
    story: StatusStory,
    context: android.content.Context
) {
    val gifOverlay = story.overlays.firstOrNull { it.kind == "GIF" && it.text.isNotBlank() }
    val previewImageUrl = when {
        story.statusType == StatusType.IMAGE.name && story.mediaUrl.isNotBlank() -> story.mediaUrl
        story.musicArtworkUrl.isNotBlank() && gifOverlay == null -> story.musicArtworkUrl
        else -> ""
    }
    Box(
        modifier = Modifier
            .size(width = 42.dp, height = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(parseColorSafe(story.backgroundColorHex, Color(0xFF1E293B))),
        contentAlignment = Alignment.Center
    ) {
        if (previewImageUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(GifStudioUtils.toCoilGifModel(previewImageUrl))
                    .crossfade(true)
                    .build(),
                contentDescription = "Durum önizleme",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (gifOverlay != null) {
            StatusGifOverlayImage(
                gifValue = gifOverlay.text,
                contentDescription = "Durum GIF önizleme",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val previewText = story.textContent.ifBlank {
                story.overlays.firstOrNull { it.text.isNotBlank() }?.text.orEmpty()
            }.ifBlank {
                story.pollQuestion
            }
            if (story.statusType == StatusType.VIDEO.name) {
                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            } else {
                Text(
                    text = previewText.ifBlank { "✨" },
                    color = Color.White,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(3.dp)
                )
            }
        }
    }
}
