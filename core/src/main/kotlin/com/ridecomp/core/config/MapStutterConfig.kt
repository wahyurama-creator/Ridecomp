package com.ridecomp.core.config

/** When a map counts as stuttering on this phone (T27.7, D-276). */
public object MapStutterConfig {
    /** A smooth map, on every screen: a 120 Hz screen that shows 60 pictures a second is smooth too. */
    public const val SMOOTH_FPS: Long = 60

    /**
     * One picture that stays longer than this is late: between one (17 ms) and two (33 ms) pictures of a smooth map.
     * Shorter delays add up: at 45 pictures a second no wait is longer than 23 ms, yet one picture in three is late.
     */
    public const val LATE_FRAME_MS: Long = 28

    /** Longer without a new picture: the finger rests on a still map. Not counted. */
    public const val PAUSE_MS: Long = 500

    /** Less movement than this says nothing yet. */
    public const val MIN_MOVING_MS: Long = 10_000

    /** After this much movement without a finding the counting starts over: a calm hour must not hide a slow city. */
    public const val WINDOW_MS: Long = 30_000

    /** More late pictures than this is stutter. Emulator: Light 4-9%, Medium and Full 34-42%. */
    public const val MAX_LATE_PERCENT: Int = 25

    /** After a map opens or changes its names it is still loading. Not counted. */
    public const val SETTLE_MS: Long = 3_000
}
