package com.example.features.channels

import android.net.Uri
import java.io.File
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import com.example.features.chat.ChatLinkUtils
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AddReaction
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.Channel
import com.example.core.model.ChannelMessage
import com.example.core.model.ChannelSenderMode
import com.example.core.model.PublicProfile
import com.example.core.model.UiState
import com.example.core.model.isModerationRestricted
import com.example.core.model.isOfficialImaChatChannel
import com.example.core.model.safeEnum
import com.example.features.admin.ChannelModerationPill
import com.example.core.util.DateFormatUtils
import com.example.core.util.MediaUtils
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ImeAwareBackHandler
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.SkeletonListPlaceholder
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.imeAwareDialogProperties
import com.example.ui.components.imeAwareModalSheetProperties
import com.example.ui.components.isOfficialVerifiedUsername
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val CHANNEL_REACTION_EMOJIS = listOf("👍", "❤️", "🔥", "👏", "😂", "😮", "🎉", "🙏")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelDetailScreen(
    channelId: String,
    channelViewModel: ChannelViewModel,
    myProfile: PublicProfile?,
    directoryProfiles: List<PublicProfile>,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val uid = channelViewModel.currentUserId

    LaunchedEffect(channelId) {
        channelViewModel.openChannel(channelId)
    }

    ImeAwareBackHandler(onBack = onBack)

    val channel by channelViewModel.activeChannel.collectAsStateWithLifecycle()
    val messagesState by channelViewModel.activeMessages.collectAsStateWithLifecycle()
    val subscriptions by channelViewModel.subscriptions.collectAsStateWithLifecycle()

    val isJoined = remember(subscriptions, channelId) {
        subscriptions.any { it.channelId == channelId }
    }
    val isAdmin = channel?.let { uid in it.adminUids } == true
    val isOwner = channel?.ownerUid == uid
    val isOfficialImaChat = isOfficialVerifiedUsername(myProfile?.username)
    val canDeleteChannel = isOwner || isOfficialImaChat
    val isRestricted = channel?.isModerationRestricted() == true

    var hadLoadedChannel by remember(channelId) { mutableStateOf(false) }
    LaunchedEffect(channel) {
        if (channel != null) {
            hadLoadedChannel = true
        } else if (hadLoadedChannel) {
            onBack()
        }
    }

    var inputText by rememberSaveable { mutableStateOf("") }
    var pendingPhotoUrl by rememberSaveable { mutableStateOf("") }
    var pendingFileUrl by rememberSaveable { mutableStateOf("") }
    var pendingFileName by rememberSaveable { mutableStateOf("") }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var previewImageUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var editingMessage by remember { mutableStateOf<ChannelMessage?>(null) }

    val listState = rememberLazyListState()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val scope = rememberCoroutineScope()
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { picked ->
            scope.launch {
                val dataUrl = withContext(Dispatchers.IO) {
                    MediaUtils.compressImageUriToDataUrl(context, picked, maxDimension = 1080)
                }
                if (dataUrl != null) {
                    pendingPhotoUrl = dataUrl
                } else {
                    Toast.makeText(context, "Fotoğraf yüklenemedi.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val prepared = withContext(Dispatchers.IO) {
                val copied = MediaUtils.copyMediaToAppCache(context, uri, "doc") ?: return@withContext null
                val (fileUriStr, name) = copied
                val pathStr = Uri.parse(fileUriStr).path
                val file = pathStr?.let { File(it) }
                if (file == null || !file.exists()) return@withContext null
                val mime = context.contentResolver.getType(uri) ?: MediaUtils.guessMimeFromName(name)
                val dataUrl = MediaUtils.encodeFileToDataUrl(file, mime)
                if (dataUrl == null) "TOO_LARGE" to name else dataUrl to name
            }
            when {
                prepared == null -> Toast.makeText(context, "Dosya yüklenemedi.", Toast.LENGTH_SHORT).show()
                prepared.first == "TOO_LARGE" -> Toast.makeText(
                    context,
                    "Dosya çok büyük. Lütfen 200 KB altındaki dosyaları gönderin.",
                    Toast.LENGTH_LONG
                ).show()
                else -> {
                    pendingPhotoUrl = ""
                    pendingFileUrl = prepared.first
                    pendingFileName = prepared.second
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("channel_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back)
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { showSettingsSheet = true }
                    ) {
                        ChannelAvatar(
                            channel = channel,
                            size = 38.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = channel?.name ?: strings.channelsTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                VerifiedAccountBadge(
                                    username = if (channel?.isOfficialImaChatChannel() == true) "imachat" else null,
                                    iconSize = 16.dp
                                )
                            }
                            Text(
                                text = "${channel?.subscribersCount ?: 0} ${strings.subscribersLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Turquoise
                            )
                        }
                    }
                },
                actions = {
                    val activeCh = channel
                    if (activeCh != null && !isJoined && !isOwner && !isRestricted) {
                        Button(
                            onClick = { channelViewModel.joinChannel(activeCh) },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Text(strings.joinChannel, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("channel_settings_button")
                    ) {
                        Icon(
                            imageVector = if (isAdmin) Icons.Rounded.Tune else Icons.Rounded.Info,
                            contentDescription = strings.settingsTitle
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val activeChForNotice = channel
            if (activeChForNotice != null && isRestricted) {
                Surface(
                    color = ErrorRed.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ChannelModerationPill(channel = activeChForNotice)
                        if (activeChForNotice.moderationReason.isNotBlank()) {
                            Text(
                                text = "Sebep: ${activeChForNotice.moderationReason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed
                            )
                        }
                    }
                }
            }

            Surface(
                color = PrimaryBlue.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.channelPrivacyNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (val state = messagesState) {
                    is UiState.Loading -> SkeletonListPlaceholder(count = 5)
                    is UiState.Error -> EmptyStateView(
                        icon = Icons.Rounded.Campaign,
                        title = strings.channelsTitle,
                        subtitle = state.message
                    )
                    is UiState.Success -> {
                        if (messages.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Rounded.Campaign,
                                title = channel?.name ?: strings.channelsTitle,
                                subtitle = if (isAdmin) {
                                    "İlk kanal paylaşımınızı aşağıdan gönderebilirsiniz."
                                } else {
                                    strings.channelOnlyAdminsPost
                                },
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .lazyListScrollbar(listState),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(messages, key = { it.id }) { msg ->
                                    val myReactions by remember(channelId, msg.id) {
                                        channelViewModel.observeMyReactions(channelId, msg.id)
                                    }.collectAsStateWithLifecycle(initialValue = emptySet())

                                    ChannelMessageCard(
                                        message = msg,
                                        channel = channel,
                                        channelName = channel?.name ?: "",
                                        channelPhotoUrl = channel?.photoUrl,
                                        isAdmin = isAdmin,
                                        canEdit = isAdmin && !isRestricted,
                                        myReactions = myReactions,
                                        onToggleReaction = { emoji ->
                                            channelViewModel.toggleReaction(channelId, msg.id, emoji)
                                        },
                                        onEdit = { editingMessage = msg },
                                        onDelete = {
                                            channelViewModel.deleteMessage(channelId, msg.id)
                                        },
                                        onOpenImage = { url -> previewImageUrl = url }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isAdmin && channel != null && myProfile != null && !isRestricted) {
                val activeCh = channel!!
                val senderMode = safeEnum(activeCh.senderDisplayMode, ChannelSenderMode.HIDDEN)
                val activeSenderHint = when (senderMode) {
                    ChannelSenderMode.HIDDEN -> strings.senderModeHidden
                    ChannelSenderMode.CUSTOM -> activeCh.customSenderName.ifBlank { strings.senderModeCustom }
                    ChannelSenderMode.ADMIN_NAME -> myProfile.displayName.ifBlank { myProfile.username }
                }

                AnimatedVisibility(visible = pendingPhotoUrl.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = pendingPhotoUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.photo,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { pendingPhotoUrl = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.close)
                            }
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${strings.senderModeLabel}: $activeSenderHint",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryBlue
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    mediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = strings.photo, tint = PrimaryBlue)
                            }
                            IconButton(
                                onClick = {
                                    filePicker.launch(arrayOf("*/*"))
                                },
                                modifier = Modifier.testTag("channel_attach_file_button")
                            ) {
                                Icon(Icons.Rounded.AttachFile, contentDescription = "Dosya", tint = PrimaryBlue)
                            }
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = { Text(strings.writeMessage) },
                                maxLines = 4,
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("channel_message_input")
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                onClick = {
                                    if (inputText.isNotBlank() || pendingPhotoUrl.isNotBlank() || pendingFileUrl.isNotBlank()) {
                                        channelViewModel.sendMessage(
                                            channel = activeCh,
                                            senderProfile = myProfile,
                                            text = inputText,
                                            mediaUrl = pendingPhotoUrl.ifBlank { pendingFileUrl },
                                            mediaName = pendingFileName
                                        )
                                        inputText = ""
                                        pendingPhotoUrl = ""
                                        pendingFileUrl = ""
                                        pendingFileName = ""
                                    }
                                },
                                shape = CircleShape,
                                color = PrimaryBlue,
                                modifier = Modifier
                                    .size(46.dp)
                                    .testTag("channel_send_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = strings.send,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isRestricted) {
                                "Bu kanal @imachat tarafından kısıtlandığı için şu anda yeni paylaşım yapılamaz."
                            } else {
                                strings.channelOnlyAdminsPost
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isRestricted) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showSettingsSheet && channel != null) {
        ChannelSettingsSheet(
            channel = channel!!,
            isAdmin = isAdmin && !isRestricted,
            isOwner = isOwner,
            canDeleteChannel = canDeleteChannel,
            isJoined = isJoined,
            myProfile = myProfile,
            directoryProfiles = directoryProfiles,
            onDismiss = { showSettingsSheet = false },
            onSaveSettings = { name, desc, photo, showSug, mode, alias ->
                channelViewModel.updateChannelSettings(channel!!, name, desc, photo, showSug, mode, alias)
                showSettingsSheet = false
            },
            onAddAdmin = { profile ->
                channelViewModel.addAdmin(channel!!, profile)
            },
            onRemoveAdmin = { targetUid ->
                channelViewModel.removeAdmin(channel!!, targetUid)
            },
            onJoin = {
                channelViewModel.joinChannel(channel!!)
            },
            onLeave = {
                channelViewModel.leaveChannel(channel!!)
                showSettingsSheet = false
            },
            onDeleteChannel = {
                channelViewModel.deleteChannel(
                    channel = channel!!,
                    isOfficialImaChat = isOfficialImaChat,
                    onDeleted = {
                        showSettingsSheet = false
                        onBack()
                    }
                )
            }
        )
    }

    if (previewImageUrl != null) {
        Dialog(
            onDismissRequest = { previewImageUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { previewImageUrl = null }
            ) {
                AsyncImage(
                    model = previewImageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { previewImageUrl = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = Color.White)
                }
            }
        }
    }

    val messageToEdit = editingMessage
    val activeChForEdit = channel
    if (messageToEdit != null && activeChForEdit != null) {
        var editedText by rememberSaveable(messageToEdit.id) { mutableStateOf(messageToEdit.text) }
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            properties = imeAwareDialogProperties(),
            title = { Text("Kanal Mesajını Düzenle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImeDismissOnBackEffect()
                    OutlinedTextField(
                        value = editedText,
                        onValueChange = { editedText = it },
                        label = { Text("Mesaj metni") },
                        minLines = 2,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_channel_message_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        channelViewModel.editMessage(activeChForEdit, messageToEdit, editedText)
                        editingMessage = null
                    },
                    enabled = editedText.trim().isNotEmpty() || messageToEdit.mediaUrl.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    modifier = Modifier.testTag("save_edited_channel_message_button")
                ) {
                    Text(strings.save, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChannelMessageCard(
    message: ChannelMessage,
    channel: Channel?,
    channelName: String,
    channelPhotoUrl: String?,
    isAdmin: Boolean,
    canEdit: Boolean,
    myReactions: Set<String>,
    onToggleReaction: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenImage: (String) -> Unit
) {
    var showReactionPicker by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                ChannelAvatar(
                    channel = channel,
                    size = 32.dp,
                    overridePhotoUrl = channelPhotoUrl
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = channelName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        VerifiedAccountBadge(
                            username = if (channel?.isOfficialImaChatChannel() == true) "imachat" else null,
                            iconSize = 14.dp
                        )
                    }
                    if (message.senderDisplayLabel.isNotBlank()) {
                        Text(
                            text = message.senderDisplayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = DateFormatUtils.formatMessageTime(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (message.edited) {
                        Text(
                            text = "düzenlendi",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                        )
                    }
                }
                if (canEdit) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("edit_channel_message_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Düzenle",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (isAdmin) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("delete_channel_message_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Sil",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (message.mediaUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                val isImage = message.mediaUrl.startsWith("data:image", ignoreCase = true) ||
                    message.mediaName.lowercase().let { n ->
                        n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") ||
                            n.endsWith(".gif") || n.endsWith(".webp")
                    } || message.mediaName.isBlank()
                if (isImage && message.mediaName.isBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(message.mediaUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenImage(message.mediaUrl) }
                    )
                } else if (isImage && message.mediaUrl.startsWith("data:image")) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(message.mediaUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenImage(message.mediaUrl) }
                    )
                } else {
                    val fileContext = LocalContext.current
                    val scopeFile = rememberCoroutineScope()
                    Surface(
                        onClick = {
                            scopeFile.launch {
                                val result = withContext(Dispatchers.IO) {
                                    MediaUtils.downloadAndOpenChatFile(
                                        fileContext,
                                        message.mediaUrl,
                                        message.mediaName.ifBlank { "dosya" }
                                    )
                                }
                                result.onFailure { err ->
                                    Toast.makeText(
                                        fileContext,
                                        err.message ?: "Dosya açılamadı.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, tint = PrimaryBlue)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = message.mediaName.ifBlank { "Dosya" },
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1
                                )
                                Text(
                                    text = "İndir / Aç",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = PrimaryBlue)
                        }
                    }
                }
            }

            if (message.text.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                val msgContext = LocalContext.current
                val linked = ChatLinkUtils.buildLinkedMessageText(
                    text = message.text,
                    linkColor = PrimaryBlue,
                    clickable = true,
                    onOpenUrl = { url -> ChatLinkUtils.openUrlInBrowser(msgContext, url) }
                )
                Text(
                    text = linked,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.5.sp,
                        lineHeight = 23.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val activeCounts = remember(message.reactionCounts) {
                message.reactionCounts.entries
                    .filter { it.value > 0L }
                    .sortedByDescending { it.value }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                activeCounts.forEach { (emoji, count) ->
                    val isMine = emoji in myReactions
                    Surface(
                        onClick = { onToggleReaction(emoji) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isMine) {
                            PrimaryBlue.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        border = BorderStroke(
                            width = if (isMine) 1.5.dp else 1.dp,
                            color = if (isMine) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = emoji, fontSize = 20.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isMine) PrimaryBlue else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Surface(
                    onClick = { showReactionPicker = !showReactionPicker },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddReaction,
                            contentDescription = "Tepki ekle",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showReactionPicker) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 10.dp)
                ) {
                    CHANNEL_REACTION_EMOJIS.forEach { emoji ->
                        val selected = emoji in myReactions
                        Surface(
                            onClick = { onToggleReaction(emoji) },
                            shape = CircleShape,
                            color = if (selected) PrimaryBlue.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = if (selected) BorderStroke(1.5.dp, PrimaryBlue) else null,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 21.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelSettingsSheet(
    channel: Channel,
    isAdmin: Boolean,
    isOwner: Boolean,
    canDeleteChannel: Boolean,
    isJoined: Boolean,
    myProfile: PublicProfile?,
    directoryProfiles: List<PublicProfile>,
    onDismiss: () -> Unit,
    onSaveSettings: (
        name: String,
        description: String,
        photoUrl: String,
        showInSuggestions: Boolean,
        senderMode: ChannelSenderMode,
        customSenderName: String
    ) -> Unit,
    onAddAdmin: (PublicProfile) -> Unit,
    onRemoveAdmin: (String) -> Unit,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onDeleteChannel: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var name by rememberSaveable(channel.id) { mutableStateOf(channel.name) }
    var description by rememberSaveable(channel.id) { mutableStateOf(channel.description) }
    var photoUrl by rememberSaveable(channel.id) { mutableStateOf(channel.photoUrl) }
    var showInSuggestions by rememberSaveable(channel.id) { mutableStateOf(channel.showInSuggestions) }
    var senderMode by rememberSaveable(channel.id) {
        mutableStateOf(safeEnum(channel.senderDisplayMode, ChannelSenderMode.HIDDEN))
    }
    var customAlias by rememberSaveable(channel.id) { mutableStateOf(channel.customSenderName) }
    var adminSearch by rememberSaveable { mutableStateOf("") }
    var focusedField by remember { mutableStateOf(0) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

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
                    photoUrl = dataUrl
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
            if (isAdmin) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${channel.name} • ${strings.settingsTitle}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    VerifiedAccountBadge(
                        username = if (channel.isOfficialImaChatChannel()) "imachat" else null,
                        iconSize = 18.dp
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        ChannelAvatar(
                            channel = channel,
                            overridePhotoUrl = photoUrl,
                            size = 64.dp
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(PrimaryBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddAPhoto,
                                contentDescription = strings.photo,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 80) name = it },
                        label = { Text(strings.channelName) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { if (it.isFocused) focusedField = 0 }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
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
                )

                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                        Switch(
                            checked = showInSuggestions,
                            onCheckedChange = { showInSuggestions = it }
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
                        value = customAlias,
                        onValueChange = { if (it.length <= 60) customAlias = it },
                        label = { Text(strings.customChannelAliasLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { if (it.isFocused) focusedField = 2 }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        onSaveSettings(
                            name,
                            description,
                            photoUrl,
                            showInSuggestions,
                            senderMode,
                            if (senderMode == ChannelSenderMode.CUSTOM) {
                                customAlias.ifBlank { name.trim() }
                            } else ""
                        )
                    },
                    enabled = name.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(strings.save, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = strings.channelAdmins,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))

                val allKnownProfiles = remember(directoryProfiles, myProfile) {
                    buildList {
                        myProfile?.let { add(it) }
                        addAll(directoryProfiles)
                    }.associateBy { it.uid }
                }

                channel.adminUids.forEach { adminUid ->
                    val adminProfile = allKnownProfiles[adminUid]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            photoUrl = adminProfile?.photoUrl,
                            displayName = adminProfile?.displayName ?: "Yönetici",
                            size = 38.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = adminProfile?.displayName ?: adminUid.take(8),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                VerifiedAccountBadge(username = adminProfile?.username, iconSize = 15.dp)
                            }
                            if (!adminProfile?.username.isNullOrBlank()) {
                                Text(
                                    text = "@${adminProfile.username}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (adminUid == channel.ownerUid) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PrimaryBlue.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = strings.adminBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryBlue,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        } else {
                            TextButton(onClick = { onRemoveAdmin(adminUid) }) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonRemove,
                                    contentDescription = strings.removeAdmin,
                                    tint = ErrorRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = strings.addAdmin,
                    style = MaterialTheme.typography.labelLarge,
                    color = PrimaryBlue,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = adminSearch,
                    onValueChange = { adminSearch = it },
                    placeholder = { Text(strings.searchUsers) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) focusedField = 3 }
                )
                Spacer(modifier = Modifier.height(8.dp))

                val candidateAdmins = remember(directoryProfiles, channel.adminUids, adminSearch) {
                    val trimmedSearch = adminSearch.trim()
                    directoryProfiles
                        .filter { it.uid !in channel.adminUids }
                        .filter {
                            trimmedSearch.isEmpty() ||
                                it.displayName.contains(trimmedSearch, ignoreCase = true) ||
                                it.username.contains(trimmedSearch, ignoreCase = true)
                        }
                        .take(5)
                }
                candidateAdmins.forEach { candidate ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAddAdmin(candidate) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            photoUrl = candidate.photoUrl,
                            displayName = candidate.displayName,
                            size = 36.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(candidate.displayName, style = MaterialTheme.typography.bodyMedium)
                                VerifiedAccountBadge(username = candidate.username, iconSize = 14.dp)
                            }
                            Text(
                                text = "@${candidate.username}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Rounded.PersonAdd, contentDescription = strings.addAdmin, tint = PrimaryBlue)
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChannelAvatar(
                        channel = channel,
                        size = 56.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            VerifiedAccountBadge(
                                username = if (channel.isOfficialImaChatChannel()) "imachat" else null,
                                iconSize = 18.dp
                            )
                        }
                        Text(
                            text = "${channel.subscribersCount} ${strings.subscribersLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Turquoise
                        )
                    }
                }
                if (channel.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = channel.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PrimaryBlue.copy(alpha = 0.08f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = PrimaryBlue
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.channelPrivacyNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                if (isJoined) {
                    OutlinedButton(
                        onClick = onLeave,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.leaveChannel)
                    }
                } else {
                    Button(
                        onClick = onJoin,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.joinChannel, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (isAdmin && isJoined && !isOwner) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onLeave,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.leaveChannel)
                }
            }

            if (canDeleteChannel) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedButton(
                    onClick = { showDeleteConfirmDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("delete_channel_button")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Kanalı Sil", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Kanalı Sil", fontWeight = FontWeight.Bold, color = ErrorRed) },
            text = {
                Text(
                    "\"${channel.name}\" kanalı ve tüm gönderileri kalıcı olarak silinecektir. Bu işlem geri alınamaz.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteChannel()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    modifier = Modifier.testTag("confirm_delete_channel_button")
                ) {
                    Text("Kanalı Sil", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}
