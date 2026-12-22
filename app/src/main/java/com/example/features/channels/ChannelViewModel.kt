package com.example.features.channels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.unwrapFirestoreMessage
import com.example.core.model.Channel
import com.example.core.model.ChannelMessage
import com.example.core.model.ChannelSenderMode
import com.example.core.model.ChannelSubscription
import com.example.core.model.PublicProfile
import com.example.core.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChannelViewModel(
    private val repository: ChannelRepository,
    val currentUserId: String
) : ViewModel() {

    val subscriptions: StateFlow<List<ChannelSubscription>> = repository.observeSubscriptions(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val myChannelsState: StateFlow<UiState<List<Channel>>> = repository.observeMyChannels(currentUserId)
        .map<List<Channel>, UiState<List<Channel>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(unwrapFirestoreMessage(error, "Kanallar yüklenemedi.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val suggestedChannels: StateFlow<List<Channel>> = repository.observeSuggestedChannels()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _activeChannel = MutableStateFlow<Channel?>(null)
    val activeChannel: StateFlow<Channel?> = _activeChannel.asStateFlow()

    private val _activeMessages = MutableStateFlow<UiState<List<ChannelMessage>>>(UiState.Loading)
    val activeMessages: StateFlow<UiState<List<ChannelMessage>>> = _activeMessages.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private var channelJob: Job? = null
    private var messagesJob: Job? = null

    fun clearFeedback() {
        _feedback.value = null
    }

    fun ensureOfficialImaChatChannel(
        myProfile: PublicProfile?,
        directoryProfiles: List<PublicProfile>
    ) {
        viewModelScope.launch {
            repository.ensureOfficialImaChatChannel(currentUserId, myProfile, directoryProfiles)
        }
    }

    fun openChannel(channelId: String) {
        channelJob?.cancel()
        messagesJob?.cancel()
        if (_activeChannel.value?.id != channelId) {
            _activeChannel.value = null
        }
        _activeMessages.value = UiState.Loading

        channelJob = viewModelScope.launch {
            repository.observeChannel(channelId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                }
                .collect { ch -> _activeChannel.value = ch }
        }

        messagesJob = viewModelScope.launch {
            repository.observeChannelMessages(channelId)
                .map<List<ChannelMessage>, UiState<List<ChannelMessage>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error(unwrapFirestoreMessage(error, "Kanal mesajları yüklenemedi.")))
                }
                .collect { state -> _activeMessages.value = state }
        }
    }

    fun observeMyReactions(channelId: String, messageId: String): Flow<Set<String>> =
        repository.observeMyReactions(channelId, messageId, currentUserId)

    fun createChannel(
        name: String,
        description: String,
        photoUrl: String,
        showInSuggestions: Boolean,
        senderMode: ChannelSenderMode,
        customSenderName: String,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.createChannel(
                name = name,
                description = description,
                photoUrl = photoUrl,
                showInSuggestions = showInSuggestions,
                senderMode = senderMode,
                customSenderName = customSenderName
            ).onSuccess { id ->
                _feedback.value = "Kanal oluşturuldu."
                onCreated(id)
            }.onFailure {
                _feedback.value = unwrapFirestoreMessage(it, it.message ?: "Kanal oluşturulamadı.")
            }
        }
    }

    fun joinChannel(channel: Channel) {
        viewModelScope.launch {
            repository.joinChannel(channel)
                .onSuccess { _feedback.value = "${channel.name} takip edilmeye başlandı." }
                .onFailure { _feedback.value = unwrapFirestoreMessage(it, "Kanala katılınamadı.") }
        }
    }

    fun leaveChannel(channel: Channel) {
        viewModelScope.launch {
            repository.leaveChannel(channel.id)
                .onSuccess { _feedback.value = "${channel.name} kanalından ayrıldınız." }
                .onFailure { _feedback.value = unwrapFirestoreMessage(it, "Kanaldan ayrılınamadı.") }
        }
    }

    fun updateChannelSettings(
        channel: Channel,
        name: String,
        description: String,
        photoUrl: String,
        showInSuggestions: Boolean,
        senderMode: ChannelSenderMode,
        customSenderName: String
    ) {
        viewModelScope.launch {
            repository.updateChannelSettings(
                channel = channel,
                name = name,
                description = description,
                photoUrl = photoUrl,
                showInSuggestions = showInSuggestions,
                senderMode = senderMode,
                customSenderName = customSenderName
            ).onSuccess {
                _feedback.value = "Kanal ayarları güncellendi."
            }.onFailure {
                _feedback.value = unwrapFirestoreMessage(it, it.message ?: "Ayarlar güncellenemedi.")
            }
        }
    }

    fun addAdmin(channel: Channel, profile: PublicProfile) {
        viewModelScope.launch {
            repository.addChannelAdmin(channel, profile.uid)
                .onSuccess { _feedback.value = "${profile.displayName} kanal yöneticisi yapıldı." }
                .onFailure { _feedback.value = unwrapFirestoreMessage(it, "Yönetici eklenemedi.") }
        }
    }

    fun removeAdmin(channel: Channel, targetUid: String) {
        viewModelScope.launch {
            repository.removeChannelAdmin(channel, targetUid)
                .onSuccess { _feedback.value = "Yönetici yetkisi kaldırıldı." }
                .onFailure { _feedback.value = unwrapFirestoreMessage(it, it.message ?: "Yönetici kaldırılamadı.") }
        }
    }

    fun sendMessage(
        channel: Channel,
        senderProfile: PublicProfile,
        text: String,
        mediaUrl: String = "",
        mediaName: String = ""
    ) {
        viewModelScope.launch {
            repository.sendChannelMessage(channel, senderProfile, text, mediaUrl, mediaName)
                .onFailure { _feedback.value = unwrapFirestoreMessage(it, it.message ?: "Mesaj gönderilemedi.") }
        }
    }

    fun editMessage(channel: Channel, message: ChannelMessage, newText: String) {
        viewModelScope.launch {
            repository.editChannelMessage(channel, message, newText)
                .onSuccess { _feedback.value = "Paylaşım güncellendi." }
                .onFailure { _feedback.value = unwrapFirestoreMessage(it, it.message ?: "Paylaşım düzenlenemedi.") }
        }
    }

    fun deleteMessage(channelId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteChannelMessage(channelId, messageId)
                .onSuccess { _feedback.value = "Gönderi silindi." }
                .onFailure { _feedback.value = unwrapFirestoreMessage(it, "Gönderi silinemedi.") }
        }
    }

    fun deleteChannel(
        channel: Channel,
        isOfficialImaChat: Boolean = false,
        onDeleted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.deleteChannel(channel, isOfficialImaChat)
                .onSuccess {
                    if (_activeChannel.value?.id == channel.id) {
                        _activeChannel.value = null
                    }
                    _feedback.value = "${channel.name} kanalı kalıcı olarak silindi."
                    onDeleted()
                }
                .onFailure {
                    _feedback.value = unwrapFirestoreMessage(it, it.message ?: "Kanal silinemedi.")
                }
        }
    }

    fun toggleReaction(channelId: String, messageId: String, emoji: String) {
        viewModelScope.launch {
            repository.toggleChannelReaction(channelId, messageId, emoji)
                .onFailure { _feedback.value = unwrapFirestoreMessage(it, "Tepki güncellenemedi.") }
        }
    }
}
