package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.StillnessApplication
import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.preferences.UserPreferences
import com.example.data.stats.CalendarDay
import com.example.data.stats.MeditationStats
import com.example.data.stats.StreakCalculator
import com.example.service.MeditationTimerService
import com.example.service.StillnessTileService
import com.example.service.TimerPhase
import com.example.service.TimerSnapshot
import com.example.service.TimerStateHolder
import com.example.widget.StillnessWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StillnessUiState(
    val presets: List<MeditationPreset> = emptyList(),
    val activePreset: MeditationPreset = MeditationPreset(
        id = 1L,
        name = "Morning Sit",
        durationSec = 20 * 60,
    ),
    val sessions: List<MeditationSession> = emptyList(),
    val stats: MeditationStats = MeditationStats(),
    val preferences: UserPreferences = UserPreferences(),
    val timer: TimerSnapshot = TimerSnapshot(),
    val hasDndPermission: Boolean = false,
    val statusMessage: String? = null,
    val canUndoDelete: Boolean = false,
)

class StillnessViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as StillnessApplication
    private val repository = app.repository
    private val prefsRepo = app.preferencesRepository
    private val audioEngine = app.audioEngine
    private val dndManager = app.dndManager
    private val reminderScheduler = app.reminderScheduler
    private val backupManager = app.backupManager

    private val dndPermissionState = MutableStateFlow(dndManager.hasDndPermission())
    private val statusMessage = MutableStateFlow<String?>(null)
    private val lastDeletedSession = MutableStateFlow<MeditationSession?>(null)

    private val coreDataFlow = combine(
        repository.allPresets,
        repository.allSessions,
        prefsRepo.preferencesFlow,
    ) { presets, sessions, prefs ->
        Triple(presets, sessions, prefs)
    }

    private val statusFlow = combine(
        dndPermissionState,
        statusMessage,
        lastDeletedSession,
    ) { hasDnd, message, deleted ->
        Triple(hasDnd, message, deleted != null)
    }

    val uiState: StateFlow<StillnessUiState> = combine(
        coreDataFlow,
        TimerStateHolder.state,
        statusFlow,
    ) { (presets, sessions, prefs), timer, (hasDnd, message, canUndo) ->
        val activePreset = presets.firstOrNull { it.id == prefs.activePresetId }
            ?: presets.firstOrNull()
            ?: MeditationPreset(id = 1L, name = "Morning Sit", durationSec = 20 * 60)

        if (presets.isNotEmpty() && timer.phase == com.example.service.TimerPhase.IDLE) {
            if (timer.presetId != activePreset.id ||
                timer.totalDurationSec != activePreset.durationSec ||
                timer.warmupTotalSec != activePreset.warmupSec ||
                timer.presetName != activePreset.name ||
                timer.intervalMilestonesSec != TimerStateHolder.computeIntervalMilestones(
                    activePreset.durationSec,
                    activePreset.intervalModeEnum,
                    activePreset.intervalSec,
                )
            ) {
                TimerStateHolder.syncIdlePreset(activePreset)
            }
        }

        StillnessUiState(
            presets = presets,
            activePreset = activePreset,
            sessions = sessions,
            stats = StreakCalculator.compute(sessions),
            preferences = prefs,
            timer = timer,
            hasDndPermission = hasDnd,
            statusMessage = message,
            canUndoDelete = canUndo,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StillnessUiState(hasDndPermission = dndManager.hasDndPermission()),
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultPresets()
        }
    }

    fun refreshDndPermission() {
        dndPermissionState.value = dndManager.hasDndPermission()
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    // --- Timer Controls ---

    fun startTimer() {
        audioEngine.stopPreviewAmbient()
        val preset = uiState.value.activePreset
        MeditationTimerService.start(app, preset.id, preset.durationSec)
    }

    fun pauseTimer() {
        MeditationTimerService.pause(app)
    }

    fun resumeTimer() {
        MeditationTimerService.resume(app)
    }

    fun stopTimerEarly(logElapsed: Boolean) {
        MeditationTimerService.stop(app, logElapsed)
    }

    fun finishOvertime() {
        MeditationTimerService.finishOvertime(app)
    }

    fun strikeManualBell() {
        MeditationTimerService.strikeBell(app)
    }

    fun quickStartFromTile() {
        if (TimerStateHolder.state.value.phase != TimerPhase.IDLE) return
        viewModelScope.launch {
            repository.ensureDefaultPresets()
            val prefs = prefsRepo.getPreferencesOnce()
            val preset = repository.getPresetById(prefs.activePresetId)
                ?: repository.getAllPresetsOnce().firstOrNull()
                ?: return@launch
            audioEngine.stopPreviewAmbient()
            MeditationTimerService.start(app, preset.id, preset.durationSec)
        }
    }

    fun dismissCompletion(optionalNote: String) {
        val completedId = uiState.value.timer.completedSessionId
        val activePreset = uiState.value.activePreset
        val trimmedNote = optionalNote.trim()
        if (completedId != null && trimmedNote.isNotEmpty()) {
            viewModelScope.launch {
                repository.updateSessionNotesById(completedId, trimmedNote)
            }
        }
        TimerStateHolder.dismissCompletion(activePreset)
    }

    // --- Presets & Quick Duration ---

    fun selectPreset(presetId: Long) {
        viewModelScope.launch {
            prefsRepo.setActivePresetId(presetId)
            val preset = repository.getPresetById(presetId)
            if (preset != null) {
                TimerStateHolder.syncIdlePreset(preset)
            }
            StillnessTileService.requestRefresh(app)
        }
    }

    fun updateActiveDuration(durationSec: Int) {
        val clamped = if (durationSec <= 0) 0 else durationSec.coerceIn(60, 180 * 60)
        val current = uiState.value.activePreset
        viewModelScope.launch {
            val updated = current.copy(durationSec = clamped)
            repository.savePreset(updated)
            TimerStateHolder.syncIdlePreset(updated)
        }
    }

    fun updatePreset(preset: MeditationPreset) {
        viewModelScope.launch {
            repository.savePreset(preset)
            if (preset.id == uiState.value.activePreset.id) {
                TimerStateHolder.syncIdlePreset(preset)
            }
        }
    }

    fun renamePreset(preset: MeditationPreset, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val updated = preset.copy(name = cleanName)
            repository.savePreset(updated)
            if (preset.id == uiState.value.activePreset.id) {
                TimerStateHolder.syncIdlePreset(updated)
                StillnessTileService.requestRefresh(app)
            }
            statusMessage.value = "Renamed to \"$cleanName\""
        }
    }

    fun createPreset(name: String, basedOn: MeditationPreset) {
        val cleanName = name.trim().ifBlank { "Custom Sit" }
        viewModelScope.launch {
            val newId = repository.savePreset(basedOn.copy(id = 0L, name = cleanName))
            prefsRepo.setActivePresetId(newId)
            statusMessage.value = "Preset \"$cleanName\" created"
        }
    }

    fun deletePreset(presetId: Long) {
        val presets = uiState.value.presets
        if (presets.size <= 1) {
            statusMessage.value = "At least one preset must remain"
            return
        }
        viewModelScope.launch {
            repository.deletePreset(presetId)
            val fallback = presets.firstOrNull { it.id != presetId }
            if (fallback != null && uiState.value.activePreset.id == presetId) {
                prefsRepo.setActivePresetId(fallback.id)
                TimerStateHolder.syncIdlePreset(fallback)
            }
            statusMessage.value = "Preset removed"
        }
    }

    fun toggleActivePresetDnd() {
        val state = uiState.value
        val current = state.activePreset
        val next = !current.effectiveAutoDnd(state.preferences.autoDndEnabled)
        updatePreset(current.copy(autoDnd = next))
    }

    fun toggleActivePresetOvertime() {
        val state = uiState.value
        val current = state.activePreset
        val next = !current.effectiveOvertime(state.preferences.overtimeEnabled)
        updatePreset(current.copy(overtimeEnabled = next))
    }

    fun toggleActivePresetKeepAwake() {
        val state = uiState.value
        val current = state.activePreset
        val next = !current.effectiveKeepScreenAwake(state.preferences.keepScreenAwake)
        updatePreset(current.copy(keepScreenAwake = next))
    }

    fun resetPresetBehaviorOverrides(preset: MeditationPreset) {
        updatePreset(
            preset.copy(
                autoDnd = null,
                overtimeEnabled = null,
                keepScreenAwake = null,
            )
        )
    }

    // --- Audio Preview & Preferences ---

    fun previewBell(sound: BellSound) {
        audioEngine.previewBell(sound, uiState.value.preferences.vibrationFallback)
    }

    fun previewBellStrikes(sound: BellSound, strikes: Int, strikeIntervalSec: Int) {
        audioEngine.previewBellStrikes(
            sound = sound,
            strikes = strikes,
            strikeIntervalSec = strikeIntervalSec,
            vibrate = uiState.value.preferences.vibrationFallback,
        )
    }

    fun stopBellPreview() {
        audioEngine.fadeOutBells()
    }

    fun previewAmbient(sound: AmbientSound) {
        audioEngine.setAmbientVolume(uiState.value.preferences.ambientVolume)
        audioEngine.previewAmbient(sound)
    }

    fun stopPreviewAmbient() {
        audioEngine.stopPreviewAmbient()
    }

    fun setBellVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        audioEngine.setBellVolume(clamped)
        viewModelScope.launch {
            prefsRepo.setBellVolume(clamped)
        }
    }

    fun setAmbientVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        audioEngine.setAmbientVolume(clamped)
        viewModelScope.launch {
            prefsRepo.setAmbientVolume(clamped)
        }
    }

    fun setAutoDnd(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoDndEnabled(enabled)
        }
    }

    fun setPauseOnInterruption(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setPauseOnInterruption(enabled)
        }
    }

    fun setOvertimeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setOvertimeEnabled(enabled)
        }
    }

    fun setKeepScreenAwake(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setKeepScreenAwake(enabled)
        }
    }

    fun setAodTimerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAodTimerEnabled(enabled)
            if (TimerStateHolder.state.value.isActiveSession) {
                MeditationTimerService.refreshNotification(app)
            }
        }
    }

    fun setShowDailyQuote(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setShowDailyQuote(enabled)
        }
    }

    fun setVibrationFallback(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setVibrationFallback(enabled)
        }
    }

    fun setPureBlackBackground(pureBlack: Boolean) {
        viewModelScope.launch {
            prefsRepo.setPureBlackBackground(pureBlack)
        }
    }

    fun setDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            prefsRepo.setDailyGoalMinutes(minutes)
            StillnessWidgetUpdater.updateAllBlocking(app)
        }
    }

    // --- Daily Reminder ---

    fun setReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setReminderEnabled(enabled)
            val prefs = prefsRepo.getPreferencesOnce()
            if (enabled) {
                reminderScheduler.scheduleDaily(prefs.reminderHour, prefs.reminderMinute)
            } else {
                reminderScheduler.cancel()
            }
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            prefsRepo.setReminderTime(hour, minute)
            val prefs = prefsRepo.getPreferencesOnce()
            if (prefs.reminderEnabled) {
                reminderScheduler.scheduleDaily(hour, minute)
            }
        }
    }

    fun setReminderMessage(message: String) {
        viewModelScope.launch {
            prefsRepo.setReminderMessage(message)
        }
    }

    // --- History & Manual Logging ---

    fun logManualSession(
        day: CalendarDay,
        durationMinutes: Int,
        presetName: String,
        notes: String,
    ) {
        val safeMinutes = durationMinutes.coerceIn(1, 360)
        val cal = day.toCalendar().apply {
            val now = java.util.Calendar.getInstance()
            if (day == CalendarDay.today()) {
                set(java.util.Calendar.HOUR_OF_DAY, now.get(java.util.Calendar.HOUR_OF_DAY))
                set(java.util.Calendar.MINUTE, now.get(java.util.Calendar.MINUTE))
            } else {
                set(java.util.Calendar.HOUR_OF_DAY, 8)
                set(java.util.Calendar.MINUTE, 0)
            }
        }
        viewModelScope.launch {
            repository.logSession(
                MeditationSession(
                    startTimestamp = cal.timeInMillis,
                    durationSeconds = safeMinutes * 60,
                    presetName = presetName.trim().ifBlank { "Offline Practice" },
                    notes = notes.trim(),
                )
            )
            StillnessWidgetUpdater.updateAllAsync(app)
            statusMessage.value = "Logged ${safeMinutes}m session"
        }
    }

    fun updateSession(
        session: MeditationSession,
        durationMinutes: Int,
        presetName: String,
        notes: String,
    ) {
        val safeSec = durationMinutes.coerceIn(1, 360) * 60
        val cleanLabel = presetName.trim().ifBlank { session.presetName }
        viewModelScope.launch {
            repository.updateSession(
                session.copy(
                    durationSeconds = safeSec,
                    presetName = cleanLabel,
                    notes = notes.trim(),
                )
            )
            StillnessWidgetUpdater.updateAllAsync(app)
            statusMessage.value = "Session updated"
        }
    }

    fun deleteSession(sessionId: Long) {
        val deleted = uiState.value.sessions.firstOrNull { it.id == sessionId }
        lastDeletedSession.value = deleted
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            StillnessWidgetUpdater.updateAllAsync(app)
            statusMessage.value = "Session deleted"
        }
    }

    fun undoDeleteSession() {
        val toRestore = lastDeletedSession.value ?: return
        lastDeletedSession.value = null
        viewModelScope.launch {
            repository.logSession(toRestore.copy(id = 0L))
            StillnessWidgetUpdater.updateAllAsync(app)
            statusMessage.value = "Session restored"
        }
    }

    // --- Backup & Export ---

    fun exportJson(uri: Uri) {
        viewModelScope.launch {
            val sessions = repository.getAllSessionsOnce()
            val presets = repository.getAllPresetsOnce()
            val result = backupManager.exportJson(uri, sessions, presets)
            statusMessage.value = result.fold(
                onSuccess = { count -> "Exported $count sessions and ${presets.size} profiles to JSON" },
                onFailure = { "Export failed: ${it.localizedMessage ?: "Unknown error"}" },
            )
        }
    }

    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            val sessions = repository.getAllSessionsOnce()
            val result = backupManager.exportCsv(uri, sessions)
            statusMessage.value = result.fold(
                onSuccess = { count -> "Exported $count sessions to CSV" },
                onFailure = { "Export failed: ${it.localizedMessage ?: "Unknown error"}" },
            )
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val existingSessions = repository.getAllSessionsOnce()
            val existingPresets = repository.getAllPresetsOnce()
            val result = backupManager.parseImportFile(uri, existingSessions, existingPresets)
            statusMessage.value = result.fold(
                onSuccess = { parsed ->
                    if (parsed.sessionsToInsert.isNotEmpty()) {
                        repository.insertSessions(parsed.sessionsToInsert)
                        StillnessWidgetUpdater.updateAllAsync(app)
                    }
                    if (parsed.presetsToInsert.isNotEmpty()) {
                        parsed.presetsToInsert.forEach { preset ->
                            repository.savePreset(preset)
                        }
                    }
                    val s = parsed.summary
                    val parts = buildList {
                        if (s.importedSessions > 0) add("${s.importedSessions} sessions")
                        if (s.importedPresets > 0) add("${s.importedPresets} profiles")
                    }
                    when {
                        parts.isNotEmpty() && s.skippedDuplicates > 0 ->
                            "Imported ${parts.joinToString(" and ")} (${s.skippedDuplicates} duplicates skipped)"
                        parts.isNotEmpty() ->
                            "Imported ${parts.joinToString(" and ")}"
                        s.skippedDuplicates > 0 ->
                            "All ${s.skippedDuplicates} sessions already exist"
                        else -> "No new sessions or profiles found in file"
                    }
                },
                onFailure = { "Import failed: ${it.localizedMessage ?: "Invalid file format"}" },
            )
        }
    }
}
