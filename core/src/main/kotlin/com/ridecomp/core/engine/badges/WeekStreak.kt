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

/** What the reminder says of a streak whose week is still empty (T39.12). */
public data class StreakReminder(
    val weeks: Int,
    /** The month whose free week saves the streak once more; null when an empty week ends it. */
    val monthOff: YearMonth?,
    /** Until Sunday midnight; after that the reminder speaks of the wrong week. */
    val weekLeftMs: Long,
)

/** How a week went. */
public enum class WeekMark {
    RIDDEN,

    /** Empty but forgiven. */
    OFF,
    EMPTY,
}

public data class MarkedWeek(val monday: LocalDate, val mark: WeekMark)

/** The last [count] weeks up to that of [today], oldest first. */
internal fun markedWeeks(rideDates: List<LocalDate>, today: LocalDate, count: Int): List<MarkedWeek> {
    val ridden = streakWeeks(rideDates)
    val thisWeek = mondayOf(today)
    val off = buildSet {
        // A streak that grew over a gap, and the gap it can still get over this week.
        ridden.zipWithNext { a, b -> if (b.weeks > 1 && a.isGapBefore(b.monday)) add(a.monday.plusWeeks(1)) }
        val last = ridden.lastOrNull()
        if (last?.isGapBefore(thisWeek) == true && last.next(thisWeek) != null) add(thisWeek.minusWeeks(1))
    }
    val mondays = ridden.map { it.monday }.toSet()
    return (count - 1L downTo 0L).map { thisWeek.minusWeeks(it) }.map { monday ->
        MarkedWeek(
            monday,
            when (monday) {
                in mondays -> WeekMark.RIDDEN
                in off -> WeekMark.OFF
                else -> WeekMark.EMPTY
            },
        )
    }
}

private fun StreakWeek.isGapBefore(monday: LocalDate): Boolean = this.monday.plusWeeks(2) == monday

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
