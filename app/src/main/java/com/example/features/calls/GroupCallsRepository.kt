package com.example.features.calls

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.CallIceCandidate
import com.example.core.model.CallMediaType
import com.example.core.model.ChatRoom
import com.example.core.model.GroupCallPeerSignal
import com.example.core.model.GroupCallStatus
import com.example.core.model.GroupVoiceCall
import com.example.core.model.MessageType
import com.example.core.model.NotificationType
import com.example.core.model.PublicProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GroupCallsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Oturum açık değil.")

    private fun pairId(uidA: String, uidB: String): String {
        val sorted = listOf(uidA, uidB).sorted()
        return "${sorted[0]}__${sorted[1]}"
    }

    private fun buildProfileSummary(profile: PublicProfile): Map<String, Any> = mapOf(
        "displayName" to profile.displayName.ifBlank { profile.username }.ifBlank { "Kullanıcı" }.take(60),
        "username" to profile.username.ifBlank { "kullanici" }.take(30),
        "photoUrl" to profile.photoUrl.takeIf { it.length <= 350000 }.orEmpty()
    )

    private fun buildSummaryFromRaw(uid: String, raw: Map<String, Any?>?): Map<String, Any> = mapOf(
        "displayName" to ((raw?.get("displayName") as? String)?.ifBlank { null }
            ?: (raw?.get("username") as? String)?.ifBlank { null }
            ?: uid.take(8)).take(60),
        "username" to ((raw?.get("username") as? String).orEmpty()).take(30),
        "photoUrl" to ((raw?.get("photoUrl") as? String)?.takeIf { it.length <= 350000 }.orEmpty())
    )

    fun observeActiveGroupCallsForUser(uid: String): Flow<List<GroupVoiceCall>> {
        if (uid.isBlank()) return flowOf(emptyList())
        return db.collection("group_calls")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(GroupVoiceCall::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.status == GroupCallStatus.RINGING.name || it.status == GroupCallStatus.ACTIVE.name }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
    }

    fun observeGroupCallById(callId: String): Flow<GroupVoiceCall?> {
        if (callId.isBlank()) return flowOf(null)
        return db.collection("group_calls").document(callId)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(GroupVoiceCall::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
    }

    fun observePeerSignals(callId: String): Flow<List<GroupCallPeerSignal>> {
        if (callId.isBlank()) return flowOf(emptyList())
        return db.collection("group_calls").document(callId)
            .collection("peers")
            .snapshots()
            .map { snap ->
                snap.toObjects(GroupCallPeerSignal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
    }

    fun observeIceCandidates(callId: String): Flow<List<CallIceCandidate>> {
        if (callId.isBlank()) return flowOf(emptyList())
        return db.collection("group_calls").document(callId)
            .collection("candidates")
            .snapshots()
            .map { snap ->
                snap.toObjects(CallIceCandidate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
    }

    suspend fun createGroupCall(
        chatRoom: ChatRoom,
        starter: PublicProfile,
        directoryProfiles: List<PublicProfile>,
        mediaType: CallMediaType = CallMediaType.AUDIO
    ): Result<GroupVoiceCall> {
        val uid = requireUid()
        if (chatRoom.onlyAdminsCanCall && uid !in chatRoom.adminUids) {
            return Result.failure(IllegalStateException("Bu grupta yalnızca yöneticiler arama başlatabilir."))
        }
        val participants = chatRoom.memberUids.distinct().ifEmpty { listOf(uid) }.take(50)
        val profileByUid = directoryProfiles.associateBy { it.uid }
        val summaries = mutableMapOf<String, Map<String, Any>>()
        participants.forEach { memberUid ->
            summaries[memberUid] = when {
                memberUid == uid -> buildProfileSummary(starter.copy(uid = uid))
                profileByUid.containsKey(memberUid) -> buildProfileSummary(profileByUid.getValue(memberUid))
                else -> buildSummaryFromRaw(memberUid, chatRoom.memberSummaries[memberUid])
            }
        }
        val docRef = db.collection("group_calls").document()
        return try {
            val isVideo = mediaType == CallMediaType.VIDEO
            val starterDisplay = starter.displayName.ifBlank { starter.username }.ifBlank { "Kullanıcı" }.take(60)
            val safeGroupName = chatRoom.groupName.ifBlank { "Grup Araması" }.take(80)
            val payload = hashMapOf<String, Any?>(
                "chatId" to chatRoom.id,
                "groupName" to safeGroupName,
                "groupPhotoUrl" to chatRoom.groupPhotoUrl.takeIf { it.length <= 350000 }.orEmpty(),
                "starterUid" to uid,
                "starterUsername" to starter.username.take(30),
                "starterDisplayName" to starterDisplay,
                "starterPhotoUrl" to starter.photoUrl.takeIf { it.length <= 350000 }.orEmpty(),
                "mediaType" to mediaType.name,
                "participantUids" to participants,
                "joinedUids" to listOf(uid),
                "declinedUids" to emptyList<String>(),
                "memberSummaries" to summaries,
                "status" to GroupCallStatus.ACTIVE.name,
                "durationSec" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            logGroupCallInChat(
                callId = docRef.id,
                chatRoom = chatRoom,
                starter = starter.copy(uid = uid),
                participants = participants,
                mediaType = mediaType
            )
            notifyInvitedParticipants(
                callId = docRef.id,
                chatId = chatRoom.id,
                groupName = safeGroupName,
                actor = starter.copy(uid = uid),
                recipientUids = participants.filter { it != uid },
                mediaType = mediaType,
                isVideo = isVideo
            )

            Result.success(
                GroupVoiceCall(
                    id = docRef.id,
                    chatId = chatRoom.id,
                    groupName = safeGroupName,
                    groupPhotoUrl = chatRoom.groupPhotoUrl.takeIf { it.length <= 350000 }.orEmpty(),
                    starterUid = uid,
                    starterUsername = starter.username.take(30),
                    starterDisplayName = starterDisplay,
                    starterPhotoUrl = starter.photoUrl.takeIf { it.length <= 350000 }.orEmpty(),
                    mediaType = mediaType.name,
                    participantUids = participants,
                    joinedUids = listOf(uid),
                    declinedUids = emptyList(),
                    memberSummaries = summaries,
                    status = GroupCallStatus.ACTIVE.name
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Creates a multi-party call not bound to an existing GROUP chat (e.g. upgrading a 1-to-1 call
     * by adding more participants).
     */
    suspend fun createAdHocGroupCall(
        starter: PublicProfile,
        invitedProfiles: List<PublicProfile>,
        title: String,
        mediaType: CallMediaType = CallMediaType.AUDIO
    ): Result<GroupVoiceCall> {
        val uid = requireUid()
        val uniqueInvited = invitedProfiles.filter { it.uid.isNotBlank() && it.uid != uid }.distinctBy { it.uid }
        if (uniqueInvited.isEmpty()) {
            return Result.failure(IllegalArgumentException("Aramaya eklenecek en az bir kişi seçin."))
        }
        val docRef = db.collection("group_calls").document()
        val participants = (listOf(uid) + uniqueInvited.map { it.uid }).distinct().take(50)
        val summaries = mutableMapOf<String, Map<String, Any>>()
        summaries[uid] = buildProfileSummary(starter.copy(uid = uid))
        uniqueInvited.forEach { profile ->
            summaries[profile.uid] = buildProfileSummary(profile)
        }
        val adHocChatId = "adhoc_${docRef.id}".take(128)
        val safeName = title.ifBlank {
            if (mediaType == CallMediaType.VIDEO) "Grup Görüntülü Araması" else "Grup Sesli Araması"
        }.take(80)
        val starterDisplay = starter.displayName.ifBlank { starter.username }.ifBlank { "Kullanıcı" }.take(60)
        return try {
            val payload = hashMapOf<String, Any?>(
                "chatId" to adHocChatId,
                "groupName" to safeName,
                "groupPhotoUrl" to "",
                "starterUid" to uid,
                "starterUsername" to starter.username.take(30),
                "starterDisplayName" to starterDisplay,
                "starterPhotoUrl" to starter.photoUrl.takeIf { it.length <= 350000 }.orEmpty(),
                "mediaType" to mediaType.name,
                "participantUids" to participants,
                "joinedUids" to listOf(uid),
                "declinedUids" to emptyList<String>(),
                "memberSummaries" to summaries,
                "status" to GroupCallStatus.ACTIVE.name,
                "durationSec" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            notifyInvitedParticipants(
                callId = docRef.id,
                chatId = adHocChatId,
                groupName = safeName,
                actor = starter.copy(uid = uid),
                recipientUids = uniqueInvited.map { it.uid },
                mediaType = mediaType,
                isVideo = mediaType == CallMediaType.VIDEO
            )
            Result.success(
                GroupVoiceCall(
                    id = docRef.id,
                    chatId = adHocChatId,
                    groupName = safeName,
                    starterUid = uid,
                    starterUsername = starter.username.take(30),
                    starterDisplayName = starterDisplay,
                    starterPhotoUrl = starter.photoUrl.takeIf { it.length <= 350000 }.orEmpty(),
                    mediaType = mediaType.name,
                    participantUids = participants,
                    joinedUids = listOf(uid),
                    declinedUids = emptyList(),
                    memberSummaries = summaries,
                    status = GroupCallStatus.ACTIVE.name
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addParticipantsToGroupCall(
        call: GroupVoiceCall,
        inviter: PublicProfile,
        newProfiles: List<PublicProfile>
    ): Result<List<PublicProfile>> {
        val uid = requireUid()
        val additions = newProfiles
            .filter { it.uid.isNotBlank() && it.uid != uid && it.uid !in call.participantUids }
            .distinctBy { it.uid }
        if (additions.isEmpty()) {
            return Result.success(emptyList())
        }
        val path = "group_calls/${call.id}"
        return try {
            val updatedParticipants = (call.participantUids + additions.map { it.uid }).distinct().take(50)
            val updatedSummaries = call.memberSummaries.toMutableMap()
            additions.forEach { profile ->
                updatedSummaries[profile.uid] = buildProfileSummary(profile)
            }
            val updatedDeclined = call.declinedUids.filterNot { d -> additions.any { it.uid == d } }
            db.document(path).update(
                mapOf(
                    "participantUids" to updatedParticipants,
                    "memberSummaries" to updatedSummaries,
                    "declinedUids" to updatedDeclined,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val mediaType = if (call.mediaType.equals(CallMediaType.VIDEO.name, ignoreCase = true)) {
                CallMediaType.VIDEO
            } else {
                CallMediaType.AUDIO
            }
            notifyInvitedParticipants(
                callId = call.id,
                chatId = call.chatId,
                groupName = call.groupName.ifBlank { "Grup Araması" },
                actor = inviter.copy(uid = uid),
                recipientUids = additions.map { it.uid },
                mediaType = mediaType,
                isVideo = mediaType == CallMediaType.VIDEO
            )
            Result.success(additions)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun notifyInvitedParticipants(
        callId: String,
        chatId: String,
        groupName: String,
        actor: PublicProfile,
        recipientUids: List<String>,
        mediaType: CallMediaType,
        isVideo: Boolean
    ) {
        val actorDisplay = actor.displayName.ifBlank { actor.username }.ifBlank { "Kullanıcı" }.take(60)
        val body = if (isVideo) {
            "📹 $actorDisplay seni görüntülü grup aramasına davet etti"
        } else {
            "📞 $actorDisplay seni sesli grup aramasına davet etti"
        }.take(300)
        val safeTarget = chatId.take(128)
        recipientUids.forEach { recipientUid ->
            if (recipientUid == actor.uid) return@forEach
            runCatching {
                val notifId = "gcall_${callId}_${recipientUid}".take(120)
                db.collection("notifications").document(notifId).set(
                    mapOf(
                        "recipientUid" to recipientUid,
                        "actorUid" to actor.uid,
                        "actorUsername" to actor.username.take(60),
                        "actorDisplayName" to actorDisplay,
                        "actorPhotoUrl" to actor.photoUrl.takeIf { it.length <= 350000 }.orEmpty(),
                        "type" to NotificationType.VOICE_CALL.name,
                        "title" to groupName.take(120),
                        "body" to body,
                        "targetId" to safeTarget,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    private suspend fun logGroupCallInChat(
        callId: String,
        chatRoom: ChatRoom,
        starter: PublicProfile,
        participants: List<String>,
        mediaType: CallMediaType
    ) {
        val isVideo = mediaType == CallMediaType.VIDEO
        val starterDisplay = starter.displayName.ifBlank { starter.username }.ifBlank { "Kullanıcı" }.take(60)
        val text = if (isVideo) "Grup görüntülü araması başladı" else "Grup sesli araması başladı"
        val emoji = if (isVideo) "📹" else "📞"
        runCatching {
            val chatRef = db.collection("chats").document(chatRoom.id)
            chatRef.collection("messages").document("gcall_$callId").set(
                mapOf(
                    "chatId" to chatRoom.id,
                    "senderId" to starter.uid,
                    "senderName" to starterDisplay,
                    "memberUids" to participants,
                    "text" to text,
                    "messageType" to MessageType.CALL.name,
                    "mediaName" to "RINGING",
                    "mediaUrl" to mediaType.name,
                    "mediaDurationSec" to 0L,
                    "reactions" to emptyMap<String, String>(),
                    "deliveredToUids" to listOf(starter.uid),
                    "deliveredAtBy" to emptyMap<String, Any>(),
                    "readByUids" to listOf(starter.uid),
                    "readAtBy" to emptyMap<String, Any>(),
                    "starredByUids" to emptyList<String>(),
                    "deletedForUids" to emptyList<String>(),
                    "deletedForEveryone" to false,
                    "edited" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            chatRef.update(
                mapOf(
                    "lastMessageText" to "$emoji $text",
                    "perUserLastMessageText" to emptyMap<String, String>(),
                    "lastMessageType" to MessageType.CALL.name,
                    "lastMessageSenderId" to starter.uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun joinGroupCall(callId: String): Result<Unit> {
        val uid = requireUid()
        val path = "group_calls/$callId"
        return try {
            db.document(path).update(
                mapOf(
                    "joinedUids" to FieldValue.arrayUnion(uid),
                    "declinedUids" to FieldValue.arrayRemove(uid),
                    "status" to GroupCallStatus.ACTIVE.name,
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

    suspend fun declineGroupCall(callId: String): Result<Unit> {
        val uid = requireUid()
        val path = "group_calls/$callId"
        return try {
            db.document(path).update(
                mapOf(
                    "declinedUids" to FieldValue.arrayUnion(uid),
                    "joinedUids" to FieldValue.arrayRemove(uid),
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

    suspend fun leaveGroupCall(
        call: GroupVoiceCall,
        durationSec: Long
    ): Result<Unit> {
        val uid = requireUid()
        val path = "group_calls/${call.id}"
        return try {
            val remaining = call.joinedUids.filter { it != uid }
            val updates = mutableMapOf<String, Any>(
                "joinedUids" to remaining,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val safeDuration = durationSec.coerceIn(0L, 86400L)
            val endCall = remaining.isEmpty()
            if (endCall) {
                updates["status"] = GroupCallStatus.ENDED.name
                updates["durationSec"] = safeDuration
                updates["endedAt"] = FieldValue.serverTimestamp()
            }
            db.document(path).update(updates).await()

            if (endCall && !call.chatId.startsWith("adhoc_")) {
                val isVideo = call.mediaType.equals(CallMediaType.VIDEO.name, ignoreCase = true)
                val kind = if (isVideo) "Grup görüntülü araması" else "Grup sesli araması"
                val summary = if (safeDuration > 0L) "$kind • ${formatCallDuration(safeDuration)}" else "$kind sonlandı"
                val emoji = if (isVideo) "📹" else "📞"
                runCatching {
                    db.collection("chats").document(call.chatId)
                        .collection("messages").document("gcall_${call.id}")
                        .update(
                            mapOf(
                                "text" to summary,
                                "mediaName" to "ENDED",
                                "mediaUrl" to call.mediaType,
                                "mediaDurationSec" to safeDuration.coerceIn(0L, 3600L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
                runCatching {
                    val chatRef = db.collection("chats").document(call.chatId)
                    val snap = chatRef.get().await()
                    if (snap.exists() && snap.getString("lastMessageType") == MessageType.CALL.name) {
                        chatRef.update(
                            mapOf(
                                "lastMessageText" to "$emoji $summary",
                                "perUserLastMessageText" to emptyMap<String, String>(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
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

    suspend fun upsertPeerOffer(callId: String, fromUid: String, toUid: String, offerSdp: String): Result<Unit> {
        val docId = pairId(fromUid, toUid)
        val path = "group_calls/$callId/peers/$docId"
        return try {
            db.document(path).set(
                mapOf(
                    "fromUid" to fromUid,
                    "toUid" to toUid,
                    "offerSdp" to offerSdp.take(59000),
                    "answerSdp" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertPeerAnswer(callId: String, fromUid: String, toUid: String, answerSdp: String): Result<Unit> {
        val docId = pairId(fromUid, toUid)
        val path = "group_calls/$callId/peers/$docId"
        return try {
            db.document(path).set(
                mapOf(
                    "fromUid" to fromUid,
                    "toUid" to toUid,
                    "answerSdp" to answerSdp.take(59000),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addIceCandidate(
        callId: String,
        targetUid: String,
        sdpMid: String?,
        sdpMLineIndex: Int,
        candidate: String
    ): Result<Unit> {
        val uid = requireUid()
        val colRef = db.collection("group_calls").document(callId).collection("candidates")
        return try {
            colRef.add(
                mapOf(
                    "senderUid" to uid,
                    // Prefix sdpMid with targetUid so each peer only processes ICE candidates meant for them
                    "sdpMid" to "$targetUid|${sdpMid.orEmpty()}".take(128),
                    "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 16),
                    "candidate" to candidate.take(4096),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, colRef.path)
            Result.failure(e)
        }
    }
}
