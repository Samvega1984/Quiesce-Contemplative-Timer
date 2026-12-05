package com.example.ui

import android.content.Context
import android.provider.Settings
import android.view.WindowManager

/**
 * Pure, testable helpers for keeping the screen dimly awake during meditation
 * without ever brightening the display above a lower Adaptive Brightness or
 * manual brightness level in a dark room.
 */
object ScreenBrightnessHelper {

    /**
     * Gentle linear backlight cap used when keeping the screen awake in moderate/bright light.
     * Note: WindowManager.LayoutParams.screenBrightness is a linear fraction (0.0..1.0),
     * so 0.04f is genuinely dim on OLED displays (whereas 0.14f is perceptually ~55% bright).
     */
    const val DIM_BRIGHTNESS_CAP: Float = 0.04f

    /**
     * Ambient illuminance threshold (in lux) below which a room is considered dim/dark.
     * When Adaptive Brightness is enabled in a dark room, the OS typically drives the panel
     * darker than [DIM_BRIGHTNESS_CAP], so we yield to BRIGHTNESS_OVERRIDE_NONE.
     */
    const val DARK_ROOM_LUX_THRESHOLD: Float = 25f

    /**
     * Computes the `WindowManager.LayoutParams.screenBrightness` override to apply when
     * "Keep Screen Dimly Awake" is active.
     *
     * Rules:
     * 1. If the current system/adaptive brightness is already at or below [dimCap],
     *    returns [WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE] so the lower
     *    system/adaptive brightness governs.
     * 2. If Adaptive Brightness is enabled and the room is dark ([ambientLux] <= [darkRoomLuxThreshold]),
     *    returns [WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE] so Android's dark-room
     *    adaptive curve isn't overridden upward.
     * 3. If Adaptive Brightness is enabled and the current system brightness cannot be read (`null`),
     *    returns [WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE] rather than risking brightening.
     * 4. Otherwise (bright/lit room or higher manual brightness), returns [dimCap].
     */
    fun computeDimBrightnessOverride(
        currentSystemBrightness: Float?,
        isAdaptiveMode: Boolean,
        ambientLux: Float? = null,
        dimCap: Float = DIM_BRIGHTNESS_CAP,
        darkRoomLuxThreshold: Float = DARK_ROOM_LUX_THRESHOLD,
    ): Float {
        if (currentSystemBrightness != null && currentSystemBrightness <= dimCap) {
            return WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        if (isAdaptiveMode && ambientLux != null && ambientLux <= darkRoomLuxThreshold) {
            return WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        if (currentSystemBrightness == null && isAdaptiveMode) {
            return WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        return dimCap.coerceIn(0.01f, 1f)
    }

    /**
     * Returns true if Android's Adaptive Brightness (`SCREEN_BRIGHTNESS_MODE_AUTOMATIC`) is enabled.
     */
    fun isAdaptiveBrightnessEnabled(context: Context): Boolean {
        return runCatching {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }.getOrDefault(false)
    }

    /**
     * Reads the current system brightness as a normalized `0.0f..1.0f` fraction, or `null` if unavailable.
     * Prefers Android 11+'s linear `screen_brightness_float`, falling back to `SCREEN_BRIGHTNESS / max`.
     */
    fun readSystemBrightnessFraction(context: Context): Float? {
        val cr = context.contentResolver
        val floatVal = runCatching {
            Settings.System.getFloat(cr, "screen_brightness_float", -1f)
        }.getOrDefault(-1f)
        if (!floatVal.isNaN() && floatVal in 0f..1f) {
            return floatVal
        }

        val intVal = runCatching {
            Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, -1)
        }.getOrDefault(-1)
        if (intVal < 0) return null

        val maxBrightness = readMaxScreenBrightness(context)
        return (intVal.toFloat() / maxBrightness.toFloat()).coerceIn(0f, 1f)
    }

    private fun readMaxScreenBrightness(context: Context): Int {
        return runCatching {
            val res = context.resources
            val id = res.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
            if (id != 0) res.getInteger(id).coerceAtLeast(1) else 255
        }.getOrDefault(255)
    }
}
