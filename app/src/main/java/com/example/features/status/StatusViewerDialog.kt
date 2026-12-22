package com.example.features.status

import android.content.Intent
import android.net.Uri
import android.view.TextureView
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.ChatRoom
import com.example.core.model.MusicDisplayStyle
import com.example.core.model.PublicProfile
import com.example.core.model.StatusComment
import com.example.core.model.StatusLike
import com.example.core.model.StatusQuestionResponse
import com.example.core.model.StatusStory
import com.example.core.model.StatusType
import com.example.core.model.StatusView
import com.example.core.model.TextAlignOption
import com.example.core.model.TextPositionOption
import com.example.core.model.safeEnum
import com.example.core.util.DateFormatUtils
import com.example.core.util.GifStudioUtils
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.ModalSheetImeBackHandler
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.imeAwareDialogProperties
import com.example.ui.components.nonDismissingModalSheetProperties
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MIN_STATUS_VIEW_DURATION_SEC = 30

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusViewerDialog(
    groups: List<StatusAuthorGroup>,
    initialGroupIndex: Int,
    initialStoryIndex: Int,
    currentUid: String,
    myProfile: PublicProfile?,
    statusViewModel: StatusViewModel,
    chats: List<ChatRoom>,
    directoryProfiles: List<PublicProfile>,
    onShareToChat: (ChatRoom, StatusStory, String, (Boolean) -> Unit) -> Unit,
    onShareToUser: (PublicProfile, StatusStory, String, (Boolean) -> Unit) -> Unit,
    onReplyToChat: (StatusStory, PublicProfile, String) -> Unit,
    onShareQuestionResponseToStatus: (StatusQuestionResponse) -> Unit = {},
    onReplyQuestionInChat: (StatusQuestionResponse, replyText: String) -> Unit = { _, _ -> },
    onOpenAuthorProfile: (authorUid: String, currentGroupAuthorUid: String, currentStoryIndex: Int) -> Unit = { _, _, _ -> },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current

    var currentGroupIndex by remember(initialGroupIndex, groups.size) {
        mutableIntStateOf(initialGroupIndex.coerceIn(0, (groups.size - 1).coerceAtLeast(0)))
    }
    var currentStoryIndex by remember(initialGroupIndex, initialStoryIndex) {
        mutableIntStateOf(initialStoryIndex.coerceAtLeast(0))
    }
    var transitionDirection by remember { mutableIntStateOf(1) }

    val activeGroup = groups.getOrNull(currentGroupIndex)
    val safeStoryIdx = if (activeGroup != null && activeGroup.stories.isNotEmpty()) {
        currentStoryIndex.coerceIn(0, activeGroup.stories.lastIndex)
    } else 0
    val story = activeGroup?.stories?.getOrNull(safeStoryIdx)

    LaunchedEffect(activeGroup, story) {
        if (activeGroup == null || story == null) {
            onDismiss()
        }
    }
    if (activeGroup == null || story == null) return

    val viewsFlow = remember(story.id, story.authorUid, statusViewModel) {
        statusViewModel.observeViews(story.id, story.authorUid)
    }
    val likesFlow = remember(story.id, story.visibilityPublic, story.authorUid, statusViewModel) {
        statusViewModel.observeLikes(story.id, story.visibilityPublic, story.authorUid)
    }
    val commentsFlow = remember(story.id, story.visibilityPublic, story.authorUid, statusViewModel) {
        statusViewModel.observeComments(story.id, story.visibilityPublic, story.authorUid)
    }
    val questionResponsesFlow = remember(story.id, story.authorUid, statusViewModel) {
        statusViewModel.observeQuestionResponses(story.id, story.authorUid)
    }
    val views by viewsFlow.collectAsStateWithLifecycle(emptyList())
    val likes by likesFlow.collectAsStateWithLifecycle(emptyList())
    val comments by commentsFlow.collectAsStateWithLifecycle(emptyList())
    val questionResponses by questionResponsesFlow.collectAsStateWithLifecycle(emptyList())

    var audienceSheetTab by remember { mutableStateOf<Int?>(null) } // 0 = Viewers, 1 = Likes
    var showCommentsSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showQuestionSubmitSheet by remember { mutableStateOf(false) }
    var showQuestionResponsesSheet by remember { mutableStateOf(false) }

    var inlineCommentText by remember(story.id) { mutableStateOf("") }
    var isInlineCommentFocused by remember { mutableStateOf(false) }

    var sheetCommentText by remember(story.id) { mutableStateOf("") }
    var replyTargetComment by remember(story.id) { mutableStateOf<StatusComment?>(null) }

    var isMediaMuted by remember(story.id) { mutableStateOf(false) }
    var isHoldPaused by remember(story.id) { mutableStateOf(false) }
    var isManualPaused by remember(story.id) { mutableStateOf(false) }
    var verticalDismissOffsetPx by remember(story.id) { mutableFloatStateOf(0f) }

    val isViewerPaused = isHoldPaused || isManualPaused ||
        isInlineCommentFocused || inlineCommentText.isNotEmpty() ||
        audienceSheetTab != null || showCommentsSheet || showShareSheet ||
        showQuestionSubmitSheet || showQuestionResponsesSheet

    val hasMusic = story.musicVideoId.isNotBlank() || story.musicAudioUrl.isNotBlank()
    val hasVideo = story.statusType == StatusType.VIDEO.name && story.mediaUrl.isNotBlank()
    val hasPoll = story.pollQuestion.isNotBlank() && story.pollOptions.size >= 2
    val hasQuestionBox = story.questionBoxPrompt.isNotBlank()
    val hasQuestionReply = story.questionReplyText.isNotBlank()

    val effectiveDurationSec = maxOf(
        MIN_STATUS_VIEW_DURATION_SEC,
        story.durationSec.toInt().coerceAtMost(60)
    )
    var storyProgress by remember(story.id) { mutableFloatStateOf(0f) }

    val goToNextStory: () -> Unit = {
        focusManager.clearFocus()
        isInlineCommentFocused = false
        transitionDirection = 1
        if (safeStoryIdx + 1 < activeGroup.stories.size) {
            currentStoryIndex = safeStoryIdx + 1
        } else if (currentGroupIndex + 1 < groups.size) {
            currentGroupIndex += 1
            currentStoryIndex = groups[currentGroupIndex].firstUnseenIndex
                .coerceIn(0, (groups[currentGroupIndex].stories.lastIndex).coerceAtLeast(0))
        } else {
            onDismiss()
        }
    }

    val goToPreviousStory: () -> Unit = {
        focusManager.clearFocus()
        isInlineCommentFocused = false
        transitionDirection = -1
        if (safeStoryIdx > 0) {
            currentStoryIndex = safeStoryIdx - 1
        } else if (currentGroupIndex > 0) {
            val prevGroupIdx = currentGroupIndex - 1
            currentGroupIndex = prevGroupIdx
            currentStoryIndex = (groups[prevGroupIdx].stories.lastIndex).coerceAtLeast(0)
        } else {
            storyProgress = 0f
        }
    }

    LaunchedEffect(story.id) {
        statusViewModel.markStatusViewed(context, story, myProfile)
    }

    LaunchedEffect(story.id, isViewerPaused, effectiveDurationSec) {
        if (isViewerPaused) return@LaunchedEffect
        val totalMs = (effectiveDurationSec * 1000L).coerceAtLeast(MIN_STATUS_VIEW_DURATION_SEC * 1000L)
        val stepMs = 50L
        val increment = stepMs.toFloat() / totalMs.toFloat()
        while (storyProgress < 1f) {
            delay(stepMs)
            storyProgress = (storyProgress + increment).coerceAtMost(1f)
        }
        goToNextStory()
    }

    val isLikedByMe = likes.any { it.likerUid == currentUid }

    Dialog(
        onDismissRequest = onDismiss,
        properties = imeAwareDialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
            if (dialogWindow != null) {
                dialogWindow.setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                @Suppress("DEPRECATION")
                dialogWindow.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
                WindowInsetsControllerCompat(dialogWindow, dialogView).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
        ImeDismissOnBackEffect()
        val dismissScale = (1f - (verticalDismissOffsetPx / 1800f)).coerceIn(0.86f, 1f)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .graphicsLayer(
                    translationY = verticalDismissOffsetPx,
                    scaleX = dismissScale,
                    scaleY = dismissScale
                )
        ) {
            val canvasWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val canvasHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val isCompactWidth = maxWidth < 340.dp

            // Smooth animated transitions between stories & users
            AnimatedContent(
                targetState = story.id,
                transitionSpec = {
                    val dir = transitionDirection
                    (slideInHorizontally(animationSpec = tween(260)) { fullW -> dir * (fullW / 4) } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(animationSpec = tween(220)) { fullW -> -dir * (fullW / 4) } + fadeOut(tween(180)))
                },
                label = "status_story_transition",
                modifier = Modifier.fillMaxSize()
            ) { _ ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(parseColorSafe(story.backgroundColorHex, Color(0xFF1A222E)))
                ) {
                    val clampedMediaScale = story.mediaScale.toFloat().coerceIn(0.45f, 3.0f)
                    val clampedMediaOffsetX = story.mediaOffsetX.toFloat().coerceIn(-0.48f, 0.48f)
                    val clampedMediaOffsetY = story.mediaOffsetY.toFloat().coerceIn(-0.48f, 0.48f)

                    when (story.statusType) {
                        StatusType.IMAGE.name -> {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(GifStudioUtils.toCoilGifModel(story.mediaUrl))
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Durum görseli",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = clampedMediaScale,
                                        scaleY = clampedMediaScale,
                                        translationX = clampedMediaOffsetX * canvasWidthPx,
                                        translationY = clampedMediaOffsetY * canvasHeightPx
                                    )
                            )
                        }

                        StatusType.VIDEO.name -> {
                            StatusVideoPlayerSurface(
                                mediaUrl = story.mediaUrl,
                                isPlaying = !isViewerPaused,
                                isMuted = isMediaMuted,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Multi-Overlay Layer (Text, Emoji, GIF) or Legacy Single-Text Fallback
                    StatusStoryOverlaysLayer(
                        story = story,
                        canvasWidthPx = canvasWidthPx,
                        canvasHeightPx = canvasHeightPx
                    )

                    // Interactive Poll Layer
                    if (hasPoll) {
                        val pollS = story.pollScale.toFloat().coerceIn(0.6f, 1.5f)
                        val pollX = story.pollOffsetX.toFloat().coerceIn(-0.42f, 0.42f)
                        val pollY = story.pollOffsetY.toFloat().coerceIn(-0.42f, 0.42f)
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 24.dp)
                                .graphicsLayer(
                                    scaleX = pollS,
                                    scaleY = pollS,
                                    translationX = pollX * canvasWidthPx,
                                    translationY = pollY * canvasHeightPx
                                )
                        ) {
                            StatusPollCard(
                                question = story.pollQuestion,
                                options = story.pollOptions,
                                votes = story.pollVotes,
                                currentUid = currentUid,
                                interactive = currentUid.isNotBlank(),
                                onVote = { optionIndex -> statusViewModel.votePoll(story, optionIndex) }
                            )
                        }
                    }

                    // Re-shared Question Response Card
                    if (hasQuestionReply) {
                        val qrS = story.questionReplyScale.toFloat().coerceIn(0.6f, 1.45f)
                        val qrX = story.questionReplyOffsetX.toFloat().coerceIn(-0.42f, 0.42f)
                        val qrY = story.questionReplyOffsetY.toFloat().coerceIn(-0.42f, 0.42f)
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 24.dp)
                                .graphicsLayer(
                                    scaleX = qrS,
                                    scaleY = qrS,
                                    translationX = qrX * canvasWidthPx,
                                    translationY = qrY * canvasHeightPx
                                )
                        ) {
                            StatusQuestionReplyCard(
                                prompt = story.questionReplyPrompt,
                                responseText = story.questionReplyText,
                                authorName = story.questionReplyAuthorName
                            )
                        }
                    }

                    // Customizable Positioned & Sized Music Overlay
                    val musicDisplayStyle = safeEnum(story.musicDisplayStyle, MusicDisplayStyle.COMPACT_CHIP)
                    if (hasMusic && musicDisplayStyle != MusicDisplayStyle.HIDDEN) {
                        val musicScale = story.musicScale.toFloat().coerceIn(0.55f, 1.45f)
                        val musicX = story.musicOffsetX.toFloat().coerceIn(-0.42f, 0.42f)
                        val musicY = story.musicOffsetY.toFloat().coerceIn(-0.42f, 0.42f)
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .graphicsLayer(
                                    scaleX = musicScale,
                                    scaleY = musicScale,
                                    translationX = musicX * canvasWidthPx,
                                    translationY = musicY * canvasHeightPx
                                )
                        ) {
                            StatusMusicStickerOverlay(
                                title = story.musicTitle,
                                artist = story.musicArtist,
                                artworkUrl = story.musicArtworkUrl,
                                isPlaying = !isViewerPaused,
                                isMuted = isMediaMuted,
                                showMuteToggle = true,
                                displayStyle = musicDisplayStyle,
                                onToggleMute = { isMediaMuted = !isMediaMuted }
                            )
                        }
                    }
                }
            }

            // Gesture surface: left tap = previous, right tap = next, hold = pause, swipe L/R = navigate, swipe down = exit
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(story.id, canvasWidthPx) {
                        detectTapGestures(
                            onPress = {
                                isHoldPaused = true
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    isHoldPaused = false
                                }
                            },
                            onTap = { tapOffset ->
                                if (isInlineCommentFocused) {
                                    focusManager.clearFocus()
                                    isInlineCommentFocused = false
                                } else if (tapOffset.x < canvasWidthPx * 0.30f) {
                                    goToPreviousStory()
                                } else {
                                    goToNextStory()
                                }
                            }
                        )
                    }
                    .pointerInput(story.id) {
                        var totalDx = 0f
                        var totalDy = 0f
                        var axisLocked: String? = null
                        detectDragGestures(
                            onDragStart = {
                                totalDx = 0f
                                totalDy = 0f
                                axisLocked = null
                            },
                            onDrag = { change, dragAmount ->
                                totalDx += dragAmount.x
                                totalDy += dragAmount.y
                                if (axisLocked == null && (abs(totalDx) > 18f || abs(totalDy) > 18f)) {
                                    axisLocked = if (abs(totalDx) >= abs(totalDy)) "H" else "V"
                                }
                                if (axisLocked == "V" && totalDy > 0f) {
                                    change.consume()
                                    verticalDismissOffsetPx = totalDy.coerceIn(0f, 520f)
                                }
                            },
                            onDragEnd = {
                                when (axisLocked) {
                                    "H" -> {
                                        if (totalDx < -85f) goToNextStory()
                                        else if (totalDx > 85f) goToPreviousStory()
                                    }
                                    "V" -> {
                                        if (verticalDismissOffsetPx > 170f) onDismiss()
                                        else verticalDismissOffsetPx = 0f
                                    }
                                }
                                verticalDismissOffsetPx = 0f
                            },
                            onDragCancel = {
                                verticalDismissOffsetPx = 0f
                            }
                        )
                    }
                    .testTag("status_viewer_hold_pause_area")
            )

            // Interactive "Soru Sor" Sticker placed ABOVE the gesture overlay so taps open submit/responses sheets reliably
            if (hasQuestionBox) {
                val qbS = story.questionBoxScale.toFloat().coerceIn(0.6f, 1.45f)
                val qbX = story.questionBoxOffsetX.toFloat().coerceIn(-0.42f, 0.42f)
                val qbY = story.questionBoxOffsetY.toFloat().coerceIn(-0.42f, 0.42f)
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                        .graphicsLayer(
                            scaleX = qbS,
                            scaleY = qbS,
                            translationX = qbX * canvasWidthPx,
                            translationY = qbY * canvasHeightPx
                        )
                ) {
                    StatusQuestionBoxCard(
                        prompt = story.questionBoxPrompt,
                        isOwner = story.authorUid == currentUid,
                        responsesCount = questionResponses.size,
                        interactive = currentUid.isNotBlank(),
                        onClick = {
                            if (story.authorUid == currentUid) {
                                showQuestionResponsesSheet = true
                            } else {
                                showQuestionSubmitSheet = true
                            }
                        }
                    )
                }
            }

            // Hidden audio-only music engine
            if (hasMusic) {
                HiddenYouTubeAudioEngine(
                    videoId = story.musicVideoId,
                    directAudioUrl = story.musicAudioUrl,
                    trackTitle = story.musicTitle,
                    trackArtist = story.musicArtist,
                    startSec = story.musicStartSec.toInt().coerceAtLeast(0),
                    isPlaying = !isViewerPaused,
                    isMuted = isMediaMuted
                )
            }

            // Top Segmented Progress Bars & Author Bar
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.68f), Color.Transparent)))
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    activeGroup.stories.forEachIndexed { idx, _ ->
                        val segmentProgress = when {
                            idx < safeStoryIdx -> 1f
                            idx == safeStoryIdx -> storyProgress
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { segmentProgress },
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.34f),
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                focusManager.clearFocus()
                                isInlineCommentFocused = false
                                onOpenAuthorProfile(story.authorUid, activeGroup.authorUid, safeStoryIdx)
                            }
                            .padding(end = 6.dp)
                            .testTag("status_viewer_author_profile_button")
                    ) {
                        UserAvatar(story.authorPhotoUrl, story.authorDisplayName, size = 40.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = story.authorDisplayName,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                VerifiedAccountBadge(
                                    username = story.authorUsername,
                                    iconSize = 16.dp,
                                    forceDarkSurface = true
                                )
                            }
                            Text(
                                text = buildString {
                                    if (story.authorUsername.isNotBlank()) {
                                        append("@${story.authorUsername} • ")
                                    }
                                    append(DateFormatUtils.formatChatListTime(story.createdAt))
                                    if (activeGroup.stories.size > 1) {
                                        append(" • ${safeStoryIdx + 1}/${activeGroup.stories.size}")
                                    }
                                    if (isManualPaused || isHoldPaused) {
                                        append(" • Durduruldu")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isManualPaused || isHoldPaused) Turquoise else Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hasVideo || (hasMusic && safeEnum(story.musicDisplayStyle, MusicDisplayStyle.COMPACT_CHIP) == MusicDisplayStyle.HIDDEN)) {
                            IconButton(
                                onClick = { isMediaMuted = !isMediaMuted },
                                modifier = Modifier.testTag("status_music_mute_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isMediaMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = if (isMediaMuted) "Sesi Aç" else "Sesi Kapat",
                                    tint = Color.White
                                )
                            }
                        }
                        IconButton(
                            onClick = { isManualPaused = !isManualPaused },
                            modifier = Modifier.testTag("status_viewer_pause_toggle")
                        ) {
                            Icon(
                                imageVector = if (isManualPaused || isHoldPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (isManualPaused || isHoldPaused) "Durumu devam ettir" else "Durumu durdur",
                                tint = if (isManualPaused || isHoldPaused) Turquoise else Color.White
                            )
                        }
                        if (story.authorUid == currentUid) {
                            IconButton(
                                onClick = { statusViewModel.toggleAllowShare(story) },
                                modifier = Modifier.testTag("status_viewer_share_permission_toggle")
                            ) {
                                Icon(
                                    imageVector = if (story.allowShare) Icons.Rounded.Share else Icons.Rounded.Lock,
                                    contentDescription = if (story.allowShare) "Sohbette paylaşımı kapat" else "Sohbette paylaşımı aç",
                                    tint = if (story.allowShare) Turquoise else Color.White.copy(alpha = 0.72f)
                                )
                            }
                            IconButton(onClick = {
                                statusViewModel.deleteStatus(story.id) {
                                    if (activeGroup.stories.size <= 1) onDismiss()
                                }
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = Color.White)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = Color.White)
                        }
                    }
                }
            }

            // Bottom Bar: Owner Insights + Inline Comment Box + Like + Comments + Share
            val bottomInsets = WindowInsets.navigationBars
                .union(WindowInsets.ime)
                .union(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            val submitInlineComment: () -> Unit = {
                val me = myProfile
                val clean = inlineCommentText.trim()
                if (me != null && clean.isNotEmpty()) {
                    statusViewModel.addComment(story, me, clean)
                    if (story.authorUid != currentUid) {
                        onReplyToChat(story, me, clean)
                    }
                    inlineCommentText = ""
                    focusManager.clearFocus()
                    isInlineCommentFocused = false
                }
            }
            val likesCountDisplay = maxOf(story.likesCount.toInt(), likes.size)
            val commentsCountDisplay = maxOf(story.commentsCount.toInt(), comments.size)
            val showInlineCommentBox: @Composable (Modifier) -> Unit = { boxModifier ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                    modifier = boxModifier.height(48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 14.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = inlineCommentText,
                            onValueChange = { inlineCommentText = it.take(500) },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            cursorBrush = SolidColor(Turquoise),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitInlineComment() }),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (inlineCommentText.isEmpty()) {
                                        Text(
                                            text = if (story.authorUid == currentUid) "Not ekle..." else "Yorum yaz...",
                                            color = Color.White.copy(alpha = 0.8f),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .onFocusChanged { isInlineCommentFocused = it.isFocused }
                                .testTag("status_inline_comment_input")
                        )
                        if (inlineCommentText.isNotBlank() || isInlineCommentFocused) {
                            IconButton(
                                onClick = submitInlineComment,
                                enabled = inlineCommentText.isNotBlank(),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("status_inline_comment_send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = strings.send,
                                    tint = if (inlineCommentText.isNotBlank()) Turquoise else Color.White.copy(alpha = 0.45f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
            val showActionButtons: @Composable () -> Unit = {
                // Like / Unlike Button
                Surface(
                    onClick = { myProfile?.let { statusViewModel.toggleLike(story, it) } },
                    color = Color.White.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("status_like_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isLikedByMe) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isLikedByMe) "Beğeniyi kaldır" else "Beğen",
                            tint = if (isLikedByMe) Color(0xFFFF5C7C) else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = likesCountDisplay.toString(),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Comments List & Reply Sheet Button
                Surface(
                    onClick = { showCommentsSheet = true },
                    color = Color.White.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("status_comments_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubbleOutline,
                            contentDescription = strings.comments,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = commentsCountDisplay.toString(),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Share Button
                if (story.allowShare || story.authorUid == currentUid) {
                    Surface(
                        onClick = { showShareSheet = true },
                        color = Color.White.copy(alpha = 0.2f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("status_share_to_chat_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Sohbette Paylaş",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.56f),
                                Color.Black.copy(alpha = 0.84f)
                            )
                        )
                    )
                    .windowInsetsPadding(bottomInsets)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (story.authorUid == currentUid && !isInlineCommentFocused) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { audienceSheetTab = 0 },
                            color = Color.White.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("status_viewers_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = strings.viewers, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("${maxOf(story.viewsCount.toInt(), views.size)}", color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }
                        }
                        Surface(
                            onClick = { audienceSheetTab = 1 },
                            color = Color.White.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("status_likes_list_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Favorite, contentDescription = "Beğenenler", tint = Color(0xFFFF5C7C), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("$likesCountDisplay beğeni", color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }
                        }
                        if (hasQuestionBox) {
                            Surface(
                                onClick = { showQuestionResponsesSheet = true },
                                color = PrimaryBlue.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .testTag("status_question_responses_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.QuestionAnswer, contentDescription = "Soru Yanıtları", tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("${questionResponses.size} yanıt", color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                when {
                    isInlineCommentFocused || inlineCommentText.isNotEmpty() -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            showInlineCommentBox(Modifier.weight(1f))
                        }
                    }
                    isCompactWidth -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                        ) {
                            showActionButtons()
                        }
                        showInlineCommentBox(Modifier.fillMaxWidth())
                    }
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            showInlineCommentBox(Modifier.weight(1f))
                            showActionButtons()
                        }
                    }
                }
            }
        }
    }

    if (showShareSheet) {
        StatusShareToChatSheet(
            story = story,
            chats = chats,
            currentUid = currentUid,
            directoryProfiles = directoryProfiles,
            onSendToChat = { room, note ->
                onShareToChat(room, story, note) { success ->
                    if (success) showShareSheet = false
                }
            },
            onSendToUser = { user, note ->
                onShareToUser(user, story, note) { success ->
                    if (success) showShareSheet = false
                }
            },
            onDismiss = { showShareSheet = false }
        )
    }

    audienceSheetTab?.let { selectedTab ->
        StatusAudienceFeedbackSheet(
            initialTab = selectedTab,
            views = views,
            likes = likes,
            onDismiss = { audienceSheetTab = null }
        )
    }

    if (showQuestionSubmitSheet) {
        StatusQuestionSubmitSheet(
            prompt = story.questionBoxPrompt,
            authorDisplayName = story.authorDisplayName.ifBlank { "@${story.authorUsername}" },
            mySentResponses = questionResponses.filter { it.senderUid == currentUid },
            onSubmit = { text, onDone ->
                val me = myProfile
                if (me != null) {
                    statusViewModel.submitQuestionResponse(story, me, text, onDone)
                } else {
                    onDone(false)
                }
            },
            onDismiss = { showQuestionSubmitSheet = false }
        )
    }

    if (showQuestionResponsesSheet) {
        StatusQuestionResponsesSheet(
            prompt = story.questionBoxPrompt,
            responses = questionResponses,
            onShareInStatus = { response ->
                showQuestionResponsesSheet = false
                onShareQuestionResponseToStatus(response)
            },
            onReplyInChat = { response, replyText ->
                showQuestionResponsesSheet = false
                onReplyQuestionInChat(response, replyText)
            },
            onDeleteResponse = { response ->
                statusViewModel.deleteQuestionResponse(story.id, response.id)
            },
            onDismiss = { showQuestionResponsesSheet = false }
        )
    }

    if (showCommentsSheet) {
        val commentsListState = rememberLazyListState()
        ModalBottomSheet(
            onDismissRequest = { showCommentsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            contentWindowInsets = { WindowInsets(0) },
            properties = nonDismissingModalSheetProperties()
        ) {
            ModalSheetImeBackHandler(onDismiss = { showCommentsSheet = false })
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text("${strings.comments} (${comments.size})", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                StatusNonPlayingCommentPreviewCard(story = story)
                if (story.authorUid != currentUid) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Yorumunuz bu durum önizlemesiyle sohbete mesaj olarak da gönderilir.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (comments.isEmpty()) {
                    Text(
                        text = "Henüz yorum yok. İlk yorumu yazabilirsin!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    LazyColumn(
                        state = commentsListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 280.dp)
                            .lazyListScrollbar(commentsListState),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(comments, key = { it.id }) { comment ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                UserAvatar(comment.commenterPhotoUrl, comment.commenterDisplayName, size = 34.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = comment.commenterDisplayName.ifBlank { "@${comment.commenterUsername}" },
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(comment.text, style = MaterialTheme.typography.bodyMedium)
                                }
                                TextButton(
                                    onClick = {
                                        replyTargetComment = comment
                                        val handle = "@${comment.commenterUsername} "
                                        if (!sheetCommentText.startsWith(handle)) {
                                            sheetCommentText = handle + sheetCommentText
                                        }
                                    }
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Yanıtla")
                                }
                            }
                        }
                    }
                }
                replyTargetComment?.let { target ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PrimaryBlue.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "@${target.commenterUsername} kullanıcısına yanıt veriliyor",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryBlue
                            )
                            IconButton(
                                onClick = { replyTargetComment = null },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Yanıtı iptal et", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = sheetCommentText,
                        onValueChange = { sheetCommentText = it },
                        placeholder = { Text(strings.writeComment) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_comment_input")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            val me = myProfile
                            val clean = sheetCommentText.trim()
                            if (me != null && clean.isNotEmpty()) {
                                statusViewModel.addComment(
                                    story = story,
                                    commenter = me,
                                    text = clean,
                                    replyToUid = replyTargetComment?.commenterUid
                                )
                                if (story.authorUid != currentUid) {
                                    onReplyToChat(story, me, clean)
                                }
                                sheetCommentText = ""
                                replyTargetComment = null
                            }
                        },
                        modifier = Modifier.testTag("status_comment_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = strings.send, tint = PrimaryBlue)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StatusStoryOverlaysLayer(
    story: StatusStory,
    canvasWidthPx: Float,
    canvasHeightPx: Float
) {
    val textColor = parseColorSafe(story.textColorHex, Color.White)
    val clampedTextScale = story.textScale.toFloat().coerceIn(0.5f, 2.8f)
    val clampedTextOffsetX = story.textOffsetX.toFloat().coerceIn(-0.46f, 0.46f)
    val clampedTextOffsetY = story.textOffsetY.toFloat().coerceIn(-0.46f, 0.46f)

    if (story.overlays.isNotEmpty()) {
        story.overlays.forEach { item ->
            val isEmoji = item.kind == "EMOJI"
            val isGif = item.kind == "GIF"
            val itemTextColor = parseColorSafe(item.textColorHex, Color.White)
            val itemBgColor = if (item.bgColorHex == "TRANSPARENT" || item.bgColorHex.isBlank()) {
                Color.Transparent
            } else {
                parseColorSafe(item.bgColorHex, Color.Black).copy(alpha = 0.72f)
            }
            val overlayScale = item.scale.toFloat().coerceIn(0.45f, 3.6f)
            val overlayX = item.x.toFloat().coerceIn(-0.46f, 0.46f)
            val overlayY = item.y.toFloat().coerceIn(-0.46f, 0.46f)

            Box(
                modifier = Modifier
                    .fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp, vertical = 96.dp)
                        .graphicsLayer(
                            scaleX = overlayScale,
                            scaleY = overlayScale,
                            translationX = overlayX * canvasWidthPx,
                            translationY = overlayY * canvasHeightPx
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isEmoji || isGif) Color.Transparent else itemBgColor)
                        .padding(
                            horizontal = if (isEmoji || isGif) 4.dp else 14.dp,
                            vertical = if (isEmoji || isGif) 4.dp else 8.dp
                        )
                ) {
                    when {
                        isGif -> {
                            StatusGifOverlayImage(
                                gifValue = item.text,
                                contentDescription = "GIF çıkartması",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(124.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                        isEmoji -> {
                            Text(
                                text = item.text,
                                fontSize = item.fontSizeSp.toInt().coerceIn(24, 60).sp
                            )
                        }
                        else -> {
                            Text(
                                text = item.text,
                                color = itemTextColor,
                                fontSize = item.fontSizeSp.toInt().coerceIn(14, 42).sp,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    shadow = Shadow(color = Color.Black.copy(alpha = 0.45f), blurRadius = 6f)
                                ),
                                textAlign = when (safeEnum(item.textAlign, TextAlignOption.CENTER)) {
                                    TextAlignOption.START -> TextAlign.Start
                                    TextAlignOption.CENTER -> TextAlign.Center
                                    TextAlignOption.END -> TextAlign.End
                                }
                            )
                        }
                    }
                }
            }
        }
    } else if (story.textContent.isNotBlank()) {
        Box(modifier = Modifier.fillMaxSize()) {
            val alignment = if (story.statusType == StatusType.TEXT.name) {
                when (safeEnum(story.textPosition, TextPositionOption.CENTER)) {
                    TextPositionOption.TOP -> Alignment.TopCenter
                    TextPositionOption.CENTER -> Alignment.Center
                    TextPositionOption.BOTTOM -> Alignment.BottomCenter
                }
            } else {
                Alignment.Center
            }
            Box(
                modifier = Modifier
                    .align(alignment)
                    .padding(horizontal = 24.dp, vertical = 96.dp)
                    .graphicsLayer(
                        scaleX = clampedTextScale,
                        scaleY = clampedTextScale,
                        translationX = clampedTextOffsetX * canvasWidthPx,
                        translationY = clampedTextOffsetY * canvasHeightPx
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (story.statusType != StatusType.TEXT.name) Color.Black.copy(alpha = 0.35f)
                        else Color.Transparent
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = story.textContent,
                    color = textColor,
                    fontSize = story.fontSizeSp.toInt().coerceIn(14, 42).sp,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        shadow = Shadow(color = Color.Black.copy(alpha = 0.45f), blurRadius = 6f)
                    ),
                    textAlign = when (safeEnum(story.textAlign, TextAlignOption.CENTER)) {
                        TextAlignOption.START -> TextAlign.Start
                        TextAlignOption.CENTER -> TextAlign.Center
                        TextAlignOption.END -> TextAlign.End
                    }
                )
            }
        }
    }
}

@Composable
private fun StatusVideoPlayerSurface(
    mediaUrl: String,
    isPlaying: Boolean,
    isMuted: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasPlaybackError by remember(mediaUrl) { mutableStateOf(false) }

    val exoPlayer = remember(mediaUrl) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            val parsedUri = if (mediaUrl.startsWith("/")) {
                Uri.fromFile(File(mediaUrl))
            } else {
                Uri.parse(mediaUrl)
            }
            setMediaItem(MediaItem.fromUri(parsedUri))
            prepare()
        }
    }

    LaunchedEffect(exoPlayer, isPlaying, isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
        exoPlayer.playWhenReady = isPlaying
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                hasPlaybackError = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (!hasPlaybackError) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        exoPlayer.setVideoTextureView(this)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Rounded.PlayCircleOutline,
                    contentDescription = "Videoyu oynat",
                    tint = Color.White,
                    modifier = Modifier
                        .size(72.dp)
                        .clickable {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mediaUrl)))
                            } catch (_: Exception) {
                            }
                        }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("Videoyu Oynat", color = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatusAudienceFeedbackSheet(
    initialTab: Int,
    views: List<StatusView>,
    likes: List<StatusLike>,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    val listState = rememberLazyListState()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("${strings.viewers} (${views.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Beğenenler (${likes.size})") }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (selectedTab == 0) {
                if (views.isEmpty()) {
                    Text(
                        text = "Henüz görüntüleyen yok.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .heightIn(max = 260.dp)
                            .lazyListScrollbar(listState),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(views, key = { it.viewerUid }) { viewer ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(viewer.viewerPhotoUrl, viewer.viewerDisplayName, size = 40.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(viewer.viewerDisplayName.ifBlank { viewer.viewerUsername }, style = MaterialTheme.typography.titleSmall)
                                    Text("@${viewer.viewerUsername}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            } else {
                if (likes.isEmpty()) {
                    Text(
                        text = "Henüz beğenen yok.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .heightIn(max = 260.dp)
                            .lazyListScrollbar(listState),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(likes, key = { it.likerUid }) { like ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(null, like.likerDisplayName.ifBlank { like.likerUsername }, size = 40.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(like.likerDisplayName.ifBlank { like.likerUsername }, style = MaterialTheme.typography.titleSmall)
                                    Text("@${like.likerUsername}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color(0xFFFF5C7C), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
internal fun StatusNonPlayingCommentPreviewCard(story: StatusStory) {
    val bgColor = parseColorSafe(story.backgroundColorHex, PrimaryBlue)
    val fgColor = parseColorSafe(story.textColorHex, Color.White)
    val isGifBg = StatusGifCache.isAnimatedGifDataUrl(story.mediaUrl)
    val hasGifOverlay = story.overlays.any { it.kind == "GIF" }
    val summaryText = story.textContent.ifBlank {
        story.overlays.filter { it.kind != "GIF" }.joinToString(" ") { it.text }.trim()
    }.ifBlank {
        when {
            story.questionReplyText.isNotBlank() -> "Yanıt: ${story.questionReplyText}"
            story.questionBoxPrompt.isNotBlank() -> "Soru: ${story.questionBoxPrompt}"
            story.pollQuestion.isNotBlank() -> "Anket: ${story.pollQuestion}"
            isGifBg || hasGifOverlay -> "GIF durumu"
            story.statusType == StatusType.VIDEO.name -> "Video durumu"
            story.statusType == StatusType.IMAGE.name -> "Fotoğraf durumu"
            else -> "Durum"
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("status_non_playing_preview_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                when {
                    story.statusType == StatusType.IMAGE.name && story.mediaUrl.isNotBlank() -> {
                        AsyncImage(
                            model = GifStudioUtils.toCoilGifModel(story.mediaUrl),
                            contentDescription = "Durum önizlemesi",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    story.statusType == StatusType.VIDEO.name -> {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = "Video önizlemesi",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    else -> {
                        Text(
                            text = summaryText.take(24),
                            color = fgColor,
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(4.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${story.authorDisplayName.ifBlank { "@${story.authorUsername}" }} • Durum Önizlemesi",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
