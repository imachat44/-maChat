package com.example.core.notifications

object ImaChatForegroundState {
    @Volatile
    var isInForeground: Boolean = false

    @Volatile
    var activeChatId: String? = null

    @Volatile
    var isViewingNotifications: Boolean = false
}
