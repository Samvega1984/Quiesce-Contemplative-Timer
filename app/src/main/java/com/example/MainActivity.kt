package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Color
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.service.MeditationTimerService
import com.example.service.TimerPhase
import com.example.ui.ScreenBrightnessHelper
import com.example.ui.StillnessAccessibility
import com.example.ui.StillnessViewModel
import com.example.ui.screens.GroundingScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.QuoteSanctuaryScreen
import com.example.ui.screens.RetreatScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TimerScreen
import com.example.ui.theme.StillnessTheme
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandParser
import com.example.voice.VoiceDestination

private const val ROUTE_TIMER = "timer"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_RETREAT = "retreat"
private const val ROUTE_QUOTE_SANCTUARY = "quote_sanctuary"
private const val ROUTE_GROUNDING = "grounding"

class MainActivity : ComponentActivity() {

    private data class PendingVoiceEvent(val id: Long, val command: VoiceCommand)

    private var quickStartSignal = mutableIntStateOf(0)
    private var nextVoiceEventId: Long = 1L
    private var pendingVoiceEvent = mutableStateOf<PendingVoiceEvent?>(null)
    @Volatile
    private var volumeControlsActive: Boolean = false
    @Volatile
    private var currentTimerPhase: TimerPhase = TimerPhase.IDLE
    private var isOnTimerRoute = mutableStateOf(true)
    private var isOnGroundingRoute = mutableStateOf(false)
    private var hasBlockingModalOpen = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        consumeIncomingIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val viewModel: StillnessViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val signal by quickStartSignal
            val voiceEvent by pendingVoiceEvent
            var pendingVoiceNav by remember { mutableStateOf<VoiceDestination?>(null) }
            val onTimerRoute by isOnTimerRoute
            val onGroundingRoute by isOnGroundingRoute
            val modalOpen by hasBlockingModalOpen
            val lifecycleOwner = LocalLifecycleOwner.current
            var isActivityResumed by remember {
                mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
            }

