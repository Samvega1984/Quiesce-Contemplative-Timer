package com.example.data.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Distinct phases within a contemplative breath cycle.
 * Zero-duration phases (such as [INHALE_TOP_UP] outside Cyclic Sighing or holds)
 * are skipped seamlessly.
 */
enum class BreathPhase(val label: String, val warmupLabel: String) {
    INHALE("Breathe in", "Settle in · Breathe in"),
    INHALE_TOP_UP("Top-up breath", "Settle in · Top-up breath"),
    HOLD_IN("Hold", "Settle in · Hold"),
    EXHALE("Breathe out", "Settle in · Breathe out"),
    HOLD_OUT("Rest", "Settle in · Rest"),
}

data class BreathPhaseSample(
    val phase: BreathPhase,
    /** Normalized progress within the current phase [0f, 1f]. */
    val phaseProgress: Float,
    /** Smooth visual halo expansion level [0f = empty, 1f = full]. */
    val haloProgress: Float,
    /** Monotonic phase transition index since session start, for haptic edge detection. */
    val transitionIndex: Long,
    /** Total duration of the current phase in milliseconds (for amplitude-modulated haptics). */
    val phaseDurationMs: Long = 4000L,
)

/**
 * High-precision (0.1 s / decisecond) contemplative breathwork cadence supporting:
 * - Resonance 0.1 Hz (4.5s inhale / 5.5s exhale = 6 breaths/min)
 * - Cyclic Sighing (3.0s inhale + 1.5s top-up inhale / 6.0s exhale)
 * - Classic 2-phase and 4-phase rhythms (Calm 4·6, Coherent 5·5, Box 4·4·4·4, Relax 4·7·8)
 *
 * All phase fields are stored in tenths of a second ([inhaleTenths] = 45 means 4.5 s).
 */
