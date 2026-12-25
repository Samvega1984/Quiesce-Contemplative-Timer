package com.example

import com.example.audio.CustomBellAudioStore
import com.example.data.local.MeditationPreset
import com.example.data.model.AffectStates
import com.example.data.model.BellSound
import com.example.data.model.BreathPreset
import com.example.data.model.SessionStage
import com.example.data.model.SessionStageCodec
import com.example.reminder.MindfulnessBellScheduler
import com.example.reminder.ReminderScheduler
import com.example.service.MeditationTimerService
import com.example.voice.VoiceCommandParser
import com.example.voice.VoiceDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class Tier1And2FeaturesTest {

    @Test
    fun routineCue_formatsIfThenAnchorAndFallsBackWhenBlank() {
        assertEquals(
            "Time for quiet practice",
            ReminderScheduler.formatRoutineCue(
                routineAnchor = "   ",
                fallbackMessage = "Time for quiet practice",
                sitDurationLabel = "15 min",
            ),
        )
        assertEquals(
            "After I pour morning coffee, I will sit 15 min.",
            ReminderScheduler.formatRoutineCue(
                routineAnchor = "pour morning coffee",
                fallbackMessage = "Fallback",
                sitDurationLabel = "15 min",
            ),
        )
        assertEquals(
            "After I wake up, I will sit 10 min.",
            ReminderScheduler.formatRoutineCue(
                routineAnchor = "after I wake up.",
                fallbackMessage = "Fallback",
                sitDurationLabel = "10 min",
            ),
        )
        assertEquals(
            "When I finish lunch, I will sit in stillness.",
            ReminderScheduler.formatRoutineCue(
                routineAnchor = "When I finish lunch,",
                fallbackMessage = "Fallback",
                sitDurationLabel = "in stillness",
            ),
        )
    }

    @Test
    fun randomMindfulnessBell_generatesWellSpacedDeterministicSlotsInsideWindow() {
        val utc = TimeZone.getTimeZone("UTC")
        for (count in 1..6) {
            val slotsA = MindfulnessBellScheduler.generateRandomDaySlotsMillis(
                year = 2026,
                dayOfYear = 180,
                countPerDay = count,
                startHour = 9,
                endHour = 18,
                timeZone = utc,
            )
            val slotsB = MindfulnessBellScheduler.generateRandomDaySlotsMillis(
                year = 2026,
                dayOfYear = 180,
                countPerDay = count,
                startHour = 9,
                endHour = 18,
                timeZone = utc,
            )
            assertEquals("Deterministic for same civil day", slotsA, slotsB)
            assertEquals("Expected exact slot count for 9h window", count, slotsA.size)

            val windowStart = Calendar.getInstance(utc).apply {
                set(Calendar.YEAR, 2026)
                set(Calendar.DAY_OF_YEAR, 180)
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val windowEnd = Calendar.getInstance(utc).apply {
                set(Calendar.YEAR, 2026)
                set(Calendar.DAY_OF_YEAR, 180)
                set(Calendar.HOUR_OF_DAY, 18)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            slotsA.forEach { ts ->
                assertTrue("Slot must be >= window start", ts >= windowStart)
                assertTrue("Slot must be <= window end", ts <= windowEnd)
            }
            for (i in 1 until slotsA.size) {
                val gapMin = (slotsA[i] - slotsA[i - 1]) / 60_000L
                assertTrue("Random slots must be strictly sorted and spaced >= 25m (got ${gapMin}m)", gapMin >= 25L)
            }
        }

        // After window ends at 18:30, next random trigger rolls over to tomorrow inside [9:00, 18:00]
        val afterWindow = Calendar.getInstance(utc).apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.DAY_OF_YEAR, 180)
            set(Calendar.HOUR_OF_DAY, 18)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val nextTrigger = MindfulnessBellScheduler.computeNextRandomBellTriggerMillis(
            nowMillis = afterWindow,
            countPerDay = 3,
            startHour = 9,
            endHour = 18,
            timeZone = utc,
        )
        val nextCal = Calendar.getInstance(utc).apply { timeInMillis = nextTrigger }
        assertEquals(181, nextCal.get(Calendar.DAY_OF_YEAR))
        assertTrue(nextCal.get(Calendar.HOUR_OF_DAY) in 9..18)
    }

    @Test
    fun affectStates_sanitizeEnforcesCanonicalNeutralLabels() {
        assertEquals(5, AffectStates.ALL.size)
        assertEquals("Settled", AffectStates.sanitize("settled"))
        assertEquals("Restless", AffectStates.sanitize("  RESTLESS  "))
        assertEquals("Clear", AffectStates.sanitize("Clear"))
        assertEquals("Heavy", AffectStates.sanitize("heavy"))
        assertEquals("Grateful", AffectStates.sanitize("Grateful"))
        assertEquals("", AffectStates.sanitize("bad"))
        assertEquals("", AffectStates.sanitize("5/5"))
        assertEquals("", AffectStates.sanitize("   "))
    }

    @Test
    fun customBellWavParser_resamplesNormalizesAndAppliesStartleFreeEnvelope() {
        // Synthesize a 1.0s mono 16-bit PCM WAV at 22,050 Hz (440 Hz sine wave)
        val sampleRate = 22_050
        val frames = sampleRate
        val rawPcm = ShortArray(frames) { i ->
            (sin(2.0 * PI * 440.0 * i / sampleRate) * 16_000.0).toInt().toShort()
        }
        val wavBytes = buildMono16BitWav(sampleRate = sampleRate, samples = rawPcm)

        val decoded = CustomBellAudioStore.parseWavToStereo44100(wavBytes)
        assertNotNull("Valid 16-bit WAV must decode cleanly", decoded)
        val stereo = decoded!!
        val outFrames = stereo.size / 2
        assertTrue(
            "Resampled 1.0s audio should be ~44,100 frames (got $outFrames)",
            abs(outFrames - CustomBellAudioStore.SAMPLE_RATE) <= 10,
        )

        var maxPeak = 0
        for (sample in stereo) {
            val a = abs(sample.toInt())
            if (a > maxPeak) maxPeak = a
        }
        val expectedPeak = (0.50 * Short.MAX_VALUE).toInt()
        assertTrue(
            "Peak should be normalized near $expectedPeak (got $maxPeak)",
            abs(maxPeak - expectedPeak) < 500,
        )

        // Apply startle-free gentle onset (~42 ms half-cosine ramp)
        val enveloped = CustomBellAudioStore.applyEnvelopeToInterleavedStereo(
            pcm = stereo,
            gentleOnset = true,
        )
        assertEquals(0, enveloped[0].toInt())
        assertEquals(0, enveloped[1].toInt())
        assertEquals(0, enveloped[enveloped.size - 2].toInt())
        assertEquals(0, enveloped[enveloped.size - 1].toInt())

        // Early samples (first ~5 ms) must stay heavily attenuated compared to steady-state peak
        val earlyFrames = (0.005 * CustomBellAudioStore.SAMPLE_RATE).toInt()
        var earlyPeak = 0
        for (f in 0 until earlyFrames) {
            val a = abs(enveloped[f * 2].toInt())
            if (a > earlyPeak) earlyPeak = a
        }
        assertTrue(
            "Gentle 42ms onset must suppress first 5ms transient (earlyPeak=$earlyPeak, peak=$maxPeak)",
            earlyPeak < maxPeak / 8,
        )

        // Built-in bell list excludes CUSTOM
        assertFalse(BellSound.CUSTOM in BellSound.builtInSounds)
        assertTrue(BellSound.TIBETAN_BOWL in BellSound.builtInSounds)
    }

    @Test
    fun breathCycleTarget_resolvesDurationFromCadenceAndRespectsStagePrecedence() {
        val resonancePreset = MeditationPreset(
            name = "Coherent 20",
            durationSec = 1200,
            breathCycleCount = 20,
        ).sanitized()
        assertTrue(resonancePreset.hasBreathCycleTarget)
        assertFalse(resonancePreset.isFreeSit)
        assertEquals(
            200, // 20 cycles * 10.0s (4.5s + 5.5s)
            resonancePreset.resolvedDurationSec(BreathPreset.RESONANCE_01_HZ.cadence),
        )

        val boxPreset = MeditationPreset(
            name = "Box 10",
            durationSec = 0, // even if timed duration is 0, breath cycle target is not a free sit
            breathCycleCount = 10,
        ).sanitized()
        assertTrue(boxPreset.hasBreathCycleTarget)
        assertFalse(boxPreset.isFreeSit)
        assertEquals(
            160, // 10 cycles * 16.0s (4-4-4-4)
            boxPreset.resolvedDurationSec(BreathPreset.BOX_4_4_4_4.cadence),
        )

        // Multi-stage presets take precedence over breathCycleCount
        val stagedPreset = MeditationPreset(
            name = "Staged",
            durationSec = 900,
            breathCycleCount = 30,
            stagesJson = SessionStageCodec.encode(
                listOf(
                    SessionStage(label = "Breath", durationSec = 180, breathPacerEnabled = true),
                    SessionStage(label = "Silence", durationSec = 420),
                ),
            ),
        ).sanitized()
        assertFalse(stagedPreset.hasBreathCycleTarget)
        assertEquals(600, stagedPreset.resolvedDurationSec(BreathPreset.RESONANCE_01_HZ.cadence))
        // Breath-cycle targets always require the breath pacer even when app default is off
        assertTrue(resonancePreset.effectiveBreathPacer(appDefault = false))
        assertTrue(boxPreset.copy(breathPacerEnabled = false).effectiveBreathPacer(appDefault = false))
    }

    @Test
    fun customBellRingOutDelay_honorsImportedAudioDurationOverride() {
        val defaultDelay = MeditationTimerService.computeEndBellRingOutDelayMs(
            endSound = BellSound.CUSTOM,
            strikes = 1,
            strikeIntervalSec = 0,
        )
        val longBowlDelay = MeditationTimerService.computeEndBellRingOutDelayMs(
            endSound = BellSound.CUSTOM,
            strikes = 1,
            strikeIntervalSec = 0,
            bellDurationSecOverride = 12.5,
        )
        assertTrue(
            "12.5s custom bell must preserve full ring-out tail (got ${longBowlDelay}ms vs default ${defaultDelay}ms)",
            longBowlDelay >= 13_700L && longBowlDelay > defaultDelay + 5_000L,
        )
    }

    @Test
    fun voiceDestination_mapsGroundingPhrasesHandsFree() {
        assertEquals(VoiceDestination.GROUNDING, VoiceCommandParser.parseDestination("grounding"))
        assertEquals(VoiceDestination.GROUNDING, VoiceCommandParser.parseDestination("Switch to Grounding"))
        assertEquals(VoiceDestination.GROUNDING, VoiceCommandParser.parseDestination("help me calm down"))
        assertEquals(VoiceDestination.GROUNDING, VoiceCommandParser.parseDestination("I feel overwhelmed"))
    }

    private fun buildMono16BitWav(sampleRate: Int, samples: ShortArray): ByteArray {
        val dataSize = samples.size * 2
        val byteRate = sampleRate * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // mono
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2) // block align
            putShort(16) // bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        val pcmBytes = ByteArray(dataSize)
        ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples)

        return ByteArrayOutputStream(44 + dataSize).apply {
            write(header)
            write(pcmBytes)
        }.toByteArray()
    }
}
