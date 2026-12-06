package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.backup.RestoredPreferences
import com.example.data.quotes.QuoteTradition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.stillnessDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "stillness_preferences"
)

data class UserPreferences(
    val activePresetId: Long = 1L,
    val bellVolume: Float = 0.85f,
    val ambientVolume: Float = 0.45f,
    val autoDndEnabled: Boolean = false,
    val pauseOnInterruption: Boolean = true,
    val overtimeEnabled: Boolean = false,
    val keepScreenAwake: Boolean = true,
    val aodTimerEnabled: Boolean = true,
    val showDailyQuote: Boolean = true,
    val quoteTraditions: Set<QuoteTradition> = setOf(QuoteTradition.EARLY_BUDDHIST),
    val hasCompletedOnboarding: Boolean = false,
    val vibrationFallback: Boolean = true,
    val pureBlackBackground: Boolean = true,
    val highVisibilityMode: Boolean = false,
    val visualBellCue: Boolean = false,
    val dailyGoalMinutes: Int = 10,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 8,
    val reminderMinute: Int = 0,
    val reminderMessage: String = "Time to sit",
) {
    val quoteTradition: QuoteTradition
        get() = when {
            quoteTraditions.isEmpty() -> QuoteTradition.NONE
            quoteTraditions.size >= QuoteTradition.selectableTraditions.size -> QuoteTradition.ALL
            quoteTraditions.size == 1 -> quoteTraditions.first()
            else -> QuoteTradition.ALL
        }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_PRESET_ID = longPreferencesKey("active_preset_id")
        val BELL_VOLUME = floatPreferencesKey("bell_volume")
        val AMBIENT_VOLUME = floatPreferencesKey("ambient_volume")
        val AUTO_DND_ENABLED = booleanPreferencesKey("auto_dnd_enabled")
        val PAUSE_ON_INTERRUPTION = booleanPreferencesKey("pause_on_interruption")
        val OVERTIME_ENABLED = booleanPreferencesKey("overtime_enabled")
        val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
        val AOD_TIMER_ENABLED = booleanPreferencesKey("aod_timer_enabled")
        val SHOW_DAILY_QUOTE = booleanPreferencesKey("show_daily_quote")
        val QUOTE_TRADITION = stringPreferencesKey("quote_tradition")
        val QUOTE_TRADITIONS_CSV = stringPreferencesKey("quote_traditions_csv")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val VIBRATION_FALLBACK = booleanPreferencesKey("vibration_fallback")
        val PURE_BLACK_BACKGROUND = booleanPreferencesKey("pure_black_background")
        val HIGH_VISIBILITY_MODE = booleanPreferencesKey("high_visibility_mode")
        val VISUAL_BELL_CUE = booleanPreferencesKey("visual_bell_cue")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val REMINDER_MESSAGE = stringPreferencesKey("reminder_message")
    }

    val preferencesFlow: Flow<UserPreferences> = context.stillnessDataStore.data.map { prefs ->
        val rawCsv = prefs[Keys.QUOTE_TRADITIONS_CSV]
        val rawLegacyTradition = prefs[Keys.QUOTE_TRADITION]
        val legacyShowQuote = prefs[Keys.SHOW_DAILY_QUOTE]
        val resolvedTraditions: Set<QuoteTradition> = when {
            rawCsv != null -> QuoteTradition.decodeSelection(rawCsv)
            rawLegacyTradition != null -> when (val legacy = QuoteTradition.fromId(rawLegacyTradition)) {
                QuoteTradition.NONE -> emptySet()
                QuoteTradition.ALL -> QuoteTradition.selectableTraditions.toSet()
                else -> setOf(legacy)
            }
            legacyShowQuote == false -> emptySet()
            else -> setOf(QuoteTradition.EARLY_BUDDHIST)
        }
        UserPreferences(
            activePresetId = prefs[Keys.ACTIVE_PRESET_ID] ?: 1L,
            bellVolume = (prefs[Keys.BELL_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
            ambientVolume = (prefs[Keys.AMBIENT_VOLUME] ?: 0.45f).coerceIn(0f, 1f),
            autoDndEnabled = prefs[Keys.AUTO_DND_ENABLED] ?: false,
            pauseOnInterruption = prefs[Keys.PAUSE_ON_INTERRUPTION] ?: true,
            overtimeEnabled = prefs[Keys.OVERTIME_ENABLED] ?: false,
            keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: true,
            aodTimerEnabled = prefs[Keys.AOD_TIMER_ENABLED] ?: true,
            showDailyQuote = resolvedTraditions.isNotEmpty(),
            quoteTraditions = resolvedTraditions,
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            vibrationFallback = prefs[Keys.VIBRATION_FALLBACK] ?: true,
            pureBlackBackground = prefs[Keys.PURE_BLACK_BACKGROUND] ?: true,
            highVisibilityMode = prefs[Keys.HIGH_VISIBILITY_MODE] ?: false,
            visualBellCue = prefs[Keys.VISUAL_BELL_CUE] ?: false,
            dailyGoalMinutes = (prefs[Keys.DAILY_GOAL_MINUTES] ?: 10).coerceIn(1, 180),
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 8,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
            reminderMessage = prefs[Keys.REMINDER_MESSAGE] ?: "Time to sit",
        )
    }

    suspend fun getPreferencesOnce(): UserPreferences = preferencesFlow.first()

    suspend fun setActivePresetId(id: Long) {
        context.stillnessDataStore.edit { it[Keys.ACTIVE_PRESET_ID] = id }
    }

    suspend fun setBellVolume(volume: Float) {
        context.stillnessDataStore.edit { it[Keys.BELL_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setAmbientVolume(volume: Float) {
        context.stillnessDataStore.edit { it[Keys.AMBIENT_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setAutoDndEnabled(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.AUTO_DND_ENABLED] = enabled }
    }

    suspend fun setPauseOnInterruption(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.PAUSE_ON_INTERRUPTION] = enabled }
    }

    suspend fun setOvertimeEnabled(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.OVERTIME_ENABLED] = enabled }
    }

    suspend fun setKeepScreenAwake(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.KEEP_SCREEN_AWAKE] = enabled }
    }

    suspend fun setAodTimerEnabled(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.AOD_TIMER_ENABLED] = enabled }
    }

    suspend fun setShowDailyQuote(enabled: Boolean) {
        val current = getPreferencesOnce().quoteTraditions
        if (!enabled) {
            setQuoteTraditions(emptySet())
        } else if (current.isEmpty()) {
            setQuoteTraditions(setOf(QuoteTradition.EARLY_BUDDHIST))
        }
    }

    suspend fun setQuoteTraditions(traditions: Set<QuoteTradition>) {
        val normalized = QuoteTradition.normalizeSelection(traditions)
        context.stillnessDataStore.edit { prefs ->
            prefs[Keys.QUOTE_TRADITIONS_CSV] = QuoteTradition.encodeSelection(normalized)
            prefs[Keys.SHOW_DAILY_QUOTE] = normalized.isNotEmpty()
            prefs[Keys.QUOTE_TRADITION] = when {
                normalized.isEmpty() -> QuoteTradition.NONE.id
                normalized.size == 1 -> normalized.first().id
                else -> QuoteTradition.ALL.id
            }
        }
    }

    suspend fun setQuoteTradition(tradition: QuoteTradition) {
        val selection = when (tradition) {
            QuoteTradition.NONE -> emptySet()
            QuoteTradition.ALL -> QuoteTradition.selectableTraditions.toSet()
            else -> setOf(tradition)
        }
        setQuoteTraditions(selection)
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.stillnessDataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
    }

    suspend fun applyInitialSetup(
        quoteTraditions: Set<QuoteTradition>,
        highVisibilityMode: Boolean,
        keepScreenAwake: Boolean,
    ) {
        val normalized = QuoteTradition.normalizeSelection(quoteTraditions)
        context.stillnessDataStore.edit { prefs ->
            prefs[Keys.QUOTE_TRADITIONS_CSV] = QuoteTradition.encodeSelection(normalized)
            prefs[Keys.SHOW_DAILY_QUOTE] = normalized.isNotEmpty()
            prefs[Keys.QUOTE_TRADITION] = when {
                normalized.isEmpty() -> QuoteTradition.NONE.id
                normalized.size == 1 -> normalized.first().id
                else -> QuoteTradition.ALL.id
            }
            prefs[Keys.HIGH_VISIBILITY_MODE] = highVisibilityMode
            prefs[Keys.KEEP_SCREEN_AWAKE] = keepScreenAwake
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = true
        }
    }

    suspend fun setVibrationFallback(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.VIBRATION_FALLBACK] = enabled }
    }

    suspend fun setPureBlackBackground(pureBlack: Boolean) {
        context.stillnessDataStore.edit { it[Keys.PURE_BLACK_BACKGROUND] = pureBlack }
    }

    suspend fun setHighVisibilityMode(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.HIGH_VISIBILITY_MODE] = enabled }
    }

    suspend fun setVisualBellCue(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.VISUAL_BELL_CUE] = enabled }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.stillnessDataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = minutes.coerceIn(1, 180) }
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.REMINDER_ENABLED] = enabled }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.stillnessDataStore.edit {
            it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setReminderMessage(message: String) {
        context.stillnessDataStore.edit { it[Keys.REMINDER_MESSAGE] = message }
    }

    suspend fun restoreFromBackup(restored: RestoredPreferences) {
        context.stillnessDataStore.edit { prefs ->
            restored.quoteTraditionsCsv?.let { csv ->
                val normalized = QuoteTradition.normalizeSelection(QuoteTradition.decodeSelection(csv))
                prefs[Keys.QUOTE_TRADITIONS_CSV] = QuoteTradition.encodeSelection(normalized)
                prefs[Keys.SHOW_DAILY_QUOTE] = normalized.isNotEmpty()
                prefs[Keys.QUOTE_TRADITION] = when {
                    normalized.isEmpty() -> QuoteTradition.NONE.id
                    normalized.size == 1 -> normalized.first().id
                    else -> QuoteTradition.ALL.id
                }
            }
            restored.dailyGoalMinutes?.let { prefs[Keys.DAILY_GOAL_MINUTES] = it.coerceIn(1, 180) }
            restored.bellVolume?.let { prefs[Keys.BELL_VOLUME] = it.coerceIn(0f, 1f) }
            restored.ambientVolume?.let { prefs[Keys.AMBIENT_VOLUME] = it.coerceIn(0f, 1f) }
            restored.autoDndEnabled?.let { prefs[Keys.AUTO_DND_ENABLED] = it }
            restored.pauseOnInterruption?.let { prefs[Keys.PAUSE_ON_INTERRUPTION] = it }
            restored.overtimeEnabled?.let { prefs[Keys.OVERTIME_ENABLED] = it }
            restored.keepScreenAwake?.let { prefs[Keys.KEEP_SCREEN_AWAKE] = it }
            restored.aodTimerEnabled?.let { prefs[Keys.AOD_TIMER_ENABLED] = it }
            restored.vibrationFallback?.let { prefs[Keys.VIBRATION_FALLBACK] = it }
            restored.pureBlackBackground?.let { prefs[Keys.PURE_BLACK_BACKGROUND] = it }
            restored.highVisibilityMode?.let { prefs[Keys.HIGH_VISIBILITY_MODE] = it }
            restored.visualBellCue?.let { prefs[Keys.VISUAL_BELL_CUE] = it }
            restored.reminderEnabled?.let { prefs[Keys.REMINDER_ENABLED] = it }
            restored.reminderHour?.let { prefs[Keys.REMINDER_HOUR] = it.coerceIn(0, 23) }
            restored.reminderMinute?.let { prefs[Keys.REMINDER_MINUTE] = it.coerceIn(0, 59) }
            restored.reminderMessage?.let { prefs[Keys.REMINDER_MESSAGE] = it }
        }
    }
}
