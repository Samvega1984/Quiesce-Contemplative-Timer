package com.example

import com.example.data.preferences.UserPreferences
import com.example.data.quotes.ContemplativeQuotes
import com.example.data.quotes.PaliQuotes
import com.example.data.quotes.QuoteTradition
import com.example.data.stats.CalendarDay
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
}
