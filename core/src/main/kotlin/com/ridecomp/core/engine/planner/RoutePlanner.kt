package com.ridecomp.core.engine.planner

import com.ridecomp.core.engine.map.TrailPoint

/**
 * Turns a [RoutePlan] into a line (T31.2). Everything found is kept by what it was found for, so a late answer never
 * replaces a newer one, and undo costs nothing. Use from one thread; the search itself runs on another.
 *
 * After each edit show [now], and call [findNext] with the plan of that moment until it returns false.
 */
public class RoutePlanner(private val finder: LegFinder) {
    private val places = Recent<PlanPoint, TrailPoint>()
    private val legs = Recent<Pair<TrailPoint, TrailPoint>, RouteLeg>()

    /** What is known of [plan]. */
    public fun now(plan: RoutePlan): PlannedRoute =
        PlannedRoute(plan.points.map { places[it] ?: it.tap }, plan.ends().map { (a, b) -> known(a, b) })

    /** Finds one missing place or leg; false when nothing is missing. */
    public suspend fun findNext(plan: RoutePlan): Boolean {
        val point = plan.points.firstOrNull { places[it] == null }
        val ends = plan.ends().firstOrNull { (a, b) -> known(a, b) == null }
        when {
            point != null -> places[point] = finder.place(point.tap, point.snapM)
            ends != null -> {
                val from = places.getValue(ends.first)
                val to = places.getValue(ends.second)
                legs[from to to] = finder.leg(from, to)
            }
        }
        return point != null || ends != null
    }

    /** Puts back what was found before, e.g. a saved route: it stays as it was, even without its map. */
    public fun restore(plan: RoutePlan, found: List<RouteLeg>) {
        plan.points.forEach { places[it] = it.tap }
        plan.ends().zip(found).forEach { (ends, leg) -> legs[ends.first.tap to ends.second.tap] = leg }
    }

    /** After a map was downloaded: what did not follow a road is searched again. */
    public suspend fun retryStraight() {
        finder.release()
        places.entries.removeAll { (point, place) -> point.tap == place }
        legs.values.removeAll { it.kind != LegKind.ROAD }
    }

    /** Lets the roads go when the screen is left. */
    public suspend fun release(): Unit = finder.release()

    private fun known(from: PlanPoint, to: PlanPoint): RouteLeg? {
        val start = places[from]
        val end = places[to]
        return if (start == null || end == null) null else legs[start to end]
    }

    private fun RoutePlan.ends(): List<Pair<PlanPoint, PlanPoint>> =
        points.zipWithNext() + if (isLoop) listOf(points.last() to points.first()) else emptyList()

    /** Forgets what was used longest ago; always holds a whole plan. */
    private class Recent<K, V> : LinkedHashMap<K, V>(PlannerConfig.MAX_KEPT, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > PlannerConfig.MAX_KEPT
    }

    private companion object {
        const val LOAD_FACTOR = 0.75f
    }
}
