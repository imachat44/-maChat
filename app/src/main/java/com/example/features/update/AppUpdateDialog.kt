package com.example.features.update

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.ui.components.GradientIconBadge
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import java.util.Locale

@Composable
fun AppUpdateDialog(
    state: AppUpdateUiState,
    onStartDownload: () -> Unit,
    onInstallNow: () -> Unit,
    onOpenInstallPermissionSettings: () -> Unit,
    onRetry: () -> Unit,
    onCancelDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    if (state is AppUpdateUiState.Idle) return

    val context = LocalContext.current
    val updateInfo = when (state) {
        is AppUpdateUiState.UpdateAvailable -> state.update
        is AppUpdateUiState.Downloading -> state.update
        is AppUpdateUiState.PermissionRequired -> state.update
        is AppUpdateUiState.ReadyToInstall -> state.update
        is AppUpdateUiState.Error -> state.update
        AppUpdateUiState.Checking,
        is AppUpdateUiState.UpToDate -> null
    }
    val isForced = updateInfo?.forceUpdate == true || state is AppUpdateUiState.Checking

    if (isForced) {
        BackHandler(enabled = true) { /* Forced update blocks back navigation */ }
    }

    Dialog(
        onDismissRequest = { if (!isForced) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isForced,
            dismissOnClickOutside = !isForced
        )
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(
                width = 1.dp,
                color = if (updateInfo?.forceUpdate == true) {
                    ErrorRed.copy(alpha = 0.4f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("app_update_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (state) {
                    AppUpdateUiState.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(30.dp),
                                color = PrimaryBlue,
                                strokeWidth = 3.dp
                            )
                            Column {
                                Text(
                                    text = "Güncellemeler Kontrol Ediliyor",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Mevcut sürüm: v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is AppUpdateUiState.UpToDate -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GradientIconBadge(
                                icon = Icons.Rounded.CheckCircle,
                                gradientColors = listOf(Turquoise, PrimaryBlue),
                                size = 46.dp,
                                iconSize = 24.dp,
                                cornerRadius = 14.dp
                            )
                            Column {
                                Text(
                                    text = "Uygulamanız Güncel",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "İmaChat v${state.currentVersionName} (${state.currentVersionCode}) en son sürümdür.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_up_to_date_ok_button")
                        ) {
                            Text("Tamam", fontWeight = FontWeight.Bold)
                        }
                    }

                    is AppUpdateUiState.UpdateAvailable -> {
                        UpdateHeader(
                            title = if (state.update.forceUpdate) "Zorunlu İmaChat Güncellemesi!" else "Yeni İmaChat Güncellemesi!",
                            subtitle = "v${state.currentVersionName} → v${state.update.versionName} (Kod ${state.update.versionCode})",
                            isForced = state.update.forceUpdate
                        )
                        Text(
                            text = "İmaChat'in yeni sürümü yayınlandı. Yeni özelliklerden yararlanmak ve uygulamanı güncel tutmak için şimdi güncelle.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (state.update.releaseNotes.isNotBlank()) {
                            ReleaseNotesCard(state.update.releaseNotes)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = Turquoise,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (AppUpdateManifestParser.canDirectDownloadApk(state.update)) {
                                    "HTTPS + SHA-256 güvenlik doğrulamalı kurulum"
                                } else {
                                    "Resmi HTTPS güncelleme bağlantısı"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (state.update.forceUpdate) {
                            Button(
                                onClick = onStartDownload,
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("update_download_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(19.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Şimdi Güncelle", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("update_later_button")
                                ) {
                                    Text("Daha Sonra", fontWeight = FontWeight.SemiBold)
                                }
                                Button(
                                    onClick = onStartDownload,
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("update_download_button")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Şimdi Güncelle", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    is AppUpdateUiState.Downloading -> {
                        UpdateHeader(
                            title = "Güncelleme İndiriliyor",
                            subtitle = "İmaChat v${state.update.versionName}",
                            isForced = state.update.forceUpdate
                        )
                        val progressFraction = state.progressPercent?.let { it / 100f }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (progressFraction != null) {
                                LinearProgressIndicator(
                                    progress = { progressFraction },
                                    color = PrimaryBlue,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .testTag("update_progress_bar")
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = PrimaryBlue,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .testTag("update_progress_bar")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = state.progressPercent?.let { "%$it" } ?: "İndiriliyor...",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue,
                                    modifier = Modifier.testTag("update_progress_percent_text")
                                )
                                Text(
                                    text = formatBytesProgress(state.downloadedBytes, state.totalBytes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "İndirme tamamlandığında SHA-256 doğrulaması yapılıp Android kurulum ekranı açılacaktır.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!state.update.forceUpdate) {
                            OutlinedButton(
                                onClick = onCancelDownload,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("update_cancel_download_button")
                            ) {
                                Text("İndirmeyi İptal Et")
                            }
                        }
                    }

                    is AppUpdateUiState.PermissionRequired -> {
                        UpdateHeader(
                            title = "Kurulum İzni Gerekli",
                            subtitle = "İmaChat v${state.update.versionName} indirildi ve doğrulandı",
                            isForced = state.update.forceUpdate
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = PrimaryBlue.copy(alpha = 0.09f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = PrimaryBlue
                                )
                                Text(
                                    text = "APK kurulumunu başlatabilmek için açılacak ayar ekranından \"Bu kaynaktan izin ver\" seçeneğini etkinleştirin. Geri döndüğünüzde kurulum otomatik başlayacaktır.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Button(
                            onClick = {
                                onOpenInstallPermissionSettings()
                                context.startActivity(ApkInstaller.createUnknownSourcesSettingsIntent(context))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_grant_install_permission_button")
                        ) {
                            Text("Kurulum İznini Aç", fontWeight = FontWeight.Bold)
                        }
                        if (!state.update.forceUpdate) {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("update_permission_later_button")
                            ) {
                                Text("Daha Sonra")
                            }
                        }
                    }

                    is AppUpdateUiState.ReadyToInstall -> {
                        UpdateHeader(
                            title = "Kuruluma Hazır",
                            subtitle = "İmaChat v${state.update.versionName} SHA-256 doğrulamasından geçti",
                            isForced = state.update.forceUpdate
                        )
                        Button(
                            onClick = onInstallNow,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_install_now_button")
                        ) {
                            Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(19.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Kurulum Ekranını Aç", fontWeight = FontWeight.Bold)
                        }
                        if (!state.update.forceUpdate) {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("update_ready_close_button")
                            ) {
                                Text("Daha Sonra")
                            }
                        }
                    }

                    is AppUpdateUiState.Error -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ErrorRed.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = ErrorRed,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Güncelleme Başarısız",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ErrorRed
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_retry_button")
                        ) {
                            Text("Tekrar Dene", fontWeight = FontWeight.Bold)
                        }
                        if (!isForced) {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("update_error_close_button")
                            ) {
                                Text("Kapat")
                            }
                        }
                    }

                    AppUpdateUiState.Idle -> Unit
                }
            }
        }
    }
}

@Composable
private fun UpdateHeader(
    title: String,
    subtitle: String,
    isForced: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GradientIconBadge(
            icon = Icons.Rounded.SystemUpdate,
            gradientColors = if (isForced) {
                listOf(ErrorRed, PurpleAccent)
            } else {
                listOf(PrimaryBlue, Turquoise)
            },
            size = 48.dp,
            iconSize = 25.dp,
            cornerRadius = 15.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                PrimaryBlue.copy(alpha = 0.14f),
                                Turquoise.copy(alpha = 0.14f)
                            )
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = PrimaryBlue,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ReleaseNotesCard(releaseNotes: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 180.dp)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Sürüm Yenilikleri",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = PrimaryBlue
            )
            Text(
                text = releaseNotes.ifBlank { "Performans iyileştirmeleri ve hata düzeltmeleri içerir." },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun formatBytesProgress(downloaded: Long, total: Long): String {
    fun mb(bytes: Long): String = String.format(Locale.US, "%.1f MB", bytes.toDouble() / (1024.0 * 1024.0))
    return if (total > 0L) "${mb(downloaded)} / ${mb(total)}" else mb(downloaded)
}