            LaunchedEffect(uiState.preferences.volumeKeyControls, uiState.timer.phase, onTimerRoute, modalOpen) {
                currentTimerPhase = uiState.timer.phase
                volumeControlsActive = onTimerRoute &&
                    !modalOpen &&
                    uiState.preferences.volumeKeyControls &&
                    uiState.timer.isActiveSession
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> {
                            isActivityResumed = true
                            viewModel.refreshCurrentDay()
                            viewModel.refreshDndPermission()
                            viewModel.refreshBatteryOptimizationStatus()
                            viewModel.refreshHealthConnectStatus()
                            viewModel.ensureReminderScheduledIfEnabled()
                        }
                        Lifecycle.Event.ON_PAUSE -> {
                            isActivityResumed = false
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(signal) {
                if (signal > 0) {
                    viewModel.skipOnboarding()
                    viewModel.quickStartFromTile()
                }
            }

            LaunchedEffect(voiceEvent) {
                val event = voiceEvent ?: return@LaunchedEffect
                pendingVoiceEvent.value = null
                viewModel.skipOnboarding()
                viewModel.handleVoiceCommand(event.command) { destination ->
                    pendingVoiceNav = destination
                }
            }

            // Keep screen awake during active sessions. When High Visibility Mode is enabled,
            // keep the screen awake at normal readable brightness rather than dimming to 4%.
            // Unregister ambient light sensor & brightness observers whenever backgrounded.
            val effectiveKeepScreenAwake = if (uiState.timer.isActiveSession) {
                uiState.timer.keepScreenAwakeOverride ?: uiState.preferences.keepScreenAwake
            } else {
                uiState.activePreset.effectiveKeepScreenAwake(uiState.preferences.keepScreenAwake)
            }
            val keepScreenOn = onGroundingRoute || (
                effectiveKeepScreenAwake && (
                    uiState.timer.phase == TimerPhase.RUNNING ||
                        uiState.timer.phase == TimerPhase.WARMUP ||
                        uiState.timer.phase == TimerPhase.COOLOFF ||
                        uiState.timer.phase == TimerPhase.OVERTIME
                    )
                )
            val shouldDimScreen = keepScreenOn &&
                !onGroundingRoute &&
                !uiState.preferences.highVisibilityMode &&
                isActivityResumed

            DisposableEffect(keepScreenOn) {
                if (keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            DisposableEffect(shouldDimScreen) {
                if (!shouldDimScreen) {
                    val params = window.attributes
                    if (params.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
                        params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                        window.attributes = params
                    }
                    onDispose { }
                } else {
                    var latestAmbientLux: Float? = null

                    fun applyAdaptiveSafeDimBrightness() {
                        val systemFraction = ScreenBrightnessHelper.readSystemBrightnessFraction(this@MainActivity)
                        val isAdaptive = ScreenBrightnessHelper.isAdaptiveBrightnessEnabled(this@MainActivity)
                        val desired = ScreenBrightnessHelper.computeDimBrightnessOverride(
                            currentSystemBrightness = systemFraction,
                            isAdaptiveMode = isAdaptive,
                            ambientLux = latestAmbientLux,
                        )
                        val params = window.attributes
                        if (params.screenBrightness != desired) {
                            params.screenBrightness = desired
                            window.attributes = params
                        }
                    }

                    applyAdaptiveSafeDimBrightness()

                    val brightnessObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
                        override fun onChange(selfChange: Boolean) {
                            applyAdaptiveSafeDimBrightness()
                        }
                    }
                    runCatching {
                        contentResolver.registerContentObserver(
                            Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS),
                            false,
                            brightnessObserver,
                        )
                        contentResolver.registerContentObserver(
                            Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE),
                            false,
                            brightnessObserver,
                        )
                        contentResolver.registerContentObserver(
                            Settings.System.getUriFor("screen_brightness_float"),
                            false,
                            brightnessObserver,
                        )
                    }

                    val sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
                    val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
                    val lightListener = if (lightSensor != null) {
                        object : SensorEventListener {
                            override fun onSensorChanged(event: SensorEvent?) {
                                val lux = event?.values?.firstOrNull() ?: return
                                if (!lux.isNaN() && lux >= 0f) {
                                    latestAmbientLux = lux
                                    applyAdaptiveSafeDimBrightness()
                                }
                            }

                            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                        }
                    } else {
                        null
                    }
                    if (sensorManager != null && lightSensor != null && lightListener != null) {
                        sensorManager.registerListener(
                            lightListener,
                            lightSensor,
                            SensorManager.SENSOR_DELAY_NORMAL,
                        )
                    }

                    onDispose {
                        runCatching { contentResolver.unregisterContentObserver(brightnessObserver) }
                        if (sensorManager != null && lightListener != null) {
                            runCatching { sensorManager.unregisterListener(lightListener) }
                        }
                        val params = window.attributes
                        if (params.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
                            params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                            window.attributes = params
                        }
                    }
                }
            }

            StillnessTheme(
                pureBlackBackground = uiState.preferences.pureBlackBackground,
                highVisibilityMode = uiState.preferences.highVisibilityMode,
            ) {
                when {
                    !uiState.isPreferencesLoaded -> {
                        // Brief blank OLED canvas while DataStore loads so returning users never see a setup flash
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                        )
                    }
                    !uiState.preferences.hasCompletedOnboarding && !uiState.timer.isActiveSession -> {
                        OnboardingScreen(
                            initialTraditions = uiState.preferences.quoteTraditions,
                            initialDurationSec = uiState.activePreset.effectiveDurationSec,
                            initialDailyGoalSeconds = uiState.preferences.dailyGoalSeconds,
                            initialReminderEnabled = uiState.preferences.reminderEnabled,
                            initialReminderHour = uiState.preferences.reminderHour,
                            initialReminderMinute = uiState.preferences.reminderMinute,
                            initialReminderSkipIfGoalMet = uiState.preferences.reminderSkipIfGoalMet,
                            initialWarmupSec = uiState.activePreset.warmupSec,
                            initialHighVisibility = uiState.preferences.highVisibilityMode,
                            initialKeepScreenAwake = uiState.preferences.keepScreenAwake,
                            initialVisualBellCue = uiState.preferences.visualBellCue,
                            pureBlackBackground = uiState.preferences.pureBlackBackground,
                            isBatteryOptimizationIgnored = uiState.isBatteryOptimizationIgnored,
                            statusMessage = uiState.statusMessage,
                            onClearStatusMessage = viewModel::clearStatusMessage,
                            onRestoreBackup = viewModel::importBackupFromOnboarding,
                            onComplete = viewModel::completeOnboarding,
                            onSkip = viewModel::skipOnboarding,
                        )
                    }
                    else -> {
                        StillnessAppNav(
                            viewModel = viewModel,
                            uiState = uiState,
                            pendingVoiceDestination = pendingVoiceNav,
                            onVoiceDestinationConsumed = { pendingVoiceNav = null },
                            onRouteChanged = { route ->
                                isOnTimerRoute.value = route == ROUTE_TIMER
                                isOnGroundingRoute.value = route == ROUTE_GROUNDING
                            },
                            onModalOpenChanged = { open -> hasBlockingModalOpen.value = open },
                        )
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (volumeControlsActive &&
            !StillnessAccessibility.isSwitchAccessEnabled(this) &&
            (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            val phase = currentTimerPhase
            if (event?.repeatCount == 0) {
                when (keyCode) {
                    KeyEvent.KEYCODE_VOLUME_UP -> {
                        if (phase == TimerPhase.RUNNING || phase == TimerPhase.OVERTIME) {
                            StillnessAccessibility.hapticResume(this)
                            MeditationTimerService.strikeBell(this)
                        }
                    }
                    KeyEvent.KEYCODE_VOLUME_DOWN -> {
                        if (phase == TimerPhase.PAUSED) {
                            StillnessAccessibility.hapticResume(this)
                            MeditationTimerService.resume(this)
                        } else if (phase == TimerPhase.RUNNING ||
                            phase == TimerPhase.WARMUP ||
                            phase == TimerPhase.COOLOFF ||
                            phase == TimerPhase.OVERTIME
                        ) {
                            StillnessAccessibility.hapticPause(this)
                            MeditationTimerService.pause(this)
                        }
                    }
                }
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (volumeControlsActive &&
            !StillnessAccessibility.isSwitchAccessEnabled(this) &&
            (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIncomingIntent(intent)
    }

    private fun consumeIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_QUICK_START, false)) {
            intent.removeExtra(EXTRA_QUICK_START)
            quickStartSignal.intValue += 1
            return
        }
        val parsedVoice = VoiceCommandParser.parseIntent(intent)
        if (parsedVoice != null) {
            // Clear consumed URI & extras so rotation/recreation never replays the voice command.
            intent.data = null
            intent.removeExtra(VoiceCommandParser.EXTRA_EXERCISE)
            intent.removeExtra(VoiceCommandParser.EXTRA_DURATION)
            intent.removeExtra(VoiceCommandParser.EXTRA_FEATURE)
            intent.removeExtra(VoiceCommandParser.EXTRA_PRESET_ID)
            intent.removeExtra(VoiceCommandParser.EXTRA_PRESET_NAME)
            intent.removeExtra(VoiceCommandParser.EXTRA_OPEN_SESSION)
            intent.removeExtra(VoiceCommandParser.EXTRA_DISCARD)
            intent.removeExtra("exercise.name")
            intent.removeExtra("exercise.duration")
            pendingVoiceEvent.value = PendingVoiceEvent(nextVoiceEventId++, parsedVoice)
        }
    }

    companion object {
        const val EXTRA_QUICK_START = "com.example.extra.QUICK_START"
    }
}

@Composable
private fun StillnessAppNav(
    viewModel: StillnessViewModel,
    uiState: com.example.ui.StillnessUiState,
    pendingVoiceDestination: VoiceDestination?,
    onVoiceDestinationConsumed: () -> Unit,
    onRouteChanged: (String?) -> Unit,
    onModalOpenChanged: (Boolean) -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    LaunchedEffect(backStackEntry?.destination?.route) {
        onRouteChanged(backStackEntry?.destination?.route ?: ROUTE_TIMER)
    }
    LaunchedEffect(pendingVoiceDestination) {
        val dest = pendingVoiceDestination ?: return@LaunchedEffect
        onVoiceDestinationConsumed()
        when (dest) {
            VoiceDestination.TIMER -> {
                navController.popBackStack(ROUTE_TIMER, inclusive = false)
            }
            VoiceDestination.HISTORY -> {
                navController.navigate(ROUTE_HISTORY) { launchSingleTop = true }
            }
            VoiceDestination.SETTINGS -> {
                navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true }
            }
            VoiceDestination.RETREAT -> {
                navController.navigate(ROUTE_RETREAT) { launchSingleTop = true }
            }
            VoiceDestination.QUOTES -> {
                navController.navigate(ROUTE_QUOTE_SANCTUARY) { launchSingleTop = true }
            }
            VoiceDestination.GROUNDING -> {
                navController.navigate(ROUTE_GROUNDING) { launchSingleTop = true }
            }
        }
    }
    val context = LocalContext.current
    var askedAodNotifPermission by remember { mutableStateOf(false) }
    var pendingStartAfterNotifPrompt by remember { mutableStateOf(false) }
    var settingsScrollTarget by remember { mutableStateOf<String?>(null) }

    val aodNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        if (pendingStartAfterNotifPrompt) {
            pendingStartAfterNotifPrompt = false
            viewModel.startTimer()
        }
    }

    NavHost(
        navController = navController,
        startDestination = ROUTE_TIMER,
    ) {
        composable(ROUTE_TIMER) {
            TimerScreen(
                uiState = uiState,
                onNavigateHistory = {
                    navController.navigate(ROUTE_HISTORY) { launchSingleTop = true }
                },
                onNavigateSettings = {
                    settingsScrollTarget = null
                    navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true }
                },
                onNavigateSettingsToStages = {
                    settingsScrollTarget = "multi_stage"
                    navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true }
                },
                onNavigateRetreat = {
                    navController.navigate(ROUTE_RETREAT) { launchSingleTop = true }
                },
                onNavigateQuoteSanctuary = {
                    navController.navigate(ROUTE_QUOTE_SANCTUARY) { launchSingleTop = true }
                },
                onNavigateGrounding = {
                    navController.navigate(ROUTE_GROUNDING) { launchSingleTop = true }
                },
                onSelectPreset = viewModel::selectPreset,
                onReorderPresets = viewModel::reorderPresets,
                onUpdateDuration = viewModel::updateActiveDuration,
                onUpdateBreathCycles = viewModel::updateActiveBreathCycles,
                onStartTimer = {
                    val needsNotificationPermission = uiState.preferences.aodTimerEnabled ||
                        uiState.preferences.watchBridgeMode != com.example.data.model.WatchBridgeMode.QUIET_WATCH
                    if (needsNotificationPermission &&
                        !askedAodNotifPermission &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            askedAodNotifPermission = true
                            pendingStartAfterNotifPrompt = true
                            aodNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            return@TimerScreen
                        }
                    }
                    viewModel.startTimer()
                },
                onPauseTimer = viewModel::pauseTimer,
                onResumeTimer = viewModel::resumeTimer,
                onStopEarly = viewModel::stopTimerEarly,
                onSwitchToGrounding = {
                    viewModel.switchToGroundingFromSession()
                    navController.navigate(ROUTE_GROUNDING) { launchSingleTop = true }
                },
                onFinishOvertime = viewModel::finishOvertime,
                onDismissCompletion = viewModel::dismissCompletion,
                onSitAgain = viewModel::sitAgainFromCompletion,
                onTogglePresetAutoDnd = viewModel::toggleActivePresetAutoDnd,
                onEnablePresetAutoDnd = {
                    if (!uiState.activePreset.effectiveAutoDnd(uiState.preferences.autoDndEnabled)) {
                        viewModel.toggleActivePresetAutoDnd()
                    }
                },
                onTogglePresetKeepScreenAwake = viewModel::toggleActivePresetKeepScreenAwake,
                onSetHighVisibilityMode = viewModel::setHighVisibilityMode,
                onSetSilentMode = viewModel::setSilentMode,
                onSetPureBlackBackground = viewModel::setPureBlackBackground,
                onSetQuietPostSitClose = viewModel::setQuietPostSitClose,
                onUpdatePreset = viewModel::updatePreset,
                onPreviewBell = viewModel::previewBell,
                onStopBellPreview = viewModel::stopBellPreview,
                onPreviewAmbient = viewModel::previewAmbient,
                onStopPreviewAmbient = viewModel::stopPreviewAmbient,
                onTogglePresetOvertime = viewModel::toggleActivePresetOvertime,
                onTogglePresetBreathPacer = viewModel::toggleActivePresetBreathPacer,
                onRefreshDndPermission = viewModel::refreshDndPermission,
                onNextQuote = viewModel::nextQuote,
                onToggleFavoriteQuote = viewModel::toggleFavoriteQuote,
                onTogglePinQuote = viewModel::togglePinQuote,
                onAddCustomTag = viewModel::addCustomPracticeTag,
                onClearStatusMessage = viewModel::clearStatusMessage,
                onModalOpenChanged = onModalOpenChanged,
            )
        }

