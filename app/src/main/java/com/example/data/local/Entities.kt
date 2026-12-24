package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.IntervalMode
import com.example.data.model.PracticeTags
import com.example.data.model.SessionStage
import com.example.data.model.SessionStageCodec

@Entity(tableName = "sessions")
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
) {
    val tagList: List<String> get() = PracticeTags.decode(tags)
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
    @ColumnInfo(name = "stages_json")
    val stagesJson: String = "",
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
) {
    val stages: List<SessionStage> get() = SessionStageCodec.decode(stagesJson)
    val hasStages: Boolean get() = stages.size >= 2
    val effectiveDurationSec: Int get() = if (hasStages) stages.sumOf { it.durationSec } else durationSec
    val isFreeSit: Boolean get() = !hasStages && durationSec <= 0
    val startBellEnum: BellSound get() = BellSound.fromId(startBell)
    val intervalModeEnum: IntervalMode get() = IntervalMode.fromId(intervalMode)
    val intervalBellEnum: BellSound get() = BellSound.fromId(intervalBell)
    val endBellEnum: BellSound get() = BellSound.fromId(endBell)
    val ambientSoundEnum: AmbientSound get() = AmbientSound.fromId(ambientSound)

    fun effectiveAutoDnd(appDefault: Boolean): Boolean = autoDnd ?: appDefault
    fun effectiveOvertime(appDefault: Boolean): Boolean = overtimeEnabled ?: appDefault
    fun effectiveKeepScreenAwake(appDefault: Boolean): Boolean = keepScreenAwake ?: appDefault

    val hasBehaviorOverrides: Boolean
        get() = autoDnd != null || overtimeEnabled != null || keepScreenAwake != null

    /**
     * Normalizes [stagesJson] (clearing malformed or single-stage payloads) and clears
     * [preEndBellSec] if this profile is an Open Session or its effective duration is
     * shorter than or equal to [preEndBellSec].
     */
    fun sanitized(): MeditationPreset {
        val cleanStagesJson = if (stagesJson.isBlank()) {
            ""
        } else {
            SessionStageCodec.encode(SessionStageCodec.decode(stagesJson))
        }
        val validPreEnd = if (isFreeSit || effectiveDurationSec <= preEndBellSec) 0 else preEndBellSec
        return if (validPreEnd == preEndBellSec && cleanStagesJson == stagesJson) {
            this
        } else {
            copy(preEndBellSec = validPreEnd, stagesJson = cleanStagesJson)
        }
    }
}
