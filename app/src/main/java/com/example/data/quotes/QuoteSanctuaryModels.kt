package com.example.data.quotes

import com.example.data.local.PersonalQuote
import com.example.data.stats.CalendarDay

/**
 * Controls which quote pool feeds the Timer screen and Home-Screen Quote Widget
 * whenever no specific quote is pinned.
 */
enum class QuoteSourceMode(
    val id: String,
    val displayName: String,
    val subtitle: String,
) {
    TRADITIONS(
        id = "traditions",
        displayName = "Selected Traditions",
        subtitle = "Curated teachings from your chosen traditions",
    ),
    TRADITIONS_AND_PERSONAL(
        id = "traditions_and_personal",
        displayName = "Traditions + Personal",
        subtitle = "Blends your personal quotes into the daily stream",
    ),
    FAVORITES_ONLY(
        id = "favorites_only",
        displayName = "Favorites Only",
        subtitle = "Rotates exclusively through your bookmarked quotes",
    ),
    PERSONAL_ONLY(
        id = "personal_only",
        displayName = "Personal Only",
        subtitle = "Shows only quotes, prayers, or mantras you wrote",
    );

    companion object {
        fun fromId(id: String?): QuoteSourceMode =
            entries.firstOrNull { it.id == id } ?: TRADITIONS
    }
}

/**
 * Unified representation of either a curated built-in quote or a user-authored personal quote.
 */
data class SanctuaryQuote(
    val key: String,
    val text: String,
    val source: String,
    val traditionLabel: String,
    val tradition: QuoteTradition?,
    val personalId: Long? = null,
    val isPersonal: Boolean = false,
) {
    fun toContemplativeQuote(): ContemplativeQuote = ContemplativeQuote(
        text = text,
        source = source,
    )
}

data class ResolvedQuote(
    val quote: SanctuaryQuote,
    val isPinned: Boolean,
    val isFavorite: Boolean,
)

/**
 * Pure-Kotlin Quote Sanctuary catalog, stable key generator, and daily quote resolver.
 * Keeps TimerScreen and Home-Screen Quote Widgets perfectly synchronized.
 */
object QuoteResolver {

    /**
     * Deterministic FNV-1a 64-bit hash so built-in quote bookmark/pin keys remain stable
     * across JVM/Android versions and backup imports.
     */
    fun builtInKey(tradition: QuoteTradition, quote: ContemplativeQuote): String {
        val payload = "${tradition.id}|${quote.text}|${quote.source}"
        var hash = -0x340d631b7bdddcdbL // 0xcbf29ce484222325UL
        for (ch in payload) {
            hash = hash xor ch.code.toLong()
            hash *= 0x100000001b3L
        }
        val hex = hash.toULong().toString(16).padStart(16, '0')
        return "builtin:${tradition.id}:$hex"
    }

    fun personalKey(id: Long): String = "personal:$id"

    val allBuiltInQuotes: List<SanctuaryQuote> by lazy {
        buildList {
            QuoteTradition.selectableTraditions.forEach { tradition ->
                ContemplativeQuotes.quotesFor(tradition).forEach { quote ->
                    add(
                        SanctuaryQuote(
                            key = builtInKey(tradition, quote),
                            text = quote.text,
                            source = quote.source,
                            traditionLabel = tradition.shortName,
                            tradition = tradition,
                            personalId = null,
                            isPersonal = false,
                        )
                    )
                }
            }
        }
    }

    private val builtInByKey: Map<String, SanctuaryQuote> by lazy {
        allBuiltInQuotes.associateBy { it.key }
    }

    fun builtInSanctuaryQuotesFor(traditions: Set<QuoteTradition>): List<SanctuaryQuote> {
        val ordered = QuoteTradition.selectableTraditions.filter {
            it in QuoteTradition.normalizeSelection(traditions)
        }
        if (ordered.isEmpty()) return emptyList()
        val lists = ordered.map { tradition ->
            ContemplativeQuotes.quotesFor(tradition).map { quote ->
                SanctuaryQuote(
                    key = builtInKey(tradition, quote),
                    text = quote.text,
                    source = quote.source,
                    traditionLabel = tradition.shortName,
                    tradition = tradition,
                    personalId = null,
                    isPersonal = false,
                )
            }
        }
        return interleave(lists)
    }

