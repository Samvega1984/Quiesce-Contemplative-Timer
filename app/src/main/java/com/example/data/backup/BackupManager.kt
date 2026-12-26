package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import com.example.data.local.PersonalQuote
import com.example.data.local.RetreatPlan
import com.example.data.model.AffectStates
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.BreathCadence
import com.example.data.model.IntervalMode
import com.example.data.model.PracticeTags
import com.example.data.model.RetreatBlockCodec
import com.example.data.preferences.UserPreferences
import com.example.data.quotes.QuoteResolver
import com.example.data.quotes.QuoteSourceMode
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
    val gentleBellOnset: Boolean? = null,
    val useAlarmAudioStream: Boolean? = null,
    val ambientVolume: Float? = null,
    val ambientFadeOutSec: Int? = null,
    val ambientAutoStopMin: Int? = null,
    val ambientSpeakerOptimization: Boolean? = null,
    val ambientBreathModulation: Boolean? = null,
    val autoDndEnabled: Boolean? = null,
    val pauseOnInterruption: Boolean? = null,
    val overtimeEnabled: Boolean? = null,
    val quietPostSitClose: Boolean? = null,
    val openSessionWakeLockCapHours: Int? = null,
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
    val consistencyDisplayModeId: String? = null,
    val weeklyGraceDays: Int? = null,
    val breathPacerEnabled: Boolean? = null,
    val breathInhaleSec: Int? = null,
    val breathHoldInSec: Int? = null,
    val breathExhaleSec: Int? = null,
    val breathHoldOutSec: Int? = null,
    val breathInhaleTenths: Int? = null,
    val breathInhaleTopUpTenths: Int? = null,
    val breathHoldInTenths: Int? = null,
    val breathExhaleTenths: Int? = null,
    val breathHoldOutTenths: Int? = null,
    val breathHapticCuesEnabled: Boolean? = null,
    val breathHarmonicToneEnabled: Boolean? = null,
    val volumeKeyControls: Boolean? = null,
    val healthConnectEnabled: Boolean? = null,
    val reminderEnabled: Boolean? = null,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val reminderMessage: String? = null,
    val reminderRoutineAnchor: String? = null,
    val reminderSkipIfGoalMet: Boolean? = null,
    val mindfulnessBellEnabled: Boolean? = null,
    val mindfulnessBellIntervalMin: Int? = null,
    val mindfulnessBellStartHour: Int? = null,
    val mindfulnessBellEndHour: Int? = null,
    val mindfulnessBellSoundId: String? = null,
    val mindfulnessBellRandomEnabled: Boolean? = null,
    val mindfulnessBellRandomCountPerDay: Int? = null,
    val watchBridgeModeId: String? = null,
    val watchCueOnStart: Boolean? = null,
    val watchCueOnInterval: Boolean? = null,
    val watchCueOnEnd: Boolean? = null,
    val customPracticeTagsCsv: String? = null,
    val favoriteBuiltInQuoteKeysCsv: String? = null,
    val pinnedQuoteKey: String? = null,
    val pinnedPersonalQuoteText: String? = null,
    val quoteSourceModeId: String? = null,
) {
    val hasAnyValues: Boolean
        get() = quoteTraditionsCsv != null ||
            dailyGoalMinutes != null ||
            dailyGoalSeconds != null ||
            bellVolume != null ||
            gentleBellOnset != null ||
            useAlarmAudioStream != null ||
            ambientVolume != null ||
            ambientFadeOutSec != null ||
            ambientAutoStopMin != null ||
            ambientSpeakerOptimization != null ||
            ambientBreathModulation != null ||
            autoDndEnabled != null ||
            pauseOnInterruption != null ||
            overtimeEnabled != null ||
            quietPostSitClose != null ||
            openSessionWakeLockCapHours != null ||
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
            consistencyDisplayModeId != null ||
            weeklyGraceDays != null ||
            breathPacerEnabled != null ||
            breathInhaleSec != null ||
            breathHoldInSec != null ||
            breathExhaleSec != null ||
            breathHoldOutSec != null ||
            breathInhaleTenths != null ||
            breathInhaleTopUpTenths != null ||
            breathHoldInTenths != null ||
            breathExhaleTenths != null ||
            breathHoldOutTenths != null ||
            breathHapticCuesEnabled != null ||
            breathHarmonicToneEnabled != null ||
            volumeKeyControls != null ||
            healthConnectEnabled != null ||
            reminderEnabled != null ||
            reminderHour != null ||
            reminderMinute != null ||
            reminderMessage != null ||
            reminderRoutineAnchor != null ||
            reminderSkipIfGoalMet != null ||
            mindfulnessBellEnabled != null ||
            mindfulnessBellIntervalMin != null ||
            mindfulnessBellStartHour != null ||
            mindfulnessBellEndHour != null ||
            mindfulnessBellSoundId != null ||
            mindfulnessBellRandomEnabled != null ||
            mindfulnessBellRandomCountPerDay != null ||
            watchBridgeModeId != null ||
            watchCueOnStart != null ||
            watchCueOnInterval != null ||
            watchCueOnEnd != null ||
            customPracticeTagsCsv != null ||
            favoriteBuiltInQuoteKeysCsv != null ||
            pinnedQuoteKey != null ||
            pinnedPersonalQuoteText != null ||
            quoteSourceModeId != null
}

