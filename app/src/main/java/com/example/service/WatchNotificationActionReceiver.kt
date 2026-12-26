package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Receives Pause, Resume, Stop, and Finish actions tapped on bridged smartwatch
 * or phone notifications.
 *
 * Uses a BroadcastReceiver rather than PendingIntent.getService so delayed taps
 * arriving over Bluetooth after a session has already finished never trigger
 * BackgroundServiceStartNotAllowedException on Android 12+.
 */
class WatchNotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return

        val currentState = TimerStateHolder.state.value
        if (!currentState.isActiveSession) {
            // Stale bridged tap after session already ended: ignore cleanly and clear stray cards
            WatchNotificationHelper.cancelWatchCue(context)
            return
        }

        when (action) {
            MeditationTimerService.ACTION_PAUSE -> {
                if (currentState.phase != TimerPhase.PAUSED) {
                    MeditationTimerService.pause(context)
                }
            }
            MeditationTimerService.ACTION_RESUME -> {
                if (currentState.phase == TimerPhase.PAUSED) {
                    MeditationTimerService.resume(context)
                }
            }
            MeditationTimerService.ACTION_STOP_DISCARD -> {
                WatchNotificationHelper.cancelWatchCue(context)
                MeditationTimerService.stop(context, logElapsed = false)
            }
            MeditationTimerService.ACTION_STOP_FINISH -> {
                WatchNotificationHelper.cancelWatchCue(context)
                MeditationTimerService.stop(context, logElapsed = true)
            }
            MeditationTimerService.ACTION_FINISH_OVERTIME -> {
                WatchNotificationHelper.cancelWatchCue(context)
                MeditationTimerService.finishOvertime(context)
            }
        }
    }
}
