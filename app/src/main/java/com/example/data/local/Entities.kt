package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.IntervalMode
import com.example.data.model.PracticeTags
import com.example.data.model.SessionStage
import com.example.data.model.SessionStageCodec
import com.example.data.stats.CalendarDay
import java.util.TimeZone

@Entity(
    tableName = "sessions",
    indices = [Index(value = ["local_date_iso"], name = "index_sessions_local_date_iso")],
)
data class MeditationSession(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "start_timestamp")
    val startTimestamp: Long,
    @ColumnInfo(name = "duration_seconds")
    val durationSeconds: Int,
    @ColumnInfo(name = "preset_name")
    val presetName: String,
    @ColumnInfo(name = "notes")
    val notes: String = "",
    @ColumnInfo(name = "tags")
    val tags: String = "",
    /** Civil date (`YYYY-MM-DD`) in the timezone where the sit took place so travel never shifts dates. */
    @ColumnInfo(name = "local_date_iso")
    val localDateIso: String = "",
    /** UTC offset in minutes when the sit took place (e.g., -480 for PST). */
    @ColumnInfo(name = "utc_offset_minutes")
    val utcOffsetMinutes: Int? = null,
    /** Optional non-evaluative post-sit affect label (e.g., Settled, Restless, Clear, Heavy, Grateful). */
    @ColumnInfo(name = "affect_tag")
    val affectTag: String = "",
) {
    val tagList: List<String> get() = PracticeTags.decode(tags)

    /**
     * Resolves the timezone-safe civil calendar day for this session, preferring persisted
     * [localDateIso] and gracefully falling back to [startTimestamp] for legacy records.
     */
    fun resolvedCalendarDay(): CalendarDay =
        CalendarDay.parseIsoOrNull(localDateIso) ?: CalendarDay.fromEpochMillis(startTimestamp)

    fun withCivilDateResolved(): MeditationSession {
        if (localDateIso.isNotBlank() && CalendarDay.parseIsoOrNull(localDateIso) != null) {
            return this
        }
        val day = CalendarDay.fromEpochMillis(startTimestamp)
        val offsetMin = utcOffsetMinutes ?: (TimeZone.getDefault().getOffset(startTimestamp) / 60_000)
        return copy(
            localDateIso = day.toIsoString(),
            utcOffsetMinutes = offsetMin,
        )
    }
}

