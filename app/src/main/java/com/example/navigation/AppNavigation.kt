package com.example.navigation

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.ui.components.ImeAwareBackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.firebase.FirestoreProvider
import com.example.core.notifications.ImaChatForegroundState
import com.example.core.notifications.ImaChatMessageSyncService
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.ChatRoom
import com.example.core.model.ChatType
import com.example.core.model.FontScaleOption
import com.example.core.model.GroupInvite
import com.example.core.model.ProfilePost
import com.example.core.model.PublicProfile
import com.example.core.model.ThemeMode
import com.example.core.model.UiState
import com.example.core.model.effectiveLastMessageText
import com.example.core.model.safeEnum
import com.example.core.util.AuthActionPayload
import com.example.core.util.ImaChatNotificationHelper
import com.example.core.util.ThemePreferences
import com.example.features.admin.AdminControlRepository
import com.example.features.admin.AdminControlViewModel
import com.example.features.admin.ImaChatAdminScreen
import com.example.features.admin.MaintenanceLockScreen
import com.example.features.admin.SimulatedErrorScreen
import com.example.features.auth.AccountClosureLifecycle
import com.example.features.auth.AccountSwitcherSheet
import com.example.features.auth.AddAccountDialogSheet
import com.example.features.auth.AuthActionLinkDialog
import com.example.features.auth.AuthRepository
import com.example.features.auth.AuthScreen
import com.example.features.auth.AuthViewModel
import com.example.features.auth.ClosedAccountGateScreen
import com.example.features.auth.ClosedAccountStatus
import com.example.features.auth.MultiAccountManager
import com.example.features.auth.SavedAccountEntry
import com.example.features.auth.SplashScreen
import com.example.ui.components.SkeletonListPlaceholder
import com.example.ui.components.isOfficialVerifiedUsername
import com.example.core.model.CallMediaType
import com.example.features.calls.ActiveCallMiniBanner
import com.example.features.calls.ActiveGroupCallMiniBanner
import com.example.features.calls.CallPhase
import com.example.features.calls.CallsRepository
import com.example.features.calls.CallsScreen
import com.example.features.calls.CallsViewModel
import com.example.features.calls.GroupCallOverlay
import com.example.features.calls.GroupCallPhase
import com.example.features.calls.GroupCallsRepository
import com.example.features.calls.GroupCallsViewModel
import com.example.features.calls.VoiceCallOverlay
import com.example.features.channels.ChannelDetailScreen
import com.example.features.channels.ChannelRepository
import com.example.features.channels.ChannelViewModel
import com.example.features.channels.ChannelsScreen
import com.example.features.chat.ChatDetailScreen
import com.example.features.chat.ChatListScreen
import com.example.features.chat.ChatRepository
import com.example.features.chat.ChatViewModel
import com.example.features.chat.GroupInvitePreviewDialog
import com.example.features.notifications.NotificationsRepository
import com.example.features.notifications.NotificationsScreen
import com.example.features.profile.OtherUserProfileScreen
import com.example.features.profile.ProfileFollowRepository
import com.example.features.profile.ProfileScreen
import com.example.features.profile.ProfileViewModel
import com.example.features.profile.UserNotFoundProfileScreen
import com.example.features.settings.SavedPostsScreen
import com.example.features.settings.SettingsCategory
import com.example.features.settings.SettingsDetailScreen
import com.example.features.settings.SettingsMainScreen
import com.example.features.settings.SettingsRepository
import com.example.features.settings.SettingsViewModel
import com.example.features.status.StatusAuthorGroup
import com.example.features.status.StatusRepository
import com.example.features.status.StatusScreen
import com.example.features.status.StatusViewModel
import com.example.features.status.StatusViewerDialog
import com.example.features.status.buildAuthorStatusGroupForUser
import com.example.features.update.AppUpdateDialog
import com.example.features.update.AppUpdateViewModel
import com.example.ui.theme.PrimaryBlue
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private data class StatusViewerSession(
    val groups: List<StatusAuthorGroup>,
    val activeAuthorUid: String,
    val activeStoryIndex: Int,
    val pausedForProfile: Boolean = false
)

enum class MainTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    CHAT(
        selectedIcon = Icons.Rounded.Forum,
        unselectedIcon = Icons.Outlined.Forum,
        testTag = "nav_tab_chat"
    ),
    STATUS(
        selectedIcon = Icons.Rounded.DonutLarge,
        unselectedIcon = Icons.Outlined.DonutLarge,
        testTag = "nav_tab_status"
    ),
    CHANNELS(
        selectedIcon = Icons.Rounded.Campaign,
        unselectedIcon = Icons.Outlined.Campaign,
        testTag = "nav_tab_channels"
    ),
    CALLS(
        selectedIcon = Icons.Rounded.Call,
        unselectedIcon = Icons.Outlined.Call,
        testTag = "nav_tab_calls"
    ),
    PROFILE(
        selectedIcon = Icons.Rounded.AccountCircle,
        unselectedIcon = Icons.Outlined.AccountCircle,
        testTag = "nav_tab_profile"
    );

    fun title(strings: AppStrings): String = when (this) {
        CHAT -> strings.tabChat
        STATUS -> strings.tabStatus
        CALLS -> strings.tabCalls
        CHANNELS -> strings.tabChannels
        PROFILE -> strings.tabProfile
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun ImaChatRoot(
    themePreferences: ThemePreferences,
    currentLanguage: AppLanguage,
    pendingOpenChatId: String? = null,
    onConsumePendingOpenChatId: () -> Unit = {},
    pendingOpenNotifications: Boolean = false,
    onConsumePendingOpenNotifications: () -> Unit = {},
    pendingGroupInviteCode: String? = null,
    onConsumePendingGroupInviteCode: () -> Unit = {},
    pendingOpenPostId: String? = null,
    onConsumePendingOpenPostId: () -> Unit = {},
    pendingAuthActionPayload: AuthActionPayload? = null,
    onConsumePendingAuthActionPayload: () -> Unit = {}
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val db = remember(application) { FirestoreProvider.get(application) }
    val auth = remember { Firebase.auth }
    val multiAccountManager = remember(application) { MultiAccountManager(application) }
    val savedAccounts by multiAccountManager.accountsFlow.collectAsStateWithLifecycle()
    val currentUser by remember(auth) { auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val scope = rememberCoroutineScope()

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var pendingPostSignOutNotice by rememberSaveable { mutableStateOf<String?>(null) }

    val appUpdateViewModel: AppUpdateViewModel = viewModel(key = "app_update_vm")
    val updateUiState by appUpdateViewModel.uiState.collectAsStateWithLifecycle()
    val rootLifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(showSplash) {
        if (!showSplash) {
            appUpdateViewModel.checkForUpdates(context = context, manual = false)
        }
    }

    LaunchedEffect(showSplash, currentUser?.uid) {
        val activeUid = currentUser?.uid
        if (activeUid == null) {
            ImaChatForegroundState.activeChatId = null
            ImaChatForegroundState.isViewingNotifications = false
            ImaChatMessageSyncService.stop(context)
            appUpdateViewModel.stopRealtimeUpdateObserver()
        } else if (!showSplash) {
            appUpdateViewModel.startRealtimeUpdateObserver(context = context, uid = activeUid)
            appUpdateViewModel.checkForUpdatesAfterAuth(context = context)
        }
    }

    DisposableEffect(rootLifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ImaChatForegroundState.isInForeground = true
                appUpdateViewModel.onResumeFromSettings(context)
                if (auth.currentUser != null) {
                    ImaChatMessageSyncService.startSafely(context)
                }
            } else if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                ImaChatForegroundState.isInForeground = false
            }
        }
        rootLifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            ImaChatForegroundState.isInForeground = false
            rootLifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (showSplash) {
        SplashScreen(onFinished = { showSplash = false })
        return
    }

    val user = currentUser
    if (user == null) {
        val authViewModel: AuthViewModel = viewModel(
            key = "auth_vm",
            factory = viewModelFactory {
                initializer { AuthViewModel(AuthRepository(db, auth, multiAccountManager), multiAccountManager) }
            }
        )
        LaunchedEffect(pendingPostSignOutNotice) {
            pendingPostSignOutNotice?.let { notice ->
                authViewModel.setInfoMessage(notice)
                pendingPostSignOutNotice = null
            }
        }
        AuthScreen(
            viewModel = authViewModel,
            savedAccounts = savedAccounts,
            currentLanguage = currentLanguage,
            onSelectLanguage = { lang ->
                scope.launch { themePreferences.setLanguageCode(lang.code) }
            }
        )
    } else {
        key(user.uid) {
            AuthenticatedImaChatShell(
                uid = user.uid,
                multiAccountManager = multiAccountManager,
                themePreferences = themePreferences,
                currentLanguage = currentLanguage,
                appUpdateViewModel = appUpdateViewModel,
                pendingOpenChatId = pendingOpenChatId,
                onConsumePendingOpenChatId = onConsumePendingOpenChatId,
                pendingOpenNotifications = pendingOpenNotifications,
                onConsumePendingOpenNotifications = onConsumePendingOpenNotifications,
                pendingGroupInviteCode = pendingGroupInviteCode,
                onConsumePendingGroupInviteCode = onConsumePendingGroupInviteCode,
                pendingOpenPostId = pendingOpenPostId,
                onConsumePendingOpenPostId = onConsumePendingOpenPostId,
                onAccountExpiredDeleted = {
                    pendingPostSignOutNotice =
                        "30 günlük yeniden aktifleştirme süresi dolduğu için kapatılan hesabınız kalıcı olarak silindi."
                }
            )
        }
    }

    pendingAuthActionPayload?.let { payload ->
        AuthActionLinkDialog(
            payload = payload,
            auth = auth,
            onEmailVerifiedOrChanged = { updatedEmail ->
                val activeUser = auth.currentUser
                if (activeUser != null && !updatedEmail.isNullOrBlank()) {
                    val userRef = db.collection("users").document(activeUser.uid)
                    val snap = userRef.get().await()
                    val oldUsername = snap.getString("username")?.trim().orEmpty()
                    val existingEmail = snap.getString("email")?.trim().orEmpty()
                    if (!existingEmail.equals(updatedEmail.trim(), ignoreCase = true)) {
                        userRef.update("email", updatedEmail.trim()).await()
                        if (oldUsername.isNotEmpty()) {
                            val key = oldUsername.lowercase(java.util.Locale.ROOT).replace("\u0307", "")
                            runCatching {
                                db.collection("usernames").document(key).update("email", updatedEmail.trim()).await()
                            }
                        }
                        multiAccountManager.recordSignedInAccount(
                            uid = activeUser.uid,
                            email = updatedEmail.trim(),
                            username = oldUsername,
                            displayName = snap.getString("displayName").orEmpty(),
                            photoUrl = snap.getString("photoUrl").orEmpty()
                        )
                    }
                }
            },
            onDismiss = onConsumePendingAuthActionPayload
        )
    }

    AppUpdateDialog(
        state = updateUiState,
        onStartDownload = { appUpdateViewModel.startDownload(context) },
        onInstallNow = { appUpdateViewModel.installApk(context) },
        onOpenInstallPermissionSettings = { },
        onRetry = { appUpdateViewModel.retry(context) },
        onCancelDownload = { appUpdateViewModel.cancelDownload() },
        onDismiss = { appUpdateViewModel.dismissOptionalUpdate() }
    )
}

