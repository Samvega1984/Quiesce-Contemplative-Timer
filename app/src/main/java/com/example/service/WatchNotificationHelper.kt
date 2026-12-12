package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.WatchBridgeMode

enum class WatchCueEvent {
    START,
    INTERVAL,
    STAGE,
    END,
    OVERTIME_ENTER,
    TEST,
}

data class WatchCueCopy(
    val title: String,
    val body: String,
    val timeoutMs: Long,
    val includeSessionControls: Boolean,
    val isOvertime: Boolean = false,
)

/**
 * Handles smartwatch-friendly notification bridging (`WearableExtender`, Live Updates,
 * `setLocalOnly` quiet mode, and silent haptic wrist cues across Wear OS, Galaxy Watch,
 * Garmin, and Fitbit) without requiring a separate watch app.
 */
object WatchNotificationHelper {

    const val CHANNEL_ID_WATCH_CUE = "stillness_watch_cue_channel"
    const val NOTIFICATION_ID_WATCH_CUE = 1002

    const val BRIDGE_TAG_TIMER = "quiesce_timer"
    const val BRIDGE_TAG_CUE = "quiesce_wrist_cue"
    const val DISMISSAL_ID_SESSION = "quiesce_active_session"
    const val DISMISSAL_ID_CUE = "quiesce_wrist_cue_card"

    private const val TIMEOUT_ACTIVE_CUE_MS = 5_500L
    private const val TIMEOUT_END_CUE_MS = 8_000L
    private const val TIMEOUT_TEST_CUE_MS = 5_000L

    private val GENTLE_WRIST_VIBRATION = longArrayOf(0L, 110L)

    /**
     * Returns whether the ongoing session notification should be eligible to bridge
     * to paired smartwatches (true unless the user explicitly selected Quiet Watch).
     */
    fun shouldBridgeSessionNotification(mode: WatchBridgeMode): Boolean =
        mode != WatchBridgeMode.QUIET_WATCH

    /**
     * Pure decision helper for whether a transient silent wrist cue should be bridged
     * for a given meditation milestone.
     */
    fun shouldSendWatchCue(
        mode: WatchBridgeMode,
        event: WatchCueEvent,
        cueOnStart: Boolean,
        cueOnInterval: Boolean,
        cueOnEnd: Boolean,
    ): Boolean {
        if (event == WatchCueEvent.TEST) return true
        if (mode != WatchBridgeMode.WRIST_CUES) return false
        return when (event) {
            WatchCueEvent.START -> cueOnStart
            WatchCueEvent.INTERVAL, WatchCueEvent.STAGE -> cueOnInterval
            WatchCueEvent.END, WatchCueEvent.OVERTIME_ENTER -> cueOnEnd
            WatchCueEvent.TEST -> true
        }
    }

    /**
     * Generates concise, glanceable watch-card copy and auto-dismiss timeout for each milestone.
     */
    fun buildWatchCueCopy(
        event: WatchCueEvent,
        presetName: String,
        detail: String? = null,
    ): WatchCueCopy {
        val safeName = presetName.ifBlank { "Quiesce" }
        return when (event) {
            WatchCueEvent.START -> WatchCueCopy(
                title = safeName,
                body = detail?.takeIf { it.isNotBlank() } ?: "Session begun",
                timeoutMs = TIMEOUT_ACTIVE_CUE_MS,
                includeSessionControls = true,
            )
            WatchCueEvent.INTERVAL -> WatchCueCopy(
                title = safeName,
                body = detail?.takeIf { it.isNotBlank() } ?: "Mindfulness chime",
                timeoutMs = TIMEOUT_ACTIVE_CUE_MS,
                includeSessionControls = true,
            )
            WatchCueEvent.STAGE -> WatchCueCopy(
                title = safeName,
                body = detail?.takeIf { it.isNotBlank() } ?: "Next stage",
                timeoutMs = TIMEOUT_ACTIVE_CUE_MS,
                includeSessionControls = true,
            )
            WatchCueEvent.OVERTIME_ENTER -> WatchCueCopy(
                title = safeName,
                body = detail?.takeIf { it.isNotBlank() } ?: "Ending bell · Continuing in overtime",
                timeoutMs = TIMEOUT_END_CUE_MS,
                includeSessionControls = true,
                isOvertime = true,
            )
            WatchCueEvent.END -> WatchCueCopy(
                title = safeName,
                body = detail?.takeIf { it.isNotBlank() } ?: "Session complete",
                timeoutMs = TIMEOUT_END_CUE_MS,
                includeSessionControls = false,
            )
            WatchCueEvent.TEST -> WatchCueCopy(
                title = "Quiesce · Wrist Cue",
                body = "Gentle silent cue ready on your watch",
                timeoutMs = TIMEOUT_TEST_CUE_MS,
                includeSessionControls = false,
            )
        }
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(true)
    }

