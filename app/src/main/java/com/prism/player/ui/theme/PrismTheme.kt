package com.prism.player.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val label: String) {
    DARK("深色沉浸"),
    LIGHT("浅色冰雾"),
    SYSTEM("跟随系统")
}

enum class VisualStyle(val label: String) {
    ICE_MIST("浅色冰雾"),
    PURE_GLASS("纯通透玻璃")
}

val LocalIsDarkTheme = compositionLocalOf { true }
val LocalVisualStyle = compositionLocalOf { VisualStyle.ICE_MIST }

object PrismColors {
    val Background = Color(0xFF06080E)
    val Surface = Color(0xFF0D111C)
    val SurfaceElevated = Color(0xFF141A29)
    val LightBackground = Color(0xFFF3F5F9)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceElevated = Color(0xFFEAEEF5)

    val AccentBlue = Color(0xFF3B82F6)
    val AccentBlueLight = Color(0xFF007AFF)
    val AccentViolet = Color(0xFFA78BFA)
    val AccentCyan = Color(0xFF38BDF8)
    val Success = Color(0xFF34D399)
    val Warning = Color(0xFFFBBF24)
    val Danger = Color(0xFFF87171)

    val TextPrimary = Color(0xFFF5F7FF)
    val TextSecondary = Color(0xB3C7D2E8)
    val TextMuted = Color(0x7394A3B8)
    val GlassTintDark = Color(0x520E1422)
}

private val PrismDarkColorScheme = darkColorScheme(
    primary = PrismColors.AccentBlue,
    secondary = PrismColors.AccentViolet,
    tertiary = PrismColors.AccentCyan,
    background = PrismColors.Background,
    surface = PrismColors.Surface,
    surfaceVariant = PrismColors.SurfaceElevated,
    onPrimary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFF080512),
    onBackground = PrismColors.TextPrimary,
    onSurface = PrismColors.TextPrimary,
    onSurfaceVariant = PrismColors.TextSecondary,
    error = PrismColors.Danger
)

private val PrismLightColorScheme = lightColorScheme(
    primary = PrismColors.AccentBlueLight,
    secondary = Color(0xFF6366F1),
    tertiary = Color(0xFF0EA5E9),
    background = PrismColors.LightBackground,
    surface = PrismColors.LightSurface,
    surfaceVariant = PrismColors.LightSurfaceElevated,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF111827),
    onSurface = Color(0xFF111827),
    onSurfaceVariant = Color(0xFF4B5563),
    error = Color(0xFFDC2626)
)

@Composable
fun PrismTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    visualStyle: VisualStyle = VisualStyle.ICE_MIST,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    CompositionLocalProvider(
        LocalIsDarkTheme provides isDark,
        LocalVisualStyle provides visualStyle
    ) {
        MaterialTheme(
            colorScheme = if (isDark) PrismDarkColorScheme else PrismLightColorScheme,
            content = content
        )
    }
}
