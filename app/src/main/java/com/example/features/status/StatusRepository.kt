package com.example.features.status

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.NotificationType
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
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.concurrent.ConcurrentHashMap

class StatusRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private val deletingExpiredIds = ConcurrentHashMap.newKeySet<String>()

    companion object {
        const val STATUS_TTL_MS = 24L * 60L * 60L * 1000L

        fun isStatusExpired(story: StatusStory, nowMs: Long = System.currentTimeMillis()): Boolean {
            val expMs = story.expiresAt?.toDate()?.time
                ?: story.createdAt?.toDate()?.time?.plus(STATUS_TTL_MS)
                ?: return false
            return expMs <= nowMs
        }
    }

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Oturum açık değil.")

    fun observeActiveStatuses(uid: String): Flow<List<StatusStory>> {
        val publicFlow = db.collection("statuses")
            .whereEqualTo("visibilityPublic", true)
            .snapshots()
            .map { it.toObjects(StatusStory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

        val mineFlow = db.collection("statuses")
            .whereEqualTo("authorUid", uid)
            .snapshots()
            .map { it.toObjects(StatusStory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

        val audienceFlow = db.collection("statuses")
            .whereArrayContains("audienceUids", uid)
            .snapshots()
            .map { it.toObjects(StatusStory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

        val tickerFlow = flow {
            while (true) {
                emit(System.currentTimeMillis())
                delay(30_000L)
            }
        }

        return combine(publicFlow, mineFlow, audienceFlow, tickerFlow) { pub, mine, aud, nowMs ->
            (pub + mine + aud)
                .distinctBy { it.id }
                .filter { story -> !isStatusExpired(story, nowMs) }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
        }
    }

    suspend fun deleteExpiredOwnStatuses(uid: String) {
        if (uid.isBlank()) return
        try {
            val nowMs = System.currentTimeMillis()
            val snap = db.collection("statuses")
                .whereEqualTo("authorUid", uid)
                .get()
                .await()
            val expiredIds = snap.documents.mapNotNull { doc ->
                val story = doc.toObject(StatusStory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.copy(id = doc.id) ?: return@mapNotNull null
                if (isStatusExpired(story, nowMs)) doc.id else null
            }
            expiredIds.forEach { statusId ->
                if (deletingExpiredIds.add(statusId)) {
                    try {
                        db.collection("statuses").document(statusId).delete().await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        deletingExpiredIds.remove(statusId)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun observeViews(statusId: String, authorUid: String): Flow<List<StatusView>> {
        return db.collection("statuses").document(statusId).collection("views")
            .whereEqualTo("authorUid", authorUid)
            .snapshots()
            .map { it.toObjects(StatusView::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeLikes(statusId: String, visibilityPublic: Boolean, authorUid: String): Flow<List<StatusLike>> {
        val base = db.collection("statuses").document(statusId).collection("likes")
        val query = if (visibilityPublic) {
            base.whereEqualTo("visibilityPublic", true)
        } else {
            base.whereEqualTo("authorUid", authorUid)
        }
        return query.snapshots().map {
            it.toObjects(StatusLike::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
    }

    fun observeComments(statusId: String, visibilityPublic: Boolean, authorUid: String): Flow<List<StatusComment>> {
        val uid = auth.currentUser?.uid ?: ""
        val base = db.collection("statuses").document(statusId).collection("comments")
        val query = when {
            visibilityPublic -> base.whereEqualTo("visibilityPublic", true)
            uid == authorUid -> base.whereEqualTo("authorUid", authorUid)
            else -> base.whereEqualTo("commenterUid", uid)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(StatusComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
        }
    }

    fun observeQuestionResponses(statusId: String, authorUid: String): Flow<List<StatusQuestionResponse>> {
        val uid = auth.currentUser?.uid ?: ""
        val base = db.collection("statuses").document(statusId).collection("questions")
        val query = if (uid == authorUid) {
            base.whereEqualTo("authorUid", authorUid)
        } else {
            base.whereEqualTo("senderUid", uid)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(StatusQuestionResponse::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
        }
    }

    suspend fun publishStatus(
        author: PublicProfile,
        statusType: StatusType,
        textContent: String,
        mediaUrl: String?,
        fontSizeSp: Int,
        textColorHex: String,
        backgroundColorHex: String,
        textAlign: TextAlignOption,
        textPosition: TextPositionOption,
        privacy: StatusPrivacy,
        followerUids: List<String>,
        selectedAudienceUids: List<String> = emptyList(),
        mediaScale: Double = 1.0,
        mediaOffsetX: Double = 0.0,
        mediaOffsetY: Double = 0.0,
        textScale: Double = 1.0,
        textOffsetX: Double = 0.0,
        textOffsetY: Double = 0.0,
        durationSec: Int = 10,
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
        allowShare: Boolean = true
    ): Result<Unit> {
        val uid = requireUid()
        val docRef = db.collection("statuses").document()
        val visibilityPublic = privacy == StatusPrivacy.PUBLIC && !author.privateAccount
        val cleanFollowerUids = followerUids.filter { it.isNotBlank() }
        val audience = when (privacy) {
            StatusPrivacy.CLOSE_FRIENDS -> {
                val allowedSelected = selectedAudienceUids
                    .filter { it.isNotBlank() && (!author.privateAccount || it in cleanFollowerUids) }
                (listOf(uid) + allowedSelected).distinct().take(100)
            }
            StatusPrivacy.FOLLOWERS, StatusPrivacy.PUBLIC -> {
                (listOf(uid) + cleanFollowerUids).distinct().take(100)
            }
        }
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + 24L * 60L * 60L * 1000L))
        val maxDurationSec = if (statusType == StatusType.VIDEO) 60 else 30
        val clampedDurationSec = durationSec.coerceIn(3, maxDurationSec).toLong()
        val cleanMusicId = music?.videoId?.trim()?.take(64)?.takeIf { it.isNotBlank() }
        val cleanMusicAudioUrl = music?.audioUrl?.trim()?.takeIf { it.isNotBlank() && it.length <= 2000 }
        val cleanUsername = author.username.trim().ifBlank { "kullanici" }.take(30)
        val cleanDisplayName = author.displayName.trim().ifBlank { cleanUsername }.take(60)
        val cleanAuthorPhoto = author.photoUrl.trim().takeIf { it.isNotBlank() && it.length <= 350_000 }
        val cleanMediaUrl = mediaUrl?.trim()?.takeIf { it.isNotBlank() }
        if (cleanMediaUrl != null && cleanMediaUrl.length > 350_000) {
            return Result.failure(IllegalArgumentException("Seçilen medya dosyası izin verilen boyutu aşıyor."))
        }

        var cumulativeOverlayBytes = 0
        val cleanOverlays = overlays.take(20).mapNotNull { item ->
            val kind = when (item.kind) {
                "EMOJI" -> "EMOJI"
                "GIF" -> "GIF"
                else -> "TEXT"
            }
            val maxItemTextLen = if (kind == "GIF") 24_000 else 500
            val trimmedText = item.text.trim().take(maxItemTextLen)
            if (trimmedText.isEmpty()) return@mapNotNull null
            if (kind == "GIF") {
                if (cumulativeOverlayBytes + trimmedText.length > 260_000) {
                    return@mapNotNull null
                }
                cumulativeOverlayBytes += trimmedText.length
            }
            mapOf(
                "id" to item.id.take(64).ifBlank { "ov_${System.nanoTime()}" },
                "kind" to kind,
                "text" to trimmedText,
                "fontSizeSp" to item.fontSizeSp.coerceIn(12L, 48L),
                "textColorHex" to item.textColorHex.trim().take(16).ifBlank { "#FFFFFF" },
                "bgColorHex" to item.bgColorHex.trim().take(16).ifBlank { "TRANSPARENT" },
                "textAlign" to (TextAlignOption.entries.firstOrNull { it.name == item.textAlign } ?: TextAlignOption.CENTER).name,
                "x" to item.x.coerceIn(-1.0, 1.0),
                "y" to item.y.coerceIn(-1.0, 1.0),
                "scale" to item.scale.coerceIn(0.4, 4.0)
            )
        }
        val cleanPollQuestion = pollQuestion.trim().take(200)
        val cleanPollOptions = pollOptions.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(4)

        return try {
            val payloadMap = mutableMapOf<String, Any?>(
                "authorUid" to uid,
                "authorUsername" to cleanUsername,
                "authorDisplayName" to cleanDisplayName,
                "authorPhotoUrl" to cleanAuthorPhoto,
                "statusType" to statusType.name,
                "textContent" to textContent.trim().take(1000),
                "mediaUrl" to cleanMediaUrl,
                "fontSizeSp" to fontSizeSp.coerceIn(12, 48).toLong(),
                "textColorHex" to textColorHex.trim().ifBlank { "#FFFFFF" }.take(16),
                "backgroundColorHex" to backgroundColorHex.trim().ifBlank { "#2878F0" }.take(16),
                "textAlign" to textAlign.name,
                "textPosition" to textPosition.name,
                "mediaScale" to mediaScale.coerceIn(0.3, 4.0),
                "mediaOffsetX" to mediaOffsetX.coerceIn(-1.0, 1.0),
                "mediaOffsetY" to mediaOffsetY.coerceIn(-1.0, 1.0),
                "textScale" to textScale.coerceIn(0.4, 4.0),
                "textOffsetX" to textOffsetX.coerceIn(-1.0, 1.0),
                "textOffsetY" to textOffsetY.coerceIn(-1.0, 1.0),
                "privacy" to privacy.name,
                "visibilityPublic" to visibilityPublic,
                "audienceUids" to audience,
                "allowShare" to allowShare,
                "viewsCount" to 0L,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "durationSec" to clampedDurationSec,
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (cleanOverlays.isNotEmpty()) {
                payloadMap["overlays"] = cleanOverlays
            }
            if (cleanPollQuestion.isNotEmpty() && cleanPollOptions.size >= 2) {
                payloadMap["pollQuestion"] = cleanPollQuestion
                payloadMap["pollOptions"] = cleanPollOptions
                payloadMap["pollVotes"] = emptyMap<String, String>()
                payloadMap["pollOffsetX"] = pollOffsetX.coerceIn(-1.0, 1.0)
                payloadMap["pollOffsetY"] = pollOffsetY.coerceIn(-1.0, 1.0)
                payloadMap["pollScale"] = pollScale.coerceIn(0.4, 3.0)
            }
            val cleanQuestionBoxPrompt = questionBoxPrompt.trim().take(160)
            if (cleanQuestionBoxPrompt.isNotEmpty()) {
                payloadMap["questionBoxPrompt"] = cleanQuestionBoxPrompt
                payloadMap["questionBoxOffsetX"] = questionBoxOffsetX.coerceIn(-1.0, 1.0)
                payloadMap["questionBoxOffsetY"] = questionBoxOffsetY.coerceIn(-1.0, 1.0)
                payloadMap["questionBoxScale"] = questionBoxScale.coerceIn(0.5, 2.0)
            }
            val cleanQuestionReplyText = questionReplyText.trim().take(500)
            if (cleanQuestionReplyText.isNotEmpty()) {
                payloadMap["questionReplyPrompt"] = questionReplyPrompt.trim().take(160)
                payloadMap["questionReplyText"] = cleanQuestionReplyText
                payloadMap["questionReplyAuthorName"] = questionReplyAuthorName.trim().take(80)
                payloadMap["questionReplyOffsetX"] = questionReplyOffsetX.coerceIn(-1.0, 1.0)
                payloadMap["questionReplyOffsetY"] = questionReplyOffsetY.coerceIn(-1.0, 1.0)
                payloadMap["questionReplyScale"] = questionReplyScale.coerceIn(0.5, 2.0)
            }
            music?.takeIf { cleanMusicId != null || cleanMusicAudioUrl != null }?.let { activeMusic ->
                val safeMusicDuration = activeMusic.durationSec.coerceIn(0, 3600)
                val safeStart = activeMusic.startSec.coerceIn(0, safeMusicDuration.coerceAtLeast(3600))
                val safeStyle = com.example.core.model.MusicDisplayStyle.entries
                    .firstOrNull { it.name == activeMusic.displayStyle }
                    ?: com.example.core.model.MusicDisplayStyle.COMPACT_CHIP
                payloadMap["musicVideoId"] = cleanMusicId ?: "trk_${System.currentTimeMillis()}"
                payloadMap["musicTitle"] = activeMusic.title.trim().ifBlank { "Müzik" }.take(160)
                payloadMap["musicArtist"] = activeMusic.artist.trim().take(100)
                payloadMap["musicArtworkUrl"] = activeMusic.artworkUrl.trim().take(500)
                if (cleanMusicAudioUrl != null) {
                    payloadMap["musicAudioUrl"] = cleanMusicAudioUrl
                }
                payloadMap["musicDurationSec"] = safeMusicDuration.toLong()
                payloadMap["musicStartSec"] = safeStart.toLong()
                payloadMap["musicDisplayStyle"] = safeStyle.name
                payloadMap["musicOffsetX"] = activeMusic.offsetX.coerceIn(-1.0, 1.0)
                payloadMap["musicOffsetY"] = activeMusic.offsetY.coerceIn(-1.0, 1.0)
                payloadMap["musicScale"] = activeMusic.scale.coerceIn(0.45, 1.6)
            }
            val payload: Map<String, Any> = payloadMap.entries.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun votePoll(story: StatusStory, optionIndex: Int): Result<Unit> {
        val uid = requireUid()
        if (story.pollQuestion.isBlank() || optionIndex !in story.pollOptions.indices) {
            return Result.failure(IllegalArgumentException("Geçersiz anket seçeneği."))
        }
        val docRef = db.collection("statuses").document(story.id)
        return try {
            val currentVote = story.pollVotes[uid]
            val targetValue: Any = if (currentVote == optionIndex.toString()) {
                FieldValue.delete()
            } else {
                optionIndex.toString()
            }
            docRef.update("pollVotes.$uid", targetValue).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateAllowShare(statusId: String, allowShare: Boolean): Result<Unit> {
        val path = "statuses/$statusId"
        return try {
            requireUid()
            db.document(path).update("allowShare", allowShare).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchViewedStatusIds(uid: String, statusIds: List<String>): Set<String> {
        if (uid.isBlank() || statusIds.isEmpty()) return emptySet()
        return try {
            coroutineScope {
                statusIds.distinct().take(40).map { statusId ->
                    async {
                        runCatching {
                            val exists = db.collection("statuses")
                                .document(statusId)
                                .collection("views")
                                .document(uid)
                                .get()
                                .await()
                                .exists()
                            if (exists) statusId else null
                        }.getOrNull()
                    }
                }.awaitAll().filterNotNull().toSet()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptySet()
        }
    }

    suspend fun recordView(story: StatusStory, viewer: PublicProfile) {
        val uid = auth.currentUser?.uid ?: return
        if (story.authorUid == uid) return
        val viewRef = db.collection("statuses").document(story.id).collection("views").document(uid)
        try {
            if (!viewRef.get().await().exists()) {
                val batch = db.batch()
                batch.set(
                    viewRef,
                    mapOf(
                        "viewerUid" to uid,
                        "authorUid" to story.authorUid,
                        "viewerUsername" to viewer.username,
                        "viewerDisplayName" to viewer.displayName,
                        "viewerPhotoUrl" to viewer.photoUrl,
                        "viewedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("statuses").document(story.id),
                    mapOf("viewsCount" to FieldValue.increment(1L))
                )
                batch.commit().await()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, viewRef.path)
        }
    }

    suspend fun toggleLike(story: StatusStory, liker: PublicProfile): Result<Unit> {
        val uid = requireUid()
        val likeRef = db.collection("statuses").document(story.id).collection("likes").document(uid)
        return try {
            val snap = likeRef.get().await()
            val batch = db.batch()
            if (snap.exists()) {
                batch.delete(likeRef)
                batch.update(
                    db.collection("statuses").document(story.id),
                    mapOf("likesCount" to FieldValue.increment(-1L))
                )
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "likerUid" to uid,
                        "authorUid" to story.authorUid,
                        "visibilityPublic" to story.visibilityPublic,
                        "likerUsername" to liker.username,
                        "likerDisplayName" to liker.displayName,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("statuses").document(story.id),
                    mapOf("likesCount" to FieldValue.increment(1L))
                )
                if (story.authorUid != uid) {
                    batch.set(
                        db.collection("notifications").document(),
                        mapOf(
                            "recipientUid" to story.authorUid,
                            "actorUid" to uid,
                            "actorUsername" to liker.username,
                            "actorDisplayName" to liker.displayName,
                            "actorPhotoUrl" to liker.photoUrl,
                            "type" to NotificationType.STATUS_LIKE.name,
                            "title" to "Durum beğenisi",
                            "body" to "@${liker.username} durumunu beğendi",
                            "targetId" to story.id,
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, likeRef.path)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        story: StatusStory,
        commenter: PublicProfile,
        text: String,
        replyToUid: String? = null
    ): Result<Unit> {
        val uid = requireUid()
        val clean = text.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Yorum boş olamaz."))
        val commentRef = db.collection("statuses").document(story.id).collection("comments").document()
        return try {
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "authorUid" to story.authorUid,
                    "commenterUid" to uid,
                    "visibilityPublic" to story.visibilityPublic,
                    "commenterUsername" to commenter.username,
                    "commenterDisplayName" to commenter.displayName,
                    "commenterPhotoUrl" to commenter.photoUrl,
                    "text" to clean.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("statuses").document(story.id),
                mapOf("commentsCount" to FieldValue.increment(1L))
            )
            if (story.authorUid != uid) {
                batch.set(
                    db.collection("notifications").document(),
                    mapOf(
                        "recipientUid" to story.authorUid,
                        "actorUid" to uid,
                        "actorUsername" to commenter.username,
                        "actorDisplayName" to commenter.displayName,
                        "actorPhotoUrl" to commenter.photoUrl,
                        "type" to NotificationType.STATUS_COMMENT.name,
                        "title" to "Duruma yorum",
                        "body" to "@${commenter.username}: ${clean.take(100)}",
                        "targetId" to story.id,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            } else if (!replyToUid.isNullOrBlank() && replyToUid != uid) {
                batch.set(
                    db.collection("notifications").document(),
                    mapOf(
                        "recipientUid" to replyToUid,
                        "actorUid" to uid,
                        "actorUsername" to commenter.username,
                        "actorDisplayName" to commenter.displayName,
                        "actorPhotoUrl" to commenter.photoUrl,
                        "type" to NotificationType.STATUS_COMMENT.name,
                        "title" to "Yorumuna yanıt",
                        "body" to "@${commenter.username}: ${clean.take(100)}",
                        "targetId" to story.id,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitQuestionResponse(
        story: StatusStory,
        sender: PublicProfile,
        text: String
    ): Result<Unit> {
        val uid = requireUid()
        val cleanText = text.trim().take(400)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Mesaj boş olamaz."))
        }
        val cleanUsername = sender.username.trim().ifBlank { "kullanici" }.take(30)
        val cleanDisplayName = sender.displayName.trim().ifBlank { cleanUsername }.take(60)
        val cleanPhotoUrl = sender.photoUrl.trim().takeIf { it.length <= 350_000 }.orEmpty()
        val cleanPrompt = story.questionBoxPrompt.trim().take(160)
        val qRef = db.collection("statuses").document(story.id).collection("questions").document()
        return try {
            val batch = db.batch()
            batch.set(
                qRef,
                mapOf(
                    "authorUid" to story.authorUid,
                    "senderUid" to uid,
                    "senderUsername" to cleanUsername,
                    "senderDisplayName" to cleanDisplayName,
                    "senderPhotoUrl" to cleanPhotoUrl,
                    "prompt" to cleanPrompt,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            if (story.authorUid != uid) {
                batch.set(
                    db.collection("notifications").document(),
                    mapOf(
                        "recipientUid" to story.authorUid,
                        "actorUid" to uid,
                        "actorUsername" to cleanUsername,
                        "actorDisplayName" to cleanDisplayName,
                        "actorPhotoUrl" to cleanPhotoUrl,
                        "type" to NotificationType.STATUS_COMMENT.name,
                        "title" to "Soru kutusuna yeni yanıt",
                        "body" to "@$cleanUsername: ${cleanText.take(100)}",
                        "targetId" to story.id,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, qRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteQuestionResponse(statusId: String, questionId: String): Result<Unit> {
        val path = "statuses/$statusId/questions/$questionId"
        return try {
            requireUid()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> {
        val path = "statuses/$statusId"
        return try {
            requireUid()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
