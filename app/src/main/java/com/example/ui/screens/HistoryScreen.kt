package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import com.example.ui.theme.AppIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import android.text.format.DateFormat
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MeditationSession
import com.example.data.model.AffectStates
import com.example.data.model.ConsistencyDisplayMode
import com.example.data.model.PracticeTags
import com.example.data.stats.CalendarDay
import com.example.data.stats.PracticeInsights
import com.example.data.stats.StreakCalculator
import com.example.ui.StillnessUiState
import com.example.ui.components.HabitCalendarGrid
import com.example.ui.components.MinimalDailyBarChart
import com.example.ui.components.PresenceHeatmapCard
import com.example.ui.components.monthShortName
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class HistoryListFilter { DAY, RECENT, NOTES }
private enum class HistoryCalendarView { CALENDAR, HEATMAP }
private enum class HistoryTimeframeFilter(val label: String) {
    ALL("All time"),
    LAST_30("30 days"),
    THIS_YEAR("This year"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    uiState: StillnessUiState,
    onNavigateBack: () -> Unit,
    onLogManualSession: (CalendarDay, Int, String, String, List<String>, String) -> Unit,
    onUpdateSession: (MeditationSession, Int?, String, String, List<String>, String) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onUndoDeleteSession: () -> Unit,
    onAddCustomTag: (String) -> Unit,
    onRemoveCustomTag: (String) -> Unit,
    onClearStatusMessage: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val today = uiState.today
    var lastKnownToday by remember { mutableStateOf(today) }
    var displayYear by rememberSaveable { mutableIntStateOf(today.year) }
    var displayMonth by rememberSaveable { mutableIntStateOf(today.month) }
    var selectedDay by remember { mutableStateOf(today) }
    var listFilter by rememberSaveable { mutableStateOf(HistoryListFilter.DAY) }
    var calendarView by rememberSaveable { mutableStateOf(HistoryCalendarView.CALENDAR) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedTagFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedProfileFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var timeframeFilter by rememberSaveable { mutableStateOf(HistoryTimeframeFilter.ALL) }
    var insightsExpanded by rememberSaveable { mutableStateOf(false) }
    var chartRangeDays by rememberSaveable { mutableIntStateOf(7) }
    var showManualEntrySheet by rememberSaveable { mutableStateOf(false) }
    var activeDetailSessionId by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(today) {
        if (today != lastKnownToday) {
            if (selectedDay == lastKnownToday) {
                selectedDay = today
                displayYear = today.year
                displayMonth = today.month
            }
            lastKnownToday = today
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            val result = if (msg == "Session deleted" && uiState.canUndoDelete) {
                snackbarHostState.showSnackbar(
                    message = msg,
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short,
                )
            } else {
                snackbarHostState.showSnackbar(msg)
            }
            onClearStatusMessage()
            if (result == SnackbarResult.ActionPerformed) {
                onUndoDeleteSession()
            }
        }
    }

    val stats = uiState.stats
    val barPoints = remember(stats, chartRangeDays, today) {
        StreakCalculator.buildDailySeries(stats, chartRangeDays, today)
    }
    val daysWithNotes = remember(stats.sessionsByDay) {
        stats.sessionsByDay
            .filterValues { list -> list.any { it.notes.isNotBlank() } }
            .keys
    }
    val dailyGoalSeconds = uiState.preferences.dailyGoalSeconds
    val (goalMetDays, partialPracticeDays) = remember(stats.sessionsByDay, dailyGoalSeconds) {
        val met = mutableSetOf<CalendarDay>()
        val partial = mutableSetOf<CalendarDay>()
        stats.sessionsByDay.forEach { (day, daySessions) ->
            val totalSec = daySessions.sumOf { it.durationSeconds }
            if (StreakCalculator.isDayMeetingGoal(totalSec, dailyGoalSeconds)) {
                met.add(day)
            } else if (totalSec > 0) {
                partial.add(day)
            }
        }
        met to partial
    }
    val notedSessions = remember(uiState.sessions) {
        uiState.sessions
            .filter { it.notes.isNotBlank() }
            .sortedByDescending { it.startTimestamp }
    }
    val recentSessions = remember(uiState.sessions) {
        uiState.sessions
            .sortedByDescending { it.startTimestamp }
            .take(20)
    }
    val selectedDaySessions = stats.sessionsByDay[selectedDay].orEmpty()
    val usedTags = remember(uiState.sessions) {
        uiState.sessions.flatMap { it.tagList }.distinct()
    }
    val usedProfiles = remember(uiState.sessions) {
        uiState.sessions.map { it.presetName.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    val hasActiveSearchOrTag = searchQuery.isNotBlank() ||
        selectedTagFilter != null ||
        selectedProfileFilter != null ||
        timeframeFilter != HistoryTimeframeFilter.ALL
    val displayedSessions = remember(
        uiState.sessions,
        listFilter,
        selectedDaySessions,
        recentSessions,
        notedSessions,
        searchQuery,
        selectedTagFilter,
        selectedProfileFilter,
        timeframeFilter,
        today,
    ) {
        if (hasActiveSearchOrTag) {
            val q = searchQuery.trim().lowercase()
            val cutoffMs = when (timeframeFilter) {
                HistoryTimeframeFilter.ALL -> 0L
                HistoryTimeframeFilter.LAST_30 -> System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
                HistoryTimeframeFilter.THIS_YEAR -> Calendar.getInstance().apply {
                    set(Calendar.YEAR, today.year)
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }
            uiState.sessions
                .sortedByDescending { it.startTimestamp }
                .filter { s ->
                    val matchesTime = s.startTimestamp >= cutoffMs
                    val matchesTag = selectedTagFilter == null || selectedTagFilter in s.tagList
                    val matchesProfile = selectedProfileFilter == null || s.presetName.trim() == selectedProfileFilter
                    val matchesQuery = q.isEmpty() ||
                        s.notes.lowercase().contains(q) ||
                        s.presetName.lowercase().contains(q) ||
                        s.affectTag.lowercase().contains(q) ||
                        s.tagList.any { it.lowercase().contains(q) }
                    matchesTime && matchesTag && matchesProfile && matchesQuery
                }
        } else {
            when (listFilter) {
                HistoryListFilter.DAY -> selectedDaySessions
                HistoryListFilter.RECENT -> recentSessions
                HistoryListFilter.NOTES -> notedSessions
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "History & Practice",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("history_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    if (uiState.sessions.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                if (showSearch || hasActiveSearchOrTag) {
                                    showSearch = false
                                    searchQuery = ""
                                    selectedTagFilter = null
                                    selectedProfileFilter = null
                                    timeframeFilter = HistoryTimeframeFilter.ALL
                                } else {
                                    showSearch = true
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("history_search_toggle_button"),
                        ) {
                            Icon(
                                imageVector = if (showSearch || hasActiveSearchOrTag) {
                                    Icons.Rounded.Close
                                } else {
                                    Icons.Rounded.Search
                                },
                                contentDescription = if (showSearch || hasActiveSearchOrTag) {
                                    "Close search"
                                } else {
                                    "Search sessions"
                                },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showManualEntrySheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier.testTag("manual_entry_fab"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_manual_entry),
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                val consistencyMode = uiState.preferences.consistencyDisplayMode
                if (consistencyMode != ConsistencyDisplayMode.HIDE_ALL_STATS) {
                    // Core metrics 2x2 grid (Rolling 30-Day Presence & Weekly Rhythm with Grace Days default)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (consistencyMode == ConsistencyDisplayMode.PRESENCE_AND_GRACE) {
                                    MetricTile(
                                        icon = AppIcons.CalendarMonth,
                                        label = "30-DAY PRESENCE",
                                        value = "${stats.daysLast30}/30",
                                        unit = "days practiced",
                                        highlight = stats.daysLast30 > 0,
                                        modifier = Modifier.weight(1f),
                                    )
                                    val rhythmSubtitle = when {
                                        stats.daysLast7 >= stats.weeklyTargetDays -> "Weekly rhythm met"
                                        stats.graceDaysRemainingLast7 > 0 -> "${stats.graceDaysRemainingLast7} grace left"
                                        else -> "of ${stats.weeklyTargetDays}d target"
                                    }
                                    MetricTile(
                                        icon = AppIcons.EventAvailable,
                                        label = "WEEKLY RHYTHM",
                                        value = "${stats.daysLast7}/${stats.weeklyTargetDays}",
                                        unit = rhythmSubtitle,
                                        highlight = stats.weeklyRhythmIntact && stats.daysLast7 > 0,
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    MetricTile(
                                        icon = AppIcons.LocalFireDepartment,
                                        label = "CURRENT STREAK",
                                        value = "${stats.currentStreak}",
                                        unit = if (stats.currentStreak == 1) "day" else "days",
                                        highlight = stats.currentStreak > 0,
                                        modifier = Modifier.weight(1f),
                                    )
                                    MetricTile(
                                        icon = AppIcons.EmojiEvents,
                                        label = "LONGEST STREAK",
                                        value = "${stats.longestStreak}",
                                        unit = if (stats.longestStreak == 1) "day" else "days",
                                        highlight = false,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MetricTile(
                                    icon = AppIcons.Timelapse,
                                    label = "TOTAL TIME",
                                    value = formatHoursMinutes(stats.totalSeconds),
                                    unit = "${stats.totalSessions} sessions",
                                    highlight = false,
                                    modifier = Modifier.weight(1f),
                                )
                                val avgDisplayValue = if (stats.averageSessionSeconds in 1..59) {
                                    "${stats.averageSessionSeconds}s"
                                } else {
                                    "${(stats.averageSessionSeconds / 60.0).roundToInt()}"
                                }
                                val avgDisplayUnit = if (stats.averageSessionSeconds in 1..59) {
                                    "avg session"
                                } else {
                                    "min avg"
                                }
                                MetricTile(
                                    icon = AppIcons.Schedule,
                                    label = "AVG SESSION",
                                    value = avgDisplayValue,
                                    unit = avgDisplayUnit,
                                    highlight = false,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            // Quiet milestones (shown only in Classic Streak mode)
                            if (consistencyMode == ConsistencyDisplayMode.CLASSIC_STREAK &&
                                stats.unlockedMilestones.isNotEmpty()
                            ) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    stats.unlockedMilestones.forEach { milestone ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
                                            ),
                                        ) {
                                            Text(
                                                text = milestone,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Unified Calendar / 12-Week Presence Heatmap switcher (eliminates duplicate vertical calendars)
                    item(key = "calendar_or_heatmap") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (stats.heatmapWeeks.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FilterChip(
                                        selected = calendarView == HistoryCalendarView.CALENDAR,
                                        onClick = { calendarView = HistoryCalendarView.CALENDAR },
                                        label = { Text("Calendar") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                                        ),
                                        modifier = Modifier.testTag("history_view_calendar"),
                                    )
                                    FilterChip(
                                        selected = calendarView == HistoryCalendarView.HEATMAP,
                                        onClick = { calendarView = HistoryCalendarView.HEATMAP },
                                        label = { Text("12-Week Heatmap") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                        ),
                                        modifier = Modifier.testTag("history_view_heatmap"),
                                    )
                                }
                            }

                            if (calendarView == HistoryCalendarView.HEATMAP && stats.heatmapWeeks.isNotEmpty()) {
                                PresenceHeatmapCard(
                                    heatmapWeeks = stats.heatmapWeeks,
                                    daysLast30 = stats.daysLast30,
                                    weeklyTargetDays = stats.weeklyTargetDays,
                                    daysLast7 = stats.daysLast7,
                                    graceDaysRemaining = if (consistencyMode == ConsistencyDisplayMode.PRESENCE_AND_GRACE) {
                                        stats.graceDaysRemainingLast7
                                    } else {
                                        0
                                    },
                                    onSelectDay = { day ->
                                        selectedDay = day
                                        displayYear = day.year
                                        displayMonth = day.month
                                        listFilter = HistoryListFilter.DAY
                                    },
                                )
                            } else {
                                HabitCalendarGrid(
                                    displayYear = displayYear,
                                    displayMonth = displayMonth,
                                    selectedDay = selectedDay,
                                    completedDays = goalMetDays,
                                    partialDays = partialPracticeDays,
                                    daysWithNotes = daysWithNotes,
                                    today = today,
                                    onSelectDay = {
                                        selectedDay = it
                                        listFilter = HistoryListFilter.DAY
                                    },
                                    onPrevMonth = {
                                        if (displayMonth == 1) {
                                            displayMonth = 12
                                            displayYear--
                                        } else {
                                            displayMonth--
                                        }
                                    },
                                    onNextMonth = {
                                        if (displayMonth == 12) {
                                            displayMonth = 1
                                            displayYear++
                                        } else {
                                            displayMonth++
                                        }
                                    },
                                )
                            }
                        }
                    }

                    // Collapsed-by-default Insights & Daily Trends card (7d/30d bar chart + rhythm, focus & monthly trend)
                    if (uiState.insights.hasData) {
                        item(key = "practice_insights_card") {
                            PracticeInsightsCard(
                                insights = uiState.insights,
                                expanded = insightsExpanded,
                                onToggleExpanded = { insightsExpanded = !insightsExpanded },
                                dailyChartContent = {
                                    MinimalDailyBarChart(
                                        points = barPoints,
                                        rangeDays = chartRangeDays,
                                        onSelectRange = { chartRangeDays = it },
                                    )
                                },
                            )
                        }
                    }
                } else {
                    // Hide-all-stats mode: clean monthly calendar only
                    item(key = "calendar_only") {
                        HabitCalendarGrid(
                            displayYear = displayYear,
                            displayMonth = displayMonth,
                            selectedDay = selectedDay,
                            completedDays = goalMetDays,
                            partialDays = partialPracticeDays,
                            daysWithNotes = daysWithNotes,
                            today = today,
                            onSelectDay = {
                                selectedDay = it
                                listFilter = HistoryListFilter.DAY
                            },
                            onPrevMonth = {
                                if (displayMonth == 1) {
                                    displayMonth = 12
                                    displayYear--
                                } else {
                                    displayMonth--
                                }
                            },
                            onNextMonth = {
                                if (displayMonth == 12) {
                                    displayMonth = 1
                                    displayYear++
                                } else {
                                    displayMonth++
                                }
                            },
                        )
                    }
                }

                // Lightweight journal search & tag filter (revealed on demand via top-bar search button)
                if (uiState.sessions.isNotEmpty() && (showSearch || hasActiveSearchOrTag)) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search reflections, profiles, or tags...") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                trailingIcon = if (searchQuery.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear search",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                } else {
                                    null
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("history_search_input"),
                            )

                            // Timeframe chips
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                HistoryTimeframeFilter.entries.forEach { tf ->
                                    FilterChip(
                                        selected = timeframeFilter == tf,
                                        onClick = { timeframeFilter = tf },
                                        label = { Text(tf.label, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                                        ),
                                        modifier = Modifier.testTag("history_timeframe_${tf.name.lowercase()}"),
                                    )
                                }
                            }

                            if (usedProfiles.size > 1) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    usedProfiles.forEach { profileName ->
                                        val isSelected = selectedProfileFilter == profileName
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                selectedProfileFilter = if (isSelected) null else profileName
                                            },
                                            label = { Text(profileName, style = MaterialTheme.typography.labelSmall) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                                            ),
                                        )
                                    }
                                }
                            }

                            if (usedTags.isNotEmpty()) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    usedTags.forEach { tag ->
                                        val isSelected = selectedTagFilter == tag
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                selectedTagFilter = if (isSelected) null else tag
                                            },
                                            label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.secondary,
                                            ),
                                            modifier = Modifier.testTag("history_tag_filter_${tag.lowercase().replace(' ', '_')}"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Filter chips: Selected Day | Recent | Notes (shown when not actively searching/tag-filtering)
                if (!hasActiveSearchOrTag) {
                    item {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = listFilter == HistoryListFilter.DAY,
                                onClick = { listFilter = HistoryListFilter.DAY },
                                label = {
                                    Text(
                                        if (selectedDay == today) "Today"
                                        else "${monthShortName(selectedDay.month)} ${selectedDay.dayOfMonth}"
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("history_filter_day"),
                            )
                            FilterChip(
                                selected = listFilter == HistoryListFilter.RECENT,
                                onClick = { listFilter = HistoryListFilter.RECENT },
                                label = { Text("Recent") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("history_filter_recent"),
                            )
                            FilterChip(
                                selected = listFilter == HistoryListFilter.NOTES,
                                onClick = { listFilter = HistoryListFilter.NOTES },
                                label = {
                                    Text(
                                        if (notedSessions.isNotEmpty()) "Notes (${notedSessions.size})"
                                        else "Notes"
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("history_filter_notes"),
                            )
                        }
                    }
                }

                // Section header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val sectionTitle = when {
                            hasActiveSearchOrTag -> "Matching Sessions (${displayedSessions.size})"
                            listFilter == HistoryListFilter.DAY -> if (selectedDay == today) {
                                "Today · ${monthShortName(selectedDay.month)} ${selectedDay.dayOfMonth}"
                            } else {
                                "${monthShortName(selectedDay.month)} ${selectedDay.dayOfMonth}, ${selectedDay.year}"
                            }
                            listFilter == HistoryListFilter.RECENT -> "Recent Sessions"
                            else -> "Practice Reflections"
                        }
                        Text(
                            text = sectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { heading() },
                        )
                    }
                }

                if (displayedSessions.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = when {
                                    hasActiveSearchOrTag -> "No sessions match your search or tag filter."
                                    listFilter == HistoryListFilter.DAY -> "No sessions recorded on this date."
                                    listFilter == HistoryListFilter.RECENT -> "No sessions recorded yet."
                                    else -> "No reflection notes recorded yet. Add one after a session or by tapping any entry."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    }
                } else {
                    items(displayedSessions, key = { it.id }) { session ->
                        SessionLogCard(
                            session = session,
                            showDate = hasActiveSearchOrTag || listFilter != HistoryListFilter.DAY,
                            is24Hour = is24Hour,
                            onClick = { activeDetailSessionId = session.id },
                        )
                    }
                }
            }
        }
    }

    val activeDetailSession = activeDetailSessionId?.let { id ->
        uiState.sessions.firstOrNull { it.id == id }
    }
    if (activeDetailSession != null) {
        val detailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeDetailSessionId = null },
            sheetState = detailSheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            SessionDetailSheet(
                session = activeDetailSession,
                is24Hour = is24Hour,
                customPracticeTags = uiState.preferences.customPracticeTags,
                onAddCustomTag = onAddCustomTag,
                onRemoveCustomTag = onRemoveCustomTag,
                onSave = { updatedMinutes, updatedLabel, updatedNotes, updatedTags, updatedAffect ->
                    onUpdateSession(
                        activeDetailSession,
                        updatedMinutes,
                        updatedLabel,
                        updatedNotes,
                        updatedTags,
                        updatedAffect,
                    )
                    activeDetailSessionId = null
                },
                onDelete = {
                    onDeleteSession(activeDetailSession.id)
                    activeDetailSessionId = null
                },
            )
        }
    }

    if (showManualEntrySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showManualEntrySheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            ManualEntrySheet(
                initialDay = selectedDay,
                today = today,
                customPracticeTags = uiState.preferences.customPracticeTags,
                onAddCustomTag = onAddCustomTag,
                onConfirm = { day, minutes, label, notes, tags, affect ->
                    onLogManualSession(day, minutes, label, notes, tags, affect)
                    selectedDay = day
                    displayYear = day.year
                    displayMonth = day.month
                    showManualEntrySheet = false
                },
            )
        }
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    unit: String,
    highlight: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        ),
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = unit,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionLogCard(
    session: MeditationSession,
    showDate: Boolean,
    is24Hour: Boolean,
    onClick: () -> Unit,
) {
    val timeText = remember(session.startTimestamp, showDate, is24Hour) {
        formatHistoryTimestamp(session.startTimestamp, includeDate = showDate, is24Hour = is24Hour)
    }
    val durationLabel = remember(session.durationSeconds) {
        formatLoggedDurationCompact(session.durationSeconds)
    }
    val tags = remember(session.tags) { session.tagList }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClickLabel = "View or edit session",
                onClick = onClick,
            )
            .testTag("session_card_${session.id}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = durationLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "·",
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Text(
                        text = session.presetName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (session.affectTag.isNotBlank() || tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (session.affectTag.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            ) {
                                Text(
                                    text = session.affectTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        tags.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
                if (session.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.EditNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = session.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionDetailSheet(
    session: MeditationSession,
    is24Hour: Boolean,
    customPracticeTags: List<String>,
    onAddCustomTag: (String) -> Unit,
    onRemoveCustomTag: (String) -> Unit,
    onSave: (Int?, String, String, List<String>, String) -> Unit,
    onDelete: () -> Unit,
) {
    val dateText = remember(session.startTimestamp, is24Hour) {
        formatHistoryDetailTimestamp(session.startTimestamp, is24Hour = is24Hour)
    }
    val initialMinutes = (session.durationSeconds / 60.0).roundToInt().coerceIn(1, 360)
    val exactDurationHeader = remember(session.durationSeconds) {
        formatLoggedDurationExact(session.durationSeconds)
    }

    var isEditing by rememberSaveable(session.id) { mutableStateOf(false) }
    var durationDraft by rememberSaveable(session.id, session.durationSeconds) { mutableIntStateOf(initialMinutes) }
    var labelDraft by rememberSaveable(session.id, session.presetName) { mutableStateOf(session.presetName) }
    var noteDraft by rememberSaveable(session.id, session.notes) { mutableStateOf(session.notes) }
    var affectDraft by rememberSaveable(session.id, session.affectTag) { mutableStateOf(session.affectTag) }
    var tagsDraftEncoded by rememberSaveable(session.id, session.tags) { mutableStateOf(session.tags) }
    val tagsDraft = remember(tagsDraftEncoded) { PracticeTags.decode(tagsDraftEncoded).toSet() }
    var promptIndex by rememberSaveable(session.id) { mutableIntStateOf(-1) }
    var showAddTagDialog by remember { mutableStateOf(false) }
    var showManageTagsDialog by remember { mutableStateOf(false) }
    val availableTags = remember(customPracticeTags) { PracticeTags.mergeWithCustom(customPracticeTags) }
    val activePrompt = PracticeTags.REFLECTION_PROMPTS.getOrNull(promptIndex)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$exactDurationHeader · ${session.presetName}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("detail_delete_session_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.cd_delete_session),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (isEditing) {
            Text(
                text = "DURATION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            val dec5Cd = stringResource(R.string.cd_decrease_5_min)
            val inc5Cd = stringResource(R.string.cd_increase_5_min)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                TextButton(
                    onClick = { durationDraft = (durationDraft - 5).coerceAtLeast(1) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = dec5Cd },
                ) { Text("-5") }
                OutlinedButton(
                    onClick = { if (durationDraft > 1) durationDraft-- },
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("detail_duration_minus"),
                ) {
                    Icon(AppIcons.Remove, contentDescription = "Decrease 1 minute")
                }
                Text(
                    text = "$durationDraft min",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                OutlinedButton(
                    onClick = { if (durationDraft < 360) durationDraft++ },
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("detail_duration_plus"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase 1 minute")
                }
                TextButton(
                    onClick = { durationDraft = (durationDraft + 5).coerceAtMost(360) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = inc5Cd },
                ) { Text("+5") }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = labelDraft,
                onValueChange = { labelDraft = it },
                label = { Text("Session label") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("detail_label_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = { promptIndex = (promptIndex + 1) % PracticeTags.REFLECTION_PROMPTS.size },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = AppIcons.Lightbulb,
                        contentDescription = stringResource(R.string.cd_reflection_prompt),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (activePrompt == null) "Prompt" else "Another prompt", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (activePrompt != null) {
                Text(
                    text = activePrompt,
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }

            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                label = { Text("Reflection note") },
                placeholder = { Text(activePrompt ?: "Write a reflection on this session...") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("detail_note_input"),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "STATE AFTER PRACTICE (OPTIONAL)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AffectStates.ALL.forEach { state ->
                    val isSelected = affectDraft == state
                    FilterChip(
                        selected = isSelected,
                        onClick = { affectDraft = if (isSelected) "" else state },
                        label = { Text(state, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.secondary,
                        ),
                        modifier = Modifier
                            .semantics {
                                contentDescription = "Post-sit state: $state"
                            }
                            .testTag("detail_affect_${state.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "PRACTICE TAGS (OPTIONAL)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                availableTags.forEach { tag ->
                    val isSelected = tag in tagsDraft
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            val updated = if (isSelected) tagsDraft - tag else tagsDraft + tag
                            tagsDraftEncoded = PracticeTags.encode(updated.toList())
                        },
                        label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = { showAddTagDialog = true },
                    label = { Text("Custom", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add custom tag",
                            modifier = Modifier.size(14.dp),
                        )
                    },
                    modifier = Modifier.testTag("detail_add_custom_tag_chip"),
                )
                if (customPracticeTags.isNotEmpty()) {
                    FilterChip(
                        selected = false,
                        onClick = { showManageTagsDialog = true },
                        label = { Text("Manage", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("detail_manage_custom_tags_chip"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        durationDraft = initialMinutes
                        labelDraft = session.presetName
                        noteDraft = session.notes
                        affectDraft = session.affectTag
                        tagsDraftEncoded = session.tags
                        isEditing = false
                    },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val updatedMinutes = if (durationDraft != initialMinutes) durationDraft else null
                        onSave(updatedMinutes, labelDraft, noteDraft, tagsDraft.toList(), affectDraft)
                    },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_save_note_button"),
                ) {
                    Text("Save Changes")
                }
            }
        } else {
            if (session.affectTag.isNotBlank() || session.tagList.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (session.affectTag.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        ) {
                            Text(
                                text = session.affectTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                    session.tagList.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "REFLECTION NOTE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                TextButton(
                    onClick = { isEditing = true },
                    modifier = Modifier.testTag("detail_edit_note_button"),
                ) {
                    Text("Edit session")
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("detail_note_display"),
            ) {
                Text(
                    text = session.notes.ifBlank { "No reflection recorded for this session." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (session.notes.isBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    if (showAddTagDialog) {
        AddCustomPracticeTagDialog(
            onConfirm = { newTag ->
                onAddCustomTag(newTag)
                tagsDraftEncoded = PracticeTags.encode((tagsDraft + newTag).toList())
                showAddTagDialog = false
            },
            onDismiss = { showAddTagDialog = false },
        )
    }

    if (showManageTagsDialog) {
        ManageCustomPracticeTagsDialog(
            customTags = customPracticeTags,
            onRemoveTag = { tag ->
                onRemoveCustomTag(tag)
                val updated = tagsDraft.filterNot { it.equals(tag, ignoreCase = true) }
                tagsDraftEncoded = PracticeTags.encode(updated)
            },
            onDismiss = { showManageTagsDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualEntrySheet(
    initialDay: CalendarDay,
    today: CalendarDay,
    customPracticeTags: List<String>,
    onAddCustomTag: (String) -> Unit,
    onConfirm: (CalendarDay, Int, String, String, List<String>, String) -> Unit,
) {
    val initialSafeDay = if (initialDay > today) today else initialDay
    var chosenYear by rememberSaveable { mutableIntStateOf(initialSafeDay.year) }
    var chosenMonth by rememberSaveable { mutableIntStateOf(initialSafeDay.month) }
    var chosenDayOfMonth by rememberSaveable { mutableIntStateOf(initialSafeDay.dayOfMonth) }
    val chosenDay = CalendarDay(chosenYear, chosenMonth, chosenDayOfMonth)
    fun setChosenDay(day: CalendarDay) {
        chosenYear = day.year
        chosenMonth = day.month
        chosenDayOfMonth = day.dayOfMonth
    }
    var minutes by rememberSaveable { mutableIntStateOf(20) }
    var presetLabel by rememberSaveable { mutableStateOf("Offline Practice") }
    var notes by rememberSaveable { mutableStateOf("") }
    var selectedAffect by rememberSaveable { mutableStateOf("") }
    var selectedTagsEncoded by rememberSaveable { mutableStateOf("") }
    val selectedTags = remember(selectedTagsEncoded) { PracticeTags.decode(selectedTagsEncoded).toSet() }
    var promptIndex by rememberSaveable { mutableIntStateOf(-1) }
    var showAddTagDialog by remember { mutableStateOf(false) }
    val availableTags = remember(customPracticeTags) { PracticeTags.mergeWithCustom(customPracticeTags) }
    val activePrompt = PracticeTags.REFLECTION_PROMPTS.getOrNull(promptIndex)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(
            text = "Log Offline Session",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Record an untracked meditation so your practice history stays complete.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Date selector stepper
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = { setChosenDay(chosenDay.minusDays(1)) },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day")
                }

                Text(
                    text = when (chosenDay) {
                        today -> "Today · ${monthShortName(chosenDay.month)} ${chosenDay.dayOfMonth}"
                        today.minusDays(1) -> "Yesterday · ${monthShortName(chosenDay.month)} ${chosenDay.dayOfMonth}"
                        else -> "${monthShortName(chosenDay.month)} ${chosenDay.dayOfMonth}, ${chosenDay.year}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                IconButton(
                    onClick = {
                        val next = chosenDay.plusDays(1)
                        if (next <= today) setChosenDay(next)
                    },
                    enabled = chosenDay < today,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Duration chips + stepper
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(5, 10, 15, 20, 30, 45, 60).forEach { m ->
                FilterChip(
                    selected = minutes == m,
                    onClick = { minutes = m },
                    label = { Text("${m}m") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            OutlinedButton(
                onClick = { if (minutes > 1) minutes-- },
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(48.dp),
            ) {
                Icon(AppIcons.Remove, contentDescription = "Decrease minutes")
            }
            Spacer(modifier = Modifier.width(20.dp))
            Text(
                text = "$minutes min",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(20.dp))
            OutlinedButton(
                onClick = { if (minutes < 240) minutes++ },
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase minutes")
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = presetLabel,
            onValueChange = { presetLabel = it },
            label = { Text("Label") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = { promptIndex = (promptIndex + 1) % PracticeTags.REFLECTION_PROMPTS.size },
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = AppIcons.Lightbulb,
                    contentDescription = stringResource(R.string.cd_reflection_prompt),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (activePrompt == null) "Prompt" else "Another prompt", style = MaterialTheme.typography.labelMedium)
            }
        }
        if (activePrompt != null) {
            Text(
                text = activePrompt,
                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optional)") },
            placeholder = { Text(activePrompt ?: "Optional reflection...") },
            maxLines = 3,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "STATE AFTER PRACTICE (OPTIONAL)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AffectStates.ALL.forEach { state ->
                val isSelected = selectedAffect == state
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedAffect = if (isSelected) "" else state },
                    label = { Text(state, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.secondary,
                    ),
                    modifier = Modifier
                        .semantics {
                            contentDescription = "Post-sit state: $state"
                        }
                        .testTag("manual_affect_${state.lowercase()}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "PRACTICE TAGS (OPTIONAL)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            availableTags.forEach { tag ->
                val isSelected = tag in selectedTags
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        val updated = if (isSelected) selectedTags - tag else selectedTags + tag
                        selectedTagsEncoded = PracticeTags.encode(updated.toList())
                    },
                    label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
            FilterChip(
                selected = false,
                onClick = { showAddTagDialog = true },
                label = { Text("Custom", style = MaterialTheme.typography.labelSmall) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add custom tag",
                        modifier = Modifier.size(14.dp),
                    )
                },
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = { onConfirm(chosenDay, minutes, presetLabel, notes, selectedTags.toList(), selectedAffect) },
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .testTag("confirm_manual_entry_button"),
        ) {
            Text("Log $minutes Minutes")
        }

        Spacer(modifier = Modifier.height(14.dp))
    }

    if (showAddTagDialog) {
        AddCustomPracticeTagDialog(
            onConfirm = { newTag ->
                onAddCustomTag(newTag)
                selectedTagsEncoded = PracticeTags.encode((selectedTags + newTag).toList())
                showAddTagDialog = false
            },
            onDismiss = { showAddTagDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PracticeInsightsCard(
    insights: PracticeInsights,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    dailyChartContent: @Composable () -> Unit = {},
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (expanded) "Collapse practice insights" else "Expand practice insights",
                        onClick = onToggleExpanded,
                    )
                    .semantics {
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .testTag("practice_insights_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Insights,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "INSIGHTS & DAILY TRENDS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (insights.summaryLine.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = insights.summaryLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (expanded) {
                        Icons.Rounded.KeyboardArrowUp
                    } else {
                        Icons.Rounded.KeyboardArrowDown
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    dailyChartContent()

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    // Time-of-Day Rhythm
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Time-of-Day Rhythm",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        insights.timeOfDayBuckets.forEach { bucket ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = bucket.period.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                    Text(
                                        text = "${bucket.sessionCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                ) {
                                    if (bucket.relativeShare > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(bucket.relativeShare.coerceIn(0.06f, 1f))
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(
                                                    if (bucket == insights.peakTimeOfDay) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f)
                                                    }
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Practice Focus (top tags, or top profiles if no tags yet)
                    val focusItems = if (insights.topTags.isNotEmpty()) insights.topTags else insights.topProfiles
                    val focusHeading = if (insights.topTags.isNotEmpty()) "Top Practice Tags" else "Most Practiced Profiles"
                    if (focusItems.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = focusHeading,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            focusItems.forEach { stat ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = stat.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        )
                                        Text(
                                            text = formatHoursMinutes(stat.totalSeconds.toLong()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(stat.relativeShare.coerceIn(0.08f, 1f))
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Monthly Rhythm + Longest Sit
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.padding(end = 12.dp)) {
                            Text(
                                text = "This Month",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatHoursMinutes(insights.thisMonthSeconds.toLong()),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Column(modifier = Modifier.padding(end = 12.dp)) {
                            Text(
                                text = "Last Month",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatHoursMinutes(insights.lastMonthSeconds.toLong()),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Column {
                            Text(
                                text = "Longest Sit",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatHoursMinutes(insights.longestSessionSeconds.toLong()),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCustomPracticeTagDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = { Text("New Practice Tag") },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(PracticeTags.MAX_TAG_LENGTH) },
                placeholder = { Text("e.g., Zazen, Gratitude, Retreat") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleaned = PracticeTags.sanitizeTag(draft)
                    if (cleaned != null) onConfirm(cleaned)
                },
                enabled = PracticeTags.sanitizeTag(draft) != null,
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun ManageCustomPracticeTagsDialog(
    customTags: List<String>,
    onRemoveTag: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = { Text("Manage Custom Tags") },
        text = {
            if (customTags.isEmpty()) {
                Text(
                    text = "No custom tags saved.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Removing a custom tag removes it from future tag suggestions; past sessions keep their recorded tags.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    customTags.forEach { tag ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            IconButton(
                                onClick = { onRemoveTag(tag) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("manage_remove_tag_${tag.lowercase()}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Remove custom tag $tag",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
    )
}

private fun formatHoursMinutes(totalSeconds: Long): String {
    if (totalSeconds in 1L..59L) return "${totalSeconds}s"
    val totalMinutes = (totalSeconds / 60.0).roundToInt()
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return when {
        hours == 0 -> "${mins}m"
        mins == 0 -> "${hours}h"
        else -> "${hours}h ${mins}m"
    }
}

internal fun formatHistoryTimestamp(
    epochMillis: Long,
    includeDate: Boolean,
    is24Hour: Boolean,
    locale: Locale = Locale.getDefault(),
): String {
    val timePattern = if (is24Hour) "HH:mm" else "h:mm a"
    val pattern = if (includeDate) "MMM d · $timePattern" else timePattern
    return SimpleDateFormat(pattern, locale).format(Date(epochMillis))
}

internal fun formatHistoryDetailTimestamp(
    epochMillis: Long,
    is24Hour: Boolean,
    locale: Locale = Locale.getDefault(),
): String {
    val timePattern = if (is24Hour) "HH:mm" else "h:mm a"
    return SimpleDateFormat("EEE, MMM d · $timePattern", locale).format(Date(epochMillis))
}

internal fun formatLoggedDurationCompact(durationSeconds: Int): String {
    if (durationSeconds < 60) return "${durationSeconds.coerceAtLeast(1)}s"
    val roundedMin = ((durationSeconds + 30) / 60).coerceAtLeast(1)
    return "${roundedMin}m"
}

internal fun formatLoggedDurationExact(durationSeconds: Int): String {
    val safeSec = durationSeconds.coerceAtLeast(1)
    val mins = safeSec / 60
    val remSec = safeSec % 60
    return when {
        mins == 0 -> "${remSec}s"
        remSec == 0 -> "$mins min"
        else -> "${mins}m ${remSec}s"
    }
}
