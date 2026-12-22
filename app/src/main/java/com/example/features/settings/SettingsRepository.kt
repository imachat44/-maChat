package com.example.features.settings

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.UserSettings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SettingsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Oturum açık değil.")

    fun observeSettings(uid: String): Flow<UserSettings> {
        return db.collection("users").document(uid)
            .collection("settings").document("preferences")
            .snapshots()
            .map { snap ->
                snap.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserSettings(uid = uid)
            }
    }

    suspend fun updateSettings(updates: Map<String, Any>): Result<Unit> {
        val uid = requireUid()
        val path = "users/$uid/settings/preferences"
        return try {
            val payload = updates.toMutableMap().apply {
                this["uid"] = uid
                this["updatedAt"] = FieldValue.serverTimestamp()
            }
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivacySyncOnProfile(
        privateAccount: Boolean? = null,
        allowMessageWithoutFollow: Boolean? = null,
        whoCanMessage: String? = null,
        whoCanCall: String? = null,
        onlineNow: Boolean? = null
    ): Result<Unit> {
        val uid = requireUid()
        return try {
            val userUpdates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (privateAccount != null) userUpdates["privateAccount"] = privateAccount
            if (allowMessageWithoutFollow != null) userUpdates["allowMessageWithoutFollow"] = allowMessageWithoutFollow
            if (onlineNow != null) userUpdates["onlineNow"] = onlineNow

            val publicUpdates = userUpdates.toMutableMap()
            if (whoCanMessage != null) publicUpdates["whoCanMessage"] = whoCanMessage
            if (whoCanCall != null) publicUpdates["whoCanCall"] = whoCanCall

            val batch = db.batch()
            batch.update(db.collection("users").document(uid), userUpdates)
            batch.update(db.collection("public_profiles").document(uid), publicUpdates)
            if (privateAccount != null) {
                val myPostsSnap = db.collection("posts").whereEqualTo("authorUid", uid).get().await()
                if (!myPostsSnap.isEmpty) {
                    val followerUids = db.collection("follows")
                        .whereEqualTo("targetUid", uid)
                        .get()
                        .await()
                        .documents
                        .mapNotNull { it.getString("followerUid") }
                    val syncedAudience = (listOf(uid) + followerUids).distinct().take(200)
                    myPostsSnap.documents.forEach { postDoc ->
                        batch.update(
                            postDoc.reference,
                            mapOf(
                                "visibilityPublic" to !privateAccount,
                                "audienceUids" to syncedAudience,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }
}
