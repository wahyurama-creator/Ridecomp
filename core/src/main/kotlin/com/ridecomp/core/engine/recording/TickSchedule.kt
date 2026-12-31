package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.Units

/** When the recorder works: once in every second of the clock, however long the work took (T38.3e). */
public object TickSchedule {
    /** The middle of the second: a tick that comes a little early or late still falls in its own second. */
    private const val OFFSET_MS = 500L

    /** Closer than this it is the same tick once more, woken up early. */
    private const val MIN_DELAY_MS = 100L

    /** Milliseconds to wait at [nowMs] for the next tick. */
    public fun delayMs(nowMs: Long): Long {
        val untilNextMs = Units.MS_PER_SECOND - (nowMs + OFFSET_MS).mod(Units.MS_PER_SECOND)
        return if (untilNextMs < MIN_DELAY_MS) untilNextMs + Units.MS_PER_SECOND else untilNextMs
    }
}
