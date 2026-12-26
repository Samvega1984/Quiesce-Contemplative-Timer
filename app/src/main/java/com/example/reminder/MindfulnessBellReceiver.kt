package com.example.reminder

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.StillnessApplication
import com.example.audio.AudioRoutingHelper
import com.example.audio.BellSynthesizer
import com.example.data.model.BellSound
import com.example.data.model.WatchBridgeMode
import com.example.service.TimerStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Receives scheduled daytime "Bell of Mindfulness" triggers outside meditation sessions.
 * Silently skips if a meditation session is currently active or if system Do Not Disturb
 * is active, respects Silent Mode and Headphones-Only Audio Safety, and reschedules cleanly.
 */
class MindfulnessBellReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val receiveStartMs = SystemClock.elapsedRealtime()
        val pendingResult = goAsync()
        val app = context.applicationContext as? StillnessApplication ?: run {
            pendingResult.finish()
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = app.preferencesRepository.getPreferencesOnce()
                if (!prefs.mindfulnessBellEnabled) return@launch

                // Always reschedule next slot first so we never drop the cadence
                app.mindfulnessBellScheduler.scheduleNext(
                    intervalMin = prefs.mindfulnessBellIntervalMin,
                    startHour = prefs.mindfulnessBellStartHour,
                    endHour = prefs.mindfulnessBellEndHour,
                    randomEnabled = prefs.mindfulnessBellRandomEnabled,
                    randomCountPerDay = prefs.mindfulnessBellRandomCountPerDay,
                )

                // Never interrupt an active meditation session
                if (TimerStateHolder.state.value.isActiveSession) return@launch

                // Respect system Do Not Disturb
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                if (nm != null && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
                    return@launch
                }

                // Respect active phone / VoIP calls or incoming ringtone
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                val inPhoneOrVoipCall = isCallAudioActive(audioManager?.mode)
                if (inPhoneOrVoipCall) {
                    return@launch
                }

                val bellSound = BellSound.fromId(prefs.mindfulnessBellSound)
                val headphonesConnected = AudioRoutingHelper.isHeadphonesConnected(context)
                val mutedByHeadphonesSafety = prefs.headphonesOnlyAudio && !headphonesConnected
                val mutedByRingerMode = shouldMuteAudioForRingerMode(
                    ringerMode = audioManager?.ringerMode,
                    headphonesConnected = headphonesConnected,
                )
                val canPlayAudio = bellSound != BellSound.NONE &&
                    !prefs.silentMode &&
                    !mutedByHeadphonesSafety &&
                    !mutedByRingerMode

                postMindfulnessNotification(
                    context = context,
                    watchBridgeMode = prefs.watchBridgeMode,
                )

                if (canPlayAudio) {
                    app.audioEngine.setUseAlarmAudioStream(false)
                    try {
                        app.audioEngine.setBellVolume(prefs.bellVolume)
                        app.audioEngine.setGentleBellOnset(prefs.gentleBellOnset)
                        app.audioEngine.playBell(
                            sound = bellSound,
                            strikes = 1,
                            vibrate = false,
                            volume = 0.58f,
                        )
                        // Hold broadcast result briefly so AudioTrack can ring smoothly within goAsync budget
                        val desiredWaitMs = (app.audioEngine.bellDurationSec(bellSound) * 1000.0).toLong() + 400L
                        val elapsedSinceReceive = (SystemClock.elapsedRealtime() - receiveStartMs).coerceAtLeast(0L)
                        val remainingBudgetMs = (7_800L - elapsedSinceReceive).coerceAtLeast(0L)
                        val waitMs = minOf(desiredWaitMs, remainingBudgetMs)
                        if (waitMs > 0L) {
                            delay(waitMs)
                        }
                        // Gently taper long bells (e.g., Zen Gong) before receiver finishes to avoid abrupt cutoffs
                        if (desiredWaitMs > remainingBudgetMs) {
                            app.audioEngine.fadeOutBells()
                            delay(380L)
                        }
                    } finally {
                        if (!TimerStateHolder.state.value.isActiveSession) {
                            app.audioEngine.setUseAlarmAudioStream(prefs.useAlarmAudioStream)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    internal companion object {
        fun isCallAudioActive(audioMode: Int?): Boolean = when (audioMode) {
            AudioManager.MODE_RINGTONE,
            AudioManager.MODE_IN_CALL,
            AudioManager.MODE_IN_COMMUNICATION -> true
            else -> false
        }

        /**
         * Mutes daytime mindfulness bell audio when the device ringer is Silent, or when the
         * device ringer is Vibrate and no headphones are connected (preventing unexpected speaker
         * chimes during meetings while preserving private headphone bells).
         */
        fun shouldMuteAudioForRingerMode(
            ringerMode: Int?,
            headphonesConnected: Boolean,
        ): Boolean = when (ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> true
            AudioManager.RINGER_MODE_VIBRATE -> !headphonesConnected
            else -> false
        }
    }

    private fun postMindfulnessNotification(
        context: Context,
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
            MindfulnessBellScheduler.REQUEST_CODE,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, MindfulnessBellScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_stillness)
            .setContentTitle(context.getString(R.string.mindfulness_bell_title))
            .setContentText(context.getString(R.string.mindfulness_bell_body))
            .setAutoCancel(true)
            .setLocalOnly(watchBridgeMode == WatchBridgeMode.QUIET_WATCH)
            .setTimeoutAfter(12_000L)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openIntent)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(MindfulnessBellScheduler.NOTIFICATION_ID, notification)
    }
}
