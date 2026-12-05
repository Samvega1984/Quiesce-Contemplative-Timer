package com.example.service

import com.example.data.local.MeditationPreset
import com.example.data.model.IntervalMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class TimerPhase {
    IDLE,
    WARMUP,
    RUNNING,
    PAUSED,
    OVERTIME,
    COMPLETED,
}

data class TimerSnapshot(
    val phase: TimerPhase = TimerPhase.IDLE,
    val presetId: Long = 1L,
    val presetName: String = "Morning Sit",
    val totalDurationSec: Int = 20 * 60,
    val warmupTotalSec: Int = 10,
    val remainingMillis: Long = 20 * 60 * 1000L,
    val warmupRemainingMillis: Long = 0L,
    val elapsedMillis: Long = 0L,
    val overtimeMillis: Long = 0L,
    val elapsedMeditationSec: Int = 0,
    val pausedByInterruption: Boolean = false,
    val intervalMilestonesSec: List<Int> = emptyList(),
    val sessionStartWallMillis: Long = 0L,
    val completedSessionId: Long? = null,
    val completedDurationSec: Int = 0,
    val completedStreak: Int = 0,
    val bellPulseCount: Int = 0,
) {
    val isFreeSit: Boolean
        get() = totalDurationSec <= 0

    val isActiveSession: Boolean
        get() = phase == TimerPhase.WARMUP ||
            phase == TimerPhase.RUNNING ||
            phase == TimerPhase.PAUSED ||
            phase == TimerPhase.OVERTIME

    val progressFraction: Float
        get() = when (phase) {
            TimerPhase.IDLE -> 0f
            TimerPhase.WARMUP -> {
                if (warmupTotalSec <= 0) 0f
                else 1f - (warmupRemainingMillis.toFloat() / (warmupTotalSec * 1000f)).coerceIn(0f, 1f)
            }
            TimerPhase.RUNNING, TimerPhase.PAUSED -> {
                if (totalDurationSec <= 0) 0f
                else 1f - (remainingMillis.toFloat() / (totalDurationSec * 1000f)).coerceIn(0f, 1f)
            }
            TimerPhase.OVERTIME, TimerPhase.COMPLETED -> 1f
        }
}

object TimerStateHolder {
    private val _state = MutableStateFlow(TimerSnapshot())
    val state: StateFlow<TimerSnapshot> = _state.asStateFlow()

    fun syncIdlePreset(preset: MeditationPreset) {
        _state.update { current ->
            if (current.phase == TimerPhase.IDLE) {
                current.copy(
                    presetId = preset.id,
                    presetName = preset.name,
                    totalDurationSec = preset.durationSec,
                    warmupTotalSec = preset.warmupSec,
                    remainingMillis = preset.durationSec.coerceAtLeast(0) * 1000L,
                    warmupRemainingMillis = preset.warmupSec * 1000L,
                    elapsedMillis = 0L,
                    overtimeMillis = 0L,
                    elapsedMeditationSec = 0,
                    pausedByInterruption = false,
                    intervalMilestonesSec = computeIntervalMilestones(
                        durationSec = preset.durationSec,
                        mode = preset.intervalModeEnum,
                        intervalSec = preset.intervalSec,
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

    fun dismissCompletion(preset: MeditationPreset?) {
        _state.update { current ->
            val duration = preset?.durationSec ?: current.totalDurationSec
            val warmup = preset?.warmupSec ?: current.warmupTotalSec
            val milestones = if (preset != null) {
                computeIntervalMilestones(preset.durationSec, preset.intervalModeEnum, preset.intervalSec)
            } else {
                current.intervalMilestonesSec
            }
            TimerSnapshot(
                phase = TimerPhase.IDLE,
                presetId = preset?.id ?: current.presetId,
                presetName = preset?.name ?: current.presetName,
                totalDurationSec = duration,
                warmupTotalSec = warmup,
                remainingMillis = duration.coerceAtLeast(0) * 1000L,
                warmupRemainingMillis = warmup * 1000L,
                elapsedMillis = 0L,
                overtimeMillis = 0L,
                elapsedMeditationSec = 0,
                pausedByInterruption = false,
                intervalMilestonesSec = milestones,
            )
        }
    }

    fun computeIntervalMilestones(
        durationSec: Int,
        mode: IntervalMode,
        intervalSec: Int,
    ): List<Int> {
        if (durationSec <= 15) return emptyList()
        return when (mode) {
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
                if (intervalSec <= 0 || intervalSec >= durationSec) return emptyList()
                val marks = mutableListOf<Int>()
                var mark = intervalSec
                while (mark < durationSec - 5) {
                    marks.add(mark)
                    mark += intervalSec
                }
                marks
            }
        }
    }
}
