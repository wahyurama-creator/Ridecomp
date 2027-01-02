package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.RecordingConfig

/** One second of a ride that may turn out not to be ridden; [record] is null when the second was stored already. */
internal class OpenSecond(val timeMs: Long, val sensors: SensorSecond, val record: RecordedSecond?)

/**
 * Seconds that wait until it is clear whether they were ridden (T38.3e). Nearly still, they may be the start of an
 * automatic pause; during that pause, moving again may be a false start. Bounded (MEM-01).
 */
internal class OpenSeconds {
    private val waiting = ArrayDeque<OpenSecond>()

    /** Adds a second. Returns the oldest one when it cannot wait any longer. */
    fun add(second: OpenSecond): OpenSecond? {
        waiting.addLast(second)
        return if (waiting.size > RecordingConfig.MAX_OPEN_SECONDS) waiting.removeFirst() else null
    }

    /** Takes out the seconds up to [untilMs]: these were ridden. */
    fun ridden(untilMs: Long = Long.MAX_VALUE): List<OpenSecond> {
        val ridden = waiting.takeWhile { it.timeMs <= untilMs }
        repeat(ridden.size) { waiting.removeFirst() }
        return ridden
    }

    /** The rider stood still: none of them counts. */
    fun drop(): Unit = waiting.clear()
}
