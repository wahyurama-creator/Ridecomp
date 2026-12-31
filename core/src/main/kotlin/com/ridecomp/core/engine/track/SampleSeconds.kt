package com.ridecomp.core.engine.track

import com.ridecomp.core.config.RecordingConfig
import com.ridecomp.core.config.Units

/**
 * How many seconds each stored sample stands for: those since the one before, so the seconds a busy phone did not
 * store count too (T38.3e). After a pause or a longer gap it is only its own second.
 */
public class SampleSeconds {
    private var lastMs: Long? = null

    /** Seconds of the sample at [timeMs]; call once per sample, in time order. */
    public fun next(timeMs: Long): Long {
        val gapMs = lastMs?.let { timeMs - it } ?: 0L
        lastMs = timeMs
        return if (gapMs in 1..RecordingConfig.MAX_TICK_INTERVAL_MS) gapMs / Units.MS_PER_SECOND else 1L
    }
}
