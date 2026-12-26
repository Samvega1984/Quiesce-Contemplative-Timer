package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
    /**
     * Auto-dismiss duration in milliseconds. `0L` keeps active-session watch cards alive
     * until updated or explicitly cancelled when the session ends (avoiding premature
     * dismissal before Bluetooth bridging delivers the notification to Wear OS).
     */
    val timeoutMs: Long,
    val includeSessionControls: Boolean,
    val isOvertime: Boolean = false,
)

data class WatchCompanionApp(
    val packageName: String,
    val label: String,
)

data class WatchNotificationDiagnostics(
    val notificationsAllowed: Boolean = true,
    val controlsChannelEnabled: Boolean = true,
    val cueChannelEnabled: Boolean = true,
    val controlsBypassDnd: Boolean = true,
    val cueBypassDnd: Boolean = true,
    val companionApp: WatchCompanionApp? = null,
) {
    fun isChannelReadyFor(mode: WatchBridgeMode): Boolean = when (mode) {
        WatchBridgeMode.QUIET_WATCH -> true
        WatchBridgeMode.STANDARD -> notificationsAllowed && controlsChannelEnabled
        WatchBridgeMode.WRIST_CUES -> notificationsAllowed && cueChannelEnabled
    }

    fun isDndBypassConfiguredFor(mode: WatchBridgeMode): Boolean = when (mode) {
        WatchBridgeMode.QUIET_WATCH -> true
        WatchBridgeMode.STANDARD -> controlsBypassDnd
        WatchBridgeMode.WRIST_CUES -> cueBypassDnd
    }
}

/**
 * Handles smartwatch-friendly notification bridging across Pixel Watch / Wear OS,
 * Galaxy Watch, Garmin, and Fitbit without requiring a separate watch app.
 *
 * Key Wear OS bridging rules respected here:
 * 1. Ongoing foreground-service notifications (`setOngoing(true)`) are dropped by Wear OS
 *    bridging on Pixel Watch (Wear OS 4/5/6). We therefore bridge a dedicated non-ongoing
 *    companion card (`NOTIFICATION_ID_WATCH_CUE`) whenever Watch Controls or Wrist Cues is on.
 * 2. Active-session watch cards do NOT use short auto-timeouts (which previously caused cards
 *    to self-cancel before Bluetooth bridging or while the phone screen was awake); they remain
 *    accessible in the watch tray for Pause/Stop controls and are cancelled when the session ends.
 * 3. Wrist Cues use a dedicated `IMPORTANCE_HIGH`, vibration-enabled channel (`v2`) so Wear OS
 *    reliably surfaces and vibrates on the wrist while remaining acoustically silent on the phone.
 */
object WatchNotificationHelper {

    private const val LEGACY_CHANNEL_ID_WATCH_CUE = "stillness_watch_cue_channel"
    const val CHANNEL_ID_WATCH_CONTROLS = "stillness_watch_controls_channel"
    const val CHANNEL_ID_WATCH_CUE = "stillness_watch_cue_channel_v2"
    const val NOTIFICATION_ID_WATCH_CUE = 1002
    const val NOTIFICATION_ID_WATCH_TEST = 1003

    const val BRIDGE_TAG_TIMER = "quiesce_timer"
    const val BRIDGE_TAG_CUE = "quiesce_wrist_cue"
    const val DISMISSAL_ID_SESSION = "quiesce_active_session"
    const val DISMISSAL_ID_CUE = "quiesce_wrist_cue_card"

    private const val TIMEOUT_ACTIVE_CARD_MS = 0L
    private const val TIMEOUT_END_CUE_MS = 30_000L
    private const val TIMEOUT_TEST_CUE_MS = 25_000L

    private val GENTLE_WRIST_VIBRATION = longArrayOf(0L, 140L)

    private val KNOWN_WATCH_COMPANIONS = listOf(
        WatchCompanionApp("com.google.android.apps.wear.companion", "Pixel Watch"),
        WatchCompanionApp("com.google.android.wearable.app", "Wear OS"),
        WatchCompanionApp("com.samsung.android.app.watchmanager", "Galaxy Wearable"),
        WatchCompanionApp("com.garmin.android.apps.connectmobile", "Garmin Connect"),
        WatchCompanionApp("com.fitbit.FitbitMobile", "Fitbit"),
    )

    @Volatile
    private var lastPostedChannelId: String? = null

    /**
     * Returns whether an active session should bridge a companion card to paired smartwatches
     * (true for Watch Controls and Wrist Cues; false for Quiet Watch).
     */
    fun shouldBridgeSessionNotification(mode: WatchBridgeMode): Boolean =
        mode != WatchBridgeMode.QUIET_WATCH

