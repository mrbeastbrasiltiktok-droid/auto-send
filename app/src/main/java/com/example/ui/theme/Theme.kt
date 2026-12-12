package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PremiumDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBackground,
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = EmeraldMint,
    onSecondary = ObsidianBackground,
    secondaryContainer = EmeraldMintContainer,
    onSecondaryContainer = EmeraldMint,
    tertiary = AmberWarm,
    onTertiary = ObsidianBackground,
    tertiaryContainer = AmberWarmContainer,
    onTertiaryContainer = AmberWarm,
    error = CoralDanger,
    onError = SlateWhite,
    errorContainer = CoralDangerContainer,
    onErrorContainer = CoralDanger,
    background = ObsidianBackground,
    onBackground = SlateWhite,
    surface = ObsidianSurface,
    onSurface = SlateWhite,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceVariant,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderSubtle
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AutoPasteTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PremiumDarkColorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
