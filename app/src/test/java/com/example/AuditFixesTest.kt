package com.example

import android.media.AudioManager
import com.example.audio.AcousticAudioEngine
import com.example.data.MeditationRepository
import com.example.data.backup.BackupManager
import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import com.example.data.local.PresetDao
import com.example.data.local.SessionDao
import com.example.data.local.StillnessDatabase
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.IntervalMode
import com.example.data.model.WatchBridgeMode
import com.example.data.stats.CalendarDay
import com.example.data.stats.PracticeInsightsCalculator
import com.example.data.stats.TimeOfDayPeriod
import com.example.reminder.MindfulnessBellReceiver
import com.example.reminder.MindfulnessBellScheduler
import com.example.service.MeditationTimerService
import com.example.service.TimerPhase
import com.example.service.TimerSnapshot
import com.example.service.TimerStateHolder
import com.example.service.WatchNotificationDiagnostics
import com.example.service.WatchNotificationHelper
import com.example.ui.StillnessViewModel
import com.example.ui.components.resolveHeatmapTapCell
import com.example.voice.VoiceCommand
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.TimeZone
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Pure JVM regression tests covering the 10-item bug & edge-case audit fixes.
 * Runs 100% offline without requiring Robolectric Android SDK downloads.
 */
class AuditFixesTest {

    @Test
    fun manualStopFade_decaysClickFreeWithinHandoffBudgetAt44100And48000() {
        for (sr in listOf(44100, 48000)) {
            val coeff = AcousticAudioEngine.computeExponentialFadeCoeff(
                tauSec = AcousticAudioEngine.MANUAL_STOP_FADE_TAU_SEC,
                sampleRate = sr,
            )
            var gain = 1.0f
            var frames = 0
            val maxFrames = sr * 2 // 2s ceiling sanity check
            while (gain >= AcousticAudioEngine.STOP_SILENCE_THRESHOLD && frames < maxFrames) {
                gain += (0f - gain) * coeff
                frames++
            }
            val fadeMs = (frames * 1000.0) / sr.toDouble()
            // Smooth & click-free (>200 ms) yet completes well before the 450 ms thread handoff timeout
            assertTrue(
                "Expected smooth fade >200 ms at $sr Hz, got ${"%.1f".format(fadeMs)} ms",
                fadeMs > 200.0,
            )
            assertTrue(
                "Expected fade to finish under handoff timeout (${AcousticAudioEngine.MANUAL_STOP_HANDOFF_TIMEOUT_MS} ms) at $sr Hz, got ${"%.1f".format(fadeMs)} ms",
                fadeMs < AcousticAudioEngine.MANUAL_STOP_HANDOFF_TIMEOUT_MS.toDouble(),
            )
        }
    }

