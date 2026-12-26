package com.ridecomp.core.config

/** When a map counts as stuttering on this phone (T27.7, D-276). */
public object MapStutterConfig {
    /**
     * A picture that stays longer than this while the map moves is late. The same on every screen: it is what the eye
     * sees that counts, and a 120 Hz screen that shows 60 pictures a second is smooth. It lies between the steps
     * of 60, 90 and 120 Hz (17 or 22 or 25 ms, and 33 ms), so a small delay in the measuring does not change the side.
     */
    public const val LATE_FRAME_MS: Long = 28

    /** Longer without a new picture: the finger rests on a still map. Not counted. */
    public const val PAUSE_MS: Long = 500

    /** Less movement than this says nothing yet. */
    public const val MIN_MOVING_MS: Long = 10_000

    /** More late pictures than this is stutter. Emulator: Light 9%, Medium and Full 41%. */
    public const val MAX_LATE_PERCENT: Int = 25

    /** After a map opens or changes its names it is still loading. Not counted. */
    public const val SETTLE_MS: Long = 3_000
}
