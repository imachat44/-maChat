package com.example.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.UserAccount
import com.example.ui.components.GradientIconBadge
import com.example.ui.components.ImeAwareBackHandler
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.isOfficialVerifiedUsername
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import java.util.Locale

enum class SettingsCategory(
    val icon: ImageVector,
    val gradientColors: List<Color>
) {
    ACCOUNT(
        icon = Icons.Rounded.ManageAccounts,
        gradientColors = listOf(PrimaryBlue, Color(0xFF4F46E5))
    ),
    PRIVACY(
        icon = Icons.Rounded.VerifiedUser,
        gradientColors = listOf(Turquoise, Color(0xFF0EA5E9))
    ),
    NOTIFICATIONS(
        icon = Icons.Rounded.NotificationsActive,
        gradientColors = listOf(PurpleAccent, Color(0xFFD946EF))
    ),
    APPEARANCE(
        icon = Icons.Rounded.ColorLens,
        gradientColors = listOf(PrimaryBlue, Turquoise)
    ),
    CHAT(
        icon = Icons.Rounded.Forum,
        gradientColors = listOf(Color(0xFF10B981), Turquoise)
    ),
    CALLS(
        icon = Icons.Rounded.Call,
        gradientColors = listOf(Color(0xFF059669), Color(0xFF0EA5E9))
    ),
    SAVED(
        icon = Icons.Rounded.Bookmarks,
        gradientColors = listOf(Color(0xFFEC4899), PurpleAccent)
    ),
    SECURITY(
        icon = Icons.Rounded.AdminPanelSettings,
        gradientColors = listOf(Color(0xFF6366F1), PurpleAccent)
    ),
    HELP(
        icon = Icons.Rounded.SupportAgent,
        gradientColors = listOf(PrimaryBlue, Color(0xFF06B6D4))
    ),
    ABOUT(
        icon = Icons.Rounded.Info,
        gradientColors = listOf(Turquoise, PurpleAccent)
    );

    fun localizedTitle(strings: AppStrings): String = when (this) {
        ACCOUNT -> strings.catAccount
        PRIVACY -> strings.catPrivacy
        NOTIFICATIONS -> strings.catNotifications
        APPEARANCE -> strings.catAppearance
        CHAT -> strings.catChat
        CALLS -> strings.catCalls
        SAVED -> strings.catSaved
        SECURITY -> strings.catSecurity
        HELP -> strings.catHelp
        ABOUT -> strings.catAbout
    }

    fun localizedSubtitle(strings: AppStrings): String = when (this) {
        ACCOUNT -> strings.catAccountSub
        PRIVACY -> strings.catPrivacySub
        NOTIFICATIONS -> strings.catNotificationsSub
        APPEARANCE -> strings.catAppearanceSub
        CHAT -> strings.catChatSub
        CALLS -> strings.catCallsSub
        SAVED -> strings.catSavedSub
        SECURITY -> strings.catSecuritySub
        HELP -> strings.catHelpSub
        ABOUT -> strings.catAboutSub
    }
}

private enum class SettingsSearchAction {
    CATEGORY,
    LANGUAGE,
    ACCOUNT_SWITCHER,
    ADMIN_PANEL,
    SIGN_OUT
}

private data class SettingsSearchEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val sectionLabel: String,
    val icon: ImageVector,
    val gradientColors: List<Color>,
    val keywords: String,
    val action: SettingsSearchAction,
    val category: SettingsCategory? = null
)

private val TURKISH_LOCALE = Locale.forLanguageTag("tr-TR")

private fun normalizeSettingsSearch(input: String): String {
    return input
        .trim()
        .lowercase(TURKISH_LOCALE)
        .replace('ç', 'c')
        .replace('ğ', 'g')
        .replace('ı', 'i')
        .replace('İ'.lowercaseChar(), 'i')
        .replace('ö', 'o')
        .replace('ş', 's')
        .replace('ü', 'u')
}

