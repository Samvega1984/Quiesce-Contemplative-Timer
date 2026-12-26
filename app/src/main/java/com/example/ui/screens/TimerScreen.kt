package com.example.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import com.example.ui.theme.AppIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.audio.AudioRoutingHelper
import com.example.data.local.MeditationPreset
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.BreathCadence
import com.example.data.model.ConsistencyDisplayMode
import com.example.data.model.IntervalMode
import com.example.data.quotes.ResolvedQuote
import com.example.data.quotes.SanctuaryQuote
import com.example.service.TimerPhase
import com.example.ui.StillnessAccessibility
import com.example.ui.StillnessUiState
import com.example.ui.components.ReorderableProfileDropdownList
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.LocalHighVisibilityMode
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerScreen(
    uiState: StillnessUiState,
    onNavigateHistory: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateSettingsToStages: () -> Unit = onNavigateSettings,
    onNavigateRetreat: () -> Unit = {},
    onNavigateQuoteSanctuary: () -> Unit = {},
    onNavigateGrounding: () -> Unit = {},
    onSelectPreset: (Long) -> Unit,
    onReorderPresets: (List<Long>) -> Unit,
    onUpdateDuration: (Int) -> Unit,
    onUpdateBreathCycles: (Int) -> Unit = {},
    onStartTimer: () -> Unit,
    onPauseTimer: () -> Unit,
    onResumeTimer: () -> Unit,
    onStopEarly: (Boolean) -> Unit,
    onFinishOvertime: () -> Unit,
    onSwitchToGrounding: () -> Unit = {},
    onDismissCompletion: (String, List<String>, String) -> Unit,
    onSitAgain: (String, List<String>, String) -> Unit,
    onTogglePresetAutoDnd: () -> Unit,
    onEnablePresetAutoDnd: () -> Unit,
    onTogglePresetKeepScreenAwake: () -> Unit,
    onSetHighVisibilityMode: (Boolean) -> Unit,
    onSetSilentMode: (Boolean) -> Unit,
    onUpdatePreset: (MeditationPreset) -> Unit = {},
    onPreviewBell: (BellSound) -> Unit = {},
    onStopBellPreview: () -> Unit = {},
    onPreviewAmbient: (AmbientSound) -> Unit = {},
    onStopPreviewAmbient: () -> Unit = {},
    onTogglePresetOvertime: () -> Unit,
    onTogglePresetBreathPacer: () -> Unit = {},
    onRefreshDndPermission: () -> Unit,
    onNextQuote: () -> Unit,
    onToggleFavoriteQuote: (SanctuaryQuote) -> Unit = {},
    onTogglePinQuote: (SanctuaryQuote) -> Unit = {},
    onAddCustomTag: (String) -> Unit = {},
    onClearStatusMessage: () -> Unit = {},
    onModalOpenChanged: (Boolean) -> Unit = {},
) {
    val timer = uiState.timer
    val isActive = timer.isActiveSession
    val isRunning = timer.phase == TimerPhase.RUNNING ||
        timer.phase == TimerPhase.WARMUP ||
        timer.phase == TimerPhase.OVERTIME ||
        timer.phase == TimerPhase.COOLOFF
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val highVis = LocalHighVisibilityMode.current
    val fontScale = LocalDensity.current.fontScale
    val useLargeLabels = highVis || fontScale >= 1.35f

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val bellVolumeStream = if (uiState.preferences.useAlarmAudioStream) {
        AudioManager.STREAM_ALARM
    } else {
        AudioManager.STREAM_MUSIC
    }
    var reduceMotion by remember { mutableStateOf(StillnessAccessibility.isReduceMotionEnabled(context)) }
    var isDeviceMediaMuted by remember(bellVolumeStream) {
        mutableStateOf((audioManager?.getStreamVolume(bellVolumeStream) ?: 1) == 0)
    }
    var areHeadphonesConnected by remember {
        mutableStateOf(audioManager?.let { AudioRoutingHelper.isHeadphonesConnected(it) } ?: false)
    }

    DisposableEffect(lifecycleOwner, audioManager, bellVolumeStream) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshDndPermission()
                reduceMotion = StillnessAccessibility.isReduceMotionEnabled(context)
                isDeviceMediaMuted = (audioManager?.getStreamVolume(bellVolumeStream) ?: 1) == 0
                areHeadphonesConnected = audioManager?.let { AudioRoutingHelper.isHeadphonesConnected(it) } ?: false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(audioManager, uiState.preferences.headphonesOnlyAudio) {
        val am = audioManager
        if (am == null || !uiState.preferences.headphonesOnlyAudio) {
            onDispose { }
        } else {
            areHeadphonesConnected = AudioRoutingHelper.isHeadphonesConnected(am)
            val deviceCallback = object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                    areHeadphonesConnected = AudioRoutingHelper.isHeadphonesConnected(am)
                }

                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                    areHeadphonesConnected = AudioRoutingHelper.isHeadphonesConnected(am)
                }
            }
            val registered = runCatching {
                am.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
                true
            }.getOrDefault(false)
            onDispose {
                if (registered) {
                    runCatching { am.unregisterAudioDeviceCallback(deviceCallback) }
                }
            }
        }
    }

    DisposableEffect(context, audioManager, bellVolumeStream) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                isDeviceMediaMuted = (audioManager?.getStreamVolume(bellVolumeStream) ?: 1) == 0
            }
        }
        val registered = runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            true
        }.getOrDefault(false)
        onDispose {
            if (registered) {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }
    }

    val dailyGoalMet = uiState.dailyGoalMet

    var showDurationSheet by remember { mutableStateOf(false) }
    var showQuickOptionsSheet by remember { mutableStateOf(false) }
    var showQuoteActionSheet by remember { mutableStateOf(false) }
    var showDndRationaleDialog by remember { mutableStateOf(false) }
    var showEarlyStopDialog by remember { mutableStateOf(false) }
    var pendingEnableDndAfterSettings by remember { mutableStateOf(false) }
    var showPresetMenu by remember { mutableStateOf(false) }
    var hideClockDigits by remember { mutableStateOf(false) }
    var isControlsLocked by remember { mutableStateOf(false) }
    var isFaceDownBlackout by remember { mutableStateOf(false) }
    val resolvedQuote = uiState.resolvedQuote
    val activeRetreat = uiState.activeRetreatPlan

    // Face-Down Blackout: gently turns screen pure black while resting face-down during active sits
    val monitorFaceDown = uiState.preferences.faceDownBlackout && isRunning
    DisposableEffect(context, monitorFaceDown) {
        if (!monitorFaceDown) {
            isFaceDownBlackout = false
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val proxSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
            var latestProximityNear: Boolean? = null
            var latestAccelZ = 9.8f

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    val ev = event ?: return
                    when (ev.sensor.type) {
                        Sensor.TYPE_PROXIMITY -> {
                            val dist = ev.values.firstOrNull() ?: return
                            val maxRange = ev.sensor.maximumRange
                            latestProximityNear = dist < maxRange.coerceAtMost(5f)
                            isFaceDownBlackout = updateFaceDownState(
                                currentlyFaceDown = isFaceDownBlackout,
                                accelZ = latestAccelZ,
                                proximityNear = latestProximityNear,
                            )
                        }
                        Sensor.TYPE_ACCELEROMETER -> {
                            if (ev.values.size >= 3) {
                                latestAccelZ = ev.values[2]
                                isFaceDownBlackout = updateFaceDownState(
                                    currentlyFaceDown = isFaceDownBlackout,
                                    accelZ = latestAccelZ,
                                    proximityNear = latestProximityNear,
                                )
                            }
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            if (sensorManager != null && accelSensor != null) {
                sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_NORMAL)
                if (proxSensor != null) {
                    sensorManager.registerListener(listener, proxSensor, SensorManager.SENSOR_DELAY_NORMAL)
                }
            }
            onDispose {
                if (sensorManager != null) {
                    runCatching { sensorManager.unregisterListener(listener) }
                }
                isFaceDownBlackout = false
            }
        }
    }

    LaunchedEffect(uiState.hasDndPermission, pendingEnableDndAfterSettings) {
        if (pendingEnableDndAfterSettings && uiState.hasDndPermission) {
            pendingEnableDndAfterSettings = false
            onEnablePresetAutoDnd()
        }
    }

    val presetHasAudibleBell = remember(uiState.activePreset) {
        val p = uiState.activePreset
        p.startBellEnum != BellSound.NONE ||
            p.endBellEnum != BellSound.NONE ||
            (p.intervalModeEnum != IntervalMode.OFF && p.intervalBellEnum != BellSound.NONE) ||
            p.stages.drop(1).any { stage ->
                stage.transitionBellOverride != null && stage.transitionBellOverride != BellSound.NONE
            }
    }
    val isAppBellMuted = uiState.preferences.bellVolume <= 0.01f
    val mutedByHeadphonesSafety = uiState.preferences.headphonesOnlyAudio && !areHeadphonesConnected
    val showMutedHeadsUp = !isActive &&
        !uiState.preferences.silentMode &&
        !mutedByHeadphonesSafety &&
        presetHasAudibleBell &&
        (isDeviceMediaMuted || isAppBellMuted)
    val showHeadphonesSafetyWarning = !isActive &&
        !uiState.preferences.silentMode &&
        mutedByHeadphonesSafety &&
        presetHasAudibleBell
    val showEndingBellOffWarning = !isActive &&
        !uiState.preferences.silentMode &&
        !mutedByHeadphonesSafety &&
        !showMutedHeadsUp &&
        !uiState.activePreset.isFreeSit &&
        !uiState.activePreset.hasOpenEndedFinalStage &&
        uiState.activePreset.endBellEnum == BellSound.NONE

    // Visual Bell Cue pulse (helpful for deaf/hard-of-hearing users or silent sits)
    var lastSeenBellPulse by remember { mutableIntStateOf(timer.bellPulseCount) }
    val visualBellPulseAlpha = remember { Animatable(0f) }
    val allowVisualBellPulse = isActive || timer.phase == TimerPhase.COMPLETED

    LaunchedEffect(timer.bellPulseCount, uiState.preferences.visualBellCue, allowVisualBellPulse, reduceMotion) {
        if (uiState.preferences.visualBellCue && allowVisualBellPulse && timer.bellPulseCount > lastSeenBellPulse) {
            if (reduceMotion) {
                visualBellPulseAlpha.snapTo(0.65f)
                delay(1100L)
                visualBellPulseAlpha.snapTo(0f)
            } else {
                visualBellPulseAlpha.snapTo(0f)
                visualBellPulseAlpha.animateTo(0.8f, animationSpec = tween(220))
                visualBellPulseAlpha.animateTo(0f, animationSpec = tween(1100))
            }
        }
        lastSeenBellPulse = timer.bellPulseCount
    }

    val hasModalOpen = showQuickOptionsSheet ||
        showDurationSheet ||
        showQuoteActionSheet ||
        showDndRationaleDialog ||
        showEarlyStopDialog ||
        isControlsLocked ||
        isFaceDownBlackout
    LaunchedEffect(hasModalOpen) {
        onModalOpenChanged(hasModalOpen)
    }
    DisposableEffect(Unit) {
        onDispose { onModalOpenChanged(false) }
    }

    // Prevent accidental back-edge swipes from leaving the screen while touch-locked or face-down
    BackHandler(enabled = isControlsLocked || isFaceDownBlackout) {
        // Intentionally absorbed while locked or face-down
    }

    LaunchedEffect(isActive, uiState.preferences.walkingTouchLock) {
        if (!isActive) {
            hideClockDigits = false
            isControlsLocked = false
            showEarlyStopDialog = false
        } else {
            showQuickOptionsSheet = false
            showQuoteActionSheet = false
            pendingEnableDndAfterSettings = false
            isControlsLocked = uiState.preferences.walkingTouchLock
        }
    }

    val effectiveKeepAwake = if (isActive) {
        timer.keepScreenAwakeOverride ?: uiState.preferences.keepScreenAwake
    } else {
        uiState.activePreset.effectiveKeepScreenAwake(uiState.preferences.keepScreenAwake)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = msg,
            duration = SnackbarDuration.Short,
        )
        onClearStatusMessage()
    }

    // Quiet Post-Sit Close: brief non-intrusive confirmation after returning to the calm idle canvas
    var lastQuietCompletionId by remember { mutableLongStateOf(timer.quietCompletionEventId) }
    LaunchedEffect(timer.quietCompletionEventId) {
        if (timer.quietCompletionEventId > lastQuietCompletionId) {
            lastQuietCompletionId = timer.quietCompletionEventId
            val summary = timer.quietCompletionSummary?.takeIf { it.isNotBlank() } ?: "Session logged quietly"
            snackbarHostState.showSnackbar(
                message = summary,
                duration = SnackbarDuration.Short,
            )
        }
    }

    // Discrete polite TalkBack announcements for session phase transitions only (never ticking seconds)
    var phaseAnnouncement by remember { mutableStateOf("") }
    var previousPhase by remember { mutableStateOf(timer.phase) }
    var previousQuietAnnounceId by remember { mutableLongStateOf(timer.quietCompletionEventId) }
    LaunchedEffect(timer.phase, timer.quietCompletionEventId) {
        if (timer.quietCompletionEventId > previousQuietAnnounceId) {
            previousQuietAnnounceId = timer.quietCompletionEventId
            phaseAnnouncement = timer.quietCompletionSummary?.takeIf { it.isNotBlank() } ?: "Session logged quietly"
            previousPhase = timer.phase
            return@LaunchedEffect
        }
        if (timer.phase != previousPhase) {
            phaseAnnouncement = when (timer.phase) {
                TimerPhase.WARMUP -> "Preparing to practice"
                TimerPhase.RUNNING -> if (previousPhase == TimerPhase.PAUSED) "Session resumed" else "Meditation started"
                TimerPhase.PAUSED -> "Session paused"
                TimerPhase.OVERTIME -> "Ending bell. Continuing in overtime."
                TimerPhase.COOLOFF -> "Gentle re-entry started"
                TimerPhase.COMPLETED -> "Session complete"
                TimerPhase.IDLE -> ""
            }
            previousPhase = timer.phase
        }
    }

    val isClockHiddenActive = hideClockDigits &&
        (timer.phase == TimerPhase.RUNNING || timer.phase == TimerPhase.OVERTIME)
    val isNocturnalDimActive = isRunning && effectiveKeepAwake && !highVis

    val chromeAlpha by animateFloatAsState(
        targetValue = when {
            !isRunning -> 1f
            highVis -> 0.90f
            isClockHiddenActive -> 0f
            else -> 0.16f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 600),
        label = "chrome_alpha",
    )
    val profilePillAlpha by animateFloatAsState(
        targetValue = when {
            !isActive -> 1f
            highVis -> 0.92f
            isClockHiddenActive -> 0.14f
            isNocturnalDimActive -> 0.22f
            isRunning -> 0.38f
            else -> 0.68f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 600),
        label = "profile_pill_alpha",
    )
    val overtimeControlsAlpha by animateFloatAsState(
        targetValue = when {
            highVis -> 1f
            isClockHiddenActive -> 0.42f
            isNocturnalDimActive -> 0.72f
            else -> 1f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 500),
        label = "overtime_controls_alpha",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (phaseAnnouncement.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(1.dp)
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = phaseAnnouncement
                    }
                    .testTag("timer_phase_live_announcement"),
            )
        }

        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .align(Alignment.Center)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .semantics { isTraversalGroup = true },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: History icon | Subtle streak & total minutes | Settings icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(chromeAlpha)
                    .semantics { traversalIndex = 0f },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onNavigateHistory,
                    enabled = !isActive && !isControlsLocked,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("nav_history_button"),
                ) {
                    Icon(
                        imageVector = AppIcons.BarChart,
                        contentDescription = stringResource(R.string.cd_history),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Subtle consistency & total minutes display (honors Presence & Grace default, Classic Streak, or Hide All Stats)
                val consistencyMode = uiState.preferences.consistencyDisplayMode
                if (consistencyMode != ConsistencyDisplayMode.HIDE_ALL_STATS) {
                    val statsSummaryCd = buildString {
                        when (consistencyMode) {
                            ConsistencyDisplayMode.PRESENCE_AND_GRACE -> {
                                append("Practiced ${uiState.stats.daysLast30} of the last 30 days. ")
                            }
                            ConsistencyDisplayMode.CLASSIC_STREAK -> {
                                append("${uiState.stats.currentStreak} day meditation streak. ")
                            }
                            ConsistencyDisplayMode.HIDE_ALL_STATS -> Unit
                        }
                        if (dailyGoalMet) append("Daily goal met. ")
                        append("${formatTotalMinutesCompact(uiState.stats.totalMinutes)} total meditation.")
                    }
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .then(
                                if (dailyGoalMet) {
                                    Modifier.border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.65f else 0.35f),
                                        shape = RoundedCornerShape(20.dp),
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(
                                enabled = !isActive,
                                role = Role.Button,
                                onClickLabel = "Open history and statistics",
                                onClick = onNavigateHistory,
                            )
                            .semantics(mergeDescendants = true) {
                                contentDescription = statsSummaryCd
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("top_stats_summary"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (consistencyMode == ConsistencyDisplayMode.PRESENCE_AND_GRACE) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (dailyGoalMet) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .testTag("top_daily_goal_met_icon"),
                                    )
                                }
                                Text(
                                    text = "${uiState.stats.daysLast30}/30d",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = if (uiState.stats.currentStreak > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "${uiState.stats.currentStreak}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (dailyGoalMet) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .testTag("top_daily_goal_met_icon"),
                                    )
                                }
                            }
                        }

                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )

                        Text(
                            text = formatTotalMinutesCompact(uiState.stats.totalMinutes),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(48.dp))
                }

                IconButton(
                    onClick = onNavigateSettings,
                    enabled = !isActive && !isControlsLocked,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("nav_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quiet pill ONLY while a Retreat Day is actively in progress and timer is idle
            AnimatedVisibility(
                visible = !isActive && activeRetreat != null,
                enter = fadeIn(tween(if (reduceMotion) 0 else 280)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 200)),
                modifier = Modifier.semantics { traversalIndex = 1f },
            ) {
                if (activeRetreat != null) {
                    Surface(
                        onClick = onNavigateRetreat,
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("active_retreat_home_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Spa,
                                contentDescription = stringResource(R.string.cd_retreat_planner),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Retreat · ${activeRetreat.name} (${activeRetreat.completedCount}/${activeRetreat.blocks.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Preset selector pill
            Box(
                modifier = Modifier
                    .alpha(profilePillAlpha)
                    .semantics { traversalIndex = 1.1f },
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (highVis) 1.5.dp else 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = if (highVis) 0.95f else 0.78f),
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(
                            enabled = !isActive,
                            role = Role.Button,
                            onClickLabel = "Switch meditation profile",
                        ) { showPresetMenu = true }
                        .semantics(mergeDescendants = true) {}
                        .testTag("preset_selector_pill"),
                ) {
                    val livePillName = if (isActive) timer.presetName else uiState.activePreset.name
                    val livePillAmbient = if (isActive) {
                        AmbientSound.fromId(timer.activeAmbientSoundId ?: AmbientSound.SILENCE.id)
                    } else {
                        uiState.activePreset.ambientSoundEnum
                    }
                    val livePillHasIntervals = if (isActive) {
                        !timer.isRetreatBreak && timer.intervalMilestonesSec.isNotEmpty()
                    } else {
                        uiState.activePreset.intervalModeEnum != IntervalMode.OFF
                    }
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = livePillName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (livePillAmbient != AmbientSound.SILENCE && !uiState.preferences.silentMode) {
                            Icon(
                                imageVector = AppIcons.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        if (livePillHasIntervals) {
                            Icon(
                                imageVector = AppIcons.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        if (!isActive) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = showPresetMenu,
                    onDismissRequest = { showPresetMenu = false },
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    ReorderableProfileDropdownList(
                        presets = uiState.presets,
                        activePresetId = uiState.activePreset.id,
                        onSelectPreset = { id ->
                            showPresetMenu = false
                            onSelectPreset(id)
                        },
                        onReorderPresets = onReorderPresets,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Edit profiles...",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            showPresetMenu = false
                            onNavigateSettings()
                        },
                        modifier = Modifier.testTag("preset_menu_edit_profiles"),
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (activeRetreat != null) "Resume Retreat Rhythm" else "Retreat Rhythm",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = AppIcons.Spa,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            showPresetMenu = false
                            onNavigateRetreat()
                        },
                        modifier = Modifier.testTag("preset_menu_retreat_rhythm"),
                    )
                }
            }

            // Quiet glanceable trigger for environmental Sit Options (visible only while idle)
            AnimatedVisibility(
                visible = !isActive,
                enter = fadeIn(tween(if (reduceMotion) 0 else 280)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 200)),
                modifier = Modifier.semantics { traversalIndex = 1.2f },
            ) {
                QuickOptionsStatusPill(
                    activePreset = uiState.activePreset,
                    preferences = uiState.preferences,
                    hasDndPermission = uiState.hasDndPermission,
                    isFreeSit = uiState.activePreset.isFreeSit,
                    onClick = { showQuickOptionsSheet = true },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            // Whisper-quiet heads-up only if bells are enabled on this preset but media/bell volume is 0
            AnimatedVisibility(
                visible = showMutedHeadsUp,
                enter = fadeIn(tween(if (reduceMotion) 0 else 260)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 180)),
                modifier = Modifier.semantics { traversalIndex = 1.3f },
            ) {
                val warningLabel = stringResource(
                    when {
                        isDeviceMediaMuted && uiState.preferences.useAlarmAudioStream ->
                            R.string.muted_alarm_warning
                        isDeviceMediaMuted -> R.string.muted_media_warning
                        else -> R.string.muted_bell_warning
                    }
                )
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isDeviceMediaMuted && audioManager != null) {
                            val maxVol = audioManager.getStreamMaxVolume(bellVolumeStream)
                            val targetVol = (maxVol * 0.5f).toInt().coerceAtLeast(1)
                            runCatching {
                                audioManager.setStreamVolume(
                                    bellVolumeStream,
                                    targetVol,
                                    AudioManager.FLAG_SHOW_UI,
                                )
                            }
                            isDeviceMediaMuted =
                                (audioManager.getStreamVolume(bellVolumeStream)) == 0
                        } else {
                            onNavigateSettings()
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.16f else 0.10f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.72f else 0.45f),
                    ),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("muted_volume_warning"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.VolumeOff,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = warningLabel,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Quiet Level-1 safety cue when Headphones-Only is enabled without connected headphones
            AnimatedVisibility(
                visible = showHeadphonesSafetyWarning,
                enter = fadeIn(tween(if (reduceMotion) 0 else 260)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 180)),
                modifier = Modifier.semantics { traversalIndex = 1.4f },
            ) {
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNavigateSettings()
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.16f else 0.10f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.72f else 0.45f),
                    ),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("headphones_only_warning"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Headphones,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(R.string.headphones_only_disconnected_warning),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Quiet Level-1 safety cue when a timed preset has Ending Bell set to None
            AnimatedVisibility(
                visible = showEndingBellOffWarning,
                enter = fadeIn(tween(if (reduceMotion) 0 else 260)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 180)),
                modifier = Modifier.semantics { traversalIndex = 1.5f },
            ) {
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showQuickOptionsSheet = true
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.16f else 0.10f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.72f else 0.45f),
                    ),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("ending_bell_off_warning"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.NotificationsOff,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(R.string.ending_bell_off_warning),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Center countdown / Open Session dial
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .semantics { traversalIndex = 2f },
                contentAlignment = Alignment.Center,
            ) {
                val ringDiameter = min(maxWidth * 0.80f, maxHeight * 0.82f).coerceIn(200.dp, 316.dp)
                val effectiveBreathEnabled = !timer.isRetreatBreak && (
                    timer.targetBreathCycles > 0 ||
                        uiState.activePreset.hasBreathCycleTarget ||
                        BreathCadence.resolveEffectiveEnabled(
                            globalEnabled = uiState.preferences.breathPacerEnabled,
                            profileOverride = uiState.activePreset.breathPacerEnabled,
                            stageOverride = timer.stageBreathPacerOverride,
                        )
                    )
                TimerDialDisplay(
                    ringDiameter = ringDiameter,
                    timer = timer,
                    activePreset = uiState.activePreset,
                    hideClockDigits = isClockHiddenActive,
                    reduceMotion = reduceMotion,
                    visualBellPulseAlpha = visualBellPulseAlpha.value,
                    breathPacerEnabled = effectiveBreathEnabled,
                    breathCadence = uiState.preferences.breathCadence,
                    doubleTapPauseEnabled = uiState.preferences.volumeKeyControls && !isControlsLocked,
                    silentMode = uiState.preferences.silentMode,
                    isNocturnalDim = isNocturnalDimActive,
                    onTapClock = {
                        if (isControlsLocked) return@TimerDialDisplay
                        when (timer.phase) {
                            TimerPhase.IDLE -> {
                                if (uiState.activePreset.hasStages) {
                                    onNavigateSettingsToStages()
                                } else {
                                    showDurationSheet = true
                                }
                            }
                            TimerPhase.RUNNING, TimerPhase.OVERTIME -> hideClockDigits = !hideClockDigits
                            else -> Unit
                        }
                    },
                    onDoubleTapTogglePause = {
                        if (isControlsLocked) return@TimerDialDisplay
                        if (timer.phase == TimerPhase.PAUSED) {
                            StillnessAccessibility.hapticResume(context)
                            onResumeTimer()
                        } else if (timer.isActiveSession) {
                            StillnessAccessibility.hapticPause(context)
                            onPauseTimer()
                        }
                    },
                )
            }

            // Quiet contemplative quote from user's chosen pool or pinned quote (tap to cycle, long-press for Sanctuary)
            AnimatedVisibility(
                visible = !isActive && resolvedQuote != null,
                enter = fadeIn(tween(if (reduceMotion) 0 else 450)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 300)),
                modifier = Modifier.semantics { traversalIndex = 3f },
            ) {
                if (resolvedQuote != null) {
                    HomeContemplativeQuote(
                        resolvedQuote = resolvedQuote,
                        reduceMotion = reduceMotion,
                        onTap = {
                            if (resolvedQuote.isPinned) {
                                showQuoteActionSheet = true
                            } else {
                                onNextQuote()
                            }
                        },
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showQuoteActionSheet = true
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Primary action controls (flexible minHeight so 200% font scale & High-Visibility labels never clip)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 104.dp)
                    .semantics { traversalIndex = 4f },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = isActive,
                    label = "action_controls",
                ) { active ->
                    if (!active) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (useLargeLabels) {
                                Button(
                                    onClick = {
                                        onStopBellPreview()
                                        onStopPreviewAmbient()
                                        StillnessAccessibility.hapticStart(context)
                                        onStartTimer()
                                    },
                                    shape = RoundedCornerShape(36.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 216.dp, minHeight = 68.dp)
                                        .testTag("play_session_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(32.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Start",
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                }
                            } else {
                                Surface(
                                    onClick = {
                                        onStopBellPreview()
                                        onStopPreviewAmbient()
                                        StillnessAccessibility.hapticStart(context)
                                        onStartTimer()
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .size(76.dp)
                                        .testTag("play_session_button"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = stringResource(R.string.cd_play_session),
                                            modifier = Modifier.size(36.dp),
                                        )
                                    }
                                }
                            }
                        }
                    } else if (isControlsLocked) {
                        TouchLockUnlockPill(
                            isDimmedAlwaysOn = effectiveKeepAwake,
                            isClockHidden = isClockHiddenActive,
                            reduceMotion = reduceMotion,
                            onUnlocked = {
                                StillnessAccessibility.hapticResume(context)
                                isControlsLocked = false
                            },
                        )
                    } else if (
                        timer.phase == TimerPhase.OVERTIME ||
                        timer.phase == TimerPhase.COOLOFF ||
                        (timer.phase == TimerPhase.PAUSED &&
                            (timer.pausedFromPhase == TimerPhase.OVERTIME ||
                                timer.pausedFromPhase == TimerPhase.COOLOFF))
                    ) {
                        val isCooloffPhase = timer.phase == TimerPhase.COOLOFF ||
                            (timer.phase == TimerPhase.PAUSED && timer.pausedFromPhase == TimerPhase.COOLOFF)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.alpha(overtimeControlsAlpha),
                        ) {
                            Button(
                                onClick = {
                                    StillnessAccessibility.hapticFinish(context)
                                    onFinishOvertime()
                                },
                                shape = RoundedCornerShape(32.dp),
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 204.dp, minHeight = 60.dp)
                                    .testTag("finish_overtime_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isCooloffPhase) {
                                        "Finish Now"
                                    } else {
                                        "Finish & Log"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            if (timer.phase == TimerPhase.PAUSED) {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = {
                                        StillnessAccessibility.hapticResume(context)
                                        onResumeTimer()
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 160.dp, minHeight = 48.dp)
                                        .testTag("resume_post_sit_button"),
                                ) {
                                    Text(
                                        text = if (isCooloffPhase) "Resume Re-entry" else "Resume Overtime",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (isCooloffPhase) {
                                    "Gentle re-entry · logs ${formatSessionDurationReadable(timer.elapsedMeditationSec)}"
                                } else {
                                    "Logs full ${formatSessionDurationReadable(timer.elapsedMeditationSec)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            if (uiState.preferences.walkingTouchLock) {
                                TextButton(
                                    onClick = { isControlsLocked = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("touch_lock_relock_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = stringResource(R.string.cd_lock_controls),
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Lock controls", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ActiveSessionControls(
                                isPaused = timer.phase == TimerPhase.PAUSED,
                                isFreeSit = timer.isFreeSit || timer.inOpenEndedFinalStage,
                                isDimmedAlwaysOn = effectiveKeepAwake,
                                isClockHidden = isClockHiddenActive,
                                reduceMotion = reduceMotion,
                                onTogglePause = {
                                    if (timer.phase == TimerPhase.PAUSED) {
                                        StillnessAccessibility.hapticResume(context)
                                        onResumeTimer()
                                    } else {
                                        StillnessAccessibility.hapticPause(context)
                                        onPauseTimer()
                                    }
                                },
                                onStopSession = {
                                    showEarlyStopDialog = true
                                },
                            )
                            if (timer.phase == TimerPhase.PAUSED && !timer.isRetreatBreak) {
                                Spacer(modifier = Modifier.height(4.dp))
                                TextButton(
                                    onClick = onSwitchToGrounding,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("switch_to_grounding_button"),
                                ) {
                                    Text(
                                        text = "Switch to Grounding",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                            if (uiState.preferences.walkingTouchLock) {
                                Spacer(modifier = Modifier.height(4.dp))
                                TextButton(
                                    onClick = { isControlsLocked = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("touch_lock_relock_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = stringResource(R.string.cd_lock_controls),
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Lock controls", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Completion calm overlay
        AnimatedVisibility(
            visible = timer.phase == TimerPhase.COMPLETED,
            enter = fadeIn(tween(if (reduceMotion) 0 else 450)),
            exit = fadeOut(tween(if (reduceMotion) 0 else 300)),
        ) {
            CompletionOverlay(
                sessionId = timer.completedSessionId,
                durationSec = timer.completedDurationSec,
                streakCount = timer.completedStreak,
                hideStreak = uiState.preferences.hideStreak,
                consistencyDisplayMode = uiState.preferences.consistencyDisplayMode,
                daysLast30 = timer.completedDaysLast30.takeIf { it > 0 } ?: uiState.stats.daysLast30,
                daysLast7 = timer.completedDaysLast7.takeIf { it > 0 } ?: uiState.stats.daysLast7,
                weeklyTargetDays = timer.completedWeeklyTargetDays.takeIf { it > 0 } ?: uiState.stats.weeklyTargetDays,
                presetName = timer.presetName,
                initialTags = if (timer.isRetreatSession) listOf("Retreat") else emptyList(),
                isRetreatSession = timer.isRetreatSession,
                customPracticeTags = uiState.preferences.customPracticeTags,
                onAddCustomTag = onAddCustomTag,
                onDismiss = onDismissCompletion,
                onSitAgain = onSitAgain,
                onReturnToRetreat = if (timer.isRetreatSession) {
                    { note, tags, affect ->
                        onDismissCompletion(note, tags, affect)
                        onNavigateRetreat()
                    }
                } else {
                    null
                },
            )
        }

        // Soft warm screen-edge glow on every bell strike (rendered above active & completion layers)
        if (visualBellPulseAlpha.value > 0.01f && !isFaceDownBlackout) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 5.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = visualBellPulseAlpha.value * 0.85f),
                    ),
            )
        }

        // Face-Down Blackout OLED veil (absorbs touches while phone rests face-down)
        AnimatedVisibility(
            visible = isFaceDownBlackout,
            enter = fadeIn(tween(if (reduceMotion) 0 else 320)),
            exit = fadeOut(tween(if (reduceMotion) 0 else 220)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .testTag("face_down_blackout_overlay"),
            )
        }

        if (!isFaceDownBlackout) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }

    if (showDurationSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDurationSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            QuickDurationPickerSheet(
                currentDurationSec = uiState.activePreset.resolvedDurationSec(uiState.preferences.breathCadence),
                currentBreathCycles = uiState.activePreset.breathCycleCount,
                breathCadence = uiState.preferences.breathCadence,
                onConfirmDuration = { sec ->
                    onUpdateDuration(sec)
                    showDurationSheet = false
                },
                onConfirmBreathCycles = { cycles ->
                    onUpdateBreathCycles(cycles)
                    showDurationSheet = false
                },
            )
        }
    }

    if (showQuickOptionsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                onStopBellPreview()
                onStopPreviewAmbient()
                showQuickOptionsSheet = false
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            QuickSitOptionsSheet(
                activePreset = uiState.activePreset,
                preferences = uiState.preferences,
                hasDndPermission = uiState.hasDndPermission,
                isFreeSit = uiState.activePreset.isFreeSit,
                hasCustomBell = uiState.hasCustomBell,
                previewingAmbient = uiState.previewingAmbient,
                onToggleDnd = {
                    if (!uiState.hasDndPermission) {
                        showDndRationaleDialog = true
                    } else {
                        onTogglePresetAutoDnd()
                    }
                },
                onToggleKeepAwake = {
                    onTogglePresetKeepScreenAwake()
                },
                onToggleHighVisibility = {
                    onSetHighVisibilityMode(!uiState.preferences.highVisibilityMode)
                },
                onToggleSilentMode = {
                    onSetSilentMode(!uiState.preferences.silentMode)
                },
                onToggleOvertime = {
                    onTogglePresetOvertime()
                },
                onToggleBreathPacer = {
                    onTogglePresetBreathPacer()
                },
                onSelectEndBell = { sound ->
                    onUpdatePreset(uiState.activePreset.copy(endBell = sound.id))
                    if (!uiState.preferences.silentMode && sound != BellSound.NONE) {
                        onPreviewBell(sound)
                    } else {
                        onStopBellPreview()
                    }
                },
                onSelectAmbientSound = { sound ->
                    onUpdatePreset(uiState.activePreset.copy(ambientSound = sound.id))
                    if (sound == AmbientSound.SILENCE || uiState.preferences.silentMode) {
                        onStopPreviewAmbient()
                    } else if (uiState.previewingAmbient == sound) {
                        onStopPreviewAmbient()
                    } else {
                        onPreviewAmbient(sound)
                    }
                },
                onStopPreviewAmbient = onStopPreviewAmbient,
                onNavigateGrounding = {
                    onStopBellPreview()
                    onStopPreviewAmbient()
                    showQuickOptionsSheet = false
                    onNavigateGrounding()
                },
                onNavigateQuoteSanctuary = {
                    onStopBellPreview()
                    onStopPreviewAmbient()
                    showQuickOptionsSheet = false
                    onNavigateQuoteSanctuary()
                },
                onOpenAllSettings = {
                    onStopBellPreview()
                    onStopPreviewAmbient()
                    showQuickOptionsSheet = false
                    onNavigateSettings()
                },
            )
        }
    }

    if (showQuoteActionSheet && resolvedQuote != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQuoteActionSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "“${resolvedQuote.quote.text}”",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = CormorantFontFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 19.sp,
                        lineHeight = 25.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "— ${resolvedQuote.quote.source} · ${resolvedQuote.quote.traditionLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        onToggleFavoriteQuote(resolvedQuote.quote)
                        showQuoteActionSheet = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("quote_sheet_bookmark_button"),
                ) {
                    Icon(
                        imageVector = if (resolvedQuote.isFavorite) AppIcons.Bookmark else AppIcons.BookmarkBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (resolvedQuote.isFavorite) "Remove from Favorites" else "Bookmark to Favorites")
                }
                OutlinedButton(
                    onClick = {
                        onTogglePinQuote(resolvedQuote.quote)
                        showQuoteActionSheet = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("quote_sheet_pin_button"),
                ) {
                    Icon(
                        imageVector = AppIcons.PushPin,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (resolvedQuote.isPinned) "Unpin from Timer & Widget" else "Pin to Timer & Widget")
                }
                TextButton(
                    onClick = {
                        showQuoteActionSheet = false
                        onNavigateQuoteSanctuary()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("quote_sheet_open_sanctuary_button"),
                ) {
                    Text("Open Quote Sanctuary")
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showEarlyStopDialog && isActive) {
        val inWarmup = timer.phase == TimerPhase.WARMUP ||
            (timer.phase == TimerPhase.PAUSED && timer.pausedFromPhase == TimerPhase.WARMUP)
        val isRetreatBreak = timer.isRetreatBreak
        val canLog = !inWarmup && (isRetreatBreak || timer.elapsedMeditationSec >= 30)
        val elapsedReadable = formatSessionDurationReadable(timer.elapsedMeditationSec)
        val titleText = when {
            isRetreatBreak -> "End mindful break?"
            inWarmup -> "Cancel warm-up?"
            timer.isFreeSit || timer.inOpenEndedFinalStage -> "End open session?"
            canLog -> "Log $elapsedReadable?"
            else -> "End session?"
        }
        val ringsClosingBell = !uiState.preferences.silentMode &&
            uiState.activePreset.endBellEnum != BellSound.NONE
        val bodyText = when {
            isRetreatBreak -> "Complete Break marks this break done so you can continue your retreat. Cancel Break returns without marking it done."
            inWarmup -> "Practice hasn't started yet. You can discard quietly or return to settle in."
            canLog -> if (ringsClosingBell) {
                "Every minute counts. Logging saves your $elapsedReadable sit and rings the closing bell; Switch to Grounding logs silently and opens a calm eyes-open anchor."
            } else {
                "Every minute counts. Logging saves your $elapsedReadable sit; Switch to Grounding logs silently and opens a calm eyes-open anchor."
            }
            else -> "Elapsed time (${timer.elapsedMeditationSec}s) is under 30 seconds and won't be logged to history."
        }
        AlertDialog(
            onDismissRequest = { showEarlyStopDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (canLog) {
                        Button(
                            onClick = {
                                showEarlyStopDialog = false
                                StillnessAccessibility.hapticFinish(context)
                                onStopEarly(true)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("early_stop_finish_button"),
                        ) {
                            Text(if (isRetreatBreak) "Complete Break" else "Log $elapsedReadable")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            showEarlyStopDialog = false
                            StillnessAccessibility.hapticPause(context)
                            onStopEarly(false)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("early_stop_discard_button"),
                    ) {
                        Text(
                            text = if (isRetreatBreak) "Cancel Break" else "Discard Quietly",
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (!isRetreatBreak) {
                        TextButton(
                            onClick = {
                                showEarlyStopDialog = false
                                onSwitchToGrounding()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("early_stop_grounding_button"),
                        ) {
                            Text(
                                text = "Switch to Grounding",
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                    TextButton(
                        onClick = { showEarlyStopDialog = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("early_stop_resume_button"),
                    ) {
                        Text("Resume")
                    }
                }
            },
            confirmButton = {},
        )
    }

    if (showDndRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showDndRationaleDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = {
                Text(
                    text = "Allow Do Not Disturb",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = "Quiesce can silence notifications during your sessions and restore your previous setting automatically when you finish.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDndRationaleDialog = false
                        pendingEnableDndAfterSettings = true
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                            )
                        }.onFailure {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_SETTINGS))
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_open_dnd_settings"),
                ) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingEnableDndAfterSettings = false
                        showDndRationaleDialog = false
                    }
                ) {
                    Text("Not now")
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveSessionControls(
    isPaused: Boolean,
    isFreeSit: Boolean,
    isDimmedAlwaysOn: Boolean,
    isClockHidden: Boolean,
    reduceMotion: Boolean,
    onTogglePause: () -> Unit,
    onStopSession: () -> Unit,
) {
    val highVis = LocalHighVisibilityMode.current
    val pauseCd = stringResource(
        if (isPaused) R.string.cd_resume_session else R.string.cd_pause_session
    )
    val stopCd = stringResource(
        if (isFreeSit) R.string.cd_finish_free_sit else R.string.cd_stop_session
    )
    val controlsAlpha by animateFloatAsState(
        targetValue = when {
            isPaused || highVis -> 1f
            isClockHidden -> 0.38f
            isDimmedAlwaysOn -> 0.68f
            else -> 0.88f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 500),
        label = "active_controls_alpha",
    )

    FlowRow(
        modifier = Modifier.alpha(controlsAlpha),
        horizontalArrangement = Arrangement.spacedBy(
            space = 16.dp,
            alignment = Alignment.CenterHorizontally,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        // Spacious, low-glare Pause / Resume button
        Surface(
            onClick = onTogglePause,
            shape = RoundedCornerShape(32.dp),
            color = if (isPaused) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface
            },
            contentColor = if (isPaused) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = if (highVis) 1f else 0.92f)
            },
            border = if (isPaused) {
                null
            } else {
                BorderStroke(
                    width = if (highVis) 1.5.dp else 1.dp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (highVis) 0.85f else 0.52f),
                )
            },
            modifier = Modifier
                .defaultMinSize(minWidth = 144.dp, minHeight = 64.dp)
                .semantics { contentDescription = pauseCd }
                .testTag("pause_resume_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else AppIcons.Pause,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPaused) "Resume" else "Pause",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                )
            }
        }

        // Calm, non-red Stop / Finish button (immediately ends session and rings ending chimes)
        Surface(
            onClick = onStopSession,
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.primary,
            border = BorderStroke(
                width = if (highVis) 1.5.dp else 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.90f else 0.60f),
            ),
            modifier = Modifier
                .defaultMinSize(minWidth = 144.dp, minHeight = 64.dp)
                .semantics { contentDescription = stopCd }
                .testTag("stop_session_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = if (isFreeSit) Icons.Rounded.Check else AppIcons.Stop,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isFreeSit) "Finish" else "Stop",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeContemplativeQuote(
    resolvedQuote: ResolvedQuote,
    reduceMotion: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val highVis = LocalHighVisibilityMode.current
    val fontScale = LocalDensity.current.fontScale
    val cleanSansQuote = highVis || fontScale >= 1.3f
    Column(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                role = Role.Button,
                onClickLabel = if (resolvedQuote.isPinned) "Quote options" else "Show next quote",
                onLongClickLabel = "Open quote options",
                onClick = onTap,
                onLongClick = onLongPress,
            )
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("home_pali_quote"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Crossfade(
            targetState = resolvedQuote,
            animationSpec = tween(durationMillis = if (reduceMotion) 0 else 420),
            label = "pali_quote_fade",
        ) { current ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "“${current.quote.text}”",
                    style = if (cleanSansQuote) {
                        MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Medium,
                            fontSize = 17.sp,
                            lineHeight = 24.sp,
                        )
                    } else {
                        MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = CormorantFontFamily,
                            fontStyle = FontStyle.Italic,
                            fontSize = 18.sp,
                            lineHeight = 23.sp,
                        )
                    },
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (cleanSansQuote) 0.96f else 0.90f),
                    textAlign = TextAlign.Center,
                    maxLines = if (cleanSansQuote) 6 else 4,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (current.isPinned) {
                        Icon(
                            imageVector = AppIcons.PushPin,
                            contentDescription = "Pinned quote",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    Text(
                        text = "— ${current.quote.source}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/**
 * Pure face-down detection hysteresis helper.
 * Enters blackout when accelerometer Z <= -8.0 m/s^2 (face-down) and proximity is not FAR;
 * exits smoothly when tilted back up past -6.5 m/s^2 or when proximity reports FAR.
 */
internal fun updateFaceDownState(
    currentlyFaceDown: Boolean,
    accelZ: Float,
    proximityNear: Boolean?,
): Boolean {
    if (accelZ.isNaN()) return currentlyFaceDown
    if (proximityNear == false) return false
    return if (currentlyFaceDown) {
        accelZ < -6.5f
    } else {
        accelZ < -8.0f
    }
}

@Composable
private fun TouchLockUnlockPill(
    isDimmedAlwaysOn: Boolean,
    isClockHidden: Boolean,
    reduceMotion: Boolean,
    onUnlocked: () -> Unit,
) {
    val highVis = LocalHighVisibilityMode.current
    val unlockCd = stringResource(R.string.cd_unlock_controls)
    val holdProgress = remember { Animatable(0f) }
    val pillAlpha by animateFloatAsState(
        targetValue = when {
            highVis -> 1f
            isClockHidden -> 0.40f
            isDimmedAlwaysOn -> 0.68f
            else -> 0.88f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 450),
        label = "touch_lock_alpha",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.alpha(pillAlpha),
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (highVis) 1f else 0.92f),
            border = BorderStroke(
                width = if (highVis) 1.5.dp else 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.85f else 0.55f),
            ),
            modifier = Modifier
                .defaultMinSize(minWidth = 224.dp, minHeight = 60.dp)
                .clip(RoundedCornerShape(32.dp))
                .semantics {
                    contentDescription = unlockCd
                    onClick(label = "Unlock controls") {
                        onUnlocked()
                        true
                    }
                    onLongClick(label = "Unlock controls") {
                        onUnlocked()
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            coroutineScope {
                                val fillJob = launch {
                                    holdProgress.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(
                                            durationMillis = 850,
                                            easing = LinearEasing,
                                        ),
                                    )
                                    onUnlocked()
                                }
                                tryAwaitRelease()
                                if (fillJob.isActive) {
                                    fillJob.cancel()
                                    launch {
                                        holdProgress.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180),
                                        )
                                    }
                                }
                            }
                        },
                    )
                }
                .testTag("touch_lock_hold_unlock"),
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 224.dp, minHeight = 60.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (holdProgress.value > 0.01f) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                MaterialTheme.colorScheme.primary.copy(
                                    alpha = 0.24f * holdProgress.value,
                                ),
                            ),
                    )
                }
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Hold to unlock",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    )
                }
            }
        }
    }
}

