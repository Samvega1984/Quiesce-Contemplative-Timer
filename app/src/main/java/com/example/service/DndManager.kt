package com.example.service

import android.app.NotificationManager
import android.content.Context
import android.os.Build

class DndManager(private val context: Context) {

    private val notificationManager: NotificationManager? =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    @Volatile
    private var previousFilter: Int? = null

    fun hasDndPermission(): Boolean {
        return notificationManager?.isNotificationPolicyAccessGranted == true
    }

    fun enableDndIfAllowed(): Boolean {
        val nm = notificationManager ?: return false
        if (!nm.isNotificationPolicyAccessGranted) return false
        return try {
            if (previousFilter == null) {
                previousFilter = nm.currentInterruptionFilter
            }
            if (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_PRIORITY &&
                nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_NONE
            ) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            }
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun restoreDndIfChanged() {
        val nm = notificationManager ?: return
        val saved = previousFilter ?: return
        previousFilter = null
        if (!nm.isNotificationPolicyAccessGranted) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                nm.setInterruptionFilter(saved)
            }
        } catch (_: SecurityException) {
            // Ignore if user revoked access mid-session
        }
    }
}
