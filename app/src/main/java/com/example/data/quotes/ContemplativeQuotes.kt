package com.example.data.quotes

import com.example.data.stats.CalendarDay

enum class QuoteTradition(
    val id: String,
    val displayName: String,
    val shortName: String,
    val subtitle: String,
) {
    CHRISTIAN(
        id = "christian",
        displayName = "Christian Contemplative",
        shortName = "Christian",
        subtitle = "Psalms, Desert Fathers, and mystics of silence",
    ),
    HINDU_YOGA(
        id = "hindu_yoga",
        displayName = "Hindu · Yoga & Vedanta",
        shortName = "Hindu & Yoga",
        subtitle = "Upanishads, Bhagavad Gita, Patanjali, and Advaita",
    ),
    ISLAMIC_SUFI(
        id = "islamic_sufi",
        displayName = "Islamic & Sufi",
        shortName = "Islamic & Sufi",
        subtitle = "Remembrance (dhikr), tranquility, and Sufi sages",
    ),
    JAIN(
        id = "jain",
        displayName = "Jain Contemplative",
        shortName = "Jain",
        subtitle = "Equanimity (samayika), non-violence, and self-mastery",
    ),
    JEWISH(
        id = "jewish",
        displayName = "Jewish Contemplative",
        shortName = "Jewish",
        subtitle = "Psalms, Pirkei Avot, and Hasidic stillness",
    ),
    SECULAR(
        id = "secular",
        displayName = "Secular & Philosophical",
        shortName = "Secular",
        subtitle = "Stoic, literary, and non-religious reflections",
    ),
    SIKH(
        id = "sikh",
        displayName = "Sikh · Gurbani & Simran",
        shortName = "Sikh",
        subtitle = "Guru Granth Sahib, Naam Simran, and intuitive poise",
    ),
    TAOIST(
        id = "taoist",
        displayName = "Taoist",
        shortName = "Taoist",
        subtitle = "Tao Te Ching, Zhuangzi, and Inward Training",
    ),
    EARLY_BUDDHIST(
        id = "early_buddhist",
        displayName = "Theravada · Pali Canon",
        shortName = "Theravada",
        subtitle = "Pali Canon suttas and forest meditation teachers",
    ),
    TIBETAN_VAJRAYANA(
        id = "tibetan_vajrayana",
        displayName = "Tibetan & Vajrayana",
        shortName = "Tibetan",
        subtitle = "Dzogchen, Mahamudra, and Lojong mind training",
    ),
    ZEN_MAHAYANA(
        id = "zen_mahayana",
        displayName = "Zen & Mahayana",
        shortName = "Zen",
        subtitle = "Chan and Zen masters, and Mahayana sutras",
    ),
    ALL(
        id = "all",
        displayName = "All Traditions",
        shortName = "All Traditions",
        subtitle = "A balanced stream across every tradition",
    ),
    NONE(
        id = "none",
        displayName = "No Quotes",
        shortName = "No Quotes",
        subtitle = "Keep the timer screen and widgets quote-free",
    );

    companion object {
        /** Alphabetically ordered by shortName so no tradition is privileged over another. */
        val selectableTraditions: List<QuoteTradition> = listOf(
            CHRISTIAN,
            HINDU_YOGA,
            ISLAMIC_SUFI,
            JAIN,
            JEWISH,
            SECULAR,
            SIKH,
            TAOIST,
            EARLY_BUDDHIST,
            TIBETAN_VAJRAYANA,
            ZEN_MAHAYANA,
        )

        fun fromId(id: String?): QuoteTradition {
            return entries.firstOrNull { it.id == id } ?: ALL
        }

        fun normalizeSelection(traditions: Collection<QuoteTradition>): Set<QuoteTradition> {
            if (traditions.isEmpty()) return emptySet()
            if (ALL in traditions) return selectableTraditions.toSet()
            return selectableTraditions.filter { it in traditions }.toSet()
        }

        fun encodeSelection(traditions: Collection<QuoteTradition>): String {
            val normalized = normalizeSelection(traditions)
            return selectableTraditions
                .filter { it in normalized }
                .joinToString(",") { it.id }
        }

        fun decodeSelection(encoded: String): Set<QuoteTradition> {
            if (encoded.isBlank()) return emptySet()
            val parsed = encoded.split(",")
                .mapNotNull { token ->
                    val trimmed = token.trim()
                    entries.firstOrNull { it.id == trimmed }
                }
            return normalizeSelection(parsed)
        }
    }
}

