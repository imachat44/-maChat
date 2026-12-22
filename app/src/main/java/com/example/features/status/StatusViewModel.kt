package com.example.features.status

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.unwrapFirestoreMessage
import com.example.core.model.PublicProfile
import com.example.core.model.StatusComment
import com.example.core.model.StatusLike
import com.example.core.model.StatusMusicTrack
import com.example.core.model.StatusOverlayItem
import com.example.core.model.StatusPrivacy
import com.example.core.model.StatusQuestionResponse
import com.example.core.model.StatusStory
import com.example.core.model.StatusType
import com.example.core.model.StatusView
import com.example.core.model.TextAlignOption
import com.example.core.model.TextPositionOption
import com.example.core.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class StatusAuthorGroup(
    val authorUid: String,
    val authorUsername: String,
    val authorDisplayName: String,
    val authorPhotoUrl: String,
    val stories: List<StatusStory>,
    val viewedCount: Int,
    val unseenCount: Int,
    val hasUnseen: Boolean,
    val firstUnseenIndex: Int,
    val latestCreatedAtMs: Long,
    val isOwn: Boolean
)

fun canUserViewStatus(
    story: StatusStory,
    authorProfile: PublicProfile?,
    currentUid: String,
    myFollowingUids: Set<String>,
    blockedUids: Set<String> = emptySet()
): Boolean {
    if (currentUid.isBlank()) return false
    if (story.authorUid == currentUid) return true
    if (story.authorUid in blockedUids) return false

    val isFollowingAuthor = story.authorUid in myFollowingUids
    // Gizli hesap: takip onayı olmayan kişiler durumları görüntüleyemez.
    if (authorProfile?.privateAccount == true && !isFollowingAuthor) {
        return false
    }

    return when (story.privacy) {
        com.example.core.model.StatusPrivacy.FOLLOWERS.name -> isFollowingAuthor
        com.example.core.model.StatusPrivacy.CLOSE_FRIENDS.name -> currentUid in story.audienceUids
        com.example.core.model.StatusPrivacy.PUBLIC.name -> true
        else -> story.visibilityPublic || currentUid in story.audienceUids
    }
}

fun buildFeedAuthorStatusGroups(
    stories: List<StatusStory>,
    currentUid: String,
    myFollowingUids: Set<String>,
    profileByUid: Map<String, PublicProfile>,
    blockedUids: Set<String>,
    viewedIds: Set<String>
): List<StatusAuthorGroup> {
    val visibleFeedStories = stories.filter { story ->
        val isOwn = story.authorUid == currentUid
        val isFollowed = story.authorUid in myFollowingUids
        (isOwn || isFollowed) && canUserViewStatus(
            story = story,
            authorProfile = profileByUid[story.authorUid],
            currentUid = currentUid,
            myFollowingUids = myFollowingUids,
            blockedUids = blockedUids
        )
    }
    return buildAuthorStatusGroups(visibleFeedStories, currentUid, viewedIds)
}

fun buildAuthorStatusGroupForUser(
    stories: List<StatusStory>,
    targetUid: String,
    authorProfile: PublicProfile?,
    currentUid: String,
    myFollowingUids: Set<String>,
    blockedUids: Set<String>,
    viewedIds: Set<String>
): StatusAuthorGroup? {
    val visibleStories = stories.filter { story ->
        story.authorUid == targetUid && canUserViewStatus(
            story = story,
            authorProfile = authorProfile,
            currentUid = currentUid,
            myFollowingUids = myFollowingUids,
            blockedUids = blockedUids
        )
    }
    return buildAuthorStatusGroups(visibleStories, currentUid, viewedIds).firstOrNull()
}

fun buildAuthorStatusGroups(
    stories: List<StatusStory>,
    currentUid: String,
    viewedIds: Set<String>
): List<StatusAuthorGroup> {
    if (stories.isEmpty()) return emptyList()
    return stories
        .groupBy { it.authorUid }
        .map { (authorUid, authorStories) ->
            val orderedStories = authorStories.sortedWith(
                compareBy<StatusStory> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                    .thenBy { it.id }
            )
            val latest = orderedStories.maxByOrNull { it.createdAt?.toDate()?.time ?: 0L } ?: orderedStories.last()
            val viewedCount = orderedStories.count { it.id in viewedIds }
            val unseenCount = (orderedStories.size - viewedCount).coerceAtLeast(0)
            val firstUnseenIdx = orderedStories.indexOfFirst { it.id !in viewedIds }.let { if (it >= 0) it else 0 }
            StatusAuthorGroup(
                authorUid = authorUid,
                authorUsername = latest.authorUsername,
                authorDisplayName = latest.authorDisplayName.ifBlank { latest.authorUsername },
                authorPhotoUrl = latest.authorPhotoUrl,
                stories = orderedStories,
                viewedCount = viewedCount,
                unseenCount = unseenCount,
                hasUnseen = unseenCount > 0,
                firstUnseenIndex = firstUnseenIdx,
                latestCreatedAtMs = latest.createdAt?.toDate()?.time ?: 0L,
                isOwn = authorUid == currentUid
            )
        }
        .sortedWith(
            compareByDescending<StatusAuthorGroup> { it.isOwn }
                .thenByDescending { it.hasUnseen }
                .thenByDescending { it.latestCreatedAtMs }
        )
}

