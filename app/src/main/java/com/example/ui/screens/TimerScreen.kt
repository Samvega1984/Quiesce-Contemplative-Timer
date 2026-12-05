package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.local.MeditationPreset
import com.example.data.model.AmbientSound
import com.example.data.model.IntervalMode
import com.example.data.quotes.PaliQuotes
import com.example.data.stats.CalendarDay
import com.example.service.TimerPhase
import com.example.ui.StillnessUiState
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.TimerDigitsTextStyle
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
    onDismissCompletion: (String) -> Unit,
    onToggleQuickDnd: () -> Unit,
    onToggleQuickOvertime: () -> Unit,
    onToggleQuickKeepAwake: () -> Unit,
    onRefreshDndPermission: () -> Unit,
) {
    val timer = uiState.timer
    val isActive = timer.isActiveSession
    val isRunning = timer.phase == TimerPhase.RUNNING ||
        timer.phase == TimerPhase.WARMUP ||
        timer.phase == TimerPhase.OVERTIME
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshDndPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val todayMinutes = remember(uiState.stats.sessionsByDay) {
        val todaySessions = uiState.stats.sessionsByDay[CalendarDay.today()].orEmpty()
        (todaySessions.sumOf { it.durationSeconds }) / 60
    }
    val dailyGoalMet = todayMinutes >= uiState.preferences.dailyGoalMinutes

    val effectiveDnd = uiState.activePreset.effectiveAutoDnd(uiState.preferences.autoDndEnabled) &&
        uiState.hasDndPermission
    val effectiveOvertime = uiState.activePreset.effectiveOvertime(uiState.preferences.overtimeEnabled)
    val effectiveKeepAwake = uiState.activePreset.effectiveKeepScreenAwake(uiState.preferences.keepScreenAwake)

    var showDurationSheet by remember { mutableStateOf(false) }
    var showStopConfirmDialog by remember { mutableStateOf(false) }
    var showPresetMenu by remember { mutableStateOf(false) }
    var hideClockDigits by remember { mutableStateOf(false) }
    var quoteIndex by remember { mutableIntStateOf(PaliQuotes.indexForDay()) }

    LaunchedEffect(isActive) {
        if (!isActive) hideClockDigits = false
    }

    val chromeAlpha by animateFloatAsState(
        targetValue = if (isRunning) 0.24f else 1f,
        animationSpec = tween(durationMillis = 600),
        label = "chrome_alpha",
    )

    val activeDimOverlay by animateFloatAsState(
        targetValue = if (isRunning) 0.16f else 0f,
        animationSpec = tween(durationMillis = 700),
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

                // Subtle streak + daily goal check + total minutes display
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .then(
                            if (dailyGoalMet) {
                                Modifier.border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
                                    shape = RoundedCornerShape(20.dp),
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable(enabled = !isActive, onClick = onNavigateHistory)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("top_stats_summary"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = stringResource(R.string.cd_streak_icon),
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
                                contentDescription = stringResource(R.string.cd_widget_daily_goal),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(13.dp)
                                    .testTag("top_daily_goal_met_icon"),
                            )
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
                        if (uiState.activePreset.ambientSoundEnum != AmbientSound.SILENCE) {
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (preset.effectiveAutoDnd(uiState.preferences.autoDndEnabled) &&
                                            uiState.hasDndPermission
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DoNotDisturbOn,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                        Text(
                                            text = if (preset.isFreeSit) "Free" else "${preset.durationSec / 60}m",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            },
                            onClick = {
                                showPresetMenu = false
                                onSelectPreset(preset.id)
                            },
                        )
                    }
                }
            }

            // Whisper-quiet per-session quick toggles (visible only while idle so active meditation stays distraction-free)
            AnimatedVisibility(
                visible = !isActive,
                enter = fadeIn(tween(320)),
                exit = fadeOut(tween(220)),
            ) {
                QuickSessionTogglesRow(
                    dndActive = effectiveDnd,
                    overtimeActive = effectiveOvertime,
                    keepAwakeActive = effectiveKeepAwake,
                    showOvertime = !uiState.activePreset.isFreeSit,
                    onToggleDnd = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (!uiState.hasDndPermission) {
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                            )
                        } else {
                            onToggleQuickDnd()
                        }
                    },
                    onToggleOvertime = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleQuickOvertime()
                    },
                    onToggleKeepAwake = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleQuickKeepAwake()
                    },
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            // Center countdown / Free Sit dial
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
                    onTapClock = {
                        when (timer.phase) {
                            TimerPhase.IDLE -> showDurationSheet = true
                            TimerPhase.RUNNING, TimerPhase.OVERTIME -> hideClockDigits = !hideClockDigits
                            else -> Unit
                        }
                    },
                )
            }

            // Quiet Early Buddhist / Pali Canon quote (hidden during active meditation or when disabled)
            AnimatedVisibility(
                visible = !isActive && uiState.preferences.showDailyQuote,
                enter = fadeIn(tween(450)),
                exit = fadeOut(tween(300)),
            ) {
                HomeContemplativeQuote(
                    quoteIndex = quoteIndex,
                    onNextQuote = { quoteIndex = (quoteIndex + 1) % PaliQuotes.all.size },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Primary action controls
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = isActive,
                    label = "action_controls",
                ) { active ->
                    if (!active) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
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
                    } else if (timer.phase == TimerPhase.OVERTIME) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onFinishOvertime()
                                },
                                shape = RoundedCornerShape(32.dp),
                                modifier = Modifier
                                    .height(58.dp)
                                    .widthIn(min = 196.dp)
                                    .testTag("finish_overtime_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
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
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    } else {
                        ActiveSessionControls(
                            isPaused = timer.phase == TimerPhase.PAUSED,
                            isFreeSit = timer.isFreeSit,
                            canStrikeBell = timer.isFreeSit && timer.phase == TimerPhase.RUNNING,
                            onTogglePause = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (timer.phase == TimerPhase.PAUSED) onResumeTimer() else onPauseTimer()
                            },
                            onHoldStopComplete = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (timer.isFreeSit && timer.elapsedMeditationSec >= 30) {
                                    onStopEarly(true)
                                } else if (timer.elapsedMeditationSec >= 30) {
                                    showStopConfirmDialog = true
                                } else {
                                    onStopEarly(false)
                                }
                            },
                            onShortTapStop = { showStopConfirmDialog = true },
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
            enter = fadeIn(tween(450)),
            exit = fadeOut(tween(300)),
        ) {
            CompletionOverlay(
                durationSec = timer.completedDurationSec,
                streakCount = timer.completedStreak,
                presetName = timer.presetName,
                onDismiss = onDismissCompletion,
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
                currentDurationSec = uiState.activePreset.durationSec,
                onConfirmDuration = { sec ->
                    onUpdateDuration(sec)
                    showDurationSheet = false
                },
            )
        }
    }

    if (showStopConfirmDialog) {
        val canLog = timer.elapsedMeditationSec >= 30
        val isFreeSit = timer.isFreeSit
        AlertDialog(
            onDismissRequest = { showStopConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = {
                Text(
                    text = if (isFreeSit) "Finish free sit?" else "End session early?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                val elapsedText = formatMinutesSeconds(timer.elapsedMeditationSec)
                Text(
                    text = when {
                        canLog && isFreeSit ->
                            "You have sat for $elapsedText. Finishing will ring the ending bell and log this session."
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

@Composable
private fun QuickSessionTogglesRow(
    dndActive: Boolean,
    overtimeActive: Boolean,
    keepAwakeActive: Boolean,
    showOvertime: Boolean,
    onToggleDnd: () -> Unit,
    onToggleOvertime: () -> Unit,
    onToggleKeepAwake: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuickSessionPill(
            icon = Icons.Rounded.DoNotDisturbOn,
            label = "DND",
            active = dndActive,
            contentDescription = stringResource(R.string.cd_quick_toggle_dnd),
            onClick = onToggleDnd,
            testTag = "quick_toggle_dnd",
        )
        if (showOvertime) {
            QuickSessionPill(
                icon = Icons.Rounded.MoreTime,
                label = "Overtime",
                active = overtimeActive,
                contentDescription = stringResource(R.string.cd_quick_toggle_overtime),
                onClick = onToggleOvertime,
                testTag = "quick_toggle_overtime",
            )
        }
        QuickSessionPill(
            icon = Icons.Rounded.BrightnessLow,
            label = "Awake",
            active = keepAwakeActive,
            contentDescription = stringResource(R.string.cd_quick_toggle_awake),
            onClick = onToggleKeepAwake,
            testTag = "quick_toggle_awake",
        )
    }
}

@Composable
private fun QuickSessionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val containerColor = if (active) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    } else {
        Color.Transparent
    }
    val borderColor = if (active) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.36f)
    }
    val contentColor = if (active) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor,
                )
            }
        }
    }
}

