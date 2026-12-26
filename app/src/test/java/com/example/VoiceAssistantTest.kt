package com.example

import com.example.data.local.MeditationPreset
import com.example.service.MeditationTimerService
import com.example.service.TimerPhase
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandParser
import com.example.voice.VoiceDestination
import com.example.voice.VoiceShortcutPublisher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests for Quiesce's offline voice assistant command parsing,
 * cooking-timer exclusion, stop-vs-discard semantics, and profile matching.
 */
class VoiceAssistantTest {

    @Test
    fun `parses ISO-8601 and spoken durations with safe clamping`() {
        assertEquals(20 * 60, VoiceCommandParser.parseDurationSeconds("PT20M"))
        assertEquals(90 * 60, VoiceCommandParser.parseDurationSeconds("PT1H30M"))
        assertEquals(60, VoiceCommandParser.parseDurationSeconds("PT30S"))
        assertEquals(180 * 60, VoiceCommandParser.parseDurationSeconds("PT5H"))
        assertEquals(15 * 60, VoiceCommandParser.parseDurationSeconds("15 minute meditation"))
        assertEquals(30 * 60, VoiceCommandParser.parseDurationSeconds("half an hour"))
        assertEquals(15 * 60, VoiceCommandParser.parseDurationSeconds("quarter hour"))
        assertEquals(75 * 60, VoiceCommandParser.parseDurationSeconds("1 hour 15 minutes"))
        assertEquals(90 * 60, VoiceCommandParser.parseDurationSeconds("1.5 hours"))
        assertNull(VoiceCommandParser.parseDurationSeconds("meditation"))
    }

    @Test
    fun `plain stop finishes and logs while explicit discard phrases discard silently`() {
        assertEquals(
            VoiceCommand.StopSession(logElapsed = true),
            VoiceCommandParser.parseComponents(host = VoiceCommandParser.HOST_STOP),
        )
        assertEquals(
            VoiceCommand.StopSession(logElapsed = true),
            VoiceCommandParser.parseComponents(
                host = VoiceCommandParser.HOST_STOP,
                exerciseText = "meditation",
            ),
        )

        val discardPhrases = listOf(
            "stop and discard session",
            "stop and do not log session",
            "don't log meditation",
            "stop without logging",
            "cancel session",
            "do not save this sit",
        )
        for (phrase in discardPhrases) {
            assertTrue("Expected shouldDiscardFromText for '$phrase'", VoiceCommandParser.shouldDiscardFromText(phrase))
            assertEquals(
                "Expected discard for '$phrase'",
                VoiceCommand.StopSession(logElapsed = false),
                VoiceCommandParser.parseComponents(
                    host = VoiceCommandParser.HOST_STOP,
                    exerciseText = phrase,
                ),
            )
        }

        assertEquals(
            VoiceCommand.StopSession(logElapsed = false),
            VoiceCommandParser.parseComponents(host = VoiceCommandParser.HOST_DISCARD),
        )

        // Ending bell policy matches stop-vs-discard: logs rings bell, discard stays silent.
        assertTrue(
            MeditationTimerService.shouldPlayEndingBellOnEarlyStop(
                phase = TimerPhase.RUNNING,
                wasPausedInWarmup = false,
                wasPausedInOvertime = false,
                logElapsed = true,
            ),
        )
        assertFalse(
            MeditationTimerService.shouldPlayEndingBellOnEarlyStop(
                phase = TimerPhase.RUNNING,
                wasPausedInWarmup = false,
                wasPausedInOvertime = false,
                logElapsed = false,
            ),
        )
    }

    @Test
    fun `parses start pause resume and open feature voice commands`() {
        assertEquals(
            VoiceCommand.StartSession(
                presetId = null,
                presetQuery = "meditation",
                durationSec = 15 * 60,
                openSession = false,
            ),
            VoiceCommandParser.parseComponents(
                host = VoiceCommandParser.HOST_START,
                exerciseText = "meditation",
                durationText = "PT15M",
            ),
        )

        assertEquals(
            VoiceCommand.StartSession(
                presetId = null,
                presetQuery = null,
                durationSec = 0,
                openSession = true,
            ),
            VoiceCommandParser.parseComponents(
                host = VoiceCommandParser.HOST_START,
                openFlag = true,
            ),
        )

        assertEquals(
            VoiceCommand.StartSession(
                presetId = null,
                presetQuery = "free sit",
                durationSec = 0,
                openSession = true,
            ),
            VoiceCommandParser.parseComponents(
                host = VoiceCommandParser.HOST_START,
                exerciseText = "free sit",
            ),
        )

        assertEquals(
            VoiceCommand.StartSession(
                presetId = 4L,
                presetQuery = null,
                durationSec = null,
                openSession = false,
            ),
            VoiceCommandParser.parseComponents(
                host = VoiceCommandParser.HOST_START,
                presetId = 4L,
            ),
        )

        assertEquals(
            VoiceCommand.PauseSession,
            VoiceCommandParser.parseComponents(host = VoiceCommandParser.HOST_PAUSE),
        )
        assertEquals(
            VoiceCommand.ResumeSession,
            VoiceCommandParser.parseComponents(host = VoiceCommandParser.HOST_RESUME),
        )
        assertEquals(
            VoiceCommand.OpenScreen(VoiceDestination.HISTORY),
            VoiceCommandParser.parseComponents(
                host = VoiceCommandParser.HOST_OPEN,
                featureText = "practice log",
            ),
        )
        assertEquals(
            VoiceCommand.OpenScreen(VoiceDestination.SETTINGS),
            VoiceCommandParser.parseComponents(
                host = VoiceCommandParser.HOST_OPEN,
                featureText = "bell settings",
            ),
        )
        assertEquals(
            VoiceCommand.OpenScreen(VoiceDestination.TIMER),
            VoiceCommandParser.parseComponents(
                host = VoiceCommandParser.HOST_OPEN,
                featureText = "timer",
            ),
        )
    }

