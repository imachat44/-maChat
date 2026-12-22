package com.example.features.calls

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.MissedVideoCall
import androidx.compose.material.icons.rounded.AddIcCall
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.CallMediaType
import com.example.core.model.CallStatus
import com.example.core.model.PublicProfile
import com.example.core.model.VoiceCall
import com.example.core.model.WhoCanCall
import com.example.core.model.safeEnum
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

private enum class CallFilterTab(val label: String) {
    ALL("Tümü"),
    MISSED("Cevapsız"),
    INCOMING("Gelen"),
    OUTGOING("Giden")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsScreen(
    callsViewModel: CallsViewModel,
    currentUid: String,
    directoryProfiles: List<PublicProfile>,
    blockedUids: Set<String>,
    onStartCall: (PublicProfile, isVideo: Boolean) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenCallSettings: () -> Unit
) {
    val history by callsViewModel.callHistory.collectAsStateWithLifecycle()
    val profileByUid = remember(directoryProfiles) { directoryProfiles.associateBy { it.uid } }

    var selectedFilter by remember { mutableStateOf(CallFilterTab.ALL) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showNewCallSheet by remember { mutableStateOf(false) }

    val filteredHistory = remember(history, selectedFilter, searchQuery, currentUid) {
        val q = searchQuery.trim().lowercase()
        history.filter { call ->
            val isOutgoing = call.callerUid == currentUid
            val isMissed = call.status == CallStatus.MISSED.name ||
                (call.status == CallStatus.REJECTED.name && !isOutgoing) ||
                (call.status == CallStatus.CANCELLED.name && !isOutgoing)
            val matchesFilter = when (selectedFilter) {
                CallFilterTab.ALL -> true
                CallFilterTab.MISSED -> isMissed
                CallFilterTab.INCOMING -> !isOutgoing
                CallFilterTab.OUTGOING -> isOutgoing
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true
            val peerName = if (isOutgoing) call.calleeDisplayName else call.callerDisplayName
            val peerUsername = if (isOutgoing) call.calleeUsername else call.callerUsername
            peerName.lowercase().contains(q) || peerUsername.lowercase().contains(q)
        }
    }

    val listState = rememberLazyListState()

    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                title = {
                    if (searchVisible) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it.take(50) },
                            placeholder = { Text("Aramalarda ara...") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calls_search_input")
                        )
                    } else {
                        Text("Aramalar", fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            searchVisible = !searchVisible
                            if (!searchVisible) searchQuery = ""
                        },
                        modifier = Modifier.testTag("calls_search_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = if (searchVisible) "Aramayı kapat" else "Aramalarda ara"
                        )
                    }
                    IconButton(
                        onClick = onOpenCallSettings,
                        modifier = Modifier.testTag("calls_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Arama Ayarları"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewCallSheet = true },
                containerColor = Color(0xFF10B981),
                contentColor = Color.White,
                modifier = Modifier.testTag("calls_new_call_fab")
            ) {
                Icon(Icons.Rounded.AddIcCall, contentDescription = "Yeni arama başlat")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CallFilterTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedFilter == tab,
                        onClick = { selectedFilter = tab },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("calls_filter_${tab.name.lowercase()}")
                    )
                }
            }

            if (filteredHistory.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.Call,
                        title = if (history.isEmpty()) "Henüz arama yok" else "Eşleşen arama bulunamadı",
                        subtitle = if (history.isEmpty()) {
                            "Sağ alttaki arama butonuna dokunarak arkadaşlarınızla anlık sesli görüşme başlatabilirsiniz."
                        } else {
                            "Farklı bir filtre veya arama kelimesi deneyin."
                        }
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .lazyListScrollbar(listState),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredHistory, key = { it.id }) { call ->
                        val isOutgoing = call.callerUid == currentUid
                        val peerUid = if (isOutgoing) call.calleeUid else call.callerUid
                        val liveProfile = profileByUid[peerUid]
                        val peerDisplayName = liveProfile?.displayName?.ifBlank { liveProfile.username }
                            ?: (if (isOutgoing) call.calleeDisplayName else call.callerDisplayName)
                            .ifBlank { if (isOutgoing) call.calleeUsername else call.callerUsername }
                        val peerUsername = liveProfile?.username?.ifBlank { null }
                            ?: if (isOutgoing) call.calleeUsername else call.callerUsername
                        val peerPhoto = liveProfile?.photoUrl?.ifBlank { null }
                            ?: if (isOutgoing) call.calleePhotoUrl else call.callerPhotoUrl

                        CallHistoryRowCard(
                            call = call,
                            isOutgoing = isOutgoing,
                            peerDisplayName = peerDisplayName,
                            peerUsername = peerUsername,
                            peerPhotoUrl = peerPhoto,
                            onRowClick = { onOpenUserProfile(peerUid) },
                            onCallClick = {
                                val targetProfile = liveProfile ?: PublicProfile(
                                    uid = peerUid,
                                    username = peerUsername,
                                    usernameLower = peerUsername.lowercase(),
                                    displayName = peerDisplayName,
                                    photoUrl = peerPhoto
                                )
                                val isVideo = call.mediaType.equals(
                                    com.example.core.model.CallMediaType.VIDEO.name,
                                    ignoreCase = true
                                )
                                onStartCall(targetProfile, isVideo)
                            },
                            onDeleteClick = { callsViewModel.hideCallFromHistory(call.id) }
                        )
                    }
                }
            }
        }
    }

    if (showNewCallSheet) {
        NewVoiceCallSheet(
            currentUid = currentUid,
            directoryProfiles = directoryProfiles,
            blockedUids = blockedUids,
            callsViewModel = callsViewModel,
            onStartCall = { target, isVideo ->
                showNewCallSheet = false
                onStartCall(target, isVideo)
            },
            onDismiss = { showNewCallSheet = false }
        )
    }
}

