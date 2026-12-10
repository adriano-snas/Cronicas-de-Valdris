package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.i18n.AppLanguage
import com.example.data.i18n.LocalStrings
import com.example.data.model.ThemeMode
import com.example.ui.theme.LocalFelgrimAccents

@Composable
fun FantasyDieFace(
    value: Int,
    isRolling: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    accentColor: Color = LocalFelgrimAccents.current.gold,
) {
    val clamped = value.coerceIn(1, 6)
    val rotation by animateFloatAsState(
        targetValue = if (isRolling) (clamped * 42f) else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "die_rotation",
    )
    val scale by animateFloatAsState(
        targetValue = if (isRolling) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "die_scale",
    )
    val faceColor = MaterialTheme.colorScheme.surfaceVariant
    val pipColor = MaterialTheme.colorScheme.onSurface

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                rotationZ = rotation
                scaleX = scale
                scaleY = scale
            }
    ) {
        val corner = CornerRadius(this.size.width * 0.2f, this.size.height * 0.2f)
        drawRoundRect(
            color = faceColor,
            cornerRadius = corner,
        )
        drawRoundRect(
            color = accentColor,
            cornerRadius = corner,
            style = Stroke(width = this.size.width * 0.06f),
        )

        val r = this.size.width * 0.095f
        val lo = this.size.width * 0.27f
        val mid = this.size.width * 0.50f
        val hi = this.size.width * 0.73f

        val pips = when (clamped) {
            1 -> listOf(Offset(mid, mid))
            2 -> listOf(Offset(lo, lo), Offset(hi, hi))
            3 -> listOf(Offset(lo, lo), Offset(mid, mid), Offset(hi, hi))
            4 -> listOf(Offset(lo, lo), Offset(hi, lo), Offset(lo, hi), Offset(hi, hi))
            5 -> listOf(Offset(lo, lo), Offset(hi, lo), Offset(mid, mid), Offset(lo, hi), Offset(hi, hi))
            else -> listOf(
                Offset(lo, lo), Offset(hi, lo),
                Offset(lo, mid), Offset(hi, mid),
                Offset(lo, hi), Offset(hi, hi),
            )
        }
        for (p in pips) {
            drawCircle(
                color = if (clamped == 1 || clamped == 6) accentColor else pipColor,
                radius = r,
                center = p,
            )
        }
    }
}

@Composable
fun DicePairRow(
    dice: Pair<Int, Int>,
    isRolling: Boolean,
    accentColor: Color = LocalFelgrimAccents.current.gold,
    dieSize: Dp = 48.dp,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FantasyDieFace(value = dice.first, isRolling = isRolling, size = dieSize, accentColor = accentColor)
        FantasyDieFace(value = dice.second, isRolling = isRolling, size = dieSize, accentColor = accentColor)
    }
}

@Composable
fun LanguageSwitcherBar(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppLanguage.entries.forEach { lang ->
            val isSelected = lang == selected
            Surface(
                onClick = { onSelect(lang) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                    .testTag("lang_chip_${lang.code}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = lang.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
fun ThemeTogglePill(
    themeMode: ThemeMode,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val strings = LocalStrings.current
    val isDark = themeMode == ThemeMode.TORCHLIGHT_DARK
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .testTag("theme_toggle_button"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 12.dp else 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                contentDescription = if (isDark) strings.themeParchment else strings.themeTorchlight,
                tint = LocalFelgrimAccents.current.gold,
                modifier = Modifier.size(20.dp),
            )
            if (!compact) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isDark) strings.themeParchment else strings.themeTorchlight,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun SoundTogglePill(
    musicEnabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val accents = LocalFelgrimAccents.current
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        border = BorderStroke(
            width = 1.dp,
            color = if (musicEnabled) accents.gold.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .testTag("sound_toggle_button"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (musicEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                contentDescription = if (musicEnabled) strings.muteSoundDesc else strings.unmuteSoundDesc,
                tint = if (musicEnabled) accents.gold else accents.mutedInk,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

