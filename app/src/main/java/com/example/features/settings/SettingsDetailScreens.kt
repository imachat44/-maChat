package com.example.features.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.BlockedUser
import com.example.core.model.FontScaleOption
import com.example.core.model.StatusPrivacy
import com.example.core.model.ThemeMode
import com.example.core.model.UserAccount
import com.example.core.model.UserSettings
import com.example.core.model.WhoCanCall
import com.example.core.model.WhoCanMessage
import com.example.core.model.safeEnum
import com.example.features.update.AppUpdateViewModel
import com.example.ui.theme.PurpleAccent
import com.example.ui.components.ImaChatLogo
import com.example.ui.components.ImeAwareBackHandler
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.imeAwareDialogProperties
import com.example.ui.components.verticalScrollbar
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.Turquoise
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDetailScreen(
    category: SettingsCategory,
    account: UserAccount?,
    settings: UserSettings,
    blockedUsers: List<BlockedUser>,
    currentLanguage: AppLanguage,
    settingsViewModel: SettingsViewModel,
    appUpdateViewModel: AppUpdateViewModel? = null,
    onUnblockUser: (String) -> Unit,
    onSubmitFeedbackOrReport: (String, String, String, String) -> Unit,
    onOpenArchivedChats: () -> Unit,
    onBack: () -> Unit
) {
    ImeAwareBackHandler { onBack() }
    val strings = LocalAppStrings.current
    val isBusy by settingsViewModel.isBusy.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back)
                    }
                },
                title = { Text(category.localizedTitle(strings)) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScrollbar(scrollState)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (category) {
                SettingsCategory.ACCOUNT -> AccountSettingsContent(
                    account = account,
                    isBusy = isBusy,
                    settingsViewModel = settingsViewModel
                )
                SettingsCategory.PRIVACY -> PrivacySettingsContent(
                    account = account,
                    settings = settings,
                    blockedUsers = blockedUsers,
                    settingsViewModel = settingsViewModel,
                    onUnblockUser = onUnblockUser
                )
                SettingsCategory.NOTIFICATIONS -> NotificationsSettingsContent(
                    settings = settings,
                    settingsViewModel = settingsViewModel
                )
                SettingsCategory.APPEARANCE -> AppearanceSettingsContent(
                    settings = settings,
                    currentLanguage = currentLanguage,
                    settingsViewModel = settingsViewModel
                )
                SettingsCategory.CHAT -> ChatSettingsContent(
                    settings = settings,
                    settingsViewModel = settingsViewModel,
                    onOpenArchivedChats = onOpenArchivedChats
                )
                SettingsCategory.CALLS -> CallsSettingsContent(
                    settings = settings,
                    settingsViewModel = settingsViewModel
                )
                SettingsCategory.SAVED -> Unit
                SettingsCategory.SECURITY -> SecuritySettingsContent(
                    account = account,
                    isBusy = isBusy,
                    settingsViewModel = settingsViewModel
                )
                SettingsCategory.HELP -> HelpSupportContent(
                    onSubmitFeedbackOrReport = onSubmitFeedbackOrReport
                )
                SettingsCategory.ABOUT -> AboutContent(appUpdateViewModel = appUpdateViewModel)
            }
        }
    }
}

