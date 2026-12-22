package com.example

import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.stringsForLanguage
import com.example.core.model.ThemeMode
import com.example.core.util.AuthActionLinkUtils
import com.example.core.util.AuthActionPayload
import com.example.core.util.DataUriFetcher
import com.example.core.util.GroupInviteUtils
import com.example.core.util.ImaChatNotificationHelper
import com.example.core.util.LocalAppearanceState
import com.example.core.util.PostShareLinkUtils
import com.example.core.util.SpecialDayResolver
import com.example.core.util.ThemePreferences
import com.example.navigation.ImaChatRoot
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.theme.ImaChatTheme
import com.example.ui.theme.NewYearSnowOverlay
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var pendingNotificationChatId by mutableStateOf<String?>(null)
    private var pendingOpenNotifications by mutableStateOf(false)
    private var pendingGroupInviteCode by mutableStateOf<String?>(null)
    private var pendingOpenPostId by mutableStateOf<String?>(null)
    private var pendingAuthActionPayload by mutableStateOf<AuthActionPayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingNotificationChatId = intent?.getStringExtra(ImaChatNotificationHelper.EXTRA_OPEN_CHAT_ID)
            ?.takeIf { it.isNotBlank() }
        pendingOpenNotifications = intent?.getBooleanExtra(ImaChatNotificationHelper.EXTRA_OPEN_NOTIFICATIONS, false) == true
        pendingGroupInviteCode = GroupInviteUtils.extractInviteCode(intent?.dataString)
        pendingOpenPostId = PostShareLinkUtils.extractPostId(intent?.dataString)
        pendingAuthActionPayload = AuthActionLinkUtils.extractPayload(intent?.dataString)
        ImaChatNotificationHelper.recordInstallTimeIfNeeded(applicationContext)
        Coil.setImageLoader(
            ImageLoader.Builder(applicationContext)
                .components {
                    add(DataUriFetcher.Factory())
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        add(ImageDecoderDecoder.Factory())
                    } else {
                        add(GifDecoder.Factory())
                    }
                }
                .build()
        )
        enableEdgeToEdge()
        setContent {
            val themePreferences = remember { ThemePreferences(applicationContext) }
            val appearance by themePreferences.appearanceFlow
                .collectAsStateWithLifecycle(initialValue = LocalAppearanceState())
            val activeLanguage = remember(appearance.languageCode) {
                AppLanguage.fromCode(appearance.languageCode)
            }
            val activeLocale = remember(activeLanguage) {
                Locale.forLanguageTag(if (activeLanguage == AppLanguage.MICE) "tr" else activeLanguage.code)
            }
            SideEffect {
                Locale.setDefault(activeLocale)
            }
            val baseConfig = LocalConfiguration.current
            val localizedConfig = remember(baseConfig, activeLocale) {
                Configuration(baseConfig).apply {
                    setLocale(activeLocale)
                    setLayoutDirection(activeLocale)
                }
            }
            val layoutDirection = if (activeLanguage == AppLanguage.AR) {
                LayoutDirection.Rtl
            } else {
                LayoutDirection.Ltr
            }
            val localizedStrings = remember(activeLanguage) {
                stringsForLanguage(activeLanguage)
            }

            CompositionLocalProvider(
                LocalAppLanguage provides activeLanguage,
                LocalAppStrings provides localizedStrings,
                LocalConfiguration provides localizedConfig,
                LocalLayoutDirection provides layoutDirection
            ) {
                val todayKey = com.example.features.chat.rememberTodaySpecialDayKey()
                val isNewYearSnowTheme = remember(todayKey) {
                    SpecialDayResolver.isTodayNewYearSnowTheme()
                }
                val isDarkTheme = when (appearance.themeMode) {
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                }
                ImaChatTheme(
                    themeMode = appearance.themeMode,
                    fontScaleOption = appearance.fontScale,
                    isNewYearSnowTheme = isNewYearSnowTheme,
                    useMiceFont = activeLanguage == AppLanguage.MICE
                ) {
                    ImeDismissOnBackEffect()
                    Box(modifier = Modifier.fillMaxSize()) {
                        ImaChatRoot(
                            themePreferences = themePreferences,
                            currentLanguage = activeLanguage,
                            pendingOpenChatId = pendingNotificationChatId,
                            onConsumePendingOpenChatId = { pendingNotificationChatId = null },
                            pendingOpenNotifications = pendingOpenNotifications,
                            onConsumePendingOpenNotifications = { pendingOpenNotifications = false },
                            pendingGroupInviteCode = pendingGroupInviteCode,
                            onConsumePendingGroupInviteCode = { pendingGroupInviteCode = null },
                            pendingOpenPostId = pendingOpenPostId,
                            onConsumePendingOpenPostId = { pendingOpenPostId = null },
                            pendingAuthActionPayload = pendingAuthActionPayload,
                            onConsumePendingAuthActionPayload = { pendingAuthActionPayload = null }
                        )
                        if (isNewYearSnowTheme) {
                            NewYearSnowOverlay(darkTheme = isDarkTheme)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val chatId = intent.getStringExtra(ImaChatNotificationHelper.EXTRA_OPEN_CHAT_ID)
            ?.takeIf { it.isNotBlank() }
        if (chatId != null) {
            pendingNotificationChatId = chatId
        }
        if (intent.getBooleanExtra(ImaChatNotificationHelper.EXTRA_OPEN_NOTIFICATIONS, false)) {
            pendingOpenNotifications = true
        }
        GroupInviteUtils.extractInviteCode(intent.dataString)?.let { code ->
            pendingGroupInviteCode = code
        }
        PostShareLinkUtils.extractPostId(intent.dataString)?.let { postId ->
            pendingOpenPostId = postId
        }
        AuthActionLinkUtils.extractPayload(intent.dataString)?.let { payload ->
            pendingAuthActionPayload = payload
        }
    }
}