data class ImportResult(
    val importedSessions: Int,
    val skippedDuplicates: Int,
    val importedPresets: Int = 0,
    val importedPersonalQuotes: Int = 0,
    val importedRetreatPlans: Int = 0,
    val restoredPreferences: Boolean = false,
)

data class ParsedBackup(
    val sessionsToInsert: List<MeditationSession>,
    val presetsToInsert: List<MeditationPreset>,
    val personalQuotesToInsert: List<PersonalQuote> = emptyList(),
    val retreatPlansToInsert: List<RetreatPlan> = emptyList(),
    val retreatBlockPresetNames: Map<String, List<String>> = emptyMap(),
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
        personalQuotes: List<PersonalQuote> = emptyList(),
        retreatPlans: List<RetreatPlan> = emptyList(),
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val root = buildExportJson(sessions, presets, preferences, personalQuotes, retreatPlans)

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
        personalQuotes: List<PersonalQuote> = emptyList(),
        retreatPlans: List<RetreatPlan> = emptyList(),
    ): JSONObject = JSONObject().apply {
        put("app", "Quiesce")
        put("version", 3)
        put("exported_at", formatIso(Date()))

        val sessionsArr = JSONArray()
        sessions.forEach { s ->
            val resolved = s.withCivilDateResolved()
            sessionsArr.put(
                JSONObject().apply {
                    put("start_timestamp", resolved.startTimestamp)
                    put("duration_seconds", resolved.durationSeconds)
                    put("preset_name", resolved.presetName)
                    put("notes", resolved.notes)
                    if (resolved.tags.isNotBlank()) put("tags", resolved.tags)
                    if (resolved.affectTag.isNotBlank()) put("affect_tag", resolved.affectTag)
                    put("local_date_iso", resolved.localDateIso)
                    resolved.utcOffsetMinutes?.let { put("utc_offset_minutes", it) }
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
                    p.breathPacerEnabled?.let { put("breath_pacer_enabled", it) }
                    if (p.stagesJson.isNotBlank()) put("stages_json", p.stagesJson)
                    put("sort_order", p.sortOrder)
                    if (p.cooldownSec > 0) put("cooldown_sec", p.cooldownSec)
                    if (p.openingText.isNotBlank()) put("opening_text", p.openingText)
                    if (p.closingText.isNotBlank()) put("closing_text", p.closingText)
                    if (p.breathCycleCount > 0) put("breath_cycle_count", p.breathCycleCount)
                }
            )
        }
        put("presets", presetsArr)

        if (personalQuotes.isNotEmpty()) {
            val quotesArr = JSONArray()
            personalQuotes.forEach { q ->
                quotesArr.put(
                    JSONObject().apply {
                        put("text", q.text)
                        if (q.source.isNotBlank()) put("source", q.source)
                        put("is_favorite", q.isFavorite)
                        put("created_at", q.createdAt)
                    }
                )
            }
            put("personal_quotes", quotesArr)
        }

        if (retreatPlans.isNotEmpty()) {
            val presetNameById = presets.associate { it.id to it.name }
            val retreatsArr = JSONArray()
            retreatPlans.forEach { r ->
                retreatsArr.put(
                    JSONObject().apply {
                        put("name", r.name)
                        put("blocks_json", r.blocksJson)
                        val blockPresetNames = JSONArray()
                        r.blocks.forEach { b ->
                            blockPresetNames.put(b.presetId?.let { presetNameById[it] }.orEmpty())
                        }
                        put("block_preset_names", blockPresetNames)
                    }
                )
            }
            put("retreat_plans", retreatsArr)
        }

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
                    put("gentle_bell_onset", preferences.gentleBellOnset)
                    put("use_alarm_audio_stream", preferences.useAlarmAudioStream)
                    put("ambient_volume", preferences.ambientVolume.toDouble())
                    put("ambient_fade_out_sec", preferences.ambientFadeOutSec)
                    put("ambient_auto_stop_min", preferences.ambientAutoStopMin)
                    put("ambient_speaker_optimization", preferences.ambientSpeakerOptimization)
                    put("ambient_breath_modulation", preferences.ambientBreathModulation)
                    put("auto_dnd", preferences.autoDndEnabled)
                    put("pause_on_interruption", preferences.pauseOnInterruption)
                    put("overtime_enabled", preferences.overtimeEnabled)
                    put("quiet_post_sit_close", preferences.quietPostSitClose)
                    put("open_session_wakelock_cap_hours", preferences.openSessionWakeLockCapHours)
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
                    put("consistency_display_mode", preferences.consistencyDisplayMode.id)
                    put("weekly_grace_days", preferences.weeklyGraceDays)
                    put("breath_pacer_enabled", preferences.breathPacerEnabled)
                    put("breath_inhale_sec", preferences.breathInhaleSec)
                    put("breath_hold_in_sec", preferences.breathHoldInSec)
                    put("breath_exhale_sec", preferences.breathExhaleSec)
                    put("breath_hold_out_sec", preferences.breathHoldOutSec)
                    put("breath_inhale_tenths", preferences.breathInhaleTenths)
                    put("breath_inhale_top_up_tenths", preferences.breathInhaleTopUpTenths)
                    put("breath_hold_in_tenths", preferences.breathHoldInTenths)
                    put("breath_exhale_tenths", preferences.breathExhaleTenths)
                    put("breath_hold_out_tenths", preferences.breathHoldOutTenths)
                    put("breath_haptic_cues_enabled", preferences.breathHapticCuesEnabled)
                    put("breath_harmonic_tone_enabled", preferences.breathHarmonicToneEnabled)
                    put("volume_key_controls", preferences.volumeKeyControls)
                    put("health_connect_enabled", preferences.healthConnectEnabled)
                    put("reminder_enabled", preferences.reminderEnabled)
                    put("reminder_hour", preferences.reminderHour)
                    put("reminder_minute", preferences.reminderMinute)
                    put("reminder_message", preferences.reminderMessage)
                    if (preferences.reminderRoutineAnchor.isNotBlank()) {
                        put("reminder_routine_anchor", preferences.reminderRoutineAnchor)
                    }
                    put("reminder_skip_if_goal_met", preferences.reminderSkipIfGoalMet)
                    put("mindfulness_bell_enabled", preferences.mindfulnessBellEnabled)
                    put("mindfulness_bell_interval_min", preferences.mindfulnessBellIntervalMin)
                    put("mindfulness_bell_start_hour", preferences.mindfulnessBellStartHour)
                    put("mindfulness_bell_end_hour", preferences.mindfulnessBellEndHour)
                    put("mindfulness_bell_sound", preferences.mindfulnessBellSound)
                    put("mindfulness_bell_random_enabled", preferences.mindfulnessBellRandomEnabled)
                    put("mindfulness_bell_random_count_per_day", preferences.mindfulnessBellRandomCountPerDay)
                    put("watch_bridge_mode", preferences.watchBridgeMode.id)
                    put("watch_cue_on_start", preferences.watchCueOnStart)
                    put("watch_cue_on_interval", preferences.watchCueOnInterval)
                    put("watch_cue_on_end", preferences.watchCueOnEnd)
                    if (preferences.customPracticeTags.isNotEmpty()) {
                        put("custom_practice_tags", PracticeTags.encode(preferences.customPracticeTags))
                    }
                    if (preferences.favoriteBuiltInQuoteKeys.isNotEmpty()) {
                        put("favorite_builtin_quotes", preferences.favoriteBuiltInQuoteKeys.joinToString(","))
                    }
                    preferences.pinnedQuoteKey?.let { key ->
                        put("pinned_quote_key", key)
                        if (key.startsWith("personal:")) {
                            val pqId = key.removePrefix("personal:").toLongOrNull()
                            val pq = pqId?.let { id -> personalQuotes.firstOrNull { it.id == id } }
                            if (pq != null) {
                                put("pinned_personal_quote_text", pq.text)
                            }
                        }
                    }
                    put("quote_source_mode", preferences.quoteSourceMode.id)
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
            sb.appendLine("date_iso,start_timestamp,duration_seconds,duration_minutes,preset_name,notes,tags,local_date_iso,utc_offset_minutes,affect_tag")
            sessions.forEach { raw ->
                val s = raw.withCivilDateResolved()
                val dateIso = formatIso(Date(s.startTimestamp))
                val minutes = "%.1f".format(Locale.US, s.durationSeconds / 60.0)
                sb.append(escapeCsv(dateIso)).append(',')
                sb.append(s.startTimestamp).append(',')
                sb.append(s.durationSeconds).append(',')
                sb.append(minutes).append(',')
                sb.append(escapeCsv(s.presetName)).append(',')
                sb.append(escapeCsv(s.notes)).append(',')
                sb.append(escapeCsv(s.tags)).append(',')
                sb.append(escapeCsv(s.localDateIso)).append(',')
                sb.append(s.utcOffsetMinutes?.toString().orEmpty()).append(',')
                sb.appendLine(escapeCsv(s.affectTag))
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
        existingPersonalQuotes: List<PersonalQuote> = emptyList(),
        existingRetreatPlans: List<RetreatPlan> = emptyList(),
    ): Result<ParsedBackup> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.use { input ->
                readBoundedUtf8(input, MAX_IMPORT_BYTES)
            }?.trim() ?: error("Unable to read selected file")

            parseImportContent(
                content = content,
                existingSessions = existingSessions,
                existingPresets = existingPresets,
                existingPersonalQuotes = existingPersonalQuotes,
                existingRetreatPlans = existingRetreatPlans,
            )
        }
    }

    internal fun parseImportContent(
        content: String,
        existingSessions: List<MeditationSession>,
        existingPresets: List<MeditationPreset> = emptyList(),
        existingPersonalQuotes: List<PersonalQuote> = emptyList(),
        existingRetreatPlans: List<RetreatPlan> = emptyList(),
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
        val parsedPersonalQuotes = if (trimmed.startsWith("{")) {
            parseJsonPersonalQuotes(trimmed)
        } else {
            emptyList()
        }
        val parsedRetreatPairs = if (trimmed.startsWith("{")) {
            parseJsonRetreatPlansWithPresetNames(trimmed)
        } else {
            emptyList()
        }
        val parsedRetreatPlans = parsedRetreatPairs.map { it.first }
        val retreatPresetNameMap = parsedRetreatPairs
            .filter { it.second.any { name -> name.isNotBlank() } }
            .associate { (plan, names) -> plan.name.trim().lowercase(Locale.ROOT) to names }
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

        val existingQuoteTexts = existingPersonalQuotes
            .map { it.text.trim().lowercase(Locale.ROOT) }
            .toHashSet()
        val quotesToInsert = mutableListOf<PersonalQuote>()
        for (quote in parsedPersonalQuotes) {
            val key = quote.text.trim().lowercase(Locale.ROOT)
            if (key.isNotEmpty() && existingQuoteTexts.add(key)) {
                quotesToInsert.add(quote)
            }
        }

        val existingRetreatNames = existingRetreatPlans
            .map { it.name.trim().lowercase(Locale.ROOT) }
            .toHashSet()
        val retreatsToInsert = mutableListOf<RetreatPlan>()
        for (plan in parsedRetreatPlans) {
            val key = plan.name.trim().lowercase(Locale.ROOT)
            if (key.isNotEmpty() && existingRetreatNames.add(key)) {
                retreatsToInsert.add(plan)
            }
        }

        return ParsedBackup(
            sessionsToInsert = sessionsToInsert,
            presetsToInsert = presetsToInsert,
            personalQuotesToInsert = quotesToInsert,
            retreatPlansToInsert = retreatsToInsert,
            retreatBlockPresetNames = retreatPresetNameMap,
            preferences = parsedPreferences,
            summary = ImportResult(
                importedSessions = sessionsToInsert.size,
                skippedDuplicates = skipped,
                importedPresets = presetsToInsert.size,
                importedPersonalQuotes = quotesToInsert.size,
                importedRetreatPlans = retreatsToInsert.size,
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
                    affectTag = AffectStates.sanitize(obj.optString("affect_tag", "")),
                    localDateIso = obj.optString("local_date_iso", ""),
                    utcOffsetMinutes = obj.optNullableInt("utc_offset_minutes"),
                ).withCivilDateResolved()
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
                        breathPacerEnabled = obj.optNullableBoolean("breath_pacer_enabled"),
                        stagesJson = obj.optString("stages_json", ""),
                        sortOrder = obj.optInt("sort_order", i),
                        cooldownSec = obj.optInt("cooldown_sec", 0).coerceIn(0, 180),
                        openingText = obj.optString("opening_text", "").trim().take(160),
                        closingText = obj.optString("closing_text", "").trim().take(160),
                        breathCycleCount = obj.optInt("breath_cycle_count", 0).coerceIn(0, 120),
                    )
                )
            )
        }
        return list.sortedBy { it.sortOrder }
    }

    private fun parseJsonPersonalQuotes(content: String): List<PersonalQuote> {
        val arr = JSONObject(content).optJSONArray("personal_quotes") ?: return emptyList()
        val list = mutableListOf<PersonalQuote>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val text = obj.optString("text", "").trim().take(420)
            if (text.isEmpty()) continue
            val source = obj.optString("source", "").trim().take(80)
            val createdAt = obj.optLong("created_at", System.currentTimeMillis()).takeIf { it > 0L }
                ?: System.currentTimeMillis()
            list.add(
                PersonalQuote(
                    id = 0L,
                    text = text,
                    source = source,
                    isFavorite = obj.optBoolean("is_favorite", false),
                    createdAt = createdAt,
                )
            )
        }
        return list
    }

    private fun parseJsonRetreatPlansWithPresetNames(content: String): List<Pair<RetreatPlan, List<String>>> {
        val arr = JSONObject(content).optJSONArray("retreat_plans") ?: return emptyList()
        val list = mutableListOf<Pair<RetreatPlan, List<String>>>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").trim().take(48)
            val blocksJson = obj.optString("blocks_json", "")
            val decoded = RetreatBlockCodec.decode(blocksJson)
            if (name.isEmpty() || decoded.isEmpty()) continue
            val presetNamesArr = obj.optJSONArray("block_preset_names")
            val presetNames = if (presetNamesArr != null) {
                List(decoded.size) { idx ->
                    presetNamesArr.optString(idx, "").trim()
                }
            } else {
                emptyList()
            }
            list.add(
                RetreatPlan(
                    id = 0L,
                    name = name,
                    blocksJson = RetreatBlockCodec.encode(decoded),
                ) to presetNames
            )
        }
        return list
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
            gentleBellOnset = obj.optNullableBoolean("gentle_bell_onset"),
            useAlarmAudioStream = obj.optNullableBoolean("use_alarm_audio_stream"),
            ambientVolume = obj.optNullableFloat("ambient_volume")?.coerceIn(0f, 1f),
            ambientFadeOutSec = obj.optNullableInt("ambient_fade_out_sec")?.coerceIn(10, 60),
            ambientAutoStopMin = obj.optNullableInt("ambient_auto_stop_min")?.coerceIn(0, 120),
            ambientSpeakerOptimization = obj.optNullableBoolean("ambient_speaker_optimization"),
            ambientBreathModulation = obj.optNullableBoolean("ambient_breath_modulation"),
            autoDndEnabled = obj.optNullableBoolean("auto_dnd"),
            pauseOnInterruption = obj.optNullableBoolean("pause_on_interruption"),
            overtimeEnabled = obj.optNullableBoolean("overtime_enabled"),
            quietPostSitClose = obj.optNullableBoolean("quiet_post_sit_close"),
            openSessionWakeLockCapHours = obj.optNullableInt("open_session_wakelock_cap_hours")?.coerceIn(1, 12),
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
            consistencyDisplayModeId = obj.optNullableString("consistency_display_mode"),
            weeklyGraceDays = obj.optNullableInt("weekly_grace_days")?.coerceIn(0, 2),
            breathPacerEnabled = obj.optNullableBoolean("breath_pacer_enabled"),
            breathInhaleSec = obj.optNullableInt("breath_inhale_sec")
                ?.coerceIn(BreathCadence.MIN_ACTIVE_SEC, BreathCadence.MAX_PHASE_SEC),
            breathHoldInSec = obj.optNullableInt("breath_hold_in_sec")
                ?.coerceIn(0, BreathCadence.MAX_PHASE_SEC),
            breathExhaleSec = obj.optNullableInt("breath_exhale_sec")
                ?.coerceIn(BreathCadence.MIN_ACTIVE_SEC, BreathCadence.MAX_PHASE_SEC),
            breathHoldOutSec = obj.optNullableInt("breath_hold_out_sec")
                ?.coerceIn(0, BreathCadence.MAX_PHASE_SEC),
            breathInhaleTenths = obj.optNullableInt("breath_inhale_tenths")
                ?.coerceIn(BreathCadence.MIN_ACTIVE_TENTHS, BreathCadence.MAX_PHASE_TENTHS),
            breathInhaleTopUpTenths = obj.optNullableInt("breath_inhale_top_up_tenths")
                ?.coerceIn(0, BreathCadence.MAX_TOP_UP_TENTHS),
            breathHoldInTenths = obj.optNullableInt("breath_hold_in_tenths")
                ?.coerceIn(0, BreathCadence.MAX_PHASE_TENTHS),
            breathExhaleTenths = obj.optNullableInt("breath_exhale_tenths")
                ?.coerceIn(BreathCadence.MIN_ACTIVE_TENTHS, BreathCadence.MAX_PHASE_TENTHS),
            breathHoldOutTenths = obj.optNullableInt("breath_hold_out_tenths")
                ?.coerceIn(0, BreathCadence.MAX_PHASE_TENTHS),
            breathHapticCuesEnabled = obj.optNullableBoolean("breath_haptic_cues_enabled"),
            breathHarmonicToneEnabled = obj.optNullableBoolean("breath_harmonic_tone_enabled"),
            volumeKeyControls = obj.optNullableBoolean("volume_key_controls"),
            healthConnectEnabled = obj.optNullableBoolean("health_connect_enabled"),
            reminderEnabled = obj.optNullableBoolean("reminder_enabled"),
            reminderHour = obj.optNullableInt("reminder_hour")?.coerceIn(0, 23),
            reminderMinute = obj.optNullableInt("reminder_minute")?.coerceIn(0, 59),
            reminderMessage = obj.optNullableString("reminder_message"),
            reminderRoutineAnchor = obj.optNullableString("reminder_routine_anchor"),
            reminderSkipIfGoalMet = obj.optNullableBoolean("reminder_skip_if_goal_met"),
            mindfulnessBellEnabled = obj.optNullableBoolean("mindfulness_bell_enabled"),
            mindfulnessBellIntervalMin = obj.optNullableInt("mindfulness_bell_interval_min")?.coerceIn(15, 240),
            mindfulnessBellStartHour = obj.optNullableInt("mindfulness_bell_start_hour")?.coerceIn(0, 22),
            mindfulnessBellEndHour = obj.optNullableInt("mindfulness_bell_end_hour")?.coerceIn(1, 23),
            mindfulnessBellSoundId = obj.optNullableString("mindfulness_bell_sound"),
            mindfulnessBellRandomEnabled = obj.optNullableBoolean("mindfulness_bell_random_enabled"),
            mindfulnessBellRandomCountPerDay = obj.optNullableInt("mindfulness_bell_random_count_per_day")?.coerceIn(1, 6),
            watchBridgeModeId = obj.optNullableString("watch_bridge_mode"),
            watchCueOnStart = obj.optNullableBoolean("watch_cue_on_start"),
            watchCueOnInterval = obj.optNullableBoolean("watch_cue_on_interval"),
            watchCueOnEnd = obj.optNullableBoolean("watch_cue_on_end"),
            customPracticeTagsCsv = obj.optNullableString("custom_practice_tags"),
            favoriteBuiltInQuoteKeysCsv = obj.optNullableString("favorite_builtin_quotes"),
            pinnedQuoteKey = obj.optNullableString("pinned_quote_key"),
            pinnedPersonalQuoteText = obj.optNullableString("pinned_personal_quote_text"),
            quoteSourceModeId = obj.optNullableString("quote_source_mode")?.let { QuoteSourceMode.fromId(it).id },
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
        val header = records.first().map {
            it.trim().removePrefix("\uFEFF").lowercase(Locale.ROOT)
        }
        val isNativeQuiesceCsv = header.getOrNull(1) == "start_timestamp" &&
            header.getOrNull(2) == "duration_seconds"
        if (!isNativeQuiesceCsv) {
            return parseExternalCsvSessions(header, records.drop(1))
        }
        val list = mutableListOf<MeditationSession>()
        for (cols in records.drop(1)) {
            if (cols.size < 3) continue
            val ts = cols.getOrNull(1)?.trim()?.toLongOrNull() ?: continue
            val dur = cols.getOrNull(2)?.trim()?.toIntOrNull() ?: continue
            if (ts <= 0L || dur <= 0) continue
            val preset = cols.getOrNull(4)?.takeIf { it.isNotBlank() } ?: "Imported"
            val notes = cols.getOrNull(5) ?: ""
            val tags = cols.getOrNull(6) ?: ""
            val localDateIso = cols.getOrNull(7)?.trim().orEmpty()
            val utcOffsetMin = cols.getOrNull(8)?.trim()?.toIntOrNull()
            val affectTag = AffectStates.sanitize(cols.getOrNull(9))
            list.add(
                MeditationSession(
                    startTimestamp = ts,
                    durationSeconds = dur,
                    presetName = preset,
                    notes = notes,
                    tags = tags,
                    affectTag = affectTag,
                    localDateIso = localDateIso,
                    utcOffsetMinutes = utcOffsetMin,
                ).withCivilDateResolved()
            )
        }
        return list
    }

    /**
     * Auto-detects and imports Insight Timer and generic contemplative CSV exports
     * (e.g., `StartedAt,Duration,Preset` / `Started At,Duration,Activity,Notes`).
     */
    private fun parseExternalCsvSessions(
        header: List<String>,
        rows: List<List<String>>,
    ): List<MeditationSession> {
        val normalized = header.map { it.replace(" ", "").replace("_", "").replace("-", "") }
        val startIdx = normalized.indexOfFirst {
            it == "startedat" || it == "starttimestamp" || it == "starttime" ||
                it == "date" || it == "dateiso" || it == "timestamp"
        }
        val durationIdx = normalized.indexOfFirst {
            it == "duration" || it == "durationseconds" || it == "durationinseconds" ||
                it == "durationminutes" || it == "minutes" || it == "length"
        }
        if (startIdx < 0 || durationIdx < 0) return emptyList()

        val durationHeader = normalized[durationIdx]
        val durationIsMinutes = durationHeader.contains("min")
        val presetIdx = normalized.indexOfFirst {
            it == "preset" || it == "presetname" || it == "activity" || it == "title" || it == "name"
        }
        val notesIdx = normalized.indexOfFirst {
            it == "notes" || it == "note" || it == "journal" || it == "comment"
        }
        val tagsIdx = normalized.indexOfFirst {
            it == "tags" || it == "tag" || it == "category"
        }
        val affectIdx = normalized.indexOfFirst {
            it == "affect" || it == "affecttag" || it == "mood" || it == "state"
        }

        val list = mutableListOf<MeditationSession>()
        for (cols in rows) {
            val rawStart = cols.getOrNull(startIdx)?.trim().orEmpty()
            val rawDuration = cols.getOrNull(durationIdx)?.trim().orEmpty()
            val ts = parseFlexibleTimestampMillis(rawStart) ?: continue
            val durSec = parseFlexibleDurationSeconds(rawDuration, preferMinutes = durationIsMinutes) ?: continue
            if (ts <= 0L || durSec <= 0) continue

            val preset = cols.getOrNull(presetIdx)?.trim()?.takeIf { it.isNotEmpty() } ?: "Insight Timer"
            val notes = cols.getOrNull(notesIdx)?.trim().orEmpty()
            val tags = cols.getOrNull(tagsIdx)?.trim().orEmpty()
            val affectTag = AffectStates.sanitize(cols.getOrNull(affectIdx))
            list.add(
                MeditationSession(
                    startTimestamp = ts,
                    durationSeconds = durSec,
                    presetName = preset,
                    notes = notes,
                    tags = tags,
                    affectTag = affectTag,
                ).withCivilDateResolved()
            )
        }
        return list
    }

    private fun parseFlexibleDurationSeconds(raw: String, preferMinutes: Boolean): Int? {
        if (raw.isBlank()) return null
        val trimmed = raw.trim()
        if (trimmed.contains(':')) {
            val parts = trimmed.split(':').mapNotNull { it.trim().toIntOrNull() }
            return when (parts.size) {
                3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]).takeIf { it > 0 }
                2 -> (parts[0] * 60 + parts[1]).takeIf { it > 0 }
                else -> null
            }
        }
        val num = trimmed.toDoubleOrNull() ?: return null
        if (num <= 0.0) return null
        return if (preferMinutes) (num * 60.0).toInt().coerceAtLeast(1) else num.toInt()
    }

    private fun parseFlexibleTimestampMillis(raw: String): Long? {
        if (raw.isBlank()) return null
        raw.toLongOrNull()?.let { epoch ->
            return if (epoch in 1_000_000_000L..9_999_999_999L) epoch * 1000L else epoch
        }
        val cleaned = raw.trim().replace("Z", "+0000")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss Z",
            "yyyy-MM-dd HH:mm:ss",
            "MM/dd/yyyy HH:mm:ss",
            "MM/dd/yyyy hh:mm:ss a",
            "MM/dd/yyyy hh:mm a",
            "MM/dd/yyyy H:mm",
            "M/d/yyyy HH:mm:ss",
            "M/d/yyyy hh:mm a",
            "M/d/yyyy H:mm",
            "dd/MM/yyyy HH:mm:ss",
            "yyyy-MM-dd",
        )
        for (pattern in patterns) {
            runCatching {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                fmt.parse(cleaned)?.time
            }.getOrNull()?.let { return it }
        }
        return null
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

        /**
         * Remaps a restored [RetreatPlan]'s block `presetId` references to match the target
         * device's [availablePresets], preferring exported preset names and stripping stale IDs.
         */
        internal fun remapRetreatPlanPresetIds(
            plan: RetreatPlan,
            blockPresetNames: List<String>,
            availablePresets: List<MeditationPreset>,
        ): RetreatPlan {
            val blocks = plan.blocks
            if (blocks.isEmpty()) return plan
            val presetIdByLowerName = availablePresets.associate {
                it.name.trim().lowercase(Locale.ROOT) to it.id
            }
            val validPresetIds = availablePresets.map { it.id }.toSet()
            val remapped = blocks.mapIndexed { idx, block ->
                val exportedName = blockPresetNames.getOrNull(idx)?.trim()?.lowercase(Locale.ROOT).orEmpty()
                val resolvedId = when {
                    exportedName.isNotEmpty() -> presetIdByLowerName[exportedName]
                    block.presetId != null && block.presetId in validPresetIds -> block.presetId
                    else -> null
                }
                block.copy(presetId = resolvedId)
            }
            return plan.copy(blocksJson = RetreatBlockCodec.encode(remapped))
        }

        /**
         * Resolves a restored pinned quote key against the target device's [availablePersonalQuotes]
         * so pinned personal quotes survive Room ID reassignment across backup/restore.
         */
        internal fun resolveRestoredPinnedQuoteKey(
            restored: RestoredPreferences,
            availablePersonalQuotes: List<PersonalQuote>,
        ): String? {
            val rawKey = restored.pinnedQuoteKey?.trim().orEmpty()
            val pinnedText = restored.pinnedPersonalQuoteText?.trim().orEmpty()
            if (pinnedText.isNotEmpty()) {
                val matched = availablePersonalQuotes.firstOrNull {
                    it.text.trim().equals(pinnedText, ignoreCase = true)
                }
                return matched?.let { QuoteResolver.personalKey(it.id) } ?: ""
            }
            if (rawKey.startsWith("personal:")) {
                val id = rawKey.removePrefix("personal:").toLongOrNull()
                return if (id != null && availablePersonalQuotes.any { it.id == id }) rawKey else ""
            }
            return restored.pinnedQuoteKey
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
