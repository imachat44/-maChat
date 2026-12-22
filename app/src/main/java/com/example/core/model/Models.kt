package com.example.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class FontScaleOption(val label: String) {
    SMALL("Küçük"),
    MEDIUM("Normal"),
    LARGE("Büyük")
}

enum class WhoCanMessage(val label: String) {
    EVERYONE("Herkes"),
    FOLLOWERS("Yalnızca Takipçiler"),
    NOBODY("Hiç Kimse")
}

enum class WhoCanCall(val label: String) {
    EVERYONE("Herkes"),
    FOLLOWERS("Yalnızca Takipçiler"),
    NOBODY("Hiç Kimse")
}

enum class CallMediaType {
    AUDIO,
    VIDEO
}

enum class CallStatus {
    RINGING, ACCEPTED, REJECTED, ENDED, MISSED, BUSY, CANCELLED
}

enum class AudioRouteOption(val label: String) {
    EARPIECE("Ahize"),
    SPEAKER("Hoparlör"),
    WIRED_HEADSET("Kulaklık"),
    BLUETOOTH("Bluetooth")
}

enum class StatusPrivacy(val label: String) {
    PUBLIC("Herkes"),
    FOLLOWERS("Takipçilerim"),
    CLOSE_FRIENDS("Seçili Kişiler")
}

enum class ChatType {
    DIRECT, GROUP
}

enum class MessageType {
    TEXT, IMAGE, VIDEO, AUDIO, FILE, POLL, LOCATION, GIF, STATUS_SHARE, STATUS_REPLY, POST_SHARE, PROFILE_SHARE, CALL
}

enum class StatusType {
    TEXT, IMAGE, VIDEO
}

enum class TextAlignOption {
    START, CENTER, END
}

enum class TextPositionOption {
    TOP, CENTER, BOTTOM
}

enum class FollowRequestStatus {
    PENDING, ACCEPTED, REJECTED
}

enum class NotificationType {
    MESSAGE, GROUP, FOLLOW_REQUEST, NEW_FOLLOWER, STATUS_LIKE, STATUS_COMMENT, POST_LIKE, POST_COMMENT, VOICE_CALL
}

