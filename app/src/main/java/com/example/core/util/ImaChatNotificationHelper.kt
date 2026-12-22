package com.example.core.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.model.ChatRoom
import com.example.core.model.ChatType
import com.example.core.model.NotificationItem
import com.example.core.model.NotificationType
import com.example.core.model.PublicProfile
import com.example.core.model.SystemNotificationBroadcast
import com.example.core.model.UserSettings
import com.example.core.model.effectiveLastMessageText

data class IncomingChatNotificationCandidate(
    val chatId: String,
    val title: String,
    val body: String
)

data class IncomingUserNotificationCandidate(
    val notificationId: String,
    val title: String,
    val body: String
)

object ImaChatNotificationHelper {
    const val EXTRA_OPEN_CHAT_ID = "open_chat_id"
    const val EXTRA_OPEN_NOTIFICATIONS = "open_notifications"
    const val SYNC_NOTIFICATION_ID = 41001

    private const val CHANNEL_ID = "imachat_system_announcements"
    private const val CHANNEL_NAME = "İmaChat Resmi Duyuruları"
    private const val CHANNEL_DESC = "İmaChat tarafından gönderilen sistem ve bakım bildirimleri"
    private const val CHAT_CHANNEL_ID = "imachat_chat_messages"
    private const val CHAT_CHANNEL_NAME = "Sohbet Mesajları"
    private const val CHAT_CHANNEL_DESC = "Gelen bireysel ve grup mesaj bildirimleri"
    private const val USER_NOTIF_CHANNEL_ID = "imachat_activity_notifications"
    private const val USER_NOTIF_CHANNEL_NAME = "Etkileşim ve Takip Bildirimleri"
    private const val USER_NOTIF_CHANNEL_DESC = "Takip istekleri, beğeniler, yorumlar ve durum etkileşimleri"
    private const val UPDATE_CHANNEL_ID = "imachat_app_updates"
    private const val UPDATE_CHANNEL_NAME = "Uygulama Güncellemeleri"
    private const val UPDATE_CHANNEL_DESC = "İmaChat yeni sürüm ve güncelleme bildirimleri"
    private const val CALL_CHANNEL_ID = "imachat_voice_calls"
    private const val CALL_CHANNEL_NAME = "Sesli Aramalar"
    private const val CALL_CHANNEL_DESC = "Gelen sesli arama ve cevapsız arama bildirimleri"
    private const val LEGACY_SYNC_CHANNEL_ID = "imachat_background_sync"
    private const val PREFS_NAME = "imachat_system_notif_prefs"
    private const val CHAT_PREFS_NAME = "imachat_chat_notif_prefs"
    private const val USER_NOTIF_PREFS_NAME = "imachat_user_notif_prefs"
    private const val CALL_PREFS_NAME = "imachat_call_notif_prefs"
    private const val KEY_DELIVERED_IDS = "delivered_ids"
    private const val KEY_DELIVERED_LOG = "delivered_log"
    private const val KEY_INSTALL_ANCHOR_MS = "device_install_anchor_ms"
    private const val KEY_EVICTION_CUTOFF_MS = "eviction_cutoff_ms"
    private const val MAX_AGE_MS = 48L * 60L * 60L * 1000L
    private const val FRESH_INSTALL_WINDOW_MS = 10L * 60L * 1000L
    private const val INITIAL_SYNC_GRACE_MS = 15_000L
    private const val MAX_STORED_ENTRIES = 300

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = CHANNEL_DESC
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(channel)
            }
            if (manager.getNotificationChannel(CHAT_CHANNEL_ID) == null) {
                val chatChannel = NotificationChannel(
                    CHAT_CHANNEL_ID,
                    CHAT_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = CHAT_CHANNEL_DESC
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(chatChannel)
            }
            if (manager.getNotificationChannel(USER_NOTIF_CHANNEL_ID) == null) {
                val activityChannel = NotificationChannel(
                    USER_NOTIF_CHANNEL_ID,
                    USER_NOTIF_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = USER_NOTIF_CHANNEL_DESC
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(activityChannel)
            }
            if (manager.getNotificationChannel(UPDATE_CHANNEL_ID) == null) {
                val updateChannel = NotificationChannel(
                    UPDATE_CHANNEL_ID,
                    UPDATE_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = UPDATE_CHANNEL_DESC
                }
                manager.createNotificationChannel(updateChannel)
            }
            if (manager.getNotificationChannel(CALL_CHANNEL_ID) == null) {
                val callChannel = NotificationChannel(
                    CALL_CHANNEL_ID,
                    CALL_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = CALL_CHANNEL_DESC
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(callChannel)
            }
            if (manager.getNotificationChannel(LEGACY_SYNC_CHANNEL_ID) != null) {
                manager.deleteNotificationChannel(LEGACY_SYNC_CHANNEL_ID)
            }
        }
        cancelLegacyBackgroundSyncNotification(context)
    }

    fun cancelLegacyBackgroundSyncNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(SYNC_NOTIFICATION_ID)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                if (manager?.getNotificationChannel(LEGACY_SYNC_CHANNEL_ID) != null) {
                    manager.deleteNotificationChannel(LEGACY_SYNC_CHANNEL_ID)
                }
            }
        }
    }

    fun showAppUpdateNotification(
        context: Context,
        versionName: String,
        releaseNotes: String
    ): Boolean {
        val cleanVersion = versionName.trim().ifBlank { "Yeni" }
        val cleanNotes = releaseNotes.trim().ifBlank {
            "Yeni özellikler ve iyileştirmeler için İmaChat uygulamasını güncelleyin."
        }
        return showSystemNotification(
            context = context,
            notificationId = ("app_update_$cleanVersion").hashCode(),
            title = "İmaChat v$cleanVersion Güncellemesi Hazır",
            body = cleanNotes,
            soundEnabled = true,
            vibrateEnabled = false,
            channelId = UPDATE_CHANNEL_ID
        )
    }

    fun chatNotificationId(chatId: String): Int = ("chat_$chatId").hashCode()

    fun cancelChatNotification(context: Context, chatId: String) {
        if (chatId.isBlank()) return
        runCatching {
            NotificationManagerCompat.from(context).cancel(chatNotificationId(chatId))
        }
    }

    fun callNotificationId(callId: String): Int = ("voice_call_$callId").hashCode()

    fun cancelCallNotification(context: Context, callId: String) {
        if (callId.isBlank()) return
        runCatching {
            NotificationManagerCompat.from(context).cancel(callNotificationId(callId))
        }
    }

    @Synchronized
    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        callerName: String,
        callerUsername: String = "",
        soundEnabled: Boolean = true,
        vibrateEnabled: Boolean = true,
        chatId: String? = null,
        deduplicate: Boolean = false,
        isVideo: Boolean = false,
        isGroup: Boolean = false
    ): Boolean {
        if (callId.isBlank() || !hasNotificationPermission(context)) return false
        ensureChannel(context)
        if (deduplicate) {
            val prefs = context.getSharedPreferences(CALL_PREFS_NAME, Context.MODE_PRIVATE)
            val key = "shown_$callId"
            if (prefs.getBoolean(key, false)) return false
            prefs.edit().putBoolean(key, true).apply()
        }

        val displayTitle = callerName.trim()
            .ifBlank { callerUsername.trim().takeIf { it.isNotEmpty() }?.let { "@$it" }.orEmpty() }
            .ifBlank { "İmaChat Kullanıcısı" }
        val body = when {
            isGroup && isVideo -> "Gelen görüntülü grup araması..."
            isGroup -> "Gelen sesli grup araması..."
            isVideo -> "Gelen görüntülü arama..."
            else -> "Gelen sesli arama..."
        }
        val notifId = callNotificationId(callId)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!chatId.isNullOrBlank()) {
                putExtra(EXTRA_OPEN_CHAT_ID, chatId)
            } else {
                putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = runCatching { buildNotificationLogoBitmap(context) }.getOrNull()
        var defaults = NotificationCompat.DEFAULT_LIGHTS
        if (soundEnabled) defaults = defaults or NotificationCompat.DEFAULT_SOUND
        if (vibrateEnabled) defaults = defaults or NotificationCompat.DEFAULT_VIBRATE

        val builder = NotificationCompat.Builder(context, CALL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_imachat)
            .setContentTitle(displayTitle)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOngoing(true)
            .setDefaults(defaults)
            .setTimeoutAfter(45_000L)
            .setContentIntent(pendingIntent)

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

        return try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    @Synchronized
    fun dispatchIncomingChatNotifications(
        context: Context,
        currentUid: String,
        rooms: List<ChatRoom>,
        directoryProfiles: List<PublicProfile>,
        blockedUids: Set<String>,
        activeOpenChatId: String?,
        isAppInForeground: Boolean,
        msgNotificationsEnabled: Boolean = true,
        groupNotificationsEnabled: Boolean = true,
        soundEnabled: Boolean = true,
        vibrateEnabled: Boolean = true,
        sessionStartMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        onNotificationDispatched: ((IncomingChatNotificationCandidate) -> Unit)? = null
    ) {
        if (currentUid.isBlank() || rooms.isEmpty()) return
        ensureChannel(context)
        val prefs = context.getSharedPreferences(CHAT_PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        var prefsDirty = false
        val canPost = hasNotificationPermission(context)

        rooms.forEach { room ->
            val chatId = room.id
            if (chatId.isBlank()) return@forEach

            val lastMsgMs = room.lastMessageAt?.toDate()?.time ?: room.updatedAt?.toDate()?.time ?: 0L
            val unreadCount = room.unreadCounts[currentUid] ?: 0L
            val senderId = room.lastMessageSenderId
            val messageText = room.effectiveLastMessageText(currentUid).trim()
            val fingerprint = "$lastMsgMs|$senderId|$messageText|$unreadCount"

            val fpKey = "fp_${currentUid}_$chatId"
            val tsKey = "ts_${currentUid}_$chatId"
            val prevFingerprint = prefs.getString(fpKey, null)
            val prevTs = prefs.getLong(tsKey, -1L)

            if (prevFingerprint == fingerprint) return@forEach

            val candidate = evaluateIncomingChatNotification(
                currentUid = currentUid,
                room = room,
                directoryProfiles = directoryProfiles,
                blockedUids = blockedUids,
                activeOpenChatId = activeOpenChatId,
                isAppInForeground = isAppInForeground,
                msgNotificationsEnabled = msgNotificationsEnabled,
                groupNotificationsEnabled = groupNotificationsEnabled,
                sessionStartMs = sessionStartMs,
                prevFingerprint = prevFingerprint,
                prevTs = prevTs
            )

            if (candidate == null) {
                editor.putString(fpKey, fingerprint)
                editor.putLong(tsKey, maxOf(prevTs, lastMsgMs))
                prefsDirty = true
                return@forEach
            }

            if (!canPost && onNotificationDispatched == null) {
                if ((nowMs - lastMsgMs) > 60_000L) {
                    editor.putString(fpKey, fingerprint)
                    editor.putLong(tsKey, maxOf(prevTs, lastMsgMs))
                    prefsDirty = true
                }
                return@forEach
            }

            val shown = if (onNotificationDispatched != null) {
                onNotificationDispatched.invoke(candidate)
                true
            } else {
                showSystemNotification(
                    context = context,
                    notificationId = chatNotificationId(chatId),
                    title = candidate.title,
                    body = candidate.body,
                    soundEnabled = soundEnabled,
                    vibrateEnabled = vibrateEnabled,
                    channelId = CHAT_CHANNEL_ID,
                    extraChatId = chatId
                )
            }

            if (shown) {
                editor.putString(fpKey, fingerprint)
                editor.putLong(tsKey, maxOf(prevTs, lastMsgMs))
                prefsDirty = true
            }
        }

        if (prefsDirty) {
            editor.apply()
        }
    }

    internal fun evaluateIncomingChatNotification(
        currentUid: String,
        room: ChatRoom,
        directoryProfiles: List<PublicProfile>,
        blockedUids: Set<String>,
        activeOpenChatId: String?,
        isAppInForeground: Boolean,
        msgNotificationsEnabled: Boolean = true,
        groupNotificationsEnabled: Boolean = true,
        sessionStartMs: Long,
        prevFingerprint: String? = null,
        prevTs: Long = -1L
    ): IncomingChatNotificationCandidate? {
        val chatId = room.id
        if (currentUid.isBlank() || chatId.isBlank()) return null

        val lastMsgMs = room.lastMessageAt?.toDate()?.time ?: room.updatedAt?.toDate()?.time ?: 0L
        val unreadCount = room.unreadCounts[currentUid] ?: 0L
        val senderId = room.lastMessageSenderId
        val messageText = room.effectiveLastMessageText(currentUid).trim()
        val fingerprint = "$lastMsgMs|$senderId|$messageText|$unreadCount"
        if (prevFingerprint == fingerprint) return null

        val isPreExistingInitialSync = prevFingerprint == null && lastMsgMs < (sessionStartMs - INITIAL_SYNC_GRACE_MS)
        val isSelfOrEmpty = senderId.isBlank() || senderId == currentUid || messageText.isBlank() || unreadCount <= 0L
        val isGroup = room.chatType == ChatType.GROUP.name
        val otherUid = if (!isGroup) room.memberUids.firstOrNull { it != currentUid } else null
        val isBlocked = !isGroup && otherUid != null && otherUid in blockedUids
        val isMuted = currentUid in room.mutedByUids
        val isHidden = currentUid in room.hiddenByUids
        val isSettingDisabled = if (isGroup) !groupNotificationsEnabled else !msgNotificationsEnabled
        val isViewingThisChat = isAppInForeground && activeOpenChatId == chatId
        val isOlderThanPrevious = prevTs > 0L && lastMsgMs in 1L until prevTs

        if (isPreExistingInitialSync || isSelfOrEmpty || isBlocked || isMuted || isHidden || isSettingDisabled || isViewingThisChat || isOlderThanPrevious) {
            return null
        }

        val senderName = resolveSenderDisplayName(room, senderId, directoryProfiles)
        return if (isGroup) {
            IncomingChatNotificationCandidate(
                chatId = chatId,
                title = room.groupName.ifBlank { "Grup Sohbeti" },
                body = "$senderName: $messageText"
            )
        } else {
            IncomingChatNotificationCandidate(
                chatId = chatId,
                title = senderName,
                body = messageText
            )
        }
    }

    private fun resolveSenderDisplayName(
        room: ChatRoom,
        senderId: String,
        directoryProfiles: List<PublicProfile>
    ): String {
        val dirMatch = directoryProfiles.firstOrNull { it.uid == senderId }
        if (dirMatch != null) {
            return dirMatch.displayName.ifBlank { dirMatch.username }.ifBlank { "Kullanıcı" }
        }
        val summary = room.memberSummaries[senderId]
        val summaryDisplay = (summary?.get("displayName") as? String)?.trim().orEmpty()
        val summaryUsername = (summary?.get("username") as? String)?.trim().orEmpty()
        return summaryDisplay.ifBlank { summaryUsername }.ifBlank { "Kullanıcı" }
    }

    @Synchronized
    fun dispatchIncomingUserNotifications(
        context: Context,
        currentUid: String,
        items: List<NotificationItem>,
        blockedUids: Set<String>,
        settings: UserSettings,
        isViewingNotifications: Boolean,
        isAppInForeground: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        onNotificationDispatched: ((IncomingUserNotificationCandidate) -> Unit)? = null
    ) {
        if (currentUid.isBlank() || items.isEmpty()) return
        ensureChannel(context)
        val prefs = context.getSharedPreferences(USER_NOTIF_PREFS_NAME, Context.MODE_PRIVATE)
        val anchorKey = "anchor_$currentUid"
        val deliveredKey = "delivered_$currentUid"
        val anchorMs = if (prefs.contains(anchorKey)) {
            prefs.getLong(anchorKey, nowMs - INITIAL_SYNC_GRACE_MS)
        } else {
            val initialAnchor = nowMs - INITIAL_SYNC_GRACE_MS
            prefs.edit().putLong(anchorKey, initialAnchor).apply()
            initialAnchor
        }

        val deliveredMap = loadDeliveredEntriesFromString(prefs.getString(deliveredKey, null))
        val canPost = hasNotificationPermission(context)
        var changed = false

        items
            .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            .forEach { item ->
                val id = item.id
                if (id.isBlank() || id in deliveredMap) return@forEach

                val createdMs = item.createdAt?.toDate()?.time ?: return@forEach
                if (createdMs < anchorMs || item.read) {
                    deliveredMap[id] = createdMs
                    changed = true
                    return@forEach
                }

                val candidate = evaluateIncomingUserNotification(
                    currentUid = currentUid,
                    item = item,
                    blockedUids = blockedUids,
                    settings = settings,
                    isViewingNotifications = isViewingNotifications,
                    isAppInForeground = isAppInForeground,
                    alreadyDelivered = false
                )

                if (candidate == null) {
                    deliveredMap[id] = createdMs
                    changed = true
                    return@forEach
                }

                if (!canPost && onNotificationDispatched == null) {
                    if ((nowMs - createdMs) > MAX_AGE_MS) {
                        deliveredMap[id] = createdMs
                        changed = true
                    }
                    return@forEach
                }

                val shown = if (onNotificationDispatched != null) {
                    onNotificationDispatched.invoke(candidate)
                    true
                } else {
                    showSystemNotification(
                        context = context,
                        notificationId = ("user_notif_$id").hashCode(),
                        title = candidate.title,
                        body = candidate.body,
                        soundEnabled = settings.soundEnabled,
                        vibrateEnabled = settings.vibrateEnabled,
                        channelId = USER_NOTIF_CHANNEL_ID,
                        extraOpenNotifications = true
                    )
                }

                if (shown) {
                    deliveredMap[id] = createdMs
                    changed = true
                }
            }

        if (changed) {
            val retained = deliveredMap.entries
                .sortedBy { it.value }
                .takeLast(MAX_STORED_ENTRIES)
                .joinToString("\n") { "${it.value}|${it.key}" }
            prefs.edit().putString(deliveredKey, retained).apply()
        }
    }

    internal fun evaluateIncomingUserNotification(
        currentUid: String,
        item: NotificationItem,
        blockedUids: Set<String>,
        settings: UserSettings,
        isViewingNotifications: Boolean,
        isAppInForeground: Boolean,
        alreadyDelivered: Boolean = false
    ): IncomingUserNotificationCandidate? {
        if (currentUid.isBlank() || item.id.isBlank() || alreadyDelivered || item.read) return null
        if (item.recipientUid.isNotBlank() && item.recipientUid != currentUid) return null
        if (item.actorUid.isNotBlank() && (item.actorUid == currentUid || item.actorUid in blockedUids)) return null
        if (isAppInForeground && isViewingNotifications) return null

        val type = item.type
        if (type == NotificationType.MESSAGE.name || type == NotificationType.GROUP.name) {
            return null
        }

        val allowedBySettings = when (type) {
            NotificationType.FOLLOW_REQUEST.name -> settings.followRequestNotifications
            NotificationType.NEW_FOLLOWER.name -> settings.newFollowerNotifications
            NotificationType.STATUS_LIKE.name,
            NotificationType.STATUS_COMMENT.name -> settings.statusNotifications && settings.likeCommentNotifications
            NotificationType.POST_LIKE.name,
            NotificationType.POST_COMMENT.name -> settings.likeCommentNotifications
            NotificationType.VOICE_CALL.name -> settings.callNotifications
            else -> true
        }
        if (!allowedBySettings) return null

        val actorLabel = item.actorDisplayName.trim()
            .ifBlank { item.actorUsername.trim().takeIf { it.isNotEmpty() }?.let { "@$it" }.orEmpty() }
            .ifBlank { "İmaChat" }
        val resolvedTitle = item.title.trim().ifBlank { actorLabel }
        val resolvedBody = item.body.trim().ifBlank {
            when (type) {
                NotificationType.FOLLOW_REQUEST.name -> "$actorLabel seni takip etmek istiyor."
                NotificationType.NEW_FOLLOWER.name -> "$actorLabel seni takip etmeye başladı."
                NotificationType.STATUS_LIKE.name -> "$actorLabel durumunu beğendi."
                NotificationType.STATUS_COMMENT.name -> "$actorLabel durumuna yorum yaptı."
                NotificationType.POST_LIKE.name -> "$actorLabel gönderini beğendi."
                NotificationType.POST_COMMENT.name -> "$actorLabel gönderine yorum yaptı."
                NotificationType.VOICE_CALL.name -> "$actorLabel seni sesli aradı."
                else -> "Yeni bir bildirimin var."
            }
        }
        return IncomingUserNotificationCandidate(
            notificationId = item.id,
            title = resolvedTitle,
            body = resolvedBody
        )
    }

    @Synchronized
    fun recordInstallTimeIfNeeded(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.contains(KEY_INSTALL_ANCHOR_MS)) {
            return prefs.getLong(KEY_INSTALL_ANCHOR_MS, nowMs)
        }

        val firstInstallMs = readPackageFirstInstallTime(context)
        val hasExistingHistory = prefs.contains(KEY_DELIVERED_LOG) || prefs.contains(KEY_DELIVERED_IDS)
        val anchorMs = when {
            hasExistingHistory -> firstInstallMs?.coerceAtMost(nowMs) ?: nowMs
            firstInstallMs != null && (nowMs - firstInstallMs) in 0L..FRESH_INSTALL_WINDOW_MS -> firstInstallMs
            else -> nowMs
        }

        prefs.edit().putLong(KEY_INSTALL_ANCHOR_MS, anchorMs).apply()
        return anchorMs
    }

    @Synchronized
    fun dispatchUnseenBroadcasts(
        context: Context,
        broadcasts: List<SystemNotificationBroadcast>,
        soundEnabled: Boolean = true,
        vibrateEnabled: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
        onNotificationDispatched: ((SystemNotificationBroadcast) -> Unit)? = null
    ) {
        if (broadcasts.isEmpty()) return
        ensureChannel(context)
        val installAnchorMs = recordInstallTimeIfNeeded(context, nowMs)

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val deliveredMap = loadDeliveredEntries(prefs)
        var evictionCutoffMs = prefs.getLong(KEY_EVICTION_CUTOFF_MS, 0L)
        val canPost = hasNotificationPermission(context)
        var changed = false

        broadcasts
            .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            .forEach { broadcast ->
                val id = broadcast.id
                if (id.isBlank() || id in deliveredMap) return@forEach

                // Wait until Firestore server timestamp resolves before evaluating install cutoff
                val createdMs = broadcast.createdAt?.toDate()?.time ?: return@forEach

                val isPreInstall = createdMs < installAnchorMs
                val isBeforeEvictionCutoff = evictionCutoffMs > 0L && createdMs <= evictionCutoffMs

                if (isPreInstall || isBeforeEvictionCutoff) {
                    // Never valid for devices installed after this notification was sent
                    deliveredMap[id] = createdMs
                    changed = true
                    return@forEach
                }

                if (!canPost) {
                    if ((nowMs - createdMs) > MAX_AGE_MS) {
                        deliveredMap[id] = createdMs
                        changed = true
                    }
                    return@forEach
                }

                val shown = if (onNotificationDispatched != null) {
                    onNotificationDispatched.invoke(broadcast)
                    true
                } else {
                    showSystemNotification(
                        context = context,
                        notificationId = id.hashCode(),
                        title = broadcast.title.ifBlank { "İmaChat" },
                        body = broadcast.body,
                        soundEnabled = soundEnabled,
                        vibrateEnabled = vibrateEnabled
                    )
                }

                if (shown) {
                    deliveredMap[id] = createdMs
                    changed = true
                }
            }

        if (changed) {
            val sortedEntries = deliveredMap.entries.sortedBy { it.value }
            val retainedEntries = if (sortedEntries.size > MAX_STORED_ENTRIES) {
                val droppedCount = sortedEntries.size - MAX_STORED_ENTRIES
                val dropped = sortedEntries.take(droppedCount)
                val maxDroppedMs = dropped.maxOfOrNull { it.value } ?: 0L
                if (maxDroppedMs > evictionCutoffMs) {
                    evictionCutoffMs = maxDroppedMs
                }
                sortedEntries.drop(droppedCount)
            } else {
                sortedEntries
            }

            val serialized = retainedEntries.joinToString("\n") { "${it.value}|${it.key}" }
            prefs.edit()
                .putString(KEY_DELIVERED_LOG, serialized)
                .putLong(KEY_EVICTION_CUTOFF_MS, evictionCutoffMs)
                .remove(KEY_DELIVERED_IDS)
                .apply()
        }
    }

    fun showSystemNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        soundEnabled: Boolean = true,
        vibrateEnabled: Boolean = true,
        channelId: String = CHANNEL_ID,
        extraChatId: String? = null,
        extraOpenNotifications: Boolean = false
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!extraChatId.isNullOrBlank()) {
                putExtra(EXTRA_OPEN_CHAT_ID, extraChatId)
            }
            if (extraOpenNotifications) {
                putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = runCatching {
            buildNotificationLogoBitmap(context)
        }.getOrNull()

        var defaults = NotificationCompat.DEFAULT_LIGHTS
        if (soundEnabled) defaults = defaults or NotificationCompat.DEFAULT_SOUND
        if (vibrateEnabled) defaults = defaults or NotificationCompat.DEFAULT_VIBRATE

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_imachat)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setDefaults(defaults)
            .setContentIntent(pendingIntent)

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun buildNotificationLogoBitmap(context: Context): Bitmap? {
        val rawFg = BitmapFactory.decodeResource(context.resources, R.drawable.ic_launcher_owl_fg)
            ?: return BitmapFactory.decodeResource(context.resources, R.drawable.imachat_logo)
        val size = 192
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                size.toFloat(),
                intArrayOf(0xFF20C9C3.toInt(), 0xFF2878F0.toInt(), 0xFF8664E8.toInt()),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        // Trim transparent outer margins and preserve aspect ratio inside the circular safe zone.
        val bounds = findOpaqueBounds(rawFg)
        val srcW = (bounds.width()).coerceAtLeast(1)
        val srcH = (bounds.height()).coerceAtLeast(1)
        val maxContentSize = size * 0.62f
        val scale = minOf(maxContentSize / srcW.toFloat(), maxContentSize / srcH.toFloat())
        val drawW = srcW * scale
        val drawH = srcH * scale
        val left = ((size - drawW) / 2f).toInt()
        val top = ((size - drawH) / 2f).toInt()
        val destRect = Rect(left, top, (left + drawW).toInt(), (top + drawH).toInt())
        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(rawFg, bounds, destRect, fgPaint)
        return output
    }

    private fun findOpaqueBounds(bitmap: Bitmap): Rect {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return Rect(0, 0, w.coerceAtLeast(1), h.coerceAtLeast(1))
        val step = maxOf(1, minOf(w, h) / 128)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        var y = 0
        while (y < h) {
            val rowOffset = y * w
            var x = 0
            while (x < w) {
                val alpha = (pixels[rowOffset + x] ushr 24) and 0xFF
                if (alpha > 20) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
                x += step
            }
            y += step
        }
        if (maxX < minX || maxY < minY) {
            return Rect(0, 0, w, h)
        }
        return Rect(
            (minX - step).coerceAtLeast(0),
            (minY - step).coerceAtLeast(0),
            (maxX + step + 1).coerceAtMost(w),
            (maxY + step + 1).coerceAtMost(h)
        )
    }

    private fun readPackageFirstInstallTime(context: Context): Long? {
        return runCatching {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            pkgInfo.firstInstallTime.takeIf { it > 0L }
        }.getOrNull()
    }

    private fun loadDeliveredEntries(prefs: android.content.SharedPreferences): LinkedHashMap<String, Long> {
        val result = loadDeliveredEntriesFromString(prefs.getString(KEY_DELIVERED_LOG, null))
        val legacyIds = prefs.getStringSet(KEY_DELIVERED_IDS, emptySet()).orEmpty()
        legacyIds.forEach { legacyId ->
            if (legacyId.isNotBlank() && legacyId !in result) {
                result[legacyId] = 0L
            }
        }
        return result
    }

    private fun loadDeliveredEntriesFromString(rawLog: String?): LinkedHashMap<String, Long> {
        val result = LinkedHashMap<String, Long>()
        if (!rawLog.isNullOrBlank()) {
            rawLog.lineSequence().forEach { line ->
                val sep = line.indexOf('|')
                if (sep > 0 && sep + 1 < line.length) {
                    val ts = line.substring(0, sep).toLongOrNull() ?: 0L
                    val id = line.substring(sep + 1)
                    if (id.isNotBlank()) {
                        result[id] = ts
                    }
                }
            }
        }
        return result
    }
}
