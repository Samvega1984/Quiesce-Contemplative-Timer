package com.example.data.stats

import com.example.data.local.MeditationSession
import java.util.Calendar
import java.util.TimeZone

enum class TimeOfDayPeriod(
    val label: String,
    val rangeHint: String,
) {
    DAWN("Dawn", "5–8 AM"),
    MORNING("Morning", "8 AM–12 PM"),
    AFTERNOON("Afternoon", "12–5 PM"),
    EVENING("Evening", "5–9 PM"),
    NIGHT("Night", "9 PM–5 AM");

    companion object {
        fun fromHourOfDay(hour: Int): TimeOfDayPeriod = when (hour.coerceIn(0, 23)) {
            in 5..7 -> DAWN
            in 8..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..20 -> EVENING
            else -> NIGHT
        }
    }
}

data class TimeOfDayBucket(
    val period: TimeOfDayPeriod,
    val sessionCount: Int,
    val totalSeconds: Int,
    /** Normalized [0f, 1f] relative to the highest bucket for calm bar display. */
    val relativeShare: Float,
)

data class PracticeFocusStat(
    val name: String,
    val sessionCount: Int,
    val totalSeconds: Int,
    /** Normalized [0f, 1f] relative to the top entry. */
    val relativeShare: Float,
)

data class PracticeInsights(
    val timeOfDayBuckets: List<TimeOfDayBucket> = emptyList(),
    val peakTimeOfDay: TimeOfDayBucket? = null,
    val topTags: List<PracticeFocusStat> = emptyList(),
    val topProfiles: List<PracticeFocusStat> = emptyList(),
    val thisMonthSeconds: Int = 0,
    val lastMonthSeconds: Int = 0,
    val thisMonthSessions: Int = 0,
    val lastMonthSessions: Int = 0,
    val longestSessionSeconds: Int = 0,
    val summaryLine: String = "",
) {
    val hasData: Boolean get() = peakTimeOfDay != null
}

/**
 * Pure-Kotlin contemplative insights aggregator for the collapsible History Insights card.
 * Designed to stay non-judgmental and observational (rhythm & focus rather than scores).
 */
object PracticeInsightsCalculator {

    fun calculate(
        sessions: List<MeditationSession>,
        today: CalendarDay = CalendarDay.today(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): PracticeInsights {
        if (sessions.isEmpty()) return PracticeInsights()

        val cal = Calendar.getInstance(timeZone)
        val bucketCounts = IntArray(TimeOfDayPeriod.entries.size)
        val bucketSeconds = IntArray(TimeOfDayPeriod.entries.size)
        val tagCounts = LinkedHashMap<String, Int>()
        val tagSeconds = LinkedHashMap<String, Int>()
        val profileCounts = LinkedHashMap<String, Int>()
        val profileSeconds = LinkedHashMap<String, Int>()

        val prevMonthYear = if (today.month == 1) today.year - 1 else today.year
        val prevMonth = if (today.month == 1) 12 else today.month - 1

        var thisMonthSec = 0
        var lastMonthSec = 0
        var thisMonthCount = 0
        var lastMonthCount = 0
        var longestSec = 0

        for (session in sessions) {
            val dur = session.durationSeconds.coerceAtLeast(0)
            if (dur > longestSec) longestSec = dur

            val civilDay = session.resolvedCalendarDay()
            val storedOffsetMin = session.utcOffsetMinutes
            val hour = if (storedOffsetMin != null && storedOffsetMin in (-18 * 60)..(18 * 60)) {
                val localMillis = session.startTimestamp + storedOffsetMin * 60_000L
                val millisInDay = Math.floorMod(localMillis, 86_400_000L)
                (millisInDay / 3_600_000L).toInt().coerceIn(0, 23)
            } else {
                cal.timeInMillis = session.startTimestamp
                cal.get(Calendar.HOUR_OF_DAY)
            }
            val year = civilDay.year
            val month = civilDay.month

            val period = TimeOfDayPeriod.fromHourOfDay(hour)
            val idx = period.ordinal
            bucketCounts[idx]++
            bucketSeconds[idx] += dur

            if (year == today.year && month == today.month) {
                thisMonthSec += dur
                thisMonthCount++
            } else if (year == prevMonthYear && month == prevMonth) {
                lastMonthSec += dur
                lastMonthCount++
            }

            val profileName = session.presetName.trim().ifBlank { "Session" }
            profileCounts[profileName] = (profileCounts[profileName] ?: 0) + 1
            profileSeconds[profileName] = (profileSeconds[profileName] ?: 0) + dur

            for (tag in session.tagList) {
                tagCounts[tag] = (tagCounts[tag] ?: 0) + 1
                tagSeconds[tag] = (tagSeconds[tag] ?: 0) + dur
            }
        }

        val maxBucketCount = bucketCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
        val buckets = TimeOfDayPeriod.entries.map { period ->
            val count = bucketCounts[period.ordinal]
            val sec = bucketSeconds[period.ordinal]
            TimeOfDayBucket(
                period = period,
                sessionCount = count,
                totalSeconds = sec,
                relativeShare = if (count == 0) 0f else count.toFloat() / maxBucketCount.toFloat(),
            )
        }
        val peak = buckets
            .filter { it.sessionCount > 0 }
            .maxWithOrNull(compareBy<TimeOfDayBucket> { it.sessionCount }.thenBy { it.totalSeconds })

        val topTags = buildTopStats(tagCounts, tagSeconds, limit = 5)
        val topProfiles = buildTopStats(profileCounts, profileSeconds, limit = 5)

        val summaryParts = buildList {
            peak?.let { add("Most often in the ${it.period.label}") }
            topTags.firstOrNull()?.let { add("Top focus: ${it.name}") }
                ?: topProfiles.firstOrNull()?.let { add("Favorite: ${it.name}") }
        }

        return PracticeInsights(
            timeOfDayBuckets = buckets,
            peakTimeOfDay = peak,
            topTags = topTags,
            topProfiles = topProfiles,
            thisMonthSeconds = thisMonthSec,
            lastMonthSeconds = lastMonthSec,
            thisMonthSessions = thisMonthCount,
            lastMonthSessions = lastMonthCount,
            longestSessionSeconds = longestSec,
            summaryLine = summaryParts.joinToString(" · "),
        )
    }

    private fun buildTopStats(
        counts: Map<String, Int>,
        seconds: Map<String, Int>,
        limit: Int,
    ): List<PracticeFocusStat> {
        if (counts.isEmpty()) return emptyList()
        val sorted = counts.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { seconds[it.key] ?: 0 }
                    .thenByDescending { it.value }
                    .thenBy { it.key.lowercase() }
            )
            .take(limit)
        val maxSec = (seconds[sorted.first().key] ?: 1).coerceAtLeast(1)
        return sorted.map { (name, count) ->
            val sec = seconds[name] ?: 0
            PracticeFocusStat(
                name = name,
                sessionCount = count,
                totalSeconds = sec,
                relativeShare = (sec.toFloat() / maxSec.toFloat()).coerceIn(0.05f, 1f),
            )
        }
    }
}