        composable(ROUTE_SETTINGS) {
            SettingsScreen(
                uiState = uiState,
                initialScrollTarget = settingsScrollTarget,
                onScrollTargetConsumed = { settingsScrollTarget = null },
                onNavigateBack = { navController.popBackStack() },
                onSelectPreset = viewModel::selectPreset,
                onUpdatePreset = viewModel::updatePreset,
                onRenamePreset = viewModel::renamePreset,
                onCreatePreset = viewModel::createPreset,
                onReorderPresets = viewModel::reorderPresets,
                onDeletePreset = viewModel::deletePreset,
                onPreviewBell = viewModel::previewBell,
                onPreviewBellStrikes = viewModel::previewBellStrikes,
                onStopBellPreview = viewModel::stopBellPreview,
                onPreviewAmbient = viewModel::previewAmbient,
                onStopPreviewAmbient = viewModel::stopPreviewAmbient,
                onSetBellVolume = viewModel::setBellVolume,
                onSetAmbientVolume = viewModel::setAmbientVolume,
                onSetAmbientFadeOutSec = viewModel::setAmbientFadeOutSec,
                onSetAmbientAutoStopMin = viewModel::setAmbientAutoStopMin,
                onSetAmbientSpeakerOptimization = viewModel::setAmbientSpeakerOptimization,
                onSetAmbientBreathModulation = viewModel::setAmbientBreathModulation,
                onSetAutoDnd = viewModel::setAutoDnd,
                onRefreshDndPermission = viewModel::refreshDndPermission,
                onRefreshBatteryOptimizationStatus = viewModel::refreshBatteryOptimizationStatus,
                onSetGentleBellOnset = viewModel::setGentleBellOnset,
                onSetUseAlarmAudioStream = viewModel::setUseAlarmAudioStream,
                onSetOpenSessionWakeLockCapHours = viewModel::setOpenSessionWakeLockCapHours,
                onSetPauseOnInterruption = viewModel::setPauseOnInterruption,
                onSetOvertimeEnabled = viewModel::setOvertimeEnabled,
                onSetKeepScreenAwake = viewModel::setKeepScreenAwake,
                onSetAodTimerEnabled = viewModel::setAodTimerEnabled,
                onSetHeadphonesOnlyAudio = viewModel::setHeadphonesOnlyAudio,
                onSetFaceDownBlackout = viewModel::setFaceDownBlackout,
                onSetWalkingTouchLock = viewModel::setWalkingTouchLock,
                onSetWatchBridgeMode = viewModel::setWatchBridgeMode,
                onSetWatchCueOnStart = viewModel::setWatchCueOnStart,
                onSetWatchCueOnInterval = viewModel::setWatchCueOnInterval,
                onSetWatchCueOnEnd = viewModel::setWatchCueOnEnd,
                onSendTestWatchCue = viewModel::sendTestWatchCue,
                onSendDelayedTestWatchCue = viewModel::sendDelayedTestWatchCue,
                onToggleQuoteTradition = viewModel::toggleQuoteTradition,
                onSetVibrationFallback = viewModel::setVibrationFallback,
                onSetSilentMode = viewModel::setSilentMode,
                onSetPureBlackBackground = viewModel::setPureBlackBackground,
                onSetQuietPostSitClose = viewModel::setQuietPostSitClose,
                onSetHighVisibilityMode = viewModel::setHighVisibilityMode,
                onSetVisualBellCue = viewModel::setVisualBellCue,
                onSetConsistencyDisplayMode = viewModel::setConsistencyDisplayMode,
                onSetWeeklyGraceDays = viewModel::setWeeklyGraceDays,
                onSetBreathPacerEnabled = viewModel::setBreathPacerEnabled,
                onSetBreathCadence = viewModel::setBreathCadence,
                onApplyBreathPreset = viewModel::applyBreathPreset,
                onSetBreathHapticCuesEnabled = viewModel::setBreathHapticCuesEnabled,
                onSetBreathHarmonicToneEnabled = viewModel::setBreathHarmonicToneEnabled,
                onNavigateRetreat = {
                    navController.navigate(ROUTE_RETREAT) { launchSingleTop = true }
                },
                onNavigateQuoteSanctuary = {
                    navController.navigate(ROUTE_QUOTE_SANCTUARY) { launchSingleTop = true }
                },
                onSetVolumeKeyControls = viewModel::setVolumeKeyControls,
                onSetHealthConnectEnabled = viewModel::setHealthConnectEnabled,
                onRefreshHealthConnectStatus = viewModel::refreshHealthConnectStatus,
                onSyncAllToHealthConnect = viewModel::syncAllToHealthConnect,
                onSetDailyGoalSeconds = viewModel::setDailyGoalSeconds,
                onSetReminderEnabled = viewModel::setReminderEnabled,
                onSetReminderTime = viewModel::setReminderTime,
                onSetReminderMessage = viewModel::setReminderMessage,
                onSetReminderRoutineAnchor = viewModel::setReminderRoutineAnchor,
                onSetReminderSkipIfGoalMet = viewModel::setReminderSkipIfGoalMet,
                onSetMindfulnessBellEnabled = viewModel::setMindfulnessBellEnabled,
                onSetMindfulnessBellIntervalMin = viewModel::setMindfulnessBellIntervalMin,
                onSetMindfulnessBellRandomMode = viewModel::setMindfulnessBellRandomMode,
                onSetMindfulnessBellWindow = viewModel::setMindfulnessBellWindow,
                onSetMindfulnessBellSound = viewModel::setMindfulnessBellSound,
                onImportCustomBell = viewModel::importCustomBell,
                onRemoveCustomBell = viewModel::removeCustomBell,
                onExportJson = viewModel::exportJson,
                onExportCsv = viewModel::exportCsv,
                onImportBackup = viewModel::importBackup,
                onReplayOnboarding = viewModel::replayOnboarding,
                onClearStatusMessage = viewModel::clearStatusMessage,
            )
        }

