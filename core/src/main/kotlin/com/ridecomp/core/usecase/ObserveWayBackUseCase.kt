package com.ridecomp.core.usecase

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.route.PolylineSimplifier
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.engine.wayback.WayBack
import com.ridecomp.core.engine.wayback.WayBackConfig
import com.ridecomp.core.engine.wayback.WayBackFinder
import com.ridecomp.core.engine.wayback.WayPath
import com.ridecomp.core.model.BatteryMode
import com.ridecomp.core.repository.RouteRepository
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.source.RideController
import com.ridecomp.core.source.RoadTileSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/**
 * The way back over roads while the rider is off the followed route (T27.0, D-261); null on the route, without an
 * offline map of the place, or when no road leads back. A new one is looked for when the rider leaves it. Works only
 * while collected, so never with the screen off; not in the battery saver, which draws no map.
 */
public class ObserveWayBackUseCase(
    private val controller: RideController,
    private val routes: RouteRepository,
    private val roads: RoadTileSource,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) {
    public operator fun invoke(): Flow<WayBack?> = flow {
        var guide: Guide? = null
        controller.liveRide.collect { live ->
            val routeId = live.routeId.takeIf {
                live.route?.isOffRoute == true && live.batteryMode == BatteryMode.NORMAL
            }
            if (routeId == null) {
                // Back on the route: the roads are let go.
                guide = null
                emit(null)
            } else {
                val current = guide?.takeIf { it.routeId == routeId }
                    ?: Guide(routeId, PolylineSimplifier.simplify(routes.getPoints(routeId))).also { guide = it }
                emit(current.wayFor(live))
            }
        }
    }.catch { error ->
        // Only an extra: whatever goes wrong here must not end the ride screen.
        logger.warn(TAG, error) { "Way back failed" }
        emit(null)
    }.distinctUntilChanged().flowOn(dispatchers.default)

    /** One stretch off the route. */
    private inner class Guide(val routeId: Long, private val route: List<RoutePoint>) {
        private var finder: WayBackFinder? = null
        private var path: WayPath? = null
        private var searchedAtMs: Long? = null
        private var shown: WayBack? = null

        suspend fun wayFor(live: LiveRide): WayBack? {
            val latDeg = live.latDeg
            val lonDeg = live.lonDeg
            return if (latDeg == null || lonDeg == null) null else wayFrom(latDeg, lonDeg, live)
        }

        private suspend fun wayFrom(latDeg: Double, lonDeg: Double, live: LiveRide): WayBack? {
            val isDue = searchedAtMs?.let { live.nowMs - it >= WayBackConfig.SEARCH_INTERVAL_MS } ?: true
            var rest = path?.rest(latDeg, lonDeg)
            if (rest == null && isDue) {
                searchedAtMs = live.nowMs
                path = search(latDeg, lonDeg, live)
                rest = path?.rest(latDeg, lonDeg)
                shown = null
            }
            // Off the way and too early for a new search: the old one stays, or the line would blink.
            if (rest != null) shown = rest.way
            return shown
        }

        private suspend fun search(latDeg: Double, lonDeg: Double, live: LiveRide): WayPath? {
            val progress = live.route ?: return null
            val ready = finder?.takeIf { it.covers(latDeg, lonDeg, progress.distanceFromRouteM) }
                ?: roads.read(MapBounds(lonDeg, latDeg, lonDeg, latDeg)) {
                    WayBackFinder.load(latDeg, lonDeg, progress.distanceFromRouteM, it)
                }
            finder = ready
            return ready?.find(latDeg, lonDeg, route, progress.distanceAlongM)
        }
    }

    private companion object {
        const val TAG = "WayBack"
    }
}
