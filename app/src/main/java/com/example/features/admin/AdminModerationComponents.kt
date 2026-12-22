package com.example.features.admin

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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.core.model.Channel
import com.example.core.model.PublicProfile
import com.example.core.model.ReportEntry
import com.example.core.model.UserModerationRecord
import com.example.core.util.DateFormatUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.imeAwareDialogProperties
import com.example.ui.components.isOfficialVerifiedUsername
import com.example.ui.components.lazyListScrollbar
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SuspensionDurationOption(
    val days: Int,
    val label: String
)

val ADMIN_SUSPENSION_DURATIONS = listOf(
    SuspensionDurationOption(1, "1 Gün"),
    SuspensionDurationOption(3, "3 Gün"),
    SuspensionDurationOption(7, "7 Gün"),
    SuspensionDurationOption(30, "1 Ay"),
    SuspensionDurationOption(-1, "Sınırsız")
)

private enum class AdminModerationFilter(val label: String) {
    ALL("Tümü"),
    COMPLAINTS("Şikayetler"),
    APPEALS("İtirazlar"),
    REQUESTS("Talepler"),
    CHANNELS("Kanallar"),
    MODERATED("Engelli / Silinen"),
    USERS("Tüm Kullanıcılar")
}

private data class ModerationDialogTarget(
    val uid: String,
    val displayName: String,
    val username: String?,
    val isDeleteMode: Boolean
)

private data class ChannelModerationDialogTarget(
    val channel: Channel,
    val isCloseMode: Boolean
)

fun isUserModerationActive(
    record: UserModerationRecord?,
    nowMs: Long = System.currentTimeMillis()
): Boolean {
    if (record == null) return false
    return when (record.status) {
        "DELETED" -> true
        "SUSPENDED" -> {
            record.durationLabel == "Sınırsız" ||
                (record.suspendedUntil?.toDate()?.time ?: 0L) > nowMs
        }
        else -> false
    }
}

private val senderUidRegex = Regex("Gönderen UID:\\s*([a-zA-Z0-9_\\-]+)")

private fun resolveTargetUidForReport(report: ReportEntry): String? {
    if (report.targetType == "APPEAL") return report.targetId.ifBlank { report.reporterUid }
    if (report.targetType == "FEEDBACK" || report.targetId == "app_support") return null
    if (report.targetType == "USER" && report.targetId.isNotBlank()) return report.targetId
    val match = senderUidRegex.find(report.details)
    return match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
}

private fun isComplaintEntry(report: ReportEntry): Boolean {
    return report.targetType !in listOf("FEEDBACK", "APPEAL") && report.targetId != "app_support"
}

private fun formatRemainingDuration(untilMs: Long, nowMs: Long): String {
    val diffMs = (untilMs - nowMs).coerceAtLeast(0L)
    val totalMinutes = diffMs / 60_000L
    val days = totalMinutes / (60L * 24L)
    val hours = (totalMinutes % (60L * 24L)) / 60L
    val minutes = totalMinutes % 60L
    return buildString {
        if (days > 0) append("$days gün ")
        if (hours > 0 || days > 0) append("$hours saat ")
        append("$minutes dakika")
    }.trim()
}

