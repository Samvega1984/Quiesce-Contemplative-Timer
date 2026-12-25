package com.example

import android.app.Application
import com.example.audio.AcousticAudioEngine
import com.example.data.MeditationRepository
import com.example.data.backup.BackupManager
import com.example.data.local.StillnessDatabase
import com.example.data.model.WatchBridgeMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.health.HealthConnectManager
import com.example.reminder.MindfulnessBellScheduler
import com.example.reminder.ReminderScheduler
import com.example.service.DndManager
import com.example.service.WatchNotificationHelper
import com.example.widget.StillnessWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StillnessApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: StillnessDatabase
        private set
    lateinit var repository: MeditationRepository
        private set
    lateinit var preferencesRepository: UserPreferencesRepository
        private set
    lateinit var audioEngine: AcousticAudioEngine
        private set
    lateinit var dndManager: DndManager
        private set
    lateinit var reminderScheduler: ReminderScheduler
        private set
    lateinit var mindfulnessBellScheduler: MindfulnessBellScheduler
        private set
    lateinit var backupManager: BackupManager
        private set
    lateinit var healthConnectManager: HealthConnectManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = StillnessDatabase.getInstance(this)
        repository = MeditationRepository(
            sessionDao = database.sessionDao(),
            presetDao = database.presetDao(),
            personalQuoteDao = database.personalQuoteDao(),
            retreatPlanDao = database.retreatPlanDao(),
        )
        preferencesRepository = UserPreferencesRepository(this)
        audioEngine = AcousticAudioEngine(this)
        dndManager = DndManager(this)
        dndManager.recoverStaleDndIfNeeded()
        reminderScheduler = ReminderScheduler(this)
        mindfulnessBellScheduler = MindfulnessBellScheduler(this)
        backupManager = BackupManager(this)
        healthConnectManager = HealthConnectManager(this)

        appScope.launch {
            repository.ensureDefaultPresets()
            val prefs = preferencesRepository.getPreferencesOnce()
            if (prefs.watchBridgeMode != WatchBridgeMode.QUIET_WATCH) {
                WatchNotificationHelper.ensureWatchChannels(this@StillnessApplication)
            }
            audioEngine.setBellVolume(prefs.bellVolume)
            audioEngine.setAmbientVolume(prefs.ambientVolume)
            audioEngine.setAmbientSpeakerOptimization(prefs.ambientSpeakerOptimization)
            audioEngine.setGentleBellOnset(prefs.gentleBellOnset)
            audioEngine.setUseAlarmAudioStream(prefs.useAlarmAudioStream)
            audioEngine.setAmbientBreathModulation(
                enabled = prefs.ambientBreathModulation,
                cadence = prefs.breathCadence,
            )
            if (prefs.reminderEnabled) {
                reminderScheduler.ensureScheduledIfMissing(prefs.reminderHour, prefs.reminderMinute)
            }
            if (prefs.mindfulnessBellEnabled) {
                mindfulnessBellScheduler.ensureScheduledIfMissing(
                    intervalMin = prefs.mindfulnessBellIntervalMin,
                    startHour = prefs.mindfulnessBellStartHour,
                    endHour = prefs.mindfulnessBellEndHour,
                    randomEnabled = prefs.mindfulnessBellRandomEnabled,
                    randomCountPerDay = prefs.mindfulnessBellRandomCountPerDay,
                )
            }
            StillnessWidgetUpdater.updateAllBlocking(this@StillnessApplication)
        }
    }
}
