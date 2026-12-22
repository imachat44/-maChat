package com.example.core.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import com.example.core.util.ImaChatNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

/**
 * Legacy foreground service disabled so users never see the permanent
 * "anlık mesajlar ve bildirimler dinleniyor" ongoing notification.
 * Background syncing is handled silently via [ImaChatNotificationSyncJobService].
 */
class ImaChatMessageSyncService : Service() {

    override fun onCreate() {
        super.onCreate()
        ImaChatNotificationHelper.cancelLegacyBackgroundSyncNotification(applicationContext)
        stopSelf()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ImaChatNotificationHelper.cancelLegacyBackgroundSyncNotification(applicationContext)
        stopSelf()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun startSafely(context: Context) {
            val appContext = context.applicationContext
            ImaChatNotificationHelper.ensureChannel(appContext)
            ImaChatNotificationHelper.cancelLegacyBackgroundSyncNotification(appContext)
            runCatching {
                appContext.stopService(Intent(appContext, ImaChatMessageSyncService::class.java))
            }
            val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
            if (uid.isNullOrBlank()) return
            ImaChatNotificationSyncJobService.schedulePeriodic(appContext)
            ImaChatNotificationSyncJobService.scheduleImmediateCheck(appContext)
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext
            ImaChatNotificationHelper.cancelLegacyBackgroundSyncNotification(appContext)
            runCatching {
                appContext.stopService(Intent(appContext, ImaChatMessageSyncService::class.java))
            }
            ImaChatNotificationSyncJobService.cancelAll(appContext)
        }
    }
}
