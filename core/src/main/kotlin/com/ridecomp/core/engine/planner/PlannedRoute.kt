package com.ridecomp.core.engine.planner

import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.route.GpxLimits
import com.ridecomp.core.engine.wayback.TilePlane
import com.ridecomp.core.engine.wayback.partNearest
import kotlin.math.hypot

/** What a tap on the map means. */
public sealed interface TapTarget {
    public data class Point(val index: Int) : TapTarget

    /** On the line; a new point goes to [insertAt] in the plan, at [at]. */
    public data class Line(val insertAt: Int, val at: TrailPoint) : TapTarget

    public data object Ground : TapTarget
}

/** A [RoutePlan] on the roads, as far as it is known. */
public data class PlannedRoute(
    /** Where the taps landed. */
    val places: List<TrailPoint>,
    /** From each place to the next, on a loop also back to the first; null = still searched. */
    val legs: List<RouteLeg?>,
) {
    public val isComplete: Boolean get() = legs.all { it != null }

    /** Of the legs that are known. */
    public val distanceM: Double get() = legs.sumOf { it?.distanceM ?: 0.0 }

    /** More than a route may have (the GPX limit). */
    public val isTooLong: Boolean get() = legs.sumOf { it?.points?.size ?: 0 } > GpxLimits.MAX_POINTS

    public val canSave: Boolean get() = isComplete && !isTooLong && distanceM > 0

    /** The whole line, without the places where two legs meet twice. */
    public fun line(): List<TrailPoint> {
        val line = ArrayList<TrailPoint>()
        legs.forEach { leg -> leg?.points?.forEach { if (line.lastOrNull() != it) line += it } }
        return line
    }

    /**
     * What lies within [radiusM] of a tap: the nearest point, else the nearest line. Where the route passes twice, the
     * first pass counts.
     */
    public fun targetAt(tap: TrailPoint, radiusM: Double): TapTarget {
        val plane = TilePlane(tap.latDeg, tap.lonDeg)
        val x = plane.x(tap.lonDeg)
        val y = plane.y(tap.latDeg)
        val point = places.withIndex().map { (i, it) -> i to hypot(plane.x(it.lonDeg) - x, plane.y(it.latDeg) - y) }
            .filter { it.second <= radiusM }.minByOrNull { it.second }
        if (point != null) return TapTarget.Point(point.first)

        val passes = legs.indices.map { nearestOn(it, plane, x, y) }
        val nearestM = passes.minOfOrNull { it.awayM } ?: Double.MAX_VALUE
        val first = passes.indexOfFirst { it.awayM <= nearestM + PlannerConfig.SAME_LINE_M }
        return if (nearestM <= radiusM) TapTarget.Line(first + 1, passes[first].at) else TapTarget.Ground
    }

    private class Pass(val at: TrailPoint, val awayM: Double)

    /** A leg still searched is drawn straight, and tapped that way too. */
    private fun nearestOn(leg: Int, plane: TilePlane, x: Double, y: Double): Pass {
        val points = legs[leg]?.points ?: listOf(places[leg], places[(leg + 1) % places.size])
        return points.zipWithNext { a, b ->
            val ax = plane.x(a.lonDeg)
            val ay = plane.y(a.latDeg)
            val bx = plane.x(b.lonDeg)
            val by = plane.y(b.latDeg)
            val part = partNearest(x, y, ax, ay, bx, by)
            val atX = ax + part * (bx - ax)
            val atY = ay + part * (by - ay)
            Pass(plane.point(atX, atY), hypot(atX - x, atY - y))
        }.minBy { it.awayM }
    }
}
