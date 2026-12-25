package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MeditationSession
import com.example.data.model.IntervalMode
import com.example.data.stats.CalendarDay
import com.example.data.stats.StreakCalculator
import com.example.service.TimerStateHolder
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Quiesce — Contemplative Timer", appName)
    }

    @Test
    fun `streak stays active when anchored on yesterday before today session`() {
        val today = CalendarDay(2026, 12, 4)
        val sessions = listOf(
            MeditationSession(startTimestamp = today.minusDays(1).toStartOfDayMillis() + 3600_000L, durationSeconds = 1200, presetName = "Morning Sit"),
            MeditationSession(startTimestamp = today.minusDays(2).toStartOfDayMillis() + 3600_000L, durationSeconds = 900, presetName = "Morning Sit"),
            MeditationSession(startTimestamp = today.minusDays(3).toStartOfDayMillis() + 3600_000L, durationSeconds = 600, presetName = "Quick Reset"),
        )
        val stats = StreakCalculator.compute(sessions, today = today)
        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.longestStreak)
        assertEquals(3, stats.totalSessions)
        assertEquals(false, stats.hasMeditatedToday)
    }

    @Test
    fun `streak breaks after missing yesterday and tracks longest separately`() {
        val today = CalendarDay(2026, 12, 4)
        val sessions = listOf(
            MeditationSession(startTimestamp = today.minusDays(3).toStartOfDayMillis() + 3600_000L, durationSeconds = 1200, presetName = "Morning Sit"),
            MeditationSession(startTimestamp = today.minusDays(4).toStartOfDayMillis() + 3600_000L, durationSeconds = 1200, presetName = "Morning Sit"),
            MeditationSession(startTimestamp = today.minusDays(5).toStartOfDayMillis() + 3600_000L, durationSeconds = 1200, presetName = "Morning Sit"),
            MeditationSession(startTimestamp = today.minusDays(6).toStartOfDayMillis() + 3600_000L, durationSeconds = 1200, presetName = "Morning Sit"),
        )
        val stats = StreakCalculator.compute(sessions, today = today)
        assertEquals(0, stats.currentStreak)
        assertEquals(4, stats.longestStreak)
    }

    @Test
    fun `interval milestones compute accurately for fixed and halfway modes`() {
        val fixed = TimerStateHolder.computeIntervalMilestones(
            durationSec = 20 * 60,
            mode = IntervalMode.FIXED,
            intervalSec = 5 * 60,
        )
        assertEquals(listOf(300, 600, 900), fixed)

        val halfway = TimerStateHolder.computeIntervalMilestones(
            durationSec = 20 * 60,
            mode = IntervalMode.HALFWAY,
            intervalSec = 5 * 60,
        )
        assertEquals(listOf(600), halfway)
    }

    @Test
    fun `pali quotes daily index stays within bounds and non-empty`() {
        val idx = com.example.data.quotes.PaliQuotes.indexForDay(CalendarDay(2026, 12, 4))
        val quote = com.example.data.quotes.PaliQuotes.all[idx]
        assertEquals(true, quote.text.isNotBlank())
        assertEquals(true, quote.source.isNotBlank())
    }

    @Test
    fun `synthesized stereo bells have zero clipping and clean zero-bounded endpoints`() {
        val sounds = listOf(
            com.example.data.model.BellSound.TIBETAN_BOWL,
            com.example.data.model.BellSound.TINGSHA,
            com.example.data.model.BellSound.ZEN_GONG,
            com.example.data.model.BellSound.WOODBLOCK,
            com.example.data.model.BellSound.CHIME,
        )
        for (sound in sounds) {
            val pcm = com.example.audio.BellSynthesizer.synthesizeStereo(sound)
            assertEquals("Stereo interleaved length must be even", 0, pcm.size % 2)
            assertEquals("Non-empty buffer for $sound", true, pcm.size > 44100)

            var maxAbs = 0
            for (s in pcm) {
                val a = kotlin.math.abs(s.toInt())
                if (a > maxAbs) maxAbs = a
            }
            // Healthy calibrated level with strict headroom (matches ambient loudness without clipping)
            assertEquals("Peak level healthy for $sound (got $maxAbs)", true, maxAbs in 8000..18500)
            // Zero click at attack and tail
            assertEquals("Clean onset L for $sound", true, kotlin.math.abs(pcm[0].toInt()) <= 10)
            assertEquals("Clean onset R for $sound", true, kotlin.math.abs(pcm[1].toInt()) <= 10)
            assertEquals("Clean tail L for $sound", true, kotlin.math.abs(pcm[pcm.size - 2].toInt()) <= 2)
            assertEquals("Clean tail R for $sound", true, kotlin.math.abs(pcm[pcm.size - 1].toInt()) <= 2)
        }
    }

    @Test
    fun `widget snapshot computes current streak longest streak and minute daily goal accurately`() {
        val today = CalendarDay(2026, 12, 4)
        val sessions = listOf(
            // Earlier 4-day streak (longest)
            MeditationSession(startTimestamp = today.minusDays(10).toStartOfDayMillis() + 3600_000L, durationSeconds = 900, presetName = "Morning Sit"),
            MeditationSession(startTimestamp = today.minusDays(9).toStartOfDayMillis() + 3600_000L, durationSeconds = 900, presetName = "Morning Sit"),
            MeditationSession(startTimestamp = today.minusDays(8).toStartOfDayMillis() + 3600_000L, durationSeconds = 900, presetName = "Morning Sit"),
            MeditationSession(startTimestamp = today.minusDays(7).toStartOfDayMillis() + 3600_000L, durationSeconds = 900, presetName = "Morning Sit"),
            // Current 2-day streak (yesterday + today 7 minutes so far)
            MeditationSession(startTimestamp = today.minusDays(1).toStartOfDayMillis() + 3600_000L, durationSeconds = 1200, presetName = "Morning Sit"),
            MeditationSession(startTimestamp = today.toStartOfDayMillis() + 3600_000L, durationSeconds = 420, presetName = "Quick Reset"),
        )

        val underGoal = com.example.widget.StillnessWidgetUpdater.computeSnapshot(
            sessions = sessions,
            dailyGoalMinutes = 10,
            today = today,
        )
        assertEquals(1, underGoal.currentStreak)
        assertEquals(4, underGoal.longestStreak)
        assertEquals(7, underGoal.todayMinutes)
        assertEquals(false, underGoal.dailyGoalMet)

        val anySitGoal = com.example.widget.StillnessWidgetUpdater.computeSnapshot(
            sessions = sessions,
            dailyGoalMinutes = 1,
            today = today,
        )
        assertEquals(true, anySitGoal.dailyGoalMet)

        val metGoal = com.example.widget.StillnessWidgetUpdater.computeSnapshot(
            sessions = sessions + MeditationSession(
                startTimestamp = today.toStartOfDayMillis() + 7200_000L,
                durationSeconds = 300,
                presetName = "Evening Sit",
            ),
            dailyGoalMinutes = 10,
            today = today,
        )
        assertEquals(12, metGoal.todayMinutes)
        assertEquals(true, metGoal.dailyGoalMet)
    }

    @Test
    fun `widget prefs store saves loads and cleans up per instance`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val widgetId = 42
        val config = com.example.widget.WidgetInstanceConfig(
            surfaceStyle = com.example.widget.WidgetSurfaceStyle.TRANSLUCENT,
            displayMode = com.example.widget.WidgetDisplayMode.QUOTE,
        )
        com.example.widget.WidgetPrefsStore.save(context, widgetId, config)

        val loaded = com.example.widget.WidgetPrefsStore.load(
            context,
            widgetId,
            com.example.widget.WidgetDisplayMode.AUTO,
        )
        assertEquals(com.example.widget.WidgetSurfaceStyle.TRANSLUCENT, loaded.surfaceStyle)
        assertEquals(com.example.widget.WidgetDisplayMode.QUOTE, loaded.displayMode)

        com.example.widget.WidgetPrefsStore.remove(context, widgetId)
        val afterRemove = com.example.widget.WidgetPrefsStore.load(
            context,
            widgetId,
            com.example.widget.WidgetDisplayMode.AUTO,
        )
        assertEquals(com.example.widget.WidgetDisplayMode.AUTO, afterRemove.displayMode)
        assertEquals(com.example.widget.WidgetSurfaceStyle.PURE_BLACK, afterRemove.surfaceStyle)
    }

    @Test
    fun `free sit preset and start bell strikes sync cleanly in timer state`() {
        val freeSit = com.example.data.local.StillnessDatabase.DEFAULT_PRESETS
            .firstOrNull { it.isFreeSit }
        assertEquals(true, freeSit != null)
        assertEquals("Open Session", freeSit!!.name)
        assertEquals(0, freeSit.durationSec)
        assertEquals(1, freeSit.startBellStrikes)

        val multiStrikeFreeSit = freeSit.copy(startBellStrikes = 3)
        assertEquals(3, multiStrikeFreeSit.startBellStrikes)
        assertEquals(true, multiStrikeFreeSit.isFreeSit)

        TimerStateHolder.syncIdlePreset(multiStrikeFreeSit)
        val snap = TimerStateHolder.state.value
        assertEquals(true, snap.isFreeSit)
        assertEquals(0L, snap.remainingMillis)
        assertEquals(0L, snap.elapsedMillis)
        assertEquals(emptyList<Int>(), snap.intervalMilestonesSec)
    }

    @Test
    fun `overtime phase stays active with full ring and defaults for bell volume and interruption pause`() {
        val overtimeSnap = com.example.service.TimerSnapshot(
            phase = com.example.service.TimerPhase.OVERTIME,
            totalDurationSec = 1200,
            remainingMillis = 0L,
            overtimeMillis = 195_000L,
            elapsedMeditationSec = 1395,
        )
        assertEquals(true, overtimeSnap.isActiveSession)
        assertEquals(1f, overtimeSnap.progressFraction, 0.001f)
        assertEquals(false, overtimeSnap.pausedByInterruption)

        val defaultPrefs = com.example.data.preferences.UserPreferences()
        assertEquals(0.70f, defaultPrefs.bellVolume, 0.001f)
        assertEquals(true, defaultPrefs.pauseOnInterruption)
        assertEquals(false, defaultPrefs.overtimeEnabled)
        assertEquals(true, defaultPrefs.aodTimerEnabled)
    }

    @Test
    fun `dim screen override yields to lower adaptive or manual brightness in dark rooms`() {
        val none = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val cap = com.example.ui.ScreenBrightnessHelper.DIM_BRIGHTNESS_CAP

        // Lower adaptive brightness than dim cap -> never brighten above it
        assertEquals(
            none,
            com.example.ui.ScreenBrightnessHelper.computeDimBrightnessOverride(
                currentSystemBrightness = 0.015f,
                isAdaptiveMode = true,
                ambientLux = 80f,
            ),
            0.0001f,
        )

        // Dark room with adaptive brightness enabled (even if system setting is stale) -> yield to adaptive
        assertEquals(
            none,
            com.example.ui.ScreenBrightnessHelper.computeDimBrightnessOverride(
                currentSystemBrightness = 0.30f,
                isAdaptiveMode = true,
                ambientLux = 5f,
            ),
            0.0001f,
        )

        // Unknown system brightness under adaptive mode -> yield rather than risking brightening
        assertEquals(
            none,
            com.example.ui.ScreenBrightnessHelper.computeDimBrightnessOverride(
                currentSystemBrightness = null,
                isAdaptiveMode = true,
                ambientLux = null,
            ),
            0.0001f,
        )

        // Bright room with adaptive brightness -> gently dim to cap
        assertEquals(
            cap,
            com.example.ui.ScreenBrightnessHelper.computeDimBrightnessOverride(
                currentSystemBrightness = 0.65f,
                isAdaptiveMode = true,
                ambientLux = 250f,
            ),
            0.0001f,
        )

        // Manual brightness already lower than cap -> keep user's lower manual brightness
        assertEquals(
            none,
            com.example.ui.ScreenBrightnessHelper.computeDimBrightnessOverride(
                currentSystemBrightness = 0.02f,
                isAdaptiveMode = false,
                ambientLux = 5f,
            ),
            0.0001f,
        )

        // Manual brightness higher than cap -> dim to cap
        assertEquals(
            cap,
            com.example.ui.ScreenBrightnessHelper.computeDimBrightnessOverride(
                currentSystemBrightness = 0.50f,
                isAdaptiveMode = false,
                ambientLux = 5f,
            ),
            0.0001f,
        )
    }

    @Test
    fun `json backup import restores custom presets and deduplicates existing ones`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupManager = com.example.data.backup.BackupManager(context)

        val json = """
            {
              "app": "Stillness",
              "version": 1,
              "sessions": [
                {"start_timestamp": 1700000000000, "duration_seconds": 1200, "preset_name": "Morning Sit", "notes": "Calm breath"},
                {"start_timestamp": 1700086400000, "duration_seconds": 900, "preset_name": "Evening Unwind", "notes": ""}
              ],
              "presets": [
                {"name": "Morning Sit", "duration_sec": 1200, "start_bell_strikes": 2},
                {"name": "Evening Unwind", "duration_sec": 1500, "warmup_sec": 10, "start_bell": "zen_gong", "start_bell_strikes": 3, "ambient_sound": "rain"}
              ]
            }
        """.trimIndent()

        val existingSessions = listOf(
            MeditationSession(startTimestamp = 1700000000000L, durationSeconds = 1200, presetName = "Morning Sit"),
        )
        val existingPresets = listOf(
            com.example.data.local.MeditationPreset(id = 1L, name = "morning sit", durationSec = 1200),
        )

        val parsed = backupManager.parseImportContent(json, existingSessions, existingPresets)
        assertEquals(1, parsed.summary.importedSessions)
        assertEquals(1, parsed.summary.skippedDuplicates)
        assertEquals(1, parsed.summary.importedPresets)
        assertEquals("Evening Unwind", parsed.presetsToInsert.single().name)
        assertEquals(1500, parsed.presetsToInsert.single().durationSec)
        assertEquals(3, parsed.presetsToInsert.single().startBellStrikes)
        assertEquals("rain", parsed.presetsToInsert.single().ambientSound)
    }

    @Test
    fun `reminder time formatter respects 12h and 24h formats and daily quote defaults off`() {
        assertEquals("8:05 AM", com.example.ui.screens.formatReminderTime(8, 5, is24Hour = false))
        assertEquals("08:05", com.example.ui.screens.formatReminderTime(8, 5, is24Hour = true))
        assertEquals("9:30 PM", com.example.ui.screens.formatReminderTime(21, 30, is24Hour = false))
        assertEquals("21:30", com.example.ui.screens.formatReminderTime(21, 30, is24Hour = true))
        assertEquals(false, com.example.data.preferences.UserPreferences().showDailyQuote)
    }

    @Test
    fun `bell strike spacing supports natural defaults and custom bowing intervals`() {
        assertEquals(
            2600L,
            com.example.audio.AcousticAudioEngine.computeStrikeSpacingMs(
                com.example.data.model.BellSound.TIBETAN_BOWL,
                0,
            ),
        )
        assertEquals(
            3000L,
            com.example.audio.AcousticAudioEngine.computeStrikeSpacingMs(
                com.example.data.model.BellSound.ZEN_GONG,
                0,
            ),
        )
        assertEquals(
            12_000L,
            com.example.audio.AcousticAudioEngine.computeStrikeSpacingMs(
                com.example.data.model.BellSound.ZEN_GONG,
                12,
            ),
        )
        // Clamps above max 30s
        assertEquals(
            30_000L,
            com.example.audio.AcousticAudioEngine.computeStrikeSpacingMs(
                com.example.data.model.BellSound.TIBETAN_BOWL,
                99,
            ),
        )
    }

    @Test
    fun `per-preset behavior overrides resolve against app defaults cleanly`() {
        val base = com.example.data.local.MeditationPreset(name = "Morning Sit", durationSec = 1200)
        assertEquals(false, base.hasBehaviorOverrides)
        assertEquals(true, base.effectiveAutoDnd(appDefault = true))
        assertEquals(false, base.effectiveAutoDnd(appDefault = false))
        assertEquals(true, base.effectiveOvertime(appDefault = true))
        assertEquals(true, base.effectiveKeepScreenAwake(appDefault = true))

        val lunch = base.copy(name = "Lunch Sit", autoDnd = false, overtimeEnabled = true, keepScreenAwake = false)
        assertEquals(true, lunch.hasBehaviorOverrides)
        assertEquals(false, lunch.effectiveAutoDnd(appDefault = true))
        assertEquals(true, lunch.effectiveOvertime(appDefault = false))
        assertEquals(false, lunch.effectiveKeepScreenAwake(appDefault = true))
    }

    @Test
    fun `json backup import preserves strike interval and per-preset behavior overrides`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupManager = com.example.data.backup.BackupManager(context)
        val json = """
            {
              "app": "Stillness",
              "version": 1,
              "sessions": [],
              "presets": [
                {
                  "name": "Morning Bowing",
                  "duration_sec": 1800,
                  "start_bell_strikes": 3,
                  "end_bell_strikes": 3,
                  "bell_strike_interval_sec": 12,
                  "auto_dnd": true,
                  "overtime_enabled": false,
                  "keep_screen_awake": true
                },
                {
                  "name": "Lunch Sit",
                  "duration_sec": 600,
                  "auto_dnd": false
                }
              ]
            }
        """.trimIndent()

        val parsed = backupManager.parseImportContent(json, emptyList(), emptyList())
        assertEquals(2, parsed.presetsToInsert.size)
        val morning = parsed.presetsToInsert[0]
        assertEquals(12, morning.bellStrikeIntervalSec)
        assertEquals(true, morning.autoDnd)
        assertEquals(false, morning.overtimeEnabled)
        assertEquals(true, morning.keepScreenAwake)

        val lunch = parsed.presetsToInsert[1]
        assertEquals(0, lunch.bellStrikeIntervalSec)
        assertEquals(false, lunch.autoDnd)
        assertEquals(null, lunch.overtimeEnabled)
        assertEquals(null, lunch.keepScreenAwake)
    }

    @Test
    fun `expanded quote library contains early buddhist and theravada teachers with valid text`() {
        val quotes = com.example.data.quotes.PaliQuotes.all
        assertEquals(true, quotes.size >= 35)
        quotes.forEach { q ->
            assertEquals("Quote text non-blank", true, q.text.isNotBlank())
            assertEquals("Quote source non-blank", true, q.source.isNotBlank())
        }
        val sources = quotes.map { it.source }.toSet()
        assertEquals(true, sources.any { it.contains("Ajahn Chah") })
        assertEquals(true, sources.any { it.contains("Sayadaw U Tejaniya") })
        assertEquals(true, sources.any { it.contains("Upasika Kee Nanayon") })
        assertEquals(true, sources.any { it.contains("Anapanasati") })
    }

    @Test
    fun `history formatters respect 12h and 24h clocks and round or preserve overtime seconds`() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 5, 21, 5, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val ts = cal.timeInMillis

        assertEquals(
            "9:05 PM",
            com.example.ui.screens.formatHistoryTimestamp(ts, includeDate = false, is24Hour = false, locale = java.util.Locale.US),
        )
        assertEquals(
            "21:05",
            com.example.ui.screens.formatHistoryTimestamp(ts, includeDate = false, is24Hour = true, locale = java.util.Locale.US),
        )
        assertEquals(
            "Dec 5 · 21:05",
            com.example.ui.screens.formatHistoryTimestamp(ts, includeDate = true, is24Hour = true, locale = java.util.Locale.US),
        )
        assertEquals(
            "Sat, Dec 5 · 21:05",
            com.example.ui.screens.formatHistoryDetailTimestamp(ts, is24Hour = true, locale = java.util.Locale.US),
        )

        assertEquals("45s", com.example.ui.screens.formatLoggedDurationCompact(45))
        assertEquals("20m", com.example.ui.screens.formatLoggedDurationCompact(1200))
        assertEquals("21m", com.example.ui.screens.formatLoggedDurationCompact(1250))

        assertEquals("45s", com.example.ui.screens.formatLoggedDurationExact(45))
        assertEquals("20 min", com.example.ui.screens.formatLoggedDurationExact(1200))
        assertEquals("20m 50s", com.example.ui.screens.formatLoggedDurationExact(1250))
    }

    @Test
    fun `multi-tradition quote library validates every tradition including secular all and none`() {
        val day = CalendarDay(2026, 12, 5)
        val nonEmptyTraditions = com.example.data.quotes.QuoteTradition.entries.filter {
            it != com.example.data.quotes.QuoteTradition.NONE
        }

        nonEmptyTraditions.forEach { tradition ->
            val quotes = com.example.data.quotes.ContemplativeQuotes.quotesFor(tradition)
            assertEquals("Expected >= 15 quotes for $tradition", true, quotes.size >= 15)
            quotes.forEach { q ->
                assertEquals("Non-blank text in $tradition", true, q.text.isNotBlank())
                assertEquals("Non-blank source in $tradition", true, q.source.isNotBlank())
            }
            val dailyQuote = com.example.data.quotes.ContemplativeQuotes.quoteForDay(tradition, day, offset = 0)
            assertEquals("Daily quote exists for $tradition", true, dailyQuote != null)
            val offsetQuote = com.example.data.quotes.ContemplativeQuotes.quoteForDay(tradition, day, offset = -3)
            assertEquals("Negative offset wraps safely for $tradition", true, offsetQuote != null)
            val sample = com.example.data.quotes.ContemplativeQuotes.sampleQuote(tradition)
            assertEquals("Sample quote exists for $tradition", true, sample != null)
        }

        // NONE returns empty list and null daily/sample quotes
        assertEquals(
            emptyList<com.example.data.quotes.ContemplativeQuote>(),
            com.example.data.quotes.ContemplativeQuotes.quotesFor(com.example.data.quotes.QuoteTradition.NONE),
        )
        assertEquals(
            null,
            com.example.data.quotes.ContemplativeQuotes.quoteForDay(com.example.data.quotes.QuoteTradition.NONE, day),
        )
        assertEquals(
            null,
            com.example.data.quotes.ContemplativeQuotes.sampleQuote(com.example.data.quotes.QuoteTradition.NONE),
        )

        // ALL combines every individual tradition
        val expectedTotal = com.example.data.quotes.QuoteTradition.entries
            .filter {
                it != com.example.data.quotes.QuoteTradition.ALL &&
                    it != com.example.data.quotes.QuoteTradition.NONE
            }
            .sumOf { com.example.data.quotes.ContemplativeQuotes.quotesFor(it).size }
        assertEquals(
            expectedTotal,
            com.example.data.quotes.ContemplativeQuotes.quotesFor(com.example.data.quotes.QuoteTradition.ALL).size,
        )

        // Round-trip ID parsing and defaults
        com.example.data.quotes.QuoteTradition.entries.forEach { t ->
            assertEquals(t, com.example.data.quotes.QuoteTradition.fromId(t.id))
        }
        assertEquals(
            com.example.data.quotes.QuoteTradition.ALL,
            com.example.data.quotes.QuoteTradition.fromId("unknown_id"),
        )
        val defaults = com.example.data.preferences.UserPreferences()
        assertEquals(com.example.data.quotes.QuoteTradition.NONE, defaults.quoteTradition)
        assertEquals(emptySet<com.example.data.quotes.QuoteTradition>(), defaults.quoteTraditions)
        assertEquals(false, defaults.showDailyQuote)
        assertEquals(false, defaults.hasCompletedOnboarding)
    }

    @Test
    fun `multi-tradition selection interleaves chosen traditions and encodes cleanly`() {
        val selected = setOf(
            com.example.data.quotes.QuoteTradition.EARLY_BUDDHIST,
            com.example.data.quotes.QuoteTradition.ZEN_MAHAYANA,
            com.example.data.quotes.QuoteTradition.SECULAR,
        )
        val blended = com.example.data.quotes.ContemplativeQuotes.quotesFor(selected)
        val expectedSize = com.example.data.quotes.PaliQuotes.all.size +
            com.example.data.quotes.ContemplativeQuotes.zenAndMahayana.size +
            com.example.data.quotes.ContemplativeQuotes.secular.size
        assertEquals(expectedSize, blended.size)

        // First three entries interleave one from each selected tradition in alphabetical order
        assertEquals(com.example.data.quotes.ContemplativeQuotes.secular.first(), blended[0])
        assertEquals(com.example.data.quotes.PaliQuotes.all.first(), blended[1])
        assertEquals(com.example.data.quotes.ContemplativeQuotes.zenAndMahayana.first(), blended[2])

        // Encode / decode round-trip preserves exact multi-selection and handles empty set (No Quotes)
        val encoded = com.example.data.quotes.QuoteTradition.encodeSelection(selected)
        assertEquals(selected, com.example.data.quotes.QuoteTradition.decodeSelection(encoded))
        assertEquals("", com.example.data.quotes.QuoteTradition.encodeSelection(emptySet()))
        assertEquals(
            emptySet<com.example.data.quotes.QuoteTradition>(),
            com.example.data.quotes.QuoteTradition.decodeSelection(""),
        )

        // Display titles & sample cycling
        assertEquals(
            "Secular · Theravada · Zen",
            com.example.data.quotes.ContemplativeQuotes.selectionTitle(selected),
        )
        assertEquals(
            "No Quotes",
            com.example.data.quotes.ContemplativeQuotes.selectionTitle(emptySet()),
        )
        assertEquals(
            "All Traditions",
            com.example.data.quotes.ContemplativeQuotes.selectionTitle(
                com.example.data.quotes.QuoteTradition.selectableTraditions.toSet(),
            ),
        )
        assertEquals(null, com.example.data.quotes.ContemplativeQuotes.quoteForDay(emptySet()))
        assertEquals(true, com.example.data.quotes.ContemplativeQuotes.quoteForDay(selected) != null)
    }

    @Test
    fun `json and csv backup preserve affect tags breath cycle counts routine anchors and random bells`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupManager = com.example.data.backup.BackupManager(context)

        val session = MeditationSession(
            startTimestamp = 1750000000000L,
            durationSeconds = 900,
            presetName = "Morning Coherent",
            notes = "Clear mind after tea",
            tags = "Breath",
            affectTag = "Settled",
            localDateIso = "2025-06-15",
            utcOffsetMinutes = -420,
        )
        val preset = com.example.data.local.MeditationPreset(
            name = "Morning Coherent",
            durationSec = 900,
            breathCycleCount = 30,
        )
        val prefs = com.example.data.preferences.UserPreferences(
            reminderRoutineAnchor = "pour morning coffee",
            mindfulnessBellRandomEnabled = true,
            mindfulnessBellRandomCountPerDay = 4,
        )

        // JSON round-trip
        val exportedJson = backupManager.buildExportJson(
            sessions = listOf(session),
            presets = listOf(preset),
            preferences = prefs,
        ).toString()
        val parsedJson = backupManager.parseImportContent(
            content = exportedJson,
            existingSessions = emptyList(),
            existingPresets = emptyList(),
        )
        assertEquals(1, parsedJson.sessionsToInsert.size)
        assertEquals("Settled", parsedJson.sessionsToInsert.single().affectTag)
        assertEquals(1, parsedJson.presetsToInsert.size)
        assertEquals(30, parsedJson.presetsToInsert.single().breathCycleCount)
        assertEquals("pour morning coffee", parsedJson.preferences?.reminderRoutineAnchor)
        assertEquals(true, parsedJson.preferences?.mindfulnessBellRandomEnabled)
        assertEquals(4, parsedJson.preferences?.mindfulnessBellRandomCountPerDay)

        // CSV round-trip (9-column Quiesce format including affect_tag)
        val csv = buildString {
            appendLine("start_timestamp,date_iso,duration_seconds,duration_minutes,preset_name,notes,tags,local_date_iso,affect_tag")
            appendLine("1750086400000,2025-06-16T08:00:00Z,600,10.0,Evening Sit,Quiet room,Stillness,2025-06-16,Grateful")
        }
        val parsedCsv = backupManager.parseImportContent(
            content = csv,
            existingSessions = emptyList(),
            existingPresets = emptyList(),
        )
        assertEquals(1, parsedCsv.sessionsToInsert.size)
        assertEquals("Grateful", parsedCsv.sessionsToInsert.single().affectTag)
        assertEquals("2025-06-16", parsedCsv.sessionsToInsert.single().localDateIso)
    }
}
