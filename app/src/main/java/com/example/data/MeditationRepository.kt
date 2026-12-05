package com.example.data

import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import com.example.data.local.PresetDao
import com.example.data.local.SessionDao
import com.example.data.local.StillnessDatabase
import com.example.data.stats.CalendarDay
import kotlinx.coroutines.flow.Flow

class MeditationRepository(
    private val sessionDao: SessionDao,
    private val presetDao: PresetDao,
) {
    val allSessions: Flow<List<MeditationSession>> = sessionDao.getAllSessions()
    val allPresets: Flow<List<MeditationPreset>> = presetDao.getAllPresets()

    suspend fun ensureDefaultPresets() {
        if (presetDao.count() == 0) {
            StillnessDatabase.DEFAULT_PRESETS.forEach { preset ->
                presetDao.insert(preset)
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

    suspend fun logSession(session: MeditationSession): Long = sessionDao.insert(session)

    suspend fun insertSessions(sessions: List<MeditationSession>) = sessionDao.insertAll(sessions)

    suspend fun updateSession(session: MeditationSession) = sessionDao.update(session)

    suspend fun updateSessionNotesById(id: Long, notes: String) =
        sessionDao.updateNotesById(id, notes)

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

    suspend fun deletePreset(id: Long) = presetDao.deleteById(id)
}
