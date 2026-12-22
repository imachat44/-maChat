package com.example.features.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.GroupInvite
import com.example.core.util.GroupInviteUtils
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.UserAvatar
import com.example.ui.components.imeAwareDialogProperties
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue

@Composable
fun JoinGroupByLinkDialog(
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var rawInput by rememberSaveable { mutableStateOf("") }
    val extracted = GroupInviteUtils.extractInviteCode(rawInput)
    val hasInvalidNonEmptyInput = rawInput.isNotBlank() && extracted == null

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = imeAwareDialogProperties(),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = null,
                tint = PrimaryBlue
            )
        },
        title = {
            Text(
                text = "Bağlantı ile Gruba Katıl",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ImeDismissOnBackEffect()
                Text(
                    text = "Bir grup davet bağlantısı veya davet kodu girin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = rawInput,
                    onValueChange = { rawInput = it },
                    placeholder = { Text("https://imachat.app/join/...") },
                    singleLine = true,
                    isError = hasInvalidNonEmptyInput,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                clipboard.getText()?.text?.let { pasted ->
                                    rawInput = pasted.trim()
                                }
                            },
                            modifier = Modifier.testTag("join_group_paste_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Yapıştır",
                                tint = PrimaryBlue
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_group_link_input")
                )
                if (hasInvalidNonEmptyInput) {
                    Text(
                        text = "Geçerli bir İmaChat grup davet bağlantısı veya kodu girin.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ErrorRed
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val code = extracted ?: return@Button
                    onSubmit(code)
                },
                enabled = extracted != null,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                modifier = Modifier.testTag("join_group_lookup_button")
            ) {
                Text("Devam Et")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}

@Composable
fun GroupInvitePreviewDialog(
    invite: GroupInvite?,
    isLoading: Boolean,
    isJoining: Boolean,
    errorMessage: String?,
    alreadyMember: Boolean,
    onOpenGroup: () -> Unit,
    onConfirmJoin: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isJoining) onDismiss() },
        title = {
            Text(
                text = when {
                    isLoading -> "Davet Kontrol Ediliyor"
                    errorMessage != null || invite == null -> "Davet Bağlantısı"
                    else -> "Gruba Katıl"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            when {
                isLoading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = PrimaryBlue)
                        Text(
                            text = "Grup bilgileri yükleniyor...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                errorMessage != null || invite == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = ErrorRed,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = errorMessage ?: "Davet bağlantısı geçersiz veya iptal edilmiş.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UserAvatar(
                            photoUrl = invite.groupPhotoUrl.takeIf { it.isNotBlank() },
                            displayName = invite.groupName.ifBlank { "Grup" },
                            size = 68.dp
                        )
                        Text(
                            text = invite.groupName.ifBlank { "İmaChat Grubu" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PrimaryBlue.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Group,
                                    contentDescription = null,
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${invite.memberCount.coerceAtLeast(1)} üye",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PrimaryBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (invite.groupDescription.isNotBlank()) {
                            Text(
                                text = invite.groupDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (alreadyMember) {
                            Text(
                                text = "Zaten bu grubun üyesisiniz.",
                                style = MaterialTheme.typography.labelMedium,
                                color = PrimaryBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!isLoading && errorMessage == null && invite != null) {
                if (alreadyMember) {
                    Button(
                        onClick = onOpenGroup,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        modifier = Modifier.testTag("invite_open_group_button")
                    ) {
                        Text("Grubu Aç")
                    }
                } else {
                    Button(
                        onClick = onConfirmJoin,
                        enabled = !isJoining,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        modifier = Modifier.testTag("invite_confirm_join_button")
                    ) {
                        if (isJoining) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(if (isJoining) "Katılınıyor..." else "Gruba Katıl")
                    }
                }
            } else if (!isLoading) {
                Button(onClick = onDismiss) {
                    Text("Tamam")
                }
            }
        },
        dismissButton = {
            if (!isLoading && errorMessage == null && invite != null) {
                TextButton(onClick = onDismiss, enabled = !isJoining) {
                    Text("İptal")
                }
            } else if (isLoading) {
                TextButton(onClick = onDismiss) {
                    Text("İptal")
                }
            }
        }
    )
}
