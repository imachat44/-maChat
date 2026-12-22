package com.example.features.status

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.model.MusicDisplayStyle
import com.example.core.model.StatusMusicTrack
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GradientIconBadge
import com.example.ui.components.ModalSheetImeBackHandler
import com.example.ui.components.nonDismissingModalSheetProperties
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class MusicMoodChip(val label: String, val query: String)

private val MUSIC_MOOD_CHIPS = listOf(
    MusicMoodChip("Popüler Sesler", "türkçe pop"),
    MusicMoodChip("Türkçe Pop", "türkçe hit"),
    MusicMoodChip("Lo-Fi & Chill", "lofi chill"),
    MusicMoodChip("Rap & Trap", "türkçe rap"),
    MusicMoodChip("Akustik", "akustik"),
    MusicMoodChip("Duygusal", "duygusal şarkılar")
)

fun formatMusicSeconds(totalSec: Int): String {
    val safe = totalSec.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "$mins:${secs.toString().padStart(2, '0')}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeMusicPickerSheet(
    initialMusic: StatusMusicTrack?,
    statusDurationSec: Int,
    onSelectMusic: (StatusMusicTrack) -> Unit,
    onRemoveMusic: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var activeMoodLabel by remember { mutableStateOf(MUSIC_MOOD_CHIPS.first().label) }
    var tracks by remember { mutableStateOf<List<StatusMusicTrack>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var searchError by remember { mutableStateOf<String?>(null) }

    // Currently selected track for clip start adjustment, style, size & position
    var selectedTrack by remember { mutableStateOf(initialMusic) }
    var clipStartSec by remember { mutableIntStateOf(initialMusic?.startSec ?: 0) }
    var selectedDisplayStyle by remember {
        mutableStateOf(
            MusicDisplayStyle.entries.firstOrNull { it.name == initialMusic?.displayStyle }
                ?: MusicDisplayStyle.COMPACT_CHIP
        )
    }
    var selectedScale by remember {
        mutableFloatStateOf(initialMusic?.scale?.toFloat()?.coerceIn(0.55f, 1.45f) ?: 0.85f)
    }
    var selectedOffsetX by remember {
        mutableFloatStateOf(initialMusic?.offsetX?.toFloat()?.coerceIn(-0.42f, 0.42f) ?: 0f)
    }
    var selectedOffsetY by remember {
        mutableFloatStateOf(initialMusic?.offsetY?.toFloat()?.coerceIn(-0.42f, 0.42f) ?: -0.30f)
    }
    var previewVideoId by remember { mutableStateOf(initialMusic?.videoId) }
    var isPreviewPlaying by remember { mutableStateOf(initialMusic != null) }
    var isAudioBuffering by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }

    var searchRequestSeq by remember { mutableIntStateOf(0) }

    suspend fun executeSearch(query: String) {
        val reqSeq = ++searchRequestSeq
        isLoading = true
        searchError = null
        try {
            val result = YouTubeMusicSearchRepository.searchAudioTracks(query)
            if (reqSeq != searchRequestSeq) return
            result.onSuccess { list ->
                tracks = list.filter { it.videoId.isNotBlank() }.distinctBy { it.videoId }
                if (tracks.isEmpty()) {
                    searchError = "Aramanızla eşleşen ses bulunamadı."
                }
            }.onFailure { err ->
                searchError = err.localizedMessage ?: "Müzik araması şu anda yapılamadı."
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            if (reqSeq == searchRequestSeq) {
                searchError = t.localizedMessage ?: "Müzik araması şu anda yapılamadı."
            }
        } finally {
            if (reqSeq == searchRequestSeq) {
                isLoading = false
            }
        }
    }

    // Initial load + debounced cancellable search when typing or changing mood chip
    LaunchedEffect(searchQuery, activeMoodLabel) {
        if (searchQuery.isBlank()) {
            val moodQuery = MUSIC_MOOD_CHIPS.firstOrNull { it.label == activeMoodLabel }?.query
                ?: MUSIC_MOOD_CHIPS.first().query
            executeSearch(moodQuery)
        } else {
            delay(450L)
            executeSearch(searchQuery)
        }
    }

    val uniqueTracks = remember(tracks) {
        tracks.filter { it.videoId.isNotBlank() }.distinctBy { it.videoId }
    }

    val dismissSheet = {
        isPreviewPlaying = false
        previewVideoId = null
        onDismiss()
    }
    ModalBottomSheet(
        onDismissRequest = dismissSheet,
        sheetState = sheetState,
        properties = nonDismissingModalSheetProperties(),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        ModalSheetImeBackHandler(onDismiss = dismissSheet)
        Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f).imePadding()) {
            // Hidden Audio-Only Engine (never renders any video UI)
            if (!previewVideoId.isNullOrBlank()) {
                val previewTrack = selectedTrack?.takeIf { it.videoId == previewVideoId }
                    ?: uniqueTracks.firstOrNull { it.videoId == previewVideoId }
                val activeStart = if (selectedTrack?.videoId == previewVideoId) clipStartSec else 0
                HiddenYouTubeAudioEngine(
                    videoId = previewVideoId,
                    directAudioUrl = previewTrack?.audioUrl.orEmpty(),
                    trackTitle = previewTrack?.title.orEmpty(),
                    trackArtist = previewTrack?.artist.orEmpty(),
                    startSec = activeStart,
                    isPlaying = isPreviewPlaying,
                    isMuted = false,
                    onBufferingChange = { isAudioBuffering = it },
                    onPlaybackError = { playbackError = it }
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GradientIconBadge(
                            icon = Icons.Rounded.MusicNote,
                            gradientColors = listOf(Color(0xFFEC4899), PurpleAccent, PrimaryBlue),
                            size = 38.dp,
                            iconSize = 20.dp,
                            cornerRadius = 12.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Müzik & Ses Ekle",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Durumun arka planında çalacak müziği seç",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            isPreviewPlaying = false
                            previewVideoId = null
                            onDismiss()
                        },
                        modifier = Modifier.testTag("music_sheet_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Search bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Şarkı, sanatçı veya müzik ara...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Temizle")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            scope.launch { executeSearch(searchQuery) }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("youtube_music_search_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Mood / quick genre chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MUSIC_MOOD_CHIPS.forEach { chip ->
                        val selected = searchQuery.isBlank() && activeMoodLabel == chip.label
                        FilterChip(
                            selected = selected,
                            onClick = {
                                activeMoodLabel = chip.label
                                searchQuery = ""
                            },
                            label = { Text(chip.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PurpleAccent.copy(alpha = 0.16f),
                                selectedLabelColor = PurpleAccent
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Audio-only Track List
                val listState = rememberLazyListState()
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        isLoading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = PurpleAccent)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Müzikler aranıyor...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        searchError != null && uniqueTracks.isEmpty() -> {
                            EmptyStateView(
                                icon = Icons.Rounded.MusicNote,
                                title = "Ses Bulunamadı",
                                subtitle = searchError ?: "Farklı bir şarkı veya sanatçı adı deneyin.",
                                actionLabel = "Tekrar Dene",
                                onActionClick = {
                                    scope.launch {
                                        val fallbackQuery = searchQuery.ifBlank {
                                            MUSIC_MOOD_CHIPS.firstOrNull { it.label == activeMoodLabel }?.query
                                                ?: MUSIC_MOOD_CHIPS.first().query
                                        }
                                        executeSearch(fallbackQuery)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        else -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .lazyListScrollbar(listState),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(uniqueTracks, key = { it.videoId }) { track ->
                                    val isThisSelected = selectedTrack?.videoId == track.videoId
                                    val isThisPlaying = previewVideoId == track.videoId && isPreviewPlaying
                                    AudioTrackSearchRow(
                                        track = track,
                                        isSelected = isThisSelected,
                                        isPlaying = isThisPlaying,
                                        isBuffering = previewVideoId == track.videoId && isAudioBuffering,
                                        onSelectTrack = {
                                            focusManager.clearFocus()
                                            playbackError = null
                                            selectedTrack = track
                                            clipStartSec = if (initialMusic?.videoId == track.videoId) {
                                                initialMusic.startSec
                                            } else {
                                                0
                                            }
                                            previewVideoId = track.videoId
                                            isPreviewPlaying = true
                                        },
                                        onTogglePreview = {
                                            focusManager.clearFocus()
                                            playbackError = null
                                            if (previewVideoId == track.videoId) {
                                                isPreviewPlaying = !isPreviewPlaying
                                            } else {
                                                selectedTrack = track
                                                clipStartSec = 0
                                                previewVideoId = track.videoId
                                                isPreviewPlaying = true
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Instagram-style Selected Audio Clip Editor Bar
                selectedTrack?.let { chosen ->
                    val maxStart = (chosen.durationSec - statusDurationSec).coerceAtLeast(0)
                    val safeStart = clipStartSec.coerceIn(0, maxStart)
                    val clipEnd = (safeStart + statusDurationSec).coerceAtMost(chosen.durationSec.coerceAtLeast(safeStart + statusDurationSec))

                    Surface(
                        tonalElevation = 6.dp,
                        shadowElevation = 10.dp,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (chosen.artworkUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = chosen.artworkUrl,
                                        contentDescription = chosen.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(PurpleAccent.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = PurpleAccent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = chosen.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${chosen.artist} • ${formatMusicSeconds(safeStart)} - ${formatMusicSeconds(clipEnd)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PurpleAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (previewVideoId == chosen.videoId) {
                                            isPreviewPlaying = !isPreviewPlaying
                                        } else {
                                            previewVideoId = chosen.videoId
                                            isPreviewPlaying = true
                                        }
                                    },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(PurpleAccent.copy(alpha = 0.16f))
                                ) {
                                    Icon(
                                        imageVector = if (previewVideoId == chosen.videoId && isPreviewPlaying) {
                                            Icons.Rounded.Pause
                                        } else {
                                            Icons.Rounded.PlayArrow
                                        },
                                        contentDescription = "Ses Önizle",
                                        tint = PurpleAccent
                                    )
                                }
                            }

                            if (!playbackError.isNullOrBlank()) {
                                Text(
                                    text = playbackError!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ErrorRed
                                )
                            }

                            // Waveform & Clip Start Slider
                            if (maxStart > 0) {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Ses Başlangıç Noktası",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${formatMusicSeconds(safeStart)} / ${formatMusicSeconds(chosen.durationSec)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PurpleAccent
                                        )
                                    }
                                    Slider(
                                        value = safeStart.toFloat(),
                                        onValueChange = { clipStartSec = it.toInt() },
                                        valueRange = 0f..maxStart.toFloat(),
                                        colors = SliderDefaults.colors(
                                            thumbColor = PurpleAccent,
                                            activeTrackColor = PurpleAccent
                                        ),
                                        modifier = Modifier.testTag("music_clip_start_slider")
                                    )
                                }
                            }

                            // Music Visibility / Sticker Style Selector
                            MusicDisplayStyleSelector(
                                selectedStyle = selectedDisplayStyle,
                                onSelectStyle = { selectedDisplayStyle = it }
                            )

                            if (selectedDisplayStyle != MusicDisplayStyle.HIDDEN) {
                                // Compact size & placement controls
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Müzik Etiketi Boyutu",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "%${(selectedScale * 100).toInt()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PurpleAccent
                                        )
                                    }
                                    Slider(
                                        value = selectedScale,
                                        onValueChange = { selectedScale = it.coerceIn(0.55f, 1.45f) },
                                        valueRange = 0.55f..1.45f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = PurpleAccent,
                                            activeTrackColor = PurpleAccent
                                        ),
                                        modifier = Modifier.testTag("music_scale_slider")
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        listOf(
                                            "Küçük" to 0.68f,
                                            "Orta" to 0.85f,
                                            "Büyük" to 1.15f
                                        ).forEach { (label, targetScale) ->
                                            FilterChip(
                                                selected = kotlin.math.abs(selectedScale - targetScale) < 0.06f,
                                                onClick = { selectedScale = targetScale },
                                                label = { Text(label) }
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                        listOf(
                                            "Üst" to -0.30f,
                                            "Orta" to 0.0f,
                                            "Alt" to 0.28f
                                        ).forEach { (label, targetY) ->
                                            FilterChip(
                                                selected = kotlin.math.abs(selectedOffsetY - targetY) < 0.08f,
                                                onClick = {
                                                    selectedOffsetX = 0f
                                                    selectedOffsetY = targetY
                                                },
                                                label = { Text("Konum: $label") }
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Tuvalde parmağınla sürükleyip boyutlandırabilirsin",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (initialMusic != null) {
                                    OutlinedButton(
                                        onClick = {
                                            isPreviewPlaying = false
                                            previewVideoId = null
                                            onRemoveMusic()
                                            onDismiss()
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.55f)),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Kaldır")
                                    }
                                }
                                Button(
                                    onClick = {
                                        isPreviewPlaying = false
                                        previewVideoId = null
                                        onSelectMusic(
                                            chosen.copy(
                                                startSec = safeStart,
                                                displayStyle = selectedDisplayStyle.name,
                                                offsetX = selectedOffsetX.toDouble(),
                                                offsetY = selectedOffsetY.toDouble(),
                                                scale = selectedScale.toDouble()
                                            )
                                        )
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("confirm_add_music_button")
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Duruma Ekle", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioTrackSearchRow(
    track: StatusMusicTrack,
    isSelected: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onSelectTrack: () -> Unit,
    onTogglePreview: () -> Unit
) {
    Card(
        onClick = onSelectTrack,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                PurpleAccent.copy(alpha = 0.12f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) PurpleAccent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("youtube_audio_track_${track.videoId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PurpleAccent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                if (track.artworkUrl.isNotBlank()) {
                    AsyncImage(
                        model = track.artworkUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (isPlaying) 0.42f else 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPlaying) {
                        AnimatedMusicEqualizer(tint = Color.White)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "• ${formatMusicSeconds(track.durationSec)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PurpleAccent,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = onTogglePreview,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isPlaying) PurpleAccent
                        else MaterialTheme.colorScheme.surface
                    )
            ) {
                if (isBuffering && isPlaying) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Duraklat" else "Sesi Dinle",
                        tint = if (isPlaying) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun MusicDisplayStyleSelector(
    selectedStyle: MusicDisplayStyle,
    onSelectStyle: (MusicDisplayStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Durumda Şarkı Görünümü",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MusicDisplayStyle.entries.forEach { style ->
                val isSelected = selectedStyle == style
                val icon = when (style) {
                    MusicDisplayStyle.COMPACT_CHIP -> Icons.Rounded.GraphicEq
                    MusicDisplayStyle.GLASS_PILL -> Icons.Rounded.MusicNote
                    MusicDisplayStyle.ALBUM_CARD -> Icons.Rounded.Album
                    MusicDisplayStyle.MINIMAL_TEXT -> Icons.Rounded.Title
                    MusicDisplayStyle.HIDDEN -> Icons.Rounded.VisibilityOff
                }
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectStyle(style) },
                    leadingIcon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(style.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PurpleAccent.copy(alpha = 0.16f),
                        selectedLabelColor = PurpleAccent,
                        selectedLeadingIconColor = PurpleAccent
                    ),
                    modifier = Modifier.testTag("music_display_style_${style.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
fun StatusMusicStickerOverlay(
    title: String,
    artist: String,
    artworkUrl: String,
    isPlaying: Boolean,
    isMuted: Boolean,
    showMuteToggle: Boolean,
    displayStyle: MusicDisplayStyle = MusicDisplayStyle.COMPACT_CHIP,
    onToggleMute: () -> Unit = {},
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (displayStyle == MusicDisplayStyle.HIDDEN) return

    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    val safeTitle = title.ifBlank { "Müzik" }

    when (displayStyle) {
        MusicDisplayStyle.COMPACT_CHIP -> {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.56f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                modifier = modifier
                    .widthIn(max = 195.dp)
                    .then(clickModifier)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isPlaying && !isMuted) {
                        AnimatedMusicEqualizer(tint = Turquoise)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Turquoise,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = buildString {
                            append(safeTitle)
                            if (artist.isNotBlank()) {
                                append(" • ")
                                append(artist)
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showMuteToggle) {
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .testTag("status_music_mute_toggle")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (isMuted) "Sesi Aç" else "Sesi Kapat",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }

        MusicDisplayStyle.MINIMAL_TEXT -> {
            Row(
                modifier = modifier
                    .widthIn(max = 220.dp)
                    .then(clickModifier)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.28f))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPlaying && !isMuted) {
                    AnimatedMusicEqualizer(tint = Turquoise)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = buildString {
                        append(safeTitle)
                        if (artist.isNotBlank()) {
                            append(" • ")
                            append(artist)
                        }
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        shadow = Shadow(color = Color.Black.copy(alpha = 0.65f), blurRadius = 6f)
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (showMuteToggle) {
                    Spacer(modifier = Modifier.width(5.dp))
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .testTag("status_music_mute_toggle")
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (isMuted) "Sesi Aç" else "Sesi Kapat",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        MusicDisplayStyle.ALBUM_CARD -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF121826).copy(alpha = 0.82f),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(listOf(PurpleAccent, Turquoise))
                ),
                modifier = modifier
                    .widthIn(max = 225.dp)
                    .then(clickModifier)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(listOf(PurpleAccent, PrimaryBlue))),
                        contentAlignment = Alignment.Center
                    ) {
                        if (artworkUrl.isNotBlank()) {
                            AsyncImage(
                                model = artworkUrl,
                                contentDescription = safeTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Album,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isPlaying && !isMuted) {
                                AnimatedMusicEqualizer(tint = Color.White)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = safeTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (artist.isNotBlank()) {
                            Text(
                                text = artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = Turquoise,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (showMuteToggle) {
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .testTag("status_music_mute_toggle")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (isMuted) "Sesi Aç" else "Sesi Kapat",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        MusicDisplayStyle.GLASS_PILL, MusicDisplayStyle.HIDDEN -> {
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = Color.Black.copy(alpha = 0.56f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                modifier = modifier
                    .widthIn(max = 220.dp)
                    .then(clickModifier)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (artworkUrl.isNotBlank()) {
                        AsyncImage(
                            model = artworkUrl,
                            contentDescription = safeTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Brush.linearGradient(listOf(PurpleAccent, PrimaryBlue, Turquoise))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isPlaying && !isMuted) {
                                AnimatedMusicEqualizer(tint = Turquoise)
                                Spacer(modifier = Modifier.width(4.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                            }
                            Text(
                                text = safeTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (artist.isNotBlank()) {
                            Text(
                                text = artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (showMuteToggle) {
                        Spacer(modifier = Modifier.width(5.dp))
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .testTag("status_music_mute_toggle")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (isMuted) "Sesi Aç" else "Sesi Kapat",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnimatedMusicEqualizer(
    tint: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "eq_transition")
    val bar1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(380, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq_1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(460, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq_2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(320, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq_3"
    )

    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(bar1, bar2, bar3).forEach { level ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((14f * level).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(tint)
            )
        }
    }
}
