package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.core.model.FontScaleOption
import com.example.core.model.ThemeMode
import com.example.core.util.SpecialDayResolver

val LocalIsNewYearSnowTheme = staticCompositionLocalOf { false }

private val ImaChatLightColorScheme = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = PrimaryBlueContainer,
    onPrimaryContainer = DeepNavy,
    secondary = Turquoise,
    onSecondary = DeepNavy,
    secondaryContainer = TurquoiseContainer,
    onSecondaryContainer = DeepNavy,
    tertiary = PurpleAccent,
    onTertiary = Color.White,
    tertiaryContainer = PurpleContainer,
    onTertiaryContainer = DeepNavy,
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color(0xFFF5F7FA),
    surfaceContainerLow = Color(0xFFEDF1F6),
    surfaceContainer = Color(0xFFE5EAF2),
    surfaceContainerHigh = Color(0xFFDDE3EC),
    surfaceContainerHighest = Color(0xFFD5DCE7),
    outline = Color(0xFFC4CFDE),
    outlineVariant = Color(0xFFD4DDE9),
    error = ErrorRed,
    onError = Color(0xFFF7F9FC)
)

private val ImaChatDarkColorScheme = darkColorScheme(
    primary = PrimaryBlueDarkMode,
    onPrimary = Color.White,
    primaryContainer = PrimaryBlueContainerDark,
    onPrimaryContainer = Color(0xFFDCEBFF),
    secondary = TurquoiseDarkMode,
    onSecondary = DarkBackground,
    secondaryContainer = TurquoiseContainerDark,
    onSecondaryContainer = Color(0xFFD6FAF8),
    tertiary = PurpleAccentDarkMode,
    onTertiary = Color.White,
    tertiaryContainer = PurpleContainerDark,
    onTertiaryContainer = Color(0xFFECE4FF),
    background = DarkBackground,
    onBackground = TextPrimaryDark,
    surface = DarkSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = Color(0xFF161D28),
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceElevated,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = Color(0xFF38475E),
    outlineVariant = Color(0xFF283446),
    error = ErrorRedDark,
    onError = DarkBackground
)

private val ImaChatNewYearSnowLightColorScheme = lightColorScheme(
    primary = SnowIcePrimaryLight,
    onPrimary = Color.White,
    primaryContainer = SnowIceContainerLight,
    onPrimaryContainer = Color(0xFF0A2E1D),
    secondary = SnowFrostCyanLight,
    onSecondary = Color.White,
    secondaryContainer = SnowFrostContainerLight,
    onSecondaryContainer = Color(0xFF4A0E0E),
    tertiary = NewYearGoldLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF452403),
    background = SnowMistLight,
    onBackground = Color(0xFF102124),
    surface = SnowSurfaceLight,
    onSurface = Color(0xFF102124),
    surfaceVariant = SnowSurfaceVariantLight,
    onSurfaceVariant = Color(0xFF495F65),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F8FA),
    surfaceContainer = Color(0xFFEAF2F5),
    surfaceContainerHigh = Color(0xFFE0EBF0),
    surfaceContainerHighest = Color(0xFFD6E4EA),
    outline = Color(0xFFBDD0D8),
    outlineVariant = Color(0xFFD5E2E8),
    error = ErrorRed,
    onError = Color(0xFFF7F9FC)
)

private val ImaChatNewYearSnowDarkColorScheme = darkColorScheme(
    primary = SnowIcePrimaryDark,
    onPrimary = Color(0xFF05291C),
    primaryContainer = SnowIceContainerDark,
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = SnowFrostCyanDark,
    onSecondary = Color(0xFF3A0B0B),
    secondaryContainer = SnowFrostContainerDark,
    onSecondaryContainer = Color(0xFFFEE2E2),
    tertiary = NewYearGoldDark,
    onTertiary = Color(0xFF311D02),
    tertiaryContainer = Color(0xFF4B3208),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = SnowNightDark,
    onBackground = Color(0xFFF0F8F8),
    surface = SnowNightSurfaceDark,
    onSurface = Color(0xFFF0F8F8),
    surfaceVariant = SnowNightSurfaceVariantDark,
    onSurfaceVariant = Color(0xFFB3CBCF),
    surfaceContainerLowest = Color(0xFF081113),
    surfaceContainerLow = Color(0xFF0F1C1F),
    surfaceContainer = SnowNightSurfaceDark,
    surfaceContainerHigh = SnowNightSurfaceElevatedDark,
    surfaceContainerHighest = SnowNightSurfaceHighestDark,
    outline = Color(0xFF35545A),
    outlineVariant = Color(0xFF233A3F),
    error = ErrorRedDark,
    onError = SnowNightDark
)

val ImaChatShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ImaChatTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    fontScaleOption: FontScaleOption = FontScaleOption.MEDIUM,
    isNewYearSnowTheme: Boolean = remember(SpecialDayResolver.todayKey()) {
        SpecialDayResolver.isTodayNewYearSnowTheme()
    },
    useMiceFont: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val scaleMultiplier = when (fontScaleOption) {
        FontScaleOption.SMALL -> 0.90f
        FontScaleOption.MEDIUM -> 1.0f
        FontScaleOption.LARGE -> 1.14f
    }

    val colorScheme = when {
        isNewYearSnowTheme && darkTheme -> ImaChatNewYearSnowDarkColorScheme
        isNewYearSnowTheme -> ImaChatNewYearSnowLightColorScheme
        darkTheme -> ImaChatDarkColorScheme
        else -> ImaChatLightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalIsNewYearSnowTheme provides isNewYearSnowTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildImaChatTypography(scaleMultiplier, useMiceFont),
            shapes = ImaChatShapes,
            content = content
        )
    }
}
