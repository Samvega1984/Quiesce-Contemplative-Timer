package com.example.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EditNote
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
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
import androidx.compose.runtime.withFrameNanos
import com.example.R
import com.example.data.local.MeditationPreset
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.IntervalMode
import com.example.data.model.PracticeTags
import com.example.data.quotes.ContemplativeQuote
import com.example.data.quotes.ContemplativeQuotes
import com.example.data.quotes.QuoteTradition
import com.example.service.TimerPhase
import com.example.ui.StillnessAccessibility
import com.example.ui.StillnessUiState
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.HighVisTimerDigitsTextStyle
import com.example.ui.theme.LocalHighVisibilityMode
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
    onDismissCompletion: (String, List<String>) -> Unit,
    onToggleQuickDnd: () -> Unit,
    onToggleQuickOvertime: () -> Unit,
    onToggleQuickKeepAwake: () -> Unit,
    onRefreshDndPermission: () -> Unit,
    onNextQuote: () -> Unit,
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

    val effectiveDnd = uiState.activePreset.effectiveAutoDnd(uiState.preferences.autoDndEnabled) &&
        uiState.hasDndPermission
    val effectiveOvertime = uiState.activePreset.effectiveOvertime(uiState.preferences.overtimeEnabled)
    val effectiveKeepAwake = uiState.activePreset.effectiveKeepScreenAwake(uiState.preferences.keepScreenAwake)

    var showDurationSheet by remember { mutableStateOf(false) }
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
            if (!uiState.activePreset.effectiveAutoDnd(uiState.preferences.autoDndEnabled)) {
                onToggleQuickDnd()
            }
        }
    }

    val presetHasAudibleBell = remember(uiState.activePreset) {
        val p = uiState.activePreset
        p.startBellEnum != BellSound.NONE ||
            p.endBellEnum != BellSound.NONE ||
            (p.intervalModeEnum != IntervalMode.OFF && p.intervalBellEnum != BellSound.NONE)
    }
    val isAppBellMuted = uiState.preferences.bellVolume <= 0.01f
    val showMutedHeadsUp = !isActive && presetHasAudibleBell && (isDeviceMediaMuted || isAppBellMuted)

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

    LaunchedEffect(isActive) {
        if (!isActive) hideClockDigits = false
        if (isActive) pendingEnableDndAfterSettings = false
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
                                            text = when {
                                                preset.hasStages -> "${preset.effectiveDurationSec / 60}m · ${preset.stages.size} stages"
                                                preset.isFreeSit -> "Free"
                                                else -> "${preset.durationSec / 60}m"
                                            },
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
                enter = fadeIn(tween(if (reduceMotion) 0 else 320)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 220)),
            ) {
                QuickSessionTogglesRow(
                    dndActive = effectiveDnd,
                    overtimeActive = effectiveOvertime,
                    keepAwakeActive = effectiveKeepAwake,
                    showOvertime = !uiState.activePreset.isFreeSit,
                    onToggleDnd = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (!uiState.hasDndPermission) {
                            showDndRationaleDialog = true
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
                        .padding(top = 6.dp)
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
                    reduceMotion = reduceMotion,
                    visualBellPulseAlpha = visualBellPulseAlpha.value,
                    breathPacerEnabled = uiState.preferences.breathPacerEnabled,
                    breathInhaleSec = uiState.preferences.breathInhaleSec,
                    breathExhaleSec = uiState.preferences.breathExhaleSec,
                    doubleTapPauseEnabled = uiState.preferences.volumeKeyControls,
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
                    text = "Stillness can silence notifications during \"${uiState.activePreset.name}\" and restore your previous setting automatically when you finish.",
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
}

@OptIn(ExperimentalLayoutApi::class)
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
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp),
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
    val highVis = LocalHighVisibilityMode.current
    val containerColor = if (active) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (highVis) 0.92f else 0.72f)
    } else {
        Color.Transparent
    }
    val borderColor = if (active) {
        MaterialTheme.colorScheme.primary.copy(alpha = if (highVis) 0.80f else 0.45f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = if (highVis) 0.85f else 0.48f)
    }
    val contentColor = if (active) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (highVis) 1f else 0.88f)
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .toggleable(
                value = active,
                role = Role.Switch,
                onValueChange = { onClick() },
            )
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                this.stateDescription = if (active) "On" else "Off"
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = containerColor,
            border = BorderStroke(if (highVis) 1.5.dp else 1.dp, borderColor),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp),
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
    reduceMotion: Boolean,
    visualBellPulseAlpha: Float,
    breathPacerEnabled: Boolean,
    breathInhaleSec: Int,
    breathExhaleSec: Int,
    doubleTapPauseEnabled: Boolean,
    onTapClock: () -> Unit,
    onDoubleTapTogglePause: () -> Unit,
) {
    val highVis = LocalHighVisibilityMode.current
    val fontScale = LocalDensity.current.fontScale
    val configuration = LocalConfiguration.current
    val systemBoldText = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        configuration.fontWeightAdjustment > 0

    val isRunning = timer.phase == TimerPhase.RUNNING ||
        timer.phase == TimerPhase.WARMUP ||
        timer.phase == TimerPhase.OVERTIME
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = if (highVis) 0.85f else 0.58f)

    // Optional visual breath-pacing halo (active during warmup & running)
    val showBreathPacer = breathPacerEnabled &&
        (timer.phase == TimerPhase.WARMUP || timer.phase == TimerPhase.RUNNING)
    var pacerProgress by remember { mutableFloatStateOf(0f) }
    var pacerIsInhale by remember { mutableStateOf(true) }

    LaunchedEffect(showBreathPacer, breathInhaleSec, breathExhaleSec, reduceMotion) {
        if (!showBreathPacer) {
            pacerProgress = 0f
            pacerIsInhale = true
            return@LaunchedEffect
        }
        val inhaleMs = breathInhaleSec.coerceIn(2, 10) * 1000L
        val exhaleMs = breathExhaleSec.coerceIn(2, 12) * 1000L
        val cycleMs = inhaleMs + exhaleMs
        if (reduceMotion) {
            while (true) {
                pacerIsInhale = true
                pacerProgress = 0.85f
                delay(inhaleMs)
                pacerIsInhale = false
                pacerProgress = 0.25f
                delay(exhaleMs)
            }
        } else {
            val startNanos = withFrameNanos { it }
            while (true) {
                val frameNanos = withFrameNanos { it }
                val elapsedMs = ((frameNanos - startNanos) / 1_000_000L) % cycleMs
                if (elapsedMs < inhaleMs) {
                    pacerIsInhale = true
                    val t = elapsedMs.toFloat() / inhaleMs.toFloat()
                    pacerProgress = 0.5f - 0.5f * cos(t * PI).toFloat()
                } else {
                    pacerIsInhale = false
                    val t = (elapsedMs - inhaleMs).toFloat() / exhaleMs.toFloat()
                    pacerProgress = 0.5f + 0.5f * cos(t * PI).toFloat()
                }
            }
        }
    }

    val breathScale = if (reduceMotion) {
        0.07f
    } else {
        val breathingTransition = rememberInfiniteTransition(label = "breath_glow")
        val animatedBreath by breathingTransition.animateFloat(
            initialValue = 0.04f,
            targetValue = 0.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "breath_alpha",
        )
        animatedBreath
    }

    val animatedProgress by animateFloatAsState(
        targetValue = timer.progressFraction,
        animationSpec = if (reduceMotion) tween(0) else spring(stiffness = 180f),
        label = "ring_progress",
    )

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

    val stageBanner = when {
        timer.hasStages && (timer.phase == TimerPhase.RUNNING || timer.phase == TimerPhase.PAUSED) -> {
            val stageNum = timer.currentStageIndex + 1
            "Stage $stageNum/${timer.stages.size} · ${timer.currentStageLabel} (${formatClockMillis(timer.stageRemainingMillis)})"
        }
        timer.hasStages && timer.phase == TimerPhase.IDLE -> {
            "${timer.stages.size} stages · ${timer.stages.joinToString(" → ") { it.label }}"
        }
        else -> null
    }

    val subtitle = when (timer.phase) {
        TimerPhase.IDLE -> when {
            timer.hasStages -> "Tap to edit stages in Settings"
            timer.isFreeSit && activePreset.warmupSec > 0 ->
                "Open session · ${activePreset.warmupSec}s prepare"
            timer.isFreeSit ->
                "Open session · tap to adjust"
            activePreset.warmupSec > 0 ->
                "Tap to adjust · ${activePreset.warmupSec}s prepare"
            else ->
                "Tap digits to adjust"
        }
        TimerPhase.WARMUP -> if (showBreathPacer) {
            if (pacerIsInhale) "Settle in · Breathe in" else "Settle in · Breathe out"
        } else {
            "Settle in"
        }
        TimerPhase.RUNNING -> when {
            showBreathPacer ->
                if (pacerIsInhale) "Breathe in" else "Breathe out"
            timer.isFreeSit && activePreset.ambientSoundEnum != AmbientSound.SILENCE ->
                "${activePreset.ambientSoundEnum.displayName} · tap to hide"
            timer.isFreeSit ->
                "Open session · tap to hide clock"
            activePreset.ambientSoundEnum != AmbientSound.SILENCE ->
                "${activePreset.ambientSoundEnum.displayName} · tap to hide"
            else ->
                "In stillness · tap to hide"
        }
        TimerPhase.OVERTIME ->
            "Overtime · tap to hide"
        TimerPhase.PAUSED ->
            if (timer.pausedByInterruption) "Paused · Call or audio" else "Paused"
        TimerPhase.COMPLETED -> "Complete"
    }

    val clockActionLabel = when {
        timer.phase == TimerPhase.IDLE && timer.hasStages -> "Edit session stages in settings"
        timer.phase == TimerPhase.IDLE -> "Change session duration"
        hideClockDigits -> "Show timer clock"
        timer.phase == TimerPhase.RUNNING || timer.phase == TimerPhase.OVERTIME -> "Hide timer clock"
        else -> null
    }

    val clockAccessibilityText = when {
        hideClockDigits -> "Clock hidden during meditation."
        timer.phase == TimerPhase.IDLE && timer.isFreeSit ->
            "Untimed open session. $subtitle"
        timer.phase == TimerPhase.IDLE ->
            "${formatSessionDurationReadable(timer.totalDurationSec)} meditation timer. ${stageBanner.orEmpty()} $subtitle"
        timer.phase == TimerPhase.WARMUP ->
            "Preparing to practice, ${((timer.warmupRemainingMillis + 999L) / 1000L)} seconds."
        timer.phase == TimerPhase.OVERTIME ->
            "Overtime, plus ${formatMinutesSeconds((timer.overtimeMillis / 1000L).toInt())}."
        timer.phase == TimerPhase.PAUSED ->
            "Paused at $displayText. ${stageBanner.orEmpty()}"
        timer.isFreeSit ->
            "Open session elapsed, $displayText."
        else ->
            "$displayText remaining. ${stageBanner.orEmpty()}"
    }

    // Dynamically fit timer digits inside the ring even at 200% Android system font scaling
    val baseMaxSp = when {
        displayText == "∞" -> 70f
        displayText.length >= 7 -> 46f
        else -> 64f
    }
    val innerSafeWidthDp = (ringDiameter.value - 52f).coerceAtLeast(130f)
    val charCount = displayText.length.coerceAtLeast(3)
    val fittedSp = (innerSafeWidthDp / (charCount * 0.64f * fontScale.coerceAtLeast(1f)))
        .coerceIn(22f, baseMaxSp)

    val baseDigitStyle = if (highVis || systemBoldText) {
        HighVisTimerDigitsTextStyle
    } else {
        TimerDigitsTextStyle
    }

    Box(
        modifier = Modifier.size(ringDiameter),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = if (highVis) 5.5.dp.toPx() else 4.dp.toPx()
            val radius = (size.minDimension - strokePx * 4f) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Optional breath-pacing visual halo OR gentle ambient breath glow
            if (showBreathPacer) {
                val pacerRadius = if (reduceMotion) {
                    radius * 0.94f
                } else {
                    radius * (0.68f + 0.38f * pacerProgress)
                }
                val pacerAlpha = 0.12f + 0.24f * pacerProgress
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryColor.copy(alpha = pacerAlpha * 0.85f),
                            primaryColor.copy(alpha = pacerAlpha * 0.4f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = pacerRadius,
                    ),
                    radius = pacerRadius,
                    center = center,
                )
                drawCircle(
                    color = secondaryColor.copy(alpha = (0.28f + 0.45f * pacerProgress).coerceIn(0f, 0.85f)),
                    radius = pacerRadius * 0.88f,
                    center = center,
                    style = Stroke(width = if (highVis) 3.dp.toPx() else 2.dp.toPx()),
                )
            } else if (isRunning) {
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

            // Warm visual bell cue pulse around the ring when enabled
            if (visualBellPulseAlpha > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = visualBellPulseAlpha * 0.34f),
                            primaryColor.copy(alpha = visualBellPulseAlpha * 0.12f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = radius * 1.24f,
                    ),
                    radius = radius * 1.24f,
                    center = center,
                )
                drawCircle(
                    color = primaryColor.copy(alpha = visualBellPulseAlpha),
                    radius = radius,
                    center = center,
                    style = Stroke(width = strokePx * 2.4f),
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
                    (0.32f + breathScale * 2.8f).coerceIn(0.30f, 0.80f)
                } else {
                    0.42f
                }
                drawCircle(
                    color = primaryColor.copy(alpha = ringAlpha),
                    radius = radius,
                    center = center,
                    style = Stroke(width = strokePx * 1.15f),
                )
            }

            // Interval bell & stage transition milestone dots along the ring (timed mode)
            if (timer.phase != TimerPhase.WARMUP && timer.totalDurationSec > 0) {
                timer.intervalMilestonesSec.forEach { milestoneSec ->
                    val frac = milestoneSec.toFloat() / timer.totalDurationSec.toFloat()
                    val angleRad = (-90.0 + frac * 360.0) * PI / 180.0
                    val dotX = center.x + (radius * cos(angleRad)).toFloat()
                    val dotY = center.y + (radius * sin(angleRad)).toFloat()
                    val passed = timer.elapsedMeditationSec >= milestoneSec
                    drawCircle(
                        color = if (passed) primaryColor else secondaryColor.copy(alpha = if (highVis) 0.95f else 0.7f),
                        radius = if (highVis) 4.dp.toPx() else 3.2.dp.toPx(),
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

        val clockInteractive = timer.phase == TimerPhase.IDLE ||
            timer.phase == TimerPhase.RUNNING ||
            timer.phase == TimerPhase.OVERTIME
        val canDoubleTapPause = doubleTapPauseEnabled && timer.isActiveSession

        // Center clock digits (tap in IDLE to pick duration; tap in RUNNING/OVERTIME to hide/show; double-tap to pause when eyes-closed mode is on)
        Column(
            modifier = Modifier
                .widthIn(max = ringDiameter * 0.84f)
                .clip(RoundedCornerShape(24.dp))
                .then(
                    if (canDoubleTapPause) {
                        Modifier.pointerInput(clockInteractive, timer.phase) {
                            detectTapGestures(
                                onTap = { if (clockInteractive) onTapClock() },
                                onDoubleTap = { onDoubleTapTogglePause() },
                            )
                        }
                    } else {
                        Modifier.clickable(
                            enabled = clockInteractive,
                            role = Role.Button,
                            onClickLabel = clockActionLabel,
                            onClick = onTapClock,
                        )
                    }
                )
                .semantics(mergeDescendants = true) {
                    contentDescription = clockAccessibilityText
                    if (canDoubleTapPause && clockInteractive && clockActionLabel != null) {
                        role = Role.Button
                        onClick(label = clockActionLabel) {
                            onTapClock()
                            true
                        }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("timer_clock_display"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Crossfade(
                targetState = hideClockDigits,
                animationSpec = tween(durationMillis = if (reduceMotion) 0 else 320),
                label = "clock_visibility_fade",
            ) { hidden ->
                if (hidden) {
                    var showTapHint by remember { mutableStateOf(true) }
                    LaunchedEffect(Unit) {
                        delay(2200L)
                        showTapHint = false
                    }
                    val hintAlpha by animateFloatAsState(
                        targetValue = if (showTapHint || highVis) (if (highVis) 0.9f else 0.7f) else 0f,
                        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 700),
                        label = "hidden_clock_hint_alpha",
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .padding(vertical = 14.dp)
                            .clearAndSetSemantics {},
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(primaryColor.copy(alpha = 0.6f + breathScale * 2f)),
                        )
                        if (showBreathPacer) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (pacerIsInhale) "Breathe in" else "Breathe out",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f),
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (canDoubleTapPause) {
                                "Tap to show · Double-tap to pause"
                            } else {
                                "Tap to show clock"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = hintAlpha),
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clearAndSetSemantics {},
                    ) {
                        Text(
                            text = displayText,
                            style = baseDigitStyle.copy(
                                fontSize = fittedSp.sp,
                                lineHeight = (fittedSp * 1.12f).sp,
                            ),
                            maxLines = 1,
                            softWrap = false,
                            color = when (timer.phase) {
                                TimerPhase.WARMUP -> MaterialTheme.colorScheme.secondary
                                TimerPhase.OVERTIME -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onBackground
                            },
                        )

                        if (stageBanner != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stageBanner,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(modifier = Modifier.height(5.dp))

                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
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
            // - Supports 1-second press-and-hold for instant finish
            // - Any shorter tap or interrupted press reliably opens the confirmation dialog (zero dead zone!)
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
                        onShortTapStop()
                        true
                    }
                }
                .pointerInput(isFreeSit) {
                    detectTapGestures(
                        onPress = {
                            isPressingStop = true
                            val released = tryAwaitRelease()
                            val wasComplete = holdProgress >= 0.99f
                            isPressingStop = false
                            if (released && !wasComplete) {
                                onShortTapStop()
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompletionOverlay(
    durationSec: Int,
    streakCount: Int,
    hideStreak: Boolean,
    presetName: String,
    onDismiss: (String, List<String>) -> Unit,
) {
    var note by remember { mutableStateOf("") }
    var selectedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    val durationLabel = formatSessionDurationReadable(durationSec)
    val hasNoteOrTags = note.isNotBlank() || selectedTags.isNotEmpty()

    BackHandler {
        onDismiss(note, selectedTags.toList())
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

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Session Complete",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "$durationLabel · $presetName",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            if (!hideStreak) {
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
            }

            Spacer(modifier = Modifier.height(22.dp))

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

            Spacer(modifier = Modifier.height(12.dp))

            // Optional one-tap practice tags
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PracticeTags.ALL.forEach { tag ->
                    val isSelected = tag in selectedTags
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedTags = if (isSelected) selectedTags - tag else selectedTags + tag
                        },
                        label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.testTag("completion_tag_${tag.lowercase().replace(' ', '_')}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = { onDismiss(note, selectedTags.toList()) },
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("completion_done_button"),
            ) {
                Text(
                    text = if (hasNoteOrTags) "Save & Done" else "Done",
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
            modifier = Modifier.semantics { heading() },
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
                label = { Text("Open Session") },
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
                    text = "Untimed · Open Session",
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
                val dec5Cd = stringResource(R.string.cd_decrease_5_min)
                val inc5Cd = stringResource(R.string.cd_increase_5_min)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = { selectedMinutes = (selectedMinutes - 5).coerceAtLeast(1) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = dec5Cd }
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
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease 1 minute")
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Type exact minutes",
                            ) {
                                typedMinutesDraft = selectedMinutes.toString()
                                isTypingMinutes = true
                            }
                            .semantics(mergeDescendants = true) {
                                contentDescription = "$selectedMinutes minutes. Tap to type exact minutes."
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        Icon(Icons.Rounded.Add, contentDescription = "Increase 1 minute")
                    }
                    TextButton(
                        onClick = { selectedMinutes = (selectedMinutes + 5).coerceAtMost(180) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = inc5Cd }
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
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = "Session duration slider"
                        stateDescription = "$selectedMinutes minutes"
                    },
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
                .defaultMinSize(minHeight = 52.dp)
                .testTag("confirm_duration_button"),
        ) {
            Text(if (isFreeSit) "Set Open Session" else "Set $selectedMinutes Minutes")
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
