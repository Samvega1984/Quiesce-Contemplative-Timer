package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ImportResult(
    val importedSessions: Int,
    val skippedDuplicates: Int,
    val importedPresets: Int = 0,
)

data class ParsedBackup(
    val sessionsToInsert: List<MeditationSession>,
    val presetsToInsert: List<MeditationPreset>,
    val summary: ImportResult,
)

class BackupManager(private val context: Context) {

    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US)

    suspend fun exportJson(
        uri: Uri,
        sessions: List<MeditationSession>,
        presets: List<MeditationPreset>,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject().apply {
                put("app", "Stillness")
                put("version", 1)
                put("exported_at", isoFormat.format(Date()))

                val sessionsArr = JSONArray()
                sessions.forEach { s ->
                    sessionsArr.put(
                        JSONObject().apply {
                            put("start_timestamp", s.startTimestamp)
                            put("duration_seconds", s.durationSeconds)
                            put("preset_name", s.presetName)
                            put("notes", s.notes)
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
                            put("ambient_sound", p.ambientSound)
                            p.autoDnd?.let { put("auto_dnd", it) }
                            p.overtimeEnabled?.let { put("overtime_enabled", it) }
                            p.keepScreenAwake?.let { put("keep_screen_awake", it) }
                        }
                    )
                }
                put("presets", presetsArr)
            }

            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open destination file")

            sessions.size
        }
    }

    suspend fun exportCsv(
        uri: Uri,
        sessions: List<MeditationSession>,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val sb = StringBuilder()
            sb.appendLine("date_iso,start_timestamp,duration_seconds,duration_minutes,preset_name,notes")
            sessions.forEach { s ->
                val dateIso = isoFormat.format(Date(s.startTimestamp))
                val minutes = "%.1f".format(Locale.US, s.durationSeconds / 60.0)
                sb.append(escapeCsv(dateIso)).append(',')
                sb.append(s.startTimestamp).append(',')
                sb.append(s.durationSeconds).append(',')
                sb.append(minutes).append(',')
                sb.append(escapeCsv(s.presetName)).append(',')
                sb.appendLine(escapeCsv(s.notes))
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
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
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
            summary = ImportResult(
                importedSessions = sessionsToInsert.size,
                skippedDuplicates = skipped,
                importedPresets = presetsToInsert.size,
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
                    ambientSound = obj.optString("ambient_sound", "silence"),
                    autoDnd = obj.optNullableBoolean("auto_dnd"),
                    overtimeEnabled = obj.optNullableBoolean("overtime_enabled"),
                    keepScreenAwake = obj.optNullableBoolean("keep_screen_awake"),
                )
            )
        }
        return list
    }

    private fun JSONObject.optNullableBoolean(key: String): Boolean? {
        return if (has(key) && !isNull(key)) optBoolean(key) else null
    }

    private fun parseCsvSessions(content: String): List<MeditationSession> {
        val lines = content.lines().filter { it.isNotBlank() }
        if (lines.size <= 1) return emptyList()
        val list = mutableListOf<MeditationSession>()
        for (line in lines.drop(1)) {
            val cols = parseCsvLine(line)
            if (cols.size < 3) continue
            val ts = cols.getOrNull(1)?.toLongOrNull() ?: continue
            val dur = cols.getOrNull(2)?.toIntOrNull() ?: continue
            if (ts <= 0L || dur <= 0) continue
            val preset = cols.getOrNull(4)?.takeIf { it.isNotBlank() } ?: "Imported"
            val notes = cols.getOrNull(5) ?: ""
            list.add(
                MeditationSession(
                    startTimestamp = ts,
                    durationSeconds = dur,
                    presetName = preset,
                    notes = notes,
                )
            )
        }
        return list
    }

    private fun escapeCsv(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                inQuotes && ch == '"' -> {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }
}
