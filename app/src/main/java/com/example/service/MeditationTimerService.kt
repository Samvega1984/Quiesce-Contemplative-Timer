package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.StillnessApplication
import com.example.audio.AcousticAudioEngine
import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.IntervalMode
import com.example.data.stats.StreakCalculator
import com.example.widget.StillnessWidgetUpdater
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
    private var tickJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private lateinit var app: StillnessApplication

    private var activePreset: MeditationPreset? = null
    private var vibrationFallback: Boolean = true
    private var autoDndEnabled: Boolean = false
    private var overtimeEnabled: Boolean = false
    private var pauseOnInterruption: Boolean = true
    private var aodTimerEnabled: Boolean = true

    private var phaseEndRealtime: Long = 0L
    private var pausedRemainingMillis: Long = 0L
    private var freeSitSegmentStartRealtime: Long = 0L
    private var freeSitAccumulatedMillis: Long = 0L
    private var overtimeSegmentStartRealtime: Long = 0L
    private var overtimeAccumulatedMillis: Long = 0L
    private var wasPausedInWarmup: Boolean = false
    private var wasPausedInOvertime: Boolean = false
    private var sessionStartWallMillis: Long = 0L
    private var firedIntervals = mutableSetOf<Int>()
    private var lastNotificationSec: Long = -1L
    private var lastAodProgressBucket: Int = -1
    private var notifiedCanFinish: Boolean = false

    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus: Boolean = false
    private var autoResumeOnFocusGain: Boolean = false

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        serviceScope.launch {
            handleAudioFocusChange(focusChange)
        }
    }

    override fun onCreate() {
        super.onCreate()
        app = application as StillnessApplication
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        ensureNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val presetId = intent.getLongExtra(EXTRA_PRESET_ID, 1L)
                val durationOverride = intent.getIntExtra(EXTRA_DURATION_SEC, -1)
                startSession(presetId, durationOverride)
            }
            ACTION_PAUSE -> {
                autoResumeOnFocusGain = false
                pauseSession(pausedByInterruption = false)
            }
            ACTION_RESUME -> resumeSession()
            ACTION_STOP_DISCARD -> stopEarly(logElapsed = false)
            ACTION_STOP_FINISH -> stopEarly(logElapsed = true)
            ACTION_FINISH_OVERTIME -> finishOvertime()
            ACTION_STRIKE_BELL -> strikeManualBell()
            ACTION_REFRESH_NOTIFICATION -> refreshActiveNotificationFromPrefs()
        }
        return START_NOT_STICKY
    }

    private fun startSession(presetId: Long, durationOverride: Int) {
        tickJob?.cancel()
        firedIntervals.clear()
        lastNotificationSec = -1L
        lastAodProgressBucket = -1
        notifiedCanFinish = false
        autoResumeOnFocusGain = false

        serviceScope.launch {
            val prefs = app.preferencesRepository.getPreferencesOnce()
            val presetFromDb = app.repository.getPresetById(presetId)
                ?: app.repository.getAllPresetsOnce().firstOrNull()
                ?: MeditationPreset(name = "Morning Sit", durationSec = 20 * 60)

            val effectiveDuration = if (durationOverride >= 0) durationOverride else presetFromDb.durationSec
            val preset = presetFromDb.copy(durationSec = effectiveDuration)

            activePreset = preset
            freeSitAccumulatedMillis = 0L
            freeSitSegmentStartRealtime = 0L
            overtimeAccumulatedMillis = 0L
            overtimeSegmentStartRealtime = 0L
            wasPausedInWarmup = false
            wasPausedInOvertime = false
            vibrationFallback = prefs.vibrationFallback
            autoDndEnabled = preset.effectiveAutoDnd(prefs.autoDndEnabled)
            overtimeEnabled = preset.effectiveOvertime(prefs.overtimeEnabled)
            pauseOnInterruption = prefs.pauseOnInterruption
            aodTimerEnabled = prefs.aodTimerEnabled
            app.audioEngine.setBellVolume(prefs.bellVolume)
            app.audioEngine.setAmbientVolume(prefs.ambientVolume)
            app.audioEngine.setAmbientDucked(false)

            if (autoDndEnabled) {
                app.dndManager.enableDndIfAllowed()
            }

            requestAudioFocusIfEnabled()
            acquireWakeLock()

            val milestones = TimerStateHolder.computeIntervalMilestones(
                durationSec = preset.durationSec,
                mode = preset.intervalModeEnum,
                intervalSec = preset.intervalSec,
            )

            sessionStartWallMillis = System.currentTimeMillis()

            val initialSpec = when {
                preset.warmupSec > 0 -> NotificationTimerSpec(
                    title = preset.name,
                    text = if (aodTimerEnabled) "Preparing to sit" else "Prepare · ${preset.warmupSec}s",
                    isPaused = false,
                    chronometerBaseWallMs = System.currentTimeMillis() + preset.warmupSec * 1000L,
                    chronometerCountDown = true,
                )
                preset.isFreeSit -> NotificationTimerSpec(
                    title = preset.name,
                    text = if (aodTimerEnabled) "Free sit · Mindfulness" else "Free sit · 00:00",
                    isPaused = false,
                    chronometerBaseWallMs = System.currentTimeMillis(),
                    chronometerCountDown = false,
                )
                else -> NotificationTimerSpec(
                    title = preset.name,
                    text = if (aodTimerEnabled) {
                        "${(preset.durationSec / 60).coerceAtLeast(1)}m meditation"
                    } else {
                        "${formatClock(preset.durationSec * 1000L)} remaining"
                    },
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
                        remainingMillis = preset.durationSec.coerceAtLeast(0) * 1000L,
                        warmupRemainingMillis = warmupMs,
                        elapsedMillis = 0L,
                        elapsedMeditationSec = 0,
                        intervalMilestonesSec = milestones,
                        sessionStartWallMillis = sessionStartWallMillis,
                    )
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
        if (preset.isFreeSit) {
            freeSitAccumulatedMillis = 0L
            freeSitSegmentStartRealtime = nowRealtime
        } else {
            phaseEndRealtime = nowRealtime + totalMs
        }
        firedIntervals.clear()
        notifiedCanFinish = false

        app.audioEngine.playBell(
            sound = preset.startBellEnum,
            strikes = preset.startBellStrikes,
            vibrate = vibrationFallback || preset.startBellEnum == BellSound.NONE,
            strikeIntervalSec = preset.bellStrikeIntervalSec,
            onStrike = { TimerStateHolder.recordBellPulse() },
        )
        if (preset.ambientSoundEnum != AmbientSound.SILENCE) {
            app.audioEngine.startAmbient(preset.ambientSoundEnum)
        }

        TimerStateHolder.update {
            TimerSnapshot(
                phase = TimerPhase.RUNNING,
                presetId = preset.id,
                presetName = preset.name,
                totalDurationSec = preset.durationSec,
                warmupTotalSec = preset.warmupSec,
                remainingMillis = totalMs,
                warmupRemainingMillis = 0L,
                elapsedMillis = 0L,
                overtimeMillis = 0L,
                elapsedMeditationSec = 0,
                pausedByInterruption = false,
                intervalMilestonesSec = milestones,
                sessionStartWallMillis = sessionStartWallMillis,
                bellPulseCount = it.bellPulseCount,
            )
        }
        lastNotificationSec = -1L
        lastAodProgressBucket = 0
        postActiveNotificationForCurrentState()
        StillnessTileService.requestRefresh(this)
        startTickLoop(inWarmup = false)
    }

    private fun startTickLoop(inWarmup: Boolean) {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            var currentlyWarmup = inWarmup
            while (isActive) {
                val preset = activePreset ?: break
                val now = SystemClock.elapsedRealtime()
                if (currentlyWarmup) {
                    val remaining = (phaseEndRealtime - now).coerceAtLeast(0L)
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

                    // Periodic fixed interval chimes still ring in Free Sit mode
                    if (preset.intervalModeEnum == IntervalMode.FIXED && preset.intervalSec > 0) {
                        val multiple = elapsedSec / preset.intervalSec
                        if (multiple > 0 && firedIntervals.add(multiple)) {
                            app.audioEngine.playBell(
                                sound = preset.intervalBellEnum,
                                strikes = 1,
                                vibrate = vibrationFallback && preset.intervalBellEnum == BellSound.NONE,
                                volume = 0.72f,
                                onStrike = { TimerStateHolder.recordBellPulse() },
                            )
                        }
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
                    }

                    if (!aodTimerEnabled) {
                        updateNotificationIfNeeded(
                            spec = NotificationTimerSpec(
                                title = preset.name,
                                text = "Free sit · ${formatElapsedClock(elapsedMs)}",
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

                    // Check interval milestones
                    val milestones = TimerStateHolder.state.value.intervalMilestonesSec
                    for (mark in milestones) {
                        if (elapsedSec >= mark && firedIntervals.add(mark)) {
                            app.audioEngine.playBell(
                                sound = preset.intervalBellEnum,
                                strikes = 1,
                                vibrate = vibrationFallback && preset.intervalBellEnum == BellSound.NONE,
                                volume = 0.72f,
                                onStrike = { TimerStateHolder.recordBellPulse() },
                            )
                        }
                    }

                    TimerStateHolder.update {
                        it.copy(
                            remainingMillis = remaining,
                            elapsedMillis = elapsedMs,
                            elapsedMeditationSec = elapsedSec,
                        )
                    }

                    val canFinish = elapsedSec >= 30
                    val crossedFinishThreshold = canFinish && !notifiedCanFinish
                    if (crossedFinishThreshold) {
                        notifiedCanFinish = true
                    }

                    if (aodTimerEnabled) {
                        // Gently sync progress bar every 30s without waking/flickering AOD every second;
                        // the native OS chronometer ticks every second smoothly on AOD & Lock Screen.
                        val bucket = elapsedSec / 30
                        if ((bucket != lastAodProgressBucket || crossedFinishThreshold) && remaining > 1000L) {
                            lastAodProgressBucket = bucket
                            updateNotification(
                                NotificationTimerSpec(
                                    title = preset.name,
                                    text = "${(preset.durationSec / 60).coerceAtLeast(1)}m meditation",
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
                                text = "${formatClock(remaining)} remaining",
                                isPaused = false,
                                canFinishAndLog = canFinish,
                                progressMax = preset.durationSec,
                                progressCurrent = elapsedSec,
                            ),
                            secKey = (remaining + 999L) / 1000L,
                        )
                    }

                    if (remaining <= 0L) {
                        if (overtimeEnabled) {
                            enterOvertime(preset)
                        } else {
                            completeSession(preset, preset.durationSec)
                        }
                        return@launch
                    }
                }
                delay(100L)
            }
        }
    }

    private fun enterOvertime(preset: MeditationPreset) {
        tickJob?.cancel()
        app.audioEngine.stopAmbient()
        app.audioEngine.playBell(
            sound = preset.endBellEnum,
            strikes = preset.endBellStrikes,
            vibrate = vibrationFallback || preset.endBellEnum == BellSound.NONE,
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
            )
        }
        postActiveNotificationForCurrentState()
        StillnessTileService.requestRefresh(this)
        startOvertimeTickLoop()
    }

    private fun startOvertimeTickLoop() {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            while (isActive) {
                val preset = activePreset ?: break
                val now = SystemClock.elapsedRealtime()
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

        tickJob?.cancel()
        app.audioEngine.stopAmbient()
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

        serviceScope.launch {
            val loggedId = app.repository.logSession(
                MeditationSession(
                    startTimestamp = sessionStartWallMillis.takeIf { it > 0L }
                        ?: System.currentTimeMillis(),
                    durationSeconds = totalLoggedSec,
                    presetName = preset.name,
                    notes = "",
                )
            )
            val allSessions = app.repository.getAllSessionsOnce()
            val updatedStats = StreakCalculator.compute(allSessions)
            StillnessWidgetUpdater.updateAllAsync(this@MeditationTimerService)

            TimerStateHolder.update {
                it.copy(
                    phase = TimerPhase.COMPLETED,
                    remainingMillis = 0L,
                    overtimeMillis = finalOvertimeMs,
                    elapsedMeditationSec = totalLoggedSec,
                    pausedByInterruption = false,
                    completedSessionId = loggedId,
                    completedDurationSec = totalLoggedSec,
                    completedStreak = updatedStats.currentStreak,
                )
            }
            StillnessTileService.requestRefresh(this@MeditationTimerService)
            stopForegroundCompat()
            stopSelf()
        }
    }

    private fun pauseSession(pausedByInterruption: Boolean = false) {
        val current = TimerStateHolder.state.value
        val preset = activePreset
        if (current.phase != TimerPhase.RUNNING &&
            current.phase != TimerPhase.WARMUP &&
            current.phase != TimerPhase.OVERTIME
        ) return

        tickJob?.cancel()
        app.audioEngine.stopAmbient()
        releaseWakeLock()
        if (!pausedByInterruption) {
            abandonAudioFocus()
        }
        // Note: Intentionally do NOT modify DndManager here so pausing on an incoming call
        // or manual pause never interferes with Auto DND or its saved restoration state.

        wasPausedInWarmup = current.phase == TimerPhase.WARMUP
        wasPausedInOvertime = current.phase == TimerPhase.OVERTIME
        val now = SystemClock.elapsedRealtime()
        when {
            wasPausedInWarmup -> pausedRemainingMillis = current.warmupRemainingMillis
            wasPausedInOvertime -> {
                overtimeAccumulatedMillis = (overtimeAccumulatedMillis + (now - overtimeSegmentStartRealtime))
                    .coerceAtLeast(0L)
            }
            preset?.isFreeSit == true -> {
                freeSitAccumulatedMillis = (freeSitAccumulatedMillis + (now - freeSitSegmentStartRealtime))
                    .coerceAtLeast(0L)
            }
            else -> pausedRemainingMillis = current.remainingMillis
        }

        TimerStateHolder.update {
            it.copy(
                phase = TimerPhase.PAUSED,
                pausedByInterruption = pausedByInterruption,
                elapsedMillis = if (preset?.isFreeSit == true && !wasPausedInWarmup) {
                    freeSitAccumulatedMillis
                } else {
                    it.elapsedMillis
                },
                overtimeMillis = if (wasPausedInOvertime) overtimeAccumulatedMillis else it.overtimeMillis,
            )
        }
        lastNotificationSec = -1L
        lastAodProgressBucket = -1
        postActiveNotificationForCurrentState()
        StillnessTileService.requestRefresh(this)
    }

    private fun resumeSession() {
        val current = TimerStateHolder.state.value
        val preset = activePreset ?: return
        if (current.phase != TimerPhase.PAUSED) return

        autoResumeOnFocusGain = false
        requestAudioFocusIfEnabled()
        acquireWakeLock()
        val now = SystemClock.elapsedRealtime()
        lastNotificationSec = -1L
        lastAodProgressBucket = -1

        when {
            wasPausedInWarmup -> {
                phaseEndRealtime = now + pausedRemainingMillis
                TimerStateHolder.update {
                    it.copy(phase = TimerPhase.WARMUP, pausedByInterruption = false)
                }
                postActiveNotificationForCurrentState()
                startTickLoop(inWarmup = true)
            }
            wasPausedInOvertime -> {
                overtimeSegmentStartRealtime = now
                TimerStateHolder.update {
                    it.copy(phase = TimerPhase.OVERTIME, pausedByInterruption = false)
                }
                postActiveNotificationForCurrentState()
                startOvertimeTickLoop()
            }
            else -> {
                if (preset.isFreeSit) {
                    freeSitSegmentStartRealtime = now
                } else {
                    phaseEndRealtime = now + pausedRemainingMillis
                }
                if (preset.ambientSoundEnum != AmbientSound.SILENCE) {
                    app.audioEngine.startAmbient(preset.ambientSoundEnum)
                }
                TimerStateHolder.update {
                    it.copy(phase = TimerPhase.RUNNING, pausedByInterruption = false)
                }
                postActiveNotificationForCurrentState()
                startTickLoop(inWarmup = false)
            }
        }
        StillnessTileService.requestRefresh(this)
    }

    private fun handleAudioFocusChange(focusChange: Int) {
        if (!pauseOnInterruption) return
        val currentPhase = TimerStateHolder.state.value.phase
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                // Incoming/active phone call or assistant that broke through DND (or DND off)
                if (currentPhase == TimerPhase.RUNNING || currentPhase == TimerPhase.WARMUP) {
                    autoResumeOnFocusGain = true
                    app.audioEngine.fadeOutBells()
                    pauseSession(pausedByInterruption = true)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                // Permanent audio takeover (e.g., user started a call/media elsewhere)
                hasAudioFocus = false
                if (currentPhase == TimerPhase.RUNNING || currentPhase == TimerPhase.WARMUP) {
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
        val sound = if (preset.intervalBellEnum != BellSound.NONE) {
            preset.intervalBellEnum
        } else {
            preset.startBellEnum
        }
        app.audioEngine.playBell(
            sound = sound,
            strikes = 1,
            vibrate = vibrationFallback || sound == BellSound.NONE,
            volume = 0.85f,
            onStrike = { TimerStateHolder.recordBellPulse() },
        )
    }

    private fun stopEarly(logElapsed: Boolean) {
        val current = TimerStateHolder.state.value
        if (current.phase == TimerPhase.OVERTIME || (current.phase == TimerPhase.PAUSED && wasPausedInOvertime)) {
            if (logElapsed) {
                finishOvertime()
                return
            }
        }

        tickJob?.cancel()
        app.audioEngine.stopAmbient()
        abandonAudioFocus()
        app.dndManager.restoreDndIfChanged()

        val preset = activePreset
        val isFreeSit = preset?.isFreeSit == true

        if (logElapsed && current.elapsedMeditationSec >= 30 && preset != null) {
            // In Free Sit, finishing is the intentional end of practice — play the ending bell
            if (isFreeSit) {
                app.audioEngine.playBell(
                    sound = preset.endBellEnum,
                    strikes = preset.endBellStrikes,
                    vibrate = vibrationFallback || preset.endBellEnum == BellSound.NONE,
                    strikeIntervalSec = preset.bellStrikeIntervalSec,
                    onStrike = { TimerStateHolder.recordBellPulse() },
                )
            } else {
                releaseWakeLock()
            }
            serviceScope.launch {
                val loggedId = app.repository.logSession(
                    MeditationSession(
                        startTimestamp = sessionStartWallMillis.takeIf { it > 0L }
                            ?: System.currentTimeMillis(),
                        durationSeconds = current.elapsedMeditationSec,
                        presetName = preset.name,
                        notes = "",
                    )
                )
                val allSessions = app.repository.getAllSessionsOnce()
                val updatedStats = StreakCalculator.compute(allSessions)
                StillnessWidgetUpdater.updateAllAsync(this@MeditationTimerService)
                TimerStateHolder.update {
                    it.copy(
                        phase = TimerPhase.COMPLETED,
                        pausedByInterruption = false,
                        completedSessionId = loggedId,
                        completedDurationSec = current.elapsedMeditationSec,
                        completedStreak = updatedStats.currentStreak,
                    )
                }
                StillnessTileService.requestRefresh(this@MeditationTimerService)
                if (isFreeSit) {
                    delay(computeEndBellRingOutDelayMs(preset))
                    releaseWakeLock()
                }
                stopForegroundCompat()
                stopSelf()
            }
        } else {
            releaseWakeLock()
            TimerStateHolder.dismissCompletion(preset)
            StillnessTileService.requestRefresh(this)
            stopForegroundCompat()
            stopSelf()
        }
    }

    private fun completeSession(preset: MeditationPreset, completedSec: Int) {
        tickJob?.cancel()
        app.audioEngine.stopAmbient()
        app.audioEngine.playBell(
            sound = preset.endBellEnum,
            strikes = preset.endBellStrikes,
            vibrate = vibrationFallback || preset.endBellEnum == BellSound.NONE,
            strikeIntervalSec = preset.bellStrikeIntervalSec,
            onStrike = { TimerStateHolder.recordBellPulse() },
        )
        abandonAudioFocus()
        app.dndManager.restoreDndIfChanged()

        serviceScope.launch {
            val loggedId = app.repository.logSession(
                MeditationSession(
                    startTimestamp = sessionStartWallMillis.takeIf { it > 0L }
                        ?: System.currentTimeMillis(),
                    durationSeconds = completedSec,
                    presetName = preset.name,
                    notes = "",
                )
            )
            val allSessions = app.repository.getAllSessionsOnce()
            val updatedStats = StreakCalculator.compute(allSessions)
            StillnessWidgetUpdater.updateAllAsync(this@MeditationTimerService)

            TimerStateHolder.update {
                it.copy(
                    phase = TimerPhase.COMPLETED,
                    remainingMillis = 0L,
                    overtimeMillis = 0L,
                    elapsedMeditationSec = completedSec,
                    pausedByInterruption = false,
                    completedSessionId = loggedId,
                    completedDurationSec = completedSec,
                    completedStreak = updatedStats.currentStreak,
                )
            }
            StillnessTileService.requestRefresh(this@MeditationTimerService)
            // Keep foreground service & partial wake lock alive until all spaced ending strikes finish ringing
            delay(computeEndBellRingOutDelayMs(preset))
            releaseWakeLock()
            stopForegroundCompat()
            stopSelf()
        }
    }

    private fun computeEndBellRingOutDelayMs(preset: MeditationPreset): Long {
        val strikes = preset.endBellStrikes.coerceIn(1, 3)
        val spacingMs = AcousticAudioEngine.computeStrikeSpacingMs(
            sound = preset.endBellEnum,
            strikeIntervalSec = preset.bellStrikeIntervalSec,
        )
        return ((strikes - 1) * spacingMs) + 7500L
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

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Stillness::TimerWakeLock").apply {
            setReferenceCounted(false)
            acquire(3 * 60 * 60 * 1000L) // max 3 hours safety cap
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun refreshActiveNotificationFromPrefs() {
        if (!TimerStateHolder.state.value.isActiveSession) return
        serviceScope.launch {
            val prefs = app.preferencesRepository.getPreferencesOnce()
            aodTimerEnabled = prefs.aodTimerEnabled
            lastNotificationSec = -1L
            lastAodProgressBucket = -1
            postActiveNotificationForCurrentState()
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
                    text = if (aodTimerEnabled) "Preparing to sit" else "Prepare · ${((remaining + 999L) / 1000L)}s",
                    isPaused = false,
                    chronometerBaseWallMs = nowWall + remaining,
                    chronometerCountDown = true,
                )
            }
            TimerPhase.RUNNING -> {
                if (preset.isFreeSit) {
                    val elapsedMs = (freeSitAccumulatedMillis + (nowRealtime - freeSitSegmentStartRealtime))
                        .coerceAtLeast(0L)
                    NotificationTimerSpec(
                        title = preset.name,
                        text = if (aodTimerEnabled) "Free sit · Mindfulness" else "Free sit · ${formatElapsedClock(elapsedMs)}",
                        isPaused = false,
                        canFinishAndLog = (elapsedMs / 1000L) >= 30L,
                        chronometerBaseWallMs = nowWall - elapsedMs,
                        chronometerCountDown = false,
                    )
                } else {
                    val remaining = (phaseEndRealtime - nowRealtime).coerceAtLeast(0L)
                    val totalMs = preset.durationSec * 1000L
                    val elapsedSec = (((totalMs - remaining).coerceIn(0L, totalMs)) / 1000L)
                        .toInt()
                        .coerceIn(0, preset.durationSec)
                    NotificationTimerSpec(
                        title = preset.name,
                        text = if (aodTimerEnabled) {
                            "${(preset.durationSec / 60).coerceAtLeast(1)}m meditation"
                        } else {
                            "${formatClock(remaining)} remaining"
                        },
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
                    text = if (aodTimerEnabled) "Overtime · Keep sitting" else "Overtime · +${formatElapsedClock(overtimeMs)}",
                    isPaused = false,
                    isOvertime = true,
                    canFinishAndLog = true,
                    chronometerBaseWallMs = nowWall - overtimeMs,
                    chronometerCountDown = false,
                )
            }
            TimerPhase.PAUSED -> {
                val pausedPrefix = if (current.pausedByInterruption) "Paused (Call/Audio)" else "Paused"
                val detail = when {
                    wasPausedInOvertime -> "$pausedPrefix · +${formatElapsedClock(overtimeAccumulatedMillis)}"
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
    }

    private data class NotificationTimerSpec(
        val title: String,
        val text: String,
        val isPaused: Boolean,
        val isOvertime: Boolean = false,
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

        val channelId = if (aodTimerEnabled) CHANNEL_ID_AOD else CHANNEL_ID
        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_qs_stillness)
            .setContentTitle(spec.title)
            .setContentText(spec.text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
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
            // Request promotion to Android 16 Live Updates (AOD & lock screen live chip)
            builder.setRequestPromotedOngoing(true)
            val baseWallMs = spec.chronometerBaseWallMs
            if (!spec.isPaused && baseWallMs != null) {
                builder
                    .setShowWhen(true)
                    .setWhen(baseWallMs)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(spec.chronometerCountDown)
            } else {
                builder
                    .setShowWhen(false)
                    .setUsesChronometer(false)
                spec.shortCriticalText?.let { builder.setShortCriticalText(it) }
            }
        } else {
            builder
                .setRequestPromotedOngoing(false)
                .setShowWhen(false)
                .setUsesChronometer(false)
        }

        if (spec.progressMax > 0 && !spec.isPaused && !spec.isOvertime) {
            builder.setProgress(spec.progressMax, spec.progressCurrent.coerceIn(0, spec.progressMax), false)
        }

        if (spec.isOvertime) {
            val finishIntent = PendingIntent.getService(
                this,
                3,
                Intent(this, MeditationTimerService::class.java).apply {
                    action = ACTION_FINISH_OVERTIME
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            builder.addAction(0, "Finish & Log", finishIntent)
        } else {
            val toggleActionIntent = PendingIntent.getService(
                this,
                1,
                Intent(this, MeditationTimerService::class.java).apply {
                    action = if (spec.isPaused) ACTION_RESUME else ACTION_PAUSE
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

            val stopIntent = PendingIntent.getService(
                this,
                2,
                Intent(this, MeditationTimerService::class.java).apply {
                    action = ACTION_STOP_FINISH
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

            builder
                .addAction(0, if (spec.isPaused) "Resume" else "Pause", toggleActionIntent)
                .addAction(0, if (spec.canFinishAndLog) "Finish & Log" else "Stop", stopIntent)
        }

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
        tickJob?.cancel()
        app.audioEngine.stopAmbient()
        abandonAudioFocus()
        app.dndManager.restoreDndIfChanged()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "stillness_timer_channel"
        const val CHANNEL_ID_AOD = "stillness_timer_aod_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.example.action.START_TIMER"
        const val ACTION_PAUSE = "com.example.action.PAUSE_TIMER"
        const val ACTION_RESUME = "com.example.action.RESUME_TIMER"
        const val ACTION_STOP_DISCARD = "com.example.action.STOP_DISCARD"
        const val ACTION_STOP_FINISH = "com.example.action.STOP_FINISH"
        const val ACTION_FINISH_OVERTIME = "com.example.action.FINISH_OVERTIME"
        const val ACTION_STRIKE_BELL = "com.example.action.STRIKE_BELL"
        const val ACTION_REFRESH_NOTIFICATION = "com.example.action.REFRESH_NOTIFICATION"

        const val EXTRA_PRESET_ID = "extra_preset_id"
        const val EXTRA_DURATION_SEC = "extra_duration_sec"

        fun start(context: Context, presetId: Long, durationOverrideSec: Int = -1) {
            val intent = Intent(context, MeditationTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PRESET_ID, presetId)
                putExtra(EXTRA_DURATION_SEC, durationOverrideSec)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pause(context: Context) {
            context.startService(
                Intent(context, MeditationTimerService::class.java).apply { action = ACTION_PAUSE }
            )
        }

        fun resume(context: Context) {
            context.startService(
                Intent(context, MeditationTimerService::class.java).apply { action = ACTION_RESUME }
            )
        }

        fun stop(context: Context, logElapsed: Boolean) {
            context.startService(
                Intent(context, MeditationTimerService::class.java).apply {
                    action = if (logElapsed) ACTION_STOP_FINISH else ACTION_STOP_DISCARD
                }
            )
        }

        fun finishOvertime(context: Context) {
            context.startService(
                Intent(context, MeditationTimerService::class.java).apply {
                    action = ACTION_FINISH_OVERTIME
                }
            )
        }

        fun strikeBell(context: Context) {
            context.startService(
                Intent(context, MeditationTimerService::class.java).apply { action = ACTION_STRIKE_BELL }
            )
        }

        fun refreshNotification(context: Context) {
            context.startService(
                Intent(context, MeditationTimerService::class.java).apply {
                    action = ACTION_REFRESH_NOTIFICATION
                }
            )
        }
    }
}
