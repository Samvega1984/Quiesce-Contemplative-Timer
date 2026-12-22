package com.example.reminder

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.R
import java.util.Calendar
import java.util.TimeZone

/**
 * Schedules quiet daytime "Bell of Mindfulness" intervals (e.g., every 30m, 1h, or 2h
 * within a configurable daytime window like 9 AM – 6 PM) using inexact `setAndAllowWhileIdle`
 * alarms — requiring zero exact-alarm permissions.
 */
class MindfulnessBellScheduler(private val context: Context) {

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_mindfulness_bell_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_mindfulness_bell_desc)
                setShowBadge(false)
                setSound(null, null)
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 90L)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun scheduleNext(
        intervalMin: Int,
        startHour: Int,
        endHour: Int,
    ) {
        ensureChannel()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = computeNextBellTriggerMillis(
            nowMillis = System.currentTimeMillis(),
            intervalMin = intervalMin,
            startHour = startHour,
            endHour = endHour,
        )
        val pendingIntent = buildPendingIntent(PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            pendingIntent,
        )
    }

    fun ensureScheduledIfMissing(
        intervalMin: Int,
        startHour: Int,
        endHour: Int,
    ) {
        ensureChannel()
        val existing = buildPendingIntent(PendingIntent.FLAG_NO_CREATE)
        if (existing == null) {
            scheduleNext(intervalMin, startHour, endHour)
        }
    }

    fun cancel() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val existing = buildPendingIntent(PendingIntent.FLAG_NO_CREATE) ?: return
        alarmManager.cancel(existing)
        existing.cancel()
    }

    private fun buildPendingIntent(flags: Int): PendingIntent? {
        val intent = Intent(context, MindfulnessBellReceiver::class.java).apply {
            action = ACTION_MINDFULNESS_BELL
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "stillness_mindfulness_bell_channel"
        const val NOTIFICATION_ID = 2003
        const val REQUEST_CODE = 2003
        const val ACTION_MINDFULNESS_BELL = "com.example.action.MINDFULNESS_BELL"
        private const val MIN_LEAD_MS = 30_000L

        /**
         * Computes the next clock-aligned bell timestamp strictly after [nowMillis] + 30s
         * within the inclusive daytime window `[startHour:00, endHour:00]`.
         *
         * Example: `intervalMin = 60, startHour = 9, endHour = 18` yields
         * 9:00, 10:00, 11:00, ..., 18:00, then wraps to 9:00 the next day.
         */
        internal fun computeNextBellTriggerMillis(
            nowMillis: Long,
            intervalMin: Int,
            startHour: Int,
            endHour: Int,
            timeZone: TimeZone = TimeZone.getDefault(),
        ): Long {
            val safeInterval = intervalMin.coerceIn(15, 240)
            val safeStart = startHour.coerceIn(0, 22)
            val safeEnd = endHour.coerceIn(safeStart + 1, 23)
            val thresholdMillis = nowMillis + MIN_LEAD_MS

            val cal = Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMillis
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            // Try today's window slots first
            val startMinOfDay = safeStart * 60
            val endMinOfDay = safeEnd * 60
            var slotMin = startMinOfDay
            while (slotMin <= endMinOfDay) {
                cal.set(Calendar.HOUR_OF_DAY, slotMin / 60)
                cal.set(Calendar.MINUTE, slotMin % 60)
                if (cal.timeInMillis > thresholdMillis) {
                    return cal.timeInMillis
                }
                slotMin += safeInterval
            }

            // Otherwise schedule tomorrow at startHour:00
            val tomorrow = Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, safeStart)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return tomorrow.timeInMillis
        }
    }
}
