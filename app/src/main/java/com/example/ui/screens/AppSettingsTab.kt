package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import com.example.ui.theme.AppIcons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.MindfulnessSessionRecord
import com.example.BuildConfig
import com.example.data.model.BellSound
import com.example.data.model.BreathCadence
import com.example.data.model.BreathPreset
import com.example.data.model.ConsistencyDisplayMode
import com.example.data.model.WatchBridgeMode
import java.util.Locale
import com.example.data.quotes.ContemplativeQuotes
import com.example.data.quotes.QuoteResolver
import com.example.data.quotes.QuoteTradition
import com.example.data.stats.StreakCalculator
import com.example.health.HealthConnectAvailability
import com.example.health.HealthConnectStatus
import com.example.reminder.ReminderScheduler
import com.example.service.WatchNotificationDiagnostics
import com.example.service.WatchNotificationHelper
import com.example.ui.StillnessUiState
import com.example.ui.components.DAILY_GOAL_PRESET_SECONDS
import com.example.ui.components.QuiesceBrandMark
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.LocalHighVisibilityMode
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.appSettingsItems(
    context: Context,
    uiState: StillnessUiState,
    is24HourFormat: Boolean,
    canPostPromoted: Boolean,
    watchDiagnostics: WatchNotificationDiagnostics,
    onRequestAodNotifPermission: () -> Unit,
    onRequestReminderNotifPermission: () -> Unit,
    onRequestMindfulnessBellNotifPermission: () -> Unit,
    onRequestWatchNotifPermission: (WatchPermissionAction) -> Unit,
    onOpenTimePicker: () -> Unit,
    onOpenCustomGoalDialog: () -> Unit,
    onLaunchExportJson: () -> Unit,
    onLaunchExportCsv: () -> Unit,
    onLaunchImportBackup: () -> Unit,
    onSetAutoDnd: (Boolean) -> Unit,
    onSetGentleBellOnset: (Boolean) -> Unit,
    onSetUseAlarmAudioStream: (Boolean) -> Unit,
    onSetOpenSessionWakeLockCapHours: (Int) -> Unit,
    onSetPauseOnInterruption: (Boolean) -> Unit,
    onSetOvertimeEnabled: (Boolean) -> Unit,
    onSetQuietPostSitClose: (Boolean) -> Unit,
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
    onNavigateQuoteSanctuary: () -> Unit,
    onSetVolumeKeyControls: (Boolean) -> Unit,
    onSetHealthConnectEnabled: (Boolean) -> Unit,
    onRefreshHealthConnectStatus: () -> Unit,
    onSyncAllToHealthConnect: () -> Unit,
    onSetDailyGoalSeconds: (Int) -> Unit,
    onSetReminderEnabled: (Boolean) -> Unit,
    onSetReminderMessage: (String) -> Unit,
    onSetReminderRoutineAnchor: (String) -> Unit,
    onSetReminderSkipIfGoalMet: (Boolean) -> Unit,
    onSetMindfulnessBellEnabled: (Boolean) -> Unit,
    onSetMindfulnessBellIntervalMin: (Int) -> Unit,
    onSetMindfulnessBellRandomMode: (Boolean, Int?) -> Unit,
    onSetMindfulnessBellWindow: (Int, Int) -> Unit,
    onSetMindfulnessBellSound: (BellSound) -> Unit,
    onPreviewBell: (BellSound) -> Unit,
    onReplayOnboarding: () -> Unit,
    onNavigateBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val prefs = uiState.preferences

    // 1. Practice & Global Session Defaults (Always Expanded)
    item(key = "app_practice_defaults") {
        SettingsSectionCard(title = "PRACTICE & DEFAULTS") {
            SettingsSwitchRow(
                title = "Auto Do Not Disturb",
                subtitle = if (uiState.hasDndPermission) {
                    "Silences notifications during sessions and restores your previous setting when finished."
                } else {
                    "Requires Android Do Not Disturb access."
                },
                checked = prefs.autoDndEnabled && uiState.hasDndPermission,
                onCheckedChange = { wantEnabled ->
                    if (wantEnabled && !uiState.hasDndPermission) {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                            )
                        }.onFailure {
                            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                        }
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
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                            )
                        }.onFailure {
                            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("grant_dnd_button"),
                ) {
                    Icon(
                        AppIcons.DoNotDisturbOn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Grant DND Access")
                }
            }

            SectionDivider()

            SettingsSwitchRow(
                title = "Silent / Vibe-Only Mode",
                subtitle = "Mutes bells and ambient soundscape and uses gentle haptic pulses instead — helpful in quiet or shared spaces.",
                checked = prefs.silentMode,
                onCheckedChange = onSetSilentMode,
                testTag = "toggle_silent_mode",
            )

            SectionDivider()

            SettingsSwitchRow(
                title = "Overtime / Continue Past Bell",
                subtitle = "Quietly counts upward after the ending bell on timed sessions so you can continue practicing.",
                checked = prefs.overtimeEnabled,
                onCheckedChange = onSetOvertimeEnabled,
                testTag = "toggle_overtime",
            )

            SectionDivider()

            SettingsSwitchRow(
                title = "Keep Screen Dimly Awake",
                subtitle = "Keeps the screen softly lit during sessions, yielding to lower adaptive brightness in dark rooms.",
                checked = prefs.keepScreenAwake,
                onCheckedChange = onSetKeepScreenAwake,
                testTag = "toggle_wake_lock",
            )

            SectionDivider()

            SettingsSwitchRow(
                title = "Quiet Post-Sit Close",
                subtitle = "Logs completed sits silently and returns straight to the calm timer canvas without a post-sit reflection screen.",
                checked = prefs.quietPostSitClose,
                onCheckedChange = onSetQuietPostSitClose,
                testTag = "toggle_quiet_post_sit_close",
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Auto DND, Overtime, and Keep Screen Awake can also be customized per profile in Session Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // 1b. Audio & Timer Reliability (auto-expands if Battery Optimization needs attention)
    item(key = "app_audio_reliability") {
        val onsetPart = if (prefs.gentleBellOnset) "Gentle onset" else "Instant onset"
        val streamPart = if (prefs.useAlarmAudioStream) "Alarm stream" else "Media stream"
        val capPart = "${prefs.openSessionWakeLockCapHours}h cap"
        val batteryPart = if (uiState.isBatteryOptimizationIgnored) "Unrestricted" else "Battery check"

        CollapsibleSettingsSectionCard(
            title = "AUDIO & TIMER RELIABILITY",
            summary = "$onsetPart · $streamPart · $capPart · $batteryPart",
            headerTestTag = "section_audio_reliability_header",
            initiallyExpanded = !uiState.isBatteryOptimizationIgnored,
        ) {
            SettingsSwitchRow(
                title = "Gentle Bell Onset",
                subtitle = "Applies a soft 32–55 ms acoustic fade-in on opening and closing bells to prevent abrupt startle reflexes.",
                checked = prefs.gentleBellOnset,
                onCheckedChange = onSetGentleBellOnset,
                testTag = "toggle_gentle_bell_onset",
            )

            SectionDivider()

            SettingsSwitchRow(
                title = "Play Bells on Alarm Stream",
                subtitle = "Routes bells through Android's Alarm channel so chimes still ring when Media volume is muted. Note: Android adjusts Alarm and Media (ambient) volumes independently.",
                checked = prefs.useAlarmAudioStream,
                onCheckedChange = onSetUseAlarmAudioStream,
                testTag = "toggle_alarm_audio_stream",
            )

            SectionDivider()

            Text(
                text = "Open Session Safety Cap",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Maximum time background WakeLock stays active during Open Sessions or Overtime to protect overnight battery.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(2, 4, 6, 8).forEach { hours ->
                    FilterChip(
                        selected = prefs.openSessionWakeLockCapHours == hours,
                        onClick = { onSetOpenSessionWakeLockCapHours(hours) },
                        label = { Text("${hours}h") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.testTag("wakelock_cap_${hours}h"),
                    )
                }
            }

            SectionDivider()

            Text(
                text = "Background Timer Reliability",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (uiState.isBatteryOptimizationIgnored) {
                    "Unrestricted — protected from Android Doze throttling during long locked-screen sits."
                } else {
                    "Battery optimization is active. Setting Quiesce to Unrestricted in Android Battery Settings helps keep long locked-screen bells punctual."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        )
                    }.onFailure {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                )
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("battery_reliability_check_button"),
            ) {
                Text(
                    if (uiState.isBatteryOptimizationIgnored) {
                        "Battery Settings (Unrestricted)"
                    } else {
                        "Open Battery Settings"
                    }
                )
            }
        }
    }

    // 2. Display & Accessibility (Always Expanded)
    item(key = "app_display_accessibility") {
        SettingsSectionCard(title = "DISPLAY & ACCESSIBILITY") {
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
                title = "Visual Bell Pulse",
                subtitle = "Soft warm glow around the timer when bells ring — helpful for silent practice or hearing accessibility.",
                checked = prefs.visualBellCue,
                onCheckedChange = onSetVisualBellCue,
                testTag = "toggle_visual_bell_cue",
            )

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
                title = "Breath-Pacing Halo",
                subtitle = "Silent visual breathing ring and optional eyes-closed haptic cues during settle-in and active sessions.",
                checked = prefs.breathPacerEnabled,
                onCheckedChange = onSetBreathPacerEnabled,
                testTag = "toggle_breath_pacer",
            )

            val cadence = prefs.breathCadence
            var showAdvancedBreathConfig by remember { mutableStateOf(false) }

            if (!prefs.breathPacerEnabled) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    onClick = { showAdvancedBreathConfig = !showAdvancedBreathConfig },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("toggle_breath_advanced_config"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cadence & Haptic Pacing (${cadence.compactLabel})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Applies when enabled per profile or per stage",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = if (showAdvancedBreathConfig) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = if (showAdvancedBreathConfig) "Collapse breath cadence" else "Expand breath cadence",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            AnimatedVisibility(visible = prefs.breathPacerEnabled || showAdvancedBreathConfig) {
                var fineStepMode by remember { mutableStateOf(false) }
                val stepTenths = if (fineStepMode) 1 else 5
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BreathPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = cadence.matchingPreset == preset,
                                onClick = { onApplyBreathPreset(preset) },
                                label = { Text(preset.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                ),
                                modifier = Modifier.testTag("breath_preset_${preset.name.lowercase()}"),
                            )
                        }
                    }

                    cadence.matchingPreset?.let { matched ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = matched.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val bpmLabel = String.format(Locale.getDefault(), "%.1f", cadence.breathsPerMinute)
                        Text(
                            text = "Rhythm · ${cadence.compactLabel} (${BreathCadence.formatTenths(cadence.totalCycleTenths)} · $bpmLabel bpm)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        FilterChip(
                            selected = fineStepMode,
                            onClick = { fineStepMode = !fineStepMode },
                            label = { Text(if (fineStepMode) "0.1s step" else "0.5s step") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("breath_step_mode_chip"),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BreathPhaseStepperCell(
                            label = "Inhale",
                            tenths = cadence.safeInhaleTenths,
                            minTenths = BreathCadence.MIN_ACTIVE_TENTHS,
                            maxTenths = BreathCadence.MAX_PHASE_TENTHS,
                            stepTenths = stepTenths,
                            onChange = { next ->
                                onSetBreathCadence(cadence.copy(inhaleTenths = next))
                            },
                            testTagPrefix = "breath_inhale",
                            modifier = Modifier.weight(1f),
                        )
                        BreathPhaseStepperCell(
                            label = "Top-Up Inhale",
                            tenths = cadence.safeInhaleTopUpTenths,
                            minTenths = 0,
                            maxTenths = BreathCadence.MAX_TOP_UP_TENTHS,
                            stepTenths = stepTenths,
                            onChange = { next ->
                                onSetBreathCadence(cadence.copy(inhaleTopUpTenths = next))
                            },
                            testTagPrefix = "breath_top_up",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BreathPhaseStepperCell(
                            label = "Hold",
                            tenths = cadence.safeHoldInTenths,
                            minTenths = 0,
                            maxTenths = BreathCadence.MAX_PHASE_TENTHS,
                            stepTenths = stepTenths,
                            onChange = { next ->
                                onSetBreathCadence(cadence.copy(holdInTenths = next))
                            },
                            testTagPrefix = "breath_hold_in",
                            modifier = Modifier.weight(1f),
                        )
                        BreathPhaseStepperCell(
                            label = "Exhale",
                            tenths = cadence.safeExhaleTenths,
                            minTenths = BreathCadence.MIN_ACTIVE_TENTHS,
                            maxTenths = BreathCadence.MAX_PHASE_TENTHS,
                            stepTenths = stepTenths,
                            onChange = { next ->
                                onSetBreathCadence(cadence.copy(exhaleTenths = next))
                            },
                            testTagPrefix = "breath_exhale",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BreathPhaseStepperCell(
                            label = "Rest",
                            tenths = cadence.safeHoldOutTenths,
                            minTenths = 0,
                            maxTenths = BreathCadence.MAX_PHASE_TENTHS,
                            stepTenths = stepTenths,
                            onChange = { next ->
                                onSetBreathCadence(cadence.copy(holdOutTenths = next))
                            },
                            testTagPrefix = "breath_hold_out",
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    SettingsSwitchRow(
                        title = "Eyes-Closed Haptic Wave",
                        subtitle = "Amplitude-modulated tactile swell (with crisp 12 ms fallback) at each breath phase so you can pace pocketed or eyes-closed.",
                        checked = prefs.breathHapticCuesEnabled,
                        onCheckedChange = onSetBreathHapticCuesEnabled,
                        testTag = "toggle_breath_haptics",
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    SettingsSwitchRow(
                        title = "Soft Harmonic Breath Tone",
                        subtitle = "Warm 174 Hz acoustic swell following inhale and exhale for eyes-closed silence pacing without spoken voice.",
                        checked = prefs.breathHarmonicToneEnabled,
                        onCheckedChange = onSetBreathHarmonicToneEnabled,
                        testTag = "toggle_breath_harmonic_tone",
                    )
                }
            }

            SectionDivider()

            Text(
                text = "Consistency Display",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = prefs.consistencyDisplayMode.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ConsistencyDisplayMode.entries.forEach { mode ->
                    val isSelected = prefs.consistencyDisplayMode == mode
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSetConsistencyDisplayMode(mode) },
                        label = { Text(mode.displayName) },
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
                        modifier = Modifier.testTag("consistency_mode_${mode.id}"),
                    )
                }
            }

            if (prefs.consistencyDisplayMode == ConsistencyDisplayMode.PRESENCE_AND_GRACE) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Weekly Grace Days",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Emergency rest days per week before your weekly rhythm shifts (e.g., 1 grace day = 6 of 7 days).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0, 1, 2).forEach { days ->
                        FilterChip(
                            selected = prefs.weeklyGraceDays == days,
                            onClick = { onSetWeeklyGraceDays(days) },
                            label = {
                                Text(
                                    when (days) {
                                        0 -> "None (7/7)"
                                        1 -> "1 grace day (6/7)"
                                        else -> "2 grace days (5/7)"
                                    }
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary,
                            ),
                            modifier = Modifier.testTag("grace_days_$days"),
                        )
                    }
                }
            }
        }
    }

    // 3. Contemplative Quotes & Daily Goal (Always Expanded)
    item(key = "app_quotes_goal") {
        val highVis = LocalHighVisibilityMode.current
        val fontScale = LocalDensity.current.fontScale
        val cleanSansQuote = highVis || fontScale >= 1.3f
        val selectedTraditions = prefs.quoteTraditions
        var sampleOffset by remember(
            selectedTraditions,
            prefs.quoteSourceMode,
            prefs.pinnedQuoteKey,
            uiState.personalQuotes,
            prefs.favoriteBuiltInQuoteKeys,
        ) { mutableIntStateOf(0) }
        val activePool = remember(
            selectedTraditions,
            prefs.quoteSourceMode,
            uiState.personalQuotes,
            prefs.favoriteBuiltInQuoteKeys,
        ) {
            QuoteResolver.activeRotationPool(
                traditions = selectedTraditions,
                sourceMode = prefs.quoteSourceMode,
                personalQuotes = uiState.personalQuotes,
                favoriteBuiltInKeys = prefs.favoriteBuiltInQuoteKeys,
            )
        }
        val resolvedSample = remember(
            selectedTraditions,
            prefs.quoteSourceMode,
            uiState.personalQuotes,
            prefs.favoriteBuiltInQuoteKeys,
            prefs.pinnedQuoteKey,
            sampleOffset,
        ) {
            QuoteResolver.resolveDisplayQuote(
                traditions = selectedTraditions,
                sourceMode = prefs.quoteSourceMode,
                personalQuotes = uiState.personalQuotes,
                favoriteBuiltInKeys = prefs.favoriteBuiltInQuoteKeys,
                pinnedQuoteKey = prefs.pinnedQuoteKey,
                offset = sampleOffset,
            )
        }
        val allSelected = selectedTraditions.size == QuoteTradition.selectableTraditions.size
        val noneSelected = selectedTraditions.isEmpty()

        var traditionsExpanded by remember { mutableStateOf(false) }

        SettingsSectionCard(title = "QUOTES & DAILY GOAL") {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (traditionsExpanded) {
                            "Collapse quote traditions"
                        } else {
                            "Choose quote traditions"
                        },
                    ) { traditionsExpanded = !traditionsExpanded }
                    .semantics {
                        stateDescription = if (traditionsExpanded) "Expanded" else "Collapsed"
                    }
                    .testTag("toggle_quote_traditions_picker"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Quote Traditions · ${ContemplativeQuotes.selectionTitle(selectedTraditions)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${ContemplativeQuotes.selectionSubtitle(selectedTraditions)} · Tap to choose",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = if (traditionsExpanded) {
                            Icons.Rounded.KeyboardArrowUp
                        } else {
                            Icons.Rounded.KeyboardArrowDown
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            AnimatedVisibility(visible = traditionsExpanded) {
                FlowRow(
                    modifier = Modifier.padding(top = 12.dp),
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
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    if (resolvedSample != null) {
                        val sampleQuote = resolvedSample.quote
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
                                text = if (resolvedSample.isPinned) {
                                    "— ${sampleQuote.source} · Pinned"
                                } else {
                                    "— ${sampleQuote.source}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (!resolvedSample.isPinned && activePool.size > 1) {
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
            if (resolvedSample != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tip: long-press any quote on the timer screen to bookmark or pin it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            val favoriteCount = remember(prefs.favoriteBuiltInQuoteKeys, uiState.personalQuotes) {
                QuoteResolver.allFavorites(prefs.favoriteBuiltInQuoteKeys, uiState.personalQuotes).size
            }
            val personalCount = uiState.personalQuotes.size
            val sanctuaryHint = buildList {
                add(prefs.quoteSourceMode.displayName)
                if (favoriteCount > 0) add("$favoriteCount saved")
                if (personalCount > 0) add("$personalCount personal")
                if (!prefs.pinnedQuoteKey.isNullOrBlank()) add("1 pinned")
            }.joinToString(" · ")
            OutlinedButton(
                onClick = onNavigateQuoteSanctuary,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("open_quote_sanctuary_button"),
            ) {
                Icon(
                    imageVector = AppIcons.Bookmark,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Open Quote Sanctuary",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = sanctuaryHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SectionDivider()

            Text(
                text = "Daily Practice Goal",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Days reaching this goal are highlighted on your calendar and count toward your practice rhythm. Choose Any to count any logged session, or set a custom time.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            val isCustomGoal = prefs.dailyGoalSeconds !in DAILY_GOAL_PRESET_SECONDS
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DAILY_GOAL_PRESET_SECONDS.forEach { sec ->
                    FilterChip(
                        selected = prefs.dailyGoalSeconds == sec,
                        onClick = { onSetDailyGoalSeconds(sec) },
                        label = { Text(StreakCalculator.formatGoalShort(sec)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.testTag("daily_goal_chip_${sec}s"),
                    )
                }
                FilterChip(
                    selected = isCustomGoal,
                    onClick = onOpenCustomGoalDialog,
                    label = {
                        Text(
                            if (isCustomGoal) {
                                "Custom · ${StreakCalculator.formatGoalShort(prefs.dailyGoalSeconds)}"
                            } else {
                                "Custom"
                            }
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.testTag("daily_goal_chip_custom"),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Tip: Home screen widgets and a Quick Settings tile can be added anytime from Android's widget and tile pickers.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // 4. Reminders & Bell of Mindfulness (Collapsed by Default)
    item(key = "app_reminders_mindfulness_bell") {
        val latestReminderMessage by rememberUpdatedState(prefs.reminderMessage)
        val latestRoutineAnchor by rememberUpdatedState(prefs.reminderRoutineAnchor)
        val latestOnSetReminderMessage by rememberUpdatedState(onSetReminderMessage)
        val latestOnSetReminderRoutineAnchor by rememberUpdatedState(onSetReminderRoutineAnchor)
        var reminderTextDraft by remember { mutableStateOf(prefs.reminderMessage) }
        var routineAnchorDraft by remember { mutableStateOf(prefs.reminderRoutineAnchor) }
        var lastCommittedReminder by remember { mutableStateOf(prefs.reminderMessage) }
        var lastCommittedAnchor by remember { mutableStateOf(prefs.reminderRoutineAnchor) }
        LaunchedEffect(prefs.reminderMessage) {
            if (prefs.reminderMessage != lastCommittedReminder && reminderTextDraft == lastCommittedReminder) {
                reminderTextDraft = prefs.reminderMessage
            }
            lastCommittedReminder = prefs.reminderMessage
        }
        LaunchedEffect(prefs.reminderRoutineAnchor) {
            if (prefs.reminderRoutineAnchor != lastCommittedAnchor && routineAnchorDraft == lastCommittedAnchor) {
                routineAnchorDraft = prefs.reminderRoutineAnchor
            }
            lastCommittedAnchor = prefs.reminderRoutineAnchor
        }
        LaunchedEffect(reminderTextDraft) {
            val capped = reminderTextDraft.take(120)
            if (capped != latestReminderMessage) {
                delay(400L)
                if (capped != latestReminderMessage) {
                    lastCommittedReminder = capped
                    latestOnSetReminderMessage(capped)
                }
            }
        }
        LaunchedEffect(routineAnchorDraft) {
            val capped = routineAnchorDraft.take(80)
            if (capped != latestRoutineAnchor) {
                delay(400L)
                if (capped != latestRoutineAnchor) {
                    lastCommittedAnchor = capped
                    latestOnSetReminderRoutineAnchor(capped)
                }
            }
        }
        DisposableEffect(Unit) {
            onDispose {
                val cappedMsg = reminderTextDraft.take(120)
                if (cappedMsg != latestReminderMessage) {
                    latestOnSetReminderMessage(cappedMsg)
                }
                val cappedAnchor = routineAnchorDraft.take(80)
                if (cappedAnchor != latestRoutineAnchor) {
                    latestOnSetReminderRoutineAnchor(cappedAnchor)
                }
            }
        }

        val reminderPart = when {
            prefs.reminderEnabled ->
                "Daily ${formatReminderTime(prefs.reminderHour, prefs.reminderMinute, is24HourFormat)}"
            prefs.reminderAutoPausedByBackoff -> "Reminder paused"
            else -> "Reminder off"
        }
        val bellShortCadence = when (prefs.mindfulnessBellIntervalMin) {
            30 -> "30m"
            60 -> "1h"
            120 -> "2h"
            else -> "${prefs.mindfulnessBellIntervalMin}m"
        }
        val bellPart = when {
            prefs.mindfulnessBellEnabled && prefs.mindfulnessBellRandomEnabled ->
                "Bell ${prefs.mindfulnessBellRandomCountPerDay}× random"
            prefs.mindfulnessBellEnabled -> "Bell every $bellShortCadence"
            else -> "Bell off"
        }

        CollapsibleSettingsSectionCard(
            title = "REMINDERS & BELL OF MINDFULNESS",
            summary = "$reminderPart · $bellPart",
            headerTestTag = "section_reminders_header",
            initiallyExpanded = false,
        ) {
            SettingsSwitchRow(
                title = "Daily Practice Reminder",
                subtitle = if (prefs.reminderSkipIfGoalMet) {
                    "Single daily cue with a direct Begin button, skipped once today's goal is met. Auto-pauses if dismissed 3 times in a row."
                } else {
                    "Single daily cue at your chosen time with a direct Begin button. Auto-pauses if dismissed 3 times in a row."
                },
                checked = prefs.reminderEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            onRequestReminderNotifPermission()
                            return@SettingsSwitchRow
                        }
                    }
                    onSetReminderEnabled(enabled)
                },
                testTag = "toggle_daily_reminder",
            )

            if (prefs.reminderAutoPausedByBackoff && !prefs.reminderEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Paused after 3 dismissed reminders so Quiesce never nags.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        TextButton(
                            onClick = { onSetReminderEnabled(true) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("resume_backoff_reminder_button"),
                        ) {
                            Text("Resume")
                        }
                    }
                }
            }

            if (prefs.reminderEnabled) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { onOpenTimePicker() }
                        .testTag("reminder_time_row"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                AppIcons.Schedule,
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
                        "Quiet when you've already reached today's goal (${StreakCalculator.formatGoalReadable(prefs.dailyGoalSeconds)})."
                    } else {
                        "Reminds daily even after today's goal is completed."
                    },
                    checked = prefs.reminderSkipIfGoalMet,
                    onCheckedChange = onSetReminderSkipIfGoalMet,
                    testTag = "toggle_reminder_skip_goal",
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = routineAnchorDraft,
                    onValueChange = { routineAnchorDraft = it.take(80) },
                    label = { Text("Routine anchor (If–Then cue)") },
                    placeholder = { Text("e.g., pour morning coffee") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_routine_anchor_input"),
                )

                val previewDurationLabel = when {
                    uiState.activePreset.hasBreathCycleTarget ->
                        "${uiState.activePreset.breathCycleCount} breaths"
                    uiState.activePreset.isFreeSit ->
                        "in stillness"
                    else -> {
                        val mins = (uiState.activePreset.resolvedDurationSec(prefs.breathCadence) / 60).coerceAtLeast(1)
                        "$mins min"
                    }
                }
                val cuePreview = ReminderScheduler.formatRoutineCue(
                    routineAnchor = routineAnchorDraft,
                    fallbackMessage = reminderTextDraft,
                    sitDurationLabel = previewDurationLabel,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Cue preview: “$cuePreview”",
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = reminderTextDraft,
                    onValueChange = { reminderTextDraft = it.take(120) },
                    label = { Text("Fallback reminder text") },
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

            SectionDivider()

            val intervalReadable = when (prefs.mindfulnessBellIntervalMin) {
                30 -> "30 minutes"
                60 -> "hour"
                120 -> "2 hours"
                else -> "${prefs.mindfulnessBellIntervalMin} minutes"
            }
            val windowLabel = "${formatMindfulnessHour(prefs.mindfulnessBellStartHour, is24HourFormat)} – ${formatMindfulnessHour(prefs.mindfulnessBellEndHour, is24HourFormat)}"
            SettingsSwitchRow(
                title = "Bell of Mindfulness",
                subtitle = when {
                    prefs.mindfulnessBellEnabled && prefs.mindfulnessBellRandomEnabled -> {
                        val n = prefs.mindfulnessBellRandomCountPerDay
                        val noun = if (n == 1) "random chime" else "random chimes"
                        "$n quiet $noun per day ($windowLabel). Automatically skips active sessions, phone calls, and Do Not Disturb."
                    }
                    prefs.mindfulnessBellEnabled ->
                        "Quiet chime every $intervalReadable ($windowLabel). Automatically skips active sessions, phone calls, and Do Not Disturb."
                    else ->
                        "Occasional gentle chime outside sessions to pause and take a single breath. Skips active sessions, calls, and Do Not Disturb."
                },
                checked = prefs.mindfulnessBellEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            onRequestMindfulnessBellNotifPermission()
                            return@SettingsSwitchRow
                        }
                    }
                    onSetMindfulnessBellEnabled(enabled)
                },
                testTag = "toggle_mindfulness_bell",
            )

            if (prefs.mindfulnessBellEnabled) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Cadence",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(30 to "Every 30m", 60 to "Every 1h", 120 to "Every 2h").forEach { (mins, label) ->
                        FilterChip(
                            selected = !prefs.mindfulnessBellRandomEnabled && prefs.mindfulnessBellIntervalMin == mins,
                            onClick = { onSetMindfulnessBellIntervalMin(mins) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("mindfulness_interval_${mins}m"),
                        )
                    }
                    FilterChip(
                        selected = prefs.mindfulnessBellRandomEnabled,
                        onClick = { onSetMindfulnessBellRandomMode(true, null) },
                        label = { Text("Random") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.testTag("mindfulness_cadence_random"),
                    )
                }

                if (prefs.mindfulnessBellRandomEnabled) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Random Chimes Per Day",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        (1..6).forEach { count ->
                            FilterChip(
                                selected = prefs.mindfulnessBellRandomCountPerDay == count,
                                onClick = { onSetMindfulnessBellRandomMode(true, count) },
                                label = { Text("$count/day") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                ),
                                modifier = Modifier.testTag("mindfulness_random_count_$count"),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Daytime Window",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                val windowPresets = listOf(
                    7 to 19,
                    8 to 20,
                    9 to 18,
                    9 to 21,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    windowPresets.forEach { (startH, endH) ->
                        val label = "${formatMindfulnessHour(startH, is24HourFormat)} – ${formatMindfulnessHour(endH, is24HourFormat)}"
                        FilterChip(
                            selected = prefs.mindfulnessBellStartHour == startH && prefs.mindfulnessBellEndHour == endH,
                            onClick = { onSetMindfulnessBellWindow(startH, endH) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary,
                            ),
                            modifier = Modifier.testTag("mindfulness_window_${startH}_${endH}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Chime Sound",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                val mindfulnessSounds = buildList {
                    add(BellSound.CHIME)
                    add(BellSound.TIBETAN_BOWL)
                    add(BellSound.TINGSHA)
                    add(BellSound.WOODBLOCK)
                    if (uiState.hasCustomBell || prefs.mindfulnessBellSoundEnum == BellSound.CUSTOM) {
                        add(BellSound.CUSTOM)
                    }
                    add(BellSound.NONE)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    mindfulnessSounds.forEach { sound ->
                        val label = when (sound) {
                            BellSound.NONE -> "Silent (Notification only)"
                            BellSound.CUSTOM -> prefs.customBellName.ifBlank { sound.displayName }
                            else -> sound.displayName
                        }
                        FilterChip(
                            selected = prefs.mindfulnessBellSoundEnum == sound,
                            onClick = {
                                onSetMindfulnessBellSound(sound)
                                if (sound != BellSound.NONE) {
                                    onPreviewBell(sound)
                                }
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary,
                            ),
                            modifier = Modifier.testTag("mindfulness_bell_${sound.id}"),
                        )
                    }
                }
            }
        }
    }

    // 5. Sensors, Audio Guards & Physical Controls (Collapsed by Default)
    item(key = "app_sensors_controls") {
        val activeGuards = buildList {
            if (prefs.pauseOnInterruption) add("Pause on call")
            if (prefs.headphonesOnlyAudio) add("Headphones only")
            if (prefs.faceDownBlackout) add("Face-down")
            if (prefs.walkingTouchLock) add("Touch-lock")
            if (prefs.volumeKeyControls) add("Volume keys")
        }
        val sensorSummary = if (activeGuards.isEmpty()) {
            "All off"
        } else {
            activeGuards.joinToString(" · ")
        }

        CollapsibleSettingsSectionCard(
            title = "SENSORS & PHYSICAL CONTROLS",
            summary = sensorSummary,
            headerTestTag = "section_sensors_header",
            initiallyExpanded = false,
        ) {
            SettingsSwitchRow(
                title = "Pause on Calls & Audio",
                subtitle = "Automatically pauses your session if a call or audio breaks through. Works cleanly alongside Auto DND.",
                checked = prefs.pauseOnInterruption,
                onCheckedChange = onSetPauseOnInterruption,
                testTag = "toggle_pause_on_interruption",
            )

            SectionDivider()

            SettingsSwitchRow(
                title = "Headphones-Only Audio",
                subtitle = "Automatically silences bells and ambient audio whenever headphones or earbuds are disconnected — ideal for shared rooms or public spaces.",
                checked = prefs.headphonesOnlyAudio,
                onCheckedChange = onSetHeadphonesOnlyAudio,
                testTag = "toggle_headphones_only_audio",
            )

            SectionDivider()

            SettingsSwitchRow(
                title = "Face-Down Blackout",
                subtitle = "Fades the screen to pure black when you place your phone face-down during a session, and restores cleanly when picked up.",
                checked = prefs.faceDownBlackout,
                onCheckedChange = onSetFaceDownBlackout,
                testTag = "toggle_face_down_blackout",
            )

            SectionDivider()

            SettingsSwitchRow(
                title = "Walking Touch-Lock",
                subtitle = "Locks active controls behind a calm hold-to-unlock gesture so pocket or hand brushes never interrupt walking meditation.",
                checked = prefs.walkingTouchLock,
                onCheckedChange = onSetWalkingTouchLock,
                testTag = "toggle_walking_touch_lock",
            )

            SectionDivider()

            SettingsSwitchRow(
                title = "Eyes-Closed & Walking Controls",
                subtitle = "During active sessions, press Volume Up to strike a bell, or Volume Down / double-tap the dial to pause or resume. Hardware volume keys yield automatically whenever Android Switch Access is active.",
                checked = prefs.volumeKeyControls,
                onCheckedChange = onSetVolumeKeyControls,
                testTag = "toggle_volume_key_controls",
            )
        }
    }

    // 6. Smartwatch Bridge & Always-On Display (Collapsed by Default)
    item(key = "app_watch_aod") {
        val activeWatchMode = prefs.watchBridgeMode
        val watchChannelReady = watchDiagnostics.isChannelReadyFor(activeWatchMode)
        val countdownSec = uiState.watchTestCountdownSec

        val watchSummary = buildString {
            append(activeWatchMode.label)
            append(" · AOD ")
            append(if (prefs.aodTimerEnabled) "on" else "off")
            if (activeWatchMode != WatchBridgeMode.QUIET_WATCH && !watchChannelReady) {
                append(" · Needs permission")
            }
        }

        CollapsibleSettingsSectionCard(
            title = "SMARTWATCH & ALWAYS-ON DISPLAY",
            summary = watchSummary,
            headerTestTag = "section_watch_aod_header",
            initiallyExpanded = false,
        ) {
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
                            onRequestAodNotifPermission()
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
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("enable_live_updates_button"),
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

            Text(
                text = activeWatchMode.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = activeWatchMode.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WatchBridgeMode.entries.forEach { mode ->
                    val isSelected = activeWatchMode == mode
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (mode != WatchBridgeMode.QUIET_WATCH && !watchDiagnostics.notificationsAllowed) {
                                val action = if (mode == WatchBridgeMode.WRIST_CUES) {
                                    WatchPermissionAction.SELECT_WRIST_CUES
                                } else {
                                    WatchPermissionAction.SELECT_STANDARD
                                }
                                onRequestWatchNotifPermission(action)
                            } else {
                                onSetWatchBridgeMode(mode)
                            }
                        },
                        label = { Text(mode.label) },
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
                        modifier = Modifier.testTag("watch_mode_${mode.id}"),
                    )
                }
            }

            if (activeWatchMode != WatchBridgeMode.QUIET_WATCH) {
                if (!watchChannelReady) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (!watchDiagnostics.notificationsAllowed) {
                                    "Notifications are currently turned off for Quiesce. Android uses notifications to bridge controls and cues to your watch."
                                } else {
                                    "The smartwatch notification channel for Quiesce is muted in Android Settings."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    if (!watchDiagnostics.notificationsAllowed) {
                                        onRequestWatchNotifPermission(WatchPermissionAction.ENABLE_NOTIFICATIONS_ONLY)
                                    } else {
                                        WatchNotificationHelper.openWatchNotificationSettings(
                                            context = context,
                                            mode = activeWatchMode,
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("enable_watch_notifications_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (!watchDiagnostics.notificationsAllowed) {
                                        "Allow Notifications"
                                    } else {
                                        "Enable Watch Channel"
                                    }
                                )
                            }
                        }
                    }
                } else if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    (prefs.autoDndEnabled || uiState.presets.any { it.autoDnd == true }) &&
                    uiState.hasDndPermission &&
                    !watchDiagnostics.isDndBypassConfiguredFor(activeWatchMode)
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Auto Do Not Disturb is active. To keep watch cues arriving during silent sessions, turn on \"Override Do Not Disturb\" for this notification channel.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    WatchNotificationHelper.openWatchNotificationSettings(
                                        context = context,
                                        mode = activeWatchMode,
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("watch_override_dnd_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Channel DND Settings")
                            }
                        }
                    }
                }

                if (activeWatchMode == WatchBridgeMode.WRIST_CUES) {
                    SectionDivider()
                    Text(
                        text = "WRIST CUE MILESTONES",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val milestones = listOf(
                            Triple("Start", prefs.watchCueOnStart, "watch_cue_start" to onSetWatchCueOnStart),
                            Triple("Intervals & Stages", prefs.watchCueOnInterval, "watch_cue_interval" to onSetWatchCueOnInterval),
                            Triple("Ending", prefs.watchCueOnEnd, "watch_cue_end" to onSetWatchCueOnEnd),
                        )
                        milestones.forEach { (label, checked, tagAndHandler) ->
                            val (tag, onToggle) = tagAndHandler
                            FilterChip(
                                selected = checked,
                                onClick = { onToggle(!checked) },
                                label = { Text(label) },
                                leadingIcon = if (checked) {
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
                                modifier = Modifier.testTag(tag),
                            )
                        }
                    }

                    if (!prefs.watchCueOnStart && !prefs.watchCueOnInterval && !prefs.watchCueOnEnd) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Select at least one milestone to feel wrist cues during practice.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                SectionDivider()

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (!watchDiagnostics.notificationsAllowed) {
                                onRequestWatchNotifPermission(WatchPermissionAction.SEND_TEST_NOW)
                            } else {
                                onSendTestWatchCue()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("send_test_watch_cue_button"),
                    ) {
                        Icon(
                            imageVector = AppIcons.Watch,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send Test")
                    }

                    OutlinedButton(
                        onClick = {
                            if (!watchDiagnostics.notificationsAllowed) {
                                onRequestWatchNotifPermission(WatchPermissionAction.SEND_TEST_DELAYED)
                            } else {
                                onSendDelayedTestWatchCue()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("send_delayed_test_watch_cue_button"),
                    ) {
                        Icon(
                            imageVector = AppIcons.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (countdownSec != null) {
                                "Lock phone · ${countdownSec}s"
                            } else {
                                "Test in 5s"
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Quiesce bridges through Android notifications — no separate watch app or Health permission is required. Make sure Quiesce is enabled under Notifications in your watch companion app. Works offline in Airplane Mode as long as Bluetooth remains on.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val anyKeepAwakeEnabled = prefs.keepScreenAwake || uiState.presets.any { it.keepScreenAwake == true }
                if (anyKeepAwakeEnabled) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Pixel Watch tip: tap Test in 5s and lock your phone. If 'Mute notifications when using phone' is on in the Watch app, wrist alerts stay quiet while Keep Screen Dimly Awake is enabled.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                val anyAutoDndEnabled = prefs.autoDndEnabled || uiState.presets.any { it.autoDnd == true }
                if (anyAutoDndEnabled) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Note: if your watch syncs Do Not Disturb from your phone, Watch DND may silence wrist taps during sessions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = {
                            WatchNotificationHelper.openWatchNotificationSettings(
                                context = context,
                                mode = activeWatchMode,
                            )
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("open_watch_notif_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Notification Settings")
                    }

                    val companion = watchDiagnostics.companionApp
                    if (companion != null) {
                        TextButton(
                            onClick = {
                                WatchNotificationHelper.openWatchCompanionApp(
                                    context = context,
                                    packageName = companion.packageName,
                                )
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("open_watch_companion_button"),
                        ) {
                            Icon(
                                imageVector = AppIcons.Watch,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open ${companion.label}")
                        }
                    }
                }
            }
        }
    }

    // 7. Voice & Hands-Free Commands (Collapsed by Default)
    item(key = "app_voice_commands") {
        val sampleProfile = uiState.activePreset.name
        CollapsibleSettingsSectionCard(
            title = "VOICE & HANDS-FREE COMMANDS",
            summary = "Google Assistant, Gemini & shortcuts",
            headerTestTag = "section_voice_commands_header",
            initiallyExpanded = false,
        ) {
            Text(
                text = "Start, pause, resume, or finish a sit with your voice — without ever intercepting your normal kitchen or alarm timers.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            val voiceGroups = listOf(
                "START A SIT" to listOf(
                    "\"Start a 15-minute meditation in Quiesce\"",
                    "\"Start $sampleProfile in Quiesce\"",
                    "\"Start an open session in Quiesce\"",
                ),
                "DURING PRACTICE" to listOf(
                    "\"Pause meditation in Quiesce\"",
                    "\"Resume meditation in Quiesce\"",
                    "\"Stop meditation in Quiesce\" (logs elapsed)",
                    "\"Stop and discard session in Quiesce\"",
                ),
                "OPEN SCREENS" to listOf(
                    "\"Open Retreat in Quiesce\"",
                    "\"Open Quote Sanctuary in Quiesce\"",
                    "\"Open practice history in Quiesce\"",
                ),
            )
            voiceGroups.forEachIndexed { idx, (heading, phrases) ->
                if (idx > 0) Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = heading,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                phrases.forEach { phrase ->
                    Text(
                        text = "• $phrase",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 1.5.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "All command parsing and profile shortcuts run locally on your device. Launcher long-press shortcuts and the Quick Settings tile work completely offline in Airplane Mode.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // 8. Health Connect, Backup & Setup Guide (Collapsed by Default)
    item(key = "app_health_backup") {
        val backupSummary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val hcPart = when {
                prefs.healthConnectEnabled && uiState.healthConnectStatus.hasWritePermission ->
                    "Health Connect synced"
                prefs.healthConnectEnabled ->
                    "Health Connect needs permission"
                else ->
                    "Health Connect off"
            }
            "$hcPart · JSON & CSV backup"
        } else {
            "Local JSON & CSV backup · Setup guide"
        }

        CollapsibleSettingsSectionCard(
            title = "HEALTH CONNECT & BACKUP",
            summary = backupSummary,
            headerTestTag = "section_health_backup_header",
            initiallyExpanded = false,
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                HealthConnectSettingsContent(
                    enabled = prefs.healthConnectEnabled,
                    status = uiState.healthConnectStatus,
                    sessionCount = uiState.sessions.size,
                    onSetEnabled = onSetHealthConnectEnabled,
                    onRefreshStatus = onRefreshHealthConnectStatus,
                    onSyncPastSessions = onSyncAllToHealthConnect,
                )
                SectionDivider()
            }

            Text(
                text = "Portable Backup & Migration",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Automatic Android Backup is enabled for your session history, reflection notes, profiles, and settings. Export or restore a portable JSON/CSV file offline — or import an Insight Timer CSV export directly.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onLaunchExportJson,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("export_json_button"),
                ) {
                    Icon(
                        AppIcons.Upload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export JSON")
                }
                OutlinedButton(
                    onClick = onLaunchExportCsv,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("export_csv_button"),
                ) {
                    Icon(
                        AppIcons.Upload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export CSV")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onLaunchImportBackup,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("import_backup_button"),
            ) {
                Icon(
                    AppIcons.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Import Backup or Insight Timer CSV")
            }

            SectionDivider()

            OutlinedButton(
                onClick = {
                    onReplayOnboarding()
                    onNavigateBack()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("replay_onboarding_button"),
            ) {
                Text("Run Welcome Setup Again")
            }
        }
    }

    // 9. About App, Version & GitHub Issue Reporting (Collapsed by Default)
    item(key = "app_about") {
        AboutAppSection(
            context = context,
            onShowMessage = onShowMessage,
        )
    }

    // Quiet brand colophon
    item(key = "app_brand_colophon") {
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
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "CONTEMPLATIVE TIMER · v${BuildConfig.VERSION_NAME} · OFFLINE & PRIVATE",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
            )
        }
    }
}

@OptIn(ExperimentalMindfulnessSessionApi::class)
@RequiresApi(Build.VERSION_CODES.O)
@Composable
private fun HealthConnectSettingsContent(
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

private fun formatMindfulnessHour(hour24: Int, is24Hour: Boolean): String {
    val h = hour24.coerceIn(0, 23)
    if (is24Hour) {
        return "%02d:00".format(h)
    }
    val amPm = if (h < 12) "AM" else "PM"
    val h12 = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    return "$h12 $amPm"
}

@Composable
private fun BreathPhaseStepperCell(
    label: String,
    tenths: Int,
    minTenths: Int,
    maxTenths: Int,
    stepTenths: Int = 5,
    onChange: (Int) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = {
                        val next = (tenths - stepTenths).coerceAtLeast(minTenths)
                        if (next != tenths) onChange(next)
                    },
                    enabled = tenths > minTenths,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${testTagPrefix}_dec"),
                ) {
                    Icon(
                        imageVector = AppIcons.Remove,
                        contentDescription = "Decrease $label duration",
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = if (tenths == 0) "Off" else BreathCadence.formatTenths(tenths),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (tenths == 0) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                IconButton(
                    onClick = {
                        val next = (tenths + stepTenths).coerceAtMost(maxTenths)
                        if (next != tenths) onChange(next)
                    },
                    enabled = tenths < maxTenths,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${testTagPrefix}_inc"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Increase $label duration",
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

