package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.StillnessApplication
import com.example.audio.AudioOutputRoute
import com.example.audio.CustomBellAudioStore
import com.example.data.backup.BackupManager
import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import com.example.data.local.PersonalQuote
import com.example.data.local.RetreatPlan
import com.example.data.model.AffectStates
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.BreathCadence
import com.example.data.model.BreathPreset
import com.example.data.model.ConsistencyDisplayMode
import com.example.data.model.PracticeTags
import com.example.data.model.RetreatBlockCodec
import com.example.data.model.RetreatBlockKind
import com.example.data.model.RetreatTemplate
import com.example.data.model.SessionStageCodec
import com.example.data.model.WatchBridgeMode
import com.example.data.preferences.UserPreferences
import com.example.data.quotes.QuoteResolver
import com.example.data.quotes.QuoteSourceMode
import com.example.data.quotes.QuoteTradition
import com.example.data.quotes.ResolvedQuote
import com.example.data.quotes.SanctuaryQuote
import com.example.data.stats.CalendarDay
import com.example.data.stats.MeditationStats
import com.example.data.stats.PracticeInsights
import com.example.data.stats.PracticeInsightsCalculator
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
    val insights: PracticeInsights = PracticeInsights(),
    val preferences: UserPreferences = UserPreferences(),
    val personalQuotes: List<PersonalQuote> = emptyList(),
    val resolvedQuote: ResolvedQuote? = null,
    val retreatPlans: List<RetreatPlan> = emptyList(),
    val activeRetreatPlan: RetreatPlan? = null,
    val timer: TimerSnapshot = TimerSnapshot(),
    val today: CalendarDay = CalendarDay.today(),
    val dailyGoalMet: Boolean = false,
    val hasDndPermission: Boolean = false,
    val isBatteryOptimizationIgnored: Boolean = true,
    val healthConnectStatus: HealthConnectStatus = HealthConnectStatus(),
    val isPreferencesLoaded: Boolean = false,
    val statusMessage: String? = null,
    val canUndoDelete: Boolean = false,
    val watchTestCountdownSec: Int? = null,
    val previewingAmbient: AmbientSound? = null,
    val audioOutputRoute: AudioOutputRoute = AudioOutputRoute.PHONE_SPEAKER,
    val hasCustomBell: Boolean = false,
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
    private val batteryOptimizationIgnoredState = MutableStateFlow(readBatteryOptimizationIgnored())
    private val healthConnectStatusState = MutableStateFlow(HealthConnectStatus())
    private val currentDayState = MutableStateFlow(CalendarDay.today())
    private val statusMessage = MutableStateFlow<String?>(null)
    private val lastDeletedSession = MutableStateFlow<MeditationSession?>(null)
    private val watchTestCountdownState = MutableStateFlow<Int?>(null)
    private val hasCustomBellState = MutableStateFlow(CustomBellAudioStore.hasCustomBell(app))
    private var delayedWatchTestJob: Job? = null

    private fun readBatteryOptimizationIgnored(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = app.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return runCatching { pm.isIgnoringBatteryOptimizations(app.packageName) }.getOrDefault(true)
    }

    private data class DerivedCoreData(
        val presets: List<MeditationPreset>,
        val activePreset: MeditationPreset,
        val sessions: List<MeditationSession>,
        val preferences: UserPreferences,
        val stats: MeditationStats,
        val insights: PracticeInsights,
        val today: CalendarDay,
        val dailyGoalMet: Boolean,
    )

    private data class SanctuaryAndRetreatTuple(
        val personalQuotes: List<PersonalQuote>,
        val retreatPlans: List<RetreatPlan>,
        val activeRetreatPlan: RetreatPlan?,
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
            weeklyGraceDays = prefs.weeklyGraceDays,
        )
        val insights = PracticeInsightsCalculator.calculate(
            sessions = sessions,
            today = today,
        )
        DerivedCoreData(
            presets = presets,
            activePreset = activePreset,
            sessions = sessions,
            preferences = prefs,
            stats = stats,
            insights = insights,
            today = today,
            dailyGoalMet = stats.hasMetDailyGoalToday,
        )
    }

    private val sanctuaryAndRetreatFlow = combine(
        repository.allPersonalQuotes,
        repository.allRetreatPlans,
        repository.activeRetreatPlan,
    ) { quotes, plans, activePlan ->
        SanctuaryAndRetreatTuple(
            personalQuotes = quotes,
            retreatPlans = plans,
            activeRetreatPlan = activePlan,
        )
    }

    private val permissionStatusFlow = combine(
        dndPermissionState,
        batteryOptimizationIgnoredState,
        healthConnectStatusState,
    ) { hasDnd, batteryIgnored, hcStatus ->
        Triple(hasDnd, batteryIgnored, hcStatus)
    }

    private val statusFlow = combine(
        permissionStatusFlow,
        statusMessage,
        lastDeletedSession,
        watchTestCountdownState,
    ) { (hasDnd, batteryIgnored, hcStatus), message, deleted, watchCountdown ->
        StatusTuple(
            hasDnd = hasDnd,
            isBatteryOptimizationIgnored = batteryIgnored,
            healthConnectStatus = hcStatus,
            message = message,
            canUndo = deleted != null,
            watchTestCountdownSec = watchCountdown,
        )
    }

    private data class StatusTuple(
        val hasDnd: Boolean,
        val isBatteryOptimizationIgnored: Boolean,
        val healthConnectStatus: HealthConnectStatus,
        val message: String?,
        val canUndo: Boolean,
        val watchTestCountdownSec: Int?,
    )

    private val audioMetaFlow = combine(
        audioEngine.previewingAmbient,
        audioEngine.outputRoute,
        hasCustomBellState,
    ) { previewAmbient, outputRoute, hasCustomBell ->
        Triple(previewAmbient, outputRoute, hasCustomBell)
    }

    val uiState: StateFlow<StillnessUiState> = combine(
        derivedCoreFlow,
        sanctuaryAndRetreatFlow,
        TimerStateHolder.state,
        statusFlow,
        audioMetaFlow,
    ) { core, extra, timer, status, (previewAmbient, outputRoute, hasCustomBell) ->
        val prefs = core.preferences
        val resolvedQuote = QuoteResolver.resolveDisplayQuote(
            traditions = prefs.quoteTraditions,
            sourceMode = prefs.quoteSourceMode,
            personalQuotes = extra.personalQuotes,
            favoriteBuiltInKeys = prefs.favoriteBuiltInQuoteKeys,
            pinnedQuoteKey = prefs.pinnedQuoteKey,
            day = core.today,
            offset = prefs.effectiveQuoteOffset(core.today),
        )
        StillnessUiState(
            presets = core.presets,
            activePreset = core.activePreset,
            sessions = core.sessions,
            stats = core.stats,
            insights = core.insights,
            preferences = prefs,
            personalQuotes = extra.personalQuotes,
            resolvedQuote = resolvedQuote,
            retreatPlans = extra.retreatPlans,
            activeRetreatPlan = extra.activeRetreatPlan,
            timer = timer,
            today = core.today,
            dailyGoalMet = core.dailyGoalMet,
            hasDndPermission = status.hasDnd,
            isBatteryOptimizationIgnored = status.isBatteryOptimizationIgnored,
            healthConnectStatus = status.healthConnectStatus,
            isPreferencesLoaded = true,
            statusMessage = status.message,
            canUndoDelete = status.canUndo,
            watchTestCountdownSec = status.watchTestCountdownSec,
            previewingAmbient = previewAmbient,
            audioOutputRoute = outputRoute,
            hasCustomBell = hasCustomBell,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StillnessUiState(
            hasDndPermission = dndManager.hasDndPermission(),
            isBatteryOptimizationIgnored = readBatteryOptimizationIgnored(),
            hasCustomBell = CustomBellAudioStore.hasCustomBell(app),
        ),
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
                    val cadence = core.preferences.breathCadence
                    val timer = TimerStateHolder.state.value
                    val effectiveDuration = activePreset.resolvedDurationSec(cadence)
                    val expectedBreathCycles = if (activePreset.hasBreathCycleTarget) {
                        activePreset.breathCycleCount
                    } else {
                        0
                    }
                    val expectedMilestones = TimerStateHolder.computeIntervalMilestones(
                        durationSec = effectiveDuration,
                        mode = activePreset.intervalModeEnum,
                        intervalSec = activePreset.intervalSec,
                        stages = activePreset.stages,
                        random = Random(activePreset.id * 31L + effectiveDuration),
                    )
                    if (timer.presetId != activePreset.id ||
                        timer.totalDurationSec != effectiveDuration ||
                        timer.targetBreathCycles != expectedBreathCycles ||
                        timer.warmupTotalSec != activePreset.warmupSec ||
                        timer.cooldownTotalSec != activePreset.cooldownSec ||
                        timer.openingText != activePreset.openingText ||
                        timer.closingText != activePreset.closingText ||
                        timer.presetName != activePreset.name ||
                        timer.stages != activePreset.stages ||
                        timer.intervalMilestonesSec != expectedMilestones
                    ) {
                        TimerStateHolder.syncIdlePreset(activePreset, cadence)
                    }
                }
            }
        }
    }

    fun refreshDndPermission() {
        dndPermissionState.value = dndManager.hasDndPermission()
    }

    fun refreshBatteryOptimizationStatus() {
        batteryOptimizationIgnoredState.value = readBatteryOptimizationIgnored()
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
                    randomEnabled = prefs.mindfulnessBellRandomEnabled,
                    randomCountPerDay = prefs.mindfulnessBellRandomCountPerDay,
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
        val state = uiState.value
        val preset = state.activePreset
        val resolvedDuration = preset.resolvedDurationSec(state.preferences.breathCadence)
        MeditationTimerService.start(app, preset.id, resolvedDuration)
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

    fun switchToGroundingFromSession() {
        MeditationTimerService.stopForGrounding(app)
    }

    fun finishOvertime() {
        MeditationTimerService.finishOvertime(app)
    }

    fun strikeManualBell() {
        MeditationTimerService.strikeBell(app)
    }

    fun quickStartFromTile() {
        val timer = TimerStateHolder.state.value
        if (timer.isActiveSession) return
        if (timer.phase == TimerPhase.COMPLETED) {
            TimerStateHolder.dismissCompletion(null)
        }
        viewModelScope.launch {
            repository.ensureDefaultPresets()
            val prefs = prefsRepo.getPreferencesOnce()
            val preset = repository.getPresetById(prefs.activePresetId)
                ?: repository.getAllPresetsOnce().firstOrNull()
                ?: return@launch
            audioEngine.stopPreviewAmbient()
            MeditationTimerService.start(app, preset.id, preset.resolvedDurationSec(prefs.breathCadence))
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
                val currentTimer = TimerStateHolder.state.value
                if (currentTimer.isActiveSession) {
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

                    val matchedQueryPreset = command.presetQuery?.let {
                        VoiceCommandParser.matchPreset(it, allPresets)
                    }
                    if (command.presetId == null &&
                        command.durationSec == null &&
                        !command.openSession &&
                        matchedQueryPreset == null &&
                        VoiceCommandParser.isRetreatNavigationQuery(command.presetQuery)
                    ) {
                        onNavigate(VoiceDestination.RETREAT)
                        return@launch
                    }

                    val targetPreset = resolveVoiceTargetPreset(
                        command = command,
                        allPresets = allPresets,
                        activePreset = activePreset,
                    )

                    val explicitProfileRequested = command.presetId != null ||
                        command.openSession ||
                        matchedQueryPreset != null
                    if (explicitProfileRequested && targetPreset.id != prefs.activePresetId) {
                        prefsRepo.setActivePresetId(targetPreset.id)
                        StillnessTileService.requestRefresh(app)
                    }
                    if (TimerStateHolder.state.value.phase == TimerPhase.COMPLETED) {
                        TimerStateHolder.dismissCompletion(null)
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
                                durationOverrideSec = targetPreset.resolvedDurationSec(prefs.breathCadence),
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
                    val isOvertimeActiveOrPaused = timer.phase == TimerPhase.OVERTIME ||
                        (timer.phase == TimerPhase.PAUSED && timer.overtimeMillis > 0L)
                    if (isOvertimeActiveOrPaused && command.logElapsed) {
                        finishOvertime()
                    } else {
                        stopTimerEarly(logElapsed = command.logElapsed)
                    }
                }
                onNavigate(VoiceDestination.TIMER)
            }

            is VoiceCommand.OpenScreen -> {
                val isActive = TimerStateHolder.state.value.isActiveSession
                if (command.destination == VoiceDestination.GROUNDING) {
                    if (isActive) {
                        switchToGroundingFromSession()
                    }
                    onNavigate(VoiceDestination.GROUNDING)
                } else {
                    val dest = if (isActive) {
                        VoiceDestination.TIMER
                    } else {
                        command.destination
                    }
                    onNavigate(dest)
                }
            }
        }
    }

    fun dismissCompletion(
        optionalNote: String,
        tags: List<String> = emptyList(),
        affectTag: String = "",
    ) {
        val state = uiState.value
        val timerSnap = state.timer
        val completedId = timerSnap.completedSessionId
        val activePreset = state.activePreset
        val trimmedNote = optionalNote.trim()
        val cleanAffect = AffectStates.sanitize(affectTag)
        val initialAutoTags = if (timerSnap.isRetreatSession) listOf("Retreat") else emptyList()
        val encodedTags = PracticeTags.encode(tags)
        val initialEncodedTags = PracticeTags.encode(initialAutoTags)
        if (completedId != null &&
            (trimmedNote.isNotEmpty() || encodedTags != initialEncodedTags || cleanAffect.isNotEmpty())
        ) {
            viewModelScope.launch {
                repository.updateSessionReflectionById(completedId, trimmedNote, encodedTags, cleanAffect)
                if (prefsRepo.getPreferencesOnce().healthConnectEnabled) {
                    val updatedSession = repository.getAllSessionsOnce()
                        .firstOrNull { it.id == completedId }
                    if (updatedSession != null) {
                        healthConnectManager.writeSessionIfPermitted(updatedSession)
                    }
                }
            }
        }
        TimerStateHolder.dismissCompletion(activePreset, state.preferences.breathCadence)
    }

    fun sitAgainFromCompletion(
        optionalNote: String,
        tags: List<String> = emptyList(),
        affectTag: String = "",
    ) {
        dismissCompletion(optionalNote, tags, affectTag)
        startTimer()
    }

    // --- Presets & Quick Duration ---

    fun selectPreset(presetId: Long) {
        viewModelScope.launch {
            prefsRepo.setActivePresetId(presetId)
            val preset = repository.getPresetById(presetId)
            if (preset != null) {
                TimerStateHolder.syncIdlePreset(preset, uiState.value.preferences.breathCadence)
            }
            StillnessTileService.requestRefresh(app)
        }
    }

    fun updateActiveDuration(durationSec: Int) {
        val clamped = if (durationSec <= 0) 0 else durationSec.coerceIn(60, 180 * 60)
        val state = uiState.value
        val current = state.activePreset
        viewModelScope.launch {
            val updated = current.copy(
                durationSec = clamped,
                stagesJson = "",
                breathCycleCount = 0,
            ).sanitized()
            repository.savePreset(updated)
            TimerStateHolder.syncIdlePreset(updated, state.preferences.breathCadence)
        }
    }

    fun updateActiveBreathCycles(cycles: Int) {
        val clamped = cycles.coerceIn(1, 120)
        val state = uiState.value
        val current = state.activePreset
        viewModelScope.launch {
            val updated = current.copy(
                breathCycleCount = clamped,
                stagesJson = "",
                breathPacerEnabled = true,
            ).sanitized()
            repository.savePreset(updated)
            TimerStateHolder.syncIdlePreset(updated, state.preferences.breathCadence)
        }
    }

    fun updatePreset(preset: MeditationPreset) {
        val sanitized = preset.sanitized()
        val cadence = uiState.value.preferences.breathCadence
        viewModelScope.launch {
            repository.savePreset(sanitized)
            if (sanitized.id == uiState.value.activePreset.id) {
                TimerStateHolder.syncIdlePreset(sanitized, cadence)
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

    fun toggleActivePresetBreathPacer() {
        val state = uiState.value
        val preset = state.activePreset
        if (preset.hasBreathCycleTarget) return
        val appDefault = state.preferences.breathPacerEnabled
        val nextEffective = !preset.effectiveBreathPacer(appDefault)
        val overrideValue: Boolean? = if (nextEffective == appDefault) null else nextEffective
        updatePreset(preset.copy(breathPacerEnabled = overrideValue))
    }

    fun renamePreset(preset: MeditationPreset, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val updated = preset.copy(name = cleanName)
            repository.savePreset(updated)
            if (preset.id == uiState.value.activePreset.id) {
                TimerStateHolder.syncIdlePreset(updated, uiState.value.preferences.breathCadence)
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
                TimerStateHolder.syncIdlePreset(fallback, uiState.value.preferences.breathCadence)
            }
            statusMessage.value = "Preset removed"
        }
    }

    // --- Audio Preview & Preferences ---

    fun previewBell(sound: BellSound) {
        if (TimerStateHolder.state.value.isActiveSession) return
        val prefs = uiState.value.preferences
        audioEngine.setBellVolume(prefs.bellVolume)
        audioEngine.setGentleBellOnset(prefs.gentleBellOnset)
        audioEngine.setUseAlarmAudioStream(prefs.useAlarmAudioStream)
        audioEngine.previewBell(sound, prefs.vibrationFallback)
    }

    fun previewBellStrikes(sound: BellSound, strikes: Int, strikeIntervalSec: Int) {
        if (TimerStateHolder.state.value.isActiveSession) return
        val prefs = uiState.value.preferences
        audioEngine.setBellVolume(prefs.bellVolume)
        audioEngine.setGentleBellOnset(prefs.gentleBellOnset)
        audioEngine.setUseAlarmAudioStream(prefs.useAlarmAudioStream)
        audioEngine.previewBellStrikes(
            sound = sound,
            strikes = strikes,
            strikeIntervalSec = strikeIntervalSec,
            vibrate = prefs.vibrationFallback,
        )
    }

    fun stopBellPreview() {
        if (TimerStateHolder.state.value.isActiveSession) return
        audioEngine.fadeOutBells()
    }

    fun importCustomBell(uri: Uri) {
        viewModelScope.launch {
            val result = CustomBellAudioStore.importFromUri(app, uri)
            result.fold(
                onSuccess = { imported ->
                    audioEngine.invalidateCustomBellCache()
                    hasCustomBellState.value = CustomBellAudioStore.hasCustomBell(app)
                    prefsRepo.setCustomBellName(imported.displayName)
                    val durationText = String.format(java.util.Locale.US, "%.1fs", imported.durationSec)
                    statusMessage.value = "Imported custom bell \"${imported.displayName}\" ($durationText)"
                    if (!TimerStateHolder.state.value.isActiveSession) {
                        previewBell(BellSound.CUSTOM)
                    }
                },
                onFailure = { err ->
                    statusMessage.value = "Could not import bell: ${err.localizedMessage ?: "Unsupported audio format"}"
                },
            )
        }
    }

    fun removeCustomBell() {
        viewModelScope.launch {
            CustomBellAudioStore.deleteCustomBell(app)
            audioEngine.invalidateCustomBellCache()
            hasCustomBellState.value = false
            prefsRepo.setCustomBellName("")

            // Reset any preset or mindfulness bell referencing Custom Bell back to a built-in chime
            val presets = repository.getAllPresetsOnce()
            presets.forEach { preset ->
                val stagesChanged = preset.stages.any { it.transitionBellId == BellSound.CUSTOM.id }
                val bellChanged = preset.startBell == BellSound.CUSTOM.id ||
                    preset.endBell == BellSound.CUSTOM.id ||
                    preset.intervalBell == BellSound.CUSTOM.id
                if (bellChanged || stagesChanged) {
                    val updatedStages = if (stagesChanged) {
                        SessionStageCodec.encode(
                            preset.stages.map { st ->
                                if (st.transitionBellId == BellSound.CUSTOM.id) {
                                    st.copy(transitionBellId = null)
                                } else {
                                    st
                                }
                            }
                        )
                    } else {
                        preset.stagesJson
                    }
                    repository.savePreset(
                        preset.copy(
                            startBell = if (preset.startBell == BellSound.CUSTOM.id) BellSound.TIBETAN_BOWL.id else preset.startBell,
                            endBell = if (preset.endBell == BellSound.CUSTOM.id) BellSound.TIBETAN_BOWL.id else preset.endBell,
                            intervalBell = if (preset.intervalBell == BellSound.CUSTOM.id) BellSound.CHIME.id else preset.intervalBell,
                            stagesJson = updatedStages,
                        )
                    )
                }
            }
            val prefs = prefsRepo.getPreferencesOnce()
            if (prefs.mindfulnessBellSoundEnum == BellSound.CUSTOM) {
                prefsRepo.setMindfulnessBellSound(BellSound.CHIME)
            }
            statusMessage.value = "Custom bell removed"
        }
    }

    fun previewAmbient(sound: AmbientSound) {
        if (TimerStateHolder.state.value.isActiveSession) return
        val prefs = uiState.value.preferences
        audioEngine.setAmbientVolume(prefs.ambientVolume)
        audioEngine.setAmbientSpeakerOptimization(prefs.ambientSpeakerOptimization)
        audioEngine.setAmbientBreathModulation(
            enabled = prefs.ambientBreathModulation,
            cadence = prefs.breathCadence,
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

    fun setGentleBellOnset(enabled: Boolean) {
        audioEngine.setGentleBellOnset(enabled)
        viewModelScope.launch {
            prefsRepo.setGentleBellOnset(enabled)
        }
    }

    fun setUseAlarmAudioStream(enabled: Boolean) {
        audioEngine.setUseAlarmAudioStream(enabled)
        viewModelScope.launch {
            prefsRepo.setUseAlarmAudioStream(enabled)
        }
    }

    fun setOpenSessionWakeLockCapHours(hours: Int) {
        viewModelScope.launch {
            prefsRepo.setOpenSessionWakeLockCapHours(hours)
        }
    }

    fun setAmbientBreathModulation(enabled: Boolean) {
        val prefs = uiState.value.preferences
        audioEngine.setAmbientBreathModulation(
            enabled = enabled,
            cadence = prefs.breathCadence,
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
                    val updated = openSession.copy(warmupSec = warmupSec).sanitized()
                    repository.savePreset(updated)
                    prefsRepo.setActivePresetId(updated.id)
                    TimerStateHolder.syncIdlePreset(updated, currentPrefs.breathCadence)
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
                        breathCycleCount = 0,
                    ).sanitized()
                    repository.savePreset(updated)
                    prefsRepo.setActivePresetId(updated.id)
                    TimerStateHolder.syncIdlePreset(updated, currentPrefs.breathCadence)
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

    fun setQuietPostSitClose(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setQuietPostSitClose(enabled)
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

    fun setConsistencyDisplayMode(mode: ConsistencyDisplayMode) {
        viewModelScope.launch {
            prefsRepo.setConsistencyDisplayMode(mode)
            StillnessWidgetUpdater.updateAllAsync(app)
        }
    }

    fun setWeeklyGraceDays(days: Int) {
        viewModelScope.launch {
            prefsRepo.setWeeklyGraceDays(days)
            StillnessWidgetUpdater.updateAllAsync(app)
        }
    }

    fun setBreathPacerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setBreathPacerEnabled(enabled)
        }
    }

    fun setBreathCadence(cadence: BreathCadence) {
        val safe = cadence.sanitized()
        val prefs = uiState.value.preferences
        audioEngine.setAmbientBreathModulation(
            enabled = prefs.ambientBreathModulation,
            cadence = safe,
        )
        viewModelScope.launch {
            prefsRepo.setBreathCadenceTenths(safe)
        }
    }

    fun setBreathCadence(
        inhaleSec: Int,
        exhaleSec: Int,
        holdInSec: Int = uiState.value.preferences.breathHoldInSec,
        holdOutSec: Int = uiState.value.preferences.breathHoldOutSec,
    ) {
        setBreathCadence(
            BreathCadence(
                inhaleTenths = inhaleSec * 10,
                inhaleTopUpTenths = 0,
                holdInTenths = holdInSec * 10,
                exhaleTenths = exhaleSec * 10,
                holdOutTenths = holdOutSec * 10,
            )
        )
    }

    fun applyBreathPreset(preset: BreathPreset) {
        setBreathCadence(preset.cadence)
    }

    fun setBreathHapticCuesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setBreathHapticCuesEnabled(enabled)
        }
    }

    fun setBreathHarmonicToneEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setBreathHarmonicToneEnabled(enabled)
        }
    }

    // --- Custom Practice Tags ---

    fun addCustomPracticeTag(rawTag: String) {
        viewModelScope.launch {
            val added = prefsRepo.addCustomPracticeTag(rawTag)
            if (added != null) {
                statusMessage.value = "Tag \"$added\" saved"
            }
        }
    }

    fun removeCustomPracticeTag(tag: String) {
        viewModelScope.launch {
            prefsRepo.removeCustomPracticeTag(tag)
            statusMessage.value = "Tag \"$tag\" removed"
        }
    }

    // --- Quote Sanctuary ---

    fun toggleFavoriteQuote(quote: SanctuaryQuote) {
        viewModelScope.launch {
            if (quote.isPersonal && quote.personalId != null) {
                val current = uiState.value.personalQuotes.firstOrNull { it.id == quote.personalId }
                val next = !(current?.isFavorite ?: false)
                repository.setPersonalQuoteFavorite(quote.personalId, next)
                statusMessage.value = if (next) "Saved to Favorites" else "Removed from Favorites"
            } else {
                val nowFav = prefsRepo.toggleFavoriteBuiltInQuote(quote.key)
                statusMessage.value = if (nowFav) "Saved to Favorites" else "Removed from Favorites"
            }
            StillnessWidgetUpdater.updateAllAsync(app)
        }
    }

    fun togglePinQuote(quote: SanctuaryQuote) {
        viewModelScope.launch {
            val currentlyPinned = uiState.value.preferences.pinnedQuoteKey == quote.key
            prefsRepo.setPinnedQuoteKey(if (currentlyPinned) null else quote.key)
            StillnessWidgetUpdater.updateAllAsync(app)
            statusMessage.value = if (currentlyPinned) {
                "Quote unpinned — daily rotation resumed"
            } else {
                "Pinned to Timer & Home Widget"
            }
        }
    }

    fun clearPinnedQuote() {
        viewModelScope.launch {
            prefsRepo.setPinnedQuoteKey(null)
            StillnessWidgetUpdater.updateAllAsync(app)
            statusMessage.value = "Quote unpinned"
        }
    }

    fun setQuoteSourceMode(mode: QuoteSourceMode) {
        viewModelScope.launch {
            prefsRepo.setQuoteSourceMode(mode)
            StillnessWidgetUpdater.updateAllAsync(app)
        }
    }

    fun savePersonalQuote(
        id: Long = 0L,
        text: String,
        source: String,
        isFavorite: Boolean = true,
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        val cleanSource = source.trim()
        viewModelScope.launch {
            val existing = if (id != 0L) uiState.value.personalQuotes.firstOrNull { it.id == id } else null
            repository.savePersonalQuote(
                PersonalQuote(
                    id = id,
                    text = cleanText,
                    source = cleanSource,
                    isFavorite = isFavorite,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                )
            )
            StillnessWidgetUpdater.updateAllAsync(app)
            statusMessage.value = if (id == 0L) "Personal quote saved" else "Personal quote updated"
        }
    }

    fun deletePersonalQuote(id: Long) {
        viewModelScope.launch {
            val key = QuoteResolver.personalKey(id)
            if (uiState.value.preferences.pinnedQuoteKey == key) {
                prefsRepo.setPinnedQuoteKey(null)
            }
            repository.deletePersonalQuote(id)
            StillnessWidgetUpdater.updateAllAsync(app)
            statusMessage.value = "Personal quote removed"
        }
    }

    // --- Retreat Rhythm Mode ---

    fun startRetreatFromTemplate(template: RetreatTemplate) {
        viewModelScope.launch {
            val existing = repository.getAllRetreatPlansOnce()
                .firstOrNull { it.name.equals(template.title, ignoreCase = true) }
            val plan = existing?.copy(
                blocksJson = RetreatBlockCodec.encode(template.blocks),
            ) ?: RetreatPlan(
                name = template.title,
                blocksJson = RetreatBlockCodec.encode(template.blocks),
            )
            repository.activateRetreatPlan(plan)
            statusMessage.value = "${template.title} retreat begun"
        }
    }

    fun startRetreatPlan(plan: RetreatPlan) {
        viewModelScope.launch {
            repository.activateRetreatPlan(plan)
            statusMessage.value = "${plan.name} retreat begun"
        }
    }

    fun saveRetreatPlan(plan: RetreatPlan) {
        val cleanName = plan.name.trim().ifBlank { "Custom Retreat" }
        val blocks = plan.blocks
        if (blocks.isEmpty()) return
        viewModelScope.launch {
            repository.saveRetreatPlan(
                plan.copy(
                    name = cleanName,
                    blocksJson = RetreatBlockCodec.encode(blocks),
                )
            )
            statusMessage.value = "Saved \"$cleanName\""
        }
    }

    fun deleteRetreatPlan(planId: Long) {
        viewModelScope.launch {
            repository.deleteRetreatPlan(planId)
            statusMessage.value = "Retreat plan removed"
        }
    }

    fun launchRetreatBlock(plan: RetreatPlan, blockIndex: Int) {
        if (TimerStateHolder.state.value.isActiveSession) {
            statusMessage.value = "A session is already in progress"
            return
        }
        val blocks = plan.blocks
        val block = blocks.getOrNull(blockIndex) ?: return
        audioEngine.stopPreviewAmbient()
        val presetId = block.presetId ?: uiState.value.activePreset.id
        viewModelScope.launch {
            repository.setActiveRetreatBlockIndex(plan.id, blockIndex)
            MeditationTimerService.start(
                context = app,
                presetId = presetId,
                durationOverrideSec = block.durationSec,
                forceDurationOverride = true,
                retreatPlanId = plan.id,
                retreatBlockIndex = blockIndex,
                retreatBlockLabel = block.label,
                retreatIsBreak = block.kind == RetreatBlockKind.BREAK,
                retreatBellId = block.bellSoundId,
                retreatAmbientId = block.ambientSoundId,
                retreatPreserveStages = block.presetId != null,
            )
        }
    }

    fun markRetreatBlockDone(planId: Long, blockIndex: Int) {
        viewModelScope.launch {
            val updated = repository.completeRetreatBlock(planId, blockIndex)
            if (updated != null && !updated.isActive) {
                statusMessage.value = "Retreat complete — deep peace"
            }
        }
    }

    fun selectRetreatBlock(planId: Long, blockIndex: Int) {
        viewModelScope.launch {
            repository.setActiveRetreatBlockIndex(planId, blockIndex)
        }
    }

    fun endActiveRetreat() {
        viewModelScope.launch {
            repository.endActiveRetreat()
            statusMessage.value = "Retreat ended"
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
                    randomEnabled = prefs.mindfulnessBellRandomEnabled,
                    randomCountPerDay = prefs.mindfulnessBellRandomCountPerDay,
                )
            } else {
                mindfulnessBellScheduler.cancel()
            }
        }
    }

    fun setMindfulnessBellIntervalMin(intervalMin: Int) {
        viewModelScope.launch {
            prefsRepo.setMindfulnessBellIntervalMin(intervalMin)
            prefsRepo.setMindfulnessBellRandomMode(enabled = false)
            val prefs = prefsRepo.getPreferencesOnce()
            if (prefs.mindfulnessBellEnabled) {
                mindfulnessBellScheduler.scheduleNext(
                    intervalMin = prefs.mindfulnessBellIntervalMin,
                    startHour = prefs.mindfulnessBellStartHour,
                    endHour = prefs.mindfulnessBellEndHour,
                    randomEnabled = false,
                    randomCountPerDay = prefs.mindfulnessBellRandomCountPerDay,
                )
            }
        }
    }

    fun setMindfulnessBellRandomMode(enabled: Boolean, countPerDay: Int? = null) {
        viewModelScope.launch {
            prefsRepo.setMindfulnessBellRandomMode(enabled = enabled, countPerDay = countPerDay)
            val prefs = prefsRepo.getPreferencesOnce()
            if (prefs.mindfulnessBellEnabled) {
                mindfulnessBellScheduler.scheduleNext(
                    intervalMin = prefs.mindfulnessBellIntervalMin,
                    startHour = prefs.mindfulnessBellStartHour,
                    endHour = prefs.mindfulnessBellEndHour,
                    randomEnabled = prefs.mindfulnessBellRandomEnabled,
                    randomCountPerDay = prefs.mindfulnessBellRandomCountPerDay,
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
                    randomEnabled = prefs.mindfulnessBellRandomEnabled,
                    randomCountPerDay = prefs.mindfulnessBellRandomCountPerDay,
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

    fun setReminderRoutineAnchor(anchor: String) {
        viewModelScope.launch {
            prefsRepo.setReminderRoutineAnchor(anchor)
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
        affectTag: String = "",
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
                affectTag = AffectStates.sanitize(affectTag),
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
        affectTag: String = session.affectTag,
    ) {
        val safeSec = durationMinutes?.let { it.coerceIn(1, 360) * 60 } ?: session.durationSeconds
        val cleanLabel = presetName.trim().ifBlank { session.presetName }
        viewModelScope.launch {
            val updated = session.copy(
                durationSeconds = safeSec,
                presetName = cleanLabel,
                notes = notes.trim(),
                tags = PracticeTags.encode(tags),
                affectTag = AffectStates.sanitize(affectTag),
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
            val personalQuotes = repository.getAllPersonalQuotesOnce()
            val retreatPlans = repository.getAllRetreatPlansOnce()
            val result = backupManager.exportJson(
                uri = uri,
                sessions = sessions,
                presets = presets,
                preferences = prefs,
                personalQuotes = personalQuotes,
                retreatPlans = retreatPlans,
            )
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
            val existingQuotes = repository.getAllPersonalQuotesOnce()
            val existingRetreats = repository.getAllRetreatPlansOnce()
            val result = backupManager.parseImportFile(
                uri = uri,
                existingSessions = existingSessions,
                existingPresets = existingPresets,
                existingPersonalQuotes = existingQuotes,
                existingRetreatPlans = existingRetreats,
            )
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
                    if (parsed.personalQuotesToInsert.isNotEmpty()) {
                        parsed.personalQuotesToInsert.forEach { quote ->
                            repository.savePersonalQuote(quote)
                        }
                        shouldRefreshWidgets = true
                    }
                    if (parsed.retreatPlansToInsert.isNotEmpty()) {
                        val availablePresets = repository.getAllPresetsOnce()
                        parsed.retreatPlansToInsert.forEach { plan ->
                            val names = parsed.retreatBlockPresetNames[plan.name.trim().lowercase()]
                                .orEmpty()
                            val remapped = BackupManager.remapRetreatPlanPresetIds(
                                plan = plan,
                                blockPresetNames = names,
                                availablePresets = availablePresets,
                            )
                            repository.saveRetreatPlan(remapped)
                        }
                    }
                    if (parsed.preferences != null) {
                        val allPersonalAfterImport = repository.getAllPersonalQuotesOnce()
                        val remappedPinnedKey = BackupManager.resolveRestoredPinnedQuoteKey(
                            restored = parsed.preferences,
                            availablePersonalQuotes = allPersonalAfterImport,
                        )
                        prefsRepo.restoreFromBackup(
                            parsed.preferences.copy(pinnedQuoteKey = remappedPinnedKey)
                        )
                        val updatedPrefs = prefsRepo.getPreferencesOnce()
                        audioEngine.setBellVolume(updatedPrefs.bellVolume)
                        audioEngine.setGentleBellOnset(updatedPrefs.gentleBellOnset)
                        audioEngine.setUseAlarmAudioStream(updatedPrefs.useAlarmAudioStream)
                        audioEngine.setAmbientVolume(updatedPrefs.ambientVolume)
                        audioEngine.setAmbientSpeakerOptimization(updatedPrefs.ambientSpeakerOptimization)
                        audioEngine.setAmbientBreathModulation(
                            enabled = updatedPrefs.ambientBreathModulation,
                            cadence = updatedPrefs.breathCadence,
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
                                randomEnabled = updatedPrefs.mindfulnessBellRandomEnabled,
                                randomCountPerDay = updatedPrefs.mindfulnessBellRandomCountPerDay,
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
                        if (s.importedPersonalQuotes > 0) add("${s.importedPersonalQuotes} quotes")
                        if (s.importedRetreatPlans > 0) add("${s.importedRetreatPlans} retreats")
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
        ): MeditationPreset {
            if (command.presetId != null) {
                return allPresets.firstOrNull { it.id == command.presetId } ?: activePreset
            }
            if (command.openSession) {
                return allPresets.firstOrNull { it.isFreeSit } ?: activePreset
            }
            val matchedByQuery = command.presetQuery?.let {
                VoiceCommandParser.matchPreset(it, allPresets)
            }
            if (matchedByQuery != null) {
                return matchedByQuery
            }
            if (command.durationSec != null && activePreset.isFreeSit) {
                return allPresets.firstOrNull { !it.isFreeSit } ?: activePreset
            }
            return activePreset
        }
    }
}
