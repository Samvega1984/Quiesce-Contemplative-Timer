package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import com.example.ui.theme.AppIcons
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.StillnessApplication
import com.example.data.local.MeditationSession
import com.example.data.local.PersonalQuote
import com.example.data.model.ConsistencyDisplayMode
import com.example.data.quotes.QuoteResolver
import com.example.data.quotes.QuoteSourceMode
import com.example.data.quotes.QuoteTradition
import com.example.data.stats.StreakCalculator
import com.example.ui.components.CustomDailyGoalDialog
import com.example.ui.components.DAILY_GOAL_PRESET_SECONDS
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.DeepCharcoal
import com.example.ui.theme.PureBlack
import com.example.ui.theme.StillnessTheme
import kotlinx.coroutines.launch

class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val manager = AppWidgetManager.getInstance(this)
        val info = manager.getAppWidgetInfo(appWidgetId)
        val isQuoteProvider = info?.provider?.className == StillnessQuoteWidgetProvider::class.java.name
        val defaultMode = if (isQuoteProvider) WidgetDisplayMode.QUOTE else WidgetDisplayMode.AUTO
        val providerClass: Class<*> = if (isQuoteProvider) {
            StillnessQuoteWidgetProvider::class.java
        } else {
            StillnessCompactWidgetProvider::class.java
        }

        val initialConfig = WidgetPrefsStore.load(this, appWidgetId, defaultMode)
        val app = application as StillnessApplication

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            val scope = rememberCoroutineScope()
            var surfaceStyle by remember { mutableStateOf(initialConfig.surfaceStyle) }
            var displayMode by remember { mutableStateOf(initialConfig.displayMode) }
            var dailyGoalSeconds by remember { mutableIntStateOf(10 * 60) }
            var highVisibilityMode by remember { mutableStateOf(false) }
            var pureBlackBackground by remember { mutableStateOf(true) }
            var consistencyMode by remember { mutableStateOf(ConsistencyDisplayMode.PRESENCE_AND_GRACE) }
            var weeklyGraceDays by remember { mutableIntStateOf(1) }
            var quoteTraditions by remember { mutableStateOf<Set<QuoteTradition>>(emptySet()) }
            var quoteSourceMode by remember { mutableStateOf(QuoteSourceMode.TRADITIONS) }
            var favoriteBuiltInQuoteKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
            var pinnedQuoteKey by remember { mutableStateOf<String?>(null) }
            var personalQuotes by remember { mutableStateOf<List<PersonalQuote>>(emptyList()) }
            var quoteOffset by remember { mutableIntStateOf(0) }
            var allSessions by remember { mutableStateOf<List<MeditationSession>>(emptyList()) }

            LaunchedEffect(Unit) {
                val prefs = app.preferencesRepository.getPreferencesOnce()
                val sessions = app.repository.getAllSessionsOnce()
                val personal = app.repository.getAllPersonalQuotesOnce()
                allSessions = sessions
                personalQuotes = personal
                dailyGoalSeconds = prefs.dailyGoalSeconds
                highVisibilityMode = prefs.highVisibilityMode
                pureBlackBackground = prefs.pureBlackBackground
                consistencyMode = prefs.consistencyDisplayMode
                weeklyGraceDays = prefs.weeklyGraceDays
                quoteTraditions = prefs.quoteTraditions
                quoteSourceMode = prefs.quoteSourceMode
                favoriteBuiltInQuoteKeys = prefs.favoriteBuiltInQuoteKeys
                pinnedQuoteKey = prefs.pinnedQuoteKey
                quoteOffset = prefs.effectiveQuoteOffset()
            }

            val previewSnapshot = remember(allSessions, dailyGoalSeconds, weeklyGraceDays) {
                StillnessWidgetUpdater.computeSnapshotForSeconds(
                    sessions = allSessions,
                    dailyGoalSeconds = dailyGoalSeconds,
                    weeklyGraceDays = weeklyGraceDays,
                )
            }

            StillnessTheme(
                pureBlackBackground = pureBlackBackground,
                highVisibilityMode = highVisibilityMode,
            ) {
                WidgetConfigScreen(
                    surfaceStyle = surfaceStyle,
                    displayMode = displayMode,
                    dailyGoalSeconds = dailyGoalSeconds,
                    quoteTraditions = quoteTraditions,
                    quoteSourceMode = quoteSourceMode,
                    personalQuotes = personalQuotes,
                    favoriteBuiltInQuoteKeys = favoriteBuiltInQuoteKeys,
                    pinnedQuoteKey = pinnedQuoteKey,
                    quoteOffset = quoteOffset,
                    consistencyMode = consistencyMode,
                    snapshot = previewSnapshot,
                    onSelectSurface = { surfaceStyle = it },
                    onSelectMode = { displayMode = it },
                    onSelectGoal = { dailyGoalSeconds = it },
                    onCancel = { finish() },
                    onSave = {
                        scope.launch {
                            WidgetPrefsStore.save(
                                this@WidgetConfigActivity,
                                appWidgetId,
                                initialConfig.copy(
                                    surfaceStyle = surfaceStyle,
                                    displayMode = displayMode,
                                ),
                            )
                            app.preferencesRepository.setDailyGoalSeconds(dailyGoalSeconds)
                            StillnessWidgetUpdater.updateSingleBlocking(
                                context = this@WidgetConfigActivity,
                                appWidgetId = appWidgetId,
                                defaultMode = defaultMode,
                                providerClass = providerClass,
                            )
                            StillnessWidgetUpdater.updateAllAsync(this@WidgetConfigActivity)

                            val resultValue = Intent().apply {
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            }
                            setResult(Activity.RESULT_OK, resultValue)
                            finish()
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WidgetConfigScreen(
    surfaceStyle: WidgetSurfaceStyle,
    displayMode: WidgetDisplayMode,
    dailyGoalSeconds: Int,
    quoteTraditions: Set<QuoteTradition>,
    quoteSourceMode: QuoteSourceMode,
    personalQuotes: List<PersonalQuote>,
    favoriteBuiltInQuoteKeys: Set<String>,
    pinnedQuoteKey: String?,
    quoteOffset: Int,
    consistencyMode: ConsistencyDisplayMode,
    snapshot: WidgetSnapshot,
    onSelectSurface: (WidgetSurfaceStyle) -> Unit,
    onSelectMode: (WidgetDisplayMode) -> Unit,
    onSelectGoal: (Int) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val sampleQuote = remember(
        quoteTraditions,
        quoteSourceMode,
        personalQuotes,
        favoriteBuiltInQuoteKeys,
        pinnedQuoteKey,
        quoteOffset,
    ) {
        QuoteResolver.resolveDisplayQuote(
            traditions = quoteTraditions,
            sourceMode = quoteSourceMode,
            personalQuotes = personalQuotes,
            favoriteBuiltInKeys = favoriteBuiltInQuoteKeys,
            pinnedQuoteKey = pinnedQuoteKey,
            offset = quoteOffset,
        )
    }
    var showCustomGoalDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Configure Widget", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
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
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Live preview
                WidgetPreviewCard(
                    surfaceStyle = surfaceStyle,
                    showQuote = displayMode != WidgetDisplayMode.COMPACT,
                    consistencyMode = consistencyMode,
                    snapshot = snapshot,
                    quoteText = sampleQuote?.quote?.text,
                    quoteSource = sampleQuote?.quote?.source,
                )

                // Surface style options
                ConfigSection(title = "WIDGET SURFACE") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WidgetSurfaceStyle.entries.forEach { style ->
                            FilterChip(
                                selected = surfaceStyle == style,
                                onClick = { onSelectSurface(style) },
                                label = { Text(style.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("widget_style_${style.id}"),
                            )
                        }
                    }
                }

                // Display mode options
                ConfigSection(title = "CONTENT OPTION") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WidgetDisplayMode.entries.forEach { mode ->
                            FilterChip(
                                selected = displayMode == mode,
                                onClick = { onSelectMode(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("widget_mode_${mode.id}"),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = displayMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Daily Goal
                ConfigSection(title = "DAILY PRACTICE GOAL") {
                    Text(
                        text = "Streaks and the widget checkmark count days you reach this daily goal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val isCustomGoal = dailyGoalSeconds !in DAILY_GOAL_PRESET_SECONDS
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DAILY_GOAL_PRESET_SECONDS.forEach { goalSec ->
                            FilterChip(
                                selected = dailyGoalSeconds == goalSec,
                                onClick = { onSelectGoal(goalSec) },
                                label = { Text(StreakCalculator.formatGoalShort(goalSec)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                ),
                                modifier = Modifier.testTag("widget_goal_${goalSec}s"),
                            )
                        }
                        FilterChip(
                            selected = isCustomGoal,
                            onClick = { showCustomGoalDialog = true },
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
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary,
                            ),
                            modifier = Modifier.testTag("widget_goal_custom"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onSave,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("widget_config_save_button"),
                ) {
                    Text("Save Widget")
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showCustomGoalDialog) {
        CustomDailyGoalDialog(
            initialSeconds = dailyGoalSeconds,
            onConfirm = { customSec ->
                onSelectGoal(customSec)
                showCustomGoalDialog = false
            },
            onDismiss = { showCustomGoalDialog = false },
        )
    }
}

@Composable
private fun WidgetPreviewCard(
    surfaceStyle: WidgetSurfaceStyle,
    showQuote: Boolean,
    consistencyMode: ConsistencyDisplayMode,
    snapshot: WidgetSnapshot,
    quoteText: String?,
    quoteSource: String?,
) {
    val showFlame = consistencyMode == ConsistencyDisplayMode.CLASSIC_STREAK
    val bgColor = when (surfaceStyle) {
        WidgetSurfaceStyle.PURE_BLACK -> PureBlack
        WidgetSurfaceStyle.DEEP_CHARCOAL -> DeepCharcoal
        WidgetSurfaceStyle.TRANSLUCENT -> androidx.compose.ui.graphics.Color(0xBF0E0E11)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(22.dp),
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = bgColor,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = if (showQuote) Modifier.fillMaxWidth() else Modifier.size(96.dp),
        ) {
            if (!showQuote) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (!showFlame) Arrangement.End else Arrangement.SpaceBetween,
                    ) {
                        if (showFlame) {
                            Icon(
                                AppIcons.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (snapshot.dailyGoalMet) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = when (consistencyMode) {
                            ConsistencyDisplayMode.CLASSIC_STREAK -> "${snapshot.currentStreak}"
                            ConsistencyDisplayMode.PRESENCE_AND_GRACE -> "${snapshot.daysLast30}/30"
                            ConsistencyDisplayMode.HIDE_ALL_STATS -> "Sit"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (showFlame) {
                            Icon(
                                AppIcons.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(11.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                        }
                        Text(
                            text = when (consistencyMode) {
                                ConsistencyDisplayMode.CLASSIC_STREAK -> "${snapshot.longestStreak}"
                                ConsistencyDisplayMode.PRESENCE_AND_GRACE -> "${snapshot.daysLast7}/7w"
                                ConsistencyDisplayMode.HIDE_ALL_STATS -> "Quiesce"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (showFlame) {
                                Icon(
                                    AppIcons.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = when (consistencyMode) {
                                    ConsistencyDisplayMode.CLASSIC_STREAK -> "${snapshot.currentStreak}d"
                                    ConsistencyDisplayMode.PRESENCE_AND_GRACE -> "${snapshot.daysLast30}/30d"
                                    ConsistencyDisplayMode.HIDE_ALL_STATS -> "Quiesce"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            if (showFlame) {
                                Icon(
                                    AppIcons.EmojiEvents,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                            }
                            Text(
                                text = when (consistencyMode) {
                                    ConsistencyDisplayMode.CLASSIC_STREAK -> "Best ${snapshot.longestStreak}d"
                                    ConsistencyDisplayMode.PRESENCE_AND_GRACE -> "${snapshot.daysLast7}/7 this wk"
                                    ConsistencyDisplayMode.HIDE_ALL_STATS -> "Quiet Practice"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = when {
                                consistencyMode == ConsistencyDisplayMode.HIDE_ALL_STATS ->
                                    if (snapshot.dailyGoalMet) "Practiced" else "Open"
                                snapshot.dailyGoalMet -> "✓ Goal met"
                                else -> StreakCalculator.formatGoalProgress(
                                    todaySeconds = snapshot.todaySeconds,
                                    dailyGoalSeconds = snapshot.dailyGoalSeconds,
                                )
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (snapshot.dailyGoalMet) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }

                    if (quoteText != null && quoteSource != null) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        )

                        Text(
                            text = "“$quoteText”",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = CormorantFontFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                            ),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                            maxLines = 3,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "— $quoteSource",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Quotes are turned off in Settings — widget will display your streak and daily goal.",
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
private fun ConfigSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}
