package com.ridecomp.platform.service

import com.ridecomp.core.engine.recording.RecordingSession
import com.ridecomp.core.engine.recording.RideSetup
import com.ridecomp.core.model.Activity
import com.ridecomp.core.util.runCatchingCancellable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Reads what a ride is measured against from earlier rides: the ghost (T29.1a) and how the segment records were
 * ridden (T29.3). This runs beside the ride: a long one takes a moment and must not hold up the start, and the ride
 * goes on without what cannot be read. [whileActive] runs its block only if the session is still the current one.
 */
internal class RideReferenceLoader(
    private val deps: RecordingDependencies,
    private val whileActive: suspend (RecordingSession, (RecordingSession) -> Unit) -> Unit,
) {
    /** [recovered] is the ride as stored before a recovery, null for a new one. */
    fun load(scope: CoroutineScope, target: RecordingSession, setup: RideSetup, recovered: Activity?) {
        setup.ghostActivityId?.let { id -> scope.launch { loadGhost(id, target, setup, recovered) } }
        if (setup.segments.isNotEmpty()) scope.launch { loadSegmentPaces(target, setup) }
    }

    private suspend fun loadGhost(ghostId: Long, target: RecordingSession, setup: RideSetup, recovered: Activity?) {
        runCatchingCancellable {
            val (ghost, own) = withContext(deps.dispatchers.default) {
                deps.loadGhost(ghostId, setup.routePoints) to
                    recovered?.let { deps.loadRouteTimeline(it, setup.routePoints) }
            }
            if (ghost == null) {
                deps.logger.warn(TAG) { "Ghost deleted or not on the route; riding without it" }
            } else {
                whileActive(target) { it.attachGhost(ghost, own) }
            }
        }.onFailure { error -> deps.logger.error(TAG, error) { "Ghost not loaded; riding without it" } }
    }

    /** One by one: a segment near the start does not wait for the others, nor suffer when one cannot be read. */
    private suspend fun loadSegmentPaces(target: RecordingSession, setup: RideSetup) {
        setup.segments.forEach { live ->
            runCatchingCancellable {
                val pace = withContext(deps.dispatchers.default) { deps.loadSegmentPace(live) }
                if (pace != null) whileActive(target) { it.attachSegmentPace(live.segment.id, pace) }
            }.onFailure { error -> deps.logger.error(TAG, error) { "Segment pace not loaded; using the average" } }
        }
    }

    private companion object {
        const val TAG = "RideReferenceLoader"
    }
}
