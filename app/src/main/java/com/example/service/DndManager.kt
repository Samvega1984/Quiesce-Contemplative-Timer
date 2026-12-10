package com.example.service

import android.app.NotificationManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build

class DndManager(private val context: Context) {

    private val notificationManager: NotificationManager? =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var previousFilter: Int? = null

    @Volatile
    private var appliedFilter: Int? = null

    fun hasDndPermission(): Boolean {
        return notificationManager?.isNotificationPolicyAccessGranted == true
    }

    fun enableDndIfAllowed(): Boolean {
        val nm = notificationManager ?: return false
        if (!nm.isNotificationPolicyAccessGranted) return false
        return try {
            val current = nm.currentInterruptionFilter
            // If the user is already in Priority, Alarms-Only, or Total Silence,
            // never loosen or overwrite their stricter system DND setting.
            if (isAlreadySilenced(current)) {
                return true
            }
            if (previousFilter == null) {
                previousFilter = current
                appliedFilter = NotificationManager.INTERRUPTION_FILTER_PRIORITY
                persistActiveOverride(previous = current, applied = NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            }
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun restoreDndIfChanged() {
        val nm = notificationManager ?: return
        val savedPrev = previousFilter ?: readPersistedPreviousFilter()
        val savedApplied = appliedFilter ?: readPersistedAppliedFilter()
        clearSavedOverride()
        if (savedPrev == null) return
        if (!nm.isNotificationPolicyAccessGranted) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                // Respect manual user overrides made mid-session (e.g., turning DND off for an urgent call
                // or escalating to Total Silence): only restore if the filter still matches what Quiesce set.
                val current = nm.currentInterruptionFilter
                if (savedApplied == null || current == savedApplied) {
                    nm.setInterruptionFilter(savedPrev)
                }
            }
        } catch (_: SecurityException) {
            // Ignore if user revoked access mid-session
        }
    }

    /**
     * Called on fresh app startup when no meditation session is active.
     * Restores the user's previous DND setting if a prior session crashed or was killed mid-session.
     */
    fun recoverStaleDndIfNeeded() {
        if (!prefs.getBoolean(KEY_HAS_OVERRIDE, false)) return
        if (TimerStateHolder.state.value.isActiveSession) return
        restoreDndIfChanged()
    }

    private fun persistActiveOverride(previous: Int, applied: Int) {
        prefs.edit()
            .putBoolean(KEY_HAS_OVERRIDE, true)
            .putInt(KEY_PREVIOUS_FILTER, previous)
            .putInt(KEY_APPLIED_FILTER, applied)
            .apply()
    }

    private fun readPersistedPreviousFilter(): Int? {
        if (!prefs.getBoolean(KEY_HAS_OVERRIDE, false)) return null
        val value = prefs.getInt(KEY_PREVIOUS_FILTER, INVALID_FILTER)
        return value.takeIf { it != INVALID_FILTER }
    }

    private fun readPersistedAppliedFilter(): Int? {
        if (!prefs.getBoolean(KEY_HAS_OVERRIDE, false)) return null
        val value = prefs.getInt(KEY_APPLIED_FILTER, INVALID_FILTER)
        return value.takeIf { it != INVALID_FILTER }
    }

    private fun clearSavedOverride() {
        previousFilter = null
        appliedFilter = null
        prefs.edit()
            .remove(KEY_HAS_OVERRIDE)
            .remove(KEY_PREVIOUS_FILTER)
            .remove(KEY_APPLIED_FILTER)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "quiesce_dnd_state"
        private const val KEY_HAS_OVERRIDE = "has_active_override"
        private const val KEY_PREVIOUS_FILTER = "previous_filter"
        private const val KEY_APPLIED_FILTER = "applied_filter"
        private const val INVALID_FILTER = -1

        internal fun isAlreadySilenced(filter: Int): Boolean {
            return filter == NotificationManager.INTERRUPTION_FILTER_PRIORITY ||
                filter == NotificationManager.INTERRUPTION_FILTER_NONE ||
                filter == NotificationManager.INTERRUPTION_FILTER_ALARMS
        }
    }
}