        composable(ROUTE_HISTORY) {
            HistoryScreen(
                uiState = uiState,
                onNavigateBack = { navController.popBackStack() },
                onLogManualSession = viewModel::logManualSession,
                onUpdateSession = viewModel::updateSession,
                onDeleteSession = viewModel::deleteSession,
                onUndoDeleteSession = viewModel::undoDeleteSession,
                onAddCustomTag = viewModel::addCustomPracticeTag,
                onRemoveCustomTag = viewModel::removeCustomPracticeTag,
                onClearStatusMessage = viewModel::clearStatusMessage,
            )
        }

        composable(ROUTE_RETREAT) {
            RetreatScreen(
                uiState = uiState,
                onNavigateBack = { navController.popBackStack() },
                onStartTemplate = viewModel::startRetreatFromTemplate,
                onStartPlan = { planId ->
                    uiState.retreatPlans.firstOrNull { it.id == planId }?.let(viewModel::startRetreatPlan)
                },
                onSavePlan = viewModel::saveRetreatPlan,
                onDeletePlan = viewModel::deleteRetreatPlan,
                onLaunchBlock = { plan, index ->
                    viewModel.launchRetreatBlock(plan, index)
                    navController.popBackStack(ROUTE_TIMER, inclusive = false)
                },
                onMarkBlockDone = { plan, index ->
                    viewModel.markRetreatBlockDone(plan.id, index)
                },
                onSelectBlock = { plan, index ->
                    viewModel.selectRetreatBlock(plan.id, index)
                },
                onEndActiveRetreat = viewModel::endActiveRetreat,
                onClearStatusMessage = viewModel::clearStatusMessage,
            )
        }

        composable(ROUTE_QUOTE_SANCTUARY) {
            QuoteSanctuaryScreen(
                uiState = uiState,
                onNavigateBack = { navController.popBackStack() },
                onToggleFavorite = viewModel::toggleFavoriteQuote,
                onTogglePin = viewModel::togglePinQuote,
                onClearPin = viewModel::clearPinnedQuote,
                onSetSourceMode = viewModel::setQuoteSourceMode,
                onSavePersonalQuote = { id, text, source, isFavorite ->
                    viewModel.savePersonalQuote(
                        id = id ?: 0L,
                        text = text,
                        source = source,
                        isFavorite = isFavorite,
                    )
                },
                onDeletePersonalQuote = viewModel::deletePersonalQuote,
                onClearStatusMessage = viewModel::clearStatusMessage,
            )
        }

        composable(ROUTE_GROUNDING) {
            GroundingScreen(
                onReturnToTimer = {
                    navController.popBackStack(ROUTE_TIMER, inclusive = false)
                },
            )
        }
    }
}
