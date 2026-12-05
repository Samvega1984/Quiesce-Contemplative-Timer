package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration

val LocalHighVisibilityMode = compositionLocalOf { false }

@Composable
fun StillnessTheme(
    pureBlackBackground: Boolean = true,
    highVisibilityMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val configuration = LocalConfiguration.current
    val systemBoldText = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        configuration.fontWeightAdjustment > 0

    val bgColor = if (pureBlackBackground) PureBlack else DeepCharcoal
    val surfaceColor = if (pureBlackBackground) ObsidianSurface else ObsidianCard

    val colorScheme = darkColorScheme(
        primary = if (highVisibilityMode) SandalwoodGoldBright else SandalwoodGold,
        onPrimary = ObsidianOnGold,
        primaryContainer = SandalwoodContainer,
        onPrimaryContainer = if (highVisibilityMode) SandalwoodGoldBright else SandalwoodGold,
        secondary = SageMist,
        onSecondary = ObsidianOnGold,
        secondaryContainer = SageContainer,
        onSecondaryContainer = SageMist,
        background = bgColor,
        onBackground = if (highVisibilityMode) PureWhite else Alabaster,
        surface = surfaceColor,
        onSurface = if (highVisibilityMode) PureWhite else Alabaster,
        surfaceVariant = ObsidianElevated,
        onSurfaceVariant = if (highVisibilityMode) HighVisMuted else MutedStone,
        outline = if (highVisibilityMode) HighVisBorder else HairlineBorder,
        outlineVariant = if (highVisibilityMode) HighVisMuted else SubtleAsh,
        error = TerracottaMuted,
        onError = ObsidianOnGold,
        errorContainer = TerracottaContainer,
        onErrorContainer = TerracottaMuted,
    )

    val typography = if (highVisibilityMode || systemBoldText) {
        StillnessHighVisTypography
    } else {
        StillnessTypography
    }

    CompositionLocalProvider(LocalHighVisibilityMode provides highVisibilityMode) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}
