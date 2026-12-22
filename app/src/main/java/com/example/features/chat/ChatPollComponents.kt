package com.example.features.chat

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.ChatMessage
import com.example.ui.components.ImeDismissOnBackEffect
import com.example.ui.components.imeAwareModalSheetProperties
import com.example.ui.components.verticalScrollbar
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.delay
import java.util.Locale

private data class PollDurationChoice(
    val minutes: Int?,
    val labelProvider: (com.example.core.i18n.AppStrings) -> String
)

private val pollDurationOptions = listOf(
    PollDurationChoice(null) { it.durationUnlimited },
    PollDurationChoice(15) { it.duration15Min },
    PollDurationChoice(60) { it.duration1Hour },
    PollDurationChoice(24 * 60) { it.duration24Hours },
    PollDurationChoice(7 * 24 * 60) { it.duration7Days }
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreatePollSheet(
    onDismiss: () -> Unit,
    onCreatePoll: (question: String, options: List<String>, allowMultiple: Boolean, durationMinutes: Int?) -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()

    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    var allowMultiple by remember { mutableStateOf(false) }
    var selectedDurationMinutes by remember { mutableStateOf<Int?>(null) }
    var focusedOptionIdx by remember { mutableStateOf(-1) }

    val cleanedOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val canSubmit = question.trim().isNotEmpty() && cleanedOptions.size >= 2

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        properties = imeAwareModalSheetProperties(),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        ImeDismissOnBackEffect()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScrollbar(scrollState)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sleek Gradient Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(PrimaryBlue, PurpleAccent))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Poll,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = strings.createPollTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (allowMultiple) strings.multiChoice else strings.singleChoice,
                            style = MaterialTheme.typography.labelMedium,
                            color = PrimaryBlue
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.close)
                }
            }

            // Question Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = strings.pollQuestionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = question,
                        onValueChange = { if (it.length <= 280) question = it },
                        placeholder = { Text("${strings.pollQuestionLabel}...") },
                        minLines = 2,
                        maxLines = 4,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("poll_question_input")
                    )
                }
            }

            // Options Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.pollOptionsLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${options.size}/8",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    options.forEachIndexed { idx, value ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(PrimaryBlue.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue
                                )
                            }
                            OutlinedTextField(
                                value = value,
                                onValueChange = { if (it.length <= 100) options[idx] = it },
                                placeholder = { Text("${strings.pollOptionsLabel} ${idx + 1}") },
                                singleLine = true,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Next),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("poll_option_input_$idx")
                            )
                            if (options.size > 2) {
                                IconButton(
                                    onClick = { options.removeAt(idx) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = strings.delete,
                                        tint = ErrorRed
                                    )
                                }
                            }
                        }
                    }

                    if (options.size < 8) {
                        OutlinedButton(
                            onClick = { options.add("") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("poll_add_option_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.addOption)
                        }
                    }
                }
            }

            // Voting Mode Selector (Single vs Multiple)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.pollModeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PollModeCard(
                            title = strings.singleChoice,
                            icon = Icons.Rounded.RadioButtonChecked,
                            selected = !allowMultiple,
                            onClick = { allowMultiple = false },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("poll_mode_single")
                        )
                        PollModeCard(
                            title = strings.multiChoice,
                            icon = Icons.Rounded.DoneAll,
                            selected = allowMultiple,
                            onClick = { allowMultiple = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("poll_mode_multi")
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = Turquoise,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.pollDurationLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pollDurationOptions.forEach { choice ->
                            val selected = selectedDurationMinutes == choice.minutes
                            FilterChip(
                                selected = selected,
                                onClick = { selectedDurationMinutes = choice.minutes },
                                label = { Text(choice.labelProvider(strings)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryBlue.copy(alpha = 0.18f),
                                    selectedLabelColor = PrimaryBlue
                                )
                            )
                        }
                    }
                }
            }

            // Submit Button
            Button(
                onClick = {
                    onCreatePoll(question.trim(), cleanedOptions, allowMultiple, selectedDurationMinutes)
                },
                enabled = canSubmit,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("poll_publish_button")
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.publish,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PollModeCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) PrimaryBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) PrimaryBlue else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PollMessageCard(
    message: ChatMessage,
    currentUid: String,
    isMine: Boolean,
    contentColor: Color,
    onVoteOption: (Int) -> Unit
) {
    val strings = LocalAppStrings.current
    var nowMs by remember(message.id, message.pollExpiresAt) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(message.id, message.pollExpiresAt) {
        while (message.pollExpiresAt != null) {
            nowMs = System.currentTimeMillis()
            if (nowMs >= message.pollExpiresAt.toDate().time) break
            delay(15_000L)
        }
    }

    val expiresAtMs = message.pollExpiresAt?.toDate()?.time
    val isExpired = expiresAtMs != null && nowMs >= expiresAtMs

    val parsedVotesByUser: Map<String, Set<Int>> = remember(message.pollVotes) {
        message.pollVotes.mapValues { (_, raw) ->
            raw.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
        }
    }
    val myVotes: Set<Int> = parsedVotesByUser[currentUid].orEmpty()
    val totalOptionSelections = parsedVotesByUser.values.sumOf { it.size }.coerceAtLeast(1)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Question + Badges
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Poll,
                contentDescription = null,
                tint = if (isMine) Color.White else PrimaryBlue,
                modifier = Modifier.size(18.dp)
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = contentColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = if (message.pollAllowMultiple) strings.multiChoice else strings.singleChoice,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            if (expiresAtMs != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isExpired) ErrorRed.copy(alpha = 0.22f) else contentColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (isExpired) strings.pollExpired else formatRemainingDuration(expiresAtMs - nowMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isExpired && !isMine) ErrorRed else contentColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Text(
            text = message.pollQuestion,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = contentColor
        )

        message.pollOptions.forEachIndexed { idx, opt ->
            val count = parsedVotesByUser.values.count { idx in it }
            val fractionTarget = if (parsedVotesByUser.isEmpty()) 0f else count.toFloat() / totalOptionSelections.toFloat()
            val animatedFraction by animateFloatAsState(targetValue = fractionTarget, label = "poll_opt_$idx")
            val isSelected = idx in myVotes
            val percent = if (parsedVotesByUser.isEmpty()) 0 else ((count * 100f) / totalOptionSelections).toInt()

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) {
                    if (isMine) Color.White.copy(alpha = 0.24f) else PrimaryBlue.copy(alpha = 0.14f)
                } else {
                    contentColor.copy(alpha = 0.10f)
                },
                border = if (isSelected) {
                    BorderStroke(1.2.dp, if (isMine) Color.White.copy(alpha = 0.7f) else PrimaryBlue)
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !isExpired) { onVoteOption(idx) }
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = when {
                                    message.pollAllowMultiple && isSelected -> Icons.Rounded.CheckBox
                                    message.pollAllowMultiple -> Icons.Rounded.CheckBoxOutlineBlank
                                    isSelected -> Icons.Rounded.RadioButtonChecked
                                    else -> Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                tint = if (isSelected && !isMine) PrimaryBlue else contentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = opt,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = contentColor
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$count ${strings.votesLabel} ($percent%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.9f)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { animatedFraction },
                        color = if (isMine) Turquoise else PrimaryBlue,
                        trackColor = contentColor.copy(alpha = 0.18f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }

        Text(
            text = "${message.pollVotes.size} ${strings.votesLabel}",
            style = MaterialTheme.typography.labelSmall,
            color = contentColor.copy(alpha = 0.78f)
        )
    }
}

private fun formatRemainingDuration(remainingMs: Long): String {
    val totalMinutes = (remainingMs / 60_000L).coerceAtLeast(1L)
    val days = totalMinutes / (24 * 60)
    val hours = (totalMinutes % (24 * 60)) / 60
    val mins = totalMinutes % 60
    return when {
        days > 0 -> String.format(Locale.getDefault(), "%dg %ds", days, hours)
        hours > 0 -> String.format(Locale.getDefault(), "%ds %ddk", hours, mins)
        else -> String.format(Locale.getDefault(), "%d dk", mins)
    }
}