    /**
     * Pure decision helper for whether an alerting haptic wrist cue should be bridged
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
                timeoutMs = TIMEOUT_ACTIVE_CARD_MS,
                includeSessionControls = true,
            )
            WatchCueEvent.INTERVAL -> WatchCueCopy(
                title = safeName,
                body = detail?.takeIf { it.isNotBlank() } ?: "Mindfulness chime",
                timeoutMs = TIMEOUT_ACTIVE_CARD_MS,
                includeSessionControls = true,
            )
            WatchCueEvent.STAGE -> WatchCueCopy(
                title = safeName,
                body = detail?.takeIf { it.isNotBlank() } ?: "Next stage",
                timeoutMs = TIMEOUT_ACTIVE_CARD_MS,
                includeSessionControls = true,
            )
            WatchCueEvent.OVERTIME_ENTER -> WatchCueCopy(
                title = safeName,
                body = detail?.takeIf { it.isNotBlank() } ?: "Ending bell · Continuing in overtime",
                timeoutMs = TIMEOUT_ACTIVE_CARD_MS,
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
                title = "Quiesce · Watch Connected",
                body = "Your watch is receiving Quiesce notifications",
                timeoutMs = TIMEOUT_TEST_CUE_MS,
                includeSessionControls = false,
            )
        }
    }

    fun hasRuntimeNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun canPostNotifications(context: Context): Boolean {
        if (!hasRuntimeNotificationPermission(context)) return false
        return runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(true)
    }

    fun ensureWatchCueChannel(context: Context) {
        ensureWatchChannels(context)
    }

    fun ensureWatchChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        // Remove the legacy IMPORTANCE_DEFAULT cue channel only if it still exists on upgrade.
        if (nm.getNotificationChannel(LEGACY_CHANNEL_ID_WATCH_CUE) != null) {
            runCatching { nm.deleteNotificationChannel(LEGACY_CHANNEL_ID_WATCH_CUE) }
        }

        if (nm.getNotificationChannel(CHANNEL_ID_WATCH_CONTROLS) == null) {
            val controlsChannel = NotificationChannel(
                CHANNEL_ID_WATCH_CONTROLS,
                context.getString(R.string.notif_channel_watch_controls_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_watch_controls_desc)
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                if (nm.isNotificationPolicyAccessGranted) {
                    setBypassDnd(true)
                }
            }
            nm.createNotificationChannel(controlsChannel)
        }

        if (nm.getNotificationChannel(CHANNEL_ID_WATCH_CUE) == null) {
            val cueChannel = NotificationChannel(
                CHANNEL_ID_WATCH_CUE,
                context.getString(R.string.notif_channel_watch_cue_name),
                NotificationManager.IMPORTANCE_HIGH,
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
            nm.createNotificationChannel(cueChannel)
        }
    }

    fun inspectDiagnostics(context: Context): WatchNotificationDiagnostics {
        val notificationsAllowed = canPostNotifications(context)
        var controlsEnabled = notificationsAllowed
        var cueEnabled = notificationsAllowed
        var controlsBypassDnd = true
        var cueBypassDnd = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val hasPolicyAccess = nm?.isNotificationPolicyAccessGranted == true
            val controls = nm?.getNotificationChannel(CHANNEL_ID_WATCH_CONTROLS)
            val cue = nm?.getNotificationChannel(CHANNEL_ID_WATCH_CUE)
            if (notificationsAllowed) {
                if (controls != null) {
                    controlsEnabled = controls.importance != NotificationManager.IMPORTANCE_NONE
                }
                if (cue != null) {
                    cueEnabled = cue.importance != NotificationManager.IMPORTANCE_NONE
                }
            }
            // If a channel has not been created yet, it will inherit bypassDnd=true once created
            // after DND permission is granted; if it already exists, report its true system setting.
            controlsBypassDnd = controls?.canBypassDnd() ?: hasPolicyAccess
            cueBypassDnd = cue?.canBypassDnd() ?: hasPolicyAccess
        }
        val companion = findInstalledWatchCompanion(context)
        return WatchNotificationDiagnostics(
            notificationsAllowed = notificationsAllowed,
            controlsChannelEnabled = controlsEnabled,
            cueChannelEnabled = cueEnabled,
            controlsBypassDnd = controlsBypassDnd,
            cueBypassDnd = cueBypassDnd,
            companionApp = companion,
        )
    }

    fun findInstalledWatchCompanion(context: Context): WatchCompanionApp? {
        val pm = context.packageManager
        return KNOWN_WATCH_COMPANIONS.firstOrNull { app ->
            runCatching { pm.getLaunchIntentForPackage(app.packageName) != null }.getOrDefault(false)
        }
    }

    fun openWatchNotificationSettings(context: Context, mode: WatchBridgeMode) {
        ensureWatchChannels(context)
        val notificationsAllowed = canPostNotifications(context)
        val targetIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (notificationsAllowed) {
                val channelId = if (mode == WatchBridgeMode.WRIST_CUES) {
                    CHANNEL_ID_WATCH_CUE
                } else {
                    CHANNEL_ID_WATCH_CONTROLS
                }
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
                }
            } else {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
        runCatching {
            context.startActivity(targetIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            runCatching {
                val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                } else {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(fallback)
            }
        }
    }

    fun openWatchCompanionApp(context: Context, packageName: String): Boolean {
        val launchIntent = runCatching {
            context.packageManager.getLaunchIntentForPackage(packageName)
        }.getOrNull() ?: return false
        return runCatching {
            context.startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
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

    internal fun resolveStopAction(
        canFinishAndLog: Boolean,
        isRetreatBreak: Boolean = false,
    ): String = if (isRetreatBreak || canFinishAndLog) {
        MeditationTimerService.ACTION_STOP_FINISH
    } else {
        MeditationTimerService.ACTION_STOP_DISCARD
    }

    fun buildSessionActions(
        context: Context,
        isPaused: Boolean,
        isOvertime: Boolean,
        canFinishAndLog: Boolean,
        isRetreatBreak: Boolean = false,
    ): List<NotificationCompat.Action> {
        return if (isOvertime) {
            val finishIntent = createActionPendingIntent(
                context = context,
                requestCode = 103,
                action = MeditationTimerService.ACTION_FINISH_OVERTIME,
            )
            val finishAction = NotificationCompat.Action.Builder(
                R.drawable.ic_notif_check,
                "Finish & Log",
                finishIntent,
            ).build()
            if (isPaused) {
                val resumeIntent = createActionPendingIntent(
                    context = context,
                    requestCode = 101,
                    action = MeditationTimerService.ACTION_RESUME,
                )
                listOf(
                    NotificationCompat.Action.Builder(
                        R.drawable.ic_notif_play,
                        "Resume",
                        resumeIntent,
                    ).build(),
                    finishAction,
                )
            } else {
                listOf(finishAction)
            }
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
                action = resolveStopAction(
                    canFinishAndLog = canFinishAndLog,
                    isRetreatBreak = isRetreatBreak,
                ),
            )
            val stopIcon = when {
                isRetreatBreak || canFinishAndLog -> R.drawable.ic_notif_check
                else -> R.drawable.ic_notif_stop
            }
            val stopLabel = when {
                isRetreatBreak -> "Complete Break"
                canFinishAndLog -> "Finish & Log"
                else -> "Stop"
            }
            listOf(
                NotificationCompat.Action.Builder(
                    if (isPaused) R.drawable.ic_notif_play else R.drawable.ic_notif_pause,
                    if (isPaused) "Resume" else "Pause",
                    toggleIntent,
                ).build(),
                NotificationCompat.Action.Builder(
                    stopIcon,
                    stopLabel,
                    stopIntent,
                ).build(),
            )
        }
    }

    /**
     * Posts or quietly updates a non-ongoing bridged session card (`CHANNEL_ID_WATCH_CONTROLS`)
     * so Pixel Watch / Wear OS displays the active timer and Pause/Resume/Stop actions in the
     * watch notification tray without buzzing the wrist.
     */
    fun postWatchControlsCard(
        context: Context,
        title: String,
        body: String,
        isPaused: Boolean,
        isOvertime: Boolean = false,
        canFinishAndLog: Boolean = false,
        isRetreatBreak: Boolean = false,
        chronometerBaseWallMs: Long? = null,
        chronometerCountDown: Boolean = true,
    ): Boolean {
        if (!canPostNotifications(context)) return false
        ensureWatchChannels(context)

        val openIntent = createOpenAppPendingIntent(context)
        val actions = buildSessionActions(
            context = context,
            isPaused = isPaused,
            isOvertime = isOvertime,
            canFinishAndLog = canFinishAndLog,
            isRetreatBreak = isRetreatBreak,
        )

        val wearableExtender = NotificationCompat.WearableExtender()
            .setBridgeTag(BRIDGE_TAG_TIMER)
            .setDismissalId(DISMISSAL_ID_SESSION)
            .apply {
                actions.forEach { addAction(it) }
            }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID_WATCH_CONTROLS)
            .setSmallIcon(R.drawable.ic_qs_stillness)
            .setContentTitle(title.ifBlank { "Quiesce" })
            .setContentText(body)
            .setAutoCancel(false)
            .setOngoing(false)
            .setLocalOnly(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openIntent)
            .extend(wearableExtender)

