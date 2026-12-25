package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.StillnessApplication
import com.example.data.local.MeditationSession
import com.example.data.model.ConsistencyDisplayMode
import com.example.data.quotes.QuoteResolver
import com.example.data.quotes.ResolvedQuote
import com.example.data.stats.CalendarDay
import com.example.data.stats.StreakCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

data class WidgetSnapshot(
    val currentStreak: Int,
    val longestStreak: Int,
    val daysLast7: Int = 0,
    val daysLast30: Int = 0,
    val weeklyTargetDays: Int = 6,
    val todaySeconds: Int = 0,
    val todayMinutes: Int,
    val dailyGoalSeconds: Int = 10 * 60,
    val dailyGoalMinutes: Int = 10,
    val dailyGoalMet: Boolean,
)

object StillnessWidgetUpdater {

    const val ACTION_NEXT_QUOTE = "com.example.widget.ACTION_NEXT_QUOTE"

    private val updaterScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun computeSnapshot(
        sessions: List<MeditationSession>,
        dailyGoalMinutes: Int,
        today: CalendarDay = CalendarDay.today(),
    ): WidgetSnapshot {
        val goalSec = if (dailyGoalMinutes <= 1) 0 else dailyGoalMinutes.coerceIn(1, 180) * 60
        return computeSnapshotForSeconds(sessions, goalSec, today)
    }

    fun computeSnapshotForSeconds(
        sessions: List<MeditationSession>,
        dailyGoalSeconds: Int,
        today: CalendarDay = CalendarDay.today(),
        weeklyGraceDays: Int = 1,
    ): WidgetSnapshot {
        val clampedGoalSec = dailyGoalSeconds.coerceIn(0, 180 * 60)
        val stats = StreakCalculator.compute(
            sessions = sessions,
            today = today,
            dailyGoalSeconds = clampedGoalSec,
            weeklyGraceDays = weeklyGraceDays,
        )
        val todaySeconds = stats.sessionsByDay[today].orEmpty().sumOf { it.durationSeconds }
        val todayMinutes = todaySeconds / 60
        val goalMin = if (clampedGoalSec <= 0) 1 else ((clampedGoalSec + 59) / 60).coerceIn(1, 180)
        return WidgetSnapshot(
            currentStreak = stats.currentStreak,
            longestStreak = stats.longestStreak,
            daysLast7 = stats.daysLast7,
            daysLast30 = stats.daysLast30,
            weeklyTargetDays = stats.weeklyTargetDays,
            todaySeconds = todaySeconds,
            todayMinutes = todayMinutes,
            dailyGoalSeconds = clampedGoalSec,
            dailyGoalMinutes = goalMin,
            dailyGoalMet = stats.hasMetDailyGoalToday,
        )
    }

    fun updateAllAsync(context: Context) {
        val appContext = context.applicationContext
        updaterScope.launch {
            updateAllBlocking(appContext)
        }
    }

