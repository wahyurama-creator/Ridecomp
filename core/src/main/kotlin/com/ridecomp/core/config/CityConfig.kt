package com.ridecomp.core.config

/** Cities with their badges, read from the project's site (T39.10, D-380). */
public object CityConfig {
    /** The list with its signature on the phone. */
    public const val LIST_FILE: String = "cities.signed"

    /** Where the list is on the site; the signature covers this too. */
    public const val LIST_PATH: String = "cities/$LIST_FILE"

    /** The only list format this app reads; one of a later version is left alone. */
    public const val FORMAT: Int = 1

    /** A new city can wait a week (BAT-05). */
    public const val CHECK_INTERVAL_MS: Long = 7L * 24 * 60 * 60 * 1_000

    public const val MAX_LIST_BYTES: Int = 1_024 * 1_024
    public const val MAX_CITIES: Int = 200
    public const val MAX_SPOTS: Int = 20
    public const val MAX_NAME_CHARS: Int = 24
    public const val MAX_TEXT_CHARS: Int = 48

    /**
     * How far a track may be from the road of a climb. More than for a personal segment: a badge has no time that
     * must be exact, and GPS is worst between hills and walls.
     */
    public const val CLIMB_RADIUS_M: Double = 40.0
    public const val MIN_CLIMB_M: Double = 200.0
    public const val MAX_CLIMB_M: Double = 30_000.0

    /** Steeper on average than any road. */
    public const val MAX_GRADE_PERCENT: Double = 30.0
    public const val MAX_LINE_POINTS: Int = 400

    /** Of a place: GPS has to meet it, and it must not be a whole quarter. */
    public const val MIN_RADIUS_M: Double = 50.0
    public const val MAX_RADIUS_M: Double = 500.0

    /** Of an emblem, which is drawn in a field of 100 by 100. */
    public const val MAX_SHAPES: Int = 24
    public const val MAX_PATH_CHARS: Int = 1_500
    public const val MAX_STROKE: Float = 20f
}