@Composable
private fun AccountSettingsContent(
    account: UserAccount?,
    isBusy: Boolean,
    settingsViewModel: SettingsViewModel
) {
    val strings = LocalAppStrings.current
    var showUsernameDialog by remember { mutableStateOf(false) }
    var showEmailDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showFreezeDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    SectionCard {
        Text("Hesap Bilgileri", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Text("${strings.username}: @${account?.username ?: "-"}", style = MaterialTheme.typography.bodyMedium)
        Text("${strings.emailAddress}: ${account?.email ?: Firebase.auth.currentUser?.email ?: "-"}", style = MaterialTheme.typography.bodyMedium)
    }

    ActionRowCard("Kullanıcı Adını Değiştir", "Benzersiz kullanıcı adınızı güncelleyin") {
        showUsernameDialog = true
    }
    ActionRowCard("E-posta Adresini Değiştir", "Yeni adresinize İmaChat onay bağlantısı gönderilir") {
        showEmailDialog = true
    }
    ActionRowCard("Şifre Değiştir", "Mevcut şifrenizi doğrulayarak yeni şifre belirleyin") {
        showPasswordDialog = true
    }
    ActionRowCard(
        "Hesabı Kapat",
        "Kullanıcı adı, e-posta ve takip verileri silinir; 30 gün içinde açılabilir"
    ) {
        showFreezeDialog = true
    }

    OutlinedButton(
        onClick = { showDeleteDialog = true },
        enabled = !isBusy,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Hesabı Kalıcı Olarak Sil", color = MaterialTheme.colorScheme.error)
    }

    if (showUsernameDialog) {
        var newUsername by remember { mutableStateOf(account?.username ?: "") }
        AlertDialog(
            onDismissRequest = { showUsernameDialog = false },
            properties = imeAwareDialogProperties(),
            title = { Text("Kullanıcı Adını Değiştir") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImeDismissOnBackEffect()
                    OutlinedTextField(
                        value = newUsername,
                        onValueChange = { newUsername = it },
                        label = { Text("Yeni kullanıcı adı") },
                        supportingText = { Text(strings.usernameHint) },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    settingsViewModel.changeUsername(account?.username ?: "", newUsername) {
                        showUsernameDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showUsernameDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showEmailDialog) {
        var pass by remember { mutableStateOf("") }
        var newEmail by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEmailDialog = false },
            properties = imeAwareDialogProperties(),
            title = { Text("E-posta Değiştir") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImeDismissOnBackEffect()
                    OutlinedTextField(
                        value = newEmail,
                        onValueChange = { newEmail = it },
                        label = { Text("Yeni e-posta adresi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Mevcut şifreniz") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    settingsViewModel.requestEmailChange(pass, newEmail) { showEmailDialog = false }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showEmailDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showPasswordDialog) {
        var currentPass by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            properties = imeAwareDialogProperties(),
            title = { Text("Şifre Değiştir") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImeDismissOnBackEffect()
                    OutlinedTextField(
                        value = currentPass,
                        onValueChange = { currentPass = it },
                        label = { Text("Mevcut şifre") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text("Yeni şifre (en az 8 karakter)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    settingsViewModel.changePassword(currentPass, newPass) { showPasswordDialog = false }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showPasswordDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showFreezeDialog) {
        AlertDialog(
            onDismissRequest = { showFreezeDialog = false },
            title = { Text("Hesabı Kapat") },
            text = {
                Text(
                    "Hesabınız kapatılacak ve oturumunuz sonlandırılacaktır. " +
                        "Kullanıcı adınız, e-posta bilginiz, takip ettikleriniz ve takipçileriniz silinecektir. " +
                        "30 gün içinde yeniden giriş yaparak hesabınızı aktif edebilirsiniz; 30 gün içinde aktif edilmezse hesabınız tamamen silinir."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFreezeDialog = false
                        settingsViewModel.freezeAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hesabı Kapat") }
            },
            dismissButton = { TextButton(onClick = { showFreezeDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showDeleteDialog) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            properties = imeAwareDialogProperties(),
            title = { Text("Hesabı Kalıcı Sil") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImeDismissOnBackEffect()
                    Text("Bu işlem geri alınamaz. Devam etmek için şifrenizi girin.")
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Mevcut şifre") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        settingsViewModel.deleteAccount(pass, account?.username ?: "")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(strings.delete) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrivacySettingsContent(
    account: UserAccount?,
    settings: UserSettings,
    blockedUsers: List<BlockedUser>,
    settingsViewModel: SettingsViewModel,
    onUnblockUser: (String) -> Unit
) {
    ToggleCard(
        title = "Gizli Hesap",
        subtitle = "Yeni takipçiler onayınızı bekler",
        checked = account?.privateAccount ?: false,
        onCheckedChange = { settingsViewModel.togglePrivateAccount(it) }
    )

    SectionCard {
        Text("Kimler Mesaj Gönderebilir?", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        val current = safeEnum(settings.whoCanMessage, WhoCanMessage.EVERYONE)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WhoCanMessage.entries.forEach { opt ->
                FilterChip(
                    selected = current == opt,
                    onClick = { settingsViewModel.updateSetting("whoCanMessage", opt.name) },
                    label = { Text(opt.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }

    SectionCard {
        Text("Kimler Arayabilir?", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        val currentCall = safeEnum(settings.whoCanCall, WhoCanCall.EVERYONE)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WhoCanCall.entries.forEach { opt ->
                FilterChip(
                    selected = currentCall == opt,
                    onClick = { settingsViewModel.updateSetting("whoCanCall", opt.name) },
                    label = { Text(opt.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("privacy_who_can_call_${opt.name.lowercase()}")
                )
            }
        }
    }

    ToggleCard("Son Görülme", "Son görülme zamanınızı diğer kullanıcılara gösterin", settings.lastSeenVisible) {
        settingsViewModel.updateSetting("lastSeenVisible", it)
    }
    ToggleCard("Çevrimiçi Durumu", "Aktif olduğunuzda yeşil gösterge görünsün", settings.onlineStatusVisible) {
        settingsViewModel.updateSetting("onlineStatusVisible", it)
    }
    ToggleCard("Okundu Bilgisi", "Mesajları okuduğunuzda mavi/turkuaz tik görünsün", settings.readReceiptsEnabled) {
        settingsViewModel.updateSetting("readReceiptsEnabled", it)
    }

    SectionCard {
        Text("Varsayılan Durum Gizliliği", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        val current = safeEnum(settings.statusPrivacyDefault, StatusPrivacy.PUBLIC)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPrivacy.entries.forEach { opt ->
                FilterChip(
                    selected = current == opt,
                    onClick = {
                        settingsViewModel.updateSetting("statusPrivacyDefault", opt.name)
                    },
                    label = { Text(opt.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = when (current) {
                StatusPrivacy.PUBLIC -> "Durumlarınızı herkese açık profilinizde herkes görebilir (gizli hesapta takipçiler)."
                StatusPrivacy.FOLLOWERS -> "Durumlarınızı yalnızca takipçileriniz görebilir."
                StatusPrivacy.CLOSE_FRIENDS -> "Durum paylaşırken kimlerin göreceğini tek tek seçebilirsiniz."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    SectionCard {
        Text("Engellenen Kullanıcılar (${blockedUsers.size})", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        if (blockedUsers.isEmpty()) {
            Text("Engellenen kullanıcı bulunmuyor.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            blockedUsers.forEach { blocked ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${blocked.blockedDisplayName} (@${blocked.blockedUsername})")
                    TextButton(onClick = { onUnblockUser(blocked.blockedUid) }) { Text("Engeli Kaldır") }
                }
            }
        }
    }
}

@Composable
private fun NotificationsSettingsContent(
    settings: UserSettings,
    settingsViewModel: SettingsViewModel
) {
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ActionRowCard(
            "Sistem Bildirim İzni",
            "Cihazınızın bildirim iznini yönetmek için dokunun"
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    ToggleCard("Mesaj Bildirimleri", "Bireysel sohbetlerden gelen yeni mesajları bildir", settings.msgNotifications) {
        settingsViewModel.updateSetting("msgNotifications", it)
    }
    ToggleCard("Grup Bildirimleri", "Grup sohbetlerinden gelen yeni mesajları bildir", settings.groupNotifications) {
        settingsViewModel.updateSetting("groupNotifications", it)
    }
    ToggleCard("Takip İstekleri", "Gizli hesabınıza gelen takip isteklerini bildir", settings.followRequestNotifications) {
        settingsViewModel.updateSetting("followRequestNotifications", it)
    }
    ToggleCard("Yeni Takipçiler", "Sizi takip eden yeni kişileri bildir", settings.newFollowerNotifications) {
        settingsViewModel.updateSetting("newFollowerNotifications", it)
    }
    ToggleCard("Durum Bildirimleri", "Takip ettiklerinizin durum paylaşımlarını bildir", settings.statusNotifications) {
        settingsViewModel.updateSetting("statusNotifications", it)
    }
    ToggleCard("Beğeni ve Yorumlar", "Durumlarınıza gelen beğeni ve yorumları bildir", settings.likeCommentNotifications) {
        settingsViewModel.updateSetting("likeCommentNotifications", it)
    }
    ToggleCard("Bildirim Sesi", "Gelen bildirimlerde ses çal", settings.soundEnabled) {
        settingsViewModel.updateSetting("soundEnabled", it)
    }
    ToggleCard("Titreşim", "Gelen bildirimlerde titreşim kullan", settings.vibrateEnabled) {
        settingsViewModel.updateSetting("vibrateEnabled", it)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSettingsContent(
    settings: UserSettings,
    currentLanguage: AppLanguage,
    settingsViewModel: SettingsViewModel
) {
    val strings = LocalAppStrings.current

    SectionCard {
        Text(strings.appLanguage, style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppLanguage.entries.forEach { lang ->
                FilterChip(
                    selected = lang == currentLanguage,
                    onClick = { settingsViewModel.setLanguage(lang.code) },
                    label = {
                        Text(
                            text = "${lang.flagEmoji} ${lang.nativeName}",
                            fontFamily = com.example.ui.theme.PlusJakartaSansFamily
                        )
                    }
                )
            }
        }
    }

    SectionCard {
        Text(strings.themeSelection, style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        val mode = safeEnum(settings.themeMode, ThemeMode.SYSTEM)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == ThemeMode.LIGHT, onClick = { settingsViewModel.updateSetting("themeMode", ThemeMode.LIGHT.name) }, label = { Text(strings.themeLight) })
            FilterChip(selected = mode == ThemeMode.DARK, onClick = { settingsViewModel.updateSetting("themeMode", ThemeMode.DARK.name) }, label = { Text(strings.themeDark) })
            FilterChip(selected = mode == ThemeMode.SYSTEM, onClick = { settingsViewModel.updateSetting("themeMode", ThemeMode.SYSTEM.name) }, label = { Text(strings.themeSystem) })
        }
    }

    var showGlobalBgSheet by remember { mutableStateOf(false) }
    val appearanceState by settingsViewModel.appearanceState.collectAsStateWithLifecycle()
    val globalBgConfig = appearanceState.chatBackgrounds["GLOBAL"] ?: com.example.core.util.ChatBackgroundConfig()

    SectionCard {
        Text(strings.chatWallpaper, style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        val wallpapers = listOf("DEFAULT" to "Varsayılan", "OCEAN" to "Okyanus", "MINT" to "Turkuaz", "AURORA" to "Aurora")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            wallpapers.forEach { (key, label) ->
                FilterChip(
                    selected = globalBgConfig.mode == com.example.core.util.ChatBackgroundMode.DEFAULT && settings.chatWallpaper == key,
                    onClick = {
                        if (globalBgConfig.mode != com.example.core.util.ChatBackgroundMode.DEFAULT) {
                            settingsViewModel.resetGlobalChatBackground()
                        }
                        settingsViewModel.updateSetting("chatWallpaper", key)
                    },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = { showGlobalBgSheet = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when (globalBgConfig.mode) {
                    com.example.core.util.ChatBackgroundMode.IMAGE -> "Özel Arka Plan Fotoğrafını Düzenle"
                    com.example.core.util.ChatBackgroundMode.COLOR -> "Özel Arka Plan Rengini Değiştir"
                    else -> "Arka Plan Rengi Seç veya Fotoğraf Yükle"
                }
            )
        }
    }

    if (showGlobalBgSheet) {
        com.example.features.chat.ChatBackgroundPickerSheet(
            title = "Genel Sohbet Arka Planı",
            currentConfig = globalBgConfig,
            presetWallpaper = settings.chatWallpaper,
            onSelectColor = { p, s -> settingsViewModel.setGlobalChatBackgroundColor(p, s) },
            onSelectImageUri = { uri -> settingsViewModel.setGlobalChatBackgroundImage(uri) },
            onUpdateOverlayDim = { dim -> settingsViewModel.setGlobalChatBackgroundDim(dim) },
            onResetDefault = { settingsViewModel.resetGlobalChatBackground() },
            onDismiss = { showGlobalBgSheet = false }
        )
    }

    SectionCard {
        Text(strings.fontSize, style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        val scale = safeEnum(settings.fontScale, FontScaleOption.MEDIUM)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FontScaleOption.entries.forEach { opt ->
                FilterChip(
                    selected = scale == opt,
                    onClick = { settingsViewModel.updateSetting("fontScale", opt.name) },
                    label = { Text(opt.label) }
                )
            }
        }
    }

    ToggleCard(
        title = "Kanallar Bölümünü Gizle",
        subtitle = "Açıldığında alt menüdeki Kanallar sekmesi hesabınızda görünmez",
        checked = settings.hideChannelsTab,
        switchTestTag = "settings_hide_channels_switch",
        onCheckedChange = { settingsViewModel.updateSetting("hideChannelsTab", it) }
    )
}

@Composable
private fun ChatSettingsContent(
    settings: UserSettings,
    settingsViewModel: SettingsViewModel,
    onOpenArchivedChats: () -> Unit
) {
    ToggleCard("Enter ile Mesaj Gönder", "Klavyedeki gönder tuşu ile mesajı hemen ilet", settings.enterToSend) {
        settingsViewModel.updateSetting("enterToSend", it)
    }
    ToggleCard("Medya Otomatik İndirme", "Fotoğraf ve ses dosyalarını otomatik önbelleğe al", settings.autoDownloadMedia) {
        settingsViewModel.updateSetting("autoDownloadMedia", it)
    }
    ToggleCard("Sohbet Yedekleme Tercihi", "Mesaj geçmişinizi bulut hesabınızla senkronize tutun", settings.chatBackupEnabled) {
        settingsViewModel.updateSetting("chatBackupEnabled", it)
    }
    ActionRowCard("Arşivlenmiş Sohbetler", "Arşivlediğiniz sohbetleri görüntülemek için Sohbet sekmesine geçin") {
        onOpenArchivedChats()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CallsSettingsContent(
    settings: UserSettings,
    settingsViewModel: SettingsViewModel
) {
    val currentWhoCanCall = safeEnum(settings.whoCanCall, WhoCanCall.EVERYONE)
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    SectionCard {
        Text("Kimler Beni Arayabilir?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WhoCanCall.entries.forEach { opt ->
                FilterChip(
                    selected = currentWhoCanCall == opt,
                    onClick = { settingsViewModel.updateSetting("whoCanCall", opt.name) },
                    label = { Text(opt.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("settings_who_can_call_${opt.name.lowercase()}")
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = when (currentWhoCanCall) {
                WhoCanCall.EVERYONE -> "Engellemediğiniz tüm İmaChat kullanıcıları sizi sesli veya görüntülü arayabilir."
                WhoCanCall.FOLLOWERS -> "Yalnızca sizi takip eden kullanıcılar sizi sesli veya görüntülü arayabilir."
                WhoCanCall.NOBODY -> "Hiç kimse sizi arayamaz; siz dilediğiniz kişiyi arayabilirsiniz."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    ToggleCard(
        title = "Arama Bildirimleri",
        subtitle = "Gelen sesli ve görüntülü aramaları ekranda ve zil sesiyle bildir",
        checked = settings.callNotifications,
        switchTestTag = "settings_call_notifications_switch",
        onCheckedChange = { settingsViewModel.updateSetting("callNotifications", it) }
    )
    ToggleCard(
        title = "Varsayılan Olarak Hoparlör",
        subtitle = "Aramalar başladığında sesi otomatik hoparlörden ver",
        checked = settings.callSpeakerDefault,
        switchTestTag = "settings_call_speaker_default_switch",
        onCheckedChange = { settingsViewModel.updateSetting("callSpeakerDefault", it) }
    )
    ToggleCard(
        title = "Gürültü Bastırma",
        subtitle = "Arka plan seslerini azaltarak konuşma netliğini artır",
        checked = settings.callNoiseSuppression,
        switchTestTag = "settings_call_noise_suppression_switch",
        onCheckedChange = { settingsViewModel.updateSetting("callNoiseSuppression", it) }
    )
    ToggleCard(
        title = "Aramada Titreşim",
        subtitle = "Gelen sesli ve görüntülü aramalarda cihazı titret",
        checked = settings.callVibrate,
        switchTestTag = "settings_call_vibrate_switch",
        onCheckedChange = { settingsViewModel.updateSetting("callVibrate", it) }
    )

    IconActionRowCard(
        icon = Icons.Rounded.Call,
        iconTint = Color(0xFF10B981),
        title = "Sesli Arama (Mikrofon İzni)",
        subtitle = "Sesli görüşmeler için mikrofon iznini yönetmek üzere dokunun",
        testTag = "settings_voice_call_permission_row"
    ) {
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    IconActionRowCard(
        icon = Icons.Rounded.Videocam,
        iconTint = PurpleAccent,
        title = "Görüntülü Arama (Kamera İzni)",
        subtitle = "Görüntülü görüşmeler için kamera iznini yönetmek üzere dokunun",
        testTag = "settings_video_call_permission_row"
    ) {
        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
}

@Composable
private fun SecuritySettingsContent(
    account: UserAccount?,
    isBusy: Boolean,
    settingsViewModel: SettingsViewModel
) {
    val user = Firebase.auth.currentUser
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = Turquoise)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Aktif Oturum", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text("Bu cihazda @${account?.username ?: "-"} oturumu aktif.", style = MaterialTheme.typography.bodyMedium)
        Text("Kimlik Yöntemi: E-posta ve Şifre (Firebase Auth)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    SectionCard {
        Text("E-posta Doğrulama Durumu", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(6.dp))
        val verified = user?.isEmailVerified == true
        Text(
            text = if (verified) "E-posta adresiniz doğrulanmış." else "E-posta adresiniz henüz doğrulanmamış.",
            color = if (verified) Turquoise else MaterialTheme.colorScheme.error
        )
        if (!verified) {
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { settingsViewModel.sendEmailVerification() },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) {
                Text("Doğrulama E-postası Gönder")
            }
        }
    }

    SectionCard {
        Text("Şifre Güvenliği", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Şifreniz en az 8 karakter, harf ve rakam gereksinimleriyle korunur. Düzenli aralıklarla Hesap bölümünden güncelleyebilirsiniz.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HelpSupportContent(
    onSubmitFeedbackOrReport: (String, String, String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var showPolicyDialog by remember { mutableStateOf<String?>(null) }

    SectionCard {
        Text("Yardım Merkezi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "• Kullanıcı adıyla giriş yaparken sistem e-postanızı otomatik eşleştirir.\n" +
                "• Gizli hesaplarda takip istekleri onayınız olmadan profilinizi açmaz.\n" +
                "• Durum paylaşımları 24 saat sonunda otomatik olarak gizlenir.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    ActionRowCard("Geri Bildirim veya Sorun Bildir", "Önerilerinizi ve karşılaştığınız sorunları ekibe iletin") {
        showFeedbackDialog = true
    }
    ActionRowCard("Gizlilik Politikası", "Kişisel verileriniz ve mesaj güvenliğiniz") {
        showPolicyDialog = "Gizlilik Politikası"
    }
    ActionRowCard("Kullanım Koşulları", "İmaChat topluluk kuralları ve hizmet şartları") {
        showPolicyDialog = "Kullanım Koşulları"
    }

    if (showFeedbackDialog) {
        var title by remember { mutableStateOf("Geri Bildirim") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFeedbackDialog = false },
            properties = imeAwareDialogProperties(),
            title = { Text("Geri Bildirim / Sorun Bildir") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImeDismissOnBackEffect()
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Konu") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text("Detay") },
                        maxLines = 4,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Default),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSubmitFeedbackOrReport("app_support", "FEEDBACK", title, details)
                    showFeedbackDialog = false
                }) { Text(strings.send) }
            },
            dismissButton = { TextButton(onClick = { showFeedbackDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showPolicyDialog != null) {
        AlertDialog(
            onDismissRequest = { showPolicyDialog = null },
            title = { Text(showPolicyDialog!!) },
            text = {
                Text(
                    "İmaChat, e-posta ve kullanıcı adı bilgilerinizi yalnızca güvenli kimlik doğrulama için işler. " +
                        "Sohbetler ve özel hesap verileri yalnızca yetkili katılımcılara erişilebilir olacak şekilde Firestore güvenlik kurallarıyla korunur."
                )
            },
            confirmButton = { TextButton(onClick = { showPolicyDialog = null }) { Text(strings.ok) } }
        )
    }
}

@Composable
private fun AboutContent(
    appUpdateViewModel: AppUpdateViewModel? = null
) {
    val context = LocalContext.current
    val availableUpdate by (appUpdateViewModel?.availableUpdate?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) })
    val badge = androidx.compose.runtime.remember(com.example.core.util.SpecialDayResolver.todayKey()) {
        com.example.core.util.SpecialDayResolver.todayHeaderBadge()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ImaChatLogo(size = 96.dp)
        Spacer(modifier = Modifier.height(14.dp))
        Text("İmaChat", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
            color = PrimaryBlue.copy(alpha = 0.12f),
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(
                text = "Sürüm v${BuildConfig.VERSION_NAME} (Kod ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryBlue,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        if (badge?.second == com.example.core.util.SpecialDayKind.NEW_YEAR) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = "🎄 Mutlu Yıllar! Nice Güzel Mesajlaşmalara!",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        if (appUpdateViewModel != null) {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = PrimaryBlue
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Uygulama Güncellemeleri",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val pendingUpdate = availableUpdate
                if (pendingUpdate != null) {
                    Text(
                        text = "Yeni sürüm hazır: v${pendingUpdate.versionName} (Kod ${pendingUpdate.versionCode})",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Turquoise
                    )
                    if (pendingUpdate.releaseNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = pendingUpdate.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { appUpdateViewModel.startDownload(context, pendingUpdate) },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_install_update_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("v${pendingUpdate.versionName} İndir ve Güncelle", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                } else {
                    Text(
                        text = "Yeni sürümleri internet üzerinden doğrudan kontrol edip güvenli şekilde yükleyebilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                OutlinedButton(
                    onClick = { appUpdateViewModel.checkForUpdates(context = context, manual = true) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("check_updates_button")
                ) {
                    Text("Güncellemeleri Kontrol Et", fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
        SectionCard {
            Text("Kuruluş Tarihi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryBlue)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "9 Mart tarihinde kurulmuştur.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text("Amacı", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryBlue)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "İmaChat'in amacı; kullanıcıların güvenli, hızlı ve modern bir ortamda bireysel veya grup olarak mesajlaşabilmesini, anlık durumlar paylaşabilmesini ve sosyal bağlantılar kurabilmesini sağlamaktır.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
private fun ToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    switchTestTag: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
            )
        }
    }
}

@Composable
private fun ActionRowCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = PrimaryBlue)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun IconActionRowCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = iconTint, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
