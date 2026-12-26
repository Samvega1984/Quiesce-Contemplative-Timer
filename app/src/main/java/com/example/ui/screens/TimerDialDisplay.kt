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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.MeditationPreset
import com.example.data.model.AmbientSound
import com.example.data.model.BreathCadence
import com.example.data.model.BreathPhase
import com.example.service.TimerPhase
import com.example.service.TimerSnapshot
import com.example.ui.theme.CormorantFontFamily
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
    breathCadence: BreathCadence,
    doubleTapPauseEnabled: Boolean,
    silentMode: Boolean = false,
    isNocturnalDim: Boolean = false,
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
        timer.phase == TimerPhase.OVERTIME ||
        timer.phase == TimerPhase.COOLOFF
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackAlpha by animateFloatAsState(
        targetValue = when {
            highVis -> 1f
            isNocturnalDim -> 0.38f
            else -> 0.94f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 600),
        label = "dial_track_alpha",
    )
    val dialArcDim by animateFloatAsState(
        targetValue = if (isNocturnalDim) 0.72f else 1f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 600),
        label = "dial_arc_dim",
    )
    val dialTextDim by animateFloatAsState(
        targetValue = if (isNocturnalDim) 0.62f else 1f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 600),
        label = "dial_text_dim",
    )
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = trackAlpha)

    // Optional 4-phase visual breath-pacing halo (active during warmup & running, suppressed during breaks)
    val showBreathPacer = breathPacerEnabled &&
        !timer.isRetreatBreak &&
        (timer.phase == TimerPhase.WARMUP || timer.phase == TimerPhase.RUNNING)
    val latestTimer by rememberUpdatedState(timer)
    var pacerProgress by remember { mutableFloatStateOf(0f) }
    var pacerPhase by remember { mutableStateOf(BreathPhase.INHALE) }

    LaunchedEffect(showBreathPacer, timer.phase, breathCadence, reduceMotion) {
        if (!showBreathPacer) {
            pacerProgress = 0f
            pacerPhase = BreathPhase.INHALE
            return@LaunchedEffect
        }
        fun authoritativeElapsedMs(): Long {
            val snap = latestTimer
            return when (snap.phase) {
                TimerPhase.WARMUP -> (snap.warmupTotalSec * 1000L - snap.warmupRemainingMillis).coerceAtLeast(0L)
                TimerPhase.RUNNING -> snap.elapsedMillis.coerceAtLeast(0L)
                else -> 0L
            }
        }
        if (reduceMotion) {
            while (true) {
                val sample = breathCadence.evaluateAt(authoritativeElapsedMs())
                pacerPhase = sample.phase
                pacerProgress = when (sample.phase) {
                    BreathPhase.INHALE -> 0.80f
                    BreathPhase.INHALE_TOP_UP -> 0.96f
                    BreathPhase.HOLD_IN -> 1.0f
                    BreathPhase.EXHALE -> 0.28f
                    BreathPhase.HOLD_OUT -> 0.12f
                }
                delay(120L)
            }
        } else {
            var anchorServiceMs = authoritativeElapsedMs()
            var anchorFrameNanos = withFrameNanos { it }
            while (true) {
                val frameNanos = withFrameNanos { it }
                val serviceMs = authoritativeElapsedMs()
                val extrapolatedMs = anchorServiceMs + ((frameNanos - anchorFrameNanos) / 1_000_000L)
                if (kotlin.math.abs(extrapolatedMs - serviceMs) > 250L) {
                    anchorServiceMs = serviceMs
                    anchorFrameNanos = frameNanos
                }
                val syncedMs = (anchorServiceMs + ((frameNanos - anchorFrameNanos) / 1_000_000L)).coerceAtLeast(0L)
                val sample = breathCadence.evaluateAt(syncedMs)
                pacerPhase = sample.phase
                pacerProgress = sample.haloProgress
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

    val effectivePhase = if (timer.phase == TimerPhase.PAUSED) {
        timer.pausedFromPhase ?: TimerPhase.RUNNING
    } else {
        timer.phase
    }

    val displayText = when {
        effectivePhase == TimerPhase.WARMUP -> {
            val secs = ((timer.warmupRemainingMillis + 999L) / 1000L).coerceAtLeast(0L)
            "00:%02d".format(secs)
        }
        effectivePhase == TimerPhase.COOLOFF ->
            formatClockMillis(timer.cooldownRemainingMillis)
        effectivePhase == TimerPhase.OVERTIME ->
            "+${formatElapsedMillis(timer.overtimeMillis)}"
        timer.phase == TimerPhase.IDLE && timer.isFreeSit -> "∞"
        timer.isFreeSit -> formatElapsedMillis(timer.elapsedMillis)
        timer.inOpenEndedFinalStage && effectivePhase == TimerPhase.RUNNING ->
            formatElapsedMillis(timer.stageRemainingMillis)
        else -> formatClockMillis(timer.remainingMillis)
    }

    val stageBanner = when {
        timer.hasStages && effectivePhase == TimerPhase.RUNNING -> {
            val stageNum = timer.currentStageIndex + 1
            if (timer.inOpenEndedFinalStage) {
                "Stage $stageNum/${timer.stages.size} · ${timer.currentStageLabel} · Open-ended"
            } else {
                "Stage $stageNum/${timer.stages.size} · ${timer.currentStageLabel} (${formatClockMillis(timer.stageRemainingMillis)})"
            }
        }
        timer.hasStages && timer.phase == TimerPhase.IDLE -> {
            "${timer.stages.size} stages · ${timer.stages.joinToString(" → ") { it.label }}"
        }
        else -> null
    }

    val liveAmbient = remember(timer.activeAmbientSoundId, activePreset.ambientSound) {
        val soundId = timer.activeAmbientSoundId?.takeIf { it.isNotBlank() }
            ?: activePreset.ambientSound
        AmbientSound.fromId(soundId)
    }

    val currentBreathCycle = remember(timer.targetBreathCycles, timer.elapsedMillis, timer.phase, breathCadence) {
        if (timer.targetBreathCycles > 0 && timer.phase == TimerPhase.RUNNING) {
            val cycleMs = (breathCadence.totalCycleTenths * 100L).coerceAtLeast(1_000L)
            ((timer.elapsedMillis / cycleMs).toInt() + 1).coerceIn(1, timer.targetBreathCycles)
        } else {
            0
        }
    }

    val subtitle = when (timer.phase) {
        TimerPhase.IDLE -> when {
            timer.hasStages -> "Tap to edit stages in Settings"
            activePreset.hasBreathCycleTarget && activePreset.warmupSec > 0 ->
                "${activePreset.breathCycleCount} breaths · ~${formatMinutesSeconds(timer.totalDurationSec)} · ${activePreset.warmupSec}s prepare"
            activePreset.hasBreathCycleTarget ->
                "${activePreset.breathCycleCount} breaths · ~${formatMinutesSeconds(timer.totalDurationSec)}"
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
            pacerPhase.warmupLabel
        } else {
            "Settle in"
        }
        TimerPhase.RUNNING -> when {
            showBreathPacer && timer.targetBreathCycles > 0 ->
                "Breath $currentBreathCycle / ${timer.targetBreathCycles} · ${pacerPhase.label}"
            showBreathPacer ->
                pacerPhase.label
            timer.isRetreatBreak ->
                "Mindful break"
            timer.inOpenEndedFinalStage ->
                "Open-ended stillness"
            silentMode && timer.isFreeSit ->
                "Open session · Silent"
            silentMode ->
                "Silent · Vibe only"
            liveAmbient != AmbientSound.SILENCE ->
                liveAmbient.displayName
            timer.isFreeSit ->
                "Open session"
            else ->
                "In stillness"
        }
        TimerPhase.OVERTIME -> "Overtime"
        TimerPhase.COOLOFF -> "Gentle re-entry"
        TimerPhase.PAUSED -> when {
            timer.pausedByInterruption -> "Paused · Call or audio"
            timer.pausedFromPhase == TimerPhase.WARMUP -> "Paused · Settle in"
            timer.pausedFromPhase == TimerPhase.COOLOFF -> "Paused · Gentle re-entry"
            timer.pausedFromPhase == TimerPhase.OVERTIME -> "Paused · Overtime"
            else -> "Paused"
        }
        TimerPhase.COMPLETED -> "Complete"
    }

    val activeRitualFrameText = when (effectivePhase) {
        TimerPhase.WARMUP -> timer.openingText.trim().takeIf { it.isNotEmpty() }
        TimerPhase.COOLOFF -> timer.closingText.trim().takeIf { it.isNotEmpty() }
        else -> null
    }

    val clockActionLabel = when {
        timer.phase == TimerPhase.IDLE && timer.hasStages -> "Edit session stages in settings"
        timer.phase == TimerPhase.IDLE -> "Change session duration"
        hideClockDigits -> "Show timer clock"
        timer.phase == TimerPhase.RUNNING || timer.phase == TimerPhase.OVERTIME -> "Hide timer clock"
        else -> null
    }

    val clockAccessibilityText = when {
        hideClockDigits && timer.targetBreathCycles > 0 && currentBreathCycle > 0 ->
            "Clock hidden during meditation. Breath $currentBreathCycle of ${timer.targetBreathCycles}, ${pacerPhase.label}."
        hideClockDigits -> "Clock hidden during meditation."
        timer.phase == TimerPhase.IDLE && activePreset.hasBreathCycleTarget ->
            "${activePreset.breathCycleCount} breaths session, approximately ${formatSessionDurationReadable(timer.totalDurationSec)}."
        timer.phase == TimerPhase.IDLE && timer.isFreeSit ->
            "Untimed open session. $subtitle"
        timer.phase == TimerPhase.IDLE ->
            "${formatSessionDurationReadable(timer.totalDurationSec)} meditation timer. ${stageBanner.orEmpty()} $subtitle"
        timer.phase == TimerPhase.WARMUP ->
            "Preparing to practice, ${((timer.warmupRemainingMillis + 999L) / 1000L)} seconds."
        timer.phase == TimerPhase.COOLOFF ->
            "Gentle re-entry, ${formatMinutesSeconds(((timer.cooldownRemainingMillis + 999L) / 1000L).toInt())}."
        timer.phase == TimerPhase.OVERTIME ->
            "Overtime, plus ${formatMinutesSeconds((timer.overtimeMillis / 1000L).toInt())}."
        timer.phase == TimerPhase.PAUSED ->
            "Paused at $displayText. ${stageBanner.orEmpty()}"
        timer.isFreeSit || timer.inOpenEndedFinalStage ->
            "Open session elapsed, $displayText."
        timer.targetBreathCycles > 0 && currentBreathCycle > 0 ->
            "Breath $currentBreathCycle of ${timer.targetBreathCycles}, ${pacerPhase.label}. $displayText remaining."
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
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clearAndSetSemantics {},
        ) {
            val strokePx = if (highVis) 5.5.dp.toPx() else 4.dp.toPx()
            val radius = (size.minDimension - strokePx * 4f) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Optional 4-phase breath-pacing visual halo OR gentle ambient breath glow
            if (showBreathPacer) {
                val pacerRadius = if (reduceMotion) {
                    radius * 0.94f
                } else {
                    radius * (0.68f + 0.38f * pacerProgress)
                }
                val isHoldPhase = pacerPhase == BreathPhase.HOLD_IN || pacerPhase == BreathPhase.HOLD_OUT
                val ringColor = when (pacerPhase) {
                    BreathPhase.INHALE_TOP_UP -> primaryColor.copy(alpha = 0.92f)
                    BreathPhase.HOLD_IN -> primaryColor
                    BreathPhase.HOLD_OUT -> secondaryColor.copy(alpha = 0.65f)
                    else -> secondaryColor
                }
                val pacerAlpha = when (pacerPhase) {
                    BreathPhase.INHALE_TOP_UP -> 0.36f
                    BreathPhase.HOLD_IN -> 0.34f
                    BreathPhase.HOLD_OUT -> 0.11f
                    else -> 0.12f + 0.24f * pacerProgress
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ringColor.copy(alpha = pacerAlpha * 0.85f),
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
                    color = ringColor.copy(
                        alpha = when (pacerPhase) {
                            BreathPhase.INHALE_TOP_UP -> if (highVis) 0.92f else 0.82f
                            BreathPhase.HOLD_IN -> if (highVis) 0.88f else 0.78f
                            BreathPhase.HOLD_OUT -> if (highVis) 0.45f else 0.30f
                            else -> (0.28f + 0.45f * pacerProgress).coerceIn(0f, 0.85f)
                        }
                    ),
                    radius = pacerRadius * 0.88f,
                    center = center,
                    style = Stroke(
                        width = when {
                            isHoldPhase && highVis -> 3.6.dp.toPx()
                            isHoldPhase -> 2.6.dp.toPx()
                            highVis -> 3.dp.toPx()
                            else -> 2.dp.toPx()
                        }
                    ),
                )
            } else if (isRunning) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = breathScale * dialArcDim),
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

            // Calm full breathing ring for active untimed Open Session or open-ended final stage
            if ((timer.isFreeSit || timer.inOpenEndedFinalStage) &&
                effectivePhase == TimerPhase.RUNNING
            ) {
                val ringAlpha = if (timer.phase == TimerPhase.RUNNING) {
                    (0.32f + breathScale * 2.8f).coerceIn(0.30f, 0.80f)
                } else {
                    0.42f
                }
                drawCircle(
                    color = primaryColor.copy(alpha = ringAlpha * dialArcDim),
                    radius = radius,
                    center = center,
                    style = Stroke(width = strokePx * 1.15f),
                )
            }

            // Interval bell & stage transition milestone dots along the ring (timed mode)
            if (effectivePhase != TimerPhase.WARMUP && effectivePhase != TimerPhase.COOLOFF && timer.totalDurationSec > 0) {
                timer.intervalMilestonesSec.forEach { milestoneSec ->
                    val frac = milestoneSec.toFloat() / timer.totalDurationSec.toFloat()
                    val angleRad = (-90.0 + frac * 360.0) * PI / 180.0
                    val dotX = center.x + (radius * cos(angleRad)).toFloat()
                    val dotY = center.y + (radius * sin(angleRad)).toFloat()
                    val passed = timer.elapsedMeditationSec >= milestoneSec
                    drawCircle(
                        color = if (passed) {
                            primaryColor.copy(alpha = dialArcDim)
                        } else {
                            secondaryColor.copy(alpha = (if (highVis) 0.95f else 0.7f) * dialArcDim)
                        },
                        radius = if (highVis) 4.dp.toPx() else 3.2.dp.toPx(),
                        center = Offset(dotX, dotY),
                    )
                }
            }

            // Progress arc (warmup, timed session, or cool-off) — unified warm palette
            if (animatedProgress > 0.001f) {
                val arcColor = if (effectivePhase == TimerPhase.WARMUP || effectivePhase == TimerPhase.COOLOFF) {
                    primaryColor.copy(alpha = (if (highVis) 0.78f else 0.58f) * dialArcDim)
                } else {
                    primaryColor.copy(alpha = dialArcDim)
                }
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
                    color = arcColor.copy(alpha = arcColor.alpha * 0.30f),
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
                    if (canDoubleTapPause) {
                        val toggleLabel = if (timer.phase == TimerPhase.PAUSED) {
                            "Resume session"
                        } else {
                            "Pause session"
                        }
                        customActions = listOf(
                            CustomAccessibilityAction(label = toggleLabel) {
                                latestOnDoubleTapTogglePause()
                                true
                            }
                        )
                    }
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
                    // Subtle 2-4 px/min OLED pixel-shift while the dim indicator stays on screen
                    val pixelShiftMinute = ((timer.elapsedMillis + timer.overtimeMillis) / 60_000L).toInt()
                    val shiftOffsetsPx = remember {
                        listOf(
                            IntOffset(0, 0),
                            IntOffset(3, 2),
                            IntOffset(6, 0),
                            IntOffset(3, -3),
                            IntOffset(0, -6),
                            IntOffset(-3, -3),
                            IntOffset(-6, 0),
                            IntOffset(-3, 3),
                        )
                    }
                    val dotShift = if (reduceMotion) {
                        IntOffset.Zero
                    } else {
                        shiftOffsetsPx[pixelShiftMinute.mod(shiftOffsetsPx.size)]
                    }
                    val hintAlpha by animateFloatAsState(
                        targetValue = if (showTapHint || highVis) (if (highVis) 0.9f else 0.7f) else 0f,
                        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 700),
                        label = "hidden_clock_hint_alpha",
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .offset { dotShift }
                            .padding(vertical = 14.dp)
                            .clearAndSetSemantics {},
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(primaryColor.copy(alpha = (0.6f + breathScale * 2f) * dialTextDim)),
                        )
                        if (showBreathPacer) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (timer.targetBreathCycles > 0 && currentBreathCycle > 0) {
                                    "Breath $currentBreathCycle / ${timer.targetBreathCycles} · ${pacerPhase.label}"
                                } else {
                                    pacerPhase.label
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f),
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
                            color = when (effectivePhase) {
                                TimerPhase.WARMUP, TimerPhase.COOLOFF ->
                                    MaterialTheme.colorScheme.onBackground.copy(
                                        alpha = (if (highVis) 0.94f else 0.86f) * dialTextDim,
                                    )
                                TimerPhase.OVERTIME ->
                                    MaterialTheme.colorScheme.primary.copy(alpha = dialTextDim)
                                else ->
                                    MaterialTheme.colorScheme.onBackground.copy(alpha = dialTextDim)
                            },
                        )

                        if (stageBanner != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stageBanner,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = dialTextDim),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(modifier = Modifier.height(5.dp))

                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = dialTextDim),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        if (activeRitualFrameText != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = activeRitualFrameText,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = CormorantFontFamily,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 16.sp,
                                    lineHeight = 20.sp,
                                ),
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f * dialTextDim),
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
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
