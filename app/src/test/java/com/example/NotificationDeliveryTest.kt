package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.SystemNotificationBroadcast
import com.example.core.util.ImaChatNotificationHelper
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationDeliveryTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Application>()
        context.getSharedPreferences("imachat_system_notif_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val app = context as Application
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun `newly installed device ignores broadcasts sent before install time`() {
        val installTime = 1_700_000_000_000L
        ImaChatNotificationHelper.recordInstallTimeIfNeeded(context, nowMs = installTime)

        val preInstallBroadcast = SystemNotificationBroadcast(
            id = "old_notif_1",
            title = "Eski Duyuru",
            body = "Yüklemeden önce gönderildi",
            createdAt = Timestamp(Date(installTime - 60_000L))
        )
        val postInstallBroadcast = SystemNotificationBroadcast(
            id = "new_notif_1",
            title = "Yeni Duyuru",
            body = "Yüklü cihaza gönderildi",
            createdAt = Timestamp(Date(installTime + 10_000L))
        )

        val dispatched = mutableListOf<String>()
        ImaChatNotificationHelper.dispatchUnseenBroadcasts(
            context = context,
            broadcasts = listOf(preInstallBroadcast, postInstallBroadcast),
            nowMs = installTime + 15_000L,
            onNotificationDispatched = { dispatched.add(it.id) }
        )

        assertEquals(listOf("new_notif_1"), dispatched)
    }

    @Test
    fun `broadcast is delivered once and never re-sent on subsequent dispatches`() {
        val installTime = 1_700_000_000_000L
        ImaChatNotificationHelper.recordInstallTimeIfNeeded(context, nowMs = installTime)

        val broadcast = SystemNotificationBroadcast(
            id = "once_notif",
            title = "Tek Seferlik",
            body = "Bir daha gönderilmemeli",
            createdAt = Timestamp(Date(installTime + 5_000L))
        )

        val dispatched = mutableListOf<String>()
        repeat(3) {
            ImaChatNotificationHelper.dispatchUnseenBroadcasts(
                context = context,
                broadcasts = listOf(broadcast),
                nowMs = installTime + 10_000L + (it * 5_000L),
                onNotificationDispatched = { item -> dispatched.add(item.id) }
            )
        }

        assertEquals(listOf("once_notif"), dispatched)
    }

    @Test
    fun `evicted old broadcasts remain blocked via monotonic cutoff and never replay`() {
        val installTime = 1_700_000_000_000L
        ImaChatNotificationHelper.recordInstallTimeIfNeeded(context, nowMs = installTime)

        val batch = (1..320).map { index ->
            SystemNotificationBroadcast(
                id = "notif_$index",
                title = "Bildirim $index",
                body = "Mesaj $index",
                createdAt = Timestamp(Date(installTime + index * 1_000L))
            )
        }

        val firstPass = mutableListOf<String>()
        ImaChatNotificationHelper.dispatchUnseenBroadcasts(
            context = context,
            broadcasts = batch,
            nowMs = installTime + 400_000L,
            onNotificationDispatched = { firstPass.add(it.id) }
        )
        assertEquals(320, firstPass.size)

        // Second pass with the oldest evicted entries must still dispatch 0 notifications
        val secondPass = mutableListOf<String>()
        ImaChatNotificationHelper.dispatchUnseenBroadcasts(
            context = context,
            broadcasts = batch,
            nowMs = installTime + 500_000L,
            onNotificationDispatched = { secondPass.add(it.id) }
        )
        assertEquals(emptyList<String>(), secondPass)
    }
}
