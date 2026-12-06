package com.example.data.stats

import com.example.data.local.MeditationSession
import java.util.Calendar

data class CalendarDay(
    val year: Int,
    val month: Int, // 1..12
    val dayOfMonth: Int,
) : Comparable<CalendarDay> {

    override fun compareTo(other: CalendarDay): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return dayOfMonth.compareTo(other.dayOfMonth)
    }

    fun plusDays(days: Int): CalendarDay {
        val cal = toCalendar()
        cal.add(Calendar.DAY_OF_YEAR, days)
        return fromCalendar(cal)
    }

    fun minusDays(days: Int): CalendarDay = plusDays(-days)

    fun toDayKey(): Int = year * 10_000 + month * 100 + dayOfMonth

    fun toStartOfDayMillis(): Long = toCalendar().timeInMillis

    fun toCalendar(): Calendar = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, dayOfMonth)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    fun dayOfWeekIndex(): Int {
        // Sunday = 0 .. Saturday = 6
        return toCalendar().get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    }

    companion object {
        fun today(): CalendarDay = fromCalendar(Calendar.getInstance())

        fun fromEpochMillis(millis: Long): CalendarDay {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            return fromCalendar(cal)
        }

        fun fromCalendar(cal: Calendar): CalendarDay = CalendarDay(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
        )

        fun daysInMonth(year: Int, month: Int): Int {
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        }
    }
}

data class DailyBarPoint(
    val day: CalendarDay,
    val minutes: Float,
    val label: String,
)

data class MeditationStats(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalSessions: Int = 0,
    val totalSeconds: Long = 0L,
    val averageSessionSeconds: Int = 0,
    val hasMeditatedToday: Boolean = false,
    val daysLast7: Int = 0,
    val daysLast30: Int = 0,
    val daysThisMonth: Int = 0,
    val daysElapsedThisMonth: Int = 1,
    val unlockedMilestones: List<String> = emptyList(),
    val sessionsByDay: Map<CalendarDay, List<MeditationSession>> = emptyMap(),
    val minutesByDay: Map<CalendarDay, Float> = emptyMap(),
) {
    val totalMinutes: Int get() = (totalSeconds / 60L).toInt()
}

object StreakCalculator {

    fun compute(
        sessions: List<MeditationSession>,
        today: CalendarDay = CalendarDay.today(),
    ): MeditationStats {
        if (sessions.isEmpty()) {
            return MeditationStats(daysElapsedThisMonth = today.dayOfMonth.coerceAtLeast(1))
        }

        val sessionsByDay = sessions.groupBy { CalendarDay.fromEpochMillis(it.startTimestamp) }
        val minutesByDay = sessionsByDay.mapValues { (_, list) ->
            list.sumOf { it.durationSeconds } / 60f
        }
        val distinctDays = sessionsByDay.keys.sorted()

        val totalSessions = sessions.size
        val totalSeconds = sessions.sumOf { it.durationSeconds.toLong() }
        val avgSeconds = (totalSeconds / totalSessions).toInt()
        val hasMeditatedToday = sessionsByDay.containsKey(today)

        // Longest streak across all distinct local calendar dates
        var longest = 0
        var run = 0
        var previous: CalendarDay? = null
        for (day in distinctDays) {
            val prev = previous
            if (prev != null && prev.plusDays(1) == day) {
                run++
            } else {
                run = 1
            }
            if (run > longest) longest = run
            previous = day
        }

        // Current streak anchored at today OR yesterday so a streak is not broken mid-day
        val daySet = distinctDays.toHashSet()
        val anchor: CalendarDay? = when {
            daySet.contains(today) -> today
            daySet.contains(today.minusDays(1)) -> today.minusDays(1)
            else -> null
        }

        var current = 0
        if (anchor != null) {
            var cursor: CalendarDay = anchor
            while (daySet.contains(cursor)) {
                current++
                cursor = cursor.minusDays(1)
            }
        }

        val startOf7 = today.minusDays(6)
        val startOf30 = today.minusDays(29)
        val daysLast7 = distinctDays.count { it >= startOf7 && it <= today }
        val daysLast30 = distinctDays.count { it >= startOf30 && it <= today }
        val daysThisMonth = distinctDays.count {
            it.year == today.year && it.month == today.month && it <= today
        }

        val totalHours = totalSeconds / 3600.0
        val milestones = buildList {
            val sessionThreshold = listOf(500, 250, 100, 50, 25, 10).firstOrNull { totalSessions >= it }
            if (sessionThreshold != null) add("$sessionThreshold sessions")
            val hourThreshold = listOf(500, 250, 100, 50, 25, 10).firstOrNull { totalHours >= it }
            if (hourThreshold != null) add("$hourThreshold hours")
        }

        return MeditationStats(
            currentStreak = current,
            longestStreak = longest,
            totalSessions = totalSessions,
            totalSeconds = totalSeconds,
            averageSessionSeconds = avgSeconds,
            hasMeditatedToday = hasMeditatedToday,
            daysLast7 = daysLast7,
            daysLast30 = daysLast30,
            daysThisMonth = daysThisMonth,
            daysElapsedThisMonth = today.dayOfMonth.coerceAtLeast(1),
            unlockedMilestones = milestones,
            sessionsByDay = sessionsByDay,
            minutesByDay = minutesByDay,
        )
    }

    fun buildDailySeries(
        stats: MeditationStats,
        days: Int,
        today: CalendarDay = CalendarDay.today(),
    ): List<DailyBarPoint> {
        val dayNames = arrayOf("S", "M", "T", "W", "T", "F", "S")
        return (days - 1 downTo 0).map { offset ->
            val day = today.minusDays(offset)
            val label = if (days <= 7) {
                dayNames[day.dayOfWeekIndex()]
            } else {
                day.dayOfMonth.toString()
            }
            DailyBarPoint(
                day = day,
                minutes = stats.minutesByDay[day] ?: 0f,
                label = label,
            )
        }
    }
}