    suspend fun updateAllBlocking(context: Context) {
        val app = context.applicationContext as? StillnessApplication ?: return
        val manager = AppWidgetManager.getInstance(context)
        val compactIds = manager.getAppWidgetIds(
            ComponentName(context, StillnessCompactWidgetProvider::class.java)
        )
        val quoteIds = manager.getAppWidgetIds(
            ComponentName(context, StillnessQuoteWidgetProvider::class.java)
        )
        if (compactIds.isEmpty() && quoteIds.isEmpty()) return

        val sessions = app.repository.getAllSessionsOnce()
        val personalQuotes = app.repository.getAllPersonalQuotesOnce()
        val prefs = app.preferencesRepository.getPreferencesOnce()
        if (prefs.reminderEnabled) {
            app.reminderScheduler.ensureScheduledIfMissing(prefs.reminderHour, prefs.reminderMinute)
        }
        if (prefs.mindfulnessBellEnabled) {
            app.mindfulnessBellScheduler.ensureScheduledIfMissing(
                intervalMin = prefs.mindfulnessBellIntervalMin,
                startHour = prefs.mindfulnessBellStartHour,
                endHour = prefs.mindfulnessBellEndHour,
                randomEnabled = prefs.mindfulnessBellRandomEnabled,
                randomCountPerDay = prefs.mindfulnessBellRandomCountPerDay,
            )
        }
        val today = CalendarDay.today()
        val snapshot = computeSnapshotForSeconds(
            sessions = sessions,
            dailyGoalSeconds = prefs.dailyGoalSeconds,
            today = today,
            weeklyGraceDays = prefs.weeklyGraceDays,
        )
        val quoteOffset = prefs.effectiveQuoteOffset(today)
        val resolvedQuote = QuoteResolver.resolveDisplayQuote(
            traditions = prefs.quoteTraditions,
            sourceMode = prefs.quoteSourceMode,
            personalQuotes = personalQuotes,
            favoriteBuiltInKeys = prefs.favoriteBuiltInQuoteKeys,
            pinnedQuoteKey = prefs.pinnedQuoteKey,
            day = today,
            offset = quoteOffset,
        )

        compactIds.forEach { id ->
            val options = manager.getAppWidgetOptions(id)
            val views = buildResponsiveViews(
                context = context,
                appWidgetId = id,
                options = options,
                snapshot = snapshot,
                resolvedQuote = resolvedQuote,
                consistencyMode = prefs.consistencyDisplayMode,
                defaultMode = WidgetDisplayMode.AUTO,
                providerClass = StillnessCompactWidgetProvider::class.java,
            )
            manager.updateAppWidget(id, views)
        }

        quoteIds.forEach { id ->
            val options = manager.getAppWidgetOptions(id)
            val views = buildResponsiveViews(
                context = context,
                appWidgetId = id,
                options = options,
                snapshot = snapshot,
                resolvedQuote = resolvedQuote,
                consistencyMode = prefs.consistencyDisplayMode,
                defaultMode = WidgetDisplayMode.QUOTE,
                providerClass = StillnessQuoteWidgetProvider::class.java,
            )
            manager.updateAppWidget(id, views)
        }
    }

    suspend fun updateSingleBlocking(
        context: Context,
        appWidgetId: Int,
        defaultMode: WidgetDisplayMode,
        providerClass: Class<*>,
    ) {
        val app = context.applicationContext as? StillnessApplication ?: return
        val manager = AppWidgetManager.getInstance(context)
        val sessions = app.repository.getAllSessionsOnce()
        val personalQuotes = app.repository.getAllPersonalQuotesOnce()
        val prefs = app.preferencesRepository.getPreferencesOnce()
        if (prefs.reminderEnabled) {
            app.reminderScheduler.ensureScheduledIfMissing(prefs.reminderHour, prefs.reminderMinute)
        }
        if (prefs.mindfulnessBellEnabled) {
            app.mindfulnessBellScheduler.ensureScheduledIfMissing(
                intervalMin = prefs.mindfulnessBellIntervalMin,
                startHour = prefs.mindfulnessBellStartHour,
                endHour = prefs.mindfulnessBellEndHour,
                randomEnabled = prefs.mindfulnessBellRandomEnabled,
                randomCountPerDay = prefs.mindfulnessBellRandomCountPerDay,
            )
        }
        val today = CalendarDay.today()
        val snapshot = computeSnapshotForSeconds(
            sessions = sessions,
            dailyGoalSeconds = prefs.dailyGoalSeconds,
            today = today,
            weeklyGraceDays = prefs.weeklyGraceDays,
        )
        val quoteOffset = prefs.effectiveQuoteOffset(today)
        val resolvedQuote = QuoteResolver.resolveDisplayQuote(
            traditions = prefs.quoteTraditions,
            sourceMode = prefs.quoteSourceMode,
            personalQuotes = personalQuotes,
            favoriteBuiltInKeys = prefs.favoriteBuiltInQuoteKeys,
            pinnedQuoteKey = prefs.pinnedQuoteKey,
            day = today,
            offset = quoteOffset,
        )
        val options = manager.getAppWidgetOptions(appWidgetId)

        val views = buildResponsiveViews(
            context = context,
            appWidgetId = appWidgetId,
            options = options,
            snapshot = snapshot,
            resolvedQuote = resolvedQuote,
            consistencyMode = prefs.consistencyDisplayMode,
            defaultMode = defaultMode,
            providerClass = providerClass,
        )
        manager.updateAppWidget(appWidgetId, views)
    }

