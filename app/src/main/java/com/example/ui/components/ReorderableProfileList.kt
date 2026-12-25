package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.local.MeditationPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Shared press-tap vs press-hold-drag gesture loop operating in stationary parent coordinates.
 * - Quick release (< longPressTimeout, < touchSlop) triggers [onTap].
 * - Movement > touchSlop before longPressTimeout exits without consuming so parent scrolling works.
 * - Holding for longPressTimeout confirms drag, consumes moves, and invokes [onDragMove] with the
 *   current finger position and movement delta until pointer release.
 */
private suspend fun PointerInputScope.detectTapOrLongPressDrag(
    coroutineScope: CoroutineScope,
    itemBounds: Map<Long, Rect>,
    interactionSources: Map<Long, MutableInteractionSource>,
    canDrag: () -> Boolean,
    onTap: (Long) -> Unit,
    onDragStart: (id: Long, hitRect: Rect, startPos: Offset) -> Unit,
    onDragMove: (id: Long, pos: Offset, delta: Offset) -> Unit,
    onDragEnd: () -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val hitEntry = itemBounds.entries.firstOrNull { (_, rect) ->
            rect.contains(down.position)
        } ?: return@awaitEachGesture

        val hitId = hitEntry.key
        val hitRect = hitEntry.value
        val interactionSource = interactionSources[hitId]
        val pressInteraction = PressInteraction.Press(down.position - hitRect.topLeft)
        if (interactionSource != null) {
            coroutineScope.launch { interactionSource.emit(pressInteraction) }
        }

        val longPressTimeout = viewConfiguration.longPressTimeoutMillis
        val touchSlop = viewConfiguration.touchSlop
        var tapped = false
        var cancelled = false
        var lastPos = down.position

        val timedOut = withTimeoutOrNull(longPressTimeout) {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null) {
                    cancelled = true
                    return@withTimeoutOrNull false
                }
                lastPos = change.position
                if (change.changedToUp()) {
                    if (!change.isConsumed) {
                        change.consume()
                        tapped = true
                    } else {
                        cancelled = true
                    }
                    return@withTimeoutOrNull false
                }
                if (!change.pressed ||
                    change.isConsumed ||
                    (change.position - down.position).getDistance() > touchSlop
                ) {
                    cancelled = true
                    return@withTimeoutOrNull false
                }
            }
        } == null

        if (tapped) {
            if (interactionSource != null) {
                coroutineScope.launch {
                    interactionSource.emit(PressInteraction.Release(pressInteraction))
                }
            }
            onTap(hitId)
            return@awaitEachGesture
        }

        if (interactionSource != null) {
            coroutineScope.launch {
                interactionSource.emit(PressInteraction.Cancel(pressInteraction))
            }
        }

        if (!timedOut || cancelled || !canDrag()) {
            return@awaitEachGesture
        }

        onDragStart(hitId, hitRect, lastPos)
        var prevPos = lastPos
        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || change.changedToUpIgnoreConsumed() || !change.pressed) {
                    break
                }
                change.consume()
                val pos = change.position
                val delta = pos - prevPos
                prevPos = pos
                onDragMove(hitId, pos, delta)
            }
        } finally {
            onDragEnd()
        }
    }
}

/**
 * Finds the best swap target index for a dragged item using its lifted visual center and drag
 * direction so unequal-width chips or fast touch sampling never oscillate back and forth.
 */
internal fun findDragSwapTargetIndex(
    orderedIds: List<Long>,
    itemBounds: Map<Long, Rect>,
    draggedId: Long,
    dragCenter: Offset,
    dragDelta: Offset,
    verticalOnly: Boolean,
): Int {
    val curIdx = orderedIds.indexOf(draggedId)
    if (curIdx == -1) return -1
    val curRect = itemBounds[draggedId] ?: return -1

    for (idx in orderedIds.indices) {
        if (idx == curIdx) continue
        val candidateId = orderedIds[idx]
        val targetRect = itemBounds[candidateId] ?: continue

        if (verticalOnly) {
            val movingDown = idx > curIdx && dragDelta.y >= 0f && dragCenter.y > targetRect.center.y
            val movingUp = idx < curIdx && dragDelta.y <= 0f && dragCenter.y < targetRect.center.y
            if ((movingDown || movingUp) && dragCenter.y in targetRect.top..targetRect.bottom) {
                return idx
            }
        } else {
            if (!targetRect.contains(dragCenter)) continue
            val sameRow = abs(targetRect.center.y - curRect.center.y) < curRect.height * 0.6f
            if (sameRow) {
                val movingForward = idx > curIdx && dragDelta.x >= 0f && dragCenter.x > targetRect.center.x
                val movingBackward = idx < curIdx && dragDelta.x <= 0f && dragCenter.x < targetRect.center.x
                if (movingForward || movingBackward) return idx
            } else {
                val movingDown = targetRect.center.y > curRect.center.y && dragDelta.y >= 0f
                val movingUp = targetRect.center.y < curRect.center.y && dragDelta.y <= 0f
                if (movingDown || movingUp) return idx
            }
        }
    }
    return -1
}