class StatusViewModel(
    private val repository: StatusRepository,
    val currentUserId: String
) : ViewModel() {

    private val checkedRemoteViewIds = ConcurrentHashMap.newKeySet<String>()

    init {
        viewModelScope.launch {
            while (true) {
                repository.deleteExpiredOwnStatuses(currentUserId)
                delay(60_000L)
            }
        }
    }

    val statusesState: StateFlow<UiState<List<StatusStory>>> = repository.observeActiveStatuses(currentUserId)
        .map<List<StatusStory>, UiState<List<StatusStory>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(unwrapFirestoreMessage(error, "Durumlar yüklenemedi.")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _viewedStatusIds = MutableStateFlow<Set<String>>(emptySet())
    val viewedStatusIds: StateFlow<Set<String>> = _viewedStatusIds.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    fun showFeedback(message: String) {
        _feedback.value = message
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    private fun seenPrefsName(): String = "imachat_status_seen_${currentUserId.ifBlank { "anon" }}"

    fun syncViewedStates(context: Context, stories: List<StatusStory>) {
        val prefs = context.applicationContext.getSharedPreferences(seenPrefsName(), Context.MODE_PRIVATE)
        val cachedLocal = prefs.getStringSet("seen_ids", emptySet()).orEmpty()
        val activeIds = stories.map { it.id }.toSet()
        val prunedLocal = cachedLocal.filter { it in activeIds }.toSet()
        if (prunedLocal.size != cachedLocal.size) {
            prefs.edit().putStringSet("seen_ids", prunedLocal).apply()
        }
        if (prunedLocal.isNotEmpty()) {
            _viewedStatusIds.update { it + prunedLocal }
        }

        val candidates = stories
            .asSequence()
            .filter { it.authorUid != currentUserId }
            .map { it.id }
            .filter { it !in _viewedStatusIds.value && checkedRemoteViewIds.add(it) }
            .toList()
        if (candidates.isEmpty()) return

        viewModelScope.launch {
            val remoteViewed = repository.fetchViewedStatusIds(currentUserId, candidates)
            if (remoteViewed.isNotEmpty()) {
                _viewedStatusIds.update { current ->
                    val merged = current + remoteViewed
                    prefs.edit().putStringSet("seen_ids", merged.filter { it in activeIds }.toSet()).apply()
                    merged
                }
            }
        }
    }

    fun markStatusViewed(context: Context?, story: StatusStory, viewer: PublicProfile?) {
        _viewedStatusIds.update { current ->
            val updated = current + story.id
            if (context != null) {
                val prefs = context.applicationContext.getSharedPreferences(seenPrefsName(), Context.MODE_PRIVATE)
                val existing = prefs.getStringSet("seen_ids", emptySet()).orEmpty()
                prefs.edit().putStringSet("seen_ids", existing + story.id).apply()
            }
            updated
        }
        if (viewer != null) {
            viewModelScope.launch { repository.recordView(story, viewer) }
        }
    }

    fun observeViews(statusId: String, authorUid: String) =
        repository.observeViews(statusId, authorUid).catch { emit(emptyList<StatusView>()) }

    fun observeLikes(statusId: String, visibilityPublic: Boolean, authorUid: String) =
        repository.observeLikes(statusId, visibilityPublic, authorUid).catch { emit(emptyList<StatusLike>()) }

    fun observeComments(statusId: String, visibilityPublic: Boolean, authorUid: String) =
        repository.observeComments(statusId, visibilityPublic, authorUid).catch { emit(emptyList<StatusComment>()) }

    fun observeQuestionResponses(statusId: String, authorUid: String) =
        repository.observeQuestionResponses(statusId, authorUid).catch { emit(emptyList<StatusQuestionResponse>()) }

    fun publishTextStatus(
        author: PublicProfile,
        text: String,
        fontSizeSp: Int,
        textColorHex: String,
        backgroundColorHex: String,
        textAlign: TextAlignOption,
        textPosition: TextPositionOption,
        privacy: StatusPrivacy,
        followerUids: List<String>,
        selectedAudienceUids: List<String> = emptyList(),
        textScale: Double = 1.0,
        textOffsetX: Double = 0.0,
        textOffsetY: Double = 0.0,
        durationSec: Int = 30,
        music: StatusMusicTrack? = null,
        overlays: List<StatusOverlayItem> = emptyList(),
        pollQuestion: String = "",
        pollOptions: List<String> = emptyList(),
        pollOffsetX: Double = 0.0,
        pollOffsetY: Double = 0.0,
        pollScale: Double = 1.0,
        questionBoxPrompt: String = "",
        questionBoxOffsetX: Double = 0.0,
        questionBoxOffsetY: Double = 0.16,
        questionBoxScale: Double = 1.0,
        questionReplyPrompt: String = "",
        questionReplyText: String = "",
        questionReplyAuthorName: String = "",
        questionReplyOffsetX: Double = 0.0,
        questionReplyOffsetY: Double = -0.06,
        questionReplyScale: Double = 1.0,
        allowShare: Boolean = true,
        onSuccess: () -> Unit
    ) {
        val hasPoll = pollQuestion.isNotBlank() && pollOptions.count { it.isNotBlank() } >= 2
        val hasQuestionBox = questionBoxPrompt.isNotBlank()
        val hasQuestionReply = questionReplyText.isNotBlank()
        if (text.isBlank() && overlays.isEmpty() && !hasPoll && !hasQuestionBox && !hasQuestionReply && music == null) {
            _feedback.value = "Durum içeriği boş olamaz."
            return
        }
        if (privacy == StatusPrivacy.CLOSE_FRIENDS && selectedAudienceUids.isEmpty()) {
            _feedback.value = "Seçili kişiler için en az 1 kişi seçmelisiniz."
            return
        }
        if (_isPublishing.value) return
        viewModelScope.launch {
            _isPublishing.value = true
            try {
                repository.publishStatus(
                    author, StatusType.TEXT, text, null, fontSizeSp,
                    textColorHex, backgroundColorHex, textAlign, textPosition, privacy, followerUids,
                    selectedAudienceUids = selectedAudienceUids,
                    textScale = textScale, textOffsetX = textOffsetX, textOffsetY = textOffsetY,
                    durationSec = durationSec.coerceIn(3, 30),
                    music = music,
                    overlays = overlays,
                    pollQuestion = pollQuestion,
                    pollOptions = pollOptions,
                    pollOffsetX = pollOffsetX,
                    pollOffsetY = pollOffsetY,
                    pollScale = pollScale,
                    questionBoxPrompt = questionBoxPrompt,
                    questionBoxOffsetX = questionBoxOffsetX,
                    questionBoxOffsetY = questionBoxOffsetY,
                    questionBoxScale = questionBoxScale,
                    questionReplyPrompt = questionReplyPrompt,
                    questionReplyText = questionReplyText,
                    questionReplyAuthorName = questionReplyAuthorName,
                    questionReplyOffsetX = questionReplyOffsetX,
                    questionReplyOffsetY = questionReplyOffsetY,
                    questionReplyScale = questionReplyScale,
                    allowShare = allowShare
                ).onSuccess {
                    _feedback.value = "Durum paylaşıldı."
                    onSuccess()
                }.onFailure {
                    _feedback.value = unwrapFirestoreMessage(it, "Durum paylaşılamadı.")
                }
            } finally {
                _isPublishing.value = false
            }
        }
    }

    fun publishMediaStatus(
        author: PublicProfile,
        type: StatusType,
        caption: String,
        mediaUrl: String,
        privacy: StatusPrivacy,
        followerUids: List<String>,
        selectedAudienceUids: List<String> = emptyList(),
        textColorHex: String = "#FFFFFF",
        backgroundColorHex: String = "#142D4E",
        fontSizeSp: Int = 22,
        mediaScale: Double = 1.0,
        mediaOffsetX: Double = 0.0,
        mediaOffsetY: Double = 0.0,
        textScale: Double = 1.0,
        textOffsetX: Double = 0.0,
        textOffsetY: Double = 0.0,
        durationSec: Int = 30,
        music: StatusMusicTrack? = null,
        overlays: List<StatusOverlayItem> = emptyList(),
        pollQuestion: String = "",
        pollOptions: List<String> = emptyList(),
        pollOffsetX: Double = 0.0,
        pollOffsetY: Double = 0.0,
        pollScale: Double = 1.0,
        questionBoxPrompt: String = "",
        questionBoxOffsetX: Double = 0.0,
        questionBoxOffsetY: Double = 0.16,
        questionBoxScale: Double = 1.0,
        questionReplyPrompt: String = "",
        questionReplyText: String = "",
        questionReplyAuthorName: String = "",
        questionReplyOffsetX: Double = 0.0,
        questionReplyOffsetY: Double = -0.06,
        questionReplyScale: Double = 1.0,
        allowShare: Boolean = true,
        onSuccess: () -> Unit
    ) {
        if (privacy == StatusPrivacy.CLOSE_FRIENDS && selectedAudienceUids.isEmpty()) {
            _feedback.value = "Seçili kişiler için en az 1 kişi seçmelisiniz."
            return
        }
        if (_isPublishing.value) return
        val maxDuration = if (type == StatusType.VIDEO) 60 else 30
        viewModelScope.launch {
            _isPublishing.value = true
            try {
                repository.publishStatus(
                    author, type, caption, mediaUrl, fontSizeSp,
                    textColorHex, backgroundColorHex, TextAlignOption.CENTER, TextPositionOption.CENTER, privacy, followerUids,
                    selectedAudienceUids = selectedAudienceUids,
                    mediaScale = mediaScale, mediaOffsetX = mediaOffsetX, mediaOffsetY = mediaOffsetY,
                    textScale = textScale, textOffsetX = textOffsetX, textOffsetY = textOffsetY,
                    durationSec = durationSec.coerceIn(3, maxDuration),
                    music = music,
                    overlays = overlays,
                    pollQuestion = pollQuestion,
                    pollOptions = pollOptions,
                    pollOffsetX = pollOffsetX,
                    pollOffsetY = pollOffsetY,
                    pollScale = pollScale,
                    questionBoxPrompt = questionBoxPrompt,
                    questionBoxOffsetX = questionBoxOffsetX,
                    questionBoxOffsetY = questionBoxOffsetY,
                    questionBoxScale = questionBoxScale,
                    questionReplyPrompt = questionReplyPrompt,
                    questionReplyText = questionReplyText,
                    questionReplyAuthorName = questionReplyAuthorName,
                    questionReplyOffsetX = questionReplyOffsetX,
                    questionReplyOffsetY = questionReplyOffsetY,
                    questionReplyScale = questionReplyScale,
                    allowShare = allowShare
                ).onSuccess {
                    _feedback.value = "Durum paylaşıldı."
                    onSuccess()
                }.onFailure {
                    _feedback.value = unwrapFirestoreMessage(it, "Durum paylaşılamadı.")
                }
            } finally {
                _isPublishing.value = false
            }
        }
    }

    fun recordView(story: StatusStory, viewer: PublicProfile) {
        markStatusViewed(null, story, viewer)
    }

    fun toggleLike(story: StatusStory, liker: PublicProfile) {
        viewModelScope.launch { repository.toggleLike(story, liker) }
    }

    fun votePoll(story: StatusStory, optionIndex: Int) {
        viewModelScope.launch {
            repository.votePoll(story, optionIndex)
                .onFailure { _feedback.value = "Oy kaydedilemedi." }
        }
    }

    fun toggleAllowShare(story: StatusStory) {
        val next = !story.allowShare
        viewModelScope.launch {
            repository.updateAllowShare(story.id, next)
                .onSuccess {
                    _feedback.value = if (next) "Durum paylaşımı açıldı." else "Durum paylaşımı kapatıldı."
                }
                .onFailure {
                    _feedback.value = "Paylaşım ayarı güncellenemedi."
                }
        }
    }

    fun addComment(
        story: StatusStory,
        commenter: PublicProfile,
        text: String,
        replyToUid: String? = null
    ) {
        viewModelScope.launch {
            repository.addComment(story, commenter, text, replyToUid)
                .onSuccess { _feedback.value = "Yorum gönderildi." }
                .onFailure { _feedback.value = it.message ?: "Yorum gönderilemedi." }
        }
    }

    fun submitQuestionResponse(
        story: StatusStory,
        sender: PublicProfile,
        text: String,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.submitQuestionResponse(story, sender, text)
                .onSuccess {
                    _feedback.value = "Mesajın durum sahibine iletildi."
                    onResult(true)
                }
                .onFailure {
                    _feedback.value = unwrapFirestoreMessage(it, "Mesaj gönderilemedi.")
                    onResult(false)
                }
        }
    }

    fun deleteQuestionResponse(statusId: String, questionId: String) {
        viewModelScope.launch {
            repository.deleteQuestionResponse(statusId, questionId)
                .onSuccess { _feedback.value = "Yanıt silindi." }
                .onFailure { _feedback.value = unwrapFirestoreMessage(it, "Yanıt silinemedi.") }
        }
    }

    fun deleteStatus(statusId: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
                .onSuccess {
                    _feedback.value = "Durum silindi."
                    onDone()
                }
        }
    }
}
