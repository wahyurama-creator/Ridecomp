package com.ridecomp.core.config

import java.time.DayOfWeek
import java.time.LocalTime

/** Targets of the badges (Phase 39 plan). Each is part of a stored badge id: add targets, never change one. */
public object BadgeConfig {
    /** A ride counts from here on, by distance or by moving time, so a recording started by accident does not. */
    public const val MIN_RIDE_M: Double = 1_000.0
    public const val MIN_RIDE_MOVING_S: Long = 600

    public val LONGEST_RIDE_KM: List<Int> = listOf(10, 25, 50, 100, 150, 200)

    /** Monas, Bromo, Semeru, Puncak Jaya and Everest. */
    public val TOTAL_ASCENT_M: List<Int> = listOf(132, 2_329, 3_676, 4_884, 8_849)
    public val RIDE_COUNT: List<Int> = listOf(1, 10, 50, 100, 250, 500)
    public val STREAK_WEEKS: List<Int> = listOf(4, 12, 26, 52)
    public val MISSIONS: List<Int> = listOf(1, 5, 10, 25, 50)
    public const val BIKE_KM: Int = 1_000

    /** From which target a badge is silver, then gold; below the first it is bronze. */
    public val LONGEST_RIDE_TIERS: Pair<Int, Int> = 50 to 150
    public val TOTAL_ASCENT_TIERS: Pair<Int, Int> = 3_676 to 8_849
    public val RIDE_COUNT_TIERS: Pair<Int, Int> = 50 to 250
    public val STREAK_TIERS: Pair<Int, Int> = 12 to 52
    public val MISSION_TIERS: Pair<Int, Int> = 10 to 50

    /** From this much of a target on it is shown as nearly there. */
    public const val ALMOST_THERE_SHARE: Double = 0.7

    /** New badges up to this many are opened one by one, more of them together. */
    public const val OPENED_ONE_BY_ONE: Int = 3

    /** Weeks on the Badge page, the running one last. */
    public const val RECENT_WEEKS: Int = 7

    /** The streak reminder: when there is still a day and a half to ride (D-395). */
    public val REMINDER_DAY: DayOfWeek = DayOfWeek.SATURDAY
    public val REMINDER_TIME: LocalTime = LocalTime.of(16, 0)

    /** A reminder that comes up during a ride waits this long and looks again: the ride may not count in the end. */
    public const val REMINDER_RETRY_MS: Long = 3_600_000

    /** A shorter streak is no loss yet. */
    public const val REMINDER_MIN_WEEKS: Int = 2

    /** Dawn and night rides. */
    public const val MOMENT_MIN_RIDE_M: Double = 5_000.0
    public const val DAWN_HOURS_BEFORE_SUNRISE: Long = 2

    /** Secret badges, in hundredths of a km as the app shows a distance. */
    public val MARATHON_HUNDREDTHS: IntRange = 4_200..4_240
    public val TWIN_TENTHS: Set<Int> = setOf(111, 222, 333)
    public const val RIDES_IN_ONE_DAY: Int = 3
}
