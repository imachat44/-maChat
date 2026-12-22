package com.example.features.chat

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.unwrapFirestoreMessage
import com.example.core.model.ChatMessage
import com.example.core.model.ChatRoom
import com.example.core.model.GroupInvite
import com.example.core.model.MessageType
import com.example.core.model.ProfilePost
import com.example.core.model.PublicProfile
import com.example.core.model.StatusStory
import com.example.core.model.UiState
import com.example.core.model.safeEnum
import com.example.core.util.LocationHelper
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Date

fun resolveForwardedFromLabel(original: ChatMessage): String =
    original.forwardedFrom.trim()
        .ifBlank { original.senderName.trim() }
        .ifBlank { "Kullanıcı" }
        .take(60)

class ChatViewModel(
    private val chatRepository: ChatRepository,
    val currentUserId: String
) : ViewModel() {

    val chatsState: StateFlow<UiState<List<ChatRoom>>> = chatRepository.observeChats(currentUserId)
        .map<List<ChatRoom>, UiState<List<ChatRoom>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(unwrapFirestoreMessage(error, "Sohbetler yüklenemedi.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _actionFeedback = MutableStateFlow<String?>(null)
    val actionFeedback: StateFlow<String?> = _actionFeedback.asStateFlow()

    private val _activeMessages = MutableStateFlow<UiState<List<ChatMessage>>>(UiState.Loading)
    val activeMessages: StateFlow<UiState<List<ChatMessage>>> = _activeMessages.asStateFlow()

    private val _activeChatRoom = MutableStateFlow<ChatRoom?>(null)
    val activeChatRoom: StateFlow<ChatRoom?> = _activeChatRoom.asStateFlow()

    private var messagesJob: Job? = null
    private var roomJob: Job? = null
    private var typingDebounceJob: Job? = null
    private val liveLocationJobs = mutableMapOf<String, Job>()

    fun clearFeedback() {
        _actionFeedback.value = null
    }

    fun openChat(chatId: String) {
        messagesJob?.cancel()
        roomJob?.cancel()
        if (_activeChatRoom.value?.id != chatId) {
            _activeChatRoom.value = null
        }
        _activeMessages.value = UiState.Loading

        roomJob = viewModelScope.launch {
            chatRepository.observeChatRoom(chatId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                }
                .collect { room -> _activeChatRoom.value = room }
        }

        messagesJob = viewModelScope.launch {
            chatRepository.observeMessages(chatId, currentUserId)
                .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error(unwrapFirestoreMessage(error, "Mesajlar yüklenemedi.")))
                }
                .collect { state -> _activeMessages.value = state }
        }
    }

    fun startDirectChat(
        currentProfile: PublicProfile,
        otherProfile: PublicProfile,
        onReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = chatRepository.getOrCreateDirectChat(currentProfile, otherProfile)
            result.onSuccess { chatId -> onReady(chatId) }
                .onFailure { _actionFeedback.value = unwrapFirestoreMessage(it, "Sohbet başlatılamadı.") }
        }
    }

    fun startSelfChat(
        currentProfile: PublicProfile,
        defaultTitle: String = "Siz",
        onReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = chatRepository.getOrCreateSelfChat(currentProfile, defaultTitle)
            result.onSuccess { chatId -> onReady(chatId) }
                .onFailure { _actionFeedback.value = unwrapFirestoreMessage(it, "Sohbet başlatılamadı.") }
        }
    }

    fun updateSelfChatProfile(
        currentProfile: PublicProfile,
        title: String,
        photoUrl: String,
        defaultTitle: String = "Siz"
    ) {
        viewModelScope.launch {
            chatRepository.updateSelfChatProfile(currentProfile, title, photoUrl, defaultTitle)
                .onSuccess { _actionFeedback.value = "Sohbet görünümü güncellendi." }
                .onFailure { _actionFeedback.value = unwrapFirestoreMessage(it, "Güncellenemedi.") }
        }
    }

    fun createGroupChat(
        currentProfile: PublicProfile,
        groupName: String,
        groupDescription: String,
        groupPhotoUrl: String,
        members: List<PublicProfile>,
        onReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = chatRepository.createGroupChat(
                currentProfile = currentProfile,
                groupName = groupName,
                groupDescription = groupDescription,
                groupPhotoUrl = groupPhotoUrl,
                members = members
            )
            result.onSuccess { chatId -> onReady(chatId) }
                .onFailure { _actionFeedback.value = it.message ?: "Grup oluşturulamadı." }
        }
    }

    fun sendTextMessage(
        chatRoom: ChatRoom,
        sender: PublicProfile,
        text: String,
        replyTo: ChatMessage? = null
    ) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val result = chatRepository.sendMessage(
                chatRoom = chatRoom,
                senderProfile = sender,
                text = text,
                messageType = MessageType.TEXT,
                replyTo = replyTo
            )
            result.onFailure { _actionFeedback.value = "Mesaj gönderilemedi." }
        }
    }

    fun sendMediaOrFileMessage(
        chatRoom: ChatRoom,
        sender: PublicProfile,
        type: MessageType,
        caption: String,
        mediaUrl: String,
        mediaName: String? = null,
        durationSec: Long? = null
    ) {
        viewModelScope.launch {
            val result = chatRepository.sendMessage(
                chatRoom = chatRoom,
                senderProfile = sender,
                text = caption,
                messageType = type,
                mediaUrl = mediaUrl,
                mediaName = mediaName,
                mediaDurationSec = durationSec
            )
            result.onFailure { _actionFeedback.value = "Medya gönderilemedi." }
        }
    }

    fun sendPollMessage(
        chatRoom: ChatRoom,
        sender: PublicProfile,
        question: String,
        options: List<String>,
        allowMultiple: Boolean = false,
        durationMinutes: Int? = null,
        replyTo: ChatMessage? = null
    ) {
        val cleanQuestion = question.trim()
        val cleanOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanQuestion.isEmpty() || cleanOptions.size < 2) {
            _actionFeedback.value = "Anket sorusu ve en az 2 farklı seçenek girmelisiniz."
            return
        }
        viewModelScope.launch {
            val expiresAt = durationMinutes?.takeIf { it > 0 }?.let { mins ->
                Timestamp(Date(System.currentTimeMillis() + mins * 60_000L))
            }
            val result = chatRepository.sendMessage(
                chatRoom = chatRoom,
                senderProfile = sender,
                text = cleanQuestion,
                messageType = MessageType.POLL,
                pollQuestion = cleanQuestion,
                pollOptions = cleanOptions,
                pollAllowMultiple = allowMultiple,
                pollExpiresAt = expiresAt,
                replyTo = replyTo
            )
            result.onFailure { _actionFeedback.value = unwrapFirestoreMessage(it, "Anket gönderilemedi.") }
        }
    }

    fun sendStatusShareMessage(
        chatRoom: ChatRoom,
        sender: PublicProfile,
        story: StatusStory,
        note: String = "",
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = chatRepository.sendMessage(
                chatRoom = chatRoom,
                senderProfile = sender,
                text = note.trim(),
                messageType = MessageType.STATUS_SHARE,
                sharedStatus = story
            )
            result.onSuccess {
                _actionFeedback.value = "Durum sohbette paylaşıldı."
                onResult(true)
            }.onFailure {
                _actionFeedback.value = unwrapFirestoreMessage(it, "Durum paylaşılamadı.")
                onResult(false)
            }
        }
    }

    fun sendStatusShareToUser(
        sender: PublicProfile,
        targetProfile: PublicProfile,
        story: StatusStory,
        note: String = "",
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = chatRepository.sendStatusShareToUser(
                senderProfile = sender,
                targetProfile = targetProfile,
                story = story,
                note = note
            )
            result.onSuccess {
                _actionFeedback.value = "Durum @${targetProfile.username} ile paylaşıldı."
                onResult(true)
            }.onFailure {
                _actionFeedback.value = unwrapFirestoreMessage(it, "Durum paylaşılamadı.")
                onResult(false)
            }
        }
    }

    fun sendPostShareMessage(
        chatRoom: ChatRoom,
        sender: PublicProfile,
        post: ProfilePost,
        note: String = "",
        onResult: (Boolean) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = chatRepository.sendMessage(
                chatRoom = chatRoom,
                senderProfile = sender,
                text = note.trim(),
                messageType = MessageType.POST_SHARE,
                sharedPost = post
            )
            result.onSuccess {
                _actionFeedback.value = "Gönderi sohbette paylaşıldı."
                onResult(true)
            }.onFailure {
                val msg = unwrapFirestoreMessage(it, "Gönderi paylaşılamadı.")
                _actionFeedback.value = msg
                onError(msg)
                onResult(false)
            }
        }
    }

    fun sendPostShareToUser(
        sender: PublicProfile,
        targetProfile: PublicProfile,
        post: ProfilePost,
        note: String = "",
        onResult: (Boolean) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = chatRepository.sendPostShareToUser(
                senderProfile = sender,
                targetProfile = targetProfile,
                post = post,
                note = note
            )
            result.onSuccess {
                val label = targetProfile.username.ifBlank { targetProfile.displayName }.ifBlank { "kullanıcı" }
                _actionFeedback.value = "Gönderi @$label ile paylaşıldı."
                onResult(true)
            }.onFailure {
                val msg = unwrapFirestoreMessage(it, "Gönderi paylaşılamadı.")
                _actionFeedback.value = msg
                onError(msg)
                onResult(false)
            }
        }
    }

    fun sendProfileShareMessage(
        chatRoom: ChatRoom,
        sender: PublicProfile,
        profile: PublicProfile,
        note: String = "",
        onResult: (Boolean) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = chatRepository.sendMessage(
                chatRoom = chatRoom,
                senderProfile = sender,
                text = note.trim(),
                messageType = MessageType.PROFILE_SHARE,
                sharedProfile = profile
            )
            result.onSuccess {
                _actionFeedback.value = "Profil sohbette paylaşıldı."
                onResult(true)
            }.onFailure {
                val msg = unwrapFirestoreMessage(it, "Profil paylaşılamadı.")
                _actionFeedback.value = msg
                onError(msg)
                onResult(false)
            }
        }
    }

    fun sendProfileShareToUser(
        sender: PublicProfile,
        targetProfile: PublicProfile,
        profile: PublicProfile,
        note: String = "",
        onResult: (Boolean) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = chatRepository.sendProfileShareToUser(
                senderProfile = sender,
                targetProfile = targetProfile,
                sharedProfile = profile,
                note = note
            )
            result.onSuccess {
                val label = targetProfile.username.ifBlank { targetProfile.displayName }.ifBlank { "kullanıcı" }
                _actionFeedback.value = "Profil @$label ile paylaşıldı."
                onResult(true)
            }.onFailure {
                val msg = unwrapFirestoreMessage(it, "Profil paylaşılamadı.")
                _actionFeedback.value = msg
                onError(msg)
                onResult(false)
            }
        }
    }

    fun sendStatusReplyMessage(
        sender: PublicProfile,
        story: StatusStory,
        replyText: String,
        authorProfile: PublicProfile? = null
    ) {
        if (replyText.isBlank() || story.authorUid == sender.uid) return
        viewModelScope.launch {
            chatRepository.sendStatusReplyToAuthor(
                senderProfile = sender,
                story = story,
                replyText = replyText,
                authorProfile = authorProfile
            )
        }
    }

    fun forwardMessage(targetRoom: ChatRoom, sender: PublicProfile, original: ChatMessage) {
        forwardMessagesToChat(targetRoom, sender, listOf(original))
    }

    fun forwardMessagesToChat(
        targetRoom: ChatRoom,
        sender: PublicProfile,
        originals: List<ChatMessage>,
        onResult: (Boolean) -> Unit = {}
    ) {
        val validOriginals = originals.filter { !it.deletedForEveryone }
        if (validOriginals.isEmpty()) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            var allSucceeded = true
            var firstFailure: Throwable? = null
            for (original in validOriginals) {
                val resolvedType = safeEnum(original.messageType, MessageType.TEXT)
                val embeddedStatus = if (resolvedType == MessageType.STATUS_SHARE || resolvedType == MessageType.STATUS_REPLY) {
                    StatusStory(
                        id = original.sharedStatusId,
                        authorDisplayName = original.sharedStatusAuthorName,
                        authorUsername = original.sharedStatusAuthorUsername,
                        statusType = original.sharedStatusType,
                        textContent = original.sharedStatusText,
                        mediaUrl = original.sharedStatusMediaUrl,
                        backgroundColorHex = original.sharedStatusBgHex,
                        textColorHex = original.sharedStatusTextColorHex,
                        pollQuestion = original.sharedStatusPollQuestion,
                        musicTitle = original.sharedStatusMusicTitle,
                        allowShare = true
                    )
                } else null
                val embeddedPost = if (resolvedType == MessageType.POST_SHARE) {
                    ProfilePost(
                        id = original.sharedPostId,
                        authorUid = original.sharedPostAuthorUid,
                        authorDisplayName = original.sharedPostAuthorName,
                        authorUsername = original.sharedPostAuthorUsername,
                        title = original.sharedPostTitle,
                        description = original.sharedPostDescription,
                        imageUrls = original.sharedPostImageUrl.takeIf { it.isNotBlank() }?.let { listOf(it) } ?: emptyList(),
                        allowShare = true
                    )
                } else null
                val embeddedProfile = if (resolvedType == MessageType.PROFILE_SHARE) {
                    PublicProfile(
                        uid = original.sharedProfileUid,
                        username = original.sharedProfileUsername,
                        usernameLower = original.sharedProfileUsername.lowercase(),
                        displayName = original.sharedProfileDisplayName,
                        photoUrl = original.sharedProfilePhotoUrl,
                        bio = original.sharedProfileBio
                    )
                } else null
                val result = chatRepository.sendMessage(
                    chatRoom = targetRoom,
                    senderProfile = sender,
                    text = original.text,
                    messageType = resolvedType,
                    mediaUrl = original.mediaUrl.takeIf { it.isNotBlank() },
                    mediaName = original.mediaName.takeIf { it.isNotBlank() },
                    mediaDurationSec = original.mediaDurationSec.takeIf { it > 0L },
                    pollQuestion = original.pollQuestion.takeIf { it.isNotBlank() },
                    pollOptions = original.pollOptions.takeIf { it.isNotEmpty() },
                    pollAllowMultiple = if (resolvedType == MessageType.POLL) original.pollAllowMultiple else null,
                    locationLat = original.locationLat,
                    locationLng = original.locationLng,
                    locationTitle = original.locationTitle.takeIf { it.isNotBlank() },
                    locationAddress = original.locationAddress.takeIf { it.isNotBlank() },
                    locationLive = if (resolvedType == MessageType.LOCATION) false else null,
                    locationActive = if (resolvedType == MessageType.LOCATION) true else null,
                    forwardedFrom = resolveForwardedFromLabel(original),
                    sharedStatus = embeddedStatus,
                    sharedPost = embeddedPost,
                    sharedProfile = embeddedProfile
                )
                result.onFailure {
                    allSucceeded = false
                    if (firstFailure == null) firstFailure = it
                }
            }
            if (allSucceeded) {
                _actionFeedback.value = if (validOriginals.size == 1) "Mesaj iletildi." else "${validOriginals.size} mesaj iletildi."
            } else {
                _actionFeedback.value = firstFailure?.let { unwrapFirestoreMessage(it, "Mesaj iletilemedi.") } ?: "Mesaj iletilemedi."
            }
            onResult(allSucceeded)
        }
    }

    fun forwardMessagesToUser(
        sender: PublicProfile,
        targetProfile: PublicProfile,
        originals: List<ChatMessage>,
        onResult: (Boolean) -> Unit = {}
    ) {
        val validOriginals = originals.filter { !it.deletedForEveryone }
        if (validOriginals.isEmpty()) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            var allSucceeded = true
            var firstFailure: Throwable? = null
            for (original in validOriginals) {
                val result = chatRepository.sendForwardedMessageToUser(
                    senderProfile = sender,
                    targetProfile = targetProfile,
                    original = original,
                    forwardedFromLabel = resolveForwardedFromLabel(original)
                )
                result.onFailure {
                    allSucceeded = false
                    if (firstFailure == null) firstFailure = it
                }
            }
            if (allSucceeded) {
                val targetLabel = targetProfile.username.ifBlank { targetProfile.displayName }.ifBlank { "kullanıcı" }
                _actionFeedback.value = if (validOriginals.size == 1) {
                    "Mesaj @$targetLabel kullanıcısına iletildi."
                } else {
                    "${validOriginals.size} mesaj @$targetLabel kullanıcısına iletildi."
                }
            } else {
                _actionFeedback.value = firstFailure?.let { unwrapFirestoreMessage(it, "Mesaj iletilemedi.") } ?: "Mesaj iletilemedi."
            }
            onResult(allSucceeded)
        }
    }

    fun sendLocationMessage(
        context: Context,
        chatRoom: ChatRoom,
        sender: PublicProfile,
        latitude: Double,
        longitude: Double,
        title: String,
        address: String,
        isLive: Boolean,
        durationMinutes: Int?,
        replyTo: ChatMessage? = null
    ) {
        viewModelScope.launch {
            val expiresAt = durationMinutes?.takeIf { it > 0 }?.let { mins ->
                Timestamp(Date(System.currentTimeMillis() + mins * 60_000L))
            }
            val result = chatRepository.sendMessage(
                chatRoom = chatRoom,
                senderProfile = sender,
                text = title.ifBlank { if (isLive) "Canlı Konum" else "Konum" },
                messageType = MessageType.LOCATION,
                locationLat = latitude,
                locationLng = longitude,
                locationTitle = title.ifBlank { if (isLive) "Canlı Konum" else "Konum" },
                locationAddress = address,
                locationLive = isLive,
                locationActive = true,
                locationExpiresAt = expiresAt,
                replyTo = replyTo
            )
            result.onSuccess { msgId ->
                if (isLive) {
                    startLiveLocationStream(
                        appContext = context.applicationContext,
                        chatId = chatRoom.id,
                        messageId = msgId,
                        expiresAtMs = expiresAt?.toDate()?.time
                    )
                }
            }.onFailure {
                _actionFeedback.value = unwrapFirestoreMessage(it, "Konum paylaşılamadı.")
            }
        }
    }

    private fun startLiveLocationStream(
        appContext: Context,
        chatId: String,
        messageId: String,
        expiresAtMs: Long?
    ) {
        liveLocationJobs[messageId]?.cancel()
        liveLocationJobs[messageId] = viewModelScope.launch {
            if (expiresAtMs != null) {
                launch {
                    val remaining = (expiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
                    delay(remaining)
                    chatRepository.stopLiveLocation(chatId, messageId)
                    liveLocationJobs.remove(messageId)?.cancel()
                }
            }
            LocationHelper.observeLiveLocation(appContext).collect { (lat, lng) ->
                if (expiresAtMs != null && System.currentTimeMillis() >= expiresAtMs) {
                    chatRepository.stopLiveLocation(chatId, messageId)
                    liveLocationJobs.remove(messageId)?.cancel()
                    return@collect
                }
                val pair = LocationHelper.reverseGeocode(appContext, lat, lng)
                chatRepository.updateLiveLocation(chatId, messageId, lat, lng, pair.second)
            }
        }
    }

    fun stopLiveLocation(chatId: String, messageId: String) {
        liveLocationJobs.remove(messageId)?.cancel()
        viewModelScope.launch {
            chatRepository.stopLiveLocation(chatId, messageId)
                .onSuccess { _actionFeedback.value = "Canlı konum paylaşımı durduruldu." }
                .onFailure { _actionFeedback.value = unwrapFirestoreMessage(it, "Konum durdurulamadı.") }
        }
    }

    fun editMessage(chatId: String, messageId: String, newText: String) {
        viewModelScope.launch {
            chatRepository.editMessage(chatId, messageId, newText)
                .onFailure { _actionFeedback.value = it.message ?: "Düzenlenemedi." }
        }
    }

    fun deleteForEveryone(chatId: String, messageId: String) {
        viewModelScope.launch {
            chatRepository.deleteMessageForEveryone(chatId, messageId)
                .onFailure { _actionFeedback.value = "Mesaj silinemedi." }
        }
    }

    fun deleteForMe(chatId: String, messageId: String) {
        viewModelScope.launch {
            chatRepository.deleteMessageForMe(chatId, messageId)
                .onFailure { _actionFeedback.value = "Mesaj gizlenemedi." }
        }
    }

    fun deleteMessagesForMe(chatId: String, messageIds: List<String>) {
        viewModelScope.launch {
            chatRepository.deleteMessagesForMe(chatId, messageIds)
                .onSuccess { _actionFeedback.value = "${messageIds.size} mesaj silindi." }
                .onFailure { _actionFeedback.value = unwrapFirestoreMessage(it, "Mesajlar silinemedi.") }
        }
    }

    fun deleteMessagesForEveryone(chatId: String, messageIds: List<String>) {
        viewModelScope.launch {
            chatRepository.deleteMessagesForEveryone(chatId, messageIds)
                .onSuccess { _actionFeedback.value = "${messageIds.size} mesaj herkes için silindi." }
                .onFailure { _actionFeedback.value = unwrapFirestoreMessage(it, "Mesajlar silinemedi.") }
        }
    }

    fun toggleStarMessage(chatId: String, message: ChatMessage) {
        viewModelScope.launch {
            val wasStarred = currentUserId in message.starredByUids
            chatRepository.toggleStarMessage(chatId, message)
                .onSuccess {
                    _actionFeedback.value = if (wasStarred) "Yıldız kaldırıldı." else "Mesaj yıldızlandı."
                }
                .onFailure { _actionFeedback.value = unwrapFirestoreMessage(it, "Yıldızlama başarısız.") }
        }
    }

    fun setMessagesStarred(chatId: String, messageIds: List<String>, starred: Boolean) {
        viewModelScope.launch {
            chatRepository.setMessagesStarred(chatId, messageIds, starred)
                .onSuccess {
                    _actionFeedback.value = if (starred) {
                        "${messageIds.size} mesaj yıldızlandı."
                    } else {
                        "${messageIds.size} mesajdan yıldız kaldırıldı."
                    }
                }
                .onFailure { _actionFeedback.value = unwrapFirestoreMessage(it, "İşlem başarısız.") }
        }
    }

    override fun onCleared() {
        super.onCleared()
        liveLocationJobs.values.forEach { it.cancel() }
        liveLocationJobs.clear()
    }

    fun toggleReaction(chatId: String, message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            chatRepository.toggleReaction(chatId, message, emoji)
                .onFailure { _actionFeedback.value = unwrapFirestoreMessage(it, "Tepki eklenemedi.") }
        }
    }

    fun votePoll(chatId: String, message: ChatMessage, optionIndex: Int) {
        viewModelScope.launch {
            chatRepository.votePoll(chatId, message, optionIndex)
                .onFailure { _actionFeedback.value = it.message ?: "Oy kullanılamadı." }
        }
    }

    fun markRead(chatRoom: ChatRoom, messages: List<ChatMessage>, readReceiptsEnabled: Boolean) {
        viewModelScope.launch {
            chatRepository.markChatRead(chatRoom, messages, readReceiptsEnabled)
        }
    }

    fun onTypingChanged(chatId: String, typing: Boolean) {
        typingDebounceJob?.cancel()
        viewModelScope.launch {
            chatRepository.setTyping(chatId, typing)
        }
        if (typing) {
            typingDebounceJob = viewModelScope.launch {
                delay(3000)
                chatRepository.setTyping(chatId, false)
            }
        }
    }

    fun togglePin(chatRoom: ChatRoom) = viewModelScope.launch { chatRepository.togglePinChat(chatRoom) }
    fun toggleArchive(chatRoom: ChatRoom) = viewModelScope.launch { chatRepository.toggleArchiveChat(chatRoom) }
    fun toggleMute(chatRoom: ChatRoom) = viewModelScope.launch { chatRepository.toggleMuteChat(chatRoom) }
    fun hideChat(chatId: String) = viewModelScope.launch { chatRepository.hideChat(chatId) }

    fun addGroupMember(chatRoom: ChatRoom, profile: PublicProfile) {
        viewModelScope.launch {
            chatRepository.addGroupMember(chatRoom, profile)
                .onSuccess { _actionFeedback.value = "${profile.displayName} gruba eklendi." }
                .onFailure { _actionFeedback.value = "Üye eklenemedi." }
        }
    }

    fun removeGroupMember(chatRoom: ChatRoom, targetUid: String) {
        viewModelScope.launch {
            chatRepository.removeGroupMember(chatRoom, targetUid)
                .onSuccess { _actionFeedback.value = "Üye gruptan atıldı." }
                .onFailure { _actionFeedback.value = unwrapFirestoreMessage(it, "Üye gruptan çıkarılamadı.") }
        }
    }

    fun leaveGroup(
        chatRoom: ChatRoom,
        deleteMessagesForMe: Boolean = false,
        onLeft: () -> Unit = {}
    ) {
        viewModelScope.launch {
            chatRepository.leaveGroup(chatRoom, deleteMessagesForMe)
                .onSuccess {
                    _actionFeedback.value = if (deleteMessagesForMe) {
                        "Gruptan ayrıldınız ve tüm mesajlarınız silindi."
                    } else {
                        "Gruptan ayrıldınız. Eski mesajları salt okunur görüntüleyebilirsiniz."
                    }
                    onLeft()
                }
                .onFailure {
                    _actionFeedback.value = unwrapFirestoreMessage(it, "Gruptan ayrılınamadı.")
                }
        }
    }

    fun removeLeftGroupFromList(chatRoom: ChatRoom, onRemoved: () -> Unit = {}) {
        viewModelScope.launch {
            chatRepository.removeLeftGroupFromList(chatRoom)
                .onSuccess {
                    _actionFeedback.value = "Grup sohbet listenizden kaldırıldı."
                    onRemoved()
                }
                .onFailure {
                    _actionFeedback.value = unwrapFirestoreMessage(it, "Grup kaldırılamadı.")
                }
        }
    }

    fun ensureGroupInviteLink(
        chatRoom: ChatRoom,
        onReady: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            chatRepository.ensureGroupInviteLink(chatRoom)
                .onSuccess { code ->
                    onReady(code)
                }
                .onFailure {
                    val msg = unwrapFirestoreMessage(it, "Davet bağlantısı oluşturulamadı.")
                    _actionFeedback.value = msg
                    onError(msg)
                }
        }
    }

    fun regenerateGroupInviteLink(
        chatRoom: ChatRoom,
        onReady: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            chatRepository.regenerateGroupInviteLink(chatRoom)
                .onSuccess { code ->
                    _actionFeedback.value = "Yeni davet bağlantısı oluşturuldu."
                    onReady(code)
                }
                .onFailure {
                    val msg = unwrapFirestoreMessage(it, "Davet bağlantısı yenilenemedi.")
                    _actionFeedback.value = msg
                    onError(msg)
                }
        }
    }

    fun revokeGroupInviteLink(
        chatRoom: ChatRoom,
        onDone: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            chatRepository.revokeGroupInviteLink(chatRoom)
                .onSuccess {
                    _actionFeedback.value = "Grup davet bağlantısı iptal edildi."
                    onDone()
                }
                .onFailure {
                    val msg = unwrapFirestoreMessage(it, "Davet bağlantısı iptal edilemedi.")
                    _actionFeedback.value = msg
                    onError(msg)
                }
        }
    }

    fun lookupGroupInvite(
        rawInput: String,
        onFound: (GroupInvite) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            chatRepository.lookupGroupInvite(rawInput)
                .onSuccess(onFound)
                .onFailure {
                    onError(unwrapFirestoreMessage(it, "Davet bağlantısı doğrulanamadı."))
                }
        }
    }

    fun joinGroupByInvite(
        inviteCode: String,
        currentProfile: PublicProfile,
        onJoined: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            chatRepository.joinGroupByInvite(inviteCode, currentProfile)
                .onSuccess { chatId ->
                    _actionFeedback.value = "Gruba katıldınız."
                    onJoined(chatId)
                }
                .onFailure {
                    val msg = unwrapFirestoreMessage(it, "Gruba katılınamadı.")
                    _actionFeedback.value = msg
                    onError(msg)
                }
        }
    }

    fun updateGroupDetails(
        chatRoom: ChatRoom,
        groupName: String,
        groupDescription: String,
        groupPhotoUrl: String
    ) {
        viewModelScope.launch {
            chatRepository.updateGroupDetails(chatRoom, groupName, groupDescription, groupPhotoUrl)
                .onSuccess { _actionFeedback.value = "Grup bilgileri güncellendi." }
                .onFailure { _actionFeedback.value = it.message ?: "Grup bilgileri güncellenemedi." }
        }
    }

    fun setOnlyAdminsCanMessage(chatRoom: ChatRoom, onlyAdmins: Boolean) {
        viewModelScope.launch {
            chatRepository.setOnlyAdminsCanMessage(chatRoom, onlyAdmins)
                .onSuccess {
                    _actionFeedback.value = if (onlyAdmins) {
                        "Yalnızca yöneticiler mesaj gönderebilir."
                    } else {
                        "Herkes mesaj gönderebilir."
                    }
                }
                .onFailure { _actionFeedback.value = it.message ?: "Grup mesaj ayarı güncellenemedi." }
        }
    }

    fun setOnlyAdminsCanCall(chatRoom: ChatRoom, onlyAdmins: Boolean) {
        viewModelScope.launch {
            chatRepository.setOnlyAdminsCanCall(chatRoom, onlyAdmins)
                .onSuccess {
                    _actionFeedback.value = if (onlyAdmins) {
                        "Yalnızca yöneticiler grup araması başlatabilir."
                    } else {
                        "Herkes grup araması başlatabilir."
                    }
                }
                .onFailure { _actionFeedback.value = it.message ?: "Grup arama ayarı güncellenemedi." }
        }
    }

    fun transferGroupAdmin(chatRoom: ChatRoom, newAdminUid: String, newAdminName: String) {
        viewModelScope.launch {
            chatRepository.transferGroupAdmin(chatRoom, newAdminUid)
                .onSuccess { _actionFeedback.value = "Yöneticilik tamamen $newAdminName kullanıcısına devredildi." }
                .onFailure { _actionFeedback.value = it.message ?: "Yöneticilik devredilemedi." }
        }
    }
}
