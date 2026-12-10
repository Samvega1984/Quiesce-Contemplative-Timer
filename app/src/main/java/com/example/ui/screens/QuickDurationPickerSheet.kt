package com.example.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickDurationPickerSheet(
    currentDurationSec: Int,
    onConfirmDuration: (Int) -> Unit,
) {
    val presetsMin = listOf(5, 10, 15, 20, 30, 45, 60)
    var selectedMinutes by remember {
        mutableIntStateOf(
            if (currentDurationSec <= 0) 0 else (currentDurationSec / 60).coerceIn(1, 180)
        )
    }
    var isTypingMinutes by remember { mutableStateOf(false) }
    var typedMinutesDraft by remember { mutableStateOf("") }
    val isFreeSit = selectedMinutes == 0

    fun commitTypedMinutes() {
        val parsed = typedMinutesDraft.trim().toIntOrNull()
        if (parsed != null) {
            selectedMinutes = parsed.coerceIn(1, 180)
        }
        isTypingMinutes = false
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Session Duration",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Open Session + preset duration chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FilterChip(
                selected = isFreeSit,
                onClick = {
                    isTypingMinutes = false
                    selectedMinutes = 0
                },
                label = { Text("Open Session") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AllInclusive,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.testTag("duration_chip_free_sit"),
            )

            presetsMin.forEach { min ->
                val selected = selectedMinutes == min
                FilterChip(
                    selected = selected,
                    onClick = {
                        isTypingMinutes = false
                        selectedMinutes = min
                    },
                    label = { Text("${min}m") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.testTag("duration_chip_${min}m"),
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (isFreeSit) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 12.dp),
            ) {
                Text(
                    text = "Untimed · Open Session",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Counts upward with your starting, interval, and ending bells. Finish whenever you're ready.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            // Custom stepper (-5, -1, tap-to-type readout, +1, +5) + slider
            if (isTypingMinutes) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = typedMinutesDraft,
                        onValueChange = { input ->
                            typedMinutesDraft = input.filter { it.isDigit() }.take(3)
                        },
                        label = { Text("Minutes (1–180)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { commitTypedMinutes() }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .width(160.dp)
                            .testTag("duration_numeric_input"),
                    )
                    Button(
                        onClick = { commitTypedMinutes() },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("duration_numeric_apply"),
                    ) {
                        Text("Apply")
                    }
                }
            } else {
                val dec5Cd = stringResource(R.string.cd_decrease_5_min)
                val inc5Cd = stringResource(R.string.cd_increase_5_min)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = { selectedMinutes = (selectedMinutes - 5).coerceAtLeast(1) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = dec5Cd }
                            .testTag("duration_minus_5_button"),
                    ) {
                        Text("-5", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { if (selectedMinutes > 1) selectedMinutes-- },
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("duration_minus_button"),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease 1 minute")
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Type exact minutes",
                            ) {
                                typedMinutesDraft = selectedMinutes.toString()
                                isTypingMinutes = true
                            }
                            .semantics(mergeDescendants = true) {
                                contentDescription = "$selectedMinutes minutes. Tap to type exact minutes."
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("duration_readout_tap_to_type"),
                    ) {
                        Text(
                            text = "$selectedMinutes min",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Tap to type",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    OutlinedButton(
                        onClick = { if (selectedMinutes < 180) selectedMinutes++ },
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("duration_plus_button"),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase 1 minute")
                    }
                    TextButton(
                        onClick = { selectedMinutes = (selectedMinutes + 5).coerceAtMost(180) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = inc5Cd }
                            .testTag("duration_plus_5_button"),
                    ) {
                        Text("+5", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Slider(
                value = selectedMinutes.coerceAtMost(120).toFloat(),
                onValueChange = {
                    isTypingMinutes = false
                    selectedMinutes = it.toInt().coerceAtLeast(1)
                },
                valueRange = 1f..120f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = "Session duration slider"
                        stateDescription = "$selectedMinutes minutes"
                    },
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                if (isTypingMinutes) commitTypedMinutes()
                onConfirmDuration(if (selectedMinutes == 0) 0 else selectedMinutes * 60)
            },
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .testTag("confirm_duration_button"),
        ) {
            Text(if (isFreeSit) "Set Open Session" else "Set $selectedMinutes Minutes")
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
