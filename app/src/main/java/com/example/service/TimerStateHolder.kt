package com.example.service

import com.example.data.local.MeditationPreset
import com.example.data.model.BreathCadence
import com.example.data.model.IntervalMode
import com.example.data.model.SessionStage
import com.example.data.model.SessionStageCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.random.Random

enum class TimerPhase {
    IDLE,
    WARMUP,
    RUNNING,
    PAUSED,
    OVERTIME,
    COOLOFF,
    COMPLETED,
}

data class TimerSnapshot(
    val phase: TimerPhase = TimerPhase.IDLE,
    val presetId: Long = 1L,
    val presetName: String = "Morning Practice",
    val totalDurationSec: Int = 20 * 60,
    val warmupTotalSec: Int = 10,
    val cooldownTotalSec: Int = 0,
    val remainingMillis: Long = 20 * 60 * 1000L,
    val warmupRemainingMillis: Long = 0L,
    val cooldownRemainingMillis: Long = 0L,
    val elapsedMillis: Long = 0L,
    val overtimeMillis: Long = 0L,
    val elapsedMeditationSec: Int = 0,
    val pausedByInterruption: Boolean = false,
    val pausedFromPhase: TimerPhase? = null,
    val intervalMilestonesSec: List<Int> = emptyList(),
    val stages: List<SessionStage> = emptyList(),
    val currentStageIndex: Int = 0,
    val stageRemainingMillis: Long = 0L,
    val inOpenEndedFinalStage: Boolean = false,
    val openingText: String = "",
    val closingText: String = "",
    val sessionStartWallMillis: Long = 0L,
    val completedSessionId: Long? = null,
    val completedDurationSec: Int = 0,
    val completedStreak: Int = 0,
    val completedDaysLast30: Int = 0,
    val completedDaysLast7: Int = 0,
    val completedWeeklyTargetDays: Int = 6,
    val completedGraceDaysRemaining: Int = 1,
    val bellPulseCount: Int = 0,
    val activeAmbientSoundId: String? = null,
    val stageBreathPacerOverride: Boolean? = null,
    val retreatPlanId: Long? = null,
    val retreatBlockIndex: Int = -1,
    val isRetreatBreak: Boolean = false,
    val keepScreenAwakeOverride: Boolean? = null,
    val targetBreathCycles: Int = 0,
    val quietCompletionEventId: Long = 0L,
    val quietCompletionSummary: String? = null,
) {
    val isFreeSit: Boolean
        get() = stages.size < 2 && targetBreathCycles <= 0 && totalDurationSec <= 0

    val hasStages: Boolean
        get() = stages.size >= 2

    val currentStageLabel: String
        get() = stages.getOrNull(currentStageIndex)?.label.orEmpty()

    val isRetreatSession: Boolean
        get() = retreatPlanId != null && retreatBlockIndex >= 0

    val isActiveSession: Boolean
        get() = phase == TimerPhase.WARMUP ||
            phase == TimerPhase.RUNNING ||
            phase == TimerPhase.PAUSED ||
            phase == TimerPhase.OVERTIME ||
            phase == TimerPhase.COOLOFF

    val progressFraction: Float
        get() = progressForPhase(
            effectivePhase = if (phase == TimerPhase.PAUSED) {
                pausedFromPhase ?: TimerPhase.RUNNING
            } else {
                phase
            },
        )

    private fun progressForPhase(effectivePhase: TimerPhase): Float = when (effectivePhase) {
        TimerPhase.IDLE -> 0f
        TimerPhase.WARMUP -> {
            if (warmupTotalSec <= 0) 0f
            else 1f - (warmupRemainingMillis.toFloat() / (warmupTotalSec * 1000f)).coerceIn(0f, 1f)
        }
        TimerPhase.RUNNING, TimerPhase.PAUSED -> {
            if (inOpenEndedFinalStage) 1f
            else if (totalDurationSec <= 0) 0f
            else 1f - (remainingMillis.toFloat() / (totalDurationSec * 1000f)).coerceIn(0f, 1f)
        }
        TimerPhase.COOLOFF -> {
            if (cooldownTotalSec <= 0) 1f
            else 1f - (cooldownRemainingMillis.toFloat() / (cooldownTotalSec * 1000f)).coerceIn(0f, 1f)
        }
        TimerPhase.OVERTIME, TimerPhase.COMPLETED -> 1f
    }
}

