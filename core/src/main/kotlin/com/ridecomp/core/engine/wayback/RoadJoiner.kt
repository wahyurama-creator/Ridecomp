package com.ridecomp.core.engine.wayback

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Finds where roads meet. Tiles hold lines only, no junctions: lines on the same level that cross are joined, ends
 * within [WayBackConfig.JOIN_END_M] of a road are joined to it, and bridges and tunnels only meet others at their ends.
 */
internal class RoadJoiner(private val pieces: List<RoadPiece>) {
    /** Points along each piece, with their place on it (0..1): a junction may lie between its ends. */
    class Stop(val part: Double, val node: Int)

    private val xs = Numbers(pieces.size * 2)
    private val ys = Numbers(pieces.size * 2)
    private var parents = IntArray(max(pieces.size * 2, 1))
    private var nodes = 0
    private val stops = arrayOfNulls<MutableList<Stop>>(pieces.size)

    fun join(): RoadNetwork {
        // Ends of piece i are the nodes 2i and 2i + 1.
        pieces.forEach { piece ->
            addNode(piece.from.x, piece.from.y)
            addNode(piece.to.x, piece.to.y)
        }
        PieceGrid(pieces).forEachPair(::meet)
        val edges = RoadNetwork.Builder(xs.toArray(), ys.toArray())
        pieces.forEachIndexed { i, piece ->
            var last = root(2 * i)
            val between = stops[i].orEmpty().sortedBy { it.part }.map { it.node }
            (between + (2 * i + 1)).forEach { node ->
                val next = root(node)
                if (next != last) edges.add(last, next, piece.direction)
                last = next
            }
        }
        return edges.build()
    }

    private fun meet(i: Int, j: Int) {
        val a = pieces[i]
        val b = pieces[j]
        if (a.level == b.level && cross(i, j)) return
        for (end in 0..1) {
            reach(i, end, j)
            reach(j, end, i)
        }
    }

    private fun cross(i: Int, j: Int): Boolean {
        val a = pieces[i]
        val b = pieces[j]
        val ax = a.to.x - a.from.x
        val ay = a.to.y - a.from.y
        val bx = b.to.x - b.from.x
        val by = b.to.y - b.from.y
        val turn = ax * by - ay * bx
        if (turn == 0.0) return false
        val onA = ((b.from.x - a.from.x) * by - (b.from.y - a.from.y) * bx) / turn
        val onB = ((b.from.x - a.from.x) * ay - (b.from.y - a.from.y) * ax) / turn
        val isCrossing = onA > 0 && onA < 1 && onB > 0 && onB < 1
        if (isCrossing) {
            val x = a.from.x + onA * ax
            val y = a.from.y + onA * ay
            unite(addStop(i, onA, x, y), addStop(j, onB, x, y))
        }
        return isCrossing
    }

    /** Joins an end of piece [i] to piece [j] when it is close enough. */
    private fun reach(i: Int, end: Int, j: Int) {
        val spot = pieces[i].end(end)
        val other = pieces[j]
        val limit = if (spot.isLineEnd) WayBackConfig.JOIN_END_M else WayBackConfig.JOIN_MIDDLE_M
        val part = partNearest(spot.x, spot.y, other.from.x, other.from.y, other.to.x, other.to.y)
        val x = other.from.x + part * (other.to.x - other.from.x)
        val y = other.from.y + part * (other.to.y - other.from.y)
        if (hypot(x - spot.x, y - spot.y) > limit) return
        val node = 2 * i + end
        val nearEnd = if (part < HALF) 0 else 1
        when {
            part == 0.0 || part == 1.0 -> if (isSameLevel(i, j) || spot.isLineEnd) unite(node, 2 * j + nearEnd)
            isSameLevel(i, j) -> unite(node, addStop(j, part, x, y))
            spot.isLineEnd && other.end(nearEnd).let { hypot(it.x - spot.x, it.y - spot.y) } <= limit ->
                unite(node, 2 * j + nearEnd)
        }
    }

    private fun isSameLevel(i: Int, j: Int) = pieces[i].level == pieces[j].level

