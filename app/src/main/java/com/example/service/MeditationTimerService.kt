package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.StillnessApplication
import com.example.audio.AcousticAudioEngine
import com.example.audio.AmbientSoundSynthesizer
import com.example.audio.AudioRoutingHelper
import com.example.audio.BellSynthesizer
import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.BreathCadence
import com.example.data.model.IntervalMode
import com.example.data.model.PracticeTags
import com.example.data.model.SessionStageCodec
import com.example.data.model.WatchBridgeMode
import com.example.data.stats.StreakCalculator
import com.example.reminder.ReminderScheduler
import com.example.voice.VoiceShortcutPublisher
import com.example.widget.StillnessWidgetUpdater
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MeditationTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var startSessionJob: Job? = null
    private var tickJob: Job? = null
    private var ringOutJob: Job? = null
    private var prefsObserverJob: Job? = null
    private var screenOffRefreshJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wakeLockAcquiredAtRealtime: Long = 0L

    private lateinit var app: StillnessApplication

    private var activePreset: MeditationPreset? = null
    private var basePresetFromDb: MeditationPreset? = null
    private var sessionInitialized: Boolean = false
    private var vibrationFallback: Boolean = true
    private var silentMode: Boolean = false
    private var headphonesOnlyAudio: Boolean = false
    private var headphonesConnected: Boolean = false
    private var dailyGoalSeconds: Int = 10 * 60
    private var autoDndEnabled: Boolean = false
    private var overtimeEnabled: Boolean = false
    private var quietPostSitClose: Boolean = false
    private var pauseOnInterruption: Boolean = true
    private var aodTimerEnabled: Boolean = true
    private var healthConnectEnabled: Boolean = false
    private var watchBridgeMode: WatchBridgeMode = WatchBridgeMode.STANDARD
    private var watchCueOnStart: Boolean = true
    private var watchCueOnInterval: Boolean = true
    private var watchCueOnEnd: Boolean = true
    private var ambientFadeOutSec: Int = 30
    private var ambientAutoStopMin: Int = 0
    private var ambientAutoStopped: Boolean = false
    private var currentActiveAmbient: AmbientSound = AmbientSound.SILENCE
    private var breathPacerGlobalEnabled: Boolean = false
    private var breathCadence: BreathCadence = BreathCadence()
    private var breathHapticCuesEnabled: Boolean = false
    private var breathHarmonicToneEnabled: Boolean = false
    private var gentleBellOnset: Boolean = true
    private var useAlarmAudioStream: Boolean = false
    private var openSessionWakeLockCapHours: Int = 4
    private var weeklyGraceDays: Int = 1
    private var lastBreathTransitionIndex: Long = -1L
    private var activeRetreatPlanId: Long? = null
    private var activeRetreatBlockIndex: Int = -1
    private var activeRetreatIsBreak: Boolean = false

    private var sessionStartedRealtime: Long = 0L
    private var wakeLockCapReached: Boolean = false
    private var phaseEndRealtime: Long = 0L
    private var pausedRemainingMillis: Long = 0L
    private var freeSitSegmentStartRealtime: Long = 0L
    private var freeSitAccumulatedMillis: Long = 0L
    private var openEndedStageSegmentStartRealtime: Long = 0L
    private var openEndedStageAccumulatedMillis: Long = 0L
    private var inOpenEndedFinalStage: Boolean = false
    private var overtimeSegmentStartRealtime: Long = 0L
    private var overtimeAccumulatedMillis: Long = 0L
    private var wasPausedInWarmup: Boolean = false
    private var wasPausedInOvertime: Boolean = false
    private var wasPausedInCooloff: Boolean = false
    private var sessionStartWallMillis: Long = 0L
    private var firedIntervals = mutableSetOf<Int>()
    private var preEndBellFired: Boolean = false
    private var activeStageBoundaries: Set<Int> = emptySet()
    private var lastStageIndex: Int = 0
    private var nextFreeSitRandomChimeSec: Int = 0
    private var lastNotificationSec: Long = -1L
    private var lastAodProgressBucket: Int = -1
    private var notifiedCanFinish: Boolean = false

    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var mediaSession: MediaSession? = null
    private var hasAudioFocus: Boolean = false
    private var autoResumeOnFocusGain: Boolean = false
    private var noisyReceiverRegistered: Boolean = false
    private var screenStateReceiverRegistered: Boolean = false
    private var audioDeviceCallbackRegistered: Boolean = false

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            serviceScope.launch { updateHeadphoneRoutingState() }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            serviceScope.launch { updateHeadphoneRoutingState() }
        }
    }

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        serviceScope.launch {
            handleAudioFocusChange(focusChange)
        }
    }

    private val noisyAudioReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != AudioManager.ACTION_AUDIO_BECOMING_NOISY) return
            serviceScope.launch {
                val phase = TimerStateHolder.state.value.phase
                if (!isEffectivelySilent() && (phase == TimerPhase.RUNNING || phase == TimerPhase.WARMUP || phase == TimerPhase.COOLOFF || phase == TimerPhase.OVERTIME)) {
                    autoResumeOnFocusGain = false
                    app.audioEngine.fadeOutBells()
                    app.audioEngine.stopAmbient()
                    if (!headphonesOnlyAudio) {
                        pauseSession(pausedByInterruption = true)
                    }
                }
            }
        }
    }

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    screenOffRefreshJob?.cancel()
                    screenOffRefreshJob = null
                }
                Intent.ACTION_SCREEN_OFF -> {
                    if (!sessionInitialized || !aodTimerEnabled || !TimerStateHolder.state.value.isActiveSession) {
                        return
                    }
                    // Refresh the ongoing notification silently right as the screen turns off so
                    // the chronometer stays anchored across unlock -> re-lock cycles without
                    // triggering a delayed full-color ambient pulse on AOD.
                    screenOffRefreshJob?.cancel()
                    screenOffRefreshJob = serviceScope.launch {
                        if (sessionInitialized && aodTimerEnabled && TimerStateHolder.state.value.isActiveSession) {
                            postActiveNotificationForCurrentState()
                        }
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        app = application as StillnessApplication
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        headphonesConnected = audioManager?.let { AudioRoutingHelper.isHeadphonesConnected(it) } ?: false
        audioDeviceCallbackRegistered = runCatching {
            audioManager?.registerAudioDeviceCallback(
                audioDeviceCallback,
                Handler(Looper.getMainLooper()),
            )
            audioManager != null
        }.getOrDefault(false)
        ensureNotificationChannel()
        noisyReceiverRegistered = runCatching {
            ContextCompat.registerReceiver(
                this,
                noisyAudioReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            true
        }.getOrDefault(false)
        screenStateReceiverRegistered = runCatching {
            val screenFilter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(
                this,
                screenStateReceiver,
                screenFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            true
        }.getOrDefault(false)
        observePreferencesMidSession()
    }

    private fun updateHeadphoneRoutingState() {
        val am = audioManager ?: return
        val prevEffectiveSilent = isEffectivelySilent()
        headphonesConnected = AudioRoutingHelper.isHeadphonesConnected(am)
        app.audioEngine.refreshOutputRouting()
        val nowEffectiveSilent = isEffectivelySilent()
        if (!sessionInitialized || !TimerStateHolder.state.value.isActiveSession) return
        val preset = activePreset ?: return
        val currentPhase = TimerStateHolder.state.value.phase
        if (nowEffectiveSilent != prevEffectiveSilent) {
            if (nowEffectiveSilent) {
                app.audioEngine.fadeOutBells()
            }
            syncSessionAudioStream(preset, lastStageIndex, currentPhase)
        }
    }

    private fun syncSessionAudioStream(
        preset: MeditationPreset,
        stageIndex: Int,
        phase: TimerPhase,
    ) {
        val harmonicOn = !isEffectivelySilent() &&
            breathHarmonicToneEnabled &&
            resolveStageBreathEnabled(preset, stageIndex) &&
            (phase == TimerPhase.RUNNING || phase == TimerPhase.WARMUP)
        app.audioEngine.setBreathHarmonicTone(harmonicOn, breathCadence)

        when (phase) {
            TimerPhase.RUNNING -> {
                val effectiveAmbient = if (isEffectivelySilent() || ambientAutoStopped) {
                    AmbientSound.SILENCE
                } else {
                    currentActiveAmbient
                }
                // Keep ultra-low-power AudioTrack pipeline open even in silence so Android OEM Doze
                // does not suspend the mediaPlayback foreground timer mid-sit.
                app.audioEngine.startAmbient(effectiveAmbient, keepAliveInSilence = true)
            }
            TimerPhase.WARMUP -> {
                if (harmonicOn) {
                    app.audioEngine.startAmbient(AmbientSound.SILENCE, keepAliveInSilence = true)
                } else {
                    app.audioEngine.stopAmbient()
                }
            }
            else -> {
                app.audioEngine.stopAmbient()
            }
        }
    }

    private fun resolveStageAmbient(preset: MeditationPreset, stageIndex: Int): AmbientSound {
        return preset.stages.getOrNull(stageIndex)?.ambientSoundOverride ?: preset.ambientSoundEnum
    }

    private fun resolveStageBreathEnabled(preset: MeditationPreset, stageIndex: Int): Boolean {
        if (activeRetreatIsBreak) return false
        if (preset.hasBreathCycleTarget) return true
        val stageOverride = preset.stages.getOrNull(stageIndex)?.breathPacerEnabled
        return BreathCadence.resolveEffectiveEnabled(
            globalEnabled = breathPacerGlobalEnabled,
            profileOverride = preset.breathPacerEnabled,
            stageOverride = stageOverride,
        )
    }

    private fun maybeTriggerBreathHaptic(preset: MeditationPreset, stageIndex: Int, phaseElapsedMs: Long) {
        if (!breathHapticCuesEnabled || !resolveStageBreathEnabled(preset, stageIndex)) {
            if (lastBreathTransitionIndex >= 0L) {
                app.audioEngine.cancelBreathHaptic()
            }
            lastBreathTransitionIndex = -1L
            return
        }
        val sample = breathCadence.evaluateAt(phaseElapsedMs)
        if (lastBreathTransitionIndex < 0L) {
            lastBreathTransitionIndex = sample.transitionIndex
            return
        }
        if (sample.transitionIndex != lastBreathTransitionIndex) {
            lastBreathTransitionIndex = sample.transitionIndex
            app.audioEngine.triggerBreathPhaseHaptic(
                phase = sample.phase,
                phaseDurationMs = sample.phaseDurationMs,
                isCyclicSigh = breathCadence.isCyclicSigh,
            )
        }
    }

    private fun observePreferencesMidSession() {
        prefsObserverJob?.cancel()
        prefsObserverJob = serviceScope.launch {
            app.preferencesRepository.preferencesFlow.collect { prefs ->
                if (!sessionInitialized || !TimerStateHolder.state.value.isActiveSession) return@collect
                val preset = activePreset ?: return@collect
                val currentPhase = TimerStateHolder.state.value.phase

                app.audioEngine.setBellVolume(prefs.bellVolume)
                app.audioEngine.setAmbientVolume(prefs.ambientVolume)
                app.audioEngine.setAmbientSpeakerOptimization(prefs.ambientSpeakerOptimization)
                gentleBellOnset = prefs.gentleBellOnset
                useAlarmAudioStream = prefs.useAlarmAudioStream
                openSessionWakeLockCapHours = prefs.openSessionWakeLockCapHours
                weeklyGraceDays = prefs.weeklyGraceDays
                app.audioEngine.setGentleBellOnset(gentleBellOnset)
                app.audioEngine.setUseAlarmAudioStream(useAlarmAudioStream)
                app.audioEngine.setAmbientBreathModulation(
                    enabled = prefs.ambientBreathModulation,
                    cadence = prefs.breathCadence,
                )
                breathPacerGlobalEnabled = prefs.breathPacerEnabled
                breathCadence = prefs.breathCadence
                breathHapticCuesEnabled = prefs.breathHapticCuesEnabled
                breathHarmonicToneEnabled = prefs.breathHarmonicToneEnabled
                ambientFadeOutSec = prefs.ambientFadeOutSec
                ambientAutoStopMin = prefs.ambientAutoStopMin
                vibrationFallback = prefs.vibrationFallback
                overtimeEnabled = if (activeRetreatIsBreak) false else preset.effectiveOvertime(prefs.overtimeEnabled)
                quietPostSitClose = prefs.quietPostSitClose
                healthConnectEnabled = prefs.healthConnectEnabled
                dailyGoalSeconds = prefs.dailyGoalSeconds

                val prevEffectiveSilent = isEffectivelySilent()
                silentMode = prefs.silentMode
                headphonesOnlyAudio = prefs.headphonesOnlyAudio
                headphonesConnected = audioManager?.let { AudioRoutingHelper.isHeadphonesConnected(it) } ?: false
                app.audioEngine.refreshOutputRouting()
                val nowEffectiveSilent = isEffectivelySilent()
                if (nowEffectiveSilent != prevEffectiveSilent && nowEffectiveSilent) {
                    app.audioEngine.fadeOutBells()
                }
                syncSessionAudioStream(preset, lastStageIndex, currentPhase)

                val prevDnd = autoDndEnabled
                autoDndEnabled = preset.effectiveAutoDnd(prefs.autoDndEnabled)
                if (autoDndEnabled != prevDnd) {
                    if (autoDndEnabled) {
                        app.dndManager.enableDndIfAllowed()
                    } else {
                        app.dndManager.restoreDndIfChanged()
                    }
                }

                val prevPauseOnInt = pauseOnInterruption
                pauseOnInterruption = prefs.pauseOnInterruption
                if (pauseOnInterruption != prevPauseOnInt) {
                    if (pauseOnInterruption && currentPhase != TimerPhase.PAUSED) {
                        requestAudioFocusIfEnabled()
                    } else if (!pauseOnInterruption) {
                        abandonAudioFocus()
                    }
                }

                val prevAod = aodTimerEnabled
                aodTimerEnabled = prefs.aodTimerEnabled
                val prevWatchMode = watchBridgeMode
                watchBridgeMode = prefs.watchBridgeMode
                watchCueOnStart = prefs.watchCueOnStart
                watchCueOnInterval = prefs.watchCueOnInterval
                watchCueOnEnd = prefs.watchCueOnEnd
                if (watchBridgeMode != prevWatchMode) {
                    if (watchBridgeMode == WatchBridgeMode.QUIET_WATCH) {
                        WatchNotificationHelper.cancelWatchCue(this@MeditationTimerService)
                    } else {
                        syncWatchControlsCardForCurrentState()
                    }
                }
                if (aodTimerEnabled != prevAod || watchBridgeMode != prevWatchMode) {
                    lastNotificationSec = -1L
                    lastAodProgressBucket = -1
                    postActiveNotificationForCurrentState()
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val presetId = intent.getLongExtra(EXTRA_PRESET_ID, 1L)
                val durationOverride = intent.getIntExtra(EXTRA_DURATION_SEC, -1)
                val forceDurationOverride = intent.getBooleanExtra(EXTRA_FORCE_DURATION_OVERRIDE, false)
                val retreatPlanId = intent.getLongExtra(EXTRA_RETREAT_PLAN_ID, -1L).takeIf { it > 0L }
                val retreatBlockIndex = intent.getIntExtra(EXTRA_RETREAT_BLOCK_INDEX, -1)
                val retreatLabel = intent.getStringExtra(EXTRA_RETREAT_BLOCK_LABEL)
                val retreatIsBreak = intent.getBooleanExtra(EXTRA_RETREAT_IS_BREAK, false)
                val retreatBellId = intent.getStringExtra(EXTRA_RETREAT_BELL_ID)
                val retreatAmbientId = intent.getStringExtra(EXTRA_RETREAT_AMBIENT_ID)
                val retreatPreserveStages = intent.getBooleanExtra(EXTRA_RETREAT_PRESERVE_STAGES, true)
                startSession(
                    presetId = presetId,
                    durationOverride = durationOverride,
                    forceDurationOverride = forceDurationOverride,
                    retreatPlanId = retreatPlanId,
                    retreatBlockIndex = retreatBlockIndex,
                    retreatLabel = retreatLabel,
                    retreatIsBreak = retreatIsBreak,
                    retreatBellId = retreatBellId,
                    retreatAmbientId = retreatAmbientId,
                    retreatPreserveStages = retreatPreserveStages,
                )
            }
            ACTION_PAUSE -> {
                autoResumeOnFocusGain = false
                pauseSession(pausedByInterruption = false)
            }
            ACTION_RESUME -> resumeSession()
            ACTION_STOP_DISCARD -> stopEarly(logElapsed = false)
            ACTION_STOP_FINISH -> stopEarly(logElapsed = true)
            ACTION_STOP_GROUNDING -> stopForGrounding()
            ACTION_FINISH_OVERTIME -> finishOvertime()
            ACTION_STRIKE_BELL -> strikeManualBell()
            ACTION_REFRESH_NOTIFICATION -> refreshActiveNotificationFromPrefs()
        }
        return START_NOT_STICKY
    }

    private fun startSession(
        presetId: Long,
        durationOverride: Int,
        forceDurationOverride: Boolean = false,
        retreatPlanId: Long? = null,
        retreatBlockIndex: Int = -1,
        retreatLabel: String? = null,
        retreatIsBreak: Boolean = false,
        retreatBellId: String? = null,
        retreatAmbientId: String? = null,
        retreatPreserveStages: Boolean = true,
    ) {
        startSessionJob?.cancel()
        tickJob?.cancel()
        ringOutJob?.cancel()
        ringOutJob = null
        screenOffRefreshJob?.cancel()
        screenOffRefreshJob = null
        sessionInitialized = false
        app.audioEngine.fadeOutBells()
        app.audioEngine.stopAmbient()
        WatchNotificationHelper.cancelWatchCue(this)
        firedIntervals.clear()
        preEndBellFired = false
        lastNotificationSec = -1L
        lastAodProgressBucket = -1
        notifiedCanFinish = false
        autoResumeOnFocusGain = false
        lastBreathTransitionIndex = -1L
        activeRetreatPlanId = retreatPlanId
        activeRetreatBlockIndex = retreatBlockIndex
        activeRetreatIsBreak = retreatIsBreak

        // Promote to foreground synchronously before any async DataStore/Room I/O
        // so Android 12+ never throws ForegroundServiceDidNotStartInTimeException.
        startForegroundCompat(
            buildNotification(
                NotificationTimerSpec(
                    title = getString(R.string.app_short_name),
                    text = "Preparing session",
                    isPaused = false,
                )
            )
        )

        startSessionJob = serviceScope.launch {
            // Programmatically dismiss any pending daily reminder notification (e.g., when launched
            // from its "Begin [Preset]" action button) without triggering its swipe deleteIntent.
            (getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                ?.cancel(ReminderScheduler.NOTIFICATION_ID)
            val prefs = app.preferencesRepository.getPreferencesOnce()
            // Sitting resets any consecutive daily reminder dismissal streak
            if (prefs.reminderConsecutiveDismissals > 0) {
                app.preferencesRepository.resetReminderDismissalBackoff()
            }
            val presetFromDb = app.repository.getPresetById(presetId)
                ?: app.repository.getAllPresetsOnce().firstOrNull()
                ?: MeditationPreset(name = "Morning Practice", durationSec = 20 * 60)

            val applyForcedOverride = forceDurationOverride && durationOverride >= 0
            val effectiveDuration = when {
                applyForcedOverride -> durationOverride
                presetFromDb.hasStages -> presetFromDb.effectiveDurationSec
                presetFromDb.hasBreathCycleTarget -> presetFromDb.resolvedDurationSec(prefs.breathCadence)
                durationOverride >= 0 -> durationOverride
                else -> presetFromDb.durationSec
            }
            val preserveMultiStage = !retreatIsBreak &&
                retreatPreserveStages &&
                presetFromDb.hasStages &&
                effectiveDuration == presetFromDb.effectiveDurationSec
            val keepCycleTarget = !retreatIsBreak &&
                !applyForcedOverride &&
                presetFromDb.hasBreathCycleTarget
            var preset = if (applyForcedOverride && !preserveMultiStage) {
                presetFromDb.copy(
                    durationSec = effectiveDuration,
                    stagesJson = "",
                    breathCycleCount = 0,
                ).sanitized()
            } else {
                presetFromDb.copy(
                    durationSec = effectiveDuration,
                    breathCycleCount = if (keepCycleTarget) presetFromDb.breathCycleCount else 0,
                ).sanitized()
            }
            if (retreatPlanId != null && retreatBlockIndex >= 0) {
                val safeLabel = retreatLabel?.trim().takeUnless { it.isNullOrEmpty() } ?: preset.name
                val bellOverride = retreatBellId?.takeIf { id -> BellSound.entries.any { it.id == id } }
                val ambientOverride = retreatAmbientId?.takeIf { id -> AmbientSound.entries.any { it.id == id } }
                preset = preset.copy(
                    name = safeLabel,
                    warmupSec = if (retreatIsBreak) 0 else preset.warmupSec,
                    cooldownSec = if (retreatIsBreak) 0 else preset.cooldownSec,
                    startBell = bellOverride ?: preset.startBell,
                    endBell = bellOverride ?: if (retreatIsBreak) BellSound.CHIME.id else preset.endBell,
                    endBellStrikes = if (retreatIsBreak) 1 else preset.endBellStrikes,
                    ambientSound = ambientOverride ?: if (retreatIsBreak) AmbientSound.SILENCE.id else preset.ambientSound,
                    intervalMode = if (retreatIsBreak) IntervalMode.OFF.id else preset.intervalMode,
                    preEndBellSec = if (retreatIsBreak) 0 else preset.preEndBellSec,
                    breathCycleCount = if (retreatIsBreak) 0 else preset.breathCycleCount,
                ).sanitized()
            }
            val stages = preset.stages

            basePresetFromDb = presetFromDb
            activePreset = preset
            if (retreatPlanId == null) {
                VoiceShortcutPublisher.reportProfileStarted(this@MeditationTimerService, preset.id)
            }
            activeStageBoundaries = SessionStageCodec.transitionBoundariesSec(stages).toSet()
            lastStageIndex = 0
            currentActiveAmbient = resolveStageAmbient(preset, 0)
            breathPacerGlobalEnabled = prefs.breathPacerEnabled
            breathCadence = prefs.breathCadence
            breathHapticCuesEnabled = prefs.breathHapticCuesEnabled
            breathHarmonicToneEnabled = prefs.breathHarmonicToneEnabled
            gentleBellOnset = prefs.gentleBellOnset
            useAlarmAudioStream = prefs.useAlarmAudioStream
            openSessionWakeLockCapHours = prefs.openSessionWakeLockCapHours
            weeklyGraceDays = prefs.weeklyGraceDays
            nextFreeSitRandomChimeSec = 0
            freeSitAccumulatedMillis = 0L
            freeSitSegmentStartRealtime = 0L
            openEndedStageAccumulatedMillis = 0L
            openEndedStageSegmentStartRealtime = 0L
            inOpenEndedFinalStage = false
            overtimeAccumulatedMillis = 0L
            overtimeSegmentStartRealtime = 0L
            wasPausedInWarmup = false
            wasPausedInOvertime = false
            wasPausedInCooloff = false
            sessionStartedRealtime = SystemClock.elapsedRealtime()
            wakeLockCapReached = false
            vibrationFallback = prefs.vibrationFallback
            silentMode = prefs.silentMode
            headphonesOnlyAudio = prefs.headphonesOnlyAudio
            headphonesConnected = audioManager?.let { AudioRoutingHelper.isHeadphonesConnected(it) } ?: false
            dailyGoalSeconds = prefs.dailyGoalSeconds
            autoDndEnabled = if (retreatIsBreak) false else preset.effectiveAutoDnd(prefs.autoDndEnabled)
            overtimeEnabled = if (retreatIsBreak) false else preset.effectiveOvertime(prefs.overtimeEnabled)
            quietPostSitClose = prefs.quietPostSitClose
            pauseOnInterruption = prefs.pauseOnInterruption
            aodTimerEnabled = prefs.aodTimerEnabled
            healthConnectEnabled = prefs.healthConnectEnabled
            watchBridgeMode = prefs.watchBridgeMode
            watchCueOnStart = prefs.watchCueOnStart
            watchCueOnInterval = prefs.watchCueOnInterval
            watchCueOnEnd = prefs.watchCueOnEnd
            ambientFadeOutSec = prefs.ambientFadeOutSec
            ambientAutoStopMin = prefs.ambientAutoStopMin
            ambientAutoStopped = false
            app.audioEngine.refreshOutputRouting()
            app.audioEngine.setBellVolume(prefs.bellVolume)
            app.audioEngine.setGentleBellOnset(gentleBellOnset)
            app.audioEngine.setUseAlarmAudioStream(useAlarmAudioStream)
            app.audioEngine.setAmbientVolume(prefs.ambientVolume)
            app.audioEngine.setAmbientSpeakerOptimization(prefs.ambientSpeakerOptimization)
            app.audioEngine.setAmbientBreathModulation(
                enabled = prefs.ambientBreathModulation,
                cadence = prefs.breathCadence,
            )
            app.audioEngine.setAmbientDucked(false)
            app.audioEngine.setAmbientEndingFade(1.0f)

            if (autoDndEnabled) {
                app.dndManager.enableDndIfAllowed()
            }

            requestAudioFocusIfEnabled()
            acquireWakeLock()
            activateMediaSession(preset)
            sessionInitialized = true

            val milestones = TimerStateHolder.computeIntervalMilestones(
                durationSec = preset.durationSec,
                mode = preset.intervalModeEnum,
                intervalSec = preset.intervalSec,
                stages = stages,
            )

            sessionStartWallMillis = System.currentTimeMillis()

            val initialSpec = when {
                preset.warmupSec > 0 -> NotificationTimerSpec(
                    title = preset.name,
                    text = if (aodTimerEnabled) "Preparing to practice" else "Prepare · ${preset.warmupSec}s",
                    isPaused = false,
                    chronometerBaseWallMs = System.currentTimeMillis() + preset.warmupSec * 1000L,
                    chronometerCountDown = true,
                )
                preset.isFreeSit -> NotificationTimerSpec(
                    title = preset.name,
                    text = if (aodTimerEnabled) "Open session · Mindfulness" else "Open session · 00:00",
                    isPaused = false,
                    chronometerBaseWallMs = System.currentTimeMillis(),
                    chronometerCountDown = false,
                )
                else -> NotificationTimerSpec(
                    title = preset.name,
                    text = timedNotificationText(preset, preset.durationSec * 1000L, 0, aodTimerEnabled),
                    isPaused = false,
                    chronometerBaseWallMs = System.currentTimeMillis() + preset.durationSec * 1000L,
                    chronometerCountDown = true,
                    progressMax = preset.durationSec,
                    progressCurrent = 0,
                )
            }
            startForegroundCompat(buildNotification(initialSpec))

            if (preset.warmupSec > 0) {
                val warmupMs = preset.warmupSec * 1000L
                phaseEndRealtime = SystemClock.elapsedRealtime() + warmupMs
                TimerStateHolder.update {
                    TimerSnapshot(
                        phase = TimerPhase.WARMUP,
                        presetId = preset.id,
                        presetName = preset.name,
                        totalDurationSec = preset.durationSec,
                        warmupTotalSec = preset.warmupSec,
                        cooldownTotalSec = preset.cooldownSec,
                        remainingMillis = preset.durationSec.coerceAtLeast(0) * 1000L,
                        warmupRemainingMillis = warmupMs,
                        cooldownRemainingMillis = preset.cooldownSec * 1000L,
                        elapsedMillis = 0L,
                        elapsedMeditationSec = 0,
                        intervalMilestonesSec = milestones,
                        stages = stages,
                        currentStageIndex = 0,
                        stageRemainingMillis = (stages.firstOrNull()?.durationSec?.coerceAtLeast(0) ?: 0) * 1000L,
                        inOpenEndedFinalStage = false,
                        openingText = preset.openingText,
                        closingText = preset.closingText,
                        sessionStartWallMillis = sessionStartWallMillis,
                        activeAmbientSoundId = currentActiveAmbient.id,
                        stageBreathPacerOverride = if (preset.hasBreathCycleTarget) true else stages.firstOrNull()?.breathPacerEnabled,
                        retreatPlanId = activeRetreatPlanId,
                        retreatBlockIndex = activeRetreatBlockIndex,
                        isRetreatBreak = activeRetreatIsBreak,
                        keepScreenAwakeOverride = if (activeRetreatIsBreak) null else preset.keepScreenAwake,
                        targetBreathCycles = if (preset.hasBreathCycleTarget) preset.breathCycleCount else 0,
                    )
                }
                syncSessionAudioStream(preset, 0, TimerPhase.WARMUP)
                updateMediaSessionState(TimerPhase.WARMUP, elapsedMs = 0L)
                if (WatchNotificationHelper.shouldBridgeSessionNotification(watchBridgeMode)) {
                    syncWatchControlsCardForCurrentState()
                }
                startTickLoop(inWarmup = true)
                StillnessTileService.requestRefresh(this@MeditationTimerService)
            } else {
                beginMainMeditation(preset, milestones)
            }
        }
    }

    private fun beginMainMeditation(preset: MeditationPreset, milestones: List<Int>) {
        sessionStartWallMillis = System.currentTimeMillis()
        val totalMs = preset.durationSec.coerceAtLeast(0) * 1000L
        val nowRealtime = SystemClock.elapsedRealtime()
        val stages = preset.stages
        lastStageIndex = 0
        lastBreathTransitionIndex = -1L
        ambientAutoStopped = false
        currentActiveAmbient = resolveStageAmbient(preset, 0)
        app.audioEngine.setAmbientEndingFade(1.0f)
        if (preset.isFreeSit) {
            freeSitAccumulatedMillis = 0L
            freeSitSegmentStartRealtime = nowRealtime
            nextFreeSitRandomChimeSec = if (preset.intervalModeEnum == IntervalMode.RANDOM) {
                scheduleNextRandomIntervalSec(0, preset.intervalSec)
            } else {
                0
            }
        } else {
            phaseEndRealtime = nowRealtime + totalMs
            nextFreeSitRandomChimeSec = 0
        }
        firedIntervals.clear()
        preEndBellFired = false
        notifiedCanFinish = false

        val startSound = effectiveBellSound(preset.startBellEnum)
        val startCueDetail = when {
            activeRetreatIsBreak -> "${preset.name} · ${formatClock(totalMs)}"
            preset.isFreeSit -> "Open session begun"
            preset.hasStages -> "${stages.first().label} · ${formatClock(totalMs)}"
            else -> "Session begun · ${formatClock(totalMs)}"
        }
        val startCuePosted = if (activeRetreatIsBreak) {
            false
        } else {
            dispatchWatchCueIfEnabled(
                event = WatchCueEvent.START,
                preset = preset,
                detail = startCueDetail,
                canFinishAndLog = false,
                chronometerBaseWallMs = if (preset.isFreeSit) sessionStartWallMillis else sessionStartWallMillis + totalMs,
                chronometerCountDown = !preset.isFreeSit,
            )
        }
        if (!activeRetreatIsBreak) {
            app.audioEngine.playBell(
                sound = startSound,
                strikes = preset.startBellStrikes,
                vibrate = !startCuePosted && (isEffectivelySilent() || vibrationFallback || startSound == BellSound.NONE),
                strikeIntervalSec = preset.bellStrikeIntervalSec,
                onStrike = { TimerStateHolder.recordBellPulse() },
            )
        }
        syncSessionAudioStream(preset, 0, TimerPhase.RUNNING)

        TimerStateHolder.update {
            TimerSnapshot(
                phase = TimerPhase.RUNNING,
                presetId = preset.id,
                presetName = preset.name,
                totalDurationSec = preset.durationSec,
                warmupTotalSec = preset.warmupSec,
                cooldownTotalSec = preset.cooldownSec,
                remainingMillis = totalMs,
                warmupRemainingMillis = 0L,
                cooldownRemainingMillis = preset.cooldownSec * 1000L,
                elapsedMillis = 0L,
                overtimeMillis = 0L,
                elapsedMeditationSec = 0,
                pausedByInterruption = false,
                intervalMilestonesSec = milestones,
                stages = stages,
                currentStageIndex = 0,
                stageRemainingMillis = (stages.firstOrNull()?.durationSec?.coerceAtLeast(0) ?: 0) * 1000L,
                inOpenEndedFinalStage = false,
                openingText = preset.openingText,
                closingText = preset.closingText,
                sessionStartWallMillis = sessionStartWallMillis,
                bellPulseCount = it.bellPulseCount,
                activeAmbientSoundId = currentActiveAmbient.id,
                stageBreathPacerOverride = if (preset.hasBreathCycleTarget) true else stages.firstOrNull()?.breathPacerEnabled,
                retreatPlanId = activeRetreatPlanId,
                retreatBlockIndex = activeRetreatBlockIndex,
                isRetreatBreak = activeRetreatIsBreak,
                keepScreenAwakeOverride = if (activeRetreatIsBreak) null else preset.keepScreenAwake,
                targetBreathCycles = if (preset.hasBreathCycleTarget) preset.breathCycleCount else 0,
            )
        }
        lastNotificationSec = -1L
        lastAodProgressBucket = 0
        updateMediaSessionState(TimerPhase.RUNNING, elapsedMs = 0L)
        postActiveNotificationForCurrentState()
        if (!startCuePosted && WatchNotificationHelper.shouldBridgeSessionNotification(watchBridgeMode)) {
            syncWatchControlsCardForCurrentState()
        }
        StillnessTileService.requestRefresh(this)
        startTickLoop(inWarmup = false)
    }

    private fun scheduleNextRandomIntervalSec(fromSec: Int, averageSpacingSec: Int): Int {
        val base = averageSpacingSec.coerceIn(60, 3600)
        val lo = (base * 0.6).toInt().coerceAtLeast(35)
        val hi = (base * 1.4).toInt().coerceAtLeast(lo + 10)
        return fromSec + Random.nextInt(lo, hi + 1)
    }

    private fun timedNotificationText(
        preset: MeditationPreset,
        remainingMs: Long,
        stageIndex: Int,
        forAod: Boolean,
    ): String {
        val stages = preset.stages
        if (stages.size >= 2) {
            val idx = stageIndex.coerceIn(0, stages.lastIndex)
            val label = stages[idx].label
            return if (forAod) {
                "Stage ${idx + 1}/${stages.size} · $label"
            } else {
                "$label · ${formatClock(remainingMs)} left"
            }
        }
        return if (forAod) {
            if (preset.hasBreathCycleTarget) {
                "${preset.breathCycleCount} breaths"
            } else {
                val suffix = if (activeRetreatIsBreak) "break" else "meditation"
                "${(preset.durationSec / 60).coerceAtLeast(1)}m $suffix"
            }
        } else {
            "${formatClock(remainingMs)} remaining"
        }
    }

    private fun startTickLoop(inWarmup: Boolean) {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            var currentlyWarmup = inWarmup
            while (isActive) {
                val preset = activePreset ?: break
                val now = SystemClock.elapsedRealtime()
                renewWakeLockIfNeeded(now)
                if (currentlyWarmup) {
                    val remaining = (phaseEndRealtime - now).coerceAtLeast(0L)
                    val warmupElapsedMs = ((preset.warmupSec * 1000L) - remaining).coerceAtLeast(0L)
                    maybeTriggerBreathHaptic(preset, 0, warmupElapsedMs)
                    TimerStateHolder.update { it.copy(warmupRemainingMillis = remaining) }
                    if (!aodTimerEnabled) {
                        updateNotificationIfNeeded(
                            spec = NotificationTimerSpec(
                                title = preset.name,
                                text = "Prepare · ${((remaining + 999L) / 1000L)}s",
                                isPaused = false,
                            ),
                            secKey = remaining / 1000L,
                        )
                    }
                    if (remaining <= 0L) {
                        currentlyWarmup = false
                        val milestones = TimerStateHolder.state.value.intervalMilestonesSec
                        beginMainMeditation(preset, milestones)
                        return@launch
                    }
                } else if (preset.isFreeSit) {
                    val elapsedMs = (freeSitAccumulatedMillis + (now - freeSitSegmentStartRealtime))
                        .coerceAtLeast(0L)
                    val elapsedSec = (elapsedMs / 1000L).toInt()
                    maybeTriggerBreathHaptic(preset, 0, elapsedMs)

                    // Optional REM-safe logarithmic ambient fade-out timer for Open Sessions
                    if (currentActiveAmbient != AmbientSound.SILENCE && !ambientAutoStopped && ambientAutoStopMin > 0) {
                        val fadeMult = computeAmbientFadeMultiplier(
                            elapsedMs = elapsedMs,
                            totalDurationMs = null,
                            fadeOutSec = ambientFadeOutSec,
                            autoStopMin = ambientAutoStopMin,
                        )
                        app.audioEngine.setAmbientEndingFade(fadeMult)
                        if (fadeMult <= 0.0005f) {
                            ambientAutoStopped = true
                            app.audioEngine.stopAmbient()
                        }
                    }

                    // Periodic fixed or random mindfulness chimes in Free Sit mode
                    when (preset.intervalModeEnum) {
                        IntervalMode.FIXED -> {
                            if (preset.intervalSec > 0) {
                                val multiple = elapsedSec / preset.intervalSec
                                if (multiple > 0 && firedIntervals.add(multiple)) {
                                    val intervalSound = effectiveBellSound(preset.intervalBellEnum)
                                    val cuePosted = dispatchWatchCueIfEnabled(
                                        event = WatchCueEvent.INTERVAL,
                                        preset = preset,
                                        detail = "Mindfulness chime · ${formatElapsedClock(elapsedMs)}",
                                        canFinishAndLog = elapsedSec >= 30,
                                        chronometerBaseWallMs = System.currentTimeMillis() - elapsedMs,
                                        chronometerCountDown = false,
                                    )
                                    app.audioEngine.playBell(
                                        sound = intervalSound,
                                        strikes = 1,
                                        vibrate = !cuePosted && (isEffectivelySilent() || (vibrationFallback && intervalSound == BellSound.NONE)),
                                        volume = 0.72f,
                                        onStrike = { TimerStateHolder.recordBellPulse() },
                                    )
                                }
                            }
                        }
                        IntervalMode.RANDOM -> {
                            if (nextFreeSitRandomChimeSec > 0 && elapsedSec >= nextFreeSitRandomChimeSec) {
                                val rawSound = if (preset.intervalBellEnum == BellSound.NONE) {
                                    preset.startBellEnum
                                } else {
                                    preset.intervalBellEnum
                                }
                                val bellSound = effectiveBellSound(rawSound)
                                val cuePosted = dispatchWatchCueIfEnabled(
                                    event = WatchCueEvent.INTERVAL,
                                    preset = preset,
                                    detail = "Mindfulness chime · ${formatElapsedClock(elapsedMs)}",
                                    canFinishAndLog = elapsedSec >= 30,
                                    chronometerBaseWallMs = System.currentTimeMillis() - elapsedMs,
                                    chronometerCountDown = false,
                                )
                                app.audioEngine.playBell(
                                    sound = bellSound,
                                    strikes = 1,
                                    vibrate = !cuePosted && (isEffectivelySilent() || (vibrationFallback && bellSound == BellSound.NONE)),
                                    volume = 0.72f,
                                    onStrike = { TimerStateHolder.recordBellPulse() },
                                )
                                nextFreeSitRandomChimeSec = scheduleNextRandomIntervalSec(elapsedSec, preset.intervalSec)
                            }
                        }
                        else -> Unit
                    }

                    TimerStateHolder.update {
                        it.copy(
                            remainingMillis = 0L,
                            elapsedMillis = elapsedMs,
                            elapsedMeditationSec = elapsedSec,
                        )
                    }

                    val canFinish = elapsedSec >= 30
                    if (canFinish && !notifiedCanFinish) {
                        notifiedCanFinish = true
                        if (aodTimerEnabled) {
                            postActiveNotificationForCurrentState()
                        }
                        if (WatchNotificationHelper.shouldBridgeSessionNotification(watchBridgeMode)) {
                            syncWatchControlsCardForCurrentState()
                        }
                    }

                    if (!aodTimerEnabled) {
                        updateNotificationIfNeeded(
                            spec = NotificationTimerSpec(
                                title = preset.name,
                                text = "Open session · ${formatElapsedClock(elapsedMs)}",
                                isPaused = false,
                                canFinishAndLog = canFinish,
                            ),
                            secKey = elapsedSec.toLong(),
                        )
                    }
                } else {
                    val remaining = (phaseEndRealtime - now).coerceAtLeast(0L)
                    val totalMs = preset.durationSec * 1000L
                    val elapsedMs = (totalMs - remaining).coerceIn(0L, totalMs)
                    val elapsedSec = (elapsedMs / 1000L).toInt().coerceIn(0, preset.durationSec)

                    val (stageIdx, stageRemMs) = TimerStateHolder.resolveStageProgress(preset.stages, elapsedMs)
                    val stageChanged = preset.hasStages && stageIdx != lastStageIndex
                    if (stageChanged) {
                        lastStageIndex = stageIdx
                        val nextAmbient = resolveStageAmbient(preset, stageIdx)
                        if (nextAmbient != currentActiveAmbient) {
                            currentActiveAmbient = nextAmbient
                        }
                        syncSessionAudioStream(preset, stageIdx, TimerPhase.RUNNING)
                    }
                    maybeTriggerBreathHaptic(preset, stageIdx, elapsedMs)

                    // Slow logarithmic ambient fade-out before ending bell (or earlier auto-stop timer)
                    if (currentActiveAmbient != AmbientSound.SILENCE && !ambientAutoStopped) {
                        val fadeMult = computeAmbientFadeMultiplier(
                            elapsedMs = elapsedMs,
                            totalDurationMs = if (preset.hasOpenEndedFinalStage) null else totalMs,
                            fadeOutSec = ambientFadeOutSec,
                            autoStopMin = ambientAutoStopMin,
                        )
                        app.audioEngine.setAmbientEndingFade(fadeMult)
                        if (ambientAutoStopMin > 0 && fadeMult <= 0.0005f && (preset.hasOpenEndedFinalStage || remaining > 1000L)) {
                            ambientAutoStopped = true
                            syncSessionAudioStream(preset, stageIdx, TimerPhase.RUNNING)
                        }
                    }

                    // Gentle pre-ending transition bell (single soft chime N seconds before end)
                    if (preset.preEndBellSec > 0 &&
                        preset.durationSec > preset.preEndBellSec &&
                        !preEndBellFired &&
                        remaining > 0L &&
                        remaining <= preset.preEndBellSec * 1000L
                    ) {
                        preEndBellFired = true
                        firedIntervals.add(preset.durationSec - preset.preEndBellSec)
                        val rawPreSound = when {
                            preset.intervalBellEnum != BellSound.NONE -> preset.intervalBellEnum
                            preset.startBellEnum != BellSound.NONE -> preset.startBellEnum
                            else -> BellSound.CHIME
                        }
                        val preBellSound = effectiveBellSound(rawPreSound)
                        val preCueLabel = if (preset.preEndBellSec < 60) {
                            "${preset.preEndBellSec}s remaining"
                        } else {
                            "${preset.preEndBellSec / 60}m remaining"
                        }
                        val preCuePosted = dispatchWatchCueIfEnabled(
                            event = WatchCueEvent.INTERVAL,
                            preset = preset,
                            detail = preCueLabel,
                            canFinishAndLog = elapsedSec >= 30,
                            chronometerBaseWallMs = System.currentTimeMillis() + remaining,
                            chronometerCountDown = true,
                        )
                        app.audioEngine.playBell(
                            sound = preBellSound,
                            strikes = 1,
                            vibrate = !preCuePosted && (isEffectivelySilent() || (vibrationFallback && preBellSound == BellSound.NONE)),
                            volume = 0.62f,
                            onStrike = { TimerStateHolder.recordBellPulse() },
                        )
                    }

                    // Check interval & stage transition milestones
                    val milestones = TimerStateHolder.state.value.intervalMilestonesSec
                    var milestoneWatchCuePosted = false
                    for (mark in milestones) {
                        if (elapsedSec >= mark && firedIntervals.add(mark)) {
                            val isStageBoundary = mark in activeStageBoundaries
                            if (!isStageBoundary && shouldSuppressMilestoneForPreEndBell(
                                    milestoneSec = mark,
                                    durationSec = preset.durationSec,
                                    preEndBellSec = preset.preEndBellSec,
                                )
                            ) {
                                continue
                            }
                            val enteredStage = if (isStageBoundary) preset.stages.getOrNull(stageIdx) else null
                            val stageBellOverride = enteredStage?.transitionBellOverride
                            val rawSound = when {
                                stageBellOverride != null -> stageBellOverride
                                isStageBoundary && preset.intervalBellEnum == BellSound.NONE -> preset.startBellEnum
                                else -> preset.intervalBellEnum
                            }
                            val bellSound = effectiveBellSound(rawSound)
                            val stageName = enteredStage?.label
                            val cuePosted = dispatchWatchCueIfEnabled(
                                event = if (isStageBoundary) WatchCueEvent.STAGE else WatchCueEvent.INTERVAL,
                                preset = preset,
                                detail = if (stageName != null) {
                                    "$stageName · ${formatClock(remaining)} left"
                                } else {
                                    "Interval · ${formatClock(remaining)} left"
                                },
                                canFinishAndLog = elapsedSec >= 30,
                                chronometerBaseWallMs = System.currentTimeMillis() + remaining,
                                chronometerCountDown = true,
                            )
                            if (cuePosted) milestoneWatchCuePosted = true
                            app.audioEngine.playBell(
                                sound = bellSound,
                                strikes = 1,
                                vibrate = !cuePosted && (isEffectivelySilent() || (vibrationFallback && bellSound == BellSound.NONE)),
                                volume = if (isStageBoundary) 0.78f else 0.72f,
                                onStrike = { TimerStateHolder.recordBellPulse() },
                            )
                        }
                    }

                    TimerStateHolder.update {
                        it.copy(
                            remainingMillis = remaining,
                            elapsedMillis = elapsedMs,
                            elapsedMeditationSec = elapsedSec,
                            currentStageIndex = stageIdx,
                            stageRemainingMillis = stageRemMs,
                            activeAmbientSoundId = currentActiveAmbient.id,
                            stageBreathPacerOverride = if (preset.hasBreathCycleTarget) {
                                true
                            } else {
                                preset.stages.getOrNull(stageIdx)?.breathPacerEnabled
                            },
                        )
                    }

                    val canFinish = elapsedSec >= 30
                    val crossedFinishThreshold = canFinish && !notifiedCanFinish
                    if (crossedFinishThreshold) {
                        notifiedCanFinish = true
                    }
                    if ((crossedFinishThreshold || stageChanged) &&
                        !milestoneWatchCuePosted &&
                        remaining > 1000L &&
                        WatchNotificationHelper.shouldBridgeSessionNotification(watchBridgeMode)
                    ) {
                        syncWatchControlsCardForCurrentState()
                    }

                    if (aodTimerEnabled) {
                        // Gently sync progress bar every 30s (or on stage change) without flickering AOD every second
                        val bucket = elapsedSec / 30
                        if ((bucket != lastAodProgressBucket || crossedFinishThreshold || stageChanged) && remaining > 1000L) {
                            lastAodProgressBucket = bucket
                            updateNotification(
                                NotificationTimerSpec(
                                    title = preset.name,
                                    text = timedNotificationText(preset, remaining, stageIdx, forAod = true),
                                    isPaused = false,
                                    canFinishAndLog = canFinish,
                                    chronometerBaseWallMs = System.currentTimeMillis() + remaining,
                                    chronometerCountDown = true,
                                    progressMax = preset.durationSec,
                                    progressCurrent = elapsedSec,
                                )
                            )
                        }
                    } else {
                        updateNotificationIfNeeded(
                            spec = NotificationTimerSpec(
                                title = preset.name,
                                text = timedNotificationText(preset, remaining, stageIdx, forAod = false),
                                isPaused = false,
                                canFinishAndLog = canFinish,
                                progressMax = preset.durationSec,
                                progressCurrent = elapsedSec,
                            ),
                            secKey = (remaining + 999L) / 1000L,
                        )
                    }

                    if (remaining <= 0L) {
                        when {
                            preset.hasOpenEndedFinalStage -> enterOpenEndedFinalStage(preset)
                            overtimeEnabled -> enterOvertime(preset)
                            !activeRetreatIsBreak && preset.cooldownSec > 0 -> enterCooloff(preset, preset.durationSec)
                            else -> completeSession(preset, preset.durationSec)
                        }
                        return@launch
                    }
                }
                delay(100L)
            }
        }
    }

    private fun enterOpenEndedFinalStage(preset: MeditationPreset) {
        tickJob?.cancel()
        val finalIdx = preset.stages.lastIndex.coerceAtLeast(0)
        val finalStage = preset.stages.getOrNull(finalIdx)
        inOpenEndedFinalStage = true
        lastStageIndex = finalIdx
        lastBreathTransitionIndex = -1L
        openEndedStageAccumulatedMillis = 0L
        openEndedStageSegmentStartRealtime = SystemClock.elapsedRealtime()
        nextFreeSitRandomChimeSec = if (preset.intervalModeEnum == IntervalMode.RANDOM) {
            scheduleNextRandomIntervalSec(0, preset.intervalSec)
        } else {
            0
        }
        currentActiveAmbient = resolveStageAmbient(preset, finalIdx)
        app.audioEngine.setAmbientEndingFade(1.0f)
        syncSessionAudioStream(preset, finalIdx, TimerPhase.RUNNING)

        val rawBell = finalStage?.transitionBellOverride
            ?: if (preset.intervalBellEnum != BellSound.NONE) preset.intervalBellEnum else preset.startBellEnum
        val bellSound = effectiveBellSound(rawBell)
        val cuePosted = dispatchWatchCueIfEnabled(
            event = WatchCueEvent.STAGE,
            preset = preset,
            detail = "${finalStage?.label ?: "Open Silence"} · Open-ended",
            canFinishAndLog = true,
            chronometerBaseWallMs = System.currentTimeMillis(),
            chronometerCountDown = false,
        )
        app.audioEngine.playBell(
            sound = bellSound,
            strikes = 1,
            vibrate = !cuePosted && (isEffectivelySilent() || (vibrationFallback && bellSound == BellSound.NONE)),
            volume = 0.78f,
            onStrike = { TimerStateHolder.recordBellPulse() },
        )

        TimerStateHolder.update {
            it.copy(
                phase = TimerPhase.RUNNING,
                remainingMillis = 0L,
                currentStageIndex = finalIdx,
                stageRemainingMillis = 0L,
                inOpenEndedFinalStage = true,
                pausedFromPhase = null,
                activeAmbientSoundId = currentActiveAmbient.id,
                stageBreathPacerOverride = finalStage?.breathPacerEnabled,
            )
        }
        lastNotificationSec = -1L
        lastAodProgressBucket = -1
        updateMediaSessionState(TimerPhase.RUNNING, elapsedMs = preset.durationSec * 1000L)
        postActiveNotificationForCurrentState()
        if (!cuePosted && WatchNotificationHelper.shouldBridgeSessionNotification(watchBridgeMode)) {
            syncWatchControlsCardForCurrentState()
        }
        startOpenEndedStageTickLoop()
    }

    private fun startOpenEndedStageTickLoop() {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            while (isActive) {
                val preset = activePreset ?: break
                val now = SystemClock.elapsedRealtime()
                renewWakeLockIfNeeded(now)
                val openMs = (openEndedStageAccumulatedMillis + (now - openEndedStageSegmentStartRealtime))
                    .coerceAtLeast(0L)
                val openSec = (openMs / 1000L).toInt()
                val totalElapsedMs = preset.durationSec * 1000L + openMs
                val totalElapsedSec = preset.durationSec + openSec
                val finalIdx = preset.stages.lastIndex.coerceAtLeast(0)
                maybeTriggerBreathHaptic(preset, finalIdx, openMs)

                // Honor REM-safe ambient auto-stop timer during an open-ended final stage
                if (currentActiveAmbient != AmbientSound.SILENCE && !ambientAutoStopped && ambientAutoStopMin > 0) {
                    val fadeMult = computeAmbientFadeMultiplier(
                        elapsedMs = totalElapsedMs,
                        totalDurationMs = null,
                        fadeOutSec = ambientFadeOutSec,
                        autoStopMin = ambientAutoStopMin,
                    )
                    app.audioEngine.setAmbientEndingFade(fadeMult)
                    if (fadeMult <= 0.0005f) {
                        ambientAutoStopped = true
                        syncSessionAudioStream(preset, finalIdx, TimerPhase.RUNNING)
                    }
                }

                when (preset.intervalModeEnum) {
                    IntervalMode.FIXED -> {
                        if (preset.intervalSec > 0) {
                            val multiple = openSec / preset.intervalSec
                            val key = 1_000_000 + multiple
                            if (multiple > 0 && firedIntervals.add(key)) {
                                val stageName = preset.stages.getOrNull(finalIdx)?.label ?: "Open Silence"
                                val cuePosted = dispatchWatchCueIfEnabled(
                                    event = WatchCueEvent.INTERVAL,
                                    preset = preset,
                                    detail = "$stageName · Interval chime",
                                    canFinishAndLog = true,
                                    chronometerBaseWallMs = System.currentTimeMillis() - openMs,
                                    chronometerCountDown = false,
                                )
                                val intervalSound = effectiveBellSound(preset.intervalBellEnum)
                                app.audioEngine.playBell(
                                    sound = intervalSound,
                                    strikes = 1,
                                    vibrate = !cuePosted && (isEffectivelySilent() || (vibrationFallback && intervalSound == BellSound.NONE)),
                                    volume = 0.72f,
                                    onStrike = { TimerStateHolder.recordBellPulse() },
                                )
                            }
                        }
                    }
                    IntervalMode.RANDOM -> {
                        if (nextFreeSitRandomChimeSec > 0 && openSec >= nextFreeSitRandomChimeSec) {
                            val stageName = preset.stages.getOrNull(finalIdx)?.label ?: "Open Silence"
                            val cuePosted = dispatchWatchCueIfEnabled(
                                event = WatchCueEvent.INTERVAL,
                                preset = preset,
                                detail = "$stageName · Interval chime",
                                canFinishAndLog = true,
                                chronometerBaseWallMs = System.currentTimeMillis() - openMs,
                                chronometerCountDown = false,
                            )
                            val rawSound = if (preset.intervalBellEnum == BellSound.NONE) {
                                preset.startBellEnum
                            } else {
                                preset.intervalBellEnum
                            }
                            val bellSound = effectiveBellSound(rawSound)
                            app.audioEngine.playBell(
                                sound = bellSound,
                                strikes = 1,
                                vibrate = !cuePosted && (isEffectivelySilent() || (vibrationFallback && bellSound == BellSound.NONE)),
                                volume = 0.72f,
                                onStrike = { TimerStateHolder.recordBellPulse() },
                            )
                            nextFreeSitRandomChimeSec = scheduleNextRandomIntervalSec(openSec, preset.intervalSec)
                        }
                    }
                    else -> Unit
                }

                TimerStateHolder.update {
                    it.copy(
                        phase = TimerPhase.RUNNING,
                        remainingMillis = 0L,
                        elapsedMillis = totalElapsedSec * 1000L,
                        elapsedMeditationSec = totalElapsedSec,
                        currentStageIndex = finalIdx,
                        stageRemainingMillis = openMs,
                        inOpenEndedFinalStage = true,
                    )
                }

                if (!aodTimerEnabled) {
                    val stageName = preset.stages.getOrNull(finalIdx)?.label ?: "Open Silence"
                    updateNotificationIfNeeded(
                        spec = NotificationTimerSpec(
                            title = preset.name,
                            text = "$stageName · ${formatElapsedClock(openMs)}",
                            isPaused = false,
                            canFinishAndLog = true,
                        ),
                        secKey = totalElapsedSec.toLong(),
                    )
                }
                delay(100L)
            }
        }
    }

    private fun enterCooloff(preset: MeditationPreset, completedMeditationSec: Int) {
        tickJob?.cancel()
        app.audioEngine.cancelBreathHaptic()
        app.audioEngine.stopAmbient()
        app.audioEngine.setAmbientEndingFade(1.0f)
        val cooldownMs = preset.cooldownSec.coerceAtLeast(1) * 1000L
        phaseEndRealtime = SystemClock.elapsedRealtime() + cooldownMs
        lastNotificationSec = -1L
        lastAodProgressBucket = -1

        // Single soft half-strength transition chime to invite gentle re-entry before closing bell
        val cooloffCuePosted = dispatchWatchCueIfEnabled(
            event = WatchCueEvent.STAGE,
            preset = preset,
            detail = "Gentle re-entry",
            canFinishAndLog = true,
            chronometerBaseWallMs = System.currentTimeMillis() + cooldownMs,
            chronometerCountDown = true,
        )
        val softBell = effectiveBellSound(
            if (preset.endBellEnum != BellSound.NONE) preset.endBellEnum else preset.startBellEnum
        )
        app.audioEngine.playBell(
            sound = softBell,
            strikes = 1,
            vibrate = !cooloffCuePosted && (isEffectivelySilent() || (vibrationFallback && softBell == BellSound.NONE)),
            volume = 0.56f,
            onStrike = { TimerStateHolder.recordBellPulse() },
        )

        TimerStateHolder.update {
            it.copy(
                phase = TimerPhase.COOLOFF,
                remainingMillis = 0L,
                cooldownTotalSec = preset.cooldownSec,
                cooldownRemainingMillis = cooldownMs,
                elapsedMeditationSec = completedMeditationSec,
                pausedByInterruption = false,
                pausedFromPhase = null,
            )
        }
        updateMediaSessionState(TimerPhase.COOLOFF, elapsedMs = completedMeditationSec * 1000L)
        postActiveNotificationForCurrentState()
        if (!cooloffCuePosted && WatchNotificationHelper.shouldBridgeSessionNotification(watchBridgeMode)) {
            syncWatchControlsCardForCurrentState()
        }
        StillnessTileService.requestRefresh(this)
        startCooloffTickLoop(completedMeditationSec)
    }

    private fun startCooloffTickLoop(completedMeditationSec: Int) {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            while (isActive) {
                val preset = activePreset ?: break
                val now = SystemClock.elapsedRealtime()
                renewWakeLockIfNeeded(now)
                val remaining = (phaseEndRealtime - now).coerceAtLeast(0L)
                TimerStateHolder.update {
                    it.copy(
                        phase = TimerPhase.COOLOFF,
                        cooldownRemainingMillis = remaining,
                        elapsedMeditationSec = completedMeditationSec,
                    )
                }
                if (!aodTimerEnabled) {
                    updateNotificationIfNeeded(
                        spec = NotificationTimerSpec(
                            title = preset.name,
                            text = "Re-entry · ${formatReEntryRemaining(remaining)}",
                            isPaused = false,
                            canFinishAndLog = true,
                        ),
                        secKey = remaining / 1000L,
                    )
                }
                if (remaining <= 0L) {
                    completeSession(preset, completedMeditationSec)
                    return@launch
                }
                delay(100L)
            }
        }
    }

    private fun enterOvertime(preset: MeditationPreset) {
        tickJob?.cancel()
        app.audioEngine.cancelBreathHaptic()
        app.audioEngine.stopAmbient()
        app.audioEngine.setAmbientEndingFade(1.0f)
        val endSound = effectiveBellSound(preset.endBellEnum)
        val overtimeCuePosted = dispatchWatchCueIfEnabled(
            event = WatchCueEvent.OVERTIME_ENTER,
            preset = preset,
            detail = "Ending bell · Continuing in overtime",
            canFinishAndLog = true,
            chronometerBaseWallMs = System.currentTimeMillis(),
            chronometerCountDown = false,
        )
        app.audioEngine.playBell(
            sound = endSound,
            strikes = preset.endBellStrikes,
            vibrate = !overtimeCuePosted && (isEffectivelySilent() || vibrationFallback || endSound == BellSound.NONE),
            strikeIntervalSec = preset.bellStrikeIntervalSec,
            onStrike = { TimerStateHolder.recordBellPulse() },
        )
        overtimeAccumulatedMillis = 0L
        overtimeSegmentStartRealtime = SystemClock.elapsedRealtime()
        lastNotificationSec = -1L
        lastAodProgressBucket = -1

        TimerStateHolder.update {
            it.copy(
                phase = TimerPhase.OVERTIME,
                remainingMillis = 0L,
                overtimeMillis = 0L,
                elapsedMeditationSec = preset.durationSec,
                pausedByInterruption = false,
                pausedFromPhase = null,
            )
        }
        updateMediaSessionState(TimerPhase.OVERTIME, elapsedMs = preset.durationSec * 1000L)
        postActiveNotificationForCurrentState()
        if (!overtimeCuePosted && WatchNotificationHelper.shouldBridgeSessionNotification(watchBridgeMode)) {
            syncWatchControlsCardForCurrentState()
        }
        StillnessTileService.requestRefresh(this)
        startOvertimeTickLoop()
    }

    private fun startOvertimeTickLoop() {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            while (isActive) {
                val preset = activePreset ?: break
                val now = SystemClock.elapsedRealtime()
                renewWakeLockIfNeeded(now)
                val overtimeMs = (overtimeAccumulatedMillis + (now - overtimeSegmentStartRealtime))
                    .coerceAtLeast(0L)
                val overtimeSec = (overtimeMs / 1000L).toInt()
                val totalElapsedSec = preset.durationSec + overtimeSec

                TimerStateHolder.update {
                    it.copy(
                        phase = TimerPhase.OVERTIME,
                        remainingMillis = 0L,
                        overtimeMillis = overtimeMs,
                        elapsedMeditationSec = totalElapsedSec,
                    )
                }

                if (!aodTimerEnabled) {
                    updateNotificationIfNeeded(
                        spec = NotificationTimerSpec(
                            title = preset.name,
                            text = "Overtime · +${formatElapsedClock(overtimeMs)}",
                            isPaused = false,
                            isOvertime = true,
                        ),
                        secKey = overtimeSec.toLong(),
                    )
                }
                delay(100L)
            }
        }
    }

    private fun finishOvertime() {
        val current = TimerStateHolder.state.value
        val preset = activePreset ?: return
        if (current.phase != TimerPhase.OVERTIME && !(current.phase == TimerPhase.PAUSED && wasPausedInOvertime)) {
            stopEarly(logElapsed = true)
            return
        }

        startSessionJob?.cancel()
        tickJob?.cancel()
        ringOutJob?.cancel()
        ringOutJob = null
        screenOffRefreshJob?.cancel()
        WatchNotificationHelper.cancelWatchCue(this)
        screenOffRefreshJob = null
        sessionInitialized = false
        app.audioEngine.fadeOutBells()
        app.audioEngine.stopAmbient()
        releaseMediaSession()
        abandonAudioFocus()
        app.dndManager.restoreDndIfChanged()
        releaseWakeLock()

        val finalOvertimeMs = if (current.phase == TimerPhase.OVERTIME) {
            (overtimeAccumulatedMillis + (SystemClock.elapsedRealtime() - overtimeSegmentStartRealtime))
                .coerceAtLeast(0L)
        } else {
            overtimeAccumulatedMillis
        }
        val totalLoggedSec = preset.durationSec + (finalOvertimeMs / 1000L).toInt()

        val retreatPlanId = activeRetreatPlanId
        val retreatBlockIdx = activeRetreatBlockIndex
        val autoTags = if (retreatPlanId != null && retreatBlockIdx >= 0) {
            PracticeTags.encode(listOf("Retreat"))
        } else {
            ""
        }

        ringOutJob = serviceScope.launch {
            val session = MeditationSession(
                startTimestamp = sessionStartWallMillis.takeIf { it > 0L }
                    ?: System.currentTimeMillis(),
                durationSeconds = totalLoggedSec,
                presetName = preset.name,
                notes = "",
                tags = autoTags,
            )
            val loggedId = app.repository.logSession(session)
            if (retreatPlanId != null && retreatBlockIdx >= 0) {
                app.repository.completeRetreatBlock(retreatPlanId, retreatBlockIdx)
            }
            if (healthConnectEnabled) {
                app.healthConnectManager.writeSessionIfPermitted(session.copy(id = loggedId))
            }
            val allSessions = app.repository.getAllSessionsOnce()
            val updatedStats = StreakCalculator.compute(
                sessions = allSessions,
                dailyGoalSeconds = dailyGoalSeconds,
                weeklyGraceDays = weeklyGraceDays,
            )
            StillnessWidgetUpdater.updateAllAsync(this@MeditationTimerService)

            if (quietPostSitClose) {
                TimerStateHolder.completeQuietly(
                    preset = basePresetFromDb ?: preset,
                    breathCadence = breathCadence,
                    summary = formatQuietLoggedSummary(totalLoggedSec, preset.name),
                )
            } else {
                TimerStateHolder.update {
                    it.copy(
                        phase = TimerPhase.COMPLETED,
                        remainingMillis = 0L,
                        overtimeMillis = finalOvertimeMs,
                        elapsedMeditationSec = totalLoggedSec,
                        pausedByInterruption = false,
                        pausedFromPhase = null,
                        completedSessionId = loggedId,
                        completedDurationSec = totalLoggedSec,
                        completedStreak = updatedStats.currentStreak,
                        completedDaysLast30 = updatedStats.daysLast30,
                        completedDaysLast7 = updatedStats.daysLast7,
                        completedWeeklyTargetDays = updatedStats.weeklyTargetDays,
                        completedGraceDaysRemaining = updatedStats.graceDaysRemainingLast7,
                    )
                }
            }
            StillnessTileService.requestRefresh(this@MeditationTimerService)
            if (!TimerStateHolder.state.value.isActiveSession) {
                stopForegroundCompat()
                stopSelf()
            }
        }
    }

    private fun pauseSession(pausedByInterruption: Boolean = false) {
        val current = TimerStateHolder.state.value
        val preset = activePreset
        if (current.phase != TimerPhase.RUNNING &&
            current.phase != TimerPhase.WARMUP &&
            current.phase != TimerPhase.OVERTIME &&
            current.phase != TimerPhase.COOLOFF
        ) return

        tickJob?.cancel()
        app.audioEngine.cancelBreathHaptic()
        app.audioEngine.fadeOutBells()
        app.audioEngine.stopAmbient()
        releaseWakeLock()
        if (!pausedByInterruption) {
            abandonAudioFocus()
        }
        // Note: Intentionally do NOT modify DndManager here so pausing on an incoming call
        // or manual pause never interferes with Auto DND or its saved restoration state.

        wasPausedInWarmup = current.phase == TimerPhase.WARMUP
        wasPausedInOvertime = current.phase == TimerPhase.OVERTIME
        wasPausedInCooloff = current.phase == TimerPhase.COOLOFF
        val now = SystemClock.elapsedRealtime()
        when {
            wasPausedInWarmup || wasPausedInCooloff -> {
                pausedRemainingMillis = (phaseEndRealtime - now).coerceAtLeast(0L)
            }
            wasPausedInOvertime -> {
                overtimeAccumulatedMillis = (overtimeAccumulatedMillis + (now - overtimeSegmentStartRealtime))
                    .coerceAtLeast(0L)
            }
            inOpenEndedFinalStage -> {
                openEndedStageAccumulatedMillis = (openEndedStageAccumulatedMillis + (now - openEndedStageSegmentStartRealtime))
                    .coerceAtLeast(0L)
            }
            preset?.isFreeSit == true -> {
                freeSitAccumulatedMillis = (freeSitAccumulatedMillis + (now - freeSitSegmentStartRealtime))
                    .coerceAtLeast(0L)
            }
            else -> {
                pausedRemainingMillis = (phaseEndRealtime - now).coerceAtLeast(0L)
            }
        }

        TimerStateHolder.update {
            val pausedFrom = current.phase
            val updatedElapsedMillis = when {
                inOpenEndedFinalStage && !wasPausedInWarmup && !wasPausedInCooloff && !wasPausedInOvertime ->
                    (preset?.durationSec ?: 0) * 1000L + openEndedStageAccumulatedMillis
                preset?.isFreeSit == true && !wasPausedInWarmup ->
                    freeSitAccumulatedMillis
                else -> it.elapsedMillis
            }
            it.copy(
                phase = TimerPhase.PAUSED,
                pausedByInterruption = pausedByInterruption,
                pausedFromPhase = pausedFrom,
                warmupRemainingMillis = if (wasPausedInWarmup) pausedRemainingMillis else it.warmupRemainingMillis,
                cooldownRemainingMillis = if (wasPausedInCooloff) pausedRemainingMillis else it.cooldownRemainingMillis,
                remainingMillis = if (!wasPausedInWarmup && !wasPausedInCooloff && !wasPausedInOvertime && !inOpenEndedFinalStage && preset?.isFreeSit != true) {
                    pausedRemainingMillis
                } else {
                    it.remainingMillis
                },
                elapsedMillis = updatedElapsedMillis,
                elapsedMeditationSec = if (inOpenEndedFinalStage && !wasPausedInWarmup && !wasPausedInCooloff && !wasPausedInOvertime) {
                    (updatedElapsedMillis / 1000L).toInt()
                } else {
                    it.elapsedMeditationSec
                },
                stageRemainingMillis = if (inOpenEndedFinalStage && !wasPausedInWarmup && !wasPausedInCooloff && !wasPausedInOvertime) {
                    openEndedStageAccumulatedMillis
                } else {
                    it.stageRemainingMillis
                },
                overtimeMillis = if (wasPausedInOvertime) overtimeAccumulatedMillis else it.overtimeMillis,
            )
        }
        lastNotificationSec = -1L
        lastAodProgressBucket = -1
        updateMediaSessionState(TimerPhase.PAUSED, elapsedMs = current.elapsedMeditationSec * 1000L)
        postActiveNotificationForCurrentState()
        if (WatchNotificationHelper.shouldBridgeSessionNotification(watchBridgeMode)) {
            syncWatchControlsCardForCurrentState()
        }
        StillnessTileService.requestRefresh(this)
    }

    private fun resumeSession() {
        val current = TimerStateHolder.state.value
        val preset = activePreset ?: return
        if (current.phase != TimerPhase.PAUSED) return

        autoResumeOnFocusGain = false
        requestAudioFocusIfEnabled()
        if (!wakeLockCapReached) {
            acquireWakeLock()
        }
        val now = SystemClock.elapsedRealtime()
        lastNotificationSec = -1L
        lastAodProgressBucket = -1

        when {
            wasPausedInWarmup -> {
                phaseEndRealtime = now + pausedRemainingMillis
                syncSessionAudioStream(preset, 0, TimerPhase.WARMUP)
                TimerStateHolder.update {
                    it.copy(phase = TimerPhase.WARMUP, pausedByInterruption = false, pausedFromPhase = null)
                }
                postActiveNotificationForCurrentState()
                startTickLoop(inWarmup = true)
            }
            wasPausedInCooloff -> {
                phaseEndRealtime = now + pausedRemainingMillis
                TimerStateHolder.update {
                    it.copy(phase = TimerPhase.COOLOFF, pausedByInterruption = false, pausedFromPhase = null)
                }
                postActiveNotificationForCurrentState()
                startCooloffTickLoop(current.elapsedMeditationSec.coerceAtLeast(preset.durationSec))
            }
            wasPausedInOvertime -> {
                overtimeSegmentStartRealtime = now
                TimerStateHolder.update {
                    it.copy(phase = TimerPhase.OVERTIME, pausedByInterruption = false, pausedFromPhase = null)
                }
                postActiveNotificationForCurrentState()
                startOvertimeTickLoop()
            }
            inOpenEndedFinalStage -> {
                openEndedStageSegmentStartRealtime = now
                syncSessionAudioStream(preset, lastStageIndex, TimerPhase.RUNNING)
                lastBreathTransitionIndex = -1L
                TimerStateHolder.update {
                    it.copy(phase = TimerPhase.RUNNING, pausedByInterruption = false, pausedFromPhase = null)
                }
                postActiveNotificationForCurrentState()
                startOpenEndedStageTickLoop()
            }
            else -> {
                if (preset.isFreeSit) {
                    freeSitSegmentStartRealtime = now
                } else {
                    phaseEndRealtime = now + pausedRemainingMillis
                }
                syncSessionAudioStream(preset, lastStageIndex, TimerPhase.RUNNING)
                lastBreathTransitionIndex = -1L
                TimerStateHolder.update {
                    it.copy(phase = TimerPhase.RUNNING, pausedByInterruption = false, pausedFromPhase = null)
                }
                postActiveNotificationForCurrentState()
                startTickLoop(inWarmup = false)
            }
        }
        updateMediaSessionState(
            phase = TimerStateHolder.state.value.phase,
            elapsedMs = current.elapsedMeditationSec * 1000L,
        )
        if (WatchNotificationHelper.shouldBridgeSessionNotification(watchBridgeMode)) {
            syncWatchControlsCardForCurrentState()
        }
        StillnessTileService.requestRefresh(this)
    }

    private fun handleAudioFocusChange(focusChange: Int) {
        if (!pauseOnInterruption) return
        val currentPhase = TimerStateHolder.state.value.phase
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                // Incoming/active phone call or assistant that broke through DND (or DND off)
                if (currentPhase == TimerPhase.RUNNING ||
                    currentPhase == TimerPhase.WARMUP ||
                    currentPhase == TimerPhase.COOLOFF ||
                    currentPhase == TimerPhase.OVERTIME
                ) {
                    autoResumeOnFocusGain = true
                    app.audioEngine.fadeOutBells()
                    pauseSession(pausedByInterruption = true)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                // Permanent audio takeover (e.g., user started a call/media elsewhere)
                hasAudioFocus = false
                if (currentPhase == TimerPhase.RUNNING ||
                    currentPhase == TimerPhase.WARMUP ||
                    currentPhase == TimerPhase.COOLOFF ||
                    currentPhase == TimerPhase.OVERTIME
                ) {
                    autoResumeOnFocusGain = false
                    app.audioEngine.fadeOutBells()
                    pauseSession(pausedByInterruption = true)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // Brief chime/navigation prompt: softly duck ambient without pausing the sit
                app.audioEngine.setAmbientDucked(true)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                app.audioEngine.setAmbientDucked(false)
                if (autoResumeOnFocusGain && currentPhase == TimerPhase.PAUSED) {
                    autoResumeOnFocusGain = false
                    resumeSession()
                }
            }
        }
    }

    private fun requestAudioFocusIfEnabled() {
        if (!pauseOnInterruption || hasAudioFocus) return
        val am = audioManager ?: return
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(false)
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
            audioFocusRequest = req
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                audioFocusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            )
        }
        hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        app.audioEngine.setAmbientDucked(false)
        autoResumeOnFocusGain = false
        val am = audioManager
        if (am != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusListener)
            }
        }
        hasAudioFocus = false
    }

    private fun strikeManualBell() {
        val preset = activePreset ?: return
        val rawSound = if (preset.intervalBellEnum != BellSound.NONE) {
            preset.intervalBellEnum
        } else {
            preset.startBellEnum
        }
        val sound = effectiveBellSound(rawSound)
        app.audioEngine.playBell(
            sound = sound,
            strikes = 1,
            vibrate = isEffectivelySilent() || vibrationFallback || sound == BellSound.NONE,
            volume = 0.85f,
            onStrike = { TimerStateHolder.recordBellPulse() },
        )
    }

    private fun isEffectivelySilent(): Boolean =
        silentMode || (headphonesOnlyAudio && !headphonesConnected)

    private fun effectiveBellSound(sound: BellSound): BellSound {
        return if (isEffectivelySilent()) BellSound.NONE else sound
    }

    private fun stopEarly(logElapsed: Boolean) {
        val current = TimerStateHolder.state.value
        if (current.phase == TimerPhase.OVERTIME || (current.phase == TimerPhase.PAUSED && wasPausedInOvertime)) {
            if (logElapsed) {
                finishOvertime()
                return
            }
        }

        val preset = activePreset
        val shouldRingEndBell = preset != null && shouldPlayEndingBellOnEarlyStop(
            phase = current.phase,
            wasPausedInWarmup = wasPausedInWarmup,
            wasPausedInOvertime = wasPausedInOvertime,
            logElapsed = logElapsed,
        )

        startSessionJob?.cancel()
        tickJob?.cancel()
        ringOutJob?.cancel()
        ringOutJob = null
        screenOffRefreshJob?.cancel()
        screenOffRefreshJob = null
        sessionInitialized = false
        releaseMediaSession()
        app.audioEngine.cancelBreathHaptic()
        app.audioEngine.fadeOutBells()
        app.audioEngine.stopAmbient()
        app.audioEngine.setAmbientEndingFade(1.0f)
        app.dndManager.restoreDndIfChanged()

        if (shouldRingEndBell) {
            // Immediately freeze/stop the notification countdown chronometer while the ending chimes ring out
            val endedTitleText = if (activeRetreatIsBreak) "Break ended" else "Session ended"
            updateNotification(
                NotificationTimerSpec(
                    title = preset.name,
                    text = endedTitleText,
                    isPaused = true,
                    isEnding = true,
                    shortCriticalText = "Done",
                )
            )
            // Re-acquire focus & wake lock in case the session was stopped while paused,
            // so the ending chimes (e.g., bowing signal) ring out cleanly without interruption.
            requestAudioFocusIfEnabled()
            acquireWakeLock()
            val endSound = effectiveBellSound(preset.endBellEnum)
            val endDetail = when {
                activeRetreatIsBreak -> "Break complete"
                logElapsed && current.elapsedMeditationSec >= 30 ->
                    "Session ended · ${formatElapsedClock(current.elapsedMeditationSec * 1000L)}"
                else -> "Session ended"
            }
            val endCuePosted = dispatchWatchCueIfEnabled(
                event = WatchCueEvent.END,
                preset = preset,
                detail = endDetail,
                canFinishAndLog = false,
            )
            if (!endCuePosted) {
                WatchNotificationHelper.cancelWatchCue(this)
            }
            app.audioEngine.playBell(
                sound = endSound,
                strikes = preset.endBellStrikes,
                vibrate = !endCuePosted && (isEffectivelySilent() || vibrationFallback || endSound == BellSound.NONE),
                strikeIntervalSec = preset.bellStrikeIntervalSec,
                onStrike = { TimerStateHolder.recordBellPulse() },
            )
        } else {
            WatchNotificationHelper.cancelWatchCue(this)
        }

        val retreatPlanId = activeRetreatPlanId
        val retreatBlockIdx = activeRetreatBlockIndex
        val retreatIsBreak = activeRetreatIsBreak
        if (logElapsed && current.elapsedMeditationSec >= 30 && preset != null && !retreatIsBreak) {
            val autoTags = if (retreatPlanId != null && retreatBlockIdx >= 0) {
                PracticeTags.encode(listOf("Retreat"))
            } else {
                ""
            }
            ringOutJob = serviceScope.launch {
                val session = MeditationSession(
                    startTimestamp = sessionStartWallMillis.takeIf { it > 0L }
                        ?: System.currentTimeMillis(),
                    durationSeconds = current.elapsedMeditationSec,
                    presetName = preset.name,
                    notes = "",
                    tags = autoTags,
                )
                val loggedId = app.repository.logSession(session)
                if (retreatPlanId != null && retreatBlockIdx >= 0) {
                    app.repository.completeRetreatBlock(retreatPlanId, retreatBlockIdx)
                }
                if (healthConnectEnabled) {
                    app.healthConnectManager.writeSessionIfPermitted(session.copy(id = loggedId))
                }
                val allSessions = app.repository.getAllSessionsOnce()
                val updatedStats = StreakCalculator.compute(
                    sessions = allSessions,
                    dailyGoalSeconds = dailyGoalSeconds,
                    weeklyGraceDays = weeklyGraceDays,
                )
                StillnessWidgetUpdater.updateAllAsync(this@MeditationTimerService)
                if (quietPostSitClose) {
                    TimerStateHolder.completeQuietly(
                        preset = basePresetFromDb ?: preset,
                        breathCadence = breathCadence,
                        summary = formatQuietLoggedSummary(current.elapsedMeditationSec, preset.name),
                    )
                } else {
                    TimerStateHolder.update {
                        it.copy(
                            phase = TimerPhase.COMPLETED,
                            pausedByInterruption = false,
                            pausedFromPhase = null,
                            completedSessionId = loggedId,
                            completedDurationSec = current.elapsedMeditationSec,
                            completedStreak = updatedStats.currentStreak,
                            completedDaysLast30 = updatedStats.daysLast30,
                            completedDaysLast7 = updatedStats.daysLast7,
                            completedWeeklyTargetDays = updatedStats.weeklyTargetDays,
                            completedGraceDaysRemaining = updatedStats.graceDaysRemainingLast7,
                        )
                    }
                }
                StillnessTileService.requestRefresh(this@MeditationTimerService)
                if (shouldRingEndBell) {
                    delay(computeEndBellRingOutDelayMs(preset))
                }
                if (!TimerStateHolder.state.value.isActiveSession) {
                    abandonAudioFocus()
                    releaseWakeLock()
                    stopForegroundCompat()
                    stopSelf()
                }
            }
        } else if (logElapsed && retreatIsBreak && retreatPlanId != null && retreatBlockIdx >= 0) {
            ringOutJob = serviceScope.launch {
                app.repository.completeRetreatBlock(retreatPlanId, retreatBlockIdx)
                TimerStateHolder.dismissCompletion(basePresetFromDb ?: preset, breathCadence)
                StillnessTileService.requestRefresh(this@MeditationTimerService)
                if (shouldRingEndBell && preset != null) {
                    delay(computeEndBellRingOutDelayMs(preset))
                }
                if (!TimerStateHolder.state.value.isActiveSession) {
                    abandonAudioFocus()
                    releaseWakeLock()
                    stopForegroundCompat()
                    stopSelf()
                }
            }
        } else {
            TimerStateHolder.dismissCompletion(basePresetFromDb ?: preset, breathCadence)
            StillnessTileService.requestRefresh(this)
            if (shouldRingEndBell) {
                ringOutJob = serviceScope.launch {
                    delay(computeEndBellRingOutDelayMs(preset))
                    if (!TimerStateHolder.state.value.isActiveSession) {
                        abandonAudioFocus()
                        releaseWakeLock()
                        stopForegroundCompat()
                        stopSelf()
                    }
                }
            } else {
                abandonAudioFocus()
                releaseWakeLock()
                stopForegroundCompat()
                stopSelf()
            }
        }
    }

    /**
     * Trauma-informed silent exit directly into the eyes-open Grounding screen.
     * Never rings ending bells; quietly logs elapsed practice if >= 30s and resets to IDLE.
     */
    private fun stopForGrounding() {
        val current = TimerStateHolder.state.value
        val preset = activePreset
        val elapsedSec = current.elapsedMeditationSec
        val retreatPlanId = activeRetreatPlanId
        val retreatBlockIdx = activeRetreatBlockIndex
        val retreatIsBreak = activeRetreatIsBreak

        startSessionJob?.cancel()
        tickJob?.cancel()
        ringOutJob?.cancel()
        ringOutJob = null
        screenOffRefreshJob?.cancel()
        screenOffRefreshJob = null
        sessionInitialized = false
        releaseMediaSession()
        app.audioEngine.cancelBreathHaptic()
        app.audioEngine.fadeOutBells()
        app.audioEngine.stopAmbient()
        app.audioEngine.setAmbientEndingFade(1.0f)
        WatchNotificationHelper.cancelWatchCue(this)
        app.dndManager.restoreDndIfChanged()
        abandonAudioFocus()
        releaseWakeLock()
        TimerStateHolder.dismissCompletion(basePresetFromDb ?: preset, breathCadence)
        StillnessTileService.requestRefresh(this)

        if (elapsedSec >= 30 && preset != null && !retreatIsBreak) {
            val autoTags = if (retreatPlanId != null && retreatBlockIdx >= 0) {
                PracticeTags.encode(listOf("Retreat"))
            } else {
                ""
            }
            ringOutJob = serviceScope.launch {
                val session = MeditationSession(
                    startTimestamp = sessionStartWallMillis.takeIf { it > 0L }
                        ?: System.currentTimeMillis(),
                    durationSeconds = elapsedSec,
                    presetName = preset.name,
                    notes = "",
                    tags = autoTags,
                )
                val loggedId = app.repository.logSession(session)
                if (healthConnectEnabled) {
                    app.healthConnectManager.writeSessionIfPermitted(session.copy(id = loggedId))
                }
                StillnessWidgetUpdater.updateAllAsync(this@MeditationTimerService)
                if (!TimerStateHolder.state.value.isActiveSession) {
                    stopForegroundCompat()
                    stopSelf()
                }
            }
        } else {
            stopForegroundCompat()
            stopSelf()
        }
    }

    private fun completeSession(preset: MeditationPreset, completedSec: Int) {
        tickJob?.cancel()
        ringOutJob?.cancel()
        ringOutJob = null
        screenOffRefreshJob?.cancel()
        screenOffRefreshJob = null
        sessionInitialized = false
        releaseMediaSession()
        app.audioEngine.cancelBreathHaptic()
        app.audioEngine.stopAmbient()
        app.audioEngine.setAmbientEndingFade(1.0f)
        // Immediately stop the notification countdown chronometer while the ending chimes ring out
        updateNotification(
            NotificationTimerSpec(
                title = preset.name,
                text = if (activeRetreatIsBreak) "Break complete" else "Session complete",
                isPaused = true,
                isEnding = true,
                shortCriticalText = "Done",
            )
        )
        val endSound = effectiveBellSound(preset.endBellEnum)
        val completeDetailPrefix = if (activeRetreatIsBreak) "Break complete" else "Session complete"
        val completeCuePosted = dispatchWatchCueIfEnabled(
            event = WatchCueEvent.END,
            preset = preset,
            detail = "$completeDetailPrefix · ${formatElapsedClock(completedSec * 1000L)}",
            canFinishAndLog = false,
        )
        if (!completeCuePosted) {
            WatchNotificationHelper.cancelWatchCue(this)
        }
        app.audioEngine.playBell(
            sound = endSound,
            strikes = preset.endBellStrikes,
            vibrate = !completeCuePosted && (isEffectivelySilent() || vibrationFallback || endSound == BellSound.NONE),
            strikeIntervalSec = preset.bellStrikeIntervalSec,
            onStrike = { TimerStateHolder.recordBellPulse() },
        )
        app.dndManager.restoreDndIfChanged()

        val retreatPlanId = activeRetreatPlanId
        val retreatBlockIdx = activeRetreatBlockIndex
        val retreatIsBreak = activeRetreatIsBreak

        ringOutJob = serviceScope.launch {
            if (retreatIsBreak) {
                if (retreatPlanId != null && retreatBlockIdx >= 0) {
                    app.repository.completeRetreatBlock(retreatPlanId, retreatBlockIdx)
                }
                TimerStateHolder.dismissCompletion(basePresetFromDb ?: preset, breathCadence)
                StillnessTileService.requestRefresh(this@MeditationTimerService)
                delay(computeEndBellRingOutDelayMs(preset))
                if (!TimerStateHolder.state.value.isActiveSession) {
                    abandonAudioFocus()
                    releaseWakeLock()
                    stopForegroundCompat()
                    stopSelf()
                }
                return@launch
            }

            val autoTags = if (retreatPlanId != null && retreatBlockIdx >= 0) {
                PracticeTags.encode(listOf("Retreat"))
            } else {
                ""
            }
            val session = MeditationSession(
                startTimestamp = sessionStartWallMillis.takeIf { it > 0L }
                    ?: System.currentTimeMillis(),
                durationSeconds = completedSec,
                presetName = preset.name,
                notes = "",
                tags = autoTags,
            )
            val loggedId = app.repository.logSession(session)
            if (retreatPlanId != null && retreatBlockIdx >= 0) {
                app.repository.completeRetreatBlock(retreatPlanId, retreatBlockIdx)
            }
            if (healthConnectEnabled) {
                app.healthConnectManager.writeSessionIfPermitted(session.copy(id = loggedId))
            }
            val allSessions = app.repository.getAllSessionsOnce()
            val updatedStats = StreakCalculator.compute(
                sessions = allSessions,
                dailyGoalSeconds = dailyGoalSeconds,
                weeklyGraceDays = weeklyGraceDays,
            )
            StillnessWidgetUpdater.updateAllAsync(this@MeditationTimerService)

            if (quietPostSitClose) {
                TimerStateHolder.completeQuietly(
                    preset = basePresetFromDb ?: preset,
                    breathCadence = breathCadence,
                    summary = formatQuietLoggedSummary(completedSec, preset.name),
                )
            } else {
                TimerStateHolder.update {
                    it.copy(
                        phase = TimerPhase.COMPLETED,
                        remainingMillis = 0L,
                        overtimeMillis = 0L,
                        cooldownRemainingMillis = 0L,
                        elapsedMeditationSec = completedSec,
                        pausedByInterruption = false,
                        pausedFromPhase = null,
                        completedSessionId = loggedId,
                        completedDurationSec = completedSec,
                        completedStreak = updatedStats.currentStreak,
                        completedDaysLast30 = updatedStats.daysLast30,
                        completedDaysLast7 = updatedStats.daysLast7,
                        completedWeeklyTargetDays = updatedStats.weeklyTargetDays,
                        completedGraceDaysRemaining = updatedStats.graceDaysRemainingLast7,
                    )
                }
            }
            StillnessTileService.requestRefresh(this@MeditationTimerService)
            // Keep foreground service, audio focus, & wake lock alive until the final bell decays naturally into silence
            delay(computeEndBellRingOutDelayMs(preset))
            if (!TimerStateHolder.state.value.isActiveSession) {
                abandonAudioFocus()
                releaseWakeLock()
                stopForegroundCompat()
                stopSelf()
            }
        }
    }

    private fun formatReEntryRemaining(remainingMillis: Long): String {
        val totalSeconds = ((remainingMillis + 999L) / 1000L).coerceAtLeast(0L)
        return if (totalSeconds >= 60L) {
            formatClock(remainingMillis)
        } else {
            "${totalSeconds}s"
        }
    }

    private fun formatQuietLoggedSummary(durationSec: Int, presetName: String): String {
        val durText = when {
            durationSec < 60 -> "${durationSec.coerceAtLeast(1)} sec"
            durationSec < 3600 -> "${durationSec / 60} min"
            else -> {
                val h = durationSec / 3600
                val m = (durationSec % 3600) / 60
                if (m == 0) "${h}h" else "${h}h ${m}m"
            }
        }
        return "Logged $durText · $presetName"
    }

    private fun computeEndBellRingOutDelayMs(preset: MeditationPreset): Long {
        val endSound = effectiveBellSound(preset.endBellEnum)
        return computeEndBellRingOutDelayMs(
            endSound = endSound,
            strikes = preset.endBellStrikes,
            strikeIntervalSec = preset.bellStrikeIntervalSec,
            bellDurationSecOverride = app.audioEngine.bellDurationSec(endSound),
        )
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    /**
     * Activates a lightweight framework [MediaSession] strictly while a meditation session is
     * running/paused/in-overtime so hands-free voice commands ("Pause", "Resume", "Stop") and
     * Bluetooth earbud buttons work across Android 7.0–16 without hijacking music/podcasts when idle.
     */
    private fun activateMediaSession(preset: MeditationPreset) {
        releaseMediaSession()
        val session = runCatching {
            MediaSession(this, "QuiesceMeditationSession").apply {
                setCallback(
                    object : MediaSession.Callback() {
                        override fun onPlay() {
                            serviceScope.launch { resumeSession() }
                        }

                        override fun onPause() {
                            serviceScope.launch {
                                autoResumeOnFocusGain = false
                                pauseSession(pausedByInterruption = false)
                            }
                        }

                        override fun onStop() {
                            serviceScope.launch {
                                val current = TimerStateHolder.state.value
                                if (current.phase == TimerPhase.OVERTIME ||
                                    (current.phase == TimerPhase.PAUSED && wasPausedInOvertime)
                                ) {
                                    finishOvertime()
                                } else {
                                    stopEarly(logElapsed = true)
                                }
                            }
                        }

                        override fun onCustomAction(action: String, extras: Bundle?) {
                            if (action == ACTION_STOP_DISCARD) {
                                serviceScope.launch { stopEarly(logElapsed = false) }
                            }
                        }

                        override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                            val event = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                            } else {
                                @Suppress("DEPRECATION")
                                mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                            } ?: return super.onMediaButtonEvent(mediaButtonIntent)
                            if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) {
                                return true
                            }
                            return when (event.keyCode) {
                                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                                KeyEvent.KEYCODE_HEADSETHOOK,
                                -> {
                                    serviceScope.launch {
                                        if (TimerStateHolder.state.value.phase == TimerPhase.PAUSED) {
                                            resumeSession()
                                        } else {
                                            autoResumeOnFocusGain = false
                                            pauseSession(pausedByInterruption = false)
                                        }
                                    }
                                    true
                                }
                                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                                    onPlay()
                                    true
                                }
                                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                                    onPause()
                                    true
                                }
                                KeyEvent.KEYCODE_MEDIA_STOP -> {
                                    onStop()
                                    true
                                }
                                else -> super.onMediaButtonEvent(mediaButtonIntent)
                            }
                        }
                    },
                    Handler(Looper.getMainLooper()),
                )

                val metadataBuilder = MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, preset.name)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, getString(R.string.app_short_name))
                val resolvedDurationSec = preset.resolvedDurationSec(breathCadence)
                if (!preset.isFreeSit && !preset.hasOpenEndedFinalStage && resolvedDurationSec > 0) {
                    metadataBuilder.putLong(MediaMetadata.METADATA_KEY_DURATION, resolvedDurationSec * 1000L)
                }
                setMetadata(metadataBuilder.build())
                isActive = true
            }
        }.getOrNull()
        mediaSession = session
    }

    /**
     * Publishes playback state strictly on phase transitions (zero per-second Binder IPC).
     */
    private fun updateMediaSessionState(phase: TimerPhase, elapsedMs: Long = 0L) {
        val session = mediaSession ?: return
        val (pbState, speed, actions) = when (phase) {
            TimerPhase.WARMUP, TimerPhase.RUNNING, TimerPhase.OVERTIME, TimerPhase.COOLOFF -> Triple(
                PlaybackState.STATE_PLAYING,
                1.0f,
                PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP,
            )
            TimerPhase.PAUSED -> Triple(
                PlaybackState.STATE_PAUSED,
                0.0f,
                PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP,
            )
            else -> Triple(PlaybackState.STATE_STOPPED, 0.0f, 0L)
        }
        runCatching {
            val state = PlaybackState.Builder()
                .setActions(actions)
                .setState(pbState, elapsedMs.coerceAtLeast(0L), speed, SystemClock.elapsedRealtime())
                .addCustomAction(
                    ACTION_STOP_DISCARD,
                    getString(R.string.shortcut_discard_session_short),
                    R.drawable.ic_notif_stop,
                )
                .build()
            session.setPlaybackState(state)
        }
    }

    private fun releaseMediaSession() {
        val session = mediaSession ?: return
        mediaSession = null
        runCatching {
            val stopped = PlaybackState.Builder()
                .setState(PlaybackState.STATE_STOPPED, 0L, 0f, SystemClock.elapsedRealtime())
                .build()
            session.setPlaybackState(stopped)
            session.isActive = false
            session.release()
        }
    }

    private fun acquireWakeLock() {
        val now = SystemClock.elapsedRealtime()
        if (wakeLock?.isHeld == true) {
            wakeLock?.acquire(WAKELOCK_TIMEOUT_MS)
            wakeLockAcquiredAtRealtime = now
            return
        }
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Stillness::TimerWakeLock").apply {
            setReferenceCounted(false)
            acquire(WAKELOCK_TIMEOUT_MS)
        }
        wakeLockAcquiredAtRealtime = now
    }

    private fun renewWakeLockIfNeeded(nowRealtime: Long) {
        val current = TimerStateHolder.state.value
        val preset = activePreset
        val isUnboundedMode = current.phase == TimerPhase.OVERTIME ||
            inOpenEndedFinalStage ||
            (preset?.isFreeSit == true && current.phase == TimerPhase.RUNNING)
        if (isUnboundedMode && sessionStartedRealtime > 0L) {
            val capMs = openSessionWakeLockCapHours.coerceIn(1, 12) * 3_600_000L
            if (nowRealtime - sessionStartedRealtime >= capMs) {
                if (!wakeLockCapReached) {
                    wakeLockCapReached = true
                    releaseWakeLock()
                }
                return
            }
        }
        if (nowRealtime - wakeLockAcquiredAtRealtime >= WAKELOCK_RENEW_INTERVAL_MS) {
            acquireWakeLock()
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
        wakeLockAcquiredAtRealtime = 0L
    }

    private fun refreshActiveNotificationFromPrefs() {
        if (!TimerStateHolder.state.value.isActiveSession) return
        serviceScope.launch {
            val prefs = app.preferencesRepository.getPreferencesOnce()
            aodTimerEnabled = prefs.aodTimerEnabled
            watchBridgeMode = prefs.watchBridgeMode
            watchCueOnStart = prefs.watchCueOnStart
            watchCueOnInterval = prefs.watchCueOnInterval
            watchCueOnEnd = prefs.watchCueOnEnd
            if (watchBridgeMode == WatchBridgeMode.QUIET_WATCH) {
                WatchNotificationHelper.cancelWatchCue(this@MeditationTimerService)
            } else {
                syncWatchControlsCardForCurrentState()
            }
            lastNotificationSec = -1L
            lastAodProgressBucket = -1
            postActiveNotificationForCurrentState()
        }
    }

    private fun dispatchWatchCueIfEnabled(
        event: WatchCueEvent,
        preset: MeditationPreset,
        detail: String? = null,
        canFinishAndLog: Boolean = false,
        chronometerBaseWallMs: Long? = null,
        chronometerCountDown: Boolean = true,
    ): Boolean {
        if (!WatchNotificationHelper.shouldSendWatchCue(
                mode = watchBridgeMode,
                event = event,
                cueOnStart = watchCueOnStart,
                cueOnInterval = watchCueOnInterval,
                cueOnEnd = watchCueOnEnd,
            )
        ) {
            return false
        }
        return WatchNotificationHelper.postWatchCue(
            context = this,
            event = event,
            presetName = preset.name,
            detail = detail,
            canFinishAndLog = canFinishAndLog,
            isRetreatBreak = activeRetreatIsBreak,
            chronometerBaseWallMs = chronometerBaseWallMs,
            chronometerCountDown = chronometerCountDown,
        )
    }

    /**
     * Keeps a quiet, non-ongoing companion card bridged to paired smartwatches (Pixel Watch / Wear OS,
     * Galaxy Watch, Garmin, Fitbit) during active sessions so Pause/Resume/Stop controls are always
     * reachable on the wrist even though Wear OS does not bridge ongoing foreground notifications.
     */
    private fun syncWatchControlsCardForCurrentState() {
        if (!WatchNotificationHelper.shouldBridgeSessionNotification(watchBridgeMode)) {
            WatchNotificationHelper.cancelWatchCue(this)
            return
        }
        val preset = activePreset ?: return
        val current = TimerStateHolder.state.value
        val nowRealtime = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()

        when (current.phase) {
            TimerPhase.WARMUP -> {
                val remaining = (phaseEndRealtime - nowRealtime).coerceAtLeast(0L)
                WatchNotificationHelper.postWatchControlsCard(
                    context = this,
                    title = preset.name,
                    body = "Preparing to practice",
                    isPaused = false,
                    canFinishAndLog = false,
                    chronometerBaseWallMs = nowWall + remaining,
                    chronometerCountDown = true,
                )
            }
            TimerPhase.RUNNING -> {
                if (inOpenEndedFinalStage) {
                    val openMs = (openEndedStageAccumulatedMillis + (nowRealtime - openEndedStageSegmentStartRealtime))
                        .coerceAtLeast(0L)
                    val stageName = preset.stages.lastOrNull()?.label ?: "Open Silence"
                    WatchNotificationHelper.postWatchControlsCard(
                        context = this,
                        title = preset.name,
                        body = "$stageName · Open-ended",
                        isPaused = false,
                        canFinishAndLog = true,
                        chronometerBaseWallMs = nowWall - openMs,
                        chronometerCountDown = false,
                    )
                } else if (preset.isFreeSit) {
                    val elapsedMs = (freeSitAccumulatedMillis + (nowRealtime - freeSitSegmentStartRealtime))
                        .coerceAtLeast(0L)
                    WatchNotificationHelper.postWatchControlsCard(
                        context = this,
                        title = preset.name,
                        body = "Open session",
                        isPaused = false,
                        canFinishAndLog = (elapsedMs / 1000L) >= 30L,
                        chronometerBaseWallMs = nowWall - elapsedMs,
                        chronometerCountDown = false,
                    )
                } else {
                    val remaining = (phaseEndRealtime - nowRealtime).coerceAtLeast(0L)
                    val totalMs = preset.durationSec * 1000L
                    val elapsedMs = (totalMs - remaining).coerceIn(0L, totalMs)
                    val elapsedSec = (elapsedMs / 1000L).toInt().coerceIn(0, preset.durationSec)
                    val (stageIdx, _) = TimerStateHolder.resolveStageProgress(preset.stages, elapsedMs)
                    WatchNotificationHelper.postWatchControlsCard(
                        context = this,
                        title = preset.name,
                        body = timedNotificationText(preset, remaining, stageIdx, forAod = true),
                        isPaused = false,
                        canFinishAndLog = elapsedSec >= 30,
                        isRetreatBreak = activeRetreatIsBreak,
                        chronometerBaseWallMs = nowWall + remaining,
                        chronometerCountDown = true,
                    )
                }
            }
            TimerPhase.OVERTIME -> {
                val overtimeMs = (overtimeAccumulatedMillis + (nowRealtime - overtimeSegmentStartRealtime))
                    .coerceAtLeast(0L)
                WatchNotificationHelper.postWatchControlsCard(
                    context = this,
                    title = preset.name,
                    body = "Overtime · Continuing",
                    isPaused = false,
                    isOvertime = true,
                    canFinishAndLog = true,
                    chronometerBaseWallMs = nowWall - overtimeMs,
                    chronometerCountDown = false,
                )
            }
            TimerPhase.COOLOFF -> {
                val remaining = (phaseEndRealtime - nowRealtime).coerceAtLeast(0L)
                WatchNotificationHelper.postWatchControlsCard(
                    context = this,
                    title = preset.name,
                    body = "Gentle re-entry",
                    isPaused = false,
                    canFinishAndLog = true,
                    chronometerBaseWallMs = nowWall + remaining,
                    chronometerCountDown = true,
                )
            }
            TimerPhase.PAUSED -> {
                val pausedPrefix = if (current.pausedByInterruption) "Paused (Call/Audio)" else "Paused"
                val detail = when {
                    wasPausedInOvertime -> "$pausedPrefix · +${formatElapsedClock(overtimeAccumulatedMillis)}"
                    wasPausedInCooloff -> "$pausedPrefix · ${formatReEntryRemaining(pausedRemainingMillis)} re-entry"
                    inOpenEndedFinalStage -> "$pausedPrefix · ${formatElapsedClock(openEndedStageAccumulatedMillis)}"
                    preset.isFreeSit && !wasPausedInWarmup ->
                        "$pausedPrefix · ${formatElapsedClock(freeSitAccumulatedMillis)}"
                    wasPausedInWarmup -> "$pausedPrefix · ${((pausedRemainingMillis + 999L) / 1000L)}s prep"
                    else -> "$pausedPrefix · ${formatClock(pausedRemainingMillis)}"
                }
                WatchNotificationHelper.postWatchControlsCard(
                    context = this,
                    title = preset.name,
                    body = detail,
                    isPaused = true,
                    isOvertime = wasPausedInOvertime,
                    canFinishAndLog = current.elapsedMeditationSec >= 30,
                    isRetreatBreak = activeRetreatIsBreak,
                    chronometerBaseWallMs = null,
                )
            }
            else -> WatchNotificationHelper.cancelWatchCue(this)
        }
    }

    private fun postActiveNotificationForCurrentState() {
        val preset = activePreset ?: return
        val current = TimerStateHolder.state.value
        val nowRealtime = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()

        val spec = when (current.phase) {
            TimerPhase.WARMUP -> {
                val remaining = (phaseEndRealtime - nowRealtime).coerceAtLeast(0L)
                NotificationTimerSpec(
                    title = preset.name,
                    text = if (aodTimerEnabled) "Preparing to practice" else "Prepare · ${((remaining + 999L) / 1000L)}s",
                    isPaused = false,
                    chronometerBaseWallMs = nowWall + remaining,
                    chronometerCountDown = true,
                )
            }
            TimerPhase.RUNNING -> {
                if (inOpenEndedFinalStage) {
                    val openMs = (openEndedStageAccumulatedMillis + (nowRealtime - openEndedStageSegmentStartRealtime))
                        .coerceAtLeast(0L)
                    val stageName = preset.stages.lastOrNull()?.label ?: "Open Silence"
                    NotificationTimerSpec(
                        title = preset.name,
                        text = if (aodTimerEnabled) "$stageName · Open-ended" else "$stageName · ${formatElapsedClock(openMs)}",
                        isPaused = false,
                        canFinishAndLog = true,
                        chronometerBaseWallMs = nowWall - openMs,
                        chronometerCountDown = false,
                    )
                } else if (preset.isFreeSit) {
                    val elapsedMs = (freeSitAccumulatedMillis + (nowRealtime - freeSitSegmentStartRealtime))
                        .coerceAtLeast(0L)
                    NotificationTimerSpec(
                        title = preset.name,
                        text = if (aodTimerEnabled) "Open session · Mindfulness" else "Open session · ${formatElapsedClock(elapsedMs)}",
                        isPaused = false,
                        canFinishAndLog = (elapsedMs / 1000L) >= 30L,
                        chronometerBaseWallMs = nowWall - elapsedMs,
                        chronometerCountDown = false,
                    )
                } else {
                    val remaining = (phaseEndRealtime - nowRealtime).coerceAtLeast(0L)
                    val totalMs = preset.durationSec * 1000L
                    val elapsedMs = (totalMs - remaining).coerceIn(0L, totalMs)
                    val elapsedSec = (elapsedMs / 1000L)
                        .toInt()
                        .coerceIn(0, preset.durationSec)
                    if (aodTimerEnabled) {
                        lastAodProgressBucket = elapsedSec / 30
                    }
                    val (stageIdx, _) = TimerStateHolder.resolveStageProgress(preset.stages, elapsedMs)
                    NotificationTimerSpec(
                        title = preset.name,
                        text = timedNotificationText(preset, remaining, stageIdx, forAod = aodTimerEnabled),
                        isPaused = false,
                        canFinishAndLog = elapsedSec >= 30,
                        chronometerBaseWallMs = nowWall + remaining,
                        chronometerCountDown = true,
                        progressMax = preset.durationSec,
                        progressCurrent = elapsedSec,
                    )
                }
            }
            TimerPhase.OVERTIME -> {
                val overtimeMs = (overtimeAccumulatedMillis + (nowRealtime - overtimeSegmentStartRealtime))
                    .coerceAtLeast(0L)
                NotificationTimerSpec(
                    title = preset.name,
                    text = if (aodTimerEnabled) "Overtime · Continuing" else "Overtime · +${formatElapsedClock(overtimeMs)}",
                    isPaused = false,
                    isOvertime = true,
                    canFinishAndLog = true,
                    chronometerBaseWallMs = nowWall - overtimeMs,
                    chronometerCountDown = false,
                )
            }
            TimerPhase.COOLOFF -> {
                val remaining = (phaseEndRealtime - nowRealtime).coerceAtLeast(0L)
                NotificationTimerSpec(
                    title = preset.name,
                    text = if (aodTimerEnabled) "Gentle re-entry" else "Re-entry · ${formatReEntryRemaining(remaining)}",
                    isPaused = false,
                    canFinishAndLog = true,
                    chronometerBaseWallMs = nowWall + remaining,
                    chronometerCountDown = true,
                )
            }
            TimerPhase.PAUSED -> {
                val pausedPrefix = if (current.pausedByInterruption) "Paused (Call/Audio)" else "Paused"
                val detail = when {
                    wasPausedInOvertime -> "$pausedPrefix · +${formatElapsedClock(overtimeAccumulatedMillis)}"
                    wasPausedInCooloff -> "$pausedPrefix · ${formatReEntryRemaining(pausedRemainingMillis)} re-entry"
                    inOpenEndedFinalStage -> "$pausedPrefix · ${formatElapsedClock(openEndedStageAccumulatedMillis)}"
                    preset.isFreeSit && !wasPausedInWarmup ->
                        "$pausedPrefix · ${formatElapsedClock(freeSitAccumulatedMillis)}"
                    wasPausedInWarmup -> "$pausedPrefix · ${((pausedRemainingMillis + 999L) / 1000L)}s prep"
                    else -> "$pausedPrefix · ${formatClock(pausedRemainingMillis)}"
                }
                NotificationTimerSpec(
                    title = preset.name,
                    text = detail,
                    isPaused = true,
                    isOvertime = wasPausedInOvertime,
                    canFinishAndLog = current.elapsedMeditationSec >= 30,
                    shortCriticalText = "Paused",
                )
            }
            else -> return
        }
        updateNotification(spec)
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val lowChannel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_timer_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notif_channel_timer_desc)
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_SECRET
            }
            // Dedicated silent public channel with IMPORTANCE_DEFAULT so Android renders the
            // live Chronometer timer on the Lock Screen, Always-On Display, and Android 16 Live Updates.
            val aodChannel = NotificationChannel(
                CHANNEL_ID_AOD,
                getString(R.string.notif_channel_aod_timer_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = getString(R.string.notif_channel_aod_timer_desc)
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(lowChannel)
            nm.createNotificationChannel(aodChannel)
        }
        WatchNotificationHelper.ensureWatchCueChannel(this)
    }

    private data class NotificationTimerSpec(
        val title: String,
        val text: String,
        val isPaused: Boolean,
        val isOvertime: Boolean = false,
        val isEnding: Boolean = false,
        val canFinishAndLog: Boolean = false,
        val chronometerBaseWallMs: Long? = null,
        val chronometerCountDown: Boolean = true,
        val progressMax: Int = 0,
        val progressCurrent: Int = 0,
        val shortCriticalText: String? = null,
    )

    private fun updateNotificationIfNeeded(
        spec: NotificationTimerSpec,
        secKey: Long,
    ) {
        if (secKey == lastNotificationSec) return
        lastNotificationSec = secKey
        updateNotification(spec)
    }

    private fun updateNotification(spec: NotificationTimerSpec) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(spec))
    }

    private fun buildNotification(spec: NotificationTimerSpec): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        // Keep the ongoing foreground notification strictly local to the phone (Lock Screen / AOD /
        // Android 16 Live Updates). Wear OS drops ongoing notifications on most watches anyway, and
        // WatchNotificationHelper bridges a dedicated non-ongoing companion card (ID 1002) when Watch
        // Controls or Wrist Cues is enabled, avoiding duplicate cards on Wear OS 7+.
        val channelId = if (aodTimerEnabled) CHANNEL_ID_AOD else CHANNEL_ID
        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_qs_stillness)
            .setContentTitle(spec.title)
            .setContentText(spec.text)
            .setOngoing(true)
            .setLocalOnly(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(
                if (aodTimerEnabled) {
                    NotificationCompat.VISIBILITY_PUBLIC
                } else {
                    NotificationCompat.VISIBILITY_SECRET
                }
            )
            .setContentIntent(openIntent)

        if (aodTimerEnabled) {
            // Keep the AOD notification acoustically silent via CHANNEL_ID_AOD (sound=null, vibration=off)
            // without calling setSilent(true), which demotes notifications into SystemUI's silent bucket
            // and causes Android/OEM lock screens to hide the AOD widget after waking & unlocking.
            builder.setPriority(NotificationCompat.PRIORITY_DEFAULT)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                builder.setSound(null).setVibrate(longArrayOf()).setDefaults(0)
            }
            // Request promotion to Android 16 Live Updates (AOD & lock screen)
            builder.setRequestPromotedOngoing(!spec.isEnding)
            val baseWallMs = spec.chronometerBaseWallMs
            if (!spec.isEnding && !spec.isPaused && baseWallMs != null) {
                builder
                    .setShowWhen(true)
                    .setWhen(baseWallMs)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(spec.chronometerCountDown)
            } else {
                builder
                    .setShowWhen(false)
                    .setUsesChronometer(false)
                    .setChronometerCountDown(false)
                spec.shortCriticalText?.let { builder.setShortCriticalText(it) }
            }
        } else {
            builder
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setRequestPromotedOngoing(false)
                .setShowWhen(false)
                .setUsesChronometer(false)
                .setChronometerCountDown(false)
        }

        if (spec.progressMax > 0 && !spec.isPaused && !spec.isOvertime && !spec.isEnding) {
            builder.setProgress(spec.progressMax, spec.progressCurrent.coerceIn(0, spec.progressMax), false)
        }

        val actions = if (spec.isEnding) {
            emptyList()
        } else {
            WatchNotificationHelper.buildSessionActions(
                context = this,
                isPaused = spec.isPaused,
                isOvertime = spec.isOvertime,
                canFinishAndLog = spec.canFinishAndLog,
                isRetreatBreak = activeRetreatIsBreak,
            )
        }
        actions.forEach { builder.addAction(it) }

        return builder.build()
    }

    private fun formatClock(millis: Long): String {
        val totalSec = ((millis + 999L) / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "%02d:%02d".format(mins, secs)
    }

    private fun formatElapsedClock(millis: Long): String {
        val totalSec = (millis / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }

    override fun onDestroy() {
        startSessionJob?.cancel()
        prefsObserverJob?.cancel()
        tickJob?.cancel()
        ringOutJob?.cancel()
        screenOffRefreshJob?.cancel()
        screenOffRefreshJob = null
        sessionInitialized = false
        if (noisyReceiverRegistered) {
            runCatching { unregisterReceiver(noisyAudioReceiver) }
            noisyReceiverRegistered = false
        }
        if (screenStateReceiverRegistered) {
            runCatching { unregisterReceiver(screenStateReceiver) }
            screenStateReceiverRegistered = false
        }
        if (audioDeviceCallbackRegistered) {
            runCatching { audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback) }
            audioDeviceCallbackRegistered = false
        }
        app.audioEngine.cancelBreathHaptic()
        app.audioEngine.fadeOutBells()
        app.audioEngine.stopAmbient()
        releaseMediaSession()
        abandonAudioFocus()
        app.dndManager.restoreDndIfChanged()
        releaseWakeLock()
        // If Android/OEM battery optimizer killed the service mid-session, reset UI state
        // so the timer screen never remains stuck in an unresponsive active state.
        if (TimerStateHolder.state.value.isActiveSession) {
            WatchNotificationHelper.cancelWatchCue(this)
            TimerStateHolder.dismissCompletion(basePresetFromDb ?: activePreset, breathCadence)
            StillnessTileService.requestRefresh(this)
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val AMBIENT_ENDING_FADE_MS = 30_000L
        private const val WAKELOCK_TIMEOUT_MS = 2 * 60 * 60 * 1000L // 2h rolling cap
        private const val WAKELOCK_RENEW_INTERVAL_MS = 90 * 60 * 1000L // renew every 90m
        const val CHANNEL_ID = "stillness_timer_channel"
        const val CHANNEL_ID_AOD = "stillness_timer_aod_channel"
        const val NOTIFICATION_ID = 1001

        /**
         * Computes the smooth logarithmic ambient fade-out multiplier for both timed sessions
         * and open sessions with an optional REM-safe auto-stop timer.
         */
        internal fun computeAmbientFadeMultiplier(
            elapsedMs: Long,
            totalDurationMs: Long?,
            fadeOutSec: Int,
            autoStopMin: Int,
        ): Float {
            val autoStopMs = if (autoStopMin > 0) autoStopMin.coerceIn(1, 120) * 60_000L else null
            val effectiveCutoffMs = when {
                totalDurationMs != null && autoStopMs != null -> minOf(totalDurationMs, autoStopMs)
                totalDurationMs != null -> totalDurationMs
                autoStopMs != null -> autoStopMs
                else -> return 1.0f
            }
            if (effectiveCutoffMs < 20_000L) return 1.0f
            val requestedFadeMs = fadeOutSec.coerceIn(10, 60) * 1000L
            val fadeWindowMs = minOf(requestedFadeMs, effectiveCutoffMs / 2L).coerceAtLeast(5_000L)
            val remainingMs = (effectiveCutoffMs - elapsedMs).coerceAtLeast(0L)
            if (remainingMs <= 0L) return 0f
            if (remainingMs >= fadeWindowMs) return 1.0f
            val fractionRemaining = (remainingMs.toFloat() / fadeWindowMs.toFloat()).coerceIn(0f, 1f)
            return AmbientSoundSynthesizer.computeLogarithmicFadeGain(fractionRemaining)
        }

        /**
         * Computes how long the foreground service and wake lock must stay alive after triggering
         * the ending bell so the final strike decays naturally into silence (accounting for
         * AudioTrack pre-roll, output pipeline latency, and full synthesized bell duration).
         */
        internal fun computeEndBellRingOutDelayMs(
            endSound: BellSound,
            strikes: Int,
            strikeIntervalSec: Int,
            bellDurationSecOverride: Double? = null,
        ): Long {
            val clampedStrikes = strikes.coerceIn(1, 3)
            val spacingMs = AcousticAudioEngine.computeStrikeSpacingMs(
                sound = endSound,
                strikeIntervalSec = strikeIntervalSec,
            )
            val tailMs = if (endSound == BellSound.NONE) {
                800L
            } else {
                val durationSec = (bellDurationSecOverride ?: BellSynthesizer.durationSec(endSound))
                    .coerceAtLeast(0.5)
                (durationSec * 1000.0).toLong() + 1_200L
            }
            return ((clampedStrikes - 1) * spacingMs) + tailMs
        }

        internal const val PRE_END_PROXIMITY_SUPPRESS_SEC = 10

        /**
         * Suppresses non-stage interval milestones within [PRE_END_PROXIMITY_SUPPRESS_SEC] of the
         * pre-ending transition bell so two bells never ring within seconds of each other.
         */
        internal fun shouldSuppressMilestoneForPreEndBell(
            milestoneSec: Int,
            durationSec: Int,
            preEndBellSec: Int,
        ): Boolean {
            if (preEndBellSec <= 0 || durationSec <= preEndBellSec) return false
            val preEndAtSec = durationSec - preEndBellSec
            return kotlin.math.abs(milestoneSec - preEndAtSec) <= PRE_END_PROXIMITY_SUPPRESS_SEC
        }

        /**
         * Plays the ending chimes whenever an active meditation session (timed or open) is finished
         * early, except during pre-session warmup (meditation hasn't started yet), overtime
         * (ending chimes already sounded upon entering overtime), or an explicit quiet discard.
         */
        internal fun shouldPlayEndingBellOnEarlyStop(
            phase: TimerPhase,
            wasPausedInWarmup: Boolean,
            wasPausedInOvertime: Boolean,
            logElapsed: Boolean = true,
        ): Boolean {
            if (!logElapsed) return false
            return when (phase) {
                TimerPhase.RUNNING, TimerPhase.COOLOFF -> true
                TimerPhase.PAUSED -> !wasPausedInWarmup && !wasPausedInOvertime
                TimerPhase.WARMUP, TimerPhase.OVERTIME, TimerPhase.IDLE, TimerPhase.COMPLETED -> false
            }
        }

        const val ACTION_START = "com.example.action.START_TIMER"
        const val ACTION_PAUSE = "com.example.action.PAUSE_TIMER"
        const val ACTION_RESUME = "com.example.action.RESUME_TIMER"
        const val ACTION_STOP_DISCARD = "com.example.action.STOP_DISCARD"
        const val ACTION_STOP_FINISH = "com.example.action.STOP_FINISH"
        const val ACTION_STOP_GROUNDING = "com.example.action.STOP_GROUNDING"
        const val ACTION_FINISH_OVERTIME = "com.example.action.FINISH_OVERTIME"
        const val ACTION_STRIKE_BELL = "com.example.action.STRIKE_BELL"
        const val ACTION_REFRESH_NOTIFICATION = "com.example.action.REFRESH_NOTIFICATION"

        const val EXTRA_PRESET_ID = "extra_preset_id"
        const val EXTRA_DURATION_SEC = "extra_duration_sec"
        const val EXTRA_FORCE_DURATION_OVERRIDE = "extra_force_duration_override"
        const val EXTRA_RETREAT_PLAN_ID = "extra_retreat_plan_id"
        const val EXTRA_RETREAT_BLOCK_INDEX = "extra_retreat_block_index"
        const val EXTRA_RETREAT_BLOCK_LABEL = "extra_retreat_block_label"
        const val EXTRA_RETREAT_IS_BREAK = "extra_retreat_is_break"
        const val EXTRA_RETREAT_BELL_ID = "extra_retreat_bell_id"
        const val EXTRA_RETREAT_AMBIENT_ID = "extra_retreat_ambient_id"
        const val EXTRA_RETREAT_PRESERVE_STAGES = "extra_retreat_preserve_stages"

        fun start(
            context: Context,
            presetId: Long,
            durationOverrideSec: Int = -1,
            forceDurationOverride: Boolean = false,
            retreatPlanId: Long? = null,
            retreatBlockIndex: Int = -1,
            retreatBlockLabel: String? = null,
            retreatIsBreak: Boolean = false,
            retreatBellId: String? = null,
            retreatAmbientId: String? = null,
            retreatPreserveStages: Boolean = true,
        ) {
            val intent = Intent(context, MeditationTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PRESET_ID, presetId)
                putExtra(EXTRA_DURATION_SEC, durationOverrideSec)
                putExtra(EXTRA_FORCE_DURATION_OVERRIDE, forceDurationOverride)
                if (retreatPlanId != null && retreatBlockIndex >= 0) {
                    putExtra(EXTRA_RETREAT_PLAN_ID, retreatPlanId)
                    putExtra(EXTRA_RETREAT_BLOCK_INDEX, retreatBlockIndex)
                    putExtra(EXTRA_RETREAT_BLOCK_LABEL, retreatBlockLabel)
                    putExtra(EXTRA_RETREAT_IS_BREAK, retreatIsBreak)
                    putExtra(EXTRA_RETREAT_BELL_ID, retreatBellId)
                    putExtra(EXTRA_RETREAT_AMBIENT_ID, retreatAmbientId)
                    putExtra(EXTRA_RETREAT_PRESERVE_STAGES, retreatPreserveStages)
                }
            }
            ContextCompat.startForegroundService(context, intent)
        }

        private fun sendServiceActionSafely(context: Context, action: String) {
            runCatching {
                context.startService(
                    Intent(context, MeditationTimerService::class.java).apply { this.action = action }
                )
            }.onFailure {
                // If the service is no longer running and Android blocks background startService,
                // keep UI state consistent rather than crashing.
                if (action == ACTION_STOP_DISCARD ||
                    action == ACTION_STOP_FINISH ||
                    action == ACTION_STOP_GROUNDING ||
                    action == ACTION_FINISH_OVERTIME
                ) {
                    TimerStateHolder.dismissCompletion(null)
                }
            }
        }

        fun pause(context: Context) {
            sendServiceActionSafely(context, ACTION_PAUSE)
        }

        fun resume(context: Context) {
            sendServiceActionSafely(context, ACTION_RESUME)
        }

        fun stop(context: Context, logElapsed: Boolean) {
            sendServiceActionSafely(
                context,
                if (logElapsed) ACTION_STOP_FINISH else ACTION_STOP_DISCARD,
            )
        }

        fun stopForGrounding(context: Context) {
            sendServiceActionSafely(context, ACTION_STOP_GROUNDING)
        }

        fun finishOvertime(context: Context) {
            sendServiceActionSafely(context, ACTION_FINISH_OVERTIME)
        }

        fun strikeBell(context: Context) {
            sendServiceActionSafely(context, ACTION_STRIKE_BELL)
        }

        fun refreshNotification(context: Context) {
            sendServiceActionSafely(context, ACTION_REFRESH_NOTIFICATION)
        }
    }
}
