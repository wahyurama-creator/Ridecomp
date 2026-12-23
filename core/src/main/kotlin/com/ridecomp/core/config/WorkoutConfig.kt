package com.ridecomp.core.config

/** Limits of a structured workout (T23.1, D-191–D-193). */
public object WorkoutConfig {
    public const val MAX_NAME_LENGTH: Int = 60

    /** Steps after repeat blocks are expanded. */
    public const val MAX_STEPS: Int = 50

    public const val MAX_REPEAT: Int = 20

    /** Power zones a step can target: Z1..Z6 (Z7 has no upper bound). */
    public const val MAX_POWER_TARGET_ZONE: Int = 6

    /** The "next step" warning comes this long before a step ends (T23.3a). */
    public const val STEP_WARNING_MS: Long = 10L * Units.MS_PER_SECOND

    /** A step or a workout with at least this share of its time in the target counts as ridden as planned (T23.4). */
    public const val ON_TARGET_PERCENT: Int = 75

    /** HR zones Z1..Z5. */
    public const val MAX_HEART_RATE_ZONE: Int = 5

    /** First zone chip offered for a power target (Z1 is coasting, 8.3 of the mockup). */
    public const val MIN_POWER_TARGET_ZONE: Int = 2

    public const val MAX_STEP_DURATION_S: Long = 24 * Units.SECONDS_PER_HOUR
    public const val MAX_STEP_DISTANCE_M: Double = 1_000_000.0
    public const val MAX_HEART_RATE_BPM: Int = 250
    public const val MAX_POWER_W: Int = 3_000
    public const val MAX_CADENCE_RPM: Int = 250
    public const val MAX_SPEED_MPS: Double = 40.0
}

/** What "+ Step" and "+ Repeat block" start with in the editor (T23.2b). */
public object WorkoutDefaults {
    public const val STEP_DURATION_S: Long = 5 * Units.SECONDS_PER_MINUTE
    public const val RECOVERY_DURATION_S: Long = 2 * Units.SECONDS_PER_MINUTE
    public const val REPEAT_COUNT: Int = 2
}

/** Durations and targets of the built-in workout templates (D-193). */
public object BuiltInWorkoutConfig {
    public const val WARMUP_MIN: Int = 15
    public const val VO2_REPEATS: Int = 4
    public const val VO2_WORK_MIN: Int = 4
    public const val VO2_RECOVERY_MIN: Int = 4
    public const val VO2_COOLDOWN_MIN: Int = 8
    public const val VO2_HR_ZONE: Int = 4
    public const val EASY_HR_ZONE: Int = 2

    public const val SWEET_SPOT_REPEATS: Int = 3
    public const val SWEET_SPOT_WORK_MIN: Int = 10
    public const val SWEET_SPOT_RECOVERY_MIN: Int = 5
    public const val SWEET_SPOT_COOLDOWN_MIN: Int = 5
    public const val SWEET_SPOT_LOW_PERCENT_FTP: Double = 88.0
    public const val SWEET_SPOT_HIGH_PERCENT_FTP: Double = 94.0

    public const val CADENCE_WARMUP_MIN: Int = 10
    public const val CADENCE_REPEATS: Int = 6
    public const val CADENCE_WORK_MIN: Int = 1
    public const val CADENCE_RECOVERY_MIN: Int = 1
    public const val CADENCE_COOLDOWN_MIN: Int = 18
    public const val CADENCE_FAST_MIN_RPM: Int = 100
    public const val CADENCE_FAST_MAX_RPM: Int = 110
    public const val CADENCE_EASY_MIN_RPM: Int = 85
    public const val CADENCE_EASY_MAX_RPM: Int = 95
}