object TimerStateHolder {
    private val _state = MutableStateFlow(TimerSnapshot())
    val state: StateFlow<TimerSnapshot> = _state.asStateFlow()

    fun syncIdlePreset(
        preset: MeditationPreset,
        breathCadence: BreathCadence = BreathCadence(),
    ) {
        val stages = preset.stages
        val effectiveDuration = preset.resolvedDurationSec(breathCadence)
        val targetCycles = if (preset.hasBreathCycleTarget) preset.breathCycleCount else 0
        _state.update { current ->
            if (current.phase == TimerPhase.IDLE) {
                current.copy(
                    presetId = preset.id,
                    presetName = preset.name,
                    totalDurationSec = effectiveDuration,
                    warmupTotalSec = preset.warmupSec,
                    cooldownTotalSec = preset.cooldownSec,
                    remainingMillis = effectiveDuration.coerceAtLeast(0) * 1000L,
                    warmupRemainingMillis = preset.warmupSec * 1000L,
                    cooldownRemainingMillis = preset.cooldownSec * 1000L,
                    elapsedMillis = 0L,
                    overtimeMillis = 0L,
                    elapsedMeditationSec = 0,
                    pausedByInterruption = false,
                    pausedFromPhase = null,
                    stages = stages,
                    currentStageIndex = 0,
                    stageRemainingMillis = (stages.firstOrNull()?.durationSec?.coerceAtLeast(0) ?: 0) * 1000L,
                    inOpenEndedFinalStage = false,
                    openingText = preset.openingText,
                    closingText = preset.closingText,
                    activeAmbientSoundId = stages.firstOrNull()?.ambientSoundOverride?.id ?: preset.ambientSound,
                    stageBreathPacerOverride = if (targetCycles > 0) true else stages.firstOrNull()?.breathPacerEnabled,
                    retreatPlanId = null,
                    retreatBlockIndex = -1,
                    isRetreatBreak = false,
                    keepScreenAwakeOverride = preset.keepScreenAwake,
                    targetBreathCycles = targetCycles,
                    intervalMilestonesSec = computeIntervalMilestones(
                        durationSec = effectiveDuration,
                        mode = preset.intervalModeEnum,
                        intervalSec = preset.intervalSec,
                        stages = stages,
                        random = Random(preset.id * 31L + effectiveDuration),
                    ),
                )
            } else {
                current
            }
        }
    }

    fun update(transform: (TimerSnapshot) -> TimerSnapshot) {
        _state.update(transform)
    }

    fun recordBellPulse() {
        _state.update { it.copy(bellPulseCount = it.bellPulseCount + 1) }
    }

