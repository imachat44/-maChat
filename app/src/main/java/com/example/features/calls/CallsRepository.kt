package com.example.features.calls

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.CallIceCandidate
import com.example.core.model.CallMediaType
import com.example.core.model.CallStatus
import com.example.core.model.ChatType
import com.example.core.model.MessageType
import com.example.core.model.NotificationType
import com.example.core.model.PublicProfile
import com.example.core.model.VoiceCall
import com.example.core.model.WhoCanCall
import com.example.core.model.safeEnum
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CallsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Oturum açık değil.")

    private fun directChatId(uidA: String, uidB: String): String {
        val sorted = listOf(uidA, uidB).sorted()
        return "dm_${sorted[0]}_${sorted[1]}"
    }

    private fun buildProfileSummary(profile: PublicProfile): Map<String, Any> = mapOf(
        "displayName" to profile.displayName.ifBlank { profile.username }.ifBlank { "Kullanıcı" }.take(60),
        "username" to profile.username.ifBlank { "kullanici" }.take(30),
        "photoUrl" to profile.photoUrl.takeIf { it.length <= 350000 }.orEmpty(),
        "onlineNow" to profile.onlineNow
    )

    private fun callChatSummaryText(
        status: CallStatus,
        durationSec: Long,
        mediaType: CallMediaType = CallMediaType.AUDIO
    ): String {
        val isVideo = mediaType == CallMediaType.VIDEO
        val kind = if (isVideo) "Görüntülü arama" else "Sesli arama"
        return when (status) {
            CallStatus.RINGING -> if (isVideo) "Görüntülü arama yapılıyor..." else "Sesli arama yapılıyor..."
            CallStatus.ACCEPTED -> if (isVideo) "Görüntülü arama devam ediyor" else "Sesli arama devam ediyor"
            CallStatus.ENDED -> if (durationSec > 0L) "$kind • ${formatCallDuration(durationSec)}" else kind
            CallStatus.MISSED -> if (isVideo) "Cevapsız görüntülü arama" else "Cevapsız sesli arama"
            CallStatus.REJECTED -> if (isVideo) "Reddedilen görüntülü arama" else "Reddedilen sesli arama"
            CallStatus.CANCELLED -> if (isVideo) "İptal edilen görüntülü arama" else "İptal edilen sesli arama"
            CallStatus.BUSY -> "Kullanıcı meşgul"
        }
    }

    private fun callEmoji(mediaType: CallMediaType): String =
        if (mediaType == CallMediaType.VIDEO) "📹" else "📞"


    fun canCallUser(
        target: PublicProfile,
        isFollowingTarget: Boolean,
        isTargetFollowingMe: Boolean
    ): Boolean {
        if (target.accountFrozen) return false
        return when (safeEnum(target.whoCanCall, WhoCanCall.EVERYONE)) {
            WhoCanCall.EVERYONE -> true
            WhoCanCall.FOLLOWERS -> isFollowingTarget || isTargetFollowingMe
            WhoCanCall.NOBODY -> false
        }
    }

    fun observeCallHistory(uid: String): Flow<List<VoiceCall>> {
        if (uid.isBlank()) return flowOf(emptyList())
        return db.collection("calls")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(VoiceCall::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { uid !in it.hiddenForUids }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
    }

    fun observeCallById(callId: String): Flow<VoiceCall?> {
        if (callId.isBlank()) return flowOf(null)
        return db.collection("calls").document(callId)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(VoiceCall::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
    }

    fun observeIceCandidates(callId: String): Flow<List<CallIceCandidate>> {
        if (callId.isBlank()) return flowOf(emptyList())
        return db.collection("calls").document(callId)
            .collection("candidates")
            .snapshots()
            .map { snap ->
                snap.toObjects(CallIceCandidate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
    }

    suspend fun createCall(
        caller: PublicProfile,
        callee: PublicProfile,
        mediaType: CallMediaType = CallMediaType.AUDIO
    ): Result<String> {
        val uid = requireUid()
        if (uid == callee.uid) {
            return Result.failure(IllegalArgumentException("Kendinizi arayamazsınız."))
        }
        val docRef = db.collection("calls").document()
        return try {
            val payload = hashMapOf<String, Any?>(
                "callerUid" to uid,
                "calleeUid" to callee.uid,
                "participantUids" to listOf(uid, callee.uid),
                "callerUsername" to caller.username.take(30),
                "callerDisplayName" to caller.displayName.ifBlank { caller.username }.take(60),
                "callerPhotoUrl" to caller.photoUrl.take(350000),
                "calleeUsername" to callee.username.take(30),
                "calleeDisplayName" to callee.displayName.ifBlank { callee.username }.take(60),
                "calleePhotoUrl" to callee.photoUrl.take(350000),
                "mediaType" to mediaType.name,
                "status" to CallStatus.RINGING.name,
                "offerSdp" to "",
                "answerSdp" to "",
                "durationSec" to 0L,
                "endedByUid" to "",
                "hiddenForUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            logCallInChatAndNotifications(callId = docRef.id, caller = caller.copy(uid = uid), callee = callee, mediaType = mediaType)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    private suspend fun logCallInChatAndNotifications(
        callId: String,
        caller: PublicProfile,
        callee: PublicProfile,
        mediaType: CallMediaType = CallMediaType.AUDIO
    ) {
        val uid = caller.uid
        val chatId = directChatId(uid, callee.uid)
        val sortedIds = listOf(uid, callee.uid).sorted()
        val callerDisplay = caller.displayName.ifBlank { caller.username }.ifBlank { "Kullanıcı" }.take(60)
        val preview = "${callEmoji(mediaType)} ${callChatSummaryText(CallStatus.RINGING, 0L, mediaType)}"

        // 1) Mirror the call into the 1-on-1 chat so it appears in both users' Chats tab & chat room
        runCatching {
            val chatRef = db.collection("chats").document(chatId)
            val existing = chatRef.get().await()
            val summaries = mapOf(
                uid to buildProfileSummary(caller),
                callee.uid to buildProfileSummary(callee)
            )
            if (!existing.exists()) {
                val chatPayload = mapOf(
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
                    "unreadCounts" to mapOf(uid to 0L, callee.uid to 1L),
                    "lastMessageText" to preview,
                    "perUserLastMessageText" to emptyMap<String, String>(),
                    "lastMessageType" to MessageType.CALL.name,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                chatRef.set(chatPayload).await()
            } else {
                val rawUnread = (existing.get("unreadCounts") as? Map<*, *>) ?: emptyMap<String, Any>()
                val calleePrevUnread = (rawUnread[callee.uid] as? Number)?.toLong() ?: 0L
                val updatedUnread = rawUnread.entries
                    .mapNotNull { (k, v) -> (k as? String)?.let { key -> key to ((v as? Number)?.toLong() ?: 0L) } }
                    .toMap()
                    .toMutableMap()
                updatedUnread[uid] = 0L
                updatedUnread[callee.uid] = calleePrevUnread + 1L

                chatRef.update(
                    mapOf(
                        "memberSummaries" to summaries,
                        "lastMessageText" to preview,
                        "perUserLastMessageText" to emptyMap<String, String>(),
                        "lastMessageType" to MessageType.CALL.name,
                        "lastMessageSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to updatedUnread,
                        "hiddenByUids" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val msgRef = chatRef.collection("messages").document("call_$callId")
            val msgPayload = mapOf(
                "chatId" to chatId,
                "senderId" to uid,
                "senderName" to callerDisplay,
                "memberUids" to sortedIds,
                "text" to callChatSummaryText(CallStatus.RINGING, 0L, mediaType),
                "messageType" to MessageType.CALL.name,
                "mediaName" to CallStatus.RINGING.name,
                "mediaUrl" to mediaType.name,
                "mediaDurationSec" to 0L,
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
            )
            msgRef.set(msgPayload).await()
        }

        // 2) Create an in-app notification record so the callee sees they were called in Notifications
        runCatching {
            val notifRef = db.collection("notifications").document("call_$callId")
            val notifPayload = mapOf(
                "recipientUid" to callee.uid,
                "actorUid" to uid,
                "actorUsername" to caller.username.take(60),
                "actorDisplayName" to callerDisplay,
                "actorPhotoUrl" to caller.photoUrl.takeIf { it.length <= 350000 }.orEmpty(),
                "type" to NotificationType.VOICE_CALL.name,
                "title" to callerDisplay.take(120),
                "body" to if (mediaType == CallMediaType.VIDEO) "📹 Seni görüntülü aradı" else "📞 Seni sesli aradı",
                "targetId" to callId.take(128),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            notifRef.set(notifPayload).await()
        }
    }

    suspend fun updateOfferSdp(callId: String, offerSdp: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            db.document(path).update(
                mapOf(
                    "offerSdp" to offerSdp.take(59000),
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

    suspend fun acceptCallWithAnswer(
        callId: String,
        answerSdp: String,
        callerUid: String = "",
        calleeUid: String = ""
    ): Result<Unit> {
        val path = "calls/$callId"
        return try {
            db.document(path).update(
                mapOf(
                    "status" to CallStatus.ACCEPTED.name,
                    "answerSdp" to answerSdp.take(59000),
                    "answeredAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (callerUid.isNotBlank() && calleeUid.isNotBlank()) {
                syncCallStatusToChat(callId, callerUid, calleeUid, CallStatus.ACCEPTED, 0L)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(
        callId: String,
        status: CallStatus,
        durationSec: Long = 0L,
        callerUid: String = "",
        calleeUid: String = ""
    ): Result<Unit> {
        val uid = requireUid()
        val path = "calls/$callId"
        return try {
            val safeDuration = durationSec.coerceIn(0L, 86400L)
            val updates = mutableMapOf<String, Any>(
                "status" to status.name,
                "endedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (status != CallStatus.ACCEPTED && status != CallStatus.RINGING) {
                updates["endedAt"] = FieldValue.serverTimestamp()
                updates["durationSec"] = safeDuration
            }
            db.document(path).update(updates).await()
            if (callerUid.isNotBlank() && calleeUid.isNotBlank()) {
                syncCallStatusToChat(callId, callerUid, calleeUid, status, safeDuration)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncCallStatusToChat(
        callId: String,
        callerUid: String,
        calleeUid: String,
        status: CallStatus,
        durationSec: Long
    ) {
        val chatId = directChatId(callerUid, calleeUid)
        val mediaType = runCatching {
            val raw = db.collection("calls").document(callId).get().await().getString("mediaType")
            if (raw.equals(CallMediaType.VIDEO.name, ignoreCase = true)) CallMediaType.VIDEO else CallMediaType.AUDIO
        }.getOrDefault(CallMediaType.AUDIO)
        val summary = callChatSummaryText(status, durationSec, mediaType)
        runCatching {
            db.collection("chats").document(chatId)
                .collection("messages").document("call_$callId")
                .update(
                    mapOf(
                        "text" to summary,
                        "mediaName" to status.name,
                        "mediaUrl" to mediaType.name,
                        "mediaDurationSec" to durationSec.coerceIn(0L, 3600L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }
        runCatching {
            val chatRef = db.collection("chats").document(chatId)
            val snap = chatRef.get().await()
            if (snap.exists() && snap.getString("lastMessageType") == MessageType.CALL.name) {
                chatRef.update(
                    mapOf(
                        "lastMessageText" to "${callEmoji(mediaType)} $summary",
                        "perUserLastMessageText" to emptyMap<String, String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun addIceCandidate(
        callId: String,
        sdpMid: String?,
        sdpMLineIndex: Int,
        candidate: String
    ): Result<Unit> {
        val uid = requireUid()
        val colRef = db.collection("calls").document(callId).collection("candidates")
        return try {
            val payload = hashMapOf<String, Any>(
                "senderUid" to uid,
                "sdpMid" to sdpMid.orEmpty().take(128),
                "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 16),
                "candidate" to candidate.take(4096),
                "createdAt" to FieldValue.serverTimestamp()
            )
            colRef.add(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, colRef.path)
            Result.failure(e)
        }
    }

    suspend fun hideCallFromHistory(callId: String): Result<Unit> {
        val uid = requireUid()
        val path = "calls/$callId"
        return try {
            db.document(path).update(
                mapOf(
                    "hiddenForUids" to FieldValue.arrayUnion(uid),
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
