package com.example.service

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.service.quicksettings.PendingIntentActivityWrapper
import androidx.core.service.quicksettings.TileServiceCompat
import com.example.MainActivity
import com.example.StillnessApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class StillnessTileService : TileService() {

    private var tileScope: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        tileScope?.cancel()
        tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scope ->
            scope.launch {
                val tile = qsTile ?: return@launch
                val timer = TimerStateHolder.state.value
                val app = applicationContext as? StillnessApplication

                val subtitleText = when (timer.phase) {
                    TimerPhase.WARMUP -> "Preparing"
                    TimerPhase.RUNNING -> if (timer.isFreeSit) "Open session" else "Meditating"
                    TimerPhase.OVERTIME -> "Overtime"
                    TimerPhase.COOLOFF -> "Re-entering"
                    TimerPhase.PAUSED -> "Paused"
                    TimerPhase.IDLE, TimerPhase.COMPLETED -> {
                        val activeName = runCatching {
                            if (app != null) {
                                val prefs = app.preferencesRepository.getPreferencesOnce()
                                if (prefs.reminderEnabled) {
                                    app.reminderScheduler.ensureScheduledIfMissing(
                                        prefs.reminderHour,
                                        prefs.reminderMinute,
                                    )
                                }
                                if (prefs.mindfulnessBellEnabled) {
                                    app.mindfulnessBellScheduler.ensureScheduledIfMissing(
                                        intervalMin = prefs.mindfulnessBellIntervalMin,
                                        startHour = prefs.mindfulnessBellStartHour,
                                        endHour = prefs.mindfulnessBellEndHour,
                                        randomEnabled = prefs.mindfulnessBellRandomEnabled,
                                        randomCountPerDay = prefs.mindfulnessBellRandomCountPerDay,
                                    )
                                }
                                app.repository.getPresetById(prefs.activePresetId)?.name
                                    ?: app.repository.getAllPresetsOnce().firstOrNull()?.name
                            } else {
                                null
                            }
                        }.getOrNull()
                        activeName ?: "Start practice"
                    }
                }

                tile.label = "Quiesce"
                tile.state = if (timer.isActiveSession) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = subtitleText
                }
                tile.updateTile()
            }
        }
    }

    override fun onStopListening() {
        tileScope?.cancel()
        tileScope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val launchAction = Runnable {
            val shouldQuickStart = !TimerStateHolder.state.value.isActiveSession
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_QUICK_START, shouldQuickStart)
            }

            val wrapper = PendingIntentActivityWrapper(
                this,
                60_001,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT,
                false,
            )
            TileServiceCompat.startActivityAndCollapse(this, wrapper)
        }

        if (isLocked) {
            unlockAndRun(launchAction)
        } else {
            launchAction.run()
        }
    }

    companion object {
        fun requestRefresh(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, StillnessTileService::class.java),
                )
            }
        }
    }
}
