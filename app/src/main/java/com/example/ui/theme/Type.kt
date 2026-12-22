package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val InterFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold)
)

val MiceFamily = FontFamily(
    Font(R.font.mice_font, FontWeight.Normal),
    Font(R.font.mice_font, FontWeight.Medium),
    Font(R.font.mice_font, FontWeight.SemiBold),
    Font(R.font.mice_font, FontWeight.Bold)
)

fun buildImaChatTypography(
    scaleMultiplier: Float = 1.0f,
    useMiceFont: Boolean = false
): Typography {
    val displayFont = if (useMiceFont) MiceFamily else PlusJakartaSansFamily
    val bodyFont = if (useMiceFont) MiceFamily else InterFamily
    val extraSpacing = if (useMiceFont) 0.4f else 0f
    return Typography(
        displaySmall = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = (32f * scaleMultiplier).sp,
            lineHeight = (40f * scaleMultiplier).sp,
            letterSpacing = (if (useMiceFont) 0.4f else -0.5f).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = (24f * scaleMultiplier).sp,
            lineHeight = (32f * scaleMultiplier).sp,
            letterSpacing = (if (useMiceFont) 0.35f else -0.25f).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = (20f * scaleMultiplier).sp,
            lineHeight = (28f * scaleMultiplier).sp,
            letterSpacing = extraSpacing.sp
        ),
        titleLarge = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18f * scaleMultiplier).sp,
            lineHeight = (24f * scaleMultiplier).sp,
            letterSpacing = extraSpacing.sp
        ),
        titleMedium = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16f * scaleMultiplier).sp,
            lineHeight = (22f * scaleMultiplier).sp,
            letterSpacing = extraSpacing.sp
        ),
        titleSmall = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.Medium,
            fontSize = (14f * scaleMultiplier).sp,
            lineHeight = (20f * scaleMultiplier).sp,
            letterSpacing = extraSpacing.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * scaleMultiplier).sp,
            lineHeight = (22f * scaleMultiplier).sp,
            letterSpacing = extraSpacing.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = (14f * scaleMultiplier).sp,
            lineHeight = (20f * scaleMultiplier).sp,
            letterSpacing = extraSpacing.sp
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = (12f * scaleMultiplier).sp,
            lineHeight = (16f * scaleMultiplier).sp,
            letterSpacing = extraSpacing.sp
        ),
        labelLarge = TextStyle(
            fontFamily = displayFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14f * scaleMultiplier).sp,
            lineHeight = (20f * scaleMultiplier).sp,
            letterSpacing = extraSpacing.sp
        ),
        labelMedium = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Medium,
            fontSize = (12f * scaleMultiplier).sp,
            lineHeight = (16f * scaleMultiplier).sp,
            letterSpacing = extraSpacing.sp
        ),
        labelSmall = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Medium,
            fontSize = (11f * scaleMultiplier).sp,
            lineHeight = (14f * scaleMultiplier).sp,
            letterSpacing = extraSpacing.sp
        )
    )
}
