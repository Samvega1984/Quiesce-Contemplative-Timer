package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.MeditationPreset
import com.example.data.model.AmbientSound
import com.example.service.TimerPhase
import com.example.service.TimerSnapshot
import com.example.ui.theme.HighVisTimerDigitsTextStyle
import com.example.ui.theme.LocalHighVisibilityMode
import com.example.ui.theme.TimerDigitsTextStyle
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun TimerDialDisplay(
    ringDiameter: Dp,
    timer: TimerSnapshot,
    activePreset: MeditationPreset,
    hideClockDigits: Boolean,
    reduceMotion: Boolean,
    visualBellPulseAlpha: Float,
    breathPacerEnabled: Boolean,
    breathInhaleSec: Int,
    breathExhaleSec: Int,
    doubleTapPauseEnabled: Boolean,
    silentMode: Boolean = false,
    onTapClock: () -> Unit,
    onDoubleTapTogglePause: () -> Unit,
) {
    val highVis = LocalHighVisibilityMode.current
    val fontScale = LocalDensity.current.fontScale
    val configuration = LocalConfiguration.current
    val systemBoldText = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        configuration.fontWeightAdjustment > 0

    val latestOnTapClock by rememberUpdatedState(onTapClock)
    val latestOnDoubleTapTogglePause by rememberUpdatedState(onDoubleTapTogglePause)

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
            silentMode && timer.isFreeSit ->
                "Open session · Silent"
            silentMode ->
                "Silent · Vibe only"
            activePreset.ambientSoundEnum != AmbientSound.SILENCE ->
                activePreset.ambientSoundEnum.displayName
            timer.isFreeSit ->
                "Open session"
            else ->
                "In stillness"
        }
        TimerPhase.OVERTIME -> "Overtime"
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

            // Calm full breathing ring for active untimed Open Session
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
                                onTap = { if (clockInteractive) latestOnTapClock() },
                                onDoubleTap = { latestOnDoubleTapTogglePause() },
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
                            latestOnTapClock()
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
                                "Tap to show"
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

internal fun formatClockMillis(millis: Long): String {
    val totalSeconds = ((millis + 999L) / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d".format(minutes, seconds)
}

internal fun formatElapsedMillis(millis: Long): String {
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

internal fun formatSessionDurationReadable(seconds: Int): String {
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

internal fun formatMinutesSeconds(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

internal fun formatTotalMinutesCompact(totalMinutes: Int): String {
    if (totalMinutes < 60) return "${totalMinutes}m"
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (m == 0) "${h}h" else "${h}h ${m}m"
}
