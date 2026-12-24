package com.ridecomp.core.engine.wayback

import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.route.RoutePoint
import kotlin.math.hypot

/** The way back to the route, from the rider to where it meets the route (T27.0). At least two points. */
public data class WayBack(val points: List<TrailPoint>, val distanceM: Double)

/** Finds the way back over the roads around one place; keeps those roads for the next search. */
internal class WayBackFinder private constructor(
    private val plane: TilePlane,
    private val network: RoadNetwork,
    private val centerX: Double,
    private val centerY: Double,
    private val radiusM: Double,
) {
    /** True while the roads read are enough for a search from here. */
    fun covers(latDeg: Double, lonDeg: Double, fromRouteM: Double): Boolean {
        val moved = hypot(plane.x(lonDeg) - centerX, plane.y(latDeg) - centerY)
        return moved + radiusFor(fromRouteM) <= radiusM + COVER_SLACK_M
    }

    /** To the part of [route] after [progressM]; null when no road leads there. */
    fun find(latDeg: Double, lonDeg: Double, route: List<RoutePoint>, progressM: Double): WayPath? {
        val goal = RouteAhead(route, progressM)
        if (goal.isEmpty) return null
        val spots = network.wayFrom(
            x = plane.x(lonDeg),
            y = plane.y(latDeg),
            maxGain = WayBackConfig.ROUTE_AHEAD_M * WayBackConfig.SKIPPED_WEIGHT,
            gain = { x, y -> goal.metersAheadAt(x, y)?.times(WayBackConfig.SKIPPED_WEIGHT) },
        )
        return spots?.let { WayPath(plane, it) }
    }

    /** The next stretch of the route on the plane. */
    private inner class RouteAhead(route: List<RoutePoint>, private val progressM: Double) {
        private val points = run {
            val first = route.indexOfLast { it.cumDistanceM <= progressM }.coerceAtLeast(0)
            val last = route.indexOfFirst { it.cumDistanceM >= progressM + WayBackConfig.ROUTE_AHEAD_M }
            route.subList(first, if (last < 0) route.size else last + 1)
        }
        private val xs = DoubleArray(points.size) { plane.x(points[it].lonDeg) }
        private val ys = DoubleArray(points.size) { plane.y(points[it].latDeg) }

        private val columns = around(xs)
        private val rows = around(ys)

        val isEmpty: Boolean get() = points.size < 2

        private fun around(values: DoubleArray): ClosedFloatingPointRange<Double> {
            val from = (values.minOrNull() ?: 0.0) - WayBackConfig.ON_ROUTE_M
            val to = (values.maxOrNull() ?: 0.0) + WayBackConfig.ON_ROUTE_M
            return from..to
        }

        /** How far ahead on the route this place is; null when it is not on it. */
        fun metersAheadAt(x: Double, y: Double): Double? {
            if (x !in columns || y !in rows) return null
            var ahead: Double? = null
            for (i in 1..points.lastIndex) {
                val part = partNearest(x, y, xs[i - 1], ys[i - 1], xs[i], ys[i])
                val away = hypot(xs[i - 1] + part * (xs[i] - xs[i - 1]) - x, ys[i - 1] + part * (ys[i] - ys[i - 1]) - y)
                val along = points[i - 1].cumDistanceM + part * (points[i].cumDistanceM - points[i - 1].cumDistanceM)
                val isAhead = along >= progressM && along <= progressM + WayBackConfig.ROUTE_AHEAD_M
                // The first pass: where the route comes by twice, nothing in between is left out.
                if (away <= WayBackConfig.ON_ROUTE_M && isAhead && ahead == null) ahead = along - progressM
            }
            return ahead
        }
    }

    companion object {
        private const val COVER_SLACK_M = 400.0

        private fun radiusFor(fromRouteM: Double) = (fromRouteM + WayBackConfig.RADIUS_MARGIN_M)
            .coerceIn(WayBackConfig.MIN_RADIUS_M, WayBackConfig.MAX_RADIUS_M)

        /** Reads the roads around the rider, [fromRouteM] away from the route. CPU work and file reads. */
        fun load(latDeg: Double, lonDeg: Double, fromRouteM: Double, tiles: RoadTiles): WayBackFinder {
            val plane = TilePlane(latDeg, lonDeg)
            val x = plane.x(lonDeg)
            val y = plane.y(latDeg)
            val radiusM = radiusFor(fromRouteM)
            val pieces = plane.tilesAround(x, y, radiusM).flatMap { (tileX, tileY) ->
                tiles.tile(tileX, tileY)?.let { plane.pieces(tileX, tileY, RoadTile.roads(it)) }.orEmpty()
            }
            return WayBackFinder(plane, RoadJoiner(pieces.take(WayBackConfig.MAX_PIECES)).join(), x, y, radiusM)
        }
    }
}

/** A found way, followed by the rider. */
internal class WayPath(private val plane: TilePlane, private val spots: List<Spot>) {
    /** What is left of the way from here; null when the rider is no longer on it. */
    fun rest(latDeg: Double, lonDeg: Double): Rest? {
        val x = plane.x(lonDeg)
        val y = plane.y(latDeg)
        fun onPiece(i: Int): Spot {
            val a = spots[i - 1]
            val b = spots[i]
            val part = partNearest(x, y, a.x, a.y, b.x, b.y)
            return Spot(a.x + part * (b.x - a.x), a.y + part * (b.y - a.y))
        }
        fun away(i: Int) = onPiece(i).let { hypot(it.x - x, it.y - y) }
        return (1..spots.lastIndex).minByOrNull(::away)
            ?.takeIf { away(it) <= WayBackConfig.OFF_WAY_M }
            ?.let { restOf(listOf(onPiece(it)) + spots.drop(it)) }
    }

    private fun restOf(left: List<Spot>): Rest {
        val distanceM = left.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()
        val way = WayBack(left.map { plane.point(it.x, it.y) }, distanceM)
        return Rest(way.takeIf { distanceM > WayBackConfig.ARRIVED_M })
    }

    /** [way] is null once the rider has arrived. */
    class Rest(val way: WayBack?)
}
