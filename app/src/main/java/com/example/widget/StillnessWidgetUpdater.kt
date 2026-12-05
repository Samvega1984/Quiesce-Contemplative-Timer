package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.StillnessApplication
import com.example.data.local.MeditationSession
import com.example.data.quotes.ContemplativeQuotes
import com.example.data.quotes.QuoteTradition
import com.example.data.stats.CalendarDay
import com.example.data.stats.StreakCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

data class WidgetSnapshot(
    val currentStreak: Int,
    val longestStreak: Int,
    val todayMinutes: Int,
    val dailyGoalMinutes: Int,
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
        val stats = StreakCalculator.compute(sessions, today = today)
        val todaySeconds = stats.sessionsByDay[today].orEmpty().sumOf { it.durationSeconds }
        val todayMinutes = todaySeconds / 60
        val goalMin = dailyGoalMinutes.coerceAtLeast(1)
        val goalMet = if (goalMin <= 1) {
            stats.hasMeditatedToday
        } else {
            todayMinutes >= goalMin
        }
        return WidgetSnapshot(
            currentStreak = stats.currentStreak,
            longestStreak = stats.longestStreak,
            todayMinutes = todayMinutes,
            dailyGoalMinutes = goalMin,
            dailyGoalMet = goalMet,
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
        val prefs = app.preferencesRepository.getPreferencesOnce()
        val snapshot = computeSnapshot(sessions, prefs.dailyGoalMinutes)

        compactIds.forEach { id ->
            val options = manager.getAppWidgetOptions(id)
            val views = buildResponsiveViews(
                context = context,
                appWidgetId = id,
                options = options,
                snapshot = snapshot,
                quoteTraditions = prefs.quoteTraditions,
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
                quoteTraditions = prefs.quoteTraditions,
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
        val prefs = app.preferencesRepository.getPreferencesOnce()
        val snapshot = computeSnapshot(sessions, prefs.dailyGoalMinutes)
        val options = manager.getAppWidgetOptions(appWidgetId)

        val views = buildResponsiveViews(
            context = context,
            appWidgetId = appWidgetId,
            options = options,
            snapshot = snapshot,
            quoteTraditions = prefs.quoteTraditions,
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
        quoteTraditions: Set<QuoteTradition>,
        defaultMode: WidgetDisplayMode,
        providerClass: Class<*>,
    ): RemoteViews {
        val config = WidgetPrefsStore.load(context, appWidgetId, defaultMode)
        val compact1x1 = buildCompact1x1(context, snapshot, config)
        val mediumWide = buildMediumWide(context, snapshot, config)
        val largeQuote = if (quoteTraditions.isEmpty()) {
            mediumWide
        } else {
            buildLargeQuote(context, appWidgetId, snapshot, quoteTraditions, config, providerClass)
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
        config: WidgetInstanceConfig,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_compact_1x1)
        applySurface(views, config.surfaceStyle)

        views.setImageViewResource(
            R.id.widget_flame_icon,
            if (snapshot.currentStreak > 0) R.drawable.ic_widget_flame else R.drawable.ic_widget_flame_dim,
        )
        views.setImageViewResource(
            R.id.widget_goal_icon,
            if (snapshot.dailyGoalMet) R.drawable.ic_widget_goal_met else R.drawable.ic_widget_goal_pending,
        )
        views.setTextViewText(R.id.widget_current_streak, snapshot.currentStreak.toString())
        views.setTextViewText(R.id.widget_longest_streak, snapshot.longestStreak.toString())
        views.setContentDescription(R.id.widget_root, buildWidgetAccessibilitySummary(snapshot))

        views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context))
        return views
    }

    private fun buildMediumWide(
        context: Context,
        snapshot: WidgetSnapshot,
        config: WidgetInstanceConfig,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_medium_wide)
        applySurface(views, config.surfaceStyle)

        views.setImageViewResource(
            R.id.widget_flame_icon,
            if (snapshot.currentStreak > 0) R.drawable.ic_widget_flame else R.drawable.ic_widget_flame_dim,
        )
        views.setTextViewText(R.id.widget_current_streak, "${snapshot.currentStreak}d")
        views.setTextViewText(R.id.widget_longest_streak, "${snapshot.longestStreak}d")

        views.setInt(
            R.id.widget_goal_pill,
            "setBackgroundResource",
            if (snapshot.dailyGoalMet) R.drawable.widget_pill_goal_met else R.drawable.widget_pill_goal_pending,
        )
        views.setImageViewResource(
            R.id.widget_goal_icon,
            if (snapshot.dailyGoalMet) R.drawable.ic_widget_goal_met else R.drawable.ic_widget_goal_pending,
        )
        views.setTextViewText(R.id.widget_goal_label, formatGoalLabel(snapshot))
        views.setContentDescription(R.id.widget_root, buildWidgetAccessibilitySummary(snapshot))

        views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context))
        return views
    }

    private fun buildLargeQuote(
        context: Context,
        appWidgetId: Int,
        snapshot: WidgetSnapshot,
        quoteTraditions: Set<QuoteTradition>,
        config: WidgetInstanceConfig,
        providerClass: Class<*>,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_large_quote)
        applySurface(views, config.surfaceStyle)

        views.setImageViewResource(
            R.id.widget_flame_icon,
            if (snapshot.currentStreak > 0) R.drawable.ic_widget_flame else R.drawable.ic_widget_flame_dim,
        )
        views.setTextViewText(R.id.widget_current_streak, "${snapshot.currentStreak}d")
        views.setTextViewText(R.id.widget_longest_streak, "Best ${snapshot.longestStreak}d")

        views.setInt(
            R.id.widget_goal_pill,
            "setBackgroundResource",
            if (snapshot.dailyGoalMet) R.drawable.widget_pill_goal_met else R.drawable.widget_pill_goal_pending,
        )
        views.setImageViewResource(
            R.id.widget_goal_icon,
            if (snapshot.dailyGoalMet) R.drawable.ic_widget_goal_met else R.drawable.ic_widget_goal_pending,
        )
        views.setTextViewText(R.id.widget_goal_label, formatGoalLabel(snapshot))

        val quote = ContemplativeQuotes.quoteForDay(
            traditions = quoteTraditions,
            offset = config.quoteOffset,
        )
        if (quote != null) {
            views.setTextViewText(R.id.widget_quote_text, "“${quote.text}”")
            views.setTextViewText(R.id.widget_quote_source, "— ${quote.source}")
            views.setContentDescription(
                R.id.widget_root,
                "${buildWidgetAccessibilitySummary(snapshot)} Quote: ${quote.text}, from ${quote.source}.",
            )
        } else {
            views.setContentDescription(R.id.widget_root, buildWidgetAccessibilitySummary(snapshot))
        }

        views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context))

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

        return views
    }

    private fun buildWidgetAccessibilitySummary(snapshot: WidgetSnapshot): String {
        val goalStatus = if (snapshot.dailyGoalMet) {
            "Daily goal met."
        } else if (snapshot.dailyGoalMinutes <= 1) {
            "Not yet meditated today."
        } else {
            "${snapshot.todayMinutes} of ${snapshot.dailyGoalMinutes} daily minutes completed."
        }
        return "Stillness meditation widget. Current streak ${snapshot.currentStreak} days. Longest streak ${snapshot.longestStreak} days. $goalStatus"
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
        return when {
            snapshot.dailyGoalMet -> "Goal met"
            snapshot.dailyGoalMinutes <= 1 -> "Not yet"
            else -> "${snapshot.todayMinutes}/${snapshot.dailyGoalMinutes}m"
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
