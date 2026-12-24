package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.StillnessApplication
import com.example.audio.AudioOutputRoute
import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.PracticeTags
import com.example.data.model.WatchBridgeMode
import com.example.data.preferences.UserPreferences
import com.example.data.quotes.QuoteTradition
import com.example.data.stats.CalendarDay
import com.example.data.stats.MeditationStats
import com.example.data.stats.StreakCalculator
import com.example.health.HealthConnectStatus
import com.example.service.MeditationTimerService
import com.example.service.StillnessTileService
import com.example.service.TimerPhase
import com.example.service.TimerSnapshot
import com.example.service.TimerStateHolder
import com.example.service.WatchCueEvent
import com.example.service.WatchNotificationHelper
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandParser
import com.example.voice.VoiceDestination
import com.example.voice.VoiceShortcutPublisher
import com.example.widget.StillnessWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

data class StillnessUiState(
    val presets: List<MeditationPreset> = emptyList(),
    val activePreset: MeditationPreset = MeditationPreset(
        id = 1L,
        name = "Morning Practice",
        durationSec = 20 * 60,
    ),
    val sessions: List<MeditationSession> = emptyList(),
    val stats: MeditationStats = MeditationStats(),
    val preferences: UserPreferences = UserPreferences(),
    val timer: TimerSnapshot = TimerSnapshot(),
    val today: CalendarDay = CalendarDay.today(),
    val dailyGoalMet: Boolean = false,
    val hasDndPermission: Boolean = false,
    val healthConnectStatus: HealthConnectStatus = HealthConnectStatus(),
    val isPreferencesLoaded: Boolean = false,
    val statusMessage: String? = null,
    val canUndoDelete: Boolean = false,
    val watchTestCountdownSec: Int? = null,
    val previewingAmbient: AmbientSound? = null,
    val audioOutputRoute: AudioOutputRoute = AudioOutputRoute.PHONE_SPEAKER,
)

class StillnessViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as StillnessApplication
    private val repository = app.repository
    private val prefsRepo = app.preferencesRepository
    private val audioEngine = app.audioEngine
    private val dndManager = app.dndManager
    private val reminderScheduler = app.reminderScheduler
    private val mindfulnessBellScheduler = app.mindfulnessBellScheduler
    private val backupManager = app.backupManager
    private val healthConnectManager = app.healthConnectManager

    private val dndPermissionState = MutableStateFlow(dndManager.hasDndPermission())
    private val healthConnectStatusState = MutableStateFlow(HealthConnectStatus())
    private val currentDayState = MutableStateFlow(CalendarDay.today())
    private val statusMessage = MutableStateFlow<String?>(null)
    private val lastDeletedSession = MutableStateFlow<MeditationSession?>(null)
    private val watchTestCountdownState = MutableStateFlow<Int?>(null)
    private var delayedWatchTestJob: Job? = null

    private data class DerivedCoreData(
        val presets: List<MeditationPreset>,
        val activePreset: MeditationPreset,
        val sessions: List<MeditationSession>,
        val preferences: UserPreferences,
        val stats: MeditationStats,
        val today: CalendarDay,
        val dailyGoalMet: Boolean,
    )

    private val derivedCoreFlow = combine(
        repository.allPresets,
        repository.allSessions,
        prefsRepo.preferencesFlow,
        currentDayState,
    ) { presets, sessions, prefs, today ->
        val activePreset = presets.firstOrNull { it.id == prefs.activePresetId }
            ?: presets.firstOrNull()
            ?: MeditationPreset(id = 1L, name = "Morning Practice", durationSec = 20 * 60)
        val stats = StreakCalculator.compute(
            sessions = sessions,
            today = today,
            dailyGoalSeconds = prefs.dailyGoalSeconds,
        )
        DerivedCoreData(
            presets = presets,
            activePreset = activePreset,
            sessions = sessions,
            preferences = prefs,
            stats = stats,
            today = today,
            dailyGoalMet = stats.hasMetDailyGoalToday,
        )
    }

    private val statusFlow = combine(
        dndPermissionState,
        healthConnectStatusState,
        statusMessage,
        lastDeletedSession,
        watchTestCountdownState,
    ) { hasDnd, hcStatus, message, deleted, watchCountdown ->
        StatusTuple(
            hasDnd = hasDnd,
            healthConnectStatus = hcStatus,
            message = message,
            canUndo = deleted != null,
            watchTestCountdownSec = watchCountdown,
        )
    }

    private data class StatusTuple(
        val hasDnd: Boolean,
        val healthConnectStatus: HealthConnectStatus,
        val message: String?,
        val canUndo: Boolean,
        val watchTestCountdownSec: Int?,
    )

    val uiState: StateFlow<StillnessUiState> = combine(
        derivedCoreFlow,
        TimerStateHolder.state,
        statusFlow,
        audioEngine.previewingAmbient,
        audioEngine.outputRoute,
    ) { core, timer, status, previewAmbient, outputRoute ->
        StillnessUiState(
            presets = core.presets,
            activePreset = core.activePreset,
            sessions = core.sessions,
            stats = core.stats,
            preferences = core.preferences,
            timer = timer,
            today = core.today,
            dailyGoalMet = core.dailyGoalMet,
            hasDndPermission = status.hasDnd,
            healthConnectStatus = status.healthConnectStatus,
            isPreferencesLoaded = true,
            statusMessage = status.message,
            canUndoDelete = status.canUndo,
            watchTestCountdownSec = status.watchTestCountdownSec,
            previewingAmbient = previewAmbient,
            audioOutputRoute = outputRoute,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StillnessUiState(hasDndPermission = dndManager.hasDndPermission()),
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultPresets()
            refreshHealthConnectStatusInternal()
        }
        viewModelScope.launch {
            var lastSyncedShortcutSig: String? = null
            val timerPhaseFlow = TimerStateHolder.state
                .map { it.phase }
                .distinctUntilChanged()
            combine(derivedCoreFlow, timerPhaseFlow) { core, phase ->
                core to phase
            }.collect { (core, phase) ->
                if (core.presets.isNotEmpty()) {
                    val shortcutSig = core.presets.take(6).joinToString("|") { "${it.id}:${it.name.trim()}" }
                    if (shortcutSig != lastSyncedShortcutSig) {
                        lastSyncedShortcutSig = shortcutSig
                        val snapshot = core.presets
                        viewModelScope.launch(Dispatchers.IO) {
                            VoiceShortcutPublisher.syncProfileShortcuts(app, snapshot)
                        }
                    }
                }
                if (core.presets.isNotEmpty() && phase == TimerPhase.IDLE) {
                    val activePreset = core.activePreset
                    val timer = TimerStateHolder.state.value
                    val effectiveDuration = activePreset.effectiveDurationSec
                    val expectedMilestones = TimerStateHolder.computeIntervalMilestones(
                        durationSec = effectiveDuration,
                        mode = activePreset.intervalModeEnum,
                        intervalSec = activePreset.intervalSec,
                        stages = activePreset.stages,
                        random = Random(activePreset.id * 31L + effectiveDuration),
                    )
                    if (timer.presetId != activePreset.id ||
                        timer.totalDurationSec != effectiveDuration ||
                        timer.warmupTotalSec != activePreset.warmupSec ||
                        timer.presetName != activePreset.name ||
                        timer.stages != activePreset.stages ||
                        timer.intervalMilestonesSec != expectedMilestones
                    ) {
                        TimerStateHolder.syncIdlePreset(activePreset)
                    }
                }
            }
        }
    }

    fun refreshDndPermission() {
        dndPermissionState.value = dndManager.hasDndPermission()
    }

    fun refreshHealthConnectStatus() {
        viewModelScope.launch {
            refreshHealthConnectStatusInternal()
        }
    }

    private suspend fun refreshHealthConnectStatusInternal() {
        healthConnectStatusState.value = healthConnectManager.getStatus()
    }

    fun refreshCurrentDay() {
        val now = CalendarDay.today()
        if (currentDayState.value != now) {
            currentDayState.value = now
            StillnessWidgetUpdater.updateAllAsync(app)
        }
    }

    fun ensureReminderScheduledIfEnabled() {
        viewModelScope.launch {
            val prefs = prefsRepo.getPreferencesOnce()
            if (prefs.reminderEnabled) {
                reminderScheduler.ensureScheduledIfMissing(prefs.reminderHour, prefs.reminderMinute)
            }
            if (prefs.mindfulnessBellEnabled) {
                mindfulnessBellScheduler.ensureScheduledIfMissing(
                    intervalMin = prefs.mindfulnessBellIntervalMin,
                    startHour = prefs.mindfulnessBellStartHour,
                    endHour = prefs.mindfulnessBellEndHour,
                )
            }
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    // --- Timer Controls ---

    fun startTimer() {
        audioEngine.stopPreviewAmbient()
        val preset = uiState.value.activePreset
        MeditationTimerService.start(app, preset.id, preset.effectiveDurationSec)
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
            MeditationTimerService.start(app, preset.id, preset.effectiveDurationSec)
        }
    }

    /**
     * Executes a structured [VoiceCommand] parsed from Google Gemini / Google Assistant App Actions,
     * dynamic profile shortcuts, or `quiesce://` deep links.
     */
    fun handleVoiceCommand(
        command: VoiceCommand,
        onNavigate: (VoiceDestination) -> Unit,
    ) {
        when (command) {
            is VoiceCommand.StartSession -> {
                if (TimerStateHolder.state.value.isActiveSession) {
                    statusMessage.value = "A meditation session is already active"
                    onNavigate(VoiceDestination.TIMER)
                    return
                }
                viewModelScope.launch {
                    repository.ensureDefaultPresets()
                    val allPresets = repository.getAllPresetsOnce()
                    if (allPresets.isEmpty()) return@launch
                    val prefs = prefsRepo.getPreferencesOnce()
                    val activePreset = allPresets.firstOrNull { it.id == prefs.activePresetId }
                        ?: allPresets.first()

                    val targetPreset = resolveVoiceTargetPreset(
                        command = command,
                        allPresets = allPresets,
                        activePreset = activePreset,
                    )

                    val explicitProfileRequested = command.presetId != null ||
                        command.openSession ||
                        command.presetQuery != null
                    if (explicitProfileRequested && targetPreset.id != prefs.activePresetId) {
                        prefsRepo.setActivePresetId(targetPreset.id)
                        StillnessTileService.requestRefresh(app)
                    }
                    audioEngine.stopPreviewAmbient()

                    when {
                        command.openSession -> {
                            MeditationTimerService.start(
                                context = app,
                                presetId = targetPreset.id,
                                durationOverrideSec = 0,
                                forceDurationOverride = true,
                            )
                        }
                        command.durationSec != null -> {
                            MeditationTimerService.start(
                                context = app,
                                presetId = targetPreset.id,
                                durationOverrideSec = command.durationSec,
                                forceDurationOverride = true,
                            )
                        }
                        else -> {
                            MeditationTimerService.start(
                                context = app,
                                presetId = targetPreset.id,
                                durationOverrideSec = targetPreset.effectiveDurationSec,
                                forceDurationOverride = false,
                            )
                        }
                    }
                    onNavigate(VoiceDestination.TIMER)
                }
            }

            VoiceCommand.PauseSession -> {
                val timer = TimerStateHolder.state.value
                if (timer.isActiveSession && timer.phase != TimerPhase.PAUSED) {
                    pauseTimer()
                }
                onNavigate(VoiceDestination.TIMER)
            }

            VoiceCommand.ResumeSession -> {
                if (TimerStateHolder.state.value.phase == TimerPhase.PAUSED) {
                    resumeTimer()
                }
                onNavigate(VoiceDestination.TIMER)
            }

            is VoiceCommand.StopSession -> {
                val timer = TimerStateHolder.state.value
                if (timer.isActiveSession) {
                    if (timer.phase == TimerPhase.OVERTIME && command.logElapsed) {
                        finishOvertime()
                    } else {
                        stopTimerEarly(logElapsed = command.logElapsed)
                    }
                }
                onNavigate(VoiceDestination.TIMER)
            }

            is VoiceCommand.OpenScreen -> {
                val dest = if (TimerStateHolder.state.value.isActiveSession) {
                    VoiceDestination.TIMER
                } else {
                    command.destination
                }
                onNavigate(dest)
            }
        }
    }

    fun dismissCompletion(
        optionalNote: String,
        tags: List<String> = emptyList(),
    ) {
        val completedId = uiState.value.timer.completedSessionId
        val activePreset = uiState.value.activePreset
        val trimmedNote = optionalNote.trim()
        val encodedTags = PracticeTags.encode(tags)
        if (completedId != null && (trimmedNote.isNotEmpty() || encodedTags.isNotEmpty())) {
            viewModelScope.launch {
                repository.updateSessionNotesAndTagsById(completedId, trimmedNote, encodedTags)
                if (prefsRepo.getPreferencesOnce().healthConnectEnabled) {
                    val updatedSession = repository.getAllSessionsOnce()
                        .firstOrNull { it.id == completedId }
                    if (updatedSession != null) {
                        healthConnectManager.writeSessionIfPermitted(updatedSession)
                    }
                }
            }
        }
        TimerStateHolder.dismissCompletion(activePreset)
    }

    fun sitAgainFromCompletion(
        optionalNote: String,
        tags: List<String> = emptyList(),
    ) {
        dismissCompletion(optionalNote, tags)
        startTimer()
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
            val updated = current.copy(durationSec = clamped, stagesJson = "").sanitized()
            repository.savePreset(updated)
            TimerStateHolder.syncIdlePreset(updated)
        }
    }

    fun updatePreset(preset: MeditationPreset) {
        val sanitized = preset.sanitized()
        viewModelScope.launch {
            repository.savePreset(sanitized)
            if (sanitized.id == uiState.value.activePreset.id) {
                TimerStateHolder.syncIdlePreset(sanitized)
            }
        }
    }

    fun toggleActivePresetAutoDnd() {
        val state = uiState.value
        val preset = state.activePreset
        val appDefault = state.preferences.autoDndEnabled
        val nextEffective = !preset.effectiveAutoDnd(appDefault)
        val overrideValue: Boolean? = if (nextEffective == appDefault) null else nextEffective
        updatePreset(preset.copy(autoDnd = overrideValue))
    }

    fun toggleActivePresetOvertime() {
        val state = uiState.value
        val preset = state.activePreset
        if (preset.isFreeSit) return
        val appDefault = state.preferences.overtimeEnabled
        val nextEffective = !preset.effectiveOvertime(appDefault)
        val overrideValue: Boolean? = if (nextEffective == appDefault) null else nextEffective
        updatePreset(preset.copy(overtimeEnabled = overrideValue))
    }

    fun toggleActivePresetKeepScreenAwake() {
        val state = uiState.value
        val preset = state.activePreset
        val appDefault = state.preferences.keepScreenAwake
        val nextEffective = !preset.effectiveKeepScreenAwake(appDefault)
        val overrideValue: Boolean? = if (nextEffective == appDefault) null else nextEffective
        updatePreset(preset.copy(keepScreenAwake = overrideValue))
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
        val cleanName = name.trim().ifBlank { "Custom Practice" }
        viewModelScope.launch {
            val nextOrder = repository.nextPresetSortOrder()
            val newId = repository.savePreset(
                basedOn.copy(id = 0L, name = cleanName, sortOrder = nextOrder)
            )
            prefsRepo.setActivePresetId(newId)
            statusMessage.value = "Preset \"$cleanName\" created"
        }
    }

    fun reorderPresets(orderedIds: List<Long>) {
        if (orderedIds.size < 2) return
        viewModelScope.launch {
            repository.reorderPresets(orderedIds)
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

    // --- Audio Preview & Preferences ---

    fun previewBell(sound: BellSound) {
        if (TimerStateHolder.state.value.isActiveSession) return
        audioEngine.previewBell(sound, uiState.value.preferences.vibrationFallback)
    }

    fun previewBellStrikes(sound: BellSound, strikes: Int, strikeIntervalSec: Int) {
        if (TimerStateHolder.state.value.isActiveSession) return
        audioEngine.previewBellStrikes(
            sound = sound,
            strikes = strikes,
            strikeIntervalSec = strikeIntervalSec,
            vibrate = uiState.value.preferences.vibrationFallback,
        )
    }

    fun stopBellPreview() {
        if (TimerStateHolder.state.value.isActiveSession) return
        audioEngine.fadeOutBells()
    }

    fun previewAmbient(sound: AmbientSound) {
        if (TimerStateHolder.state.value.isActiveSession) return
        val prefs = uiState.value.preferences
        audioEngine.setAmbientVolume(prefs.ambientVolume)
        audioEngine.setAmbientSpeakerOptimization(prefs.ambientSpeakerOptimization)
        audioEngine.setAmbientBreathModulation(
            enabled = prefs.ambientBreathModulation,
            inhaleSec = prefs.breathInhaleSec,
            exhaleSec = prefs.breathExhaleSec,
        )
        audioEngine.previewAmbient(sound)
    }

    fun stopPreviewAmbient() {
        if (TimerStateHolder.state.value.isActiveSession) return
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

    fun setAmbientFadeOutSec(seconds: Int) {
        viewModelScope.launch {
            prefsRepo.setAmbientFadeOutSec(seconds)
        }
    }

    fun setAmbientAutoStopMin(minutes: Int) {
        viewModelScope.launch {
            prefsRepo.setAmbientAutoStopMin(minutes)
        }
    }

    fun setAmbientSpeakerOptimization(enabled: Boolean) {
        audioEngine.setAmbientSpeakerOptimization(enabled)
        viewModelScope.launch {
            prefsRepo.setAmbientSpeakerOptimization(enabled)
        }
    }

    fun setAmbientBreathModulation(enabled: Boolean) {
        val prefs = uiState.value.preferences
        audioEngine.setAmbientBreathModulation(
            enabled = enabled,
            inhaleSec = prefs.breathInhaleSec,
            exhaleSec = prefs.breathExhaleSec,
        )
        viewModelScope.launch {
            prefsRepo.setAmbientBreathModulation(enabled)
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

    fun setWatchBridgeMode(mode: WatchBridgeMode) {
        viewModelScope.launch {
            prefsRepo.setWatchBridgeMode(mode)
            if (mode == WatchBridgeMode.QUIET_WATCH) {
                WatchNotificationHelper.cancelWatchCue(app)
            }
            if (TimerStateHolder.state.value.isActiveSession) {
                MeditationTimerService.refreshNotification(app)
            }
        }
    }

    fun setWatchCueOnStart(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setWatchCueOnStart(enabled)
        }
    }

    fun setWatchCueOnInterval(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setWatchCueOnInterval(enabled)
        }
    }

    fun setWatchCueOnEnd(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setWatchCueOnEnd(enabled)
        }
    }

    fun sendTestWatchCue() {
        delayedWatchTestJob?.cancel()
        delayedWatchTestJob = null
        watchTestCountdownState.value = null
        val posted = WatchNotificationHelper.postWatchCue(
            context = app,
            event = WatchCueEvent.TEST,
            presetName = uiState.value.activePreset.name,
        )
        statusMessage.value = if (posted) {
            "Test sent — check your watch tray (or tap Test in 5s and lock your phone)"
        } else {
            "Enable notifications for Quiesce in Android Settings to send watch alerts"
        }
    }

    fun sendDelayedTestWatchCue(delaySec: Int = 5) {
        if (!WatchNotificationHelper.canPostNotifications(app)) {
            statusMessage.value = "Enable notifications for Quiesce in Android Settings to send watch alerts"
            return
        }
        delayedWatchTestJob?.cancel()
        val safeDelay = delaySec.coerceIn(1, 15)
        statusMessage.value = "Lock your phone now — sending watch test in ${safeDelay}s"
        delayedWatchTestJob = viewModelScope.launch {
            try {
                for (remaining in safeDelay downTo 1) {
                    watchTestCountdownState.value = remaining
                    delay(1_000L)
                }
                watchTestCountdownState.value = null
                val posted = WatchNotificationHelper.postWatchCue(
                    context = app,
                    event = WatchCueEvent.TEST,
                    presetName = uiState.value.activePreset.name,
                )
                if (!posted) {
                    statusMessage.value = "Enable notifications for Quiesce in Android Settings to send watch alerts"
                }
            } finally {
                watchTestCountdownState.value = null
            }
        }
    }

    fun setShowDailyQuote(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setShowDailyQuote(enabled)
            StillnessWidgetUpdater.updateAllAsync(app)
        }
    }

    fun setQuoteTraditions(traditions: Set<QuoteTradition>) {
        viewModelScope.launch {
            prefsRepo.setQuoteTraditions(traditions)
            StillnessWidgetUpdater.updateAllAsync(app)
        }
    }

    fun toggleQuoteTradition(tradition: QuoteTradition) {
        val current = uiState.value.preferences.quoteTraditions
        val updated = when (tradition) {
            QuoteTradition.NONE -> emptySet()
            QuoteTradition.ALL -> QuoteTradition.selectableTraditions.toSet()
            else -> if (tradition in current) current - tradition else current + tradition
        }
        setQuoteTraditions(updated)
    }

    fun nextQuote() {
        viewModelScope.launch {
            val today = CalendarDay.today()
            if (currentDayState.value != today) {
                currentDayState.value = today
            }
            prefsRepo.advanceQuoteOffset(today)
            StillnessWidgetUpdater.updateAllAsync(app)
        }
    }

    fun completeOnboarding(
        traditions: Set<QuoteTradition>,
        durationSec: Int,
        dailyGoalSeconds: Int,
        reminderEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int,
        reminderSkipIfGoalMet: Boolean,
        warmupSec: Int,
        highVisibilityMode: Boolean,
        keepScreenAwake: Boolean,
        visualBellCue: Boolean,
    ) {
        viewModelScope.launch {
            repository.ensureDefaultPresets()
            val currentPrefs = prefsRepo.getPreferencesOnce()
            prefsRepo.applyInitialSetup(
                quoteTraditions = traditions,
                dailyGoalSeconds = dailyGoalSeconds,
                reminderEnabled = reminderEnabled,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                reminderSkipIfGoalMet = reminderSkipIfGoalMet,
                highVisibilityMode = highVisibilityMode,
                keepScreenAwake = keepScreenAwake,
                visualBellCue = visualBellCue,
            )
            if (reminderEnabled) {
                reminderScheduler.scheduleDaily(reminderHour, reminderMinute)
            } else {
                reminderScheduler.cancel()
            }

            val allPresets = repository.getAllPresetsOnce()
            if (durationSec <= 0) {
                val openSession = allPresets.firstOrNull { it.isFreeSit }
                if (openSession != null) {
                    val updated = openSession.copy(warmupSec = warmupSec)
                    repository.savePreset(updated)
                    prefsRepo.setActivePresetId(updated.id)
                    TimerStateHolder.syncIdlePreset(updated)
                }
            } else {
                val clamped = durationSec.coerceIn(60, 180 * 60)
                val target = allPresets.firstOrNull { it.id == currentPrefs.activePresetId && !it.isFreeSit }
                    ?: allPresets.firstOrNull { !it.isFreeSit }
                    ?: allPresets.firstOrNull()
                if (target != null) {
                    val clearStages = target.hasStages && target.effectiveDurationSec != clamped
                    val updated = target.copy(
                        durationSec = clamped,
                        warmupSec = warmupSec,
                        stagesJson = if (clearStages) "" else target.stagesJson,
                    )
                    repository.savePreset(updated)
                    prefsRepo.setActivePresetId(updated.id)
                    TimerStateHolder.syncIdlePreset(updated)
                }
            }
            StillnessTileService.requestRefresh(app)
            StillnessWidgetUpdater.updateAllAsync(app)
        }
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            prefsRepo.setOnboardingCompleted(true)
        }
    }

    fun replayOnboarding() {
        viewModelScope.launch {
            prefsRepo.setOnboardingCompleted(false)
        }
    }

    fun setVibrationFallback(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setVibrationFallback(enabled)
        }
    }

    fun setSilentMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setSilentMode(enabled)
        }
    }

    fun setPureBlackBackground(pureBlack: Boolean) {
        viewModelScope.launch {
            prefsRepo.setPureBlackBackground(pureBlack)
        }
    }

    fun setHighVisibilityMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setHighVisibilityMode(enabled)
        }
    }

    fun setVisualBellCue(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setVisualBellCue(enabled)
        }
    }

    fun setHideStreak(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setHideStreak(enabled)
            StillnessWidgetUpdater.updateAllAsync(app)
        }
    }

    fun setBreathPacerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setBreathPacerEnabled(enabled)
        }
    }

    fun setBreathCadence(inhaleSec: Int, exhaleSec: Int) {
        val prefs = uiState.value.preferences
        audioEngine.setAmbientBreathModulation(
            enabled = prefs.ambientBreathModulation,
            inhaleSec = inhaleSec,
            exhaleSec = exhaleSec,
        )
        viewModelScope.launch {
            prefsRepo.setBreathCadence(inhaleSec, exhaleSec)
        }
    }

    fun setVolumeKeyControls(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setVolumeKeyControls(enabled)
        }
    }

    fun setHealthConnectEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setHealthConnectEnabled(enabled)
            refreshHealthConnectStatusInternal()
        }
    }

    fun syncAllToHealthConnect() {
        viewModelScope.launch {
            val hcStatus = healthConnectManager.getStatus()
            healthConnectStatusState.value = hcStatus
            if (!hcStatus.canWrite) {
                statusMessage.value = "Grant Health Connect write permission to sync sessions"
                return@launch
            }
            val sessions = repository.getAllSessionsOnce()
            val eligible = sessions.filter { it.durationSeconds >= 30 }
            if (eligible.isEmpty()) {
                statusMessage.value = "No sessions of 30 seconds or longer to sync yet"
                return@launch
            }
            val count = healthConnectManager.syncSessionsIfPermitted(eligible)
            statusMessage.value = if (count > 0) {
                "Synced $count sessions to Health Connect"
            } else {
                "Unable to sync sessions — check Health Connect availability"
            }
            refreshHealthConnectStatusInternal()
        }
    }

    fun setDailyGoalSeconds(seconds: Int) {
        viewModelScope.launch {
            prefsRepo.setDailyGoalSeconds(seconds)
            StillnessWidgetUpdater.updateAllAsync(app)
        }
    }

    fun setDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            prefsRepo.setDailyGoalMinutes(minutes)
            StillnessWidgetUpdater.updateAllAsync(app)
        }
    }

    fun setHeadphonesOnlyAudio(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setHeadphonesOnlyAudio(enabled)
        }
    }

    fun setFaceDownBlackout(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setFaceDownBlackout(enabled)
        }
    }

    fun setWalkingTouchLock(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setWalkingTouchLock(enabled)
        }
    }

    fun setMindfulnessBellEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setMindfulnessBellEnabled(enabled)
            val prefs = prefsRepo.getPreferencesOnce()
            if (enabled) {
                mindfulnessBellScheduler.scheduleNext(
                    intervalMin = prefs.mindfulnessBellIntervalMin,
                    startHour = prefs.mindfulnessBellStartHour,
                    endHour = prefs.mindfulnessBellEndHour,
                )
            } else {
                mindfulnessBellScheduler.cancel()
            }
        }
    }

    fun setMindfulnessBellIntervalMin(intervalMin: Int) {
        viewModelScope.launch {
            prefsRepo.setMindfulnessBellIntervalMin(intervalMin)
            val prefs = prefsRepo.getPreferencesOnce()
            if (prefs.mindfulnessBellEnabled) {
                mindfulnessBellScheduler.scheduleNext(
                    intervalMin = prefs.mindfulnessBellIntervalMin,
                    startHour = prefs.mindfulnessBellStartHour,
                    endHour = prefs.mindfulnessBellEndHour,
                )
            }
        }
    }

    fun setMindfulnessBellWindow(startHour: Int, endHour: Int) {
        viewModelScope.launch {
            prefsRepo.setMindfulnessBellWindow(startHour, endHour)
            val prefs = prefsRepo.getPreferencesOnce()
            if (prefs.mindfulnessBellEnabled) {
                mindfulnessBellScheduler.scheduleNext(
                    intervalMin = prefs.mindfulnessBellIntervalMin,
                    startHour = prefs.mindfulnessBellStartHour,
                    endHour = prefs.mindfulnessBellEndHour,
                )
            }
        }
    }

    fun setMindfulnessBellSound(sound: BellSound) {
        viewModelScope.launch {
            prefsRepo.setMindfulnessBellSound(sound)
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

    fun setReminderSkipIfGoalMet(skipIfGoalMet: Boolean) {
        viewModelScope.launch {
            prefsRepo.setReminderSkipIfGoalMet(skipIfGoalMet)
        }
    }

    // --- History & Manual Logging ---

    fun logManualSession(
        day: CalendarDay,
        durationMinutes: Int,
        presetName: String,
        notes: String,
        tags: List<String> = emptyList(),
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
            val existingTimestamps = repository.getAllSessionsOnce()
                .map { it.startTimestamp }
                .toHashSet()
            var candidateTs = cal.timeInMillis
            while (!existingTimestamps.add(candidateTs)) {
                candidateTs += 1000L
            }
            val session = MeditationSession(
                startTimestamp = candidateTs,
                durationSeconds = safeMinutes * 60,
                presetName = presetName.trim().ifBlank { "Offline Practice" },
                notes = notes.trim(),
                tags = PracticeTags.encode(tags),
            )
            val id = repository.logSession(session)
            if (prefsRepo.getPreferencesOnce().healthConnectEnabled) {
                healthConnectManager.writeSessionIfPermitted(session.copy(id = id))
            }
            StillnessWidgetUpdater.updateAllAsync(app)
            statusMessage.value = "Logged ${safeMinutes}m session"
        }
    }

    fun updateSession(
        session: MeditationSession,
        durationMinutes: Int?,
        presetName: String,
        notes: String,
        tags: List<String> = session.tagList,
    ) {
        val safeSec = durationMinutes?.let { it.coerceIn(1, 360) * 60 } ?: session.durationSeconds
        val cleanLabel = presetName.trim().ifBlank { session.presetName }
        viewModelScope.launch {
            val updated = session.copy(
                durationSeconds = safeSec,
                presetName = cleanLabel,
                notes = notes.trim(),
                tags = PracticeTags.encode(tags),
            )
            repository.updateSession(updated)
            if (prefsRepo.getPreferencesOnce().healthConnectEnabled) {
                healthConnectManager.writeSessionIfPermitted(updated)
            }
            StillnessWidgetUpdater.updateAllAsync(app)
            statusMessage.value = "Session updated"
        }
    }

    fun deleteSession(sessionId: Long) {
        val deleted = uiState.value.sessions.firstOrNull { it.id == sessionId }
        lastDeletedSession.value = deleted
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            if (deleted != null && prefsRepo.getPreferencesOnce().healthConnectEnabled) {
                healthConnectManager.deleteSessionIfPermitted(deleted)
            }
            StillnessWidgetUpdater.updateAllAsync(app)
            statusMessage.value = "Session deleted"
        }
    }

    fun undoDeleteSession() {
        val toRestore = lastDeletedSession.value ?: return
        lastDeletedSession.value = null
        viewModelScope.launch {
            val restoredId = repository.logSession(toRestore.copy(id = 0L))
            if (prefsRepo.getPreferencesOnce().healthConnectEnabled) {
                healthConnectManager.writeSessionIfPermitted(toRestore.copy(id = restoredId))
            }
            StillnessWidgetUpdater.updateAllAsync(app)
            statusMessage.value = "Session restored"
        }
    }

    // --- Backup & Export ---

    fun exportJson(uri: Uri) {
        viewModelScope.launch {
            val sessions = repository.getAllSessionsOnce()
            val presets = repository.getAllPresetsOnce()
            val prefs = prefsRepo.getPreferencesOnce()
            val result = backupManager.exportJson(uri, sessions, presets, prefs)
            statusMessage.value = result.fold(
                onSuccess = { count ->
                    "Exported $count sessions, ${presets.size} profiles, and settings to JSON"
                },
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
        importBackupInternal(uri, finishOnboarding = false)
    }

    fun importBackupFromOnboarding(uri: Uri) {
        importBackupInternal(uri, finishOnboarding = true)
    }

    private fun importBackupInternal(uri: Uri, finishOnboarding: Boolean) {
        viewModelScope.launch {
            val existingSessions = repository.getAllSessionsOnce()
            val existingPresets = repository.getAllPresetsOnce()
            val result = backupManager.parseImportFile(uri, existingSessions, existingPresets)
            statusMessage.value = result.fold(
                onSuccess = { parsed ->
                    var shouldRefreshWidgets = false
                    if (parsed.sessionsToInsert.isNotEmpty()) {
                        repository.insertSessions(parsed.sessionsToInsert)
                        shouldRefreshWidgets = true
                    }
                    if (parsed.presetsToInsert.isNotEmpty()) {
                        var nextOrder = repository.nextPresetSortOrder()
                        parsed.presetsToInsert.forEach { preset ->
                            repository.savePreset(preset.copy(sortOrder = nextOrder++).sanitized())
                        }
                    }
                    if (parsed.preferences != null) {
                        prefsRepo.restoreFromBackup(parsed.preferences)
                        val updatedPrefs = prefsRepo.getPreferencesOnce()
                        audioEngine.setBellVolume(updatedPrefs.bellVolume)
                        audioEngine.setAmbientVolume(updatedPrefs.ambientVolume)
                        audioEngine.setAmbientSpeakerOptimization(updatedPrefs.ambientSpeakerOptimization)
                        audioEngine.setAmbientBreathModulation(
                            enabled = updatedPrefs.ambientBreathModulation,
                            inhaleSec = updatedPrefs.breathInhaleSec,
                            exhaleSec = updatedPrefs.breathExhaleSec,
                        )
                        if (updatedPrefs.reminderEnabled) {
                            reminderScheduler.scheduleDaily(
                                updatedPrefs.reminderHour,
                                updatedPrefs.reminderMinute,
                            )
                        } else {
                            reminderScheduler.cancel()
                        }
                        if (updatedPrefs.mindfulnessBellEnabled) {
                            mindfulnessBellScheduler.scheduleNext(
                                intervalMin = updatedPrefs.mindfulnessBellIntervalMin,
                                startHour = updatedPrefs.mindfulnessBellStartHour,
                                endHour = updatedPrefs.mindfulnessBellEndHour,
                            )
                        } else {
                            mindfulnessBellScheduler.cancel()
                        }
                        shouldRefreshWidgets = true
                    }
                    if (finishOnboarding) {
                        prefsRepo.setOnboardingCompleted(true)
                        StillnessTileService.requestRefresh(app)
                        shouldRefreshWidgets = true
                    }
                    if (shouldRefreshWidgets) {
                        StillnessWidgetUpdater.updateAllAsync(app)
                    }
                    val s = parsed.summary
                    val parts = buildList {
                        if (s.importedSessions > 0) add("${s.importedSessions} sessions")
                        if (s.importedPresets > 0) add("${s.importedPresets} profiles")
                        if (s.restoredPreferences) add("settings")
                    }
                    when {
                        parts.isNotEmpty() && s.skippedDuplicates > 0 ->
                            "Imported ${parts.joinToString(", ")} (${s.skippedDuplicates} duplicates skipped)"
                        parts.isNotEmpty() ->
                            "Imported ${parts.joinToString(", ")}"
                        s.skippedDuplicates > 0 ->
                            "All ${s.skippedDuplicates} sessions already exist"
                        else -> "No new sessions or profiles found in file"
                    }
                },
                onFailure = { "Import failed: ${it.localizedMessage ?: "Invalid file format"}" },
            )
        }
    }

    companion object {
        /**
         * Resolves which saved profile to launch for a [VoiceCommand.StartSession].
         * When a timed duration is requested without naming a profile and the currently active
         * profile is an Open Session (free sit), selects the first timed profile so the session
         * receives timed ending bells and an accurate session label rather than "Open Session".
         */
        internal fun resolveVoiceTargetPreset(
            command: VoiceCommand.StartSession,
            allPresets: List<MeditationPreset>,
            activePreset: MeditationPreset,
        ): MeditationPreset = when {
            command.presetId != null ->
                allPresets.firstOrNull { it.id == command.presetId } ?: activePreset
            command.openSession ->
                allPresets.firstOrNull { it.isFreeSit } ?: activePreset
            command.presetQuery != null ->
                VoiceCommandParser.matchPreset(command.presetQuery, allPresets) ?: activePreset
            command.durationSec != null && activePreset.isFreeSit ->
                allPresets.firstOrNull { !it.isFreeSit } ?: activePreset
            else -> activePreset
        }
    }
}
