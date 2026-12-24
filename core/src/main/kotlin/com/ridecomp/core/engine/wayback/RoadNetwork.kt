package com.ridecomp.core.engine.wayback

import java.util.PriorityQueue
import kotlin.math.hypot

/** Roads as nodes and one-way edges; built by [RoadJoiner]. Positions are meters on the [TilePlane]. */
internal class RoadNetwork private constructor(
    private val xs: DoubleArray,
    private val ys: DoubleArray,
    private val edges: List<Edge>,
) {
    class Edge(val from: Int, val to: Int, val lengthM: Double)

    /** Edges leaving a node, chained: [firstEdge] of the node, then [nextEdge] of the edge; -1 ends. */
    private val firstEdge = IntArray(xs.size) { NONE }
    private val nextEdge = IntArray(edges.size) { NONE }

    init {
        edges.forEachIndexed { index, edge ->
            nextEdge[index] = firstEdge[edge.from]
            firstEdge[edge.from] = index
        }
    }

    /**
     * The cheapest way from the road nearest to ([x], [y]). [gain] tells how much a node is worth as the goal, at
     * most [maxGain]; null when it is no goal. The points start on that road and end at the goal; null when no
     * road is near or no goal can be reached.
     */
    fun wayFrom(x: Double, y: Double, maxGain: Double, gain: (x: Double, y: Double) -> Double?): List<Spot>? {
        val search = Search()
        val start = search.startNear(x, y) ?: return null
        var best = NONE
        var bestCost = Double.MAX_VALUE
        var node = search.next()
        // Farther nodes cannot win any more once even the highest gain would not make up for the distance.
        while (node != NONE && search.distances[node] - maxGain < bestCost) {
            if (firstEdge[node] != NONE || search.previous[node] != NONE) {
                val cost = gain(xs[node], ys[node])?.let { search.distances[node] - it }
                if (cost != null && cost < bestCost) {
                    bestCost = cost
                    best = node
                }
            }
            search.leave(node)
            node = search.next()
        }
        return if (best == NONE) null else listOf(start) + search.pathTo(best)
    }

    /** One run of Dijkstra's algorithm. */
    private inner class Search {
        val distances = DoubleArray(xs.size) { Double.MAX_VALUE }
        val previous = IntArray(xs.size) { NONE }
        private val isDone = BooleanArray(xs.size)
        private val queue = PriorityQueue<Reached>()

        fun startNear(x: Double, y: Double): Spot? {
            fun distance(edge: Edge): Double {
                val part = partOf(edge, x, y)
                return hypot(xAt(edge, part) - x, yAt(edge, part) - y)
            }
            val nearest = edges.minByOrNull(::distance)?.takeIf { distance(it) <= WayBackConfig.MAX_TO_ROAD_M }
                ?: return null
            val distanceM = distance(nearest)
            // Both directions of the road, or both roads at a junction.
            edges.filter { distance(it) <= distanceM + SAME_ROAD_M }.forEach { edge ->
                reach(edge.to, NONE, (1 - partOf(edge, x, y)) * edge.lengthM)
            }
            return partOf(nearest, x, y).let { Spot(xAt(nearest, it), yAt(nearest, it)) }
        }

        fun next(): Int {
            var reached = queue.poll()
            while (reached != null && isDone[reached.node]) reached = queue.poll()
            return reached?.node?.also { isDone[it] = true } ?: NONE
        }

        fun leave(node: Int) {
            var index = firstEdge[node]
            while (index != NONE) {
                reach(edges[index].to, node, distances[node] + edges[index].lengthM)
                index = nextEdge[index]
            }
        }

        fun pathTo(goal: Int): List<Spot> = generateSequence(goal) { previous[it].takeIf { node -> node != NONE } }
            .map { Spot(xs[it], ys[it]) }
            .toList()
            .asReversed()

        private fun reach(node: Int, from: Int, distanceM: Double) {
            if (distanceM >= distances[node]) return
            distances[node] = distanceM
            previous[node] = from
            queue += Reached(node, distanceM)
        }
    }

    private class Reached(val node: Int, val distanceM: Double) : Comparable<Reached> {
        override fun compareTo(other: Reached): Int = distanceM.compareTo(other.distanceM)
    }

    private fun partOf(edge: Edge, x: Double, y: Double) =
        partNearest(x, y, xs[edge.from], ys[edge.from], xs[edge.to], ys[edge.to])

    private fun xAt(edge: Edge, part: Double) = xs[edge.from] + part * (xs[edge.to] - xs[edge.from])

    private fun yAt(edge: Edge, part: Double) = ys[edge.from] + part * (ys[edge.to] - ys[edge.from])

    class Builder(private val xs: DoubleArray, private val ys: DoubleArray) {
        private val edges = ArrayList<Edge>()

        fun add(from: Int, to: Int, direction: RoadDirection) {
            val lengthM = hypot(xs[to] - xs[from], ys[to] - ys[from])
            if (direction != RoadDirection.BACKWARD) edges += Edge(from, to, lengthM)
            if (direction != RoadDirection.FORWARD) edges += Edge(to, from, lengthM)
        }

        fun build() = RoadNetwork(xs, ys, edges)
    }

    private companion object {
        const val NONE = -1
        const val SAME_ROAD_M = 0.5
    }
}