/**
 * Vertical press-hold-drag reorderable profile list for the Timer screen's profile dropdown.
 * Normal taps select a profile; pressing and holding lifts the row to drag it into a new slot.
 */
@Composable
fun ReorderableProfileDropdownList(
    presets: List<MeditationPreset>,
    activePresetId: Long,
    onSelectPreset: (Long) -> Unit,
    onReorderPresets: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val indication = LocalIndication.current
    val coroutineScope = rememberCoroutineScope()

    val latestOnSelect by rememberUpdatedState(onSelectPreset)
    val latestOnReorder by rememberUpdatedState(onReorderPresets)

    val localPresets = remember { mutableStateListOf<MeditationPreset>() }
    val itemBounds = remember { mutableStateMapOf<Long, Rect>() }
    val interactionSources = remember { mutableMapOf<Long, MutableInteractionSource>() }

    var draggedId by remember { mutableStateOf<Long?>(null) }
    var grabOffset by remember { mutableStateOf(Offset.Zero) }
    var fingerPos by remember { mutableStateOf(Offset.Zero) }
    var didSwap by remember { mutableStateOf(false) }
    var layoutGen by remember { mutableIntStateOf(0) }
    var pendingSwapGen by remember { mutableIntStateOf(-1) }

    LaunchedEffect(presets) {
        if (draggedId == null) {
            localPresets.clear()
            localPresets.addAll(presets)
            val validIds = presets.map { it.id }.toHashSet()
            itemBounds.keys.retainAll(validIds)
            interactionSources.keys.retainAll(validIds)
        }
    }

    fun moveByAccessibility(presetId: Long, delta: Int): Boolean {
        val fromIdx = localPresets.indexOfFirst { it.id == presetId }
        val toIdx = fromIdx + delta
        if (fromIdx == -1 || toIdx !in localPresets.indices) return false
        val moved = localPresets.removeAt(fromIdx)
        localPresets.add(toIdx, moved)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        latestOnReorder(localPresets.map { it.id })
        return true
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapOrLongPressDrag(
                    coroutineScope = coroutineScope,
                    itemBounds = itemBounds,
                    interactionSources = interactionSources,
                    canDrag = { localPresets.size >= 2 },
                    onTap = { id -> latestOnSelect(id) },
                    onDragStart = { id, hitRect, startPos ->
                        draggedId = id
                        grabOffset = startPos - hitRect.topLeft
                        fingerPos = startPos
                        didSwap = false
                        pendingSwapGen = -1
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDragMove = { id, pos, delta ->
                        fingerPos = pos
                        if (pendingSwapGen == layoutGen) return@detectTapOrLongPressDrag
                        val curRect = itemBounds[id] ?: return@detectTapOrLongPressDrag
                        val dragCenter = Offset(
                            x = curRect.center.x,
                            y = pos.y - grabOffset.y + curRect.height * 0.5f,
                        )
                        val curIdx = localPresets.indexOfFirst { it.id == id }
                        val targetIdx = findDragSwapTargetIndex(
                            orderedIds = localPresets.map { it.id },
                            itemBounds = itemBounds,
                            draggedId = id,
                            dragCenter = dragCenter,
                            dragDelta = delta,
                            verticalOnly = true,
                        )
                        if (curIdx != -1 && targetIdx != -1 && targetIdx != curIdx) {
                            val moved = localPresets.removeAt(curIdx)
                            localPresets.add(targetIdx, moved)
                            didSwap = true
                            pendingSwapGen = layoutGen
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDragEnd = {
                        val orderedIds = localPresets.map { it.id }
                        val shouldCommit = didSwap
                        draggedId = null
                        grabOffset = Offset.Zero
                        fingerPos = Offset.Zero
                        didSwap = false
                        pendingSwapGen = -1
                        if (shouldCommit) {
                            latestOnReorder(orderedIds)
                        }
                    },
                )
            },
    ) {
        localPresets.forEachIndexed { index, preset ->
            key(preset.id) {
                val isSelected = preset.id == activePresetId
                val isDragging = draggedId == preset.id
                val slotRect = itemBounds[preset.id]
                val interactionSource = remember(preset.id) {
                    interactionSources.getOrPut(preset.id) { MutableInteractionSource() }
                }

                val moveUpLabel = stringResource(R.string.cd_move_profile_up, preset.name)
                val moveDownLabel = stringResource(R.string.cd_move_profile_down, preset.name)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 1f else 0f)
                        .onGloballyPositioned { coords ->
                            itemBounds[preset.id] = coords.boundsInParent()
                            if (preset.id == draggedId) layoutGen++
                        }
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            selected = isSelected
                            onClick {
                                latestOnSelect(preset.id)
                                true
                            }
                            if (localPresets.size > 1) {
                                customActions = buildList {
                                    if (index > 0) {
                                        add(
                                            CustomAccessibilityAction(moveUpLabel) {
                                                moveByAccessibility(preset.id, -1)
                                            }
                                        )
                                    }
                                    if (index < localPresets.lastIndex) {
                                        add(
                                            CustomAccessibilityAction(moveDownLabel) {
                                                moveByAccessibility(preset.id, +1)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        .testTag("preset_dropdown_item_${preset.id}"),
                ) {
                    val dragY = if (isDragging && slotRect != null) {
                        fingerPos.y - grabOffset.y - slotRect.top
                    } else {
                        0f
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDragging) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            Color.Transparent
                        },
                        tonalElevation = if (isDragging) 4.dp else 0.dp,
                        shadowElevation = if (isDragging) 6.dp else 0.dp,
                        border = if (isDragging) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationY = dragY
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                            }
                            .clip(RoundedCornerShape(10.dp))
                            .indication(interactionSource, indication),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected || isDragging) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = when {
                                    preset.hasStages && preset.hasOpenEndedFinalStage ->
                                        "${preset.effectiveDurationSec / 60}m+ · ${preset.stages.size} stages"
                                    preset.hasStages ->
                                        "${preset.effectiveDurationSec / 60}m · ${preset.stages.size} stages"
                                    preset.hasBreathCycleTarget ->
                                        "${preset.breathCycleCount} breaths"
                                    preset.isFreeSit -> "Open"
                                    else -> "${preset.durationSec / 60}m"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 2D press-hold-drag reorderable profile chips for the Session Settings card.
 * Tapping selects a profile; holding and dragging lifts the chip to drop it in a new position.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReorderableProfileChipGroup(
    presets: List<MeditationPreset>,
    activePresetId: Long,
    onSelectPreset: (Long) -> Unit,
    onReorderPresets: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: @Composable () -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val indication = LocalIndication.current
    val coroutineScope = rememberCoroutineScope()

    val latestOnSelect by rememberUpdatedState(onSelectPreset)
    val latestOnReorder by rememberUpdatedState(onReorderPresets)

    val localPresets = remember { mutableStateListOf<MeditationPreset>() }
    val itemBounds = remember { mutableStateMapOf<Long, Rect>() }
    val interactionSources = remember { mutableMapOf<Long, MutableInteractionSource>() }

    var draggedId by remember { mutableStateOf<Long?>(null) }
    var grabOffset by remember { mutableStateOf(Offset.Zero) }
    var fingerPos by remember { mutableStateOf(Offset.Zero) }
    var didSwap by remember { mutableStateOf(false) }
    var layoutGen by remember { mutableIntStateOf(0) }
    var pendingSwapGen by remember { mutableIntStateOf(-1) }

    LaunchedEffect(presets) {
        if (draggedId == null) {
            localPresets.clear()
            localPresets.addAll(presets)
            val validIds = presets.map { it.id }.toHashSet()
            itemBounds.keys.retainAll(validIds)
            interactionSources.keys.retainAll(validIds)
        }
    }

    fun moveByAccessibility(presetId: Long, delta: Int): Boolean {
        val fromIdx = localPresets.indexOfFirst { it.id == presetId }
        val toIdx = fromIdx + delta
        if (fromIdx == -1 || toIdx !in localPresets.indices) return false
        val moved = localPresets.removeAt(fromIdx)
        localPresets.add(toIdx, moved)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        latestOnReorder(localPresets.map { it.id })
        return true
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapOrLongPressDrag(
                    coroutineScope = coroutineScope,
                    itemBounds = itemBounds,
                    interactionSources = interactionSources,
                    canDrag = { localPresets.size >= 2 },
                    onTap = { id -> latestOnSelect(id) },
                    onDragStart = { id, hitRect, startPos ->
                        draggedId = id
                        grabOffset = startPos - hitRect.topLeft
                        fingerPos = startPos
                        didSwap = false
                        pendingSwapGen = -1
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDragMove = { id, pos, delta ->
                        fingerPos = pos
                        if (pendingSwapGen == layoutGen) return@detectTapOrLongPressDrag
                        val curRect = itemBounds[id] ?: return@detectTapOrLongPressDrag
                        val dragCenter = Offset(
                            x = pos.x - grabOffset.x + curRect.width * 0.5f,
                            y = pos.y - grabOffset.y + curRect.height * 0.5f,
                        )
                        val curIdx = localPresets.indexOfFirst { it.id == id }
                        val targetIdx = findDragSwapTargetIndex(
                            orderedIds = localPresets.map { it.id },
                            itemBounds = itemBounds,
                            draggedId = id,
                            dragCenter = dragCenter,
                            dragDelta = delta,
                            verticalOnly = false,
                        )
                        if (curIdx != -1 && targetIdx != -1 && targetIdx != curIdx) {
                            val moved = localPresets.removeAt(curIdx)
                            localPresets.add(targetIdx, moved)
                            didSwap = true
                            pendingSwapGen = layoutGen
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDragEnd = {
                        val orderedIds = localPresets.map { it.id }
                        val shouldCommit = didSwap
                        draggedId = null
                        grabOffset = Offset.Zero
                        fingerPos = Offset.Zero
                        didSwap = false
                        pendingSwapGen = -1
                        if (shouldCommit) {
                            latestOnReorder(orderedIds)
                        }
                    },
                )
            },
    ) {
        localPresets.forEachIndexed { index, item ->
            key(item.id) {
                val isSelected = item.id == activePresetId
                val isDragging = draggedId == item.id
                val slotRect = itemBounds[item.id]
                val interactionSource = remember(item.id) {
                    interactionSources.getOrPut(item.id) { MutableInteractionSource() }
                }

                val moveEarlierLabel = stringResource(R.string.cd_move_profile_up, item.name)
                val moveLaterLabel = stringResource(R.string.cd_move_profile_down, item.name)
                val chipShape = RoundedCornerShape(8.dp)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .zIndex(if (isDragging) 1f else 0f)
                        .onGloballyPositioned { coords ->
                            itemBounds[item.id] = coords.boundsInParent()
                            if (item.id == draggedId) layoutGen++
                        }
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            selected = isSelected
                            onClick {
                                latestOnSelect(item.id)
                                true
                            }
                            if (localPresets.size > 1) {
                                customActions = buildList {
                                    if (index > 0) {
                                        add(
                                            CustomAccessibilityAction(moveEarlierLabel) {
                                                moveByAccessibility(item.id, -1)
                                            }
                                        )
                                    }
                                    if (index < localPresets.lastIndex) {
                                        add(
                                            CustomAccessibilityAction(moveLaterLabel) {
                                                moveByAccessibility(item.id, +1)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        .testTag("preset_chip_${item.id}"),
                ) {
                    val dragX = if (isDragging && slotRect != null) {
                        fingerPos.x - grabOffset.x - slotRect.left
                    } else {
                        0f
                    }
                    val dragY = if (isDragging && slotRect != null) {
                        fingerPos.y - grabOffset.y - slotRect.top
                    } else {
                        0f
                    }

                    Surface(
                        shape = chipShape,
                        color = when {
                            isDragging -> MaterialTheme.colorScheme.surfaceVariant
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            else -> Color.Transparent
                        },
                        tonalElevation = if (isDragging) 4.dp else 0.dp,
                        shadowElevation = if (isDragging) 6.dp else 0.dp,
                        border = BorderStroke(
                            width = if (isDragging) 1.5.dp else 1.dp,
                            color = when {
                                isDragging -> MaterialTheme.colorScheme.primary
                                isSelected -> Color.Transparent
                                else -> MaterialTheme.colorScheme.outline
                            },
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 32.dp)
                            .graphicsLayer {
                                translationX = dragX
                                translationY = dragY
                                scaleX = if (isDragging) 1.04f else 1f
                                scaleY = if (isDragging) 1.04f else 1f
                            }
                            .clip(chipShape)
                            .indication(interactionSource, indication),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = when {
                                    item.hasStages && item.hasOpenEndedFinalStage ->
                                        "${item.name} · ${item.effectiveDurationSec / 60}m+"
                                    item.hasStages ->
                                        "${item.name} · ${item.effectiveDurationSec / 60}m"
                                    item.hasBreathCycleTarget ->
                                        "${item.name} · ${item.breathCycleCount} breaths"
                                    item.isFreeSit -> "${item.name} · Open"
                                    else -> "${item.name} · ${item.durationSec / 60}m"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected || isDragging) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
        trailingContent()
    }
}
