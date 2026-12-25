package com.ridecomp.core.engine.planner

import com.ridecomp.core.engine.geo.GeoMath
import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.RoadTileSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** How two waypoints are joined; anything but [ROAD] is a straight line, with the reason. */
public enum class LegKind { ROAD, NO_MAP, OFF_ROAD, NO_WAY, TOO_FAR }

/** The stretch between two waypoints, both included. */
public data class RouteLeg(val points: List<TrailPoint>, val distanceM: Double, val kind: LegKind)

/**
 * Finds the roads between waypoints in the offline maps (T31.1, D-266): no internet, and no position leaves the phone.
 * Keeps the roads read last, so tapping on in the same area is quick; [release] lets them go.
 */
public class LegFinder(private val roads: RoadTileSource, private val dispatchers: DispatcherProvider) {
    /** One search at a time: two sets of roads would not fit a small phone. */
    private val mutex = Mutex()
    private var area: RoadArea? = null

    /** Where a tap lands: on the nearest road within [maxM], else where it was. */
    public suspend fun place(tap: TrailPoint, maxM: Double): TrailPoint = search {
        (roadsFor(tap, tap) as? RoadLoad.Loaded)?.area?.placeNear(tap, maxM) ?: tap
    }

    /** The shortest way over the roads from one [place] to another. */
    public suspend fun leg(from: TrailPoint, to: TrailPoint): RouteLeg = search {
        if (distanceM(from, to) > PlannerConfig.MAX_LEG_M) {
            straight(from, to, LegKind.TOO_FAR)
        } else {
            when (val roads = roadsFor(from, to)) {
                is RoadLoad.Loaded -> over(roads.area, from, to)
                RoadLoad.NoRoads -> straight(from, to, LegKind.NO_MAP)
                RoadLoad.TooMany -> straight(from, to, LegKind.TOO_FAR)
            }
        }
    }

    private fun over(roads: RoadArea, from: TrailPoint, to: TrailPoint): RouteLeg {
        val way = roads.way(from, to)
        return when {
            way != null -> RouteLeg(way, way.zipWithNext(::distanceM).sum(), LegKind.ROAD)
            roads.isOnRoad(from) && roads.isOnRoad(to) -> straight(from, to, LegKind.NO_WAY)
            else -> straight(from, to, LegKind.OFF_ROAD)
        }
    }

    public suspend fun release() {
        mutex.withLock { area = null }
    }

    private suspend fun <T> search(block: suspend () -> T): T =
        withContext(dispatchers.default) { mutex.withLock { block() } }

    private suspend fun roadsFor(from: TrailPoint, to: TrailPoint): RoadLoad {
        area?.takeIf { it.covers(from, to) }?.let { return RoadLoad.Loaded(it) }
        // Let go first: both at once would take twice the memory.
        area = null
        val load = roads.read(MapBounds.around(from, to)) { RoadArea.load(from, to, it) } ?: RoadLoad.NoRoads
        area = (load as? RoadLoad.Loaded)?.area
        return load
    }

    private fun straight(from: TrailPoint, to: TrailPoint, kind: LegKind) =
        RouteLeg(listOf(from, to), distanceM(from, to), kind)

    private fun distanceM(a: TrailPoint, b: TrailPoint) = GeoMath.distanceM(a.latDeg, a.lonDeg, b.latDeg, b.lonDeg)
}
