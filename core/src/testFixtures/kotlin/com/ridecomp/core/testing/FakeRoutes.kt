package com.ridecomp.core.testing

import com.ridecomp.core.engine.planner.SavedPlan
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.Route
import com.ridecomp.core.engine.route.RouteClimb
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.engine.route.RouteTurn
import com.ridecomp.core.repository.RouteRepository
import com.ridecomp.core.source.GpxDocumentSource
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

public class FakeRouteRepository : RouteRepository {
    private val routes = MutableStateFlow<Map<Long, Pair<Route, List<RoutePoint>>>>(emptyMap())
    private val details = HashMap<Long, NewRoute>()
    private var nextId = 1L

    override fun observeAll(): Flow<List<Route>> = routes.map { all ->
        all.values.map { it.first }.sortedByDescending { it.createdAtMs }
    }

    override fun observe(id: Long): Flow<Route?> = routes.map { it[id]?.first }

    override suspend fun getPoints(id: Long): List<RoutePoint> = routes.value[id]?.second.orEmpty()

    /** Like a full disk. */
    public var isFailing: Boolean = false

    override suspend fun save(route: NewRoute): Long {
        val id = nextId++
        put(id, route)
        return id
    }

    /** Routes replaced with the same line, which keeps the times of rides. */
    public val sameLineIds: MutableList<Long> = mutableListOf()

    override suspend fun replace(id: Long, route: NewRoute, isSameLine: Boolean) {
        if (isSameLine) sameLineIds += id
        put(id, route.copy(createdAtMs = checkNotNull(routes.value[id]).first.createdAtMs))
    }

    override suspend fun getPlan(id: Long): SavedPlan? = details[id]?.plan

    private fun put(id: Long, route: NewRoute) {
        if (isFailing) throw IOException("simulated write failure")
        val saved = Route(
            id,
            route.name,
            route.sourceLabel,
            route.distanceM,
            route.ascentM,
            route.createdAtMs,
            route.sourceRideId,
            isDrawn = route.plan != null,
        )
        routes.value = routes.value + (id to (saved to route.points))
        details[id] = route
    }

    override suspend fun findIdsBySourceRide(rideId: Long): List<Long> =
        routes.value.values.filter { it.first.sourceRideId == rideId }.map { it.first.id }

    override suspend fun getClimbs(id: Long): List<RouteClimb> = details[id]?.climbs.orEmpty()

    override suspend fun getTurns(id: Long): List<RouteTurn> = details[id]?.turns.orEmpty()

    override suspend fun rename(id: Long, name: String) {
        renameNow(id, name)
    }

    public fun renameNow(id: Long, name: String) {
        val (route, points) = routes.value[id] ?: return
        routes.value = routes.value + (id to (route.copy(name = name) to points))
    }

    override suspend fun delete(id: Long) {
        routes.value = routes.value - id
    }
}

/** Documents are strings keyed by uri. */
public class FakeGpxDocumentSource(public val documents: MutableMap<String, String> = mutableMapOf()) :
    GpxDocumentSource {
    public val names: MutableMap<String, String> = mutableMapOf()

    override fun open(uri: String): InputStream =
        ByteArrayInputStream((documents[uri] ?: throw java.io.FileNotFoundException(uri)).toByteArray())

    override fun displayName(uri: String): String? = names[uri]
}
