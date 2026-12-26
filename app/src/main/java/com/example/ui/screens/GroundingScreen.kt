package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.StillnessAccessibility
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.LocalHighVisibilityMode
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos

private const val GROUNDING_DURATION_SEC = 120
private const val GROUNDING_INHALE_MS = 4_000L
private const val GROUNDING_EXHALE_MS = 6_000L
private const val GROUNDING_CYCLE_MS = GROUNDING_INHALE_MS + GROUNDING_EXHALE_MS

private val GROUNDING_CUES = listOf(
    "Keep your eyes softly open and feel both feet resting on the floor.",
    "Notice three ordinary sounds in the room around you.",
    "Let your gaze rest gently on one calm, solid object nearby.",
    "Unclench your jaw, let your shoulders drop, and feel your hands resting.",
    "Sense the steady weight of your body supported beneath you.",
    "Take a slow breath out, letting the room hold you at your own pace.",
)

/**
 * Calm, eyes-open exteroceptive Grounding escape hatch for moments when closing the eyes
 * or sitting inward feels unsettling. Uses a gentle 4s inhale / 6s exhale Sage Mist horizon wave
 * and sensory anchors with zero judgment or auto-kickout.
 */
@Composable
fun GroundingScreen(
    onReturnToTimer: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val highVis = LocalHighVisibilityMode.current
    val fontScale = LocalDensity.current.fontScale
    var reduceMotion by remember(context) { mutableStateOf(StillnessAccessibility.isReduceMotionEnabled(context)) }
    val cleanSans = highVis || fontScale >= 1.3f

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reduceMotion = StillnessAccessibility.isReduceMotionEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var cycleResetKey by remember { mutableIntStateOf(0) }
    var elapsedSec by remember(cycleResetKey) { mutableIntStateOf(0) }
    var breathFraction by remember { mutableFloatStateOf(0.25f) }
    var isInhale by remember { mutableStateOf(true) }

    // 1-second calm timer (keeps counting gently without forcing the user out after 2:00)
    LaunchedEffect(cycleResetKey) {
        while (true) {
            delay(1_000L)
            elapsedSec += 1
        }
    }

    // Smooth 4s inhale / 6s exhale wave (respects system Reduce Motion)
    LaunchedEffect(cycleResetKey, reduceMotion) {
        if (reduceMotion) {
            var tickMs = 0L
            while (true) {
                val cyclePos = tickMs % GROUNDING_CYCLE_MS
                isInhale = cyclePos < GROUNDING_INHALE_MS
                breathFraction = if (isInhale) 0.80f else 0.25f
                delay(200L)
                tickMs += 200L
            }
        } else {
            val startNanos = withFrameNanos { it }
            while (true) {
                val frameNanos = withFrameNanos { it }
                val elapsedMs = ((frameNanos - startNanos) / 1_000_000L).coerceAtLeast(0L)
                val cyclePos = elapsedMs % GROUNDING_CYCLE_MS
                if (cyclePos < GROUNDING_INHALE_MS) {
                    isInhale = true
                    val t = cyclePos.toFloat() / GROUNDING_INHALE_MS.toFloat()
                    breathFraction = (0.5f - 0.5f * cos(PI * t)).toFloat()
                } else {
                    isInhale = false
                    val t = (cyclePos - GROUNDING_INHALE_MS).toFloat() / GROUNDING_EXHALE_MS.toFloat()
                    breathFraction = (0.5f + 0.5f * cos(PI * t)).toFloat()
                }
            }
        }
    }

    val remainingSec = (GROUNDING_DURATION_SEC - elapsedSec).coerceAtLeast(0)
    val cueIndex = (elapsedSec / 20) % GROUNDING_CUES.size
    val sageColor = MaterialTheme.colorScheme.secondary
    val surfaceBorder = MaterialTheme.colorScheme.outline.copy(alpha = if (highVis) 0.92f else 0.72f)
    val reduceMotionRingAlpha by animateFloatAsState(
        targetValue = if (isInhale) {
            if (highVis) 0.94f else 0.84f
        } else {
            if (highVis) 0.50f else 0.36f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 450),
        label = "grounding_reduce_motion_alpha",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 18.dp)
            .testTag("grounding_screen"),
        contentAlignment = Alignment.Center,
    ) {
        val compactHeight = maxHeight < 620.dp || fontScale >= 1.35f
        val circleDiameter = when {
            maxHeight < 540.dp -> 164.dp
            compactHeight -> 188.dp
            else -> 220.dp
        }
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Calm header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = sageColor.copy(alpha = if (highVis) 0.22f else 0.14f),
                    border = BorderStroke(1.dp, sageColor.copy(alpha = if (highVis) 0.65f else 0.35f)),
                ) {
                    Text(
                        text = "Eyes-Open Grounding",
                        style = MaterialTheme.typography.labelLarge,
                        color = sageColor,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (remainingSec > 0) {
                        "%02d:%02d".format(remainingSec / 60, remainingSec % 60)
                    } else {
                        "Take as long as you need"
                    },
                    style = if (remainingSec > 0) {
                        MaterialTheme.typography.headlineMedium
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
            }

            Spacer(modifier = Modifier.height(if (compactHeight) 16.dp else 20.dp))

            // Center 4s inhale / 6s exhale visual anchor + exteroceptive cue
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier.size(circleDiameter),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .clearAndSetSemantics {},
                    ) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxRadius = size.minDimension * 0.46f
                        val activeRadius = if (reduceMotion) {
                            maxRadius * 0.86f
                        } else {
                            maxRadius * (0.56f + 0.44f * breathFraction)
                        }
                        val glowFactor = if (reduceMotion) {
                            if (isInhale) 0.75f else 0.25f
                        } else {
                            breathFraction
                        }
                        val strokeAlpha = if (reduceMotion) {
                            reduceMotionRingAlpha
                        } else {
                            if (highVis) 0.92f else 0.78f
                        }

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    sageColor.copy(alpha = 0.16f + 0.18f * glowFactor),
                                    sageColor.copy(alpha = 0.08f * glowFactor),
                                    Color.Transparent,
                                ),
                                center = center,
                                radius = activeRadius * 1.15f,
                            ),
                            radius = activeRadius * 1.15f,
                            center = center,
                        )
                        drawCircle(
                            color = surfaceBorder,
                            radius = maxRadius,
                            center = center,
                            style = Stroke(width = if (highVis) 2.5.dp.toPx() else 1.5.dp.toPx()),
                        )
                        drawCircle(
                            color = sageColor.copy(alpha = strokeAlpha),
                            radius = activeRadius,
                            center = center,
                            style = Stroke(
                                width = if (highVis) 4.dp.toPx() else 3.dp.toPx(),
                                cap = StrokeCap.Round,
                            ),
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (isInhale) "Breathe in" else "Long breath out",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isInhale) "4 seconds" else "6 seconds",
                            style = MaterialTheme.typography.labelMedium,
                            color = sageColor,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                Crossfade(
                    targetState = GROUNDING_CUES[cueIndex],
                    animationSpec = tween(durationMillis = if (reduceMotion) 0 else 500),
                    label = "grounding_cue_fade",
                ) { cue ->
                    Text(
                        text = cue,
                        style = if (cleanSans) {
                            MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.SansSerif,
                                lineHeight = 26.sp,
                            )
                        } else {
                            MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = CormorantFontFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 23.sp,
                                lineHeight = 30.sp,
                            )
                        },
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                    )
                }
            }

            // Quiet controls at bottom
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                Button(
                    onClick = onReturnToTimer,
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = sageColor,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("grounding_return_button"),
                ) {
                    Text(
                        text = "Return to Timer",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { cycleResetKey += 1 },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("grounding_restart_button"),
                    ) {
                        Text(
                            text = "Restart 2 min",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
