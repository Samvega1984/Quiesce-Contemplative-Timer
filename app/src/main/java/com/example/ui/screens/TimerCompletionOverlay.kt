package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import com.example.ui.theme.AppIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AffectStates
import com.example.data.model.ConsistencyDisplayMode
import com.example.data.model.PracticeTags
import com.example.ui.components.QuiesceBrandMark

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompletionOverlay(
    sessionId: Long? = null,
    durationSec: Int,
    streakCount: Int,
    hideStreak: Boolean = false,
    consistencyDisplayMode: ConsistencyDisplayMode = if (hideStreak) ConsistencyDisplayMode.PRESENCE_AND_GRACE else ConsistencyDisplayMode.CLASSIC_STREAK,
    daysLast30: Int = 0,
    daysLast7: Int = 0,
    weeklyTargetDays: Int = 6,
    presetName: String,
    initialTags: List<String> = emptyList(),
    isRetreatSession: Boolean = false,
    customPracticeTags: List<String> = emptyList(),
    onAddCustomTag: (String) -> Unit = {},
    onDismiss: (String, List<String>, String) -> Unit,
    onSitAgain: (String, List<String>, String) -> Unit,
    onReturnToRetreat: ((String, List<String>, String) -> Unit)? = null,
) {
    val initialEncodedTags = remember(sessionId, initialTags) { PracticeTags.encode(initialTags) }
    val initialTagSet = remember(initialEncodedTags) { PracticeTags.decode(initialEncodedTags).toSet() }
    var note by rememberSaveable(sessionId) { mutableStateOf("") }
    var selectedAffect by rememberSaveable(sessionId) { mutableStateOf("") }
    var encodedTags by rememberSaveable(sessionId, initialEncodedTags) { mutableStateOf(initialEncodedTags) }
    val selectedTags = remember(encodedTags) { PracticeTags.decode(encodedTags).toSet() }
    var showReflectionEditor by rememberSaveable(sessionId) { mutableStateOf(false) }
    var promptIndex by rememberSaveable(sessionId) { mutableIntStateOf(-1) }
    var showAddTagDialog by remember { mutableStateOf(false) }
    val availableTags = remember(customPracticeTags) { PracticeTags.mergeWithCustom(customPracticeTags) }
    val activePrompt = PracticeTags.REFLECTION_PROMPTS.getOrNull(promptIndex)
    val durationLabel = formatSessionDurationReadable(durationSec)
    val hasNoteOrTags = note.isNotBlank() || selectedTags != initialTagSet || selectedAffect.isNotBlank()

    BackHandler {
        onDismiss(note, selectedTags.toList(), selectedAffect)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.97f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    QuiesceBrandMark(
                        size = 42.dp,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Session Complete",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "$durationLabel · $presetName",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            when (consistencyDisplayMode) {
                ConsistencyDisplayMode.HIDE_ALL_STATS -> Unit
                ConsistencyDisplayMode.PRESENCE_AND_GRACE -> {
                    if (daysLast30 > 0) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
                            ),
                        ) {
                            Text(
                                text = "$daysLast30 of 30 days · $daysLast7/${weeklyTargetDays}d this week",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
                ConsistencyDisplayMode.CLASSIC_STREAK -> {
                    if (streakCount > 0) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = if (streakCount == 1) "1 day streak" else "$streakCount day streak",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Optional 1-tap neutral state naming (non-scored affect labeling)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AffectStates.ALL.forEach { state ->
                    val isSelected = selectedAffect == state
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedAffect = if (isSelected) "" else state
                        },
                        label = { Text(state, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.secondary,
                        ),
                        modifier = Modifier
                            .semantics {
                                contentDescription = "Post-sit state: $state"
                            }
                            .testTag("completion_affect_${state.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (!showReflectionEditor) {
                TextButton(
                    onClick = { showReflectionEditor = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("completion_add_reflection_button"),
                ) {
                    Icon(
                        imageVector = AppIcons.EditNote,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add reflection or tag",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            AnimatedVisibility(
                visible = showReflectionEditor,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                promptIndex = (promptIndex + 1) % PracticeTags.REFLECTION_PROMPTS.size
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("completion_prompt_button"),
                        ) {
                            Icon(
                                imageVector = AppIcons.Lightbulb,
                                contentDescription = stringResource(R.string.cd_reflection_prompt),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (activePrompt == null) "Prompt" else "Another prompt",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    if (activePrompt != null) {
                        Text(
                            text = activePrompt,
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        )
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = {
                            Text(
                                text = activePrompt ?: "Quick reflection on your practice (optional)...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = AppIcons.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        singleLine = false,
                        minLines = 1,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("completion_note_input"),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        availableTags.forEach { tag ->
                            val isSelected = tag in selectedTags
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val updated = if (isSelected) selectedTags - tag else selectedTags + tag
                                    encodedTags = PracticeTags.encode(updated.toList())
                                },
                                label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("completion_tag_${tag.lowercase().replace(' ', '_')}"),
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = { showAddTagDialog = true },
                            label = { Text("Custom", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add custom tag",
                                    modifier = Modifier.size(14.dp),
                                )
                            },
                            modifier = Modifier.testTag("completion_add_custom_tag"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = { onDismiss(note, selectedTags.toList(), selectedAffect) },
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("completion_done_button"),
            ) {
                Text(
                    text = if (hasNoteOrTags) "Save & Done" else "Done",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (isRetreatSession && onReturnToRetreat != null) {
                OutlinedButton(
                    onClick = { onReturnToRetreat(note, selectedTags.toList(), selectedAffect) },
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("completion_return_retreat_button"),
                ) {
                    Icon(
                        imageVector = AppIcons.Spa,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasNoteOrTags) "Save & Return to Retreat" else "Return to Retreat",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else {
                OutlinedButton(
                    onClick = { onSitAgain(note, selectedTags.toList(), selectedAffect) },
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("completion_sit_again_button"),
                ) {
                    Icon(
                        imageVector = AppIcons.Replay,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasNoteOrTags) "Save & Sit Again" else "Sit Again",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    if (showAddTagDialog) {
        var newTagDraft by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTagDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("New Practice Tag") },
            text = {
                OutlinedTextField(
                    value = newTagDraft,
                    onValueChange = { newTagDraft = it.take(PracticeTags.MAX_TAG_LENGTH) },
                    placeholder = { Text("e.g., Zazen, Gratitude, Morning") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = PracticeTags.sanitizeTag(newTagDraft)
                        if (cleaned != null) {
                            onAddCustomTag(cleaned)
                            encodedTags = PracticeTags.encode((selectedTags + cleaned).toList())
                        }
                        showAddTagDialog = false
                    },
                    enabled = PracticeTags.sanitizeTag(newTagDraft) != null,
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddTagDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
