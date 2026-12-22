package com.example.features.notifications

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Comment
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.FollowRequest
import com.example.core.model.NotificationItem
import com.example.core.model.NotificationType
import com.example.core.util.DateFormatUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GradientIconBadge
import com.example.ui.components.ImeAwareBackHandler
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NotificationsScreen(
    notifications: List<NotificationItem>,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDeleteNotification: (String) -> Unit,
    onDeleteNotifications: (List<String>) -> Unit,
    incomingFollowRequests: List<FollowRequest> = emptyList(),
    myFollowerUids: Set<String> = emptySet(),
    onRespondToFollowRequest: (FollowRequest, Boolean, (Boolean) -> Unit) -> Unit = { _, _, cb -> cb(false) },
    onOpenUserProfile: ((String) -> Unit)? = null
) {
    val strings = LocalAppStrings.current

    val visibleNotifications = remember(notifications) {
        notifications.filter {
            it.type != NotificationType.MESSAGE.name && it.type != NotificationType.GROUP.name
        }
    }
    val orphanPendingRequests = remember(incomingFollowRequests, visibleNotifications) {
        val notifiedFromUids = visibleNotifications
            .filter { it.type == NotificationType.FOLLOW_REQUEST.name }
            .flatMap {
                listOfNotNull(
                    it.actorUid.takeIf(String::isNotBlank),
                    it.targetId.takeIf(String::isNotBlank)
                )
            }
            .toSet()
        incomingFollowRequests.filter { it.fromUid !in notifiedFromUids }
    }
    val unreadCount = visibleNotifications.count { !it.read }

    var detailNotificationId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var pendingBulkDeleteConfirm by remember { mutableStateOf(false) }
    var pendingDeleteAllConfirm by remember { mutableStateOf(false) }
    var respondingRequestKeys by remember { mutableStateOf(setOf<String>()) }
    var respondedOutcomes by remember { mutableStateOf(mapOf<String, Boolean>()) }

    val handleFollowRequestResponse: (FollowRequest, Boolean, String?) -> Unit = { req, accept, notifId ->
        val reqKey = req.id.ifBlank { "${req.fromUid}_${req.toUid}" }
        if (reqKey !in respondingRequestKeys) {
            respondingRequestKeys = respondingRequestKeys + reqKey
            onRespondToFollowRequest(req, accept) { ok ->
                respondingRequestKeys = respondingRequestKeys - reqKey
                if (ok) {
                    respondedOutcomes = respondedOutcomes + (req.fromUid to accept)
                    if (notifId != null) {
                        respondedOutcomes = respondedOutcomes + (notifId to accept)
                        onMarkRead(notifId)
                    }
                }
            }
        }
    }

    val detailNotification = remember(visibleNotifications, detailNotificationId) {
        detailNotificationId?.let { id -> visibleNotifications.firstOrNull { it.id == id } }
    }

    LaunchedEffect(visibleNotifications) {
        val validIds = visibleNotifications.map { it.id }.toSet()
        selectedIds = selectedIds.intersect(validIds)
        if (visibleNotifications.isEmpty()) {
            selectionMode = false
        }
        if (detailNotificationId != null && detailNotificationId !in validIds) {
            detailNotificationId = null
        }
    }

    ImeAwareBackHandler {
        when {
            detailNotificationId != null -> detailNotificationId = null
            selectionMode -> {
                selectionMode = false
                selectedIds = emptySet()
            }
            else -> onBack()
        }
    }

    Scaffold(
        topBar = {
            if (selectionMode) {
                val allSelected = visibleNotifications.isNotEmpty() &&
                    selectedIds.size == visibleNotifications.size
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                selectionMode = false
                                selectedIds = emptySet()
                            },
                            modifier = Modifier.testTag("notifications_exit_selection_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.close)
                        }
                    },
                    title = {
                        Text(
                            text = "${selectedIds.size} seçildi",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                selectedIds = if (allSelected) {
                                    emptySet()
                                } else {
                                    visibleNotifications.map { it.id }.toSet()
                                }
                            },
                            modifier = Modifier.testTag("notifications_select_all_button")
                        ) {
                            Text(if (allSelected) "Bırak" else "Tümünü Seç")
                        }
                        IconButton(
                            onClick = { pendingBulkDeleteConfirm = true },
                            enabled = selectedIds.isNotEmpty(),
                            modifier = Modifier.testTag("notifications_delete_selected_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Seçilen bildirimleri sil",
                                tint = if (selectedIds.isNotEmpty()) ErrorRed
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            )
                        }
                    }
                )
            } else {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back)
                        }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = strings.notificationsTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (unreadCount > 0) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = PrimaryBlue
                                ) {
                                    Text(
                                        text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        if (unreadCount > 0) {
                            IconButton(
                                onClick = onMarkAllRead,
                                modifier = Modifier.testTag("notifications_mark_all_read_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DoneAll,
                                    contentDescription = strings.markAllRead,
                                    tint = PrimaryBlue
                                )
                            }
                        }
                        if (visibleNotifications.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    selectionMode = true
                                    selectedIds = emptySet()
                                },
                                modifier = Modifier.testTag("notifications_selection_mode_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Checklist,
                                    contentDescription = "Çoklu seçim"
                                )
                            }
                            IconButton(
                                onClick = { pendingDeleteAllConfirm = true },
                                modifier = Modifier.testTag("notifications_delete_all_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Tüm bildirimleri sil",
                                    tint = ErrorRed
                                )
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        if (visibleNotifications.isEmpty() && orphanPendingRequests.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.NotificationsNone,
                title = strings.noNotificationsTitle,
                subtitle = strings.noNotificationsSubtitle,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .lazyListScrollbar(listState),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!selectionMode && orphanPendingRequests.isNotEmpty()) {
                    item(key = "pending_follow_requests_header") {
                        Text(
                            text = "Bekleyen Takip İstekleri (${orphanPendingRequests.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    items(orphanPendingRequests, key = { "pending_req_${it.id.ifBlank { it.fromUid }}" }) { req ->
                        val reqKey = req.id.ifBlank { "${req.fromUid}_${req.toUid}" }
                        val isBusy = reqKey in respondingRequestKeys
                        PendingFollowRequestCard(
                            request = req,
                            isBusy = isBusy,
                            onAccept = { handleFollowRequestResponse(req, true, null) },
                            onReject = { handleFollowRequestResponse(req, false, null) },
                            onOpenProfile = onOpenUserProfile?.let { open ->
                                { open(req.fromUid) }
                            }
                        )
                    }
                }
                item(key = "notifications_summary_bar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (selectionMode) {
                                "Silmek istediğiniz bildirimleri seçin"
                            } else {
                                "${visibleNotifications.size} bildirim • Detay için dokunun"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!selectionMode && unreadCount > 0) {
                            TextButton(
                                onClick = onMarkAllRead,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = strings.markAllRead,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                items(visibleNotifications, key = { it.id }) { item ->
                    val visualMeta = remember(item.type) { notificationVisualMeta(item.type) }
                    val isSelected = item.id in selectedIds
                    val pendingRequest = remember(item, incomingFollowRequests) {
                        findPendingFollowRequest(item, incomingFollowRequests)
                    }
                    val reqKey = pendingRequest?.let { it.id.ifBlank { "${it.fromUid}_${it.toUid}" } }
                    val isResponding = reqKey != null && reqKey in respondingRequestKeys
                    val resolvedOutcome = when {
                        item.type != NotificationType.FOLLOW_REQUEST.name || pendingRequest != null -> null
                        item.id in respondedOutcomes -> respondedOutcomes[item.id]
                        item.actorUid.isNotBlank() && item.actorUid in respondedOutcomes -> respondedOutcomes[item.actorUid]
                        item.actorUid.isNotBlank() && item.actorUid in myFollowerUids -> true
                        else -> null
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            isSelected -> PrimaryBlue.copy(alpha = 0.14f)
                            item.read -> MaterialTheme.colorScheme.surface
                            else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                        },
                        border = when {
                            isSelected -> BorderStroke(1.5.dp, PrimaryBlue)
                            !item.read -> BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.35f))
                            else -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = {
                                    if (selectionMode) {
                                        selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                    } else {
                                        if (!item.read) onMarkRead(item.id)
                                        detailNotificationId = item.id
                                    }
                                },
                                onLongClick = {
                                    if (!selectionMode) {
                                        selectionMode = true
                                        selectedIds = setOf(item.id)
                                    } else {
                                        selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                    }
                                }
                            )
                            .testTag("notification_card_${item.id}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectionMode) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        selectedIds = if (checked) selectedIds + item.id else selectedIds - item.id
                                    },
                                    modifier = Modifier.testTag("notification_checkbox_${item.id}")
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }

                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .then(
                                        if (!selectionMode && onOpenUserProfile != null && item.actorUid.isNotBlank()) {
                                            Modifier.clickable { onOpenUserProfile(item.actorUid) }
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                UserAvatar(
                                    photoUrl = item.actorPhotoUrl,
                                    displayName = item.actorDisplayName.ifBlank { item.title },
                                    size = 44.dp
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.5.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                                ) {
                                    GradientIconBadge(
                                        icon = visualMeta.icon,
                                        gradientColors = visualMeta.gradientColors,
                                        size = 22.dp,
                                        iconSize = 13.dp,
                                        cornerRadius = 7.dp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (item.read) FontWeight.Medium else FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    VerifiedAccountBadge(
                                        username = item.actorUsername.takeIf { it.isNotBlank() },
                                        iconSize = 14.dp
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (item.read) {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                        } else {
                                            PrimaryBlue.copy(alpha = 0.16f)
                                        }
                                    ) {
                                        Text(
                                            text = if (item.read) "Okundu" else "Okunmadı",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.read) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                PrimaryBlue
                                            },
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = DateFormatUtils.formatChatListTime(item.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "• ${visualMeta.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                    )
                                }
                            }

                            if (!selectionMode) {
                                if (!item.read) {
                                    IconButton(
                                        onClick = { onMarkRead(item.id) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("notification_mark_read_${item.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Okundu olarak işaretle",
                                            tint = PrimaryBlue,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteNotification(item.id) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("notification_delete_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Bildirimi sil",
                                        tint = ErrorRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        if (!selectionMode && pendingRequest != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { handleFollowRequestResponse(pendingRequest, true, item.id) },
                                    enabled = !isResponding,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PrimaryBlue,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("notification_accept_request_${item.id}")
                                ) {
                                    if (isResponding) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Onayla", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { handleFollowRequestResponse(pendingRequest, false, item.id) },
                                    enabled = !isResponding,
                                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("notification_reject_request_${item.id}")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Reddet", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        } else if (!selectionMode && resolvedOutcome != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (resolvedOutcome) Turquoise.copy(alpha = 0.14f) else ErrorRed.copy(alpha = 0.1f),
                                modifier = Modifier.padding(start = 72.dp, end = 12.dp, bottom = 10.dp)
                            ) {
                                Text(
                                    text = if (resolvedOutcome) "Takip isteği onaylandı" else "Takip isteği reddedildi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (resolvedOutcome) Turquoise else ErrorRed,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        }
                    }
                }
            }
        }
    }

    detailNotification?.let { item ->
        val pendingRequest = remember(item, incomingFollowRequests) {
            findPendingFollowRequest(item, incomingFollowRequests)
        }
        val reqKey = pendingRequest?.let { it.id.ifBlank { "${it.fromUid}_${it.toUid}" } }
        val isResponding = reqKey != null && reqKey in respondingRequestKeys
        val resolvedOutcome = when {
            item.type != NotificationType.FOLLOW_REQUEST.name || pendingRequest != null -> null
            item.id in respondedOutcomes -> respondedOutcomes[item.id]
            item.actorUid.isNotBlank() && item.actorUid in respondedOutcomes -> respondedOutcomes[item.actorUid]
            item.actorUid.isNotBlank() && item.actorUid in myFollowerUids -> true
            else -> null
        }
        NotificationDetailSheet(
            item = item,
            pendingFollowRequest = pendingRequest,
            isResponding = isResponding,
            resolvedOutcome = resolvedOutcome,
            onAcceptRequest = pendingRequest?.let { req ->
                { handleFollowRequestResponse(req, true, item.id) }
            },
            onRejectRequest = pendingRequest?.let { req ->
                { handleFollowRequestResponse(req, false, item.id) }
            },
            onOpenProfile = if (onOpenUserProfile != null && item.actorUid.isNotBlank()) {
                {
                    detailNotificationId = null
                    onOpenUserProfile(item.actorUid)
                }
            } else null,
            onDismiss = { detailNotificationId = null },
            onMarkRead = {
                onMarkRead(item.id)
            },
            onDelete = {
                detailNotificationId = null
                onDeleteNotification(item.id)
            }
        )
    }

    if (pendingBulkDeleteConfirm && selectedIds.isNotEmpty()) {
        val count = selectedIds.size
        AlertDialog(
            onDismissRequest = { pendingBulkDeleteConfirm = false },
            title = { Text("Seçili Bildirimleri Sil", fontWeight = FontWeight.Bold, color = ErrorRed) },
            text = {
                Text(
                    text = "Seçilen $count bildirim kalıcı olarak silinecektir. Devam etmek istiyor musunuz?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idsToDelete = selectedIds.toList()
                        pendingBulkDeleteConfirm = false
                        selectionMode = false
                        selectedIds = emptySet()
                        onDeleteNotifications(idsToDelete)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    modifier = Modifier.testTag("confirm_delete_selected_notifications_button")
                ) {
                    Text("Sil ($count)", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBulkDeleteConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (pendingDeleteAllConfirm && visibleNotifications.isNotEmpty()) {
        val count = visibleNotifications.size
        AlertDialog(
            onDismissRequest = { pendingDeleteAllConfirm = false },
            title = { Text("Tüm Bildirimleri Sil", fontWeight = FontWeight.Bold, color = ErrorRed) },
            text = {
                Text(
                    text = "Tüm bildirimleriniz ($count adet) kalıcı olarak silinecektir. Bu işlem geri alınamaz.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val allIds = visibleNotifications.map { it.id }
                        pendingDeleteAllConfirm = false
                        onDeleteNotifications(allIds)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    modifier = Modifier.testTag("confirm_delete_all_notifications_button")
                ) {
                    Text("Tümünü Sil", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteAllConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

private data class NotificationVisualMeta(
    val icon: ImageVector,
    val gradientColors: List<Color>,
    val label: String
)

private fun notificationVisualMeta(type: String): NotificationVisualMeta {
    return when (type) {
        NotificationType.FOLLOW_REQUEST.name -> NotificationVisualMeta(
            icon = Icons.Rounded.PersonAdd,
            gradientColors = listOf(PurpleAccent, Color(0xFFE056FD)),
            label = "Takip İsteği"
        )
        NotificationType.NEW_FOLLOWER.name -> NotificationVisualMeta(
            icon = Icons.Rounded.PersonAdd,
            gradientColors = listOf(Turquoise, PrimaryBlue),
            label = "Yeni Takipçi"
        )
        NotificationType.STATUS_LIKE.name -> NotificationVisualMeta(
            icon = Icons.Rounded.Favorite,
            gradientColors = listOf(PurpleAccent, Color(0xFFE056FD)),
            label = "Durum Beğenisi"
        )
        NotificationType.STATUS_COMMENT.name -> NotificationVisualMeta(
            icon = Icons.AutoMirrored.Rounded.Comment,
            gradientColors = listOf(PrimaryBlue, Turquoise),
            label = "Durum Yorumu"
        )
        NotificationType.POST_LIKE.name -> NotificationVisualMeta(
            icon = Icons.Rounded.Favorite,
            gradientColors = listOf(PurpleAccent, Color(0xFFE056FD)),
            label = "Gönderi Beğenisi"
        )
        NotificationType.POST_COMMENT.name -> NotificationVisualMeta(
            icon = Icons.AutoMirrored.Rounded.Comment,
            gradientColors = listOf(PrimaryBlue, Turquoise),
            label = "Gönderi Yorumu"
        )
        NotificationType.VOICE_CALL.name -> NotificationVisualMeta(
            icon = Icons.Rounded.Call,
            gradientColors = listOf(Color(0xFF059669), Turquoise),
            label = "Sesli Arama"
        )
        else -> NotificationVisualMeta(
            icon = Icons.Rounded.NotificationsNone,
            gradientColors = listOf(PrimaryBlue, Turquoise),
            label = "Bildirim"
        )
    }
}

private fun findPendingFollowRequest(
    item: NotificationItem,
    incomingFollowRequests: List<FollowRequest>
): FollowRequest? {
    if (item.type != NotificationType.FOLLOW_REQUEST.name) return null
    return incomingFollowRequests.firstOrNull { req ->
        (item.actorUid.isNotBlank() && req.fromUid == item.actorUid) ||
            (item.targetId.isNotBlank() && req.fromUid == item.targetId)
    }
}

@Composable
private fun PendingFollowRequestCard(
    request: FollowRequest,
    isBusy: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onOpenProfile: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PrimaryBlue.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_follow_request_card_${request.fromUid}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (onOpenProfile != null) Modifier.clickable(onClick = onOpenProfile)
                        else Modifier
                    )
            ) {
                UserAvatar(
                    photoUrl = request.fromPhotoUrl,
                    displayName = request.fromDisplayName.ifBlank { request.fromUsername },
                    size = 44.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = request.fromDisplayName.ifBlank { request.fromUsername },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        VerifiedAccountBadge(
                            username = request.fromUsername.takeIf { it.isNotBlank() },
                            iconSize = 14.dp
                        )
                    }
                    Text(
                        text = "@${request.fromUsername} seni takip etmek istiyor",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAccept,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pending_request_accept_${request.fromUid}")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Onayla", fontWeight = FontWeight.SemiBold)
                    }
                }
                OutlinedButton(
                    onClick = onReject,
                    enabled = !isBusy,
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pending_request_reject_${request.fromUid}")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reddet", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationDetailSheet(
    item: NotificationItem,
    pendingFollowRequest: FollowRequest? = null,
    isResponding: Boolean = false,
    resolvedOutcome: Boolean? = null,
    onAcceptRequest: (() -> Unit)? = null,
    onRejectRequest: (() -> Unit)? = null,
    onOpenProfile: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onMarkRead: () -> Unit,
    onDelete: () -> Unit
) {
    val visualMeta = remember(item.type) { notificationVisualMeta(item.type) }
    val strings = LocalAppStrings.current

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.size(58.dp)) {
                    UserAvatar(
                        photoUrl = item.actorPhotoUrl,
                        displayName = item.actorDisplayName.ifBlank { item.title },
                        size = 54.dp
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .clip(RoundedCornerShape(9.dp))
                            .border(2.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(9.dp))
                    ) {
                        GradientIconBadge(
                            icon = visualMeta.icon,
                            gradientColors = visualMeta.gradientColors,
                            size = 24.dp,
                            iconSize = 14.dp,
                            cornerRadius = 8.dp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.actorDisplayName.ifBlank { "İmaChat" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        VerifiedAccountBadge(
                            username = item.actorUsername.takeIf { it.isNotBlank() },
                            iconSize = 16.dp
                        )
                    }
                    if (item.actorUsername.isNotBlank()) {
                        Text(
                            text = "@${item.actorUsername}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (item.read) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        PrimaryBlue.copy(alpha = 0.16f)
                    }
                ) {
                    Text(
                        text = if (item.read) "Okundu" else "Okunmadı",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.read) MaterialTheme.colorScheme.onSurfaceVariant else PrimaryBlue,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = PrimaryBlue.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = visualMeta.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryBlue,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = DateFormatUtils.formatFullDateTime(item.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = item.title.ifBlank { "Bildirim Detayı" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.body.ifBlank { "Ek içerik bulunmuyor." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            if (pendingFollowRequest != null && onAcceptRequest != null && onRejectRequest != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onAcceptRequest,
                        enabled = !isResponding,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("notification_detail_accept_request_button")
                    ) {
                        if (isResponding) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Onayla", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = onRejectRequest,
                        enabled = !isResponding,
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("notification_detail_reject_request_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reddet", fontWeight = FontWeight.Bold)
                    }
                }
            } else if (resolvedOutcome != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (resolvedOutcome) Turquoise.copy(alpha = 0.14f) else ErrorRed.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (resolvedOutcome) "Bu takip isteği onaylandı." else "Bu takip isteği reddedildi.",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (resolvedOutcome) Turquoise else ErrorRed,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            if (onOpenProfile != null) {
                OutlinedButton(
                    onClick = onOpenProfile,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("notification_detail_open_profile_button")
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Profili Görüntüle", fontWeight = FontWeight.SemiBold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!item.read) {
                    OutlinedButton(
                        onClick = onMarkRead,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("notification_detail_mark_read_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Okundu İşaretle")
                    }
                }
                Button(
                    onClick = onDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("notification_detail_delete_button")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bildirimi Sil", fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("notification_detail_close_button")
            ) {
                Text(strings.close)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