    @Test
    fun balancedBellGain_preventsStartlesAndBuriedBellsWhilePreservingMonotonicity() {
        // 1. Muted bell always stays 0 regardless of ambient
        assertEquals(
            0f,
            AcousticAudioEngine.computeBalancedBellGain(
                bellVolume = 0f,
                ambientVolume = 1.0f,
                ambientAudible = true,
            ),
            0.0001f,
        )

        // 2. When ambient is silent/faded or Alarm stream is active, exact perceptual curve is preserved
        val rawBell20 = AcousticAudioEngine.computePerceptualBellGain(0.20f)
        val rawBell100 = AcousticAudioEngine.computePerceptualBellGain(1.0f)
        assertEquals(
            rawBell20,
            AcousticAudioEngine.computeBalancedBellGain(0.20f, 1.0f, ambientAudible = false),
            0.0001f,
        )
        assertEquals(
            rawBell100,
            AcousticAudioEngine.computeBalancedBellGain(1.0f, 0.25f, ambientAudible = true, useAlarmStream = true),
            0.0001f,
        )

        // 3. Default matched sliders (70% bell / 65% ambient) sit inside comfort corridor unchanged
        val rawBell70 = AcousticAudioEngine.computePerceptualBellGain(0.70f)
        assertEquals(
            rawBell70,
            AcousticAudioEngine.computeBalancedBellGain(0.70f, 0.65f, ambientAudible = true),
            0.0001f,
        )

        // 4. Loud ambient (100%) + quiet bell (20%) gently lifts bell so it is not buried
        val liftedBell = AcousticAudioEngine.computeBalancedBellGain(0.20f, 1.0f, ambientAudible = true)
        assertTrue(
            "Expected quiet bell over 100% ambient ($liftedBell) to be gently lifted above raw ($rawBell20)",
            liftedBell > rawBell20 * 3.0f,
        )
        assertTrue(
            "Expected lifted 20% bell ($liftedBell) to remain gentler than 70% bell ($rawBell70)",
            liftedBell < rawBell70,
        )

        // 5. Quiet ambient (25%) + max bell (100%) softly moderates bell to prevent startles
        val moderatedBell = AcousticAudioEngine.computeBalancedBellGain(1.0f, 0.25f, ambientAudible = true)
        assertTrue(
            "Expected 100% bell over 25% ambient ($moderatedBell) to be moderated well below raw 1.0",
            moderatedBell < 0.45f,
        )
        assertTrue(
            "Expected 100% bell over 25% ambient ($moderatedBell) to stay clearly above 25% ambient bed",
            moderatedBell > AcousticAudioEngine.computePerceptualAmbientGain(0.25f) * 1.5f,
        )

        // 6. Strictly monotonic across the entire 0..100% bell range for any active ambient level
        for (ambientPct in listOf(20, 50, 80, 100)) {
            var prev = -1f
            for (bellPct in 0..100 step 5) {
                val gain = AcousticAudioEngine.computeBalancedBellGain(
                    bellVolume = bellPct / 100f,
                    ambientVolume = ambientPct / 100f,
                    ambientAudible = true,
                )
                assertTrue(
                    "Expected strictly increasing gain at ambient=$ambientPct% bell=$bellPct% ($gain <= $prev)",
                    gain > prev,
                )
                prev = gain
            }
        }
    }

    @Test
    fun mindfulnessBellRingerMode_respectsSilentAndVibrateWithoutBlockingHeadphones() {
        // Silent ringer always mutes daytime chime audio
        assertTrue(
            MindfulnessBellReceiver.shouldMuteAudioForRingerMode(
                ringerMode = AudioManager.RINGER_MODE_SILENT,
                headphonesConnected = false,
            ),
        )
        assertTrue(
            MindfulnessBellReceiver.shouldMuteAudioForRingerMode(
                ringerMode = AudioManager.RINGER_MODE_SILENT,
                headphonesConnected = true,
            ),
        )

        // Vibrate ringer mutes speaker chimes (meetings) but allows private headphone bells
        assertTrue(
            MindfulnessBellReceiver.shouldMuteAudioForRingerMode(
                ringerMode = AudioManager.RINGER_MODE_VIBRATE,
                headphonesConnected = false,
            ),
        )
        assertFalse(
            MindfulnessBellReceiver.shouldMuteAudioForRingerMode(
                ringerMode = AudioManager.RINGER_MODE_VIBRATE,
                headphonesConnected = true,
            ),
        )

        // Normal ringer or unavailable manager allows audio
        assertFalse(
            MindfulnessBellReceiver.shouldMuteAudioForRingerMode(
                ringerMode = AudioManager.RINGER_MODE_NORMAL,
                headphonesConnected = false,
            ),
        )
        assertFalse(
            MindfulnessBellReceiver.shouldMuteAudioForRingerMode(
                ringerMode = null,
                headphonesConnected = false,
            ),
        )
    }

