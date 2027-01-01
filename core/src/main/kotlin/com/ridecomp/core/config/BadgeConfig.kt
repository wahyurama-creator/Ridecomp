package com.ridecomp.core.config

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
    public const val BIKE_KM: Int = 1_000

    /** Dawn and night rides. */
    public const val MOMENT_MIN_RIDE_M: Double = 5_000.0
    public const val DAWN_HOURS_BEFORE_SUNRISE: Long = 2

    /** Secret badges, in hundredths of a km as the app shows a distance. */
    public val MARATHON_HUNDREDTHS: IntRange = 4_200..4_240
    public val TWIN_TENTHS: Set<Int> = setOf(111, 222, 333)
    public const val RIDES_IN_ONE_DAY: Int = 3
}
