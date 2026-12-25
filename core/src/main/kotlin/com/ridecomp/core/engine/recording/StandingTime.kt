package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.Units
import com.ridecomp.core.model.RideEvent
import com.ridecomp.core.model.RideEventType

private val PAUSED = setOf(RideEventType.AUTO_PAUSE, RideEventType.PAUSE)
private val RESUMED = setOf(RideEventType.AUTO_RESUME, RideEventType.RESUME)

/**
 * Seconds recorded before the auto-pause found out that the rider stood still: its event carries the moment
 * they stopped, and the ride clock takes these seconds back. [events] in time order.
 */
internal fun standingSeconds(events: List<RideEvent>): List<LongRange> = events.mapIndexedNotNull { index, event ->
    if (event.type != RideEventType.AUTO_PAUSE) return@mapIndexedNotNull null
    // Only a riding ride can be paused (again): what comes after belongs to a later stop.
    val later = events.drop(index + 1).takeWhile { it.type !in PAUSED }
    // A ride recovered after a crash goes on without a resume, only with a gap. The gap of a stall within the
    // auto-pause delay is not one: a resume follows it.
    val resumed = later.firstOrNull { it.type in RESUMED } ?: later.firstOrNull { it.type == RideEventType.GAP }
    val first = event.timeMs / Units.MS_PER_SECOND + 1
    first..<(resumed?.timeMs?.div(Units.MS_PER_SECOND) ?: Long.MAX_VALUE)
}