    @Test
    fun ensureDefaultPresets_isIdempotentUnderConcurrentStartupCalls() = runBlocking {
        val fakePresetDao = SlowFakePresetDao()
        val repo = MeditationRepository(
            sessionDao = NoOpSessionDao(),
            presetDao = fakePresetDao,
        )

        // Simulate StillnessApplication.onCreate() and StillnessViewModel.init racing concurrently
        val jobs = List(8) {
            async { repo.ensureDefaultPresets() }
        }
        jobs.awaitAll()

        assertEquals(
            "Default presets must be inserted exactly once with zero duplicates",
            StillnessDatabase.DEFAULT_PRESETS.size,
            fakePresetDao.stored.size,
        )
    }

    @Test
    fun backupReadBoundedUtf8_readsValidUtf8AndRejectsOversizedStreams() {
        val sample = """{"app":"Quiesce — Contemplative Timer","notes":"Breath · Stillness"}"""
        val ok = BackupManager.readBoundedUtf8(
            input = ByteArrayInputStream(sample.toByteArray(Charsets.UTF_8)),
            maxBytes = 1024,
        )
        assertEquals(sample, ok)

        // Exact boundary succeeds
        val exactBytes = ByteArray(1024) { 'a'.code.toByte() }
        val exactRead = BackupManager.readBoundedUtf8(
            input = ByteArrayInputStream(exactBytes),
            maxBytes = 1024,
        )
        assertEquals(1024, exactRead.length)

        // Exceeding cap throws immediately with user-friendly message
        val oversized = ByteArray(2 * 1024 * 1024) { 'x'.code.toByte() }
        try {
            BackupManager.readBoundedUtf8(
                input = ByteArrayInputStream(oversized),
                maxBytes = 1024 * 1024,
            )
            fail("Expected oversized backup stream to throw IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(
                "Unexpected error message: ${e.message}",
                e.message?.contains("too large", ignoreCase = true) == true,
            )
        }
    }

    @Test
    fun backupSanitizeImportedPreset_normalizesUnknownEnumsAndClampsPreEndBell() {
        val malformed = MeditationPreset(
            id = 0L,
            name = "Imported Custom",
            durationSec = 120, // 2 minutes
            warmupSec = 5,
            startBell = "unknown_bell_id",
            startBellStrikes = 2,
            intervalMode = "mystery_mode",
            intervalSec = 300,
            intervalBell = "bad_interval_bell",
            endBell = "legacy_bell",
            endBellStrikes = 1,
            preEndBellSec = 180, // invalid: >= 120s duration!
            ambientSound = "nonexistent_ambient",
            stagesJson = "{not valid json",
        )

        val cleaned = BackupManager.sanitizeImportedPreset(malformed)
        assertEquals(BellSound.TIBETAN_BOWL.id, cleaned.startBell)
        assertEquals(IntervalMode.OFF.id, cleaned.intervalMode)
        assertEquals(BellSound.TIBETAN_BOWL.id, cleaned.intervalBell)
        assertEquals(BellSound.TIBETAN_BOWL.id, cleaned.endBell)
        assertEquals(AmbientSound.SILENCE.id, cleaned.ambientSound)
        assertEquals("Pre-end bell must be cleared when >= durationSec", 0, cleaned.preEndBellSec)
        assertEquals("Malformed stagesJson must be cleared", "", cleaned.stagesJson)
    }