data class BreathCadence(
    val inhaleTenths: Int = 45,
    val holdInTenths: Int = 0,
    val exhaleTenths: Int = 55,
    val holdOutTenths: Int = 0,
    val inhaleTopUpTenths: Int = 0,
) {
    /** Backward-compatible whole-second constructor. */
    constructor(
        inhaleSec: Int,
        holdInSec: Int = 0,
        exhaleSec: Int,
        holdOutSec: Int = 0,
    ) : this(
        inhaleTenths = inhaleSec * 10,
        holdInTenths = holdInSec * 10,
        exhaleTenths = exhaleSec * 10,
        holdOutTenths = holdOutSec * 10,
        inhaleTopUpTenths = 0,
    )

    val safeInhaleTenths: Int get() = inhaleTenths.coerceIn(MIN_ACTIVE_TENTHS, MAX_PHASE_TENTHS)
    val safeInhaleTopUpTenths: Int get() = inhaleTopUpTenths.coerceIn(0, MAX_TOP_UP_TENTHS)
    val safeHoldInTenths: Int get() = holdInTenths.coerceIn(0, MAX_PHASE_TENTHS)
    val safeExhaleTenths: Int get() = exhaleTenths.coerceIn(MIN_ACTIVE_TENTHS, MAX_PHASE_TENTHS)
    val safeHoldOutTenths: Int get() = holdOutTenths.coerceIn(0, MAX_PHASE_TENTHS)

    val safeInhaleSec: Int get() = (safeInhaleTenths / 10.0).roundToInt().coerceIn(MIN_ACTIVE_SEC, MAX_PHASE_SEC)
    val safeHoldInSec: Int get() = (safeHoldInTenths / 10.0).roundToInt().coerceIn(0, MAX_PHASE_SEC)
    val safeExhaleSec: Int get() = (safeExhaleTenths / 10.0).roundToInt().coerceIn(MIN_ACTIVE_SEC, MAX_PHASE_SEC)
    val safeHoldOutSec: Int get() = (safeHoldOutTenths / 10.0).roundToInt().coerceIn(0, MAX_PHASE_SEC)

    val isCyclicSigh: Boolean get() = safeInhaleTopUpTenths > 0

    val totalCycleTenths: Int
        get() = safeInhaleTenths + safeInhaleTopUpTenths + safeHoldInTenths + safeExhaleTenths + safeHoldOutTenths

    val totalCycleSec: Double
        get() = totalCycleTenths.coerceAtLeast(20) / 10.0

    val cycleDurationSec: Double
        get() = totalCycleSec

    val totalCycleMs: Long
        get() = totalCycleTenths.coerceAtLeast(20) * 100L

    fun sanitized(): BreathCadence = BreathCadence(
        inhaleTenths = safeInhaleTenths,
        holdInTenths = safeHoldInTenths,
        exhaleTenths = safeExhaleTenths,
        holdOutTenths = safeHoldOutTenths,
        inhaleTopUpTenths = safeInhaleTopUpTenths,
    )

    /** Full breath frequency in Hz (e.g., 0.10 Hz = 6 breaths/min) for ambient/harmonic pacing. */
    val cycleRateHz: Double
        get() = 1.0 / totalCycleSec.coerceAtLeast(2.0)

    val breathsPerMinute: Double
        get() = 60.0 / totalCycleSec.coerceAtLeast(2.0)

    val hasHolds: Boolean
        get() = safeHoldInTenths > 0 || safeHoldOutTenths > 0

    val compactLabel: String
        get() = when {
            isCyclicSigh -> "${formatTenths(safeInhaleTenths)}+${formatTenths(safeInhaleTopUpTenths)} / ${formatTenths(safeExhaleTenths)}"
            safeHoldInTenths == 0 && safeHoldOutTenths == 0 ->
                "${formatTenths(safeInhaleTenths)} / ${formatTenths(safeExhaleTenths)}"
            safeHoldOutTenths == 0 ->
                "${formatTenthsBare(safeInhaleTenths)}-${formatTenthsBare(safeHoldInTenths)}-${formatTenthsBare(safeExhaleTenths)}"
            else ->
                "${formatTenthsBare(safeInhaleTenths)}-${formatTenthsBare(safeHoldInTenths)}-${formatTenthsBare(safeExhaleTenths)}-${formatTenthsBare(safeHoldOutTenths)}"
        }

    val matchingPreset: BreathPreset?
        get() = BreathPreset.entries.firstOrNull {
            it.cadence.safeInhaleTenths == safeInhaleTenths &&
                it.cadence.safeInhaleTopUpTenths == safeInhaleTopUpTenths &&
                it.cadence.safeHoldInTenths == safeHoldInTenths &&
                it.cadence.safeExhaleTenths == safeExhaleTenths &&
                it.cadence.safeHoldOutTenths == safeHoldOutTenths
        }

    /**
     * Evaluates the breath phase and smooth halo expansion at [elapsedMs] into a session.
     * Shared by Compose visual halo, somatic haptic engine, and harmonic breath tone generator
     * so visual, tactile, and auditory cues stay tightly locked in phase.
     */
    fun evaluateAt(elapsedMs: Long): BreathPhaseSample {
        val safeElapsed = elapsedMs.coerceAtLeast(0L)
        val inMs = safeInhaleTenths * 100L
        val topUpMs = safeInhaleTopUpTenths * 100L
        val holdInMs = safeHoldInTenths * 100L
        val exMs = safeExhaleTenths * 100L
        val holdOutMs = safeHoldOutTenths * 100L
        val cycleMs = (inMs + topUpMs + holdInMs + exMs + holdOutMs).coerceAtLeast(1000L)

        val phasesPerCycle = 2L +
            (if (topUpMs > 0L) 1L else 0L) +
            (if (holdInMs > 0L) 1L else 0L) +
            (if (holdOutMs > 0L) 1L else 0L)
        val completedCycles = safeElapsed / cycleMs
        val posMs = safeElapsed % cycleMs

        val baseIdx = completedCycles * phasesPerCycle
        var cursor = 0L
        var offset = 0L

        // Phase 1: Primary Inhale (reaches 0.78 when followed by a cyclic top-up inhale, else 1.0)
        val inhalePeak = if (topUpMs > 0L) 0.78f else 1.0f
        if (posMs < cursor + inMs) {
            val t = ((posMs - cursor).toFloat() / inMs.toFloat()).coerceIn(0f, 1f)
            val halo = (0.5f - 0.5f * cos(t * PI).toFloat()) * inhalePeak
            return BreathPhaseSample(BreathPhase.INHALE, t, halo, baseIdx + offset, inMs)
        }
        cursor += inMs
        offset++

        // Optional Phase 1b: Cyclic Sighing top-up inhale (0.78 -> 1.0)
        if (topUpMs > 0L) {
            if (posMs < cursor + topUpMs) {
                val t = ((posMs - cursor).toFloat() / topUpMs.toFloat()).coerceIn(0f, 1f)
                val halo = inhalePeak + (1.0f - inhalePeak) * (0.5f - 0.5f * cos(t * PI).toFloat())
                return BreathPhaseSample(BreathPhase.INHALE_TOP_UP, t, halo, baseIdx + offset, topUpMs)
            }
            cursor += topUpMs
            offset++
        }

        // Phase 2: Hold (full)
        if (holdInMs > 0L) {
            if (posMs < cursor + holdInMs) {
                val t = ((posMs - cursor).toFloat() / holdInMs.toFloat()).coerceIn(0f, 1f)
                return BreathPhaseSample(BreathPhase.HOLD_IN, t, 1f, baseIdx + offset, holdInMs)
            }
            cursor += holdInMs
            offset++
        }

        // Phase 3: Exhale (1.0 -> 0.0)
        if (posMs < cursor + exMs || holdOutMs <= 0L) {
            val t = ((posMs - cursor).toFloat() / exMs.toFloat()).coerceIn(0f, 1f)
            val halo = 0.5f + 0.5f * cos(t * PI).toFloat()
            return BreathPhaseSample(BreathPhase.EXHALE, t, halo, baseIdx + offset, exMs)
        }
        cursor += exMs
        offset++

        // Phase 4: Rest (empty hold)
        val t = ((posMs - cursor).toFloat() / holdOutMs.toFloat()).coerceIn(0f, 1f)
        return BreathPhaseSample(BreathPhase.HOLD_OUT, t, 0f, baseIdx + offset, holdOutMs)
    }

    companion object {
        const val MIN_ACTIVE_SEC = 2
        const val MAX_PHASE_SEC = 12
        const val MIN_ACTIVE_TENTHS = 15 // 1.5 s
        const val MAX_PHASE_TENTHS = 120 // 12.0 s
        const val MAX_TOP_UP_TENTHS = 40 // 4.0 s

        fun formatTenths(tenths: Int): String = "${formatTenthsBare(tenths)}s"

        fun formatTenthsBare(tenths: Int): String {
            val safe = tenths.coerceAtLeast(0)
            val whole = safe / 10
            val frac = safe % 10
            return if (frac == 0) "$whole" else "$whole.$frac"
        }

        /**
         * Resolves effective breath pacer activation using strict specificity precedence:
         * Stage override -> Profile override -> Global app preference.
         */
        fun resolveEffectiveEnabled(
            globalEnabled: Boolean,
            profileOverride: Boolean? = null,
            stageOverride: Boolean? = null,
        ): Boolean = stageOverride ?: profileOverride ?: globalEnabled
    }
}