    fun PersonalQuote.toSanctuaryQuote(): SanctuaryQuote = SanctuaryQuote(
        key = personalKey(id),
        text = text,
        source = source.ifBlank { "Personal" },
        traditionLabel = "Personal",
        tradition = null,
        personalId = id,
        isPersonal = true,
    )

    fun findByKey(
        key: String?,
        personalQuotes: List<PersonalQuote>,
    ): SanctuaryQuote? {
        if (key.isNullOrBlank()) return null
        if (key.startsWith("personal:")) {
            val id = key.removePrefix("personal:").toLongOrNull() ?: return null
            return personalQuotes.firstOrNull { it.id == id }?.toSanctuaryQuote()
        }
        return builtInByKey[key]
    }

    fun isFavorite(
        quote: SanctuaryQuote,
        favoriteBuiltInKeys: Set<String>,
        personalQuotes: List<PersonalQuote>,
    ): Boolean {
        return if (quote.isPersonal) {
            personalQuotes.firstOrNull { it.id == quote.personalId }?.isFavorite == true
        } else {
            quote.key in favoriteBuiltInKeys
        }
    }

    fun allFavorites(
        favoriteBuiltInKeys: Set<String>,
        personalQuotes: List<PersonalQuote>,
    ): List<SanctuaryQuote> {
        val personalFavs = personalQuotes
            .filter { it.isFavorite }
            .map { it.toSanctuaryQuote() }
        val builtInFavs = allBuiltInQuotes.filter { it.key in favoriteBuiltInKeys }
        return personalFavs + builtInFavs
    }

    fun activeRotationPool(
        traditions: Set<QuoteTradition>,
        sourceMode: QuoteSourceMode,
        personalQuotes: List<PersonalQuote>,
        favoriteBuiltInKeys: Set<String>,
    ): List<SanctuaryQuote> {
        val personalList = personalQuotes.map { it.toSanctuaryQuote() }
        val traditionList = builtInSanctuaryQuotesFor(traditions)
        return when (sourceMode) {
            QuoteSourceMode.TRADITIONS -> traditionList
            QuoteSourceMode.TRADITIONS_AND_PERSONAL -> {
                if (personalList.isEmpty()) traditionList
                else if (traditionList.isEmpty()) personalList
                else interleave(listOf(traditionList, personalList))
            }
            QuoteSourceMode.FAVORITES_ONLY -> {
                val favs = allFavorites(favoriteBuiltInKeys, personalQuotes)
                if (favs.isNotEmpty()) favs else traditionList
            }
            QuoteSourceMode.PERSONAL_ONLY -> {
                if (personalList.isNotEmpty()) personalList else traditionList
            }
        }
    }

    /**
     * Resolves the quote to display on the Timer screen and Home-Screen Quote Widget.
     * Returns `null` if quotes are disabled (no traditions, no pin, and empty active pool).
     */
    fun resolveDisplayQuote(
        traditions: Set<QuoteTradition>,
        sourceMode: QuoteSourceMode,
        personalQuotes: List<PersonalQuote>,
        favoriteBuiltInKeys: Set<String>,
        pinnedQuoteKey: String?,
        day: CalendarDay = CalendarDay.today(),
        offset: Int = 0,
    ): ResolvedQuote? {
        val pinned = findByKey(pinnedQuoteKey, personalQuotes)
        if (pinned != null) {
            return ResolvedQuote(
                quote = pinned,
                isPinned = true,
                isFavorite = isFavorite(pinned, favoriteBuiltInKeys, personalQuotes),
            )
        }

        val pool = activeRotationPool(
            traditions = traditions,
            sourceMode = sourceMode,
            personalQuotes = personalQuotes,
            favoriteBuiltInKeys = favoriteBuiltInKeys,
        )
        if (pool.isEmpty()) return null
        val seed = (day.year * 372 + day.month * 31 + day.dayOfMonth)
        val base = ((seed % pool.size) + pool.size) % pool.size
        val idx = ((base + offset) % pool.size + pool.size) % pool.size
        val chosen = pool[idx]
        return ResolvedQuote(
            quote = chosen,
            isPinned = false,
            isFavorite = isFavorite(chosen, favoriteBuiltInKeys, personalQuotes),
        )
    }

    private fun <T> interleave(lists: List<List<T>>): List<T> {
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
}
