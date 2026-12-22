package com.example.features.admin

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.Channel
import com.example.core.model.ErrorModeConfig
import com.example.core.model.MaintenanceConfig
import com.example.core.model.ReportEntry
import com.example.core.model.SystemNotificationBroadcast
import com.example.core.model.UserModerationRecord
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.Locale

class AdminControlRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Oturum bulunamadı")

    fun observeMaintenanceConfig(): Flow<MaintenanceConfig> {
        return db.collection("app_config")
            .document("maintenance")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) {
                    MaintenanceConfig(enabled = false)
                } else {
                    snap.toObject(MaintenanceConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: MaintenanceConfig(enabled = false)
                }
            }
    }

    suspend fun updateMaintenanceConfig(
        enabled: Boolean,
        title: String,
        message: String,
        senderUsername: String
    ): Result<Unit> {
        val path = "app_config/maintenance"
        return try {
            val uid = requireUid()
            val cleanTitle = title.trim().ifBlank { "Uygulama Bakımda" }.take(100)
            val cleanMessage = message.trim()
                .ifBlank { "İmaChat şu anda bakım çalışması nedeniyle geçici olarak kullanıma kapalıdır. Lütfen daha sonra tekrar deneyin." }
                .take(600)
            db.document(path).set(
                mapOf(
                    "enabled" to enabled,
                    "title" to cleanTitle,
                    "message" to cleanMessage,
                    "updatedByUid" to uid,
                    "updatedByUsername" to senderUsername.trim().take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeErrorModeConfig(): Flow<ErrorModeConfig> {
        return db.collection("app_config")
            .document("error_mode")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) {
                    ErrorModeConfig(enabled = false)
                } else {
                    snap.toObject(ErrorModeConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: ErrorModeConfig(enabled = false)
                }
            }
    }

    suspend fun updateErrorModeConfig(
        enabled: Boolean,
        senderUsername: String,
        errorCode: Int = 404,
        title: String = "404 · Sayfa Bulunamadı",
        message: String = "İstenen uygulama özelliği şu anda kullanılamıyor veya bulunamadı."
    ): Result<Unit> {
        val path = "app_config/error_mode"
        return try {
            val uid = requireUid()
            val safeCode = errorCode.coerceIn(400, 599)
            val cleanTitle = title.trim().ifBlank { "404 · Sayfa Bulunamadı" }.take(100)
            val cleanMessage = message.trim()
                .ifBlank { "İstenen uygulama özelliği şu anda kullanılamıyor veya bulunamadı." }
                .take(600)
            db.document(path).set(
                mapOf(
                    "enabled" to enabled,
                    "errorCode" to safeCode,
                    "title" to cleanTitle,
                    "message" to cleanMessage,
                    "updatedByUid" to uid,
                    "updatedByUsername" to senderUsername.trim().take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeSystemNotifications(): Flow<List<SystemNotificationBroadcast>> {
        return db.collection("system_notifications")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    SystemNotificationBroadcast::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
    }

    suspend fun sendSystemNotification(
        title: String,
        body: String,
        senderUsername: String
    ): Result<String> {
        val docRef = db.collection("system_notifications").document()
        return try {
            val uid = requireUid()
            val cleanTitle = title.trim().take(100)
            val cleanBody = body.trim().take(500)
            if (cleanTitle.isEmpty() || cleanBody.isEmpty()) {
                return Result.failure(IllegalArgumentException("Bildirim başlığı ve mesajı boş olamaz."))
            }
            docRef.set(
                mapOf(
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "senderUid" to uid,
                    "senderUsername" to senderUsername.trim().take(40),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteSystemNotification(notificationId: String): Result<Unit> {
        val path = "system_notifications/$notificationId"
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

    fun observeMyModeration(uid: String): Flow<UserModerationRecord?> {
        return db.collection("user_moderation")
            .document(uid)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserModerationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
    }

    fun observeMyReports(uid: String): Flow<List<ReportEntry>> {
        return db.collection("reports")
            .whereEqualTo("reporterUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ReportEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
    }

    suspend fun submitModerationAppeal(
        reason: String,
        details: String
    ): Result<String> {
        val docRef = db.collection("reports").document()
        return try {
            val uid = requireUid()
            val cleanReason = reason.trim().ifBlank { "Hesap Açma Talebi" }.take(120)
            val cleanDetails = details.trim().take(1000)
            if (cleanDetails.isEmpty()) {
                return Result.failure(IllegalArgumentException("Lütfen geri bildirim açıklamanızı yazın."))
            }
            docRef.set(
                mapOf(
                    "reporterUid" to uid,
                    "targetId" to uid,
                    "targetType" to "APPEAL",
                    "reason" to cleanReason,
                    "details" to cleanDetails,
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeAllReports(): Flow<List<ReportEntry>> {
        return db.collection("reports")
            .snapshots()
            .map { snap ->
                snap.toObjects(ReportEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
    }

    fun observeAllModerations(): Flow<Map<String, UserModerationRecord>> {
        return db.collection("user_moderation")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserModerationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .associateBy { it.uid.ifBlank { it.id } }
            }
    }

    fun observeAllChannelsForAdmin(): Flow<List<Channel>> {
        return db.collection("channels")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
    }

    suspend fun suspendUser(
        targetUid: String,
        durationDays: Int,
        durationLabel: String,
        reason: String,
        adminUsername: String
    ): Result<Unit> {
        val path = "user_moderation/$targetUid"
        return try {
            val uid = requireUid()
            if (targetUid.isBlank() || targetUid == uid) {
                return Result.failure(IllegalArgumentException("Bu hesap üzerinde erişim engeli uygulanamaz."))
            }
            val isUnlimited = durationDays <= 0 || durationLabel == "Sınırsız"
            val safeDurationLabel = if (isUnlimited) {
                "Sınırsız"
            } else {
                when (durationDays) {
                    1 -> "1 Gün"
                    3 -> "3 Gün"
                    7 -> "7 Gün"
                    30 -> "1 Ay"
                    else -> durationLabel.ifBlank { "1 Gün" }
                }
            }
            val suspendedUntil: Timestamp? = if (isUnlimited) {
                null
            } else {
                val untilMs = System.currentTimeMillis() + (durationDays.toLong() * 86_400_000L)
                Timestamp(Date(untilMs))
            }
            db.document(path).set(
                mapOf(
                    "uid" to targetUid,
                    "status" to "SUSPENDED",
                    "reason" to reason.trim().ifBlank { "Topluluk kuralları ihlali" }.take(300),
                    "durationLabel" to safeDurationLabel,
                    "suspendedUntil" to suspendedUntil,
                    "updatedByUid" to uid,
                    "updatedByUsername" to adminUsername.trim().ifBlank { "imachat" }.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            runCatching {
                db.collection("public_profiles").document(targetUid).update(
                    mapOf(
                        "accountFrozen" to true,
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

    suspend fun liftUserSuspension(
        targetUid: String,
        adminUsername: String
    ): Result<Unit> {
        val path = "user_moderation/$targetUid"
        return try {
            val uid = requireUid()
            if (targetUid.isBlank() || targetUid == uid) {
                return Result.failure(IllegalArgumentException("Geçersiz kullanıcı"))
            }
            db.document(path).set(
                mapOf(
                    "uid" to targetUid,
                    "status" to "ACTIVE",
                    "reason" to "",
                    "durationLabel" to "",
                    "suspendedUntil" to null,
                    "updatedByUid" to uid,
                    "updatedByUsername" to adminUsername.trim().ifBlank { "imachat" }.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            runCatching {
                db.collection("public_profiles").document(targetUid).update(
                    mapOf(
                        "accountFrozen" to false,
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

    suspend fun acceptAppealAndReopenUser(
        reportId: String,
        targetUid: String,
        adminUsername: String
    ): Result<Unit> {
        val modPath = "user_moderation/$targetUid"
        val reportPath = "reports/$reportId"
        return try {
            val uid = requireUid()
            if (targetUid.isBlank() || targetUid == uid) {
                return Result.failure(IllegalArgumentException("Geçersiz kullanıcı"))
            }
            val batch = db.batch()
            batch.set(
                db.document(modPath),
                mapOf(
                    "uid" to targetUid,
                    "status" to "ACTIVE",
                    "reason" to "",
                    "durationLabel" to "",
                    "suspendedUntil" to null,
                    "updatedByUid" to uid,
                    "updatedByUsername" to adminUsername.trim().ifBlank { "imachat" }.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.document(reportPath),
                mapOf(
                    "status" to "RESOLVED",
                    "resolutionNote" to "İtiraz kabul edildi ve hesap yeniden açıldı.",
                    "resolvedByUid" to uid,
                    "resolvedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            runCatching {
                db.collection("public_profiles").document(targetUid).update(
                    mapOf(
                        "accountFrozen" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, modPath)
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccountByAdmin(
        targetUid: String,
        targetUsername: String?,
        reason: String,
        adminUsername: String
    ): Result<Unit> {
        val modPath = "user_moderation/$targetUid"
        return try {
            val uid = requireUid()
            if (targetUid.isBlank() || targetUid == uid) {
                return Result.failure(IllegalArgumentException("Resmi @imachat hesabı silinemez."))
            }
            db.document(modPath).set(
                mapOf(
                    "uid" to targetUid,
                    "status" to "DELETED",
                    "reason" to reason.trim().ifBlank { "Hesap @imachat yönetimi tarafından kalıcı olarak silindi." }.take(300),
                    "durationLabel" to "Kalıcı Silme",
                    "suspendedUntil" to null,
                    "updatedByUid" to uid,
                    "updatedByUsername" to adminUsername.trim().ifBlank { "imachat" }.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            runCatching { db.collection("public_profiles").document(targetUid).delete().await() }
            runCatching { db.collection("users").document(targetUid).delete().await() }

            val rawName = targetUsername?.trim()?.removePrefix("@")?.trim().orEmpty()
            if (rawName.length >= 3) {
                val keys = listOf(
                    rawName.lowercase(Locale.ROOT).replace("\u0307", ""),
                    rawName.lowercase(Locale.ROOT),
                    rawName
                ).distinct()
                for (key in keys) {
                    runCatching { db.collection("usernames").document(key).delete().await() }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, modPath)
            Result.failure(e)
        }
    }

    suspend fun moderateChannel(
        channelId: String,
        status: String,
        durationDays: Int,
        durationLabel: String,
        reason: String
    ): Result<Unit> {
        val path = "channels/$channelId"
        return try {
            val uid = requireUid()
            val cleanReason = reason.trim().ifBlank {
                if (status == "CLOSED") "Kanal @imachat yönetimi tarafından kapatıldı."
                else "Kanal topluluk kuralları nedeniyle kısıtlandı."
            }.take(300)
            val isClosed = status == "CLOSED"
            val isUnlimited = !isClosed && (durationDays <= 0 || durationLabel == "Sınırsız")
            val safeDurationLabel = when {
                isClosed -> "Kalıcı Kapatma"
                isUnlimited -> "Sınırsız"
                durationDays == 1 -> "1 Gün"
                durationDays == 3 -> "3 Gün"
                durationDays == 7 -> "7 Gün"
                durationDays == 30 -> "1 Ay"
                else -> durationLabel.ifBlank { "1 Gün" }
            }
            val moderatedUntil: Timestamp? = when {
                isClosed || isUnlimited -> null
                else -> Timestamp(Date(System.currentTimeMillis() + (durationDays.toLong() * 86_400_000L)))
            }
            db.document(path).update(
                mapOf(
                    "moderationStatus" to if (isClosed) "CLOSED" else "SUSPENDED",
                    "moderationReason" to cleanReason,
                    "moderationDurationLabel" to safeDurationLabel,
                    "moderatedUntil" to moderatedUntil,
                    "moderatedByUid" to uid,
                    "moderatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun reopenChannel(channelId: String): Result<Unit> {
        val path = "channels/$channelId"
        return try {
            val uid = requireUid()
            db.document(path).update(
                mapOf(
                    "moderationStatus" to "ACTIVE",
                    "moderationReason" to "",
                    "moderationDurationLabel" to "",
                    "moderatedUntil" to null,
                    "moderatedByUid" to uid,
                    "moderatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteChannelByAdmin(channelId: String): Result<Unit> {
        val cleanChannelId = channelId.trim()
        if (cleanChannelId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Geçersiz kanal kimliği."))
        }
        val path = "channels/$cleanChannelId"
        return try {
            val uid = requireUid()
            val channelRef = db.collection("channels").document(cleanChannelId)
            while (true) {
                val snap = channelRef.collection("messages").limit(400).get().await()
                if (snap.isEmpty) break
                val batch = db.batch()
                snap.documents.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }
            channelRef.delete().await()
            runCatching {
                db.collection("users").document(uid)
                    .collection("channel_subscriptions").document(cleanChannelId)
                    .delete()
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun markReportResolved(reportId: String, resolutionNote: String = ""): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            val uid = requireUid()
            db.document(path).update(
                mapOf(
                    "status" to "RESOLVED",
                    "resolutionNote" to resolutionNote.trim().take(300),
                    "resolvedByUid" to uid,
                    "resolvedAt" to FieldValue.serverTimestamp()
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

    suspend fun deleteReport(reportId: String): Result<Unit> {
        val path = "reports/$reportId"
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

