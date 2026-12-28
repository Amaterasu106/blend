package com.nudge.edge.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nudge.edge.data.AppThemeMode

@Immutable
data class NudgeColors(
    val bg: Color,
    val card: Color,
    val pill: Color,
    val text: Color,
    val muted: Color,
    val border: Color,
    val accent: Color,
    val accentFg: Color,
    val ok: Color,
    val okBg: Color,
    val isDark: Boolean
)

/** Strict pure OLED black & white monochrome palette. */
val DarkNudgeColors = NudgeColors(
    bg = Color(0xFF000000),
    card = Color(0xFF0E0E0E),
    pill = Color(0xFF1C1C1C),
    text = Color(0xFFFFFFFF),
    muted = Color(0xFF8E8E8E),
    border = Color(0x28FFFFFF),
    accent = Color(0xFFFFFFFF),
    accentFg = Color(0xFF000000),
    ok = Color(0xFFFFFFFF),
    okBg = Color(0x22FFFFFF),
    isDark = true
)

/** Strict pure white & black monochrome palette. */
val LightNudgeColors = NudgeColors(
    bg = Color(0xFFFFFFFF),
    card = Color(0xFFF4F4F4),
    pill = Color(0xFFE5E5E5),
    text = Color(0xFF000000),
    muted = Color(0xFF5A5A5A),
    border = Color(0x26000000),
    accent = Color(0xFF000000),
    accentFg = Color(0xFFFFFFFF),
    ok = Color(0xFF000000),
    okBg = Color(0x18000000),
    isDark = false
)

val LocalNudgeColors = staticCompositionLocalOf { DarkNudgeColors }

private val DarkScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    background = Color.Black,
    surface = Color(0xFF0E0E0E),
    onBackground = Color.White,
    onSurface = Color.White
)

private val LightScheme = lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    background = Color.White,
    surface = Color(0xFFF4F4F4),
    onBackground = Color.Black,
    onSurface = Color.Black
)

private val NudgeTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
)

@Composable
fun NudgeEdgeTheme(
    appThemeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val useDark = when (appThemeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }
    val palette = if (useDark) DarkNudgeColors else LightNudgeColors
    val scheme = if (useDark) DarkScheme else LightScheme

    CompositionLocalProvider(LocalNudgeColors provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = NudgeTypography,
            content = content
        )
    }
}