    @Test
    fun `matches user profiles while preserving active preset for generic meditation queries`() {
        val presets = listOf(
            MeditationPreset(id = 1L, name = "Morning Practice", durationSec = 20 * 60),
            MeditationPreset(id = 2L, name = "Evening Wind-Down", durationSec = 15 * 60),
            MeditationPreset(id = 3L, name = "Walking Meditation", durationSec = 10 * 60),
        )

        assertEquals(1L, VoiceCommandParser.matchPreset("Morning Practice", presets)?.id)
        assertEquals(2L, VoiceCommandParser.matchPreset("evening", presets)?.id)
        assertEquals(3L, VoiceCommandParser.matchPreset("15 minute walking meditation", presets)?.id)
        assertNull(VoiceCommandParser.matchPreset("meditation", presets))
        assertNull(VoiceCommandParser.matchPreset("mindfulness", presets))
        assertNull(VoiceCommandParser.matchPreset("yoga", presets))
        assertEquals("preset_10", VoiceShortcutPublisher.shortcutIdForPreset(10L))
    }

    @Test
    fun `parses spoken English number word durations offline`() {
        assertEquals(5 * 60, VoiceCommandParser.parseDurationSeconds("five minutes"))
        assertEquals(10 * 60, VoiceCommandParser.parseDurationSeconds("ten minute meditation"))
        assertEquals(15 * 60, VoiceCommandParser.parseDurationSeconds("fifteen mins"))
        assertEquals(25 * 60, VoiceCommandParser.parseDurationSeconds("twenty-five minutes"))
        assertEquals(45 * 60, VoiceCommandParser.parseDurationSeconds("forty five minute sit"))
        assertEquals(90 * 60, VoiceCommandParser.parseDurationSeconds("one hour and a half"))
        assertEquals(90 * 60, VoiceCommandParser.parseDurationSeconds("one and a half hours"))
        assertEquals(150 * 60, VoiceCommandParser.parseDurationSeconds("two and a half hours"))
        assertEquals(75 * 60, VoiceCommandParser.parseDurationSeconds("one hour fifteen minutes"))
        assertEquals(120 * 60, VoiceCommandParser.parseDurationSeconds("two hours"))
        assertEquals(120 * 60, VoiceCommandParser.parseDurationSeconds("one hundred twenty minutes"))
    }

    @Test
    fun `routes retreat and quote sanctuary destinations and ignores spoken numbers in profile matching`() {
        assertEquals(
            VoiceCommand.OpenScreen(VoiceDestination.RETREAT),
            VoiceCommandParser.parseComponents(
                host = VoiceCommandParser.HOST_OPEN,
                featureText = "retreat planner",
            ),
        )
        assertEquals(
            VoiceCommand.OpenScreen(VoiceDestination.QUOTES),
            VoiceCommandParser.parseComponents(
                host = VoiceCommandParser.HOST_OPEN,
                featureText = "quote sanctuary",
            ),
        )
        assertEquals(VoiceDestination.QUOTES, VoiceCommandParser.parseDestination("daily wisdom"))

        assertTrue(VoiceCommandParser.isRetreatNavigationQuery("retreat"))
        assertTrue(VoiceCommandParser.isRetreatNavigationQuery("my retreat day"))
        assertTrue(VoiceCommandParser.isRetreatNavigationQuery("retreat planner"))
        assertFalse(VoiceCommandParser.isRetreatNavigationQuery("Forest Retreat"))
        assertFalse(VoiceCommandParser.isRetreatNavigationQuery("Morning Practice"))

        val presets = listOf(
            MeditationPreset(id = 1L, name = "Morning Practice", durationSec = 20 * 60),
            MeditationPreset(id = 2L, name = "Attention Focus", durationSec = 10 * 60),
        )
        assertNull(VoiceCommandParser.matchPreset("ten minute meditation", presets))
        assertEquals(1L, VoiceCommandParser.matchPreset("twenty-five minute morning practice", presets)?.id)
    }

    @Test
    fun `matches multi-word contemplative profile names without hijacking generic meditation queries`() {
        val presets = listOf(
            MeditationPreset(id = 10L, name = "Zen Sit", durationSec = 25 * 60),
            MeditationPreset(id = 11L, name = "Breath Focus", durationSec = 10 * 60),
            MeditationPreset(id = 12L, name = "Quiet Stillness", durationSec = 20 * 60),
        )

        assertEquals(10L, VoiceCommandParser.matchPreset("15 minute zen sit", presets)?.id)
        assertEquals(10L, VoiceCommandParser.matchPreset("start my zen sit for twenty minutes", presets)?.id)
        assertEquals(11L, VoiceCommandParser.matchPreset("start breath focus", presets)?.id)
        assertEquals(12L, VoiceCommandParser.matchPreset("ten minute quiet stillness", presets)?.id)
        assertNull(VoiceCommandParser.matchPreset("15 minute meditation", presets))
        assertNull(VoiceCommandParser.matchPreset("mindfulness", presets))
        assertNull(VoiceCommandParser.matchPreset("calm breathing", presets))
    }
}
