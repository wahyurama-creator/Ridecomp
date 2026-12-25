package com.ridecomp.core.engine.elevation

import com.ridecomp.core.config.TerrainConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.geo.GeoMath
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.planner.PlannerConfig
import com.ridecomp.core.engine.route.ClimbDetector
import com.ridecomp.core.engine.route.RouteClimb
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.engine.route.resample
import kotlin.math.abs

/** A part of a route with one grade; null where a height is unknown. */
public data class ProfileSection(val startM: Double, val endM: Double, val gradePercent: Double?)

/** The terrain along a planned route (T31.4), counted the way rides are (T27.3): the same smoothing and hysteresis. */
public data class RouteProfile(
    /** At regular distances and at the end; heights averaged, null where unknown. */
    val points: List<RoutePoint>,
    /** Of the parts with known heights; null when there are none. */
    val ascentM: Double?,
    val climbs: List<RouteClimb>,
) {
    /** Some heights are unknown: the climb is more than [ascentM]. */
    val isPartial: Boolean = ascentM != null && points.any { it.elevationM == null }

    /** The point nearest to [distanceM] from the start. */
    public fun at(distanceM: Double): RoutePoint? {
        val found = points.binarySearch { it.cumDistanceM.compareTo(distanceM) }
        val after = if (found >= 0) found else -found - 1
        return listOfNotNull(points.getOrNull(after - 1), points.getOrNull(after))
            .minByOrNull { abs(it.cumDistanceM - distanceM) }
    }

    /** The height at [distanceM] from the start, between the two points around it. */
    public fun heightM(distanceM: Double): Double? {
        val found = points.binarySearch { it.cumDistanceM.compareTo(distanceM) }
        val next = if (found >= 0) found else -found - 1
        val before = points.getOrNull(next - 1)
        val after = points.getOrNull(next)
        val low = before?.elevationM
        val high = after?.elevationM
        return if (low == null || high == null) {
            low ?: high
        } else {
            low + (high - low) * (distanceM - before.cumDistanceM) / (after.cumDistanceM - before.cumDistanceM)
        }
    }

    /** At most [maxCount] equal parts with their grade, none shorter than 100 m unless the route is. */
    public fun sections(maxCount: Int): List<ProfileSection> {
        val lengthM = points.lastOrNull()?.cumDistanceM ?: 0.0
        if (lengthM <= 0) return emptyList()
        val count = (lengthM / PlannerConfig.MIN_SECTION_M).toInt().coerceIn(1, maxCount)
        val bounds = (0..count).mapNotNull { at(lengthM * it / count) }
        return bounds.zipWithNext { from, to ->
            val riseM = from.elevationM?.let { low -> to.elevationM?.minus(low) }
            val runM = to.cumDistanceM - from.cumDistanceM
            ProfileSection(from.cumDistanceM, to.cumDistanceM, riseM?.let { it / runM * Units.PERCENT })
        }
    }

    public companion object {
        public fun of(line: List<TrailPoint>, heights: TerrainHeights): RouteProfile {
            val samples = sample(line).map { it.copy(elevationM = heights.heightM(it.latDeg, it.lonDeg)) }
            val counter = ClimbCounter()
            val climbs = ArrayList<RouteClimb>()
            val points = samples.toMutableList()
            samples.knownRuns().forEach { run ->
                counter.startStretch()
                val smooth = samples.subList(run.first, run.last + 1).smoothed()
                smooth.forEachIndexed { i, point ->
                    points[run.first + i] = point
                    point.elevationM?.let(counter::add)
                }
                climbs += smooth.climbs()
            }
            return RouteProfile(
                points = points,
                ascentM = counter.ascentM.takeIf { points.any { it.elevationM != null } },
                climbs = climbs.mapIndexed { i, climb -> climb.copy(index = i) },
            )
        }

        private fun sample(line: List<TrailPoint>): List<RoutePoint> {
            var distanceM = 0.0
            val points = line.mapIndexed { i, at ->
                if (i >
                    0
                ) {
                    distanceM += line[i - 1].let { GeoMath.distanceM(it.latDeg, it.lonDeg, at.latDeg, at.lonDeg) }
                }
                RoutePoint(at.latDeg, at.lonDeg, elevationM = null, distanceM)
            }
            val steps = points.resample(maxOf(PlannerConfig.HEIGHT_STEP_M, distanceM / PlannerConfig.MAX_HEIGHTS))
            val end = points.lastOrNull()
            return if (end == null || steps.last().cumDistanceM >= end.cumDistanceM) steps else steps + end
        }

        /** Index ranges without an unknown height. */
        private fun List<RoutePoint>.knownRuns(): List<IntRange> {
            val runs = ArrayList<IntRange>()
            var start = 0
            for (i in 0..size) {
                if (getOrNull(i)?.elevationM != null) continue
                if (i > start) runs += start until i
                start = i + 1
            }
            return runs
        }

        /** Heights averaged over [TerrainConfig.SMOOTHING_M] around each point. */
        private fun List<RoutePoint>.smoothed(): List<RoutePoint> {
            val halfM = TerrainConfig.SMOOTHING_M / 2
            var from = 0
            var until = 0
            var sumM = 0.0
            return map { point ->
                while (until < size && this[until].cumDistanceM - point.cumDistanceM <= halfM) {
                    sumM += this[until++].elevationM ?: 0.0
                }
                while (point.cumDistanceM - this[from].cumDistanceM > halfM) sumM -= this[from++].elevationM ?: 0.0
                point.copy(elevationM = sumM / (until - from))
            }
        }

        /** The detector counts from zero, a stretch may start further on. */
        private fun List<RoutePoint>.climbs(): List<RouteClimb> {
            val startM = first().cumDistanceM
            return ClimbDetector.detect(map { it.copy(cumDistanceM = it.cumDistanceM - startM) }).map {
                it.copy(startDistanceM = it.startDistanceM + startM, endDistanceM = it.endDistanceM + startM)
            }
        }
    }
}
