package com.example.features.channels

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.Channel
import com.example.core.model.ChannelSenderMode
import com.example.core.model.UiState
import com.example.core.model.isModerationRestricted
import com.example.core.model.isOfficialImaChatChannel
import com.example.core.util.DateFormatUtils
import com.example.core.util.MediaUtils
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GradientIconBadge
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.SkeletonListPlaceholder
import com.example.ui.components.TonalActionIconButton
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.imeAwareModalSheetProperties
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelsScreen(
    channelViewModel: ChannelViewModel,
    isOfficialImaChat: Boolean = false,
    onOpenChannel: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val uid = channelViewModel.currentUserId
    val myChannelsState by channelViewModel.myChannelsState.collectAsStateWithLifecycle()
    val suggestedChannels by channelViewModel.suggestedChannels.collectAsStateWithLifecycle()
    val subscriptions by channelViewModel.subscriptions.collectAsStateWithLifecycle()

    val joinedIds = remember(subscriptions) {
        subscriptions.map { it.channelId }.toSet()
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showCreateSheet by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteChannel by remember { mutableStateOf<Channel?>(null) }

    val listState = rememberLazyListState()

    val myChannels = (myChannelsState as? UiState.Success)?.data.orEmpty()
    val trimmedQuery = searchQuery.trim()
    val filteredMyChannels = remember(myChannels, trimmedQuery) {
        if (trimmedQuery.isEmpty()) myChannels
        else myChannels.filter {
            it.name.contains(trimmedQuery, ignoreCase = true) ||
                it.description.contains(trimmedQuery, ignoreCase = true)
        }
    }
    val myChannelIds = remember(myChannels, joinedIds) {
        myChannels.map { it.id }.toSet() + joinedIds
    }
    val filteredSuggested = remember(suggestedChannels, myChannelIds, trimmedQuery) {
        suggestedChannels.filter { ch ->
            val matchesQuery = trimmedQuery.isEmpty() ||
                ch.name.contains(trimmedQuery, ignoreCase = true) ||
                ch.description.contains(trimmedQuery, ignoreCase = true)
            matchesQuery && (trimmedQuery.isNotEmpty() || ch.id !in myChannelIds)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GradientIconBadge(
                            icon = Icons.Rounded.Campaign,
                            gradientColors = listOf(PrimaryBlue, PurpleAccent),
                            size = 34.dp,
                            iconSize = 20.dp,
                            cornerRadius = 10.dp,
                            contentDescription = strings.channelsTitle
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.channelsTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    TonalActionIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = strings.createChannel,
                        onClick = { showCreateSheet = true },
                        modifier = Modifier.testTag("create_channel_top_button")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = PrimaryBlue,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("create_channel_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.createChannel)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.search) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.close)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )

            when (val state = myChannelsState) {
                is UiState.Loading -> {
                    SkeletonListPlaceholder(count = 5)
                }

                is UiState.Error -> {
                    EmptyStateView(
                        icon = Icons.Rounded.Campaign,
                        title = strings.channelsTitle,
                        subtitle = state.message
                    )
                }

                is UiState.Success -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .lazyListScrollbar(listState),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 72.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text(
                                text = strings.myChannels,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }

                        if (filteredMyChannels.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Campaign,
                                            contentDescription = null,
                                            tint = PrimaryBlue,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = strings.noChannelsJoined,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Button(
                                            onClick = { showCreateSheet = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(strings.createChannel)
                                        }
                                    }
                                }
                            }
                        } else {
                            items(filteredMyChannels, key = { "my_${it.id}" }) { channel ->
                                val canDelete = channel.ownerUid == uid || isOfficialImaChat
                                FollowedChannelCard(
                                    channel = channel,
                                    isAdmin = uid in channel.adminUids,
                                    canDelete = canDelete,
                                    subscribersLabel = strings.subscribersLabel,
                                    adminBadgeText = strings.adminBadge,
                                    onClick = { onOpenChannel(channel.id) },
                                    onDeleteClick = { pendingDeleteChannel = channel }
                                )
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Explore,
                                    contentDescription = null,
                                    tint = Turquoise,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.suggestedChannels,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Turquoise
                                )
                            }
                        }

                        if (filteredSuggested.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = strings.noSuggestedChannels,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            }
                        } else {
                            items(filteredSuggested, key = { "sug_${it.id}" }) { channel ->
                                val isJoined = channel.id in joinedIds || uid in channel.adminUids
                                val canDelete = channel.ownerUid == uid || isOfficialImaChat
                                SuggestedChannelCard(
                                    channel = channel,
                                    isJoined = isJoined,
                                    canDelete = canDelete,
                                    joinText = strings.joinChannel,
                                    joinedText = strings.joinedChannel,
                                    subscribersLabel = strings.subscribersLabel,
                                    onOpen = { onOpenChannel(channel.id) },
                                    onJoinToggle = {
                                        if (isJoined) {
                                            onOpenChannel(channel.id)
                                        } else {
                                            channelViewModel.joinChannel(channel)
                                        }
                                    },
                                    onDeleteClick = { pendingDeleteChannel = channel }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateChannelSheet(
            onDismiss = { showCreateSheet = false },
            onCreate = { name, description, photoUrl, showInSuggestions, senderMode, customSenderName ->
                channelViewModel.createChannel(
                    name = name,
                    description = description,
                    photoUrl = photoUrl,
                    showInSuggestions = showInSuggestions,
                    senderMode = senderMode,
                    customSenderName = customSenderName
                ) { createdId ->
                    showCreateSheet = false
                    onOpenChannel(createdId)
                }
            }
        )
    }

    pendingDeleteChannel?.let { targetChannel ->
        AlertDialog(
            onDismissRequest = { pendingDeleteChannel = null },
            title = { Text("Kanalı Sil", fontWeight = FontWeight.Bold, color = ErrorRed) },
            text = {
                Text(
                    "\"${targetChannel.name}\" kanalı ve tüm gönderileri kalıcı olarak silinecektir. Bu işlem geri alınamaz.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        channelViewModel.deleteChannel(
                            channel = targetChannel,
                            isOfficialImaChat = isOfficialImaChat
                        )
                        pendingDeleteChannel = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    modifier = Modifier.testTag("confirm_delete_channel_from_list_button")
                ) {
                    Text("Kanalı Sil", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteChannel = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun FollowedChannelCard(
    channel: Channel,
    isAdmin: Boolean,
    canDelete: Boolean,
    subscribersLabel: String,
    adminBadgeText: String,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("channel_card_${channel.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelAvatar(
                channel = channel,
                size = 52.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    VerifiedAccountBadge(
                        username = if (channel.isOfficialImaChatChannel()) "imachat" else null,
                        iconSize = 16.dp
                    )
                    if (isAdmin) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PrimaryBlue.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = adminBadgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    if (!channel.showInSuggestions) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                if (channel.isModerationRestricted()) {
                    Text(
                        text = if (channel.moderationStatus == "CLOSED") {
                            "@imachat tarafından kapatıldı"
                        } else {
                            "Erişim Engelli (${channel.moderationDurationLabel})"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ErrorRed,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = channel.lastMessageText.ifBlank {
                            channel.description.ifBlank { "${channel.subscribersCount} $subscribersLabel" }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                val timeLabel = DateFormatUtils.formatChatListTime(channel.lastMessageAt ?: channel.createdAt)
                if (timeLabel.isNotBlank()) {
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = "${channel.subscribersCount} $subscribersLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = Turquoise,
                    fontWeight = FontWeight.Medium
                )
            }
            if (canDelete) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("channel_delete_${channel.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Kanalı sil",
                        tint = ErrorRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestedChannelCard(
    channel: Channel,
    isJoined: Boolean,
    canDelete: Boolean,
    joinText: String,
    joinedText: String,
    subscribersLabel: String,
    onOpen: () -> Unit,
    onJoinToggle: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("suggested_channel_${channel.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelAvatar(
                channel = channel,
                size = 50.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    VerifiedAccountBadge(
                        username = if (channel.isOfficialImaChatChannel()) "imachat" else null,
                        iconSize = 16.dp
                    )
                }
                if (channel.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = channel.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${channel.subscribersCount} $subscribersLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = Turquoise
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            if (isJoined) {
                OutlinedButton(
                    onClick = onOpen,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(joinedText, style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Button(
                    onClick = onJoinToggle,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(joinText, style = MaterialTheme.typography.labelMedium)
                }
            }
            if (canDelete) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("suggested_channel_delete_${channel.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Kanalı sil",
                        tint = ErrorRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateChannelSheet(
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        description: String,
        photoUrl: String,
        showInSuggestions: Boolean,
        senderMode: ChannelSenderMode,
        customSenderName: String
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var photoDataUrl by rememberSaveable { mutableStateOf("") }
    var showInSuggestions by rememberSaveable { mutableStateOf(true) }
    var senderMode by rememberSaveable { mutableStateOf(ChannelSenderMode.HIDDEN) }
    var customSenderName by rememberSaveable { mutableStateOf("") }
    var focusedField by remember { mutableStateOf(0) }

    val scope = rememberCoroutineScope()
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { picked ->
            scope.launch {
                val dataUrl = withContext(Dispatchers.IO) {
                    MediaUtils.compressImageUriToDataUrl(context, picked, maxDimension = 512)
                }
                if (dataUrl != null) {
                    photoDataUrl = dataUrl
                } else {
                    Toast.makeText(context, "Fotoğraf yüklenemedi.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        properties = imeAwareModalSheetProperties()
    ) {
        ImeDismissOnBackEffect()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GradientIconBadge(
                    icon = Icons.Rounded.Campaign,
                    gradientColors = listOf(PrimaryBlue, PurpleAccent),
                    size = 40.dp,
                    iconSize = 22.dp,
                    cornerRadius = 12.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = strings.createChannel,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(PrimaryBlue.copy(alpha = 0.2f), PurpleAccent.copy(alpha = 0.2f))
                            )
                        )
                        .clickable {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (photoDataUrl.isNotBlank()) {
                        UserAvatar(
                            photoUrl = photoDataUrl,
                            displayName = name.ifBlank { "K" },
                            size = 68.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AddAPhoto,
                            contentDescription = strings.photo,
                            tint = PrimaryBlue,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it },
                    label = { Text(strings.channelName) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { if (it.isFocused) focusedField = 0 }
                        .testTag("channel_name_input")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 400) description = it },
                label = { Text(strings.channelDescription) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) focusedField = 1 }
                    .testTag("channel_description_input")
            )

            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.showInSuggestionsLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = strings.showInSuggestionsSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = showInSuggestions,
                        onCheckedChange = { showInSuggestions = it },
                        modifier = Modifier.testTag("channel_suggestions_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = strings.senderModeLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SenderModeOptionRow(
                    title = strings.senderModeHidden,
                    selected = senderMode == ChannelSenderMode.HIDDEN,
                    onClick = { senderMode = ChannelSenderMode.HIDDEN }
                )
                SenderModeOptionRow(
                    title = strings.senderModeCustom,
                    selected = senderMode == ChannelSenderMode.CUSTOM,
                    onClick = { senderMode = ChannelSenderMode.CUSTOM }
                )
                SenderModeOptionRow(
                    title = strings.senderModeAdminName,
                    selected = senderMode == ChannelSenderMode.ADMIN_NAME,
                    onClick = { senderMode = ChannelSenderMode.ADMIN_NAME }
                )
            }

            if (senderMode == ChannelSenderMode.CUSTOM) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = customSenderName,
                    onValueChange = { if (it.length <= 60) customSenderName = it },
                    label = { Text(strings.customChannelAliasLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) focusedField = 2 }
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = {
                    onCreate(
                        name,
                        description,
                        photoDataUrl,
                        showInSuggestions,
                        senderMode,
                        if (senderMode == ChannelSenderMode.CUSTOM) {
                            customSenderName.ifBlank { name.trim() }
                        } else ""
                    )
                },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("channel_create_submit_button")
            ) {
                Text(strings.createChannel, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(22.dp))
        }
    }
}

@Composable
internal fun SenderModeOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            PrimaryBlue.copy(alpha = 0.13f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) PrimaryBlue else MaterialTheme.colorScheme.onSurface
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = PrimaryBlue,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
