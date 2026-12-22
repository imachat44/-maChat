package com.example.features.calls

import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.core.model.AudioRouteOption
import com.example.core.model.PublicProfile
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.Turquoise
import org.webrtc.SurfaceViewRenderer

@Composable
fun ActiveGroupCallMiniBanner(
    state: ActiveGroupCallState,
    onExpand: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val call = state.call
    val isVideo = state.isVideo
    Surface(
        color = if (isVideo) Color(0xFF4F46E5) else Color(0xFF059669),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand)
            .testTag("active_group_call_mini_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Groups,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = call?.groupName?.ifBlank { "Grup Araması" } ?: "Grup Araması",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${if (isVideo) "Görüntülü" else "Sesli"} • ${call?.joinedUids?.size ?: 1} kişi • ${formatCallDuration(state.durationSec)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onLeave,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("group_mini_banner_leave_button")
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
                        contentDescription = "Aramadan ayrıl",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private data class GroupCallParticipantTile(
    val uid: String,
    val displayName: String,
    val username: String,
    val photoUrl: String,
    val isLocal: Boolean,
    val isConnected: Boolean,
    val hasVideo: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupCallOverlay(
    state: ActiveGroupCallState,
    currentUid: String,
    myProfile: PublicProfile?,
    addParticipantCandidates: List<PublicProfile>,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onLeave: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleSpeakerQuick: () -> Unit,
    onSelectRoute: (AudioRouteOption) -> Unit,
    onMinimize: () -> Unit,
    onAddParticipants: (List<PublicProfile>) -> Unit,
    onAttachLocalRenderer: (SurfaceViewRenderer, Boolean) -> Unit,
    onDetachLocalRenderer: (SurfaceViewRenderer) -> Unit,
    onAttachRemoteRenderer: (String, SurfaceViewRenderer) -> Unit,
    onDetachRemoteRenderer: (String, SurfaceViewRenderer) -> Unit
) {
    if (state.phase == GroupCallPhase.IDLE || state.isMinimized) return
    val call = state.call
    val isVideo = state.isVideo

    var showAudioRouteSheet by remember { mutableStateOf(false) }
    var showAddParticipantsSheet by remember { mutableStateOf(false) }

    val activeTiles = remember(call, currentUid, myProfile, state.connectedPeerUids, state.remoteVideoActiveUids, state.isCameraOn, isVideo) {
        val list = mutableListOf<GroupCallParticipantTile>()
        val myName = myProfile?.displayName?.ifBlank { myProfile.username } ?: "Sen"
        list.add(
            GroupCallParticipantTile(
                uid = currentUid,
                displayName = "$myName (Sen)",
                username = myProfile?.username.orEmpty(),
                photoUrl = myProfile?.photoUrl.orEmpty(),
                isLocal = true,
                isConnected = true,
                hasVideo = isVideo && state.isCameraOn
            )
        )
        val joinedOthers = (call?.joinedUids ?: emptyList()).filter { it != currentUid }.distinct()
        joinedOthers.forEach { memberUid ->
            val summary = call?.memberSummaries?.get(memberUid)
            val dName = (summary?.get("displayName") as? String)?.ifBlank { null }
                ?: (summary?.get("username") as? String)?.ifBlank { null }
                ?: "Katılımcı"
            val uName = (summary?.get("username") as? String).orEmpty()
            val pUrl = (summary?.get("photoUrl") as? String).orEmpty()
            list.add(
                GroupCallParticipantTile(
                    uid = memberUid,
                    displayName = dName,
                    username = uName,
                    photoUrl = pUrl,
                    isLocal = false,
                    isConnected = memberUid in state.connectedPeerUids,
                    hasVideo = isVideo && memberUid in state.remoteVideoActiveUids
                )
            )
        }
        list
    }

    val invitedPendingCount = remember(call) {
        if (call == null) 0
        else call.participantUids.count { it !in call.joinedUids && it !in call.declinedUids }
    }

    Dialog(
        onDismissRequest = {
            if (state.phase != GroupCallPhase.INCOMING_RINGING && state.phase != GroupCallPhase.ENDED) {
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
                GroupCallPhase.INCOMING_RINGING -> onDecline()
                GroupCallPhase.ENDED -> {}
                else -> onMinimize()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0A1120),
                            Color(0xFF132238),
                            Color(0xFF0D2E3D)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        WindowInsets.statusBars
                            .union(WindowInsets.navigationBars)
                            .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical))
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (state.phase != GroupCallPhase.INCOMING_RINGING && state.phase != GroupCallPhase.ENDED) {
                        IconButton(
                            onClick = onMinimize,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("group_call_minimize_button")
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

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = call?.groupName?.ifBlank { "Grup Araması" } ?: "Grup Araması",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = Turquoise,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = when (state.phase) {
                                    GroupCallPhase.INCOMING_RINGING -> if (isVideo) "Gelen görüntülü grup araması" else "Gelen sesli grup araması"
                                    GroupCallPhase.ENDED -> state.endReason ?: "Sonlandı"
                                    else -> "${activeTiles.size} katılımcı • ${formatCallDuration(state.durationSec)}"
                                },
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    if (state.phase != GroupCallPhase.INCOMING_RINGING && state.phase != GroupCallPhase.ENDED) {
                        IconButton(
                            onClick = { showAddParticipantsSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("group_call_add_participant_button")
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

                // Body
                if (state.phase == GroupCallPhase.INCOMING_RINGING) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        UserAvatar(
                            photoUrl = call?.groupPhotoUrl?.ifBlank { call.starterPhotoUrl }.orEmpty(),
                            displayName = call?.groupName?.ifBlank { call.starterDisplayName } ?: "Grup",
                            size = 112.dp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = call?.starterDisplayName?.ifBlank { "@${call.starterUsername}" } ?: "Grup Yöneticisi",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isVideo) "seni görüntülü grup aramasına davet ediyor..." else "seni sesli grup aramasına davet ediyor...",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    if (activeTiles.size == 2) {
                        val localTile = activeTiles.firstOrNull { it.isLocal } ?: activeTiles.first()
                        val remoteTile = activeTiles.firstOrNull { !it.isLocal } ?: activeTiles.last()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 10.dp)
                        ) {
                            GroupParticipantTileCard(
                                tile = remoteTile,
                                isVideoCall = isVideo,
                                isPip = false,
                                avatarSize = 92.dp,
                                onAttachLocalRenderer = onAttachLocalRenderer,
                                onDetachLocalRenderer = onDetachLocalRenderer,
                                onAttachRemoteRenderer = onAttachRemoteRenderer,
                                onDetachRemoteRenderer = onDetachRemoteRenderer,
                                modifier = Modifier.fillMaxSize()
                            )
                            GroupParticipantTileCard(
                                tile = localTile,
                                isVideoCall = isVideo,
                                isPip = true,
                                avatarSize = 44.dp,
                                onAttachLocalRenderer = onAttachLocalRenderer,
                                onDetachLocalRenderer = onDetachLocalRenderer,
                                onAttachRemoteRenderer = onAttachRemoteRenderer,
                                onDetachRemoteRenderer = onDetachRemoteRenderer,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 12.dp, bottom = 12.dp)
                                    .size(width = 104.dp, height = 148.dp)
                                    .testTag("group_local_video_pip")
                            )
                        }
                    } else {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 10.dp)
                        ) {
                            val count = activeTiles.size
                            val isLandscape = maxWidth > maxHeight
                            val columns = if (isLandscape) {
                                when {
                                    count <= 1 -> 1
                                    count <= 3 -> count
                                    count <= 6 -> 3
                                    count <= 12 -> 4
                                    else -> 5
                                }
                            } else {
                                when {
                                    count <= 1 -> 1
                                    count <= 6 -> 2
                                    count <= 9 -> 3
                                    else -> 4
                                }
                            }
                            val rows = remember(activeTiles, columns) { activeTiles.chunked(columns) }
                            val avatarSize = when {
                                rows.size <= 1 -> 92.dp
                                rows.size == 2 -> 60.dp
                                rows.size == 3 -> 46.dp
                                else -> 36.dp
                            }
                            val gap = if (rows.size >= 4) 6.dp else 8.dp
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(gap)
                            ) {
                                rows.forEach { rowTiles ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(gap)
                                    ) {
                                        rowTiles.forEach { tile ->
                                            GroupParticipantTileCard(
                                                tile = tile,
                                                isVideoCall = isVideo,
                                                isPip = false,
                                                avatarSize = avatarSize,
                                                onAttachLocalRenderer = onAttachLocalRenderer,
                                                onDetachLocalRenderer = onDetachLocalRenderer,
                                                onAttachRemoteRenderer = onAttachRemoteRenderer,
                                                onDetachRemoteRenderer = onDetachRemoteRenderer,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (invitedPendingCount > 0 && state.phase != GroupCallPhase.ENDED) {
                        Text(
                            text = "$invitedPendingCount kişi daha davet edildi (çalıyor)...",
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(bottom = 8.dp)
                        )
                    }
                }

                // Controls
                when (state.phase) {
                    GroupCallPhase.INCOMING_RINGING -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 20.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GroupActionCircle(
                                icon = Icons.Rounded.CallEnd,
                                label = "Reddet",
                                containerColor = ErrorRed,
                                iconTint = Color.White,
                                size = 70.dp,
                                onClick = onDecline,
                                testTag = "group_incoming_reject_button"
                            )
                            GroupActionCircle(
                                icon = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                label = "Katıl",
                                containerColor = Color(0xFF10B981),
                                iconTint = Color.White,
                                size = 70.dp,
                                onClick = onAccept,
                                testTag = "group_incoming_accept_button"
                            )
                        }
                    }
                    GroupCallPhase.ENDED -> {
                        Spacer(modifier = Modifier.height(72.dp))
                    }
                    else -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GroupActionCircle(
                                icon = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                label = if (state.isMuted) "Kapalı" else "Mikrofon",
                                containerColor = if (state.isMuted) Color.White else Color.White.copy(alpha = 0.16f),
                                iconTint = if (state.isMuted) Color(0xFF0F172A) else Color.White,
                                size = 54.dp,
                                onClick = onToggleMute,
                                testTag = "group_call_mute_button"
                            )
                            if (isVideo) {
                                GroupActionCircle(
                                    icon = if (state.isCameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                    label = "Kamera",
                                    containerColor = if (state.isCameraOn) Color.White.copy(alpha = 0.16f) else Color.White,
                                    iconTint = if (state.isCameraOn) Color.White else Color(0xFF0F172A),
                                    size = 54.dp,
                                    onClick = onToggleCamera,
                                    testTag = "group_call_camera_toggle_button"
                                )
                                GroupActionCircle(
                                    icon = Icons.Rounded.Cameraswitch,
                                    label = "Çevir",
                                    containerColor = Color.White.copy(alpha = 0.16f),
                                    iconTint = Color.White,
                                    size = 54.dp,
                                    onClick = onSwitchCamera,
                                    testTag = "group_call_camera_switch_button"
                                )
                            }
                            GroupActionCircle(
                                icon = groupRouteIcon(state.currentRoute),
                                label = state.currentRoute.label,
                                containerColor = if (state.currentRoute == AudioRouteOption.SPEAKER ||
                                    state.currentRoute == AudioRouteOption.BLUETOOTH
                                ) Color.White else Color.White.copy(alpha = 0.16f),
                                iconTint = if (state.currentRoute == AudioRouteOption.SPEAKER ||
                                    state.currentRoute == AudioRouteOption.BLUETOOTH
                                ) Color(0xFF0F172A) else Color.White,
                                size = 54.dp,
                                onClick = {
                                    if (state.availableRoutes.size > 2) showAudioRouteSheet = true
                                    else onToggleSpeakerQuick()
                                },
                                testTag = "group_call_speaker_button"
                            )
                            GroupActionCircle(
                                icon = Icons.Rounded.CallEnd,
                                label = "Ayrıl",
                                containerColor = ErrorRed,
                                iconTint = Color.White,
                                size = 58.dp,
                                onClick = onLeave,
                                testTag = "group_call_leave_button"
                            )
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
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = groupRouteIcon(route),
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

    if (showAddParticipantsSheet) {
        AddCallParticipantsSheet(
            candidates = addParticipantCandidates,
            existingUids = (call?.participantUids ?: emptyList()).toSet() + currentUid,
            title = if (isVideo) "Görüntülü Aramaya Kişi Ekle" else "Grup Aramasına Kişi Ekle",
            onConfirm = { selected ->
                showAddParticipantsSheet = false
                onAddParticipants(selected)
            },
            onDismiss = { showAddParticipantsSheet = false }
        )
    }
}

@Composable
private fun GroupParticipantTileCard(
    tile: GroupCallParticipantTile,
    isVideoCall: Boolean,
    isPip: Boolean,
    avatarSize: androidx.compose.ui.unit.Dp,
    onAttachLocalRenderer: (SurfaceViewRenderer, Boolean) -> Unit,
    onDetachLocalRenderer: (SurfaceViewRenderer) -> Unit,
    onAttachRemoteRenderer: (String, SurfaceViewRenderer) -> Unit,
    onDetachRemoteRenderer: (String, SurfaceViewRenderer) -> Unit,
    modifier: Modifier = Modifier
) {
    val cornerRadius = if (isPip) 16.dp else 18.dp
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = Color(0xFF1E293B),
        border = BorderStroke(
            width = if (isPip) 1.5.dp else if (tile.isConnected) 1.5.dp else 1.dp,
            color = if (isPip) Color.White.copy(alpha = 0.35f)
            else if (tile.isConnected) Turquoise.copy(alpha = 0.65f)
            else Color.White.copy(alpha = 0.12f)
        ),
        shadowElevation = if (isPip) 6.dp else 0.dp,
        modifier = modifier.clip(RoundedCornerShape(cornerRadius))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isVideoCall) {
                key(tile.uid, isPip) {
                    AndroidView(
                        factory = { ctx ->
                            SurfaceViewRenderer(ctx).also { r ->
                                r.visibility = if (tile.hasVideo) View.VISIBLE else View.INVISIBLE
                                if (tile.isLocal) onAttachLocalRenderer(r, isPip)
                                else onAttachRemoteRenderer(tile.uid, r)
                            }
                        },
                        update = { r ->
                            r.visibility = if (tile.hasVideo) View.VISIBLE else View.INVISIBLE
                        },
                        onRelease = { r ->
                            if (tile.isLocal) onDetachLocalRenderer(r)
                            else onDetachRemoteRenderer(tile.uid, r)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (!tile.hasVideo) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF1E293B), Color(0xFF0F172A))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        UserAvatar(
                            photoUrl = tile.photoUrl,
                            displayName = tile.displayName,
                            size = avatarSize
                        )
                        if (isVideoCall) {
                            Spacer(modifier = Modifier.height(if (isPip) 4.dp else 6.dp))
                            Icon(
                                imageVector = Icons.Rounded.VideocamOff,
                                contentDescription = "Kamera kapalı",
                                tint = Color.White.copy(alpha = 0.6f),
                                modifier = Modifier.size(if (avatarSize <= 40.dp) 13.dp else 16.dp)
                            )
                        }
                    }
                }
            }
            // Bottom name pill
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))
                        )
                    )
                    .padding(
                        horizontal = if (isPip || avatarSize <= 40.dp) 7.dp else 10.dp,
                        vertical = if (isPip || avatarSize <= 40.dp) 5.dp else 8.dp
                    )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isPip) "Sen" else tile.displayName,
                        color = Color.White,
                        style = if (avatarSize <= 40.dp) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isPip && !tile.isConnected && !tile.isLocal) {
                        Text(
                            text = "Bağlanıyor",
                            color = Turquoise,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCallParticipantsSheet(
    candidates: List<PublicProfile>,
    existingUids: Set<String>,
    title: String,
    onConfirm: (List<PublicProfile>) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val selectedUids = remember { mutableStateListOf<String>() }

    val available = remember(candidates, existingUids, query) {
        val q = query.trim().lowercase()
        candidates
            .filter { it.uid.isNotBlank() && it.uid !in existingUids && !it.accountFrozen }
            .filter {
                q.isEmpty() ||
                    it.displayName.lowercase().contains(q) ||
                    it.username.lowercase().contains(q)
            }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Kişi ara (@kullanıcı veya ad)") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_call_participants_search")
            )
            if (available.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Eklenebilecek kullanıcı bulunamadı.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(available, key = { it.uid }) { user ->
                        val isSelected = user.uid in selectedUids
                        Surface(
                            onClick = {
                                if (isSelected) selectedUids.remove(user.uid)
                                else selectedUids.add(user.uid)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_call_candidate_${user.uid}")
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
                                    size = 42.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.displayName.ifBlank { "@${user.username}" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${user.username}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            Button(
                onClick = {
                    val chosen = available.filter { it.uid in selectedUids }
                    onConfirm(chosen)
                },
                enabled = selectedUids.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("add_call_participants_confirm_button")
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (selectedUids.isEmpty()) "Kişi Seçin" else "Aramaya Ekle (${selectedUids.size})"
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun groupRouteIcon(route: AudioRouteOption): ImageVector = when (route) {
    AudioRouteOption.EARPIECE -> Icons.Rounded.Hearing
    AudioRouteOption.SPEAKER -> Icons.AutoMirrored.Rounded.VolumeUp
    AudioRouteOption.WIRED_HEADSET -> Icons.Rounded.Headset
    AudioRouteOption.BLUETOOTH -> Icons.Rounded.BluetoothAudio
}

@Composable
private fun GroupActionCircle(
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
        verticalArrangement = Arrangement.spacedBy(6.dp)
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
            color = Color.White.copy(alpha = 0.88f),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium
        )
    }
}
