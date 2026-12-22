package com.example.features.chat

import android.graphics.Bitmap
import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.example.core.util.DateFormatUtils
import com.example.core.util.MediaUtils
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatVideoBubble(
    mediaUrl: String,
    mediaName: String,
    durationSec: Long,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var frameBitmap by remember(mediaUrl) { mutableStateOf<Bitmap?>(null) }
    var didAttemptLoad by remember(mediaUrl) { mutableStateOf(false) }

    LaunchedEffect(mediaUrl) {
        didAttemptLoad = false
        frameBitmap = withContext(Dispatchers.IO) {
            MediaUtils.loadVideoFrameBitmap(context, mediaUrl)
        }
        didAttemptLoad = true
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(215.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E1726))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("chat_video_bubble")
    ) {
        val bmp = frameBitmap
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = mediaName.ifBlank { "Video" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.15f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.45f)
                            )
                        )
                    )
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!didAttemptLoad) {
                    CircularProgressIndicator(
                        color = Turquoise,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(30.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(42.dp)
                    )
                }
            }
        }

        // Center Play Button Overlay
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.58f),
            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f)),
            modifier = Modifier
                .align(Alignment.Center)
                .size(54.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Videoyu oynat",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        // Bottom-left Video Duration / Label Pill
        Surface(
            color = Color.Black.copy(alpha = 0.62f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = null,
                    tint = Turquoise,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (durationSec > 0L) {
                        DateFormatUtils.formatDuration(durationSec)
                    } else {
                        "Video"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

object ChatMediaControlsHelper {
    const val MIN_PHOTO_SCALE = 1f
    const val MAX_PHOTO_SCALE = 6f
    val VIDEO_SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    fun applyManualPhotoTransform(
        currentScale: Float,
        currentOffsetX: Float,
        currentOffsetY: Float,
        zoomChange: Float,
        panX: Float,
        panY: Float
    ): Triple<Float, Float, Float> {
        val nextScale = (currentScale * zoomChange).coerceIn(MIN_PHOTO_SCALE, MAX_PHOTO_SCALE)
        return if (nextScale <= 1.01f) {
            Triple(MIN_PHOTO_SCALE, 0f, 0f)
        } else {
            Triple(nextScale, currentOffsetX + panX, currentOffsetY + panY)
        }
    }

    fun formatSpeedLabel(speed: Float): String {
        return when (speed) {
            0.5f -> "0.5x"
            0.75f -> "0.75x"
            1.0f -> "1x"
            1.25f -> "1.25x"
            1.5f -> "1.5x"
            2.0f -> "2x"
            else -> "${speed}x"
        }
    }

    fun seekByDelta(currentMs: Long, deltaMs: Long, durationMs: Long): Long {
        val safeDuration = durationMs.coerceAtLeast(0L)
        return (currentMs + deltaMs).coerceIn(0L, safeDuration)
    }
}

@Composable
fun InAppVideoPlayerDialog(
    videoUrl: String,
    videoTitle: String,
    onDismiss: () -> Unit,
    onDownloadClick: (() -> Unit)? = null,
    onForwardClick: (() -> Unit)? = null,
    isDownloading: Boolean = false
) {
    val context = LocalContext.current
    val resolvedUri = remember(videoUrl) {
        MediaUtils.resolvePlayableVideoUri(context, videoUrl)
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var isLooping by remember { mutableStateOf(true) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var aspectRatio by remember { mutableFloatStateOf(9f / 16f) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }

    val exoPlayer = remember(videoUrl) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer, resolvedUri) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val rawRatio = videoSize.width.toFloat() / videoSize.height.toFloat()
                    aspectRatio = rawRatio.coerceIn(0.45f, 2.2f)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = "Video şu anda oynatılamıyor."
            }
        }
        exoPlayer.addListener(listener)

        if (resolvedUri != null) {
            exoPlayer.setMediaItem(MediaItem.fromUri(resolvedUri))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        } else {
            isBuffering = false
            playbackError = "Video dosyası bulunamadı."
        }

        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, isSeeking) {
        while (true) {
            if (!isSeeking) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration
                if (dur > 0L) durationMs = dur
            }
            delay(200L)
        }
    }

    LaunchedEffect(exoPlayer, isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(exoPlayer, playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(exoPlayer, isLooping) {
        exoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .safeDrawingPadding()
                .testTag("in_app_video_player_dialog")
        ) {
            // Video Viewport
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 56.dp, bottom = 128.dp)
                    .clickable {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                    },
                contentAlignment = Alignment.Center
            ) {
                if (playbackError == null) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                exoPlayer.setVideoTextureView(this)
                            }
                        },
                        update = { textureView ->
                            exoPlayer.setVideoTextureView(textureView)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectRatio)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }

                if (isBuffering && playbackError == null) {
                    CircularProgressIndicator(color = Turquoise)
                }

                if (playbackError != null) {
                    Surface(
                        color = Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = playbackError ?: "Video oynatılamadı.",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else if (!isPlaying && !isBuffering) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.6f),
                        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.8f)),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Oynat",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }
            }

            // Top Controls Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = videoTitle.ifBlank { "Video" },
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp, end = 8.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onForwardClick != null) {
                        IconButton(
                            onClick = onForwardClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_player_forward_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Forward,
                                contentDescription = "Videoyu ilet",
                                tint = Color.White
                            )
                        }
                    }
                    if (onDownloadClick != null) {
                        IconButton(
                            onClick = { if (!isDownloading) onDownloadClick() },
                            enabled = !isDownloading,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_player_download_button")
                        ) {
                            if (isDownloading) {
                                CircularProgressIndicator(
                                    color = Turquoise,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Videoyu galeriye indir",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { isMuted = !isMuted },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (isMuted) "Sesi aç" else "Sesi kapat",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("in_app_video_player_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Kapat",
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom Seek & Playback Controls Bar
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = DateFormatUtils.formatDuration((positionMs / 1000L).coerceAtLeast(0L)),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )

                        val safeDuration = durationMs.coerceAtLeast(1L)
                        Slider(
                            value = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f),
                            onValueChange = { fraction ->
                                isSeeking = true
                                positionMs = (fraction * safeDuration).toLong()
                            },
                            onValueChangeFinished = {
                                exoPlayer.seekTo(positionMs)
                                isSeeking = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Turquoise,
                                activeTrackColor = PrimaryBlue,
                                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                                .testTag("video_player_seek_slider")
                        )

                        Text(
                            text = DateFormatUtils.formatDuration((durationMs / 1000L).coerceAtLeast(0L)),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val target = ChatMediaControlsHelper.seekByDelta(positionMs, -10_000L, durationMs)
                                    positionMs = target
                                    exoPlayer.seekTo(target)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("video_player_rewind_10_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay10,
                                    contentDescription = "10 saniye geri al",
                                    tint = Color.White
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("video_player_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    val target = ChatMediaControlsHelper.seekByDelta(positionMs, 10_000L, durationMs)
                                    positionMs = target
                                    exoPlayer.seekTo(target)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("video_player_forward_10_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forward10,
                                    contentDescription = "10 saniye ileri al",
                                    tint = Color.White
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                Surface(
                                    onClick = { showSpeedMenu = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("video_player_speed_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Speed,
                                            contentDescription = "Oynatma hızı",
                                            tint = Turquoise,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = ChatMediaControlsHelper.formatSpeedLabel(playbackSpeed),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showSpeedMenu,
                                    onDismissRequest = { showSpeedMenu = false }
                                ) {
                                    ChatMediaControlsHelper.VIDEO_SPEED_OPTIONS.forEach { speed ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = ChatMediaControlsHelper.formatSpeedLabel(speed),
                                                    fontWeight = if (speed == playbackSpeed) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (speed == playbackSpeed) PrimaryBlue else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            onClick = {
                                                playbackSpeed = speed
                                                showSpeedMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { isLooping = !isLooping },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("video_player_loop_button")
                            ) {
                                Icon(
                                    imageVector = if (isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                    contentDescription = if (isLooping) "Tekrarı kapat" else "Videoyu tekrarla",
                                    tint = if (isLooping) Turquoise else Color.White.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
