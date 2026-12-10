package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

@Immutable
data class FelgrimAccents(
    val gold: Color,
    val crimson: Color,
    val emerald: Color,
    val mutedInk: Color,
    val elevatedCard: Color,
    val isDark: Boolean,
)

val LocalFelgrimAccents = staticCompositionLocalOf {
    FelgrimAccents(
        gold = ObsidianPrimary,
        crimson = ObsidianSecondary,
        emerald = ObsidianEmerald,
        mutedInk = ObsidianInkMuted,
        elevatedCard = ObsidianSurfaceHigh,
        isDark = true,
    )
}

private val ParchmentLightScheme = lightColorScheme(
    primary = ParchmentPrimary,
    onPrimary = ParchmentOnPrimary,
    primaryContainer = ParchmentPrimaryContainer,
    onPrimaryContainer = ParchmentOnPrimaryContainer,
    secondary = ParchmentSecondary,
    onSecondary = ParchmentOnSecondary,
    secondaryContainer = ParchmentSecondaryContainer,
    onSecondaryContainer = ParchmentOnSecondaryContainer,
    tertiary = ParchmentEmerald,
    onTertiary = Color.White,
    background = ParchmentBackground,
    onBackground = ParchmentInk,
    surface = ParchmentSurface,
    onSurface = ParchmentInk,
    surfaceVariant = ParchmentSurfaceHigh,
    onSurfaceVariant = ParchmentInkMuted,
    outline = ParchmentOutline,
    outlineVariant = ParchmentOutline.copy(alpha = 0.45f),
    error = ParchmentDanger,
    onError = Color.White,
)

private val TorchlightDarkScheme = darkColorScheme(
    primary = ObsidianPrimary,
    onPrimary = ObsidianOnPrimary,
    primaryContainer = ObsidianPrimaryContainer,
    onPrimaryContainer = ObsidianOnPrimaryContainer,
    secondary = ObsidianSecondary,
    onSecondary = ObsidianOnSecondary,
    secondaryContainer = ObsidianSecondaryContainer,
    onSecondaryContainer = ObsidianOnSecondaryContainer,
    tertiary = ObsidianEmerald,
    onTertiary = Color(0xFF0A1F12),
    background = ObsidianBackground,
    onBackground = ObsidianInk,
    surface = ObsidianSurface,
    onSurface = ObsidianInk,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianInkMuted,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutline.copy(alpha = 0.5f),
    error = ObsidianDanger,
    onError = Color(0xFF280504),
)

private val FelgrimShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun FelgrimTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val isDark = themeMode == ThemeMode.TORCHLIGHT_DARK
    val colorScheme = if (isDark) TorchlightDarkScheme else ParchmentLightScheme
    val accents = if (isDark) {
        FelgrimAccents(
            gold = ObsidianPrimary,
            crimson = ObsidianSecondary,
            emerald = ObsidianEmerald,
            mutedInk = ObsidianInkMuted,
            elevatedCard = ObsidianSurfaceHigh,
            isDark = true,
        )
    } else {
        FelgrimAccents(
            gold = ParchmentSecondary,
            crimson = ParchmentPrimary,
            emerald = ParchmentEmerald,
            mutedInk = ParchmentInkMuted,
            elevatedCard = ParchmentSurfaceHigh,
            isDark = false,
        )
    }

    CompositionLocalProvider(LocalFelgrimAccents provides accents) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FelgrimTypography,
            shapes = FelgrimShapes,
            content = content,
        )
    }
}
