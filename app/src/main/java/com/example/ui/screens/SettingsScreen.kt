package com.example.ui.screens

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.local.MeditationPreset
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.BreathCadence
import com.example.data.model.BreathPreset
import com.example.data.model.ConsistencyDisplayMode
import com.example.data.model.WatchBridgeMode
import com.example.data.quotes.QuoteTradition
import com.example.service.WatchNotificationHelper
import com.example.ui.StillnessUiState
import com.example.ui.components.CustomDailyGoalDialog
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

private enum class SettingsTab { SESSION, APP }
internal enum class WatchPermissionAction {
    ENABLE_NOTIFICATIONS_ONLY,
    SELECT_STANDARD,
    SELECT_WRIST_CUES,
    SEND_TEST_NOW,
    SEND_TEST_DELAYED,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: StillnessUiState,
    initialScrollTarget: String? = null,
    onScrollTargetConsumed: () -> Unit = {},
    onNavigateBack: () -> Unit,
    onSelectPreset: (Long) -> Unit,
    onUpdatePreset: (MeditationPreset) -> Unit,
    onRenamePreset: (MeditationPreset, String) -> Unit,
    onCreatePreset: (String, MeditationPreset) -> Unit,
    onReorderPresets: (List<Long>) -> Unit,
    onDeletePreset: (Long) -> Unit,
    onPreviewBell: (BellSound) -> Unit,
    onPreviewBellStrikes: (BellSound, Int, Int) -> Unit,
    onStopBellPreview: () -> Unit,
    onPreviewAmbient: (AmbientSound) -> Unit,
    onStopPreviewAmbient: () -> Unit,
    onSetBellVolume: (Float) -> Unit,
    onSetAmbientVolume: (Float) -> Unit,
    onSetAmbientFadeOutSec: (Int) -> Unit,
    onSetAmbientAutoStopMin: (Int) -> Unit,
    onSetAmbientSpeakerOptimization: (Boolean) -> Unit,
    onSetAmbientBreathModulation: (Boolean) -> Unit,
    onSetAutoDnd: (Boolean) -> Unit,
    onRefreshDndPermission: () -> Unit,
    onRefreshBatteryOptimizationStatus: () -> Unit,
    onSetGentleBellOnset: (Boolean) -> Unit,
    onSetUseAlarmAudioStream: (Boolean) -> Unit,
    onSetOpenSessionWakeLockCapHours: (Int) -> Unit,
    onSetPauseOnInterruption: (Boolean) -> Unit,
    onSetOvertimeEnabled: (Boolean) -> Unit,
    onSetQuietPostSitClose: (Boolean) -> Unit = {},
    onSetKeepScreenAwake: (Boolean) -> Unit,
    onSetAodTimerEnabled: (Boolean) -> Unit,
    onSetHeadphonesOnlyAudio: (Boolean) -> Unit,
    onSetFaceDownBlackout: (Boolean) -> Unit,
    onSetWalkingTouchLock: (Boolean) -> Unit,
    onSetWatchBridgeMode: (WatchBridgeMode) -> Unit,
    onSetWatchCueOnStart: (Boolean) -> Unit,
    onSetWatchCueOnInterval: (Boolean) -> Unit,
    onSetWatchCueOnEnd: (Boolean) -> Unit,
    onSendTestWatchCue: () -> Unit,
    onSendDelayedTestWatchCue: () -> Unit,
    onToggleQuoteTradition: (QuoteTradition) -> Unit,
    onSetVibrationFallback: (Boolean) -> Unit,
    onSetSilentMode: (Boolean) -> Unit,
    onSetPureBlackBackground: (Boolean) -> Unit,
    onSetHighVisibilityMode: (Boolean) -> Unit,
    onSetVisualBellCue: (Boolean) -> Unit,
    onSetConsistencyDisplayMode: (ConsistencyDisplayMode) -> Unit,
    onSetWeeklyGraceDays: (Int) -> Unit,
    onSetBreathPacerEnabled: (Boolean) -> Unit,
    onSetBreathCadence: (BreathCadence) -> Unit,
    onApplyBreathPreset: (BreathPreset) -> Unit,
    onSetBreathHapticCuesEnabled: (Boolean) -> Unit,
    onSetBreathHarmonicToneEnabled: (Boolean) -> Unit,
    onNavigateRetreat: () -> Unit,
    onNavigateQuoteSanctuary: () -> Unit,
    onSetVolumeKeyControls: (Boolean) -> Unit,
    onSetHealthConnectEnabled: (Boolean) -> Unit,
    onRefreshHealthConnectStatus: () -> Unit,
    onSyncAllToHealthConnect: () -> Unit,
    onSetDailyGoalSeconds: (Int) -> Unit,
    onSetReminderEnabled: (Boolean) -> Unit,
    onSetReminderTime: (Int, Int) -> Unit,
    onSetReminderMessage: (String) -> Unit,
    onSetReminderRoutineAnchor: (String) -> Unit,
    onSetReminderSkipIfGoalMet: (Boolean) -> Unit,
    onSetMindfulnessBellEnabled: (Boolean) -> Unit,
    onSetMindfulnessBellIntervalMin: (Int) -> Unit,
    onSetMindfulnessBellRandomMode: (Boolean, Int?) -> Unit,
    onSetMindfulnessBellWindow: (Int, Int) -> Unit,
    onSetMindfulnessBellSound: (BellSound) -> Unit,
    onImportCustomBell: (Uri) -> Unit,
    onRemoveCustomBell: () -> Unit,
    onExportJson: (Uri) -> Unit,
    onExportCsv: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onReplayOnboarding: () -> Unit,
    onClearStatusMessage: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val is24HourFormat = remember(context) { DateFormat.is24HourFormat(context) }