object ContemplativeQuotes {

    val zenAndMahayana: List<ContemplativeQuote> = BuddhistQuotes.zenAndMahayana
    val tibetanVajrayana: List<ContemplativeQuote> = BuddhistQuotes.tibetanVajrayana
    val christianContemplative: List<ContemplativeQuote> = AbrahamicQuotes.christianContemplative
    val hinduAndYoga: List<ContemplativeQuote> = IndianTraditionQuotes.hinduAndYoga
    val sikh: List<ContemplativeQuote> = IndianTraditionQuotes.sikh
    val jain: List<ContemplativeQuote> = IndianTraditionQuotes.jain
    val islamicAndSufi: List<ContemplativeQuote> = AbrahamicQuotes.islamicAndSufi
    val jewishContemplative: List<ContemplativeQuote> = AbrahamicQuotes.jewishContemplative
    val taoist: List<ContemplativeQuote> = TaoistAndSecularQuotes.taoist
    val secular: List<ContemplativeQuote> = TaoistAndSecularQuotes.secular

    private fun singleTraditionList(tradition: QuoteTradition): List<ContemplativeQuote> {
        return when (tradition) {
            QuoteTradition.CHRISTIAN -> christianContemplative
            QuoteTradition.HINDU_YOGA -> hinduAndYoga
            QuoteTradition.ISLAMIC_SUFI -> islamicAndSufi
            QuoteTradition.JAIN -> jain
            QuoteTradition.JEWISH -> jewishContemplative
            QuoteTradition.SECULAR -> secular
            QuoteTradition.SIKH -> sikh
            QuoteTradition.TAOIST -> taoist
            QuoteTradition.EARLY_BUDDHIST -> PaliQuotes.all
            QuoteTradition.TIBETAN_VAJRAYANA -> tibetanVajrayana
            QuoteTradition.ZEN_MAHAYANA -> zenAndMahayana
            QuoteTradition.ALL -> allCombined
            QuoteTradition.NONE -> emptyList()
        }
    }

    /**
     * Proportionally interleaves multiple tradition lists so every quote is included
     * while larger collections are spaced evenly across the stream rather than clumping at the end.
     */
    private fun interleaveLists(lists: List<List<ContemplativeQuote>>): List<ContemplativeQuote> {
        val nonEmpty = lists.filter { it.isNotEmpty() }
        if (nonEmpty.isEmpty()) return emptyList()
        if (nonEmpty.size == 1) return nonEmpty.first()
        val cursors = IntArray(nonEmpty.size)
        val total = nonEmpty.sumOf { it.size }
        return buildList(total) {
            repeat(total) {
                var bestIdx = -1
                var bestProgress = Double.POSITIVE_INFINITY
                for (i in nonEmpty.indices) {
                    val size = nonEmpty[i].size
                    if (cursors[i] < size) {
                        val progress = cursors[i].toDouble() / size.toDouble()
                        if (progress < bestProgress) {
                            bestProgress = progress
                            bestIdx = i
                        }
                    }
                }
                if (bestIdx >= 0) {
                    add(nonEmpty[bestIdx][cursors[bestIdx]])
                    cursors[bestIdx] += 1
                }
            }
        }
    }

    /**
     * Proportionally interleaved blend of all traditions in neutral alphabetical order
     * so cycling day-by-day or tapping "next quote" moves evenly across traditions.
     */
    val allCombined: List<ContemplativeQuote> by lazy {
        interleaveLists(QuoteTradition.selectableTraditions.map(::singleTraditionList))
    }

    fun quotesFor(tradition: QuoteTradition): List<ContemplativeQuote> {
        return singleTraditionList(tradition)
    }

    fun quotesFor(traditions: Set<QuoteTradition>): List<ContemplativeQuote> {
        val ordered = QuoteTradition.selectableTraditions.filter {
            it in QuoteTradition.normalizeSelection(traditions)
        }
        return when {
            ordered.isEmpty() -> emptyList()
            ordered.size == QuoteTradition.selectableTraditions.size -> allCombined
            ordered.size == 1 -> singleTraditionList(ordered.first())
            else -> interleaveLists(ordered.map { singleTraditionList(it) })
        }
    }

    fun indexForDay(
        tradition: QuoteTradition,
        day: CalendarDay = CalendarDay.today(),
        offset: Int = 0,
    ): Int = indexForList(quotesFor(tradition), day, offset)

