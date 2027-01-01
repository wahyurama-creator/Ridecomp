package com.ridecomp.core.engine.badges

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Weeks in a row with a ride, Monday to Sunday. One empty week per month is forgiven without being counted, in
 * the month of its Monday; two in a row always break the streak, and the running week cannot break it yet.
 */
public data class WeekStreak(
    val weeks: Int,
    val longest: Int,
    val isRiddenThisWeek: Boolean,
    /** The running week may stay empty. */
    val isWeekOffLeft: Boolean,
) {
    public companion object {
        public fun of(rideDates: List<LocalDate>, today: LocalDate): WeekStreak {
            val ridden = streakWeeks(rideDates)
            val last = ridden.lastOrNull() ?: return WeekStreak(0, 0, isRiddenThisWeek = false, isWeekOffLeft = false)
            val thisWeek = mondayOf(today)
            val isGoingOn = last.monday >= thisWeek || last.next(thisWeek) != null
            return WeekStreak(
                weeks = if (isGoingOn) last.weeks else 0,
                longest = ridden.maxOf { it.weeks },
                isRiddenThisWeek = ridden.any { it.monday == thisWeek },
                isWeekOffLeft = last.monday >= thisWeek.minusWeeks(1) && YearMonth.from(thisWeek) !in last.monthsOff,
            )
        }
    }
}

/** A week with a ride and the streak it reached; [monthsOff] have used their free week in this streak. */
internal data class StreakWeek(val monday: LocalDate, val weeks: Int, val monthsOff: Set<YearMonth>)

/** The weeks with a ride, oldest first. */
internal fun streakWeeks(rideDates: List<LocalDate>): List<StreakWeek> = buildList {
    rideDates.map(::mondayOf).toSortedSet().forEach { monday ->
        add(lastOrNull()?.next(monday) ?: StreakWeek(monday, 1, emptySet()))
    }
}

internal fun mondayOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** The same streak with a ride in the week of [monday], or null when it broke before. */
private fun StreakWeek.next(monday: LocalDate): StreakWeek? = when (ChronoUnit.WEEKS.between(this.monday, monday)) {
    1L -> copy(monday = monday, weeks = weeks + 1)
    2L -> YearMonth.from(monday.minusWeeks(1)).takeIf { it !in monthsOff }
        ?.let { StreakWeek(monday, weeks + 1, monthsOff + it) }
    else -> null
}
