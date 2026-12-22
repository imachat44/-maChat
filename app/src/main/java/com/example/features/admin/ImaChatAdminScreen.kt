package com.example.features.admin

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.MaintenanceConfig
import com.example.core.model.PublicProfile
import com.example.core.model.UserAccount
import com.example.core.util.DateFormatUtils
import com.example.core.util.ImaChatNotificationHelper
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GradientIconBadge
import com.example.ui.components.ImeAwareBackHandler
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.isOfficialVerifiedUsername
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ImaChatAdminScreen(
    account: UserAccount?,
    currentAdminUid: String,
    directoryProfiles: List<PublicProfile>,
    adminViewModel: AdminControlViewModel,
    onBack: () -> Unit
) {
    ImeAwareBackHandler { onBack() }

    if (!isOfficialVerifiedUsername(account?.username)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                        }
                    },
                    title = { Text("@imachat Yönetim") }
                )
            }
        ) { innerPadding ->
            EmptyStateView(
                icon = Icons.Rounded.Lock,
                title = "Yetkisiz Erişim",
                subtitle = "Bu yönetim paneli yalnızca @imachat resmi hesabına özeldir.",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
        return
    }

    val context = LocalContext.current
    val maintenanceConfig by adminViewModel.maintenanceConfig.collectAsStateWithLifecycle()
    val errorModeConfig by adminViewModel.errorModeConfig.collectAsStateWithLifecycle()
    val broadcasts by adminViewModel.systemNotifications.collectAsStateWithLifecycle()
    val reports by adminViewModel.allReports.collectAsStateWithLifecycle()
    val moderations by adminViewModel.allModerations.collectAsStateWithLifecycle()
    val channels by adminViewModel.allChannels.collectAsStateWithLifecycle()
    val isBusy by adminViewModel.isBusy.collectAsStateWithLifecycle()
    var selectedAdminTab by rememberSaveable { mutableIntStateOf(0) }
    val openReportsCount = remember(reports) { reports.count { it.status == "OPEN" } }

    var maintenanceEnabled by remember(maintenanceConfig.enabled) {
        mutableStateOf(maintenanceConfig.enabled)
    }
    var maintenanceTitle by remember(maintenanceConfig.title) {
        mutableStateOf(maintenanceConfig.title)
    }
    var maintenanceMessage by remember(maintenanceConfig.message) {
        mutableStateOf(maintenanceConfig.message)
    }

    var notifTitle by rememberSaveable { mutableStateOf("") }
    var notifBody by rememberSaveable { mutableStateOf("") }
    var hasNotifPermission by remember {
        mutableStateOf(ImaChatNotificationHelper.hasNotificationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || ImaChatNotificationHelper.hasNotificationPermission(context)
    }

    val listState = rememberLazyListState()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GradientIconBadge(
                            icon = Icons.Rounded.AdminPanelSettings,
                            gradientColors = listOf(PrimaryBlue, PurpleAccent),
                            size = 34.dp,
                            iconSize = 19.dp,
                            cornerRadius = 10.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "@imachat Yönetim",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                VerifiedAccountBadge(username = account?.username, iconSize = 16.dp)
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedAdminTab) {
                Tab(
                    selected = selectedAdminTab == 0,
                    onClick = { selectedAdminTab = 0 },
                    text = { Text("Bakım & Bildirim", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("admin_tab_controls")
                )
                Tab(
                    selected = selectedAdminTab == 1,
                    onClick = { selectedAdminTab = 1 },
                    text = {
                        if (openReportsCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(containerColor = ErrorRed) {
                                        Text(openReportsCount.coerceAtMost(99).toString())
                                    }
                                }
                            ) {
                                Text("Şikayetler & Cezalar", fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Text("Şikayetler & Cezalar", fontWeight = FontWeight.SemiBold)
                        }
                    },
                    modifier = Modifier.testTag("admin_tab_moderation")
                )
            }

            if (selectedAdminTab == 1) {
                AdminReportsAndUsersTab(
                    reports = reports,
                    moderations = moderations,
                    channels = channels,
                    directoryProfiles = directoryProfiles,
                    currentAdminUid = currentAdminUid,
                    adminUsername = account?.username ?: "imachat",
                    isBusy = isBusy,
                    onSuspendUser = { targetUid, days, label, reason ->
                        adminViewModel.suspendUser(
                            targetUid = targetUid,
                            durationDays = days,
                            durationLabel = label,
                            reason = reason,
                            adminUsername = account?.username ?: "imachat"
                        )
                    },
                    onLiftSuspension = { targetUid ->
                        adminViewModel.liftUserSuspension(
                            targetUid = targetUid,
                            adminUsername = account?.username ?: "imachat"
                        )
                    },
                    onAcceptAppeal = { reportId, targetUid ->
                        adminViewModel.acceptAppealAndReopenUser(
                            reportId = reportId,
                            targetUid = targetUid,
                            adminUsername = account?.username ?: "imachat"
                        )
                    },
                    onDeleteUserAccount = { targetUid, targetUsername, reason ->
                        adminViewModel.deleteUserAccount(
                            targetUid = targetUid,
                            targetUsername = targetUsername,
                            reason = reason,
                            adminUsername = account?.username ?: "imachat"
                        )
                    },
                    onModerateChannel = { channelId, status, days, label, reason ->
                        adminViewModel.moderateChannel(
                            channelId = channelId,
                            status = status,
                            durationDays = days,
                            durationLabel = label,
                            reason = reason
                        )
                    },
                    onReopenChannel = { channelId ->
                        adminViewModel.reopenChannel(channelId)
                    },
                    onDeleteChannel = { channelId ->
                        adminViewModel.deleteChannel(channelId)
                    },
                    onResolveReport = { reportId ->
                        adminViewModel.resolveReport(reportId)
                    },
                    onDeleteReport = { reportId ->
                        adminViewModel.deleteReport(reportId)
                    }
                )
            } else {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .lazyListScrollbar(listState),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Card 1: Maintenance Mode Controller
            item(key = "maintenance_card") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (maintenanceEnabled) Color(0xFFF59E0B).copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                GradientIconBadge(
                                    icon = Icons.Rounded.Construction,
                                    gradientColors = if (maintenanceEnabled) {
                                        listOf(Color(0xFFF59E0B), ErrorRed)
                                    } else {
                                        listOf(PrimaryBlue, Turquoise)
                                    },
                                    size = 42.dp,
                                    iconSize = 22.dp,
                                    cornerRadius = 13.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Bakım Modu Kontrolü",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (maintenanceEnabled) {
                                            "Aktif • Kullanıcılar yalnızca giriş yapabilir"
                                        } else {
                                            "Kapalı • Uygulama normal kullanımda"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (maintenanceEnabled) Color(0xFFD97706) else Turquoise
                                    )
                                }
                            }
                            Switch(
                                checked = maintenanceEnabled,
                                onCheckedChange = { maintenanceEnabled = it },
                                modifier = Modifier.testTag("admin_maintenance_switch")
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = if (maintenanceEnabled) Color(0xFFD97706) else PrimaryBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Bakım modu açıkken diğer hesaplar uygulamayı kullanamaz; sadece giriş ekranı açık kalır. @imachat yönetimi kullanmaya devam eder.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = maintenanceTitle,
                            onValueChange = { if (it.length <= 100) maintenanceTitle = it },
                            label = { Text("Bakım Uyarısı Başlığı") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_maintenance_title_input")
                        )

                        OutlinedTextField(
                            value = maintenanceMessage,
                            onValueChange = { if (it.length <= 600) maintenanceMessage = it },
                            label = { Text("Bakım Açıklama Mesajı") },
                            minLines = 3,
                            maxLines = 5,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_maintenance_message_input")
                        )

                        Button(
                            onClick = {
                                adminViewModel.saveMaintenanceConfig(
                                    enabled = maintenanceEnabled,
                                    title = maintenanceTitle,
                                    message = maintenanceMessage,
                                    senderUsername = account?.username ?: "imachat"
                                )
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (maintenanceEnabled) Color(0xFFD97706) else PrimaryBlue
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_save_maintenance_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (maintenanceEnabled) "Bakım Modunu Yayınla" else "Bakım Ayarlarını Kaydet",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Card 1.5: 404 / HTTP Error Mode Switch (exclusive to @imachat)
            item(key = "error_mode_card") {
                val errorModeActive = errorModeConfig.enabled
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = if (errorModeActive) 1.5.dp else 1.dp,
                        color = if (errorModeActive) ErrorRed.copy(alpha = 0.75f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                GradientIconBadge(
                                    icon = Icons.Rounded.ErrorOutline,
                                    gradientColors = if (errorModeActive) {
                                        listOf(ErrorRed, Color(0xFFF97316))
                                    } else {
                                        listOf(PurpleAccent, PrimaryBlue)
                                    },
                                    size = 42.dp,
                                    iconSize = 22.dp,
                                    cornerRadius = 13.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "404 Hata Modu",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (errorModeActive) {
                                            "Aktif • Diğer kullanıcılarda 404 / sunucu hatası veriliyor"
                                        } else {
                                            "Kapalı • Tüm özellikler normal çalışıyor"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (errorModeActive) ErrorRed else Turquoise
                                    )
                                }
                            }
                            Switch(
                                checked = errorModeActive,
                                enabled = !isBusy,
                                onCheckedChange = { enabled ->
                                    adminViewModel.setErrorModeEnabled(
                                        enabled = enabled,
                                        senderUsername = account?.username ?: "imachat"
                                    )
                                },
                                modifier = Modifier.testTag("admin_error_mode_switch")
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = (if (errorModeActive) ErrorRed else MaterialTheme.colorScheme.surfaceVariant)
                                .copy(alpha = if (errorModeActive) 0.1f else 0.45f)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = if (errorModeActive) ErrorRed else PrimaryBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Bu özellik yalnızca @imachat hesabına özeldir. Açıldığında diğer kullanıcıların tüm ekranları 404, 500, 503 gibi hatalar verir. Kapatıldığında anında düzelir.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = {
                                adminViewModel.setErrorModeEnabled(
                                    enabled = !errorModeActive,
                                    senderUsername = account?.username ?: "imachat"
                                )
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (errorModeActive) Turquoise else ErrorRed
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_error_mode_toggle_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = if (errorModeActive) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (errorModeActive) "Hata Modunu Kapat (Düzeltsin)" else "Hata Modunu Aç (404 Ver)",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Card 2: Outside-App System Notification Sender
            item(key = "outside_notif_card") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GradientIconBadge(
                                icon = Icons.Rounded.NotificationsActive,
                                gradientColors = listOf(PurpleAccent, PrimaryBlue),
                                size = 42.dp,
                                iconSize = 22.dp,
                                cornerRadius = 13.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Uygulama Dışı Bildirim Gönder",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Yalnızca şu anda yüklü olan cihazlara tek seferlik sistem bildirimi gönderilir; yeni yüklenen cihazlarda görünmez",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ErrorRed.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Bu cihazda test bildirimlerini görmek için sistem izni gerekiyor.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ErrorRed,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = {
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    ) {
                                        Text("İzin Ver")
                                    }
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AssistChip(
                                onClick = {
                                    notifTitle = "Bakım Duyurusu"
                                    notifBody = "İmaChat kısa süreli bakım çalışmasına girecektir. Anlayışınız için teşekkürler."
                                },
                                label = { Text("Bakım Duyurusu") }
                            )
                            AssistChip(
                                onClick = {
                                    notifTitle = "Yeni Güncelleme"
                                    notifBody = "İmaChat yeni özelliklerle güncellendi! Hemen göz atın."
                                },
                                label = { Text("Yeni Güncelleme") }
                            )
                            AssistChip(
                                onClick = {
                                    notifTitle = "İmaChat Duyuru"
                                    notifBody = "Tüm kullanıcılarımıza iyi sohbetler dileriz!"
                                },
                                label = { Text("Genel Duyuru") }
                            )
                        }

                        OutlinedTextField(
                            value = notifTitle,
                            onValueChange = { if (it.length <= 100) notifTitle = it },
                            label = { Text("Bildirim Başlığı") },
                            placeholder = { Text("Örn: İmaChat Duyurusu") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_notif_title_input")
                        )

                        OutlinedTextField(
                            value = notifBody,
                            onValueChange = { if (it.length <= 500) notifBody = it },
                            label = { Text("Bildirim Mesajı") },
                            placeholder = { Text("Kullanıcılara cihaz bildiriminde görünecek mesaj...") },
                            minLines = 3,
                            maxLines = 5,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_notif_body_input")
                        )

                        Button(
                            onClick = {
                                adminViewModel.sendOutsideAppNotification(
                                    title = notifTitle,
                                    body = notifBody,
                                    senderUsername = account?.username ?: "imachat",
                                    onSuccess = {
                                        notifTitle = ""
                                        notifBody = ""
                                    }
                                )
                            },
                            enabled = !isBusy && notifTitle.isNotBlank() && notifBody.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_send_notif_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Bildirimi Gönder", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (broadcasts.isNotEmpty()) {
                item(key = "broadcasts_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = null,
                            tint = PrimaryBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Gönderilen Sistem Bildirimleri (${broadcasts.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                items(broadcasts, key = { it.id }) { item ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = DateFormatUtils.formatChatListTime(item.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { adminViewModel.deleteSystemNotification(item.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Sil",
                                    tint = ErrorRed
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
            }
        }
    }
}

@Composable
fun MaintenanceLockScreen(
    config: MaintenanceConfig,
    onSignOut: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFF59E0B), ErrorRed, PurpleAccent)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Construction,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(46.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PrimaryBlue.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "@imachat Resmi Duyurusu",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = PrimaryBlue
                        )
                        VerifiedAccountBadge(username = "imachat", iconSize = 15.dp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = config.title.ifBlank { "Uygulama Bakımda" },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = config.message.ifBlank {
                            "İmaChat şu anda bakım çalışması nedeniyle geçici olarak kullanıma kapalıdır. Lütfen daha sonra tekrar deneyin."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Bakım süresince uygulama özelliklerine erişim geçici olarak durdurulmuştur. Yalnızca giriş ekranına dönebilirsiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("maintenance_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Giriş Ekranına Dön (Çıkış Yap)", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
