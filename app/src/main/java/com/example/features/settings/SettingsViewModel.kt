package com.example.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.FontScaleOption
import com.example.core.model.NotificationItem
import com.example.core.model.ThemeMode
import com.example.core.model.UserSettings
import com.example.core.model.safeEnum
import com.example.core.firebase.unwrapFirestoreMessage
import com.example.core.util.ThemePreferences
import com.example.features.auth.AuthRepository
import com.example.features.notifications.NotificationsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val notificationsRepository: NotificationsRepository,
    private val themePreferences: ThemePreferences,
    val currentUserId: String
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsRepository.observeSettings(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UserSettings(uid = currentUserId))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings(uid = currentUserId))

    val appearanceState = themePreferences.appearanceFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            com.example.core.util.LocalAppearanceState()
        )

    private val _optimisticallyReadIds = MutableStateFlow<Set<String>>(emptySet())
    private val _optimisticallyDeletedIds = MutableStateFlow<Set<String>>(emptySet())

    val notifications: StateFlow<List<NotificationItem>> = combine(
        notificationsRepository.observeNotifications(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            },
        _optimisticallyReadIds,
        _optimisticallyDeletedIds
    ) { items, readIds, deletedIds ->
        val filtered = if (deletedIds.isEmpty()) items else items.filterNot { it.id in deletedIds }
        if (readIds.isEmpty()) filtered
        else filtered.map { item -> if (item.id in readIds && !item.read) item.copy(read = true) else item }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    private val _needsDeleteReauth = MutableStateFlow(false)
    val needsDeleteReauth: StateFlow<Boolean> = _needsDeleteReauth.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun updateSetting(key: String, value: Any) {
        viewModelScope.launch {
            settingsRepository.updateSettings(mapOf(key to value))
                .onFailure { _feedback.value = "Ayar güncellenemedi." }
            when (key) {
                "themeMode" -> themePreferences.setThemeMode(safeEnum(value as? String, ThemeMode.SYSTEM))
                "fontScale" -> themePreferences.setFontScale(safeEnum(value as? String, FontScaleOption.MEDIUM))
                "chatWallpaper" -> themePreferences.setChatWallpaper((value as? String) ?: "DEFAULT")
                "onlineStatusVisible" -> {
                    settingsRepository.updatePrivacySyncOnProfile(onlineNow = (value as? Boolean) ?: true)
                }
                "whoCanMessage" -> {
                    val valueStr = (value as? String) ?: "EVERYONE"
                    val allow = valueStr == "EVERYONE"
                    settingsRepository.updatePrivacySyncOnProfile(
                        allowMessageWithoutFollow = allow,
                        whoCanMessage = valueStr
                    )
                }
                "whoCanCall" -> {
                    val valueStr = (value as? String) ?: "EVERYONE"
                    settingsRepository.updatePrivacySyncOnProfile(
                        whoCanCall = valueStr
                    )
                }
            }
        }
    }

    fun setLanguage(languageCode: String) {
        viewModelScope.launch {
            themePreferences.setLanguageCode(languageCode)
        }
    }

    fun setGlobalChatBackgroundColor(primaryArgb: Long, secondaryArgb: Long) {
        viewModelScope.launch {
            themePreferences.setChatBackgroundColor("GLOBAL", primaryArgb, secondaryArgb)
            _feedback.value = "Varsayılan sohbet arka plan rengi güncellendi."
        }
    }

    fun setGlobalChatBackgroundImage(uri: android.net.Uri) {
        viewModelScope.launch {
            val saved = themePreferences.saveChatBackgroundImage("GLOBAL", uri)
            _feedback.value = if (saved) {
                "Varsayılan sohbet arka plan fotoğrafı ayarlandı."
            } else {
                "Fotoğraf yüklenemedi."
            }
        }
    }

    fun setGlobalChatBackgroundDim(dim: Float) {
        viewModelScope.launch {
            themePreferences.setChatBackgroundOverlayDim("GLOBAL", dim)
        }
    }

    fun resetGlobalChatBackground() {
        viewModelScope.launch {
            themePreferences.resetChatBackground("GLOBAL")
            _feedback.value = "Varsayılan arka plana sıfırlandı."
        }
    }

    fun togglePrivateAccount(isPrivate: Boolean) {
        viewModelScope.launch {
            settingsRepository.updatePrivacySyncOnProfile(privateAccount = isPrivate)
                .onSuccess { _feedback.value = if (isPrivate) "Hesap gizli yapıldı." else "Hesap herkese açık yapıldı." }
                .onFailure { _feedback.value = "Gizlilik güncellenemedi." }
        }
    }

    fun changeUsername(oldUsername: String, newUsername: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            authRepository.changeUsername(oldUsername, newUsername)
                .onSuccess {
                    _isBusy.value = false
                    _feedback.value = "Kullanıcı adı @$it olarak güncellendi."
                    onDone()
                }
                .onFailure {
                    _isBusy.value = false
                    _feedback.value = it.message ?: "Kullanıcı adı değiştirilemedi."
                }
        }
    }

    fun changePassword(currentPass: String, newPass: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            authRepository.changePassword(currentPass, newPass)
                .onSuccess {
                    _isBusy.value = false
                    _feedback.value = "Şifreniz başarıyla güncellendi."
                    onDone()
                }
                .onFailure {
                    _isBusy.value = false
                    _feedback.value = it.message ?: "Şifre değiştirilemedi."
                }
        }
    }

    fun requestEmailChange(currentPass: String, newEmail: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            authRepository.requestEmailChange(currentPass, newEmail)
                .onSuccess {
                    _isBusy.value = false
                    _feedback.value = "İmaChat doğrulama bağlantısı yeni e-posta adresinize gönderildi."
                    onDone()
                }
                .onFailure {
                    _isBusy.value = false
                    _feedback.value = it.message ?: "E-posta güncellenemedi."
                }
        }
    }

    fun sendEmailVerification() {
        viewModelScope.launch {
            _isBusy.value = true
            authRepository.sendEmailVerification()
                .onSuccess {
                    _isBusy.value = false
                    _feedback.value = "İmaChat doğrulama e-postası gönderildi."
                }
                .onFailure {
                    _isBusy.value = false
                    _feedback.value = it.message ?: "E-posta gönderilemedi."
                }
        }
    }

    fun freezeAccount() {
        viewModelScope.launch {
            _isBusy.value = true
            authRepository.closeAccount()
                .onFailure {
                    _isBusy.value = false
                    _feedback.value = it.message ?: "Hesap kapatılamadı."
                }
        }
    }

    fun reactivateClosedAccount(newUsername: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _feedback.value = null
            authRepository.reactivateClosedAccount(newUsername)
                .onSuccess {
                    _isBusy.value = false
                    _feedback.value = "Hesabınız @$it adıyla yeniden aktif edildi."
                }
                .onFailure {
                    _isBusy.value = false
                    _feedback.value = it.message ?: "Hesap yeniden aktif edilemedi."
                }
        }
    }

    fun deleteExpiredClosedAccount(
        currentPassword: String? = null,
        onCompleted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isDeletingAccount.value = true
            _isBusy.value = true
            authRepository.deleteExpiredClosedAccount(currentPassword)
                .onSuccess {
                    _isBusy.value = false
                    _isDeletingAccount.value = false
                    _needsDeleteReauth.value = false
                    onCompleted()
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _isDeletingAccount.value = false
                    if (err.message == "REAUTH_REQUIRED") {
                        _needsDeleteReauth.value = true
                        _feedback.value = "Güvenlik için lütfen şifrenizi girerek kalıcı silmeyi onaylayın."
                    } else {
                        _feedback.value = err.message ?: "Hesap kalıcı olarak silinemedi."
                    }
                }
        }
    }

    fun deleteAccount(currentPass: String, username: String) {
        viewModelScope.launch {
            _isDeletingAccount.value = true
            _isBusy.value = true
            authRepository.deleteAccountPermanently(currentPass, username)
                .onSuccess {
                    _isBusy.value = false
                    _isDeletingAccount.value = false
                }
                .onFailure {
                    _isBusy.value = false
                    _isDeletingAccount.value = false
                    _feedback.value = it.message ?: "Hesap silinemedi."
                }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOutSafely()
        }
    }

    fun markNotificationRead(id: String) {
        val cleanId = id.trim()
        if (cleanId.isEmpty()) return
        _optimisticallyReadIds.value = _optimisticallyReadIds.value + cleanId
        viewModelScope.launch {
            notificationsRepository.markRead(cleanId)
                .onFailure {
                    _optimisticallyReadIds.value = _optimisticallyReadIds.value - cleanId
                    _feedback.value = "Bildirim okundu olarak işaretlenemedi."
                }
        }
    }

    fun markAllNotificationsRead() {
        val snapshotItems = notifications.value
        val unreadIds = snapshotItems.filter { !it.read && it.id.isNotBlank() }.map { it.id }.toSet()
        if (unreadIds.isEmpty()) return
        _optimisticallyReadIds.value = _optimisticallyReadIds.value + unreadIds
        viewModelScope.launch {
            notificationsRepository.markAllRead(snapshotItems)
                .onFailure {
                    _optimisticallyReadIds.value = _optimisticallyReadIds.value - unreadIds
                    _feedback.value = "Bildirimler okundu olarak işaretlenemedi."
                }
        }
    }

    fun deleteNotification(id: String) {
        val cleanId = id.trim()
        if (cleanId.isEmpty()) return
        _optimisticallyDeletedIds.value = _optimisticallyDeletedIds.value + cleanId
        viewModelScope.launch {
            notificationsRepository.deleteNotification(cleanId)
                .onSuccess {
                    _feedback.value = "Bildirim silindi."
                }
                .onFailure {
                    _optimisticallyDeletedIds.value = _optimisticallyDeletedIds.value - cleanId
                    _feedback.value = unwrapFirestoreMessage(it, "Bildirim silinemedi.")
                }
        }
    }

    fun deleteNotifications(ids: Collection<String>) {
        val cleanIds = ids.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (cleanIds.isEmpty()) return
        _optimisticallyDeletedIds.value = _optimisticallyDeletedIds.value + cleanIds
        viewModelScope.launch {
            notificationsRepository.deleteNotifications(cleanIds)
                .onSuccess {
                    _feedback.value = if (cleanIds.size == 1) {
                        "Bildirim silindi."
                    } else {
                        "${cleanIds.size} bildirim silindi."
                    }
                }
                .onFailure {
                    _optimisticallyDeletedIds.value = _optimisticallyDeletedIds.value - cleanIds
                    _feedback.value = unwrapFirestoreMessage(it, "Bildirimler silinemedi.")
                }
        }
    }
}