    fun indexForDay(
        traditions: Set<QuoteTradition>,
        day: CalendarDay = CalendarDay.today(),
        offset: Int = 0,
    ): Int = indexForList(quotesFor(traditions), day, offset)

    private fun indexForList(
        list: List<ContemplativeQuote>,
        day: CalendarDay,
        offset: Int = 0,
    ): Int {
        if (list.isEmpty()) return 0
        val seed = (day.year * 372 + day.month * 31 + day.dayOfMonth)
        val base = ((seed % list.size) + list.size) % list.size
        return ((base + offset) % list.size + list.size) % list.size
    }

    fun quoteForDay(
        tradition: QuoteTradition,
        day: CalendarDay = CalendarDay.today(),
        offset: Int = 0,
    ): ContemplativeQuote? = quoteFromList(quotesFor(tradition), day, offset)

    fun quoteForDay(
        traditions: Set<QuoteTradition>,
        day: CalendarDay = CalendarDay.today(),
        offset: Int = 0,
    ): ContemplativeQuote? = quoteFromList(quotesFor(traditions), day, offset)

    private fun quoteFromList(
        list: List<ContemplativeQuote>,
        day: CalendarDay,
        offset: Int,
    ): ContemplativeQuote? {
        if (list.isEmpty()) return null
        return list[indexForList(list, day, offset)]
    }

    fun sampleQuote(tradition: QuoteTradition): ContemplativeQuote? {
        return when (tradition) {
            QuoteTradition.CHRISTIAN -> christianContemplative.first()
            QuoteTradition.HINDU_YOGA -> hinduAndYoga.first()
            QuoteTradition.ISLAMIC_SUFI -> islamicAndSufi.first()
            QuoteTradition.JAIN -> jain.first()
            QuoteTradition.JEWISH -> jewishContemplative.first()
            QuoteTradition.SECULAR -> secular.first()
            QuoteTradition.SIKH -> sikh.first()
            QuoteTradition.TAOIST -> taoist.first()
            QuoteTradition.EARLY_BUDDHIST -> PaliQuotes.all.firstOrNull {
                it.source.startsWith("Ajahn Chah")
            } ?: PaliQuotes.all.first()
            QuoteTradition.TIBETAN_VAJRAYANA -> tibetanVajrayana.first()
            QuoteTradition.ZEN_MAHAYANA -> zenAndMahayana.first()
            QuoteTradition.ALL -> allCombined.first()
            QuoteTradition.NONE -> null
        }
    }

    fun sampleQuote(traditions: Set<QuoteTradition>, offset: Int = 0): ContemplativeQuote? {
        val ordered = QuoteTradition.selectableTraditions.filter {
            it in QuoteTradition.normalizeSelection(traditions)
        }
        if (ordered.isEmpty()) return null
        if (ordered.size == 1 && offset == 0) {
            return sampleQuote(ordered.first())
        }
        val blended = quotesFor(ordered.toSet())
        if (blended.isEmpty()) return null
        val idx = ((offset % blended.size) + blended.size) % blended.size
        return blended[idx]
    }

    fun selectionTitle(traditions: Set<QuoteTradition>): String {
        val ordered = QuoteTradition.selectableTraditions.filter {
            it in QuoteTradition.normalizeSelection(traditions)
        }
        return when {
            ordered.isEmpty() -> QuoteTradition.NONE.displayName
            ordered.size == QuoteTradition.selectableTraditions.size -> QuoteTradition.ALL.displayName
            ordered.size == 1 -> ordered.first().displayName
            ordered.size <= 3 -> ordered.joinToString(" · ") { it.shortName }
            else -> "${ordered.take(2).joinToString(" · ") { it.shortName }} + ${ordered.size - 2} more"
        }
    }

    fun selectionSubtitle(traditions: Set<QuoteTradition>): String {
        val ordered = QuoteTradition.selectableTraditions.filter {
            it in QuoteTradition.normalizeSelection(traditions)
        }
        return when {
            ordered.isEmpty() -> QuoteTradition.NONE.subtitle
            ordered.size == QuoteTradition.selectableTraditions.size -> QuoteTradition.ALL.subtitle
            ordered.size == 1 -> ordered.first().subtitle
            else -> "Blending ${quotesFor(ordered.toSet()).size} quotes across ${ordered.size} selected traditions"
        }
    }
}
