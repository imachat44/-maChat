package com.example.features.update

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.core.util.ImaChatNotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data class UpToDate(
        val currentVersionName: String,
        val currentVersionCode: Int
    ) : AppUpdateUiState

    data class UpdateAvailable(
        val update: AppUpdateInfo,
        val currentVersionName: String,
        val currentVersionCode: Int
    ) : AppUpdateUiState

    data class Downloading(
        val update: AppUpdateInfo,
        val progressPercent: Int?,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateUiState

    data class PermissionRequired(
        val update: AppUpdateInfo,
        val apkFile: File
    ) : AppUpdateUiState

    data class ReadyToInstall(
        val update: AppUpdateInfo,
        val apkFile: File
    ) : AppUpdateUiState

    data class Error(
        val update: AppUpdateInfo?,
        val message: String,
        val isCheckError: Boolean
    ) : AppUpdateUiState
}

class AppUpdateViewModel(
    private val repository: AppUpdateRepository = AppUpdateRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private var hasAutoCheckedThisSession = false
    private var hasAutoCheckedAfterAuth = false
    private var snoozedVersionCode: Int? = null
    private var notifiedVersionCode: Int? = null
    private var downloadJob: Job? = null
    private var realtimeUpdateJob: Job? = null
    private var observedUid: String? = null
    private var firestoreUpdateActive = false

    fun startRealtimeUpdateObserver(context: Context, uid: String) {
        if (uid.isBlank()) return
        if (observedUid == uid && realtimeUpdateJob?.isActive == true) return
        realtimeUpdateJob?.cancel()
        observedUid = uid
        val appContext = context.applicationContext
        realtimeUpdateJob = viewModelScope.launch {
            repository.observeFirestoreUpdate().collect { remote ->
                if (remote != null &&
                    AppUpdateManifestParser.isActionableUpdate(remote, BuildConfig.VERSION_CODE)
                ) {
                    firestoreUpdateActive = true
                    applyAvailableUpdate(
                        update = remote,
                        context = appContext,
                        manual = false
                    )
                } else if (firestoreUpdateActive &&
                    _uiState.value !is AppUpdateUiState.Downloading &&
                    _uiState.value !is AppUpdateUiState.PermissionRequired &&
                    _uiState.value !is AppUpdateUiState.ReadyToInstall
                ) {
                    firestoreUpdateActive = false
                    _availableUpdate.value = null
                    if (_uiState.value is AppUpdateUiState.UpdateAvailable) {
                        _uiState.value = AppUpdateUiState.Idle
                    }
                }
            }
        }
    }

    fun stopRealtimeUpdateObserver() {
        realtimeUpdateJob?.cancel()
        realtimeUpdateJob = null
        observedUid = null
        firestoreUpdateActive = false
    }

    private fun applyAvailableUpdate(
        update: AppUpdateInfo,
        context: Context?,
        manual: Boolean
    ) {
        _availableUpdate.value = update
        if (context != null && notifiedVersionCode != update.versionCode) {
            notifiedVersionCode = update.versionCode
            ImaChatNotificationHelper.showAppUpdateNotification(
                context = context.applicationContext,
                versionName = update.versionName,
                releaseNotes = update.releaseNotes
            )
        }
        val currentState = _uiState.value
        val isBusyInstalling = currentState is AppUpdateUiState.Downloading ||
            currentState is AppUpdateUiState.PermissionRequired ||
            currentState is AppUpdateUiState.ReadyToInstall
        if (!isBusyInstalling && (manual || update.forceUpdate || snoozedVersionCode != update.versionCode)) {
            _uiState.value = AppUpdateUiState.UpdateAvailable(
                update = update,
                currentVersionName = BuildConfig.VERSION_NAME,
                currentVersionCode = BuildConfig.VERSION_CODE
            )
        }
    }

    fun checkForUpdatesAfterAuth(context: Context? = null) {
        if (hasAutoCheckedAfterAuth) return
        if (_availableUpdate.value != null) {
            hasAutoCheckedAfterAuth = true
            return
        }
        val currentState = _uiState.value
        if (currentState !is AppUpdateUiState.Idle) return
        hasAutoCheckedAfterAuth = true
        checkForUpdates(context = context, manual = false, forceAutoCheck = true)
    }

    fun checkForUpdates(
        context: Context? = null,
        manual: Boolean = false,
        forceAutoCheck: Boolean = false
    ) {
        if (!manual && !forceAutoCheck && hasAutoCheckedThisSession) return
        if (!manual) {
            hasAutoCheckedThisSession = true
        }
        val currentState = _uiState.value
        if (currentState is AppUpdateUiState.Downloading || currentState is AppUpdateUiState.Checking) {
            return
        }
        if (manual) {
            _uiState.value = AppUpdateUiState.Checking
        }

        viewModelScope.launch {
            val result = repository.checkForUpdate(BuildConfig.VERSION_CODE)
            result.onSuccess { checkResult ->
                when (checkResult) {
                    is AppUpdateCheckResult.UpToDate -> {
                        _availableUpdate.value = null
                        _uiState.value = if (manual) {
                            AppUpdateUiState.UpToDate(
                                currentVersionName = BuildConfig.VERSION_NAME,
                                currentVersionCode = BuildConfig.VERSION_CODE
                            )
                        } else {
                            AppUpdateUiState.Idle
                        }
                    }

                    is AppUpdateCheckResult.UpdateAvailable -> {
                        applyAvailableUpdate(
                            update = checkResult.update,
                            context = context,
                            manual = manual
                        )
                    }
                }
            }.onFailure { err ->
                if (manual) {
                    _uiState.value = AppUpdateUiState.Error(
                        update = _availableUpdate.value,
                        message = friendlyErrorMessage(err),
                        isCheckError = true
                    )
                } else {
                    // Silent fail on startup when offline or before first manifest is hosted.
                    if (_uiState.value is AppUpdateUiState.Checking) {
                        _uiState.value = AppUpdateUiState.Idle
                    }
                }
            }
        }
    }

    fun startDownload(context: Context, explicitUpdate: AppUpdateInfo? = null) {
        val update = explicitUpdate
            ?: when (val s = _uiState.value) {
                is AppUpdateUiState.UpdateAvailable -> s.update
                is AppUpdateUiState.Error -> s.update
                else -> _availableUpdate.value
            }
            ?: return

        if (!AppUpdateManifestParser.canDirectDownloadApk(update) &&
            AppUpdateManifestParser.isHttpsUrl(update.downloadPageUrl)
        ) {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, update.downloadPageUrl.toUri()).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                if (!update.forceUpdate) {
                    snoozedVersionCode = update.versionCode
                    _uiState.value = AppUpdateUiState.Idle
                }
            }.onFailure { err ->
                _uiState.value = AppUpdateUiState.Error(
                    update = update,
                    message = err.localizedMessage ?: "Güncelleme bağlantısı açılamadı.",
                    isCheckError = false
                )
            }
            return
        }

        downloadJob?.cancel()
        val appContext = context.applicationContext
        _uiState.value = AppUpdateUiState.Downloading(
            update = update,
            progressPercent = 0,
            downloadedBytes = 0L,
            totalBytes = -1L
        )

        downloadJob = viewModelScope.launch {
            try {
                repository.downloadApkWithProgress(appContext, update).collect { event ->
                    when (event) {
                        is ApkDownloadProgress.Progress -> {
                            _uiState.value = AppUpdateUiState.Downloading(
                                update = update,
                                progressPercent = event.progressPercent,
                                downloadedBytes = event.downloadedBytes,
                                totalBytes = event.totalBytes
                            )
                        }

                        is ApkDownloadProgress.Completed -> {
                            handleDownloadedApk(appContext, update, event.apkFile)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = AppUpdateUiState.Error(
                    update = update,
                    message = friendlyErrorMessage(e),
                    isCheckError = false
                )
            }
        }
    }

    private fun handleDownloadedApk(
        context: Context,
        update: AppUpdateInfo,
        apkFile: File
    ) {
        if (ApkInstaller.canInstallPackages(context)) {
            _uiState.value = AppUpdateUiState.ReadyToInstall(update, apkFile)
            val installRes = ApkInstaller.launchApkInstall(context, apkFile)
            installRes.onFailure { err ->
                _uiState.value = AppUpdateUiState.Error(
                    update = update,
                    message = err.localizedMessage ?: "Kurulum ekranı açılamadı.",
                    isCheckError = false
                )
            }
        } else {
            _uiState.value = AppUpdateUiState.PermissionRequired(update, apkFile)
        }
    }

    fun installApk(context: Context) {
        val appContext = context.applicationContext
        when (val state = _uiState.value) {
            is AppUpdateUiState.ReadyToInstall -> {
                handleDownloadedApk(appContext, state.update, state.apkFile)
            }
            is AppUpdateUiState.PermissionRequired -> {
                handleDownloadedApk(appContext, state.update, state.apkFile)
            }
            else -> Unit
        }
    }

    fun onResumeFromSettings(context: Context) {
        val state = _uiState.value as? AppUpdateUiState.PermissionRequired ?: return
        val appContext = context.applicationContext
        if (ApkInstaller.canInstallPackages(appContext)) {
            handleDownloadedApk(appContext, state.update, state.apkFile)
        }
    }

    fun retry(context: Context) {
        val state = _uiState.value as? AppUpdateUiState.Error ?: return
        if (state.isCheckError || state.update == null) {
            checkForUpdates(context = context, manual = true)
        } else {
            startDownload(context = context, explicitUpdate = state.update)
        }
    }

    fun cancelDownload() {
        val state = _uiState.value as? AppUpdateUiState.Downloading ?: return
        if (state.update.forceUpdate) return
        downloadJob?.cancel()
        downloadJob = null
        snoozedVersionCode = state.update.versionCode
        _uiState.value = AppUpdateUiState.Idle
    }

    fun dismissOptionalUpdate() {
        when (val state = _uiState.value) {
            is AppUpdateUiState.UpdateAvailable -> {
                if (state.update.forceUpdate) return
                snoozedVersionCode = state.update.versionCode
                _uiState.value = AppUpdateUiState.Idle
            }
            is AppUpdateUiState.PermissionRequired -> {
                if (state.update.forceUpdate) return
                snoozedVersionCode = state.update.versionCode
                _uiState.value = AppUpdateUiState.Idle
            }
            is AppUpdateUiState.ReadyToInstall -> {
                if (state.update.forceUpdate) return
                snoozedVersionCode = state.update.versionCode
                _uiState.value = AppUpdateUiState.Idle
            }
            is AppUpdateUiState.Error -> {
                if (state.update?.forceUpdate == true) return
                _uiState.value = AppUpdateUiState.Idle
            }
            is AppUpdateUiState.UpToDate -> {
                _uiState.value = AppUpdateUiState.Idle
            }
            AppUpdateUiState.Checking,
            is AppUpdateUiState.Downloading,
            AppUpdateUiState.Idle -> Unit
        }
    }

    private fun friendlyErrorMessage(err: Throwable): String {
        val raw = err.localizedMessage.orEmpty()
        return when {
            err is SecurityException -> raw.ifBlank { "APK güvenlik doğrulaması başarısız oldu." }
            raw.contains("Unable to resolve host", ignoreCase = true) ||
                raw.contains("Failed to connect", ignoreCase = true) ||
                raw.contains("timeout", ignoreCase = true) ->
                "İnternet bağlantısı kurulamadı. Bağlantınızı kontrol edip tekrar deneyin."
            raw.isNotBlank() -> raw
            else -> "Güncelleme işlemi sırasında bir hata oluştu."
        }
    }
}
