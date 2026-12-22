package com.example.features.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.util.SpecialDayKind
import com.example.core.util.SpecialDayResolver
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.NewYearGoldDark
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.SnowFrostCyanLight
import com.example.ui.theme.SnowIcePrimaryLight
import com.example.ui.theme.Turquoise
import kotlinx.coroutines.delay

/**
 * Tracks the current local calendar date key (YYYY-MM-DD) and updates automatically
 * when resuming the app or crossing midnight, so special-day banners and themes
 * appear and disappear promptly without restarting.
 */
@Composable
fun rememberTodaySpecialDayKey(): String {
    var todayKey by remember { mutableStateOf(SpecialDayResolver.todayKey()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val latest = SpecialDayResolver.todayKey()
                if (latest != todayKey) {
                    todayKey = latest
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(todayKey) {
        delay(SpecialDayResolver.millisUntilNextMidnight())
        val latest = SpecialDayResolver.todayKey()
        if (latest != todayKey) {
            todayKey = latest
        }
    }

    return todayKey
}

@Composable
fun ChatSpecialDayBanner(
    modifier: Modifier = Modifier,
    dayKey: String = rememberTodaySpecialDayKey()
) {
    val greeting = remember(dayKey) { SpecialDayResolver.resolveToday() } ?: return
    val baseSurface = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)

    val (containerBrush, borderColor, textColor) = when (greeting.kind) {
        SpecialDayKind.NATIONAL -> Triple(
            Brush.horizontalGradient(
                listOf(
                    ErrorRed.copy(alpha = 0.11f).compositeOver(baseSurface),
                    ErrorRed.copy(alpha = 0.07f).compositeOver(baseSurface)
                )
            ),
            ErrorRed.copy(alpha = 0.28f),
            MaterialTheme.colorScheme.onSurface
        )
        SpecialDayKind.MEMORIAL -> Triple(
            Brush.horizontalGradient(
                listOf(
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f).compositeOver(baseSurface),
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f).compositeOver(baseSurface)
                )
            ),
            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        SpecialDayKind.RELIGIOUS -> Triple(
            Brush.horizontalGradient(
                listOf(
                    Turquoise.copy(alpha = 0.12f).compositeOver(baseSurface),
                    Turquoise.copy(alpha = 0.08f).compositeOver(baseSurface)
                )
            ),
            Turquoise.copy(alpha = 0.32f),
            MaterialTheme.colorScheme.onSurface
        )
        SpecialDayKind.SPECIAL -> Triple(
            Brush.horizontalGradient(
                listOf(
                    PurpleAccent.copy(alpha = 0.11f).compositeOver(baseSurface),
                    Turquoise.copy(alpha = 0.09f).compositeOver(baseSurface)
                )
            ),
            PurpleAccent.copy(alpha = 0.30f),
            MaterialTheme.colorScheme.onSurface
        )
        SpecialDayKind.NEW_YEAR -> Triple(
            Brush.horizontalGradient(
                listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f).compositeOver(baseSurface),
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f).compositeOver(baseSurface),
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f).compositeOver(baseSurface)
                )
            ),
            MaterialTheme.colorScheme.primary.copy(alpha = 0.40f),
            MaterialTheme.colorScheme.onSurface
        )
        SpecialDayKind.ANNIVERSARY -> Triple(
            Brush.horizontalGradient(
                listOf(
                    PrimaryBlue.copy(alpha = 0.14f).compositeOver(baseSurface),
                    PurpleAccent.copy(alpha = 0.13f).compositeOver(baseSurface),
                    NewYearGoldDark.copy(alpha = 0.14f).compositeOver(baseSurface)
                )
            ),
            NewYearGoldDark.copy(alpha = 0.45f),
            MaterialTheme.colorScheme.onSurface
        )
    }

    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color.Transparent,
            border = BorderStroke(0.9.dp, borderColor),
            shape = shape,
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("special_day_banner")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(containerBrush),
                contentAlignment = Alignment.Center
            ) {
                if (greeting.kind == SpecialDayKind.NEW_YEAR || greeting.kind == SpecialDayKind.ANNIVERSARY) {
                    val leftPrimary = if (greeting.kind == SpecialDayKind.ANNIVERSARY) PrimaryBlue else SnowIcePrimaryLight
                    val rightAccent = if (greeting.kind == SpecialDayKind.ANNIVERSARY) PurpleAccent else SnowFrostCyanLight
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawCircle(
                            color = leftPrimary.copy(alpha = 0.48f),
                            radius = 3.dp.toPx(),
                            center = Offset(16.dp.toPx(), size.height * 0.32f)
                        )
                        drawCircle(
                            color = NewYearGoldDark.copy(alpha = 0.58f),
                            radius = 2.4.dp.toPx(),
                            center = Offset(27.dp.toPx(), size.height * 0.68f)
                        )
                        drawCircle(
                            color = rightAccent.copy(alpha = 0.48f),
                            radius = 2.8.dp.toPx(),
                            center = Offset(size.width - 16.dp.toPx(), size.height * 0.34f)
                        )
                        drawCircle(
                            color = NewYearGoldDark.copy(alpha = 0.58f),
                            radius = 2.2.dp.toPx(),
                            center = Offset(size.width - 28.dp.toPx(), size.height * 0.70f)
                        )
                    }
                }
                Text(
                    text = greeting.message,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = textColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}
