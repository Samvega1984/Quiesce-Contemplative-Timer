package com.example.ui.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import com.example.ui.theme.AppIcons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.data.local.MeditationPreset
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.SessionStage
import com.example.data.model.SessionStageCodec

/**
 * Modular multi-stage session sequence editor for a MeditationPreset.
 * Allows dividing a sit into sequential named stages (e.g., Metta -> Breath -> Open Awareness)
 * with optional per-stage transition bells, ambient crossfades, and breath pacer overrides.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiStageEditorContent(
    preset: MeditationPreset,
    onUpdatePreset: (MeditationPreset) -> Unit,
    onPreviewBell: (BellSound) -> Unit = {},
    hasCustomBell: Boolean = false,
    customBellName: String = "",
) {
    val stages = preset.stages
    val hasStages = preset.hasStages

    // Stable per-stage keys so deleting Stage 1 preserves draft text & expanded cues on remaining stages
    var nextStageKey by remember(preset.id) { mutableLongStateOf(1L) }
    val stageKeys = remember(preset.id) { mutableStateListOf<Long>() }
    while (stageKeys.size < stages.size) {
        stageKeys.add(nextStageKey++)
    }
    while (stageKeys.size > stages.size) {
        stageKeys.removeAt(stageKeys.lastIndex)
    }

    fun commitStages(
        updated: List<SessionStage>,
        cooldownSecOverride: Int? = null,
        openingTextOverride: String? = null,
        closingTextOverride: String? = null,
    ) {
        if (updated.size < 2) {
            onUpdatePreset(
                preset.copy(
                    stagesJson = "",
                    cooldownSec = cooldownSecOverride ?: preset.cooldownSec,
                    openingText = openingTextOverride ?: preset.openingText,
                    closingText = closingTextOverride ?: preset.closingText,
                )
            )
        } else {
            val normalized = updated.mapIndexed { idx, s ->
                val cleanBell = if (idx == 0) s.copy(transitionBellId = null) else s
                // Only the final stage can be open-ended
                if (idx < updated.lastIndex && cleanBell.isOpenEnded) {
                    cleanBell.copy(durationSec = 5 * 60)
                } else {
                    cleanBell
                }
            }
            val totalSec = normalized.filter { !it.isOpenEnded }.sumOf { it.durationSec }
            onUpdatePreset(
                preset.copy(
                    durationSec = totalSec.coerceAtLeast(60),
                    stagesJson = SessionStageCodec.encode(normalized),
                    cooldownSec = cooldownSecOverride ?: preset.cooldownSec,
                    openingText = openingTextOverride ?: preset.openingText,
                    closingText = closingTextOverride ?: preset.closingText,
                )
            )
        }
    }

    Text(
        text = if (hasStages) {
            val timedMin = stages.filter { !it.isOpenEnded }.sumOf { it.durationSec } / 60
            val openSuffix = if (preset.hasOpenEndedFinalStage) "+ open-ended" else " total"
            "${stages.size} sequential stages · ${timedMin}m$openSuffix. A soft transition chime sounds between each stage."
        } else {
            "Optional: divide this session into sequential named stages (such as Breath → Silence, Centering Prayer, or Zazen + Kinhin) with gentle transition bells."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(12.dp))

    // Starter templates + Single Timer reset chip
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = !hasStages,
            onClick = { commitStages(emptyList()) },
            label = { Text("Single Timer") },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier.testTag("stages_single_timer_chip"),
        )

        SessionStageCodec.STARTER_TEMPLATES.forEachIndexed { idx, template ->
            val isMatch = hasStages && stages == template.stages
            FilterChip(
                selected = isMatch,
                onClick = {
                    commitStages(
                        updated = template.stages,
                        cooldownSecOverride = template.cooldownSec,
                        openingTextOverride = template.openingText,
                        closingTextOverride = template.closingText,
                    )
                },
                label = { Text(template.title) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.secondary,
                ),
                modifier = Modifier.testTag("stages_template_$idx"),
            )
        }
    }

    if (hasStages) {
        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            stages.forEachIndexed { index, stage ->
                val stableKey = stageKeys.getOrElse(index) { index.toLong() }
                key(preset.id, stableKey) {
                val minutes = (stage.durationSec / 60).coerceAtLeast(1)
                var labelDraft by remember(preset.id, stableKey) { mutableStateOf(stage.label) }
                var labelFocused by remember(preset.id, stableKey) { mutableStateOf(false) }
                val latestStages by rememberUpdatedState(stages)
                val latestIndex by rememberUpdatedState(index)
                val latestStage by rememberUpdatedState(stage)

                fun flushLabelDraft(allowFallbackToDefault: Boolean) {
                    val trimmed = labelDraft.trim()
                    if (trimmed.isEmpty() && !allowFallbackToDefault) return
                    val normalized = trimmed.ifBlank { "Stage" }
                    if (normalized != latestStage.label && latestIndex in latestStages.indices) {
                        val copy = latestStages.toMutableList()
                        copy[latestIndex] = latestStage.copy(label = normalized)
                        commitStages(copy)
                    }
                    if (allowFallbackToDefault && trimmed.isEmpty()) {
                        labelDraft = normalized
                    }
                }

                // Sync external template/preset changes into draft without fighting active typing
                LaunchedEffect(stage.label) {
                    if (!labelFocused && stage.label != labelDraft.trim().ifBlank { "Stage" }) {
                        labelDraft = stage.label
                    }
                }

                LaunchedEffect(labelDraft) {
                    val trimmed = labelDraft.trim()
                    if (trimmed.isNotEmpty() && trimmed != latestStage.label) {
                        delay(350L)
                        flushLabelDraft(allowFallbackToDefault = false)
                    }
                }

                DisposableEffect(preset.id, stableKey) {
                    onDispose {
                        flushLabelDraft(allowFallbackToDefault = false)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "${index + 1}.",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            OutlinedTextField(
                                value = labelDraft,
                                onValueChange = { newLabel ->
                                    labelDraft = newLabel
                                        .replace("|", "/")
                                        .replace("\n", " ")
                                        .replace("\r", " ")
                                        .take(36)
                                },
                                singleLine = true,
                                placeholder = { Text("Stage name") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .onFocusChanged { focusState ->
                                        val wasFocused = labelFocused
                                        labelFocused = focusState.isFocused
                                        if (wasFocused && !focusState.isFocused) {
                                            flushLabelDraft(allowFallbackToDefault = true)
                                        }
                                    }
                                    .testTag("stage_label_input_$index"),
                            )
                            IconButton(
                                onClick = {
                                    if (index in stageKeys.indices) {
                                        stageKeys.removeAt(index)
                                    }
                                    val copy = stages.toMutableList()
                                    copy.removeAt(index)
                                    commitStages(copy)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("stage_delete_$index"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Remove stage ${index + 1}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        val isFinalStage = index == stages.lastIndex && stages.size >= 2
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (stage.isOpenEnded) "Open-ended final stage" else "Stage duration",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (isFinalStage) {
                                    FilterChip(
                                        selected = stage.isOpenEnded,
                                        onClick = {
                                            val copy = stages.toMutableList()
                                            copy[index] = stage.copy(
                                                durationSec = if (stage.isOpenEnded) 10 * 60 else SessionStage.OPEN_ENDED_DURATION_SEC
                                            )
                                            commitStages(copy)
                                        },
                                        label = {
                                            Text(
                                                if (stage.isOpenEnded) "Open-ended (∞)" else "Make open-ended",
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                        ),
                                        modifier = Modifier.testTag("stage_open_ended_toggle_$index"),
                                    )
                                }
                            }
                            if (!stage.isOpenEnded) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            if (minutes > 1) {
                                                val step = if (minutes > 20) 5 else 1
                                                val nextMin = (minutes - step).coerceAtLeast(1)
                                                val copy = stages.toMutableList()
                                                copy[index] = stage.copy(durationSec = nextMin * 60)
                                                commitStages(copy)
                                            }
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Remove,
                                            contentDescription = "Decrease stage ${index + 1} duration",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = "${minutes}m",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            if (minutes < 90) {
                                                val step = if (minutes >= 20) 5 else 1
                                                val nextMin = (minutes + step).coerceAtMost(90)
                                                val copy = stages.toMutableList()
                                                copy[index] = stage.copy(durationSec = nextMin * 60)
                                                commitStages(copy)
                                            }
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Increase stage ${index + 1} duration",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                        var cuesExpanded by remember(preset.id, stableKey) { mutableStateOf(false) }
                        val cueSummary = stage.cueSummary(isFirstStage = index == 0)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = if (cuesExpanded) "Collapse stage ${index + 1} cues" else "Expand stage ${index + 1} cues",
                                ) { cuesExpanded = !cuesExpanded }
                                .semantics {
                                    stateDescription = if (cuesExpanded) "Expanded" else "Collapsed"
                                }
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("stage_cues_toggle_$index"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Stage cues",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (stage.hasCueOverrides(isFirstStage = index == 0)) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Text(
                                    text = cueSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = if (cuesExpanded) {
                                    Icons.Rounded.KeyboardArrowUp
                                } else {
                                    Icons.Rounded.KeyboardArrowDown
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        AnimatedVisibility(visible = cuesExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (index > 0) {
                                    Column {
                                        Text(
                                            text = "Entry Transition Bell",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            FilterChip(
                                                selected = stage.transitionBellOverride == null,
                                                onClick = {
                                                    val copy = stages.toMutableList()
                                                    copy[index] = stage.copy(transitionBellId = null)
                                                    commitStages(copy)
                                                },
                                                label = { Text("Default") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                                ),
                                                modifier = Modifier.testTag("stage_${index}_bell_default"),
                                            )
                                            val availableBells = if (hasCustomBell || stage.transitionBellOverride == BellSound.CUSTOM) {
                                                BellSound.builtInSounds + BellSound.CUSTOM
                                            } else {
                                                BellSound.builtInSounds
                                            }
                                            availableBells.forEach { bell ->
                                                val label = if (bell == BellSound.CUSTOM) {
                                                    customBellName.ifBlank { bell.displayName }
                                                } else {
                                                    bell.displayName
                                                }
                                                FilterChip(
                                                    selected = stage.transitionBellOverride == bell,
                                                    onClick = {
                                                        val copy = stages.toMutableList()
                                                        copy[index] = stage.copy(transitionBellId = bell.id)
                                                        commitStages(copy)
                                                        if (bell != BellSound.NONE) {
                                                            onPreviewBell(bell)
                                                        }
                                                    },
                                                    label = { Text(label) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                                    ),
                                                    modifier = Modifier.testTag("stage_${index}_bell_${bell.id}"),
                                                )
                                            }
                                        }
                                    }
                                }

                                Column {
                                    Text(
                                        text = "Ambient Soundscape",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        FilterChip(
                                            selected = stage.ambientSoundOverride == null,
                                            onClick = {
                                                val copy = stages.toMutableList()
                                                copy[index] = stage.copy(ambientSoundId = null)
                                                commitStages(copy)
                                            },
                                            label = { Text("Inherit") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                            ),
                                            modifier = Modifier.testTag("stage_${index}_ambient_inherit"),
                                        )
                                        AmbientSound.entries.forEach { sound ->
                                            FilterChip(
                                                selected = stage.ambientSoundOverride == sound,
                                                onClick = {
                                                    val copy = stages.toMutableList()
                                                    copy[index] = stage.copy(ambientSoundId = sound.id)
                                                    commitStages(copy)
                                                },
                                                label = { Text(sound.displayName) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                                ),
                                                modifier = Modifier.testTag("stage_${index}_ambient_${sound.id}"),
                                            )
                                        }
                                    }
                                }

                                Column {
                                    Text(
                                        text = "Breath-Pacing Halo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        listOf(
                                            Triple<Boolean?, String, String>(null, "Default", "default"),
                                            Triple<Boolean?, String, String>(true, "On", "on"),
                                            Triple<Boolean?, String, String>(false, "Off", "off"),
                                        ).forEach { (value, label, tag) ->
                                            FilterChip(
                                                selected = stage.breathPacerEnabled == value,
                                                onClick = {
                                                    val copy = stages.toMutableList()
                                                    copy[index] = stage.copy(breathPacerEnabled = value)
                                                    commitStages(copy)
                                                },
                                                label = { Text(label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                                ),
                                                modifier = Modifier.testTag("stage_${index}_breath_$tag"),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (stages.size < 6) {
                OutlinedButton(
                    onClick = {
                        val copy = stages.toMutableList()
                        copy.add(SessionStage(label = "Stage ${stages.size + 1}", durationSec = 5 * 60))
                        commitStages(copy)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("stages_add_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Stage")
                }
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            TextButton(
                onClick = { commitStages(emptyList()) },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("stages_clear_button"),
            ) {
                Text("Clear Stages", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
