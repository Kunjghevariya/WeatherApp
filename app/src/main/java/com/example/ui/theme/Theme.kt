package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = RefNightAccent,
    onPrimary = RefNightTop,
    primaryContainer = RefNightLower,
    onPrimaryContainer = RefNightText,
    secondary = RefDaySkyMiddle,
    onSecondary = RefNightTop,
    background = RefNightTop,
    onBackground = RefNightText,
    surface = RefNightMid,
    onSurface = RefNightText,
    surfaceVariant = RefNightLower,
    onSurfaceVariant = RefNightTextSecondary,
    outline = Color(0xFF476082),
    outlineVariant = Color(0xFF2B4163),
    error = DangerRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = RefDayAccent,
    onPrimary = Color.White,
    primaryContainer = RefDaySelectedChipBg,
    onPrimaryContainer = RefDayCardText,
    secondary = RefDaySkyMiddle,
    onSecondary = Color.White,
    background = RefDayCardSurface,
    onBackground = RefDayCardText,
    surface = RefDayCardSurface,
    onSurface = RefDayCardText,
    surfaceVariant = Color(0xFFDFEEF4),
    onSurfaceVariant = RefDayCardTextSecondary,
    outline = Color(0xFFB7D1DF),
    outlineVariant = Color(0xFFD5E6EF),
    error = DangerRed,
    onError = Color.White
)

@Immutable
data class WeatherFlowTokens(
    val isDark: Boolean = false,
    val highContrast: Boolean = false,
    val cardStyle: String = "atmospheric",
    val cardSurface: Color = RefDayCardSurface.copy(alpha = 0.90f),
    val cardSurfaceElevated: Color = Color(0xFFF6FAFC).copy(alpha = 0.95f),
    val cardSubtleSurface: Color = Color(0xFFE0EFF5).copy(alpha = 0.72f),
    val cardBorder: Color = Color.White.copy(alpha = 0.50f),
    val exploreCardSurface: Color = ExploreCardDaySurface.copy(alpha = 0.86f),
    val exploreCardText: Color = Color.White,
    val exploreCardTextSecondary: Color = Color(0xFFDCEAF2),
    val exploreSliderActive: Color = RefDaySunGlow,
    val textPrimary: Color = RefDayCardText,
    val textSecondary: Color = RefDayCardTextSecondary,
    val textTertiary: Color = RefDayCardTextTertiary,
    val heroTextPrimary: Color = Color.White,
    val heroTextSecondary: Color = Color.White.copy(alpha = 0.90f),
    val accent: Color = RefDayAccent,
    val onAccent: Color = Color.White,
    val accentSoft: Color = RefDayAccent.copy(alpha = 0.14f),
    val selectedChipBg: Color = RefDayAccent,
    val selectedChipContent: Color = Color.White,
    val unselectedChipBg: Color = RefDayCardSurface.copy(alpha = 0.88f),
    val unselectedChipContent: Color = RefDayCardText,
    val navBarSurface: Color = RefDayCardSurface.copy(alpha = 0.96f),
    val navSelectedIndicator: Color = RefDaySelectedChipBg,
    val navSelectedContent: Color = RefDayCardText,
    val navUnselectedContent: Color = RefDayCardTextSecondary,
    val divider: Color = RefDayCardText.copy(alpha = 0.10f),
    val sheetSurface: Color = RefDayCardSurface
)

@Immutable
data class WeatherFlowSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 24.dp,
    val xxxl: Dp = 32.dp,
    val screenHorizontal: Dp = 16.dp,
    val cardPadding: Dp = 14.dp,
    val cardSpacing: Dp = 12.dp,
    val cardRadius: Dp = 20.dp,
    val heroCardRadius: Dp = 22.dp,
    val tileRadius: Dp = 16.dp,
    val minTouchTarget: Dp = 48.dp
)

val LocalWeatherFlowTokens = staticCompositionLocalOf { WeatherFlowTokens() }
val LocalWeatherFlowSpacing = staticCompositionLocalOf { WeatherFlowSpacing() }

object WeatherFlowThemeTokens {
    val colors: WeatherFlowTokens
        @Composable get() = LocalWeatherFlowTokens.current
    val spacing: WeatherFlowSpacing
        @Composable get() = LocalWeatherFlowSpacing.current
}

