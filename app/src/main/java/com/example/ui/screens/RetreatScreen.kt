package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MeditationPreset
import com.example.data.local.RetreatPlan
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.RetreatBlock
import com.example.data.model.RetreatBlockCodec
import com.example.data.model.RetreatBlockKind
import com.example.data.model.RetreatTemplate
import com.example.ui.StillnessUiState
import com.example.ui.theme.AppIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetreatScreen(
    uiState: StillnessUiState,
    onNavigateBack: () -> Unit,
    onStartTemplate: (RetreatTemplate) -> Unit,
    onStartPlan: (Long) -> Unit,
    onSavePlan: (RetreatPlan) -> Unit,
    onDeletePlan: (Long) -> Unit,
    onLaunchBlock: (RetreatPlan, Int) -> Unit,
    onMarkBlockDone: (RetreatPlan, Int) -> Unit,
    onSelectBlock: (RetreatPlan, Int) -> Unit,
    onEndActiveRetreat: () -> Unit,
    onClearStatusMessage: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var editingPlan by remember { mutableStateOf<RetreatPlan?>(null) }
    var showBuilderSheet by remember { mutableStateOf(false) }
    var pendingDeletePlan by remember { mutableStateOf<RetreatPlan?>(null) }
    var pendingStartTemplate by remember { mutableStateOf<RetreatTemplate?>(null) }
    var pendingStartSavedPlan by remember { mutableStateOf<RetreatPlan?>(null) }
    var pendingLaunchBlock by remember { mutableStateOf<Pair<RetreatPlan, Int>?>(null) }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearStatusMessage()
        }
    }

    val activePlan = uiState.activeRetreatPlan
    val savedPlans = uiState.retreatPlans

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Retreat Rhythm",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("retreat_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            editingPlan = null
                            showBuilderSheet = true
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("retreat_create_action_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Create custom retreat",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (activePlan != null) {
                    item(key = "active_retreat_card") {
                        ActiveRetreatSection(
                            plan = activePlan,
                            presets = uiState.presets,
                            onLaunchBlock = { index ->
                                if (uiState.timer.isActiveSession) {
                                    pendingLaunchBlock = activePlan to index
                                } else {
                                    onLaunchBlock(activePlan, index)
                                }
                            },
                            onMarkBlockDone = { index -> onMarkBlockDone(activePlan, index) },
                            onSelectBlock = { index -> onSelectBlock(activePlan, index) },
                            onEndRetreat = onEndActiveRetreat,
                        )
                    }
                } else {
                    item(key = "retreat_intro") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.Spa,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column {
                                    Text(
                                        text = "Unhurried Retreat Flow",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Link sits and mindful walking breaks into a quiet half-day or full-day cadence. Each sit is tagged \"Retreat\" automatically in your practice log.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // Starter Rhythms
                item(key = "starter_rhythms_header") {
                    Text(
                        text = "STARTER RHYTHMS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.semantics { heading() },
                    )
                }

                items(RetreatBlockCodec.STARTER_TEMPLATES, key = { it.title }) { template ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = template.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = template.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (activePlan != null) {
                                            pendingStartTemplate = template
                                        } else {
                                            onStartTemplate(template)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("start_template_${template.title.lowercase().replace(' ', '_')}"),
                                ) {
                                    Text("Begin")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = template.blocks.joinToString(" → ") { "${it.label} (${it.durationMinutes}m)" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            )
                        }
                    }
                }

                // Saved Custom Retreats
                item(key = "saved_retreats_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "SAVED RETREATS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { heading() },
                        )
                        TextButton(
                            onClick = {
                                editingPlan = null
                                showBuilderSheet = true
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("create_custom_retreat_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Create Custom")
                        }
                    }
                }

                if (savedPlans.isEmpty()) {
                    item(key = "saved_retreats_empty") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Start a rhythm above or craft your own custom retreat schedule.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    items(savedPlans, key = { it.id }) { plan ->
                        val totalMins = plan.blocks.sumOf { it.durationMinutes }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (plan.isActive) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = if (plan.isActive) "${plan.name} · Active" else plan.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (plan.isActive) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${plan.blocks.size} blocks · ${formatTotalMinutesCompact(totalMins)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!plan.isActive) {
                                        TextButton(
                                            onClick = {
                                                if (activePlan != null) {
                                                    pendingStartSavedPlan = plan
                                                } else {
                                                    onStartPlan(plan.id)
                                                }
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("start_saved_retreat_${plan.id}"),
                                        ) {
                                            Text("Begin")
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            editingPlan = plan
                                            showBuilderSheet = true
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("edit_saved_retreat_${plan.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit ${plan.name}",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDeletePlan = plan },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("delete_saved_retreat_${plan.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = "Delete ${plan.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(20.dp)) }
            }
        }
    }

    if (showBuilderSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showBuilderSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            RetreatPlanBuilderSheet(
                existingPlan = editingPlan,
                presets = uiState.presets,
                onSave = { saved ->
                    onSavePlan(saved)
                    showBuilderSheet = false
                },
                onCancel = { showBuilderSheet = false },
            )
        }
    }

    pendingDeletePlan?.let { planToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeletePlan = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Delete Retreat Plan?") },
            text = {
                Text(
                    text = if (planToDelete.isActive) {
                        "\"${planToDelete.name}\" is currently active (${planToDelete.completedCount} of ${planToDelete.blocks.size} blocks done). Deleting it will end your retreat progress. Past logged sits remain in History."
                    } else {
                        "Remove \"${planToDelete.name}\" from your saved retreats? Past logged sits remain in History."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlan(planToDelete.id)
                        pendingDeletePlan = null
                    },
                    modifier = Modifier.testTag("confirm_delete_retreat_button"),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePlan = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    pendingStartTemplate?.let { template ->
        AlertDialog(
            onDismissRequest = { pendingStartTemplate = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Switch Active Retreat?") },
            text = {
                Text(
                    text = "Starting \"${template.title}\" will end your current progress in \"${activePlan?.name.orEmpty()}\". Your logged sits remain safely in History.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onStartTemplate(template)
                        pendingStartTemplate = null
                    },
                    modifier = Modifier.testTag("confirm_switch_retreat_template_button"),
                ) {
                    Text("Switch Retreat")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingStartTemplate = null }) {
                    Text("Keep Current")
                }
            },
        )
    }

    pendingStartSavedPlan?.let { planToStart ->
        AlertDialog(
            onDismissRequest = { pendingStartSavedPlan = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Switch Active Retreat?") },
            text = {
                Text(
                    text = "Starting \"${planToStart.name}\" will end your current progress in \"${activePlan?.name.orEmpty()}\". Your logged sits remain safely in History.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onStartPlan(planToStart.id)
                        pendingStartSavedPlan = null
                    },
                    modifier = Modifier.testTag("confirm_switch_retreat_plan_button"),
                ) {
                    Text("Switch Retreat")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingStartSavedPlan = null }) {
                    Text("Keep Current")
                }
            },
        )
    }

    pendingLaunchBlock?.let { (plan, index) ->
        val blockLabel = plan.blocks.getOrNull(index)?.label ?: "this block"
        AlertDialog(
            onDismissRequest = { pendingLaunchBlock = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Replace Running Session?") },
            text = {
                Text(
                    text = "A session (\"${uiState.timer.presetName}\") is currently running. Starting \"$blockLabel\" will stop the running timer without logging it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onLaunchBlock(plan, index)
                        pendingLaunchBlock = null
                    },
                    modifier = Modifier.testTag("confirm_replace_session_retreat_button"),
                ) {
                    Text("Start Block")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingLaunchBlock = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun ActiveRetreatSection(
    plan: RetreatPlan,
    presets: List<MeditationPreset>,
    onLaunchBlock: (Int) -> Unit,
    onMarkBlockDone: (Int) -> Unit,
    onSelectBlock: (Int) -> Unit,
    onEndRetreat: () -> Unit,
) {
    val blocks = plan.blocks
    val totalMins = blocks.sumOf { it.durationMinutes }
    val completedMins = blocks.indices
        .filter { RetreatBlockCodec.isBlockCompleted(plan.completedBlocksMask, it) }
        .sumOf { blocks[it].durationMinutes }
    val nextIdx = plan.activeBlockIndex.coerceIn(0, (blocks.size - 1).coerceAtLeast(0))
    val currentBlock = blocks.getOrNull(nextIdx)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_retreat_panel"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ACTIVE RETREAT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = plan.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${plan.completedCount} of ${blocks.size} blocks · ${formatTotalMinutesCompact(completedMins)} / ${formatTotalMinutesCompact(totalMins)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onEndRetreat,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("end_active_retreat_button"),
                ) {
                    Text("End Retreat", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (plan.isFinished) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "All retreat blocks completed. Take a quiet breath and close when ready.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else if (currentBlock != null) {
                Button(
                    onClick = { onLaunchBlock(nextIdx) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("retreat_begin_next_block_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Begin ${currentBlock.label} (${currentBlock.durationMinutes}m)",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                blocks.forEachIndexed { idx, block ->
                    val isDone = RetreatBlockCodec.isBlockCompleted(plan.completedBlocksMask, idx)
                    val isCurrent = !plan.isFinished && idx == nextIdx
                    val linkedPresetName = block.presetId?.let { pid ->
                        presets.firstOrNull { it.id == pid }?.name
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            isDone -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { onSelectBlock(idx) }
                            .testTag("retreat_block_row_$idx"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = when {
                                        isDone -> MaterialTheme.colorScheme.primary
                                        isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isDone) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Completed",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        } else {
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isCurrent) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            )
                                        }
                                    }
                                }
                                Column {
                                    Text(
                                        text = block.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isDone) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                    val meta = buildList {
                                        add(block.kind.displayName)
                                        add("${block.durationMinutes}m")
                                        if (linkedPresetName != null) add(linkedPresetName)
                                        block.ambientSoundOverride?.let { add(it.displayName) }
                                    }.joinToString(" · ")
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (!isDone) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onMarkBlockDone(idx) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("retreat_mark_done_$idx"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Mark ${block.label} done",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onLaunchBlock(idx) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("retreat_play_block_$idx"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Start ${block.label}",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RetreatPlanBuilderSheet(
    existingPlan: RetreatPlan?,
    presets: List<MeditationPreset>,
    onSave: (RetreatPlan) -> Unit,
    onCancel: () -> Unit,
) {
    var nameDraft by remember(existingPlan?.id) {
        mutableStateOf(existingPlan?.name ?: "My Retreat")
    }
    val blocks = remember(existingPlan?.id) {
        mutableStateListOf<RetreatBlock>().apply {
            val initial = existingPlan?.blocks.orEmpty().ifEmpty {
                listOf(
                    RetreatBlock("Opening Sit", 20 * 60, RetreatBlockKind.SIT),
                    RetreatBlock("Mindful Walk", 10 * 60, RetreatBlockKind.BREAK),
                    RetreatBlock("Closing Sit", 20 * 60, RetreatBlockKind.SIT),
                )
            }
            addAll(initial)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text(
            text = if (existingPlan == null) "Create Custom Retreat" else "Edit Retreat Plan",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = nameDraft,
            onValueChange = { nameDraft = it.take(40) },
            label = { Text("Retreat name") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("retreat_builder_name_input"),
        )

        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            blocks.forEachIndexed { index, block ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = block.label,
                                onValueChange = { blocks[index] = block.copy(label = it.take(36)) },
                                singleLine = true,
                                placeholder = { Text("Block title") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            )
                            if (index > 0) {
                                IconButton(
                                    onClick = {
                                        val item = blocks.removeAt(index)
                                        blocks.add(index - 1, item)
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Move block up",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (index < blocks.lastIndex) {
                                IconButton(
                                    onClick = {
                                        val item = blocks.removeAt(index)
                                        blocks.add(index + 1, item)
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Move block down",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (blocks.size > 1) {
                                IconButton(
                                    onClick = { blocks.removeAt(index) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Remove block",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                RetreatBlockKind.entries.forEach { kind ->
                                    FilterChip(
                                        selected = block.kind == kind,
                                        onClick = {
                                            blocks[index] = block.copy(
                                                kind = kind,
                                                presetId = if (kind == RetreatBlockKind.BREAK) null else block.presetId,
                                            )
                                        },
                                        label = { Text(kind.displayName, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                                        ),
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        val cur = block.durationMinutes
                                        val next = (cur - if (cur > 20) 5 else 1).coerceAtLeast(1)
                                        blocks[index] = block.copy(durationSec = next * 60)
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(AppIcons.Remove, contentDescription = "Decrease block duration")
                                }
                                Text(
                                    text = "${block.durationMinutes}m",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                IconButton(
                                    onClick = {
                                        val cur = block.durationMinutes
                                        val next = (cur + if (cur >= 20) 5 else 1).coerceAtMost(180)
                                        blocks[index] = block.copy(durationSec = next * 60)
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase block duration")
                                }
                            }
                        }

                        if (block.kind == RetreatBlockKind.SIT && presets.size > 1) {
                            Spacer(modifier = Modifier.height(6.dp))
                            val linkedPreset = presets.firstOrNull { it.id == block.presetId }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                FilterChip(
                                    selected = block.presetId == null,
                                    onClick = { blocks[index] = block.copy(presetId = null) },
                                    label = { Text("Active profile", style = MaterialTheme.typography.labelSmall) },
                                )
                                presets.forEach { preset ->
                                    FilterChip(
                                        selected = block.presetId == preset.id,
                                        onClick = {
                                            val updatedDuration = if (preset.hasStages && preset.effectiveDurationSec >= 60) {
                                                preset.effectiveDurationSec
                                            } else {
                                                block.durationSec
                                            }
                                            blocks[index] = block.copy(
                                                presetId = preset.id,
                                                durationSec = updatedDuration,
                                            )
                                        },
                                        label = { Text(preset.name, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            if (linkedPreset != null && linkedPreset.hasStages) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (block.durationSec == linkedPreset.effectiveDurationSec) {
                                        "Uses all ${linkedPreset.stages.size} stages (${linkedPreset.effectiveDurationSec / 60}m)"
                                    } else {
                                        "Custom duration overrides ${linkedPreset.name}'s ${linkedPreset.stages.size} stages"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (blocks.size < RetreatBlockCodec.MAX_BLOCKS) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        blocks.add(RetreatBlock("Silent Sit", 20 * 60, RetreatBlockKind.SIT))
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Sit")
                }
                OutlinedButton(
                    onClick = {
                        blocks.add(RetreatBlock("Mindful Break", 10 * 60, RetreatBlockKind.BREAK))
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Break")
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 50.dp),
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val encoded = RetreatBlockCodec.encode(blocks.toList())
                    val plan = (existingPlan ?: RetreatPlan(name = nameDraft.trim().ifBlank { "My Retreat" }))
                        .copy(
                            name = nameDraft.trim().ifBlank { "My Retreat" },
                            blocksJson = encoded,
                        )
                    onSave(plan)
                },
                enabled = blocks.isNotEmpty(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("retreat_builder_save_button"),
            ) {
                Text("Save Retreat")
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
