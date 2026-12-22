package com.example.features.chat

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.ChatMessage
import com.example.core.model.ChatRoom
import com.example.core.model.ChatType
import com.example.core.model.GroupInvite
import com.example.core.model.MessageType
import com.example.core.model.ProfilePost
import com.example.core.model.PublicProfile
import com.example.core.model.StatusStory
import com.example.core.model.StatusType
import com.example.core.model.safeEnum
import com.example.core.util.GroupInviteUtils
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Oturum açık değil.")

    private fun buildSummary(profile: PublicProfile): Map<String, Any> = mapOf(
        "displayName" to profile.displayName.ifBlank { profile.username }.ifBlank { "Kullanıcı" }.take(60),
        "username" to profile.username.ifBlank { "kullanici" }.take(30),
        "photoUrl" to profile.photoUrl.takeIf { it.length <= 350000 }.orEmpty(),
        "onlineNow" to profile.onlineNow
    )

    fun observeChats(uid: String): Flow<List<ChatRoom>> {
        val activeFlow = db.collection("chats")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        val leftFlow = db.collection("chats")
            .whereArrayContains("leftMemberUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        return combine(activeFlow, leftFlow) { activeRooms, leftRooms ->
            (activeRooms + leftRooms)
                .distinctBy { it.id }
                .filter { uid !in it.hiddenByUids && (uid in it.memberUids || uid in it.leftMemberUids) }
                .sortedWith(
                    compareByDescending<ChatRoom> { uid in it.pinnedByUids }
                        .thenByDescending { it.lastMessageAt?.seconds ?: it.updatedAt?.seconds ?: 0L }
                )
        }
    }

    fun observeMessages(chatId: String, uid: String): Flow<List<ChatMessage>> {
        return db.collection("chats").document(chatId).collection("messages")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { uid !in it.deletedForUids }
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
    }

    fun observeChatRoom(chatId: String): Flow<ChatRoom?> {
        return db.collection("chats").document(chatId)
            .snapshots()
            .map { it.toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    suspend fun getOrCreateDirectChat(
        currentProfile: PublicProfile,
        otherProfile: PublicProfile
    ): Result<String> {
        val uid = requireUid()
        if (otherProfile.uid.isBlank()) {
            return Result.failure(IllegalArgumentException("Geçersiz kullanıcı."))
        }
        if (otherProfile.accountFrozen) {
            return Result.failure(IllegalStateException("Bu hesap şu anda kullanılamıyor."))
        }
        if (otherProfile.uid == uid) {
            return Result.failure(IllegalArgumentException("Kendinizle sohbet başlatamazsınız."))
        }
        val sortedIds = listOf(uid, otherProfile.uid).sorted()
        val chatId = "dm_${sortedIds[0]}_${sortedIds[1]}"
        val path = "chats/$chatId"

        return try {
            val blockedSnap = db.collection("users").document(uid)
                .collection("blocked_users").document(otherProfile.uid).get().await()
            if (blockedSnap.exists()) {
                return Result.failure(IllegalStateException("Bu kullanıcıyı engellediniz. Mesaj göndermek için önce engeli kaldırın."))
            }

            val docRef = db.collection("chats").document(chatId)
            val existing = docRef.get().await()
            val summaries = mapOf(
                uid to buildSummary(currentProfile),
                otherProfile.uid to buildSummary(otherProfile)
            )
            if (!existing.exists()) {
                val payload = mapOf(
                    "chatType" to ChatType.DIRECT.name,
                    "createdBy" to uid,
                    "groupName" to "",
                    "groupDescription" to "",
                    "groupPhotoUrl" to "",
                    "inviteCode" to "",
                    "onlyAdminsCanMessage" to false,
                    "memberUids" to sortedIds,
                    "leftMemberUids" to emptyList<String>(),
                    "adminUids" to sortedIds,
                    "memberSummaries" to summaries,
                    "pinnedByUids" to emptyList<String>(),
                    "archivedByUids" to emptyList<String>(),
                    "mutedByUids" to emptyList<String>(),
                    "hiddenByUids" to emptyList<String>(),
                    "typingUids" to emptyList<String>(),
                    "unreadCounts" to mapOf(uid to 0L, otherProfile.uid to 0L),
                    "lastMessageText" to "",
                    "lastMessageType" to MessageType.TEXT.name,
                    "lastMessageSenderId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val existingAdmins = (existing.get("adminUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                val updatePayload = if (uid in existingAdmins) {
                    mapOf(
                        "hiddenByUids" to FieldValue.arrayRemove(uid),
                        "memberSummaries" to summaries,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                } else {
                    mapOf(
                        "hiddenByUids" to FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }
                docRef.update(updatePayload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun getOrCreateSelfChat(
        currentProfile: PublicProfile,
        defaultTitle: String = "Siz"
    ): Result<String> {
        val uid = requireUid()
        val chatId = "self_$uid"
        val path = "chats/$chatId"
        return try {
            val docRef = db.collection("chats").document(chatId)
            val existing = docRef.get().await()
            val safePhoto = currentProfile.photoUrl.takeIf { it.length <= 350000 }.orEmpty()
            val summary = mapOf(
                uid to mapOf(
                    "displayName" to currentProfile.displayName.ifBlank { currentProfile.username }.ifBlank { "Kullanıcı" }.take(60),
                    "username" to currentProfile.username.ifBlank { "kullanici" }.take(30),
                    "photoUrl" to safePhoto,
                    "onlineNow" to currentProfile.onlineNow
                )
            )
            if (!existing.exists()) {
                val payload = mapOf(
                    "chatType" to ChatType.DIRECT.name,
                    "createdBy" to uid,
                    "groupName" to defaultTitle.trim().ifBlank { "Siz" }.take(80),
                    "groupDescription" to "",
                    "groupPhotoUrl" to safePhoto,
                    "inviteCode" to "",
                    "onlyAdminsCanMessage" to false,
                    "memberUids" to listOf(uid),
                    "leftMemberUids" to emptyList<String>(),
                    "adminUids" to listOf(uid),
                    "memberSummaries" to summary,
                    "pinnedByUids" to emptyList<String>(),
                    "archivedByUids" to emptyList<String>(),
                    "mutedByUids" to emptyList<String>(),
                    "hiddenByUids" to emptyList<String>(),
                    "typingUids" to emptyList<String>(),
                    "unreadCounts" to mapOf(uid to 0L),
                    "lastMessageText" to "",
                    "lastMessageType" to MessageType.TEXT.name,
                    "lastMessageSenderId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "hiddenByUids" to FieldValue.arrayRemove(uid),
                        "memberSummaries" to summary,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSelfChatProfile(
        currentProfile: PublicProfile,
        title: String,
        photoUrl: String,
        defaultTitle: String = "Siz"
    ): Result<Unit> {
        val uid = requireUid()
        val chatId = "self_$uid"
        val path = "chats/$chatId"
        val resolvedTitle = title.trim().ifBlank { defaultTitle }.take(80)
        return try {
            val docRef = db.collection("chats").document(chatId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "chatType" to ChatType.DIRECT.name,
                    "createdBy" to uid,
                    "groupName" to resolvedTitle,
                    "groupDescription" to "",
                    "groupPhotoUrl" to photoUrl,
                    "onlyAdminsCanMessage" to false,
                    "memberUids" to listOf(uid),
                    "adminUids" to listOf(uid),
                    "memberSummaries" to mapOf(
                        uid to mapOf(
                            "displayName" to currentProfile.displayName,
                            "username" to currentProfile.username,
                            "photoUrl" to currentProfile.photoUrl,
                            "onlineNow" to currentProfile.onlineNow
                        )
                    ),
                    "pinnedByUids" to emptyList<String>(),
                    "archivedByUids" to emptyList<String>(),
                    "mutedByUids" to emptyList<String>(),
                    "hiddenByUids" to emptyList<String>(),
                    "typingUids" to emptyList<String>(),
                    "unreadCounts" to mapOf(uid to 0L),
                    "lastMessageText" to "",
                    "lastMessageType" to MessageType.TEXT.name,
                    "lastMessageSenderId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "groupName" to resolvedTitle,
                        "groupPhotoUrl" to photoUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        currentProfile: PublicProfile,
        groupName: String,
        groupDescription: String,
        groupPhotoUrl: String,
        members: List<PublicProfile>
    ): Result<String> {
        val uid = requireUid()
        val trimmedName = groupName.trim()
        val trimmedDescription = groupDescription.trim().take(300)
        if (trimmedName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Grup adı boş olamaz."))
        }
        val allProfiles = (listOf(currentProfile) + members).distinctBy { it.uid }
        if (allProfiles.size < 2) {
            return Result.failure(IllegalArgumentException("Grup için en az 1 üye seçmelisiniz."))
        }
        val docRef = db.collection("chats").document()
        val memberUids = allProfiles.map { it.uid }
        val summaries = allProfiles.associate { profile ->
            profile.uid to buildSummary(profile)
        }
        val unread = memberUids.associateWith { 0L }

        return try {
            val payload = mapOf(
                "chatType" to ChatType.GROUP.name,
                "createdBy" to uid,
                "groupName" to trimmedName.take(80),
                "groupDescription" to trimmedDescription,
                "groupPhotoUrl" to groupPhotoUrl.takeIf { it.length <= 350000 }.orEmpty(),
                "inviteCode" to "",
                "onlyAdminsCanMessage" to false,
                "memberUids" to memberUids,
                "leftMemberUids" to emptyList<String>(),
                "adminUids" to listOf(uid),
                "memberSummaries" to summaries,
                "pinnedByUids" to emptyList<String>(),
                "archivedByUids" to emptyList<String>(),
                "mutedByUids" to emptyList<String>(),
                "hiddenByUids" to emptyList<String>(),
                "typingUids" to emptyList<String>(),
                "unreadCounts" to unread,
                "lastMessageText" to "Grup oluşturuldu",
                "lastMessageType" to MessageType.TEXT.name,
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chatRoom: ChatRoom,
        senderProfile: PublicProfile,
        text: String,
        messageType: MessageType = MessageType.TEXT,
        mediaUrl: String? = null,
        mediaName: String? = null,
        mediaDurationSec: Long? = null,
        pollQuestion: String? = null,
        pollOptions: List<String>? = null,
        pollAllowMultiple: Boolean? = null,
        pollExpiresAt: Timestamp? = null,
        locationLat: Double? = null,
        locationLng: Double? = null,
        locationTitle: String? = null,
        locationAddress: String? = null,
        locationLive: Boolean? = null,
        locationActive: Boolean? = null,
        locationExpiresAt: Timestamp? = null,
        replyTo: ChatMessage? = null,
        forwardedFrom: String? = null,
        sharedStatus: StatusStory? = null,
        sharedPost: ProfilePost? = null,
        sharedProfile: PublicProfile? = null
    ): Result<String> {
        val uid = requireUid()
        if (chatRoom.chatType == ChatType.GROUP.name && uid !in chatRoom.memberUids) {
            return Result.failure(IllegalStateException("Bu gruptan ayrıldınız. Yalnızca eski mesajları görüntüleyebilirsiniz."))
        }
        if (chatRoom.chatType == ChatType.GROUP.name &&
            chatRoom.onlyAdminsCanMessage &&
            uid !in chatRoom.adminUids
        ) {
            return Result.failure(IllegalStateException("Bu grupta yalnızca yöneticiler mesaj gönderebilir."))
        }
        if (messageType == MessageType.STATUS_SHARE &&
            sharedStatus?.allowShare == false &&
            sharedStatus.authorUid != uid
        ) {
            return Result.failure(IllegalStateException("Bu durumun sohbetlerde paylaşılması kapatılmış."))
        }
        if (messageType == MessageType.POST_SHARE &&
            sharedPost?.allowShare == false &&
            sharedPost.authorUid != uid
        ) {
            return Result.failure(IllegalStateException("Bu gönderinin sohbetlerde paylaşılması kapatılmış."))
        }
        val chatId = chatRoom.id.trim()
        if (chatId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Geçersiz sohbet."))
        }
        val effectiveMemberUids = (chatRoom.memberUids.filter { it.isNotBlank() } + uid).distinct().take(50)
        val msgRef = db.collection("chats").document(chatId).collection("messages").document()
        val preview = when (messageType) {
            MessageType.TEXT -> text.trim()
            MessageType.IMAGE -> "📷 Fotoğraf"
            MessageType.VIDEO -> "🎥 Video"
            MessageType.AUDIO -> "🎤 Sesli mesaj"
            MessageType.FILE -> "📎 ${mediaName ?: "Dosya"}"
            MessageType.POLL -> "📊 Anket: ${pollQuestion ?: ""}"
            MessageType.LOCATION -> if (locationLive == true) "📍 Canlı konum" else "📍 ${locationTitle ?: "Konum"}"
            MessageType.GIF -> "🎞️ GIF"
            MessageType.STATUS_SHARE -> "📖 ${text.trim().ifBlank { "Durum paylaşıldı" }}"
            MessageType.STATUS_REPLY -> "💬 Duruma yanıt: ${text.trim()}"
            MessageType.POST_SHARE -> "🖼️ ${text.trim().ifBlank { sharedPost?.title?.ifBlank { "Gönderi paylaşıldı" } ?: "Gönderi paylaşıldı" }}"
            MessageType.PROFILE_SHARE -> "👤 ${text.trim().ifBlank { sharedProfile?.displayName?.ifBlank { "@${sharedProfile.username}" } ?: "Profil paylaşıldı" }}"
            MessageType.CALL -> "📞 ${text.trim().ifBlank { "Sesli arama" }}"
        }.take(450)

        val statusPreviewText = sharedStatus?.let { st ->
            st.textContent.trim().ifBlank {
                st.overlays.firstOrNull { it.kind == "TEXT" && it.text.isNotBlank() }?.text?.trim()
                    ?: st.overlays.joinToString(" ") { it.text }.trim()
            }
        }?.take(1000)

        val resolvedSenderName = senderProfile.displayName
            .ifBlank { senderProfile.username }
            .ifBlank { "Kullanıcı" }
            .take(60)

        return try {
            val payload = mutableMapOf<String, Any?>(
                "chatId" to chatId,
                "senderId" to uid,
                "senderName" to resolvedSenderName,
                "memberUids" to effectiveMemberUids,
                "text" to text.trim().take(4000),
                "messageType" to messageType.name,
                "mediaUrl" to mediaUrl?.takeIf { it.length <= 350000 },
                "mediaName" to mediaName?.take(150),
                "mediaDurationSec" to mediaDurationSec,
                "pollQuestion" to pollQuestion?.take(300),
                "pollOptions" to pollOptions,
                "pollVotes" to if (messageType == MessageType.POLL) emptyMap<String, String>() else null,
                "pollAllowMultiple" to if (messageType == MessageType.POLL) (pollAllowMultiple ?: false) else null,
                "pollExpiresAt" to pollExpiresAt,
                "locationLat" to locationLat,
                "locationLng" to locationLng,
                "locationTitle" to locationTitle?.take(160),
                "locationAddress" to locationAddress?.take(300),
                "locationLive" to locationLive,
                "locationActive" to locationActive,
                "locationExpiresAt" to locationExpiresAt,
                "replyToMessageId" to replyTo?.id?.takeIf { it.isNotBlank() }?.take(128),
                "replyToText" to replyTo?.let { replyPreview(it) }?.take(250),
                "replyToSenderName" to replyTo?.senderName?.takeIf { it.isNotBlank() }?.take(60),
                "forwardedFrom" to forwardedFrom?.takeIf { it.isNotBlank() }?.take(60),
                "sharedStatusId" to sharedStatus?.id?.takeIf { it.isNotBlank() }?.take(128),
                "sharedStatusAuthorName" to sharedStatus?.authorDisplayName?.ifBlank { sharedStatus.authorUsername }?.take(60),
                "sharedStatusAuthorUsername" to sharedStatus?.authorUsername?.takeIf { it.isNotBlank() }?.take(60),
                "sharedStatusType" to sharedStatus?.statusType?.takeIf { it in listOf("TEXT", "IMAGE", "VIDEO") },
                "sharedStatusText" to statusPreviewText?.takeIf { it.isNotBlank() },
                "sharedStatusMediaUrl" to sharedStatus?.takeIf { it.statusType == StatusType.IMAGE.name }?.mediaUrl?.takeIf { it.isNotBlank() && it.length <= 350000 },
                "sharedStatusBgHex" to sharedStatus?.backgroundColorHex?.takeIf { it.isNotBlank() }?.take(16),
                "sharedStatusTextColorHex" to sharedStatus?.textColorHex?.takeIf { it.isNotBlank() }?.take(16),
                "sharedStatusPollQuestion" to sharedStatus?.pollQuestion?.takeIf { it.isNotBlank() }?.take(200),
                "sharedStatusMusicTitle" to sharedStatus?.musicTitle?.takeIf { it.isNotBlank() }?.take(160),
                "sharedPostId" to sharedPost?.id?.takeIf { it.isNotBlank() }?.take(128),
                "sharedPostAuthorUid" to sharedPost?.authorUid?.takeIf { it.isNotBlank() }?.take(128),
                "sharedPostAuthorName" to sharedPost?.authorDisplayName?.ifBlank { sharedPost.authorUsername }?.take(60),
                "sharedPostAuthorUsername" to sharedPost?.authorUsername?.takeIf { it.isNotBlank() }?.take(60),
                "sharedPostTitle" to sharedPost?.title?.takeIf { it.isNotBlank() }?.take(140),
                "sharedPostDescription" to sharedPost?.description?.takeIf { it.isNotBlank() }?.take(1000),
                "sharedPostImageUrl" to sharedPost?.imageUrls?.firstOrNull()?.takeIf { it.isNotBlank() && it.length <= 350000 },
                "sharedProfileUid" to sharedProfile?.uid?.takeIf { it.isNotBlank() }?.take(128),
                "sharedProfileUsername" to sharedProfile?.username?.takeIf { it.isNotBlank() }?.take(60),
                "sharedProfileDisplayName" to sharedProfile?.displayName?.ifBlank { sharedProfile.username }?.take(80),
                "sharedProfilePhotoUrl" to sharedProfile?.photoUrl?.takeIf { it.isNotBlank() && it.length <= 350000 },
                "sharedProfileBio" to sharedProfile?.bio?.trim()?.takeIf { it.isNotBlank() }?.take(300),
                "reactions" to emptyMap<String, String>(),
                "deliveredToUids" to listOf(uid),
                "deliveredAtBy" to emptyMap<String, Any>(),
                "readByUids" to listOf(uid),
                "readAtBy" to emptyMap<String, Any>(),
                "starredByUids" to emptyList<String>(),
                "deletedForUids" to emptyList<String>(),
                "deletedForEveryone" to false,
                "edited" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).entries.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()

            val updatedUnread = chatRoom.unreadCounts.toMutableMap()
            effectiveMemberUids.forEach { memberUid ->
                if (memberUid == uid) {
                    updatedUnread[memberUid] = 0L
                } else {
                    updatedUnread[memberUid] = (updatedUnread[memberUid] ?: 0L) + 1L
                }
            }

            val batch = db.batch()
            batch.set(msgRef, payload)
            batch.update(
                db.collection("chats").document(chatId),
                mapOf(
                    "lastMessageText" to preview,
                    "perUserLastMessageText" to emptyMap<String, String>(),
                    "lastMessageType" to messageType.name,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to updatedUnread,
                    "hiddenByUids" to emptyList<String>(),
                    "typingUids" to FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendStatusReplyToAuthor(
        senderProfile: PublicProfile,
        story: StatusStory,
        replyText: String,
        authorProfile: PublicProfile? = null
    ): Result<String> {
        val cleanReply = replyText.trim()
        if (cleanReply.isEmpty()) {
            return Result.failure(IllegalArgumentException("Yanıt boş olamaz."))
        }
        val uid = requireUid()
        if (story.authorUid == uid) {
            return Result.failure(IllegalArgumentException("Kendi durumunuza sohbet yanıtı gönderilemez."))
        }
        val targetProfile = authorProfile ?: PublicProfile(
            uid = story.authorUid,
            username = story.authorUsername,
            usernameLower = story.authorUsername.lowercase(),
            displayName = story.authorDisplayName.ifBlank { story.authorUsername },
            photoUrl = story.authorPhotoUrl
        )
        val chatIdResult = getOrCreateDirectChat(senderProfile, targetProfile)
        val chatId = chatIdResult.getOrElse { return Result.failure(it) }
        return try {
            val roomSnap = db.collection("chats").document(chatId).get().await()
            val room = roomSnap.toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: ChatRoom(
                    id = chatId,
                    chatType = ChatType.DIRECT.name,
                    createdBy = uid,
                    memberUids = listOf(uid, story.authorUid).sorted(),
                    adminUids = listOf(uid, story.authorUid).sorted()
                )
            sendMessage(
                chatRoom = room,
                senderProfile = senderProfile,
                text = cleanReply,
                messageType = MessageType.STATUS_REPLY,
                sharedStatus = story
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun sendStatusShareToUser(
        senderProfile: PublicProfile,
        targetProfile: PublicProfile,
        story: StatusStory,
        note: String = ""
    ): Result<String> {
        val uid = requireUid()
        if (targetProfile.uid == uid) {
            return Result.failure(IllegalArgumentException("Kendinize sohbet paylaşımı gönderemezsiniz."))
        }
        val chatIdResult = getOrCreateDirectChat(senderProfile, targetProfile)
        val chatId = chatIdResult.getOrElse { return Result.failure(it) }
        return try {
            val roomSnap = db.collection("chats").document(chatId).get().await()
            val room = roomSnap.toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: ChatRoom(
                    id = chatId,
                    chatType = ChatType.DIRECT.name,
                    createdBy = uid,
                    memberUids = listOf(uid, targetProfile.uid).sorted(),
                    adminUids = listOf(uid, targetProfile.uid).sorted()
                )
            sendMessage(
                chatRoom = room,
                senderProfile = senderProfile,
                text = note.trim(),
                messageType = MessageType.STATUS_SHARE,
                sharedStatus = story
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun sendPostShareToUser(
        senderProfile: PublicProfile,
        targetProfile: PublicProfile,
        post: ProfilePost,
        note: String = ""
    ): Result<String> {
        val uid = requireUid()
        if (!post.allowShare && post.authorUid != uid) {
            return Result.failure(IllegalStateException("Bu gönderinin sohbetlerde paylaşılması kapatılmış."))
        }
        val chatIdResult = if (targetProfile.uid == uid) {
            getOrCreateSelfChat(senderProfile)
        } else {
            getOrCreateDirectChat(senderProfile, targetProfile)
        }
        val chatId = chatIdResult.getOrElse { return Result.failure(it) }
        return try {
            val roomSnap = db.collection("chats").document(chatId).get().await()
            val room = roomSnap.toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { if (it.id.isBlank()) it.copy(id = chatId) else it }
                ?: ChatRoom(
                    id = chatId,
                    chatType = ChatType.DIRECT.name,
                    createdBy = uid,
                    memberUids = if (targetProfile.uid == uid) listOf(uid) else listOf(uid, targetProfile.uid).sorted(),
                    adminUids = if (targetProfile.uid == uid) listOf(uid) else listOf(uid, targetProfile.uid).sorted()
                )
            sendMessage(
                chatRoom = room,
                senderProfile = senderProfile,
                text = note.trim(),
                messageType = MessageType.POST_SHARE,
                sharedPost = post
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun sendProfileShareToUser(
        senderProfile: PublicProfile,
        targetProfile: PublicProfile,
        sharedProfile: PublicProfile,
        note: String = ""
    ): Result<String> {
        val uid = requireUid()
        val chatIdResult = if (targetProfile.uid == uid) {
            getOrCreateSelfChat(senderProfile)
        } else {
            getOrCreateDirectChat(senderProfile, targetProfile)
        }
        val chatId = chatIdResult.getOrElse { return Result.failure(it) }
        return try {
            val roomSnap = db.collection("chats").document(chatId).get().await()
            val room = roomSnap.toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { if (it.id.isBlank()) it.copy(id = chatId) else it }
                ?: ChatRoom(
                    id = chatId,
                    chatType = ChatType.DIRECT.name,
                    createdBy = uid,
                    memberUids = if (targetProfile.uid == uid) listOf(uid) else listOf(uid, targetProfile.uid).sorted(),
                    adminUids = if (targetProfile.uid == uid) listOf(uid) else listOf(uid, targetProfile.uid).sorted()
                )
            sendMessage(
                chatRoom = room,
                senderProfile = senderProfile,
                text = note.trim(),
                messageType = MessageType.PROFILE_SHARE,
                sharedProfile = sharedProfile
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun sendForwardedMessageToUser(
        senderProfile: PublicProfile,
        targetProfile: PublicProfile,
        original: ChatMessage,
        forwardedFromLabel: String
    ): Result<String> {
        val uid = requireUid()
        if (original.deletedForEveryone) {
            return Result.failure(IllegalArgumentException("Silinmiş mesaj iletilemez."))
        }
        val chatIdResult = if (targetProfile.uid == uid) {
            getOrCreateSelfChat(senderProfile)
        } else {
            getOrCreateDirectChat(senderProfile, targetProfile)
        }
        val chatId = chatIdResult.getOrElse { return Result.failure(it) }
        return try {
            val roomSnap = db.collection("chats").document(chatId).get().await()
            val room = roomSnap.toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { if (it.id.isBlank()) it.copy(id = chatId) else it }
                ?: ChatRoom(
                    id = chatId,
                    chatType = ChatType.DIRECT.name,
                    createdBy = uid,
                    memberUids = if (targetProfile.uid == uid) listOf(uid) else listOf(uid, targetProfile.uid).sorted(),
                    adminUids = if (targetProfile.uid == uid) listOf(uid) else listOf(uid, targetProfile.uid).sorted()
                )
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
            sendMessage(
                chatRoom = room,
                senderProfile = senderProfile,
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
                forwardedFrom = forwardedFromLabel.ifBlank { "Kullanıcı" }.take(60),
                sharedStatus = embeddedStatus,
                sharedPost = embeddedPost,
                sharedProfile = embeddedProfile
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "chats/$chatId")
            Result.failure(e)
        }
    }

    private fun replyPreview(msg: ChatMessage): String {
        if (msg.text.isNotBlank()) return msg.text
        return when (msg.messageType) {
            MessageType.IMAGE.name -> "📷 Fotoğraf"
            MessageType.VIDEO.name -> "🎥 Video"
            MessageType.AUDIO.name -> "🎤 Sesli mesaj"
            MessageType.FILE.name -> "📎 ${msg.mediaName.ifBlank { "Dosya" }}"
            MessageType.POLL.name -> "📊 ${msg.pollQuestion.ifBlank { "Anket" }}"
            MessageType.LOCATION.name -> "📍 ${msg.locationTitle.ifBlank { "Konum" }}"
            MessageType.GIF.name -> "🎞️ GIF"
            MessageType.STATUS_SHARE.name -> "📖 Paylaşılan durum"
            MessageType.STATUS_REPLY.name -> "💬 Durum yanıtı"
            MessageType.POST_SHARE.name -> "🖼️ Paylaşılan gönderi"
            MessageType.PROFILE_SHARE.name -> "👤 Paylaşılan profil"
            MessageType.CALL.name -> "📞 ${msg.text.ifBlank { "Sesli arama" }}"
            else -> ""
        }
    }

    suspend fun editMessage(chatId: String, messageId: String, newText: String): Result<Unit> {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Mesaj boş olamaz."))
        val path = "chats/$chatId/messages/$messageId"
        return try {
            val uid = requireUid()
            db.document(path).update(
                mapOf(
                    "text" to trimmed,
                    "edited" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            refreshChatPreviewAfterMutation(chatId, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForEveryone(chatId: String, messageId: String): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            val uid = requireUid()
            db.document(path).update(
                mapOf(
                    "text" to "Bu mesaj silindi",
                    "deletedForEveryone" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            refreshChatPreviewAfterMutation(chatId, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForMe(chatId: String, messageId: String): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            val uid = requireUid()
            db.document(path).update(
                mapOf(
                    "deletedForUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            refreshChatPreviewAfterMutation(chatId, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessagesForMe(chatId: String, messageIds: List<String>): Result<Unit> {
        if (messageIds.isEmpty()) return Result.success(Unit)
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUid()
            messageIds.distinct().chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { msgId ->
                    val ref = db.collection("chats").document(chatId).collection("messages").document(msgId)
                    batch.update(
                        ref,
                        mapOf(
                            "deletedForUids" to FieldValue.arrayUnion(uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            refreshChatPreviewAfterMutation(chatId, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessagesForEveryone(chatId: String, messageIds: List<String>): Result<Unit> {
        if (messageIds.isEmpty()) return Result.success(Unit)
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUid()
            messageIds.distinct().chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { msgId ->
                    val ref = db.collection("chats").document(chatId).collection("messages").document(msgId)
                    batch.update(
                        ref,
                        mapOf(
                            "text" to "Bu mesaj silindi",
                            "deletedForEveryone" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            refreshChatPreviewAfterMutation(chatId, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun refreshChatPreviewAfterMutation(chatId: String, uid: String) {
        runCatching {
            val chatRef = db.collection("chats").document(chatId)
            val roomSnap = chatRef.get().await()
            val room = roomSnap.toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return@runCatching
            val msgsSnap = chatRef.collection("messages")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val messages = msgsSnap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val computed = ChatPreviewHelper.recomputePreviews(room, messages)
            chatRef.update(
                mapOf(
                    "lastMessageText" to computed.lastMessageText,
                    "lastMessageType" to computed.lastMessageType,
                    "lastMessageSenderId" to computed.lastMessageSenderId,
                    "lastMessageAt" to computed.lastMessageAt,
                    "perUserLastMessageText" to computed.perUserLastMessageText,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun toggleStarMessage(chatId: String, message: ChatMessage): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUid()
            val alreadyStarred = uid in message.starredByUids
            db.document(path).update(
                mapOf(
                    "starredByUids" to if (alreadyStarred) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setMessagesStarred(chatId: String, messageIds: List<String>, starred: Boolean): Result<Unit> {
        if (messageIds.isEmpty()) return Result.success(Unit)
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUid()
            messageIds.distinct().chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { msgId ->
                    val ref = db.collection("chats").document(chatId).collection("messages").document(msgId)
                    batch.update(
                        ref,
                        mapOf(
                            "starredByUids" to if (starred) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLiveLocation(
        chatId: String,
        messageId: String,
        latitude: Double,
        longitude: Double,
        address: String
    ): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUid()
            db.document(path).update(
                mapOf(
                    "locationLat" to latitude,
                    "locationLng" to longitude,
                    "locationAddress" to address.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun stopLiveLocation(chatId: String, messageId: String): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUid()
            db.document(path).update(
                mapOf(
                    "locationActive" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(chatId: String, message: ChatMessage, emoji: String): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUid()
            val msgRef = db.document(path)
            db.runTransaction { tx ->
                val snap = tx.get(msgRef)
                if (!snap.exists()) return@runTransaction
                val rawMap = snap.get("reactions") as? Map<*, *>
                val updated = rawMap?.entries
                    ?.associate { (k, v) -> k.toString() to (v?.toString() ?: "") }
                    ?.toMutableMap()
                    ?: mutableMapOf()
                val currentList = updated[uid].orEmpty()
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .toMutableList()
                if (emoji in currentList) {
                    currentList.remove(emoji)
                } else if (currentList.size < 12) {
                    currentList.add(emoji)
                }
                if (currentList.isEmpty()) {
                    updated.remove(uid)
                } else {
                    updated[uid] = currentList.joinToString(",")
                }
                tx.update(
                    msgRef,
                    mapOf(
                        "reactions" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun votePoll(chatId: String, message: ChatMessage, optionIndex: Int): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUid()
            val expiresAtMs = message.pollExpiresAt?.toDate()?.time
            if (expiresAtMs != null && expiresAtMs <= System.currentTimeMillis()) {
                return Result.failure(IllegalStateException("Bu anketin süresi doldu."))
            }
            val votes = message.pollVotes.toMutableMap()
            val currentSelection = votes[uid].orEmpty()
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .toMutableSet()
            if (message.pollAllowMultiple) {
                if (optionIndex in currentSelection) {
                    currentSelection.remove(optionIndex)
                } else {
                    currentSelection.add(optionIndex)
                }
                if (currentSelection.isEmpty()) {
                    votes.remove(uid)
                } else {
                    votes[uid] = currentSelection.sorted().joinToString(",")
                }
            } else {
                if (currentSelection == setOf(optionIndex)) {
                    votes.remove(uid)
                } else {
                    votes[uid] = optionIndex.toString()
                }
            }
            db.document(path).update(
                mapOf(
                    "pollVotes" to votes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markChatRead(chatRoom: ChatRoom, messages: List<ChatMessage>, readReceiptsEnabled: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        val chatRef = db.collection("chats").document(chatRoom.id)
        try {
            val currentUnread = chatRoom.unreadCounts[uid] ?: 0L
            if (currentUnread > 0L) {
                val updated = chatRoom.unreadCounts.toMutableMap()
                updated[uid] = 0L
                chatRef.update(
                    mapOf(
                        "unreadCounts" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            messages.filter { it.senderId != uid }.takeLast(30).forEach { msg ->
                val needsDelivery = uid !in msg.deliveredToUids
                val needsRead = readReceiptsEnabled && uid !in msg.readByUids
                if (needsDelivery || needsRead) {
                    val updates = mutableMapOf<String, Any>(
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (needsDelivery) {
                        updates["deliveredToUids"] = FieldValue.arrayUnion(uid)
                        updates["deliveredAtBy.$uid"] = FieldValue.serverTimestamp()
                    }
                    if (needsRead) {
                        updates["readByUids"] = FieldValue.arrayUnion(uid)
                        updates["readAtBy.$uid"] = FieldValue.serverTimestamp()
                    }
                    chatRef.collection("messages").document(msg.id).update(updates).await()
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, chatRef.path)
        }
    }

    suspend fun setTyping(chatId: String, isTyping: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        try {
            db.collection("chats").document(chatId).update(
                mapOf(
                    "typingUids" to if (isTyping) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
        }
    }

    suspend fun togglePinChat(chatRoom: ChatRoom): Result<Unit> =
        toggleListField(chatRoom.id, "pinnedByUids", requireUid() in chatRoom.pinnedByUids)

    suspend fun toggleArchiveChat(chatRoom: ChatRoom): Result<Unit> =
        toggleListField(chatRoom.id, "archivedByUids", requireUid() in chatRoom.archivedByUids)

    suspend fun toggleMuteChat(chatRoom: ChatRoom): Result<Unit> =
        toggleListField(chatRoom.id, "mutedByUids", requireUid() in chatRoom.mutedByUids)

    suspend fun hideChat(chatId: String): Result<Unit> =
        toggleListField(chatId, "hiddenByUids", false)

    suspend fun addGroupMember(chatRoom: ChatRoom, profile: PublicProfile): Result<Unit> {
        val path = "chats/${chatRoom.id}"
        return try {
            requireUid()
            val updatedSummaries = chatRoom.memberSummaries.toMutableMap()
            updatedSummaries[profile.uid] = buildSummary(profile)
            db.document(path).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(profile.uid),
                    "leftMemberUids" to FieldValue.arrayRemove(profile.uid),
                    "memberSummaries" to updatedSummaries,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeGroupMember(chatRoom: ChatRoom, targetUid: String): Result<Unit> {
        val path = "chats/${chatRoom.id}"
        return try {
            val uid = requireUid()
            val docRef = db.document(path)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val data = snap.data ?: throw IllegalStateException("Grup bulunamadı.")
                val currentAdmins = (data["adminUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val currentMembers = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                if (uid !in currentAdmins) {
                    throw IllegalStateException("Yalnızca grup yöneticileri üye çıkarabilir.")
                }
                if (targetUid == uid) {
                    throw IllegalArgumentException("Kendinizi atmak yerine gruptan ayrıl seçeneğini kullanın.")
                }
                if (targetUid !in currentMembers) {
                    return@runTransaction
                }
                val nextMembers = currentMembers.filter { it != targetUid }
                val nextAdmins = currentAdmins.filter { it != targetUid }.ifEmpty { listOf(uid) }
                val currentSummaries = (data["memberSummaries"] as? Map<*, *>)
                    ?.entries
                    ?.mapNotNull { (k, v) -> (k as? String)?.let { key -> key to v } }
                    ?.toMap()
                    ?.toMutableMap()
                    ?: mutableMapOf()
                currentSummaries.remove(targetUid)

                val currentUnread = (data["unreadCounts"] as? Map<*, *>)
                    ?.entries
                    ?.mapNotNull { (k, v) -> (k as? String)?.let { key -> key to v } }
                    ?.toMap()
                    ?.toMutableMap()
                    ?: mutableMapOf()
                currentUnread.remove(targetUid)

                tx.update(
                    docRef,
                    mapOf(
                        "memberUids" to nextMembers,
                        "adminUids" to nextAdmins,
                        "memberSummaries" to currentSummaries,
                        "unreadCounts" to currentUnread,
                        "pinnedByUids" to (((data["pinnedByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - targetUid),
                        "archivedByUids" to (((data["archivedByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - targetUid),
                        "mutedByUids" to (((data["mutedByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - targetUid),
                        "hiddenByUids" to (((data["hiddenByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - targetUid),
                        "typingUids" to (((data["typingUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - targetUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveGroup(chatRoom: ChatRoom, deleteMessagesForMe: Boolean = false): Result<Unit> {
        val path = "chats/${chatRoom.id}"
        return try {
            val uid = requireUid()
            val docRef = db.document(path)

            if (deleteMessagesForMe) {
                val msgSnaps = docRef.collection("messages")
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
                val toDeleteIds = msgSnaps.documents.mapNotNull { msgDoc ->
                    val deletedFor = (msgDoc.get("deletedForUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    if (uid !in deletedFor) msgDoc.id else null
                }
                toDeleteIds.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { msgId ->
                        batch.update(
                            docRef.collection("messages").document(msgId),
                            mapOf(
                                "deletedForUids" to FieldValue.arrayUnion(uid),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().await()
                }
            }

            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val data = snap.data ?: return@runTransaction
                val chatType = data["chatType"] as? String ?: ChatType.DIRECT.name
                if (chatType != ChatType.GROUP.name) {
                    throw IllegalStateException("Yalnızca grup sohbetlerinden ayrılabilirsiniz.")
                }
                val currentMembers = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val currentLeftMembers = (data["leftMemberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

                if (uid !in currentMembers && uid !in currentLeftMembers) {
                    return@runTransaction
                }

                val remainingMembers = currentMembers.filter { it != uid }
                val nextLeftMembers = if (deleteMessagesForMe) {
                    currentLeftMembers.filter { it != uid }
                } else {
                    (currentLeftMembers + uid).distinct()
                }

                if (remainingMembers.isEmpty() && nextLeftMembers.isEmpty()) {
                    tx.delete(docRef)
                    return@runTransaction
                }

                val currentAdmins = (data["adminUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val nextAdmins = if (remainingMembers.isEmpty()) {
                    emptyList()
                } else {
                    currentAdmins.filter { it != uid }.ifEmpty { listOf(remainingMembers.first()) }
                }

                val currentSummaries = (data["memberSummaries"] as? Map<*, *>)
                    ?.entries
                    ?.mapNotNull { (k, v) -> (k as? String)?.let { key -> key to v } }
                    ?.toMap()
                    ?.toMutableMap()
                    ?: mutableMapOf()
                currentSummaries.remove(uid)

                val currentUnread = (data["unreadCounts"] as? Map<*, *>)
                    ?.entries
                    ?.mapNotNull { (k, v) -> (k as? String)?.let { key -> key to v } }
                    ?.toMap()
                    ?.toMutableMap()
                    ?: mutableMapOf()
                currentUnread.remove(uid)

                tx.update(
                    docRef,
                    mapOf(
                        "memberUids" to remainingMembers,
                        "leftMemberUids" to nextLeftMembers,
                        "adminUids" to nextAdmins,
                        "memberSummaries" to currentSummaries,
                        "unreadCounts" to currentUnread,
                        "pinnedByUids" to (((data["pinnedByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - uid),
                        "archivedByUids" to (((data["archivedByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - uid),
                        "mutedByUids" to (((data["mutedByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - uid),
                        "hiddenByUids" to (((data["hiddenByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - uid),
                        "typingUids" to (((data["typingUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeLeftGroupFromList(chatRoom: ChatRoom): Result<Unit> {
        val path = "chats/${chatRoom.id}"
        return try {
            val uid = requireUid()
            val docRef = db.document(path)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val data = snap.data ?: return@runTransaction
                val currentMembers = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val currentLeft = (data["leftMemberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                if (uid in currentMembers || uid !in currentLeft) {
                    return@runTransaction
                }
                val nextLeft = currentLeft.filter { it != uid }
                if (currentMembers.isEmpty() && nextLeft.isEmpty()) {
                    tx.delete(docRef)
                } else {
                    tx.update(
                        docRef,
                        mapOf(
                            "leftMemberUids" to nextLeft,
                            "pinnedByUids" to (((data["pinnedByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - uid),
                            "archivedByUids" to (((data["archivedByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - uid),
                            "mutedByUids" to (((data["mutedByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - uid),
                            "hiddenByUids" to (((data["hiddenByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()) - uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureGroupInviteLink(chatRoom: ChatRoom): Result<String> {
        val chatPath = "chats/${chatRoom.id}"
        return try {
            val uid = requireUid()
            if (chatRoom.chatType != ChatType.GROUP.name) {
                return Result.failure(IllegalStateException("Yalnızca grup sohbetleri için davet bağlantısı oluşturulabilir."))
            }
            if (uid !in chatRoom.adminUids) {
                return Result.failure(IllegalStateException("Yalnızca grup yöneticileri davet bağlantısı oluşturabilir."))
            }
            val chatSnap = db.document(chatPath).get().await()
            val currentName = (chatSnap.getString("groupName") ?: chatRoom.groupName).ifBlank { "Grup" }.take(80)
            val currentDesc = (chatSnap.getString("groupDescription") ?: chatRoom.groupDescription).take(300)
            val currentPhoto = (chatSnap.getString("groupPhotoUrl") ?: chatRoom.groupPhotoUrl)
                .takeIf { it.length <= 350000 }
                .orEmpty()
            val memberCount = ((chatSnap.get("memberUids") as? List<*>)?.size ?: chatRoom.memberUids.size).coerceIn(0, 50)
            val existingCode = chatSnap.getString("inviteCode").orEmpty().trim()
            if (existingCode.length >= 8) {
                val inviteRef = db.collection("group_invites").document(existingCode)
                val inviteSnap = inviteRef.get().await()
                if (inviteSnap.exists() && inviteSnap.getBoolean("active") == true) {
                    runCatching {
                        inviteRef.update(
                            mapOf(
                                "groupName" to currentName,
                                "groupDescription" to currentDesc,
                                "groupPhotoUrl" to currentPhoto,
                                "memberCount" to memberCount,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    return Result.success(existingCode)
                }
            }
            val newCode = GroupInviteUtils.generateInviteCode()
            val invitePayload = mapOf(
                "inviteCode" to newCode,
                "chatId" to chatRoom.id,
                "groupName" to currentName,
                "groupDescription" to currentDesc,
                "groupPhotoUrl" to currentPhoto,
                "createdBy" to uid,
                "memberCount" to memberCount,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("group_invites").document(newCode).set(invitePayload).await()
            db.document(chatPath).update(
                mapOf(
                    "inviteCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, chatPath)
            Result.failure(e)
        }
    }

    suspend fun regenerateGroupInviteLink(chatRoom: ChatRoom): Result<String> {
        val chatPath = "chats/${chatRoom.id}"
        return try {
            val uid = requireUid()
            if (chatRoom.chatType != ChatType.GROUP.name) {
                return Result.failure(IllegalStateException("Yalnızca grup sohbetleri için davet bağlantısı yenilenebilir."))
            }
            if (uid !in chatRoom.adminUids) {
                return Result.failure(IllegalStateException("Yalnızca grup yöneticileri davet bağlantısını yenileyebilir."))
            }
            val chatSnap = db.document(chatPath).get().await()
            val oldCode = chatSnap.getString("inviteCode").orEmpty().trim()
            val currentName = (chatSnap.getString("groupName") ?: chatRoom.groupName).ifBlank { "Grup" }.take(80)
            val currentDesc = (chatSnap.getString("groupDescription") ?: chatRoom.groupDescription).take(300)
            val currentPhoto = (chatSnap.getString("groupPhotoUrl") ?: chatRoom.groupPhotoUrl)
                .takeIf { it.length <= 350000 }
                .orEmpty()
            val memberCount = ((chatSnap.get("memberUids") as? List<*>)?.size ?: chatRoom.memberUids.size).coerceIn(0, 50)

            val newCode = GroupInviteUtils.generateInviteCode()
            val invitePayload = mapOf(
                "inviteCode" to newCode,
                "chatId" to chatRoom.id,
                "groupName" to currentName,
                "groupDescription" to currentDesc,
                "groupPhotoUrl" to currentPhoto,
                "createdBy" to uid,
                "memberCount" to memberCount,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("group_invites").document(newCode).set(invitePayload).await()
            db.document(chatPath).update(
                mapOf(
                    "inviteCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (oldCode.length >= 8 && oldCode != newCode) {
                runCatching {
                    db.collection("group_invites").document(oldCode).update(
                        mapOf(
                            "active" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, chatPath)
            Result.failure(e)
        }
    }

    suspend fun revokeGroupInviteLink(chatRoom: ChatRoom): Result<Unit> {
        val chatPath = "chats/${chatRoom.id}"
        return try {
            val uid = requireUid()
            if (chatRoom.chatType != ChatType.GROUP.name) {
                return Result.failure(IllegalStateException("Yalnızca grup sohbetlerinde davet bağlantısı kaldırılabilir."))
            }
            if (uid !in chatRoom.adminUids) {
                return Result.failure(IllegalStateException("Yalnızca grup yöneticileri davet bağlantısını kaldırabilir."))
            }
            val chatSnap = db.document(chatPath).get().await()
            val oldCode = chatSnap.getString("inviteCode").orEmpty().trim()
            db.document(chatPath).update(
                mapOf(
                    "inviteCode" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (oldCode.length >= 8) {
                runCatching {
                    db.collection("group_invites").document(oldCode).update(
                        mapOf(
                            "active" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, chatPath)
            Result.failure(e)
        }
    }

    suspend fun lookupGroupInvite(rawInput: String): Result<GroupInvite> {
        val code = GroupInviteUtils.extractInviteCode(rawInput)
            ?: return Result.failure(IllegalArgumentException("Geçersiz grup davet bağlantısı."))
        val path = "group_invites/$code"
        return try {
            requireUid()
            val snap = db.document(path).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Bu davet bağlantısı bulunamadı."))
            }
            val invite = snap.toObject(GroupInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { if (it.id.isBlank()) it.copy(id = code) else it }
                ?: return Result.failure(IllegalStateException("Davet bilgileri okunamadı."))
            if (!invite.active) {
                return Result.failure(IllegalStateException("Bu davet bağlantısı artık aktif değil."))
            }
            Result.success(invite)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun joinGroupByInvite(inviteCode: String, currentProfile: PublicProfile): Result<String> {
        val code = GroupInviteUtils.extractInviteCode(inviteCode)
            ?: return Result.failure(IllegalArgumentException("Geçersiz grup davet bağlantısı."))
        val invitePath = "group_invites/$code"
        return try {
            val uid = requireUid()
            val inviteSnap = db.document(invitePath).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalStateException("Grup davet bağlantısı bulunamadı."))
            }
            val invite = inviteSnap.toObject(GroupInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Davet bilgileri okunamadı."))
            if (!invite.active || invite.chatId.isBlank()) {
                return Result.failure(IllegalStateException("Bu davet bağlantısı devre dışı bırakılmış."))
            }

            val chatRef = db.collection("chats").document(invite.chatId)
            db.runTransaction { tx ->
                val chatSnap = tx.get(chatRef)
                val data = chatSnap.data ?: throw IllegalStateException("Grup artık mevcut değil.")
                val chatType = data["chatType"] as? String ?: ChatType.DIRECT.name
                if (chatType != ChatType.GROUP.name) {
                    throw IllegalStateException("Bu bağlantı bir grup sohbetine ait değil.")
                }
                val currentMembers = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val currentLeftMembers = (data["leftMemberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val currentHidden = (data["hiddenByUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val currentAdmins = (data["adminUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

                val currentSummaries = (data["memberSummaries"] as? Map<*, *>)
                    ?.entries
                    ?.mapNotNull { (k, v) -> (k as? String)?.let { key -> key to v } }
                    ?.toMap()
                    ?.toMutableMap()
                    ?: mutableMapOf()
                currentSummaries[uid] = buildSummary(currentProfile)

                val currentUnread = (data["unreadCounts"] as? Map<*, *>)
                    ?.entries
                    ?.mapNotNull { (k, v) -> (k as? String)?.let { key -> key to v } }
                    ?.toMap()
                    ?.toMutableMap()
                    ?: mutableMapOf()

                if (uid in currentMembers) {
                    tx.update(
                        chatRef,
                        mapOf(
                            "leftMemberUids" to currentLeftMembers.filter { it != uid },
                            "hiddenByUids" to currentHidden.filter { it != uid },
                            "memberSummaries" to currentSummaries,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    return@runTransaction
                }

                val activeRoomCode = (data["inviteCode"] as? String).orEmpty().trim()
                if (activeRoomCode != code) {
                    throw IllegalStateException("Bu davet bağlantısı yenilenmiş veya iptal edilmiş.")
                }
                if (currentMembers.size >= 50) {
                    throw IllegalStateException("Bu grup maksimum 50 üye sınırına ulaşmış.")
                }

                val nextMembers = (currentMembers + uid).distinct()
                val nextLeft = currentLeftMembers.filter { it != uid }
                val nextAdmins = if (currentAdmins.isEmpty()) listOf(uid) else currentAdmins
                currentUnread[uid] = 0L

                tx.update(
                    chatRef,
                    mapOf(
                        "memberUids" to nextMembers,
                        "leftMemberUids" to nextLeft,
                        "adminUids" to nextAdmins,
                        "memberSummaries" to currentSummaries,
                        "unreadCounts" to currentUnread,
                        "hiddenByUids" to currentHidden.filter { it != uid },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(invite.chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, invitePath)
            Result.failure(e)
        }
    }

    suspend fun updateGroupDetails(
        chatRoom: ChatRoom,
        groupName: String,
        groupDescription: String,
        groupPhotoUrl: String
    ): Result<Unit> {
        val path = "chats/${chatRoom.id}"
        val trimmedName = groupName.trim()
        if (trimmedName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Grup adı boş olamaz."))
        }
        return try {
            val uid = requireUid()
            if (uid !in chatRoom.adminUids) {
                return Result.failure(IllegalStateException("Yalnızca grup yöneticileri grup bilgilerini düzenleyebilir."))
            }
            val cleanName = trimmedName.take(80)
            val cleanDesc = groupDescription.trim().take(300)
            val cleanPhoto = groupPhotoUrl.takeIf { it.length <= 350000 }.orEmpty()
            db.document(path).update(
                mapOf(
                    "groupName" to cleanName,
                    "groupDescription" to cleanDesc,
                    "groupPhotoUrl" to cleanPhoto,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val inviteCode = chatRoom.inviteCode.trim()
            if (inviteCode.length >= 8) {
                runCatching {
                    db.collection("group_invites").document(inviteCode).update(
                        mapOf(
                            "groupName" to cleanName,
                            "groupDescription" to cleanDesc,
                            "groupPhotoUrl" to cleanPhoto,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setOnlyAdminsCanMessage(
        chatRoom: ChatRoom,
        onlyAdminsCanMessage: Boolean
    ): Result<Unit> {
        val path = "chats/${chatRoom.id}"
        return try {
            val uid = requireUid()
            if (uid !in chatRoom.adminUids) {
                return Result.failure(IllegalStateException("Yalnızca grup yöneticileri mesaj ayarını değiştirebilir."))
            }
            db.document(path).update(
                mapOf(
                    "onlyAdminsCanMessage" to onlyAdminsCanMessage,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setOnlyAdminsCanCall(
        chatRoom: ChatRoom,
        onlyAdminsCanCall: Boolean
    ): Result<Unit> {
        val path = "chats/${chatRoom.id}"
        return try {
            val uid = requireUid()
            if (uid !in chatRoom.adminUids) {
                return Result.failure(IllegalStateException("Yalnızca grup yöneticileri arama ayarını değiştirebilir."))
            }
            db.document(path).update(
                mapOf(
                    "onlyAdminsCanCall" to onlyAdminsCanCall,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun transferGroupAdmin(
        chatRoom: ChatRoom,
        newAdminUid: String
    ): Result<Unit> {
        val path = "chats/${chatRoom.id}"
        return try {
            val uid = requireUid()
            if (uid !in chatRoom.adminUids) {
                return Result.failure(IllegalStateException("Yalnızca grup yöneticisi yöneticiliği devredebilir."))
            }
            if (newAdminUid !in chatRoom.memberUids) {
                return Result.failure(IllegalArgumentException("Seçilen kullanıcı grubun üyesi değil."))
            }
            if (newAdminUid == uid) {
                return Result.failure(IllegalArgumentException("Zaten bu grubun yöneticisisiniz."))
            }
            db.document(path).update(
                mapOf(
                    "adminUids" to listOf(newAdminUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun toggleListField(chatId: String, field: String, currentlyPresent: Boolean): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            val uid = requireUid()
            db.document(path).update(
                mapOf(
                    field to if (currentlyPresent) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
