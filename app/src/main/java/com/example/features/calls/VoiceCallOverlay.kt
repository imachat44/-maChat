package com.example.features.calls

import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.viewinterop.AndroidView
import org.webrtc.SurfaceViewRenderer
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.VideocamOff

import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.core.model.AudioRouteOption
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.Turquoise

@Composable
fun ActiveCallMiniBanner(
    state: ActiveCallState,
    onExpand: () -> Unit,
    onHangUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF059669),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand)
            .testTag("active_call_mini_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPaddingSafe()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (state.isVideo) Icons.Rounded.Videocam else Icons.Rounded.PhoneInTalk,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.peerDisplayName.ifBlank { "@${state.peerUsername}" },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (state.phase == CallPhase.CONNECTED) {
                        val label = if (state.isVideo) "Görüntülü arama" else "Devam eden arama"
                        "$label • ${formatCallDuration(state.durationSec)}"
                    } else {
                        state.statusText
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onHangUp,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("mini_banner_hangup_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(ErrorRed),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = "Aramayı sonlandır",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Modifier.statusBarsPaddingSafe(): Modifier =
    this.windowInsetsPadding(WindowInsets.statusBars)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceCallOverlay(
    state: ActiveCallState,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onHangUp: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeakerQuick: () -> Unit,
    onSelectRoute: (AudioRouteOption) -> Unit,
    onMinimize: () -> Unit,
    onToggleCamera: () -> Unit = {},
    onSwitchCamera: () -> Unit = {},
    onAttachLocalRenderer: (SurfaceViewRenderer) -> Unit = {},
    onAttachRemoteRenderer: (SurfaceViewRenderer) -> Unit = {},
    onDetachLocalRenderer: (SurfaceViewRenderer) -> Unit = {},
    onDetachRemoteRenderer: (SurfaceViewRenderer) -> Unit = {},
    addParticipantCandidates: List<com.example.core.model.PublicProfile> = emptyList(),
    onAddParticipants: ((List<com.example.core.model.PublicProfile>) -> Unit)? = null
) {
    if (state.phase == CallPhase.IDLE || state.isMinimized) return

    var showAudioRouteSheet by remember { mutableStateOf(false) }
    var showAddParticipantsSheet by remember { mutableStateOf(false) }
    val isVideo = state.isVideo
    val showRemoteVideoFeed = isVideo && state.phase == CallPhase.CONNECTED && state.hasRemoteVideo

    val pulseTransition = rememberInfiniteTransition(label = "call_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.48f,
        animationSpec = infiniteRepeatable(
            animation = tween(1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )

    val isPulsing = state.phase == CallPhase.INCOMING_RINGING ||
        state.phase == CallPhase.OUTGOING_RINGING ||
        state.phase == CallPhase.CONNECTING ||
        state.phase == CallPhase.CONNECTED

    val subtitleText = when (state.phase) {
        CallPhase.CONNECTED -> formatCallDuration(state.durationSec)
        CallPhase.ENDED -> state.endReason ?: "Arama sonlandırıldı"
        else -> state.statusText
    }

    Dialog(
        onDismissRequest = {
            if (state.phase == CallPhase.CONNECTED || state.phase == CallPhase.CONNECTING || state.phase == CallPhase.OUTGOING_RINGING) {
                onMinimize()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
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
                WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
                WindowInsetsControllerCompat(dialogWindow, dialogView).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }

        BackHandler {
            when (state.phase) {
                CallPhase.INCOMING_RINGING -> onReject()
                CallPhase.ENDED -> {}
                else -> onMinimize()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0B1324),
                            Color(0xFF14243D),
                            Color(0xFF0E3444)
                        )
                    )
                )
        ) {
            if (isVideo) {
                // Remote video (full screen) — keep hidden while inactive so SurfaceView doesn't punch a black hole
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).also { renderer ->
                            renderer.visibility = if (showRemoteVideoFeed) View.VISIBLE else View.INVISIBLE
                            onAttachRemoteRenderer(renderer)
                        }
                    },
                    update = { renderer ->
                        renderer.visibility = if (showRemoteVideoFeed) View.VISIBLE else View.INVISIBLE
                    },
                    onRelease = { renderer ->
                        onDetachRemoteRenderer(renderer)
                    },
                    modifier = Modifier.fillMaxSize()
                )
                // Opaque backdrop whenever remote video isn't actively displaying
                if (!showRemoteVideoFeed) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF0B1324),
                                        Color(0xFF14243D),
                                        Color(0xFF0E3444)
                                    )
                                )
                            )
                    )
                } else {
                    // Dim gradient so controls stay readable over live video
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.40f),
                                        Color.Transparent,
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.62f)
                                    )
                                )
                            )
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        WindowInsets.statusBars
                            .union(WindowInsets.navigationBars)
                            .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical))
                    )
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (state.phase != CallPhase.INCOMING_RINGING && state.phase != CallPhase.ENDED) {
                        IconButton(
                            onClick = onMinimize,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("call_minimize_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = "Aramayı küçült",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(48.dp))
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = if (state.phase == CallPhase.CONNECTED) Turquoise else Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    isVideo && state.phase == CallPhase.CONNECTED -> "Görüntülü Görüşme • HD"
                                    isVideo -> "İmaChat Görüntülü Arama"
                                    state.phase == CallPhase.CONNECTED -> "Sesli Görüşme • HD"
                                    else -> "İmaChat Sesli Arama"
                                },
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (onAddParticipants != null &&
                        state.phase != CallPhase.INCOMING_RINGING &&
                        state.phase != CallPhase.ENDED
                    ) {
                        IconButton(
                            onClick = { showAddParticipantsSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("call_add_participant_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.PersonAdd,
                                        contentDescription = "Kişi ekle",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.size(48.dp))
                    }
                }

                // Center Avatar + Caller Identity (hidden when live remote video is active so feed stays unobstructed)
                if (showRemoteVideoFeed) {
                    Spacer(modifier = Modifier.weight(1f))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.42f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.padding(bottom = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = state.peerDisplayName.ifBlank { "@${state.peerUsername}" },
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "• ${formatCallDuration(state.durationSec)}",
                                color = Turquoise,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(196.dp)
                        ) {
                            if (isPulsing) {
                                Box(
                                    modifier = Modifier
                                        .size(134.dp)
                                        .scale(pulseScale)
                                        .alpha(pulseAlpha)
                                        .clip(CircleShape)
                                        .background(
                                            if (state.phase == CallPhase.CONNECTED) Turquoise else Color(0xFF10B981)
                                        )
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(138.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                UserAvatar(
                                    photoUrl = state.peerPhotoUrl,
                                    displayName = state.peerDisplayName.ifBlank { state.peerUsername },
                                    size = 124.dp
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = state.peerDisplayName.ifBlank { "@${state.peerUsername}" },
                                    color = Color.White,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                VerifiedAccountBadge(
                                    username = state.peerUsername.takeIf { it.isNotBlank() },
                                    iconSize = 22.dp,
                                    forceDarkSurface = true
                                )
                            }
                            if (state.peerUsername.isNotBlank()) {
                                Text(
                                    text = "@${state.peerUsername}",
                                    color = Color.White.copy(alpha = 0.72f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = subtitleText,
                                color = when (state.phase) {
                                    CallPhase.CONNECTED -> Turquoise
                                    CallPhase.ENDED -> Color(0xFFFCA5A5)
                                    else -> Color.White.copy(alpha = 0.92f)
                                },
                                fontSize = if (state.phase == CallPhase.CONNECTED) 22.sp else 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Bottom Controls
                when (state.phase) {
                    CallPhase.INCOMING_RINGING -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 20.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CallActionCircle(
                                icon = Icons.Rounded.CallEnd,
                                label = "Reddet",
                                containerColor = ErrorRed,
                                iconTint = Color.White,
                                size = 72.dp,
                                onClick = onReject,
                                testTag = "incoming_call_reject_button"
                            )
                            CallActionCircle(
                                icon = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                label = "Yanıtla",
                                containerColor = Color(0xFF10B981),
                                iconTint = Color.White,
                                size = 72.dp,
                                onClick = onAccept,
                                testTag = "incoming_call_accept_button"
                            )
                        }
                    }

                    CallPhase.ENDED -> {
                        Spacer(modifier = Modifier.height(84.dp))
                    }

                    else -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(24.dp),
                            modifier = Modifier.padding(bottom = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CallActionCircle(
                                    icon = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    label = if (state.isMuted) "Ses Kapalı" else "Mikrofon",
                                    containerColor = if (state.isMuted) Color.White else Color.White.copy(alpha = 0.16f),
                                    iconTint = if (state.isMuted) Color(0xFF0F172A) else Color.White,
                                    size = 62.dp,
                                    onClick = onToggleMute,
                                    testTag = "call_mute_toggle_button"
                                )
                                if (isVideo) {
                                    CallActionCircle(
                                        icon = if (state.isCameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                        label = if (state.isCameraOn) "Kamera" else "Kapalı",
                                        containerColor = if (state.isCameraOn) Color.White.copy(alpha = 0.16f) else Color.White,
                                        iconTint = if (state.isCameraOn) Color.White else Color(0xFF0F172A),
                                        size = 62.dp,
                                        onClick = onToggleCamera,
                                        testTag = "call_camera_toggle_button"
                                    )
                                    CallActionCircle(
                                        icon = Icons.Rounded.Cameraswitch,
                                        label = "Çevir",
                                        containerColor = Color.White.copy(alpha = 0.16f),
                                        iconTint = Color.White,
                                        size = 62.dp,
                                        onClick = onSwitchCamera,
                                        testTag = "call_camera_switch_button"
                                    )
                                }
                                CallActionCircle(
                                    icon = routeIcon(state.currentRoute),
                                    label = state.currentRoute.label,
                                    containerColor = if (state.currentRoute == AudioRouteOption.SPEAKER ||
                                        state.currentRoute == AudioRouteOption.BLUETOOTH
                                    ) {
                                        Color.White
                                    } else {
                                        Color.White.copy(alpha = 0.16f)
                                    },
                                    iconTint = if (state.currentRoute == AudioRouteOption.SPEAKER ||
                                        state.currentRoute == AudioRouteOption.BLUETOOTH
                                    ) {
                                        Color(0xFF0F172A)
                                    } else {
                                        Color.White
                                    },
                                    size = 62.dp,
                                    onClick = {
                                        if (state.availableRoutes.size > 2) {
                                            showAudioRouteSheet = true
                                        } else {
                                            onToggleSpeakerQuick()
                                        }
                                    },
                                    testTag = "call_speaker_toggle_button"
                                )
                            }

                            CallActionCircle(
                                icon = Icons.Rounded.CallEnd,
                                label = "Kapat",
                                containerColor = ErrorRed,
                                iconTint = Color.White,
                                size = 72.dp,
                                onClick = onHangUp,
                                testTag = "call_hangup_button"
                            )
                        }
                    }
                }
            }

            // Local video PiP anchored at bottom-right above call controls
            if (isVideo && state.phase != CallPhase.INCOMING_RINGING && state.phase != CallPhase.ENDED) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0F172A),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.32f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(
                            WindowInsets.navigationBars
                                .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                        )
                        .padding(end = 16.dp, bottom = 248.dp)
                        .size(width = 104.dp, height = 148.dp)
                        .testTag("local_video_pip")
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AndroidView(
                            factory = { ctx ->
                                SurfaceViewRenderer(ctx).also { renderer ->
                                    renderer.visibility = if (state.isCameraOn) View.VISIBLE else View.INVISIBLE
                                    onAttachLocalRenderer(renderer)
                                }
                            },
                            update = { renderer ->
                                renderer.visibility = if (state.isCameraOn) View.VISIBLE else View.INVISIBLE
                            },
                            onRelease = { renderer ->
                                onDetachLocalRenderer(renderer)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        if (!state.isCameraOn) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF1E293B)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VideocamOff,
                                    contentDescription = "Kamera kapalı",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAudioRouteSheet) {
        ModalBottomSheet(onDismissRequest = { showAudioRouteSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Ses Çıkışı Seçin",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                state.availableRoutes.forEach { route ->
                    val selected = route == state.currentRoute
                    Surface(
                        onClick = {
                            onSelectRoute(route)
                            showAudioRouteSheet = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audio_route_${route.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = routeIcon(route),
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = route.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Seçili",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    if (showAddParticipantsSheet && onAddParticipants != null) {
        AddCallParticipantsSheet(
            candidates = addParticipantCandidates,
            existingUids = setOfNotNull(state.peerUid.takeIf { it.isNotBlank() }),
            title = if (isVideo) "Görüntülü Aramaya Kişi Ekle" else "Aramaya Kişi Ekle",
            onConfirm = { selected ->
                showAddParticipantsSheet = false
                onAddParticipants(selected)
            },
            onDismiss = { showAddParticipantsSheet = false }
        )
    }
}

private fun routeIcon(route: AudioRouteOption): ImageVector = when (route) {
    AudioRouteOption.EARPIECE -> Icons.Rounded.Hearing
    AudioRouteOption.SPEAKER -> Icons.AutoMirrored.Rounded.VolumeUp
    AudioRouteOption.WIRED_HEADSET -> Icons.Rounded.Headset
    AudioRouteOption.BLUETOOTH -> Icons.Rounded.BluetoothAudio
}

@Composable
private fun CallActionCircle(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    iconTint: Color,
    size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = containerColor,
            modifier = Modifier
                .size(size)
                .testTag(testTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(size * 0.44f)
                )
            }
        }
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.9f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium
        )
    }
}
