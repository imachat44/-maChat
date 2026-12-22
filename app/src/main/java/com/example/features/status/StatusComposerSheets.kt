package com.example.features.status

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.PublicProfile
import com.example.core.model.StatusOverlayItem
import com.example.core.model.StatusPrivacy
import com.example.core.model.StatusType
import com.example.core.model.TextAlignOption
import com.example.core.model.safeEnum
import com.example.ui.components.ModalSheetImeBackHandler
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedAccountBadge
import com.example.ui.components.nonDismissingModalSheetProperties
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal val STATUS_BG_COLORS = listOf(
    "#2878F0", "#1D4ED8", "#20C9C3", "#0D9488",
    "#8664E8", "#6D28D9", "#EC4899", "#E11D48",
    "#E53935", "#F97316", "#D97706", "#10B981",
    "#059669", "#0EA5E9", "#142D4E", "#1F2937",
    "#111827", "#4C1D95"
)

internal val STATUS_TEXT_COLORS = listOf(
    "#FFFFFF", "#142D4E", "#FDE047", "#20C9C3",
    "#F472B6", "#93C5FD", "#FCA5A5", "#111827"
)

internal val OVERLAY_PILL_BG_OPTIONS = listOf(
    "TRANSPARENT", "#000000", "#FFFFFF", "#2878F0", "#8664E8", "#EC4899", "#10B981"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun StatusTextOverlayEditorSheet(
    initialItem: StatusOverlayItem?,
    previewBgColorHex: String,
    onSave: (StatusOverlayItem) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialItem?.text.orEmpty()) }
    var fontSize by remember { mutableFloatStateOf((initialItem?.fontSizeSp ?: 24L).toFloat()) }
    var textColorHex by remember { mutableStateOf(initialItem?.textColorHex ?: "#FFFFFF") }
    var bgColorHex by remember { mutableStateOf(initialItem?.bgColorHex ?: "TRANSPARENT") }
    var alignOption by remember {
        mutableStateOf(safeEnum(initialItem?.textAlign, TextAlignOption.CENTER))
    }

    val previewCanvasColor = parseColorSafe(previewBgColorHex, PrimaryBlue)
    val previewTextColor = parseColorSafe(textColorHex, Color.White)
    val previewPillColor = if (bgColorHex == "TRANSPARENT") {
        Color.Transparent
    } else {
        parseColorSafe(bgColorHex, Color.Black).copy(alpha = 0.72f)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        properties = nonDismissingModalSheetProperties()
    ) {
        ModalSheetImeBackHandler(onDismiss = onDismiss)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialItem == null) "Metin Ekle" else "Metni Düzenle",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                }
            }

            // Live WYSIWYG Preview Box
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = previewCanvasColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(previewPillColor)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = text.ifBlank { "Önizleme metni" },
                            color = if (text.isBlank()) previewTextColor.copy(alpha = 0.55f) else previewTextColor,
                            fontSize = fontSize.toInt().coerceIn(14, 34).sp,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                shadow = Shadow(color = Color.Black.copy(alpha = 0.4f), blurRadius = 5f)
                            ),
                            textAlign = when (alignOption) {
                                TextAlignOption.START -> TextAlign.Start
                                TextAlignOption.CENTER -> TextAlign.Center
                                TextAlignOption.END -> TextAlign.End
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(400) },
                label = { Text("Metninizi yazın") },
                maxLines = 4,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Default),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("status_overlay_text_input")
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Boyut", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${fontSize.toInt()} sp",
                            style = MaterialTheme.typography.labelMedium,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = fontSize,
                        onValueChange = { fontSize = it },
                        valueRange = 14f..42f
                    )
                    val fontPresets = listOf("Küçük" to 16f, "Orta" to 22f, "Büyük" to 28f, "Başlık" to 36f)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        fontPresets.forEach { (presetLabel, presetSp) ->
                            FilterChip(
                                selected = kotlin.math.abs(fontSize - presetSp) < 2.2f,
                                onClick = { fontSize = presetSp },
                                label = { Text(presetLabel) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hizalama", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = { alignOption = TextAlignOption.START }) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.FormatAlignLeft,
                                    contentDescription = "Sola yasla",
                                    tint = if (alignOption == TextAlignOption.START) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { alignOption = TextAlignOption.CENTER }) {
                                Icon(
                                    Icons.Rounded.FormatAlignCenter,
                                    contentDescription = "Ortala",
                                    tint = if (alignOption == TextAlignOption.CENTER) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { alignOption = TextAlignOption.END }) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.FormatAlignRight,
                                    contentDescription = "Sağa yasla",
                                    tint = if (alignOption == TextAlignOption.END) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Text("Yazı Rengi", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        STATUS_TEXT_COLORS.forEach { hex ->
                            StudioColorCircle(
                                color = parseColorSafe(hex, Color.White),
                                selected = textColorHex == hex,
                                onClick = { textColorHex = hex }
                            )
                        }
                    }

                    Text("Kutu Arka Planı", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OVERLAY_PILL_BG_OPTIONS.forEach { hex ->
                            val isClear = hex == "TRANSPARENT"
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isClear) MaterialTheme.colorScheme.surface else parseColorSafe(hex, Color.Black))
                                    .border(
                                        width = if (bgColorHex == hex) 2.5.dp else 1.dp,
                                        color = if (bgColorHex == hex) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape
                                    )
                                    .clickable { bgColorHex = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isClear) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Şeffaf", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val saved = (initialItem ?: StatusOverlayItem(
                        id = "txt_${System.currentTimeMillis()}_${(100..999).random()}",
                        kind = "TEXT"
                    )).copy(
                        text = text.trim(),
                        fontSizeSp = fontSize.toLong(),
                        textColorHex = textColorHex,
                        bgColorHex = bgColorHex,
                        textAlign = alignOption.name
                    )
                    onSave(saved)
                },
                enabled = text.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("status_overlay_text_save")
            ) {
                Text(if (initialItem == null) "Duruma Ekle" else "Güncelle", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatusPollEditorSheet(
    initialQuestion: String,
    initialOptions: List<String>,
    onSave: (question: String, options: List<String>) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    var question by remember { mutableStateOf(initialQuestion) }
    val options = remember {
        mutableStateListOf<String>().apply {
            val base = initialOptions.take(4)
            addAll(base)
            while (size < 2) add("")
        }
    }

    val cleanOptions = options.map { it.trim() }.filter { it.isNotEmpty() }
    val canSave = question.isNotBlank() && cleanOptions.size >= 2

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        properties = nonDismissingModalSheetProperties()
    ) {
        ModalSheetImeBackHandler(onDismiss = onDismiss)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Poll, contentDescription = null, tint = PrimaryBlue)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Durum Anketi",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "İzleyiciler durum üzerinden oy kullanabilir",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                }
            }

            OutlinedTextField(
                value = question,
                onValueChange = { question = it.take(180) },
                label = { Text("Anket sorusu") },
                placeholder = { Text("Örn: Bu hafta sonu ne yapalım?") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("status_poll_question_input")
            )

            options.forEachIndexed { index, option ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = option,
                        onValueChange = { options[index] = it.take(70) },
                        label = { Text("Seçenek ${index + 1}") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_poll_option_$index")
                    )
                    if (options.size > 2) {
                        IconButton(onClick = { options.removeAt(index) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Seçeneği sil")
                        }
                    }
                }
            }

            if (options.size < 4) {
                OutlinedButton(
                    onClick = { options.add("") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Seçenek Ekle (Maks. 4)")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (initialQuestion.isNotBlank()) {
                    OutlinedButton(
                        onClick = onRemove,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Kaldır")
                    }
                }
                Button(
                    onClick = { onSave(question.trim(), cleanOptions) },
                    enabled = canSave,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("status_poll_save_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Anketi Ekle", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun StatusStudioSettingsSheet(
    bgColorHex: String,
    onSelectBgColor: (String) -> Unit,
    durationSec: Float,
    maxDurationSec: Int,
    selectedType: StatusType,
    onDurationChange: (Float) -> Unit,
    privacy: StatusPrivacy,
    onPrivacyChange: (StatusPrivacy) -> Unit,
    followerUids: List<String> = emptyList(),
    candidateProfiles: List<PublicProfile> = emptyList(),
    selectedAudienceUids: List<String> = emptyList(),
    onSelectedAudienceChange: (List<String>) -> Unit = {},
    allowShare: Boolean,
    onAllowShareChange: (Boolean) -> Unit,
    hasCanvasAdjustments: Boolean,
    onResetCanvas: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var audienceSearchQuery by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        properties = nonDismissingModalSheetProperties()
    ) {
        ModalSheetImeBackHandler(onDismiss = onDismiss)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Durum Ayarları",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                }
            }

            // 1. Privacy Section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.statusPrivacy,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPrivacy.entries.forEach { option ->
                            val icon = when (option) {
                                StatusPrivacy.PUBLIC -> Icons.Rounded.Public
                                StatusPrivacy.FOLLOWERS -> Icons.Rounded.Group
                                StatusPrivacy.CLOSE_FRIENDS -> Icons.Rounded.Favorite
                            }
                            FilterChip(
                                selected = privacy == option,
                                onClick = { onPrivacyChange(option) },
                                leadingIcon = {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = {
                                    Text(
                                        if (option == StatusPrivacy.CLOSE_FRIENDS && selectedAudienceUids.isNotEmpty()) {
                                            "${option.label} (${selectedAudienceUids.size})"
                                        } else {
                                            option.label
                                        }
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryBlue.copy(alpha = 0.18f),
                                    selectedLabelColor = PrimaryBlue,
                                    selectedLeadingIconColor = PrimaryBlue
                                )
                            )
                        }
                    }
                    Text(
                        text = when (privacy) {
                            StatusPrivacy.PUBLIC -> "Herkese açık profilinde tüm İmaChat kullanıcıları görebilir (gizli hesapta takipçiler)."
                            StatusPrivacy.FOLLOWERS -> "Yalnızca seni takip eden kişiler görebilir."
                            StatusPrivacy.CLOSE_FRIENDS -> "Yalnızca aşağıdan seçtiğin kişiler bu durumu görebilir."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AnimatedVisibility(visible = privacy == StatusPrivacy.CLOSE_FRIENDS) {
                        val followerSet = remember(followerUids) { followerUids.toSet() }
                        val q = audienceSearchQuery.trim()
                        val sortedCandidates = remember(candidateProfiles, followerSet, q) {
                            candidateProfiles
                                .filter {
                                    !it.accountFrozen && (
                                        q.isEmpty() ||
                                            it.displayName.contains(q, ignoreCase = true) ||
                                            it.username.contains(q, ignoreCase = true)
                                        )
                                }
                                .sortedWith(
                                    compareByDescending<PublicProfile> { it.uid in followerSet }
                                        .thenBy { it.displayName.lowercase() }
                                )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Kişileri Seç (${selectedAudienceUids.size} seçili)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PrimaryBlue
                                )
                                if (selectedAudienceUids.isNotEmpty()) {
                                    TextButton(onClick = { onSelectedAudienceChange(emptyList()) }) {
                                        Text("Temizle")
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = audienceSearchQuery,
                                onValueChange = { audienceSearchQuery = it },
                                placeholder = { Text("Kişi ara...") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("status_selected_audience_search")
                            )
                            if (sortedCandidates.isEmpty()) {
                                Text(
                                    text = "Seçilebilecek kullanıcı bulunamadı.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    sortedCandidates.take(25).forEach { person ->
                                        val isChosen = person.uid in selectedAudienceUids
                                        Surface(
                                            onClick = {
                                                val updated = if (isChosen) {
                                                    selectedAudienceUids - person.uid
                                                } else {
                                                    (selectedAudienceUids + person.uid).distinct().take(90)
                                                }
                                                onSelectedAudienceChange(updated)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isChosen) PrimaryBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isChosen) PrimaryBlue.copy(alpha = 0.45f)
                                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("status_audience_pick_${person.uid}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                UserAvatar(
                                                    photoUrl = person.photoUrl,
                                                    displayName = person.displayName.ifBlank { person.username },
                                                    size = 36.dp
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = person.displayName.ifBlank { person.username },
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        )
                                                        VerifiedAccountBadge(username = person.username, iconSize = 15.dp)
                                                    }
                                                    Text(
                                                        text = "@${person.username}" + if (person.uid in followerSet) " • Takipçi" else "",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Icon(
                                                    imageVector = if (isChosen) Icons.Rounded.Check else Icons.Rounded.Add,
                                                    contentDescription = if (isChosen) "Seçildi" else "Seç",
                                                    tint = if (isChosen) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Sharing & Replies Section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (allowShare) Icons.Rounded.Share else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (allowShare) Turquoise else ErrorRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Sohbetlerde Paylaşılabilir",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (allowShare) {
                                    "İzleyiciler bu durumu sohbetlere gönderebilir."
                                } else {
                                    "Bu durum sohbetlerde paylaşılamaz."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = allowShare,
                        onCheckedChange = onAllowShareChange,
                        modifier = Modifier.testTag("status_allow_share_toggle")
                    )
                }
            }

            // 3. Display Duration Section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gösterim Süresi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            color = PrimaryBlue.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "${durationSec.toInt()} sn",
                                style = MaterialTheme.typography.labelMedium,
                                color = PrimaryBlue,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Slider(
                        value = durationSec.coerceIn(3f, maxDurationSec.toFloat()),
                        onValueChange = onDurationChange,
                        valueRange = 3f..maxDurationSec.toFloat()
                    )
                    val presets = if (selectedType == StatusType.VIDEO) listOf(10, 15, 30, 45, 60) else listOf(5, 10, 15, 20, 30)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = durationSec.toInt() == preset,
                                onClick = { onDurationChange(preset.toFloat()) },
                                label = { Text("$preset sn") }
                            )
                        }
                    }
                }
            }

            // 4. Full Background Palette Section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = PurpleAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Arka Plan Rengi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        STATUS_BG_COLORS.forEach { hex ->
                            StudioColorCircle(
                                color = parseColorSafe(hex, PrimaryBlue),
                                selected = bgColorHex == hex,
                                onClick = { onSelectBgColor(hex) }
                            )
                        }
                    }
                }
            }

            if (hasCanvasAdjustments) {
                TextButton(
                    onClick = {
                        onResetCanvas()
                        onDismiss()
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Yerleşim ve Yakınlaştırmayı Sıfırla")
                }
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Tamam", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
internal fun StudioColorCircle(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    sizeDp: Int = 34
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.28f),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Seçili renk",
                tint = Color.White,
                modifier = Modifier.size((sizeDp * 0.48f).dp)
            )
        }
    }
}

