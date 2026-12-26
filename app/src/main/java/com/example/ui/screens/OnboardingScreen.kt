package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import com.example.ui.theme.AppIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.quotes.ContemplativeQuotes
import com.example.data.quotes.QuoteTradition
import com.example.data.stats.StreakCalculator
import com.example.ui.StillnessAccessibility
import com.example.ui.components.CustomDailyGoalDialog
import com.example.ui.components.DAILY_GOAL_PRESET_SECONDS
import com.example.ui.components.QuiesceBrandMark
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.StillnessTheme
import java.util.Locale

private const val TOTAL_ONBOARDING_STEPS = 3

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    initialTraditions: Set<QuoteTradition>,
    initialDurationSec: Int,
    initialDailyGoalSeconds: Int,
    initialReminderEnabled: Boolean,
    initialReminderHour: Int,
    initialReminderMinute: Int,
    initialReminderSkipIfGoalMet: Boolean,
    initialWarmupSec: Int,
    initialHighVisibility: Boolean,
    initialKeepScreenAwake: Boolean,
    initialVisualBellCue: Boolean,
    pureBlackBackground: Boolean,
    isBatteryOptimizationIgnored: Boolean = true,
    statusMessage: String?,
    onClearStatusMessage: () -> Unit,
    onRestoreBackup: (Uri) -> Unit,
    onComplete: (
        traditions: Set<QuoteTradition>,
        durationSec: Int,
        dailyGoalSeconds: Int,
        reminderEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int,
        reminderSkipIfGoalMet: Boolean,
        warmupSec: Int,
        highVisibilityMode: Boolean,
        keepScreenAwake: Boolean,
        visualBellCue: Boolean,
    ) -> Unit,
    onSkip: () -> Unit,
) {
    val context = LocalContext.current
    val reduceMotion = remember(context) { StillnessAccessibility.isReduceMotionEnabled(context) }
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            snackbarHostState.showSnackbar(statusMessage)
            onClearStatusMessage()
        }
    }

    var step by rememberSaveable { mutableIntStateOf(0) }
    var selectedTraditionsEncoded by rememberSaveable {
        mutableStateOf(QuoteTradition.encodeSelection(initialTraditions))
    }
    val selectedTraditions = remember(selectedTraditionsEncoded) {
        QuoteTradition.decodeSelection(selectedTraditionsEncoded)
    }
    var sampleOffset by remember(selectedTraditions) { mutableIntStateOf(0) }

    var selectedDurationSec by rememberSaveable {
        mutableIntStateOf(if (initialDurationSec >= 0) initialDurationSec else 20 * 60)
    }
    var dailyGoalSeconds by rememberSaveable { mutableIntStateOf(initialDailyGoalSeconds.coerceIn(0, 180 * 60)) }
    var reminderEnabled by rememberSaveable { mutableStateOf(initialReminderEnabled) }
    var reminderHour by rememberSaveable { mutableIntStateOf(initialReminderHour.coerceIn(0, 23)) }
    var reminderMinute by rememberSaveable { mutableIntStateOf(initialReminderMinute.coerceIn(0, 59)) }
    var reminderSkipIfGoalMet by rememberSaveable { mutableStateOf(initialReminderSkipIfGoalMet) }
    var showReminderTimePicker by remember { mutableStateOf(false) }
    var showCustomGoalDialog by remember { mutableStateOf(false) }

    var selectedWarmupSec by rememberSaveable { mutableIntStateOf(initialWarmupSec.coerceIn(0, 60)) }
    var highVisibility by rememberSaveable { mutableStateOf(initialHighVisibility) }
    var keepScreenAwake by rememberSaveable { mutableStateOf(initialKeepScreenAwake) }
    var visualBellCue by rememberSaveable { mutableStateOf(initialVisualBellCue) }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let(onRestoreBackup)
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            reminderEnabled = true
        }
    }

    BackHandler(enabled = step > 0) {
        step = (step - 1).coerceAtLeast(0)
    }

    // Wrap in StillnessTheme with live highVisibility so toggling High-Visibility Mode previews immediately
    StillnessTheme(
        pureBlackBackground = pureBlackBackground,
        highVisibilityMode = highVisibility,
    ) {
        val fontScale = LocalDensity.current.fontScale
        val cleanSans = highVisibility || fontScale >= 1.3f

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.semantics {
                                stateDescription = "Step ${step + 1} of $TOTAL_ONBOARDING_STEPS"
                            },
                        ) {
                            repeat(TOTAL_ONBOARDING_STEPS) { idx ->
                                val active = idx <= step
                                Box(
                                    modifier = Modifier
                                        .width(if (idx == step) 28.dp else 12.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (active) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                            }
                                        )
                                )
                            }
                        }

                        TextButton(
                            onClick = onSkip,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("onboarding_skip_button"),
                        ) {
                            Text(
                                text = "Skip",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (step > 0) {
                                OutlinedButton(
                                    onClick = { step -= 1 },
                                    shape = RoundedCornerShape(28.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 54.dp)
                                        .testTag("onboarding_back_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Back")
                                }
                            }

                            if (step < TOTAL_ONBOARDING_STEPS - 1) {
                                Button(
                                    onClick = { step += 1 },
                                    shape = RoundedCornerShape(28.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 54.dp)
                                        .testTag("onboarding_continue_button"),
                                ) {
                                    Text(
                                        text = "Continue",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            } else {
                                Button(
                                    onClick = {
                                        StillnessAccessibility.hapticStart(context)
                                        onComplete(
                                            selectedTraditions,
                                            selectedDurationSec,
                                            dailyGoalSeconds,
                                            reminderEnabled,
                                            reminderHour,
                                            reminderMinute,
                                            reminderSkipIfGoalMet,
                                            selectedWarmupSec,
                                            highVisibility,
                                            keepScreenAwake,
                                            visualBellCue,
                                        )
                                    },
                                    shape = RoundedCornerShape(28.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 54.dp)
                                        .testTag("onboarding_begin_button"),
                                ) {
                                    Text(
                                        text = "Begin Practice",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        fadeIn(tween(if (reduceMotion) 0 else 260)) togetherWith
                            fadeOut(tween(if (reduceMotion) 0 else 160))
                    },
                    label = "onboarding_step",
                ) { currentStep ->
                    Column(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        when (currentStep) {
                            0 -> OnboardingQuotesStep(
                                selectedTraditions = selectedTraditions,
                                sampleOffset = sampleOffset,
                                cleanSans = cleanSans,
                                reduceMotion = reduceMotion,
                                onToggleTradition = { tradition ->
                                    val updated = when (tradition) {
                                        QuoteTradition.NONE -> emptySet()
                                        QuoteTradition.ALL -> QuoteTradition.selectableTraditions.toSet()
                                        else -> if (tradition in selectedTraditions) {
                                            selectedTraditions - tradition
                                        } else {
                                            selectedTraditions + tradition
                                        }
                                    }
                                    selectedTraditionsEncoded = QuoteTradition.encodeSelection(updated)
                                    sampleOffset = 0
                                },
                                onNextSample = { sampleOffset += 1 },
                                onRestoreBackupClick = {
                                    restoreBackupLauncher.launch(
                                        arrayOf(
                                            "application/json",
                                            "text/csv",
                                            "text/comma-separated-values",
                                            "text/plain",
                                            "*/*",
                                        )
                                    )
                                },
                            )
                            1 -> OnboardingRhythmStep(
                                selectedDurationSec = selectedDurationSec,
                                dailyGoalSeconds = dailyGoalSeconds,
                                reminderEnabled = reminderEnabled,
                                reminderHour = reminderHour,
                                reminderMinute = reminderMinute,
                                reminderSkipIfGoalMet = reminderSkipIfGoalMet,
                                is24Hour = is24Hour,
                                cleanSans = cleanSans,
                                onSelectDuration = { selectedDurationSec = it },
                                onSelectDailyGoal = { dailyGoalSeconds = it },
                                onOpenCustomDailyGoal = { showCustomGoalDialog = true },
                                onToggleReminder = { enabled ->
                                    if (!enabled) {
                                        reminderEnabled = false
                                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            reminderEnabled = true
                                        } else {
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    } else {
                                        reminderEnabled = true
                                    }
                                },
                                onToggleReminderSkipIfGoalMet = { reminderSkipIfGoalMet = it },
                                onEditReminderTime = { showReminderTimePicker = true },
                            )
                            else -> OnboardingComfortStep(
                                selectedWarmupSec = selectedWarmupSec,
                                highVisibility = highVisibility,
                                keepScreenAwake = keepScreenAwake,
                                visualBellCue = visualBellCue,
                                cleanSans = cleanSans,
                                isBatteryOptimizationIgnored = isBatteryOptimizationIgnored,
                                onSelectWarmup = { selectedWarmupSec = it },
                                onToggleHighVisibility = { highVisibility = it },
                                onToggleKeepAwake = { keepScreenAwake = it },
                                onToggleVisualBellCue = { visualBellCue = it },
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }

        if (showReminderTimePicker) {
            val pickerState = rememberTimePickerState(
                initialHour = reminderHour,
                initialMinute = reminderMinute,
                is24Hour = is24Hour,
            )
            AlertDialog(
                onDismissRequest = { showReminderTimePicker = false },
                title = { Text("Daily Reminder Time") },
                text = {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        TimePicker(state = pickerState)
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            reminderHour = pickerState.hour
                            reminderMinute = pickerState.minute
                            showReminderTimePicker = false
                        },
                        modifier = Modifier.testTag("onboarding_reminder_time_confirm"),
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showReminderTimePicker = false }) {
                        Text("Cancel")
                    }
                },
            )
        }

        if (showCustomGoalDialog) {
            CustomDailyGoalDialog(
                initialSeconds = dailyGoalSeconds,
                onConfirm = { customSec ->
                    dailyGoalSeconds = customSec
                    showCustomGoalDialog = false
                },
                onDismiss = { showCustomGoalDialog = false },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingQuotesStep(
    selectedTraditions: Set<QuoteTradition>,
    sampleOffset: Int,
    cleanSans: Boolean,
    reduceMotion: Boolean,
    onToggleTradition: (QuoteTradition) -> Unit,
    onNextSample: () -> Unit,
    onRestoreBackupClick: () -> Unit,
) {
    val quotes = remember(selectedTraditions) { ContemplativeQuotes.quotesFor(selectedTraditions) }
    val previewQuote = remember(selectedTraditions, sampleOffset) {
        ContemplativeQuotes.sampleQuote(selectedTraditions, offset = sampleOffset)
    }
    val allSelected = selectedTraditions.size == QuoteTradition.selectableTraditions.size
    val noneSelected = selectedTraditions.isEmpty()

    QuiesceBrandMark(
        size = 76.dp,
        showHalo = true,
        modifier = Modifier.padding(top = 6.dp, bottom = 14.dp),
    )

    Text(
        text = "Welcome to Quiesce",
        style = if (cleanSans) {
            MaterialTheme.typography.headlineMedium.copy(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
            )
        } else {
            MaterialTheme.typography.displayMedium
        },
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )

    Spacer(modifier = Modifier.height(4.dp))

    Text(
        text = "CONTEMPLATIVE TIMER",
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.4.sp),
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
    )

    Spacer(modifier = Modifier.height(10.dp))

    Text(
        text = "A quiet, distraction-free space for daily meditation. Choose one or more contemplative traditions for your home screen—or keep it completely quote-free.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 420.dp),
    )

    Spacer(modifier = Modifier.height(22.dp))

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "CONTEMPLATIVE QUOTES · SELECT ONE OR MORE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuoteTradition.selectableTraditions.forEach { tradition ->
                val isSelected = tradition in selectedTraditions
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggleTradition(tradition) },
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
                    modifier = Modifier.testTag("onboarding_tradition_${tradition.id}"),
                )
            }

            FilterChip(
                selected = allSelected,
                onClick = { onToggleTradition(QuoteTradition.ALL) },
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
                modifier = Modifier.testTag("onboarding_tradition_${QuoteTradition.ALL.id}"),
            )

            FilterChip(
                selected = noneSelected,
                onClick = { onToggleTradition(QuoteTradition.NONE) },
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
                modifier = Modifier.testTag("onboarding_tradition_${QuoteTradition.NONE.id}"),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_quote_preview"),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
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
                            text = ContemplativeQuotes.selectionSubtitle(selectedTraditions),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (quotes.size > 1) {
                        TextButton(
                            onClick = onNextSample,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("onboarding_next_sample_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sample", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                )

                Crossfade(
                    targetState = previewQuote,
                    animationSpec = tween(durationMillis = if (reduceMotion) 0 else 280),
                    label = "onboarding_quote_crossfade",
                ) { current ->
                    if (current != null) {
                        Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                            Text(
                                text = "“${current.text}”",
                                style = if (cleanSans) {
                                    MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = FontFamily.SansSerif,
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = 24.sp,
                                    )
                                } else {
                                    MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = CormorantFontFamily,
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 19.sp,
                                        lineHeight = 25.sp,
                                    )
                                },
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "— ${current.source}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else {
                        Text(
                            text = "Quiet and unadorned. No quotes will appear beneath the clock or on your home screen widgets.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            TextButton(
                onClick = onRestoreBackupClick,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("onboarding_restore_backup_button"),
            ) {
                Icon(
                    imageVector = AppIcons.Upload,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Already have a backup file? Restore",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingRhythmStep(
    selectedDurationSec: Int,
    dailyGoalSeconds: Int,
    reminderEnabled: Boolean,
    reminderHour: Int,
    reminderMinute: Int,
    reminderSkipIfGoalMet: Boolean,
    is24Hour: Boolean,
    cleanSans: Boolean,
    onSelectDuration: (Int) -> Unit,
    onSelectDailyGoal: (Int) -> Unit,
    onOpenCustomDailyGoal: () -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onToggleReminderSkipIfGoalMet: (Boolean) -> Unit,
    onEditReminderTime: () -> Unit,
) {
    Spacer(modifier = Modifier.height(10.dp))

    Text(
        text = "Daily Rhythm",
        style = if (cleanSans) {
            MaterialTheme.typography.headlineMedium.copy(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
            )
        } else {
            MaterialTheme.typography.displayMedium
        },
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
        text = "Choose your usual session length, daily goal, and optional reminder. Bells, strike patterns, and profiles can be customized anytime in Settings.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 420.dp),
    )

    Spacer(modifier = Modifier.height(22.dp))

    // Starting Session Length
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "STARTING SESSION LENGTH",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(10.dp))
            val durationOptions = listOf(
                0 to "Open Session",
                5 * 60 to "5 min",
                10 * 60 to "10 min",
                15 * 60 to "15 min",
                20 * 60 to "20 min",
                30 * 60 to "30 min",
                45 * 60 to "45 min",
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                durationOptions.forEach { (sec, label) ->
                    FilterChip(
                        selected = selectedDurationSec == sec,
                        onClick = { onSelectDuration(sec) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.testTag("onboarding_duration_$sec"),
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Daily Practice Goal & Reminder
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "DAILY PRACTICE GOAL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tracks your 30-day presence and weekly rhythm with grace days. Choose Any to count any logged session, or set a custom time.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            val isCustomGoal = dailyGoalSeconds !in DAILY_GOAL_PRESET_SECONDS
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DAILY_GOAL_PRESET_SECONDS.forEach { sec ->
                    FilterChip(
                        selected = dailyGoalSeconds == sec,
                        onClick = { onSelectDailyGoal(sec) },
                        label = { Text(StreakCalculator.formatGoalShort(sec)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.testTag("onboarding_goal_${sec}s"),
                    )
                }
                FilterChip(
                    selected = isCustomGoal,
                    onClick = onOpenCustomDailyGoal,
                    label = {
                        Text(
                            if (isCustomGoal) {
                                "Custom · ${StreakCalculator.formatGoalShort(dailyGoalSeconds)}"
                            } else {
                                "Custom"
                            }
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.testTag("onboarding_goal_custom"),
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 14.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
            )

            OnboardingSwitchRow(
                title = "Gentle Daily Reminder",
                subtitle = if (reminderEnabled) {
                    "Quiet notification daily at ${formatReminderTimeLabel(reminderHour, reminderMinute, is24Hour)}"
                } else {
                    "Receive one calm nudge each day to practice."
                },
                checked = reminderEnabled,
                onCheckedChange = onToggleReminder,
                testTag = "onboarding_toggle_reminder",
            )

            if (reminderEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onEditReminderTime,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("onboarding_reminder_time_button"),
                ) {
                    Icon(
                        imageVector = AppIcons.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Change time · ${formatReminderTimeLabel(reminderHour, reminderMinute, is24Hour)}")
                }

                Spacer(modifier = Modifier.height(10.dp))

                OnboardingSwitchRow(
                    title = "Skip once daily goal is met",
                    subtitle = if (reminderSkipIfGoalMet) {
                        "Only notifies if you haven't reached today's goal yet."
                    } else {
                        "Always notifies at your scheduled time each day."
                    },
                    checked = reminderSkipIfGoalMet,
                    onCheckedChange = onToggleReminderSkipIfGoalMet,
                    testTag = "onboarding_toggle_reminder_skip_goal",
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingComfortStep(
    selectedWarmupSec: Int,
    highVisibility: Boolean,
    keepScreenAwake: Boolean,
    visualBellCue: Boolean,
    cleanSans: Boolean,
    isBatteryOptimizationIgnored: Boolean,
    onSelectWarmup: (Int) -> Unit,
    onToggleHighVisibility: (Boolean) -> Unit,
    onToggleKeepAwake: (Boolean) -> Unit,
    onToggleVisualBellCue: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    Spacer(modifier = Modifier.height(10.dp))

    Text(
        text = "Comfort & Accessibility",
        style = if (cleanSans) {
            MaterialTheme.typography.headlineMedium.copy(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
            )
        } else {
            MaterialTheme.typography.displayMedium
        },
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
        text = "Tailor Quiesce for settling into practice, dim rooms, and glasses-off readability.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 420.dp),
    )

    Spacer(modifier = Modifier.height(22.dp))

    // Warm-Up / Settle-In Delay
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "SETTLE-IN WARM-UP DELAY",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Quiet countdown after pressing Start so you can set down your phone and settle in before the opening bell.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))

            val warmupOptions = listOf(
                0 to "None",
                5 to "5s",
                10 to "10s",
                15 to "15s",
                30 to "30s",
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                warmupOptions.forEach { (sec, label) ->
                    FilterChip(
                        selected = selectedWarmupSec == sec,
                        onClick = { onSelectWarmup(sec) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.testTag("onboarding_warmup_$sec"),
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Display & Accessibility toggles
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "DISPLAY & ACCESSIBILITY",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(12.dp))

            OnboardingSwitchRow(
                title = "High-Visibility Mode",
                subtitle = "Thicker digits, clearer button labels, and stronger contrast — ideal when meditating without glasses.",
                checked = highVisibility,
                onCheckedChange = onToggleHighVisibility,
                testTag = "onboarding_toggle_high_visibility",
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
            )

            OnboardingSwitchRow(
                title = "Keep Screen Dimly Awake",
                subtitle = "Prevents sleep during sessions while yielding to lower Adaptive Brightness in dark rooms.",
                checked = keepScreenAwake,
                onCheckedChange = onToggleKeepAwake,
                testTag = "onboarding_toggle_keep_awake",
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
            )

            OnboardingSwitchRow(
                title = "Visual Bell Pulse",
                subtitle = "Soft amber ring glow whenever a bell chimes — helpful in silent rooms or for deaf and hard-of-hearing practice.",
                checked = visualBellCue,
                onCheckedChange = onToggleVisualBellCue,
                testTag = "onboarding_toggle_visual_bell",
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Optional zero-permission Background Reliability Check
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "BACKGROUND TIMER RELIABILITY",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isBatteryOptimizationIgnored) {
                    "Unrestricted — Android will not pause Quiesce during long locked-screen sits."
                } else {
                    "Optional: on some devices, setting Quiesce to Unrestricted in Battery Settings keeps long locked-screen bells punctual."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!isBatteryOptimizationIgnored) {
                Spacer(modifier = Modifier.height(10.dp))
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
                        .testTag("onboarding_battery_settings_button"),
                ) {
                    Text("Check Battery Settings")
                }
            }
        }
    }
}

private fun formatReminderTimeLabel(hour: Int, minute: Int, is24Hour: Boolean): String {
    if (is24Hour) {
        return String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
    }
    val amPm = if (hour < 12) "AM" else "PM"
    val displayHour = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return String.format(Locale.getDefault(), "%d:%02d %s", displayHour, minute, amPm)
}

@Composable
private fun OnboardingSwitchRow(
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
            .clip(RoundedCornerShape(10.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .semantics(mergeDescendants = true) {
                stateDescription = if (checked) "On" else "Off"
            }
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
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
        )
    }
}