    val preset = uiState.activePreset
    val prefs = uiState.preferences

    var selectedTab by remember { mutableStateOf(SettingsTab.SESSION) }
    var expandMultiStageOnOpen by remember { mutableStateOf(initialScrollTarget == "multi_stage") }
    val listState = rememberLazyListState()
    var showNewPresetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialScrollTarget) {
        if (initialScrollTarget == "multi_stage") {
            selectedTab = SettingsTab.SESSION
            expandMultiStageOnOpen = true
            val targetIndex = if (uiState.timer.isActiveSession) 7 else 6
            listState.animateScrollToItem(targetIndex)
            onScrollTargetConsumed()
        }
    }
    var showRenamePresetDialog by remember { mutableStateOf(false) }
    var pendingDeletePreset by remember { mutableStateOf<MeditationPreset?>(null) }
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var showCustomGoalDialog by remember { mutableStateOf(false) }
    var watchDiagnostics by remember {
        mutableStateOf(WatchNotificationHelper.inspectDiagnostics(context))
    }
    var canPostPromoted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= 36) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.canPostPromotedNotifications() ?: true
            } else {
                true
            }
        )
    }

    // Refresh DND, Health Connect, Watch notification & Live Updates status whenever returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshDndPermission()
                onRefreshBatteryOptimizationStatus()
                onRefreshHealthConnectStatus()
                watchDiagnostics = WatchNotificationHelper.inspectDiagnostics(context)
                if (Build.VERSION.SDK_INT >= 36) {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    canPostPromoted = nm?.canPostPromotedNotifications() ?: true
                }
            } else if (event == Lifecycle.Event.ON_STOP) {
                onStopPreviewAmbient()
                onStopBellPreview()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onStopPreviewAmbient()
            onStopBellPreview()
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearStatusMessage()
        }
    }

    // Notification runtime permission launchers (Android 13+)
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onSetReminderEnabled(true)
        }
    }

    val aodNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onSetAodTimerEnabled(true)
        }
    }

    val mindfulnessBellNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onSetMindfulnessBellEnabled(true)
        }
    }

    var pendingWatchAction by remember { mutableStateOf<WatchPermissionAction?>(null) }
    val watchNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingWatchAction
        pendingWatchAction = null
        watchDiagnostics = WatchNotificationHelper.inspectDiagnostics(context)
        if (granted) {
            when (action) {
                WatchPermissionAction.SELECT_STANDARD -> onSetWatchBridgeMode(WatchBridgeMode.STANDARD)
                WatchPermissionAction.SELECT_WRIST_CUES -> onSetWatchBridgeMode(WatchBridgeMode.WRIST_CUES)
                WatchPermissionAction.SEND_TEST_NOW -> onSendTestWatchCue()
                WatchPermissionAction.SEND_TEST_DELAYED -> onSendDelayedTestWatchCue()
                WatchPermissionAction.ENABLE_NOTIFICATIONS_ONLY, null -> Unit
            }
        } else {
            when (action) {
                WatchPermissionAction.SELECT_STANDARD -> onSetWatchBridgeMode(WatchBridgeMode.STANDARD)
                WatchPermissionAction.SELECT_WRIST_CUES -> onSetWatchBridgeMode(WatchBridgeMode.WRIST_CUES)
                else -> Unit
            }
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    "Enable notifications for Quiesce in Notification Settings to bridge to your watch"
                )
            }
        }
    }

    // Zero-permission Storage Access Framework launchers for JSON & CSV
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let(onExportJson) }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri -> uri?.let(onExportCsv) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(onImportBackup) }

    val importCustomBellLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(onImportCustomBell) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Session & Settings",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize(),
            ) {
                // Clean two-tab switcher separating per-profile Session setup from App-wide settings
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SettingsTabButton(
                            label = "Session · ${preset.name}",
                            selected = selectedTab == SettingsTab.SESSION,
                            onClick = {
                                onStopBellPreview()
                                selectedTab = SettingsTab.SESSION
                            },
                            testTag = "settings_tab_session",
                            modifier = Modifier.weight(1f),
                        )
                        SettingsTabButton(
                            label = "App",
                            selected = selectedTab == SettingsTab.APP,
                            onClick = {
                                onStopPreviewAmbient()
                                onStopBellPreview()
                                selectedTab = SettingsTab.APP
                            },
                            testTag = "settings_tab_app",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (selectedTab == SettingsTab.SESSION) {
                        sessionSettingsItems(
                            uiState = uiState,
                            initialExpandMultiStage = expandMultiStageOnOpen,
                            onSelectPreset = onSelectPreset,
                            onUpdatePreset = onUpdatePreset,
                            onReorderPresets = onReorderPresets,
                            onOpenNewPresetDialog = { showNewPresetDialog = true },
                            onOpenRenamePresetDialog = { showRenamePresetDialog = true },
                            onDeletePreset = { id ->
                                pendingDeletePreset = uiState.presets.firstOrNull { it.id == id }
                            },
                            onPreviewBell = onPreviewBell,
                            onPreviewBellStrikes = onPreviewBellStrikes,
                            onPreviewAmbient = onPreviewAmbient,
                            onStopPreviewAmbient = onStopPreviewAmbient,
                            onSetBellVolume = onSetBellVolume,
                            onSetAmbientVolume = onSetAmbientVolume,
                            onSetAmbientFadeOutSec = onSetAmbientFadeOutSec,
                            onSetAmbientAutoStopMin = onSetAmbientAutoStopMin,
                            onSetAmbientSpeakerOptimization = onSetAmbientSpeakerOptimization,
                            onSetAmbientBreathModulation = onSetAmbientBreathModulation,
                            onLaunchImportCustomBell = {
                                importCustomBellLauncher.launch(
                                    arrayOf(
                                        "audio/wav",
                                        "audio/x-wav",
                                        "audio/ogg",
                                        "audio/flac",
                                        "audio/x-flac",
                                        "audio/*",
                                    )
                                )
                            },
                            onRemoveCustomBell = onRemoveCustomBell,
                            onNavigateRetreat = onNavigateRetreat,
                        )
                    } else {
                        appSettingsItems(
                            context = context,
                            uiState = uiState,
                            is24HourFormat = is24HourFormat,
                            canPostPromoted = canPostPromoted,
                            watchDiagnostics = watchDiagnostics,
                            onRequestAodNotifPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    aodNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onRequestReminderNotifPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onRequestMindfulnessBellNotifPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    mindfulnessBellNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onRequestWatchNotifPermission = { action ->
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !WatchNotificationHelper.hasRuntimeNotificationPermission(context)
                                ) {
                                    pendingWatchAction = action
                                    watchNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    WatchNotificationHelper.openWatchNotificationSettings(
                                        context = context,
                                        mode = prefs.watchBridgeMode,
                                    )
                                }
                            },
                            onOpenTimePicker = { showTimePickerDialog = true },
                            onOpenCustomGoalDialog = { showCustomGoalDialog = true },
                            onLaunchExportJson = { exportJsonLauncher.launch("quiesce_backup.json") },
                            onLaunchExportCsv = { exportCsvLauncher.launch("quiesce_history.csv") },
                            onLaunchImportBackup = {
                                importLauncher.launch(
                                    arrayOf(
                                        "application/json",
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "text/plain",
                                        "*/*",
                                    )
                                )
                            },
                            onSetAutoDnd = onSetAutoDnd,
                            onSetGentleBellOnset = onSetGentleBellOnset,
                            onSetUseAlarmAudioStream = onSetUseAlarmAudioStream,
                            onSetOpenSessionWakeLockCapHours = onSetOpenSessionWakeLockCapHours,
                            onSetPauseOnInterruption = onSetPauseOnInterruption,
                            onSetOvertimeEnabled = onSetOvertimeEnabled,
                            onSetQuietPostSitClose = onSetQuietPostSitClose,
                            onSetKeepScreenAwake = onSetKeepScreenAwake,
                            onSetAodTimerEnabled = onSetAodTimerEnabled,
                            onSetHeadphonesOnlyAudio = onSetHeadphonesOnlyAudio,
                            onSetFaceDownBlackout = onSetFaceDownBlackout,
                            onSetWalkingTouchLock = onSetWalkingTouchLock,
                            onSetWatchBridgeMode = onSetWatchBridgeMode,
                            onSetWatchCueOnStart = onSetWatchCueOnStart,
                            onSetWatchCueOnInterval = onSetWatchCueOnInterval,
                            onSetWatchCueOnEnd = onSetWatchCueOnEnd,
                            onSendTestWatchCue = onSendTestWatchCue,
                            onSendDelayedTestWatchCue = onSendDelayedTestWatchCue,
                            onToggleQuoteTradition = onToggleQuoteTradition,
                            onSetVibrationFallback = onSetVibrationFallback,
                            onSetSilentMode = onSetSilentMode,
                            onSetPureBlackBackground = onSetPureBlackBackground,
                            onSetHighVisibilityMode = onSetHighVisibilityMode,
                            onSetVisualBellCue = onSetVisualBellCue,
                            onSetConsistencyDisplayMode = onSetConsistencyDisplayMode,
                            onSetWeeklyGraceDays = onSetWeeklyGraceDays,
                            onSetBreathPacerEnabled = onSetBreathPacerEnabled,
                            onSetBreathCadence = onSetBreathCadence,
                            onApplyBreathPreset = onApplyBreathPreset,
                            onSetBreathHapticCuesEnabled = onSetBreathHapticCuesEnabled,
                            onSetBreathHarmonicToneEnabled = onSetBreathHarmonicToneEnabled,
                            onNavigateQuoteSanctuary = onNavigateQuoteSanctuary,
                            onSetVolumeKeyControls = onSetVolumeKeyControls,
                            onSetHealthConnectEnabled = onSetHealthConnectEnabled,
                            onRefreshHealthConnectStatus = onRefreshHealthConnectStatus,
                            onSyncAllToHealthConnect = onSyncAllToHealthConnect,
                            onSetDailyGoalSeconds = onSetDailyGoalSeconds,
                            onSetReminderEnabled = onSetReminderEnabled,
                            onSetReminderMessage = onSetReminderMessage,
                            onSetReminderRoutineAnchor = onSetReminderRoutineAnchor,
                            onSetReminderSkipIfGoalMet = onSetReminderSkipIfGoalMet,
                            onSetMindfulnessBellEnabled = onSetMindfulnessBellEnabled,
                            onSetMindfulnessBellIntervalMin = onSetMindfulnessBellIntervalMin,
                            onSetMindfulnessBellRandomMode = onSetMindfulnessBellRandomMode,
                            onSetMindfulnessBellWindow = onSetMindfulnessBellWindow,
                            onSetMindfulnessBellSound = onSetMindfulnessBellSound,
                            onPreviewBell = onPreviewBell,
                            onReplayOnboarding = onReplayOnboarding,
                            onNavigateBack = onNavigateBack,
                            onShowMessage = { message ->
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(message)
                                }
                            },
                        )
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    if (showNewPresetDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewPresetDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("New Session Profile") },
            text = {
                Column {
                    Text(
                        text = "Creates a new profile starting from your current timer settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("e.g., Evening Unwind") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_preset_name_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreatePreset(newName, preset)
                        showNewPresetDialog = false
                    },
                    modifier = Modifier.testTag("confirm_new_preset_button"),
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewPresetDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showRenamePresetDialog) {
        var renameDraft by remember(preset.id, preset.name) { mutableStateOf(preset.name) }
        AlertDialog(
            onDismissRequest = { showRenamePresetDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Rename Session Profile") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    placeholder = { Text("Profile name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_preset_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenamePreset(preset, renameDraft)
                        showRenamePresetDialog = false
                    },
                    enabled = renameDraft.trim().isNotEmpty(),
                    modifier = Modifier.testTag("confirm_rename_preset_button"),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenamePresetDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    pendingDeletePreset?.let { presetToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeletePreset = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Delete Session Profile?") },
            text = {
                Text(
                    text = "Remove \"${presetToDelete.name}\" and its timer settings? Your logged meditation history will not be affected.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePreset(presetToDelete.id)
                        pendingDeletePreset = null
                    },
                    modifier = Modifier.testTag("confirm_delete_preset_button"),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePreset = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showTimePickerDialog) {
        val timeState = rememberTimePickerState(
            initialHour = prefs.reminderHour,
            initialMinute = prefs.reminderMinute,
            is24Hour = is24HourFormat,
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Daily Reminder Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                Button(
                    onClick = {
                        onSetReminderTime(timeState.hour, timeState.minute)
                        showTimePickerDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showCustomGoalDialog) {
        CustomDailyGoalDialog(
            initialSeconds = prefs.dailyGoalSeconds,
            onConfirm = { customSec ->
                onSetDailyGoalSeconds(customSec)
                showCustomGoalDialog = false
            },
            onDismiss = { showCustomGoalDialog = false },
        )
    }
}
