package com.example.features.status

import android.media.MediaMetadataRetriever
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.MusicDisplayStyle
import com.example.core.model.PublicProfile
import com.example.core.model.StatusMusicTrack
import com.example.core.model.StatusOverlayItem
import com.example.core.model.StatusPrivacy
import com.example.core.model.StatusType
import com.example.core.model.TextAlignOption
import com.example.core.model.TextPositionOption
import com.example.core.model.safeEnum
import com.example.core.util.GifStudioUtils
import com.example.core.util.MediaUtils
import com.example.features.chat.SearchableEmojiPickerContent
import com.example.ui.components.ImeAwareBackHandler
import com.example.ui.components.ModalSheetImeBackHandler
import com.example.ui.components.nonDismissingModalSheetProperties
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class StatusComposerLaunchAction {
    NONE, TEXT, PHOTO, GIF, EMOJI, MUSIC, POLL, QUESTION
}

private enum class StudioDockTab {
    NONE, BACKGROUND, DESIGN
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerticalStatusComposerScreen(
    defaultPrivacy: StatusPrivacy,
    initialLaunchAction: StatusComposerLaunchAction = StatusComposerLaunchAction.NONE,
    isPublishing: Boolean = false,
    followerUids: List<String> = emptyList(),
    candidateProfiles: List<PublicProfile> = emptyList(),
    initialQuestionReply: com.example.core.model.StatusQuestionResponse? = null,
    onBack: () -> Unit,
    onPublishText: (
        text: String,
        fontSize: Int,
        textColorHex: String,
        bgHex: String,
        align: TextAlignOption,
        pos: TextPositionOption,
        privacy: StatusPrivacy,
        selectedAudienceUids: List<String>,
        textScale: Float,
        textOffsetX: Float,
        textOffsetY: Float,
        durationSec: Int,
        music: StatusMusicTrack?,
        overlays: List<StatusOverlayItem>,
        pollQuestion: String,
        pollOptions: List<String>,
        pollOffsetX: Float,
        pollOffsetY: Float,
        pollScale: Float,
        allowShare: Boolean,
        questionDraft: StatusQuestionDraft
    ) -> Unit,
    onPublishMedia: (
        type: StatusType,
        caption: String,
        mediaUrl: String,
        privacy: StatusPrivacy,
        selectedAudienceUids: List<String>,
        textColorHex: String,
        bgHex: String,
        fontSize: Int,
        mediaScale: Float,
        mediaOffsetX: Float,
        mediaOffsetY: Float,
        textScale: Float,
        textOffsetX: Float,
        textOffsetY: Float,
        durationSec: Int,
        music: StatusMusicTrack?,
        overlays: List<StatusOverlayItem>,
        pollQuestion: String,
        pollOptions: List<String>,
        pollOffsetX: Float,
        pollOffsetY: Float,
        pollScale: Float,
        allowShare: Boolean,
        questionDraft: StatusQuestionDraft
    ) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var selectedType by remember { mutableStateOf(StatusType.TEXT) }
    var isGifBackground by remember { mutableStateOf(false) }
    var bgColorHex by remember { mutableStateOf("#2878F0") }
    var durationSec by remember { mutableFloatStateOf(30f) }
    var privacy by remember { mutableStateOf(defaultPrivacy) }
    var selectedAudienceUids by remember { mutableStateOf<List<String>>(emptyList()) }
    var allowShare by remember { mutableStateOf(true) }
    var selectedMediaUrl by remember { mutableStateOf<String?>(null) }

    // Music
    var selectedMusic by remember { mutableStateOf<StatusMusicTrack?>(null) }
    var showMusicPickerSheet by remember { mutableStateOf(false) }
    var isComposerMusicPlaying by remember { mutableStateOf(false) }
    var composerMusicError by remember { mutableStateOf<String?>(null) }
    var isMusicSelected by remember { mutableStateOf(false) }

    // Multiple Text, Emoji & GIF Overlays
    val overlays = remember { mutableStateListOf<StatusOverlayItem>() }
    var selectedOverlayId by remember { mutableStateOf<String?>(null) }
    var editingTextItem by remember { mutableStateOf<StatusOverlayItem?>(null) }
    var showTextEditorSheet by remember { mutableStateOf(false) }
    var showEmojiPickerSheet by remember { mutableStateOf(false) }
    var showStickerSheet by remember { mutableStateOf(false) }
    var gifPickerMode by remember { mutableStateOf<StatusGifPickerMode?>(null) }

    // Poll State
    var pollQuestion by remember { mutableStateOf("") }
    var pollOptions by remember { mutableStateOf(listOf("", "")) }
    var pollOffsetX by remember { mutableFloatStateOf(0f) }
    var pollOffsetY by remember { mutableFloatStateOf(0.14f) }
    var pollScale by remember { mutableFloatStateOf(1f) }
    var isPollSelected by remember { mutableStateOf(false) }
    var showPollEditorSheet by remember { mutableStateOf(false) }

    // Question Box Sticker State ("Soru Sor")
    var questionBoxPrompt by remember { mutableStateOf("") }
    var questionBoxOffsetX by remember { mutableFloatStateOf(0f) }
    var questionBoxOffsetY by remember { mutableFloatStateOf(0.16f) }
    var questionBoxScale by remember { mutableFloatStateOf(1f) }
    var isQuestionBoxSelected by remember { mutableStateOf(false) }
    var showQuestionBoxEditorSheet by remember { mutableStateOf(false) }

    // Re-shared Question Response Card State
    var questionReplyPrompt by remember(initialQuestionReply?.id) {
        mutableStateOf(initialQuestionReply?.prompt?.ifBlank { "Soru Sor" }.orEmpty())
    }
    var questionReplyText by remember(initialQuestionReply?.id) {
        mutableStateOf(initialQuestionReply?.text.orEmpty())
    }
    var questionReplyAuthorName by remember(initialQuestionReply?.id) {
        mutableStateOf(
            initialQuestionReply?.let {
                it.senderDisplayName.ifBlank { "@${it.senderUsername}" }
            }.orEmpty()
        )
    }
    var questionReplyOffsetX by remember { mutableFloatStateOf(0f) }
    var questionReplyOffsetY by remember { mutableFloatStateOf(-0.06f) }
    var questionReplyScale by remember { mutableFloatStateOf(1f) }
    var isQuestionReplySelected by remember { mutableStateOf(false) }

    // Templates, Layers & Settings Sheets + Organized Studio Dock Tab
    var showTemplateSheet by remember { mutableStateOf(false) }
    var showLayersSheet by remember { mutableStateOf(false) }
    var showStudioSettingsSheet by remember { mutableStateOf(false) }
    val isAnyComposerSheetOpen = showTextEditorSheet ||
        showEmojiPickerSheet ||
        showStickerSheet ||
        showQuestionBoxEditorSheet ||
        showPollEditorSheet ||
        showStudioSettingsSheet ||
        showMusicPickerSheet ||
        showTemplateSheet ||
        showLayersSheet ||
        gifPickerMode != null
    ImeAwareBackHandler(enabled = !isAnyComposerSheetOpen) { onBack() }
    var activeDockTab by remember { mutableStateOf(StudioDockTab.DESIGN) }
    var showVerticalGuide by remember { mutableStateOf(false) }
    var showHorizontalGuide by remember { mutableStateOf(false) }

    LaunchedEffect(showVerticalGuide, showHorizontalGuide) {
        if (showVerticalGuide || showHorizontalGuide) {
            kotlinx.coroutines.delay(950)
            showVerticalGuide = false
            showHorizontalGuide = false
        }
    }

    // Media transforms
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var mediaScale by remember { mutableFloatStateOf(1f) }
    var mediaOffsetX by remember { mutableFloatStateOf(0f) }
    var mediaOffsetY by remember { mutableFloatStateOf(0f) }

    val maxDurationSec = if (selectedType == StatusType.VIDEO) 60 else 30
    val hasPoll = pollQuestion.isNotBlank() && pollOptions.count { it.isNotBlank() } >= 2
    val hasQuestionBox = questionBoxPrompt.isNotBlank()
    val hasQuestionReply = questionReplyText.isNotBlank()
    val hasCanvasAdjustments = overlays.isNotEmpty() || hasPoll || hasQuestionBox || hasQuestionReply ||
        selectedMusic != null || mediaScale != 1f || mediaOffsetX != 0f || mediaOffsetY != 0f

    val resetAllTransforms: () -> Unit = {
        mediaScale = 1f
        mediaOffsetX = 0f
        mediaOffsetY = 0f
        pollOffsetX = 0f
        pollOffsetY = if (overlays.isEmpty()) 0f else 0.14f
        pollScale = 1f
        questionBoxOffsetX = 0f
        questionBoxOffsetY = 0.16f
        questionBoxScale = 1f
        questionReplyOffsetX = 0f
        questionReplyOffsetY = -0.06f
        questionReplyScale = 1f
        selectedMusic = selectedMusic?.copy(offsetX = 0.0, offsetY = -0.30, scale = 0.85)
        val resetItems = overlays.mapIndexed { idx, item ->
            val staggerY = ((idx % 4) - 1.5) * 0.08
            item.copy(x = 0.0, y = staggerY, scale = 1.0)
        }
        overlays.clear()
        overlays.addAll(resetItems)
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = withContext(Dispatchers.IO) {
                    MediaUtils.compressImageUriToDataUrl(context, uri, maxDimension = 960)
                }
                if (compressed != null) {
                    selectedType = StatusType.IMAGE
                    isGifBackground = false
                    selectedMediaUrl = compressed
                    durationSec = durationSec.coerceIn(3f, 30f)
                    mediaScale = 1f
                    mediaOffsetX = 0f
                    mediaOffsetY = 0f
                } else {
                    Toast.makeText(context, "Fotoğraf yüklenemedi.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(initialLaunchAction) {
        when (initialLaunchAction) {
            StatusComposerLaunchAction.TEXT -> showTextEditorSheet = true
            StatusComposerLaunchAction.PHOTO -> {
                selectedType = StatusType.IMAGE
                isGifBackground = false
                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            StatusComposerLaunchAction.GIF -> gifPickerMode = StatusGifPickerMode.BACKGROUND
            StatusComposerLaunchAction.EMOJI -> showEmojiPickerSheet = true
            StatusComposerLaunchAction.MUSIC -> showMusicPickerSheet = true
            StatusComposerLaunchAction.POLL -> showPollEditorSheet = true
            StatusComposerLaunchAction.QUESTION -> showQuestionBoxEditorSheet = true
            StatusComposerLaunchAction.NONE -> Unit
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) {
                    MediaUtils.copyMediaToAppCache(context, uri, "status_video")?.first
                }
                if (copied != null) {
                    selectedType = StatusType.VIDEO
                    selectedMediaUrl = copied
                } else {
                    Toast.makeText(context, "Video yüklenemedi.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val detectedSec = withContext(Dispatchers.IO) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                            ?.toLongOrNull() ?: 0L
                        if (durationMs > 0L) ((durationMs + 500L) / 1000L).toInt() else null
                    } catch (_: Throwable) {
                        null
                    } finally {
                        try {
                            retriever.release()
                        } catch (_: Throwable) {
                        }
                    }
                }
                if (detectedSec != null) {
                    durationSec = detectedSec.coerceIn(3, 60).toFloat()
                }
            }
        }
    }

    val bgColor = parseColorSafe(bgColorHex, PrimaryBlue)
    val canPublish = if (selectedType == StatusType.TEXT) {
        overlays.isNotEmpty() || hasPoll || hasQuestionBox || hasQuestionReply || selectedMusic != null
    } else {
        !selectedMediaUrl.isNullOrBlank()
    }

    val textCount = overlays.count { it.kind == "TEXT" }
    val emojiCount = overlays.count { it.kind == "EMOJI" }
    val gifOverlayCount = overlays.count { it.kind == "GIF" }
    val totalLayerCount = overlays.size + (if (hasPoll) 1 else 0) + (if (hasQuestionBox) 1 else 0) +
        (if (hasQuestionReply) 1 else 0) + (if (selectedMusic != null) 1 else 0)

    Surface(
        color = Color(0xFF0A0F1A),
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Hidden audio-only preview engine outside scrolling areas
            if (selectedMusic != null && !showMusicPickerSheet) {
                HiddenYouTubeAudioEngine(
                    videoId = selectedMusic?.videoId,
                    directAudioUrl = selectedMusic?.audioUrl.orEmpty(),
                    trackTitle = selectedMusic?.title.orEmpty(),
                    trackArtist = selectedMusic?.artist.orEmpty(),
                    startSec = selectedMusic?.startSec ?: 0,
                    isPlaying = isComposerMusicPlaying,
                    isMuted = false,
                    onPlaybackError = { composerMusicError = it }
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Clean Top Header Bar with Live Settings Summary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("status_composer_back")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.09f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.back,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Clickable Studio Summary Pill (opens Settings)
                    Surface(
                        onClick = { showStudioSettingsSheet = true },
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.07f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Yeni Durum",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val privacyIcon = when (privacy) {
                                        StatusPrivacy.PUBLIC -> Icons.Rounded.Public
                                        StatusPrivacy.FOLLOWERS -> Icons.Rounded.Group
                                        StatusPrivacy.CLOSE_FRIENDS -> Icons.Rounded.Favorite
                                    }
                                    Icon(
                                        imageVector = privacyIcon,
                                        contentDescription = null,
                                        tint = Turquoise,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    val privacySummary = if (privacy == StatusPrivacy.CLOSE_FRIENDS && selectedAudienceUids.isNotEmpty()) {
                                        "${privacy.label} (${selectedAudienceUids.size})"
                                    } else {
                                        privacy.label
                                    }
                                    Text(
                                        text = "$privacySummary • ${durationSec.toInt()} sn • ${if (allowShare) "Paylaşım açık" else "Paylaşım kapalı"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Ayarları aç",
                                tint = Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { showStudioSettingsSheet = true },
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("status_bg_settings_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.09f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Durum Ayarları",
                                tint = Turquoise,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (privacy == StatusPrivacy.CLOSE_FRIENDS && selectedAudienceUids.isEmpty()) {
                                showStudioSettingsSheet = true
                                Toast.makeText(context, "Seçili kişiler için en az 1 kişi seçin.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isComposerMusicPlaying = false
                            val clampedDuration = durationSec.toInt().coerceIn(3, maxDurationSec)
                            val primaryText = overlays.firstOrNull { it.kind == "TEXT" && it.text.isNotBlank() }
                            val fallbackSummary = primaryText?.text
                                ?: overlays.joinToString(" ") { it.text }.trim().take(200)
                                    .ifBlank {
                                        when {
                                            hasQuestionReply -> "💬 $questionReplyText".take(200)
                                            hasQuestionBox -> "❓ $questionBoxPrompt"
                                            hasPoll -> "📊 $pollQuestion"
                                            selectedMusic != null -> "🎵 ${selectedMusic?.title.orEmpty()}"
                                            else -> ""
                                        }
                                    }
                            val snapshotOverlays = overlays.toList()
                            val cleanPollOpts = pollOptions.map { it.trim() }.filter { it.isNotEmpty() }.take(4)
                            val questionDraft = StatusQuestionDraft(
                                boxPrompt = if (hasQuestionBox) questionBoxPrompt.trim() else "",
                                boxOffsetX = questionBoxOffsetX,
                                boxOffsetY = questionBoxOffsetY,
                                boxScale = questionBoxScale,
                                replyPrompt = if (hasQuestionReply) questionReplyPrompt.trim() else "",
                                replyText = if (hasQuestionReply) questionReplyText.trim() else "",
                                replyAuthorName = if (hasQuestionReply) questionReplyAuthorName.trim() else "",
                                replyOffsetX = questionReplyOffsetX,
                                replyOffsetY = questionReplyOffsetY,
                                replyScale = questionReplyScale
                            )

                            if (selectedType == StatusType.TEXT) {
                                onPublishText(
                                    fallbackSummary,
                                    primaryText?.fontSizeSp?.toInt() ?: 24,
                                    primaryText?.textColorHex ?: "#FFFFFF",
                                    bgColorHex,
                                    safeEnum(primaryText?.textAlign, TextAlignOption.CENTER),
                                    TextPositionOption.CENTER,
                                    privacy,
                                    selectedAudienceUids,
                                    primaryText?.scale?.toFloat() ?: 1f,
                                    primaryText?.x?.toFloat() ?: 0f,
                                    primaryText?.y?.toFloat() ?: 0f,
                                    clampedDuration,
                                    selectedMusic,
                                    snapshotOverlays,
                                    if (hasPoll) pollQuestion else "",
                                    if (hasPoll) cleanPollOpts else emptyList(),
                                    pollOffsetX,
                                    pollOffsetY,
                                    pollScale,
                                    allowShare,
                                    questionDraft
                                )
                            } else if (!selectedMediaUrl.isNullOrBlank()) {
                                onPublishMedia(
                                    selectedType,
                                    fallbackSummary,
                                    selectedMediaUrl!!,
                                    privacy,
                                    selectedAudienceUids,
                                    primaryText?.textColorHex ?: "#FFFFFF",
                                    bgColorHex,
                                    primaryText?.fontSizeSp?.toInt() ?: 24,
                                    mediaScale,
                                    mediaOffsetX,
                                    mediaOffsetY,
                                    primaryText?.scale?.toFloat() ?: 1f,
                                    primaryText?.x?.toFloat() ?: 0f,
                                    primaryText?.y?.toFloat() ?: 0f,
                                    clampedDuration,
                                    selectedMusic,
                                    snapshotOverlays,
                                    if (hasPoll) pollQuestion else "",
                                    if (hasPoll) cleanPollOpts else emptyList(),
                                    pollOffsetX,
                                    pollOffsetY,
                                    pollScale,
                                    allowShare,
                                    questionDraft
                                )
                            }
                        },
                        enabled = canPublish && !isPublishing,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryBlue,
                            disabledContainerColor = Color.White.copy(alpha = 0.14f),
                            disabledContentColor = Color.White.copy(alpha = 0.42f)
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("status_publish_button")
                    ) {
                        if (isPublishing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(strings.publish, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 2. Vertical 9:16 WYSIWYG Story Canvas
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                            .widthIn(max = maxWidth)
                            .clip(RoundedCornerShape(26.dp))
                            .background(bgColor)
                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(26.dp))
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = {
                                        selectedOverlayId = null
                                        isPollSelected = false
                                        isMusicSelected = false
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // Media / Empty State Layer
                        if (selectedType == StatusType.IMAGE && selectedMediaUrl != null) {
                            AsyncImage(
                                model = GifStudioUtils.toCoilGifModel(selectedMediaUrl!!),
                                contentDescription = if (isGifBackground) "Durum GIF'i" else "Durum fotoğrafı",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(selectedMediaUrl) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            mediaScale = (mediaScale * zoom).coerceIn(0.45f, 3.0f)
                                            val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                            val h = canvasSize.height.coerceAtLeast(1).toFloat()
                                            mediaOffsetX = (mediaOffsetX + pan.x / w).coerceIn(-0.48f, 0.48f)
                                            mediaOffsetY = (mediaOffsetY + pan.y / h).coerceIn(-0.48f, 0.48f)
                                        }
                                    }
                                    .graphicsLayer(
                                        scaleX = mediaScale,
                                        scaleY = mediaScale,
                                        translationX = mediaOffsetX * canvasSize.width,
                                        translationY = mediaOffsetY * canvasSize.height
                                    )
                            )
                        } else if (selectedType == StatusType.VIDEO && selectedMediaUrl != null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircleOutline,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(64.dp)
                                )
                                Surface(
                                    color = Color.Black.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(
                                        text = "Video hazır • ${durationSec.toInt()} sn",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        } else if (selectedType != StatusType.TEXT) {
                            Surface(
                                onClick = {
                                    if (selectedType == StatusType.IMAGE) {
                                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    } else {
                                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    }
                                },
                                color = Color.Black.copy(alpha = 0.38f),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (selectedType == StatusType.IMAGE) "Galeriden Fotoğraf Seç" else "Galeriden Video Seç",
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        } else if (overlays.isEmpty() && !hasPoll) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .padding(24.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable {
                                        editingTextItem = null
                                        showTextEditorSheet = true
                                    }
                                    .padding(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TextFields,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.90f),
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Durumunu Tasarla",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Yazmak için dokun veya hazır bir şablon seç",
                                    color = Color.White.copy(alpha = 0.78f),
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                                Surface(
                                    onClick = { showTemplateSheet = true },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f)),
                                    modifier = Modifier.testTag("status_empty_canvas_templates_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Hazır Tasarım Seç",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        // Multiple Text, Emoji & GIF Overlays
                        overlays.forEach { item ->
                            val isSelected = selectedOverlayId == item.id
                            val isEmoji = item.kind == "EMOJI"
                            val isGif = item.kind == "GIF"
                            val itemTextColor = parseColorSafe(item.textColorHex, Color.White)
                            val itemBgColor = if (item.bgColorHex == "TRANSPARENT" || item.bgColorHex.isBlank()) {
                                Color.Transparent
                            } else {
                                parseColorSafe(item.bgColorHex, Color.Black).copy(alpha = 0.72f)
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .graphicsLayer(
                                        scaleX = item.scale.toFloat().coerceIn(0.4f, 4.0f),
                                        scaleY = item.scale.toFloat().coerceIn(0.4f, 4.0f),
                                        translationX = item.x.toFloat() * canvasSize.width,
                                        translationY = item.y.toFloat() * canvasSize.height
                                    )
                                    .pointerInput(item.id) {
                                        detectTapGestures(
                                            onTap = {
                                                selectedOverlayId = item.id
                                                isPollSelected = false
                                                isMusicSelected = false
                                            },
                                            onDoubleTap = {
                                                selectedOverlayId = item.id
                                                isPollSelected = false
                                                isMusicSelected = false
                                                if (item.kind == "TEXT") {
                                                    editingTextItem = item
                                                    showTextEditorSheet = true
                                                }
                                            }
                                        )
                                    }
                                    .pointerInput(item.id, canvasSize) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val index = overlays.indexOfFirst { it.id == item.id }
                                            if (index >= 0) {
                                                val current = overlays[index]
                                                val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                                val h = canvasSize.height.coerceAtLeast(1).toFloat()
                                                val nextScale = (current.scale * zoom).coerceIn(0.45, 3.6)
                                                val rawX = (current.x + pan.x / w).coerceIn(-0.46, 0.46)
                                                val rawY = (current.y + pan.y / h).coerceIn(-0.46, 0.46)
                                                showVerticalGuide = kotlin.math.abs(rawX) < 0.025
                                                showHorizontalGuide = kotlin.math.abs(rawY) < 0.025
                                                overlays[index] = current.copy(scale = nextScale, x = rawX, y = rawY)
                                                selectedOverlayId = item.id
                                                isPollSelected = false
                                                isMusicSelected = false
                                            }
                                        }
                                    }
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                width = 1.5.dp,
                                                color = Color.White,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isEmoji || isGif) Color.Transparent else itemBgColor)
                                    .padding(horizontal = if (isEmoji || isGif) 4.dp else 12.dp, vertical = if (isEmoji || isGif) 4.dp else 7.dp)
                            ) {
                                when {
                                    isGif -> {
                                        StatusGifOverlayImage(
                                            gifValue = item.text,
                                            contentDescription = "GIF çıkartması",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .size(118.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                        )
                                    }
                                    isEmoji -> {
                                        Text(
                                            text = item.text,
                                            fontSize = item.fontSizeSp.toInt().coerceIn(28, 56).sp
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

                        // Draggable / Scalable Poll Sticker
                        if (hasPoll) {
                            val cleanOpts = pollOptions.map { it.trim() }.filter { it.isNotEmpty() }.take(4)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 20.dp)
                                    .graphicsLayer(
                                        scaleX = pollScale.coerceIn(0.55f, 1.8f),
                                        scaleY = pollScale.coerceIn(0.55f, 1.8f),
                                        translationX = pollOffsetX * canvasSize.width,
                                        translationY = pollOffsetY * canvasSize.height
                                    )
                                    .pointerInput(hasPoll) {
                                        detectTapGestures(
                                            onTap = {
                                                isPollSelected = true
                                                selectedOverlayId = null
                                                isMusicSelected = false
                                            },
                                            onDoubleTap = {
                                                isPollSelected = true
                                                selectedOverlayId = null
                                                isMusicSelected = false
                                                showPollEditorSheet = true
                                            }
                                        )
                                    }
                                    .pointerInput(hasPoll, canvasSize) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            pollScale = (pollScale * zoom).coerceIn(0.6f, 1.5f)
                                            val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                            val h = canvasSize.height.coerceAtLeast(1).toFloat()
                                            pollOffsetX = (pollOffsetX + pan.x / w).coerceIn(-0.42f, 0.42f)
                                            pollOffsetY = (pollOffsetY + pan.y / h).coerceIn(-0.42f, 0.42f)
                                            showVerticalGuide = kotlin.math.abs(pollOffsetX) < 0.025f
                                            showHorizontalGuide = kotlin.math.abs(pollOffsetY) < 0.025f
                                            isPollSelected = true
                                            selectedOverlayId = null
                                        }
                                    }
                                    .then(
                                        if (isPollSelected) {
                                            Modifier.border(1.5.dp, Color.White, RoundedCornerShape(20.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                StatusPollCard(
                                    question = pollQuestion.trim(),
                                    options = cleanOpts,
                                    votes = emptyMap(),
                                    currentUid = "",
                                    interactive = false,
                                    onVote = {}
                                )
                            }
                        }

                        // Draggable & Scalable "Soru Sor" Question Box Sticker
                        if (hasQuestionBox) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 24.dp)
                                    .graphicsLayer(
                                        scaleX = questionBoxScale,
                                        scaleY = questionBoxScale,
                                        translationX = questionBoxOffsetX * canvasSize.width,
                                        translationY = questionBoxOffsetY * canvasSize.height
                                    )
                                    .pointerInput(hasQuestionBox) {
                                        detectTapGestures(
                                            onTap = {
                                                isQuestionBoxSelected = true
                                                isQuestionReplySelected = false
                                                isPollSelected = false
                                                selectedOverlayId = null
                                                isMusicSelected = false
                                            },
                                            onDoubleTap = {
                                                isQuestionBoxSelected = true
                                                isQuestionReplySelected = false
                                                isPollSelected = false
                                                selectedOverlayId = null
                                                isMusicSelected = false
                                                showQuestionBoxEditorSheet = true
                                            }
                                        )
                                    }
                                    .pointerInput(hasQuestionBox, canvasSize) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            questionBoxScale = (questionBoxScale * zoom).coerceIn(0.6f, 1.45f)
                                            val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                            val h = canvasSize.height.coerceAtLeast(1).toFloat()
                                            questionBoxOffsetX = (questionBoxOffsetX + pan.x / w).coerceIn(-0.42f, 0.42f)
                                            questionBoxOffsetY = (questionBoxOffsetY + pan.y / h).coerceIn(-0.42f, 0.42f)
                                            showVerticalGuide = kotlin.math.abs(questionBoxOffsetX) < 0.025f
                                            showHorizontalGuide = kotlin.math.abs(questionBoxOffsetY) < 0.025f
                                            isQuestionBoxSelected = true
                                            isQuestionReplySelected = false
                                            isPollSelected = false
                                            selectedOverlayId = null
                                            isMusicSelected = false
                                        }
                                    }
                                    .then(
                                        if (isQuestionBoxSelected) {
                                            Modifier.border(1.5.dp, Color.White, RoundedCornerShape(22.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                StatusQuestionBoxCard(
                                    prompt = questionBoxPrompt,
                                    isOwner = false,
                                    responsesCount = 0,
                                    interactive = false,
                                    onClick = {}
                                )
                            }
                        }

                        // Draggable & Scalable Re-shared Question Response Card
                        if (hasQuestionReply) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 24.dp)
                                    .graphicsLayer(
                                        scaleX = questionReplyScale,
                                        scaleY = questionReplyScale,
                                        translationX = questionReplyOffsetX * canvasSize.width,
                                        translationY = questionReplyOffsetY * canvasSize.height
                                    )
                                    .pointerInput(hasQuestionReply) {
                                        detectTapGestures(
                                            onTap = {
                                                isQuestionReplySelected = true
                                                isQuestionBoxSelected = false
                                                isPollSelected = false
                                                selectedOverlayId = null
                                                isMusicSelected = false
                                            }
                                        )
                                    }
                                    .pointerInput(hasQuestionReply, canvasSize) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            questionReplyScale = (questionReplyScale * zoom).coerceIn(0.6f, 1.45f)
                                            val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                            val h = canvasSize.height.coerceAtLeast(1).toFloat()
                                            questionReplyOffsetX = (questionReplyOffsetX + pan.x / w).coerceIn(-0.42f, 0.42f)
                                            questionReplyOffsetY = (questionReplyOffsetY + pan.y / h).coerceIn(-0.42f, 0.42f)
                                            showVerticalGuide = kotlin.math.abs(questionReplyOffsetX) < 0.025f
                                            showHorizontalGuide = kotlin.math.abs(questionReplyOffsetY) < 0.025f
                                            isQuestionReplySelected = true
                                            isQuestionBoxSelected = false
                                            isPollSelected = false
                                            selectedOverlayId = null
                                            isMusicSelected = false
                                        }
                                    }
                                    .then(
                                        if (isQuestionReplySelected) {
                                            Modifier.border(1.5.dp, Color.White, RoundedCornerShape(22.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                StatusQuestionReplyCard(
                                    prompt = questionReplyPrompt,
                                    responseText = questionReplyText,
                                    authorName = questionReplyAuthorName
                                )
                            }
                        }

                        // Subtle Snap-to-Center Alignment Guides while dragging
                        if (showVerticalGuide) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(Turquoise.copy(alpha = 0.72f))
                            )
                        }
                        if (showHorizontalGuide) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Turquoise.copy(alpha = 0.72f))
                            )
                        }

                        // Top-Right Quick Canvas Actions (Media Swap & Reset)
                        if (hasCanvasAdjustments || (selectedType != StatusType.TEXT && selectedMediaUrl != null)) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (selectedType != StatusType.TEXT && selectedMediaUrl != null) {
                                    Surface(
                                        onClick = {
                                            if (selectedType == StatusType.IMAGE) {
                                                if (isGifBackground) {
                                                    gifPickerMode = StatusGifPickerMode.BACKGROUND
                                                } else {
                                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                }
                                            } else {
                                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                            }
                                        },
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.55f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isGifBackground) Icons.Rounded.GifBox else Icons.Rounded.PhotoLibrary,
                                                contentDescription = "Medyayı değiştir",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                if (hasCanvasAdjustments) {
                                    Surface(
                                        onClick = { resetAllTransforms() },
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.55f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.RestartAlt,
                                                contentDescription = "Konumu sıfırla",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Draggable & Scalable Music Sticker (freely movable & resizable)
                        selectedMusic?.let { music ->
                            val composerStyle = safeEnum(music.displayStyle, MusicDisplayStyle.COMPACT_CHIP)
                            if (composerStyle == MusicDisplayStyle.HIDDEN) {
                                Surface(
                                    onClick = {
                                        isMusicSelected = true
                                        selectedOverlayId = null
                                        isPollSelected = false
                                    },
                                    color = Color.Black.copy(alpha = 0.58f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MusicNote,
                                            contentDescription = "Gizli müzik",
                                            tint = Turquoise,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "${music.title.take(16)} (Gizli)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else {
                                val safeMusicScale = music.scale.toFloat().coerceIn(0.55f, 1.45f)
                                val safeMusicX = music.offsetX.toFloat().coerceIn(-0.42f, 0.42f)
                                val safeMusicY = music.offsetY.toFloat().coerceIn(-0.42f, 0.42f)
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .graphicsLayer(
                                            scaleX = safeMusicScale,
                                            scaleY = safeMusicScale,
                                            translationX = safeMusicX * canvasSize.width,
                                            translationY = safeMusicY * canvasSize.height
                                        )
                                        .pointerInput(music.videoId) {
                                            detectTapGestures(
                                                onTap = {
                                                    isMusicSelected = true
                                                    selectedOverlayId = null
                                                    isPollSelected = false
                                                },
                                                onDoubleTap = {
                                                    isMusicSelected = true
                                                    selectedOverlayId = null
                                                    isPollSelected = false
                                                    isComposerMusicPlaying = false
                                                    showMusicPickerSheet = true
                                                }
                                            )
                                        }
                                        .pointerInput(music.videoId, canvasSize) {
                                            detectTransformGestures { _, pan, zoom, _ ->
                                                val current = selectedMusic ?: return@detectTransformGestures
                                                val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                                val h = canvasSize.height.coerceAtLeast(1).toFloat()
                                                val nextScale = (current.scale * zoom).coerceIn(0.55, 1.45)
                                                val nextX = (current.offsetX + pan.x / w).coerceIn(-0.42, 0.42)
                                                val nextY = (current.offsetY + pan.y / h).coerceIn(-0.42, 0.42)
                                                showVerticalGuide = kotlin.math.abs(nextX) < 0.025
                                                showHorizontalGuide = kotlin.math.abs(nextY) < 0.025
                                                selectedMusic = current.copy(
                                                    offsetX = nextX,
                                                    offsetY = nextY,
                                                    scale = nextScale
                                                )
                                                isMusicSelected = true
                                                selectedOverlayId = null
                                                isPollSelected = false
                                            }
                                        }
                                        .then(
                                            if (isMusicSelected) {
                                                Modifier.border(
                                                    width = 1.5.dp,
                                                    color = Turquoise,
                                                    shape = RoundedCornerShape(16.dp)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(2.dp)
                                        .testTag("composer_music_sticker")
                                ) {
                                    StatusMusicStickerOverlay(
                                        title = music.title,
                                        artist = music.artist,
                                        artworkUrl = music.artworkUrl,
                                        isPlaying = isComposerMusicPlaying && !showMusicPickerSheet,
                                        isMuted = false,
                                        showMuteToggle = false,
                                        displayStyle = composerStyle
                                    )
                                }
                            }
                        }

                        // Contextual Selection Floating Pill (Scale - / +, Style, Edit, Delete)
                        val activeOverlay = overlays.firstOrNull { it.id == selectedOverlayId }
                        val activeMusic = selectedMusic?.takeIf { isMusicSelected }
                        if (activeOverlay != null || isPollSelected || isQuestionBoxSelected || isQuestionReplySelected || activeMusic != null) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.84f),
                                shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            when {
                                                activeOverlay != null -> {
                                                    val idx = overlays.indexOfFirst { it.id == activeOverlay.id }
                                                    if (idx >= 0) {
                                                        overlays[idx] = activeOverlay.copy(
                                                            scale = (activeOverlay.scale - 0.15).coerceIn(0.45, 3.6)
                                                        )
                                                    }
                                                }
                                                isPollSelected -> {
                                                    pollScale = (pollScale - 0.1f).coerceIn(0.6f, 1.5f)
                                                }
                                                isQuestionBoxSelected -> {
                                                    questionBoxScale = (questionBoxScale - 0.1f).coerceIn(0.6f, 1.45f)
                                                }
                                                isQuestionReplySelected -> {
                                                    questionReplyScale = (questionReplyScale - 0.1f).coerceIn(0.6f, 1.45f)
                                                }
                                                activeMusic != null -> {
                                                    selectedMusic = activeMusic.copy(
                                                        scale = (activeMusic.scale - 0.10).coerceIn(0.55, 1.45)
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(36.dp).testTag("composer_selection_shrink")
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Küçült", tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                    if (activeMusic != null) {
                                        Text(
                                            text = "%${(activeMusic.scale * 100).toInt()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Turquoise,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 2.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            when {
                                                activeOverlay != null -> {
                                                    val idx = overlays.indexOfFirst { it.id == activeOverlay.id }
                                                    if (idx >= 0) {
                                                        overlays[idx] = activeOverlay.copy(
                                                            scale = (activeOverlay.scale + 0.15).coerceIn(0.45, 3.6)
                                                        )
                                                    }
                                                }
                                                isPollSelected -> {
                                                    pollScale = (pollScale + 0.1f).coerceIn(0.6f, 1.5f)
                                                }
                                                isQuestionBoxSelected -> {
                                                    questionBoxScale = (questionBoxScale + 0.1f).coerceIn(0.6f, 1.45f)
                                                }
                                                isQuestionReplySelected -> {
                                                    questionReplyScale = (questionReplyScale + 0.1f).coerceIn(0.6f, 1.45f)
                                                }
                                                activeMusic != null -> {
                                                    selectedMusic = activeMusic.copy(
                                                        scale = (activeMusic.scale + 0.10).coerceIn(0.55, 1.45)
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(36.dp).testTag("composer_selection_grow")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Büyüt", tint = Color.White, modifier = Modifier.size(16.dp))
                                    }

                                    if (activeOverlay?.kind == "TEXT") {
                                        TextButton(
                                            onClick = {
                                                editingTextItem = activeOverlay
                                                showTextEditorSheet = true
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Düzenle", color = Color.White)
                                        }
                                    } else if (isPollSelected) {
                                        TextButton(onClick = { showPollEditorSheet = true }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Düzenle", color = Color.White)
                                        }
                                    } else if (isQuestionBoxSelected) {
                                        TextButton(onClick = { showQuestionBoxEditorSheet = true }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Düzenle", color = Color.White)
                                        }
                                    } else if (activeMusic != null) {
                                        IconButton(
                                            onClick = {
                                                composerMusicError = null
                                                isComposerMusicPlaying = !isComposerMusicPlaying
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isComposerMusicPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isComposerMusicPlaying) "Duraklat" else "Oynat",
                                                tint = Turquoise,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                val styles = listOf(
                                                    MusicDisplayStyle.COMPACT_CHIP,
                                                    MusicDisplayStyle.GLASS_PILL,
                                                    MusicDisplayStyle.ALBUM_CARD,
                                                    MusicDisplayStyle.MINIMAL_TEXT
                                                )
                                                val curr = safeEnum(activeMusic.displayStyle, MusicDisplayStyle.COMPACT_CHIP)
                                                val next = styles[(styles.indexOf(curr) + 1) % styles.size]
                                                selectedMusic = activeMusic.copy(displayStyle = next.name)
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Style, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("Stil", color = Color.White)
                                        }
                                        TextButton(
                                            onClick = {
                                                isComposerMusicPlaying = false
                                                showMusicPickerSheet = true
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("Ayarla", color = Color.White)
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            when {
                                                activeOverlay != null -> {
                                                    val idx = overlays.indexOfFirst { it.id == activeOverlay.id }
                                                    if (idx >= 0) {
                                                        overlays[idx] = activeOverlay.copy(x = 0.0, y = 0.0)
                                                    }
                                                }
                                                isPollSelected -> {
                                                    pollOffsetX = 0f
                                                    pollOffsetY = 0f
                                                }
                                                isQuestionBoxSelected -> {
                                                    questionBoxOffsetX = 0f
                                                    questionBoxOffsetY = 0f
                                                }
                                                isQuestionReplySelected -> {
                                                    questionReplyOffsetX = 0f
                                                    questionReplyOffsetY = 0f
                                                }
                                                activeMusic != null -> {
                                                    selectedMusic = activeMusic.copy(offsetX = 0.0, offsetY = -0.25)
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(36.dp).testTag("composer_selection_center")
                                    ) {
                                        Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Ortala", tint = Turquoise, modifier = Modifier.size(16.dp))
                                    }

                                    if (activeOverlay != null) {
                                        if (overlays.size > 1 && overlays.lastOrNull()?.id != activeOverlay.id) {
                                            IconButton(
                                                onClick = {
                                                    val idx = overlays.indexOfFirst { it.id == activeOverlay.id }
                                                    if (idx in 0 until overlays.lastIndex) {
                                                        val item = overlays.removeAt(idx)
                                                        overlays.add(item)
                                                    }
                                                },
                                                modifier = Modifier.size(36.dp).testTag("composer_selection_bring_front")
                                            ) {
                                                Icon(Icons.Rounded.VerticalAlignTop, contentDescription = "Öne al", tint = Color.White, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                val clone = activeOverlay.copy(
                                                    id = "dup_${System.currentTimeMillis()}_${overlays.size}",
                                                    x = (activeOverlay.x + 0.06).coerceIn(-0.4, 0.4),
                                                    y = (activeOverlay.y + 0.06).coerceIn(-0.4, 0.4)
                                                )
                                                overlays.add(clone)
                                                selectedOverlayId = clone.id
                                            },
                                            modifier = Modifier.size(36.dp).testTag("composer_selection_duplicate")
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Çoğalt", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }

                                    TextButton(
                                        onClick = {
                                            when {
                                                activeOverlay != null -> {
                                                    overlays.removeAll { it.id == activeOverlay.id }
                                                    selectedOverlayId = null
                                                }
                                                isPollSelected -> {
                                                    pollQuestion = ""
                                                    pollOptions = listOf("", "")
                                                    isPollSelected = false
                                                }
                                                isQuestionBoxSelected -> {
                                                    questionBoxPrompt = ""
                                                    isQuestionBoxSelected = false
                                                }
                                                isQuestionReplySelected -> {
                                                    questionReplyPrompt = ""
                                                    questionReplyText = ""
                                                    questionReplyAuthorName = ""
                                                    isQuestionReplySelected = false
                                                }
                                                activeMusic != null -> {
                                                    isComposerMusicPlaying = false
                                                    selectedMusic = null
                                                    isMusicSelected = false
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("Sil", color = Color(0xFFFF6B6B))
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Organized Tabbed Studio Dock (Contextual Tray + Unified 4-Tab Bar)
                Surface(
                    color = Color(0xFF121A2B),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    tonalElevation = 6.dp,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(top = 8.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Contextual Active Tray (Cleanly isolated by active tab; collapses to NONE for canvas focus)
                        AnimatedVisibility(visible = activeDockTab == StudioDockTab.BACKGROUND) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.06f),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        StudioSegmentTab(
                                            label = "Tuval",
                                            icon = Icons.Rounded.Palette,
                                            selected = selectedType == StatusType.TEXT,
                                            onClick = {
                                                selectedType = StatusType.TEXT
                                                isGifBackground = false
                                                selectedMediaUrl = null
                                                durationSec = durationSec.coerceIn(3f, 30f)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        StudioSegmentTab(
                                            label = strings.photo,
                                            icon = Icons.Rounded.Image,
                                            selected = selectedType == StatusType.IMAGE && !isGifBackground,
                                            onClick = {
                                                selectedType = StatusType.IMAGE
                                                isGifBackground = false
                                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        StudioSegmentTab(
                                            label = "GIF Fon",
                                            icon = Icons.Rounded.GifBox,
                                            selected = selectedType == StatusType.IMAGE && isGifBackground,
                                            onClick = {
                                                gifPickerMode = StatusGifPickerMode.BACKGROUND
                                            },
                                            modifier = Modifier.weight(1f).testTag("status_mode_gif_tab")
                                        )
                                        StudioSegmentTab(
                                            label = strings.video,
                                            icon = Icons.Rounded.Videocam,
                                            selected = selectedType == StatusType.VIDEO,
                                            onClick = {
                                                selectedType = StatusType.VIDEO
                                                isGifBackground = false
                                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                if (selectedType != StatusType.VIDEO) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        STUDIO_THEME_PRESETS.forEach { preset ->
                                            val isCurrent = bgColorHex.equals(preset.bgHex, ignoreCase = true)
                                            val presetColor = parseColorSafe(preset.bgHex, PrimaryBlue)
                                            Surface(
                                                onClick = { bgColorHex = preset.bgHex },
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isCurrent) presetColor.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.06f),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isCurrent) presetColor else Color.White.copy(alpha = 0.14f)
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(presetColor)
                                                    )
                                                    Text(
                                                        text = preset.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White,
                                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                }
                                            }
                                        }
                                        STATUS_BG_COLORS.forEach { hex ->
                                            StudioColorCircle(
                                                color = parseColorSafe(hex, PrimaryBlue),
                                                selected = bgColorHex == hex,
                                                onClick = { bgColorHex = hex },
                                                sizeDp = 26
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = activeDockTab == StudioDockTab.DESIGN) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StudioToolTile(
                                    label = "Şablon",
                                    icon = Icons.Rounded.AutoAwesome,
                                    accentColor = Color(0xFF38BDF8),
                                    onClick = { showTemplateSheet = true },
                                    modifier = Modifier
                                        .width(68.dp)
                                        .testTag("status_open_templates_button")
                                )
                                StudioToolTile(
                                    label = "Metin",
                                    icon = Icons.Rounded.TextFields,
                                    accentColor = Turquoise,
                                    badgeText = if (textCount > 0) textCount.toString() else null,
                                    isActive = textCount > 0,
                                    onClick = {
                                        editingTextItem = null
                                        showTextEditorSheet = true
                                    },
                                    modifier = Modifier
                                        .width(64.dp)
                                        .testTag("status_add_text_button")
                                )
                                StudioToolTile(
                                    label = "Çıkartma",
                                    icon = Icons.Rounded.Style,
                                    accentColor = Color(0xFF34D399),
                                    isActive = showStickerSheet,
                                    onClick = { showStickerSheet = true },
                                    modifier = Modifier
                                        .width(70.dp)
                                        .testTag("status_add_sticker_button")
                                )
                                StudioToolTile(
                                    label = "Emoji",
                                    icon = Icons.Rounded.EmojiEmotions,
                                    accentColor = Color(0xFFFBBF24),
                                    badgeText = if (emojiCount > 0) emojiCount.toString() else null,
                                    isActive = emojiCount > 0,
                                    onClick = { showEmojiPickerSheet = true },
                                    modifier = Modifier
                                        .width(64.dp)
                                        .testTag("status_add_emoji_button")
                                )
                                StudioToolTile(
                                    label = "GIF",
                                    icon = Icons.Rounded.GifBox,
                                    accentColor = Color(0xFFF472B6),
                                    badgeText = if (gifOverlayCount > 0) gifOverlayCount.toString() else null,
                                    isActive = gifOverlayCount > 0 || isGifBackground,
                                    onClick = { gifPickerMode = StatusGifPickerMode.STICKER },
                                    modifier = Modifier
                                        .width(64.dp)
                                        .testTag("status_add_gif_button")
                                )
                                StudioToolTile(
                                    label = "Anket",
                                    icon = Icons.Rounded.Poll,
                                    accentColor = PrimaryBlue,
                                    isActive = hasPoll,
                                    onClick = { showPollEditorSheet = true },
                                    modifier = Modifier
                                        .width(64.dp)
                                        .testTag("status_add_poll_button")
                                )
                                StudioToolTile(
                                    label = "Soru Sor",
                                    icon = Icons.Rounded.Quiz,
                                    accentColor = Color(0xFFA855F7),
                                    isActive = hasQuestionBox,
                                    onClick = { showQuestionBoxEditorSheet = true },
                                    modifier = Modifier
                                        .width(68.dp)
                                        .testTag("status_add_question_box_button")
                                )
                                StudioToolTile(
                                    label = "Müzik",
                                    icon = Icons.Rounded.MusicNote,
                                    accentColor = PurpleAccent,
                                    isActive = selectedMusic != null,
                                    onClick = {
                                        isComposerMusicPlaying = false
                                        showMusicPickerSheet = true
                                    },
                                    modifier = Modifier
                                        .width(64.dp)
                                        .testTag("add_status_music_button")
                                )
                            }
                        }

                        // Primary 4-Button Studio Navigation Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StudioSegmentTab(
                                label = "Zemin",
                                icon = Icons.Rounded.Palette,
                                selected = activeDockTab == StudioDockTab.BACKGROUND,
                                onClick = {
                                    activeDockTab = if (activeDockTab == StudioDockTab.BACKGROUND) {
                                        StudioDockTab.NONE
                                    } else {
                                        StudioDockTab.BACKGROUND
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("status_studio_tab_background")
                            )
                            StudioSegmentTab(
                                label = "Ekle",
                                icon = Icons.Rounded.AutoAwesome,
                                selected = activeDockTab == StudioDockTab.DESIGN,
                                onClick = {
                                    activeDockTab = if (activeDockTab == StudioDockTab.DESIGN) {
                                        StudioDockTab.NONE
                                    } else {
                                        StudioDockTab.DESIGN
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("status_studio_tab_design")
                            )
                            StudioSegmentTab(
                                label = if (totalLayerCount > 0) "Katman ($totalLayerCount)" else "Katman",
                                icon = Icons.Rounded.Layers,
                                selected = showLayersSheet,
                                onClick = { showLayersSheet = true },
                                modifier = Modifier
                                    .weight(1.1f)
                                    .testTag("status_studio_tab_layers")
                            )
                            IconButton(
                                onClick = {
                                    activeDockTab = if (activeDockTab == StudioDockTab.NONE) {
                                        StudioDockTab.DESIGN
                                    } else {
                                        StudioDockTab.NONE
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("status_studio_collapse_toggle")
                            ) {
                                Icon(
                                    imageVector = if (activeDockTab == StudioDockTab.NONE) {
                                        Icons.Rounded.KeyboardArrowUp
                                    } else {
                                        Icons.Rounded.KeyboardArrowDown
                                    },
                                    contentDescription = if (activeDockTab == StudioDockTab.NONE) "Paneli aç" else "Paneli daralt",
                                    tint = Color.White.copy(alpha = 0.78f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Add / Edit Text Overlay Sheet
    if (showTextEditorSheet) {
        StatusTextOverlayEditorSheet(
            initialItem = editingTextItem,
            previewBgColorHex = bgColorHex,
            onSave = { saved ->
                val idx = overlays.indexOfFirst { it.id == saved.id }
                if (idx >= 0) {
                    overlays[idx] = saved
                } else {
                    val staggerY = ((overlays.size % 5) - 2) * 0.08
                    overlays.add(saved.copy(y = staggerY))
                }
                selectedOverlayId = saved.id
                isPollSelected = false
                showTextEditorSheet = false
            },
            onDismiss = { showTextEditorSheet = false }
        )
    }

    // Searchable Emoji Sticker Picker Sheet
    if (showEmojiPickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showEmojiPickerSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            properties = nonDismissingModalSheetProperties()
        ) {
            ModalSheetImeBackHandler(onDismiss = { showEmojiPickerSheet = false })
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Duruma Emoji Ekle",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { showEmojiPickerSheet = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                    }
                }
                SearchableEmojiPickerContent(
                    onEmojiSelected = { emoji ->
                        val staggerX = (((overlays.size % 3) - 1) * 0.12)
                        val staggerY = (((overlays.size % 4) - 1.5) * 0.10)
                        val newItem = StatusOverlayItem(
                            id = "em_${System.currentTimeMillis()}_${overlays.size}",
                            kind = "EMOJI",
                            text = emoji,
                            fontSizeSp = 40L,
                            x = staggerX,
                            y = staggerY,
                            scale = 1.0
                        )
                        overlays.add(newItem)
                        selectedOverlayId = newItem.id
                        isPollSelected = false
                        showEmojiPickerSheet = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }

    if (showStickerSheet) {
        StatusStickerTemplateSheet(
            onSelectSticker = { sticker ->
                val staggerY = ((overlays.size % 5) - 2) * 0.08
                overlays.add(sticker.copy(y = staggerY))
                selectedOverlayId = sticker.id
                isPollSelected = false
                isQuestionBoxSelected = false
                isQuestionReplySelected = false
                isMusicSelected = false
            },
            onOpenQuestionBox = { showQuestionBoxEditorSheet = true },
            hasQuestionBox = hasQuestionBox,
            onDismiss = { showStickerSheet = false }
        )
    }

    if (showQuestionBoxEditorSheet) {
        StatusQuestionBoxEditorSheet(
            initialPrompt = questionBoxPrompt,
            onSave = { prompt ->
                questionBoxPrompt = prompt
                isQuestionBoxSelected = true
                isQuestionReplySelected = false
                isPollSelected = false
                selectedOverlayId = null
                isMusicSelected = false
                showQuestionBoxEditorSheet = false
            },
            onRemove = {
                questionBoxPrompt = ""
                isQuestionBoxSelected = false
                showQuestionBoxEditorSheet = false
            },
            onDismiss = { showQuestionBoxEditorSheet = false }
        )
    }

    // Poll Creator / Editor Sheet
    if (showPollEditorSheet) {
        StatusPollEditorSheet(
            initialQuestion = pollQuestion,
            initialOptions = pollOptions,
            onSave = { q, opts ->
                pollQuestion = q
                pollOptions = opts
                isPollSelected = true
                selectedOverlayId = null
                showPollEditorSheet = false
            },
            onRemove = {
                pollQuestion = ""
                pollOptions = listOf("", "")
                isPollSelected = false
                showPollEditorSheet = false
            },
            onDismiss = { showPollEditorSheet = false }
        )
    }

    // Unified Status Settings Sheet
    if (showStudioSettingsSheet) {
        StatusStudioSettingsSheet(
            bgColorHex = bgColorHex,
            onSelectBgColor = { bgColorHex = it },
            durationSec = durationSec,
            maxDurationSec = maxDurationSec,
            selectedType = selectedType,
            onDurationChange = { durationSec = it },
            privacy = privacy,
            onPrivacyChange = { privacy = it },
            followerUids = followerUids,
            candidateProfiles = candidateProfiles,
            selectedAudienceUids = selectedAudienceUids,
            onSelectedAudienceChange = { selectedAudienceUids = it },
            allowShare = allowShare,
            onAllowShareChange = { allowShare = it },
            hasCanvasAdjustments = hasCanvasAdjustments,
            onResetCanvas = resetAllTransforms,
            onDismiss = { showStudioSettingsSheet = false }
        )
    }

    if (showMusicPickerSheet) {
        YouTubeMusicPickerSheet(
            initialMusic = selectedMusic,
            statusDurationSec = durationSec.toInt().coerceIn(3, maxDurationSec),
            onSelectMusic = { track ->
                composerMusicError = null
                selectedMusic = track
                isMusicSelected = true
                selectedOverlayId = null
                isPollSelected = false
                isComposerMusicPlaying = true
            },
            onRemoveMusic = {
                composerMusicError = null
                isComposerMusicPlaying = false
                isMusicSelected = false
                selectedMusic = null
            },
            onDismiss = { showMusicPickerSheet = false }
        )
    }

    if (showTemplateSheet) {
        StatusDesignTemplateSheet(
            onApplyTemplate = { tpl ->
                if (selectedType == StatusType.VIDEO) {
                    selectedType = StatusType.TEXT
                    selectedMediaUrl = null
                    isGifBackground = false
                }
                bgColorHex = tpl.bgHex
                overlays.clear()
                overlays.addAll(tpl.overlays)
                selectedOverlayId = tpl.overlays.firstOrNull()?.id
                if (tpl.pollQuestion.isNotBlank() && tpl.pollOptions.size >= 2) {
                    pollQuestion = tpl.pollQuestion
                    pollOptions = tpl.pollOptions
                    pollOffsetX = 0f
                    pollOffsetY = 0.08f
                    pollScale = 1f
                }
                isPollSelected = false
                isMusicSelected = false
            },
            onDismiss = { showTemplateSheet = false }
        )
    }

    if (showLayersSheet) {
        StatusLayersSheet(
            overlays = overlays.toList(),
            selectedOverlayId = selectedOverlayId,
            hasPoll = hasPoll,
            pollQuestion = pollQuestion,
            isPollSelected = isPollSelected,
            hasMusic = selectedMusic != null,
            musicTitle = selectedMusic?.title.orEmpty(),
            isMusicSelected = isMusicSelected,
            onSelectOverlay = { id ->
                selectedOverlayId = id
                isPollSelected = false
                isMusicSelected = false
            },
            onEditOverlay = { item ->
                editingTextItem = item
                showTextEditorSheet = true
            },
            onBringOverlayFront = { id ->
                val idx = overlays.indexOfFirst { it.id == id }
                if (idx in 0 until overlays.lastIndex) {
                    val moved = overlays.removeAt(idx)
                    overlays.add(moved)
                }
                selectedOverlayId = id
            },
            onDuplicateOverlay = { item ->
                val clone = item.copy(
                    id = "dup_${System.currentTimeMillis()}_${overlays.size}",
                    x = (item.x + 0.06).coerceIn(-0.4, 0.4),
                    y = (item.y + 0.06).coerceIn(-0.4, 0.4)
                )
                overlays.add(clone)
                selectedOverlayId = clone.id
            },
            onDeleteOverlay = { id ->
                overlays.removeAll { it.id == id }
                if (selectedOverlayId == id) selectedOverlayId = null
            },
            onSelectPoll = {
                isPollSelected = true
                selectedOverlayId = null
                isMusicSelected = false
            },
            onEditPoll = { showPollEditorSheet = true },
            onDeletePoll = {
                pollQuestion = ""
                pollOptions = listOf("", "")
                isPollSelected = false
            },
            onSelectMusic = {
                isMusicSelected = true
                selectedOverlayId = null
                isPollSelected = false
            },
            onEditMusic = {
                isComposerMusicPlaying = false
                showMusicPickerSheet = true
            },
            onDeleteMusic = {
                isComposerMusicPlaying = false
                selectedMusic = null
                isMusicSelected = false
            },
            onDismiss = { showLayersSheet = false }
        )
    }

    gifPickerMode?.let { activeMode ->
        StatusGifPickerSheet(
            mode = activeMode,
            onSelectGif = { overlayValue, bgDataUrl ->
                if (activeMode == StatusGifPickerMode.BACKGROUND) {
                    selectedType = StatusType.IMAGE
                    isGifBackground = true
                    selectedMediaUrl = bgDataUrl
                    durationSec = durationSec.coerceIn(3f, 30f)
                    mediaScale = 1f
                    mediaOffsetX = 0f
                    mediaOffsetY = 0f
                } else {
                    val staggerX = (((overlays.size % 3) - 1) * 0.12)
                    val staggerY = (((overlays.size % 4) - 1.5) * 0.10)
                    val gifOverlay = StatusOverlayItem(
                        id = "gif_${System.currentTimeMillis()}_${overlays.size}",
                        kind = "GIF",
                        text = overlayValue,
                        fontSizeSp = 24L,
                        x = staggerX,
                        y = staggerY,
                        scale = 1.0
                    )
                    overlays.add(gifOverlay)
                    selectedOverlayId = gifOverlay.id
                    isPollSelected = false
                    isMusicSelected = false
                }
            },
            onDismiss = { gifPickerMode = null }
        )
    }
}

@Composable
private fun StudioSegmentTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = if (selected) PrimaryBlue else Color.Transparent,
        modifier = modifier.height(38.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else Color.White.copy(alpha = 0.68f),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun StudioToolTile(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    isActive: Boolean = false,
    badgeText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) accentColor.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) accentColor.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f)
        ),
        modifier = modifier.height(58.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.92f),
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (!badgeText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 5.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0A0F1A)
                    )
                }
            }
        }
    }
}