inline fun <reified T : Enum<T>> safeEnum(raw: String?, default: T): T {
    return enumValues<T>().firstOrNull { it.name == raw } ?: default
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    val uid: String = "",
    val username: String = "",
    val email: String = "",
    val displayName: String = "",
    val bio: String = "",
    val photoUrl: String = "",
    val photoUrls: List<String> = emptyList(),
    val coverUrl: String = "",
    val birthDate: String = "",
    val city: String = "",
    val website: String = "",
    val privateAccount: Boolean = false,
    val allowMessageWithoutFollow: Boolean = true,
    val onlineNow: Boolean = false,
    val lastSeen: Timestamp? = null,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val accountFrozen: Boolean = false,
    val closedAt: Timestamp? = null,
    val scheduledDeletionAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    val uid: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val displayName: String = "",
    val bio: String = "",
    val photoUrl: String = "",
    val photoUrls: List<String> = emptyList(),
    val coverUrl: String = "",
    val city: String = "",
    val website: String = "",
    val privateAccount: Boolean = false,
    val allowMessageWithoutFollow: Boolean = true,
    val whoCanMessage: String = WhoCanMessage.EVERYONE.name,
    val whoCanCall: String = WhoCanCall.EVERYONE.name,
    val onlineNow: Boolean = false,
    val lastSeen: Timestamp? = null,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val accountFrozen: Boolean = false,
    val closedAt: Timestamp? = null,
    val scheduledDeletionAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserSettings(
    val uid: String = "",
    val whoCanMessage: String = WhoCanMessage.EVERYONE.name,
    val lastSeenVisible: Boolean = true,
    val onlineStatusVisible: Boolean = true,
    val readReceiptsEnabled: Boolean = true,
    val statusPrivacyDefault: String = StatusPrivacy.PUBLIC.name,
    val msgNotifications: Boolean = true,
    val groupNotifications: Boolean = true,
    val followRequestNotifications: Boolean = true,
    val newFollowerNotifications: Boolean = true,
    val statusNotifications: Boolean = true,
    val likeCommentNotifications: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val themeMode: String = ThemeMode.SYSTEM.name,
    val chatWallpaper: String = "DEFAULT",
    val fontScale: String = FontScaleOption.MEDIUM.name,
    val enterToSend: Boolean = false,
    val autoDownloadMedia: Boolean = true,
    val chatBackupEnabled: Boolean = false,
    val hideChannelsTab: Boolean = false,
    val whoCanCall: String = WhoCanCall.EVERYONE.name,
    val callNotifications: Boolean = true,
    val callSpeakerDefault: Boolean = false,
    val callNoiseSuppression: Boolean = true,
    val callVibrate: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    val blockedUid: String = "",
    val blockedUsername: String = "",
    val blockedDisplayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRelation(
    @DocumentId val id: String = "",
    val followerUid: String = "",
    val targetUid: String = "",
    val followerUsername: String = "",
    val followerDisplayName: String = "",
    val followerPhotoUrl: String = "",
    val targetUsername: String = "",
    val targetDisplayName: String = "",
    val targetPhotoUrl: String = "",
    val targetPrivate: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val fromUsername: String = "",
    val fromDisplayName: String = "",
    val fromPhotoUrl: String = "",
    val toUsername: String = "",
    val toDisplayName: String = "",
    val status: String = FollowRequestStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatRoom(
    @DocumentId val id: String = "",
    val chatType: String = ChatType.DIRECT.name,
    val createdBy: String = "",
    val groupName: String = "",
    val groupDescription: String = "",
    val groupPhotoUrl: String = "",
    val inviteCode: String = "",
    val onlyAdminsCanMessage: Boolean = false,
    val onlyAdminsCanCall: Boolean = false,
    val memberUids: List<String> = emptyList(),
    val leftMemberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val memberSummaries: Map<String, Map<String, Any?>> = emptyMap(),
    val pinnedByUids: List<String> = emptyList(),
    val archivedByUids: List<String> = emptyList(),
    val mutedByUids: List<String> = emptyList(),
    val hiddenByUids: List<String> = emptyList(),
    val typingUids: List<String> = emptyList(),
    val unreadCounts: Map<String, Long> = emptyMap(),
    val lastMessageText: String = "",
    val perUserLastMessageText: Map<String, String> = emptyMap(),
    val lastMessageType: String = MessageType.TEXT.name,
    val lastMessageSenderId: String = "",
    val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupInvite(
    @DocumentId val id: String = "",
    val inviteCode: String = "",
    val chatId: String = "",
    val groupName: String = "",
    val groupDescription: String = "",
    val groupPhotoUrl: String = "",
    val createdBy: String = "",
    val memberCount: Long = 1L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

const val DELETED_MESSAGE_PLACEHOLDER = "Bu mesaj silindi"

fun ChatRoom.effectiveLastMessageText(uid: String): String {
    val raw = perUserLastMessageText[uid] ?: lastMessageText
    return if (raw.trim() == DELETED_MESSAGE_PLACEHOLDER) "" else raw
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val text: String = "",
    val messageType: String = MessageType.TEXT.name,
    val mediaUrl: String = "",
    val mediaName: String = "",
    val mediaDurationSec: Long = 0L,
    val pollQuestion: String = "",
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, String> = emptyMap(),
    val pollAllowMultiple: Boolean = false,
    val pollExpiresAt: Timestamp? = null,
    val locationLat: Double? = null,
    val locationLng: Double? = null,
    val locationTitle: String = "",
    val locationAddress: String = "",
    val locationLive: Boolean = false,
    val locationActive: Boolean = false,
    val locationExpiresAt: Timestamp? = null,
    val replyToMessageId: String = "",
    val replyToText: String = "",
    val replyToSenderName: String = "",
    val forwardedFrom: String = "",
    val sharedStatusId: String = "",
    val sharedStatusAuthorName: String = "",
    val sharedStatusAuthorUsername: String = "",
    val sharedStatusType: String = "",
    val sharedStatusText: String = "",
    val sharedStatusMediaUrl: String = "",
    val sharedStatusBgHex: String = "#2878F0",
    val sharedStatusTextColorHex: String = "#FFFFFF",
    val sharedStatusPollQuestion: String = "",
    val sharedStatusMusicTitle: String = "",
    val sharedPostId: String = "",
    val sharedPostAuthorUid: String = "",
    val sharedPostAuthorName: String = "",
    val sharedPostAuthorUsername: String = "",
    val sharedPostTitle: String = "",
    val sharedPostDescription: String = "",
    val sharedPostImageUrl: String = "",
    val sharedProfileUid: String = "",
    val sharedProfileUsername: String = "",
    val sharedProfileDisplayName: String = "",
    val sharedProfilePhotoUrl: String = "",
    val sharedProfileBio: String = "",
    val reactions: Map<String, String> = emptyMap(),
    val deliveredToUids: List<String> = emptyList(),
    val deliveredAtBy: Map<String, Timestamp?> = emptyMap(),
    val readByUids: List<String> = emptyList(),
    val readAtBy: Map<String, Timestamp?> = emptyMap(),
    val starredByUids: List<String> = emptyList(),
    val deletedForUids: List<String> = emptyList(),
    val deletedForEveryone: Boolean = false,
    val edited: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
enum class MusicDisplayStyle(val label: String) {
    COMPACT_CHIP("Mini Rozet"),
    GLASS_PILL("Şeffaf Kart"),
    ALBUM_CARD("Albüm Kartı"),
    MINIMAL_TEXT("Sadece Yazı"),
    HIDDEN("Görünmesin")
}

@Keep
@IgnoreExtraProperties
data class StatusMusicTrack(
    val videoId: String = "",
    val title: String = "",
    val artist: String = "",
    val artworkUrl: String = "",
    val audioUrl: String = "",
    val durationSec: Int = 0,
    val startSec: Int = 0,
    val displayStyle: String = MusicDisplayStyle.COMPACT_CHIP.name,
    val offsetX: Double = 0.0,
    val offsetY: Double = -0.30,
    val scale: Double = 0.85
)

@Keep
@IgnoreExtraProperties
data class StatusOverlayItem(
    val id: String = "",
    val kind: String = "TEXT",
    val text: String = "",
    val fontSizeSp: Long = 24L,
    val textColorHex: String = "#FFFFFF",
    val bgColorHex: String = "TRANSPARENT",
    val textAlign: String = TextAlignOption.CENTER.name,
    val x: Double = 0.0,
    val y: Double = 0.0,
    val scale: Double = 1.0
)

@Keep
@IgnoreExtraProperties
data class StatusStory(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorPhotoUrl: String = "",
    val statusType: String = StatusType.TEXT.name,
    val textContent: String = "",
    val mediaUrl: String = "",
    val fontSizeSp: Long = 22L,
    val textColorHex: String = "#FFFFFF",
    val backgroundColorHex: String = "#2878F0",
    val textAlign: String = TextAlignOption.CENTER.name,
    val textPosition: String = TextPositionOption.CENTER.name,
    val mediaScale: Double = 1.0,
    val mediaOffsetX: Double = 0.0,
    val mediaOffsetY: Double = 0.0,
    val textScale: Double = 1.0,
    val textOffsetX: Double = 0.0,
    val textOffsetY: Double = 0.0,
    val overlays: List<StatusOverlayItem> = emptyList(),
    val pollQuestion: String = "",
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, String> = emptyMap(),
    val pollOffsetX: Double = 0.0,
    val pollOffsetY: Double = 0.0,
    val pollScale: Double = 1.0,
    val questionBoxPrompt: String = "",
    val questionBoxOffsetX: Double = 0.0,
    val questionBoxOffsetY: Double = 0.16,
    val questionBoxScale: Double = 1.0,
    val questionReplyPrompt: String = "",
    val questionReplyText: String = "",
    val questionReplyAuthorName: String = "",
    val questionReplyOffsetX: Double = 0.0,
    val questionReplyOffsetY: Double = -0.06,
    val questionReplyScale: Double = 1.0,
    val allowShare: Boolean = true,
    val privacy: String = StatusPrivacy.PUBLIC.name,
    val visibilityPublic: Boolean = true,
    val audienceUids: List<String> = emptyList(),
    val viewsCount: Long = 0L,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val durationSec: Long = 10L,
    val musicVideoId: String = "",
    val musicTitle: String = "",
    val musicArtist: String = "",
    val musicArtworkUrl: String = "",
    val musicAudioUrl: String = "",
    val musicDurationSec: Long = 0L,
    val musicStartSec: Long = 0L,
    val musicDisplayStyle: String = MusicDisplayStyle.GLASS_PILL.name,
    val musicOffsetX: Double = 0.0,
    val musicOffsetY: Double = -0.30,
    val musicScale: Double = 0.85,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatusQuestionResponse(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val senderUid: String = "",
    val senderUsername: String = "",
    val senderDisplayName: String = "",
    val senderPhotoUrl: String = "",
    val prompt: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatusView(
    val viewerUid: String = "",
    val authorUid: String = "",
    val viewerUsername: String = "",
    val viewerDisplayName: String = "",
    val viewerPhotoUrl: String = "",
    @ServerTimestamp val viewedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatusLike(
    val likerUid: String = "",
    val authorUid: String = "",
    val visibilityPublic: Boolean = true,
    val likerUsername: String = "",
    val likerDisplayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatusComment(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val commenterUid: String = "",
    val visibilityPublic: Boolean = true,
    val commenterUsername: String = "",
    val commenterDisplayName: String = "",
    val commenterPhotoUrl: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val actorUid: String = "",
    val actorUsername: String = "",
    val actorDisplayName: String = "",
    val actorPhotoUrl: String = "",
    val type: String = NotificationType.MESSAGE.name,
    val title: String = "",
    val body: String = "",
    val targetId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProfilePost(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorPhotoUrl: String = "",
    val title: String = "",
    val description: String = "",
    val imageUrls: List<String> = emptyList(),
    val visibilityPublic: Boolean = true,
    val audienceUids: List<String> = emptyList(),
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    val hideLikeCount: Boolean = false,
    val hideCommentCount: Boolean = false,
    val hideShareCount: Boolean = false,
    val allowComments: Boolean = true,
    val allowShare: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostLike(
    val likerUid: String = "",
    val authorUid: String = "",
    val visibilityPublic: Boolean = true,
    val likerUsername: String = "",
    val likerDisplayName: String = "",
    val likerPhotoUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorUid: String = "",
    val commenterUid: String = "",
    val visibilityPublic: Boolean = true,
    val commenterUsername: String = "",
    val commenterDisplayName: String = "",
    val commenterPhotoUrl: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedPostItem(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorUid: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorPhotoUrl: String = "",
    val title: String = "",
    val description: String = "",
    val coverImageUrl: String = "",
    @ServerTimestamp val savedAt: Timestamp? = null
)

enum class ChannelSenderMode {
    HIDDEN, CUSTOM, ADMIN_NAME
}

@Keep
@IgnoreExtraProperties
data class Channel(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val photoUrl: String = "",
    val ownerUid: String = "",
    val adminUids: List<String> = emptyList(),
    val showInSuggestions: Boolean = true,
    val senderDisplayMode: String = ChannelSenderMode.HIDDEN.name,
    val customSenderName: String = "",
    val subscribersCount: Long = 1L,
    val lastMessageText: String = "",
    val lastMessageAt: Timestamp? = null,
    val moderationStatus: String = "ACTIVE",
    val moderationReason: String = "",
    val moderationDurationLabel: String = "",
    val moderatedUntil: Timestamp? = null,
    val moderatedByUid: String = "",
    val moderatedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

const val OFFICIAL_IMACHAT_CHANNEL_ID = "official_imachat_channel"
const val OFFICIAL_IMACHAT_CHANNEL_NAME = "İmaChat Kanalı"

fun Channel.isOfficialImaChatChannel(): Boolean = id == OFFICIAL_IMACHAT_CHANNEL_ID

fun Channel.isModerationRestricted(nowMs: Long = System.currentTimeMillis()): Boolean {
    return when (moderationStatus) {
        "CLOSED" -> true
        "SUSPENDED" -> {
            moderationDurationLabel == "Sınırsız" ||
                (moderatedUntil?.toDate()?.time ?: 0L) > nowMs
        }
        else -> false
    }
}

@Keep
@IgnoreExtraProperties
data class ChannelSubscription(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val channelName: String = "",
    @ServerTimestamp val joinedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChannelMessage(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val senderUid: String = "",
    val senderDisplayLabel: String = "",
    val text: String = "",
    val mediaUrl: String = "",
    val mediaName: String = "",
    val reactionCounts: Map<String, Long> = emptyMap(),
    val edited: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChannelUserReaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val emojis: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MaintenanceConfig(
    val enabled: Boolean = false,
    val title: String = "Uygulama Bakımda",
    val message: String = "İmaChat şu anda bakım çalışması nedeniyle geçici olarak kullanıma kapalıdır. Lütfen daha sonra tekrar deneyin.",
    val updatedByUid: String = "",
    val updatedByUsername: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ErrorModeConfig(
    val enabled: Boolean = false,
    val errorCode: Int = 404,
    val title: String = "404 · Sayfa Bulunamadı",
    val message: String = "İstenen uygulama özelliği şu anda kullanılamıyor veya bulunamadı.",
    val updatedByUid: String = "",
    val updatedByUsername: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SystemNotificationBroadcast(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val senderUid: String = "",
    val senderUsername: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReportEntry(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val targetId: String = "",
    val targetType: String = "USER",
    val reason: String = "",
    val details: String = "",
    val status: String = "OPEN",
    val resolutionNote: String = "",
    val resolvedByUid: String = "",
    val resolvedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserModerationRecord(
    @DocumentId val id: String = "",
    val uid: String = "",
    val status: String = "ACTIVE",
    val reason: String = "",
    val durationLabel: String = "",
    val suspendedUntil: Timestamp? = null,
    val updatedByUid: String = "",
    val updatedByUsername: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceCall(
    @DocumentId val id: String = "",
    val callerUid: String = "",
    val calleeUid: String = "",
    val participantUids: List<String> = emptyList(),
    val callerUsername: String = "",
    val callerDisplayName: String = "",
    val callerPhotoUrl: String = "",
    val calleeUsername: String = "",
    val calleeDisplayName: String = "",
    val calleePhotoUrl: String = "",
    val mediaType: String = CallMediaType.AUDIO.name,
    val status: String = CallStatus.RINGING.name,
    val offerSdp: String = "",
    val answerSdp: String = "",
    val durationSec: Long = 0L,
    val endedByUid: String = "",
    val hiddenForUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    val answeredAt: Timestamp? = null,
    val endedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallIceCandidate(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val sdpMid: String = "",
    val sdpMLineIndex: Int = 0,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class GroupCallStatus {
    RINGING, ACTIVE, ENDED
}

@Keep
@IgnoreExtraProperties
data class GroupVoiceCall(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val groupName: String = "",
    val groupPhotoUrl: String = "",
    val starterUid: String = "",
    val starterUsername: String = "",
    val starterDisplayName: String = "",
    val starterPhotoUrl: String = "",
    val mediaType: String = CallMediaType.AUDIO.name,
    val participantUids: List<String> = emptyList(),
    val joinedUids: List<String> = emptyList(),
    val declinedUids: List<String> = emptyList(),
    val memberSummaries: Map<String, Map<String, Any?>> = emptyMap(),
    val status: String = GroupCallStatus.RINGING.name,
    val durationSec: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val endedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupCallPeerSignal(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val offerSdp: String = "",
    val answerSdp: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

