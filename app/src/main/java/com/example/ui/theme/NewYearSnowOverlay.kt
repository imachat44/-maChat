package com.example.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class SnowflakeParticle(
    val xFraction: Float,
    val startYFraction: Float,
    val speedLoops: Int,
    val swayAmplitude: Float,
    val swayCycles: Int,
    val phase: Float,
    val radiusDp: Float,
    val alpha: Float,
    val isCrystal: Boolean
)

/**
 * Lightweight New Year overlay shown ONLY on December 31 & January 1.
 * Draws gentle falling snow and subtle top-edge festive ornament decorations
 * without intercepting touch events.
 */
@Composable
fun NewYearSnowOverlay(
    darkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val flakes = remember {
        List(30) { idx ->
            val layer = idx % 3
            SnowflakeParticle(
                xFraction = ((idx * 43 + 11) % 96 + 2) / 100f,
                startYFraction = ((idx * 31 + 5) % 100) / 100f,
                speedLoops = when (layer) {
                    0 -> 1
                    1 -> 2
                    else -> 3
                },
                swayAmplitude = 0.010f + (idx % 4) * 0.004f,
                swayCycles = 1 + (idx % 2),
                phase = idx * 0.9f,
                radiusDp = when (layer) {
                    0 -> 1.6f + (idx % 2) * 0.35f
                    1 -> 2.3f + (idx % 3) * 0.45f
                    else -> 3.2f + (idx % 2) * 0.55f
                },
                alpha = when (layer) {
                    0 -> 0.32f
                    1 -> 0.48f
                    else -> 0.65f
                },
                isCrystal = layer == 2 && idx % 2 == 0
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "new_year_snowfall")
    val cycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 26_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "snowfall_cycle"
    )

    val haloColor = if (darkTheme) Color(0xFFD1FAE5) else Color(0xFFBAE6FD)
    val crystalStrokeColor = if (darkTheme) Color.White else Color(0xFF0284C7)
    val garlandColor = if (darkTheme) {
        Color(0xFF34D399).copy(alpha = 0.42f)
    } else {
        Color(0xFF146C43).copy(alpha = 0.32f)
    }
    val ornamentColors = remember(darkTheme) {
        if (darkTheme) {
            listOf(
                Color(0xFFFBBF24), // Gold
                Color(0xFFF87171), // Crimson
                Color(0xFF34D399), // Pine
                Color(0xFFBAE6FD)  // Ice
            )
        } else {
            listOf(
                Color(0xFFD97706), // Gold
                Color(0xFFDC2626), // Crimson
                Color(0xFF15803D), // Pine
                Color(0xFF0284C7)  // Ice
            )
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("new_year_snow_overlay")
    ) {
        // Subtle top festive garland & tiny ornament lights (non-intrusive at top edge)
        val topBaseY = 4.dp.toPx()
        val sag = 10.dp.toPx()
        val segments = 6
        val segWidth = size.width / segments
        val garlandPath = Path().apply {
            moveTo(0f, topBaseY)
            for (i in 0 until segments) {
                val startX = i * segWidth
                val midX = startX + segWidth * 0.5f
                val endX = (i + 1) * segWidth
                quadraticTo(midX, topBaseY + sag, endX, topBaseY)
            }
        }
        drawPath(
            path = garlandPath,
            color = garlandColor,
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
        )

        val bulbCount = 9
        for (i in 1 until bulbCount) {
            val frac = i / bulbCount.toFloat()
            val bx = size.width * frac
            val localSegFrac = (frac * segments) % 1f
            val arcDrop = 4f * localSegFrac * (1f - localSegFrac) * sag * 0.5f
            val by = topBaseY + arcDrop + 2.dp.toPx()
            val bulbColor = ornamentColors[i % ornamentColors.size]
            val twinkle = 0.55f + 0.35f * sin(cycle * 6f * PI + i * 1.1).toFloat()
            drawCircle(
                color = bulbColor.copy(alpha = twinkle * 0.28f),
                radius = 5.5.dp.toPx(),
                center = Offset(bx, by)
            )
            drawCircle(
                color = bulbColor.copy(alpha = twinkle * 0.85f),
                radius = 2.6.dp.toPx(),
                center = Offset(bx, by)
            )
        }

        // Gentle falling snowflakes
        flakes.forEach { flake ->
            val rawY = (flake.startYFraction + cycle * flake.speedLoops) % 1.0f
            val cy = (rawY * 1.10f - 0.05f) * size.height
            val sway = sin(cycle * flake.swayCycles * 2f * PI + flake.phase).toFloat() * flake.swayAmplitude
            val cx = (flake.xFraction + sway).coerceIn(0.01f, 0.99f) * size.width
            val r = flake.radiusDp.dp.toPx()

            if (flake.isCrystal) {
                val stroke = 1.05.dp.toPx()
                val branchColor = crystalStrokeColor.copy(alpha = flake.alpha * (if (darkTheme) 0.65f else 0.42f))
                for (arm in 0 until 3) {
                    val angle = arm * (PI / 3.0) + cycle * PI * 0.5 + flake.phase * 0.2
                    val dx = (cos(angle) * r * 1.3f).toFloat()
                    val dy = (sin(angle) * r * 1.3f).toFloat()
                    drawLine(
                        color = branchColor,
                        start = Offset(cx - dx, cy - dy),
                        end = Offset(cx + dx, cy + dy),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(
                    color = Color.White.copy(alpha = flake.alpha),
                    radius = r * 0.40f,
                    center = Offset(cx, cy)
                )
            } else {
                drawCircle(
                    color = haloColor.copy(alpha = flake.alpha * (if (darkTheme) 0.30f else 0.36f)),
                    radius = r * 1.40f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.White.copy(alpha = flake.alpha),
                    radius = r * 0.82f,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}
