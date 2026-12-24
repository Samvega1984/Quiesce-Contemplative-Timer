package com.example.voice

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.MeditationPreset

/**
 * Publishes lightweight dynamic shortcuts for the user's meditation profiles so Google Gemini,
 * Google Assistant, Android Routines, and launcher long-press menus can start any custom profile
 * by name (e.g., "Start Morning Practice in Quiesce").
 *
 * Uses `ShortcutManagerCompat` (with `core-google-shortcuts` when present), works from
 * Android 7.0 (API 24) through Android 16+, requires zero permissions, and deduplicates
 * updates so older/budget devices never waste CPU or Binder IPC.
 */
object VoiceShortcutPublisher {

    private const val PRESET_SHORTCUT_PREFIX = "preset_"
    private const val MAX_PROFILE_SHORTCUTS = 6

    @Volatile
    private var lastPublishedSignature: String? = null

    fun syncProfileShortcuts(context: Context, presets: List<MeditationPreset>) {
        if (presets.isEmpty()) return
        val topPresets = presets.take(MAX_PROFILE_SHORTCUTS)
        val signature = topPresets.joinToString("|") { "${it.id}:${it.name.trim()}" }
        if (signature == lastPublishedSignature) return

        runCatching {
            val appContext = context.applicationContext
            val icon = IconCompat.createWithResource(appContext, R.drawable.ic_qs_stillness)
            val desiredIds = topPresets.map { shortcutIdForPreset(it.id) }.toSet()

            // Remove shortcuts for deleted presets so stale profiles never linger.
            val existingStaleIds = ShortcutManagerCompat.getDynamicShortcuts(appContext)
                .map { it.id }
                .filter { it.startsWith(PRESET_SHORTCUT_PREFIX) && it !in desiredIds }
            if (existingStaleIds.isNotEmpty()) {
                ShortcutManagerCompat.removeDynamicShortcuts(appContext, existingStaleIds)
            }

            topPresets.forEachIndexed { index, preset ->
                val cleanName = preset.name.trim().ifEmpty { "Meditation" }
                val intent = Intent(
                    Intent.ACTION_VIEW,
                    VoiceCommandParser.buildStartUri(presetId = preset.id),
                ).apply {
                    setClassName(appContext.packageName, MainActivity::class.java.name)
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }

                val synonyms = listOf(
                    cleanName,
                    "$cleanName meditation",
                    "$cleanName session",
                    "start $cleanName",
                ).distinct()

                val shortcut = ShortcutInfoCompat.Builder(appContext, shortcutIdForPreset(preset.id))
                    .setShortLabel(cleanName)
                    .setLongLabel("Start $cleanName")
                    .setIcon(icon)
                    .setRank(index)
                    .setIntent(intent)
                    .addCapabilityBinding(
                        "actions.intent.START_EXERCISE",
                        "exercise.name",
                        synonyms,
                    )
                    .build()

                ShortcutManagerCompat.pushDynamicShortcut(appContext, shortcut)
            }

            lastPublishedSignature = signature
        }
    }

    fun reportProfileStarted(context: Context, presetId: Long) {
        runCatching {
            ShortcutManagerCompat.reportShortcutUsed(
                context.applicationContext,
                shortcutIdForPreset(presetId),
            )
        }
    }

    fun shortcutIdForPreset(presetId: Long): String = "$PRESET_SHORTCUT_PREFIX$presetId"

    internal fun resetCacheForTesting() {
        lastPublishedSignature = null
    }
}
