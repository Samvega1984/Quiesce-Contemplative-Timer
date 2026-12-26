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
import com.example.data.model.BellSound
import com.example.data.model.BreathCadence
import com.example.data.model.ConsistencyDisplayMode
import com.example.data.model.PracticeTags
import com.example.data.model.WatchBridgeMode
import com.example.data.quotes.QuoteSourceMode
import com.example.data.quotes.QuoteTradition
import com.example.data.stats.CalendarDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

private val Context.stillnessDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "stillness_preferences"
)

data class UserPreferences(
    val activePresetId: Long = 1L,
    val bellVolume: Float = 0.70f,
    val gentleBellOnset: Boolean = true,
    val useAlarmAudioStream: Boolean = false,
    val ambientVolume: Float = 0.65f,
    val ambientFadeOutSec: Int = 30,
    val ambientAutoStopMin: Int = 0,
    val ambientSpeakerOptimization: Boolean = true,
    val ambientBreathModulation: Boolean = false,
    val autoDndEnabled: Boolean = false,
    val pauseOnInterruption: Boolean = true,
    val overtimeEnabled: Boolean = false,
    val quietPostSitClose: Boolean = false,
    val openSessionWakeLockCapHours: Int = 4,
    val keepScreenAwake: Boolean = true,
    val aodTimerEnabled: Boolean = true,
    val showDailyQuote: Boolean = false,
    val quoteTraditions: Set<QuoteTradition> = emptySet(),
    val hasCompletedOnboarding: Boolean = false,
    val vibrationFallback: Boolean = true,
    val silentMode: Boolean = false,
    val headphonesOnlyAudio: Boolean = false,
    val faceDownBlackout: Boolean = false,
    val walkingTouchLock: Boolean = false,
    val pureBlackBackground: Boolean = true,
    val highVisibilityMode: Boolean = false,
    val visualBellCue: Boolean = false,
    val consistencyDisplayMode: ConsistencyDisplayMode = ConsistencyDisplayMode.PRESENCE_AND_GRACE,
    val weeklyGraceDays: Int = 1,
    val hideStreak: Boolean = true,
    val breathPacerEnabled: Boolean = false,
    val breathInhaleTenths: Int = 45,
    val breathInhaleTopUpTenths: Int = 0,
    val breathHoldInTenths: Int = 0,
    val breathExhaleTenths: Int = 55,
    val breathHoldOutTenths: Int = 0,
    val breathHapticCuesEnabled: Boolean = false,
    val breathHarmonicToneEnabled: Boolean = false,
    val volumeKeyControls: Boolean = false,
    val healthConnectEnabled: Boolean = false,
    /**
     * Daily practice goal in seconds used for daily streaks, widgets, and reminders.
     * `0` means any logged session counts; `30` means 30 seconds; `60..10800` means 1..180 minutes.
     */
    val dailyGoalSeconds: Int = 10 * 60,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 8,
    val reminderMinute: Int = 0,
    val reminderMessage: String = "Time to practice",
    val reminderRoutineAnchor: String = "",
    val reminderSkipIfGoalMet: Boolean = true,
    val reminderConsecutiveDismissals: Int = 0,
    val reminderAutoPausedByBackoff: Boolean = false,
    val mindfulnessBellEnabled: Boolean = false,
    val mindfulnessBellIntervalMin: Int = 60,
    val mindfulnessBellRandomEnabled: Boolean = false,
    val mindfulnessBellRandomCountPerDay: Int = 3,
    val mindfulnessBellStartHour: Int = 9,
    val mindfulnessBellEndHour: Int = 18,
    val mindfulnessBellSound: String = BellSound.CHIME.id,
    val customBellName: String = "",
    val quoteOffset: Int = 0,
    val quoteOffsetDayKey: Int = 0,
    val watchBridgeMode: WatchBridgeMode = WatchBridgeMode.STANDARD,
    val watchCueOnStart: Boolean = true,
    val watchCueOnInterval: Boolean = true,
    val watchCueOnEnd: Boolean = true,
    val customPracticeTags: List<String> = emptyList(),
    val favoriteBuiltInQuoteKeys: Set<String> = emptySet(),
    val pinnedQuoteKey: String? = null,
    val quoteSourceMode: QuoteSourceMode = QuoteSourceMode.TRADITIONS,
) {
    val breathInhaleSec: Int get() = (breathInhaleTenths / 10.0).roundToInt().coerceIn(BreathCadence.MIN_ACTIVE_SEC, BreathCadence.MAX_PHASE_SEC)
    val breathHoldInSec: Int get() = (breathHoldInTenths / 10.0).roundToInt().coerceIn(0, BreathCadence.MAX_PHASE_SEC)
    val breathExhaleSec: Int get() = (breathExhaleTenths / 10.0).roundToInt().coerceIn(BreathCadence.MIN_ACTIVE_SEC, BreathCadence.MAX_PHASE_SEC)
    val breathHoldOutSec: Int get() = (breathHoldOutTenths / 10.0).roundToInt().coerceIn(0, BreathCadence.MAX_PHASE_SEC)

    val hideAllStats: Boolean get() = consistencyDisplayMode == ConsistencyDisplayMode.HIDE_ALL_STATS
    val showClassicStreak: Boolean get() = consistencyDisplayMode == ConsistencyDisplayMode.CLASSIC_STREAK

    val breathCadence: BreathCadence
        get() = BreathCadence(
            inhaleTenths = breathInhaleTenths,
            holdInTenths = breathHoldInTenths,
            exhaleTenths = breathExhaleTenths,
            holdOutTenths = breathHoldOutTenths,
            inhaleTopUpTenths = breathInhaleTopUpTenths,
        )

    /**
     * Legacy minute representation derived from [dailyGoalSeconds] for backward-compatible exports.
     */
    val dailyGoalMinutes: Int
        get() = if (dailyGoalSeconds <= 0) 1 else ((dailyGoalSeconds + 59) / 60).coerceIn(1, 180)

    val mindfulnessBellSoundEnum: BellSound
        get() = BellSound.fromId(mindfulnessBellSound)

    val quoteTradition: QuoteTradition
        get() = when {
            quoteTraditions.isEmpty() -> QuoteTradition.NONE
            quoteTraditions.size >= QuoteTradition.selectableTraditions.size -> QuoteTradition.ALL
            quoteTraditions.size == 1 -> quoteTraditions.first()
            else -> QuoteTradition.ALL
        }

    fun effectiveQuoteOffset(day: CalendarDay = CalendarDay.today()): Int {
        return if (quoteOffsetDayKey == day.toDayKey()) quoteOffset else 0
    }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_PRESET_ID = longPreferencesKey("active_preset_id")
        val BELL_VOLUME = floatPreferencesKey("bell_volume")
        val GENTLE_BELL_ONSET = booleanPreferencesKey("gentle_bell_onset")
        val USE_ALARM_AUDIO_STREAM = booleanPreferencesKey("use_alarm_audio_stream")
        val AMBIENT_VOLUME = floatPreferencesKey("ambient_volume")
        val AMBIENT_FADE_OUT_SEC = intPreferencesKey("ambient_fade_out_sec")
        val AMBIENT_AUTO_STOP_MIN = intPreferencesKey("ambient_auto_stop_min")
        val AMBIENT_SPEAKER_OPTIMIZATION = booleanPreferencesKey("ambient_speaker_optimization")
        val AMBIENT_BREATH_MODULATION = booleanPreferencesKey("ambient_breath_modulation")
        val AUTO_DND_ENABLED = booleanPreferencesKey("auto_dnd_enabled")
        val PAUSE_ON_INTERRUPTION = booleanPreferencesKey("pause_on_interruption")
        val OVERTIME_ENABLED = booleanPreferencesKey("overtime_enabled")
        val QUIET_POST_SIT_CLOSE = booleanPreferencesKey("quiet_post_sit_close")
        val OPEN_SESSION_WAKELOCK_CAP_HOURS = intPreferencesKey("open_session_wakelock_cap_hours")
        val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
        val AOD_TIMER_ENABLED = booleanPreferencesKey("aod_timer_enabled")
        val SHOW_DAILY_QUOTE = booleanPreferencesKey("show_daily_quote")
        val QUOTE_TRADITION = stringPreferencesKey("quote_tradition")
        val QUOTE_TRADITIONS_CSV = stringPreferencesKey("quote_traditions_csv")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val VIBRATION_FALLBACK = booleanPreferencesKey("vibration_fallback")
        val SILENT_MODE = booleanPreferencesKey("silent_mode")
        val HEADPHONES_ONLY_AUDIO = booleanPreferencesKey("headphones_only_audio")
        val FACE_DOWN_BLACKOUT = booleanPreferencesKey("face_down_blackout")
        val WALKING_TOUCH_LOCK = booleanPreferencesKey("walking_touch_lock")
        val PURE_BLACK_BACKGROUND = booleanPreferencesKey("pure_black_background")
        val HIGH_VISIBILITY_MODE = booleanPreferencesKey("high_visibility_mode")
        val VISUAL_BELL_CUE = booleanPreferencesKey("visual_bell_cue")
        val HIDE_STREAK = booleanPreferencesKey("hide_streak")
        val CONSISTENCY_DISPLAY_MODE = stringPreferencesKey("consistency_display_mode")
        val WEEKLY_GRACE_DAYS = intPreferencesKey("weekly_grace_days")
        val BREATH_PACER_ENABLED = booleanPreferencesKey("breath_pacer_enabled")
        val BREATH_INHALE_SEC = intPreferencesKey("breath_inhale_sec")
        val BREATH_HOLD_IN_SEC = intPreferencesKey("breath_hold_in_sec")
        val BREATH_EXHALE_SEC = intPreferencesKey("breath_exhale_sec")
        val BREATH_HOLD_OUT_SEC = intPreferencesKey("breath_hold_out_sec")
        val BREATH_INHALE_TENTHS = intPreferencesKey("breath_inhale_tenths")
        val BREATH_INHALE_TOP_UP_TENTHS = intPreferencesKey("breath_inhale_top_up_tenths")
        val BREATH_HOLD_IN_TENTHS = intPreferencesKey("breath_hold_in_tenths")
        val BREATH_EXHALE_TENTHS = intPreferencesKey("breath_exhale_tenths")
        val BREATH_HOLD_OUT_TENTHS = intPreferencesKey("breath_hold_out_tenths")
        val BREATH_HAPTIC_CUES_ENABLED = booleanPreferencesKey("breath_haptic_cues_enabled")
        val BREATH_HARMONIC_TONE_ENABLED = booleanPreferencesKey("breath_harmonic_tone_enabled")
        val VOLUME_KEY_CONTROLS = booleanPreferencesKey("volume_key_controls")
        val HEALTH_CONNECT_ENABLED = booleanPreferencesKey("health_connect_enabled")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val DAILY_GOAL_SECONDS = intPreferencesKey("daily_goal_seconds")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val REMINDER_MESSAGE = stringPreferencesKey("reminder_message")
        val REMINDER_ROUTINE_ANCHOR = stringPreferencesKey("reminder_routine_anchor")
        val REMINDER_SKIP_IF_GOAL_MET = booleanPreferencesKey("reminder_skip_if_goal_met")
        val REMINDER_CONSECUTIVE_DISMISSALS = intPreferencesKey("reminder_consecutive_dismissals")
        val REMINDER_AUTO_PAUSED_BY_BACKOFF = booleanPreferencesKey("reminder_auto_paused_by_backoff")
        val MINDFULNESS_BELL_ENABLED = booleanPreferencesKey("mindfulness_bell_enabled")
        val MINDFULNESS_BELL_INTERVAL_MIN = intPreferencesKey("mindfulness_bell_interval_min")
        val MINDFULNESS_BELL_RANDOM_ENABLED = booleanPreferencesKey("mindfulness_bell_random_enabled")
        val MINDFULNESS_BELL_RANDOM_COUNT = intPreferencesKey("mindfulness_bell_random_count")
        val MINDFULNESS_BELL_START_HOUR = intPreferencesKey("mindfulness_bell_start_hour")
        val MINDFULNESS_BELL_END_HOUR = intPreferencesKey("mindfulness_bell_end_hour")
        val MINDFULNESS_BELL_SOUND = stringPreferencesKey("mindfulness_bell_sound")
        val CUSTOM_BELL_NAME = stringPreferencesKey("custom_bell_name")
        val QUOTE_OFFSET = intPreferencesKey("quote_offset")
        val QUOTE_OFFSET_DAY_KEY = intPreferencesKey("quote_offset_day_key")
        val WATCH_BRIDGE_MODE = stringPreferencesKey("watch_bridge_mode")
        val WATCH_CUE_ON_START = booleanPreferencesKey("watch_cue_on_start")
        val WATCH_CUE_ON_INTERVAL = booleanPreferencesKey("watch_cue_on_interval")
        val WATCH_CUE_ON_END = booleanPreferencesKey("watch_cue_on_end")
        val CUSTOM_PRACTICE_TAGS_CSV = stringPreferencesKey("custom_practice_tags_csv")
        val FAVORITE_BUILTIN_QUOTES_CSV = stringPreferencesKey("favorite_builtin_quotes_csv")
        val PINNED_QUOTE_KEY = stringPreferencesKey("pinned_quote_key")
        val QUOTE_SOURCE_MODE = stringPreferencesKey("quote_source_mode")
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
            legacyShowQuote == true -> QuoteTradition.selectableTraditions.toSet()
            else -> emptySet()
        }
        val resolvedDailyGoalSec: Int = when (val storedSec = prefs[Keys.DAILY_GOAL_SECONDS]) {
            null -> {
                val legacyMin = prefs[Keys.DAILY_GOAL_MINUTES]
                when {
                    legacyMin == null -> 10 * 60
                    legacyMin <= 1 -> 0 // Legacy "1m" chip represented "Any session"
                    else -> (legacyMin.coerceIn(1, 180)) * 60
                }
            }
            else -> storedSec.coerceIn(0, 180 * 60)
        }
        val startHour = (prefs[Keys.MINDFULNESS_BELL_START_HOUR] ?: 9).coerceIn(0, 22)
        val endHour = (prefs[Keys.MINDFULNESS_BELL_END_HOUR] ?: 18).coerceIn(startHour + 1, 23)
        val resolvedConsistencyMode = when (val rawMode = prefs[Keys.CONSISTENCY_DISPLAY_MODE]) {
            null -> {
                if (prefs[Keys.HIDE_STREAK] == true) {
                    ConsistencyDisplayMode.PRESENCE_AND_GRACE
                } else {
                    ConsistencyDisplayMode.PRESENCE_AND_GRACE
                }
            }
            else -> ConsistencyDisplayMode.fromId(rawMode)
        }
        val inhaleTenths = (
            prefs[Keys.BREATH_INHALE_TENTHS]
                ?: prefs[Keys.BREATH_INHALE_SEC]?.times(10)
                ?: 45
            ).coerceIn(BreathCadence.MIN_ACTIVE_TENTHS, BreathCadence.MAX_PHASE_TENTHS)
        val inhaleTopUpTenths = (prefs[Keys.BREATH_INHALE_TOP_UP_TENTHS] ?: 0)
            .coerceIn(0, BreathCadence.MAX_TOP_UP_TENTHS)
        val holdInTenths = (
            prefs[Keys.BREATH_HOLD_IN_TENTHS]
                ?: prefs[Keys.BREATH_HOLD_IN_SEC]?.times(10)
                ?: 0
            ).coerceIn(0, BreathCadence.MAX_PHASE_TENTHS)
        val exhaleTenths = (
            prefs[Keys.BREATH_EXHALE_TENTHS]
                ?: prefs[Keys.BREATH_EXHALE_SEC]?.times(10)
                ?: 55
            ).coerceIn(BreathCadence.MIN_ACTIVE_TENTHS, BreathCadence.MAX_PHASE_TENTHS)
        val holdOutTenths = (
            prefs[Keys.BREATH_HOLD_OUT_TENTHS]
                ?: prefs[Keys.BREATH_HOLD_OUT_SEC]?.times(10)
                ?: 0
            ).coerceIn(0, BreathCadence.MAX_PHASE_TENTHS)
        UserPreferences(
            activePresetId = prefs[Keys.ACTIVE_PRESET_ID] ?: 1L,
            bellVolume = (prefs[Keys.BELL_VOLUME] ?: 0.70f).coerceIn(0f, 1f),
            gentleBellOnset = prefs[Keys.GENTLE_BELL_ONSET] ?: true,
            useAlarmAudioStream = prefs[Keys.USE_ALARM_AUDIO_STREAM] ?: false,
            ambientVolume = (prefs[Keys.AMBIENT_VOLUME] ?: 0.65f).coerceIn(0f, 1f),
            ambientFadeOutSec = (prefs[Keys.AMBIENT_FADE_OUT_SEC] ?: 30).coerceIn(10, 60),
            ambientAutoStopMin = (prefs[Keys.AMBIENT_AUTO_STOP_MIN] ?: 0).coerceIn(0, 120),
            ambientSpeakerOptimization = prefs[Keys.AMBIENT_SPEAKER_OPTIMIZATION] ?: true,
            ambientBreathModulation = prefs[Keys.AMBIENT_BREATH_MODULATION] ?: false,
            autoDndEnabled = prefs[Keys.AUTO_DND_ENABLED] ?: false,
            pauseOnInterruption = prefs[Keys.PAUSE_ON_INTERRUPTION] ?: true,
            overtimeEnabled = prefs[Keys.OVERTIME_ENABLED] ?: false,
            quietPostSitClose = prefs[Keys.QUIET_POST_SIT_CLOSE] ?: false,
            openSessionWakeLockCapHours = (prefs[Keys.OPEN_SESSION_WAKELOCK_CAP_HOURS] ?: 4).coerceIn(1, 12),
            keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: true,
            aodTimerEnabled = prefs[Keys.AOD_TIMER_ENABLED] ?: true,
            showDailyQuote = resolvedTraditions.isNotEmpty(),
            quoteTraditions = resolvedTraditions,
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            vibrationFallback = prefs[Keys.VIBRATION_FALLBACK] ?: true,
            silentMode = prefs[Keys.SILENT_MODE] ?: false,
            headphonesOnlyAudio = prefs[Keys.HEADPHONES_ONLY_AUDIO] ?: false,
            faceDownBlackout = prefs[Keys.FACE_DOWN_BLACKOUT] ?: false,
            walkingTouchLock = prefs[Keys.WALKING_TOUCH_LOCK] ?: false,
            pureBlackBackground = prefs[Keys.PURE_BLACK_BACKGROUND] ?: true,
            highVisibilityMode = prefs[Keys.HIGH_VISIBILITY_MODE] ?: false,
            visualBellCue = prefs[Keys.VISUAL_BELL_CUE] ?: false,
            consistencyDisplayMode = resolvedConsistencyMode,
            weeklyGraceDays = (prefs[Keys.WEEKLY_GRACE_DAYS] ?: 1).coerceIn(0, 2),
            hideStreak = resolvedConsistencyMode != ConsistencyDisplayMode.CLASSIC_STREAK,
            breathPacerEnabled = prefs[Keys.BREATH_PACER_ENABLED] ?: false,
            breathInhaleTenths = inhaleTenths,
            breathInhaleTopUpTenths = inhaleTopUpTenths,
            breathHoldInTenths = holdInTenths,
            breathExhaleTenths = exhaleTenths,
            breathHoldOutTenths = holdOutTenths,
            breathHapticCuesEnabled = prefs[Keys.BREATH_HAPTIC_CUES_ENABLED] ?: false,
            breathHarmonicToneEnabled = prefs[Keys.BREATH_HARMONIC_TONE_ENABLED] ?: false,
            volumeKeyControls = prefs[Keys.VOLUME_KEY_CONTROLS] ?: false,
            healthConnectEnabled = prefs[Keys.HEALTH_CONNECT_ENABLED] ?: false,
            dailyGoalSeconds = resolvedDailyGoalSec,
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 8,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
            reminderMessage = prefs[Keys.REMINDER_MESSAGE] ?: "Time to practice",
            reminderRoutineAnchor = prefs[Keys.REMINDER_ROUTINE_ANCHOR] ?: "",
            reminderSkipIfGoalMet = prefs[Keys.REMINDER_SKIP_IF_GOAL_MET] ?: true,
            reminderConsecutiveDismissals = (prefs[Keys.REMINDER_CONSECUTIVE_DISMISSALS] ?: 0).coerceAtLeast(0),
            reminderAutoPausedByBackoff = prefs[Keys.REMINDER_AUTO_PAUSED_BY_BACKOFF] ?: false,
            mindfulnessBellEnabled = prefs[Keys.MINDFULNESS_BELL_ENABLED] ?: false,
            mindfulnessBellIntervalMin = (prefs[Keys.MINDFULNESS_BELL_INTERVAL_MIN] ?: 60).coerceIn(15, 240),
            mindfulnessBellRandomEnabled = prefs[Keys.MINDFULNESS_BELL_RANDOM_ENABLED] ?: false,
            mindfulnessBellRandomCountPerDay = (prefs[Keys.MINDFULNESS_BELL_RANDOM_COUNT] ?: 3).coerceIn(1, 6),
            mindfulnessBellStartHour = startHour,
            mindfulnessBellEndHour = endHour,
            mindfulnessBellSound = prefs[Keys.MINDFULNESS_BELL_SOUND] ?: BellSound.CHIME.id,
            customBellName = prefs[Keys.CUSTOM_BELL_NAME] ?: "",
            quoteOffset = prefs[Keys.QUOTE_OFFSET] ?: 0,
            quoteOffsetDayKey = prefs[Keys.QUOTE_OFFSET_DAY_KEY] ?: 0,
            watchBridgeMode = WatchBridgeMode.fromId(prefs[Keys.WATCH_BRIDGE_MODE]),
            watchCueOnStart = prefs[Keys.WATCH_CUE_ON_START] ?: true,
            watchCueOnInterval = prefs[Keys.WATCH_CUE_ON_INTERVAL] ?: true,
            watchCueOnEnd = prefs[Keys.WATCH_CUE_ON_END] ?: true,
            customPracticeTags = PracticeTags.decode(prefs[Keys.CUSTOM_PRACTICE_TAGS_CSV]),
            favoriteBuiltInQuoteKeys = (prefs[Keys.FAVORITE_BUILTIN_QUOTES_CSV] ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet(),
            pinnedQuoteKey = prefs[Keys.PINNED_QUOTE_KEY]?.takeIf { it.isNotBlank() },
            quoteSourceMode = QuoteSourceMode.fromId(prefs[Keys.QUOTE_SOURCE_MODE]),
        )
    }

    suspend fun getPreferencesOnce(): UserPreferences = preferencesFlow.first()

    suspend fun setActivePresetId(id: Long) {
        context.stillnessDataStore.edit { it[Keys.ACTIVE_PRESET_ID] = id }
    }

    suspend fun setBellVolume(volume: Float) {
        context.stillnessDataStore.edit { it[Keys.BELL_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setGentleBellOnset(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.GENTLE_BELL_ONSET] = enabled }
    }

    suspend fun setUseAlarmAudioStream(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.USE_ALARM_AUDIO_STREAM] = enabled }
    }

    suspend fun setOpenSessionWakeLockCapHours(hours: Int) {
        context.stillnessDataStore.edit { it[Keys.OPEN_SESSION_WAKELOCK_CAP_HOURS] = hours.coerceIn(1, 12) }
    }

    suspend fun setAmbientVolume(volume: Float) {
        context.stillnessDataStore.edit { it[Keys.AMBIENT_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setAmbientFadeOutSec(seconds: Int) {
        context.stillnessDataStore.edit { it[Keys.AMBIENT_FADE_OUT_SEC] = seconds.coerceIn(10, 60) }
    }

    suspend fun setAmbientAutoStopMin(minutes: Int) {
        context.stillnessDataStore.edit { it[Keys.AMBIENT_AUTO_STOP_MIN] = minutes.coerceIn(0, 120) }
    }

    suspend fun setAmbientSpeakerOptimization(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.AMBIENT_SPEAKER_OPTIMIZATION] = enabled }
    }

    suspend fun setAmbientBreathModulation(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.AMBIENT_BREATH_MODULATION] = enabled }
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

    suspend fun setQuietPostSitClose(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.QUIET_POST_SIT_CLOSE] = enabled }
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
            setQuoteTraditions(QuoteTradition.selectableTraditions.toSet())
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
            prefs[Keys.QUOTE_OFFSET] = 0
            prefs[Keys.QUOTE_OFFSET_DAY_KEY] = 0
        }
    }

    suspend fun advanceQuoteOffset(day: CalendarDay = CalendarDay.today()): Int {
        val todayKey = day.toDayKey()
        var nextOffset = 1
        context.stillnessDataStore.edit { prefs ->
            val storedDayKey = prefs[Keys.QUOTE_OFFSET_DAY_KEY] ?: 0
            val storedOffset = prefs[Keys.QUOTE_OFFSET] ?: 0
            nextOffset = if (storedDayKey == todayKey) storedOffset + 1 else 1
            prefs[Keys.QUOTE_OFFSET] = nextOffset
            prefs[Keys.QUOTE_OFFSET_DAY_KEY] = todayKey
        }
        return nextOffset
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
        dailyGoalSeconds: Int,
        reminderEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int,
        reminderSkipIfGoalMet: Boolean,
        highVisibilityMode: Boolean,
        keepScreenAwake: Boolean,
        visualBellCue: Boolean,
    ) {
        val normalized = QuoteTradition.normalizeSelection(quoteTraditions)
        val clampedGoalSec = dailyGoalSeconds.coerceIn(0, 180 * 60)
        context.stillnessDataStore.edit { prefs ->
            prefs[Keys.QUOTE_TRADITIONS_CSV] = QuoteTradition.encodeSelection(normalized)
            prefs[Keys.SHOW_DAILY_QUOTE] = normalized.isNotEmpty()
            prefs[Keys.QUOTE_TRADITION] = when {
                normalized.isEmpty() -> QuoteTradition.NONE.id
                normalized.size == 1 -> normalized.first().id
                else -> QuoteTradition.ALL.id
            }
            prefs[Keys.QUOTE_OFFSET] = 0
            prefs[Keys.QUOTE_OFFSET_DAY_KEY] = 0
            prefs[Keys.DAILY_GOAL_SECONDS] = clampedGoalSec
            prefs[Keys.DAILY_GOAL_MINUTES] = if (clampedGoalSec <= 0) 1 else ((clampedGoalSec + 59) / 60).coerceIn(1, 180)
            prefs[Keys.REMINDER_ENABLED] = reminderEnabled
            prefs[Keys.REMINDER_HOUR] = reminderHour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = reminderMinute.coerceIn(0, 59)
            prefs[Keys.REMINDER_SKIP_IF_GOAL_MET] = reminderSkipIfGoalMet
            prefs[Keys.HIGH_VISIBILITY_MODE] = highVisibilityMode
            prefs[Keys.KEEP_SCREEN_AWAKE] = keepScreenAwake
            prefs[Keys.VISUAL_BELL_CUE] = visualBellCue
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = true
        }
    }

    suspend fun setVibrationFallback(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.VIBRATION_FALLBACK] = enabled }
    }

    suspend fun setSilentMode(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.SILENT_MODE] = enabled }
    }

    suspend fun setHeadphonesOnlyAudio(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.HEADPHONES_ONLY_AUDIO] = enabled }
    }

    suspend fun setFaceDownBlackout(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.FACE_DOWN_BLACKOUT] = enabled }
    }

    suspend fun setWalkingTouchLock(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.WALKING_TOUCH_LOCK] = enabled }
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

    suspend fun setHideStreak(hidden: Boolean) {
        context.stillnessDataStore.edit {
            it[Keys.HIDE_STREAK] = hidden
            it[Keys.CONSISTENCY_DISPLAY_MODE] = if (hidden) {
                ConsistencyDisplayMode.PRESENCE_AND_GRACE.id
            } else {
                ConsistencyDisplayMode.CLASSIC_STREAK.id
            }
        }
    }

    suspend fun setConsistencyDisplayMode(mode: ConsistencyDisplayMode) {
        context.stillnessDataStore.edit {
            it[Keys.CONSISTENCY_DISPLAY_MODE] = mode.id
            it[Keys.HIDE_STREAK] = mode != ConsistencyDisplayMode.CLASSIC_STREAK
        }
    }

    suspend fun setWeeklyGraceDays(days: Int) {
        context.stillnessDataStore.edit { it[Keys.WEEKLY_GRACE_DAYS] = days.coerceIn(0, 2) }
    }

    suspend fun setBreathPacerEnabled(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.BREATH_PACER_ENABLED] = enabled }
    }

    suspend fun setBreathCadenceTenths(cadence: BreathCadence) {
        context.stillnessDataStore.edit {
            val safeIn = cadence.safeInhaleTenths
            val safeTopUp = cadence.safeInhaleTopUpTenths
            val safeHoldIn = cadence.safeHoldInTenths
            val safeEx = cadence.safeExhaleTenths
            val safeHoldOut = cadence.safeHoldOutTenths
            it[Keys.BREATH_INHALE_TENTHS] = safeIn
            it[Keys.BREATH_INHALE_TOP_UP_TENTHS] = safeTopUp
            it[Keys.BREATH_HOLD_IN_TENTHS] = safeHoldIn
            it[Keys.BREATH_EXHALE_TENTHS] = safeEx
            it[Keys.BREATH_HOLD_OUT_TENTHS] = safeHoldOut
            it[Keys.BREATH_INHALE_SEC] = cadence.safeInhaleSec
            it[Keys.BREATH_HOLD_IN_SEC] = cadence.safeHoldInSec
            it[Keys.BREATH_EXHALE_SEC] = cadence.safeExhaleSec
            it[Keys.BREATH_HOLD_OUT_SEC] = cadence.safeHoldOutSec
        }
    }

    suspend fun setBreathCadence(
        inhaleSec: Int,
        exhaleSec: Int,
        holdInSec: Int? = null,
        holdOutSec: Int? = null,
    ) {
        context.stillnessDataStore.edit {
            val safeInSec = inhaleSec.coerceIn(BreathCadence.MIN_ACTIVE_SEC, BreathCadence.MAX_PHASE_SEC)
            val safeExSec = exhaleSec.coerceIn(BreathCadence.MIN_ACTIVE_SEC, BreathCadence.MAX_PHASE_SEC)
            it[Keys.BREATH_INHALE_SEC] = safeInSec
            it[Keys.BREATH_EXHALE_SEC] = safeExSec
            it[Keys.BREATH_INHALE_TENTHS] = safeInSec * 10
            it[Keys.BREATH_EXHALE_TENTHS] = safeExSec * 10
            it[Keys.BREATH_INHALE_TOP_UP_TENTHS] = 0
            if (holdInSec != null) {
                val safeHold = holdInSec.coerceIn(0, BreathCadence.MAX_PHASE_SEC)
                it[Keys.BREATH_HOLD_IN_SEC] = safeHold
                it[Keys.BREATH_HOLD_IN_TENTHS] = safeHold * 10
            }
            if (holdOutSec != null) {
                val safeHoldOut = holdOutSec.coerceIn(0, BreathCadence.MAX_PHASE_SEC)
                it[Keys.BREATH_HOLD_OUT_SEC] = safeHoldOut
                it[Keys.BREATH_HOLD_OUT_TENTHS] = safeHoldOut * 10
            }
        }
    }

    suspend fun setBreathHapticCuesEnabled(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.BREATH_HAPTIC_CUES_ENABLED] = enabled }
    }

    suspend fun setBreathHarmonicToneEnabled(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.BREATH_HARMONIC_TONE_ENABLED] = enabled }
    }

    suspend fun addCustomPracticeTag(rawTag: String): String? {
        val clean = PracticeTags.sanitizeTag(rawTag) ?: return null
        if (PracticeTags.ALL.any { it.equals(clean, ignoreCase = true) }) return clean
        context.stillnessDataStore.edit { prefs ->
            val current = PracticeTags.decode(prefs[Keys.CUSTOM_PRACTICE_TAGS_CSV])
            if (current.none { it.equals(clean, ignoreCase = true) }) {
                val updated = (current + clean).take(PracticeTags.MAX_CUSTOM_TAGS)
                prefs[Keys.CUSTOM_PRACTICE_TAGS_CSV] = PracticeTags.encode(updated)
            }
        }
        return clean
    }

    suspend fun removeCustomPracticeTag(tag: String) {
        context.stillnessDataStore.edit { prefs ->
            val current = PracticeTags.decode(prefs[Keys.CUSTOM_PRACTICE_TAGS_CSV])
            val updated = current.filterNot { it.equals(tag, ignoreCase = true) }
            prefs[Keys.CUSTOM_PRACTICE_TAGS_CSV] = PracticeTags.encode(updated)
        }
    }

    suspend fun toggleFavoriteBuiltInQuote(quoteKey: String): Boolean {
        var nowFavorite = false
        context.stillnessDataStore.edit { prefs ->
            val current = (prefs[Keys.FAVORITE_BUILTIN_QUOTES_CSV] ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableSet()
            nowFavorite = if (quoteKey in current) {
                current.remove(quoteKey)
                false
            } else {
                current.add(quoteKey)
                true
            }
            prefs[Keys.FAVORITE_BUILTIN_QUOTES_CSV] = current.joinToString(",")
        }
        return nowFavorite
    }

    suspend fun setPinnedQuoteKey(quoteKey: String?) {
        context.stillnessDataStore.edit { prefs ->
            val clean = quoteKey?.trim().orEmpty()
            if (clean.isEmpty()) {
                prefs.remove(Keys.PINNED_QUOTE_KEY)
            } else {
                prefs[Keys.PINNED_QUOTE_KEY] = clean
            }
        }
    }

    suspend fun setQuoteSourceMode(mode: QuoteSourceMode) {
        context.stillnessDataStore.edit { prefs ->
            prefs[Keys.QUOTE_SOURCE_MODE] = mode.id
            prefs[Keys.QUOTE_OFFSET] = 0
            prefs[Keys.QUOTE_OFFSET_DAY_KEY] = 0
        }
    }

    suspend fun setVolumeKeyControls(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.VOLUME_KEY_CONTROLS] = enabled }
    }

    suspend fun setHealthConnectEnabled(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.HEALTH_CONNECT_ENABLED] = enabled }
    }

    suspend fun setDailyGoalSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 180 * 60)
        context.stillnessDataStore.edit {
            it[Keys.DAILY_GOAL_SECONDS] = clamped
            it[Keys.DAILY_GOAL_MINUTES] = if (clamped <= 0) 1 else ((clamped + 59) / 60).coerceIn(1, 180)
        }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        val seconds = if (minutes <= 0) 0 else minutes.coerceIn(1, 180) * 60
        setDailyGoalSeconds(seconds)
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        context.stillnessDataStore.edit {
            it[Keys.REMINDER_ENABLED] = enabled
            if (enabled) {
                it[Keys.REMINDER_CONSECUTIVE_DISMISSALS] = 0
                it[Keys.REMINDER_AUTO_PAUSED_BY_BACKOFF] = false
            }
        }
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

    suspend fun setReminderRoutineAnchor(anchor: String) {
        context.stillnessDataStore.edit {
            it[Keys.REMINDER_ROUTINE_ANCHOR] = anchor.trim().take(80)
        }
    }

    suspend fun setReminderSkipIfGoalMet(skipIfGoalMet: Boolean) {
        context.stillnessDataStore.edit { it[Keys.REMINDER_SKIP_IF_GOAL_MET] = skipIfGoalMet }
    }

    /**
     * Records a swipe-dismissal of the daily reminder notification.
     * Returns `true` when reaching 3 consecutive dismissals and auto-pausing the reminder.
     */
    suspend fun recordReminderDismissalAndCheckBackoff(): Boolean {
        var autoPaused = false
        context.stillnessDataStore.edit { prefs ->
            val nextCount = ((prefs[Keys.REMINDER_CONSECUTIVE_DISMISSALS] ?: 0) + 1).coerceAtLeast(1)
            if (nextCount >= 3) {
                prefs[Keys.REMINDER_CONSECUTIVE_DISMISSALS] = 0
                prefs[Keys.REMINDER_ENABLED] = false
                prefs[Keys.REMINDER_AUTO_PAUSED_BY_BACKOFF] = true
                autoPaused = true
            } else {
                prefs[Keys.REMINDER_CONSECUTIVE_DISMISSALS] = nextCount
            }
        }
        return autoPaused
    }

    suspend fun resetReminderDismissalBackoff() {
        context.stillnessDataStore.edit { prefs ->
            if ((prefs[Keys.REMINDER_CONSECUTIVE_DISMISSALS] ?: 0) != 0) {
                prefs[Keys.REMINDER_CONSECUTIVE_DISMISSALS] = 0
            }
        }
    }

    suspend fun setMindfulnessBellEnabled(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.MINDFULNESS_BELL_ENABLED] = enabled }
    }

    suspend fun setMindfulnessBellIntervalMin(intervalMin: Int) {
        context.stillnessDataStore.edit {
            it[Keys.MINDFULNESS_BELL_INTERVAL_MIN] = intervalMin.coerceIn(15, 240)
            it[Keys.MINDFULNESS_BELL_RANDOM_ENABLED] = false
        }
    }

    suspend fun setMindfulnessBellRandomMode(enabled: Boolean, countPerDay: Int? = null) {
        context.stillnessDataStore.edit {
            it[Keys.MINDFULNESS_BELL_RANDOM_ENABLED] = enabled
            if (countPerDay != null) {
                it[Keys.MINDFULNESS_BELL_RANDOM_COUNT] = countPerDay.coerceIn(1, 6)
            }
        }
    }

    suspend fun setMindfulnessBellWindow(startHour: Int, endHour: Int) {
        val safeStart = startHour.coerceIn(0, 22)
        val safeEnd = endHour.coerceIn(safeStart + 1, 23)
        context.stillnessDataStore.edit {
            it[Keys.MINDFULNESS_BELL_START_HOUR] = safeStart
            it[Keys.MINDFULNESS_BELL_END_HOUR] = safeEnd
        }
    }

    suspend fun setMindfulnessBellSound(sound: BellSound) {
        context.stillnessDataStore.edit { it[Keys.MINDFULNESS_BELL_SOUND] = sound.id }
    }

    suspend fun setCustomBellName(name: String) {
        context.stillnessDataStore.edit { it[Keys.CUSTOM_BELL_NAME] = name.trim().take(48) }
    }

    suspend fun setWatchBridgeMode(mode: WatchBridgeMode) {
        context.stillnessDataStore.edit { it[Keys.WATCH_BRIDGE_MODE] = mode.id }
    }

    suspend fun setWatchCueOnStart(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.WATCH_CUE_ON_START] = enabled }
    }

    suspend fun setWatchCueOnInterval(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.WATCH_CUE_ON_INTERVAL] = enabled }
    }

    suspend fun setWatchCueOnEnd(enabled: Boolean) {
        context.stillnessDataStore.edit { it[Keys.WATCH_CUE_ON_END] = enabled }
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
                prefs[Keys.QUOTE_OFFSET] = 0
                prefs[Keys.QUOTE_OFFSET_DAY_KEY] = 0
            }
            when {
                restored.dailyGoalSeconds != null -> {
                    val clamped = restored.dailyGoalSeconds.coerceIn(0, 180 * 60)
                    prefs[Keys.DAILY_GOAL_SECONDS] = clamped
                    prefs[Keys.DAILY_GOAL_MINUTES] =
                        if (clamped <= 0) 1 else ((clamped + 59) / 60).coerceIn(1, 180)
                }
                restored.dailyGoalMinutes != null -> {
                    val clampedMin = restored.dailyGoalMinutes.coerceIn(1, 180)
                    prefs[Keys.DAILY_GOAL_MINUTES] = clampedMin
                    prefs[Keys.DAILY_GOAL_SECONDS] = if (clampedMin <= 1) 0 else clampedMin * 60
                }
            }
            restored.bellVolume?.let { prefs[Keys.BELL_VOLUME] = it.coerceIn(0f, 1f) }
            restored.gentleBellOnset?.let { prefs[Keys.GENTLE_BELL_ONSET] = it }
            restored.useAlarmAudioStream?.let { prefs[Keys.USE_ALARM_AUDIO_STREAM] = it }
            restored.ambientVolume?.let { prefs[Keys.AMBIENT_VOLUME] = it.coerceIn(0f, 1f) }
            restored.ambientFadeOutSec?.let { prefs[Keys.AMBIENT_FADE_OUT_SEC] = it.coerceIn(10, 60) }
            restored.ambientAutoStopMin?.let { prefs[Keys.AMBIENT_AUTO_STOP_MIN] = it.coerceIn(0, 120) }
            restored.ambientSpeakerOptimization?.let { prefs[Keys.AMBIENT_SPEAKER_OPTIMIZATION] = it }
            restored.ambientBreathModulation?.let { prefs[Keys.AMBIENT_BREATH_MODULATION] = it }
            restored.autoDndEnabled?.let { prefs[Keys.AUTO_DND_ENABLED] = it }
            restored.pauseOnInterruption?.let { prefs[Keys.PAUSE_ON_INTERRUPTION] = it }
            restored.overtimeEnabled?.let { prefs[Keys.OVERTIME_ENABLED] = it }
            restored.quietPostSitClose?.let { prefs[Keys.QUIET_POST_SIT_CLOSE] = it }
            restored.openSessionWakeLockCapHours?.let {
                prefs[Keys.OPEN_SESSION_WAKELOCK_CAP_HOURS] = it.coerceIn(1, 12)
            }
            restored.keepScreenAwake?.let { prefs[Keys.KEEP_SCREEN_AWAKE] = it }
            restored.aodTimerEnabled?.let { prefs[Keys.AOD_TIMER_ENABLED] = it }
            restored.vibrationFallback?.let { prefs[Keys.VIBRATION_FALLBACK] = it }
            restored.silentMode?.let { prefs[Keys.SILENT_MODE] = it }
            restored.headphonesOnlyAudio?.let { prefs[Keys.HEADPHONES_ONLY_AUDIO] = it }
            restored.faceDownBlackout?.let { prefs[Keys.FACE_DOWN_BLACKOUT] = it }
            restored.walkingTouchLock?.let { prefs[Keys.WALKING_TOUCH_LOCK] = it }
            restored.pureBlackBackground?.let { prefs[Keys.PURE_BLACK_BACKGROUND] = it }
            restored.highVisibilityMode?.let { prefs[Keys.HIGH_VISIBILITY_MODE] = it }
            restored.visualBellCue?.let { prefs[Keys.VISUAL_BELL_CUE] = it }
            restored.consistencyDisplayModeId?.let { modeId ->
                val resolved = ConsistencyDisplayMode.fromId(modeId)
                prefs[Keys.CONSISTENCY_DISPLAY_MODE] = resolved.id
                prefs[Keys.HIDE_STREAK] = resolved != ConsistencyDisplayMode.CLASSIC_STREAK
            } ?: restored.hideStreak?.let { hidden ->
                prefs[Keys.HIDE_STREAK] = hidden
                prefs[Keys.CONSISTENCY_DISPLAY_MODE] = if (hidden) {
                    ConsistencyDisplayMode.PRESENCE_AND_GRACE.id
                } else {
                    ConsistencyDisplayMode.CLASSIC_STREAK.id
                }
            }
            restored.weeklyGraceDays?.let { prefs[Keys.WEEKLY_GRACE_DAYS] = it.coerceIn(0, 2) }
            restored.breathPacerEnabled?.let { prefs[Keys.BREATH_PACER_ENABLED] = it }
            restored.breathInhaleTenths?.let {
                prefs[Keys.BREATH_INHALE_TENTHS] = it.coerceIn(BreathCadence.MIN_ACTIVE_TENTHS, BreathCadence.MAX_PHASE_TENTHS)
            } ?: restored.breathInhaleSec?.let {
                val safe = it.coerceIn(BreathCadence.MIN_ACTIVE_SEC, BreathCadence.MAX_PHASE_SEC)
                prefs[Keys.BREATH_INHALE_SEC] = safe
                prefs[Keys.BREATH_INHALE_TENTHS] = safe * 10
            }
            restored.breathInhaleTopUpTenths?.let {
                prefs[Keys.BREATH_INHALE_TOP_UP_TENTHS] = it.coerceIn(0, BreathCadence.MAX_TOP_UP_TENTHS)
            }
            restored.breathHoldInTenths?.let {
                prefs[Keys.BREATH_HOLD_IN_TENTHS] = it.coerceIn(0, BreathCadence.MAX_PHASE_TENTHS)
            } ?: restored.breathHoldInSec?.let {
                val safe = it.coerceIn(0, BreathCadence.MAX_PHASE_SEC)
                prefs[Keys.BREATH_HOLD_IN_SEC] = safe
                prefs[Keys.BREATH_HOLD_IN_TENTHS] = safe * 10
            }
            restored.breathExhaleTenths?.let {
                prefs[Keys.BREATH_EXHALE_TENTHS] = it.coerceIn(BreathCadence.MIN_ACTIVE_TENTHS, BreathCadence.MAX_PHASE_TENTHS)
            } ?: restored.breathExhaleSec?.let {
                val safe = it.coerceIn(BreathCadence.MIN_ACTIVE_SEC, BreathCadence.MAX_PHASE_SEC)
                prefs[Keys.BREATH_EXHALE_SEC] = safe
                prefs[Keys.BREATH_EXHALE_TENTHS] = safe * 10
            }
            restored.breathHoldOutTenths?.let {
                prefs[Keys.BREATH_HOLD_OUT_TENTHS] = it.coerceIn(0, BreathCadence.MAX_PHASE_TENTHS)
            } ?: restored.breathHoldOutSec?.let {
                val safe = it.coerceIn(0, BreathCadence.MAX_PHASE_SEC)
                prefs[Keys.BREATH_HOLD_OUT_SEC] = safe
                prefs[Keys.BREATH_HOLD_OUT_TENTHS] = safe * 10
            }
            restored.breathHapticCuesEnabled?.let { prefs[Keys.BREATH_HAPTIC_CUES_ENABLED] = it }
            restored.breathHarmonicToneEnabled?.let { prefs[Keys.BREATH_HARMONIC_TONE_ENABLED] = it }
            restored.volumeKeyControls?.let { prefs[Keys.VOLUME_KEY_CONTROLS] = it }
            restored.healthConnectEnabled?.let { prefs[Keys.HEALTH_CONNECT_ENABLED] = it }
            restored.reminderEnabled?.let { prefs[Keys.REMINDER_ENABLED] = it }
            restored.reminderHour?.let { prefs[Keys.REMINDER_HOUR] = it.coerceIn(0, 23) }
            restored.reminderMinute?.let { prefs[Keys.REMINDER_MINUTE] = it.coerceIn(0, 59) }
            restored.reminderMessage?.let { prefs[Keys.REMINDER_MESSAGE] = it }
            restored.reminderRoutineAnchor?.let { prefs[Keys.REMINDER_ROUTINE_ANCHOR] = it.trim().take(80) }
            restored.reminderSkipIfGoalMet?.let { prefs[Keys.REMINDER_SKIP_IF_GOAL_MET] = it }
            restored.mindfulnessBellEnabled?.let { prefs[Keys.MINDFULNESS_BELL_ENABLED] = it }
            restored.mindfulnessBellIntervalMin?.let {
                prefs[Keys.MINDFULNESS_BELL_INTERVAL_MIN] = it.coerceIn(15, 240)
            }
            restored.mindfulnessBellRandomEnabled?.let {
                prefs[Keys.MINDFULNESS_BELL_RANDOM_ENABLED] = it
            }
            restored.mindfulnessBellRandomCountPerDay?.let {
                prefs[Keys.MINDFULNESS_BELL_RANDOM_COUNT] = it.coerceIn(1, 6)
            }
            val startH = restored.mindfulnessBellStartHour?.coerceIn(0, 22)
            val endH = restored.mindfulnessBellEndHour?.coerceIn(1, 23)
            if (startH != null) prefs[Keys.MINDFULNESS_BELL_START_HOUR] = startH
            if (endH != null) {
                val effectiveStart = startH ?: prefs[Keys.MINDFULNESS_BELL_START_HOUR] ?: 9
                prefs[Keys.MINDFULNESS_BELL_END_HOUR] = endH.coerceIn(effectiveStart + 1, 23)
            }
            restored.mindfulnessBellSoundId?.let {
                prefs[Keys.MINDFULNESS_BELL_SOUND] = BellSound.fromId(it).id
            }
            restored.watchBridgeModeId?.let { prefs[Keys.WATCH_BRIDGE_MODE] = WatchBridgeMode.fromId(it).id }
            restored.watchCueOnStart?.let { prefs[Keys.WATCH_CUE_ON_START] = it }
            restored.watchCueOnInterval?.let { prefs[Keys.WATCH_CUE_ON_INTERVAL] = it }
            restored.watchCueOnEnd?.let { prefs[Keys.WATCH_CUE_ON_END] = it }
            restored.customPracticeTagsCsv?.let { csv ->
                prefs[Keys.CUSTOM_PRACTICE_TAGS_CSV] = PracticeTags.encode(
                    PracticeTags.decode(csv).take(PracticeTags.MAX_CUSTOM_TAGS)
                )
            }
            restored.favoriteBuiltInQuoteKeysCsv?.let { csv ->
                prefs[Keys.FAVORITE_BUILTIN_QUOTES_CSV] = csv
            }
            restored.pinnedQuoteKey?.let { key ->
                if (key.isBlank()) prefs.remove(Keys.PINNED_QUOTE_KEY) else prefs[Keys.PINNED_QUOTE_KEY] = key
            }
            restored.quoteSourceModeId?.let { modeId ->
                prefs[Keys.QUOTE_SOURCE_MODE] = QuoteSourceMode.fromId(modeId).id
            }
        }
    }
}
