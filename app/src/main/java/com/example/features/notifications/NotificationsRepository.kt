package com.example.features.notifications

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.NotificationItem
import com.example.core.model.NotificationType
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NotificationsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    fun observeNotifications(uid: String): Flow<List<NotificationItem>> {
        return db.collection("notifications")
            .whereEqualTo("recipientUid", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(
                        NotificationItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.copy(id = doc.id)
                }
                    .filter {
                        it.type != NotificationType.MESSAGE.name &&
                            it.type != NotificationType.GROUP.name
                    }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
    }

    suspend fun markRead(notificationId: String): Result<Unit> {
        val cleanId = notificationId.trim()
        if (cleanId.isEmpty()) return Result.failure(IllegalArgumentException("Geçersiz bildirim kimliği."))
        val path = "notifications/$cleanId"
        return try {
            auth.currentUser ?: return Result.failure(IllegalStateException("Oturum bulunamadı."))
            db.document(path).update("read", true).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllRead(items: List<NotificationItem>): Result<Unit> {
        return try {
            auth.currentUser ?: return Result.failure(IllegalStateException("Oturum bulunamadı."))
            val unread = items.filter { !it.read && it.id.isNotBlank() }
            if (unread.isEmpty()) return Result.success(Unit)

            var firstError: Exception? = null
            unread.chunked(400).forEach { chunk ->
                try {
                    val batch = db.batch()
                    chunk.forEach { item ->
                        batch.update(db.collection("notifications").document(item.id), "read", true)
                    }
                    batch.commit().await()
                } catch (batchErr: Exception) {
                    if (batchErr is CancellationException) throw batchErr
                    // Fallback to per-document updates so one problematic doc never blocks all others.
                    chunk.forEach { item ->
                        try {
                            db.collection("notifications").document(item.id)
                                .update("read", true)
                                .await()
                        } catch (docErr: Exception) {
                            if (docErr is CancellationException) throw docErr
                            if (firstError == null) firstError = docErr
                            handleFirestoreError(docErr, OperationType.UPDATE, "notifications/${item.id}")
                        }
                    }
                }
            }
            val failure = firstError
            if (failure != null) Result.failure(failure) else Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, "notifications")
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        val cleanId = notificationId.trim()
        if (cleanId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Geçersiz bildirim kimliği."))
        }
        val path = "notifications/$cleanId"
        return try {
            auth.currentUser ?: return Result.failure(IllegalStateException("Oturum bulunamadı."))
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotifications(notificationIds: Collection<String>): Result<Unit> {
        val cleanIds = notificationIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) return Result.success(Unit)
        return try {
            auth.currentUser ?: return Result.failure(IllegalStateException("Oturum bulunamadı."))
            var firstError: Exception? = null
            cleanIds.chunked(400).forEach { chunk ->
                try {
                    val batch = db.batch()
                    chunk.forEach { id ->
                        batch.delete(db.collection("notifications").document(id))
                    }
                    batch.commit().await()
                } catch (batchErr: Exception) {
                    if (batchErr is CancellationException) throw batchErr
                    chunk.forEach { id ->
                        try {
                            db.collection("notifications").document(id).delete().await()
                        } catch (docErr: Exception) {
                            if (docErr is CancellationException) throw docErr
                            if (firstError == null) firstError = docErr
                            handleFirestoreError(docErr, OperationType.DELETE, "notifications/$id")
                        }
                    }
                }
            }
            val failure = firstError
            if (failure != null) Result.failure(failure) else Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, "notifications")
            Result.failure(e)
        }
    }
}
