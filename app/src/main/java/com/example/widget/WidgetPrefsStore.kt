package com.example.widget

import android.content.Context

enum class WidgetSurfaceStyle(val id: String, val label: String) {
    PURE_BLACK("pure_black", "Pure Black"),
    DEEP_CHARCOAL("deep_charcoal", "Deep Charcoal"),
    TRANSLUCENT("translucent", "Translucent Glass");

    companion object {
        fun fromId(id: String?): WidgetSurfaceStyle =
            entries.firstOrNull { it.id == id } ?: PURE_BLACK
    }
}

enum class WidgetDisplayMode(val id: String, val label: String, val description: String) {
    AUTO("auto", "Adaptive", "1×1 shows streaks & goal; larger sizes include a quote"),
    COMPACT("compact", "Streaks & Goal Only", "Minimalist streak & daily goal readout"),
    QUOTE("quote", "Include Quote", "Shows streaks, daily goal, and a contemplative quote");

    companion object {
        fun fromId(id: String?): WidgetDisplayMode =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class WidgetInstanceConfig(
    val surfaceStyle: WidgetSurfaceStyle = WidgetSurfaceStyle.PURE_BLACK,
    val displayMode: WidgetDisplayMode = WidgetDisplayMode.AUTO,
)

object WidgetPrefsStore {
    private const val PREFS_NAME = "stillness_widget_prefs"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context, appWidgetId: Int, defaultMode: WidgetDisplayMode = WidgetDisplayMode.AUTO): WidgetInstanceConfig {
        val sp = prefs(context)
        val style = WidgetSurfaceStyle.fromId(sp.getString("style_$appWidgetId", null))
        val modeStr = sp.getString("mode_$appWidgetId", null)
        val mode = if (modeStr != null) WidgetDisplayMode.fromId(modeStr) else defaultMode
        return WidgetInstanceConfig(
            surfaceStyle = style,
            displayMode = mode,
        )
    }

    fun save(context: Context, appWidgetId: Int, config: WidgetInstanceConfig) {
        prefs(context).edit()
            .putString("style_$appWidgetId", config.surfaceStyle.id)
            .putString("mode_$appWidgetId", config.displayMode.id)
            .apply()
    }

    fun remove(context: Context, appWidgetId: Int) {
        prefs(context).edit()
            .remove("style_$appWidgetId")
            .remove("mode_$appWidgetId")
            .remove("quote_offset_$appWidgetId")
            .apply()
    }
}
