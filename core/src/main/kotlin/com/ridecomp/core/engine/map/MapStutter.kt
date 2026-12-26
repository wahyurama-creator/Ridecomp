package com.ridecomp.core.engine.map

import com.ridecomp.core.config.MapStutterConfig

/** How a map moved: for how long, in how many pictures, and how many of those came late (T27.7). */
public data class MapMotion(val movingMs: Long, val frames: Int, val lateFrames: Int) {
    public operator fun plus(other: MapMotion): MapMotion =
        MapMotion(movingMs + other.movingMs, frames + other.frames, lateFrames + other.lateFrames)
}

/** Decides what is stutter and what to offer then (D-276). */
public object MapStutterRule {
    private const val PERCENT = 100L

    public fun isStutter(motion: MapMotion): Boolean = motion.movingMs >= MapStutterConfig.MIN_MOVING_MS &&
        motion.lateFrames * PERCENT > motion.frames.toLong() * MapStutterConfig.MAX_LATE_PERCENT

    /** The lighter level to offer. Medium and full weigh the same. Null: nothing is lighter. */
    public fun lighterThan(detail: MapDetail): MapDetail? = when (detail) {
        MapDetail.FULL, MapDetail.MEDIUM -> MapDetail.LIGHT
        MapDetail.LIGHT -> MapDetail.OFF
        MapDetail.OFF -> null
    }
}

/** Counts the pictures of one open map while it moves. One thread, and nothing is created per picture. */
public class MapFrameMeter(private val onMoved: (MapMotion) -> Unit) {
    private var isMoving = false

    /** Whether [lastNanos] is a picture of this movement. Not a `Long?`: that would create an object per picture. */
    private var hasLast = false
    private var lastNanos = 0L

    /** How far the pictures are behind a smooth map. Below zero: already counted as part of a late picture. */
    private var lagNanos = 0L
    private var movingNanos = 0L
    private var frames = 0
    private var lateFrames = 0

    public fun moveStarted() {
        isMoving = true
    }

    /** [atNanos] is any clock that only runs forward. */
    public fun frameDrawn(atNanos: Long) {
        if (!isMoving) return
        val waited = atNanos - lastNanos
        val isCounted = hasLast && waited <= PAUSE_NANOS
        hasLast = true
        lastNanos = atNanos
        if (!isCounted) {
            lagNanos = 0
            return
        }
        movingNanos += waited
        frames++
        // A picture that comes early makes up for a delay, but is no credit for later.
        lagNanos = maxOf(lagNanos + waited - SMOOTH_NANOS, minOf(lagNanos, 0))
        if (lagNanos > MAX_LAG_NANOS) {
            lateFrames++
            // However long the wait was: one late picture.
            lagNanos = minOf(lagNanos - SMOOTH_NANOS, 0)
        }
    }

    public fun moveEnded() {
        isMoving = false
        hasLast = false
        if (frames == 0) return
        val motion = MapMotion(movingNanos / NANOS_PER_MS, frames, lateFrames)
        movingNanos = 0
        frames = 0
        lateFrames = 0
        onMoved(motion)
    }

    private companion object {
        const val NANOS_PER_MS = 1_000_000L
        const val SMOOTH_NANOS = 1_000 * NANOS_PER_MS / MapStutterConfig.SMOOTH_FPS
        const val MAX_LAG_NANOS = MapStutterConfig.LATE_FRAME_MS * NANOS_PER_MS - SMOOTH_NANOS
        const val PAUSE_NANOS = MapStutterConfig.PAUSE_MS * NANOS_PER_MS
    }
}

/** Adds up how the maps moved, per level. One thread. */
public class MapStutterMeter {
    private val totals = mutableMapOf<MapDetail, MapMotion>()

    /** True when the movement of [detail] so far is stutter; counting then starts over. */
    public fun add(detail: MapDetail, motion: MapMotion): Boolean {
        val total = totals[detail]?.plus(motion) ?: motion
        val isStutter = MapStutterRule.isStutter(total)
        if (isStutter || total.movingMs >= MapStutterConfig.WINDOW_MS) {
            totals.remove(detail)
        } else {
            totals[detail] = total
        }
        return isStutter
    }
}

/** What is remembered about stutter on this phone. */
public data class MapStutter(
    /** Levels that stuttered. Stays: the phone does not get faster. */
    val seen: Set<MapDetail> = emptySet(),
    /** The level a lighter one is offered for, until the rider answers. */
    val asking: MapDetail? = null,
    /** The level the rider keeps although it stutters. */
    val kept: MapDetail? = null,
) {
    public fun found(detail: MapDetail): MapStutter {
        val isNews = detail != kept && MapStutterRule.lighterThan(detail) != null
        return copy(seen = seen + detail, asking = if (isNews) detail else asking)
    }

    public fun keep(detail: MapDetail): MapStutter = copy(asking = null, kept = detail)

    /** The rider chose [detail]; null when it is not known which level that gives. */
    public fun chose(detail: MapDetail?): MapStutter =
        copy(asking = asking.takeIf { it == detail }, kept = kept.takeIf { it == detail })

    /** Whether to ask before [detail] is chosen again. Never for the lightest: there is nothing better to choose. */
    public fun isWorthAsking(detail: MapDetail): Boolean = detail in seen && MapStutterRule.lighterThan(detail) != null
}

/** Go from [from] to the lighter [to]? */
public data class MapStutterOffer(val from: MapDetail, val to: MapDetail)