    fun dismissCompletion(
        preset: MeditationPreset?,
        breathCadence: BreathCadence = BreathCadence(),
    ) {
        _state.update { current ->
            val stages = preset?.stages ?: current.stages
            val duration = preset?.resolvedDurationSec(breathCadence) ?: current.totalDurationSec
            val targetCycles = if (preset?.hasBreathCycleTarget == true) preset.breathCycleCount else 0
            val warmup = preset?.warmupSec ?: current.warmupTotalSec
            val cooldown = preset?.cooldownSec ?: current.cooldownTotalSec
            val milestones = if (preset != null) {
                computeIntervalMilestones(
                    durationSec = duration,
                    mode = preset.intervalModeEnum,
                    intervalSec = preset.intervalSec,
                    stages = stages,
                    random = Random(preset.id * 31L + duration),
                )
            } else {
                current.intervalMilestonesSec
            }
            TimerSnapshot(
                phase = TimerPhase.IDLE,
                presetId = preset?.id ?: current.presetId,
                presetName = preset?.name ?: current.presetName,
                totalDurationSec = duration,
                warmupTotalSec = warmup,
                cooldownTotalSec = cooldown,
                remainingMillis = duration.coerceAtLeast(0) * 1000L,
                warmupRemainingMillis = warmup * 1000L,
                cooldownRemainingMillis = cooldown * 1000L,
                elapsedMillis = 0L,
                overtimeMillis = 0L,
                elapsedMeditationSec = 0,
                pausedByInterruption = false,
                stages = stages,
                currentStageIndex = 0,
                stageRemainingMillis = (stages.firstOrNull()?.durationSec?.coerceAtLeast(0) ?: 0) * 1000L,
                inOpenEndedFinalStage = false,
                openingText = preset?.openingText ?: current.openingText,
                closingText = preset?.closingText ?: current.closingText,
                activeAmbientSoundId = stages.firstOrNull()?.ambientSoundOverride?.id ?: preset?.ambientSound,
                stageBreathPacerOverride = if (targetCycles > 0) true else stages.firstOrNull()?.breathPacerEnabled,
                retreatPlanId = null,
                retreatBlockIndex = -1,
                isRetreatBreak = false,
                keepScreenAwakeOverride = preset?.keepScreenAwake,
                targetBreathCycles = targetCycles,
                intervalMilestonesSec = milestones,
                quietCompletionEventId = current.quietCompletionEventId,
                quietCompletionSummary = current.quietCompletionSummary,
            )
        }
    }

    /**
     * Returns directly to the calm Idle OLED timer canvas without flashing [TimerPhase.COMPLETED],
     * emitting a one-shot quiet confirmation summary for a non-intrusive snackbar.
     */
    fun completeQuietly(
        preset: MeditationPreset?,
        breathCadence: BreathCadence = BreathCadence(),
        summary: String,
    ) {
        _state.update { current ->
            val stages = preset?.stages ?: current.stages
            val duration = preset?.resolvedDurationSec(breathCadence) ?: current.totalDurationSec
            val targetCycles = if (preset?.hasBreathCycleTarget == true) preset.breathCycleCount else 0
            val warmup = preset?.warmupSec ?: current.warmupTotalSec
            val cooldown = preset?.cooldownSec ?: current.cooldownTotalSec
            val milestones = if (preset != null) {
                computeIntervalMilestones(
                    durationSec = duration,
                    mode = preset.intervalModeEnum,
                    intervalSec = preset.intervalSec,
                    stages = stages,
                    random = Random(preset.id * 31L + duration),
                )
            } else {
                current.intervalMilestonesSec
            }
            TimerSnapshot(
                phase = TimerPhase.IDLE,
                presetId = preset?.id ?: current.presetId,
                presetName = preset?.name ?: current.presetName,
                totalDurationSec = duration,
                warmupTotalSec = warmup,
                cooldownTotalSec = cooldown,
                remainingMillis = duration.coerceAtLeast(0) * 1000L,
                warmupRemainingMillis = warmup * 1000L,
                cooldownRemainingMillis = cooldown * 1000L,
                elapsedMillis = 0L,
                overtimeMillis = 0L,
                elapsedMeditationSec = 0,
                pausedByInterruption = false,
                stages = stages,
                currentStageIndex = 0,
                stageRemainingMillis = (stages.firstOrNull()?.durationSec?.coerceAtLeast(0) ?: 0) * 1000L,
                inOpenEndedFinalStage = false,
                openingText = preset?.openingText ?: current.openingText,
                closingText = preset?.closingText ?: current.closingText,
                activeAmbientSoundId = stages.firstOrNull()?.ambientSoundOverride?.id ?: preset?.ambientSound,
                stageBreathPacerOverride = if (targetCycles > 0) true else stages.firstOrNull()?.breathPacerEnabled,
                retreatPlanId = null,
                retreatBlockIndex = -1,
                isRetreatBreak = false,
                keepScreenAwakeOverride = preset?.keepScreenAwake,
                targetBreathCycles = targetCycles,
                intervalMilestonesSec = milestones,
                quietCompletionEventId = current.quietCompletionEventId + 1L,
                quietCompletionSummary = summary,
            )
        }
    }

