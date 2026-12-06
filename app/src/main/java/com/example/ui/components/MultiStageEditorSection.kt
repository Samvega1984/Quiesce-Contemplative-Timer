package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.MeditationPreset
import com.example.data.model.SessionStage
import com.example.data.model.SessionStageCodec

/**
 * Modular multi-stage session sequence editor for a MeditationPreset.
 * Allows dividing a sit into sequential named stages (e.g., Metta -> Breath -> Open Awareness)
 * with automatic transition chimes and total duration syncing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiStageEditorContent(
    preset: MeditationPreset,
    onUpdatePreset: (MeditationPreset) -> Unit,
) {
    val stages = preset.stages
    val hasStages = preset.hasStages

    fun commitStages(updated: List<SessionStage>) {
        if (updated.size < 2) {
            onUpdatePreset(preset.copy(stagesJson = ""))
        } else {
            val totalSec = updated.sumOf { it.durationSec }
            onUpdatePreset(
                preset.copy(
                    durationSec = totalSec,
                    stagesJson = SessionStageCodec.encode(updated),
                )
            )
        }
    }

    Text(
        text = if (hasStages) {
            val totalMin = preset.effectiveDurationSec / 60
            "${stages.size} sequential stages · ${totalMin}m total. A soft transition chime sounds between each stage."
        } else {
            "Optional: divide this session into sequential named stages (such as Metta, Breath, and Open Awareness) with gentle transition bells."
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
                onClick = { commitStages(template.stages) },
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
                val minutes = (stage.durationSec / 60).coerceAtLeast(1)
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
                                value = stage.label,
                                onValueChange = { newLabel ->
                                    val copy = stages.toMutableList()
                                    copy[index] = stage.copy(label = newLabel.take(36))
                                    commitStages(copy)
                                },
                                singleLine = true,
                                placeholder = { Text("Stage name") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stage_label_input_$index"),
                            )
                            IconButton(
                                onClick = {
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Stage duration",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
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
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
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
                                    modifier = Modifier.size(40.dp),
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
