package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EmberColorScheme = darkColorScheme(
    primary = EmberCopper,
    onPrimary = AbyssVoid,
    primaryContainer = PatinatedBronze,
    onPrimaryContainer = EmberGold,
    secondary = BellAmethyst,
    onSecondary = BoneText,
    secondaryContainer = BellAmethystSoft,
    onSecondaryContainer = BoneText,
    tertiary = ShieldCyan,
    onTertiary = AbyssVoid,
    background = AbyssVoid,
    onBackground = BoneText,
    surface = ObsidianSurface,
    onSurface = BoneText,
    surfaceVariant = WetBasalt,
    onSurfaceVariant = AshText,
    error = ThreatCrimson,
    onError = BoneText,
    errorContainer = ThreatCrimsonDark,
    onErrorContainer = BoneText,
    outline = AshBorder,
    outlineVariant = WetBasalt
)

private val EmberShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(14.dp)
)

@Composable
fun EmberAbyssTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EmberColorScheme,
        typography = EmberTypography,
        shapes = EmberShapes,
        content = content
    )
}
