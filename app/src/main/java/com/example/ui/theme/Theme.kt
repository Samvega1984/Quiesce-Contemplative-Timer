package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

@Composable
fun StillnessTheme(
    pureBlackBackground: Boolean = true,
    content: @Composable () -> Unit,
) {
    val bgColor = if (pureBlackBackground) PureBlack else DeepCharcoal
    val surfaceColor = if (pureBlackBackground) ObsidianSurface else ObsidianCard

    val colorScheme = darkColorScheme(
        primary = SandalwoodGold,
        onPrimary = ObsidianOnGold,
        primaryContainer = SandalwoodContainer,
        onPrimaryContainer = SandalwoodGold,
        secondary = SageMist,
        onSecondary = ObsidianOnGold,
        secondaryContainer = SageContainer,
        onSecondaryContainer = SageMist,
        background = bgColor,
        onBackground = Alabaster,
        surface = surfaceColor,
        onSurface = Alabaster,
        surfaceVariant = ObsidianElevated,
        onSurfaceVariant = MutedStone,
        outline = HairlineBorder,
        outlineVariant = SubtleAsh,
        error = TerracottaMuted,
        onError = Alabaster,
        errorContainer = TerracottaContainer,
        onErrorContainer = TerracottaMuted,
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StillnessTypography,
        content = content,
    )
}
