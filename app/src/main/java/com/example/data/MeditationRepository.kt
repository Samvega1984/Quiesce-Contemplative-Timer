package com.example.data

import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import com.example.data.local.PresetDao
import com.example.data.local.SessionDao
import com.example.data.local.StillnessDatabase
import com.example.data.stats.CalendarDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MeditationRepository(
    private val sessionDao: SessionDao,
    private val presetDao: PresetDao,
) {
    private val defaultPresetsMutex = Mutex()

    val allSessions: Flow<List<MeditationSession>> = sessionDao.getAllSessions()
    val allPresets: Flow<List<MeditationPreset>> = presetDao.getAllPresets()

    suspend fun ensureDefaultPresets() {
        defaultPresetsMutex.withLock {
            if (presetDao.count() == 0) {
                StillnessDatabase.DEFAULT_PRESETS.forEach { preset ->
                    presetDao.insert(preset)
                }
            }
        }
    }

    suspend fun getAllSessionsOnce(): List<MeditationSession> = sessionDao.getAllSessionsOnce()

    suspend fun hasSessionToday(): Boolean {
        val today = CalendarDay.today()
        val start = today.toStartOfDayMillis()
        val end = today.plusDays(1).toStartOfDayMillis()
        return sessionDao.getSessionsInRange(start, end).isNotEmpty()
    }

    suspend fun getTodayDurationSeconds(): Int {
        val today = CalendarDay.today()
        val start = today.toStartOfDayMillis()
        val end = today.plusDays(1).toStartOfDayMillis()
        return sessionDao.getSessionsInRange(start, end).sumOf { it.durationSeconds }
    }

    suspend fun isDailyGoalMetTodaySeconds(dailyGoalSeconds: Int): Boolean {
        val todaySec = getTodayDurationSeconds()
        return isDailyGoalMetForSeconds(todaySec, dailyGoalSeconds)
    }

    suspend fun isDailyGoalMetToday(dailyGoalMinutes: Int): Boolean {
        val todaySec = getTodayDurationSeconds()
        return isDailyGoalMetForDuration(todaySec, dailyGoalMinutes)
    }

    companion object {
        fun isDailyGoalMetForSeconds(todayDurationSeconds: Int, dailyGoalSeconds: Int): Boolean {
            return if (dailyGoalSeconds <= 0) {
                todayDurationSeconds > 0
            } else {
                todayDurationSeconds >= dailyGoalSeconds
            }
        }

        fun isDailyGoalMetForDuration(todayDurationSeconds: Int, dailyGoalMinutes: Int): Boolean {
            val goalMin = dailyGoalMinutes.coerceAtLeast(1)
            return if (goalMin <= 1) {
                todayDurationSeconds > 0
            } else {
                todayDurationSeconds >= goalMin * 60
            }
        }
    }

    suspend fun logSession(session: MeditationSession): Long = sessionDao.insert(session)

    suspend fun insertSessions(sessions: List<MeditationSession>) = sessionDao.insertAll(sessions)

    suspend fun updateSession(session: MeditationSession) = sessionDao.update(session)

    suspend fun updateSessionNotesById(id: Long, notes: String) =
        sessionDao.updateNotesById(id, notes)

    suspend fun updateSessionNotesAndTagsById(id: Long, notes: String, tags: String) =
        sessionDao.updateNotesAndTagsById(id, notes, tags)

    suspend fun deleteSession(id: Long) = sessionDao.deleteById(id)

    suspend fun getPresetById(id: Long): MeditationPreset? = presetDao.getPresetById(id)

    suspend fun getAllPresetsOnce(): List<MeditationPreset> = presetDao.getAllPresetsOnce()

    suspend fun savePreset(preset: MeditationPreset): Long {
        return if (preset.id == 0L) {
            presetDao.insert(preset)
        } else {
            presetDao.update(preset)
            preset.id
        }
    }

    suspend fun nextPresetSortOrder(): Int = presetDao.maxSortOrder() + 1

    suspend fun reorderPresets(orderedIds: List<Long>) {
        val current = presetDao.getAllPresetsOnce()
        val updated = applyPresetOrder(current, orderedIds)
        if (updated != current) {
            presetDao.updateAll(updated)
        }
    }

    suspend fun deletePreset(id: Long) = presetDao.deleteById(id)
}

internal fun applyPresetOrder(
    current: List<MeditationPreset>,
    orderedIds: List<Long>,
): List<MeditationPreset> {
    val byId = current.associateBy { it.id }
    val ordered = buildList {
        val seen = HashSet<Long>(orderedIds.size)
        for (id in orderedIds) {
            if (seen.add(id)) {
                byId[id]?.let { add(it) }
            }
        }
        for (preset in current) {
            if (seen.add(preset.id)) {
                add(preset)
            }
        }
    }
    return ordered.mapIndexed { index, preset ->
        preset.copy(sortOrder = index)
    }
}
