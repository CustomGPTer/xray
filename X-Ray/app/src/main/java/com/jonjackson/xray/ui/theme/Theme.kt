// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.jonjackson.xray.data.Accent
import com.jonjackson.xray.data.ThemeMode

/** Extra colours the Material scheme has no slot for. */
@Immutable
data class Palette(
    val accent: Color,
    val accent2: Color,
    val high: Color,
    val medium: Color,
    val low: Color,
    val ok: Color,
    val grid: Color,
    val cardBorder: Color,
    val muted: Color,
    val isDark: Boolean,
)

val LocalPalette = staticCompositionLocalOf {
    Palette(Color(0xFF2EE6C5), Color(0xFF8B7CFF), Color(0xFFFF5D73), Color(0xFFFFB547),
        Color(0xFF5AA9FF), Color(0xFF34D399), Color(0x14FFFFFF), Color(0x1FFFFFFF), Color(0xFF8A94AD), true)
}

object Ink {
    val Navy0 = Color(0xFF070B16)
    val Navy1 = Color(0xFF0C1324)
    val Navy2 = Color(0xFF121B31)
    val Navy3 = Color(0xFF1A2540)
    val Text = Color(0xFFE8ECF7)
    val TextDim = Color(0xFF9AA4BD)
    val Teal = Color(0xFF2EE6C5)
    val Violet = Color(0xFF8B7CFF)
}

fun accentColour(a: Accent): Pair<Color, Color> = when (a) {
    Accent.TEAL -> Color(0xFF2EE6C5) to Color(0xFF8B7CFF)
    Accent.VIOLET -> Color(0xFF9D8CFF) to Color(0xFF2EE6C5)
    Accent.BLUE -> Color(0xFF4EA8FF) to Color(0xFF2EE6C5)
    Accent.AMBER -> Color(0xFFFFB547) to Color(0xFFFF6FA8)
    Accent.ROSE -> Color(0xFFFF6FA8) to Color(0xFF8B7CFF)
}

private fun darkScheme(accent: Color, accent2: Color, amoled: Boolean): ColorScheme {
    val bg = if (amoled) Color.Black else Ink.Navy0
    val surface = if (amoled) Color(0xFF07090E) else Ink.Navy1
    val surfaceHi = if (amoled) Color(0xFF0E121B) else Ink.Navy2
    return darkColorScheme(
        primary = accent, onPrimary = Color(0xFF04201B),
        primaryContainer = accent.copy(alpha = 0.18f).compositeOn(surface), onPrimaryContainer = accent,
        secondary = accent2, onSecondary = Color(0xFF140F33),
        secondaryContainer = accent2.copy(alpha = 0.2f).compositeOn(surface), onSecondaryContainer = Color(0xFFE2DEFF),
        tertiary = Color(0xFFFFB547),
        background = bg, onBackground = Ink.Text,
        surface = surface, onSurface = Ink.Text,
        surfaceVariant = surfaceHi, onSurfaceVariant = Ink.TextDim,
        surfaceContainerLowest = bg, surfaceContainerLow = surface,
        surfaceContainer = surfaceHi, surfaceContainerHigh = if (amoled) Color(0xFF141927) else Ink.Navy3,
        surfaceContainerHighest = if (amoled) Color(0xFF1A2032) else Color(0xFF212D4B),
        outline = Color(0xFF2E3A58), outlineVariant = Color(0xFF1F2942),
        error = Color(0xFFFF5D73), onError = Color.White,
    )
}

private fun lightScheme(accent: Color, accent2: Color): ColorScheme {
    val a = if (accent == Color(0xFF2EE6C5)) Color(0xFF00A88E) else accent.darken(0.18f)
    return lightColorScheme(
        primary = a, onPrimary = Color.White,
        primaryContainer = a.copy(alpha = 0.14f).compositeOn(Color.White), onPrimaryContainer = a.darken(0.3f),
        secondary = accent2.darken(0.15f), onSecondary = Color.White,
        secondaryContainer = accent2.copy(alpha = 0.16f).compositeOn(Color.White), onSecondaryContainer = accent2.darken(0.45f),
        background = Color(0xFFF4F6FB), onBackground = Color(0xFF0D1326),
        surface = Color.White, onSurface = Color(0xFF0D1326),
        surfaceVariant = Color(0xFFEDF0F7), onSurfaceVariant = Color(0xFF5A6480),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF8F9FD),
        surfaceContainer = Color(0xFFEFF2F9), surfaceContainerHigh = Color(0xFFE7EBF5),
        surfaceContainerHighest = Color(0xFFDFE4F0),
        outline = Color(0xFFC9D0E0), outlineVariant = Color(0xFFDDE2EE),
        error = Color(0xFFD8334A),
    )
}

fun Color.compositeOn(bg: Color): Color {
    val a = alpha
    return Color(red * a + bg.red * (1 - a), green * a + bg.green * (1 - a), blue * a + bg.blue * (1 - a), 1f)
}

fun Color.darken(f: Float) = Color(red * (1 - f), green * (1 - f), blue * (1 - f), alpha)

val Mono = FontFamily.Monospace

private val AppTypography = Typography().let { t ->
    t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = t.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        labelSmall = t.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
    )
}

val MonoSmall = TextStyle(fontFamily = Mono, fontSize = 12.sp, lineHeight = 16.sp)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(22.dp), extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun XrayTheme(
    mode: ThemeMode = ThemeMode.DARK,
    accent: Accent = Accent.TEAL,
    materialYou: Boolean = false,
    systemDark: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val (a1, a2) = accentColour(accent)
    val ctx = LocalContext.current
    var scheme = if (dark) darkScheme(a1, a2, mode == ThemeMode.AMOLED) else lightScheme(a1, a2)
    if (materialYou && Build.VERSION.SDK_INT >= 31) {
        val dyn = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        scheme = scheme.copy(
            primary = dyn.primary, onPrimary = dyn.onPrimary, primaryContainer = dyn.primaryContainer,
            onPrimaryContainer = dyn.onPrimaryContainer, secondary = dyn.secondary,
            secondaryContainer = dyn.secondaryContainer, onSecondaryContainer = dyn.onSecondaryContainer,
        )
    }
    val palette = Palette(
        accent = scheme.primary,
        accent2 = scheme.secondary,
        high = if (dark) Color(0xFFFF5D73) else Color(0xFFD8334A),
        medium = if (dark) Color(0xFFFFB547) else Color(0xFFC77A00),
        low = if (dark) Color(0xFF5AA9FF) else Color(0xFF2B6FD6),
        ok = if (dark) Color(0xFF34D399) else Color(0xFF0E9F6E),
        grid = if (dark) Color(0x10FFFFFF) else Color(0x0F0D1326),
        cardBorder = if (dark) Color(0x1CFFFFFF) else Color(0x140D1326),
        muted = scheme.onSurfaceVariant,
        isDark = dark,
    )
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