@Entity(tableName = "presets")
data class MeditationPreset(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "duration_sec")
    val durationSec: Int,
    @ColumnInfo(name = "warmup_sec")
    val warmupSec: Int = 10,
    @ColumnInfo(name = "start_bell")
    val startBell: String = BellSound.TIBETAN_BOWL.id,
    @ColumnInfo(name = "start_bell_strikes")
    val startBellStrikes: Int = 1,
    @ColumnInfo(name = "interval_mode")
    val intervalMode: String = IntervalMode.OFF.id,
    @ColumnInfo(name = "interval_sec")
    val intervalSec: Int = 300,
    @ColumnInfo(name = "interval_bell")
    val intervalBell: String = BellSound.WOODBLOCK.id,
    @ColumnInfo(name = "end_bell")
    val endBell: String = BellSound.ZEN_GONG.id,
    @ColumnInfo(name = "end_bell_strikes")
    val endBellStrikes: Int = 3,
    @ColumnInfo(name = "bell_strike_interval_sec")
    val bellStrikeIntervalSec: Int = 0,
    @ColumnInfo(name = "pre_end_bell_sec")
    val preEndBellSec: Int = 0,
    @ColumnInfo(name = "ambient_sound")
    val ambientSound: String = AmbientSound.SILENCE.id,
    @ColumnInfo(name = "auto_dnd")
    val autoDnd: Boolean? = null,
    @ColumnInfo(name = "overtime_enabled")
    val overtimeEnabled: Boolean? = null,
    @ColumnInfo(name = "keep_screen_awake")
    val keepScreenAwake: Boolean? = null,
    @ColumnInfo(name = "breath_pacer_enabled")
    val breathPacerEnabled: Boolean? = null,
    @ColumnInfo(name = "stages_json")
    val stagesJson: String = "",
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    /** Optional post-end silent re-entry / cool-off phase in seconds (0..180). */
    @ColumnInfo(name = "cooldown_sec")
    val cooldownSec: Int = 0,
    /** Optional brief silent intention or opening prayer shown during warm-up. */
    @ColumnInfo(name = "opening_text")
    val openingText: String = "",
    /** Optional brief closing reflection or prayer shown during cool-off/re-entry. */
    @ColumnInfo(name = "closing_text")
    val closingText: String = "",
    /** Optional breath-cycle count target (0 = timed duration; 1..120 = target number of breath cycles). */
    @ColumnInfo(name = "breath_cycle_count")
    val breathCycleCount: Int = 0,
) {
    val stages: List<SessionStage> get() = SessionStageCodec.decode(stagesJson)
    val hasStages: Boolean get() = stages.size >= 2
    val hasOpenEndedFinalStage: Boolean get() = hasStages && stages.last().isOpenEnded
    val hasBreathCycleTarget: Boolean get() = !hasStages && breathCycleCount > 0
    val effectiveDurationSec: Int
        get() = if (hasStages) {
            stages.filterNot { it.isOpenEnded }.sumOf { it.durationSec }
        } else {
            durationSec
        }

    /**
     * Resolves the effective session duration in seconds, computing exact duration from
     * [breathCycleCount] * [cadence] when cycle-count mode is enabled on this profile.
     */
    fun resolvedDurationSec(cadence: com.example.data.model.BreathCadence): Int {
        if (hasBreathCycleTarget) {
            val totalSec = kotlin.math.ceil(breathCycleCount * cadence.cycleDurationSec).toInt()
            return totalSec.coerceIn(30, 180 * 60)
        }
        return effectiveDurationSec
    }

    val isFreeSit: Boolean get() = !hasStages && !hasBreathCycleTarget && durationSec <= 0
    val startBellEnum: BellSound get() = BellSound.fromId(startBell)
    val intervalModeEnum: IntervalMode get() = IntervalMode.fromId(intervalMode)
    val intervalBellEnum: BellSound get() = BellSound.fromId(intervalBell)
    val endBellEnum: BellSound get() = BellSound.fromId(endBell)
    val ambientSoundEnum: AmbientSound get() = AmbientSound.fromId(ambientSound)

    fun effectiveAutoDnd(appDefault: Boolean): Boolean = autoDnd ?: appDefault
    fun effectiveOvertime(appDefault: Boolean): Boolean = overtimeEnabled ?: appDefault
    fun effectiveKeepScreenAwake(appDefault: Boolean): Boolean = keepScreenAwake ?: appDefault
    fun effectiveBreathPacer(appDefault: Boolean): Boolean =
        if (hasBreathCycleTarget) true else (breathPacerEnabled ?: appDefault)

    val hasBehaviorOverrides: Boolean
        get() = autoDnd != null || overtimeEnabled != null || keepScreenAwake != null || breathPacerEnabled != null

    val hasRitualFrames: Boolean
        get() = cooldownSec > 0 || openingText.isNotBlank() || closingText.isNotBlank()

    /**
     * Normalizes [stagesJson] (clearing malformed or single-stage payloads), clamps [cooldownSec]
     * and text frames, and clears [preEndBellSec] if this profile is an Open Session, ends with an
     * open-ended stage, or its effective duration is shorter than or equal to [preEndBellSec].
     */
    fun sanitized(): MeditationPreset {
        val cleanStagesJson = if (stagesJson.isBlank()) {
            ""
        } else {
            SessionStageCodec.encode(SessionStageCodec.decode(stagesJson))
        }
        val decoded = SessionStageCodec.decode(cleanStagesJson)
        val hasOpenTail = decoded.size >= 2 && decoded.last().isOpenEnded
        val effDur = if (decoded.size >= 2) {
            decoded.filterNot { it.isOpenEnded }.sumOf { it.durationSec }
        } else {
            durationSec
        }
        val isOpen = decoded.size < 2 && breathCycleCount <= 0 && durationSec <= 0
        val validBreathCycles = if (decoded.size >= 2) 0 else breathCycleCount.coerceIn(0, 120)
        val validPreEnd = if (isOpen || hasOpenTail || (validBreathCycles == 0 && effDur <= preEndBellSec)) 0 else preEndBellSec
        val validCooldown = if (isOpen || hasOpenTail) 0 else cooldownSec.coerceIn(0, 180)
        val cleanOpening = openingText.trim().take(160)
        val cleanClosing = closingText.trim().take(160)
        return if (
            validPreEnd == preEndBellSec &&
            cleanStagesJson == stagesJson &&
            validCooldown == cooldownSec &&
            cleanOpening == openingText &&
            cleanClosing == closingText &&
            validBreathCycles == breathCycleCount
        ) {
            this
        } else {
            copy(
                preEndBellSec = validPreEnd,
                stagesJson = cleanStagesJson,
                cooldownSec = validCooldown,
                openingText = cleanOpening,
                closingText = cleanClosing,
                breathCycleCount = validBreathCycles,
            )
        }
    }
}

@Entity(tableName = "personal_quotes")
data class PersonalQuote(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "text")
    val text: String,
    @ColumnInfo(name = "source")
    val source: String = "",
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "retreat_plans")
data class RetreatPlan(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "blocks_json")
    val blocksJson: String = "",
    @ColumnInfo(name = "active_block_index")
    val activeBlockIndex: Int = 0,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean = false,
    @ColumnInfo(name = "started_at")
    val startedAt: Long = 0L,
    @ColumnInfo(name = "completed_blocks_mask")
    val completedBlocksMask: Long = 0L,
) {
    val blocks: List<com.example.data.model.RetreatBlock>
        get() = com.example.data.model.RetreatBlockCodec.decode(blocksJson)

    val completedCount: Int
        get() = com.example.data.model.RetreatBlockCodec.completedCount(completedBlocksMask, blocks.size)

    val isFinished: Boolean
        get() = blocks.isNotEmpty() && completedCount >= blocks.size

    val currentBlock: com.example.data.model.RetreatBlock?
        get() = blocks.getOrNull(activeBlockIndex)
}
