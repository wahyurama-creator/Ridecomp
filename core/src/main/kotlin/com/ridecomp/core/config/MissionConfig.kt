package com.ridecomp.core.config

/** The weekly missions (T39.7). Targets are stored with the mission the rider picked, so these may change. */
public object MissionConfig {
    public const val OFFERS: Int = 3

    /** The weeks before the running one that make the rider's habit. */
    public const val HABIT_WEEKS: Int = 8

    /** With fewer weeks with a ride there is no habit yet, and the missions are the light ones. */
    public const val MIN_HABIT_WEEKS: Int = 2

    /** Over the habit. */
    public const val GROWTH: Double = 1.1

    public const val KM_STEP: Int = 5
    public const val ASCENT_STEP_M: Int = 50

    public val WEEK_KM: IntRange = 10..300
    public val LONGEST_KM: IntRange = 5..150
    public val RIDES: IntRange = 2..5
    public val ASCENT_M: IntRange = 100..3_000

    /** Who climbs less in a week rides on flat roads and gets no climbing mission. */
    public const val MIN_HABIT_ASCENT_M: Double = 50.0

    public const val LIGHT_WEEK_KM: Int = 15
    public const val LIGHT_LONGEST_KM: Int = 10
    public const val LIGHT_RIDES: Int = 2
}
