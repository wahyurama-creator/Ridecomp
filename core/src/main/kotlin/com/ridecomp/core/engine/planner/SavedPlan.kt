package com.ridecomp.core.engine.planner

import com.ridecomp.core.engine.elevation.RouteProfile
import com.ridecomp.core.engine.geo.GeoMath
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.route.RoutePoint

/** What it takes to edit a saved route again (T31.5): its points, and which part of the line belongs to which. */
public data class SavedPlan(val plan: RoutePlan, val legs: List<SavedLeg>)

/** Ends at point [endIndex] of the saved route, where the next one starts. */
public data class SavedLeg(val kind: LegKind, val endIndex: Int)

/** A drawn route the way it is stored: [points] with heights, [ascentM] null when no height is known. */
public data class DrawnRoute(val points: List<RoutePoint>, val ascentM: Double?, val saved: SavedPlan) {
    public val distanceM: Double get() = points.lastOrNull()?.cumDistanceM ?: 0.0

    public companion object {
        /** [route] must be complete; [profile] is of its line. */
        public fun of(plan: RoutePlan, route: PlannedRoute, profile: RouteProfile?): DrawnRoute {
            val line = LineBuilder(profile)
            val legs = route.legs.filterNotNull().map { leg ->
                leg.points.forEach(line::add)
                SavedLeg(leg.kind, line.points.lastIndex)
            }
            // The place on the road, not the tap: reopened without its map, the point stays on the line.
            val places = plan.points.zip(route.places) { point, place -> point.copy(tap = place) }
            return DrawnRoute(line.points, profile?.ascentM, SavedPlan(plan.copy(points = places), legs))
        }
    }
}

/** The legs of a saved route in [points]; null when the two do not fit, e.g. a damaged backup (SEC-IN-01). */
public fun SavedPlan.legsIn(points: List<RoutePoint>): List<RouteLeg>? {
    val count = if (plan.isLoop) plan.points.size else plan.points.size - 1
    val ends = listOf(0) + legs.map { it.endIndex }
    val isWhole = plan.points.size in 2..PlannerConfig.MAX_POINTS &&
        legs.size == count &&
        ends.zipWithNext().all { (from, to) -> from <= to } &&
        ends.last() == points.lastIndex
    if (!isWhole) return null
    return legs.mapIndexed { i, leg ->
        val part = points.subList(ends[i], leg.endIndex + 1)
        RouteLeg(
            // Two points on one place still make a line.
            points = (if (part.size == 1) part + part else part).map { TrailPoint(it.latDeg, it.lonDeg) },
            distanceM = part.last().cumDistanceM - part.first().cumDistanceM,
            kind = leg.kind,
        )
    }
}

/** Every bend of the line with its height, and heights in between where the bends are far apart. */
private class LineBuilder(private val profile: RouteProfile?) {
    val points = ArrayList<RoutePoint>()
    private var next = 0

    fun add(at: TrailPoint) {
        val last = points.lastOrNull()
        if (last != null && last.latDeg == at.latDeg && last.lonDeg == at.lonDeg) return
        val stepM = last?.let { GeoMath.distanceM(it.latDeg, it.lonDeg, at.latDeg, at.lonDeg) } ?: 0.0
        val distanceM = (last?.cumDistanceM ?: 0.0) + stepM
        if (last != null && stepM > PlannerConfig.HEIGHT_STEP_M) addHeights(last.cumDistanceM, distanceM)
        points += RoutePoint(at.latDeg, at.lonDeg, profile?.heightM(distanceM), distanceM)
    }

    private fun addHeights(fromM: Double, toM: Double) {
        val heights = profile?.points ?: return
        while (next < heights.size && heights[next].cumDistanceM <= fromM + PlannerConfig.MIN_STEP_M) next++
        while (next < heights.size && heights[next].cumDistanceM < toM - PlannerConfig.MIN_STEP_M) {
            points += heights[next++]
        }
    }
}
