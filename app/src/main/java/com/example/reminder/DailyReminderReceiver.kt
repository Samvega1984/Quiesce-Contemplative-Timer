package com.example.reminder

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.StillnessApplication
import com.example.data.model.WatchBridgeMode
import com.example.service.TimerStateHolder
import com.example.widget.StillnessWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DailyReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val app = context.applicationContext as? StillnessApplication ?: run {
            pendingResult.finish()
            return
        }

        if (intent?.action == ReminderScheduler.ACTION_REMINDER_DISMISSED) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val autoPaused = app.preferencesRepository.recordReminderDismissalAndCheckBackoff()
                    if (autoPaused) {
                        app.reminderScheduler.cancel()
                    }
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = app.preferencesRepository.getPreferencesOnce()
                if (!prefs.reminderEnabled) return@launch

                val isPracticingNow = TimerStateHolder.state.value.isActiveSession
                val skipForGoal = prefs.reminderSkipIfGoalMet &&
                    app.repository.isDailyGoalMetTodaySeconds(prefs.dailyGoalSeconds)

                if (!isPracticingNow && !skipForGoal) {
                    app.reminderScheduler.ensureChannel()
                    val activePreset = app.repository.getPresetById(prefs.activePresetId)
                        ?: app.repository.getAllPresetsOnce().firstOrNull()
                    val presetName = activePreset?.name?.takeIf { it.isNotBlank() } ?: "Sit"
                    val resolvedDurSec = activePreset?.resolvedDurationSec(prefs.breathCadence) ?: 0
                    val durationLabel = when {
                        activePreset?.hasBreathCycleTarget == true ->
                            "${activePreset.breathCycleCount} breaths"
                        resolvedDurSec > 0 -> "${(resolvedDurSec / 60).coerceAtLeast(1)} min"
                        prefs.dailyGoalSeconds >= 60 -> "${prefs.dailyGoalSeconds / 60} min"
                        else -> "in stillness"
                    }
                    val fallbackText = prefs.reminderMessage.ifBlank {
                        context.getString(R.string.default_reminder_message)
                    }
                    val body = ReminderScheduler.formatRoutineCue(
                        routineAnchor = prefs.reminderRoutineAnchor,
                        fallbackMessage = fallbackText,
                        sitDurationLabel = durationLabel,
                    )
                    showReminderNotification(
                        context = context,
                        message = body,
                        presetName = presetName,
                        watchBridgeMode = prefs.watchBridgeMode,
                    )
                }

                // Reschedule for the next upcoming occurrence without skipping a day if Doze delayed past midnight
                app.reminderScheduler.scheduleDaily(
                    hour = prefs.reminderHour,
                    minute = prefs.reminderMinute,
                    rescheduledAfterFire = true,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showReminderNotification(
        context: Context,
        message: String,
        presetName: String,
        watchBridgeMode: WatchBridgeMode,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val beginIntent = PendingIntent.getActivity(
            context,
            ReminderScheduler.BEGIN_ACTION_REQUEST_CODE,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_QUICK_START, true)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val dismissIntent = PendingIntent.getBroadcast(
            context,
            ReminderScheduler.DISMISS_REQUEST_CODE,
            Intent(context, DailyReminderReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_REMINDER_DISMISSED
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val shortPreset = presetName.take(18)
        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_stillness)
            .setContentTitle(context.getString(R.string.app_short_name))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setLocalOnly(watchBridgeMode == WatchBridgeMode.QUIET_WATCH)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openIntent)
            .setDeleteIntent(dismissIntent)
            .addAction(
                0,
                "Begin $shortPreset",
                beginIntent,
            )
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(ReminderScheduler.NOTIFICATION_ID, notification)
    }
}

class ReminderTimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        val pendingResult = goAsync()
        val app = context.applicationContext as? StillnessApplication ?: run {
            pendingResult.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    app.dndManager.recoverStaleDndIfNeeded()
                }
                val prefs = app.preferencesRepository.getPreferencesOnce()
                if (prefs.reminderEnabled) {
                    app.reminderScheduler.scheduleDaily(prefs.reminderHour, prefs.reminderMinute)
                }
                if (prefs.mindfulnessBellEnabled) {
                    app.mindfulnessBellScheduler.scheduleNext(
                        intervalMin = prefs.mindfulnessBellIntervalMin,
                        startHour = prefs.mindfulnessBellStartHour,
                        endHour = prefs.mindfulnessBellEndHour,
                        randomEnabled = prefs.mindfulnessBellRandomEnabled,
                        randomCountPerDay = prefs.mindfulnessBellRandomCountPerDay,
                    )
                }
                StillnessWidgetUpdater.updateAllBlocking(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
