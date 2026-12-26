package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import com.example.ui.theme.AppIcons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AcousticAudioEngine
import com.example.data.local.MeditationPreset
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.IntervalMode
import com.example.ui.StillnessUiState
import com.example.ui.components.MultiStageEditorContent
import com.example.ui.components.ReorderableProfileChipGroup

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.sessionSettingsItems(
    uiState: StillnessUiState,
    initialExpandMultiStage: Boolean = false,
    onSelectPreset: (Long) -> Unit,
    onUpdatePreset: (MeditationPreset) -> Unit,
    onReorderPresets: (List<Long>) -> Unit,
    onOpenNewPresetDialog: () -> Unit,
    onOpenRenamePresetDialog: () -> Unit,
    onDeletePreset: (Long) -> Unit,
    onPreviewBell: (BellSound) -> Unit,
    onPreviewBellStrikes: (BellSound, Int, Int) -> Unit,
    onPreviewAmbient: (AmbientSound) -> Unit,
    onStopPreviewAmbient: () -> Unit,
    onSetBellVolume: (Float) -> Unit,
    onSetAmbientVolume: (Float) -> Unit,
    onSetAmbientFadeOutSec: (Int) -> Unit,
    onSetAmbientAutoStopMin: (Int) -> Unit,
    onSetAmbientSpeakerOptimization: (Boolean) -> Unit,
    onSetAmbientBreathModulation: (Boolean) -> Unit,
    onLaunchImportCustomBell: () -> Unit,
    onRemoveCustomBell: () -> Unit,
    onNavigateRetreat: () -> Unit,
) {
    val preset = uiState.activePreset
    val prefs = uiState.preferences

    if (uiState.timer.isActiveSession) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("active_session_settings_notice"),
            ) {
                Text(
                    text = "Session in progress — profile changes will apply to your next session.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }

    // 1. Session Profiles & Duration
    item {
        SettingsSectionCard(title = "SESSION PROFILES") {
            ReorderableProfileChipGroup(
                presets = uiState.presets,
                activePresetId = preset.id,
                onSelectPreset = onSelectPreset,
                onReorderPresets = onReorderPresets,
                trailingContent = {
                    FilterChip(
                        selected = false,
                        onClick = onOpenNewPresetDialog,
                        label = { Text("New") },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_add_preset),
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.testTag("add_preset_chip"),
                    )
                },
            )

            if (uiState.presets.size > 1) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.reorder_profiles_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onOpenRenamePresetDialog,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    modifier = Modifier.testTag("rename_preset_button"),
                ) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Rename",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (uiState.presets.size > 1) {
                    TextButton(
                        onClick = { onDeletePreset(preset.id) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        modifier = Modifier.testTag("delete_preset_button"),
                    ) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.cd_delete_preset),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Delete \"${preset.name}\"",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            SectionDivider()

            Text(
                text = "Default Duration",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (preset.hasStages) {
                    val totalLabel = if (preset.hasOpenEndedFinalStage) {
                        "${preset.effectiveDurationSec / 60}m + open"
                    } else {
                        "${preset.effectiveDurationSec / 60}m total"
                    }
                    "Currently using ${preset.stages.size} stages ($totalLabel). Tap a duration below to switch back to a single-stage session."
                } else if (preset.hasBreathCycleTarget) {
                    val estSec = preset.resolvedDurationSec(prefs.breathCadence)
                    "Set to ${preset.breathCycleCount} breaths (~${formatMinutesSeconds(estSec)} at your current breath cadence)."
                } else {
                    "Saved to \"${preset.name}\". Changes apply each time you select this profile."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !preset.hasStages && !preset.hasBreathCycleTarget && preset.isFreeSit,
                    onClick = {
                        onUpdatePreset(
                            preset.copy(durationSec = 0, stagesJson = "", breathCycleCount = 0)
                        )
                    },
                    label = { Text("Open") },
                    leadingIcon = {
                        Icon(
                            AppIcons.AllInclusive,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.testTag("preset_duration_free"),
                )
                listOf(5, 10, 15, 20, 30, 45, 60).forEach { mins ->
                    FilterChip(
                        selected = !preset.hasStages && !preset.hasBreathCycleTarget && preset.durationSec == mins * 60,
                        onClick = {
                            onUpdatePreset(
                                preset.copy(durationSec = mins * 60, stagesJson = "", breathCycleCount = 0)
                            )
                        },
                        label = { Text("${mins}m") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.testTag("preset_duration_${mins}m"),
                    )
                }
            }
            if (!preset.isFreeSit && !preset.hasStages && !preset.hasBreathCycleTarget) {
                val curMins = (preset.durationSec / 60).coerceIn(1, 180)
                val dec5Cd = stringResource(R.string.cd_decrease_5_min)
                val inc5Cd = stringResource(R.string.cd_increase_5_min)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TextButton(
                        onClick = {
                            val next = (curMins - 5).coerceAtLeast(1)
                            onUpdatePreset(preset.copy(durationSec = next * 60, stagesJson = "", breathCycleCount = 0))
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = dec5Cd },
                    ) { Text("-5") }
                    IconButton(
                        onClick = {
                            val next = (curMins - 1).coerceAtLeast(1)
                            onUpdatePreset(preset.copy(durationSec = next * 60, stagesJson = "", breathCycleCount = 0))
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(AppIcons.Remove, contentDescription = "Decrease 1 minute")
                    }
                    Text(
                        text = "$curMins min",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    IconButton(
                        onClick = {
                            val next = (curMins + 1).coerceAtMost(180)
                            onUpdatePreset(preset.copy(durationSec = next * 60, stagesJson = "", breathCycleCount = 0))
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase 1 minute")
                    }
                    TextButton(
                        onClick = {
                            val next = (curMins + 5).coerceAtMost(180)
                            onUpdatePreset(preset.copy(durationSec = next * 60, stagesJson = "", breathCycleCount = 0))
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = inc5Cd },
                    ) { Text("+5") }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Or target breath cycles",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val cadenceBpm = 600.0 / prefs.breathCadence.totalCycleTenths.coerceAtLeast(10)
            Text(
                text = if (preset.hasBreathCycleTarget) {
                    val estSec = preset.resolvedDurationSec(prefs.breathCadence)
                    "${preset.breathCycleCount} breaths · ~${formatMinutesSeconds(estSec)} at %.1f bpm (enables breath pacer automatically).".format(java.util.Locale.US, cadenceBpm)
                } else {
                    "End automatically after a set number of paced breath cycles instead of minutes (%.1f bpm).".format(java.util.Locale.US, cadenceBpm)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(0, 10, 20, 30, 60).forEach { cycles ->
                    FilterChip(
                        selected = !preset.hasStages && preset.breathCycleCount == cycles,
                        onClick = {
                            if (cycles == 0) {
                                onUpdatePreset(preset.copy(breathCycleCount = 0))
                            } else {
                                onUpdatePreset(
                                    preset.copy(
                                        breathCycleCount = cycles,
                                        stagesJson = "",
                                        breathPacerEnabled = true,
                                    )
                                )
                            }
                        },
                        label = { Text(if (cycles == 0) "Off" else "$cycles breaths") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.secondary,
                        ),
                        modifier = Modifier.testTag("preset_breath_cycles_$cycles"),
                    )
                }
            }
        }
    }

    // 2. Warm-up Delay & Starting / Ending Bells
    item {
        SettingsSectionCard(title = "PREPARATION & BELLS") {
            Text(
                text = "Warm-up Delay",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Countdown before the starting bell so you can settle in.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            val warmupOptions = listOf(0, 5, 10, 15, 30)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                warmupOptions.forEach { sec ->
                    FilterChip(
                        selected = preset.warmupSec == sec,
                        onClick = { onUpdatePreset(preset.copy(warmupSec = sec)) },
                        label = { Text(if (sec == 0) "None" else "${sec}s") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.testTag("warmup_chip_${sec}s"),
                    )
                }
            }

            SectionDivider()

            BellSelectorGroup(
                label = "Starting Bell",
                selected = preset.startBellEnum,
                onSelect = { bell ->
                    onUpdatePreset(preset.copy(startBell = bell.id))
                    onPreviewBell(bell)
                },
                hasCustomBell = uiState.hasCustomBell,
                customBellName = prefs.customBellName,
                onImportCustomBell = onLaunchImportCustomBell,
                onRemoveCustomBell = onRemoveCustomBell,
            )

            AnimatedVisibility(visible = preset.startBellEnum != BellSound.NONE) {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Starting Bell Strikes",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(1, 2, 3).forEach { count ->
                            FilterChip(
                                selected = preset.startBellStrikes == count,
                                onClick = {
                                    onUpdatePreset(preset.copy(startBellStrikes = count))
                                },
                                label = { Text(if (count == 1) "1 strike" else "$count strikes") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("start_strikes_${count}"),
                            )
                        }
                    }
                }
            }

            SectionDivider()

            BellSelectorGroup(
                label = "Ending Bell",
                selected = preset.endBellEnum,
                onSelect = { bell ->
                    onUpdatePreset(preset.copy(endBell = bell.id))
                    onPreviewBell(bell)
                },
                hasCustomBell = uiState.hasCustomBell,
                customBellName = prefs.customBellName,
            )

            AnimatedVisibility(visible = preset.endBellEnum != BellSound.NONE) {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Ending Bell Strikes",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(1, 2, 3).forEach { count ->
                            FilterChip(
                                selected = preset.endBellStrikes == count,
                                onClick = {
                                    onUpdatePreset(preset.copy(endBellStrikes = count))
                                },
                                label = { Text(if (count == 1) "1 strike" else "$count strikes") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("end_strikes_${count}"),
                            )
                        }
                    }
                }
            }

            val hasMultiStrikes = (preset.startBellEnum != BellSound.NONE && preset.startBellStrikes > 1) ||
                (preset.endBellEnum != BellSound.NONE && preset.endBellStrikes > 1)
            if (hasMultiStrikes) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Strike Interval",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Pause between repeated strikes (e.g. for bowing between bells).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val previewSound = if (preset.endBellStrikes > 1 && preset.endBellEnum != BellSound.NONE) {
                        preset.endBellEnum
                    } else if (preset.startBellStrikes > 1 && preset.startBellEnum != BellSound.NONE) {
                        preset.startBellEnum
                    } else {
                        BellSound.TIBETAN_BOWL
                    }
                    TextButton(
                        onClick = {
                            onPreviewBellStrikes(previewSound, 2, preset.bellStrikeIntervalSec)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.testTag("test_strike_interval_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Test")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0, 5, 8, 10, 15, 20).forEach { sec ->
                        FilterChip(
                            selected = preset.bellStrikeIntervalSec == sec,
                            onClick = {
                                onUpdatePreset(preset.copy(bellStrikeIntervalSec = sec))
                            },
                            label = { Text(if (sec == 0) "Default" else "${sec}s") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("strike_interval_${sec}s"),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    IconButton(
                        onClick = {
                            val next = if (preset.bellStrikeIntervalSec <= 1) {
                                0
                            } else {
                                preset.bellStrikeIntervalSec - 1
                            }
                            onUpdatePreset(preset.copy(bellStrikeIntervalSec = next))
                        },
                        enabled = preset.bellStrikeIntervalSec > 0,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("strike_interval_dec"),
                    ) {
                        Icon(AppIcons.Remove, contentDescription = "Decrease strike interval")
                    }
                    val naturalSec = AcousticAudioEngine.computeStrikeSpacingMs(
                        sound = if (preset.endBellStrikes > 1) preset.endBellEnum else preset.startBellEnum,
                        strikeIntervalSec = 0,
                    ) / 1000.0
                    Text(
                        text = if (preset.bellStrikeIntervalSec == 0) {
                            "Default (%.1fs)".format(naturalSec)
                        } else {
                            "${preset.bellStrikeIntervalSec} sec between strikes"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    IconButton(
                        onClick = {
                            val next = if (preset.bellStrikeIntervalSec == 0) {
                                4
                            } else {
                                (preset.bellStrikeIntervalSec + 1)
                                    .coerceAtMost(AcousticAudioEngine.MAX_STRIKE_INTERVAL_SEC)
                            }
                            onUpdatePreset(preset.copy(bellStrikeIntervalSec = next))
                        },
                        enabled = preset.bellStrikeIntervalSec < AcousticAudioEngine.MAX_STRIKE_INTERVAL_SEC,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("strike_interval_inc"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase strike interval")
                    }
                }
            }

            if (!preset.isFreeSit) {
                SectionDivider()

                Text(
                    text = "Pre-Ending Transition Bell",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Optional single soft chime before the ending bell to gently prepare you to close your session.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                val preEndOptionsSec = listOf(0, 60, 120, 180, 300)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    preEndOptionsSec.forEach { sec ->
                        val enabled = sec == 0 || preset.resolvedDurationSec(prefs.breathCadence) > sec
                        val label = if (sec == 0) "Off" else "${sec / 60}m before"
                        FilterChip(
                            selected = preset.preEndBellSec == sec,
                            enabled = enabled,
                            onClick = {
                                onUpdatePreset(preset.copy(preEndBellSec = sec))
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary,
                            ),
                            modifier = Modifier.testTag("pre_end_bell_${sec}s"),
                        )
                    }
                }
            }

            SectionDivider()

            Text(
                text = "Bell Volume",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Global bell volume across all sessions, independent from ambient audio.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = AppIcons.VolumeUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Slider(
                    value = prefs.bellVolume,
                    onValueChange = onSetBellVolume,
                    onValueChangeFinished = {
                        val previewSound = if (preset.startBellEnum != BellSound.NONE) {
                            preset.startBellEnum
                        } else {
                            preset.endBellEnum
                        }
                        if (previewSound != BellSound.NONE) {
                            onPreviewBell(previewSound)
                        }
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = "Bell volume"
                            stateDescription = "${(prefs.bellVolume * 100).toInt()} percent"
                        }
                        .testTag("bell_volume_slider"),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "${(prefs.bellVolume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    // 3. Interval Bells
    item {
        SettingsSectionCard(title = "INTERVAL BELLS") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IntervalMode.entries.forEach { mode ->
                    FilterChip(
                        selected = preset.intervalModeEnum == mode,
                        onClick = {
                            onUpdatePreset(preset.copy(intervalMode = mode.id))
                        },
                        label = { Text(mode.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }

            if (preset.isFreeSit &&
                (preset.intervalModeEnum == IntervalMode.HALFWAY ||
                    preset.intervalModeEnum == IntervalMode.QUARTERS)
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Percentage milestones apply to timed sessions. Select Fixed Interval or Random Bells for chimes during an Open Session.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (preset.intervalModeEnum == IntervalMode.FIXED ||
                preset.intervalModeEnum == IntervalMode.RANDOM
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (preset.intervalModeEnum == IntervalMode.RANDOM) {
                        "Approximate Average Spacing"
                    } else {
                        "Chime Every"
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                if (preset.intervalModeEnum == IntervalMode.RANDOM) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Chimes ring at gentle, unpredictable moments so you stay present instead of counting down.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val intervalsMin = listOf(1, 2, 5, 10, 15)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    intervalsMin.forEach { mins ->
                        FilterChip(
                            selected = preset.intervalSec == mins * 60,
                            onClick = {
                                onUpdatePreset(preset.copy(intervalSec = mins * 60))
                            },
                            label = { Text("${mins}m") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary,
                            ),
                        )
                    }
                }
            }

            if (preset.intervalModeEnum != IntervalMode.OFF) {
                SectionDivider()
                BellSelectorGroup(
                    label = "Interval Chime Sound",
                    selected = preset.intervalBellEnum,
                    onSelect = { bell ->
                        onUpdatePreset(preset.copy(intervalBell = bell.id))
                        onPreviewBell(bell)
                    },
                    hasCustomBell = uiState.hasCustomBell,
                    customBellName = prefs.customBellName,
                )
            }
        }
    }

    // 4. Background Ambient Audio
    item {
        AmbientSoundscapeCard(
            selectedAmbient = preset.ambientSoundEnum,
            endBell = preset.endBellEnum,
            previewingAmbient = uiState.previewingAmbient,
            audioOutputRoute = uiState.audioOutputRoute,
            prefs = prefs,
            onSelectAmbient = { ambient ->
                onUpdatePreset(preset.copy(ambientSound = ambient.id))
                if (ambient == AmbientSound.SILENCE) {
                    onStopPreviewAmbient()
                } else {
                    onPreviewAmbient(ambient)
                }
            },
            onPreviewAmbient = onPreviewAmbient,
            onStopPreviewAmbient = onStopPreviewAmbient,
            onPreviewBell = onPreviewBell,
            onSetAmbientVolume = onSetAmbientVolume,
            onSetAmbientFadeOutSec = onSetAmbientFadeOutSec,
            onSetAmbientAutoStopMin = onSetAmbientAutoStopMin,
            onSetAmbientSpeakerOptimization = onSetAmbientSpeakerOptimization,
            onSetAmbientBreathModulation = onSetAmbientBreathModulation,
        )
    }

    // 5. Per-Profile Session Behavior Overrides (inherit App Default unless overridden)
    item(key = "session_behavior_overrides") {
        var behaviorExpanded by remember(preset.id) {
            mutableStateOf(preset.hasBehaviorOverrides)
        }
        val dndSummary = when (preset.autoDnd) {
            null -> "DND: Default (${if (prefs.autoDndEnabled) "On" else "Off"})"
            true -> "DND: On"
            false -> "DND: Off"
        }
        val awakeSummary = when (preset.keepScreenAwake) {
            null -> "Awake: Default"
            true -> "Awake: On"
            false -> "Awake: Off"
        }
        val overtimeSummary = when {
            preset.isFreeSit -> null
            preset.overtimeEnabled == null -> "Overtime: Default"
            preset.overtimeEnabled -> "Overtime: On"
            else -> "Overtime: Off"
        }
        val breathSummary = when (preset.breathPacerEnabled) {
            null -> "Breath: Default"
            true -> "Breath: On"
            false -> "Breath: Off"
        }
        val summaryLine = if (preset.hasBehaviorOverrides) {
            listOfNotNull(dndSummary, overtimeSummary, awakeSummary, breathSummary).joinToString(" · ")
        } else {
            "Using App defaults · Tap to customize for \"${preset.name}\""
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = if (behaviorExpanded) "Collapse session behavior overrides" else "Expand session behavior overrides",
                        ) { behaviorExpanded = !behaviorExpanded }
                        .semantics {
                            stateDescription = if (behaviorExpanded) "Expanded" else "Collapsed"
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("session_behavior_disclosure_header"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "SESSION BEHAVIOR OVERRIDES",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = summaryLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = if (behaviorExpanded) {
                            Icons.Rounded.KeyboardArrowUp
                        } else {
                            Icons.Rounded.KeyboardArrowDown
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AnimatedVisibility(visible = behaviorExpanded) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Text(
                            text = "Override global App Settings specifically when practicing \"${preset.name}\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        ProfileBehaviorOverrideRow(
                            title = "Auto Do Not Disturb",
                            appDefault = prefs.autoDndEnabled,
                            overrideValue = preset.autoDnd,
                            onSelect = { onUpdatePreset(preset.copy(autoDnd = it)) },
                            testTagPrefix = "override_dnd",
                        )

                        if (!preset.isFreeSit) {
                            SectionDivider()
                            ProfileBehaviorOverrideRow(
                                title = "Overtime Past Ending Bell",
                                appDefault = prefs.overtimeEnabled,
                                overrideValue = preset.overtimeEnabled,
                                onSelect = { onUpdatePreset(preset.copy(overtimeEnabled = it)) },
                                testTagPrefix = "override_overtime",
                            )
                        }

                        SectionDivider()
                        ProfileBehaviorOverrideRow(
                            title = "Keep Screen Dimly Awake",
                            appDefault = prefs.keepScreenAwake,
                            overrideValue = preset.keepScreenAwake,
                            onSelect = { onUpdatePreset(preset.copy(keepScreenAwake = it)) },
                            testTagPrefix = "override_awake",
                        )

                        SectionDivider()
                        ProfileBehaviorOverrideRow(
                            title = "Breath-Pacing Halo",
                            appDefault = prefs.breathPacerEnabled,
                            overrideValue = preset.breathPacerEnabled,
                            onSelect = { onUpdatePreset(preset.copy(breathPacerEnabled = it)) },
                            testTagPrefix = "override_breath",
                        )
                    }
                }
            }
        }
    }

    // 5b. Re-Entry Cool-Off & Optional Opening / Closing Silent Text Frames
    item(key = "reentry_ritual_frames") {
        var ritualExpanded by remember(preset.id) {
            mutableStateOf(preset.hasRitualFrames)
        }
        val latestPreset by rememberUpdatedState(preset)
        val latestOnUpdatePreset by rememberUpdatedState(onUpdatePreset)
        var openingDraft by remember(preset.id) { mutableStateOf(preset.openingText) }
        var closingDraft by remember(preset.id) { mutableStateOf(preset.closingText) }
        var lastCommittedOpening by remember(preset.id) { mutableStateOf(preset.openingText) }
        var lastCommittedClosing by remember(preset.id) { mutableStateOf(preset.closingText) }
        LaunchedEffect(preset.openingText) {
            if (preset.openingText != lastCommittedOpening && openingDraft == lastCommittedOpening) {
                openingDraft = preset.openingText
            }
            lastCommittedOpening = preset.openingText
        }
        LaunchedEffect(preset.closingText) {
            if (preset.closingText != lastCommittedClosing && closingDraft == lastCommittedClosing) {
                closingDraft = preset.closingText
            }
            lastCommittedClosing = preset.closingText
        }
        LaunchedEffect(openingDraft, closingDraft) {
            val trimmedOpen = openingDraft.take(160)
            val trimmedClose = closingDraft.take(160)
            if (trimmedOpen != latestPreset.openingText || trimmedClose != latestPreset.closingText) {
                delay(400L)
                val current = latestPreset
                if (trimmedOpen != current.openingText || trimmedClose != current.closingText) {
                    lastCommittedOpening = trimmedOpen
                    lastCommittedClosing = trimmedClose
                    latestOnUpdatePreset(
                        current.copy(openingText = trimmedOpen, closingText = trimmedClose)
                    )
                }
            }
        }
        DisposableEffect(preset.id) {
            onDispose {
                val current = latestPreset
                val trimmedOpen = openingDraft.take(160)
                val trimmedClose = closingDraft.take(160)
                if (trimmedOpen != current.openingText || trimmedClose != current.closingText) {
                    latestOnUpdatePreset(
                        current.copy(openingText = trimmedOpen, closingText = trimmedClose)
                    )
                }
            }
        }

        val ritualSummary = buildList {
            if (preset.cooldownSec > 0) {
                val coolLabel = if (preset.cooldownSec >= 60 && preset.cooldownSec % 60 == 0) {
                    "${preset.cooldownSec / 60}m"
                } else {
                    "${preset.cooldownSec}s"
                }
                add("$coolLabel cool-off")
            }
            if (preset.openingText.isNotBlank()) add("Opening text")
            if (preset.closingText.isNotBlank()) add("Closing text")
        }.takeIf { it.isNotEmpty() }?.joinToString(" · ")
            ?: "Optional · Post-bell cool-off & brief silent opening/closing text"

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = if (ritualExpanded) "Collapse re-entry and ritual frames" else "Expand re-entry and ritual frames",
                        ) { ritualExpanded = !ritualExpanded }
                        .semantics {
                            stateDescription = if (ritualExpanded) "Expanded" else "Collapsed"
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("ritual_frames_disclosure_header"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "RE-ENTRY & RITUAL FRAMES",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = ritualSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = if (ritualExpanded) {
                            Icons.Rounded.KeyboardArrowUp
                        } else {
                            Icons.Rounded.KeyboardArrowDown
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AnimatedVisibility(visible = ritualExpanded) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Text(
                            text = "Post-Bell Cool-Off",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (preset.isFreeSit || preset.hasOpenEndedFinalStage) {
                                "Cool-off applies to timed sessions with a fixed closing bell."
                            } else {
                                "Unrushed silent re-entry window after the closing bell before your completion summary appears."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(0, 15, 30, 60, 120, 180).forEach { sec ->
                                val chipLabel = when {
                                    sec == 0 -> "Off"
                                    sec >= 60 && sec % 60 == 0 -> "${sec / 60}m"
                                    else -> "${sec}s"
                                }
                                FilterChip(
                                    selected = preset.cooldownSec == sec,
                                    enabled = sec == 0 || (!preset.isFreeSit && !preset.hasOpenEndedFinalStage),
                                    onClick = { onUpdatePreset(preset.copy(cooldownSec = sec)) },
                                    label = { Text(chipLabel) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier.testTag("cooldown_chip_${sec}s"),
                                )
                            }
                        }

                        SectionDivider()

                        Text(
                            text = "Silent Opening Text",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Shown quietly beneath the dial during warm-up before the screen dims.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = openingDraft,
                            onValueChange = { openingDraft = it.take(160) },
                            placeholder = { Text("Optional intention, verse, or opening prayer") },
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preset_opening_text_input"),
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Silent Closing Text",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Shown softly during your post-bell cool-off window as you re-enter the room.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = closingDraft,
                            onValueChange = { closingDraft = it.take(160) },
                            placeholder = { Text("Optional closing dedication or reflection") },
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preset_closing_text_input"),
                        )
                    }
                }
            }
        }
    }

    // 6. Collapsible Multi-Stage Sequence (progressive disclosure for advanced users)
    item(key = "multi_stage_section") {
        var stagesExpanded by remember(preset.id) {
            mutableStateOf(preset.hasStages || initialExpandMultiStage)
        }
        androidx.compose.runtime.LaunchedEffect(initialExpandMultiStage) {
            if (initialExpandMultiStage) stagesExpanded = true
        }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = if (stagesExpanded) "Collapse multi-stage sequence" else "Expand multi-stage sequence",
                        ) { stagesExpanded = !stagesExpanded }
                        .semantics {
                            stateDescription = if (stagesExpanded) "Expanded" else "Collapsed"
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("multi_stage_disclosure_header"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "MULTI-STAGE SEQUENCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (preset.hasStages) {
                                val totalLabel = if (preset.hasOpenEndedFinalStage) {
                                    "${preset.effectiveDurationSec / 60}m + open"
                                } else {
                                    "${preset.effectiveDurationSec / 60}m total"
                                }
                                "${preset.stages.size} stages · $totalLabel"
                            } else {
                                "Optional · Chain timed or open-ended phases (e.g., Breath → Stillness)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = if (stagesExpanded) {
                            Icons.Rounded.KeyboardArrowUp
                        } else {
                            Icons.Rounded.KeyboardArrowDown
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AnimatedVisibility(visible = stagesExpanded) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Spacer(modifier = Modifier.height(8.dp))
                        MultiStageEditorContent(
                            preset = preset,
                            onUpdatePreset = onUpdatePreset,
                            onPreviewBell = onPreviewBell,
                            hasCustomBell = uiState.hasCustomBell,
                            customBellName = prefs.customBellName,
                        )
                    }
                }
            }
        }
    }

    // 7. Quiet Retreat Rhythm entry (opt-in half-day / full-day practice sequence)
    item(key = "retreat_rhythm_section") {
        val activeRetreat = uiState.activeRetreatPlan
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = 1.dp,
                color = if (activeRetreat != null) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                },
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "RETREAT RHYTHM",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (activeRetreat != null) {
                        "Active: ${activeRetreat.name} · ${activeRetreat.completedCount} of ${activeRetreat.blocks.size} blocks complete."
                    } else {
                        "Optional · Link multiple sits and mindful walking breaks into a gentle half-day or full-day retreat schedule."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onNavigateRetreat,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("open_retreat_rhythm_button"),
                ) {
                    Icon(
                        imageVector = AppIcons.Spa,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (activeRetreat != null) "Resume Retreat Rhythm" else "Open Retreat Rhythm",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