@Composable
private fun TimerDialDisplay(
    ringDiameter: androidx.compose.ui.unit.Dp,
    timer: com.example.service.TimerSnapshot,
    activePreset: MeditationPreset,
    hideClockDigits: Boolean,
    onTapClock: () -> Unit,
) {
    val isRunning = timer.phase == TimerPhase.RUNNING ||
        timer.phase == TimerPhase.WARMUP ||
        timer.phase == TimerPhase.OVERTIME
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)

    val breathingTransition = rememberInfiniteTransition(label = "breath_glow")
    val breathScale by breathingTransition.animateFloat(
        initialValue = 0.04f,
        targetValue = 0.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath_alpha",
    )

    val animatedProgress by animateFloatAsState(
        targetValue = timer.progressFraction,
        animationSpec = spring(stiffness = 180f),
        label = "ring_progress",
    )

    Box(
        modifier = Modifier.size(ringDiameter),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 4.dp.toPx()
            val radius = (size.minDimension - strokePx * 4f) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Gentle ambient breath glow during active meditation
            if (isRunning) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = breathScale),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = radius * 1.15f,
                    ),
                    radius = radius * 1.15f,
                    center = center,
                )
            }

            // Track ring
            drawCircle(
                color = trackColor,
                radius = radius,
                center = center,
                style = Stroke(width = strokePx),
            )

            // Calm full breathing ring for active untimed Free Sit
            if (timer.isFreeSit && (timer.phase == TimerPhase.RUNNING || timer.phase == TimerPhase.PAUSED)) {
                val ringAlpha = if (timer.phase == TimerPhase.RUNNING) {
                    (0.28f + breathScale * 2.8f).coerceIn(0.25f, 0.72f)
                } else {
                    0.35f
                }
                drawCircle(
                    color = primaryColor.copy(alpha = ringAlpha),
                    radius = radius,
                    center = center,
                    style = Stroke(width = strokePx * 1.15f),
                )
            }

            // Interval bell milestone dots along the ring (timed mode)
            if (timer.phase != TimerPhase.WARMUP && timer.totalDurationSec > 0) {
                timer.intervalMilestonesSec.forEach { milestoneSec ->
                    val frac = milestoneSec.toFloat() / timer.totalDurationSec.toFloat()
                    val angleRad = (-90.0 + frac * 360.0) * PI / 180.0
                    val dotX = center.x + (radius * cos(angleRad)).toFloat()
                    val dotY = center.y + (radius * sin(angleRad)).toFloat()
                    val passed = timer.elapsedMeditationSec >= milestoneSec
                    drawCircle(
                        color = if (passed) primaryColor else secondaryColor.copy(alpha = 0.65f),
                        radius = 3.2.dp.toPx(),
                        center = Offset(dotX, dotY),
                    )
                }
            }

            // Progress arc (warmup or timed session)
            if (animatedProgress > 0.001f) {
                val arcColor = if (timer.phase == TimerPhase.WARMUP) secondaryColor else primaryColor
                val topLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx * 1.25f, cap = StrokeCap.Round),
                )

                // Soft glowing leading point
                val tipRad = (-90.0 + animatedProgress * 360.0) * PI / 180.0
                val tip = Offset(
                    x = center.x + (radius * cos(tipRad)).toFloat(),
                    y = center.y + (radius * sin(tipRad)).toFloat(),
                )
                drawCircle(
                    color = arcColor.copy(alpha = 0.3f),
                    radius = 9.dp.toPx(),
                    center = tip,
                )
                drawCircle(
                    color = arcColor,
                    radius = 4.dp.toPx(),
                    center = tip,
                )
            }
        }

        // Center clock digits (tap in IDLE to pick duration; tap in RUNNING/OVERTIME to hide/show digits)
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .clickable(
                    enabled = timer.phase == TimerPhase.IDLE ||
                        timer.phase == TimerPhase.RUNNING ||
                        timer.phase == TimerPhase.OVERTIME,
                    onClick = onTapClock,
                )
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .testTag("timer_clock_display"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Crossfade(
                targetState = hideClockDigits,
                animationSpec = tween(durationMillis = 320),
                label = "clock_visibility_fade",
            ) { hidden ->
                if (hidden) {
                    var showTapHint by remember { mutableStateOf(true) }
                    LaunchedEffect(Unit) {
                        delay(2200L)
                        showTapHint = false
                    }
                    val hintAlpha by animateFloatAsState(
                        targetValue = if (showTapHint) 0.55f else 0f,
                        animationSpec = tween(durationMillis = 700),
                        label = "hidden_clock_hint_alpha",
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(primaryColor.copy(alpha = 0.55f + breathScale * 2f)),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Tap to show clock",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = hintAlpha),
                        )
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val displayText = when {
                            timer.phase == TimerPhase.WARMUP -> {
                                val secs = ((timer.warmupRemainingMillis + 999L) / 1000L).coerceAtLeast(0L)
                                "00:%02d".format(secs)
                            }
                            timer.phase == TimerPhase.OVERTIME ->
                                "+${formatElapsedMillis(timer.overtimeMillis)}"
                            timer.phase == TimerPhase.IDLE && timer.isFreeSit -> "∞"
                            timer.isFreeSit -> formatElapsedMillis(timer.elapsedMillis)
                            else -> formatClockMillis(timer.remainingMillis)
                        }

                        Text(
                            text = displayText,
                            style = if (displayText.length >= 7) {
                                TimerDigitsTextStyle.copy(fontSize = 46.sp)
                            } else {
                                TimerDigitsTextStyle
                            },
                            color = when (timer.phase) {
                                TimerPhase.WARMUP -> MaterialTheme.colorScheme.secondary
                                TimerPhase.OVERTIME -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onBackground
                            },
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        val subtitle = when (timer.phase) {
                            TimerPhase.IDLE -> when {
                                timer.isFreeSit && activePreset.warmupSec > 0 ->
                                    "Free sit · ${activePreset.warmupSec}s prepare"
                                timer.isFreeSit ->
                                    "Free sit · tap to adjust"
                                activePreset.warmupSec > 0 ->
                                    "Tap to adjust · ${activePreset.warmupSec}s prepare"
                                else ->
                                    "Tap digits to adjust"
                            }
                            TimerPhase.WARMUP -> "Settle in"
                            TimerPhase.RUNNING -> when {
                                timer.isFreeSit && activePreset.ambientSoundEnum != AmbientSound.SILENCE ->
                                    "${activePreset.ambientSoundEnum.displayName} · Free sit"
                                timer.isFreeSit ->
                                    "Free sit · tap to hide clock"
                                activePreset.ambientSoundEnum != AmbientSound.SILENCE ->
                                    activePreset.ambientSoundEnum.displayName
                                else ->
                                    "In stillness · tap to hide"
                            }
                            TimerPhase.OVERTIME ->
                                "Overtime · ${formatSessionDurationReadable(timer.totalDurationSec)} complete"
                            TimerPhase.PAUSED ->
                                if (timer.pausedByInterruption) "Paused · Call or audio" else "Paused"
                            TimerPhase.COMPLETED -> "Complete"
                        }

                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveSessionControls(
    isPaused: Boolean,
    isFreeSit: Boolean,
    canStrikeBell: Boolean,
    onTogglePause: () -> Unit,
    onHoldStopComplete: () -> Unit,
    onShortTapStop: () -> Unit,
    onStrikeBell: () -> Unit,
) {
    var isPressingStop by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPressingStop) {
        if (isPressingStop) {
            val start = System.currentTimeMillis()
            val durationMs = 1000L
            while (isPressingStop) {
                val elapsed = System.currentTimeMillis() - start
                holdProgress = (elapsed.toFloat() / durationMs).coerceIn(0f, 1f)
                if (holdProgress >= 1f) {
                    isPressingStop = false
                    holdProgress = 0f
                    onHoldStopComplete()
                    break
                }
                delay(16L)
            }
        } else {
            holdProgress = 0f
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Pause / Resume button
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

            // Hold-to-stop (timed) or Hold-to-finish (Free Sit) with radial progress ring
            val stopCd = stringResource(
                if (isFreeSit) R.string.cd_finish_free_sit else R.string.cd_stop_session
            )
            val holdRingColor = if (isFreeSit) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.error
            }
            val borderColor = if (isFreeSit) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outline
            }

            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, borderColor, CircleShape)
                    .semantics { contentDescription = stopCd }
                    .pointerInput(isFreeSit) {
                        detectTapGestures(
                            onPress = {
                                isPressingStop = true
                                val released = tryAwaitRelease()
                                val wasComplete = holdProgress >= 0.99f
                                isPressingStop = false
                                if (released && !wasComplete && holdProgress < 0.28f) {
                                    onShortTapStop()
                                }
                            },
                        )
                    }
                    .testTag("stop_session_button"),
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

            // Quiet manual mindfulness bell button during active Free Sit
            if (canStrikeBell) {
                Surface(
                    onClick = onStrikeBell,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("strike_bell_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsNone,
                            contentDescription = stringResource(R.string.cd_strike_bell),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = when {
                isPressingStop -> "Keep holding to finish..."
                isFreeSit -> "Hold check to finish · rings ending bell"
                else -> "Hold stop to end early"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Composable
private fun HomeContemplativeQuote(
    quoteIndex: Int,
    onNextQuote: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val quote = PaliQuotes.all[quoteIndex % PaliQuotes.all.size]
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onNextQuote)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("home_pali_quote"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Crossfade(
            targetState = quote,
            animationSpec = tween(durationMillis = 420),
            label = "pali_quote_fade",
        ) { current ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "“${current.text}”",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = CormorantFontFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 18.sp,
                        lineHeight = 23.sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.70f),
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "— ${current.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun CompletionOverlay(
    durationSec: Int,
    streakCount: Int,
    presetName: String,
    onDismiss: (String) -> Unit,
) {
    var note by remember { mutableStateOf("") }
    val durationLabel = formatSessionDurationReadable(durationSec)
    val hasNote = note.isNotBlank()

    BackHandler {
        onDismiss(note)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.97f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .imePadding()
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(68.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.SelfImprovement,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "Session Complete",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "$durationLabel · $presetName",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (streakCount == 1) "1 day streak" else "$streakCount day streak",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Optional, unobtrusive quick reflection input
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = {
                    Text(
                        text = "Quick reflection on your practice (optional)...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.size(20.dp),
                    )
                },
                singleLine = false,
                minLines = 1,
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("completion_note_input"),
            )

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = { onDismiss(note) },
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("completion_done_button"),
            ) {
                Text(
                    text = if (hasNote) "Save Note & Done" else "Done",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickDurationPickerSheet(
    currentDurationSec: Int,
    onConfirmDuration: (Int) -> Unit,
) {
    val presetsMin = listOf(5, 10, 15, 20, 30, 45, 60)
    var selectedMinutes by remember {
        mutableIntStateOf(
            if (currentDurationSec <= 0) 0 else (currentDurationSec / 60).coerceIn(1, 180)
        )
    }
    var isTypingMinutes by remember { mutableStateOf(false) }
    var typedMinutesDraft by remember { mutableStateOf("") }
    val isFreeSit = selectedMinutes == 0

    fun commitTypedMinutes() {
        val parsed = typedMinutesDraft.trim().toIntOrNull()
        if (parsed != null) {
            selectedMinutes = parsed.coerceIn(1, 180)
        }
        isTypingMinutes = false
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Session Duration",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Free Sit + preset duration chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FilterChip(
                selected = isFreeSit,
                onClick = {
                    isTypingMinutes = false
                    selectedMinutes = 0
                },
                label = { Text("Free Sit") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AllInclusive,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.testTag("duration_chip_free_sit"),
            )

            presetsMin.forEach { min ->
                val selected = selectedMinutes == min
                FilterChip(
                    selected = selected,
                    onClick = {
                        isTypingMinutes = false
                        selectedMinutes = min
                    },
                    label = { Text("${min}m") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.testTag("duration_chip_${min}m"),
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (isFreeSit) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 12.dp),
            ) {
                Text(
                    text = "Untimed · Free Sit",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Counts upward with your starting, interval, and ending bells. Finish whenever you're ready.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            // Custom stepper (-5, -1, tap-to-type readout, +1, +5) + slider
            if (isTypingMinutes) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = typedMinutesDraft,
                        onValueChange = { input ->
                            typedMinutesDraft = input.filter { it.isDigit() }.take(3)
                        },
                        label = { Text("Minutes (1–180)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { commitTypedMinutes() }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .width(160.dp)
                            .testTag("duration_numeric_input"),
                    )
                    Button(
                        onClick = { commitTypedMinutes() },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("duration_numeric_apply"),
                    ) {
                        Text("Apply")
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = { selectedMinutes = (selectedMinutes - 5).coerceAtLeast(1) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("duration_minus_5_button"),
                    ) {
                        Text("-5", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { if (selectedMinutes > 1) selectedMinutes-- },
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("duration_minus_button"),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease minutes")
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                typedMinutesDraft = selectedMinutes.toString()
                                isTypingMinutes = true
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("duration_readout_tap_to_type"),
                    ) {
                        Text(
                            text = "$selectedMinutes min",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Tap to type",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        )
                    }

                    OutlinedButton(
                        onClick = { if (selectedMinutes < 180) selectedMinutes++ },
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("duration_plus_button"),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase minutes")
                    }
                    TextButton(
                        onClick = { selectedMinutes = (selectedMinutes + 5).coerceAtMost(180) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("duration_plus_5_button"),
                    ) {
                        Text("+5", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Slider(
                value = selectedMinutes.coerceAtMost(120).toFloat(),
                onValueChange = {
                    isTypingMinutes = false
                    selectedMinutes = it.toInt().coerceAtLeast(1)
                },
                valueRange = 1f..120f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                if (isTypingMinutes) commitTypedMinutes()
                onConfirmDuration(if (selectedMinutes == 0) 0 else selectedMinutes * 60)
            },
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("confirm_duration_button"),
        ) {
            Text(if (isFreeSit) "Set Free Sit" else "Set $selectedMinutes Minutes")
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

private fun formatClockMillis(millis: Long): String {
    val totalSeconds = ((millis + 999L) / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d".format(minutes, seconds)
}

private fun formatElapsedMillis(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

private fun formatSessionDurationReadable(seconds: Int): String {
    if (seconds < 60) return "${seconds.coerceAtLeast(1)} sec"
    val totalMin = seconds / 60
    val hours = totalMin / 60
    val mins = totalMin % 60
    return when {
        hours == 0 -> "$mins min"
        mins == 0 -> "${hours}h"
        else -> "${hours}h ${mins}m"
    }
}

private fun formatMinutesSeconds(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

private fun formatTotalMinutesCompact(totalMinutes: Int): String {
    if (totalMinutes < 60) return "${totalMinutes}m"
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (m == 0) "${h}h" else "${h}h ${m}m"
}
