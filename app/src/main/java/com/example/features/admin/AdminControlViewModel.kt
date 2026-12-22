package com.example.features.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.Channel
import com.example.core.model.ErrorModeConfig
import com.example.core.model.MaintenanceConfig
import com.example.core.model.ReportEntry
import com.example.core.model.SystemNotificationBroadcast
import com.example.core.model.UserModerationRecord
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AdminControlViewModel(
    private val repository: AdminControlRepository,
    currentUserId: String
) : ViewModel() {

    private val isAdminMode = MutableStateFlow(false)

    val maintenanceConfig: StateFlow<MaintenanceConfig> = repository.observeMaintenanceConfig()
        .catch { emit(MaintenanceConfig(enabled = false)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MaintenanceConfig())

    val errorModeConfig: StateFlow<ErrorModeConfig> = repository.observeErrorModeConfig()
        .catch { emit(ErrorModeConfig(enabled = false)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ErrorModeConfig())

    val systemNotifications: StateFlow<List<SystemNotificationBroadcast>> = repository.observeSystemNotifications()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myModeration: StateFlow<UserModerationRecord?> = repository.observeMyModeration(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val myReports: StateFlow<List<ReportEntry>> = repository.observeMyReports(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allReports: StateFlow<List<ReportEntry>> = isAdminMode
        .flatMapLatest { enabled ->
            if (enabled) repository.observeAllReports() else flowOf(emptyList())
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allModerations: StateFlow<Map<String, UserModerationRecord>> = isAdminMode
        .flatMapLatest { enabled ->
            if (enabled) repository.observeAllModerations() else flowOf(emptyMap())
        }
        .catch { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val allChannels: StateFlow<List<Channel>> = isAdminMode
        .flatMapLatest { enabled ->
            if (enabled) repository.observeAllChannelsForAdmin() else flowOf(emptyList())
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    fun setAdminMode(enabled: Boolean) {
        if (isAdminMode.value != enabled) {
            isAdminMode.value = enabled
        }
    }

    fun saveMaintenanceConfig(
        enabled: Boolean,
        title: String,
        message: String,
        senderUsername: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateMaintenanceConfig(enabled, title, message, senderUsername)
            _isBusy.value = false
            result.onSuccess {
                _feedback.value = if (enabled) {
                    "Bakım modu etkinleştirildi. Diğer kullanıcılar yalnızca giriş ekranını görebilir."
                } else {
                    "Bakım modu kapatıldı. Uygulama tüm kullanıcılara açıldı."
                }
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Bakım ayarları kaydedilemedi"
            }
        }
    }

    fun setErrorModeEnabled(enabled: Boolean, senderUsername: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateErrorModeConfig(
                enabled = enabled,
                senderUsername = senderUsername
            )
            _isBusy.value = false
            result.onSuccess {
                _feedback.value = if (enabled) {
                    "Hata modu açıldı. Diğer kullanıcılarda tüm özellikler 404 ve sunucu hatası veriyor."
                } else {
                    "Hata modu kapatıldı. Uygulama özellikleri normale döndü."
                }
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Hata modu güncellenemedi"
            }
        }
    }

    fun sendOutsideAppNotification(
        title: String,
        body: String,
        senderUsername: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.sendSystemNotification(title, body, senderUsername)
            _isBusy.value = false
            result.onSuccess {
                _feedback.value = "Uygulama dışı bildirim gönderildi"
                onSuccess()
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Bildirim gönderilemedi"
            }
        }
    }

    fun deleteSystemNotification(notificationId: String) {
        viewModelScope.launch {
            repository.deleteSystemNotification(notificationId)
                .onSuccess { _feedback.value = "Bildirim kaydı silindi" }
                .onFailure { _feedback.value = it.localizedMessage ?: "Bildirim silinemedi" }
        }
    }

    fun submitModerationAppeal(
        reason: String,
        details: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.submitModerationAppeal(reason, details)
            _isBusy.value = false
            result.onSuccess {
                val msg = "Geri bildiriminiz @imachat ekibine iletildi"
                _feedback.value = msg
                onResult(true, msg)
            }.onFailure {
                val msg = it.localizedMessage ?: "Geri bildirim gönderilemedi"
                _feedback.value = msg
                onResult(false, msg)
            }
        }
    }

    fun suspendUser(
        targetUid: String,
        durationDays: Int,
        durationLabel: String,
        reason: String,
        adminUsername: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.suspendUser(targetUid, durationDays, durationLabel, reason, adminUsername)
            _isBusy.value = false
            result.onSuccess {
                _feedback.value = "Kullanıcıya $durationLabel erişim engeli uygulandı"
                onSuccess()
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Erişim engeli uygulanamadı"
            }
        }
    }

    fun liftUserSuspension(
        targetUid: String,
        adminUsername: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.liftUserSuspension(targetUid, adminUsername)
            _isBusy.value = false
            result.onSuccess {
                _feedback.value = "Hesap yeniden açıldı ve erişim engeli kaldırıldı"
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Erişim engeli kaldırılamadı"
            }
        }
    }

    fun acceptAppealAndReopenUser(
        reportId: String,
        targetUid: String,
        adminUsername: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.acceptAppealAndReopenUser(reportId, targetUid, adminUsername)
            _isBusy.value = false
            result.onSuccess {
                _feedback.value = "İtiraz kabul edildi ve hesap yeniden açıldı"
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Hesap açılamadı"
            }
        }
    }

    fun deleteUserAccount(
        targetUid: String,
        targetUsername: String?,
        reason: String,
        adminUsername: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteUserAccountByAdmin(targetUid, targetUsername, reason, adminUsername)
            _isBusy.value = false
            result.onSuccess {
                _feedback.value = "Kullanıcı hesabı kapatıldı"
                onSuccess()
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Hesap silinemedi"
            }
        }
    }

    fun moderateChannel(
        channelId: String,
        status: String,
        durationDays: Int,
        durationLabel: String,
        reason: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.moderateChannel(channelId, status, durationDays, durationLabel, reason)
            _isBusy.value = false
            result.onSuccess {
                _feedback.value = if (status == "CLOSED") {
                    "Kanal @imachat tarafından kapatıldı"
                } else {
                    "Kanala $durationLabel erişim engeli uygulandı"
                }
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Kanal moderasyonu uygulanamadı"
            }
        }
    }

    fun reopenChannel(channelId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.reopenChannel(channelId)
            _isBusy.value = false
            result.onSuccess {
                _feedback.value = "Kanal erişimi yeniden açıldı"
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Kanal yeniden açılamadı"
            }
        }
    }

    fun deleteChannel(channelId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteChannelByAdmin(channelId)
            _isBusy.value = false
            result.onSuccess {
                _feedback.value = "Kanal kalıcı olarak silindi"
                onDeleted()
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Kanal silinemedi"
            }
        }
    }

    fun resolveReport(reportId: String, resolutionNote: String = "") {
        viewModelScope.launch {
            repository.markReportResolved(reportId, resolutionNote)
                .onSuccess { _feedback.value = "Kayıt incelendi olarak işaretlendi" }
                .onFailure { _feedback.value = it.localizedMessage ?: "Kayıt güncellenemedi" }
        }
    }

    fun deleteReport(reportId: String) {
        viewModelScope.launch {
            repository.deleteReport(reportId)
                .onSuccess { _feedback.value = "Şikayet/talep kaydı silindi" }
                .onFailure { _feedback.value = it.localizedMessage ?: "Kayıt silinemedi" }
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }
}

