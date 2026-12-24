package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.IntervalMode
import com.example.data.preferences.UserPreferences
import com.example.data.quotes.QuoteTradition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RestoredPreferences(
    val quoteTraditionsCsv: String? = null,
    val dailyGoalMinutes: Int? = null,
    val dailyGoalSeconds: Int? = null,
    val bellVolume: Float? = null,
    val ambientVolume: Float? = null,
    val ambientFadeOutSec: Int? = null,
    val ambientAutoStopMin: Int? = null,
    val ambientSpeakerOptimization: Boolean? = null,
    val ambientBreathModulation: Boolean? = null,
    val autoDndEnabled: Boolean? = null,
    val pauseOnInterruption: Boolean? = null,
    val overtimeEnabled: Boolean? = null,
    val keepScreenAwake: Boolean? = null,
    val aodTimerEnabled: Boolean? = null,
    val vibrationFallback: Boolean? = null,
    val silentMode: Boolean? = null,
    val headphonesOnlyAudio: Boolean? = null,
    val faceDownBlackout: Boolean? = null,
    val walkingTouchLock: Boolean? = null,
    val pureBlackBackground: Boolean? = null,
    val highVisibilityMode: Boolean? = null,
    val visualBellCue: Boolean? = null,
    val hideStreak: Boolean? = null,
    val breathPacerEnabled: Boolean? = null,
    val breathInhaleSec: Int? = null,
    val breathExhaleSec: Int? = null,
    val volumeKeyControls: Boolean? = null,
    val healthConnectEnabled: Boolean? = null,
    val reminderEnabled: Boolean? = null,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val reminderMessage: String? = null,
    val reminderSkipIfGoalMet: Boolean? = null,
    val mindfulnessBellEnabled: Boolean? = null,
    val mindfulnessBellIntervalMin: Int? = null,
    val mindfulnessBellStartHour: Int? = null,
    val mindfulnessBellEndHour: Int? = null,
    val mindfulnessBellSoundId: String? = null,
    val watchBridgeModeId: String? = null,
    val watchCueOnStart: Boolean? = null,
    val watchCueOnInterval: Boolean? = null,
    val watchCueOnEnd: Boolean? = null,
) {
    val hasAnyValues: Boolean
        get() = quoteTraditionsCsv != null ||
            dailyGoalMinutes != null ||
            dailyGoalSeconds != null ||
            bellVolume != null ||
            ambientVolume != null ||
            ambientFadeOutSec != null ||
            ambientAutoStopMin != null ||
            ambientSpeakerOptimization != null ||
            ambientBreathModulation != null ||
            autoDndEnabled != null ||
            pauseOnInterruption != null ||
            overtimeEnabled != null ||
            keepScreenAwake != null ||
            aodTimerEnabled != null ||
            vibrationFallback != null ||
            silentMode != null ||
            headphonesOnlyAudio != null ||
            faceDownBlackout != null ||
            walkingTouchLock != null ||
            pureBlackBackground != null ||
            highVisibilityMode != null ||
            visualBellCue != null ||
            hideStreak != null ||
            breathPacerEnabled != null ||
            breathInhaleSec != null ||
            breathExhaleSec != null ||
            volumeKeyControls != null ||
            healthConnectEnabled != null ||
            reminderEnabled != null ||
            reminderHour != null ||
            reminderMinute != null ||
            reminderMessage != null ||
            reminderSkipIfGoalMet != null ||
            mindfulnessBellEnabled != null ||
            mindfulnessBellIntervalMin != null ||
            mindfulnessBellStartHour != null ||
            mindfulnessBellEndHour != null ||
            mindfulnessBellSoundId != null ||
            watchBridgeModeId != null ||
            watchCueOnStart != null ||
            watchCueOnInterval != null ||
            watchCueOnEnd != null
}

data class ImportResult(
    val importedSessions: Int,
    val skippedDuplicates: Int,
    val importedPresets: Int = 0,
    val restoredPreferences: Boolean = false,
)

data class ParsedBackup(
    val sessionsToInsert: List<MeditationSession>,
    val presetsToInsert: List<MeditationPreset>,
    val preferences: RestoredPreferences? = null,
    val summary: ImportResult,
)

class BackupManager(private val context: Context) {