    fun computeIntervalMilestones(
        durationSec: Int,
        mode: IntervalMode,
        intervalSec: Int,
        stages: List<SessionStage> = emptyList(),
        random: Random = Random.Default,
    ): List<Int> {
        val stageBoundaries = SessionStageCodec.transitionBoundariesSec(stages)
        if (durationSec <= 15) return emptyList()
        val intervalMarks = when (mode) {
            IntervalMode.OFF -> emptyList()
            IntervalMode.HALFWAY -> {
                if (durationSec >= 60) listOf(durationSec / 2) else emptyList()
            }
            IntervalMode.QUARTERS -> {
                if (durationSec >= 120) {
                    listOf(durationSec / 4, durationSec / 2, (durationSec * 3) / 4)
                } else {
                    emptyList()
                }
            }
            IntervalMode.FIXED -> {
                if (intervalSec <= 0 || intervalSec >= durationSec) return stageBoundaries
                val marks = mutableListOf<Int>()
                var mark = intervalSec
                while (mark < durationSec - 5) {
                    marks.add(mark)
                    mark += intervalSec
                }
                marks
            }
            IntervalMode.RANDOM -> {
                computeRandomMilestones(durationSec, intervalSec, random)
            }
        }
        // Merge stage boundaries (avoiding chimes within 10s of each other)
        if (stageBoundaries.isEmpty()) return intervalMarks
        val filteredIntervals = intervalMarks.filter { mark ->
            stageBoundaries.none { kotlin.math.abs(it - mark) < 10 }
        }
        return (stageBoundaries + filteredIntervals).distinct().sorted()
    }

    /**
     * Generates well-spaced unpredictable mindfulness chimes across a timed session.
     * Uses [averageSpacingSec] as the approximate spacing, staying clear of the opening and closing edges.
     */
    fun computeRandomMilestones(
        durationSec: Int,
        averageSpacingSec: Int,
        random: Random = Random.Default,
    ): List<Int> {
        if (durationSec < 90) return emptyList()
        val edgeBuffer = (durationSec * 0.12).toInt().coerceIn(30, 75)
        val usableWindow = durationSec - edgeBuffer * 2
        if (usableWindow < 30) return emptyList()

        val safeSpacing = averageSpacingSec.coerceIn(60, 3600)
        val approxCount = ((durationSec.toDouble() / safeSpacing) - 0.35)
            .toInt()
            .coerceIn(1, (usableWindow / 45).coerceAtLeast(1).coerceAtMost(12))

        val slotSize = usableWindow.toDouble() / approxCount
        val marks = mutableListOf<Int>()
        for (i in 0 until approxCount) {
            val slotStart = edgeBuffer + (i * slotSize).toInt()
            val slotEnd = (edgeBuffer + ((i + 1) * slotSize).toInt()).coerceAtMost(durationSec - edgeBuffer)
            val margin = ((slotEnd - slotStart) * 0.18).toInt()
            val lo = (slotStart + margin).coerceAtMost(slotEnd)
            val hi = (slotEnd - margin).coerceAtLeast(lo)
            val chosen = if (hi > lo) random.nextInt(lo, hi + 1) else lo
            if (marks.isEmpty() || chosen - marks.last() >= 30) {
                marks.add(chosen)
            }
        }
        return marks.sorted()
    }

    /**
     * Resolves active stage index and remaining millis in that stage from elapsed meditation millis.
     */
    fun resolveStageProgress(
        stages: List<SessionStage>,
        elapsedMs: Long,
    ): Pair<Int, Long> {
        if (stages.size < 2) return 0 to 0L
        var cursorMs = 0L
        for (i in stages.indices) {
            val stage = stages[i]
            if (stage.isOpenEnded) {
                return i to 0L
            }
            val stageDurMs = stage.durationSec.coerceAtLeast(0) * 1000L
            val stageEndMs = cursorMs + stageDurMs
            if (elapsedMs < stageEndMs || i == stages.lastIndex) {
                return i to (stageEndMs - elapsedMs).coerceAtLeast(0L)
            }
            cursorMs = stageEndMs
        }
        return stages.lastIndex to 0L
    }
}