private fun buildSettingsSearchEntries(
    strings: AppStrings,
    hasAccountSwitcher: Boolean,
    isOfficialAdmin: Boolean
): List<SettingsSearchEntry> = buildList {
    SettingsCategory.entries.forEach { cat ->
        add(
            SettingsSearchEntry(
                id = "cat_${cat.name.lowercase()}",
                title = cat.localizedTitle(strings),
                subtitle = cat.localizedSubtitle(strings),
                sectionLabel = "Kategori",
                icon = cat.icon,
                gradientColors = cat.gradientColors,
                keywords = "${cat.localizedTitle(strings)} ${cat.localizedSubtitle(strings)}",
                action = SettingsSearchAction.CATEGORY,
                category = cat
            )
        )
    }

    fun item(
        id: String,
        cat: SettingsCategory,
        title: String,
        subtitle: String,
        keywords: String
    ) {
        add(
            SettingsSearchEntry(
                id = id,
                title = title,
                subtitle = subtitle,
                sectionLabel = cat.localizedTitle(strings),
                icon = cat.icon,
                gradientColors = cat.gradientColors,
                keywords = "$title $subtitle $keywords ${cat.localizedTitle(strings)}",
                action = SettingsSearchAction.CATEGORY,
                category = cat
            )
        )
    }

    // Account
    item("acc_info", SettingsCategory.ACCOUNT, "Hesap Bilgileri", "Kullanıcı adı ve e-posta bilgilerini görüntüle", "profil hesap bilgi username")
    item("acc_username", SettingsCategory.ACCOUNT, "Kullanıcı Adını Değiştir", "Mevcut @kullanıcı adınızı güncelleyin", "nick rumuz username degistir")
    item("acc_email", SettingsCategory.ACCOUNT, "E-posta Değiştir", "Hesabınıza bağlı e-posta adresini güncelleyin", "mail eposta email adres degistir")
    item("acc_password", SettingsCategory.ACCOUNT, "Şifre Değiştir", "Mevcut şifrenizle yeni şifre belirleyin", "parola sifre degistir")
    item("acc_deactivate", SettingsCategory.ACCOUNT, "Hesabı Kapat", "Hesabınızı geçici olarak dondurun", "dondur kapat pasif")
    item("acc_delete", SettingsCategory.ACCOUNT, "Hesabı Kalıcı Olarak Sil", "Hesabınızı ve verilerinizi kalıcı olarak kaldırın", "sil kalici hesap silme")

    // Privacy
    item("priv_private", SettingsCategory.PRIVACY, "Gizli Hesap", "Yeni takipçiler onayınızı bekler", "gizli onay takipci kilit")
    item("priv_who_msg", SettingsCategory.PRIVACY, "Kimler Mesaj Gönderebilir?", "Mesaj alma gizliliğini ayarlayın", "mesaj kimler dm gizlilik")
    item("priv_who_call", SettingsCategory.PRIVACY, "Kimler Arayabilir?", "Size kimlerin sesli arama yapabileceğini seçin", "arama cagri kimler sesli telefon")
    item("priv_last_seen", SettingsCategory.PRIVACY, "Son Görülme", "Son görülme zamanınızı diğer kullanıcılara gösterin", "son gorulme aktiflik zaman")
    item("priv_online", SettingsCategory.PRIVACY, "Çevrimiçi Durumu", "Aktif olduğunuzda durumunuz görünsün", "cevrimici online aktif")
    item("priv_read", SettingsCategory.PRIVACY, "Okundu Bilgisi", "Mavi/turkuaz okundu tikini aç veya kapat", "okundu mavi tik goruldu")
    item("priv_status", SettingsCategory.PRIVACY, "Varsayılan Durum Gizliliği", "Durumlarınızı kimlerin görebileceğini ayarlayın", "durum hikaye gizlilik yakin arkadas")
    item("priv_blocked", SettingsCategory.PRIVACY, "Engellenen Kullanıcılar", "Engellediğiniz kişileri görüntüleyin ve kaldırın", "engel engelli block kaldir")

    // Notifications
    item("notif_sys", SettingsCategory.NOTIFICATIONS, "Sistem Bildirim İzni", "Cihazınızın bildirim iznini yönetin", "izin sistem android bildirim")
    item("notif_msg", SettingsCategory.NOTIFICATIONS, "Mesaj Bildirimleri", "Bireysel sohbetlerden gelen mesajları bildir", "mesaj sohbet bildirim dm")
    item("notif_grp", SettingsCategory.NOTIFICATIONS, "Grup Bildirimleri", "Grup sohbetlerinden gelen mesajları bildir", "grup bildirim")
    item("notif_freq", SettingsCategory.NOTIFICATIONS, "Takip İstekleri Bildirimi", "Gizli hesabınıza gelen takip isteklerini bildir", "takip istek bildirim")
    item("notif_fnew", SettingsCategory.NOTIFICATIONS, "Yeni Takipçiler Bildirimi", "Sizi takip eden yeni kişileri bildir", "yeni takipci bildirim")
    item("notif_status", SettingsCategory.NOTIFICATIONS, "Durum Bildirimleri", "Takip ettiklerinizin durum paylaşımlarını bildir", "durum hikaye bildirim")
    item("notif_like", SettingsCategory.NOTIFICATIONS, "Beğeni ve Yorumlar", "Durum ve gönderi etkileşimlerini bildir", "begeni yorum bildirim kalp")
    item("notif_sound", SettingsCategory.NOTIFICATIONS, "Bildirim Sesi", "Gelen bildirimlerde ses çal", "ses zil bildirim")
    item("notif_vibrate", SettingsCategory.NOTIFICATIONS, "Bildirim Titreşimi", "Gelen bildirimlerde titreşim kullan", "titresim vibrate bildirim")

    // Appearance & Language
    add(
        SettingsSearchEntry(
            id = "lang_picker",
            title = strings.appLanguage,
            subtitle = "Türkçe, İngilizce, Mice ve diğer dil seçenekleri",
            sectionLabel = strings.catAppearance,
            icon = Icons.Rounded.Language,
            gradientColors = listOf(PrimaryBlue, Turquoise),
            keywords = "${strings.appLanguage} dil language turkce english mice yazi alfabe",
            action = SettingsSearchAction.LANGUAGE
        )
    )
    item("app_theme", SettingsCategory.APPEARANCE, strings.themeSelection, "Açık, Koyu veya Sistem temasını seçin", "tema karanlik aydinlik dark light mod")
    item("app_wallpaper", SettingsCategory.APPEARANCE, strings.chatWallpaper, "Genel sohbet arka plan rengi veya fotoğrafı", "arka plan duvar kagidi renk fotograf wallpaper")
    item("app_font", SettingsCategory.APPEARANCE, strings.fontSize, "Uygulama içi yazı boyutunu ayarlayın", "yazi boyutu font kucuk buyuk olcek")
    item("app_channels", SettingsCategory.APPEARANCE, "Kanallar Bölümünü Gizle", "Alt menüdeki Kanallar sekmesini gizleyin", "kanal kanallar sekme gizle kaldir alt menu")

    // Chat
    item("chat_enter", SettingsCategory.CHAT, "Enter ile Mesaj Gönder", "Klavyedeki gönder tuşu ile mesajı hemen ilet", "enter klavye gonder hizli")
    item("chat_auto_dl", SettingsCategory.CHAT, "Medya Otomatik İndirme", "Fotoğraf ve ses dosyalarını otomatik önbelleğe al", "medya indir otomatik fotograf ses")
    item("chat_backup", SettingsCategory.CHAT, "Sohbet Yedekleme Tercihi", "Mesaj geçmişinizi bulut hesabınızla senkronize tutun", "yedek yedekleme bulut senkron")
    item("chat_archived", SettingsCategory.CHAT, "Arşivlenmiş Sohbetler", "Arşivlediğiniz sohbetlere hızlıca ulaşın", "arsiv arsivlenmis sohbet gizli")

    // Calls
    item("call_who", SettingsCategory.CALLS, "Kimler Beni Arayabilir?", "Arama izinlerini doğrudan düzenleyin", "kimler arama cagri telefon izin")
    item("call_notif", SettingsCategory.CALLS, "Arama Bildirimleri", "Gelen sesli ve görüntülü aramaları ekranda ve zil sesiyle bildir", "arama bildirim zil sesli")
    item("call_speaker", SettingsCategory.CALLS, "Varsayılan Olarak Hoparlör", "Aramalar başladığında sesi otomatik hoparlörden ver", "hoparlor ses ahize dis ses")
    item("call_noise", SettingsCategory.CALLS, "Gürültü Bastırma", "Arka plan seslerini azaltarak konuşma netliğini artır", "gurultu bastirma mikrofon netlik ses")
    item("call_vibrate", SettingsCategory.CALLS, "Aramada Titreşim", "Gelen sesli ve görüntülü aramalarda cihazı titret", "titresim arama vibrate")
    add(
        SettingsSearchEntry(
            id = "call_video_permission",
            title = "Görüntülü Arama (Kamera İzni)",
            subtitle = "Görüntülü görüşme kamera ayarlarını ve iznini yönetin",
            sectionLabel = SettingsCategory.CALLS.localizedTitle(strings),
            icon = Icons.Rounded.Videocam,
            gradientColors = listOf(PurpleAccent, Color(0xFF4F46E5)),
            keywords = "goruntulu arama kamera video izin yuz",
            action = SettingsSearchAction.CATEGORY,
            category = SettingsCategory.CALLS
        )
    )

    // Saved
    item("saved_posts", SettingsCategory.SAVED, "Kaydedilen Gönderiler", "Kaydettiğiniz gönderi ve içerikleri görün", "kaydedilen yer imleri bookmark")

    // Security
    item("sec_session", SettingsCategory.SECURITY, "Aktif Oturum", "Bu cihazdaki oturum bilgilerinizi görüntüleyin", "oturum cihaz guvenlik giris")
    item("sec_email_verify", SettingsCategory.SECURITY, "E-posta Doğrulama Durumu", "Doğrulama e-postası gönderin veya durumu kontrol edin", "dogrulama onay mail eposta")
    item("sec_pass", SettingsCategory.SECURITY, "Şifre Güvenliği", "Şifre yenileme bağlantısı ve güvenlik önerileri", "sifre guvenlik parola yenile")

    // Help
    item("help_feedback", SettingsCategory.HELP, "Geri Bildirim / Sorun Bildir", "Öneri, hata veya destek talebi gönderin", "yardim destek sorun geri bildirim hata oneri")
    item("help_policy", SettingsCategory.HELP, "Gizlilik Politikası ve Koşullar", "Kullanım koşulları ve gizlilik bilgilendirmesi", "politika kosul sartlar")

    // About
    item("about_update", SettingsCategory.ABOUT, "Güncellemeleri Kontrol Et", "Yeni İmaChat sürümü olup olmadığını denetleyin", "guncelleme surum versiyon indir hakkinda")
    item("about_info", SettingsCategory.ABOUT, "İmaChat Hakkında", "Kuruluş tarihi, amacı ve uygulama bilgileri", "hakkinda imachat bilgi")

    if (hasAccountSwitcher) {
        add(
            SettingsSearchEntry(
                id = "account_switcher",
                title = "Hesaplar ve Geçiş",
                subtitle = "Kayıtlı hesap değiştir veya yeni hesap ekle",
                sectionLabel = "Hızlı İşlem",
                icon = Icons.Rounded.SwapHoriz,
                gradientColors = listOf(PrimaryBlue, Turquoise),
                keywords = "hesap degistir gecis yeni hesap ekle coklu hesap",
                action = SettingsSearchAction.ACCOUNT_SWITCHER
            )
        )
    }

    if (isOfficialAdmin) {
        add(
            SettingsSearchEntry(
                id = "imachat_admin",
                title = "@imachat Yönetim Merkezi",
                subtitle = "Bakım modu uyarısı ve uygulama dışı bildirim gönder",
                sectionLabel = "Yönetim",
                icon = Icons.Rounded.AdminPanelSettings,
                gradientColors = listOf(PrimaryBlue, PurpleAccent),
                keywords = "yonetim admin bakim modu bildirim gonder sikayet",
                action = SettingsSearchAction.ADMIN_PANEL
            )
        )
    }

    add(
        SettingsSearchEntry(
            id = "sign_out",
            title = strings.signOut,
            subtitle = "Mevcut hesaptan güvenli şekilde çıkış yap",
            sectionLabel = "Oturum",
            icon = Icons.AutoMirrored.Rounded.Logout,
            gradientColors = listOf(Color(0xFFEF4444), Color(0xFFDC2626)),
            keywords = "${strings.signOut} cikis oturum kapat logout",
            action = SettingsSearchAction.SIGN_OUT
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsMainScreen(
    account: UserAccount?,
    currentLanguage: AppLanguage,
    onSelectCategory: (SettingsCategory) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSignOut: () -> Unit,
    savedAccountsCount: Int = 1,
    onOpenAccountSwitcher: (() -> Unit)? = null,
    onOpenAdminPanel: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (onBack != null) {
        ImeAwareBackHandler { onBack() }
    }
    val strings = LocalAppStrings.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val isOfficialAdmin = account != null && isOfficialVerifiedUsername(account.username) && onOpenAdminPanel != null
    val allSearchEntries = remember(strings, onOpenAccountSwitcher != null, isOfficialAdmin) {
        buildSettingsSearchEntries(
            strings = strings,
            hasAccountSwitcher = onOpenAccountSwitcher != null,
            isOfficialAdmin = isOfficialAdmin
        )
    }
    val normalizedQuery = remember(searchQuery) { normalizeSettingsSearch(searchQuery) }
    val searchResults = remember(normalizedQuery, allSearchEntries) {
        if (normalizedQuery.isBlank()) {
            emptyList()
        } else {
            val tokens = normalizedQuery.split(" ").filter { it.isNotBlank() }
            allSearchEntries.filter { entry ->
                val haystack = normalizeSettingsSearch("${entry.title} ${entry.subtitle} ${entry.sectionLabel} ${entry.keywords}")
                tokens.all { token -> haystack.contains(token) }
            }
        }
    }

    val handleSearchEntryClick: (SettingsSearchEntry) -> Unit = { entry ->
        keyboardController?.hide()
        when (entry.action) {
            SettingsSearchAction.CATEGORY -> entry.category?.let(onSelectCategory)
            SettingsSearchAction.LANGUAGE -> showLanguageSheet = true
            SettingsSearchAction.ACCOUNT_SWITCHER -> onOpenAccountSwitcher?.invoke()
            SettingsSearchAction.ADMIN_PANEL -> onOpenAdminPanel?.invoke()
            SettingsSearchAction.SIGN_OUT -> showSignOutConfirm = true
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("settings_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.back
                            )
                        }
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GradientIconBadge(
                            icon = Icons.Rounded.SettingsSuggest,
                            gradientColors = listOf(PrimaryBlue, PurpleAccent),
                            size = 32.dp,
                            iconSize = 18.dp,
                            cornerRadius = 10.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.settingsTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    Surface(
                        onClick = { showLanguageSheet = true },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("settings_language_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Language,
                                contentDescription = strings.language,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = currentLanguage.nativeName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .lazyListScrollbar(listState),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "settings_search_bar") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Ayar, yer veya özellik ara...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Ayarlarda ara",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("settings_search_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Aramayı temizle"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = PrimaryBlue,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_search_input")
                )
            }

            if (normalizedQuery.isNotBlank()) {
                if (searchResults.isEmpty()) {
                    item(key = "settings_search_empty") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .testTag("settings_search_empty_state")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "\"${searchQuery.trim()}\" için sonuç bulunamadı",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Arama, gizlilik, kanallar, şifre, hoparlör veya dil gibi farklı bir kelime deneyin.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(searchResults, key = { it.id }) { entry ->
                        SettingsSearchResultCard(
                            entry = entry,
                            onClick = { handleSearchEntryClick(entry) }
                        )
                    }
                }
            } else {
                if (account != null) {
                    item {
                        Card(
                            onClick = { onSelectCategory(SettingsCategory.ACCOUNT) },
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    photoUrl = account.photoUrl,
                                    displayName = account.displayName,
                                    size = 54.dp,
                                    hasUnseenStory = true
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = account.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        VerifiedAccountBadge(
                                            username = account.username,
                                            iconSize = 17.dp
                                        )
                                    }
                                    Text(
                                        text = "@${account.username} • ${account.email}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }

                if (onOpenAccountSwitcher != null) {
                    item(key = "account_switcher_entry") {
                        Card(
                            onClick = onOpenAccountSwitcher,
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_account_switcher_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GradientIconBadge(
                                    icon = Icons.Rounded.SwapHoriz,
                                    gradientColors = listOf(PrimaryBlue, Turquoise),
                                    size = 44.dp,
                                    iconSize = 22.dp,
                                    cornerRadius = 14.dp
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Hesaplar ve Geçiş", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "$savedAccountsCount kayıtlı hesap • Hesap değiştir veya yeni hesap ekle",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (isOfficialAdmin) {
                    item(key = "imachat_admin_entry") {
                        Card(
                            onClick = onOpenAdminPanel,
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = PrimaryBlue.copy(alpha = 0.12f)
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                PrimaryBlue.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_imachat_admin_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GradientIconBadge(
                                    icon = Icons.Rounded.AdminPanelSettings,
                                    gradientColors = listOf(PrimaryBlue, PurpleAccent),
                                    size = 44.dp,
                                    iconSize = 22.dp,
                                    cornerRadius = 14.dp
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "@imachat Yönetim Merkezi",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryBlue
                                        )
                                        VerifiedAccountBadge(username = account.username, iconSize = 15.dp)
                                    }
                                    Text(
                                        text = "Bakım modu uyarısı ve uygulama dışı bildirim gönder",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = PrimaryBlue
                                )
                            }
                        }
                    }
                }

                items(SettingsCategory.entries) { category ->
                    SettingsCategoryCard(
                        category = category,
                        strings = strings,
                        onClick = { onSelectCategory(category) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { showSignOutConfirm = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("settings_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.signOut, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            currentLanguage = currentLanguage,
            onSelect = onSelectLanguage,
            onDismiss = { showLanguageSheet = false }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text(strings.signOut) },
            text = { Text(strings.signOutConfirm) },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.signOut)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun SettingsSearchResultCard(
    entry: SettingsSearchEntry,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_search_result_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GradientIconBadge(
                icon = entry.icon,
                gradientColors = entry.gradientColors,
                size = 42.dp,
                iconSize = 20.dp,
                cornerRadius = 13.dp
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entry.sectionLabel} • ${entry.subtitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsCategoryCard(
    category: SettingsCategory,
    strings: AppStrings,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_cat_${category.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GradientIconBadge(
                icon = category.icon,
                gradientColors = category.gradientColors,
                size = 44.dp,
                iconSize = 22.dp,
                cornerRadius = 14.dp
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(category.localizedTitle(strings), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = category.localizedSubtitle(strings),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