@Composable
fun WeatherFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    highContrast: Boolean = false,
    cardStyle: String = "atmospheric",
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val tokens = when {
        cardStyle == "oled" -> WeatherFlowTokens(
            isDark = true,
            highContrast = highContrast,
            cardStyle = cardStyle,
            cardSurface = Color(0xFF0A101B).copy(alpha = if (highContrast) 0.98f else 0.92f),
            cardSurfaceElevated = Color(0xFF111A2B).copy(alpha = 0.96f),
            cardSubtleSurface = Color.White.copy(alpha = 0.08f),
            cardBorder = Color.White.copy(alpha = if (highContrast) 0.34f else 0.16f),
            exploreCardSurface = Color(0xFF0E1829).copy(alpha = 0.92f),
            exploreCardText = RefNightText,
            exploreCardTextSecondary = RefNightTextSecondary,
            exploreSliderActive = RefDaySunGlow,
            textPrimary = RefNightText,
            textSecondary = RefNightTextSecondary,
            textTertiary = if (highContrast) RefNightTextSecondary else RefNightTextTertiary,
            heroTextPrimary = Color.White,
            heroTextSecondary = Color.White.copy(alpha = 0.90f),
            accent = RefNightAccent,
            onAccent = RefNightTop,
            accentSoft = RefNightAccent.copy(alpha = 0.20f),
            selectedChipBg = RefNightAccent,
            selectedChipContent = RefNightTop,
            unselectedChipBg = Color(0xFF141E30),
            unselectedChipContent = RefNightText,
            navBarSurface = Color(0xFF060A12).copy(alpha = 0.96f),
            navSelectedIndicator = RefNightSelectedChipBg,
            navSelectedContent = RefNightText,
            navUnselectedContent = RefNightTextTertiary,
            divider = Color.White.copy(alpha = 0.12f),
            sheetSurface = Color(0xFF0C1422)
        )
        darkTheme -> WeatherFlowTokens(
            isDark = true,
            highContrast = highContrast,
            cardStyle = cardStyle,
            cardSurface = RefNightMid.copy(alpha = if (highContrast) 0.94f else if (cardStyle == "compact") 0.90f else 0.80f),
            cardSurfaceElevated = Color(0xFF2B4268).copy(alpha = 0.90f),
            cardSubtleSurface = RefNightTop.copy(alpha = 0.52f),
            cardBorder = if (cardStyle == "compact" && !highContrast) Color.Transparent
            else Color.White.copy(alpha = if (highContrast) 0.34f else 0.15f),
            exploreCardSurface = ExploreCardNightSurface.copy(alpha = 0.88f),
            exploreCardText = RefNightText,
            exploreCardTextSecondary = RefNightTextSecondary,
            exploreSliderActive = RefDaySunGlow,
            textPrimary = RefNightText,
            textSecondary = RefNightTextSecondary,
            textTertiary = if (highContrast) RefNightTextSecondary else RefNightTextTertiary,
            heroTextPrimary = Color.White,
            heroTextSecondary = Color.White.copy(alpha = 0.90f),
            accent = RefNightAccent,
            onAccent = RefNightTop,
            accentSoft = RefNightAccent.copy(alpha = 0.20f),
            selectedChipBg = RefNightAccent,
            selectedChipContent = RefNightTop,
            unselectedChipBg = RefNightMid.copy(alpha = 0.88f),
            unselectedChipContent = RefNightText,
            navBarSurface = RefNightTop.copy(alpha = 0.95f),
            navSelectedIndicator = RefNightSelectedChipBg,
            navSelectedContent = RefNightText,
            navUnselectedContent = RefNightTextTertiary,
            divider = Color.White.copy(alpha = 0.12f),
            sheetSurface = RefNightMid
        )
        else -> WeatherFlowTokens(
            // Screenshot 4 Daytime / Sunrise / Sunset soft light atmospheric theme
            isDark = false,
            highContrast = highContrast,
            cardStyle = cardStyle,
            cardSurface = RefDayCardSurface.copy(alpha = if (highContrast) 0.97f else if (cardStyle == "compact") 0.94f else 0.90f),
            cardSurfaceElevated = Color(0xFFF6FAFC).copy(alpha = 0.96f),
            cardSubtleSurface = Color(0xFFDCECF3).copy(alpha = 0.72f),
            cardBorder = if (cardStyle == "compact" && !highContrast) Color.Transparent
            else Color.White.copy(alpha = if (highContrast) 0.85f else 0.52f),
            exploreCardSurface = ExploreCardDaySurface.copy(alpha = if (highContrast) 0.94f else 0.86f),
            exploreCardText = Color.White,
            exploreCardTextSecondary = Color(0xFFDCEAF2),
            exploreSliderActive = RefDaySunGlow,
            textPrimary = RefDayCardText,
            textSecondary = if (highContrast) RefDayCardText else RefDayCardTextSecondary,
            textTertiary = if (highContrast) RefDayCardTextSecondary else RefDayCardTextTertiary,
            heroTextPrimary = Color.White,
            heroTextSecondary = Color.White.copy(alpha = 0.92f),
            accent = RefDayAccent,
            onAccent = Color.White,
            accentSoft = RefDayAccent.copy(alpha = 0.14f),
            selectedChipBg = RefDayAccent,
            selectedChipContent = Color.White,
            unselectedChipBg = RefDayCardSurface.copy(alpha = 0.90f),
            unselectedChipContent = RefDayCardText,
            navBarSurface = RefDayCardSurface.copy(alpha = 0.96f),
            navSelectedIndicator = RefDaySelectedChipBg,
            navSelectedContent = RefDayCardText,
            navUnselectedContent = RefDayCardTextSecondary,
            divider = RefDayCardText.copy(alpha = 0.10f),
            sheetSurface = RefDayCardSurface
        )
    }

    CompositionLocalProvider(
        LocalWeatherFlowTokens provides tokens,
        LocalWeatherFlowSpacing provides WeatherFlowSpacing()
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