    private fun buildResponsiveViews(
        context: Context,
        appWidgetId: Int,
        options: Bundle,
        snapshot: WidgetSnapshot,
        resolvedQuote: ResolvedQuote?,
        consistencyMode: ConsistencyDisplayMode,
        defaultMode: WidgetDisplayMode,
        providerClass: Class<*>,
    ): RemoteViews {
        val config = WidgetPrefsStore.load(context, appWidgetId, defaultMode)
        val compact1x1 = buildCompact1x1(context, snapshot, consistencyMode, config)
        val mediumWide = buildMediumWide(context, snapshot, consistencyMode, config)
        val largeQuote = if (resolvedQuote == null) {
            mediumWide
        } else {
            buildLargeQuote(
                context = context,
                appWidgetId = appWidgetId,
                snapshot = snapshot,
                resolvedQuote = resolvedQuote,
                consistencyMode = consistencyMode,
                config = config,
                providerClass = providerClass,
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return when (config.displayMode) {
                WidgetDisplayMode.AUTO -> RemoteViews(
                    mapOf(
                        SizeF(40f, 40f) to compact1x1,
                        SizeF(140f, 40f) to mediumWide,
                        SizeF(150f, 105f) to largeQuote,
                    )
                )
                WidgetDisplayMode.COMPACT -> RemoteViews(
                    mapOf(
                        SizeF(40f, 40f) to compact1x1,
                        SizeF(140f, 40f) to mediumWide,
                    )
                )
                WidgetDisplayMode.QUOTE -> RemoteViews(
                    mapOf(
                        SizeF(40f, 40f) to compact1x1,
                        SizeF(130f, 95f) to largeQuote,
                    )
                )
            }
        }

        // Pre-API 31 responsive fallback using AppWidgetManager bounds
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        return when (config.displayMode) {
            WidgetDisplayMode.COMPACT -> if (minW >= 140) mediumWide else compact1x1
            WidgetDisplayMode.QUOTE -> if (minW in 1..115 && minH in 1..95) compact1x1 else largeQuote
            WidgetDisplayMode.AUTO -> when {
                minW >= 150 && minH >= 105 -> largeQuote
                minW >= 140 -> mediumWide
                else -> compact1x1
            }
        }
    }

    private fun buildCompact1x1(
        context: Context,
        snapshot: WidgetSnapshot,
        consistencyMode: ConsistencyDisplayMode,
        config: WidgetInstanceConfig,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_compact_1x1)
        applySurface(views, config.surfaceStyle)

        val showFlame = consistencyMode == ConsistencyDisplayMode.CLASSIC_STREAK
        views.setViewVisibility(R.id.widget_flame_icon, if (showFlame) View.VISIBLE else View.GONE)
        if (showFlame) {
            views.setImageViewResource(
                R.id.widget_flame_icon,
                if (snapshot.currentStreak > 0) R.drawable.ic_widget_flame else R.drawable.ic_widget_flame_dim,
            )
        }
        views.setImageViewResource(
            R.id.widget_goal_icon,
            if (snapshot.dailyGoalMet) R.drawable.ic_widget_goal_met else R.drawable.ic_widget_goal_pending,
        )
        val primaryText = when (consistencyMode) {
            ConsistencyDisplayMode.CLASSIC_STREAK -> snapshot.currentStreak.toString()
            ConsistencyDisplayMode.PRESENCE_AND_GRACE -> "${snapshot.daysLast30}/30"
            ConsistencyDisplayMode.HIDE_ALL_STATS -> "Sit"
        }
        val secondaryText = when (consistencyMode) {
            ConsistencyDisplayMode.CLASSIC_STREAK -> snapshot.longestStreak.toString()
            ConsistencyDisplayMode.PRESENCE_AND_GRACE -> "${snapshot.daysLast7}/7w"
            ConsistencyDisplayMode.HIDE_ALL_STATS -> if (snapshot.dailyGoalMet) "Today ✓" else "Quiesce"
        }
        views.setTextViewText(R.id.widget_current_streak, primaryText)
        views.setTextViewText(R.id.widget_longest_streak, secondaryText)
        views.setContentDescription(R.id.widget_root, buildWidgetAccessibilitySummary(snapshot, consistencyMode))

        views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context))
        return views
    }

    private fun buildMediumWide(
        context: Context,
        snapshot: WidgetSnapshot,
        consistencyMode: ConsistencyDisplayMode,
        config: WidgetInstanceConfig,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_medium_wide)
        applySurface(views, config.surfaceStyle)

        val showFlame = consistencyMode == ConsistencyDisplayMode.CLASSIC_STREAK
        views.setViewVisibility(R.id.widget_flame_icon, if (showFlame) View.VISIBLE else View.GONE)
        if (showFlame) {
            views.setImageViewResource(
                R.id.widget_flame_icon,
                if (snapshot.currentStreak > 0) R.drawable.ic_widget_flame else R.drawable.ic_widget_flame_dim,
            )
        }
        views.setTextViewText(
            R.id.widget_current_streak,
            when (consistencyMode) {
                ConsistencyDisplayMode.CLASSIC_STREAK -> "${snapshot.currentStreak}d"
                ConsistencyDisplayMode.PRESENCE_AND_GRACE -> "${snapshot.daysLast30}/30d"
                ConsistencyDisplayMode.HIDE_ALL_STATS -> "Quiesce"
            },
        )
        views.setTextViewText(
            R.id.widget_longest_streak,
            when (consistencyMode) {
                ConsistencyDisplayMode.CLASSIC_STREAK -> "${snapshot.longestStreak}d"
                ConsistencyDisplayMode.PRESENCE_AND_GRACE -> "${snapshot.daysLast7}/7 this wk"
                ConsistencyDisplayMode.HIDE_ALL_STATS -> "Contemplative Timer"
            },
        )

        views.setInt(
            R.id.widget_goal_pill,
            "setBackgroundResource",
            if (snapshot.dailyGoalMet) R.drawable.widget_pill_goal_met else R.drawable.widget_pill_goal_pending,
        )
        views.setImageViewResource(
            R.id.widget_goal_icon,
            if (snapshot.dailyGoalMet) R.drawable.ic_widget_goal_met else R.drawable.ic_widget_goal_pending,
        )
        views.setTextViewText(
            R.id.widget_goal_label,
            if (consistencyMode == ConsistencyDisplayMode.HIDE_ALL_STATS) {
                if (snapshot.dailyGoalMet) "Practiced" else "Open"
            } else {
                formatGoalLabel(snapshot)
            },
        )
        views.setContentDescription(R.id.widget_root, buildWidgetAccessibilitySummary(snapshot, consistencyMode))

        views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context))
        return views
    }

    private fun buildLargeQuote(
        context: Context,
        appWidgetId: Int,
        snapshot: WidgetSnapshot,
        resolvedQuote: ResolvedQuote,
        consistencyMode: ConsistencyDisplayMode,
        config: WidgetInstanceConfig,
        providerClass: Class<*>,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_large_quote)
        applySurface(views, config.surfaceStyle)

        val showFlame = consistencyMode == ConsistencyDisplayMode.CLASSIC_STREAK
        views.setViewVisibility(R.id.widget_flame_icon, if (showFlame) View.VISIBLE else View.GONE)
        if (showFlame) {
            views.setImageViewResource(
                R.id.widget_flame_icon,
                if (snapshot.currentStreak > 0) R.drawable.ic_widget_flame else R.drawable.ic_widget_flame_dim,
            )
        }
        views.setTextViewText(
            R.id.widget_current_streak,
            when (consistencyMode) {
                ConsistencyDisplayMode.CLASSIC_STREAK -> "${snapshot.currentStreak}d"
                ConsistencyDisplayMode.PRESENCE_AND_GRACE -> "${snapshot.daysLast30}/30d"
                ConsistencyDisplayMode.HIDE_ALL_STATS -> "Quiesce"
            },
        )
        views.setTextViewText(
            R.id.widget_longest_streak,
            when (consistencyMode) {
                ConsistencyDisplayMode.CLASSIC_STREAK -> "Best ${snapshot.longestStreak}d"
                ConsistencyDisplayMode.PRESENCE_AND_GRACE -> "${snapshot.daysLast7}/7 this wk"
                ConsistencyDisplayMode.HIDE_ALL_STATS -> "Quiet Practice"
            },
        )

        views.setInt(
            R.id.widget_goal_pill,
            "setBackgroundResource",
            if (snapshot.dailyGoalMet) R.drawable.widget_pill_goal_met else R.drawable.widget_pill_goal_pending,
        )
        views.setImageViewResource(
            R.id.widget_goal_icon,
            if (snapshot.dailyGoalMet) R.drawable.ic_widget_goal_met else R.drawable.ic_widget_goal_pending,
        )
        views.setTextViewText(
            R.id.widget_goal_label,
            if (consistencyMode == ConsistencyDisplayMode.HIDE_ALL_STATS) {
                if (snapshot.dailyGoalMet) "Practiced" else "Open"
            } else {
                formatGoalLabel(snapshot)
            },
        )

        val quote = resolvedQuote.quote
        views.setTextViewText(R.id.widget_quote_text, "“${quote.text}”")
        views.setTextViewText(
            R.id.widget_quote_source,
            if (resolvedQuote.isPinned) "— ${quote.source} · Pinned" else "— ${quote.source}",
        )
        views.setContentDescription(
            R.id.widget_root,
            "${buildWidgetAccessibilitySummary(snapshot, consistencyMode)} Quote: ${quote.text}, from ${quote.source}.",
        )

        views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context))

        views.setViewVisibility(
            R.id.widget_next_quote_btn,
            if (resolvedQuote.isPinned) View.GONE else View.VISIBLE,
        )
        if (!resolvedQuote.isPinned) {
            val nextIntent = Intent(context, providerClass).apply {
                action = ACTION_NEXT_QUOTE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val nextPending = PendingIntent.getBroadcast(
                context,
                appWidgetId + 70_000,
                nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_next_quote_btn, nextPending)
        }

        return views
    }

    private fun buildWidgetAccessibilitySummary(
        snapshot: WidgetSnapshot,
        consistencyMode: ConsistencyDisplayMode,
    ): String {
        val goalStatus = when {
            snapshot.dailyGoalMet -> "Daily goal met."
            snapshot.dailyGoalSeconds <= 0 -> "Not yet meditated today."
            snapshot.dailyGoalSeconds < 60 ->
                "${snapshot.todaySeconds} of ${snapshot.dailyGoalSeconds} daily seconds completed."
            else ->
                "${snapshot.todayMinutes} of ${StreakCalculator.formatGoalShort(snapshot.dailyGoalSeconds)} daily goal completed."
        }
        return when (consistencyMode) {
            ConsistencyDisplayMode.HIDE_ALL_STATS ->
                "Quiesce contemplative timer widget."
            ConsistencyDisplayMode.PRESENCE_AND_GRACE ->
                "Quiesce contemplative timer widget. Practiced ${snapshot.daysLast30} of the last 30 days, ${snapshot.daysLast7} of the last 7 days. $goalStatus"
            ConsistencyDisplayMode.CLASSIC_STREAK ->
                "Quiesce contemplative timer widget. Current streak ${snapshot.currentStreak} days. Longest streak ${snapshot.longestStreak} days. $goalStatus"
        }
    }

    private fun applySurface(views: RemoteViews, style: WidgetSurfaceStyle) {
        val bgRes = when (style) {
            WidgetSurfaceStyle.PURE_BLACK -> R.drawable.widget_bg_pure_black
            WidgetSurfaceStyle.DEEP_CHARCOAL -> R.drawable.widget_bg_charcoal
            WidgetSurfaceStyle.TRANSLUCENT -> R.drawable.widget_bg_translucent
        }
        views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
    }

    private fun formatGoalLabel(snapshot: WidgetSnapshot): String {
        return if (snapshot.dailyGoalMet) {
            "Goal met"
        } else {
            StreakCalculator.formatGoalProgress(
                todaySeconds = snapshot.todaySeconds,
                dailyGoalSeconds = snapshot.dailyGoalSeconds,
            )
        }
    }

    private fun openAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            50_001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
