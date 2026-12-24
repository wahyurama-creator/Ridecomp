package com.ridecomp.core.engine.wayback

import kotlin.math.max
import kotlin.math.min

/** A straight piece of road, in meters on the [TilePlane]. */
internal class RoadPiece(val from: Spot, val to: Spot, val level: Int, val direction: RoadDirection) {
    /** End [index] (0 = [from], 1 = [to]) of this piece. */
    fun end(index: Int): Spot = if (index == 0) from else to
}

/** A position on the plane; [isLineEnd]: the road's line starts or stops here. */
internal class Spot(val x: Double, val y: Double, val isLineEnd: Boolean = false)

/** The pieces of a tile's roads inside the tile: neighbours draw a little over each other's edge. */
internal fun TilePlane.pieces(tileX: Int, tileY: Int, roads: List<RoadLine>): List<RoadPiece> = roads.flatMap { road ->
    (1..road.xs.lastIndex).mapNotNull { i ->
        clipToTile(road, i)?.let { (start, stop) ->
            fun spot(part: Double, isLineEnd: Boolean) = Spot(
                x = xInTile(tileX, road.xs[i - 1] + part * (road.xs[i] - road.xs[i - 1])),
                y = yInTile(tileY, road.ys[i - 1] + part * (road.ys[i] - road.ys[i - 1])),
                isLineEnd = isLineEnd,
            )
            RoadPiece(
                from = spot(start, isLineEnd = i == 1 && start == 0.0),
                to = spot(stop, isLineEnd = i == road.xs.lastIndex && stop == 1.0),
                level = road.level,
                direction = road.direction,
            )
        }
    }
}

/** Part of the line to point [i] of [road] that lies in the tile (Liang–Barsky); null when none does. */
private fun clipToTile(road: RoadLine, i: Int): Pair<Double, Double>? {
    val dx = road.xs[i] - road.xs[i - 1]
    val dy = road.ys[i] - road.ys[i - 1]
    var start = 0.0
    var stop = 1.0
    fun cut(step: Double, room: Double) {
        when {
            step < 0 -> start = max(start, room / step)
            step > 0 -> stop = min(stop, room / step)
            room < 0 -> stop = -1.0
        }
    }
    cut(-dx, road.xs[i - 1])
    cut(dx, 1 - road.xs[i - 1])
    cut(-dy, road.ys[i - 1])
    cut(dy, 1 - road.ys[i - 1])
    return if (start < stop) start to stop else null
}
