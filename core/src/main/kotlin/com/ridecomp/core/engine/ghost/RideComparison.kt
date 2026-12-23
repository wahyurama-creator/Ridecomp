package com.ridecomp.core.engine.ghost

import com.ridecomp.core.config.ComparisonConfig
import com.ridecomp.core.config.Units
import kotlin.math.floor

/** One ride over a stretch: moving time (a personal segment: elapsed), average speed and heart rate. */
public data class RidePart(val timeMs: Long, val speedMps: Double?, val heartRateBpm: Int?)

/** Both rides over the same kilometer (or mile), which ends [endM] along the route. */
public data class ComparedSplit(val endM: Double, val own: RidePart, val other: RidePart)

/** Both rides over a personal segment. */
public data class ComparedSegment(val segmentId: Long, val name: String, val own: RidePart, val other: RidePart)

/** Time difference at a place on the route; negative = this ride was faster up to there. */
public data class DeltaPoint(val alongM: Double, val deltaMs: Long)

/** This ride against another one over the stretch both rode ([own] and [other] are its totals). */
public data class RideComparison(
    val own: RidePart,
    val other: RidePart,
    val deltas: List<DeltaPoint>,
    val splits: List<ComparedSplit>,
    val segments: List<ComparedSegment> = emptyList(),
) {
    public companion object {
        /** Null when the rides have no stretch of the route in common. */
        public fun of(own: RouteTimeline, other: RouteTimeline, splitM: Double): RideComparison? {
            val fromM = maxOf(own.startM, other.startM)
            val toM = minOf(own.endM, other.endM)
            if (toM - fromM < ComparisonConfig.MIN_SPLIT_M) return null
            val stepM = (toM - fromM) / ComparisonConfig.DELTA_POINTS
            return RideComparison(
                own = own.part(fromM, toM),
                other = other.part(fromM, toM),
                deltas = (0..ComparisonConfig.DELTA_POINTS).map {
                    val alongM = fromM + it * stepM
                    DeltaPoint(alongM, own.timeMs(fromM, alongM) - other.timeMs(fromM, alongM))
                },
                splits = splitEnds(fromM, toM, splitM).zipWithNext { startM, endM ->
                    ComparedSplit(endM, own.part(startM, endM), other.part(startM, endM))
                },
            )
        }

        /** [fromM], every whole [splitM] of the route in between, [toM]. */
        private fun splitEnds(fromM: Double, toM: Double, splitM: Double): List<Double> {
            val whole = generateSequence((floor(fromM / splitM) + 1) * splitM) { it + splitM }
                .dropWhile { it < fromM + ComparisonConfig.MIN_SPLIT_M }
                .takeWhile { it <= toM - ComparisonConfig.MIN_SPLIT_M }
            return listOf(fromM) + whole + toM
        }

        private fun RouteTimeline.timeMs(fromM: Double, toM: Double) = movingMsAt(toM) - movingMsAt(fromM)

        private fun RouteTimeline.part(fromM: Double, toM: Double): RidePart {
            val timeMs = timeMs(fromM, toM)
            return RidePart(
                timeMs = timeMs,
                speedMps = if (timeMs > 0) (toM - fromM) * Units.MS_PER_SECOND / timeMs else null,
                heartRateBpm = heartRateBpm(fromM, toM),
            )
        }
    }
}
