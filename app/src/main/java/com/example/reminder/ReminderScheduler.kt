package com.example.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.R
import java.util.Calendar

class ReminderScheduler(private val context: Context) {

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_reminder_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_reminder_desc)
            }
            nm.createNotificationChannel(channel)
        }
    }

    /**
     * Schedules the daily reminder alarm.
     *
     * When [rescheduledAfterFire] is true (called from [DailyReminderReceiver] after delivering
     * a reminder), a 15-minute minimum lead window prevents double-firing if Android delivered an
     * inexact alarm slightly early, while still preserving tonight's reminder if Doze delayed a
     * late-night alarm (e.g., 23:55) past midnight (e.g., 00:05).
     */
    fun scheduleDaily(
        hour: Int,
        minute: Int,
        rescheduledAfterFire: Boolean = false,
    ) {
        ensureChannel()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildPendingIntent(PendingIntent.FLAG_UPDATE_CURRENT) ?: return

        val triggerAtMillis = computeNextTriggerMillis(
            now = Calendar.getInstance(),
            hour = hour,
            minute = minute,
            minLeadMillis = if (rescheduledAfterFire) POST_FIRE_LEAD_MS else INTERACTIVE_LEAD_MS,
        )

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent,
        )
    }

    /**
     * Re-arms the daily reminder only if Android has cleared the alarm (for example after a device
     * reboot), without disturbing an already scheduled alarm.
     */
    fun ensureScheduledIfMissing(hour: Int, minute: Int) {
        if (!isAlarmPending()) {
            scheduleDaily(hour = hour, minute = minute, rescheduledAfterFire = false)
        }
    }

    fun isAlarmPending(): Boolean {
        return buildPendingIntent(PendingIntent.FLAG_NO_CREATE) != null
    }

    fun cancel() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val existing = buildPendingIntent(PendingIntent.FLAG_NO_CREATE)
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    private fun buildPendingIntent(extraFlags: Int): PendingIntent? {
        val intent = Intent(context, DailyReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            extraFlags or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "stillness_daily_reminder"
        const val NOTIFICATION_ID = 2002
        const val ACTION_REMINDER_DISMISSED = "com.example.action.REMINDER_DISMISSED"
        private const val REQUEST_CODE = 2002
        const val DISMISS_REQUEST_CODE = 2004
        const val BEGIN_ACTION_REQUEST_CODE = 2005
        internal const val INTERACTIVE_LEAD_MS = 15_000L
        internal const val POST_FIRE_LEAD_MS = 15 * 60_000L

        /**
         * Formats an implementation-intention ("If-Then") routine anchor prompt
         * (e.g., `"After I pour coffee, I will sit 10 min"`), or returns [fallbackMessage]
         * when no routine anchor has been configured.
         */
        fun formatRoutineCue(
            routineAnchor: String,
            fallbackMessage: String,
            sitDurationLabel: String,
        ): String {
            val cleanAnchor = routineAnchor.trim().trimEnd('.', ',', ';')
            if (cleanAnchor.isEmpty()) return fallbackMessage
            val normalizedLead = when {
                cleanAnchor.startsWith("after i ", ignoreCase = true) -> cleanAnchor
                cleanAnchor.startsWith("after ", ignoreCase = true) -> cleanAnchor
                cleanAnchor.startsWith("when i ", ignoreCase = true) -> cleanAnchor
                cleanAnchor.startsWith("before i ", ignoreCase = true) -> cleanAnchor
                else -> "After I $cleanAnchor"
            }
            val capitalized = normalizedLead.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase() else ch.toString()
            }
            return "$capitalized, I will sit $sitDurationLabel."
        }

        internal fun computeNextTriggerMillis(
            now: Calendar,
            hour: Int,
            minute: Int,
            minLeadMillis: Long,
        ): Long {
            val target = (now.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
                set(Calendar.MINUTE, minute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now.timeInMillis + minLeadMillis) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            return target.timeInMillis
        }
    }
}
