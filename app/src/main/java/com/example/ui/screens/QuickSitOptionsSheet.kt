package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Check
import com.example.ui.theme.AppIcons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MeditationPreset
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.preferences.UserPreferences
import com.example.ui.theme.LocalHighVisibilityMode

@Composable
internal fun QuickOptionsStatusPill(
    activePreset: MeditationPreset,
    preferences: UserPreferences,
    hasDndPermission: Boolean,
    isFreeSit: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val highVis = LocalHighVisibilityMode.current
    val dndActive = activePreset.effectiveAutoDnd(preferences.autoDndEnabled) && hasDndPermission
    val overtimeActive = activePreset.effectiveOvertime(preferences.overtimeEnabled) && !isFreeSit
    val awakeActive = activePreset.effectiveKeepScreenAwake(preferences.keepScreenAwake)
    val highVisActive = preferences.highVisibilityMode
    val silentActive = preferences.silentMode
    val headphonesOnlyActive = preferences.headphonesOnlyAudio
    val quietCloseActive = preferences.quietPostSitClose
    val breathActive = activePreset.hasBreathCycleTarget ||
        activePreset.effectiveBreathPacer(preferences.breathPacerEnabled)

    val activeIcons = buildList<Pair<ImageVector, String>> {
        if (dndActive) add(AppIcons.DoNotDisturbOn to "Auto Do Not Disturb")
        if (awakeActive) add(AppIcons.BrightnessLow to "Keep screen awake")
        if (silentActive) add(AppIcons.Vibration to "Silent vibrate only")
        if (headphonesOnlyActive) add(AppIcons.Headphones to "Headphones only audio")
        if (highVisActive) add(AppIcons.Visibility to "High visibility")
        if (overtimeActive) add(AppIcons.MoreTime to "Overtime")
        if (breathActive) add(AppIcons.Air to "Breath halo")
        if (quietCloseActive) add(AppIcons.NotificationsOff to "Quiet post-sit close")
    }

    val cdPrefix = stringResource(R.string.cd_quick_sit_options)
    val accessibilityText = if (activeIcons.isEmpty()) {
        "$cdPrefix. Bells, ambient sound, display black, and session modes."
    } else {
        "$cdPrefix. Active: ${activeIcons.joinToString(", ") { it.second }}."
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (highVis) 1f else 0.80f),
        border = BorderStroke(
            width = if (highVis) 1.5.dp else 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = if (highVis) 0.95f else 0.72f),
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityText
            }
            .testTag("quick_sit_options_pill"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = AppIcons.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = cdPrefix,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            if (activeIcons.isNotEmpty()) {
                val visibleIcons = activeIcons.take(4)
                val overflowCount = activeIcons.size - visibleIcons.size
                visibleIcons.forEach { (icon, _) ->
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
                if (overflowCount > 0) {
                    Text(
                        text = "+$overflowCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
internal fun QuickSitOptionsSheet(
    activePreset: MeditationPreset,
    preferences: UserPreferences,
    hasDndPermission: Boolean,
    isFreeSit: Boolean,
    hasCustomBell: Boolean = false,
    previewingAmbient: AmbientSound? = null,
    onToggleDnd: () -> Unit,
    onToggleKeepAwake: () -> Unit,
    onToggleHighVisibility: () -> Unit,
    onToggleSilentMode: () -> Unit,
    onToggleOvertime: () -> Unit,
    onToggleBreathPacer: () -> Unit,
    onTogglePureBlack: () -> Unit = {},
    onToggleQuietPostSitClose: () -> Unit = {},
    onSelectEndBell: (BellSound) -> Unit = {},
    onSelectAmbientSound: (AmbientSound) -> Unit = {},
    onStopPreviewAmbient: () -> Unit = {},
    onNavigateGrounding: () -> Unit,
    onNavigateQuoteSanctuary: () -> Unit,
    onOpenAllSettings: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val highVis = LocalHighVisibilityMode.current
    val effectiveDnd = activePreset.effectiveAutoDnd(preferences.autoDndEnabled)
    val dndActive = effectiveDnd && hasDndPermission
    val effectiveAwake = activePreset.effectiveKeepScreenAwake(preferences.keepScreenAwake)
    val effectiveOvertime = activePreset.effectiveOvertime(preferences.overtimeEnabled)
    val effectiveBreath = activePreset.hasBreathCycleTarget ||
        activePreset.effectiveBreathPacer(preferences.breathPacerEnabled)
    val bellOptions = BellSound.entries.filter { it != BellSound.CUSTOM || hasCustomBell }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.cd_quick_sit_options),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Session behavior & sound choices apply to \"${activePreset.name}\".",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Row 1: Auto DND | Keep Awake
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickOptionTile(
                icon = AppIcons.DoNotDisturbOn,
                title = "Auto DND",
                status = when {
                    !hasDndPermission -> "Allow access"
                    dndActive && activePreset.autoDnd != null -> "On · Profile"
                    dndActive -> "Silences alerts"
                    activePreset.autoDnd != null -> "Off · Profile"
                    else -> "Off"
                },
                active = dndActive,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleDnd()
                },
                testTag = "quick_option_dnd",
                modifier = Modifier.weight(1f),
            )
            QuickOptionTile(
                icon = AppIcons.BrightnessLow,
                title = "Keep Awake",
                status = when {
                    effectiveAwake && activePreset.keepScreenAwake != null -> "Dim · Profile"
                    effectiveAwake -> "Dimly lit"
                    activePreset.keepScreenAwake != null -> "Sleep · Profile"
                    else -> "Screen sleeps"
                },
                active = effectiveAwake,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleKeepAwake()
                },
                testTag = "quick_option_awake",
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Row 2: High Visibility | Silent / Vibe Only
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickOptionTile(
                icon = AppIcons.Visibility,
                title = "High Visibility",
                status = if (preferences.highVisibilityMode) "Large & bright" else "Standard",
                active = preferences.highVisibilityMode,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleHighVisibility()
                },
                testTag = "quick_option_high_vis",
                modifier = Modifier.weight(1f),
            )
            QuickOptionTile(
                icon = AppIcons.Vibration,
                title = "Silent / Vibe",
                status = if (preferences.silentMode) "Vibrate only" else "Audio bells",
                active = preferences.silentMode,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleSilentMode()
                },
                testTag = "quick_option_silent",
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Row 3: Overtime | Breath Halo
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickOptionTile(
                icon = AppIcons.MoreTime,
                title = "Overtime",
                status = when {
                    isFreeSit -> "Timed sessions only"
                    effectiveOvertime && activePreset.overtimeEnabled != null -> "On · Profile"
                    effectiveOvertime -> "Continue past bell"
                    activePreset.overtimeEnabled != null -> "Off · Profile"
                    else -> "Ends at bell"
                },
                active = effectiveOvertime && !isFreeSit,
                enabled = !isFreeSit,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleOvertime()
                },
                testTag = "quick_option_overtime",
                modifier = Modifier.weight(1f),
            )
            QuickOptionTile(
                icon = AppIcons.Air,
                title = "Breath Halo",
                status = when {
                    activePreset.hasBreathCycleTarget ->
                        "${activePreset.breathCycleCount} breaths · Auto"
                    effectiveBreath && activePreset.breathPacerEnabled != null ->
                        "${preferences.breathCadence.compactLabel} · Profile"
                    effectiveBreath -> preferences.breathCadence.compactLabel
                    activePreset.breathPacerEnabled != null -> "Off · Profile"
                    else -> "Off"
                },
                active = effectiveBreath,
                enabled = !activePreset.hasBreathCycleTarget,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleBreathPacer()
                },
                testTag = "quick_option_breath",
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Row 4: Pure Black OLED vs Deep Charcoal | Quiet Post-Sit Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickOptionTile(
                icon = AppIcons.DarkMode,
                title = "Display Black",
                status = if (preferences.pureBlackBackground) "Pure Black #000" else "Charcoal #121212",
                active = preferences.pureBlackBackground,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePureBlack()
                },
                testTag = "quick_option_pure_black",
                modifier = Modifier.weight(1f),
            )
            QuickOptionTile(
                icon = AppIcons.NotificationsOff,
                title = "Quiet Close",
                status = if (preferences.quietPostSitClose) "No post-sit screen" else "Reflection screen",
                active = preferences.quietPostSitClose,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleQuietPostSitClose()
                },
                testTag = "quick_option_quiet_close",
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        Spacer(modifier = Modifier.height(14.dp))

        // Sound & Bell visual group (Level 2 — zero Level-3 navigation required)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "ENDING BELL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(bellOptions, key = { it.id }) { sound ->
                    val selected = activePreset.endBellEnum == sound
                    val label = if (sound == BellSound.CUSTOM && preferences.customBellName.isNotBlank()) {
                        preferences.customBellName
                    } else {
                        sound.displayName
                    }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectEndBell(sound)
                        },
                        label = {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = if (highVis) 0.90f else 0.72f),
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.95f else 0.75f),
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_end_bell_${sound.id}"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "AMBIENT SOUNDSCAPE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() },
                )
                if (previewingAmbient != null) {
                    TextButton(
                        onClick = onStopPreviewAmbient,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_stop_ambient_preview"),
                    ) {
                        Text(
                            text = "Stop preview",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(AmbientSound.entries, key = { it.id }) { sound ->
                    val selected = activePreset.ambientSoundEnum == sound
                    val isPreviewing = previewingAmbient == sound
                    FilterChip(
                        selected = selected,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectAmbientSound(sound)
                        },
                        label = {
                            Text(
                                text = sound.displayName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = when {
                            isPreviewing -> {
                                {
                                    Icon(
                                        imageVector = AppIcons.VolumeUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            selected -> {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            else -> null
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = if (highVis) 0.90f else 0.72f),
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.95f else 0.75f),
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_ambient_${sound.id}"),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Quiet 2-tap shortcuts for Grounding & Quote Sanctuary without adding Home screen chrome
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                onClick = onNavigateGrounding,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (highVis) 0.90f else 0.65f)),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("quick_options_grounding_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.Spa,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Grounding",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Surface(
                onClick = onNavigateQuoteSanctuary,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (highVis) 0.90f else 0.65f)),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("quick_options_quotes_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.Bookmark,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Quotes",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        TextButton(
            onClick = onOpenAllSettings,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("quick_options_all_settings_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "All Session & App Settings",
                style = MaterialTheme.typography.labelLarge,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun QuickOptionTile(
    icon: ImageVector,
    title: String,
    status: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val highVis = LocalHighVisibilityMode.current
    val containerColor = when {
        !enabled && active -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
        active -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (highVis) 0.92f else 0.55f)
    }
    val borderColor = when {
        !enabled && active -> MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.85f else 0.58f)
        !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.48f)
        active -> MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.95f else 0.72f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = if (highVis) 0.92f else 0.68f)
    }
    val iconAndTitleColor = when {
        !enabled && active -> MaterialTheme.colorScheme.primary
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
        active -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val statusColor = when {
        !enabled && active -> MaterialTheme.colorScheme.onSurface
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
        active -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(if (highVis) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 82.dp)
            .clip(RoundedCornerShape(18.dp))
            .toggleable(
                value = active,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { onClick() },
            )
            .semantics(mergeDescendants = true) {
                stateDescription = when {
                    !enabled && active -> "Always on, $status"
                    !enabled -> "Unavailable, $status"
                    active -> "On, $status"
                    else -> "Off, $status"
                }
            }
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconAndTitleColor,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = iconAndTitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
