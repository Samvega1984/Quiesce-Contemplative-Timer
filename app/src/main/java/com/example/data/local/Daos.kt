package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY start_timestamp DESC")
    fun getAllSessions(): Flow<List<MeditationSession>>

    @Query("SELECT * FROM sessions ORDER BY start_timestamp DESC")
    suspend fun getAllSessionsOnce(): List<MeditationSession>

    @Query(
        "SELECT * FROM sessions WHERE start_timestamp >= :startMillis AND start_timestamp < :endMillis ORDER BY start_timestamp DESC"
    )
    suspend fun getSessionsInRange(startMillis: Long, endMillis: Long): List<MeditationSession>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: MeditationSession): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<MeditationSession>)

    @Update
    suspend fun update(session: MeditationSession)

    @Query("UPDATE sessions SET notes = :notes WHERE id = :id")
    suspend fun updateNotesById(id: Long, notes: String)

    @Query("UPDATE sessions SET notes = :notes, tags = :tags WHERE id = :id")
    suspend fun updateNotesAndTagsById(id: Long, notes: String, tags: String)

    @Query("UPDATE sessions SET notes = :notes, tags = :tags, affect_tag = :affectTag WHERE id = :id")
    suspend fun updateReflectionById(id: Long, notes: String, tags: String, affectTag: String)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface PresetDao {
    @Query("SELECT * FROM presets ORDER BY sort_order ASC, id ASC")
    fun getAllPresets(): Flow<List<MeditationPreset>>

    @Query("SELECT * FROM presets ORDER BY sort_order ASC, id ASC")
    suspend fun getAllPresetsOnce(): List<MeditationPreset>

    @Query("SELECT * FROM presets WHERE id = :id LIMIT 1")
    suspend fun getPresetById(id: Long): MeditationPreset?

    @Query("SELECT COUNT(*) FROM presets")
    suspend fun count(): Int

    @Query("SELECT COALESCE(MAX(sort_order), -1) FROM presets")
    suspend fun maxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(preset: MeditationPreset): Long

    @Update
    suspend fun update(preset: MeditationPreset)

    @Update
    suspend fun updateAll(presets: List<MeditationPreset>)

    @Query("DELETE FROM presets WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface PersonalQuoteDao {
    @Query("SELECT * FROM personal_quotes ORDER BY created_at DESC, id DESC")
    fun getAllPersonalQuotes(): Flow<List<PersonalQuote>>

    @Query("SELECT * FROM personal_quotes ORDER BY created_at DESC, id DESC")
    suspend fun getAllPersonalQuotesOnce(): List<PersonalQuote>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(quote: PersonalQuote): Long

    @Update
    suspend fun update(quote: PersonalQuote)

    @Query("UPDATE personal_quotes SET is_favorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    @Query("DELETE FROM personal_quotes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface RetreatPlanDao {
    @Query("SELECT * FROM retreat_plans ORDER BY is_active DESC, id ASC")
    fun getAllRetreatPlans(): Flow<List<RetreatPlan>>

    @Query("SELECT * FROM retreat_plans ORDER BY is_active DESC, id ASC")
    suspend fun getAllRetreatPlansOnce(): List<RetreatPlan>

    @Query("SELECT * FROM retreat_plans WHERE is_active = 1 LIMIT 1")
    fun getActiveRetreatPlan(): Flow<RetreatPlan?>

    @Query("SELECT * FROM retreat_plans WHERE is_active = 1 LIMIT 1")
    suspend fun getActiveRetreatPlanOnce(): RetreatPlan?

    @Query("SELECT * FROM retreat_plans WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RetreatPlan?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(plan: RetreatPlan): Long

    @Update
    suspend fun update(plan: RetreatPlan)

    @Query("UPDATE retreat_plans SET is_active = 0")
    suspend fun deactivateAll()

    @Query("DELETE FROM retreat_plans WHERE id = :id")
    suspend fun deleteById(id: Long)
}
