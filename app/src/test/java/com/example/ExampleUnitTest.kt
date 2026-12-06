package com.example

import com.example.audio.AcousticAudioEngine
import com.example.data.backup.RestoredPreferences
import com.example.data.local.MeditationPreset
import com.example.data.model.BellSound
import com.example.data.preferences.UserPreferences
import com.example.data.quotes.ContemplativeQuotes
import com.example.data.quotes.PaliQuotes
import com.example.data.quotes.QuoteTradition
import com.example.data.stats.CalendarDay
import com.example.service.TimerStateHolder
import org.junit.Assert.*
import org.junit.Test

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

    // Interleaves round-robin across the 3 chosen traditions
    assertEquals(PaliQuotes.all.first(), blended[0])
    assertEquals(ContemplativeQuotes.zenAndMahayana.first(), blended[1])
    assertEquals(ContemplativeQuotes.secular.first(), blended[2])

    // Round-trip CSV encoding/decoding & empty set -> No Quotes
    val encoded = QuoteTradition.encodeSelection(selected)
    assertEquals(selected, QuoteTradition.decodeSelection(encoded))
    assertEquals("", QuoteTradition.encodeSelection(emptySet()))
    assertEquals(emptySet<QuoteTradition>(), QuoteTradition.decodeSelection(""))

    // Selection titles, daily quote, and default preferences
    assertEquals("Theravada · Zen · Secular", ContemplativeQuotes.selectionTitle(selected))
    assertEquals("No Quotes", ContemplativeQuotes.selectionTitle(emptySet()))
    assertEquals(
      "All Traditions",
      ContemplativeQuotes.selectionTitle(QuoteTradition.selectableTraditions.toSet()),
    )
    assertNull(ContemplativeQuotes.quoteForDay(emptySet(), CalendarDay(2026, 12, 5)))
    assertNotNull(ContemplativeQuotes.quoteForDay(selected, CalendarDay(2026, 12, 5)))
    assertEquals(setOf(QuoteTradition.EARLY_BUDDHIST), UserPreferences().quoteTraditions)
  }

  @Test
  fun restoredPreferences_detectsEmptyAndPopulatedPayloads() {
    assertFalse(RestoredPreferences().hasAnyValues)
    assertTrue(RestoredPreferences(dailyGoalMinutes = 25).hasAnyValues)
    assertTrue(RestoredPreferences(quoteTraditionsCsv = "").hasAnyValues)
    assertTrue(RestoredPreferences(highVisibilityMode = true).hasAnyValues)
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
}
