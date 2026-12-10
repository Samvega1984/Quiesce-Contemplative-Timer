package com.example.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.IntervalMode
import com.example.data.quotes.ContemplativeQuote
import com.example.data.quotes.ContemplativeQuotes
import com.example.service.TimerPhase
import com.example.ui.StillnessAccessibility
import com.example.ui.StillnessUiState
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.LocalHighVisibilityMode
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerScreen(
    uiState: StillnessUiState,
    onNavigateHistory: () -> Unit,
    onNavigateSettings: () -> Unit,
    onSelectPreset: (Long) -> Unit,
    onUpdateDuration: (Int) -> Unit,
    onStartTimer: () -> Unit,
    onPauseTimer: () -> Unit,
    onResumeTimer: () -> Unit,
    onStopEarly: (Boolean) -> Unit,
    onFinishOvertime: () -> Unit,
    onStrikeBell: () -> Unit,
    onDismissCompletion: (String, List<String>) -> Unit,
    onSetAutoDnd: (Boolean) -> Unit,
    onSetKeepScreenAwake: (Boolean) -> Unit,
    onSetHighVisibilityMode: (Boolean) -> Unit,
    onSetSilentMode: (Boolean) -> Unit,
    onSetOvertimeEnabled: (Boolean) -> Unit,
    onSetBreathPacerEnabled: (Boolean) -> Unit,
    onRefreshDndPermission: () -> Unit,
    onNextQuote: () -> Unit,
    onModalOpenChanged: (Boolean) -> Unit = {},
) {
    val timer = uiState.timer
    val isActive = timer.isActiveSession
    val isRunning = timer.phase == TimerPhase.RUNNING ||
        timer.phase == TimerPhase.WARMUP ||
        timer.phase == TimerPhase.OVERTIME
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val highVis = LocalHighVisibilityMode.current
    val fontScale = LocalDensity.current.fontScale
    val useLargeLabels = highVis || fontScale >= 1.35f

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    var reduceMotion by remember { mutableStateOf(StillnessAccessibility.isReduceMotionEnabled(context)) }
    var isDeviceMediaMuted by remember {
        mutableStateOf((audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 1) == 0)
    }

    DisposableEffect(lifecycleOwner, audioManager) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshDndPermission()
                reduceMotion = StillnessAccessibility.isReduceMotionEnabled(context)
                isDeviceMediaMuted = (audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 1) == 0
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context, audioManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                isDeviceMediaMuted = (audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 1) == 0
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
    var showStopConfirmDialog by remember { mutableStateOf(false) }
    var showDndRationaleDialog by remember { mutableStateOf(false) }
    var pendingEnableDndAfterSettings by remember { mutableStateOf(false) }
    var showPresetMenu by remember { mutableStateOf(false) }
    var hideClockDigits by remember { mutableStateOf(false) }
    val quoteTraditions = uiState.preferences.quoteTraditions
    val activeQuotes = remember(quoteTraditions) { ContemplativeQuotes.quotesFor(quoteTraditions) }
    val quoteOffset = uiState.preferences.effectiveQuoteOffset(uiState.today)
    val quoteIndex = remember(uiState.today, quoteTraditions, quoteOffset) {
        ContemplativeQuotes.indexForDay(quoteTraditions, uiState.today, offset = quoteOffset)
    }

    LaunchedEffect(uiState.hasDndPermission, pendingEnableDndAfterSettings) {
        if (pendingEnableDndAfterSettings && uiState.hasDndPermission) {
            pendingEnableDndAfterSettings = false
            onSetAutoDnd(true)
        }
    }

    val presetHasAudibleBell = remember(uiState.activePreset) {
        val p = uiState.activePreset
        p.startBellEnum != BellSound.NONE ||
            p.endBellEnum != BellSound.NONE ||
            (p.intervalModeEnum != IntervalMode.OFF && p.intervalBellEnum != BellSound.NONE)
    }
    val isAppBellMuted = uiState.preferences.bellVolume <= 0.01f
    val showMutedHeadsUp = !isActive &&
        !uiState.preferences.silentMode &&
        presetHasAudibleBell &&
        (isDeviceMediaMuted || isAppBellMuted)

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

    val hasModalOpen = showStopConfirmDialog ||
        showQuickOptionsSheet ||
        showDurationSheet ||
        showDndRationaleDialog
    LaunchedEffect(hasModalOpen) {
        onModalOpenChanged(hasModalOpen)
    }
    DisposableEffect(Unit) {
        onDispose { onModalOpenChanged(false) }
    }

    LaunchedEffect(isActive, timer.phase) {
        if (!isActive) hideClockDigits = false
        if (isActive) {
            showQuickOptionsSheet = false
            pendingEnableDndAfterSettings = false
        }
        if (timer.phase == TimerPhase.COMPLETED ||
            timer.phase == TimerPhase.OVERTIME ||
            timer.phase == TimerPhase.IDLE
        ) {
            showStopConfirmDialog = false
        }
    }

    val chromeAlpha by animateFloatAsState(
        targetValue = if (isRunning) (if (highVis) 0.88f else 0.42f) else 1f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 600),
        label = "chrome_alpha",
    )

    val activeDimOverlay by animateFloatAsState(
        targetValue = if (isRunning && !highVis) 0.14f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 700),
        label = "dim_overlay",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: History icon | Subtle streak & total minutes | Settings icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(chromeAlpha),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onNavigateHistory,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("nav_history_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BarChart,
                        contentDescription = stringResource(R.string.cd_history),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Subtle streak (or compassionate consistency) + daily goal check + total minutes display
                val hideStreak = uiState.preferences.hideStreak
                val statsSummaryCd = buildString {
                    if (hideStreak) {
                        append("Practiced ${uiState.stats.daysLast7} of the last 7 days. ")
                    } else {
                        append("${uiState.stats.currentStreak} day meditation streak. ")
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
                    if (hideStreak) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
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
                            Text(
                                text = "${uiState.stats.daysLast7}/7d",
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
                                imageVector = Icons.Rounded.LocalFireDepartment,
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

                IconButton(
                    onClick = onNavigateSettings,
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

            // Preset selector pill
            Box(
                modifier = Modifier.alpha(if (isActive) 0.4f else 1f),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(enabled = !isActive) { showPresetMenu = true }
                        .testTag("preset_selector_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = uiState.activePreset.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (uiState.activePreset.ambientSoundEnum != AmbientSound.SILENCE && !uiState.preferences.silentMode) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        if (uiState.activePreset.intervalModeEnum != IntervalMode.OFF) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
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
                    uiState.presets.forEach { preset ->
                        val isSelected = preset.id == uiState.activePreset.id
                        DropdownMenuItem(
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Text(
                                        text = when {
                                            preset.hasStages -> "${preset.effectiveDurationSec / 60}m · ${preset.stages.size} stages"
                                            preset.isFreeSit -> "Open"
                                            else -> "${preset.durationSec / 60}m"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = {
                                showPresetMenu = false
                                onSelectPreset(preset.id)
                            },
                        )
                    }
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
                }
            }

            // Quiet glanceable trigger for environmental Quick Sit Options (visible only while idle)
            AnimatedVisibility(
                visible = !isActive,
                enter = fadeIn(tween(if (reduceMotion) 0 else 280)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 200)),
            ) {
                QuickOptionsStatusPill(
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
            ) {
                val warningLabel = stringResource(
                    if (isDeviceMediaMuted) R.string.muted_media_warning else R.string.muted_bell_warning
                )
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isDeviceMediaMuted && audioManager != null) {
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            val targetVol = (maxVol * 0.5f).toInt().coerceAtLeast(1)
                            runCatching {
                                audioManager.setStreamVolume(
                                    AudioManager.STREAM_MUSIC,
                                    targetVol,
                                    AudioManager.FLAG_SHOW_UI,
                                )
                            }
                            isDeviceMediaMuted =
                                (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) == 0
                        } else {
                            onNavigateSettings()
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.16f else 0.10f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.55f else 0.30f),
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
                            imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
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

            // Center countdown / Open Session dial
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val ringDiameter = min(maxWidth * 0.80f, maxHeight * 0.82f).coerceIn(200.dp, 316.dp)
                TimerDialDisplay(
                    ringDiameter = ringDiameter,
                    timer = timer,
                    activePreset = uiState.activePreset,
                    hideClockDigits = hideClockDigits &&
                        (timer.phase == TimerPhase.RUNNING || timer.phase == TimerPhase.OVERTIME),
                    reduceMotion = reduceMotion,
                    visualBellPulseAlpha = visualBellPulseAlpha.value,
                    breathPacerEnabled = uiState.preferences.breathPacerEnabled,
                    breathInhaleSec = uiState.preferences.breathInhaleSec,
                    breathExhaleSec = uiState.preferences.breathExhaleSec,
                    doubleTapPauseEnabled = uiState.preferences.volumeKeyControls,
                    silentMode = uiState.preferences.silentMode,
                    onTapClock = {
                        when (timer.phase) {
                            TimerPhase.IDLE -> {
                                if (uiState.activePreset.hasStages) {
                                    onNavigateSettings()
                                } else {
                                    showDurationSheet = true
                                }
                            }
                            TimerPhase.RUNNING, TimerPhase.OVERTIME -> hideClockDigits = !hideClockDigits
                            else -> Unit
                        }
                    },
                    onDoubleTapTogglePause = {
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

            // Quiet contemplative quote from user's chosen tradition(s) (hidden during active meditation or when none selected)
            AnimatedVisibility(
                visible = !isActive && activeQuotes.isNotEmpty() && quoteTraditions.isNotEmpty(),
                enter = fadeIn(tween(if (reduceMotion) 0 else 450)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 300)),
            ) {
                if (activeQuotes.isNotEmpty()) {
                    HomeContemplativeQuote(
                        quotes = activeQuotes,
                        quoteIndex = quoteIndex,
                        reduceMotion = reduceMotion,
                        onNextQuote = onNextQuote,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Primary action controls (flexible minHeight so 200% font scale & High-Visibility labels never clip)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 104.dp),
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
                    } else if (timer.phase == TimerPhase.OVERTIME) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
                                    text = "Finish & Log",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Logs full ${formatSessionDurationReadable(timer.elapsedMeditationSec)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        ActiveSessionControls(
                            isPaused = timer.phase == TimerPhase.PAUSED,
                            isFreeSit = timer.isFreeSit,
                            canStrikeBell = timer.phase == TimerPhase.RUNNING,
                            useLargeLabels = useLargeLabels,
                            onTogglePause = {
                                if (timer.phase == TimerPhase.PAUSED) {
                                    StillnessAccessibility.hapticResume(context)
                                    onResumeTimer()
                                } else {
                                    StillnessAccessibility.hapticPause(context)
                                    onPauseTimer()
                                }
                            },
                            onHoldStopComplete = {
                                StillnessAccessibility.hapticFinish(context)
                                if (timer.isFreeSit && timer.elapsedMeditationSec >= 30) {
                                    onStopEarly(true)
                                } else if (timer.elapsedMeditationSec >= 30) {
                                    showStopConfirmDialog = true
                                } else {
                                    onStopEarly(false)
                                }
                            },
                            onShortTapStop = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showStopConfirmDialog = true
                            },
                            onStrikeBell = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onStrikeBell()
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Subtle OLED dim layer during active running state
        if (activeDimOverlay > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = activeDimOverlay)),
            )
        }

        // Completion calm overlay
        AnimatedVisibility(
            visible = timer.phase == TimerPhase.COMPLETED,
            enter = fadeIn(tween(if (reduceMotion) 0 else 450)),
            exit = fadeOut(tween(if (reduceMotion) 0 else 300)),
        ) {
            CompletionOverlay(
                durationSec = timer.completedDurationSec,
                streakCount = timer.completedStreak,
                hideStreak = uiState.preferences.hideStreak,
                presetName = timer.presetName,
                onDismiss = onDismissCompletion,
            )
        }

        // Soft warm screen-edge glow on every bell strike (rendered above active & completion layers)
        if (visualBellPulseAlpha.value > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 5.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = visualBellPulseAlpha.value * 0.85f),
                    ),
            )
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
                currentDurationSec = uiState.activePreset.effectiveDurationSec,
                onConfirmDuration = { sec ->
                    onUpdateDuration(sec)
                    showDurationSheet = false
                },
            )
        }
    }

    if (showQuickOptionsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQuickOptionsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            QuickSitOptionsSheet(
                preferences = uiState.preferences,
                hasDndPermission = uiState.hasDndPermission,
                isFreeSit = uiState.activePreset.isFreeSit,
                onToggleDnd = {
                    if (!uiState.hasDndPermission) {
                        showDndRationaleDialog = true
                    } else {
                        onSetAutoDnd(!uiState.preferences.autoDndEnabled)
                    }
                },
                onToggleKeepAwake = {
                    onSetKeepScreenAwake(!uiState.preferences.keepScreenAwake)
                },
                onToggleHighVisibility = {
                    onSetHighVisibilityMode(!uiState.preferences.highVisibilityMode)
                },
                onToggleSilentMode = {
                    onSetSilentMode(!uiState.preferences.silentMode)
                },
                onToggleOvertime = {
                    onSetOvertimeEnabled(!uiState.preferences.overtimeEnabled)
                },
                onToggleBreathPacer = {
                    onSetBreathPacerEnabled(!uiState.preferences.breathPacerEnabled)
                },
                onOpenAllSettings = {
                    showQuickOptionsSheet = false
                    onNavigateSettings()
                },
            )
        }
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
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                        )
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

    if (showStopConfirmDialog) {
        val canLog = timer.elapsedMeditationSec >= 30
        val isFreeSit = timer.isFreeSit
        AlertDialog(
            onDismissRequest = { showStopConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = {
                Text(
                    text = if (isFreeSit) "Finish open session?" else "End session early?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                val elapsedText = formatMinutesSeconds(timer.elapsedMeditationSec)
                Text(
                    text = when {
                        canLog && isFreeSit ->
                            "You have practiced for $elapsedText. Finishing will ring the ending bell and log this session."
                        canLog ->
                            "You have meditated for $elapsedText. Would you like to log this time or discard it?"
                        else ->
                            "Less than 30 seconds elapsed. End and return to the timer?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                if (canLog) {
                    Button(
                        onClick = {
                            showStopConfirmDialog = false
                            onStopEarly(true)
                        },
                        modifier = Modifier.testTag("confirm_finish_log_button"),
                    ) {
                        Text("Finish & Log")
                    }
                } else {
                    Button(
                        onClick = {
                            showStopConfirmDialog = false
                            onStopEarly(false)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier.testTag("confirm_discard_button"),
                    ) {
                        Text("End")
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canLog) {
                        TextButton(
                            onClick = {
                                showStopConfirmDialog = false
                                onStopEarly(false)
                            },
                            modifier = Modifier.testTag("confirm_discard_button"),
                        ) {
                            Text("Discard", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(
                        onClick = { showStopConfirmDialog = false },
                        modifier = Modifier.testTag("cancel_stop_button"),
                    ) {
                        Text("Continue")
                    }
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
    canStrikeBell: Boolean,
    useLargeLabels: Boolean,
    onTogglePause: () -> Unit,
    onHoldStopComplete: () -> Unit,
    onShortTapStop: () -> Unit,
    onStrikeBell: () -> Unit,
) {
    var isPressingStop by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var holdCompletedThisPress by remember { mutableStateOf(false) }

    val latestOnHoldStopComplete by rememberUpdatedState(onHoldStopComplete)
    val latestOnShortTapStop by rememberUpdatedState(onShortTapStop)

    LaunchedEffect(isPressingStop) {
        if (isPressingStop) {
            val start = System.currentTimeMillis()
            val durationMs = 1000L
            while (isPressingStop) {
                val elapsed = System.currentTimeMillis() - start
                holdProgress = (elapsed.toFloat() / durationMs).coerceIn(0f, 1f)
                if (holdProgress >= 1f) {
                    holdCompletedThisPress = true
                    isPressingStop = false
                    holdProgress = 0f
                    latestOnHoldStopComplete()
                    break
                }
                delay(16L)
            }
        } else {
            holdProgress = 0f
        }
    }

    val stopCd = stringResource(
        if (isFreeSit) R.string.cd_finish_free_sit else R.string.cd_stop_session
    )
    val stopActionLabel = stringResource(R.string.cd_stop_action_label)
    val holdRingColor = if (isFreeSit) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.error
    }
    val borderColor = if (isFreeSit) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.outline
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(
                space = if (useLargeLabels) 12.dp else 24.dp,
                alignment = Alignment.CenterHorizontally,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            // Pause / Resume button
            if (useLargeLabels) {
                Surface(
                    onClick = onTogglePause,
                    shape = RoundedCornerShape(32.dp),
                    color = if (isPaused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isPaused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    border = if (isPaused) null else BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 128.dp, minHeight = 62.dp)
                        .testTag("pause_resume_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPaused) "Resume" else "Pause",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            } else {
                Surface(
                    onClick = onTogglePause,
                    shape = CircleShape,
                    color = if (isPaused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isPaused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    border = if (isPaused) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .size(68.dp)
                        .testTag("pause_resume_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = stringResource(
                                if (isPaused) R.string.cd_resume_session else R.string.cd_pause_session
                            ),
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }

            // Accessible Stop / Finish button:
            // - Supports TalkBack & Switch Access via Role.Button + onClick semantics
            // - Supports 1-second press-and-hold for instant finish (never double-fires on release)
            // - Any shorter tap reliably opens the confirmation dialog
            val stopModifier = Modifier
                .clip(if (useLargeLabels) RoundedCornerShape(32.dp) else CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = if (useLargeLabels) 1.5.dp else 1.dp,
                    color = borderColor,
                    shape = if (useLargeLabels) RoundedCornerShape(32.dp) else CircleShape,
                )
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = stopCd
                    onClick(label = stopActionLabel) {
                        latestOnShortTapStop()
                        true
                    }
                }
                .pointerInput(isFreeSit) {
                    detectTapGestures(
                        onPress = {
                            holdCompletedThisPress = false
                            isPressingStop = true
                            val released = tryAwaitRelease()
                            val alreadyCompleted = holdCompletedThisPress
                            isPressingStop = false
                            if (released && !alreadyCompleted) {
                                latestOnShortTapStop()
                            }
                        },
                    )
                }
                .testTag("stop_session_button")

            if (useLargeLabels) {
                Box(
                    modifier = stopModifier.defaultMinSize(minWidth = 128.dp, minHeight = 62.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        if (holdProgress > 0.01f) {
                            drawRect(
                                color = holdRingColor.copy(alpha = 0.22f),
                                size = Size(size.width * holdProgress, size.height),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (isFreeSit) Icons.Rounded.Check else Icons.Rounded.Stop,
                            contentDescription = null,
                            tint = when {
                                isPressingStop -> holdRingColor
                                isFreeSit -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFreeSit) "Finish" else "Stop",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isFreeSit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            } else {
                Box(
                    modifier = stopModifier.size(68.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (holdProgress > 0.01f) {
                            val stroke = 3.5.dp.toPx()
                            drawArc(
                                color = holdRingColor,
                                startAngle = -90f,
                                sweepAngle = holdProgress * 360f,
                                useCenter = false,
                                topLeft = Offset(stroke, stroke),
                                size = Size(size.width - stroke * 2, size.height - stroke * 2),
                                style = Stroke(width = stroke, cap = StrokeCap.Round),
                            )
                        }
                    }
                    Icon(
                        imageVector = if (isFreeSit) Icons.Rounded.Check else Icons.Rounded.Stop,
                        contentDescription = null,
                        tint = when {
                            isPressingStop -> holdRingColor
                            isFreeSit -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            // Quiet manual mindfulness bell button during active running sits
            if (canStrikeBell) {
                Surface(
                    onClick = onStrikeBell,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    border = BorderStroke(
                        if (useLargeLabels) 1.5.dp else 1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
                    ),
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .size(if (useLargeLabels) 62.dp else 54.dp)
                        .testTag("strike_bell_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsNone,
                            contentDescription = stringResource(R.string.cd_strike_bell),
                            modifier = Modifier.size(if (useLargeLabels) 26.dp else 22.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = when {
                isPressingStop -> "Keep holding to finish..."
                isFreeSit -> "Tap or hold to finish · rings ending bell"
                else -> "Tap or hold stop to end early"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HomeContemplativeQuote(
    quotes: List<ContemplativeQuote>,
    quoteIndex: Int,
    reduceMotion: Boolean,
    onNextQuote: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (quotes.isEmpty()) return
    val highVis = LocalHighVisibilityMode.current
    val fontScale = LocalDensity.current.fontScale
    val cleanSansQuote = highVis || fontScale >= 1.3f
    val quote = quotes[((quoteIndex % quotes.size) + quotes.size) % quotes.size]
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                role = Role.Button,
                onClickLabel = "Show next quote",
                onClick = onNextQuote,
            )
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("home_pali_quote"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Crossfade(
            targetState = quote,
            animationSpec = tween(durationMillis = if (reduceMotion) 0 else 420),
            label = "pali_quote_fade",
        ) { current ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "“${current.text}”",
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
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (cleanSansQuote) 0.94f else 0.84f),
                    textAlign = TextAlign.Center,
                    maxLines = if (cleanSansQuote) 6 else 4,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "— ${current.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