@Composable
private fun CallHistoryRowCard(
    call: VoiceCall,
    isOutgoing: Boolean,
    peerDisplayName: String,
    peerUsername: String,
    peerPhotoUrl: String,
    onRowClick: () -> Unit,
    onCallClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isMissedOrRejected = call.status == CallStatus.MISSED.name ||
        call.status == CallStatus.REJECTED.name ||
        call.status == CallStatus.BUSY.name ||
        call.status == CallStatus.CANCELLED.name
    val isMissedForMe = !isOutgoing && isMissedOrRejected
    val isVideo = call.mediaType.equals(CallMediaType.VIDEO.name, ignoreCase = true)
    val kindLabel = if (isVideo) "görüntülü" else "sesli"

    val statusIcon = when {
        isVideo && isMissedForMe -> Icons.AutoMirrored.Rounded.MissedVideoCall
        isVideo -> Icons.Rounded.Videocam
        isMissedForMe -> Icons.AutoMirrored.Rounded.CallMissed
        isOutgoing -> Icons.AutoMirrored.Rounded.CallMade
        else -> Icons.AutoMirrored.Rounded.CallReceived
    }
    val statusColor = when {
        isMissedForMe -> ErrorRed
        call.status == CallStatus.ENDED.name || call.status == CallStatus.ACCEPTED.name -> Color(0xFF10B981)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusText = when {
        call.status == CallStatus.RINGING.name -> if (isOutgoing) "Aranıyor... ($kindLabel)" else "Gelen $kindLabel arama"
        call.status == CallStatus.MISSED.name -> if (isOutgoing) "Cevap yok" else "Cevapsız $kindLabel arama"
        call.status == CallStatus.REJECTED.name -> if (isOutgoing) "Reddedildi" else "Reddettiniz"
        call.status == CallStatus.CANCELLED.name -> if (isOutgoing) "İptal edildi" else "Cevapsız $kindLabel arama"
        call.status == CallStatus.BUSY.name -> "Meşgul"
        call.durationSec > 0L -> "${if (isOutgoing) "Giden" else "Gelen"} $kindLabel • ${formatCallDuration(call.durationSec)}"
        else -> if (isOutgoing) "Giden $kindLabel arama" else "Gelen $kindLabel arama"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onRowClick)
            .testTag("call_history_card_${call.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                photoUrl = peerPhotoUrl,
                displayName = peerDisplayName,
                size = 48.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = peerDisplayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isMissedForMe) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isMissedForMe) ErrorRed else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    VerifiedAccountBadge(
                        username = peerUsername.takeIf { it.isNotBlank() },
                        iconSize = 14.dp
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    call.createdAt?.let {
                        Text(
                            text = "• ${DateFormatUtils.formatChatListTime(it)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("call_history_delete_${call.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Kaydı sil",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onCallClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("call_history_recall_${call.id}")
            ) {
                val recallTint = if (isVideo) PurpleAccent else Color(0xFF10B981)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(recallTint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                        contentDescription = if (isVideo) "Görüntülü geri ara" else "Geri ara",
                        tint = recallTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewVoiceCallSheet(
    currentUid: String,
    directoryProfiles: List<PublicProfile>,
    blockedUids: Set<String>,
    callsViewModel: CallsViewModel,
    onStartCall: (PublicProfile, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val candidates = remember(directoryProfiles, blockedUids, currentUid, query) {
        val clean = query.trim().lowercase()
        directoryProfiles
            .filter { it.uid != currentUid && it.uid !in blockedUids && !it.accountFrozen }
            .filter {
                clean.isEmpty() ||
                    it.displayName.lowercase().contains(clean) ||
                    it.username.lowercase().contains(clean)
            }
            .sortedBy { it.displayName.ifBlank { it.username }.lowercase() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        contentWindowInsets = { WindowInsets(0) },
        properties = imeAwareModalSheetProperties()
    ) {
        ImeDismissOnBackEffect()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Yeni Arama Başlat",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(50) },
                placeholder = { Text("Kişi veya @kullanıcıadı ara...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_call_search_input")
            )
            if (candidates.isEmpty()) {
                Text(
                    text = "Aranabilecek kullanıcı bulunamadı.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 140.dp, max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(candidates, key = { it.uid }) { user ->
                        val allowed = callsViewModel.canCallUser(user)
                        val restriction = safeEnum(user.whoCanCall, WhoCanCall.EVERYONE)
                        Surface(
                            onClick = { onStartCall(user, false) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("new_call_user_${user.uid}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    photoUrl = user.photoUrl,
                                    displayName = user.displayName.ifBlank { user.username },
                                    size = 44.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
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
                                        text = if (allowed) "@${user.username}" else "@${user.username} • ${
                                            if (restriction == WhoCanCall.NOBODY) "Aramalar kapalı" else "Yalnızca takipçiler"
                                        }",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (allowed) MaterialTheme.colorScheme.onSurfaceVariant else ErrorRed,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (allowed) {
                                    IconButton(
                                        onClick = { onStartCall(user, false) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("new_voice_call_${user.uid}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF10B981).copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Call,
                                                contentDescription = "Sesli ara",
                                                tint = Color(0xFF10B981),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onStartCall(user, true) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("new_video_call_${user.uid}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(PurpleAccent.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Videocam,
                                                contentDescription = "Görüntülü ara",
                                                tint = PurpleAccent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Aramaya kapalı",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