internal fun parseColorSafe(hex: String, fallback: Color): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

internal data class StudioThemePreset(
    val label: String,
    val bgHex: String
)

internal val STUDIO_THEME_PRESETS = listOf(
    StudioThemePreset("Okyanus", "#2878F0"),
    StudioThemePreset("Turkuaz", "#0D9488"),
    StudioThemePreset("Neon Mor", "#6D28D9"),
    StudioThemePreset("Gün Batımı", "#F97316"),
    StudioThemePreset("Kiraz", "#E11D48"),
    StudioThemePreset("Zümrüt", "#059669"),
    StudioThemePreset("Gece", "#111827")
)

private data class StickerBadgeTemplate(
    val title: String,
    val badgeText: String,
    val textColorHex: String,
    val bgColorHex: String
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun StatusStickerTemplateSheet(
    onSelectSticker: (StatusOverlayItem) -> Unit,
    onOpenQuestionBox: () -> Unit = {},
    hasQuestionBox: Boolean = false,
    onDismiss: () -> Unit
) {
    val nowTime = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    val todayDate = remember {
        SimpleDateFormat("dd MMM", Locale.forLanguageTag("tr")).format(Date())
    }
    var customPlace by remember { mutableStateOf("") }

    val presets = remember(nowTime, todayDate) {
        listOf(
            StickerBadgeTemplate("Saat", "🕒 $nowTime", "#FFFFFF", "#000000"),
            StickerBadgeTemplate("Tarih", "📅 $todayDate", "#FFFFFF", "#2878F0"),
            StickerBadgeTemplate("Mod", "✨ Harika Hissediyorum", "#FFFFFF", "#8664E8"),
            StickerBadgeTemplate("Kahve", "☕ Kahve Molası", "#142D4E", "#FFFFFF"),
            StickerBadgeTemplate("Müzik", "🎧 Şu An Dinliyorum", "#FFFFFF", "#EC4899"),
            StickerBadgeTemplate("Odak", "🚀 Çalışma Modu", "#FFFFFF", "#10B981"),
            StickerBadgeTemplate("Günün Notu", "📝 Günün Notu", "#FFFFFF", "#000000")
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        properties = nonDismissingModalSheetProperties()
    ) {
        ModalSheetImeBackHandler(onDismiss = onDismiss)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Hazır Çıkartma & Rozetler",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tek dokunuşla durum tuvaline şık etiket ekle",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                }
            }

            Surface(
                onClick = {
                    onDismiss()
                    onOpenQuestionBox()
                },
                shape = RoundedCornerShape(16.dp),
                color = PrimaryBlue.copy(alpha = 0.14f),
                border = BorderStroke(1.2.dp, PrimaryBlue.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sticker_add_question_box_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PrimaryBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Quiz,
                            contentDescription = "Soru Sor",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasQuestionBox) "Soru Sor Kutusunu Düzenle" else "Soru Sor (Etkileşimli)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Özel başlık ver; izleyiciler tıklayıp sana mesaj yazsın",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                presets.forEachIndexed { idx, preset ->
                    Surface(
                        onClick = {
                            onSelectSticker(
                                StatusOverlayItem(
                                    id = "stk_${System.currentTimeMillis()}_$idx",
                                    kind = "TEXT",
                                    text = preset.badgeText,
                                    fontSizeSp = 19L,
                                    textColorHex = preset.textColorHex,
                                    bgColorHex = preset.bgColorHex,
                                    textAlign = TextAlignOption.CENTER.name,
                                    scale = 1.0
                                )
                            )
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = parseColorSafe(preset.bgColorHex, PrimaryBlue).copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("sticker_template_$idx")
                    ) {
                        Text(
                            text = preset.badgeText,
                            color = parseColorSafe(preset.textColorHex, Color.White),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Özel Konum / Etiket Rozeti",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customPlace,
                            onValueChange = { customPlace = it.take(40) },
                            placeholder = { Text("Örn: İstanbul, Sahil...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val clean = customPlace.trim()
                                if (clean.isNotEmpty()) {
                                    onSelectSticker(
                                        StatusOverlayItem(
                                            id = "loc_${System.currentTimeMillis()}",
                                            kind = "TEXT",
                                            text = "📍 $clean",
                                            fontSizeSp = 19L,
                                            textColorHex = "#FFFFFF",
                                            bgColorHex = "#2878F0",
                                            textAlign = TextAlignOption.CENTER.name,
                                            scale = 1.0
                                        )
                                    )
                                    onDismiss()
                                }
                            },
                            enabled = customPlace.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text("Ekle")
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

internal data class StatusDesignTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val bgHex: String,
    val overlays: List<StatusOverlayItem>,
    val pollQuestion: String = "",
    val pollOptions: List<String> = emptyList()
)

internal fun buildStatusDesignTemplates(): List<StatusDesignTemplate> {
    val nowTs = System.currentTimeMillis()
    return listOf(
        StatusDesignTemplate(
            id = "tpl_quote",
            title = "Günün Sözü",
            subtitle = "Sade başlık + vurgulu söz kartı",
            bgHex = "#142D4E",
            overlays = listOf(
                StatusOverlayItem(
                    id = "tpl_q_1_$nowTs",
                    kind = "TEXT",
                    text = "✨ GÜNÜN SÖZÜ",
                    fontSizeSp = 16L,
                    textColorHex = "#142D4E",
                    bgColorHex = "#FFFFFF",
                    textAlign = TextAlignOption.CENTER.name,
                    x = 0.0,
                    y = -0.18,
                    scale = 1.0
                ),
                StatusOverlayItem(
                    id = "tpl_q_2_$nowTs",
                    kind = "TEXT",
                    text = "Küçük adımlar büyük\ndeğişimlerin başlangıcıdır.",
                    fontSizeSp = 24L,
                    textColorHex = "#FFFFFF",
                    bgColorHex = "TRANSPARENT",
                    textAlign = TextAlignOption.CENTER.name,
                    x = 0.0,
                    y = 0.02,
                    scale = 1.0
                )
            )
        ),
        StatusDesignTemplate(
            id = "tpl_qa",
            title = "Soru - Cevap",
            subtitle = "Takipçilerinle sohbet başlat",
            bgHex = "#6D28D9",
            overlays = listOf(
                StatusOverlayItem(
                    id = "tpl_qa_1_$nowTs",
                    kind = "TEXT",
                    text = "💬 Bana İstediğini Sor",
                    fontSizeSp = 22L,
                    textColorHex = "#FFFFFF",
                    bgColorHex = "#000000",
                    textAlign = TextAlignOption.CENTER.name,
                    x = 0.0,
                    y = -0.10,
                    scale = 1.05
                ),
                StatusOverlayItem(
                    id = "tpl_qa_2_$nowTs",
                    kind = "TEXT",
                    text = "Yoruma yaz, yanıtlayayım 👇",
                    fontSizeSp = 18L,
                    textColorHex = "#FFFFFF",
                    bgColorHex = "TRANSPARENT",
                    textAlign = TextAlignOption.CENTER.name,
                    x = 0.0,
                    y = 0.08,
                    scale = 1.0
                )
            )
        ),
        StatusDesignTemplate(
            id = "tpl_poll",
            title = "Hızlı Anket",
            subtitle = "Hazır soru + 2 seçenekli anket",
            bgHex = "#2878F0",
            overlays = listOf(
                StatusOverlayItem(
                    id = "tpl_p_1_$nowTs",
                    kind = "TEXT",
                    text = "📊 Sen Hangisini Seçersin?",
                    fontSizeSp = 22L,
                    textColorHex = "#FFFFFF",
                    bgColorHex = "#142D4E",
                    textAlign = TextAlignOption.CENTER.name,
                    x = 0.0,
                    y = -0.22,
                    scale = 1.0
                )
            ),
            pollQuestion = "Bu akşamki plan hangisi?",
            pollOptions = listOf("☕ Kahve & Sohbet", "🎬 Film Keyfi")
        ),
        StatusDesignTemplate(
            id = "tpl_coffee",
            title = "Günlük Mod",
            subtitle = "Sıcak tonlarda kahve & mod kartı",
            bgHex = "#F97316",
            overlays = listOf(
                StatusOverlayItem(
                    id = "tpl_c_1_$nowTs",
                    kind = "EMOJI",
                    text = "☕",
                    fontSizeSp = 48L,
                    x = 0.0,
                    y = -0.14,
                    scale = 1.15
                ),
                StatusOverlayItem(
                    id = "tpl_c_2_$nowTs",
                    kind = "TEXT",
                    text = "Kısa bir mola zamanı",
                    fontSizeSp = 24L,
                    textColorHex = "#142D4E",
                    bgColorHex = "#FFFFFF",
                    textAlign = TextAlignOption.CENTER.name,
                    x = 0.0,
                    y = 0.06,
                    scale = 1.0
                )
            )
        ),
        StatusDesignTemplate(
            id = "tpl_announce",
            title = "Minimal Duyuru",
            subtitle = "Koyu zemin + dikkat çeken başlık",
            bgHex = "#111827",
            overlays = listOf(
                StatusOverlayItem(
                    id = "tpl_a_1_$nowTs",
                    kind = "TEXT",
                    text = "📢 DUYURU",
                    fontSizeSp = 17L,
                    textColorHex = "#FFFFFF",
                    bgColorHex = "#2878F0",
                    textAlign = TextAlignOption.CENTER.name,
                    x = 0.0,
                    y = -0.16,
                    scale = 1.0
                ),
                StatusOverlayItem(
                    id = "tpl_a_2_$nowTs",
                    kind = "TEXT",
                    text = "Buraya dokunup duyuru metnini düzenle",
                    fontSizeSp = 22L,
                    textColorHex = "#FFFFFF",
                    bgColorHex = "TRANSPARENT",
                    textAlign = TextAlignOption.CENTER.name,
                    x = 0.0,
                    y = 0.04,
                    scale = 1.0
                )
            )
        ),
        StatusDesignTemplate(
            id = "tpl_emerald",
            title = "Doğa & Enerji",
            subtitle = "Ferah zümrüt palet + not etiketi",
            bgHex = "#059669",
            overlays = listOf(
                StatusOverlayItem(
                    id = "tpl_e_1_$nowTs",
                    kind = "TEXT",
                    text = "🌿 Bugün her şey yolunda",
                    fontSizeSp = 22L,
                    textColorHex = "#FFFFFF",
                    bgColorHex = "#000000",
                    textAlign = TextAlignOption.CENTER.name,
                    x = 0.0,
                    y = 0.0,
                    scale = 1.0
                )
            )
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatusDesignTemplateSheet(
    onApplyTemplate: (StatusDesignTemplate) -> Unit,
    onDismiss: () -> Unit
) {
    val templates = remember { buildStatusDesignTemplates() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        properties = nonDismissingModalSheetProperties()
    ) {
        ModalSheetImeBackHandler(onDismiss = onDismiss)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PrimaryBlue)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Hazır Tasarım Şablonları",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tek dokunuşla uyumlu arka plan ve yazı düzeni uygula",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                }
            }

            templates.forEach { tpl ->
                val bg = parseColorSafe(tpl.bgHex, PrimaryBlue)
                Surface(
                    onClick = {
                        onApplyTemplate(tpl)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, bg.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("status_template_${tpl.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 48.dp, height = 64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tpl.overlays.firstOrNull()?.text?.take(8).orEmpty(),
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                modifier = Modifier.padding(3.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tpl.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = tpl.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Uygula",
                            style = MaterialTheme.typography.labelLarge,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatusLayersSheet(
    overlays: List<StatusOverlayItem>,
    selectedOverlayId: String?,
    hasPoll: Boolean,
    pollQuestion: String,
    isPollSelected: Boolean,
    hasMusic: Boolean,
    musicTitle: String,
    isMusicSelected: Boolean,
    onSelectOverlay: (String) -> Unit,
    onEditOverlay: (StatusOverlayItem) -> Unit,
    onBringOverlayFront: (String) -> Unit,
    onDuplicateOverlay: (StatusOverlayItem) -> Unit,
    onDeleteOverlay: (String) -> Unit,
    onSelectPoll: () -> Unit,
    onEditPoll: () -> Unit,
    onDeletePoll: () -> Unit,
    onSelectMusic: () -> Unit,
    onEditMusic: () -> Unit,
    onDeleteMusic: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        properties = nonDismissingModalSheetProperties()
    ) {
        ModalSheetImeBackHandler(onDismiss = onDismiss)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, tint = PrimaryBlue)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Tasarım Katmanları",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Öğeleri seçin, düzenleyin veya öne getirin",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                }
            }

            if (overlays.isEmpty() && !hasPoll && !hasMusic) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tuvalde henüz katman yok. Alt menüden metin, çıkartma, emoji, anket veya müzik ekleyebilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            if (hasMusic) {
                Surface(
                    onClick = {
                        onSelectMusic()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isMusicSelected) PrimaryBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        1.dp,
                        if (isMusicSelected) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = PurpleAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Müzik Çıkartması", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(musicTitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onEditMusic(); onDismiss() }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Düzenle", tint = PrimaryBlue)
                        }
                        IconButton(onClick = onDeleteMusic) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Sil", tint = ErrorRed)
                        }
                    }
                }
            }

            if (hasPoll) {
                Surface(
                    onClick = {
                        onSelectPoll()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isPollSelected) PrimaryBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        1.dp,
                        if (isPollSelected) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Poll, contentDescription = null, tint = PrimaryBlue)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Anket", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(pollQuestion, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onEditPoll(); onDismiss() }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Düzenle", tint = PrimaryBlue)
                        }
                        IconButton(onClick = onDeletePoll) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Sil", tint = ErrorRed)
                        }
                    }
                }
            }

            overlays.asReversed().forEachIndexed { revIdx, item ->
                val isSelected = item.id == selectedOverlayId
                val kindTitle = when (item.kind) {
                    "EMOJI" -> "Emoji"
                    "GIF" -> "GIF Çıkartması"
                    else -> "Metin / Etiket"
                }
                val previewLabel = when (item.kind) {
                    "GIF" -> "Animasyonlu GIF"
                    else -> item.text
                }
                Surface(
                    onClick = {
                        onSelectOverlay(item.id)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) PrimaryBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(kindTitle, style = MaterialTheme.typography.labelSmall, color = PrimaryBlue, fontWeight = FontWeight.Bold)
                            Text(previewLabel, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (revIdx > 0) {
                            IconButton(onClick = { onBringOverlayFront(item.id) }) {
                                Icon(Icons.Rounded.VerticalAlignTop, contentDescription = "Öne al", tint = Turquoise)
                            }
                        }
                        if (item.kind == "TEXT") {
                            IconButton(onClick = { onEditOverlay(item); onDismiss() }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Düzenle", tint = PrimaryBlue)
                            }
                        }
                        IconButton(onClick = { onDuplicateOverlay(item) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Çoğalt")
                        }
                        IconButton(onClick = { onDeleteOverlay(item.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Sil", tint = ErrorRed)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

