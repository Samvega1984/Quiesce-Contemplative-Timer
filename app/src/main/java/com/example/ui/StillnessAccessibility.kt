package com.example.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings

/**
 * OS-level accessibility helpers and distinct tactile confirmation pulses
 * for eyes-closed or glasses-off meditation use.
 */
object StillnessAccessibility {

    /**
     * Respects Android's "Remove animations" accessibility toggle (ANIMATOR_DURATION_SCALE == 0f).
     */
    fun isReduceMotionEnabled(context: Context): Boolean {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
        return scale <= 0f
    }

    /** Single firm pulse confirming session start. */
    fun hapticStart(context: Context) {
        vibrateOneShot(context, durationMs = 42L, amplitude = 170)
    }

    /** Distinct double soft tap confirming session pause. */
    fun hapticPause(context: Context) {
        vibrateWaveform(
            context = context,
            timings = longArrayOf(0L, 22L, 65L, 22L),
            amplitudes = intArrayOf(0, 120, 0, 120),
        )
    }

    /** Single crisp tap confirming session resume. */
    fun hapticResume(context: Context) {
        vibrateOneShot(context, durationMs = 28L, amplitude = 140)
    }

    /** Calm longer pulse confirming session finish / stop. */
    fun hapticFinish(context: Context) {
        vibrateOneShot(context, durationMs = 75L, amplitude = 190)
    }

    private fun getVibrator(context: Context): Vibrator? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    private fun vibrateOneShot(context: Context, durationMs: Long, amplitude: Int) {
        runCatching {
            val vibrator = getVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }
    }

    private fun vibrateWaveform(context: Context, timings: LongArray, amplitudes: IntArray) {
        runCatching {
            val vibrator = getVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
        }
    }
}
