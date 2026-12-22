package com.example

import android.media.AudioDeviceInfo
import android.media.AudioManager
import com.example.audio.AcousticAudioEngine
import com.example.audio.AmbientSoundSynthesizer
import com.example.audio.AudioRoutingHelper
import com.example.audio.BellSynthesizer
import com.example.data.MeditationRepository
import com.example.data.applyPresetOrder
import com.example.data.backup.RestoredPreferences
import com.example.data.local.MeditationPreset
import com.example.data.local.MeditationSession
import com.example.data.local.StillnessDatabase
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.IntervalMode
import com.example.data.model.PracticeTags
import com.example.data.model.SessionStage
import com.example.data.model.SessionStageCodec
import com.example.data.model.WatchBridgeMode
import com.example.data.preferences.UserPreferences
import com.example.data.quotes.ContemplativeQuotes
import com.example.data.quotes.PaliQuotes
import com.example.data.quotes.QuoteTradition
import android.app.NotificationManager
import com.example.data.backup.BackupManager
import com.example.data.stats.CalendarDay
import com.example.data.stats.StreakCalculator
import com.example.reminder.MindfulnessBellReceiver
import com.example.reminder.MindfulnessBellScheduler
import com.example.reminder.ReminderScheduler
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.example.service.DndManager
import com.example.service.MeditationTimerService
import com.example.service.WatchCueEvent
import com.example.service.WatchNotificationDiagnostics
import com.example.service.WatchNotificationHelper
import com.example.service.TimerPhase
import com.example.service.TimerStateHolder
import com.example.ui.components.DAILY_GOAL_PRESET_SECONDS
import com.example.ui.components.findDragSwapTargetIndex
import com.example.ui.components.parseCustomDailyGoalSeconds
import com.example.ui.screens.updateFaceDownState
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Local unit tests executing directly on the development JVM.
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun multiTraditionSelection_blendsInterleavedAndPersistsCleanly() {
    val selected = setOf(
      QuoteTradition.EARLY_BUDDHIST,
      QuoteTradition.ZEN_MAHAYANA,
      QuoteTradition.SECULAR,
    )
    val blended = ContemplativeQuotes.quotesFor(selected)
    val expectedSize = PaliQuotes.all.size +
      ContemplativeQuotes.zenAndMahayana.size +
      ContemplativeQuotes.secular.size
    assertEquals(expectedSize, blended.size)

    // Interleaves proportionally across the 3 chosen traditions in alphabetical order (Secular, Theravada, Zen)
    assertEquals(ContemplativeQuotes.secular.first(), blended[0])
    assertEquals(PaliQuotes.all.first(), blended[1])
    assertEquals(ContemplativeQuotes.zenAndMahayana.first(), blended[2])

    // Round-trip CSV encoding/decoding & empty set -> No Quotes
    val encoded = QuoteTradition.encodeSelection(selected)
    assertEquals(selected, QuoteTradition.decodeSelection(encoded))
    assertEquals("", QuoteTradition.encodeSelection(emptySet()))
    assertEquals(emptySet<QuoteTradition>(), QuoteTradition.decodeSelection(""))

    // Selection titles, daily quote, and tradition-agnostic default preferences (All Traditions)
    assertEquals("Secular · Theravada · Zen", ContemplativeQuotes.selectionTitle(selected))
    assertEquals("No Quotes", ContemplativeQuotes.selectionTitle(emptySet()))
    assertEquals(
      "All Traditions",
      ContemplativeQuotes.selectionTitle(QuoteTradition.selectableTraditions.toSet()),
    )
    assertNull(ContemplativeQuotes.quoteForDay(emptySet(), CalendarDay(2026, 12, 5)))
    assertNotNull(ContemplativeQuotes.quoteForDay(selected, CalendarDay(2026, 12, 5)))
    assertEquals(emptySet<QuoteTradition>(), UserPreferences().quoteTraditions)
    assertFalse(UserPreferences().showDailyQuote)
  }

  @Test
  fun allElevenTraditions_areAlphabeticalHaveValidUniqueQuotesAndInterleaveEvenly() {
    assertEquals(11, QuoteTradition.selectableTraditions.size)
    assertTrue(QuoteTradition.TIBETAN_VAJRAYANA in QuoteTradition.selectableTraditions)
    assertTrue(QuoteTradition.SIKH in QuoteTradition.selectableTraditions)
    assertTrue(QuoteTradition.JAIN in QuoteTradition.selectableTraditions)

    // Strictly alphabetical by chip label so no tradition is privileged
    val shortNames = QuoteTradition.selectableTraditions.map { it.shortName }
    assertEquals(shortNames.sorted(), shortNames)

    val seenTexts = mutableSetOf<String>()
    val quoteToTradition = mutableMapOf<String, QuoteTradition>()
    var expectedTotal = 0
    QuoteTradition.selectableTraditions.forEach { tradition ->
      val quotes = ContemplativeQuotes.quotesFor(tradition)
      assertTrue("Expected at least 18 quotes for $tradition", quotes.size >= 18)
      assertNotNull("Expected sample quote for $tradition", ContemplativeQuotes.sampleQuote(tradition))
      assertNotNull("Expected daily quote for $tradition", ContemplativeQuotes.quoteForDay(tradition, CalendarDay(2026, 12, 10)))
      assertEquals(tradition, QuoteTradition.fromId(tradition.id))
      quotes.forEach { quote ->
        assertTrue("Blank quote text in $tradition", quote.text.isNotBlank())
        assertTrue("Blank quote source in $tradition", quote.source.isNotBlank())
        assertTrue("Duplicate quote text found: ${quote.text}", seenTexts.add(quote.text.lowercase()))
        quoteToTradition[quote.text] = tradition
      }
      expectedTotal += quotes.size
    }

    assertEquals(expectedTotal, ContemplativeQuotes.allCombined.size)
    // Proportional interleaving prevents any tradition from repeating back-to-back in All Traditions
    val all = ContemplativeQuotes.allCombined
    for (i in 1 until all.size) {
      assertNotEquals(
        "Consecutive duplicate tradition at index $i",
        quoteToTradition[all[i - 1].text],
        quoteToTradition[all[i].text],
      )
    }

    val newThree = setOf(
      QuoteTradition.TIBETAN_VAJRAYANA,
      QuoteTradition.SIKH,
      QuoteTradition.JAIN,
    )
    assertEquals(newThree, QuoteTradition.decodeSelection(QuoteTradition.encodeSelection(newThree)))
    assertEquals("Jain · Sikh · Tibetan", ContemplativeQuotes.selectionTitle(newThree))
  }

  @Test
  fun syncedQuoteOffset_matchesBetweenAppAndWidgetAndResetsNextDay() {
    val today = CalendarDay(2026, 12, 6)
    val tomorrow = CalendarDay(2026, 12, 7)
    val traditions = setOf(QuoteTradition.EARLY_BUDDHIST, QuoteTradition.SECULAR)
    val quotes = ContemplativeQuotes.quotesFor(traditions)

    val prefsToday = UserPreferences(
      quoteTraditions = traditions,
      quoteOffset = 4,
      quoteOffsetDayKey = today.toDayKey(),
    )
    assertEquals(4, prefsToday.effectiveQuoteOffset(today))
    assertEquals(0, prefsToday.effectiveQuoteOffset(tomorrow))

    val appIndex = ContemplativeQuotes.indexForDay(
      traditions = traditions,
      day = today,
      offset = prefsToday.effectiveQuoteOffset(today),
    )
    val widgetQuote = ContemplativeQuotes.quoteForDay(
      traditions = traditions,
      day = today,
      offset = prefsToday.effectiveQuoteOffset(today),
    )
    assertEquals(quotes[appIndex], widgetQuote)

    // Next day resets offset cleanly for both app and widget
    val nextDayAppIndex = ContemplativeQuotes.indexForDay(
      traditions = traditions,
      day = tomorrow,
      offset = prefsToday.effectiveQuoteOffset(tomorrow),
    )
    val nextDayWidgetQuote = ContemplativeQuotes.quoteForDay(
      traditions = traditions,
      day = tomorrow,
      offset = prefsToday.effectiveQuoteOffset(tomorrow),
    )
    assertEquals(quotes[nextDayAppIndex], nextDayWidgetQuote)
  }

  @Test
  fun restoredPreferences_detectsEmptyAndPopulatedPayloads() {
    assertFalse(RestoredPreferences().hasAnyValues)
    assertTrue(RestoredPreferences(dailyGoalMinutes = 25).hasAnyValues)
    assertTrue(RestoredPreferences(quoteTraditionsCsv = "").hasAnyValues)
    assertTrue(RestoredPreferences(highVisibilityMode = true).hasAnyValues)
    assertTrue(RestoredPreferences(hideStreak = true).hasAnyValues)
    assertTrue(RestoredPreferences(breathPacerEnabled = true).hasAnyValues)
    assertTrue(RestoredPreferences(reminderSkipIfGoalMet = false).hasAnyValues)
  }

  @Test
  fun bellPulseAndStrikeSpacing_workForMultiStrikeBowingAndDefaults() {
    val startPulse = TimerStateHolder.state.value.bellPulseCount
    TimerStateHolder.recordBellPulse()
    TimerStateHolder.recordBellPulse()
    TimerStateHolder.recordBellPulse()
    assertEquals(startPulse + 3, TimerStateHolder.state.value.bellPulseCount)

    // Custom bowing interval overrides default bell spacing
    assertEquals(12_000L, AcousticAudioEngine.computeStrikeSpacingMs(BellSound.TIBETAN_BOWL, 12))
    // Upper clamp at MAX_STRIKE_INTERVAL_SEC (30s)
    assertEquals(30_000L, AcousticAudioEngine.computeStrikeSpacingMs(BellSound.ZEN_GONG, 99))
    // Default natural spacing when strikeIntervalSec == 0
    assertEquals(2_600L, AcousticAudioEngine.computeStrikeSpacingMs(BellSound.TIBETAN_BOWL, 0))
  }

  @Test
  fun presetBehaviorOverrides_inheritDefaultsOrOverridePerSession() {
    val defaultPreset = MeditationPreset(name = "Morning", durationSec = 20 * 60)
    assertFalse(defaultPreset.effectiveAutoDnd(appDefault = false))
    assertTrue(defaultPreset.effectiveAutoDnd(appDefault = true))

    val morningDndOn = defaultPreset.copy(autoDnd = true, overtimeEnabled = false)
    assertTrue(morningDndOn.effectiveAutoDnd(appDefault = false))
    assertFalse(morningDndOn.effectiveOvertime(appDefault = true))
  }

  @Test
  fun multiStageCodecAndProgress_roundTripsAndResolvesBoundaries() {
    val stages = listOf(
      SessionStage("Metta", 5 * 60),
      SessionStage("Breath Awareness", 15 * 60),
      SessionStage("Open Awareness", 5 * 60),
    )
    val encoded = SessionStageCodec.encode(stages)
    assertEquals(stages, SessionStageCodec.decode(encoded))
    assertEquals(listOf(300, 1200), SessionStageCodec.transitionBoundariesSec(stages))

    val preset = MeditationPreset(name = "Three-Part", durationSec = 60, stagesJson = encoded)
    assertTrue(preset.hasStages)
    assertFalse(preset.isFreeSit)
    assertEquals(25 * 60, preset.effectiveDurationSec)

    // Stage progress resolution at key elapsed times
    assertEquals(0 to 300_000L, TimerStateHolder.resolveStageProgress(stages, 0L))
    assertEquals(0 to 60_000L, TimerStateHolder.resolveStageProgress(stages, 240_000L))
    assertEquals(1 to 900_000L, TimerStateHolder.resolveStageProgress(stages, 300_000L))
    assertEquals(2 to 120_000L, TimerStateHolder.resolveStageProgress(stages, 1_380_000L))
  }

  @Test
  fun randomMindfulnessBells_stayWithinSafeBoundsAndMinimumSpacing() {
    val marks = TimerStateHolder.computeRandomMilestones(
      durationSec = 20 * 60,
      averageSpacingSec = 5 * 60,
      random = Random(42L),
    )
    assertTrue(marks.isNotEmpty())
    assertTrue(marks.first() >= 30)
    assertTrue(marks.last() <= 20 * 60 - 30)
    for (i in 1 until marks.size) {
      assertTrue(marks[i] - marks[i - 1] >= 30)
    }

    // Merging with multi-stage boundaries avoids colliding within 10s
    val stages = listOf(SessionStage("A", 300), SessionStage("B", 900))
    val merged = TimerStateHolder.computeIntervalMilestones(
      durationSec = 1200,
      mode = IntervalMode.FIXED,
      intervalSec = 300,
      stages = stages,
    )
    assertTrue(300 in merged)
    assertEquals(merged.distinct(), merged)
  }

  @Test
  fun practiceTags_encodeDecodeAndDeduplicate() {
    val encoded = PracticeTags.encode(listOf("Breath", "Metta", "Breath", "  "))
    assertEquals("Breath,Metta", encoded)
    assertEquals(listOf("Breath", "Metta"), PracticeTags.decode(encoded))
    assertEquals(emptyList<String>(), PracticeTags.decode(""))
  }

  @Test
  fun streakCalculator_computesConsistencyAndMilestones() {
    val today = CalendarDay(2026, 12, 10)
    val sessions = (0 until 10).map { offset ->
      val day = today.minusDays(offset)
      MeditationSession(
        id = (offset + 1).toLong(),
        startTimestamp = day.toCalendar().timeInMillis + 8 * 3600_000L,
        durationSeconds = 60 * 60, // 1h each -> 10 hours total, 10 sessions
        presetName = "Morning Practice",
      )
    }
    val stats = StreakCalculator.compute(sessions, today = today)
    assertEquals(7, stats.daysLast7)
    assertEquals(10, stats.daysThisMonth)
    assertEquals(10, stats.daysElapsedThisMonth)
    assertTrue("10 sessions" in stats.unlockedMilestones)
    assertTrue("10 hours" in stats.unlockedMilestones)
  }

  @Test
  fun dailyReminderGoalCompletion_handlesAnySessionAndMinuteGoals() {
    // "Any session" goal (<= 1 minute) is satisfied by any recorded practice
    assertFalse(MeditationRepository.isDailyGoalMetForDuration(todayDurationSeconds = 0, dailyGoalMinutes = 1))
    assertTrue(MeditationRepository.isDailyGoalMetForDuration(todayDurationSeconds = 30, dailyGoalMinutes = 1))

    // Minute-based goal requires cumulative today duration >= dailyGoalMinutes * 60
    assertFalse(MeditationRepository.isDailyGoalMetForDuration(todayDurationSeconds = 0, dailyGoalMinutes = 20))
    assertFalse(MeditationRepository.isDailyGoalMetForDuration(todayDurationSeconds = 19 * 60 + 59, dailyGoalMinutes = 20))
    assertTrue(MeditationRepository.isDailyGoalMetForDuration(todayDurationSeconds = 20 * 60, dailyGoalMinutes = 20))
    assertTrue(MeditationRepository.isDailyGoalMetForDuration(todayDurationSeconds = 35 * 60, dailyGoalMinutes = 20))
  }

  @Test
  fun stereoAmbientSoundscapes_synthesizeCleanDecorrelatedStereoLoops() {
    val expectedSamples = 16 * AmbientSoundSynthesizer.SAMPLE_RATE * 2
    val metricsBySound = mutableMapOf<AmbientSound, AcousticMetrics>()

    listOf(
      AmbientSound.RAIN,
      AmbientSound.STREAM,
      AmbientSound.BROWN_NOISE,
      AmbientSound.PINK_NOISE,
    ).forEach { sound ->
      val pcm = AmbientSoundSynthesizer.synthesizeStereoLoop(sound)
      assertEquals("Unexpected buffer length for $sound", expectedSamples, pcm.size)
      metricsBySound[sound] = analyzeStereoPcm(pcm)
    }

    metricsBySound.forEach { (sound, m) ->
      // Clean audio invariants (healthy ~6000-7200 RMS headroom so users don't have to crank device volume)
      assertTrue("RMS out of calibrated range for $sound: $m | all=$metricsBySound", m.rms in 4800.0..8200.0)
      assertTrue("Peak clipped for $sound: $m", m.peak <= 32767)
      assertTrue("DC offset too high for $sound: $m", m.dcOffset < 120.0)
      assertTrue("Stereo channels identical for $sound: $m", m.meanAbsDiff > 250.0)
      // Stereo correlation should be comfortably decorrelated (< 0.85) and not out-of-phase (> -0.2)
      assertTrue("Stereo correlation out of natural range for $sound: $m", m.stereoCorr in -0.20..0.85)
    }

    // Loudness matching across all 4 soundscapes (switching sounds should not jolt the meditator)
    val rmsValues = metricsBySound.values.map { it.rms }
    val rmsRatio = rmsValues.max() / rmsValues.min()
    assertTrue(
      "Soundscape RMS levels are imbalanced (ratio=$rmsRatio): $metricsBySound",
      rmsRatio < 1.55,
    )

    // Spectral verification: each sound must match its label's physical acoustic signature
    val brown = metricsBySound.getValue(AmbientSound.BROWN_NOISE)
    val pink = metricsBySound.getValue(AmbientSound.PINK_NOISE)
    val rain = metricsBySound.getValue(AmbientSound.RAIN)
    val stream = metricsBySound.getValue(AmbientSound.STREAM)

    // 1. Brown Noise: overwhelmingly deep low-frequency warmth, darkest of all 4
    assertTrue("Brown noise must be strongly low-band dominant: $brown", brown.lowShare > 0.65)
    assertTrue("Brown noise must have very gentle highs: $brown", brown.highShare < 0.08)
    assertTrue("Brown noise should be darker than Pink noise: brown=$brown pink=$pink", brown.lowShare > pink.lowShare)

    // 2. Pink Noise: balanced 1/f-inspired tilt — warmer than Rain, brighter than Brown
    assertTrue("Pink noise should be brighter than Brown noise: pink=$pink brown=$brown", pink.midShare + pink.highShare > brown.midShare + brown.highShare)
    assertTrue("Pink noise should have gentle rolled-off highs (non-fatiguing): $pink", pink.highShare < 0.30)

    // 3. Rain: airy canopy high-frequency sheen + leaf/earth micro-droplet transients
    assertTrue("Rain should have markedly more upper-band presence than Brown noise: rain=$rain brown=$brown", rain.highShare > brown.highShare * 3.0)
    assertTrue("Rain should have richer high-band canopy than Pink noise: rain=$rain pink=$pink", rain.highShare > pink.highShare)
    assertTrue("Rain should have natural micro-transient crest factor: $rain", rain.crestFactor in 3.2..9.0)

    // 4. Stream: liquid mid-band resonant body (stone eddies & micro-bubbles) + spatial width
    assertTrue("Stream should carry stronger liquid mid-band energy than Brown noise: stream=$stream brown=$brown", stream.midShare > brown.midShare * 1.4)
    assertTrue("Stream should be warmer/less hissy in highs than Rain: stream=$stream rain=$rain", stream.highShare < rain.highShare)
    assertTrue("Stream should have lively stereo separation: $stream", stream.stereoCorr < 0.65)
  }

  @Test
  fun ambientStreams_generateInfiniteNonRepeatingAudioAndSmoothVolumeCurve() {
    val frames = AmbientSoundSynthesizer.SAMPLE_RATE * 2 // 2 seconds per block
    val block1 = ShortArray(frames * 2)
    val block2 = ShortArray(frames * 2)

    listOf(
      AmbientSound.RAIN,
      AmbientSound.STREAM,
      AmbientSound.BROWN_NOISE,
      AmbientSound.PINK_NOISE,
    ).forEach { sound ->
      val stream = AmbientSoundSynthesizer.createStream(sound, seed = 12345L)
      val g1 = stream.renderInterleaved(block1, frames, currentGain = 0f, targetGain = 1f, smoothingCoeff = 0.001f)
      val g2 = stream.renderInterleaved(block2, frames, currentGain = g1, targetGain = 1f, smoothingCoeff = 0.001f)
      assertTrue("Gain should converge smoothly toward 1.0 for $sound", g1 > 0.9f && g2 > 0.99f)
      assertFalse("Infinite stream repeated identically for $sound", block1.contentEquals(block2))
    }

    // Silence stream outputs exact zeros
    val silence = AmbientSoundSynthesizer.createStream(AmbientSound.SILENCE, seed = 1L)
    val silentBuf = ShortArray(2048) { 99 }
    silence.renderInterleaved(silentBuf, 1024, currentGain = 1f, targetGain = 1f, smoothingCoeff = 1f)
    assertTrue("Silence stream must output pure zeros", silentBuf.all { it == 0.toShort() })

    // Symmetric perceptual volume curve keeps bells & ambients aligned at matching slider positions
    assertEquals(0f, AcousticAudioEngine.computePerceptualAmbientGain(0f), 1e-6f)
    assertEquals(1f, AcousticAudioEngine.computePerceptualAmbientGain(1f), 1e-6f)
    assertEquals(
      AcousticAudioEngine.computePerceptualAmbientGain(0.65f),
      AcousticAudioEngine.computePerceptualBellGain(0.65f),
      1e-6f,
    )
    val quietGain = AcousticAudioEngine.computePerceptualAmbientGain(0.25f)
    assertTrue("25% slider should map gentler than linear 0.25 for quiet control: $quietGain", quietGain in 0.10f..0.16f)
  }

  @Test
  fun bellsAndAmbients_arePsychoacousticallyBalancedInLoudness() {
    val ambientRmsMap = listOf(
      AmbientSound.RAIN,
      AmbientSound.STREAM,
      AmbientSound.BROWN_NOISE,
      AmbientSound.PINK_NOISE,
    ).associateWith { sound ->
      analyzeStereoPcm(AmbientSoundSynthesizer.synthesizeStereoLoop(sound)).rms
    }
    val meanAmbientRms = ambientRmsMap.values.average()

    val bellStrikeRms = mutableMapOf<BellSound, Double>()
    listOf(
      BellSound.TIBETAN_BOWL,
      BellSound.ZEN_GONG,
      BellSound.CHIME,
      BellSound.TINGSHA,
      BellSound.WOODBLOCK,
    ).forEach { bell ->
      val pcm = BellSynthesizer.synthesizeStereo(bell)
      assertTrue("Empty PCM for $bell", pcm.isNotEmpty())
      // Measure active strike window (1.0s for resonant bells, 0.12s for woodblock)
      val windowSec = if (bell == BellSound.WOODBLOCK) 0.12 else 1.0
      val windowSamples = (windowSec * BellSynthesizer.SAMPLE_RATE * 2).toInt().coerceAtMost(pcm.size)
      var sumSq = 0.0
      var peak = 0
      for (i in 0 until windowSamples) {
        val v = pcm[i].toDouble()
        sumSq += v * v
        peak = maxOf(peak, abs(pcm[i].toInt()))
      }
      val strikeRms = sqrt(sumSq / windowSamples)
      bellStrikeRms[bell] = strikeRms

      // Every bell must stay well below harsh clipping and in line with ambient loudness
      assertTrue("Bell $bell peak too loud ($peak): strikeRms=$strikeRms ambientMean=$meanAmbientRms", peak <= 18500)
      assertTrue(
        "Bell $bell overpowers ambient sound (strikeRms=$strikeRms vs ambientMean=$meanAmbientRms) allBells=$bellStrikeRms ambients=$ambientRmsMap",
        strikeRms <= meanAmbientRms * 1.35,
      )
      assertTrue(
        "Bell $bell too quiet to hear over ambient (strikeRms=$strikeRms vs ambientMean=$meanAmbientRms) allBells=$bellStrikeRms ambients=$ambientRmsMap",
        strikeRms >= meanAmbientRms * 0.42,
      )
    }

    // High-ear-sensitivity metallic bells (Tingsha & Chime) must sit gentler in unweighted RMS than deep Zen Gong
    assertTrue(
      "Tingsha should have lower unweighted RMS than Zen Gong for equal perceived warmth: $bellStrikeRms",
      bellStrikeRms.getValue(BellSound.TINGSHA) < bellStrikeRms.getValue(BellSound.ZEN_GONG),
    )
    assertTrue(
      "Chime should have lower unweighted RMS than Zen Gong for equal perceived warmth: $bellStrikeRms",
      bellStrikeRms.getValue(BellSound.CHIME) < bellStrikeRms.getValue(BellSound.ZEN_GONG),
    )
  }

  private data class AcousticMetrics(
    val rms: Double,
    val peak: Int,
    val crestFactor: Double,
    val dcOffset: Double,
    val meanAbsDiff: Double,
    val stereoCorr: Double,
    val lowShare: Double,
    val midShare: Double,
    val highShare: Double,
  )

  private fun analyzeStereoPcm(pcm: ShortArray): AcousticMetrics {
    val sr = AmbientSoundSynthesizer.SAMPLE_RATE.toDouble()
    val alphaLow = 1.0 - kotlin.math.exp(-2.0 * kotlin.math.PI * 300.0 / sr)
    val alphaMid = 1.0 - kotlin.math.exp(-2.0 * kotlin.math.PI * 2200.0 / sr)

    val frames = pcm.size / 2
    var sumL = 0.0
    var sumR = 0.0
    var sumSqL = 0.0
    var sumSqR = 0.0
    var sumLR = 0.0
    var diffSum = 0.0
    var peak = 0

    var lpLow = 0.0
    var lpMid = 0.0
    var lowEnergy = 0.0
    var midEnergy = 0.0
    var highEnergy = 0.0

    var i = 0
    while (i < pcm.size) {
      val l = pcm[i].toDouble()
      val r = pcm[i + 1].toDouble()
      sumL += l
      sumR += r
      sumSqL += l * l
      sumSqR += r * r
      sumLR += l * r
      diffSum += abs(l - r)
      peak = maxOf(peak, abs(l.toInt()), abs(r.toInt()))

      val mono = 0.5 * (l + r)
      lpLow += alphaLow * (mono - lpLow)
      lpMid += alphaMid * (mono - lpMid)
      val mid = lpMid - lpLow
      val high = mono - lpMid

      lowEnergy += lpLow * lpLow
      midEnergy += mid * mid
      highEnergy += high * high
      i += 2
    }

    val meanL = sumL / frames
    val meanR = sumR / frames
    val varL = (sumSqL / frames) - meanL * meanL
    val varR = (sumSqR / frames) - meanR * meanR
    val covLR = (sumLR / frames) - meanL * meanR
    val corr = if (varL > 0.0 && varR > 0.0) covLR / sqrt(varL * varR) else 0.0

    val rms = sqrt((sumSqL + sumSqR) / pcm.size)
    val totalBand = (lowEnergy + midEnergy + highEnergy).coerceAtLeast(1.0)
    return AcousticMetrics(
      rms = rms,
      peak = peak,
      crestFactor = if (rms > 0.0) peak / rms else 0.0,
      dcOffset = maxOf(abs(meanL), abs(meanR)),
      meanAbsDiff = diffSum / frames,
      stereoCorr = corr,
      lowShare = lowEnergy / totalBand,
      midShare = midEnergy / totalBand,
      highShare = highEnergy / totalBand,
    )
  }

  @Test
  fun csvRecords_preserveMultiLineQuotedReflectionsAndTags() {
    val note = "First paragraph, with \"quotes\" and commas.\nSecond paragraph after enter.\r\nThird line."
    val row = listOf(
      "2026-12-09T08:00:00Z",
      "1765296000000",
      "1200",
      "20.0",
      BackupManager.escapeCsv("Morning Practice"),
      BackupManager.escapeCsv(note),
      BackupManager.escapeCsv("Breath,Stillness"),
    ).joinToString(",")
    val csv = "date_iso,start_timestamp,duration_seconds,duration_minutes,preset_name,notes,tags\n$row\n"

    val parsed = BackupManager.parseCsvRecords(csv)
    assertEquals(2, parsed.size)
    assertEquals(7, parsed[1].size)
    assertEquals("1765296000000", parsed[1][1])
    assertEquals(note, parsed[1][5])
    assertEquals("Breath,Stillness", parsed[1][6])
  }

  @Test
  fun reminderScheduling_handlesLateMidnightCrossingAndEarlyDelivery() {
    // 1. Late Doze delivery across midnight: 23:55 reminder delivered at 00:05 on Dec 10
    // Must schedule for 23:55 TONIGHT (Dec 10), not Dec 11.
    val afterMidnight = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 10, 0, 5, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val nextAfterMidnight = Calendar.getInstance().apply {
      timeInMillis = ReminderScheduler.computeNextTriggerMillis(
        now = afterMidnight,
        hour = 23,
        minute = 55,
        minLeadMillis = ReminderScheduler.POST_FIRE_LEAD_MS,
      )
    }
    assertEquals(10, nextAfterMidnight.get(Calendar.DAY_OF_MONTH))
    assertEquals(23, nextAfterMidnight.get(Calendar.HOUR_OF_DAY))
    assertEquals(55, nextAfterMidnight.get(Calendar.MINUTE))

    // 2. Slightly early delivery: 08:00 reminder delivered at 07:55 on Dec 10
    // Must advance to tomorrow (Dec 11) 08:00 so it doesn't double-fire 5 minutes later.
    val slightlyEarly = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 10, 7, 55, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val nextAfterEarly = Calendar.getInstance().apply {
      timeInMillis = ReminderScheduler.computeNextTriggerMillis(
        now = slightlyEarly,
        hour = 8,
        minute = 0,
        minLeadMillis = ReminderScheduler.POST_FIRE_LEAD_MS,
      )
    }
    assertEquals(11, nextAfterEarly.get(Calendar.DAY_OF_MONTH))
    assertEquals(8, nextAfterEarly.get(Calendar.HOUR_OF_DAY))

    // 3. Interactive scheduling: user sets 08:00 reminder at 07:58 -> fires TODAY (Dec 10) at 08:00.
    val interactiveNow = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 10, 7, 58, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val nextInteractive = Calendar.getInstance().apply {
      timeInMillis = ReminderScheduler.computeNextTriggerMillis(
        now = interactiveNow,
        hour = 8,
        minute = 0,
        minLeadMillis = ReminderScheduler.INTERACTIVE_LEAD_MS,
      )
    }
    assertEquals(10, nextInteractive.get(Calendar.DAY_OF_MONTH))
    assertEquals(8, nextInteractive.get(Calendar.HOUR_OF_DAY))
  }

  @Test
  fun dndAlreadySilenced_preservesAlarmsOnlyAndTotalSilence() {
    assertTrue(DndManager.isAlreadySilenced(NotificationManager.INTERRUPTION_FILTER_PRIORITY))
    assertTrue(DndManager.isAlreadySilenced(NotificationManager.INTERRUPTION_FILTER_NONE))
    assertTrue(DndManager.isAlreadySilenced(NotificationManager.INTERRUPTION_FILTER_ALARMS))
    assertFalse(DndManager.isAlreadySilenced(NotificationManager.INTERRUPTION_FILTER_ALL))
  }

  @Test
  fun defaultTimerPreset_hasNoIntervalBellAndSequentialSortOrder() {
    val defaults = StillnessDatabase.DEFAULT_PRESETS
    assertTrue(defaults.isNotEmpty())
    assertEquals(IntervalMode.OFF, defaults.first().intervalModeEnum)
    assertEquals(defaults.indices.toList(), defaults.map { it.sortOrder })
  }

  @Test
  fun applyPresetOrder_reordersSequentiallyAndPreservesUnlistedPresets() {
    val presets = listOf(
      MeditationPreset(id = 1L, name = "Morning Practice", durationSec = 1200, sortOrder = 0),
      MeditationPreset(id = 2L, name = "Open Session", durationSec = 0, sortOrder = 1),
      MeditationPreset(id = 3L, name = "Quick Reset", durationSec = 300, sortOrder = 2),
      MeditationPreset(id = 4L, name = "Deep Session", durationSec = 2700, sortOrder = 3),
    )

    // Reorder with duplicate and unknown IDs ignored, plus an unlisted preset preserved at the end
    val reordered = applyPresetOrder(presets, listOf(3L, 1L, 99L, 3L, 4L))
    assertEquals(listOf(3L, 1L, 4L, 2L), reordered.map { it.id })
    assertEquals(listOf(0, 1, 2, 3), reordered.map { it.sortOrder })
  }

  @Test
  fun dragSwapTargeting_handlesVerticalAndUnequalWidthChipsWithoutOscillation() {
    // 1. Vertical list (Timer dropdown)
    val verticalBounds = mapOf(
      1L to Rect(0f, 0f, 300f, 48f),
      2L to Rect(0f, 48f, 300f, 96f),
      3L to Rect(0f, 96f, 300f, 144f),
    )
    // Dragging item 1 down past row 2 center (y = 72) swaps to index 1
    assertEquals(
      1,
      findDragSwapTargetIndex(
        orderedIds = listOf(1L, 2L, 3L),
        itemBounds = verticalBounds,
        draggedId = 1L,
        dragCenter = Offset(150f, 75f),
        dragDelta = Offset(0f, 4f),
        verticalOnly = true,
      ),
    )
    // Before crossing row 2 center, does not swap prematurely
    assertEquals(
      -1,
      findDragSwapTargetIndex(
        orderedIds = listOf(1L, 2L, 3L),
        itemBounds = verticalBounds,
        draggedId = 1L,
        dragCenter = Offset(150f, 65f),
        dragDelta = Offset(0f, 4f),
        verticalOnly = true,
      ),
    )

    // 2. Unequal-width chips in a 2D FlowRow: wide [0..200] + narrow [208..310]
    val beforeSwapBounds = mapOf(
      1L to Rect(0f, 0f, 200f, 48f),
      2L to Rect(208f, 0f, 310f, 48f),
    )
    // Drag narrow chip 2 leftward past wide chip 1 center (x = 100) -> swaps to index 0
    assertEquals(
      0,
      findDragSwapTargetIndex(
        orderedIds = listOf(1L, 2L),
        itemBounds = beforeSwapBounds,
        draggedId = 2L,
        dragCenter = Offset(95f, 24f),
        dragDelta = Offset(-5f, 0f),
        verticalOnly = false,
      ),
    )
    // After swapping, chip 2 is [0..102] and wide chip 1 is [110..310].
    // Continuing leftward drag must NEVER swap back even if finger is still over chip 1!
    val afterSwapBounds = mapOf(
      2L to Rect(0f, 0f, 102f, 48f),
      1L to Rect(110f, 0f, 310f, 48f),
    )
    assertEquals(
      -1,
      findDragSwapTargetIndex(
        orderedIds = listOf(2L, 1L),
        itemBounds = afterSwapBounds,
        draggedId = 2L,
        dragCenter = Offset(130f, 24f),
        dragDelta = Offset(-5f, 0f),
        verticalOnly = false,
      ),
    )
  }

  @Test
  fun earlyStopEndingBellPolicy_ringsForActiveAndPausedSessionsNotWarmupOrOvertime() {
    // Active meditation (timed or open session) and paused meditation always ring ending chimes
    assertTrue(
      MeditationTimerService.shouldPlayEndingBellOnEarlyStop(
        phase = TimerPhase.RUNNING,
        wasPausedInWarmup = false,
        wasPausedInOvertime = false,
      ),
    )
    assertTrue(
      MeditationTimerService.shouldPlayEndingBellOnEarlyStop(
        phase = TimerPhase.PAUSED,
        wasPausedInWarmup = false,
        wasPausedInOvertime = false,
      ),
    )

    // Pre-session warmup never rings ending chimes (meditation hasn't begun)
    assertFalse(
      MeditationTimerService.shouldPlayEndingBellOnEarlyStop(
        phase = TimerPhase.WARMUP,
        wasPausedInWarmup = false,
        wasPausedInOvertime = false,
      ),
    )
    assertFalse(
      MeditationTimerService.shouldPlayEndingBellOnEarlyStop(
        phase = TimerPhase.PAUSED,
        wasPausedInWarmup = true,
        wasPausedInOvertime = false,
      ),
    )

    // Overtime already rang ending chimes upon entering overtime
    assertFalse(
      MeditationTimerService.shouldPlayEndingBellOnEarlyStop(
        phase = TimerPhase.OVERTIME,
        wasPausedInWarmup = false,
        wasPausedInOvertime = false,
      ),
    )
    assertFalse(
      MeditationTimerService.shouldPlayEndingBellOnEarlyStop(
        phase = TimerPhase.PAUSED,
        wasPausedInWarmup = false,
        wasPausedInOvertime = true,
      ),
    )

    // Idle and already-completed phases never ring
    assertFalse(
      MeditationTimerService.shouldPlayEndingBellOnEarlyStop(
        phase = TimerPhase.IDLE,
        wasPausedInWarmup = false,
        wasPausedInOvertime = false,
      ),
    )
    assertFalse(
      MeditationTimerService.shouldPlayEndingBellOnEarlyStop(
        phase = TimerPhase.COMPLETED,
        wasPausedInWarmup = false,
        wasPausedInOvertime = false,
      ),
    )
  }

  @Test
  fun bellOnsets_haveSmoothZeroStartAndNoHighFrequencyStaticCrackle() {
    val bells = listOf(
      BellSound.TIBETAN_BOWL,
      BellSound.ZEN_GONG,
      BellSound.CHIME,
      BellSound.TINGSHA,
      BellSound.WOODBLOCK,
    )
    val onsetFrames = (0.035 * BellSynthesizer.SAMPLE_RATE).toInt() // first 35ms attack window
    for (bell in bells) {
      val pcm = BellSynthesizer.synthesizeStereo(bell)
      assertTrue("Empty PCM for $bell", pcm.size > onsetFrames * 2)

      // Exact zero-bounded onset (no initial DC step or impulse pop)
      assertTrue("Non-zero onset L for $bell: ${pcm[0]}", abs(pcm[0].toInt()) <= 2)
      assertTrue("Non-zero onset R for $bell: ${pcm[1]}", abs(pcm[1].toInt()) <= 2)

      // Check second-order difference (high-frequency jerk/crackle detector) in first 35ms
      var sumSqSignal = 0.0
      var sumSqSecondDiff = 0.0
      for (f in 2 until onsetFrames) {
        val x0 = pcm[(f - 2) * 2].toDouble()
        val x1 = pcm[(f - 1) * 2].toDouble()
        val x2 = pcm[f * 2].toDouble()
        val d2 = x2 - 2.0 * x1 + x0
        sumSqSignal += x2 * x2
        sumSqSecondDiff += d2 * d2
      }
      val rmsSignal = sqrt(sumSqSignal / onsetFrames).coerceAtLeast(1.0)
      val rmsSecondDiff = sqrt(sumSqSecondDiff / onsetFrames)
      val crackleRatio = rmsSecondDiff / rmsSignal

      // Pure tonal instruments (even high-pitched Tingsha ~2.2-4.1 kHz) have low 2nd-difference
      // ratio; broadband white-noise crackle pushes this ratio much higher (especially on low-pitched
      // Zen Gong & Tibetan Bowl where pure mallet/bronze onset stays ultra-smooth).
      val maxAllowedRatio = when (bell) {
        BellSound.ZEN_GONG -> 0.06
        BellSound.TIBETAN_BOWL -> 0.12
        BellSound.WOODBLOCK -> 0.18
        BellSound.CHIME -> 0.28
        BellSound.TINGSHA -> 0.45
        BellSound.NONE -> 0.0
      }
      assertTrue(
        "Bell $bell onset exhibits excessive high-frequency crackle/static (ratio=$crackleRatio > $maxAllowedRatio)",
        crackleRatio <= maxAllowedRatio,
      )
    }
  }

  @Test
  fun watchBridgeMode_roundTripsIdsAndFallsBackSafelyToStandard() {
    WatchBridgeMode.entries.forEach { mode ->
      assertEquals(mode, WatchBridgeMode.fromId(mode.id))
    }
    assertEquals(WatchBridgeMode.STANDARD, WatchBridgeMode.fromId(null))
    assertEquals(WatchBridgeMode.STANDARD, WatchBridgeMode.fromId("unknown_legacy_value"))
    assertTrue(RestoredPreferences(watchBridgeModeId = WatchBridgeMode.WRIST_CUES.id).hasAnyValues)
    assertTrue(RestoredPreferences(watchCueOnEnd = false).hasAnyValues)
  }

  @Test
  fun watchNotificationHelper_enforcesBridgingAndMilestoneCuePolicies() {
    // Ongoing timer bridges in STANDARD and WRIST_CUES, stays phone-only in QUIET_WATCH
    assertTrue(WatchNotificationHelper.shouldBridgeSessionNotification(WatchBridgeMode.STANDARD))
    assertTrue(WatchNotificationHelper.shouldBridgeSessionNotification(WatchBridgeMode.WRIST_CUES))
    assertFalse(WatchNotificationHelper.shouldBridgeSessionNotification(WatchBridgeMode.QUIET_WATCH))

    // Milestone cues only fire in WRIST_CUES mode (except explicit TEST button)
    assertFalse(
      WatchNotificationHelper.shouldSendWatchCue(
        mode = WatchBridgeMode.STANDARD,
        event = WatchCueEvent.START,
        cueOnStart = true,
        cueOnInterval = true,
        cueOnEnd = true,
      ),
    )
    assertFalse(
      WatchNotificationHelper.shouldSendWatchCue(
        mode = WatchBridgeMode.QUIET_WATCH,
        event = WatchCueEvent.END,
        cueOnStart = true,
        cueOnInterval = true,
        cueOnEnd = true,
      ),
    )
    assertTrue(
      WatchNotificationHelper.shouldSendWatchCue(
        mode = WatchBridgeMode.STANDARD,
        event = WatchCueEvent.TEST,
        cueOnStart = false,
        cueOnInterval = false,
        cueOnEnd = false,
      ),
    )

    // Individual milestone toggles respected cleanly in WRIST_CUES mode
    assertTrue(
      WatchNotificationHelper.shouldSendWatchCue(
        mode = WatchBridgeMode.WRIST_CUES,
        event = WatchCueEvent.START,
        cueOnStart = true,
        cueOnInterval = false,
        cueOnEnd = false,
      ),
    )
    assertFalse(
      WatchNotificationHelper.shouldSendWatchCue(
        mode = WatchBridgeMode.WRIST_CUES,
        event = WatchCueEvent.INTERVAL,
        cueOnStart = true,
        cueOnInterval = false,
        cueOnEnd = true,
      ),
    )
    assertTrue(
      WatchNotificationHelper.shouldSendWatchCue(
        mode = WatchBridgeMode.WRIST_CUES,
        event = WatchCueEvent.STAGE,
        cueOnStart = false,
        cueOnInterval = true,
        cueOnEnd = false,
      ),
    )
    assertTrue(
      WatchNotificationHelper.shouldSendWatchCue(
        mode = WatchBridgeMode.WRIST_CUES,
        event = WatchCueEvent.OVERTIME_ENTER,
        cueOnStart = false,
        cueOnInterval = false,
        cueOnEnd = true,
      ),
    )

    // Active watch cue cards persist (timeoutMs == 0L) until updated or cancelled when the session ends
    val startCopy = WatchNotificationHelper.buildWatchCueCopy(
      event = WatchCueEvent.START,
      presetName = "Morning Practice",
      detail = "Session begun · 20:00",
    )
    assertTrue(startCopy.includeSessionControls)
    assertFalse(startCopy.isOvertime)
    assertEquals(0L, startCopy.timeoutMs)

    val overtimeCopy = WatchNotificationHelper.buildWatchCueCopy(
      event = WatchCueEvent.OVERTIME_ENTER,
      presetName = "Morning Practice",
    )
    assertTrue(overtimeCopy.includeSessionControls)
    assertTrue(overtimeCopy.isOvertime)
    assertEquals(0L, overtimeCopy.timeoutMs)

    val endCopy = WatchNotificationHelper.buildWatchCueCopy(
      event = WatchCueEvent.END,
      presetName = "",
    )
    assertEquals("Quiesce", endCopy.title)
    assertFalse(endCopy.includeSessionControls)
    assertTrue(endCopy.timeoutMs >= 20_000L)

    val testCopy = WatchNotificationHelper.buildWatchCueCopy(
      event = WatchCueEvent.TEST,
      presetName = "Morning Practice",
    )
    assertFalse(testCopy.includeSessionControls)
    assertTrue(testCopy.timeoutMs >= 20_000L)

    // Diagnostics readiness per WatchBridgeMode
    val onlyControlsEnabled = WatchNotificationDiagnostics(
      notificationsAllowed = true,
      controlsChannelEnabled = true,
      cueChannelEnabled = false,
    )
    assertTrue(onlyControlsEnabled.isChannelReadyFor(WatchBridgeMode.STANDARD))
    assertFalse(onlyControlsEnabled.isChannelReadyFor(WatchBridgeMode.WRIST_CUES))
    assertTrue(onlyControlsEnabled.isChannelReadyFor(WatchBridgeMode.QUIET_WATCH))

    val blockedNotifs = WatchNotificationDiagnostics(
      notificationsAllowed = false,
      controlsChannelEnabled = false,
      cueChannelEnabled = false,
    )
    assertFalse(blockedNotifs.isChannelReadyFor(WatchBridgeMode.STANDARD))
    assertFalse(blockedNotifs.isChannelReadyFor(WatchBridgeMode.WRIST_CUES))
    assertTrue(blockedNotifs.isChannelReadyFor(WatchBridgeMode.QUIET_WATCH))
  }

  @Test
  fun endBellRingOutDelay_coversFullNaturalResonantDecayWithoutCutoff() {
    assertEquals(800L, MeditationTimerService.computeEndBellRingOutDelayMs(BellSound.NONE, 1, 0))

    val bells = listOf(
      BellSound.TIBETAN_BOWL,
      BellSound.ZEN_GONG,
      BellSound.TINGSHA,
      BellSound.CHIME,
      BellSound.WOODBLOCK,
    )
    for (bell in bells) {
      val pcm = BellSynthesizer.synthesizeStereo(bell)
      val durationMs = (BellSynthesizer.durationSec(bell) * 1000.0).toLong()
      val expectedFrames = (BellSynthesizer.durationSec(bell) * BellSynthesizer.SAMPLE_RATE).toInt()
      assertEquals("PCM frame count mismatch for $bell", expectedFrames * 2, pcm.size)

      // Final 50ms must taper smoothly into near-silence (no abrupt truncation click)
      val tailSamples = (0.05 * BellSynthesizer.SAMPLE_RATE * 2).toInt().coerceAtMost(pcm.size)
      var tailPeak = 0
      for (i in (pcm.size - tailSamples) until pcm.size) {
        tailPeak = maxOf(tailPeak, abs(pcm[i].toInt()))
      }
      assertTrue("Tail of $bell did not taper quietly into silence (peak=$tailPeak)", tailPeak <= 12)

      // Service keep-alive delay must always outlast all strikes + full final strike decay
      for (strikes in 1..3) {
        val spacingMs = AcousticAudioEngine.computeStrikeSpacingMs(bell, 0)
        val requiredMinMs = (strikes - 1) * spacingMs + durationMs
        val computedMs = MeditationTimerService.computeEndBellRingOutDelayMs(bell, strikes, 0)
        assertTrue(
          "Ring-out delay too short for $bell x$strikes: computed=$computedMs < required=$requiredMinMs",
          computedMs >= requiredMinMs + 500L,
        )
      }
    }
  }

  @Test
  fun streakCalculator_enforcesDailyGoalWithAnyAndSubMinuteSupport() {
    val today = CalendarDay(2026, 12, 12)
    val yesterday = today.minusDays(1)
    val twoDaysAgo = today.minusDays(2)

    fun sitOn(day: CalendarDay, sec: Int, id: Long, hourOffset: Int = 8) = MeditationSession(
      id = id,
      startTimestamp = day.toCalendar().timeInMillis + hourOffset * 3600_000L,
      durationSeconds = sec,
      presetName = "Practice",
    )

    // 1. 30-second sit with a 10-minute (600s) goal must NOT start a streak
    val shortSitOnly = listOf(sitOn(today, 30, 1L))
    val statsShort = StreakCalculator.compute(shortSitOnly, today = today, dailyGoalSeconds = 600)
    assertEquals(0, statsShort.currentStreak)
    assertEquals(0, statsShort.longestStreak)
    assertFalse(statsShort.hasMetDailyGoalToday)
    assertEquals(1, statsShort.totalSessions)
    assertEquals(30, statsShort.totalSeconds)

    // 2. Yesterday met 10m goal, today only 30s -> streak preserves yesterday (1), goal not yet met today
    val yesterdayMetTodayShort = listOf(
      sitOn(yesterday, 600, 1L),
      sitOn(today, 30, 2L),
    )
    val statsMidDay = StreakCalculator.compute(yesterdayMetTodayShort, today = today, dailyGoalSeconds = 600)
    assertEquals(1, statsMidDay.currentStreak)
    assertFalse(statsMidDay.hasMetDailyGoalToday)

    // 3. Multiple sessions on the same day sum toward the daily goal (30s + 570s = 600s)
    val summedToday = listOf(
      sitOn(twoDaysAgo, 600, 1L),
      sitOn(yesterday, 600, 2L),
      sitOn(today, 30, 3L, hourOffset = 7),
      sitOn(today, 570, 4L, hourOffset = 19),
    )
    val statsSummed = StreakCalculator.compute(summedToday, today = today, dailyGoalSeconds = 600)
    assertEquals(3, statsSummed.currentStreak)
    assertEquals(3, statsSummed.longestStreak)
    assertTrue(statsSummed.hasMetDailyGoalToday)

    // 4. 30-second daily goal: 25s doesn't count, 30s does
    assertEquals(0, StreakCalculator.compute(listOf(sitOn(today, 25, 1L)), today, dailyGoalSeconds = 30).currentStreak)
    val stats30s = StreakCalculator.compute(listOf(sitOn(today, 30, 1L)), today, dailyGoalSeconds = 30)
    assertEquals(1, stats30s.currentStreak)
    assertTrue(stats30s.hasMetDailyGoalToday)

    // 5. "Any logged time" goal (0s): even a 15-second sit counts
    val statsAny = StreakCalculator.compute(listOf(sitOn(today, 15, 1L)), today, dailyGoalSeconds = 0)
    assertEquals(1, statsAny.currentStreak)
    assertTrue(statsAny.hasMetDailyGoalToday)

    // Formatting labels
    assertEquals("Any", StreakCalculator.formatGoalShort(0))
    assertEquals("30s", StreakCalculator.formatGoalShort(30))
    assertEquals("1m", StreakCalculator.formatGoalShort(60))
    assertEquals("10m", StreakCalculator.formatGoalShort(600))
    assertEquals("any logged time", StreakCalculator.formatGoalReadable(0))
    assertEquals("30 seconds", StreakCalculator.formatGoalReadable(30))
  }

  @Test
  fun mindfulnessBellScheduler_schedulesCleanlyInsideAndAcrossDaytimeWindow() {
    val tz = TimeZone.getTimeZone("UTC")
    fun millisAt(day: Int, hour: Int, min: Int, sec: Int = 0): Long {
      return Calendar.getInstance(tz).apply {
        set(2026, Calendar.DECEMBER, day, hour, min, sec)
        set(Calendar.MILLISECOND, 0)
      }.timeInMillis
    }

    // 1. Mid-window (10:15, 60m interval, 9-18) -> 11:00 same day
    val next1 = Calendar.getInstance(tz).apply {
      timeInMillis = MindfulnessBellScheduler.computeNextBellTriggerMillis(
        nowMillis = millisAt(12, 10, 15),
        intervalMin = 60,
        startHour = 9,
        endHour = 18,
        timeZone = tz,
      )
    }
    assertEquals(12, next1.get(Calendar.DAY_OF_MONTH))
    assertEquals(11, next1.get(Calendar.HOUR_OF_DAY))
    assertEquals(0, next1.get(Calendar.MINUTE))

    // 2. 30m cadence at 10:15 -> 10:30 same day
    val next30 = Calendar.getInstance(tz).apply {
      timeInMillis = MindfulnessBellScheduler.computeNextBellTriggerMillis(
        nowMillis = millisAt(12, 10, 15),
        intervalMin = 30,
        startHour = 9,
        endHour = 18,
        timeZone = tz,
      )
    }
    assertEquals(12, next30.get(Calendar.DAY_OF_MONTH))
    assertEquals(10, next30.get(Calendar.HOUR_OF_DAY))
    assertEquals(30, next30.get(Calendar.MINUTE))

    // 3. Early morning before window (07:30, 9-18) -> 09:00 same day
    val nextEarly = Calendar.getInstance(tz).apply {
      timeInMillis = MindfulnessBellScheduler.computeNextBellTriggerMillis(
        nowMillis = millisAt(12, 7, 30),
        intervalMin = 60,
        startHour = 9,
        endHour = 18,
        timeZone = tz,
      )
    }
    assertEquals(12, nextEarly.get(Calendar.DAY_OF_MONTH))
    assertEquals(9, nextEarly.get(Calendar.HOUR_OF_DAY))
    assertEquals(0, nextEarly.get(Calendar.MINUTE))

    // 4. After window end (18:10, 9-18) -> 09:00 next day (Dec 13)
    val nextMorning = Calendar.getInstance(tz).apply {
      timeInMillis = MindfulnessBellScheduler.computeNextBellTriggerMillis(
        nowMillis = millisAt(12, 18, 10),
        intervalMin = 60,
        startHour = 9,
        endHour = 18,
        timeZone = tz,
      )
    }
    assertEquals(13, nextMorning.get(Calendar.DAY_OF_MONTH))
    assertEquals(9, nextMorning.get(Calendar.HOUR_OF_DAY))
    assertEquals(0, nextMorning.get(Calendar.MINUTE))

    // 5. Just before an exact slot (09:59:30, 60m) -> skips 10:00 (inside 2m lead) to 11:00
    val nextLead = Calendar.getInstance(tz).apply {
      timeInMillis = MindfulnessBellScheduler.computeNextBellTriggerMillis(
        nowMillis = millisAt(12, 9, 59, 30),
        intervalMin = 60,
        startHour = 9,
        endHour = 18,
        timeZone = tz,
      )
    }
    assertEquals(12, nextLead.get(Calendar.DAY_OF_MONTH))
    assertEquals(11, nextLead.get(Calendar.HOUR_OF_DAY))
  }

  @Test
  fun headphonesOnlyRoutingAndFaceDownHysteresis_behaveSafely() {
    // Personal headphone outputs
    assertTrue(AudioRoutingHelper.isPersonalHeadphoneType(AudioDeviceInfo.TYPE_WIRED_HEADPHONES))
    assertTrue(AudioRoutingHelper.isPersonalHeadphoneType(AudioDeviceInfo.TYPE_WIRED_HEADSET))
    assertTrue(AudioRoutingHelper.isPersonalHeadphoneType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))
    assertTrue(AudioRoutingHelper.isPersonalHeadphoneType(AudioDeviceInfo.TYPE_USB_HEADSET))
    assertTrue(AudioRoutingHelper.isPersonalHeadphoneType(AudioDeviceInfo.TYPE_HEARING_AID))

    // Shared / built-in / generic USB DAC outputs must NOT pass as private headphones
    assertFalse(AudioRoutingHelper.isPersonalHeadphoneType(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))
    assertFalse(AudioRoutingHelper.isPersonalHeadphoneType(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE))
    assertFalse(AudioRoutingHelper.isPersonalHeadphoneType(AudioDeviceInfo.TYPE_HDMI))
    assertFalse(AudioRoutingHelper.isPersonalHeadphoneType(AudioDeviceInfo.TYPE_USB_DEVICE))

    // Face-down blackout hysteresis
    assertFalse(updateFaceDownState(currentlyFaceDown = false, accelZ = 9.8f, proximityNear = false))
    assertTrue(updateFaceDownState(currentlyFaceDown = false, accelZ = -9.4f, proximityNear = true))
    assertTrue(updateFaceDownState(currentlyFaceDown = false, accelZ = -9.4f, proximityNear = null))
    // Hysteresis zone (-7.2) holds previous state without flickering
    assertFalse(updateFaceDownState(currentlyFaceDown = false, accelZ = -7.2f, proximityNear = true))
    assertTrue(updateFaceDownState(currentlyFaceDown = true, accelZ = -7.2f, proximityNear = true))
    // Tilting back up or proximity FAR exits blackout immediately
    assertFalse(updateFaceDownState(currentlyFaceDown = true, accelZ = -5.0f, proximityNear = true))
    assertFalse(updateFaceDownState(currentlyFaceDown = true, accelZ = -9.5f, proximityNear = false))

    // Calm defaults (all new optional features off by default)
    val defaults = UserPreferences()
    assertEquals(600, defaults.dailyGoalSeconds)
    assertFalse(defaults.headphonesOnlyAudio)
    assertFalse(defaults.faceDownBlackout)
    assertFalse(defaults.walkingTouchLock)
    assertFalse(defaults.mindfulnessBellEnabled)
    assertEquals(0, MeditationPreset(name = "Morning", durationSec = 1200).preEndBellSec)

    // Backup payload detection for new preference fields
    assertTrue(RestoredPreferences(dailyGoalSeconds = 30).hasAnyValues)
    assertTrue(RestoredPreferences(headphonesOnlyAudio = true).hasAnyValues)
    assertTrue(RestoredPreferences(faceDownBlackout = true).hasAnyValues)
    assertTrue(RestoredPreferences(walkingTouchLock = true).hasAnyValues)
    assertTrue(RestoredPreferences(mindfulnessBellEnabled = true).hasAnyValues)
  }

  @Test
  fun customDailyGoalPresetsAndParser_validateAndFormatCleanly() {
    // 30s preset removed (redundant with "Any"); "Any" (0) and 1m..60m remain
    assertFalse(DAILY_GOAL_PRESET_SECONDS.contains(30))
    assertEquals(0, DAILY_GOAL_PRESET_SECONDS.first())
    assertTrue(DAILY_GOAL_PRESET_SECONDS.contains(60))
    assertTrue(DAILY_GOAL_PRESET_SECONDS.contains(60 * 60))

    // Valid custom daily goal entries
    assertEquals(720, parseCustomDailyGoalSeconds("12", ""))
    assertEquals(45, parseCustomDailyGoalSeconds("", "45"))
    assertEquals(90, parseCustomDailyGoalSeconds("1", "30"))
    assertEquals(1, parseCustomDailyGoalSeconds("0", "1"))
    assertEquals(180 * 60, parseCustomDailyGoalSeconds("180", "0"))
    assertEquals(180 * 60, parseCustomDailyGoalSeconds("180", ""))

    // Invalid or out-of-range custom entries
    assertNull(parseCustomDailyGoalSeconds("", ""))
    assertNull(parseCustomDailyGoalSeconds("0", "0"))
    assertNull(parseCustomDailyGoalSeconds("1", "60"))
    assertNull(parseCustomDailyGoalSeconds("180", "1"))
    assertNull(parseCustomDailyGoalSeconds("181", "0"))
    assertNull(parseCustomDailyGoalSeconds("-1", "10"))
    assertNull(parseCustomDailyGoalSeconds("abc", "10"))

    // Singular second & custom goal progress formatting
    assertEquals("1 second", StreakCalculator.formatGoalReadable(1))
    assertEquals("45 seconds", StreakCalculator.formatGoalReadable(45))
    assertEquals("1m 30s", StreakCalculator.formatGoalReadable(90))
    assertEquals("Not yet", StreakCalculator.formatGoalProgress(0, 0))
    assertEquals("20/45s", StreakCalculator.formatGoalProgress(20, 45))
    assertEquals("5/10m", StreakCalculator.formatGoalProgress(5 * 60, 10 * 60))
    assertEquals("45s/1m 30s", StreakCalculator.formatGoalProgress(45, 90))
    assertEquals("0s/1m 30s", StreakCalculator.formatGoalProgress(0, 90))
  }

  @Test
  fun reminderAndMindfulnessBell_doNotCollideAndRespectActiveCalls() {
    assertNotEquals(
      ReminderScheduler.NOTIFICATION_ID,
      MindfulnessBellScheduler.NOTIFICATION_ID,
    )
    assertTrue(MindfulnessBellReceiver.isCallAudioActive(AudioManager.MODE_RINGTONE))
    assertTrue(MindfulnessBellReceiver.isCallAudioActive(AudioManager.MODE_IN_CALL))
    assertTrue(MindfulnessBellReceiver.isCallAudioActive(AudioManager.MODE_IN_COMMUNICATION))
    assertFalse(MindfulnessBellReceiver.isCallAudioActive(AudioManager.MODE_NORMAL))
    assertFalse(MindfulnessBellReceiver.isCallAudioActive(null))
  }

  @Test
  fun presetSanitizationPreEndProximityAndQuietDiscard_behaveCleanly() {
    // Switching to Open Session or shortening below preEndBellSec clears stale preEndBellSec
    val openWithStale = MeditationPreset(name = "Open", durationSec = 0, preEndBellSec = 120).sanitized()
    assertEquals(0, openWithStale.preEndBellSec)

    val shortWithStale = MeditationPreset(name = "Short", durationSec = 120, preEndBellSec = 120).sanitized()
    assertEquals(0, shortWithStale.preEndBellSec)

    val validTimed = MeditationPreset(name = "Timed", durationSec = 600, preEndBellSec = 120).sanitized()
    assertEquals(120, validTimed.preEndBellSec)

    // Pre-ending bell proximity suppresses non-stage interval bells within 10s
    assertTrue(
      MeditationTimerService.shouldSuppressMilestoneForPreEndBell(
        milestoneSec = 480,
        durationSec = 600,
        preEndBellSec = 120,
      ),
    )
    assertTrue(
      MeditationTimerService.shouldSuppressMilestoneForPreEndBell(
        milestoneSec = 472,
        durationSec = 600,
        preEndBellSec = 120,
      ),
    )
    assertFalse(
      MeditationTimerService.shouldSuppressMilestoneForPreEndBell(
        milestoneSec = 450,
        durationSec = 600,
        preEndBellSec = 120,
      ),
    )
    assertFalse(
      MeditationTimerService.shouldSuppressMilestoneForPreEndBell(
        milestoneSec = 480,
        durationSec = 600,
        preEndBellSec = 0,
      ),
    )

    // Explicit quiet discard (logElapsed = false) never rings ending chimes
    assertFalse(
      MeditationTimerService.shouldPlayEndingBellOnEarlyStop(
        phase = TimerPhase.RUNNING,
        wasPausedInWarmup = false,
        wasPausedInOvertime = false,
        logElapsed = false,
      ),
    )
    assertFalse(
      MeditationTimerService.shouldPlayEndingBellOnEarlyStop(
        phase = TimerPhase.PAUSED,
        wasPausedInWarmup = false,
        wasPausedInOvertime = false,
        logElapsed = false,
      ),
    )
  }
}



