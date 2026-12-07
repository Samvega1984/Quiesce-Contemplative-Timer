package com.example.ui.screens

import android.Manifest
import android.app.NotificationManager
import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon as AndroidIcon
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.audio.AcousticAudioEngine
import com.example.data.local.MeditationPreset
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.IntervalMode
import com.example.data.quotes.ContemplativeQuotes
import com.example.data.quotes.QuoteTradition
import com.example.health.HealthConnectAvailability
import com.example.health.HealthConnectStatus
import com.example.service.StillnessTileService
import com.example.ui.StillnessUiState
import com.example.ui.components.MultiStageEditorContent
import com.example.ui.components.QuiesceBrandMark
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.LocalHighVisibilityMode
import com.example.widget.StillnessCompactWidgetProvider
import com.example.widget.StillnessQuoteWidgetProvider

private enum class SettingsTab { SESSION, APP }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: StillnessUiState,
    onNavigateBack: () -> Unit,
    onSelectPreset: (Long) -> Unit,
    onUpdatePreset: (MeditationPreset) -> Unit,
    onRenamePreset: (MeditationPreset, String) -> Unit,
    onCreatePreset: (String, MeditationPreset) -> Unit,
    onDeletePreset: (Long) -> Unit,
    onResetPresetBehaviorOverrides: (MeditationPreset) -> Unit,
    onPreviewBell: (BellSound) -> Unit,
    onPreviewBellStrikes: (BellSound, Int, Int) -> Unit,
    onStopBellPreview: () -> Unit,
    onPreviewAmbient: (AmbientSound) -> Unit,
    onStopPreviewAmbient: () -> Unit,
    onSetBellVolume: (Float) -> Unit,
    onSetAmbientVolume: (Float) -> Unit,
    onSetAutoDnd: (Boolean) -> Unit,
    onRefreshDndPermission: () -> Unit,
    onSetPauseOnInterruption: (Boolean) -> Unit,
    onSetOvertimeEnabled: (Boolean) -> Unit,
    onSetKeepScreenAwake: (Boolean) -> Unit,
    onSetAodTimerEnabled: (Boolean) -> Unit,
    onToggleQuoteTradition: (QuoteTradition) -> Unit,
    onSetVibrationFallback: (Boolean) -> Unit,
    onSetPureBlackBackground: (Boolean) -> Unit,
    onSetHighVisibilityMode: (Boolean) -> Unit,
    onSetVisualBellCue: (Boolean) -> Unit,
    onSetHideStreak: (Boolean) -> Unit,
    onSetBreathPacerEnabled: (Boolean) -> Unit,
    onSetBreathCadence: (Int, Int) -> Unit,
    onSetVolumeKeyControls: (Boolean) -> Unit,
    onSetHealthConnectEnabled: (Boolean) -> Unit,
    onRefreshHealthConnectStatus: () -> Unit,
    onSyncAllToHealthConnect: () -> Unit,
    onSetDailyGoalMinutes: (Int) -> Unit,
    onSetReminderEnabled: (Boolean) -> Unit,
    onSetReminderTime: (Int, Int) -> Unit,
    onSetReminderMessage: (String) -> Unit,
    onSetReminderSkipIfGoalMet: (Boolean) -> Unit,
    onExportJson: (android.net.Uri) -> Unit,
    onExportCsv: (android.net.Uri) -> Unit,
    onImportBackup: (android.net.Uri) -> Unit,
    onReplayOnboarding: () -> Unit,
    onClearStatusMessage: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val is24HourFormat = remember(context) { DateFormat.is24HourFormat(context) }

    val preset = uiState.activePreset
    val prefs = uiState.preferences

    var selectedTab by remember { mutableStateOf(SettingsTab.SESSION) }
    var showNewPresetDialog by remember { mutableStateOf(false) }
    var showRenamePresetDialog by remember { mutableStateOf(false) }
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var reminderTextDraft by remember(prefs.reminderMessage) { mutableStateOf(prefs.reminderMessage) }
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

    // Refresh DND & Live Updates permission status whenever returning from Android System Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshDndPermission()
                onRefreshHealthConnectStatus()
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
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
            ) {
                // Clean two-tab switcher separating per-preset Session setup from App-wide settings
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
                            onClick = { selectedTab = SettingsTab.SESSION },
                            testTag = "settings_tab_session",
                            modifier = Modifier.weight(1f),
                        )
                        SettingsTabButton(
                            label = "App",
                            selected = selectedTab == SettingsTab.APP,
                            onClick = {
                                onStopPreviewAmbient()
                                selectedTab = SettingsTab.APP
                            },
                            testTag = "settings_tab_app",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (selectedTab == SettingsTab.SESSION) {
                        if (uiState.timer.isActiveSession) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("active_session_settings_notice"),
                                ) {
                                    Text(
                                        text = "Session in progress — profile changes will apply to your next session.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                        // 1. Session Presets & Duration
                        item {
                            SettingsSectionCard(title = "SESSION PROFILES") {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    uiState.presets.forEach { item ->
                                        FilterChip(
                                            selected = item.id == preset.id,
                                            onClick = { onSelectPreset(item.id) },
                                            label = {
                                                Text(
                                                    if (item.isFreeSit) "${item.name} · Free"
                                                    else "${item.name} · ${item.durationSec / 60}m"
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                                            ),
                                        )
                                    }
                                    FilterChip(
                                        selected = false,
                                        onClick = { showNewPresetDialog = true },
                                        label = { Text("New") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Add,
                                                contentDescription = stringResource(R.string.cd_add_preset),
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        modifier = Modifier.testTag("add_preset_chip"),
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(
                                        onClick = { showRenamePresetDialog = true },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                        modifier = Modifier.testTag("rename_preset_button"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Edit,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Rename",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    if (uiState.presets.size > 1) {
                                        TextButton(
                                            onClick = { onDeletePreset(preset.id) },
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                            modifier = Modifier.testTag("delete_preset_button"),
                                        ) {
                                            Icon(
                                                Icons.Outlined.Delete,
                                                contentDescription = stringResource(R.string.cd_delete_preset),
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Delete \"${preset.name}\"",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }

                                SectionDivider()

                                Text(
                                    text = "Default Duration",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Saved to \"${preset.name}\". Changes apply each time you select this profile.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilterChip(
                                        selected = preset.isFreeSit,
                                        onClick = { onUpdatePreset(preset.copy(durationSec = 0)) },
                                        label = { Text("Free") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.AllInclusive,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                                        ),
                                        modifier = Modifier.testTag("preset_duration_free"),
                                    )
                                    listOf(5, 10, 15, 20, 30, 45, 60).forEach { mins ->
                                        FilterChip(
                                            selected = preset.durationSec == mins * 60,
                                            onClick = { onUpdatePreset(preset.copy(durationSec = mins * 60)) },
                                            label = { Text("${mins}m") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                                            ),
                                            modifier = Modifier.testTag("preset_duration_${mins}m"),
                                        )
                                    }
                                }
                                if (!preset.isFreeSit) {
                                    val curMins = (preset.durationSec / 60).coerceIn(1, 180)
                                    val dec5Cd = stringResource(R.string.cd_decrease_5_min)
                                    val inc5Cd = stringResource(R.string.cd_increase_5_min)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        TextButton(
                                            onClick = {
                                                val next = (curMins - 5).coerceAtLeast(1)
                                                onUpdatePreset(preset.copy(durationSec = next * 60))
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .semantics { contentDescription = dec5Cd },
                                        ) { Text("-5") }
                                        IconButton(
                                            onClick = {
                                                val next = (curMins - 1).coerceAtLeast(1)
                                                onUpdatePreset(preset.copy(durationSec = next * 60))
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease 1 minute")
                                        }
                                        Text(
                                            text = "$curMins min",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                        )
                                        IconButton(
                                            onClick = {
                                                val next = (curMins + 1).coerceAtMost(180)
                                                onUpdatePreset(preset.copy(durationSec = next * 60))
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Increase 1 minute")
                                        }
                                        TextButton(
                                            onClick = {
                                                val next = (curMins + 5).coerceAtMost(180)
                                                onUpdatePreset(preset.copy(durationSec = next * 60))
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .semantics { contentDescription = inc5Cd },
                                        ) { Text("+5") }
                                    }
                                }
                            }
                        }

                // 2. Warm-up Delay & Starting / Ending Bells
                item {
                    SettingsSectionCard(title = "PREPARATION & BELLS") {
                        Text(
                            text = "Warm-up Delay",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Countdown before the starting bell so you can settle in.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val warmupOptions = listOf(0, 5, 10, 15, 30)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            warmupOptions.forEach { sec ->
                                FilterChip(
                                    selected = preset.warmupSec == sec,
                                    onClick = { onUpdatePreset(preset.copy(warmupSec = sec)) },
                                    label = { Text(if (sec == 0) "None" else "${sec}s") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier.testTag("warmup_chip_${sec}s"),
                                )
                            }
                        }

                        SectionDivider()

                        BellSelectorGroup(
                            label = "Starting Bell",
                            selected = preset.startBellEnum,
                            onSelect = { bell ->
                                onUpdatePreset(preset.copy(startBell = bell.id))
                                onPreviewBell(bell)
                            },
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Starting Bell Strikes",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 3).forEach { count ->
                                FilterChip(
                                    selected = preset.startBellStrikes == count,
                                    onClick = {
                                        onUpdatePreset(preset.copy(startBellStrikes = count))
                                    },
                                    label = { Text(if (count == 1) "1 strike" else "$count strikes") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier.testTag("start_strikes_${count}"),
                                )
                            }
                        }

                        SectionDivider()

                        BellSelectorGroup(
                            label = "Ending Bell",
                            selected = preset.endBellEnum,
                            onSelect = { bell ->
                                onUpdatePreset(preset.copy(endBell = bell.id))
                                onPreviewBell(bell)
                            },
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Ending Bell Strikes",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 3).forEach { count ->
                                FilterChip(
                                    selected = preset.endBellStrikes == count,
                                    onClick = {
                                        onUpdatePreset(preset.copy(endBellStrikes = count))
                                    },
                                    label = { Text(if (count == 1) "1 strike" else "$count strikes") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier.testTag("end_strikes_${count}"),
                                )
                            }
                        }

                        if (preset.startBellStrikes > 1 || preset.endBellStrikes > 1) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Strike Interval",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Pause between repeated strikes (e.g. for bowing between bells).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                val previewSound = if (preset.endBellStrikes > 1 && preset.endBellEnum != BellSound.NONE) {
                                    preset.endBellEnum
                                } else if (preset.startBellStrikes > 1 && preset.startBellEnum != BellSound.NONE) {
                                    preset.startBellEnum
                                } else {
                                    BellSound.TIBETAN_BOWL
                                }
                                TextButton(
                                    onClick = {
                                        onPreviewBellStrikes(previewSound, 2, preset.bellStrikeIntervalSec)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.testTag("test_strike_interval_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Test")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(0, 5, 8, 10, 15, 20).forEach { sec ->
                                    FilterChip(
                                        selected = preset.bellStrikeIntervalSec == sec,
                                        onClick = {
                                            onUpdatePreset(preset.copy(bellStrikeIntervalSec = sec))
                                        },
                                        label = { Text(if (sec == 0) "Default" else "${sec}s") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                                        ),
                                        modifier = Modifier.testTag("strike_interval_${sec}s"),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                IconButton(
                                    onClick = {
                                        val next = if (preset.bellStrikeIntervalSec <= 1) {
                                            0
                                        } else {
                                            preset.bellStrikeIntervalSec - 1
                                        }
                                        onUpdatePreset(preset.copy(bellStrikeIntervalSec = next))
                                    },
                                    enabled = preset.bellStrikeIntervalSec > 0,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("strike_interval_dec"),
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease strike interval")
                                }
                                val naturalSec = AcousticAudioEngine.computeStrikeSpacingMs(
                                    sound = if (preset.endBellStrikes > 1) preset.endBellEnum else preset.startBellEnum,
                                    strikeIntervalSec = 0,
                                ) / 1000.0
                                Text(
                                    text = if (preset.bellStrikeIntervalSec == 0) {
                                        "Default (%.1fs)".format(naturalSec)
                                    } else {
                                        "${preset.bellStrikeIntervalSec} sec between strikes"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                                IconButton(
                                    onClick = {
                                        val next = if (preset.bellStrikeIntervalSec == 0) {
                                            4
                                        } else {
                                            (preset.bellStrikeIntervalSec + 1)
                                                .coerceAtMost(AcousticAudioEngine.MAX_STRIKE_INTERVAL_SEC)
                                        }
                                        onUpdatePreset(preset.copy(bellStrikeIntervalSec = next))
                                    },
                                    enabled = preset.bellStrikeIntervalSec < AcousticAudioEngine.MAX_STRIKE_INTERVAL_SEC,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("strike_interval_inc"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase strike interval")
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Choose 2 or 3 strikes above to customize the pause between strikes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        SectionDivider()

                        Text(
                            text = "Bell Volume",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Independent from your ambient volume so chimes stay gentle.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Slider(
                                value = prefs.bellVolume,
                                onValueChange = onSetBellVolume,
                                onValueChangeFinished = {
                                    val previewSound = if (preset.startBellEnum != BellSound.NONE) {
                                        preset.startBellEnum
                                    } else {
                                        preset.endBellEnum
                                    }
                                    if (previewSound != BellSound.NONE) {
                                        onPreviewBell(previewSound)
                                    }
                                },
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics {
                                        contentDescription = "Bell volume"
                                        stateDescription = "${(prefs.bellVolume * 100).toInt()} percent"
                                    }
                                    .testTag("bell_volume_slider"),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "${(prefs.bellVolume * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // 3. Interval Bells
                item {
                    SettingsSectionCard(title = "INTERVAL BELLS") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IntervalMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = preset.intervalModeEnum == mode,
                                    onClick = {
                                        onUpdatePreset(preset.copy(intervalMode = mode.id))
                                    },
                                    label = { Text(mode.displayName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    ),
                                )
                            }
                        }

                        if (preset.isFreeSit &&
                            (preset.intervalModeEnum == IntervalMode.HALFWAY ||
                                preset.intervalModeEnum == IntervalMode.QUARTERS)
                        ) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Percentage milestones apply to timed sessions. Select Fixed Interval or Random Bells for chimes during an Open Session.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (preset.intervalModeEnum == IntervalMode.FIXED ||
                            preset.intervalModeEnum == IntervalMode.RANDOM
                        ) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (preset.intervalModeEnum == IntervalMode.RANDOM) {
                                    "Approximate Average Spacing"
                                } else {
                                    "Chime Every"
                                },
                                style = MaterialTheme.typography.titleSmall,
                            )
                            if (preset.intervalModeEnum == IntervalMode.RANDOM) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Chimes ring at gentle, unpredictable moments so you stay present instead of counting down.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            val intervalsMin = listOf(1, 2, 5, 10, 15)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                intervalsMin.forEach { mins ->
                                    FilterChip(
                                        selected = preset.intervalSec == mins * 60,
                                        onClick = {
                                            onUpdatePreset(preset.copy(intervalSec = mins * 60))
                                        },
                                        label = { Text("${mins}m") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                        ),
                                    )
                                }
                            }
                        }

                        if (preset.intervalModeEnum != IntervalMode.OFF) {
                            SectionDivider()
                            BellSelectorGroup(
                                label = "Interval Chime Sound",
                                selected = preset.intervalBellEnum,
                                onSelect = { bell ->
                                    onUpdatePreset(preset.copy(intervalBell = bell.id))
                                    onPreviewBell(bell)
                                },
                            )
                        }
                    }
                }

                // 3b. Multi-Stage Session Sequence
                item {
                    SettingsSectionCard(title = "MULTI-STAGE SESSION") {
                        MultiStageEditorContent(
                            preset = preset,
                            onUpdatePreset = onUpdatePreset,
                        )
                    }
                }

                // 4. Background Ambient Audio
                item {
                    SettingsSectionCard(title = "AMBIENT SOUNDSCAPE") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AmbientSound.entries.forEach { ambient ->
                                FilterChip(
                                    selected = preset.ambientSoundEnum == ambient,
                                    onClick = {
                                        onUpdatePreset(preset.copy(ambientSound = ambient.id))
                                        if (ambient == AmbientSound.SILENCE) {
                                            onStopPreviewAmbient()
                                        } else {
                                            onPreviewAmbient(ambient)
                                        }
                                    },
                                    label = { Text(ambient.displayName) },
                                    leadingIcon = if (preset.ambientSoundEnum == ambient && ambient != AmbientSound.SILENCE) {
                                        {
                                            Icon(
                                                Icons.Rounded.GraphicEq,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                    ),
                                    modifier = Modifier.testTag("ambient_chip_${ambient.id}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Slider(
                                value = prefs.ambientVolume,
                                onValueChange = onSetAmbientVolume,
                                onValueChangeFinished = {
                                    if (preset.ambientSoundEnum != AmbientSound.SILENCE) {
                                        onPreviewAmbient(preset.ambientSoundEnum)
                                    }
                                },
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.secondary,
                                    activeTrackColor = MaterialTheme.colorScheme.secondary,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics {
                                        contentDescription = "Ambient volume"
                                        stateDescription = "${(prefs.ambientVolume * 100).toInt()} percent"
                                    }
                                    .testTag("ambient_volume_slider"),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "${(prefs.ambientVolume * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        }
                    }

                        // 4b. Per-Session Behavior Overrides (saved directly on this profile)
                        item {
                            SettingsSectionCard(title = "SESSION BEHAVIOR") {
                                Text(
                                    text = if (preset.hasBehaviorOverrides) {
                                        "Custom settings saved for \"${preset.name}\". You can also quick-toggle these on the timer screen."
                                    } else {
                                        "Currently inheriting your App defaults. Toggle here or from the timer screen to customize \"${preset.name}\"."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(14.dp))

                                val sessionDnd = preset.effectiveAutoDnd(prefs.autoDndEnabled)
                                SettingsSwitchRow(
                                    title = "Auto Do Not Disturb",
                                    subtitle = if (uiState.hasDndPermission) {
                                        if (preset.autoDnd != null) "Custom for ${preset.name}" else "Using App default"
                                    } else {
                                        "Requires Android Do Not Disturb access."
                                    },
                                    checked = sessionDnd && uiState.hasDndPermission,
                                    onCheckedChange = { wantEnabled ->
                                        if (wantEnabled && !uiState.hasDndPermission) {
                                            context.startActivity(
                                                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                            )
                                        } else {
                                            onUpdatePreset(preset.copy(autoDnd = wantEnabled))
                                        }
                                    },
                                    testTag = "session_toggle_auto_dnd",
                                )

                                if (!preset.isFreeSit) {
                                    SectionDivider()
                                    val sessionOvertime = preset.effectiveOvertime(prefs.overtimeEnabled)
                                    SettingsSwitchRow(
                                        title = "Overtime / Continue Past Bell",
                                        subtitle = if (preset.overtimeEnabled != null) {
                                            "Custom for ${preset.name}"
                                        } else {
                                            "Using App default"
                                        },
                                        checked = sessionOvertime,
                                        onCheckedChange = { enabled ->
                                            onUpdatePreset(preset.copy(overtimeEnabled = enabled))
                                        },
                                        testTag = "session_toggle_overtime",
                                    )
                                }

                                SectionDivider()

                                val sessionAwake = preset.effectiveKeepScreenAwake(prefs.keepScreenAwake)
                                SettingsSwitchRow(
                                    title = "Keep Screen Dimly Awake",
                                    subtitle = if (preset.keepScreenAwake != null) {
                                        "Custom for ${preset.name}"
                                    } else {
                                        "Using App default"
                                    },
                                    checked = sessionAwake,
                                    onCheckedChange = { enabled ->
                                        onUpdatePreset(preset.copy(keepScreenAwake = enabled))
                                    },
                                    testTag = "session_toggle_keep_awake",
                                )

                                if (preset.hasBehaviorOverrides) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    TextButton(
                                        onClick = { onResetPresetBehaviorOverrides(preset) },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                        modifier = Modifier.testTag("reset_session_behavior_button"),
                                    ) {
                                        Text(
                                            text = "Reset to App defaults",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // 5. System & Hardware Behavior (App-wide defaults)
                        item {
                            SettingsSectionCard(title = "SYSTEM & DISPLAY") {
                        SettingsSwitchRow(
                            title = "Auto Do Not Disturb",
                            subtitle = if (uiState.hasDndPermission) {
                                "Default for sessions. Can be toggled per profile on the timer screen."
                            } else {
                                "Requires Android Do Not Disturb access."
                            },
                            checked = prefs.autoDndEnabled && uiState.hasDndPermission,
                            onCheckedChange = { wantEnabled ->
                                if (wantEnabled && !uiState.hasDndPermission) {
                                    context.startActivity(
                                        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                    )
                                } else {
                                    onSetAutoDnd(wantEnabled)
                                }
                            },
                            testTag = "toggle_auto_dnd",
                        )

                        if (!uiState.hasDndPermission) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(
                                        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("grant_dnd_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.DoNotDisturbOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Grant DND Access")
                            }
                        }

                        SectionDivider()

                        SettingsSwitchRow(
                            title = "Pause on Calls & Audio",
                            subtitle = "Automatically pauses your session if a call or audio breaks through. Works cleanly alongside Auto DND.",
                            checked = prefs.pauseOnInterruption,
                            onCheckedChange = onSetPauseOnInterruption,
                            testTag = "toggle_pause_on_interruption",
                        )

                        SectionDivider()

                        SettingsSwitchRow(
                            title = "Overtime / Continue Past Bell",
                            subtitle = "Default for timed sessions. Quietly counts upward after the ending bell (can be toggled per profile).",
                            checked = prefs.overtimeEnabled,
                            onCheckedChange = onSetOvertimeEnabled,
                            testTag = "toggle_overtime",
                        )

                        SectionDivider()

                        SettingsSwitchRow(
                            title = "Keep Screen Dimly Awake",
                            subtitle = "Default for sessions. Yields to lower adaptive brightness in dark rooms (can be toggled per profile).",
                            checked = prefs.keepScreenAwake,
                            onCheckedChange = onSetKeepScreenAwake,
                            testTag = "toggle_wake_lock",
                        )

                        SectionDivider()

                        SettingsSwitchRow(
                            title = "Always-On Display Timer",
                            subtitle = "Shows a silent live countdown or elapsed clock on your Lock Screen and Always-On Display if the screen sleeps.",
                            checked = prefs.aodTimerEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        aodNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        return@SettingsSwitchRow
                                    }
                                }
                                onSetAodTimerEnabled(enabled)
                            },
                            testTag = "toggle_aod_timer",
                        )

                        if (prefs.aodTimerEnabled && Build.VERSION.SDK_INT >= 36 && !canPostPromoted) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    val promotedIntent = Intent("android.settings.MANAGE_APP_PROMOTED_NOTIFICATIONS").apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                    val fallbackIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                    runCatching {
                                        if (promotedIntent.resolveActivity(context.packageManager) != null) {
                                            context.startActivity(promotedIntent)
                                        } else {
                                            context.startActivity(fallbackIntent)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("enable_live_updates_button"),
                            ) {
                                Icon(
                                    Icons.Outlined.Notifications,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Enable Live Updates on AOD")
                            }
                        }

                        SectionDivider()

                        SettingsSwitchRow(
                            title = "Vibration Fallback",
                            subtitle = "Gentle haptic pulse alongside or in place of bells.",
                            checked = prefs.vibrationFallback,
                            onCheckedChange = onSetVibrationFallback,
                            testTag = "toggle_vibration",
                        )

                        SectionDivider()

                        SettingsSwitchRow(
                            title = "Visual Bell Pulse",
                            subtitle = "Soft warm glow around the timer when bells ring — helpful for silent practice or hearing accessibility.",
                            checked = prefs.visualBellCue,
                            onCheckedChange = onSetVisualBellCue,
                            testTag = "toggle_visual_bell_cue",
                        )

                        SectionDivider()

                        SettingsSwitchRow(
                            title = "High-Visibility Mode",
                            subtitle = "Thicker clock digits, higher contrast, cleaner quote font, and clear button labels — ideal for meditating without glasses.",
                            checked = prefs.highVisibilityMode,
                            onCheckedChange = onSetHighVisibilityMode,
                            testTag = "toggle_high_visibility",
                        )

                        SectionDivider()

                        SettingsSwitchRow(
                            title = "Pure Black OLED Background",
                            subtitle = if (prefs.pureBlackBackground) "#000000 true black" else "#121212 deep charcoal (softer for astigmatism)",
                            checked = prefs.pureBlackBackground,
                            onCheckedChange = onSetPureBlackBackground,
                            testTag = "toggle_pure_black",
                        )

                        SectionDivider()

                        SettingsSwitchRow(
                            title = "Breath-Pacing Halo",
                            subtitle = "Silent visual breathing ring during settle-in and active sessions.",
                            checked = prefs.breathPacerEnabled,
                            onCheckedChange = onSetBreathPacerEnabled,
                            testTag = "toggle_breath_pacer",
                        )

                        if (prefs.breathPacerEnabled) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val cadences = listOf(
                                Triple(4, 6, "4s / 6s Calm"),
                                Triple(4, 4, "4s / 4s Even"),
                                Triple(5, 7, "5s / 7s Deep"),
                                Triple(4, 8, "4s / 8s Unwind"),
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                cadences.forEach { (inhale, exhale, label) ->
                                    FilterChip(
                                        selected = prefs.breathInhaleSec == inhale && prefs.breathExhaleSec == exhale,
                                        onClick = { onSetBreathCadence(inhale, exhale) },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                        ),
                                        modifier = Modifier.testTag("breath_cadence_${inhale}_${exhale}"),
                                    )
                                }
                            }
                        }

                        SectionDivider()

                        SettingsSwitchRow(
                            title = "Hide Streak Counters",
                            subtitle = "Compassionate tracking — replaces streak flames with calm weekly and monthly consistency.",
                            checked = prefs.hideStreak,
                            onCheckedChange = onSetHideStreak,
                            testTag = "toggle_hide_streak",
                        )

                        SectionDivider()

                        SettingsSwitchRow(
                            title = "Eyes-Closed & Walking Controls",
                            subtitle = "During active sessions, press Volume Up to strike a bell, or Volume Down / double-tap the dial to pause or resume.",
                            checked = prefs.volumeKeyControls,
                            onCheckedChange = onSetVolumeKeyControls,
                            testTag = "toggle_volume_key_controls",
                        )
                    }
                }

                // 5a. Contemplative Quotes Traditions (multi-select)
                item {
                    val highVis = LocalHighVisibilityMode.current
                    val fontScale = LocalDensity.current.fontScale
                    val cleanSansQuote = highVis || fontScale >= 1.3f
                    val selectedTraditions = prefs.quoteTraditions
                    var sampleOffset by remember(selectedTraditions) { mutableIntStateOf(0) }
                    val blendedQuotes = remember(selectedTraditions) {
                        ContemplativeQuotes.quotesFor(selectedTraditions)
                    }
                    val sampleQuote = remember(selectedTraditions, sampleOffset) {
                        ContemplativeQuotes.sampleQuote(selectedTraditions, offset = sampleOffset)
                    }
                    val allSelected = selectedTraditions.size == QuoteTradition.selectableTraditions.size
                    val noneSelected = selectedTraditions.isEmpty()

                    SettingsSectionCard(title = "CONTEMPLATIVE QUOTES") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ContemplativeQuotes.selectionTitle(selectedTraditions),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${ContemplativeQuotes.selectionSubtitle(selectedTraditions)}. Select one or more to blend on your timer and widgets.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            QuoteTradition.selectableTraditions.forEach { tradition ->
                                val isSelected = tradition in selectedTraditions
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onToggleQuoteTradition(tradition) },
                                    label = { Text(tradition.shortName) },
                                    leadingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier.testTag("quote_tradition_${tradition.id}"),
                                )
                            }

                            FilterChip(
                                selected = allSelected,
                                onClick = { onToggleQuoteTradition(QuoteTradition.ALL) },
                                label = { Text(QuoteTradition.ALL.shortName) },
                                leadingIcon = if (allSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                                        )
                                    }
                                } else {
                                    null
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.secondary,
                                ),
                                modifier = Modifier.testTag("quote_tradition_${QuoteTradition.ALL.id}"),
                            )

                            FilterChip(
                                selected = noneSelected,
                                onClick = { onToggleQuoteTradition(QuoteTradition.NONE) },
                                label = { Text(QuoteTradition.NONE.shortName) },
                                leadingIcon = if (noneSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                                        )
                                    }
                                } else {
                                    null
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.secondary,
                                ),
                                modifier = Modifier.testTag("quote_tradition_${QuoteTradition.NONE.id}"),
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                if (sampleQuote != null) {
                                    Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                                        Text(
                                            text = "“${sampleQuote.text}”",
                                            style = if (cleanSansQuote) {
                                                MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = FontFamily.SansSerif,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            } else {
                                                MaterialTheme.typography.bodyLarge.copy(
                                                    fontFamily = CormorantFontFamily,
                                                    fontStyle = FontStyle.Italic,
                                                    fontSize = 17.sp,
                                                    lineHeight = 22.sp,
                                                )
                                            },
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "— ${sampleQuote.source}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    if (blendedQuotes.size > 1) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        TextButton(
                                            onClick = { sampleOffset += 1 },
                                            modifier = Modifier
                                                .align(Alignment.End)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("settings_next_sample_quote_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Next sample", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Quotes are turned off. Your timer screen and widgets will remain completely quote-free.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // 5b. Daily Goal & Home Screen Widgets
                item {
                    val canPinWidgets = remember(context) {
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                            AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
                    }
                    SettingsSectionCard(title = "DAILY GOAL & WIDGETS") {
                        Text(
                            text = "Daily Practice Goal",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Used by your home screen widgets and daily reminders to track today's practice goal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val goalOptions = listOf(1, 5, 10, 15, 20, 30, 45, 60)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            goalOptions.forEach { mins ->
                                FilterChip(
                                    selected = prefs.dailyGoalMinutes == mins,
                                    onClick = { onSetDailyGoalMinutes(mins) },
                                    label = { Text(if (mins == 1) "Any session" else "${mins}m") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier.testTag("daily_goal_chip_${mins}m"),
                                )
                            }
                        }

                        SectionDivider()

                        Text(
                            text = "Home Screen Widgets",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Choose a minimal 1×1 streak & goal square or a larger contemplative quote card. Both widgets resize and can be customized anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (canPinWidgets && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val manager = AppWidgetManager.getInstance(context)
                                        manager.requestPinAppWidget(
                                            ComponentName(context, StillnessCompactWidgetProvider::class.java),
                                            null,
                                            null,
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pin_compact_widget_button"),
                                ) {
                                    Icon(
                                        Icons.Rounded.Widgets,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add 1×1")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val manager = AppWidgetManager.getInstance(context)
                                        manager.requestPinAppWidget(
                                            ComponentName(context, StillnessQuoteWidgetProvider::class.java),
                                            null,
                                            null,
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pin_quote_widget_button"),
                                ) {
                                    Icon(
                                        Icons.Rounded.Widgets,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Quote")
                                }
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    val statusBarManager =
                                        context.getSystemService(StatusBarManager::class.java)
                                    statusBarManager?.requestAddTileService(
                                        ComponentName(context, StillnessTileService::class.java),
                                        context.getString(R.string.qs_tile_label),
                                        AndroidIcon.createWithResource(context, R.drawable.ic_qs_stillness),
                                        context.mainExecutor,
                                        {},
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_qs_tile_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Quick Settings Tile")
                            }
                        }
                    }
                }

                // 6. Daily Reminder
                item {
                    SettingsSectionCard(title = "DAILY REMINDER") {
                        SettingsSwitchRow(
                            title = "Practice Reminder",
                            subtitle = if (prefs.reminderSkipIfGoalMet) {
                                "Single daily notification, skipped automatically once today's practice goal is met."
                            } else {
                                "Single daily notification at your chosen time every day."
                            },
                            checked = prefs.reminderEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        return@SettingsSwitchRow
                                    }
                                }
                                onSetReminderEnabled(enabled)
                            },
                            testTag = "toggle_daily_reminder",
                        )

                        if (prefs.reminderEnabled) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showTimePickerDialog = true }
                                    .testTag("reminder_time_row"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = "Reminder Time",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                    Text(
                                        text = formatReminderTime(prefs.reminderHour, prefs.reminderMinute, is24HourFormat),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            SettingsSwitchRow(
                                title = "Skip once daily goal is met",
                                subtitle = if (prefs.reminderSkipIfGoalMet) {
                                    "Quiet when you've already reached today's goal (${if (prefs.dailyGoalMinutes <= 1) "any session" else "${prefs.dailyGoalMinutes}m"})."
                                } else {
                                    "Reminds daily even after today's goal is completed."
                                },
                                checked = prefs.reminderSkipIfGoalMet,
                                onCheckedChange = onSetReminderSkipIfGoalMet,
                                testTag = "toggle_reminder_skip_goal",
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = reminderTextDraft,
                                onValueChange = {
                                    reminderTextDraft = it
                                    onSetReminderMessage(it)
                                },
                                label = { Text("Reminder text") },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.Notifications,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reminder_message_input"),
                            )
                        }
                    }
                }

                // 6b. On-Device Health Connect Sync (API 26+)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    item {
                        HealthConnectSettingsCard(
                            enabled = prefs.healthConnectEnabled,
                            status = uiState.healthConnectStatus,
                            sessionCount = uiState.sessions.size,
                            onSetEnabled = onSetHealthConnectEnabled,
                            onRefreshStatus = onRefreshHealthConnectStatus,
                            onSyncPastSessions = onSyncAllToHealthConnect,
                        )
                    }
                }

                // 7. Cloud & Local Backup
                item {
                    SettingsSectionCard(title = "DATA & BACKUP") {
                        Text(
                            text = "Automatic Android Backup is enabled for your session history, reflection notes, profiles, and settings when Google Backup is active on your device. You can also export or restore a portable JSON/CSV file anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { exportJsonLauncher.launch("quiesce_backup.json") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_json_button"),
                            ) {
                                Icon(
                                    Icons.Outlined.Upload,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export JSON")
                            }
                            OutlinedButton(
                                onClick = { exportCsvLauncher.launch("quiesce_history.csv") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_csv_button"),
                            ) {
                                Icon(
                                    Icons.Outlined.Upload,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export CSV")
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                importLauncher.launch(
                                    arrayOf("application/json", "text/csv", "text/comma-separated-values", "text/plain", "*/*")
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("import_backup_button"),
                        ) {
                            Icon(
                                Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Import JSON or CSV Backup")
                        }
                    }
                }

                // 8. Revisit Initial Setup
                item {
                    OutlinedButton(
                        onClick = {
                            onReplayOnboarding()
                            onNavigateBack()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("replay_onboarding_button"),
                    ) {
                        Text("Run Welcome Setup Again")
                    }
                }

                // Quiet brand colophon
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        QuiesceBrandMark(
                            size = 30.dp,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Quiesce",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = CormorantFontFamily,
                                fontSize = 20.sp,
                            ),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "CONTEMPLATIVE TIMER · OFFLINE & PRIVATE",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        )
                    }
                }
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
}

@Composable
private fun SettingsTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            androidx.compose.ui.graphics.Color.Transparent
        },
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .semantics {
                this.selected = selected
                role = Role.Tab
            }
            .testTag(testTag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BellSelectorGroup(
    label: String,
    selected: BellSound,
    onSelect: (BellSound) -> Unit,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        text = "Tap any chime to select and preview.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(10.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BellSound.entries.forEach { bell ->
            FilterChip(
                selected = selected == bell,
                onClick = { onSelect(bell) },
                label = { Text(bell.displayName) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 14.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
    )
}

internal fun formatReminderTime(hour: Int, minute: Int, is24Hour: Boolean = false): String {
    if (is24Hour) {
        return "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    }
    val amPm = if (hour < 12) "AM" else "PM"
    val h12 = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return "%d:%02d %s".format(h12, minute, amPm)
}

@OptIn(ExperimentalMindfulnessSessionApi::class)
@RequiresApi(Build.VERSION_CODES.O)
@Composable
private fun HealthConnectSettingsCard(
    enabled: Boolean,
    status: HealthConnectStatus,
    sessionCount: Int,
    onSetEnabled: (Boolean) -> Unit,
    onRefreshStatus: () -> Unit,
    onSyncPastSessions: () -> Unit,
) {
    val permissions = remember {
        setOf(HealthPermission.getWritePermission(MindfulnessSessionRecord::class))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        onRefreshStatus()
        if (granted.containsAll(permissions)) {
            onSetEnabled(true)
        }
    }

    SettingsSectionCard(title = "HEALTH CONNECT") {
        when {
            status.availability == HealthConnectAvailability.UNAVAILABLE -> {
                Text(
                    text = "Health Connect is not installed or supported on this device. Your sessions remain safely stored locally in Quiesce.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            status.availability == HealthConnectAvailability.UPDATE_REQUIRED -> {
                Text(
                    text = "Update Health Connect on your device to optionally log meditation sessions to your on-device wellness journal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            !status.supportsMindfulness -> {
                Text(
                    text = "Your device's Health Connect version does not yet support Mindfulness records. Update Google Play system updates or Health Connect to enable syncing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> {
                val subtitle = when {
                    enabled && status.hasWritePermission ->
                        "Connected · Completed sessions are saved as on-device Mindfulness sessions."
                    enabled && !status.hasWritePermission ->
                        "Permission required in Health Connect to write Mindfulness sessions."
                    else ->
                        "Optionally write completed meditation sessions to Android Health Connect (write-only, fully on-device)."
                }

                SettingsSwitchRow(
                    title = "Sync to Health Connect",
                    subtitle = subtitle,
                    checked = enabled && status.hasWritePermission,
                    onCheckedChange = { wantEnabled ->
                        if (!wantEnabled) {
                            onSetEnabled(false)
                        } else if (status.hasWritePermission) {
                            onSetEnabled(true)
                        } else {
                            permissionLauncher.launch(permissions)
                        }
                    },
                    testTag = "toggle_health_connect",
                )

                if (enabled && !status.hasWritePermission) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { permissionLauncher.launch(permissions) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("grant_health_connect_button"),
                    ) {
                        Text("Grant Mindfulness Permission")
                    }
                } else if (enabled && status.hasWritePermission && sessionCount > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onSyncPastSessions,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("sync_health_connect_button"),
                    ) {
                        Text("Sync Past Sessions ($sessionCount)")
                    }
                }
            }
        }
    }
}

