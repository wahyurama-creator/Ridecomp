package com.ridecomp.core.engine.planner

import com.ridecomp.core.engine.geo.GeoMath
import com.ridecomp.core.engine.map.TrailPoint

/** A tap of the rider; it lands on a road within [snapM]. */
public data class PlanPoint(val tap: TrailPoint, val snapM: Double = PlannerConfig.MIN_TO_ROAD_M)

/**
 * What the rider drew (T31.2): the taps in order, and whether the route returns to the first one. The line follows
 * from this, see [RoutePlanner]. An edit that makes no sense gives the same plan back.
 */
public data class RoutePlan(val points: List<PlanPoint> = emptyList(), val isLoop: Boolean = false) {
    public val isFull: Boolean get() = points.size >= PlannerConfig.MAX_POINTS

    /** At the end; on a loop that is before the way home. */
    public fun add(point: PlanPoint): RoutePlan = insert(points.size, point)

    /** Ignored when the plan is full, or next to a point at the same place (a double tap). */
    public fun insert(index: Int, point: PlanPoint): RoutePlan {
        if (isFull || index !in 0..points.size) return this
        return copy(points = points.take(index) + point + points.drop(index)).takeUnless { it.touchesNeighbour(index) }
            ?: this
    }

    /** Ignored when it ends on the point before or after it. */
    public fun move(index: Int, point: PlanPoint): RoutePlan {
        if (index !in points.indices) return this
        return copy(points = points.mapIndexed { i, old -> if (i == index) point else old })
            .takeUnless { it.touchesNeighbour(index) } ?: this
    }

    public fun remove(index: Int): RoutePlan {
        if (index !in points.indices) return this
        val rest = copy(points = points.filterIndexed { i, _ -> i != index })
        // There and back: without the far end, both points left are the same place.
        val next = rest.after(index - 1)
        val joined = if (next != null && isSamePlace(rest.points.getOrNull(index - 1) ?: rest.points.last(), next)) {
            rest.copy(points = rest.points.filterIndexed { i, _ -> i != minOf(index, rest.points.lastIndex) })
        } else {
            rest
        }
        return joined.copy(isLoop = isLoop && joined.points.size > 1)
    }

    /** The other way round; a loop keeps its start. */
    public fun reversed(): RoutePlan =
        copy(points = if (isLoop) points.take(1) + points.drop(1).reversed() else points.reversed())

    /** Back to the start; a last point that is already there is not needed any more. */
    public fun closed(): RoutePlan {
        val isBack = points.size > 2 && isSamePlace(points.first(), points.last())
        return if (points.size < 2) this else RoutePlan(if (isBack) points.dropLast(1) else points, isLoop = true)
    }

    public fun opened(): RoutePlan = copy(isLoop = false)

    /** The point after [index]; -1 stands for the last one. Null when nothing follows. */
    private fun after(index: Int): PlanPoint? = when {
        points.size < 2 -> null
        index in 0 until points.lastIndex -> points[index + 1]
        isLoop -> points.first()
        else -> null
    }

    private fun touchesNeighbour(index: Int): Boolean {
        val before = points.getOrNull(index - 1) ?: points.last().takeIf { isLoop }
        return listOfNotNull(before, after(index)).any { isSamePlace(it, points[index]) }
    }

    private fun isSamePlace(a: PlanPoint, b: PlanPoint): Boolean =
        GeoMath.distanceM(a.tap.latDeg, a.tap.lonDeg, b.tap.latDeg, b.tap.lonDeg) < PlannerConfig.MIN_GAP_M
}

/** The plan with the way back to earlier ones. */
public data class PlanHistory(val plan: RoutePlan = RoutePlan(), private val past: List<RoutePlan> = emptyList()) {
    public val canUndo: Boolean get() = past.isNotEmpty()

    /** An edit that changed nothing is no step. */
    public fun edit(change: (RoutePlan) -> RoutePlan): PlanHistory {
        val next = change(plan)
        return if (next == plan) this else PlanHistory(next, (past + plan).takeLast(PlannerConfig.MAX_UNDO))
    }

    public fun undo(): PlanHistory = if (canUndo) PlanHistory(past.last(), past.dropLast(1)) else this
}