    private fun addStop(piece: Int, part: Double, x: Double, y: Double): Int {
        val node = addNode(x, y)
        val list = stops[piece] ?: mutableListOf<Stop>().also { stops[piece] = it }
        list += Stop(part, node)
        return node
    }

    private fun addNode(x: Double, y: Double): Int {
        xs.add(x)
        ys.add(y)
        if (nodes == parents.size) parents = parents.copyOf(nodes * 2)
        parents[nodes] = nodes
        return nodes++
    }

    private fun unite(a: Int, b: Int) {
        parents[root(a)] = root(b)
    }

    private fun root(node: Int): Int {
        var at = node
        while (parents[at] != at) {
            parents[at] = parents[parents[at]]
            at = parents[at]
        }
        return at
    }

    private companion object {
        const val HALF = 0.5
    }
}

/** Place (0..1) on the line from a to b that is nearest to the point. */
@Suppress("LongParameterList") // Three points; objects for them would be made millions of times.
internal fun partNearest(x: Double, y: Double, ax: Double, ay: Double, bx: Double, by: Double): Double {
    val dx = bx - ax
    val dy = by - ay
    val squared = dx * dx + dy * dy
    return if (squared == 0.0) 0.0 else (((x - ax) * dx + (y - ay) * dy) / squared).coerceIn(0.0, 1.0)
}

/** Pieces by the squares they pass, so only neighbours are compared. */
private class PieceGrid(private val pieces: List<RoadPiece>) {
    private val left = pieces.minOfOrNull { min(it.from.x, it.to.x) } ?: 0.0
    private val top = pieces.minOfOrNull { min(it.from.y, it.to.y) } ?: 0.0
    private val columns = pieces.maxOfOrNull { cell(max(it.from.x, it.to.x) - left) }?.plus(1) ?: 0
    private val cells = HashMap<Int, MutableList<Int>>()

    private fun cell(offsetM: Double): Int = ((offsetM + 2 * WayBackConfig.JOIN_END_M) / CELL_M).toInt()

    private fun columnsOf(piece: RoadPiece): IntRange = range(piece.from.x - left, piece.to.x - left)

    private fun rowsOf(piece: RoadPiece): IntRange = range(piece.from.y - top, piece.to.y - top)

    private fun range(a: Double, b: Double): IntRange =
        cell(min(a, b) - WayBackConfig.JOIN_END_M)..cell(max(a, b) + WayBackConfig.JOIN_END_M)

    /** Every pair that shares a square, once. */
    fun forEachPair(action: (Int, Int) -> Unit) {
        val width = columns + 1
        pieces.forEachIndexed { i, piece ->
            for (row in rowsOf(piece)) {
                for (column in columnsOf(piece)) cells.getOrPut(row * width + column) { mutableListOf() } += i
            }
        }
        cells.forEach { (cell, inside) ->
            if (inside.size <= WayBackConfig.MAX_PIECES_PER_SQUARE) {
                forEachPairOf(inside) { i, j -> if (firstShared(i, j, width) == cell) action(i, j) }
            }
        }
    }

    private inline fun forEachPairOf(items: List<Int>, action: (Int, Int) -> Unit) {
        for (a in items.indices) {
            for (b in a + 1 until items.size) action(items[a], items[b])
        }
    }

    private fun firstShared(i: Int, j: Int, width: Int): Int =
        max(rowsOf(pieces[i]).first, rowsOf(pieces[j]).first) * width +
            max(columnsOf(pieces[i]).first, columnsOf(pieces[j]).first)

    private companion object {
        const val CELL_M = 30.0
    }
}

/** A growing list of plain numbers. */
internal class Numbers(capacity: Int) {
    private var values = DoubleArray(max(capacity, MIN_CAPACITY))
    private var size = 0

    fun add(value: Double) {
        if (size == values.size) values = values.copyOf(size * 2)
        values[size++] = value
    }

    fun toArray(): DoubleArray = values.copyOf(size)

    private companion object {
        const val MIN_CAPACITY = 16
    }
}