    @Test
    fun voiceTargetPresetResolution_avoidsLoggingTimedSessionAsOpenSession() {
        val morning = MeditationPreset(id = 1L, name = "Morning Practice", durationSec = 20 * 60)
        val openSession = MeditationPreset(id = 2L, name = "Open Session", durationSec = 0)
        val evening = MeditationPreset(id = 3L, name = "Evening Wind Down", durationSec = 15 * 60)
        val all = listOf(morning, openSession, evening)

        // Timed voice request while Open Session is active -> falls back to first timed profile
        val timedWhileOpen = StillnessViewModel.resolveVoiceTargetPreset(
            command = VoiceCommand.StartSession(durationSec = 10 * 60),
            allPresets = all,
            activePreset = openSession,
        )
        assertEquals(morning.id, timedWhileOpen.id)

        // Timed voice request while a timed profile is already active -> keeps active profile
        val timedWhileEvening = StillnessViewModel.resolveVoiceTargetPreset(
            command = VoiceCommand.StartSession(durationSec = 10 * 60),
            allPresets = all,
            activePreset = evening,
        )
        assertEquals(evening.id, timedWhileEvening.id)

        // Explicit open session request -> picks Open Session even if Morning is active
        val explicitOpen = StillnessViewModel.resolveVoiceTargetPreset(
            command = VoiceCommand.StartSession(openSession = true),
            allPresets = all,
            activePreset = morning,
        )
        assertEquals(openSession.id, explicitOpen.id)

        // Explicit profile query -> matches requested profile
        val explicitQuery = StillnessViewModel.resolveVoiceTargetPreset(
            command = VoiceCommand.StartSession(presetQuery = "Evening"),
            allPresets = all,
            activePreset = openSession,
        )
        assertEquals(evening.id, explicitQuery.id)

        // Generic "meditation" query + duration while Open Session is active -> still selects a timed profile
        val genericQueryWithDuration = StillnessViewModel.resolveVoiceTargetPreset(
            command = VoiceCommand.StartSession(presetQuery = "meditation", durationSec = 15 * 60),
            allPresets = all,
            activePreset = openSession,
        )
        assertEquals(morning.id, genericQueryWithDuration.id)
    }

    @Test
    fun watchTestNotificationId_isIsolatedFromActiveSessionAndWatchCards() {
        assertTrue(WatchNotificationHelper.NOTIFICATION_ID_WATCH_TEST != WatchNotificationHelper.NOTIFICATION_ID_WATCH_CUE)
        assertTrue(WatchNotificationHelper.NOTIFICATION_ID_WATCH_TEST != MeditationTimerService.NOTIFICATION_ID)
        assertTrue(WatchNotificationHelper.NOTIFICATION_ID_WATCH_CUE != MeditationTimerService.NOTIFICATION_ID)
    }

    @Test
    fun watchDiagnostics_reportsDndBypassPerWatchBridgeMode() {
        val noBypass = WatchNotificationDiagnostics(
            notificationsAllowed = true,
            controlsChannelEnabled = true,
            cueChannelEnabled = true,
            controlsBypassDnd = false,
            cueBypassDnd = false,
        )
        assertTrue(noBypass.isDndBypassConfiguredFor(WatchBridgeMode.QUIET_WATCH))
        assertFalse(noBypass.isDndBypassConfiguredFor(WatchBridgeMode.STANDARD))
        assertFalse(noBypass.isDndBypassConfiguredFor(WatchBridgeMode.WRIST_CUES))

        val cueBypassOnly = noBypass.copy(cueBypassDnd = true)
        assertFalse(cueBypassOnly.isDndBypassConfiguredFor(WatchBridgeMode.STANDARD))
        assertTrue(cueBypassOnly.isDndBypassConfiguredFor(WatchBridgeMode.WRIST_CUES))
    }

    @Test
    fun dismissCompletionWithSavedPreset_restoresBaseDurationAfterVoiceOverride() {
        val savedPreset = MeditationPreset(id = 7L, name = "Morning Practice", durationSec = 20 * 60)
        val ephemeralVoiceOverride = savedPreset.copy(durationSec = 5 * 60)

        TimerStateHolder.syncIdlePreset(ephemeralVoiceOverride)
        assertEquals(5 * 60, TimerStateHolder.state.value.totalDurationSec)

        TimerStateHolder.dismissCompletion(savedPreset)
        val restored = TimerStateHolder.state.value
        assertEquals(TimerPhase.IDLE, restored.phase)
        assertEquals(20 * 60, restored.totalDurationSec)
        assertEquals(20 * 60 * 1000L, restored.remainingMillis)
        assertEquals("Morning Practice", restored.presetName)
    }