@Composable
private fun AuthenticatedImaChatShell(
    uid: String,
    multiAccountManager: MultiAccountManager,
    themePreferences: ThemePreferences,
    currentLanguage: AppLanguage,
    appUpdateViewModel: AppUpdateViewModel,
    pendingOpenChatId: String? = null,
    onConsumePendingOpenChatId: () -> Unit = {},
    pendingOpenNotifications: Boolean = false,
    onConsumePendingOpenNotifications: () -> Unit = {},
    pendingGroupInviteCode: String? = null,
    onConsumePendingGroupInviteCode: () -> Unit = {},
    pendingOpenPostId: String? = null,
    onConsumePendingOpenPostId: () -> Unit = {},
    onAccountExpiredDeleted: () -> Unit = {}
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val db = remember(application) { FirestoreProvider.get(application) }
    val auth = remember { Firebase.auth }
    val strings = LocalAppStrings.current

    val chatViewModel: ChatViewModel = viewModel(
        key = "chat_$uid",
        factory = viewModelFactory {
            initializer { ChatViewModel(ChatRepository(db, auth), uid) }
        }
    )
    val profileViewModel: ProfileViewModel = viewModel(
        key = "profile_$uid",
        factory = viewModelFactory {
            initializer { ProfileViewModel(ProfileFollowRepository(db, auth), uid) }
        }
    )
    val statusViewModel: StatusViewModel = viewModel(
        key = "status_$uid",
        factory = viewModelFactory {
            initializer { StatusViewModel(StatusRepository(db, auth), uid) }
        }
    )
    val channelViewModel: ChannelViewModel = viewModel(
        key = "channels_$uid",
        factory = viewModelFactory {
            initializer { ChannelViewModel(ChannelRepository(db, auth), uid) }
        }
    )
    val callsViewModel: CallsViewModel = viewModel(
        key = "calls_$uid",
        factory = viewModelFactory {
            initializer { CallsViewModel(application, CallsRepository(db, auth), uid) }
        }
    )
    val groupCallsViewModel: GroupCallsViewModel = viewModel(
        key = "group_calls_$uid",
        factory = viewModelFactory {
            initializer { GroupCallsViewModel(application, GroupCallsRepository(db, auth), uid) }
        }
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        key = "settings_$uid",
        factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    settingsRepository = SettingsRepository(db, auth),
                    authRepository = AuthRepository(db, auth, multiAccountManager),
                    notificationsRepository = NotificationsRepository(db, auth),
                    themePreferences = themePreferences,
                    currentUserId = uid
                )
            }
        }
    )
    val adminViewModel: AdminControlViewModel = viewModel(
        key = "admin_$uid",
        factory = viewModelFactory {
            initializer { AdminControlViewModel(AdminControlRepository(db, auth), uid) }
        }
    )
    val switchAuthViewModel: AuthViewModel = viewModel(
        key = "switch_auth_$uid",
        factory = viewModelFactory {
            initializer { AuthViewModel(AuthRepository(db, auth, multiAccountManager), multiAccountManager) }
        }
    )

    val myAccountState by profileViewModel.myAccountState.collectAsStateWithLifecycle()
    val myPublicProfile by profileViewModel.myPublicProfile.collectAsStateWithLifecycle()
    val directoryProfiles by profileViewModel.directoryProfiles.collectAsStateWithLifecycle()
    val myFollowers by profileViewModel.myFollowers.collectAsStateWithLifecycle()
    val myFollowing by profileViewModel.myFollowing.collectAsStateWithLifecycle()
    val incomingRequests by profileViewModel.incomingRequests.collectAsStateWithLifecycle()
    val outgoingRequests by profileViewModel.outgoingRequests.collectAsStateWithLifecycle()
    val blockedUsers by profileViewModel.blockedUsers.collectAsStateWithLifecycle()
    val chatsState by chatViewModel.chatsState.collectAsStateWithLifecycle()
    val statusesState by statusViewModel.statusesState.collectAsStateWithLifecycle()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val notifications by settingsViewModel.notifications.collectAsStateWithLifecycle()
    val maintenanceConfig by adminViewModel.maintenanceConfig.collectAsStateWithLifecycle()
    val errorModeConfig by adminViewModel.errorModeConfig.collectAsStateWithLifecycle()
    val systemNotifications by adminViewModel.systemNotifications.collectAsStateWithLifecycle()
    val myModeration by adminViewModel.myModeration.collectAsStateWithLifecycle()
    val myReports by adminViewModel.myReports.collectAsStateWithLifecycle()
    val adminBusy by adminViewModel.isBusy.collectAsStateWithLifecycle()
    var pendingQuestionReplyToShare by remember { mutableStateOf<com.example.core.model.StatusQuestionResponse?>(null) }
    val isDeletingAccount by settingsViewModel.isDeletingAccount.collectAsStateWithLifecycle()
    val needsDeleteReauth by settingsViewModel.needsDeleteReauth.collectAsStateWithLifecycle()
    val settingsBusy by settingsViewModel.isBusy.collectAsStateWithLifecycle()

    val chatFeedback by chatViewModel.actionFeedback.collectAsStateWithLifecycle()
    val profileFeedback by profileViewModel.feedback.collectAsStateWithLifecycle()
    val statusFeedback by statusViewModel.feedback.collectAsStateWithLifecycle()
    val channelFeedback by channelViewModel.feedback.collectAsStateWithLifecycle()
    val callsFeedback by callsViewModel.feedback.collectAsStateWithLifecycle()
    val activeCallState by callsViewModel.activeCall.collectAsStateWithLifecycle()
    val groupCallsFeedback by groupCallsViewModel.feedback.collectAsStateWithLifecycle()
    val groupCallState by groupCallsViewModel.state.collectAsStateWithLifecycle()
    val activeGroupCalls by groupCallsViewModel.activeGroupCalls.collectAsStateWithLifecycle()
    val settingsFeedback by settingsViewModel.feedback.collectAsStateWithLifecycle()
    val adminFeedback by adminViewModel.feedback.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(chatFeedback) {
        chatFeedback?.let {
            snackbarHostState.showSnackbar(it)
            chatViewModel.clearFeedback()
        }
    }
    LaunchedEffect(profileFeedback) {
        profileFeedback?.let {
            snackbarHostState.showSnackbar(it)
            profileViewModel.clearFeedback()
        }
    }
    LaunchedEffect(statusFeedback) {
        statusFeedback?.let {
            snackbarHostState.showSnackbar(it)
            statusViewModel.clearFeedback()
        }
    }
    LaunchedEffect(channelFeedback) {
        channelFeedback?.let {
            snackbarHostState.showSnackbar(it)
            channelViewModel.clearFeedback()
        }
    }
    LaunchedEffect(settingsFeedback, myAccountState) {
        val currentAcc = (myAccountState as? UiState.Success)?.data
        if (currentAcc?.accountFrozen != true) {
            settingsFeedback?.let {
                snackbarHostState.showSnackbar(it)
                settingsViewModel.clearFeedback()
            }
        }
    }

    LaunchedEffect(adminFeedback) {
        adminFeedback?.let {
            snackbarHostState.showSnackbar(it)
            adminViewModel.clearFeedback()
        }
    }
    LaunchedEffect(callsFeedback) {
        callsFeedback?.let {
            snackbarHostState.showSnackbar(it)
            callsViewModel.clearFeedback()
        }
    }
    LaunchedEffect(groupCallsFeedback) {
        groupCallsFeedback?.let {
            snackbarHostState.showSnackbar(it)
            groupCallsViewModel.clearFeedback()
        }
    }

    val callUiScope = rememberCoroutineScope()
    var pendingCallAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingCallAction
        pendingCallAction = null
        if (granted) {
            action?.invoke()
        } else {
            callUiScope.launch {
                snackbarHostState.showSnackbar("Sesli arama için mikrofon izni gerekli.")
            }
        }
    }
    val runWithMicrophonePermission: (() -> Unit) -> Unit = { action ->
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            action()
        } else {
            pendingCallAction = action
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val avPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val action = pendingCallAction
        pendingCallAction = null
        val micOk = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val camOk = result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (micOk && camOk) {
            action?.invoke()
        } else {
            callUiScope.launch {
                snackbarHostState.showSnackbar("Görüntülü arama için mikrofon ve kamera izni gerekli.")
            }
        }
    }
    val runWithAvPermission: (() -> Unit) -> Unit = { action ->
        val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (micOk && camOk) {
            action()
        } else {
            pendingCallAction = action
            avPermissionLauncher.launch(
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
            )
        }
    }

    var notificationPermissionRequested by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            ImaChatNotificationHelper.dispatchUnseenBroadcasts(
                context = context,
                broadcasts = systemNotifications,
                soundEnabled = settings.soundEnabled,
                vibrateEnabled = settings.vibrateEnabled
            )
            ImaChatMessageSyncService.startSafely(context)
        }
    }

    LaunchedEffect(uid) {
        ImaChatNotificationHelper.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !notificationPermissionRequested &&
            !ImaChatNotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionRequested = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        ImaChatMessageSyncService.startSafely(context)
    }

    LaunchedEffect(systemNotifications, uid, settings.soundEnabled, settings.vibrateEnabled) {
        ImaChatNotificationHelper.dispatchUnseenBroadcasts(
            context = context,
            broadcasts = systemNotifications,
            soundEnabled = settings.soundEnabled,
            vibrateEnabled = settings.vibrateEnabled
        )
    }

    LaunchedEffect(settings.themeMode, settings.fontScale, settings.chatWallpaper) {
        themePreferences.setThemeMode(safeEnum(settings.themeMode, ThemeMode.SYSTEM))
        themePreferences.setFontScale(safeEnum(settings.fontScale, FontScaleOption.MEDIUM))
        themePreferences.setChatWallpaper(settings.chatWallpaper.ifBlank { "DEFAULT" })
    }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.CHAT) }
    var openChatId by rememberSaveable { mutableStateOf<String?>(null) }
    var openChannelId by rememberSaveable { mutableStateOf<String?>(null) }
    var showNotifications by rememberSaveable { mutableStateOf(false) }
    var inspectedUserUid by rememberSaveable { mutableStateOf<String?>(null) }
    var inspectedOwnProfileFromStatus by rememberSaveable { mutableStateOf(false) }
    var statusViewerSession by remember { mutableStateOf<StatusViewerSession?>(null) }
    var isStatusComposerOpen by remember { mutableStateOf(false) }
    var showSettingsMain by rememberSaveable { mutableStateOf(false) }
    var showAdminPanel by rememberSaveable { mutableStateOf(false) }
    var selectedSettingsCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingInviteLookupInput by rememberSaveable { mutableStateOf<String?>(null) }
    var invitePreview by remember { mutableStateOf<GroupInvite?>(null) }
    var isLookingUpInvite by remember { mutableStateOf(false) }
    var inviteLookupError by remember { mutableStateOf<String?>(null) }
    var isJoiningInvite by remember { mutableStateOf(false) }

    val selectedSettingsCategory = selectedSettingsCategoryName?.let { name ->
        SettingsCategory.entries.firstOrNull { it.name == name }
    }

    val blockedUids = remember(blockedUsers) { blockedUsers.map { it.blockedUid }.toSet() }
    val unblockedDirectory = remember(directoryProfiles, blockedUids) {
        directoryProfiles.filter { it.uid !in blockedUids }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val isAppInForeground = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val chatSessionStartMs = remember(uid) { System.currentTimeMillis() }

    LaunchedEffect(pendingGroupInviteCode) {
        val code = pendingGroupInviteCode?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        statusViewerSession = null
        pendingInviteLookupInput = code
        onConsumePendingGroupInviteCode()
    }

    LaunchedEffect(pendingOpenPostId) {
        val postId = pendingOpenPostId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        onConsumePendingOpenPostId()
        profileViewModel.fetchPostById(postId) { post ->
            if (post == null || post.authorUid.isBlank()) {
                profileViewModel.showFeedback("Bu gönderi bulunamadı veya erişim izniniz yok.")
            } else {
                statusViewerSession = null
                openChatId = null
                openChannelId = null
                showNotifications = false
                showSettingsMain = false
                showAdminPanel = false
                selectedSettingsCategoryName = null
                if (post.authorUid == uid) {
                    inspectedUserUid = null
                    currentTab = MainTab.PROFILE
                } else {
                    inspectedUserUid = post.authorUid
                }
            }
        }
    }

    LaunchedEffect(pendingInviteLookupInput) {
        val input = pendingInviteLookupInput?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        isLookingUpInvite = true
        invitePreview = null
        inviteLookupError = null
        isJoiningInvite = false
        chatViewModel.lookupGroupInvite(
            rawInput = input,
            onFound = { invite ->
                invitePreview = invite
                isLookingUpInvite = false
            },
            onError = { err ->
                inviteLookupError = err
                isLookingUpInvite = false
            }
        )
    }

    LaunchedEffect(pendingOpenChatId) {
        val targetChatId = pendingOpenChatId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        openChatId = targetChatId
        currentTab = MainTab.CHAT
        showNotifications = false
        inspectedUserUid = null
        openChannelId = null
        showSettingsMain = false
        showAdminPanel = false
        selectedSettingsCategoryName = null
        ImaChatNotificationHelper.cancelChatNotification(context, targetChatId)
        onConsumePendingOpenChatId()
    }

    LaunchedEffect(pendingOpenNotifications) {
        if (!pendingOpenNotifications) return@LaunchedEffect
        openChatId = null
        openChannelId = null
        inspectedUserUid = null
        inspectedOwnProfileFromStatus = false
        showSettingsMain = false
        showAdminPanel = false
        selectedSettingsCategoryName = null
        showNotifications = true
        onConsumePendingOpenNotifications()
    }

    LaunchedEffect(openChatId, showNotifications, isAppInForeground) {
        val activeChat = openChatId
        ImaChatForegroundState.isInForeground = isAppInForeground
        ImaChatForegroundState.activeChatId = activeChat
        ImaChatForegroundState.isViewingNotifications = showNotifications
        if (activeChat != null && isAppInForeground) {
            ImaChatNotificationHelper.cancelChatNotification(context, activeChat)
        }
    }

    val currentOpenChatId by rememberUpdatedState(openChatId)
    val currentShowNotifications by rememberUpdatedState(showNotifications)
    val currentIsAppInForeground by rememberUpdatedState(isAppInForeground)
    val currentBlockedUids by rememberUpdatedState(blockedUids)
    val currentDirectory by rememberUpdatedState(directoryProfiles)
    val currentSettings by rememberUpdatedState(settings)

    LaunchedEffect(uid, chatViewModel) {
        chatViewModel.chatsState.collect { state ->
            val rooms = (state as? UiState.Success)?.data ?: return@collect
            ImaChatNotificationHelper.dispatchIncomingChatNotifications(
                context = context,
                currentUid = uid,
                rooms = rooms,
                directoryProfiles = currentDirectory,
                blockedUids = currentBlockedUids,
                activeOpenChatId = currentOpenChatId,
                isAppInForeground = currentIsAppInForeground,
                msgNotificationsEnabled = currentSettings.msgNotifications,
                groupNotificationsEnabled = currentSettings.groupNotifications,
                soundEnabled = currentSettings.soundEnabled,
                vibrateEnabled = currentSettings.vibrateEnabled,
                sessionStartMs = chatSessionStartMs
            )
        }
    }

    LaunchedEffect(notifications, uid, blockedUids, settings, showNotifications, isAppInForeground) {
        if (notifications.isNotEmpty()) {
            ImaChatNotificationHelper.dispatchIncomingUserNotifications(
                context = context,
                currentUid = uid,
                items = notifications,
                blockedUids = blockedUids,
                settings = settings,
                isViewingNotifications = currentShowNotifications,
                isAppInForeground = currentIsAppInForeground
            )
        }
    }

    val allChats: List<ChatRoom> = (chatsState as? UiState.Success)?.data ?: emptyList()
    val allStories = (statusesState as? UiState.Success)?.data.orEmpty()
    val viewedStatusIds by statusViewModel.viewedStatusIds.collectAsStateWithLifecycle()
    LaunchedEffect(allStories) {
        if (allStories.isNotEmpty()) {
            statusViewModel.syncViewedStates(context, allStories)
        }
    }
    val myFollowingUids = remember(myFollowing) { myFollowing.map { it.targetUid }.toSet() }
    val myFollowerUidsGlobal = remember(myFollowers) { myFollowers.map { it.followerUid }.toSet() }
    LaunchedEffect(settings, blockedUids, myFollowingUids, myFollowerUidsGlobal) {
        callsViewModel.syncUserContext(
            settings = settings,
            blocked = blockedUids,
            following = myFollowingUids,
            followers = myFollowerUidsGlobal
        )
        groupCallsViewModel.syncUserContext(
            settings = settings,
            blocked = blockedUids
        )
    }
    val totalUnreadChats = remember(allChats, uid) {
        allChats.filter { uid in it.memberUids }.sumOf { (it.unreadCounts[uid] ?: 0L).toInt() }
    }
    val unreadNotificationsCount = remember(notifications) {
        notifications.count { !it.read }
    }
    val myAccount = (myAccountState as? UiState.Success)?.data
    val effectiveMyProfile = remember(myPublicProfile, myAccount, uid) {
        myPublicProfile ?: myAccount?.let { acc ->
            PublicProfile(
                uid = acc.uid.ifBlank { uid },
                username = acc.username,
                usernameLower = acc.username.trim().lowercase(java.util.Locale.ROOT),
                displayName = acc.displayName.ifBlank { acc.username },
                bio = acc.bio,
                photoUrl = acc.photoUrl,
                coverUrl = acc.coverUrl,
                website = acc.website,
                privateAccount = acc.privateAccount,
                allowMessageWithoutFollow = acc.allowMessageWithoutFollow,
                onlineNow = acc.onlineNow
            )
        } ?: auth.currentUser?.let { firebaseUser ->
            val fallbackName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: firebaseUser.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "Kullanıcı"
            val fallbackUsername = fallbackName.trim().lowercase(java.util.Locale.ROOT)
                .filter { it.isLetterOrDigit() || it == '_' || it == '.' }
                .ifBlank { "kullanici" }
            PublicProfile(
                uid = uid,
                username = fallbackUsername,
                usernameLower = fallbackUsername,
                displayName = fallbackName,
                onlineNow = true
            )
        }
    }

    val sharePostToChatAction: (ChatRoom, ProfilePost, String, (Boolean, String?) -> Unit) -> Unit = { room, post, note, cb ->
        val me = effectiveMyProfile
        if (me == null) {
            cb(false, "Profil bilgileriniz henüz yüklenmedi.")
        } else {
            var lastError: String? = null
            chatViewModel.sendPostShareMessage(
                chatRoom = room,
                sender = me,
                post = post,
                note = note,
                onResult = { ok -> cb(ok, if (ok) null else lastError ?: "Gönderi paylaşılamadı.") },
                onError = { err -> lastError = err }
            )
        }
    }
    val sharePostToUserAction: (PublicProfile, ProfilePost, String, (Boolean, String?) -> Unit) -> Unit = { targetUser, post, note, cb ->
        val me = effectiveMyProfile
        if (me == null) {
            cb(false, "Profil bilgileriniz henüz yüklenmedi.")
        } else {
            var lastError: String? = null
            chatViewModel.sendPostShareToUser(
                sender = me,
                targetProfile = targetUser,
                post = post,
                note = note,
                onResult = { ok -> cb(ok, if (ok) null else lastError ?: "Gönderi paylaşılamadı.") },
                onError = { err -> lastError = err }
            )
        }
    }
    val shareProfileToChatAction: (ChatRoom, PublicProfile, String, (Boolean, String?) -> Unit) -> Unit = { room, profile, note, cb ->
        val me = effectiveMyProfile
        if (me == null) {
            cb(false, "Profil bilgileriniz henüz yüklenmedi.")
        } else {
            var lastError: String? = null
            chatViewModel.sendProfileShareMessage(
                chatRoom = room,
                sender = me,
                profile = profile,
                note = note,
                onResult = { ok -> cb(ok, if (ok) null else lastError ?: "Profil paylaşılamadı.") },
                onError = { err -> lastError = err }
            )
        }
    }
    val shareProfileToUserAction: (PublicProfile, PublicProfile, String, (Boolean, String?) -> Unit) -> Unit = { targetUser, profile, note, cb ->
        val me = effectiveMyProfile
        if (me == null) {
            cb(false, "Profil bilgileriniz henüz yüklenmedi.")
        } else {
            var lastError: String? = null
            chatViewModel.sendProfileShareToUser(
                sender = me,
                targetProfile = targetUser,
                profile = profile,
                note = note,
                onResult = { ok -> cb(ok, if (ok) null else lastError ?: "Profil paylaşılamadı.") },
                onError = { err -> lastError = err }
            )
        }
    }

    val activeProfileByUid = remember(directoryProfiles, effectiveMyProfile) {
        (directoryProfiles + listOfNotNull(effectiveMyProfile))
            .filter { !it.accountFrozen }
            .associateBy { it.uid }
    }
    val dmMessagedPartnerUids = remember(allChats, uid) {
        allChats
            .filter {
                it.chatType == ChatType.DIRECT.name &&
                    (it.lastMessageAt != null || it.effectiveLastMessageText(uid).isNotBlank())
            }
            .flatMap { it.memberUids }
            .filter { it != uid }
            .toSet()
    }
    val dmPartnerStatusGroups = remember(
        allStories,
        myFollowingUids,
        dmMessagedPartnerUids,
        activeProfileByUid,
        uid,
        blockedUids,
        viewedStatusIds
    ) {
        (myFollowingUids + dmMessagedPartnerUids)
            .filter { it != uid && it !in blockedUids && it in activeProfileByUid }
            .mapNotNull { partnerUid ->
                buildAuthorStatusGroupForUser(
                    stories = allStories,
                    targetUid = partnerUid,
                    authorProfile = activeProfileByUid[partnerUid],
                    currentUid = uid,
                    myFollowingUids = myFollowingUids,
                    blockedUids = blockedUids,
                    viewedIds = viewedStatusIds
                )?.let { partnerUid to it }
            }
            .toMap()
    }
    val activeStatusAuthorUids = remember(dmPartnerStatusGroups) { dmPartnerStatusGroups.keys }

    val isOfficialImaChat = isOfficialVerifiedUsername(effectiveMyProfile?.username ?: myAccount?.username)
    val isAccountResolved = (myAccountState !is UiState.Loading) || (myPublicProfile != null)

    LaunchedEffect(isOfficialImaChat) {
        adminViewModel.setAdminMode(isOfficialImaChat)
    }

    LaunchedEffect(uid, effectiveMyProfile?.username, directoryProfiles.size) {
        channelViewModel.ensureOfficialImaChatChannel(effectiveMyProfile, directoryProfiles)
    }

    var moderationClockMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(myModeration?.status, myModeration?.durationLabel, myModeration?.suspendedUntil) {
        moderationClockMs = System.currentTimeMillis()
        while (myModeration?.status == "SUSPENDED" &&
            myModeration?.durationLabel != "Sınırsız" &&
            (myModeration?.suspendedUntil?.toDate()?.time ?: 0L) > System.currentTimeMillis()
        ) {
            kotlinx.coroutines.delay(30_000L)
            moderationClockMs = System.currentTimeMillis()
        }
    }

    val activeModeration = myModeration?.takeIf {
        com.example.features.admin.isUserModerationActive(it, moderationClockMs)
    }

    LaunchedEffect(
        uid,
        myAccount?.username,
        myAccount?.displayName,
        myAccount?.email,
        myAccount?.photoUrl,
        myAccount?.accountFrozen,
        effectiveMyProfile?.username,
        effectiveMyProfile?.displayName,
        effectiveMyProfile?.photoUrl
    ) {
        val snapUsername = myAccount?.username?.ifBlank { effectiveMyProfile?.username.orEmpty() }
            ?: effectiveMyProfile?.username.orEmpty()
        val snapDisplay = myAccount?.displayName?.ifBlank { effectiveMyProfile?.displayName.orEmpty() }
            ?: effectiveMyProfile?.displayName.orEmpty()
        val snapEmail = myAccount?.email?.ifBlank { auth.currentUser?.email.orEmpty() }
            ?: auth.currentUser?.email.orEmpty()
        val snapPhoto = myAccount?.photoUrl?.ifBlank { effectiveMyProfile?.photoUrl.orEmpty() }
            ?: effectiveMyProfile?.photoUrl.orEmpty()
        if (myAccount?.accountFrozen != true && (snapUsername.isNotBlank() || snapEmail.isNotBlank())) {
            multiAccountManager.syncCurrentProfileSnapshot(
                uid = uid,
                username = snapUsername,
                displayName = snapDisplay,
                email = snapEmail,
                photoUrl = snapPhoto
            )
        }
    }

    val savedAccounts by multiAccountManager.accountsFlow.collectAsStateWithLifecycle()
    val switchAuthState by switchAuthViewModel.uiState.collectAsStateWithLifecycle()
    var showAccountSwitcherSheet by rememberSaveable { mutableStateOf(false) }
    var showAddAccountSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(
        isAccountResolved,
        isDeletingAccount,
        myAccount?.uid,
        myAccount?.accountFrozen,
        myPublicProfile?.uid,
        myPublicProfile?.accountFrozen,
        activeModeration?.status
    ) {
        if (isAccountResolved && !isDeletingAccount && myAccount == null && myPublicProfile == null && activeModeration == null) {
            AuthRepository(db, auth, multiAccountManager).restoreReopenedProfileIfNeeded()
        } else if (isAccountResolved && myAccount?.accountFrozen == false && myPublicProfile?.accountFrozen == true && activeModeration == null) {
            runCatching {
                db.collection("public_profiles").document(uid).update("accountFrozen", false)
            }
        }
    }

    if (activeModeration != null && isAccountResolved && !isOfficialImaChat) {
        com.example.features.admin.AccountModerationLockScreen(
            record = activeModeration,
            myReports = myReports,
            isBusy = adminBusy,
            onSubmitAppeal = { reason, details, onDone ->
                adminViewModel.submitModerationAppeal(reason, details, onDone)
            },
            onSignOut = { settingsViewModel.signOut() }
        )
        return
    }

    val isClosedAccountGated = isAccountResolved &&
        myAccount?.accountFrozen == true &&
        activeModeration == null &&
        !isOfficialImaChat

    LaunchedEffect(isClosedAccountGated) {
        if (isClosedAccountGated) {
            ImaChatMessageSyncService.stop(context)
        }
    }

    if (isClosedAccountGated) {
        val accountForClosure = myAccount
        val closureEvaluation = remember(accountForClosure.closedAt, accountForClosure.scheduledDeletionAt) {
            AccountClosureLifecycle.evaluate(
                closedAtMs = accountForClosure.closedAt?.toDate()?.time,
                scheduledDeletionAtMs = accountForClosure.scheduledDeletionAt?.toDate()?.time
            )
        }
        if (closureEvaluation.status == ClosedAccountStatus.EXPIRED) {
            LaunchedEffect(uid, needsDeleteReauth) {
                if (!needsDeleteReauth) {
                    settingsViewModel.deleteExpiredClosedAccount(onCompleted = onAccountExpiredDeleted)
                }
            }
        }
        ClosedAccountGateScreen(
            evaluation = closureEvaluation,
            emailHint = auth.currentUser?.email.orEmpty(),
            isBusy = settingsBusy,
            needsReauthForDelete = needsDeleteReauth,
            errorMessage = settingsFeedback,
            onReactivate = { newUsername -> settingsViewModel.reactivateClosedAccount(newUsername) },
            onDeletePermanently = { password ->
                settingsViewModel.deleteExpiredClosedAccount(
                    currentPassword = password,
                    onCompleted = onAccountExpiredDeleted
                )
            },
            onSignOut = { settingsViewModel.signOut() }
        )
        return
    }

    if (maintenanceConfig.enabled && isAccountResolved && !isOfficialImaChat) {
        MaintenanceLockScreen(
            config = maintenanceConfig,
            onSignOut = { settingsViewModel.signOut() }
        )
        return
    }

    val isErrorModeActiveForUser = errorModeConfig.enabled && isAccountResolved && !isOfficialImaChat

    val isFullScreenOverlay = openChatId != null ||
        openChannelId != null ||
        showNotifications ||
        inspectedUserUid != null ||
        inspectedOwnProfileFromStatus ||
        isStatusComposerOpen ||
        showSettingsMain ||
        showAdminPanel ||
        selectedSettingsCategory != null

    val visibleTabs = remember(settings.hideChannelsTab) {
        if (settings.hideChannelsTab) {
            MainTab.entries.filter { it != MainTab.CHANNELS }
        } else {
            MainTab.entries
        }
    }

    LaunchedEffect(settings.hideChannelsTab, currentTab) {
        if (settings.hideChannelsTab && currentTab == MainTab.CHANNELS) {
            openChannelId = null
            currentTab = MainTab.CHAT
        }
    }

    ImeAwareBackHandler(enabled = !isFullScreenOverlay && currentTab != MainTab.CHAT) {
        currentTab = MainTab.CHAT
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!isFullScreenOverlay) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            thickness = 0.5.dp
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets(0, 0, 0, 0),
                            modifier = Modifier.height(64.dp)
                        ) {
                            visibleTabs.forEach { tab ->
                                val selected = currentTab == tab
                                val label = tab.title(strings)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    modifier = Modifier.testTag(tab.testTag),
                                    icon = {
                                        val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
                                        if (tab == MainTab.CHAT && totalUnreadChats > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                                    ) {
                                                        Text(
                                                            text = if (totalUnreadChats > 99) "99+" else totalUnreadChats.toString(),
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            ) {
                                                Icon(icon, contentDescription = label)
                                            }
                                        } else {
                                            Icon(icon, contentDescription = label)
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { outerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = outerPadding.calculateBottomPadding())
                .consumeWindowInsets(outerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (activeCallState.phase != CallPhase.IDLE && activeCallState.isMinimized) {
                    ActiveCallMiniBanner(
                        state = activeCallState,
                        onExpand = { callsViewModel.setMinimized(false) },
                        onHangUp = { callsViewModel.endCurrentCall() }
                    )
                }
                if (groupCallState.phase != GroupCallPhase.IDLE && groupCallState.isMinimized) {
                    ActiveGroupCallMiniBanner(
                        state = groupCallState,
                        onExpand = { groupCallsViewModel.setMinimized(false) },
                        onLeave = { groupCallsViewModel.leaveCurrentCall() }
                    )
                }
                if (maintenanceConfig.enabled && isOfficialImaChat && !showAdminPanel && !isFullScreenOverlay) {
                    androidx.compose.material3.Surface(
                        color = androidx.compose.ui.graphics.Color(0xFFD97706),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdminPanel = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Construction,
                                contentDescription = null,
                                tint = androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Bakım Modu Açık (@imachat yönetim için dokunun)",
                                style = MaterialTheme.typography.labelMedium,
                                color = androidx.compose.ui.graphics.Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                if (errorModeConfig.enabled && isOfficialImaChat && !showAdminPanel && !isFullScreenOverlay) {
                    androidx.compose.material3.Surface(
                        color = androidx.compose.ui.graphics.Color(0xFFDC2626),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdminPanel = true }
                            .testTag("imachat_error_mode_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (maintenanceConfig.enabled) Modifier
                                    else Modifier.statusBarsPadding()
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "404 Hata Modu Açık (@imachat kapatmak için dokunun)",
                                style = MaterialTheme.typography.labelMedium,
                                color = androidx.compose.ui.graphics.Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                isErrorModeActiveForUser -> {
                    val activeFeatureLabel = when {
                        openChatId != null -> "Sohbet Detayı"
                        openChannelId != null -> "Kanal İçeriği"
                        showNotifications -> "Bildirimler"
                        inspectedUserUid != null || inspectedOwnProfileFromStatus -> "Profil"
                        showSettingsMain || selectedSettingsCategory != null -> "Ayarlar"
                        else -> currentTab.title(strings)
                    }
                    SimulatedErrorScreen(
                        config = errorModeConfig,
                        featureLabel = activeFeatureLabel,
                        onSignOut = { settingsViewModel.signOut() }
                    )
                }

                inspectedUserUid != null -> {
                    val targetUid = inspectedUserUid!!
                    val inspectedProfileFlow = remember(targetUid, profileViewModel) {
                        profileViewModel.observePublicProfileState(targetUid)
                    }
                    val inspectedState by inspectedProfileFlow
                        .collectAsStateWithLifecycle(UiState.Loading)
                    val returnFromInspectedProfile: () -> Unit = {
                        inspectedUserUid = null
                        statusViewerSession = statusViewerSession?.copy(pausedForProfile = false)
                    }
                    when (val st = inspectedState) {
                        is UiState.Loading -> SkeletonListPlaceholder(count = 4, modifier = Modifier.fillMaxSize())
                        is UiState.Success -> {
                            val target = st.data
                            if (target != null && !target.accountFrozen) {
                                val targetStatusGroup = remember(
                                    allStories,
                                    target,
                                    uid,
                                    myFollowingUids,
                                    blockedUids,
                                    viewedStatusIds
                                ) {
                                    buildAuthorStatusGroupForUser(
                                        stories = allStories,
                                        targetUid = target.uid,
                                        authorProfile = target,
                                        currentUid = uid,
                                        myFollowingUids = myFollowingUids,
                                        blockedUids = blockedUids,
                                        viewedIds = viewedStatusIds
                                    )
                                }
                                OtherUserProfileScreen(
                                    target = target,
                                    profileViewModel = profileViewModel,
                                    isFollowing = target.uid in myFollowingUids,
                                    isRequested = outgoingRequests.any { it.toUid == target.uid },
                                    myFollowingUids = myFollowingUids,
                                    authorStatusGroup = targetStatusGroup,
                                    availableChats = allChats,
                                    onSharePostToChat = sharePostToChatAction,
                                    onSharePostToUser = sharePostToUserAction,
                                    onShareProfileToChat = shareProfileToChatAction,
                                    onShareProfileToUser = shareProfileToUserAction,
                                    onOpenStatusGroup = { grp ->
                                        statusViewerSession = StatusViewerSession(
                                            groups = listOf(grp),
                                            activeAuthorUid = grp.authorUid,
                                            activeStoryIndex = grp.firstUnseenIndex,
                                            pausedForProfile = false
                                        )
                                    },
                                    onInspectUserProfile = { nextUid -> inspectedUserUid = nextUid },
                                    onBack = returnFromInspectedProfile,
                                    onMessageClick = {
                                        val me = effectiveMyProfile ?: return@OtherUserProfileScreen
                                        statusViewerSession = null
                                        inspectedUserUid = null
                                        chatViewModel.startDirectChat(me, target) { chatId ->
                                            openChatId = chatId
                                            currentTab = MainTab.CHAT
                                        }
                                    },
                                    onCallClick = {
                                        val me = effectiveMyProfile ?: return@OtherUserProfileScreen
                                        runWithMicrophonePermission {
                                            callsViewModel.startVoiceCall(me, target)
                                        }
                                    }
                                )
                            } else {
                                UserNotFoundProfileScreen(onBack = returnFromInspectedProfile)
                            }
                        }
                        is UiState.Error -> UserNotFoundProfileScreen(onBack = returnFromInspectedProfile)
                    }
                }

                inspectedOwnProfileFromStatus -> {
                    ProfileScreen(
                        profileViewModel = profileViewModel,
                        availableChats = allChats,
                        onSharePostToChat = sharePostToChatAction,
                        onSharePostToUser = sharePostToUserAction,
                        onShareProfileToChat = shareProfileToChatAction,
                        onShareProfileToUser = shareProfileToUserAction,
                        onStartChatWithUser = { target ->
                            val me = effectiveMyProfile ?: return@ProfileScreen
                            statusViewerSession = null
                            inspectedOwnProfileFromStatus = false
                            chatViewModel.startDirectChat(me, target) { chatId ->
                                openChatId = chatId
                                currentTab = MainTab.CHAT
                            }
                        },
                        onCallUser = { target ->
                            val me = effectiveMyProfile ?: return@ProfileScreen
                            runWithMicrophonePermission {
                                callsViewModel.startVoiceCall(me, target)
                            }
                        },
                        onChangeUsernameClick = {
                            statusViewerSession = null
                            inspectedOwnProfileFromStatus = false
                            showSettingsMain = true
                            selectedSettingsCategoryName = SettingsCategory.ACCOUNT.name
                        },
                        onOpenSettings = {
                            statusViewerSession = null
                            inspectedOwnProfileFromStatus = false
                            showSettingsMain = true
                        },
                        onOpenAdminPanel = if (isOfficialImaChat) {
                            {
                                statusViewerSession = null
                                inspectedOwnProfileFromStatus = false
                                showAdminPanel = true
                            }
                        } else null,
                        onOpenAccountSwitcher = {
                            switchAuthViewModel.clearMessages()
                            showAccountSwitcherSheet = true
                        },
                        onBack = {
                            inspectedOwnProfileFromStatus = false
                            statusViewerSession = statusViewerSession?.copy(pausedForProfile = false)
                        }
                    )
                }

                showNotifications -> {
                    val myFollowerUids = remember(myFollowers) { myFollowers.map { it.followerUid }.toSet() }
                    NotificationsScreen(
                        notifications = notifications,
                        incomingFollowRequests = incomingRequests,
                        myFollowerUids = myFollowerUids,
                        onBack = { showNotifications = false },
                        onMarkRead = { settingsViewModel.markNotificationRead(it) },
                        onMarkAllRead = { settingsViewModel.markAllNotificationsRead() },
                        onDeleteNotification = { settingsViewModel.deleteNotification(it) },
                        onDeleteNotifications = { settingsViewModel.deleteNotifications(it) },
                        onRespondToFollowRequest = { request, accept, onResult ->
                            profileViewModel.respondToRequest(request, accept, onResult)
                        },
                        onOpenUserProfile = { targetUid ->
                            if (targetUid.isNotBlank() && targetUid != uid) {
                                inspectedUserUid = targetUid
                            }
                        }
                    )
                }

                openChatId != null -> {
                    ChatDetailScreen(
                        chatId = openChatId!!,
                        chatViewModel = chatViewModel,
                        myProfile = effectiveMyProfile,
                        settings = settings,
                        themePreferences = themePreferences,
                        allChats = allChats,
                        directoryProfiles = directoryProfiles,
                        activeStatusAuthorUids = activeStatusAuthorUids,
                        partnerStatusGroups = dmPartnerStatusGroups,
                        myFollowingUids = myFollowingUids,
                        onBack = { openChatId = null },
                        onOpenUserProfile = { targetUid -> inspectedUserUid = targetUid },
                        onOpenPartnerStatus = { partnerUid ->
                            dmPartnerStatusGroups[partnerUid]?.let { group ->
                                statusViewerSession = StatusViewerSession(
                                    groups = listOf(group),
                                    activeAuthorUid = group.authorUid,
                                    activeStoryIndex = group.firstUnseenIndex,
                                    pausedForProfile = false
                                )
                            }
                        },
                        onOpenGroupInviteLink = { codeOrUrl ->
                            pendingInviteLookupInput = codeOrUrl
                        },
                        onBlockUser = { target ->
                            profileViewModel.blockUser(target)
                            openChatId = null
                        },
                        onReport = { targetId, targetType, reason, details ->
                            profileViewModel.report(targetId, targetType, reason, details)
                        },
                        onStartVoiceCall = { target ->
                            val me = effectiveMyProfile ?: return@ChatDetailScreen
                            runWithMicrophonePermission {
                                callsViewModel.startVoiceCall(me, target)
                            }
                        },
                        onStartVideoCall = { target ->
                            val me = effectiveMyProfile ?: return@ChatDetailScreen
                            runWithAvPermission {
                                callsViewModel.startVideoCall(me, target)
                            }
                        },
                        activeGroupCall = activeGroupCalls.firstOrNull { it.chatId == openChatId },
                        onStartGroupCall = { room, mediaType ->
                            val me = effectiveMyProfile ?: return@ChatDetailScreen
                            if (mediaType == CallMediaType.VIDEO) {
                                runWithAvPermission {
                                    groupCallsViewModel.startGroupCall(room, me, unblockedDirectory, mediaType)
                                }
                            } else {
                                runWithMicrophonePermission {
                                    groupCallsViewModel.startGroupCall(room, me, unblockedDirectory, mediaType)
                                }
                            }
                        },
                        onJoinGroupCall = { gcall ->
                            val isVid = gcall.mediaType.equals(CallMediaType.VIDEO.name, ignoreCase = true)
                            if (isVid) {
                                runWithAvPermission { groupCallsViewModel.joinGroupCall(gcall) }
                            } else {
                                runWithMicrophonePermission { groupCallsViewModel.joinGroupCall(gcall) }
                            }
                        }
                    )
                }

                openChannelId != null -> {
                    ChannelDetailScreen(
                        channelId = openChannelId!!,
                        channelViewModel = channelViewModel,
                        myProfile = effectiveMyProfile,
                        directoryProfiles = unblockedDirectory,
                        onBack = { openChannelId = null }
                    )
                }

                selectedSettingsCategory == SettingsCategory.SAVED -> {
                    SavedPostsScreen(
                        profileViewModel = profileViewModel,
                        availableChats = allChats,
                        onSharePostToChat = sharePostToChatAction,
                        onSharePostToUser = sharePostToUserAction,
                        onOpenUserProfile = { targetUid ->
                            if (targetUid != uid) {
                                inspectedUserUid = targetUid
                            }
                        },
                        onBack = { selectedSettingsCategoryName = null }
                    )
                }

                selectedSettingsCategory != null -> {
                    SettingsDetailScreen(
                        category = selectedSettingsCategory,
                        account = myAccount,
                        settings = settings,
                        blockedUsers = blockedUsers,
                        currentLanguage = currentLanguage,
                        settingsViewModel = settingsViewModel,
                        appUpdateViewModel = appUpdateViewModel,
                        onUnblockUser = { profileViewModel.unblockUser(it) },
                        onSubmitFeedbackOrReport = { targetId, targetType, reason, details ->
                            profileViewModel.report(targetId, targetType, reason, details)
                        },
                        onOpenArchivedChats = {
                            selectedSettingsCategoryName = null
                            showSettingsMain = false
                            currentTab = MainTab.CHAT
                        },
                        onBack = { selectedSettingsCategoryName = null }
                    )
                }

                showAdminPanel && isOfficialImaChat -> {
                    ImaChatAdminScreen(
                        account = myAccount,
                        currentAdminUid = uid,
                        directoryProfiles = directoryProfiles,
                        adminViewModel = adminViewModel,
                        onBack = { showAdminPanel = false }
                    )
                }

                showSettingsMain -> {
                    SettingsMainScreen(
                        account = myAccount,
                        currentLanguage = currentLanguage,
                        onSelectCategory = { cat -> selectedSettingsCategoryName = cat.name },
                        onSelectLanguage = { lang -> settingsViewModel.setLanguage(lang.code) },
                        onSignOut = { settingsViewModel.signOut() },
                        savedAccountsCount = savedAccounts.size.coerceAtLeast(1),
                        onOpenAccountSwitcher = {
                            switchAuthViewModel.clearMessages()
                            showAccountSwitcherSheet = true
                        },
                        onOpenAdminPanel = if (isOfficialImaChat) {
                            { showAdminPanel = true }
                        } else null,
                        onBack = { showSettingsMain = false }
                    )
                }

                else -> {
                    Crossfade(
                        targetState = currentTab,
                        animationSpec = tween(180),
                        label = "main_tab_crossfade"
                    ) { tab ->
                        when (tab) {
                            MainTab.CHAT -> ChatListScreen(
                                chatViewModel = chatViewModel,
                                myProfile = effectiveMyProfile,
                                directoryProfiles = unblockedDirectory,
                                activeStatusAuthorUids = activeStatusAuthorUids,
                                partnerStatusGroups = dmPartnerStatusGroups,
                                unreadNotificationsCount = unreadNotificationsCount,
                                onOpenChat = { chatId -> openChatId = chatId },
                                onOpenUserProfile = { targetUid -> inspectedUserUid = targetUid },
                                onOpenPartnerStatus = { partnerUid ->
                                    dmPartnerStatusGroups[partnerUid]?.let { group ->
                                        statusViewerSession = StatusViewerSession(
                                            groups = listOf(group),
                                            activeAuthorUid = group.authorUid,
                                            activeStoryIndex = group.firstUnseenIndex,
                                            pausedForProfile = false
                                        )
                                    }
                                },
                                onOpenNotifications = { showNotifications = true },
                                onOpenGroupInviteLink = { codeOrUrl ->
                                    pendingInviteLookupInput = codeOrUrl
                                }
                            )

                            MainTab.STATUS -> StatusScreen(
                                statusViewModel = statusViewModel,
                                myProfile = effectiveMyProfile,
                                followerUids = myFollowers.map { it.followerUid },
                                myFollowingUids = myFollowingUids,
                                blockedUids = blockedUids,
                                settings = settings,
                                directoryProfiles = unblockedDirectory,
                                pendingQuestionReply = pendingQuestionReplyToShare,
                                onConsumePendingQuestionReply = { pendingQuestionReplyToShare = null },
                                onOpenStatusViewer = { groups, authorUid, startStoryIdx ->
                                    statusViewerSession = StatusViewerSession(
                                        groups = groups,
                                        activeAuthorUid = authorUid,
                                        activeStoryIndex = startStoryIdx,
                                        pausedForProfile = false
                                    )
                                },
                                onComposerVisibilityChanged = { isStatusComposerOpen = it }
                            )

                            MainTab.CALLS -> CallsScreen(
                                callsViewModel = callsViewModel,
                                currentUid = uid,
                                directoryProfiles = unblockedDirectory,
                                blockedUids = blockedUids,
                                onStartCall = { target, isVideo ->
                                    val me = effectiveMyProfile ?: return@CallsScreen
                                    if (isVideo) {
                                        runWithAvPermission {
                                            callsViewModel.startVideoCall(me, target)
                                        }
                                    } else {
                                        runWithMicrophonePermission {
                                            callsViewModel.startVoiceCall(me, target)
                                        }
                                    }
                                },
                                onOpenUserProfile = { targetUid ->
                                    if (targetUid.isNotBlank() && targetUid != uid) {
                                        inspectedUserUid = targetUid
                                    }
                                },
                                onOpenCallSettings = {
                                    showSettingsMain = true
                                    selectedSettingsCategoryName = SettingsCategory.CALLS.name
                                }
                            )

                            MainTab.CHANNELS -> {
                                if (!settings.hideChannelsTab) {
                                    ChannelsScreen(
                                        channelViewModel = channelViewModel,
                                        isOfficialImaChat = isOfficialImaChat,
                                        onOpenChannel = { chId -> openChannelId = chId }
                                    )
                                }
                            }

                            MainTab.PROFILE -> ProfileScreen(
                                profileViewModel = profileViewModel,
                                availableChats = allChats,
                                onSharePostToChat = sharePostToChatAction,
                                onSharePostToUser = sharePostToUserAction,
                                onShareProfileToChat = shareProfileToChatAction,
                                onShareProfileToUser = shareProfileToUserAction,
                                onStartChatWithUser = { target ->
                                    val me = effectiveMyProfile ?: return@ProfileScreen
                                    chatViewModel.startDirectChat(me, target) { chatId ->
                                        openChatId = chatId
                                        currentTab = MainTab.CHAT
                                    }
                                },
                                onCallUser = { target ->
                                    val me = effectiveMyProfile ?: return@ProfileScreen
                                    runWithMicrophonePermission {
                                        callsViewModel.startVoiceCall(me, target)
                                    }
                                },
                                onChangeUsernameClick = {
                                    showSettingsMain = true
                                    selectedSettingsCategoryName = SettingsCategory.ACCOUNT.name
                                },
                                onOpenSettings = { showSettingsMain = true },
                                onOpenAdminPanel = if (isOfficialImaChat) {
                                    { showAdminPanel = true }
                                } else null,
                                onOpenAccountSwitcher = {
                                    switchAuthViewModel.clearMessages()
                                    showAccountSwitcherSheet = true
                                }
                            )
                        }
                    }
                }
            }
                }
            }
        }
    }

    if (showAccountSwitcherSheet) {
        val activeSnapshot = SavedAccountEntry(
            uid = uid,
            username = myAccount?.username ?: effectiveMyProfile?.username.orEmpty(),
            displayName = myAccount?.displayName ?: effectiveMyProfile?.displayName.orEmpty(),
            email = myAccount?.email ?: auth.currentUser?.email.orEmpty(),
            photoUrl = myAccount?.photoUrl ?: effectiveMyProfile?.photoUrl.orEmpty(),
            lastActiveAtMs = System.currentTimeMillis(),
            hasSavedCredential = savedAccounts.firstOrNull { it.uid == uid }?.hasSavedCredential == true
        )
        AccountSwitcherSheet(
            activeUid = uid,
            savedAccounts = savedAccounts,
            activeAccountSnapshot = activeSnapshot,
            switchingAccountUid = switchAuthState.switchingAccountUid,
            errorMessage = switchAuthState.errorMessage,
            passwordPromptTarget = switchAuthState.passwordPromptTarget,
            passwordPromptReason = switchAuthState.passwordPromptReason,
            onSwitchAccount = { entry -> switchAuthViewModel.switchToSavedAccount(entry) },
            onSubmitPasswordForSwitch = { entry, password ->
                switchAuthViewModel.switchToSavedAccount(entry, password)
            },
            onDismissPasswordPrompt = { switchAuthViewModel.dismissPasswordPrompt() },
            onRemoveAccount = { targetUid -> switchAuthViewModel.removeSavedAccount(targetUid) },
            onAddAnotherAccount = {
                showAccountSwitcherSheet = false
                switchAuthViewModel.clearMessages()
                showAddAccountSheet = true
            },
            onDismiss = { showAccountSwitcherSheet = false }
        )
    }

    if (showAddAccountSheet) {
        AddAccountDialogSheet(
            authViewModel = switchAuthViewModel,
            onDismiss = { showAddAccountSheet = false }
        )
    }

    val activeViewerSession = statusViewerSession
    if (activeViewerSession != null && !activeViewerSession.pausedForProfile && !isErrorModeActiveForUser) {
        val sessionAuthorOrder = remember(activeViewerSession.groups) {
            activeViewerSession.groups.map { it.authorUid }
        }
        val liveGroups = remember(
            allStories,
            activeViewerSession,
            activeProfileByUid,
            uid,
            myFollowingUids,
            blockedUids,
            viewedStatusIds
        ) {
            sessionAuthorOrder.mapNotNull { authorUid ->
                buildAuthorStatusGroupForUser(
                    stories = allStories,
                    targetUid = authorUid,
                    authorProfile = activeProfileByUid[authorUid],
                    currentUid = uid,
                    myFollowingUids = myFollowingUids,
                    blockedUids = blockedUids,
                    viewedIds = viewedStatusIds
                )
            }.ifEmpty { activeViewerSession.groups }
        }
        val initialGroupIdx = liveGroups
            .indexOfFirst { it.authorUid == activeViewerSession.activeAuthorUid }
            .let { if (it >= 0) it else 0 }

        StatusViewerDialog(
            groups = liveGroups,
            initialGroupIndex = initialGroupIdx,
            initialStoryIndex = activeViewerSession.activeStoryIndex,
            currentUid = uid,
            myProfile = effectiveMyProfile,
            statusViewModel = statusViewModel,
            chats = allChats,
            directoryProfiles = unblockedDirectory,
            onShareToChat = { room, story, note, onDone ->
                val me = effectiveMyProfile ?: return@StatusViewerDialog
                chatViewModel.sendStatusShareMessage(
                    chatRoom = room,
                    sender = me,
                    story = story,
                    note = note,
                    onResult = onDone
                )
            },
            onShareToUser = { targetUser, story, note, onDone ->
                val me = effectiveMyProfile ?: return@StatusViewerDialog
                chatViewModel.sendStatusShareToUser(
                    sender = me,
                    targetProfile = targetUser,
                    story = story,
                    note = note,
                    onResult = onDone
                )
            },
            onReplyToChat = { story, me, replyText ->
                val authorProfile = directoryProfiles.firstOrNull { it.uid == story.authorUid }
                chatViewModel.sendStatusReplyMessage(
                    sender = me,
                    story = story,
                    replyText = replyText,
                    authorProfile = authorProfile
                )
            },
            onShareQuestionResponseToStatus = { response ->
                statusViewerSession = null
                inspectedUserUid = null
                inspectedOwnProfileFromStatus = false
                openChatId = null
                openChannelId = null
                showNotifications = false
                showSettingsMain = false
                selectedSettingsCategoryName = null
                pendingQuestionReplyToShare = response
                currentTab = MainTab.STATUS
            },
            onReplyQuestionInChat = { response, replyText ->
                val me = effectiveMyProfile ?: return@StatusViewerDialog
                val targetProfile = directoryProfiles.firstOrNull { it.uid == response.senderUid }
                    ?: PublicProfile(
                        uid = response.senderUid,
                        username = response.senderUsername,
                        usernameLower = response.senderUsername.lowercase(),
                        displayName = response.senderDisplayName.ifBlank { response.senderUsername },
                        photoUrl = response.senderPhotoUrl
                    )
                statusViewerSession = null
                inspectedUserUid = null
                inspectedOwnProfileFromStatus = false
                chatViewModel.startDirectChat(me, targetProfile) { chatId ->
                    val trimmedReply = replyText.trim()
                    if (trimmedReply.isNotEmpty()) {
                        val targetRoom = allChats.firstOrNull { it.id == chatId }
                            ?: ChatRoom(
                                id = chatId,
                                chatType = ChatType.DIRECT.name,
                                memberUids = listOf(me.uid, targetProfile.uid).distinct()
                            )
                        val quotedText = buildString {
                            append("❓ ")
                            append(response.text.trim())
                            append("\n\n")
                            append(trimmedReply)
                        }
                        chatViewModel.sendTextMessage(
                            chatRoom = targetRoom,
                            sender = me,
                            text = quotedText
                        )
                    }
                    openChatId = chatId
                    currentTab = MainTab.CHAT
                }
            },
            onOpenAuthorProfile = { authorUid, curGroupUid, curStoryIdx ->
                statusViewerSession = activeViewerSession.copy(
                    activeAuthorUid = curGroupUid,
                    activeStoryIndex = curStoryIdx,
                    pausedForProfile = true
                )
                if (authorUid == uid) {
                    inspectedOwnProfileFromStatus = true
                } else {
                    inspectedUserUid = authorUid
                }
            },
            onDismiss = { statusViewerSession = null }
        )
    }

    if (activeCallState.phase != CallPhase.IDLE && !activeCallState.isMinimized) {
        VoiceCallOverlay(
            state = activeCallState,
            onAccept = {
                if (activeCallState.isVideo) {
                    runWithAvPermission { callsViewModel.acceptIncomingCall() }
                } else {
                    runWithMicrophonePermission { callsViewModel.acceptIncomingCall() }
                }
            },
            onReject = { callsViewModel.rejectIncomingCall() },
            onHangUp = { callsViewModel.endCurrentCall() },
            onToggleMute = { callsViewModel.toggleMute() },
            onToggleSpeakerQuick = { callsViewModel.toggleSpeakerQuick() },
            onSelectRoute = { route -> callsViewModel.selectAudioRoute(route) },
            onMinimize = { callsViewModel.setMinimized(true) },
            onToggleCamera = { callsViewModel.toggleCamera() },
            onSwitchCamera = { callsViewModel.switchCamera() },
            onAttachLocalRenderer = { r -> callsViewModel.attachLocalVideoRenderer(r) },
            onAttachRemoteRenderer = { r -> callsViewModel.attachRemoteVideoRenderer(r) },
            onDetachLocalRenderer = { r -> callsViewModel.detachLocalVideoRenderer(r) },
            onDetachRemoteRenderer = { r -> callsViewModel.detachRemoteVideoRenderer(r) },
            addParticipantCandidates = unblockedDirectory.filter { it.uid != uid },
            onAddParticipants = { added ->
                val me = effectiveMyProfile ?: return@VoiceCallOverlay
                if (added.isEmpty()) return@VoiceCallOverlay
                val peerUid = activeCallState.peerUid
                val existingPeer = unblockedDirectory.firstOrNull { it.uid == peerUid } ?: PublicProfile(
                    uid = peerUid,
                    username = activeCallState.peerUsername,
                    usernameLower = activeCallState.peerUsername.lowercase(),
                    displayName = activeCallState.peerDisplayName,
                    photoUrl = activeCallState.peerPhotoUrl
                )
                val isVid = activeCallState.isVideo
                val upgradeAction: () -> Unit = {
                    val prev = callsViewModel.releaseForGroupUpgrade()
                    groupCallsViewModel.upgradeFromDirectCall(
                        starter = me,
                        existingPeer = existingPeer,
                        newProfiles = added,
                        isVideo = prev.isVideo
                    )
                }
                if (isVid) {
                    runWithAvPermission(upgradeAction)
                } else {
                    runWithMicrophonePermission(upgradeAction)
                }
            }
        )
    }

    if (groupCallState.phase != GroupCallPhase.IDLE && !groupCallState.isMinimized) {
        GroupCallOverlay(
            state = groupCallState,
            currentUid = uid,
            myProfile = effectiveMyProfile,
            addParticipantCandidates = unblockedDirectory.filter { it.uid != uid },
            onAccept = {
                val activeGCall = groupCallState.call ?: return@GroupCallOverlay
                if (groupCallState.isVideo) {
                    runWithAvPermission { groupCallsViewModel.joinGroupCall(activeGCall) }
                } else {
                    runWithMicrophonePermission { groupCallsViewModel.joinGroupCall(activeGCall) }
                }
            },
            onDecline = { groupCallsViewModel.declineIncomingCall() },
            onLeave = { groupCallsViewModel.leaveCurrentCall() },
            onToggleMute = { groupCallsViewModel.toggleMute() },
            onToggleCamera = { groupCallsViewModel.toggleCamera() },
            onSwitchCamera = { groupCallsViewModel.switchCamera() },
            onToggleSpeakerQuick = { groupCallsViewModel.toggleSpeakerQuick() },
            onSelectRoute = { route -> groupCallsViewModel.selectAudioRoute(route) },
            onMinimize = { groupCallsViewModel.setMinimized(true) },
            onAddParticipants = { added ->
                val me = effectiveMyProfile ?: return@GroupCallOverlay
                groupCallsViewModel.addParticipants(me, added)
            },
            onAttachLocalRenderer = { r, isPip -> groupCallsViewModel.attachLocalVideoRenderer(r, isPip) },
            onDetachLocalRenderer = { r -> groupCallsViewModel.detachLocalVideoRenderer(r) },
            onAttachRemoteRenderer = { remoteUid, r -> groupCallsViewModel.attachRemoteVideoRenderer(remoteUid, r) },
            onDetachRemoteRenderer = { remoteUid, r -> groupCallsViewModel.detachRemoteVideoRenderer(remoteUid, r) }
        )
    }

    if (pendingInviteLookupInput != null && !isErrorModeActiveForUser) {
        val currentInvite = invitePreview
        val existingMemberRoom = currentInvite?.let { inv ->
            allChats.firstOrNull { it.id == inv.chatId && uid in it.memberUids }
        }
        val dismissInvitePreview: () -> Unit = {
            pendingInviteLookupInput = null
            invitePreview = null
            inviteLookupError = null
            isLookingUpInvite = false
            isJoiningInvite = false
        }
        GroupInvitePreviewDialog(
            invite = currentInvite,
            isLoading = isLookingUpInvite,
            isJoining = isJoiningInvite,
            errorMessage = inviteLookupError,
            alreadyMember = existingMemberRoom != null,
            onOpenGroup = {
                val targetChatId = existingMemberRoom?.id ?: currentInvite?.chatId
                dismissInvitePreview()
                if (!targetChatId.isNullOrBlank()) {
                    openChatId = targetChatId
                    currentTab = MainTab.CHAT
                    showNotifications = false
                    inspectedUserUid = null
                    inspectedOwnProfileFromStatus = false
                    openChannelId = null
                    showSettingsMain = false
                    showAdminPanel = false
                    selectedSettingsCategoryName = null
                }
            },
            onConfirmJoin = {
                val invite = currentInvite ?: return@GroupInvitePreviewDialog
                val me = effectiveMyProfile ?: return@GroupInvitePreviewDialog
                isJoiningInvite = true
                chatViewModel.joinGroupByInvite(
                    inviteCode = invite.inviteCode,
                    currentProfile = me,
                    onJoined = { joinedChatId ->
                        dismissInvitePreview()
                        openChatId = joinedChatId
                        currentTab = MainTab.CHAT
                        showNotifications = false
                        inspectedUserUid = null
                        inspectedOwnProfileFromStatus = false
                        openChannelId = null
                        showSettingsMain = false
                        showAdminPanel = false
                        selectedSettingsCategoryName = null
                    },
                    onError = { err ->
                        isJoiningInvite = false
                        inviteLookupError = err
                    }
                )
            },
            onDismiss = dismissInvitePreview
        )
    }
}