private fun formatUntilDateTime(untilMs: Long): String {
    return SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.forLanguageTag("tr-TR")).format(Date(untilMs))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminReportsAndUsersTab(
    reports: List<ReportEntry>,
    moderations: Map<String, UserModerationRecord>,
    channels: List<Channel>,
    directoryProfiles: List<PublicProfile>,
    currentAdminUid: String,
    adminUsername: String,
    isBusy: Boolean,
    onSuspendUser: (targetUid: String, days: Int, label: String, reason: String) -> Unit,
    onLiftSuspension: (targetUid: String) -> Unit,
    onAcceptAppeal: (reportId: String, targetUid: String) -> Unit,
    onDeleteUserAccount: (targetUid: String, targetUsername: String?, reason: String) -> Unit,
    onModerateChannel: (channelId: String, status: String, days: Int, label: String, reason: String) -> Unit,
    onReopenChannel: (channelId: String) -> Unit,
    onDeleteChannel: (channelId: String) -> Unit,
    onResolveReport: (reportId: String) -> Unit,
    onDeleteReport: (reportId: String) -> Unit
) {
    var selectedFilter by rememberSaveable { mutableStateOf(AdminModerationFilter.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var pendingModerationTarget by remember { mutableStateOf<ModerationDialogTarget?>(null) }
    var pendingChannelTarget by remember { mutableStateOf<ChannelModerationDialogTarget?>(null) }
    var pendingDeleteChannel by remember { mutableStateOf<Channel?>(null) }

    val profileByUid = remember(directoryProfiles) {
        directoryProfiles.associateBy { it.uid }
    }
    val nowMs = System.currentTimeMillis()
    val query = searchQuery.trim().lowercase(Locale.ROOT)

    val filteredReports = remember(reports, selectedFilter, query, profileByUid) {
        reports.filter { report ->
            val typeOk = when (selectedFilter) {
                AdminModerationFilter.ALL -> true
                AdminModerationFilter.COMPLAINTS -> isComplaintEntry(report)
                AdminModerationFilter.APPEALS -> report.targetType == "APPEAL"
                AdminModerationFilter.REQUESTS -> report.targetType == "FEEDBACK" || report.targetId == "app_support"
                AdminModerationFilter.CHANNELS,
                AdminModerationFilter.MODERATED,
                AdminModerationFilter.USERS -> false
            }
            if (!typeOk) return@filter false
            if (query.isBlank()) return@filter true

            val reporter = profileByUid[report.reporterUid]
            val targetUid = resolveTargetUidForReport(report)
            val target = targetUid?.let { profileByUid[it] }
            report.reason.lowercase(Locale.ROOT).contains(query) ||
                report.details.lowercase(Locale.ROOT).contains(query) ||
                (reporter?.username?.lowercase(Locale.ROOT)?.contains(query) == true) ||
                (reporter?.displayName?.lowercase(Locale.ROOT)?.contains(query) == true) ||
                (target?.username?.lowercase(Locale.ROOT)?.contains(query) == true) ||
                (target?.displayName?.lowercase(Locale.ROOT)?.contains(query) == true) ||
                report.targetId.lowercase(Locale.ROOT).contains(query)
        }
    }

    val filteredChannels = remember(channels, profileByUid, query) {
        channels.filter { ch ->
            if (query.isBlank()) true
            else {
                val owner = profileByUid[ch.ownerUid]
                ch.name.lowercase(Locale.ROOT).contains(query) ||
                    ch.description.lowercase(Locale.ROOT).contains(query) ||
                    (owner?.username?.lowercase(Locale.ROOT)?.contains(query) == true)
            }
        }
    }

    val moderatedEntries = remember(moderations, profileByUid, query, nowMs) {
        moderations.values
            .filter { isUserModerationActive(it, nowMs) }
            .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            .filter { mod ->
                if (query.isBlank()) return@filter true
                val prof = profileByUid[mod.uid]
                mod.uid.lowercase(Locale.ROOT).contains(query) ||
                    mod.reason.lowercase(Locale.ROOT).contains(query) ||
                    (prof?.username?.lowercase(Locale.ROOT)?.contains(query) == true) ||
                    (prof?.displayName?.lowercase(Locale.ROOT)?.contains(query) == true)
            }
    }

    val userListEntries = remember(directoryProfiles, currentAdminUid, query) {
        directoryProfiles
            .filter { it.uid != currentAdminUid && !isOfficialVerifiedUsername(it.username) }
            .filter { prof ->
                if (query.isBlank()) true
                else prof.username.lowercase(Locale.ROOT).contains(query) ||
                    prof.displayName.lowercase(Locale.ROOT).contains(query)
            }
            .sortedBy { it.usernameLower.ifBlank { it.username.lowercase(Locale.ROOT) } }
    }

    val listState = rememberLazyListState()

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Kullanıcı, kanal, şikayet veya itiraz ara...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_moderation_search")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdminModerationFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        AdminModerationFilter.ALL -> reports.size
                        AdminModerationFilter.COMPLAINTS -> reports.count { isComplaintEntry(it) }
                        AdminModerationFilter.APPEALS -> reports.count { it.targetType == "APPEAL" }
                        AdminModerationFilter.REQUESTS -> reports.count { it.targetType == "FEEDBACK" || it.targetId == "app_support" }
                        AdminModerationFilter.CHANNELS -> channels.size
                        AdminModerationFilter.MODERATED -> moderations.values.count { isUserModerationActive(it, nowMs) }
                        AdminModerationFilter.USERS -> directoryProfiles.count {
                            it.uid != currentAdminUid && !isOfficialVerifiedUsername(it.username)
                        }
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text("${filter.label} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlue.copy(alpha = 0.16f),
                            selectedLabelColor = PrimaryBlue
                        ),
                        modifier = Modifier.testTag("admin_filter_${filter.name.lowercase(Locale.ROOT)}")
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .lazyListScrollbar(listState),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedFilter) {
                AdminModerationFilter.ALL,
                AdminModerationFilter.COMPLAINTS,
                AdminModerationFilter.APPEALS,
                AdminModerationFilter.REQUESTS -> {
                    if (filteredReports.isEmpty()) {
                        item(key = "empty_reports") {
                            EmptyStateView(
                                icon = when (selectedFilter) {
                                    AdminModerationFilter.REQUESTS -> Icons.Rounded.SupportAgent
                                    AdminModerationFilter.APPEALS -> Icons.Rounded.Feedback
                                    else -> Icons.Rounded.Flag
                                },
                                title = "Kayıt Bulunamadı",
                                subtitle = "Henüz bu kategoride bir kayıt bulunmuyor.",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp)
                            )
                        }
                    } else {
                        items(filteredReports, key = { it.id }) { report ->
                            val reporter = profileByUid[report.reporterUid]
                            val targetUid = resolveTargetUidForReport(report)
                            val targetProfile = targetUid?.let { profileByUid[it] }
                            val targetModeration = targetUid?.let { moderations[it] }
                            ReportModerationCard(
                                report = report,
                                reporterProfile = reporter,
                                targetUid = targetUid,
                                targetProfile = targetProfile,
                                targetModeration = targetModeration,
                                currentAdminUid = currentAdminUid,
                                isBusy = isBusy,
                                onSuspendClick = { uid, displayName, username ->
                                    pendingModerationTarget = ModerationDialogTarget(
                                        uid = uid,
                                        displayName = displayName,
                                        username = username,
                                        isDeleteMode = false
                                    )
                                },
                                onLiftSuspension = { uid -> onLiftSuspension(uid) },
                                onAcceptAppeal = {
                                    if (targetUid != null) {
                                        onAcceptAppeal(report.id, targetUid)
                                    }
                                },
                                onDeleteUserClick = { uid, displayName, username ->
                                    pendingModerationTarget = ModerationDialogTarget(
                                        uid = uid,
                                        displayName = displayName,
                                        username = username,
                                        isDeleteMode = true
                                    )
                                },
                                onResolveReport = { onResolveReport(report.id) },
                                onDeleteReport = { onDeleteReport(report.id) }
                            )
                        }
                    }
                }

                AdminModerationFilter.CHANNELS -> {
                    if (filteredChannels.isEmpty()) {
                        item(key = "empty_channels") {
                            EmptyStateView(
                                icon = Icons.Rounded.Campaign,
                                title = "Kanal Bulunamadı",
                                subtitle = "Henüz arama kriterine uygun bir kanal bulunmuyor.",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp)
                            )
                        }
                    } else {
                        items(filteredChannels, key = { it.id }) { channel ->
                            AdminChannelModerationCard(
                                channel = channel,
                                ownerProfile = profileByUid[channel.ownerUid],
                                isBusy = isBusy,
                                onSuspendClick = {
                                    pendingChannelTarget = ChannelModerationDialogTarget(
                                        channel = channel,
                                        isCloseMode = false
                                    )
                                },
                                onCloseChannelClick = {
                                    pendingChannelTarget = ChannelModerationDialogTarget(
                                        channel = channel,
                                        isCloseMode = true
                                    )
                                },
                                onReopenChannelClick = { onReopenChannel(channel.id) },
                                onDeleteChannelClick = { pendingDeleteChannel = channel }
                            )
                        }
                    }
                }

                AdminModerationFilter.MODERATED -> {
                    if (moderatedEntries.isEmpty()) {
                        item(key = "empty_moderated") {
                            EmptyStateView(
                                icon = Icons.Rounded.Gavel,
                                title = "Cezalı Hesap Yok",
                                subtitle = "Şu anda erişim engeli olan veya kapatılan bir hesap bulunmuyor.",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp)
                            )
                        }
                    } else {
                        items(moderatedEntries, key = { it.uid.ifBlank { it.id } }) { mod ->
                            val prof = profileByUid[mod.uid]
                            ModeratedUserCard(
                                moderation = mod,
                                profile = prof,
                                isBusy = isBusy,
                                onSuspendClick = {
                                    pendingModerationTarget = ModerationDialogTarget(
                                        uid = mod.uid,
                                        displayName = prof?.displayName ?: mod.uid,
                                        username = prof?.username,
                                        isDeleteMode = false
                                    )
                                },
                                onLiftSuspension = { onLiftSuspension(mod.uid) },
                                onDeleteAccountClick = {
                                    pendingModerationTarget = ModerationDialogTarget(
                                        uid = mod.uid,
                                        displayName = prof?.displayName ?: mod.uid,
                                        username = prof?.username,
                                        isDeleteMode = true
                                    )
                                }
                            )
                        }
                    }
                }

                AdminModerationFilter.USERS -> {
                    if (userListEntries.isEmpty()) {
                        item(key = "empty_users") {
                            EmptyStateView(
                                icon = Icons.Rounded.PersonSearch,
                                title = "Kullanıcı Bulunamadı",
                                subtitle = "Arama kriterine uygun üye yok.",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp)
                            )
                        }
                    } else {
                        items(userListEntries, key = { it.uid }) { user ->
                            DirectoryUserModerationCard(
                                profile = user,
                                moderation = moderations[user.uid],
                                isBusy = isBusy,
                                onSuspendClick = {
                                    pendingModerationTarget = ModerationDialogTarget(
                                        uid = user.uid,
                                        displayName = user.displayName.ifBlank { user.username },
                                        username = user.username,
                                        isDeleteMode = false
                                    )
                                },
                                onLiftSuspension = { onLiftSuspension(user.uid) },
                                onDeleteAccountClick = {
                                    pendingModerationTarget = ModerationDialogTarget(
                                        uid = user.uid,
                                        displayName = user.displayName.ifBlank { user.username },
                                        username = user.username,
                                        isDeleteMode = true
                                    )
                                }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    pendingModerationTarget?.let { target ->
        if (target.isDeleteMode) {
            DeleteAccountByAdminDialog(
                target = target,
                isBusy = isBusy,
                onDismiss = { pendingModerationTarget = null },
                onConfirmDelete = { reason ->
                    onDeleteUserAccount(target.uid, target.username, reason)
                    pendingModerationTarget = null
                }
            )
        } else {
            SuspendUserByAdminDialog(
                target = target,
                isBusy = isBusy,
                onDismiss = { pendingModerationTarget = null },
                onConfirmSuspend = { days, label, reason ->
                    onSuspendUser(target.uid, days, label, reason)
                    pendingModerationTarget = null
                }
            )
        }
    }

    pendingChannelTarget?.let { target ->
        ChannelModerationDialog(
            channel = target.channel,
            isCloseMode = target.isCloseMode,
            isBusy = isBusy,
            onDismiss = { pendingChannelTarget = null },
            onConfirmSuspend = { days, label, reason ->
                onModerateChannel(target.channel.id, "SUSPENDED", days, label, reason)
                pendingChannelTarget = null
            },
            onConfirmClose = { reason ->
                onModerateChannel(target.channel.id, "CLOSED", -1, "Kalıcı Kapatma", reason)
                pendingChannelTarget = null
            }
        )
    }

    pendingDeleteChannel?.let { targetChannel ->
        AlertDialog(
            onDismissRequest = { if (!isBusy) pendingDeleteChannel = null },
            title = {
                Text(
                    text = "Kanalı Kalıcı Olarak Sil",
                    fontWeight = FontWeight.Bold,
                    color = ErrorRed
                )
            },
            text = {
                Text(
                    text = "\"${targetChannel.name}\" kanalı ve tüm gönderileri @imachat yetkisiyle kalıcı olarak silinecektir. Bu işlem geri alınamaz.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteChannel(targetChannel.id)
                        pendingDeleteChannel = null
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    modifier = Modifier.testTag("confirm_admin_delete_channel_button")
                ) {
                    Text("Kanalı Sil", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteChannel = null },
                    enabled = !isBusy
                ) {
                    Text("İptal")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportModerationCard(
    report: ReportEntry,
    reporterProfile: PublicProfile?,
    targetUid: String?,
    targetProfile: PublicProfile?,
    targetModeration: UserModerationRecord?,
    currentAdminUid: String,
    isBusy: Boolean,
    onSuspendClick: (uid: String, displayName: String, username: String?) -> Unit,
    onLiftSuspension: (uid: String) -> Unit,
    onAcceptAppeal: () -> Unit,
    onDeleteUserClick: (uid: String, displayName: String, username: String?) -> Unit,
    onResolveReport: () -> Unit,
    onDeleteReport: () -> Unit
) {
    val isAppeal = report.targetType == "APPEAL"
    val isComplaint = isComplaintEntry(report)
    val typeLabel = when {
        isAppeal -> "Hesap Açma İtirazı"
        !isComplaint -> "Talep / Geri Bildirim"
        report.targetType == "MESSAGE" -> "Mesaj Şikayeti"
        report.targetType == "STATUS" -> "Durum Şikayeti"
        else -> "Kullanıcı Şikayeti"
    }
    val typeColor = when {
        isAppeal -> PurpleAccent
        isComplaint -> ErrorRed
        else -> PrimaryBlue
    }
    val isResolved = report.status == "RESOLVED"
    val nowMs = System.currentTimeMillis()
    val targetSuspended = targetModeration?.status == "SUSPENDED" &&
        isUserModerationActive(targetModeration, nowMs)
    val targetDeleted = targetModeration?.status == "DELETED"
    val canModerateTarget = targetUid != null &&
        targetUid != currentAdminUid &&
        !isOfficialVerifiedUsername(targetProfile?.username)

    val targetDisplayName = targetProfile?.displayName?.ifBlank { targetProfile.username }
        ?: targetUid
        ?: "İmaChat Destek"
    val targetUsername = targetProfile?.username

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isResolved) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            else typeColor.copy(alpha = 0.35f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = typeColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = typeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = typeColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isResolved) OnlineGreen.copy(alpha = 0.14f)
                        else Color(0xFFF59E0B).copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (isResolved) "İncelendi" else "Beklemede",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isResolved) OnlineGreen else Color(0xFFD97706),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDeleteReport,
                    enabled = !isBusy,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Kaydı Sil",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = report.reason.ifBlank { "Belirtilmedi" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (report.details.isNotBlank()) {
                    Text(
                        text = report.details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (report.resolutionNote.isNotBlank()) {
                    Text(
                        text = "Karar Notu: ${report.resolutionNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnlineGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val reporterLabel = if (reporterProfile != null) {
                        "${reporterProfile.displayName.ifBlank { reporterProfile.username }} (@${reporterProfile.username})"
                    } else {
                        "UID: ${report.reporterUid}"
                    }
                    Text(
                        text = "Gönderen: $reporterLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isComplaint) {
                        val targetText = if (targetProfile != null) {
                            "${targetProfile.displayName.ifBlank { targetProfile.username }} (@${targetProfile.username})"
                        } else {
                            targetUid ?: report.targetId
                        }
                        Text(
                            text = "Hedef: $targetText",
                            style = MaterialTheme.typography.labelMedium,
                            color = ErrorRed,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = DateFormatUtils.formatChatListTime(report.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            targetModeration?.takeIf { targetDeleted || targetSuspended }?.let { activeModeration ->
                ModerationStatusPill(moderation = activeModeration)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isAppeal && canModerateTarget && (targetSuspended || targetDeleted)) {
                    Button(
                        onClick = onAcceptAppeal,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = OnlineGreen),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("accept_appeal_${report.id}")
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kabul Et ve Hesabı Aç", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (canModerateTarget && !targetDeleted) {
                    val moderatableUid = targetUid.orEmpty()
                    Button(
                        onClick = { onSuspendClick(moderatableUid, targetDisplayName, targetUsername) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Erişim Engeli Ver", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (canModerateTarget && (targetSuspended || (targetDeleted && !isAppeal))) {
                    val moderatableUid = targetUid.orEmpty()
                    OutlinedButton(
                        onClick = { onLiftSuspension(moderatableUid) },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (targetDeleted) "Hesabı Yeniden Aç" else "Engeli Kaldır",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (canModerateTarget && !targetDeleted) {
                    val moderatableUid = targetUid.orEmpty()
                    OutlinedButton(
                        onClick = { onDeleteUserClick(moderatableUid, targetDisplayName, targetUsername) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Hesabı Sil", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (!isResolved) {
                    OutlinedButton(
                        onClick = onResolveReport,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isAppeal) "Reddet / İncelendi" else "İncelendi", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModeratedUserCard(
    moderation: UserModerationRecord,
    profile: PublicProfile?,
    isBusy: Boolean,
    onSuspendClick: () -> Unit,
    onLiftSuspension: () -> Unit,
    onDeleteAccountClick: () -> Unit
) {
    val isDeleted = moderation.status == "DELETED"
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(
                    photoUrl = profile?.photoUrl.orEmpty(),
                    displayName = profile?.displayName ?: moderation.uid,
                    size = 42.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile?.displayName?.ifBlank { profile.username } ?: "Kullanıcı (${moderation.uid.take(8)}...)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (profile != null) "@${profile.username}" else "UID: ${moderation.uid}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            ModerationStatusPill(moderation = moderation)
            if (moderation.reason.isNotBlank()) {
                Text(
                    text = "Sebep: ${moderation.reason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onLiftSuspension,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isDeleted) "Hesabı Yeniden Aç" else "Engeli Kaldır")
                }
                if (!isDeleted) {
                    Button(
                        onClick = onSuspendClick,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Süreyi Değiştir")
                    }
                    OutlinedButton(
                        onClick = onDeleteAccountClick,
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Hesabı Sil")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DirectoryUserModerationCard(
    profile: PublicProfile,
    moderation: UserModerationRecord?,
    isBusy: Boolean,
    onSuspendClick: () -> Unit,
    onLiftSuspension: () -> Unit,
    onDeleteAccountClick: () -> Unit
) {
    val nowMs = System.currentTimeMillis()
    val isSuspended = moderation?.status == "SUSPENDED" &&
        isUserModerationActive(moderation, nowMs)
    val isDeleted = moderation?.status == "DELETED"

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(
                    photoUrl = profile.photoUrl,
                    displayName = profile.displayName.ifBlank { profile.username },
                    size = 44.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.displayName.ifBlank { profile.username },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "@${profile.username}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            moderation?.takeIf { isSuspended || isDeleted }?.let { activeModeration ->
                ModerationStatusPill(moderation = activeModeration)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!isDeleted) {
                    Button(
                        onClick = onSuspendClick,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Erişim Engeli Ver", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (isSuspended || isDeleted) {
                    OutlinedButton(
                        onClick = onLiftSuspension,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isDeleted) "Hesabı Yeniden Aç" else "Engeli Kaldır",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (!isDeleted) {
                    OutlinedButton(
                        onClick = onDeleteAccountClick,
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Hesabı Sil", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ModerationStatusPill(moderation: UserModerationRecord) {
    val isDeleted = moderation.status == "DELETED"
    val untilMs = moderation.suspendedUntil?.toDate()?.time ?: 0L
    val isUnlimited = moderation.durationLabel == "Sınırsız" || untilMs <= 0L
    val text = when {
        isDeleted -> "Hesap Kapatıldı / Silindi"
        isUnlimited -> "Erişim Engeli: Sınırsız"
        else -> "Erişim Engeli: ${moderation.durationLabel} (Bitiş: ${formatUntilDateTime(untilMs)})"
    }
    val tint = if (isDeleted) ErrorRed else Color(0xFFD97706)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = tint.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuspendUserByAdminDialog(
    target: ModerationDialogTarget,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmSuspend: (days: Int, label: String, reason: String) -> Unit
) {
    var selectedDays by remember { mutableIntStateOf(1) }
    var reason by remember { mutableStateOf("Topluluk kuralları ihlali") }
    val selectedOption = ADMIN_SUSPENSION_DURATIONS.first { it.days == selectedDays }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = imeAwareDialogProperties(),
        title = {
            Text(
                text = "Erişim Engeli Ver",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ImeDismissOnBackEffect()
                Text(
                    text = "${target.displayName}" + (target.username?.let { " (@$it)" } ?: "") +
                        " hesabına uygulanacak erişim engeli süresini seçin:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ADMIN_SUSPENSION_DURATIONS.forEach { option ->
                        FilterChip(
                            selected = selectedDays == option.days,
                            onClick = { selectedDays = option.days },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFD97706).copy(alpha = 0.18f),
                                selectedLabelColor = Color(0xFFD97706)
                            ),
                            modifier = Modifier.testTag("suspend_duration_${option.days}")
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    label = { Text("Engel Sebebi") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmSuspend(selectedOption.days, selectedOption.label, reason) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                modifier = Modifier.testTag("confirm_suspend_button")
            ) {
                Text("${selectedOption.label} Engelle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("İptal")
            }
        }
    )
}

@Composable
private fun DeleteAccountByAdminDialog(
    target: ModerationDialogTarget,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: (reason: String) -> Unit
) {
    var reason by remember { mutableStateOf("Topluluk kurallarının ağır ihlali") }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = imeAwareDialogProperties(),
        title = {
            Text(
                text = "Hesabı Kalıcı Olarak Sil",
                fontWeight = FontWeight.Bold,
                color = ErrorRed
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ImeDismissOnBackEffect()
                Text(
                    text = "${target.displayName}" + (target.username?.let { " (@$it)" } ?: "") +
                        " hesabını silmek üzeresiniz. Bu kullanıcı dizinden kaldırılacak ve uygulamaya erişimi kalıcı olarak kapatılacaktır.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    label = { Text("Silme Gerekçesi") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmDelete(reason) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                modifier = Modifier.testTag("confirm_admin_delete_user_button")
            ) {
                Text("Hesabı Sil")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("İptal")
            }
        }
    )
}

@Composable
fun AccountModerationLockScreen(
    record: UserModerationRecord,
    myReports: List<ReportEntry> = emptyList(),
    isBusy: Boolean = false,
    onSubmitAppeal: (reason: String, details: String, onDone: (Boolean, String) -> Unit) -> Unit = { _, _, cb -> cb(true, "") },
    onSignOut: () -> Unit
) {
    val isDeleted = record.status == "DELETED"
    val nowMs = System.currentTimeMillis()
    val untilMs = record.suspendedUntil?.toDate()?.time ?: 0L
    val isUnlimited = !isDeleted && (record.durationLabel == "Sınırsız" || untilMs <= 0L)

    val latestAppeal = remember(myReports) {
        myReports.firstOrNull { it.targetType == "APPEAL" }
    }
    val hasOpenAppeal = latestAppeal?.status == "OPEN"

    var appealReason by rememberSaveable { mutableStateOf("Hesabımın Yeniden İncelenmesi") }
    var appealDetails by rememberSaveable { mutableStateOf("") }
    var feedbackMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var feedbackError by rememberSaveable { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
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
                        .size(90.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                if (isDeleted) listOf(ErrorRed, Color(0xFF991B1B))
                                else listOf(Color(0xFFF59E0B), ErrorRed, PurpleAccent)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isDeleted) Icons.Rounded.DeleteForever else Icons.Rounded.Block,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PrimaryBlue.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "@imachat Resmi Moderasyon Kararı",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = PrimaryBlue
                        )
                        VerifiedAccountBadge(username = "imachat", iconSize = 15.dp)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = if (isDeleted) "Hesabınız Kapatıldı" else "Hesabınıza Erişim Engeli Uygulandı",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                if (!isDeleted && record.durationLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFD97706).copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "Engel Süresi: ${record.durationLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD97706),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = record.reason.ifBlank {
                                if (isDeleted) {
                                    "Bu hesap @imachat yönetimi tarafından kapatılmıştır."
                                } else {
                                    "Topluluk kuralları nedeniyle hesabınıza erişim engeli uygulanmıştır."
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        if (isUnlimited) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Text(
                                text = "Bu engel süresiz olarak uygulanmıştır. Aşağıdan @imachat ekibine geri bildirim göndererek hesabınızın yeniden açılmasını talep edebilirsiniz.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        } else if (!isDeleted && untilMs > nowMs) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Text(
                                text = "Kalan Süre: ${formatRemainingDuration(untilMs, nowMs)}\n" +
                                    "Bitiş Tarihi: ${formatUntilDateTime(untilMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Feedback,
                                contentDescription = null,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "İtiraz & Geri Bildirim",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (latestAppeal != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (hasOpenAppeal) Color(0xFFF59E0B).copy(alpha = 0.14f)
                                else OnlineGreen.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (hasOpenAppeal) {
                                            "Son Geri Bildiriminiz İnceleniyor"
                                        } else {
                                            "Son Başvuru Sonuçlandı"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hasOpenAppeal) Color(0xFFD97706) else OnlineGreen
                                    )
                                    Text(
                                        text = latestAppeal.details,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (latestAppeal.resolutionNote.isNotBlank()) {
                                        Text(
                                            text = "Not: ${latestAppeal.resolutionNote}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        if (!hasOpenAppeal) {
                            OutlinedTextField(
                                value = appealReason,
                                onValueChange = { appealReason = it.take(120) },
                                label = { Text("Konu") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("appeal_reason_input")
                            )
                            OutlinedTextField(
                                value = appealDetails,
                                onValueChange = { appealDetails = it.take(1000) },
                                label = { Text("@imachat ekibine açıklamanız") },
                                placeholder = { Text("Hesabınızın neden yeniden açılması gerektiğini yazın...") },
                                minLines = 3,
                                maxLines = 5,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("appeal_details_input")
                            )
                            feedbackMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (feedbackError) ErrorRed else OnlineGreen,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Button(
                                onClick = {
                                    onSubmitAppeal(appealReason, appealDetails) { ok, msg ->
                                        feedbackError = !ok
                                        feedbackMessage = msg
                                        if (ok) {
                                            appealDetails = ""
                                        }
                                    }
                                },
                                enabled = !isBusy && appealDetails.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("moderation_submit_appeal_button")
                            ) {
                                Text("Geri Bildirim Gönder", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text(
                                text = "Talebiniz @imachat ekibine iletildi. İtirazınız kabul edilirse hesabınız otomatik olarak yeniden açılacaktır.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("moderation_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Çıkış Yap (Giriş Ekranına Dön)", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