    @Test
    fun timerSnapshotProgressFraction_animatesCooloffAndRespectsPausedFromPhase() {
        val cooloffQuarter = TimerSnapshot(
            phase = TimerPhase.COOLOFF,
            cooldownTotalSec = 120,
            cooldownRemainingMillis = 90_000L,
        )
        assertEquals(0.25f, cooloffQuarter.progressFraction, 0.001f)

        val pausedCooloffHalf = cooloffQuarter.copy(
            phase = TimerPhase.PAUSED,
            pausedFromPhase = TimerPhase.COOLOFF,
            cooldownRemainingMillis = 60_000L,
            remainingMillis = 0L,
        )
        assertEquals(0.50f, pausedCooloffHalf.progressFraction, 0.001f)

        val pausedWarmupHalf = TimerSnapshot(
            phase = TimerPhase.PAUSED,
            pausedFromPhase = TimerPhase.WARMUP,
            totalDurationSec = 1200,
            remainingMillis = 1_200_000L,
            warmupTotalSec = 10,
            warmupRemainingMillis = 5_000L,
        )
        assertEquals(0.50f, pausedWarmupHalf.progressFraction, 0.001f)

        val pausedOvertime = TimerSnapshot(
            phase = TimerPhase.PAUSED,
            pausedFromPhase = TimerPhase.OVERTIME,
            totalDurationSec = 1200,
            remainingMillis = 0L,
            overtimeMillis = 45_000L,
        )
        assertEquals(1.0f, pausedOvertime.progressFraction, 0.001f)
    }

    @Test
    fun watchNotificationStopAction_discardsUnder30sAndFinishesWhenLoggableOrBreak() {
        assertEquals(
            MeditationTimerService.ACTION_STOP_DISCARD,
            WatchNotificationHelper.resolveStopAction(canFinishAndLog = false, isRetreatBreak = false),
        )
        assertEquals(
            MeditationTimerService.ACTION_STOP_FINISH,
            WatchNotificationHelper.resolveStopAction(canFinishAndLog = true, isRetreatBreak = false),
        )
        assertEquals(
            MeditationTimerService.ACTION_STOP_FINISH,
            WatchNotificationHelper.resolveStopAction(canFinishAndLog = false, isRetreatBreak = true),
        )
    }

    @Test
    fun mindfulnessBellRandomSlots_handlesOutOfRangeStartHourWithoutCrash() {
        val slots = MindfulnessBellScheduler.generateRandomDaySlotsMillis(
            year = 2026,
            dayOfYear = 100,
            countPerDay = 3,
            startHour = 23,
            endHour = 23,
            timeZone = TimeZone.getTimeZone("UTC"),
        )
        assertTrue("Expected non-empty safe slots even when startHour=23", slots.isNotEmpty())
        assertEquals("Slots should be strictly sorted", slots.sorted(), slots)
    }

    @Test
    fun calendarDayParseIso_rejectsInvalidDatesAndAcceptsLeapDay() {
        assertNull(CalendarDay.parseIsoOrNull("2026-02-29"))
        assertNull(CalendarDay.parseIsoOrNull("2026-02-31"))
        assertNull(CalendarDay.parseIsoOrNull("2026-04-31"))
        assertNull(CalendarDay.parseIsoOrNull("2026-00-10"))
        assertEquals(CalendarDay(2024, 2, 29), CalendarDay.parseIsoOrNull("2024-02-29"))
        assertEquals(CalendarDay(2026, 3, 31), CalendarDay.parseIsoOrNull("2026-03-31"))
    }