    private fun formatIso(date: Date): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(date)

    suspend fun exportJson(
        uri: Uri,
        sessions: List<MeditationSession>,
        presets: List<MeditationPreset>,
        preferences: UserPreferences? = null,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val root = buildExportJson(sessions, presets, preferences)

            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open destination file")

            sessions.size
        }
    }

    internal fun buildExportJson(
        sessions: List<MeditationSession>,
        presets: List<MeditationPreset>,
        preferences: UserPreferences? = null,
    ): JSONObject = JSONObject().apply {
        put("app", "Quiesce")
        put("version", 2)
        put("exported_at", formatIso(Date()))

        val sessionsArr = JSONArray()
        sessions.forEach { s ->
            sessionsArr.put(
                JSONObject().apply {
                    put("start_timestamp", s.startTimestamp)
                    put("duration_seconds", s.durationSeconds)
                    put("preset_name", s.presetName)
                    put("notes", s.notes)
                    if (s.tags.isNotBlank()) put("tags", s.tags)
                }
            )
        }
        put("sessions", sessionsArr)

        val presetsArr = JSONArray()
        presets.forEach { p ->
            presetsArr.put(
                JSONObject().apply {
                    put("name", p.name)
                    put("duration_sec", p.durationSec)
                    put("warmup_sec", p.warmupSec)
                    put("start_bell", p.startBell)
                    put("start_bell_strikes", p.startBellStrikes)
                    put("interval_mode", p.intervalMode)
                    put("interval_sec", p.intervalSec)
                    put("interval_bell", p.intervalBell)
                    put("end_bell", p.endBell)
                    put("end_bell_strikes", p.endBellStrikes)
                    put("bell_strike_interval_sec", p.bellStrikeIntervalSec)
                    put("pre_end_bell_sec", p.preEndBellSec)
                    put("ambient_sound", p.ambientSound)
                    p.autoDnd?.let { put("auto_dnd", it) }
                    p.overtimeEnabled?.let { put("overtime_enabled", it) }
                    p.keepScreenAwake?.let { put("keep_screen_awake", it) }
                    if (p.stagesJson.isNotBlank()) put("stages_json", p.stagesJson)
                    put("sort_order", p.sortOrder)
                }
            )
        }
        put("presets", presetsArr)

        if (preferences != null) {
            put(
                "preferences",
                JSONObject().apply {
                    val traditionsArr = JSONArray()
                    QuoteTradition.normalizeSelection(preferences.quoteTraditions).forEach {
                        traditionsArr.put(it.id)
                    }
                    put("quote_traditions", traditionsArr)
                    put("daily_goal_minutes", preferences.dailyGoalMinutes)
                    put("daily_goal_seconds", preferences.dailyGoalSeconds)
                    put("bell_volume", preferences.bellVolume.toDouble())
                    put("ambient_volume", preferences.ambientVolume.toDouble())
                    put("ambient_fade_out_sec", preferences.ambientFadeOutSec)
                    put("ambient_auto_stop_min", preferences.ambientAutoStopMin)
                    put("ambient_speaker_optimization", preferences.ambientSpeakerOptimization)
                    put("ambient_breath_modulation", preferences.ambientBreathModulation)
                    put("auto_dnd", preferences.autoDndEnabled)
                    put("pause_on_interruption", preferences.pauseOnInterruption)
                    put("overtime_enabled", preferences.overtimeEnabled)
                    put("keep_screen_awake", preferences.keepScreenAwake)
                    put("aod_timer_enabled", preferences.aodTimerEnabled)
                    put("vibration_fallback", preferences.vibrationFallback)
                    put("silent_mode", preferences.silentMode)
                    put("headphones_only_audio", preferences.headphonesOnlyAudio)
                    put("face_down_blackout", preferences.faceDownBlackout)
                    put("walking_touch_lock", preferences.walkingTouchLock)
                    put("pure_black_background", preferences.pureBlackBackground)
                    put("high_visibility_mode", preferences.highVisibilityMode)
                    put("visual_bell_cue", preferences.visualBellCue)
                    put("hide_streak", preferences.hideStreak)
                    put("breath_pacer_enabled", preferences.breathPacerEnabled)
                    put("breath_inhale_sec", preferences.breathInhaleSec)
                    put("breath_exhale_sec", preferences.breathExhaleSec)
                    put("volume_key_controls", preferences.volumeKeyControls)
                    put("health_connect_enabled", preferences.healthConnectEnabled)
                    put("reminder_enabled", preferences.reminderEnabled)
                    put("reminder_hour", preferences.reminderHour)
                    put("reminder_minute", preferences.reminderMinute)
                    put("reminder_message", preferences.reminderMessage)
                    put("reminder_skip_if_goal_met", preferences.reminderSkipIfGoalMet)
                    put("mindfulness_bell_enabled", preferences.mindfulnessBellEnabled)
                    put("mindfulness_bell_interval_min", preferences.mindfulnessBellIntervalMin)
                    put("mindfulness_bell_start_hour", preferences.mindfulnessBellStartHour)
                    put("mindfulness_bell_end_hour", preferences.mindfulnessBellEndHour)
                    put("mindfulness_bell_sound", preferences.mindfulnessBellSound)
                    put("watch_bridge_mode", preferences.watchBridgeMode.id)
                    put("watch_cue_on_start", preferences.watchCueOnStart)
                    put("watch_cue_on_interval", preferences.watchCueOnInterval)
                    put("watch_cue_on_end", preferences.watchCueOnEnd)
                }
            )
        }
    }

    suspend fun exportCsv(
        uri: Uri,
        sessions: List<MeditationSession>,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val sb = StringBuilder()
            sb.appendLine("date_iso,start_timestamp,duration_seconds,duration_minutes,preset_name,notes,tags")
            sessions.forEach { s ->
                val dateIso = formatIso(Date(s.startTimestamp))
                val minutes = "%.1f".format(Locale.US, s.durationSeconds / 60.0)
                sb.append(escapeCsv(dateIso)).append(',')
                sb.append(s.startTimestamp).append(',')
                sb.append(s.durationSeconds).append(',')
                sb.append(minutes).append(',')
                sb.append(escapeCsv(s.presetName)).append(',')
                sb.append(escapeCsv(s.notes)).append(',')
                sb.appendLine(escapeCsv(s.tags))
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(sb.toString().toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open destination file")

            sessions.size
        }
    }

    suspend fun parseImportFile(
        uri: Uri,
        existingSessions: List<MeditationSession>,
        existingPresets: List<MeditationPreset> = emptyList(),
    ): Result<ParsedBackup> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.use { input ->
                readBoundedUtf8(input, MAX_IMPORT_BYTES)
            }?.trim() ?: error("Unable to read selected file")

            parseImportContent(content, existingSessions, existingPresets)
        }
    }

    internal fun parseImportContent(
        content: String,
        existingSessions: List<MeditationSession>,
        existingPresets: List<MeditationPreset> = emptyList(),
    ): ParsedBackup {
        val trimmed = content.trim()
        val isJson = trimmed.startsWith("{") || trimmed.startsWith("[")
        val parsedSessions = if (isJson) {
            parseJsonSessions(trimmed)
        } else {
            parseCsvSessions(trimmed)
        }
        val parsedPresets = if (trimmed.startsWith("{")) {
            parseJsonPresets(trimmed)
        } else {
            emptyList()
        }
        val parsedPreferences = if (trimmed.startsWith("{")) {
            parseJsonPreferences(trimmed)
        } else {
            null
        }

        val existingKeys = existingSessions
            .map { it.startTimestamp to it.durationSeconds }
            .toHashSet()

        val sessionsToInsert = mutableListOf<MeditationSession>()
        var skipped = 0
        for (session in parsedSessions) {
            val key = session.startTimestamp to session.durationSeconds
            if (existingKeys.add(key)) {
                sessionsToInsert.add(session)
            } else {
                skipped++
            }
        }

        val existingPresetNames = existingPresets
            .map { it.name.trim().lowercase(Locale.ROOT) }
            .toHashSet()
        val presetsToInsert = mutableListOf<MeditationPreset>()
        for (preset in parsedPresets) {
            val key = preset.name.trim().lowercase(Locale.ROOT)
            if (key.isNotEmpty() && existingPresetNames.add(key)) {
                presetsToInsert.add(preset)
            }
        }

        return ParsedBackup(
            sessionsToInsert = sessionsToInsert,
            presetsToInsert = presetsToInsert,
            preferences = parsedPreferences,
            summary = ImportResult(
                importedSessions = sessionsToInsert.size,
                skippedDuplicates = skipped,
                importedPresets = presetsToInsert.size,
                restoredPreferences = parsedPreferences != null,
            ),
        )
    }

    private fun parseJsonSessions(content: String): List<MeditationSession> {
        val arr = if (content.startsWith("[")) {
            JSONArray(content)
        } else {
            JSONObject(content).optJSONArray("sessions") ?: JSONArray()
        }
        val list = mutableListOf<MeditationSession>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val ts = obj.optLong("start_timestamp", -1L)
            val dur = obj.optInt("duration_seconds", -1)
            if (ts <= 0L || dur <= 0) continue
            list.add(
                MeditationSession(
                    startTimestamp = ts,
                    durationSeconds = dur,
                    presetName = obj.optString("preset_name", "Imported"),
                    notes = obj.optString("notes", ""),
                    tags = obj.optString("tags", ""),
                )
            )
        }
        return list
    }

    private fun parseJsonPresets(content: String): List<MeditationPreset> {
        val arr = JSONObject(content).optJSONArray("presets") ?: return emptyList()
        val list = mutableListOf<MeditationPreset>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").trim()
            if (name.isEmpty()) continue
            val durationSec = obj.optInt("duration_sec", 20 * 60)
            val clampedDuration = if (durationSec <= 0) 0 else durationSec.coerceIn(60, 180 * 60)
            list.add(
                sanitizeImportedPreset(
                    MeditationPreset(
                        id = 0L,
                        name = name,
                        durationSec = clampedDuration,
                        warmupSec = obj.optInt("warmup_sec", 5).coerceIn(0, 120),
                        startBell = obj.optString("start_bell", "tibetan_bowl"),
                        startBellStrikes = obj.optInt("start_bell_strikes", 1).coerceIn(1, 3),
                        intervalMode = obj.optString("interval_mode", "off"),
                        intervalSec = obj.optInt("interval_sec", 300).coerceIn(60, 3600),
                        intervalBell = obj.optString("interval_bell", "tingsha"),
                        endBell = obj.optString("end_bell", "tibetan_bowl"),
                        endBellStrikes = obj.optInt("end_bell_strikes", 1).coerceIn(1, 3),
                        bellStrikeIntervalSec = obj.optInt("bell_strike_interval_sec", 0).coerceIn(0, 30),
                        preEndBellSec = obj.optInt("pre_end_bell_sec", 0).coerceIn(0, 600),
                        ambientSound = obj.optString("ambient_sound", "silence"),
                        autoDnd = obj.optNullableBoolean("auto_dnd"),
                        overtimeEnabled = obj.optNullableBoolean("overtime_enabled"),
                        keepScreenAwake = obj.optNullableBoolean("keep_screen_awake"),
                        stagesJson = obj.optString("stages_json", ""),
                        sortOrder = obj.optInt("sort_order", i),
                    )
                )
            )
        }
        return list.sortedBy { it.sortOrder }
    }

    private fun parseJsonPreferences(content: String): RestoredPreferences? {
        val obj = JSONObject(content).optJSONObject("preferences") ?: return null
        val quoteTraditionsCsv: String? = when {
            !obj.has("quote_traditions") || obj.isNull("quote_traditions") -> null
            obj.optJSONArray("quote_traditions") != null -> {
                val arr = obj.optJSONArray("quote_traditions")!!
                val selected = buildSet {
                    for (i in 0 until arr.length()) {
                        val id = arr.optString(i, "").trim()
                        if (id.isNotEmpty()) {
                            val t = QuoteTradition.fromId(id)
                            if (t in QuoteTradition.selectableTraditions) add(t)
                        }
                    }
                }
                QuoteTradition.encodeSelection(selected)
            }
            else -> {
                val raw = obj.optString("quote_traditions", "")
                QuoteTradition.encodeSelection(QuoteTradition.decodeSelection(raw))
            }
        }

        val restored = RestoredPreferences(
            quoteTraditionsCsv = quoteTraditionsCsv,
            dailyGoalMinutes = obj.optNullableInt("daily_goal_minutes")?.coerceIn(1, 180),
            dailyGoalSeconds = obj.optNullableInt("daily_goal_seconds")?.coerceIn(0, 180 * 60),
            bellVolume = obj.optNullableFloat("bell_volume")?.coerceIn(0f, 1f),
            ambientVolume = obj.optNullableFloat("ambient_volume")?.coerceIn(0f, 1f),
            ambientFadeOutSec = obj.optNullableInt("ambient_fade_out_sec")?.coerceIn(10, 60),
            ambientAutoStopMin = obj.optNullableInt("ambient_auto_stop_min")?.coerceIn(0, 120),
            ambientSpeakerOptimization = obj.optNullableBoolean("ambient_speaker_optimization"),
            ambientBreathModulation = obj.optNullableBoolean("ambient_breath_modulation"),
            autoDndEnabled = obj.optNullableBoolean("auto_dnd"),
            pauseOnInterruption = obj.optNullableBoolean("pause_on_interruption"),
            overtimeEnabled = obj.optNullableBoolean("overtime_enabled"),
            keepScreenAwake = obj.optNullableBoolean("keep_screen_awake"),
            aodTimerEnabled = obj.optNullableBoolean("aod_timer_enabled"),
            vibrationFallback = obj.optNullableBoolean("vibration_fallback"),
            silentMode = obj.optNullableBoolean("silent_mode"),
            headphonesOnlyAudio = obj.optNullableBoolean("headphones_only_audio"),
            faceDownBlackout = obj.optNullableBoolean("face_down_blackout"),
            walkingTouchLock = obj.optNullableBoolean("walking_touch_lock"),
            pureBlackBackground = obj.optNullableBoolean("pure_black_background"),
            highVisibilityMode = obj.optNullableBoolean("high_visibility_mode"),
            visualBellCue = obj.optNullableBoolean("visual_bell_cue"),
            hideStreak = obj.optNullableBoolean("hide_streak"),
            breathPacerEnabled = obj.optNullableBoolean("breath_pacer_enabled"),
            breathInhaleSec = obj.optNullableInt("breath_inhale_sec")?.coerceIn(3, 8),
            breathExhaleSec = obj.optNullableInt("breath_exhale_sec")?.coerceIn(3, 10),
            volumeKeyControls = obj.optNullableBoolean("volume_key_controls"),
            healthConnectEnabled = obj.optNullableBoolean("health_connect_enabled"),
            reminderEnabled = obj.optNullableBoolean("reminder_enabled"),
            reminderHour = obj.optNullableInt("reminder_hour")?.coerceIn(0, 23),
            reminderMinute = obj.optNullableInt("reminder_minute")?.coerceIn(0, 59),
            reminderMessage = obj.optNullableString("reminder_message"),
            reminderSkipIfGoalMet = obj.optNullableBoolean("reminder_skip_if_goal_met"),
            mindfulnessBellEnabled = obj.optNullableBoolean("mindfulness_bell_enabled"),
            mindfulnessBellIntervalMin = obj.optNullableInt("mindfulness_bell_interval_min")?.coerceIn(15, 240),
            mindfulnessBellStartHour = obj.optNullableInt("mindfulness_bell_start_hour")?.coerceIn(0, 22),
            mindfulnessBellEndHour = obj.optNullableInt("mindfulness_bell_end_hour")?.coerceIn(1, 23),
            mindfulnessBellSoundId = obj.optNullableString("mindfulness_bell_sound"),
            watchBridgeModeId = obj.optNullableString("watch_bridge_mode"),
            watchCueOnStart = obj.optNullableBoolean("watch_cue_on_start"),
            watchCueOnInterval = obj.optNullableBoolean("watch_cue_on_interval"),
            watchCueOnEnd = obj.optNullableBoolean("watch_cue_on_end"),
        )
        return restored.takeIf { it.hasAnyValues }
    }

    private fun JSONObject.optNullableBoolean(key: String): Boolean? {
        return if (has(key) && !isNull(key)) optBoolean(key) else null
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        return if (has(key) && !isNull(key)) {
            val value = optDouble(key, Double.NaN)
            if (value.isNaN()) null else value.toInt()
        } else {
            null
        }
    }

    private fun JSONObject.optNullableFloat(key: String): Float? {
        return if (has(key) && !isNull(key)) {
            val value = optDouble(key, Double.NaN)
            if (value.isNaN()) null else value.toFloat()
        } else {
            null
        }
    }

    private fun JSONObject.optNullableString(key: String): String? {
        return if (has(key) && !isNull(key)) optString(key) else null
    }

    private fun parseCsvSessions(content: String): List<MeditationSession> {
        val records = parseCsvRecords(content)
        if (records.size <= 1) return emptyList()
        val list = mutableListOf<MeditationSession>()
        for (cols in records.drop(1)) {
            if (cols.size < 3) continue
            val ts = cols.getOrNull(1)?.trim()?.toLongOrNull() ?: continue
            val dur = cols.getOrNull(2)?.trim()?.toIntOrNull() ?: continue
            if (ts <= 0L || dur <= 0) continue
            val preset = cols.getOrNull(4)?.takeIf { it.isNotBlank() } ?: "Imported"
            val notes = cols.getOrNull(5) ?: ""
            val tags = cols.getOrNull(6) ?: ""
            list.add(
                MeditationSession(
                    startTimestamp = ts,
                    durationSeconds = dur,
                    presetName = preset,
                    notes = notes,
                    tags = tags,
                )
            )
        }
        return list
    }

    companion object {
        internal const val MAX_IMPORT_BYTES = 5 * 1024 * 1024 // 5 MB safety cap

        /**
         * Reads a UTF-8 backup stream with a strict byte ceiling to prevent OOM crashes on
         * budget devices if a user accidentally selects a large video/archive file.
         */
        internal fun readBoundedUtf8(
            input: InputStream,
            maxBytes: Int = MAX_IMPORT_BYTES,
        ): String {
            require(maxBytes > 0) { "maxBytes must be positive" }
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var totalRead = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                totalRead += read
                if (totalRead > maxBytes) {
                    val mb = (maxBytes / (1024 * 1024)).coerceAtLeast(1)
                    throw IllegalArgumentException("Backup file is too large (max $mb MB)")
                }
                out.write(buffer, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }

        /**
         * Normalizes imported enum IDs and applies [MeditationPreset.sanitized] so malformed
         * external JSON cannot introduce invalid pre-end warnings, stages, or unknown sound IDs.
         */
        internal fun sanitizeImportedPreset(preset: MeditationPreset): MeditationPreset {
            return preset.copy(
                startBell = BellSound.fromId(preset.startBell).id,
                intervalMode = IntervalMode.fromId(preset.intervalMode).id,
                intervalBell = BellSound.fromId(preset.intervalBell).id,
                endBell = BellSound.fromId(preset.endBell).id,
                ambientSound = AmbientSound.fromId(preset.ambientSound).id,
            ).sanitized()
        }

        internal fun escapeCsv(value: String): String {
            return if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
                "\"${value.replace("\"", "\"\"")}\""
            } else {
                value
            }
        }

        internal fun parseCsvRecords(content: String): List<List<String>> {
            val records = mutableListOf<List<String>>()
            val currentRow = mutableListOf<String>()
            val currentField = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < content.length) {
                val ch = content[i]
                when {
                    inQuotes && ch == '"' -> {
                        if (i + 1 < content.length && content[i + 1] == '"') {
                            currentField.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    }
                    !inQuotes && ch == '"' -> {
                        inQuotes = true
                    }
                    !inQuotes && ch == ',' -> {
                        currentRow.add(currentField.toString())
                        currentField.clear()
                    }
                    !inQuotes && (ch == '\n' || ch == '\r') -> {
                        if (ch == '\r' && i + 1 < content.length && content[i + 1] == '\n') {
                            i++
                        }
                        currentRow.add(currentField.toString())
                        currentField.clear()
                        if (currentRow.any { it.isNotBlank() }) {
                            records.add(currentRow.toList())
                        }
                        currentRow.clear()
                    }
                    else -> currentField.append(ch)
                }
                i++
            }
            if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
                currentRow.add(currentField.toString())
                if (currentRow.any { it.isNotBlank() }) {
                    records.add(currentRow.toList())
                }
            }
            return records
        }
    }
}