        if (!isPaused && chronometerBaseWallMs != null) {
            builder
                .setShowWhen(true)
                .setWhen(chronometerBaseWallMs)
                .setUsesChronometer(true)
                .setChronometerCountDown(chronometerCountDown)
        } else {
            builder
                .setShowWhen(false)
                .setUsesChronometer(false)
                .setChronometerCountDown(false)
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setSound(null).setVibrate(longArrayOf()).setDefaults(0)
        }

        actions.forEach { builder.addAction(it) }

        return notifyWatchCard(
            context = context,
            channelId = CHANNEL_ID_WATCH_CONTROLS,
            notification = builder.build(),
            repostOnChannelSwitch = false,
        )
    }

    /**
     * Posts a non-ongoing, acoustically silent haptic cue tailored to bridge reliably across
     * Pixel Watch / Wear OS, Galaxy Watch, Garmin, and Fitbit.
     *
     * @return true if the cue notification was posted.
     */
    fun postWatchCue(
        context: Context,
        event: WatchCueEvent,
        presetName: String,
        detail: String? = null,
        canFinishAndLog: Boolean = false,
        isRetreatBreak: Boolean = false,
        chronometerBaseWallMs: Long? = null,
        chronometerCountDown: Boolean = true,
    ): Boolean {
        if (!canPostNotifications(context)) return false
        ensureWatchChannels(context)

        val copy = buildWatchCueCopy(event = event, presetName = presetName, detail = detail)
        val openIntent = createOpenAppPendingIntent(context)

        val actions = if (copy.includeSessionControls) {
            buildSessionActions(
                context = context,
                isPaused = false,
                isOvertime = copy.isOvertime,
                canFinishAndLog = canFinishAndLog,
                isRetreatBreak = isRetreatBreak,
            )
        } else {
            emptyList()
        }

        val wearableExtender = NotificationCompat.WearableExtender()
            .setBridgeTag(BRIDGE_TAG_CUE)
            .setDismissalId(if (copy.includeSessionControls) DISMISSAL_ID_SESSION else DISMISSAL_ID_CUE)
            .apply {
                actions.forEach { addAction(it) }
            }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID_WATCH_CUE)
            .setSmallIcon(R.drawable.ic_qs_stillness)
            .setContentTitle(copy.title)
            .setContentText(copy.body)
            .setAutoCancel(!copy.includeSessionControls)
            .setOngoing(false)
            .setLocalOnly(false)
            .setOnlyAlertOnce(false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openIntent)
            .extend(wearableExtender)

        if (copy.includeSessionControls && chronometerBaseWallMs != null) {
            builder
                .setShowWhen(true)
                .setWhen(chronometerBaseWallMs)
                .setUsesChronometer(true)
                .setChronometerCountDown(chronometerCountDown)
        } else {
            builder
                .setShowWhen(true)
                .setWhen(System.currentTimeMillis())
                .setUsesChronometer(false)
        }

        if (copy.timeoutMs > 0L) {
            builder.setTimeoutAfter(copy.timeoutMs)
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setSound(null).setVibrate(GENTLE_WRIST_VIBRATION)
        }

        actions.forEach { builder.addAction(it) }

        val targetNotificationId = if (event == WatchCueEvent.TEST) {
            NOTIFICATION_ID_WATCH_TEST
        } else {
            NOTIFICATION_ID_WATCH_CUE
        }

        return notifyWatchCard(
            context = context,
            notificationId = targetNotificationId,
            channelId = CHANNEL_ID_WATCH_CUE,
            notification = builder.build(),
            repostOnChannelSwitch = targetNotificationId == NOTIFICATION_ID_WATCH_CUE,
        )
    }

    private fun notifyWatchCard(
        context: Context,
        notificationId: Int = NOTIFICATION_ID_WATCH_CUE,
        channelId: String,
        notification: Notification,
        repostOnChannelSwitch: Boolean,
    ): Boolean {
        return runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return false
            if (notificationId == NOTIFICATION_ID_WATCH_CUE &&
                repostOnChannelSwitch &&
                lastPostedChannelId != null &&
                lastPostedChannelId != channelId
            ) {
                nm.cancel(NOTIFICATION_ID_WATCH_CUE)
            }
            nm.notify(notificationId, notification)
            if (notificationId == NOTIFICATION_ID_WATCH_CUE) {
                lastPostedChannelId = channelId
            }
            true
        }.getOrDefault(false)
    }

    private fun createOpenAppPendingIntent(context: Context): PendingIntent {
        return PendingIntent.getActivity(
            context,
            200,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    fun cancelWatchCue(context: Context) {
        lastPostedChannelId = null
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIFICATION_ID_WATCH_CUE)
        }
    }
}