    @Test
    fun practiceInsightsCalculator_usesTravelSafeCivilDayAndUtcOffset() {
        // 2026-03-31T23:30:00Z is 2026-04-01 08:30 AM in Tokyo (+09:00 = +540 min)
        val utcMillis = 1_775_000_000_000L // 2026-03-31T23:33:20Z -> 2026-04-01 08:33 in +09:00
        val tokyoSession = MeditationSession(
            id = 1L,
            startTimestamp = utcMillis,
            durationSeconds = 900,
            presetName = "Morning Practice",
            localDateIso = "2026-04-01",
            utcOffsetMinutes = 540,
        )
        val insights = PracticeInsightsCalculator.calculate(
            sessions = listOf(tokyoSession),
            today = CalendarDay(2026, 4, 15),
            timeZone = TimeZone.getTimeZone("America/Los_Angeles"),
        )
        assertEquals("Should count in April using localDateIso", 900, insights.thisMonthSeconds)
        assertEquals("Should not count in March", 0, insights.lastMonthSeconds)
        assertEquals(
            "Should bucket as MORNING (08:33 Tokyo) rather than afternoon in Los Angeles",
            TimeOfDayPeriod.MORNING,
            insights.peakTimeOfDay?.period,
        )
    }

    @Test
    fun heatmapTapHitTest_accountsForCenteredGridOnWideScreens() {
        // Wide tablet canvas (600x104) with 12x7 grid and 4px gaps:
        // cellH = (104 - 24) / 7 = 11.428 -> side = 11.428 -> totalW = 11.428*12 + 44 = 181.14
        // startX = (600 - 181.14) / 2 = 209.43
        val outsideLeft = resolveHeatmapTapCell(
            tapX = 50f,
            tapY = 52f,
            canvasWidth = 600f,
            canvasHeight = 104f,
            cols = 12,
            rows = 7,
            gapPx = 4f,
        )
        assertNull("Taps in empty left margin should return null", outsideLeft)

        val firstCell = resolveHeatmapTapCell(
            tapX = 212f,
            tapY = 5f,
            canvasWidth = 600f,
            canvasHeight = 104f,
            cols = 12,
            rows = 7,
            gapPx = 4f,
        )
        assertEquals(0 to 0, firstCell)

        val lastCell = resolveHeatmapTapCell(
            tapX = 388f,
            tapY = 98f,
            canvasWidth = 600f,
            canvasHeight = 104f,
            cols = 12,
            rows = 7,
            gapPx = 4f,
        )
        assertEquals(11 to 6, lastCell)
    }

    private class SlowFakePresetDao : PresetDao {
        val stored = CopyOnWriteArrayList<MeditationPreset>()
        private var nextId = 1L

        override fun getAllPresets(): Flow<List<MeditationPreset>> = flowOf(stored.toList())
        override suspend fun getAllPresetsOnce(): List<MeditationPreset> = stored.toList()
        override suspend fun getPresetById(id: Long): MeditationPreset? = stored.firstOrNull { it.id == id }
        override suspend fun count(): Int {
            delay(15L) // Exposes unsynchronized check-then-insert races
            return stored.size
        }

        override suspend fun maxSortOrder(): Int = stored.maxOfOrNull { it.sortOrder } ?: -1
        override suspend fun insert(preset: MeditationPreset): Long {
            delay(5L)
            val id = if (preset.id > 0L) preset.id else nextId++
            stored.add(preset.copy(id = id))
            return id
        }

        override suspend fun update(preset: MeditationPreset) {}
        override suspend fun updateAll(presets: List<MeditationPreset>) {}
        override suspend fun deleteById(id: Long) {}
    }

    private class NoOpSessionDao : SessionDao {
        override fun getAllSessions(): Flow<List<MeditationSession>> = flowOf(emptyList())
        override suspend fun getAllSessionsOnce(): List<MeditationSession> = emptyList()
        override suspend fun getSessionsInRange(startMillis: Long, endMillis: Long): List<MeditationSession> = emptyList()
        override suspend fun insert(session: MeditationSession): Long = 1L
        override suspend fun insertAll(sessions: List<MeditationSession>) {}
        override suspend fun update(session: MeditationSession) {}
        override suspend fun updateNotesById(id: Long, notes: String) {}
        override suspend fun updateNotesAndTagsById(id: Long, notes: String, tags: String) {}
        override suspend fun updateReflectionById(id: Long, notes: String, tags: String, affectTag: String) {}
        override suspend fun deleteById(id: Long) {}
    }
}
