package com.example.features.profile

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.BlockedUser
import com.example.core.model.FollowRelation
import com.example.core.model.FollowRequest
import com.example.core.model.FollowRequestStatus
import com.example.core.model.NotificationType
import com.example.core.model.PostComment
import com.example.core.model.PostLike
import com.example.core.model.ProfilePost
import com.example.core.model.PublicProfile
import com.example.core.model.SavedPostItem
import com.example.core.model.UserAccount
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ProfileFollowRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Oturum açık değil.")

    fun observeMyAccount(uid: String): Flow<UserAccount?> {
        return db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    fun observePublicProfile(uid: String): Flow<PublicProfile?> {
        return db.collection("public_profiles").document(uid)
            .snapshots()
            .map { it.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeActiveProfiles(): Flow<List<PublicProfile>> {
        return db.collection("public_profiles")
            .whereEqualTo("accountFrozen", false)
            .snapshots()
            .map { snap ->
                snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.usernameLower }
            }
    }

    fun observeFollowers(targetUid: String, targetIsPrivate: Boolean): Flow<List<FollowRelation>> {
        val currentUid = auth.currentUser?.uid ?: ""
        val base = db.collection("follows").whereEqualTo("targetUid", targetUid)
        val query = if (targetUid == currentUid || !targetIsPrivate) {
            if (targetUid == currentUid) base else base.whereEqualTo("targetPrivate", false)
        } else {
            base.whereEqualTo("followerUid", currentUid)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(FollowRelation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
    }

    fun observeFollowing(followerUid: String): Flow<List<FollowRelation>> {
        val currentUid = auth.currentUser?.uid ?: ""
        val base = db.collection("follows").whereEqualTo("followerUid", followerUid)
        val query = if (followerUid == currentUid) base else base.whereEqualTo("targetPrivate", false)
        return query.snapshots().map { snap ->
            snap.toObjects(FollowRelation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
    }

    fun observeIncomingFollowRequests(uid: String): Flow<List<FollowRequest>> {
        return db.collection("follow_requests")
            .whereEqualTo("toUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(FollowRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.status == FollowRequestStatus.PENDING.name }
            }
    }

    fun observeOutgoingFollowRequests(uid: String): Flow<List<FollowRequest>> {
        return db.collection("follow_requests")
            .whereEqualTo("fromUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(FollowRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.status == FollowRequestStatus.PENDING.name }
            }
    }

    fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> {
        return db.collection("users").document(uid).collection("blocked_users")
            .snapshots()
            .map { snap ->
                snap.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
    }

    fun observeUserPosts(
        targetUid: String,
        targetIsPrivate: Boolean,
        isFollowing: Boolean
    ): Flow<List<ProfilePost>> {
        val currentUid = auth.currentUser?.uid ?: return flowOf(emptyList())
        if (targetUid != currentUid && targetIsPrivate && !isFollowing) {
            return flowOf(emptyList())
        }
        val base = db.collection("posts").whereEqualTo("authorUid", targetUid)
        val query = when {
            targetUid == currentUid -> base
            !targetIsPrivate -> base.whereEqualTo("visibilityPublic", true)
            else -> base.whereArrayContains("audienceUids", currentUid)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(ProfilePost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
        }
    }

    fun observePostById(postId: String): Flow<ProfilePost?> {
        if (postId.isBlank()) return flowOf(null)
        return db.collection("posts").document(postId)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(ProfilePost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(null)
            }
    }

    suspend fun fetchPostById(postId: String): ProfilePost? {
        val clean = postId.trim()
        if (clean.isEmpty()) return null
        return try {
            val snap = db.collection("posts").document(clean).get().await()
            if (!snap.exists()) null
            else snap.toObject(ProfilePost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    fun observePostLikes(postId: String): Flow<List<PostLike>> {
        if (postId.isBlank()) return flowOf(emptyList())
        return db.collection("posts").document(postId).collection("likes")
            .snapshots()
            .map { snap ->
                snap.toObjects(PostLike::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
    }

    fun observePostComments(postId: String): Flow<List<PostComment>> {
        if (postId.isBlank()) return flowOf(emptyList())
        return db.collection("posts").document(postId).collection("comments")
            .snapshots()
            .map { snap ->
                snap.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
    }

    fun observeSavedPosts(uid: String): Flow<List<SavedPostItem>> {
        if (uid.isBlank()) return flowOf(emptyList())
        return db.collection("users").document(uid).collection("saved_posts")
            .snapshots()
            .map { snap ->
                snap.toObjects(SavedPostItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.savedAt?.seconds ?: Long.MAX_VALUE }
            }
    }

    suspend fun createPost(
        author: PublicProfile,
        title: String,
        description: String,
        imageUrls: List<String>,
        hideLikeCount: Boolean = false,
        hideCommentCount: Boolean = false,
        hideShareCount: Boolean = false,
        allowComments: Boolean = true,
        allowShare: Boolean = true
    ): Result<String> {
        val uid = requireUid()
        val cleanImages = imageUrls.filter { it.isNotBlank() }.take(6)
        if (cleanImages.isEmpty()) {
            return Result.failure(IllegalArgumentException("En az 1 fotoğraf seçmelisiniz."))
        }
        val docRef = db.collection("posts").document()
        return try {
            val followerUids = db.collection("follows")
                .whereEqualTo("targetUid", uid)
                .get()
                .await()
                .documents
                .mapNotNull { it.getString("followerUid") }
            val audience = (listOf(uid) + followerUids).distinct().take(200)
            val payload = mapOf(
                "authorUid" to uid,
                "authorUsername" to author.username.ifBlank { "kullanici" }.take(60),
                "authorDisplayName" to author.displayName.ifBlank { author.username.ifBlank { "Kullanıcı" } }.take(60),
                "authorPhotoUrl" to author.photoUrl.takeIf { it.length <= 350000 }.orEmpty(),
                "title" to title.trim().take(140),
                "description" to description.trim().take(1000),
                "imageUrls" to cleanImages,
                "visibilityPublic" to !author.privateAccount,
                "audienceUids" to audience,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "hideLikeCount" to hideLikeCount,
                "hideCommentCount" to hideCommentCount,
                "hideShareCount" to hideShareCount,
                "allowComments" to allowComments,
                "allowShare" to allowShare,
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

    suspend fun updatePost(
        postId: String,
        title: String,
        description: String,
        imageUrls: List<String>,
        hideLikeCount: Boolean? = null,
        hideCommentCount: Boolean? = null,
        hideShareCount: Boolean? = null,
        allowComments: Boolean? = null,
        allowShare: Boolean? = null
    ): Result<Unit> {
        val cleanImages = imageUrls.filter { it.isNotBlank() }.take(6)
        if (cleanImages.isEmpty()) {
            return Result.failure(IllegalArgumentException("Gönderide en az 1 fotoğraf bulunmalıdır."))
        }
        val path = "posts/$postId"
        return try {
            requireUid()
            val updates = mutableMapOf<String, Any>(
                "title" to title.trim().take(140),
                "description" to description.trim().take(1000),
                "imageUrls" to cleanImages,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hideLikeCount != null) updates["hideLikeCount"] = hideLikeCount
            if (hideCommentCount != null) updates["hideCommentCount"] = hideCommentCount
            if (hideShareCount != null) updates["hideShareCount"] = hideShareCount
            if (allowComments != null) updates["allowComments"] = allowComments
            if (allowShare != null) updates["allowShare"] = allowShare
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePostControls(
        postId: String,
        hideLikeCount: Boolean,
        hideCommentCount: Boolean,
        hideShareCount: Boolean,
        allowComments: Boolean,
        allowShare: Boolean
    ): Result<Unit> {
        val path = "posts/$postId"
        return try {
            requireUid()
            db.document(path).update(
                mapOf(
                    "hideLikeCount" to hideLikeCount,
                    "hideCommentCount" to hideCommentCount,
                    "hideShareCount" to hideShareCount,
                    "allowComments" to allowComments,
                    "allowShare" to allowShare,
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

    suspend fun togglePostLike(post: ProfilePost, liker: PublicProfile): Result<Boolean> {
        val uid = requireUid()
        val postRef = db.collection("posts").document(post.id)
        val likeRef = postRef.collection("likes").document(uid)
        val cleanUsername = liker.username.ifBlank { "kullanici" }.take(30)
        val cleanDisplayName = liker.displayName.ifBlank { cleanUsername }.take(60)
        return try {
            val likedNow = db.runTransaction { tx ->
                val likeSnap = tx.get(likeRef)
                val postSnap = tx.get(postRef)
                if (!postSnap.exists()) {
                    throw IllegalStateException("Gönderi bulunamadı.")
                }
                val currentLikes = (postSnap.getLong("likesCount") ?: 0L).coerceAtLeast(0L)
                if (likeSnap.exists()) {
                    tx.delete(likeRef)
                    tx.update(postRef, mapOf("likesCount" to (currentLikes - 1L).coerceAtLeast(0L)))
                    false
                } else {
                    val likePayload = mutableMapOf<String, Any>(
                        "likerUid" to uid,
                        "authorUid" to post.authorUid,
                        "visibilityPublic" to post.visibilityPublic,
                        "likerUsername" to cleanUsername,
                        "likerDisplayName" to cleanDisplayName,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    if (liker.photoUrl.length <= 350000) {
                        likePayload["likerPhotoUrl"] = liker.photoUrl
                    }
                    tx.set(likeRef, likePayload)
                    tx.update(postRef, mapOf("likesCount" to (currentLikes + 1L)))
                    true
                }
            }.await()

            if (likedNow && post.authorUid.isNotBlank() && post.authorUid != uid) {
                runCatching {
                    val titleSuffix = post.title.trim().takeIf { it.isNotBlank() }?.let { ": ${it.take(60)}" } ?: ""
                    db.collection("notifications").document().set(
                        mapOf(
                            "recipientUid" to post.authorUid,
                            "actorUid" to uid,
                            "actorUsername" to cleanUsername,
                            "actorDisplayName" to cleanDisplayName,
                            "actorPhotoUrl" to liker.photoUrl.takeIf { it.length <= 350000 }.orEmpty(),
                            "type" to NotificationType.POST_LIKE.name,
                            "title" to "Gönderin beğenildi",
                            "body" to "@$cleanUsername gönderini beğendi$titleSuffix".take(300),
                            "targetId" to post.id.take(128),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(likedNow)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, likeRef.path)
            Result.failure(e)
        }
    }

    suspend fun addPostComment(post: ProfilePost, commenter: PublicProfile, rawText: String): Result<Unit> {
        val uid = requireUid()
        val cleanText = rawText.trim().take(500)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Yorum boş olamaz."))
        }
        val postRef = db.collection("posts").document(post.id)
        val commentRef = postRef.collection("comments").document()
        val cleanUsername = commenter.username.ifBlank { "kullanici" }.take(30)
        val cleanDisplayName = commenter.displayName.ifBlank { cleanUsername }.take(60)
        return try {
            db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                if (!postSnap.exists()) {
                    throw IllegalStateException("Gönderi bulunamadı.")
                }
                val allowComments = postSnap.getBoolean("allowComments") ?: true
                if (!allowComments) {
                    throw IllegalStateException("Bu gönderide yorum yapma kapatılmış.")
                }
                val currentComments = (postSnap.getLong("commentsCount") ?: 0L).coerceAtLeast(0L)
                val commentPayload = mutableMapOf<String, Any>(
                    "postId" to post.id,
                    "authorUid" to post.authorUid,
                    "commenterUid" to uid,
                    "visibilityPublic" to post.visibilityPublic,
                    "commenterUsername" to cleanUsername,
                    "commenterDisplayName" to cleanDisplayName,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                if (commenter.photoUrl.length <= 350000) {
                    commentPayload["commenterPhotoUrl"] = commenter.photoUrl
                }
                tx.set(commentRef, commentPayload)
                tx.update(postRef, mapOf("commentsCount" to (currentComments + 1L)))
            }.await()

            if (post.authorUid.isNotBlank() && post.authorUid != uid) {
                runCatching {
                    db.collection("notifications").document().set(
                        mapOf(
                            "recipientUid" to post.authorUid,
                            "actorUid" to uid,
                            "actorUsername" to cleanUsername,
                            "actorDisplayName" to cleanDisplayName,
                            "actorPhotoUrl" to commenter.photoUrl.takeIf { it.length <= 350000 }.orEmpty(),
                            "type" to NotificationType.POST_COMMENT.name,
                            "title" to "Gönderine yorum yapıldı",
                            "body" to "@$cleanUsername: ${cleanText.take(140)}".take(300),
                            "targetId" to post.id.take(128),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePostComment(postId: String, commentId: String): Result<Unit> {
        requireUid()
        val postRef = db.collection("posts").document(postId)
        val commentRef = postRef.collection("comments").document(commentId)
        return try {
            db.runTransaction { tx ->
                val commentSnap = tx.get(commentRef)
                val postSnap = tx.get(postRef)
                if (commentSnap.exists()) {
                    tx.delete(commentRef)
                    if (postSnap.exists()) {
                        val currentComments = (postSnap.getLong("commentsCount") ?: 0L).coerceAtLeast(0L)
                        tx.update(postRef, mapOf("commentsCount" to (currentComments - 1L).coerceAtLeast(0L)))
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, commentRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordPostShare(postId: String): Result<Unit> {
        val uid = requireUid()
        val postRef = db.collection("posts").document(postId)
        return try {
            db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                if (!postSnap.exists()) {
                    throw IllegalStateException("Gönderi bulunamadı.")
                }
                val authorUid = postSnap.getString("authorUid").orEmpty()
                val allowShare = postSnap.getBoolean("allowShare") ?: true
                if (!allowShare && authorUid != uid) {
                    throw IllegalStateException("Bu gönderide paylaşım kapatılmış.")
                }
                val currentShares = (postSnap.getLong("sharesCount") ?: 0L).coerceAtLeast(0L)
                tx.update(postRef, mapOf("sharesCount" to (currentShares + 1L)))
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, postRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleSavePost(post: ProfilePost, currentlySaved: Boolean): Result<Boolean> {
        val uid = requireUid()
        val path = "users/$uid/saved_posts/${post.id}"
        return try {
            if (currentlySaved) {
                db.document(path).delete().await()
                Result.success(false)
            } else {
                val cover = post.imageUrls.firstOrNull()?.takeIf { it.length <= 350000 }.orEmpty()
                val payload = mutableMapOf<String, Any>(
                    "postId" to post.id,
                    "authorUid" to post.authorUid,
                    "authorUsername" to post.authorUsername.ifBlank { "kullanici" }.take(60),
                    "authorDisplayName" to post.authorDisplayName.ifBlank { post.authorUsername }.ifBlank { "Kullanıcı" }.take(60),
                    "authorPhotoUrl" to post.authorPhotoUrl.takeIf { it.length <= 350000 }.orEmpty(),
                    "title" to post.title.take(140),
                    "description" to post.description.take(1000),
                    "coverImageUrl" to cover,
                    "savedAt" to FieldValue.serverTimestamp()
                )
                db.document(path).set(payload).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeSavedPost(postId: String): Result<Unit> {
        val uid = requireUid()
        val path = "users/$uid/saved_posts/$postId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val path = "posts/$postId"
        return try {
            val uid = requireUid()
            db.document(path).delete().await()
            runCatching {
                db.collection("users").document(uid)
                    .collection("saved_posts").document(postId).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileDetails(
        displayName: String,
        bio: String,
        website: String,
        city: String,
        birthDate: String,
        privateAccount: Boolean,
        photoUrl: String?,
        photoUrls: List<String>? = null,
        coverUrl: String?
    ): Result<Unit> {
        val uid = requireUid()
        val cleanName = displayName.trim().ifEmpty { return Result.failure(IllegalArgumentException("Görünen isim boş olamaz.")) }
        val cleanPhotoUrls = photoUrls
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() && it.length <= 350_000 }
            ?.distinct()
            ?.take(com.example.core.util.ProfilePhotoUtils.MAX_PROFILE_PHOTOS)
        val effectiveMainPhoto = when {
            photoUrl != null -> photoUrl.trim()
            cleanPhotoUrls != null -> cleanPhotoUrls.firstOrNull().orEmpty()
            else -> null
        }
        val userPath = "users/$uid"
        return try {
            val userUpdates = mutableMapOf<String, Any?>(
                "displayName" to cleanName.take(60),
                "bio" to bio.trim().take(300),
                "website" to website.trim().take(200),
                "city" to city.trim().take(80),
                "birthDate" to birthDate.trim().take(32),
                "privateAccount" to privateAccount,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (effectiveMainPhoto != null) userUpdates["photoUrl"] = effectiveMainPhoto
            if (cleanPhotoUrls != null) userUpdates["photoUrls"] = cleanPhotoUrls
            if (coverUrl != null) userUpdates["coverUrl"] = coverUrl

            val publicUpdates = mutableMapOf<String, Any?>(
                "displayName" to cleanName.take(60),
                "bio" to bio.trim().take(300),
                "website" to website.trim().take(200),
                "city" to city.trim().take(80),
                "privateAccount" to privateAccount,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (effectiveMainPhoto != null) publicUpdates["photoUrl"] = effectiveMainPhoto
            if (cleanPhotoUrls != null) publicUpdates["photoUrls"] = cleanPhotoUrls
            if (coverUrl != null) publicUpdates["coverUrl"] = coverUrl

            val batch = db.batch()
            val safeUserUpdates = userUpdates.entries.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
            val safePublicUpdates = publicUpdates.entries.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
            batch.update(db.collection("users").document(uid), safeUserUpdates)
            batch.update(db.collection("public_profiles").document(uid), safePublicUpdates)

            val myPostsSnap = db.collection("posts").whereEqualTo("authorUid", uid).get().await()
            val myStatusesSnap = db.collection("statuses").whereEqualTo("authorUid", uid).get().await()
            if (!myPostsSnap.isEmpty || !myStatusesSnap.isEmpty) {
                val followerUids = db.collection("follows")
                    .whereEqualTo("targetUid", uid)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.getString("followerUid") }
                val syncedAudience = (listOf(uid) + followerUids).distinct().take(200)
                myPostsSnap.documents.forEach { postDoc ->
                    val postUpdates = mutableMapOf<String, Any>(
                        "authorDisplayName" to cleanName.take(60),
                        "visibilityPublic" to !privateAccount,
                        "audienceUids" to syncedAudience,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (effectiveMainPhoto != null) postUpdates["authorPhotoUrl"] = effectiveMainPhoto
                    batch.update(postDoc.reference, postUpdates)
                }
                myStatusesSnap.documents.forEach { statusDoc ->
                    val statusPrivacy = statusDoc.getString("privacy") ?: "PUBLIC"
                    val statusVisibilityPublic = (statusPrivacy == "PUBLIC") && !privateAccount
                    val existingAudience = (statusDoc.get("audienceUids") as? List<*>)
                        ?.mapNotNull { it as? String }
                        .orEmpty()
                    val statusAudience = if (statusPrivacy == "CLOSE_FRIENDS") {
                        val filtered = existingAudience.filter { it == uid || (!privateAccount || it in followerUids) }
                        (listOf(uid) + filtered).distinct().take(100)
                    } else {
                        (listOf(uid) + followerUids).distinct().take(100)
                    }
                    batch.update(
                        statusDoc.reference,
                        mapOf(
                            "visibilityPublic" to statusVisibilityPublic,
                            "audienceUids" to statusAudience
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userPath)
            Result.failure(e)
        }
    }

    suspend fun followOrRequestUser(me: PublicProfile, target: PublicProfile): Result<String> {
        val uid = requireUid()
        if (uid == target.uid) return Result.failure(IllegalArgumentException("Kendinizi takip edemezsiniz."))
        return try {
            val followId = "${uid}_${target.uid}"
            val reqId = "${uid}_${target.uid}"
            if (target.privateAccount) {
                val reqRef = db.collection("follow_requests").document(reqId)
                val existing = reqRef.get().await()
                if (existing.exists() && existing.getString("status") == FollowRequestStatus.PENDING.name) {
                    reqRef.delete().await()
                    return Result.success("Takip isteği iptal edildi.")
                }
                val batch = db.batch()
                batch.set(
                    reqRef,
                    mapOf(
                        "fromUid" to uid,
                        "toUid" to target.uid,
                        "fromUsername" to me.username,
                        "fromDisplayName" to me.displayName,
                        "fromPhotoUrl" to me.photoUrl,
                        "toUsername" to target.username,
                        "toDisplayName" to target.displayName,
                        "status" to FollowRequestStatus.PENDING.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    db.collection("notifications").document(),
                    mapOf(
                        "recipientUid" to target.uid,
                        "actorUid" to uid,
                        "actorUsername" to me.username,
                        "actorDisplayName" to me.displayName,
                        "actorPhotoUrl" to me.photoUrl,
                        "type" to NotificationType.FOLLOW_REQUEST.name,
                        "title" to "Yeni takip isteği",
                        "body" to "@${me.username} seni takip etmek istiyor",
                        "targetId" to uid,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                Result.success("Takip isteği gönderildi.")
            } else {
                val followRef = db.collection("follows").document(followId)
                val batch = db.batch()
                batch.set(
                    followRef,
                    mapOf(
                        "followerUid" to uid,
                        "targetUid" to target.uid,
                        "followerUsername" to me.username,
                        "followerDisplayName" to me.displayName,
                        "followerPhotoUrl" to me.photoUrl,
                        "targetUsername" to target.username,
                        "targetDisplayName" to target.displayName,
                        "targetPhotoUrl" to target.photoUrl,
                        "targetPrivate" to target.privateAccount,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("public_profiles").document(target.uid),
                    mapOf(
                        "followersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("public_profiles").document(uid),
                    mapOf(
                        "followingCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("users").document(uid),
                    mapOf(
                        "followingCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    db.collection("notifications").document(),
                    mapOf(
                        "recipientUid" to target.uid,
                        "actorUid" to uid,
                        "actorUsername" to me.username,
                        "actorDisplayName" to me.displayName,
                        "actorPhotoUrl" to me.photoUrl,
                        "type" to NotificationType.NEW_FOLLOWER.name,
                        "title" to "Yeni takipçi",
                        "body" to "@${me.username} seni takip etmeye başladı",
                        "targetId" to uid,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                Result.success("Takip ediliyor.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "follows/${uid}_${target.uid}")
            Result.failure(e)
        }
    }

    suspend fun unfollowUser(targetUid: String): Result<Unit> {
        val uid = requireUid()
        val followId = "${uid}_$targetUid"
        return try {
            val batch = db.batch()
            batch.delete(db.collection("follows").document(followId))
            batch.update(
                db.collection("public_profiles").document(targetUid),
                mapOf(
                    "followersCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("public_profiles").document(uid),
                mapOf(
                    "followingCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "followingCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val sharedPosts = db.collection("posts")
                .whereEqualTo("authorUid", targetUid)
                .whereArrayContains("audienceUids", uid)
                .get()
                .await()
            sharedPosts.documents.forEach { postDoc ->
                batch.update(
                    postDoc.reference,
                    mapOf(
                        "audienceUids" to FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "follows/$followId")
            Result.failure(e)
        }
    }

    suspend fun respondToFollowRequest(request: FollowRequest, accept: Boolean, me: PublicProfile): Result<Unit> {
        val uid = requireUid()
        val reqRef = db.collection("follow_requests").document(request.id.ifBlank { "${request.fromUid}_${request.toUid}" })
        return try {
            val batch = db.batch()
            if (accept) {
                batch.update(
                    reqRef,
                    mapOf(
                        "status" to FollowRequestStatus.ACCEPTED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    db.collection("follows").document("${request.fromUid}_$uid"),
                    mapOf(
                        "followerUid" to request.fromUid,
                        "targetUid" to uid,
                        "followerUsername" to request.fromUsername,
                        "followerDisplayName" to request.fromDisplayName,
                        "followerPhotoUrl" to request.fromPhotoUrl,
                        "targetUsername" to me.username,
                        "targetDisplayName" to me.displayName,
                        "targetPhotoUrl" to me.photoUrl,
                        "targetPrivate" to me.privateAccount,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("public_profiles").document(uid),
                    mapOf(
                        "followersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("users").document(uid),
                    mapOf(
                        "followersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("public_profiles").document(request.fromUid),
                    mapOf(
                        "followingCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val myPostsSnap = db.collection("posts").whereEqualTo("authorUid", uid).get().await()
                myPostsSnap.documents.forEach { postDoc ->
                    batch.update(
                        postDoc.reference,
                        mapOf(
                            "audienceUids" to FieldValue.arrayUnion(request.fromUid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                val myStatusesSnap = db.collection("statuses").whereEqualTo("authorUid", uid).get().await()
                myStatusesSnap.documents.forEach { statusDoc ->
                    val statusPrivacy = statusDoc.getString("privacy") ?: "PUBLIC"
                    if (statusPrivacy != "CLOSE_FRIENDS") {
                        batch.update(
                            statusDoc.reference,
                            mapOf("audienceUids" to FieldValue.arrayUnion(request.fromUid))
                        )
                    }
                }
            } else {
                batch.update(
                    reqRef,
                    mapOf(
                        "status" to FollowRequestStatus.REJECTED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
            Result.failure(e)
        }
    }

    suspend fun blockUser(target: PublicProfile): Result<Unit> {
        val uid = requireUid()
        val path = "users/$uid/blocked_users/${target.uid}"
        return try {
            db.document(path).set(
                mapOf(
                    "blockedUid" to target.uid,
                    "blockedUsername" to target.username,
                    "blockedDisplayName" to target.displayName.ifBlank { target.username },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockedUid: String): Result<Unit> {
        val uid = requireUid()
        val path = "users/$uid/blocked_users/$blockedUid"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(targetId: String, targetType: String, reason: String, details: String): Result<Unit> {
        val uid = requireUid()
        val docRef = db.collection("reports").document()
        return try {
            docRef.set(
                mapOf(
                    "reporterUid" to uid,
                    "targetId" to targetId,
                    "targetType" to targetType,
                    "reason" to reason.trim().ifEmpty { "Genel Bildirim" }.take(120),
                    "details" to details.trim().take(1000),
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }
}