    fun ensureWatchCueChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID_WATCH_CUE,
            context.getString(R.string.notif_channel_watch_cue_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notif_channel_watch_cue_desc)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = GENTLE_WRIST_VIBRATION
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            if (nm.isNotificationPolicyAccessGranted) {
                setBypassDnd(true)
            }
        }
        nm.createNotificationChannel(channel)
    }

    fun createActionPendingIntent(
        context: Context,
        requestCode: Int,
        action: String,
    ): PendingIntent {
        val intent = Intent(context, WatchNotificationActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    fun buildSessionActions(
        context: Context,
        isPaused: Boolean,
        isOvertime: Boolean,
        canFinishAndLog: Boolean,
    ): List<NotificationCompat.Action> {
        return if (isOvertime) {
            val finishIntent = createActionPendingIntent(
                context = context,
                requestCode = 103,
                action = MeditationTimerService.ACTION_FINISH_OVERTIME,
            )
            listOf(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_notif_check,
                    "Finish & Log",
                    finishIntent,
                ).build()
            )
        } else {
            val toggleAction = if (isPaused) {
                MeditationTimerService.ACTION_RESUME
            } else {
                MeditationTimerService.ACTION_PAUSE
            }
            val toggleIntent = createActionPendingIntent(
                context = context,
                requestCode = 101,
                action = toggleAction,
            )
            val stopIntent = createActionPendingIntent(
                context = context,
                requestCode = 102,
                action = MeditationTimerService.ACTION_STOP_FINISH,
            )
            listOf(
                NotificationCompat.Action.Builder(
                    if (isPaused) R.drawable.ic_notif_play else R.drawable.ic_notif_pause,
                    if (isPaused) "Resume" else "Pause",
                    toggleIntent,
                ).build(),
                NotificationCompat.Action.Builder(
                    if (canFinishAndLog) R.drawable.ic_notif_check else R.drawable.ic_notif_stop,
                    if (canFinishAndLog) "Finish & Log" else "Stop",
                    stopIntent,
                ).build(),
            )
        }
    }

    /**
     * Posts a silent, non-ongoing notification tailored to bridge cleanly across Wear OS,
     * Galaxy Watch, Garmin, and Fitbit, then auto-dismisses after a few seconds so it
     * never clutters the phone shade or watch tray.
     *
     * @return true if the cue notification was posted.
     */
    fun postWatchCue(
        context: Context,
        event: WatchCueEvent,
        presetName: String,
        detail: String? = null,
        canFinishAndLog: Boolean = false,
    ): Boolean {
        if (!canPostNotifications(context)) return false
        ensureWatchCueChannel(context)

        val copy = buildWatchCueCopy(event = event, presetName = presetName, detail = detail)
        val openIntent = PendingIntent.getActivity(
            context,
            200,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val actions = if (copy.includeSessionControls) {
            buildSessionActions(
                context = context,
                isPaused = false,
                isOvertime = copy.isOvertime,
                canFinishAndLog = canFinishAndLog,
            )
        } else {
            emptyList()
        }

        val wearableExtender = NotificationCompat.WearableExtender()
            .setBridgeTag(BRIDGE_TAG_CUE)
            .setDismissalId(DISMISSAL_ID_CUE)
            .apply {
                actions.forEach { addAction(it) }
            }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID_WATCH_CUE)
            .setSmallIcon(R.drawable.ic_qs_stillness)
            .setContentTitle(copy.title)
            .setContentText(copy.body)
            .setAutoCancel(true)
            .setOngoing(false)
            .setLocalOnly(false)
            .setOnlyAlertOnce(false)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setTimeoutAfter(copy.timeoutMs)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openIntent)
            .extend(wearableExtender)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setSound(null).setVibrate(GENTLE_WRIST_VIBRATION)
        }

        actions.forEach { builder.addAction(it) }

        return runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return false
            nm.notify(NOTIFICATION_ID_WATCH_CUE, builder.build())
            true
        }.getOrDefault(false)
    }

    fun cancelWatchCue(context: Context) {
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIFICATION_ID_WATCH_CUE)
        }
    }
}