enum class BreathPreset(
    val displayName: String,
    val subtitle: String,
    val cadence: BreathCadence,
) {
    RESONANCE_01_HZ(
        displayName = "Resonance 0.1 Hz",
        subtitle = "4.5s / 5.5s · 6 breaths/min autonomic balance",
        cadence = BreathCadence(inhaleTenths = 45, holdInTenths = 0, exhaleTenths = 55, holdOutTenths = 0),
    ),
    CYCLIC_SIGHING(
        displayName = "Cyclic Sighing",
        subtitle = "3s + 1.5s double inhale · 6s exhale calm release",
        cadence = BreathCadence(
            inhaleTenths = 30,
            inhaleTopUpTenths = 15,
            holdInTenths = 0,
            exhaleTenths = 60,
            holdOutTenths = 0,
        ),
    ),
    CALM_4_6(
        displayName = "Calm 4 · 6",
        subtitle = "Longer exhale settles the nervous system",
        cadence = BreathCadence(inhaleTenths = 40, holdInTenths = 0, exhaleTenths = 60, holdOutTenths = 0),
    ),
    COHERENT_5_5(
        displayName = "Coherent 5 · 5",
        subtitle = "Balanced 6-breaths/min equal rhythm",
        cadence = BreathCadence(inhaleTenths = 50, holdInTenths = 0, exhaleTenths = 50, holdOutTenths = 0),
    ),
    BOX_4_4_4_4(
        displayName = "Box 4 · 4 · 4 · 4",
        subtitle = "Steady four-part equilibrium",
        cadence = BreathCadence(inhaleTenths = 40, holdInTenths = 40, exhaleTenths = 40, holdOutTenths = 40),
    ),
    RELAX_4_7_8(
        displayName = "Relax 4 · 7 · 8",
        subtitle = "Evening unwind and deep release",
        cadence = BreathCadence(inhaleTenths = 40, holdInTenths = 70, exhaleTenths = 80, holdOutTenths = 0),
    ),
}
