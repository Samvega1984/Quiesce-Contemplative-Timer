package com.example

import com.example.data.backup.BackupManager
import com.example.data.backup.RestoredPreferences
import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import com.example.data.local.PersonalQuote
import com.example.data.local.RetreatPlan
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.BreathCadence
import com.example.data.model.BreathPhase
import com.example.data.model.BreathPreset
import com.example.data.model.PracticeTags
import com.example.data.model.RetreatBlock
import com.example.data.model.RetreatBlockCodec
import com.example.data.model.RetreatBlockKind
import com.example.data.model.SessionStage
import com.example.data.model.SessionStageCodec
import com.example.data.quotes.QuoteResolver
import com.example.data.quotes.QuoteSourceMode
import com.example.data.quotes.QuoteTradition
import com.example.data.stats.CalendarDay
import com.example.data.stats.PracticeInsightsCalculator
import com.example.data.stats.StreakCalculator
import com.example.data.stats.TimeOfDayPeriod
import com.example.service.TimerPhase
import com.example.service.TimerStateHolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PowerFeaturesTest {

    @Test
    fun breathCadence_twoPhaseAndFourPhaseEvaluation() {
        val calm = BreathPreset.CALM_4_6.cadence
        assertEquals(10.0, calm.totalCycleSec, 0.001)
        assertEquals("4s / 6s", calm.compactLabel)
        assertEquals(BreathPhase.INHALE, calm.evaluateAt(1_000L).phase)
        assertEquals(BreathPhase.EXHALE, calm.evaluateAt(5_000L).phase)
        assertEquals(0L, calm.evaluateAt(500L).transitionIndex)
        assertEquals(1L, calm.evaluateAt(4_500L).transitionIndex)
        assertEquals(2L, calm.evaluateAt(10_500L).transitionIndex)

        val box = BreathPreset.BOX_4_4_4_4.cadence
        assertEquals(16.0, box.totalCycleSec, 0.001)
        assertEquals("4-4-4-4", box.compactLabel)
        assertEquals(BreathPhase.INHALE, box.evaluateAt(2_000L).phase)
        val holdIn = box.evaluateAt(6_000L)
        assertEquals(BreathPhase.HOLD_IN, holdIn.phase)
        assertEquals(1f, holdIn.haloProgress, 0.001f)
        assertEquals(BreathPhase.EXHALE, box.evaluateAt(10_000L).phase)
        val holdOut = box.evaluateAt(14_000L)
        assertEquals(BreathPhase.HOLD_OUT, holdOut.phase)
        assertEquals(0f, holdOut.haloProgress, 0.001f)
    }

    @Test
    fun breathCadence_overridePrecedenceStageOverProfileOverGlobal() {
        assertTrue(BreathCadence.resolveEffectiveEnabled(globalEnabled = true, profileOverride = null, stageOverride = null))
        assertFalse(BreathCadence.resolveEffectiveEnabled(globalEnabled = true, profileOverride = false, stageOverride = null))
        assertTrue(BreathCadence.resolveEffectiveEnabled(globalEnabled = false, profileOverride = false, stageOverride = true))
        assertFalse(BreathCadence.resolveEffectiveEnabled(globalEnabled = true, profileOverride = true, stageOverride = false))
    }

    @Test
    fun sessionStageCodec_preservesLegacyAndRoundTripsCueOverrides() {
        // Legacy 2-field format still decodes cleanly
        val legacy = "300|Breath\n600|Stillness"
        val decodedLegacy = SessionStageCodec.decode(legacy)
        assertEquals(2, decodedLegacy.size)
        assertEquals("Breath", decodedLegacy[0].label)
        assertNull(decodedLegacy[0].transitionBellOverride)
        assertNull(decodedLegacy[0].ambientSoundOverride)
        assertNull(decodedLegacy[0].breathPacerEnabled)

        // Extended 5-field format round-trips bell, ambient, and breath overrides
        val customStages = listOf(
            SessionStage(
                label = "Arrival",
                durationSec = 300,
                transitionBellId = null,
                ambientSoundId = AmbientSound.RAIN.id,
                breathPacerEnabled = true,
            ),
            SessionStage(
                label = "Deep Silence",
                durationSec = 900,
                transitionBellId = BellSound.ZEN_GONG.id,
                ambientSoundId = AmbientSound.SILENCE.id,
                breathPacerEnabled = false,
            ),
        )
        val encoded = SessionStageCodec.encode(customStages)
        val decoded = SessionStageCodec.decode(encoded)
        assertEquals(2, decoded.size)
        assertEquals(AmbientSound.RAIN, decoded[0].ambientSoundOverride)
        assertEquals(true, decoded[0].breathPacerEnabled)
        assertEquals(BellSound.ZEN_GONG, decoded[1].transitionBellOverride)
        assertEquals(AmbientSound.SILENCE, decoded[1].ambientSoundOverride)
        assertEquals(false, decoded[1].breathPacerEnabled)
    }

    @Test
    fun retreatBlockCodec_roundTripsAndTracksCompletionMask() {
        val blocks = listOf(
            RetreatBlock("Opening Sit", 25 * 60, RetreatBlockKind.SIT, presetId = 2L, bellSoundId = BellSound.TIBETAN_BOWL.id),
            RetreatBlock("Mindful Walk", 15 * 60, RetreatBlockKind.BREAK, ambientSoundId = AmbientSound.SILENCE.id),
            RetreatBlock("Closing Sit", 20 * 60, RetreatBlockKind.SIT),
        )
        val encoded = RetreatBlockCodec.encode(blocks)
        val decoded = RetreatBlockCodec.decode(encoded)
        assertEquals(3, decoded.size)
        assertEquals(RetreatBlockKind.SIT, decoded[0].kind)
        assertEquals(2L, decoded[0].presetId)
        assertEquals(BellSound.TIBETAN_BOWL, decoded[0].bellSoundOverride)
        assertEquals(RetreatBlockKind.BREAK, decoded[1].kind)
        assertEquals(AmbientSound.SILENCE, decoded[1].ambientSoundOverride)

        var mask = 0L
        assertEquals(0, RetreatBlockCodec.completedCount(mask, 3))
        assertEquals(0, RetreatBlockCodec.nextIncompleteIndex(mask, 3))
        mask = RetreatBlockCodec.markBlockCompleted(mask, 0)
        assertTrue(RetreatBlockCodec.isBlockCompleted(mask, 0))
        assertEquals(1, RetreatBlockCodec.nextIncompleteIndex(mask, 3))
        mask = RetreatBlockCodec.markBlockCompleted(mask, 1)
        mask = RetreatBlockCodec.markBlockCompleted(mask, 2)
        assertEquals(3, RetreatBlockCodec.completedCount(mask, 3))
        assertNull(RetreatBlockCodec.nextIncompleteIndex(mask, 3))
    }

    @Test
    fun practiceInsightsAndCustomTags_computeAccurately() {
        val tz = TimeZone.getTimeZone("UTC")
        fun epochAt(year: Int, month: Int, day: Int, hour: Int): Long = Calendar.getInstance(tz).apply {
            set(year, month - 1, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val sessions = listOf(
            MeditationSession(1, epochAt(2026, 5, 10, 6), 1200, "Morning Sit", tags = "Breath,Retreat"),
            MeditationSession(2, epochAt(2026, 5, 11, 7), 1800, "Morning Sit", tags = "Breath"),
            MeditationSession(3, epochAt(2026, 4, 20, 19), 900, "Evening Unwind", tags = "Metta"),
        )
        val insights = PracticeInsightsCalculator.calculate(
            sessions = sessions,
            today = CalendarDay(2026, 5, 12),
            timeZone = tz,
        )
        assertTrue(insights.hasData)
        assertEquals(TimeOfDayPeriod.DAWN, insights.peakTimeOfDay?.period)
        assertEquals("Breath", insights.topTags.first().name)
        assertEquals(3000, insights.thisMonthSeconds)
        assertEquals(900, insights.lastMonthSeconds)
        assertEquals(1800, insights.longestSessionSeconds)

        assertEquals("Zazen", PracticeTags.sanitizeTag("  Zazen, | "))
        assertNull(PracticeTags.sanitizeTag("   "))
        val merged = PracticeTags.mergeWithCustom(listOf("Zazen", "breath", "Gratitude"))
        assertTrue("Zazen" in merged)
        assertTrue("Gratitude" in merged)
        assertEquals(1, merged.count { it.equals("Breath", ignoreCase = true) })
    }

    @Test
    fun quoteResolver_pinningAndPoolsWorkDeterministically() {
        val allBuiltIn = QuoteResolver.allBuiltInQuotes
        assertTrue(allBuiltIn.isNotEmpty())
        val firstBuiltIn = allBuiltIn.first()
        val personal = listOf(
            PersonalQuote(id = 42L, text = "Quiet mind, open heart.", source = "Vow", isFavorite = true),
        )

        // Pinned quote takes strict precedence even if traditions set is empty
        val pinnedResolved = QuoteResolver.resolveDisplayQuote(
            traditions = emptySet(),
            sourceMode = QuoteSourceMode.TRADITIONS,
            personalQuotes = personal,
            favoriteBuiltInKeys = emptySet(),
            pinnedQuoteKey = QuoteResolver.personalKey(42L),
            day = CalendarDay(2026, 5, 12),
        )
        assertNotNull(pinnedResolved)
        assertTrue(pinnedResolved!!.isPinned)
        assertEquals("Quiet mind, open heart.", pinnedResolved.quote.text)

        // Favorites-only pool rotates through personal & built-in favorites
        val favResolved = QuoteResolver.resolveDisplayQuote(
            traditions = setOf(QuoteTradition.CHRISTIAN),
            sourceMode = QuoteSourceMode.FAVORITES_ONLY,
            personalQuotes = personal,
            favoriteBuiltInKeys = setOf(firstBuiltIn.key),
            pinnedQuoteKey = null,
            day = CalendarDay(2026, 5, 12),
        )
        assertNotNull(favResolved)
        assertTrue(favResolved!!.isFavorite)
        assertFalse(favResolved.isPinned)

        // Preset helper includes breath override in hasBehaviorOverrides
        val preset = MeditationPreset(name = "Breath Focus", durationSec = 600, breathPacerEnabled = true)
        assertTrue(preset.hasBehaviorOverrides)
        assertTrue(preset.effectiveBreathPacer(appDefault = false))
    }

    @Test
    fun breathCadence_copyPreservesAllPhasesWithoutSwapping() {
        val base = BreathCadence(inhaleTenths = 45, inhaleTopUpTenths = 15, holdInTenths = 20, exhaleTenths = 60, holdOutTenths = 10)
        val afterHoldIn = base.copy(holdInTenths = 70)
        assertEquals(45, afterHoldIn.inhaleTenths)
        assertEquals(15, afterHoldIn.inhaleTopUpTenths)
        assertEquals(70, afterHoldIn.holdInTenths)
        assertEquals(60, afterHoldIn.exhaleTenths)
        assertEquals(10, afterHoldIn.holdOutTenths)

        val afterExhale = afterHoldIn.copy(exhaleTenths = 80)
        assertEquals(45, afterExhale.inhaleTenths)
        assertEquals(15, afterExhale.inhaleTopUpTenths)
        assertEquals(70, afterExhale.holdInTenths)
        assertEquals(80, afterExhale.exhaleTenths)
        assertEquals(10, afterExhale.holdOutTenths)
    }

    @Test
    fun breathCadence_resonance01HzAndCyclicSighingEvaluateAccurately() {
        val resonance = BreathPreset.RESONANCE_01_HZ.cadence
        assertEquals(100, resonance.totalCycleTenths)
        assertEquals(6.0, resonance.breathsPerMinute, 0.01)
        assertEquals("4.5s / 5.5s", resonance.compactLabel)
        assertEquals(BreathPhase.INHALE, resonance.evaluateAt(1_000L).phase)
        assertEquals(BreathPhase.EXHALE, resonance.evaluateAt(5_000L).phase)

        val cyclic = BreathPreset.CYCLIC_SIGHING.cadence
        assertTrue(cyclic.isCyclicSigh)
        assertEquals(BreathPhase.INHALE, cyclic.evaluateAt(1_500L).phase)
        assertEquals(BreathPhase.INHALE_TOP_UP, cyclic.evaluateAt(3_500L).phase)
        assertEquals(BreathPhase.EXHALE, cyclic.evaluateAt(5_000L).phase)
    }

    @Test
    fun sessionStageCodec_clearsOrphanedTransitionBellWhenStagePromotedToFirst() {
        val promotedStageOne = SessionStage(
            label = "Deep Silence",
            durationSec = 600,
            transitionBellId = BellSound.ZEN_GONG.id,
            ambientSoundId = null,
            breathPacerEnabled = null,
        )
        val stageTwo = SessionStage(
            label = "Metta",
            durationSec = 300,
            transitionBellId = BellSound.TIBETAN_BOWL.id,
        )
        // Stage 1 ignores transitionBellId in cue override indicator
        assertFalse(promotedStageOne.hasCueOverrides(isFirstStage = true))
        assertTrue(promotedStageOne.hasCueOverrides(isFirstStage = false))

        // Encoding strips index-0 transitionBellId while preserving index-1 transitionBellId
        val encoded = SessionStageCodec.encode(listOf(promotedStageOne, stageTwo))
        val decoded = SessionStageCodec.decode(encoded)
        assertEquals(2, decoded.size)
        assertNull(decoded[0].transitionBellOverride)
        assertEquals(BellSound.TIBETAN_BOWL, decoded[1].transitionBellOverride)
    }

    @Test
    fun backupManager_remapsRetreatPresetIdsAndPinnedPersonalQuoteKeys() {
        val oldBlocks = listOf(
            RetreatBlock(
                label = "Opening Sit",
                durationSec = 1200,
                kind = RetreatBlockKind.SIT,
                presetId = 99L, // stale ID from source device
            ),
            RetreatBlock(
                label = "Mindful Walk",
                durationSec = 600,
                kind = RetreatBlockKind.BREAK,
                presetId = 77L, // stale ID with no matching preset name
            ),
        )
        val plan = RetreatPlan(
            name = "Morning Mini Retreat",
            blocksJson = RetreatBlockCodec.encode(oldBlocks),
        )
        val targetPresets = listOf(
            MeditationPreset(id = 5L, name = "Deep Breath", durationSec = 1200),
            MeditationPreset(id = 8L, name = "Evening Sit", durationSec = 900),
        )
        val remapped = BackupManager.remapRetreatPlanPresetIds(
            plan = plan,
            blockPresetNames = listOf("Deep Breath", ""),
            availablePresets = targetPresets,
        )
        assertEquals(5L, remapped.blocks[0].presetId)
        assertNull(remapped.blocks[1].presetId)

        val restoredQuotes = listOf(
            PersonalQuote(id = 101L, text = "Be still and know.", source = "Journal"),
        )
        val remappedPinned = BackupManager.resolveRestoredPinnedQuoteKey(
            restored = RestoredPreferences(
                pinnedQuoteKey = "personal:3",
                pinnedPersonalQuoteText = "Be still and know.",
            ),
            availablePersonalQuotes = restoredQuotes,
        )
        assertEquals("personal:101", remappedPinned)

        val stalePinnedCleared = BackupManager.resolveRestoredPinnedQuoteKey(
            restored = RestoredPreferences(
                pinnedQuoteKey = "personal:999",
                pinnedPersonalQuoteText = null,
            ),
            availablePersonalQuotes = restoredQuotes,
        )
        assertEquals("", stalePinnedCleared)
    }

    @Test
    fun streakCalculator_computesGraceDaysAnd12WeekHeatmapAndCivilDate() {
        val today = CalendarDay(2026, 6, 15)
        val sessions = listOf(
            MeditationSession(
                startTimestamp = 1_000L, // old epoch shouldn't override persisted localDateIso
                durationSeconds = 900,
                presetName = "Morning",
                localDateIso = "2026-06-15",
            ),
            MeditationSession(
                startTimestamp = 2_000L,
                durationSeconds = 900,
                presetName = "Morning",
                localDateIso = "2026-06-14",
            ),
            MeditationSession(
                startTimestamp = 3_000L,
                durationSeconds = 900,
                presetName = "Morning",
                localDateIso = "2026-06-13",
            ),
            MeditationSession(
                startTimestamp = 4_000L,
                durationSeconds = 900,
                presetName = "Morning",
                localDateIso = "2026-06-11",
            ),
            MeditationSession(
                startTimestamp = 5_000L,
                durationSeconds = 900,
                presetName = "Morning",
                localDateIso = "2026-06-10",
            ),
            MeditationSession(
                startTimestamp = 6_000L,
                durationSeconds = 900,
                presetName = "Morning",
                localDateIso = "2026-06-09",
            ),
        )
        val stats = StreakCalculator.compute(
            sessions = sessions,
            today = today,
            dailyGoalSeconds = 600,
            weeklyGraceDays = 1,
        )
        assertEquals(6, stats.daysLast7)
        assertEquals(6, stats.daysLast30)
        assertEquals(6, stats.weeklyTargetDays)
        assertTrue(stats.weeklyRhythmIntact)
        assertEquals(12, stats.heatmapWeeks.size)
        assertTrue(stats.heatmapWeeks.all { it.size == 7 })
        assertEquals(CalendarDay(2026, 6, 15), sessions.first().resolvedCalendarDay())
    }

    @Test
    fun openEndedFinalStage_preservesEncodingAndClearsCooldownOnSanitize() {
        val stages = listOf(
            SessionStage(label = "Breath", durationSec = 300, breathPacerEnabled = true),
            SessionStage(label = "Open Stillness", durationSec = SessionStage.OPEN_ENDED_DURATION_SEC),
        )
        val preset = MeditationPreset(
            name = "Breath to Open",
            durationSec = 300,
            stagesJson = SessionStageCodec.encode(stages),
            cooldownSec = 30,
            openingText = "  Arrive gently.  ",
            closingText = "  Carry stillness forward.  ",
        ).sanitized()
        assertTrue(preset.hasStages)
        assertTrue(preset.hasOpenEndedFinalStage)
        assertEquals(300, preset.effectiveDurationSec)
        assertEquals(0, preset.cooldownSec)
        assertEquals("Arrive gently.", preset.openingText)
        assertEquals("Carry stillness forward.", preset.closingText)
    }

    @Test
    fun closingBuffer_supportsTwoAndThreeMinutesAndCenteringPrayerDefaultsToTwoMinutes() {
        val twoMin = MeditationPreset(name = "Centering", durationSec = 1200, cooldownSec = 120).sanitized()
        assertEquals(120, twoMin.cooldownSec)

        val threeMin = MeditationPreset(name = "Deep Close", durationSec = 1800, cooldownSec = 180).sanitized()
        assertEquals(180, threeMin.cooldownSec)

        val clamped = MeditationPreset(name = "Over Cap", durationSec = 1200, cooldownSec = 240).sanitized()
        assertEquals(180, clamped.cooldownSec)

        val centeringTemplate = SessionStageCodec.STARTER_TEMPLATES.firstOrNull {
            it.title == "Centering Prayer 20m"
        }
        assertNotNull(centeringTemplate)
        assertEquals(120, centeringTemplate!!.cooldownSec)
    }

    @Test
    fun quietPostSitClose_returnsDirectlyToIdleAndMarksRestoredPreferences() {
        assertTrue(RestoredPreferences(quietPostSitClose = true).hasAnyValues)

        val preset = MeditationPreset(id = 12L, name = "Centering Prayer 20m", durationSec = 1200, cooldownSec = 120)
        val beforeId = TimerStateHolder.state.value.quietCompletionEventId
        TimerStateHolder.update { it.copy(phase = TimerPhase.RUNNING, presetId = preset.id, presetName = preset.name) }

        TimerStateHolder.completeQuietly(
            preset = preset,
            summary = "20m sit logged quietly",
        )

        val snapshot = TimerStateHolder.state.value
        assertEquals(TimerPhase.IDLE, snapshot.phase)
        assertEquals(beforeId + 1L, snapshot.quietCompletionEventId)
        assertEquals("20m sit logged quietly", snapshot.quietCompletionSummary)
        assertEquals(120, snapshot.cooldownTotalSec)
    }
}

