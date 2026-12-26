package com.example.data

import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import com.example.data.local.PersonalQuote
import com.example.data.local.PersonalQuoteDao
import com.example.data.local.PresetDao
import com.example.data.local.RetreatPlan
import com.example.data.local.RetreatPlanDao
import com.example.data.local.SessionDao
import com.example.data.local.StillnessDatabase
import com.example.data.model.RetreatBlockCodec
import com.example.data.stats.CalendarDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MeditationRepository(
    private val sessionDao: SessionDao,
    private val presetDao: PresetDao,
    private val personalQuoteDao: PersonalQuoteDao? = null,
    private val retreatPlanDao: RetreatPlanDao? = null,
) {
    private val defaultPresetsMutex = Mutex()

    val allSessions: Flow<List<MeditationSession>> = sessionDao.getAllSessions()
    val allPresets: Flow<List<MeditationPreset>> = presetDao.getAllPresets()
    val allPersonalQuotes: Flow<List<PersonalQuote>> =
        personalQuoteDao?.getAllPersonalQuotes() ?: flowOf(emptyList())
    val allRetreatPlans: Flow<List<RetreatPlan>> =
        retreatPlanDao?.getAllRetreatPlans() ?: flowOf(emptyList())
    val activeRetreatPlan: Flow<RetreatPlan?> =
        retreatPlanDao?.getActiveRetreatPlan() ?: flowOf(null)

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

    private suspend fun getSessionsForTodayCivilDate(): List<MeditationSession> {
        val today = CalendarDay.today()
        val windowStart = today.minusDays(1).toStartOfDayMillis()
        val windowEnd = today.plusDays(2).toStartOfDayMillis()
        return sessionDao.getSessionsInRange(windowStart, windowEnd)
            .filter { it.resolvedCalendarDay() == today }
    }

    suspend fun hasSessionToday(): Boolean = getSessionsForTodayCivilDate().isNotEmpty()

    suspend fun getTodayDurationSeconds(): Int =
        getSessionsForTodayCivilDate().sumOf { it.durationSeconds }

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

    suspend fun logSession(session: MeditationSession): Long =
        sessionDao.insert(session.withCivilDateResolved())

    suspend fun insertSessions(sessions: List<MeditationSession>) =
        sessionDao.insertAll(sessions.map { it.withCivilDateResolved() })

    suspend fun updateSession(session: MeditationSession) =
        sessionDao.update(session.withCivilDateResolved())

    suspend fun updateSessionNotesById(id: Long, notes: String) =
        sessionDao.updateNotesById(id, notes)

    suspend fun updateSessionNotesAndTagsById(id: Long, notes: String, tags: String) =
        sessionDao.updateNotesAndTagsById(id, notes, tags)

    suspend fun updateSessionReflectionById(id: Long, notes: String, tags: String, affectTag: String) =
        sessionDao.updateReflectionById(id, notes, tags, affectTag)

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

    // --- Personal Quotes ---

    suspend fun getAllPersonalQuotesOnce(): List<PersonalQuote> =
        personalQuoteDao?.getAllPersonalQuotesOnce() ?: emptyList()

    suspend fun savePersonalQuote(quote: PersonalQuote): Long {
        val dao = personalQuoteDao ?: return 0L
        return if (quote.id == 0L) {
            dao.insert(quote)
        } else {
            dao.update(quote)
            quote.id
        }
    }

    suspend fun setPersonalQuoteFavorite(id: Long, isFavorite: Boolean) {
        personalQuoteDao?.setFavorite(id, isFavorite)
    }

    suspend fun deletePersonalQuote(id: Long) {
        personalQuoteDao?.deleteById(id)
    }

    // --- Retreat Plans ---

    suspend fun getAllRetreatPlansOnce(): List<RetreatPlan> =
        retreatPlanDao?.getAllRetreatPlansOnce() ?: emptyList()

    suspend fun getActiveRetreatPlanOnce(): RetreatPlan? =
        retreatPlanDao?.getActiveRetreatPlanOnce()

    suspend fun saveRetreatPlan(plan: RetreatPlan): Long {
        val dao = retreatPlanDao ?: return 0L
        val sanitized = if (plan.isActive) {
            val blockCount = plan.blocks.size
            if (blockCount <= 0) {
                plan.copy(isActive = false, activeBlockIndex = 0, completedBlocksMask = 0L)
            } else {
                val validBitsMask = if (blockCount >= 63) Long.MAX_VALUE else ((1L shl blockCount) - 1L)
                val cleanMask = plan.completedBlocksMask and validBitsMask
                val nextIdx = RetreatBlockCodec.nextIncompleteIndex(cleanMask, blockCount)
                if (nextIdx == null) {
                    plan.copy(
                        completedBlocksMask = cleanMask,
                        activeBlockIndex = blockCount - 1,
                        isActive = false,
                    )
                } else {
                    plan.copy(
                        completedBlocksMask = cleanMask,
                        activeBlockIndex = plan.activeBlockIndex.coerceIn(0, blockCount - 1),
                    )
                }
            }
        } else {
            plan
        }
        return if (sanitized.id == 0L) {
            dao.insert(sanitized)
        } else {
            dao.update(sanitized)
            sanitized.id
        }
    }

    suspend fun activateRetreatPlan(plan: RetreatPlan): Long {
        val dao = retreatPlanDao ?: return 0L
        dao.deactivateAll()
        val fresh = plan.copy(
            isActive = true,
            activeBlockIndex = 0,
            startedAt = System.currentTimeMillis(),
            completedBlocksMask = 0L,
        )
        return if (fresh.id == 0L) {
            dao.insert(fresh)
        } else {
            dao.update(fresh)
            fresh.id
        }
    }

    suspend fun completeRetreatBlock(planId: Long, blockIndex: Int): RetreatPlan? {
        val dao = retreatPlanDao ?: return null
        val plan = dao.getById(planId) ?: return null
        val blocks = plan.blocks
        if (blocks.isEmpty() || blockIndex !in blocks.indices) return plan
        val newMask = RetreatBlockCodec.markBlockCompleted(plan.completedBlocksMask, blockIndex)
        val nextIdx = RetreatBlockCodec.nextIncompleteIndex(newMask, blocks.size)
        val updated = if (nextIdx == null) {
            plan.copy(
                completedBlocksMask = newMask,
                activeBlockIndex = blocks.lastIndex,
                isActive = false,
            )
        } else {
            plan.copy(
                completedBlocksMask = newMask,
                activeBlockIndex = nextIdx,
            )
        }
        dao.update(updated)
        return updated
    }

    suspend fun setActiveRetreatBlockIndex(planId: Long, index: Int) {
        val dao = retreatPlanDao ?: return
        val plan = dao.getById(planId) ?: return
        val blocks = plan.blocks
        if (blocks.isEmpty()) return
        dao.update(plan.copy(activeBlockIndex = index.coerceIn(0, blocks.lastIndex)))
    }

    suspend fun endActiveRetreat() {
        retreatPlanDao?.deactivateAll()
    }

    suspend fun deleteRetreatPlan(id: Long) {
        retreatPlanDao?.deleteById(id)
    }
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
