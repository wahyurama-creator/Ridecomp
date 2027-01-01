package com.ridecomp.core.engine.badges

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** Weeks from Monday to Sunday; 2026-12-07 is a Monday. */
class WeekStreakTest {
    private fun streak(today: String, vararg rides: String): WeekStreak =
        WeekStreak.of(rides.map(LocalDate::parse), LocalDate.parse(today))

    private fun weeks(today: String, vararg rides: String): Int = streak(today, *rides).weeks

    @Test
    fun `no rides is no streak`() {
        assertEquals(WeekStreak(0, 0, isRiddenThisWeek = false, isWeekOffLeft = false), streak("2026-12-09"))
    }

    @Test
    fun `a week runs from Monday to Sunday and counts once`() {
        assertEquals(1, weeks("2026-12-13", "2026-12-07", "2026-12-09", "2026-12-13"))
        assertEquals(2, weeks("2026-12-14", "2026-12-13", "2026-12-14"))
    }

    @Test
    fun `the running week cannot break the streak`() {
        val streak = streak("2026-12-20", "2026-12-08")

        assertEquals(1, streak.weeks)
        assertEquals(false, streak.isRiddenThisWeek)
        assertEquals(true, streak.isWeekOffLeft)
    }

    @Test
    fun `one empty week a month is forgiven without being counted`() {
        // Empty: the week of 14 December.
        assertEquals(2, weeks("2026-12-22", "2026-12-08", "2026-12-22"))
        assertEquals(1, weeks("2026-12-22", "2026-12-08"))
    }

    @Test
    fun `a second empty week in the same month breaks it`() {
        // Empty: 7 and 21 December.
        assertEquals(1, weeks("2026-12-29", "2026-12-01", "2026-12-15", "2026-12-29"))
        assertEquals(0, weeks("2026-12-29", "2026-12-01", "2026-12-15"))
    }

    @Test
    fun `the month of an empty week is that of its Monday`() {
        // Empty: 30 November (a Monday) and 14 December.
        assertEquals(3, weeks("2026-12-22", "2026-11-24", "2026-12-08", "2026-12-22"))
    }

    @Test
    fun `two empty weeks in a row always break it`() {
        // Empty: 28 December and 4 January, one in each month.
        assertEquals(1, weeks("2027-01-12", "2026-12-22", "2027-01-12"))
        assertEquals(0, weeks("2027-01-12", "2026-12-22"))
    }

    @Test
    fun `a new year does not break it`() {
        assertEquals(3, weeks("2027-01-05", "2026-12-24", "2026-12-31", "2027-01-05"))
    }

    @Test
    fun `a broken streak starts again with its week off`() {
        // Empty: 7 and 14 December broke it, 28 December is forgiven again.
        assertEquals(2, weeks("2027-01-05", "2026-12-01", "2026-12-22", "2027-01-05"))
    }

    @Test
    fun `the week off of this month is gone once used`() {
        assertEquals(false, streak("2026-12-22", "2026-12-08", "2026-12-22").isWeekOffLeft)
        // Empty: 28 December. January has its own, but an empty week right after would be the second in a row.
        assertEquals(false, streak("2027-01-05", "2026-12-22").isWeekOffLeft)
        assertEquals(true, streak("2027-01-05", "2026-12-22", "2027-01-05").isWeekOffLeft)
    }

    @Test
    fun `the longest streak stays after it broke`() {
        val streak = streak("2027-02-01", "2026-12-01", "2026-12-08", "2026-12-15", "2027-02-01")

        assertEquals(1, streak.weeks)
        assertEquals(3, streak.longest)
    }

    @Test
    fun `a ride dated after today keeps the streak`() {
        assertEquals(2, weeks("2026-12-09", "2026-12-08", "2026-12-16"))
    }

    private fun marks(today: String, vararg rides: String): String =
        markedWeeks(rides.map(LocalDate::parse), LocalDate.parse(today), 5).joinToString("") { it.mark.name.take(1) }

    @Test
    fun `the last weeks end with the running one`() {
        val weeks = markedWeeks(emptyList(), LocalDate.parse("2026-12-09"), 2)

        assertEquals(listOf("2026-11-30", "2026-12-07").map(LocalDate::parse), weeks.map { it.monday })
        assertEquals("EEEEE", marks("2026-12-09"))
    }

    @Test
    fun `a forgiven week is marked, one that broke the streak is not`() {
        // Empty: 30 November between two rides, forgiven.
        assertEquals("EEROR", marks("2026-12-09", "2026-11-25", "2026-12-08"))
        // Empty: 23 and 30 November, two in a row.
        assertEquals("RREEE", marks("2026-12-09", "2026-11-11", "2026-11-18"))
    }

    @Test
    fun `the week before the running one is forgiven while the streak can go on`() {
        assertEquals("EEROE", marks("2026-12-09", "2026-11-25"))
        // The ride of the running week ends the doubt.
        assertEquals("EEROR", marks("2026-12-09", "2026-11-25", "2026-12-07"))
    }
}
