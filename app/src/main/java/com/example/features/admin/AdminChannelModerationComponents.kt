package com.example.features.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.Channel
import com.example.core.model.PublicProfile
import com.example.core.model.isModerationRestricted
import com.example.core.model.isOfficialImaChatChannel
import com.example.core.util.DateFormatUtils
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.imeAwareDialogProperties
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.Turquoise

@Composable
fun ChannelModerationPill(
    channel: Channel,
    modifier: Modifier = Modifier
) {
    val isClosed = channel.moderationStatus == "CLOSED"
    val untilMs = channel.moderatedUntil?.toDate()?.time ?: 0L
    val isUnlimited = channel.moderationDurationLabel == "Sınırsız" || untilMs <= 0L
    val text = when {
        isClosed -> "Kanal @imachat tarafından kapatıldı"
        isUnlimited -> "Erişim Engeli: Sınırsız"
        else -> "Erişim Engeli: ${channel.moderationDurationLabel} (Bitiş: ${DateFormatUtils.formatFullDateTime(channel.moderatedUntil)})"
    }
    val tint = if (isClosed) ErrorRed else Color(0xFFD97706)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = tint.copy(alpha = 0.14f),
        modifier = modifier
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
fun AdminChannelModerationCard(
    channel: Channel,
    ownerProfile: PublicProfile?,
    isBusy: Boolean,
    onSuspendClick: () -> Unit,
    onCloseChannelClick: () -> Unit,
    onReopenChannelClick: () -> Unit,
    onDeleteChannelClick: () -> Unit
) {
    val restricted = channel.isModerationRestricted()
    val isClosed = channel.moderationStatus == "CLOSED"

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (restricted) ErrorRed.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_channel_card_${channel.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChannelAvatar(
                    channel = channel,
                    size = 46.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = null,
                            tint = Turquoise,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = channel.name.ifBlank { "İsimsiz Kanal" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        VerifiedAccountBadge(
                            username = if (channel.isOfficialImaChatChannel()) "imachat" else null,
                            iconSize = 15.dp
                        )
                    }
                    Text(
                        text = buildString {
                            append("${channel.subscribersCount} abone")
                            if (ownerProfile != null) {
                                append(" • @${ownerProfile.username}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (channel.description.isNotBlank()) {
                Text(
                    text = channel.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (restricted) {
                ChannelModerationPill(channel = channel)
                if (channel.moderationReason.isNotBlank()) {
                    Text(
                        text = "Sebep: ${channel.moderationReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!channel.isOfficialImaChatChannel()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isClosed) {
                        Button(
                            onClick = onSuspendClick,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("admin_suspend_channel_${channel.id}")
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (restricted) "Engel Süresini Değiştir" else "Erişim Engeli Ver",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                    if (restricted) {
                        OutlinedButton(
                            onClick = onReopenChannelClick,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("admin_reopen_channel_${channel.id}")
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kanalı Aç", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (!isClosed) {
                        OutlinedButton(
                            onClick = onCloseChannelClick,
                            enabled = !isBusy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                            border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("admin_close_channel_${channel.id}")
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kanalı Kapat", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    OutlinedButton(
                        onClick = onDeleteChannelClick,
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("admin_delete_channel_${channel.id}")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kanalı Sil", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChannelModerationDialog(
    channel: Channel,
    isCloseMode: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmSuspend: (days: Int, label: String, reason: String) -> Unit,
    onConfirmClose: (reason: String) -> Unit
) {
    var selectedDays by remember { mutableIntStateOf(1) }
    var reason by remember {
        mutableStateOf(
            if (isCloseMode) "Topluluk kurallarının ağır ihlali nedeniyle kanal kapatıldı."
            else "Topluluk kuralları ihlali"
        )
    }
    val selectedOption = ADMIN_SUSPENSION_DURATIONS.first { it.days == selectedDays }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = imeAwareDialogProperties(),
        title = {
            Text(
                text = if (isCloseMode) "Kanalı Kapat" else "Kanala Erişim Engeli Ver",
                fontWeight = FontWeight.Bold,
                color = if (isCloseMode) ErrorRed else MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ImeDismissOnBackEffect()
                Text(
                    text = if (isCloseMode) {
                        "\"${channel.name}\" kanalı @imachat tarafından kalıcı olarak kapatılacaktır. Üyeler ve yöneticiler paylaşım yapamayacak veya kanala katılamayacaktır."
                    } else {
                        "\"${channel.name}\" kanalı için uygulanacak erişim engeli süresini seçin:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!isCloseMode) {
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
                                modifier = Modifier.testTag("channel_suspend_duration_${option.days}")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    label = { Text(if (isCloseMode) "Kapatma Gerekçesi" else "Engel Sebebi") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isCloseMode) onConfirmClose(reason)
                    else onConfirmSuspend(selectedOption.days, selectedOption.label, reason)
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCloseMode) ErrorRed else Color(0xFFD97706)
                ),
                modifier = Modifier.testTag("confirm_channel_moderation_button")
            ) {
                Text(
                    text = if (isCloseMode) "Kanalı Kapat" else "${selectedOption.label} Engelle"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("İptal")
            }
        }
    )
}
