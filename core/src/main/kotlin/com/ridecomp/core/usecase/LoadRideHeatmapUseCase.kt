package com.ridecomp.core.usecase

import com.ridecomp.core.config.HeatmapConfig
import com.ridecomp.core.engine.geo.GeoMath
import com.ridecomp.core.engine.route.PolylineSimplifier
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.repository.HeatmapPoint
import com.ridecomp.core.repository.HeatmapRepository
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.util.runCatchingCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/** Lines of the rides read so far; roads ridden often are covered by many of them. */
public data class RideHeatmap(
    val lines: List<List<RoutePoint>> = emptyList(),
    /** Opposite corners around the rides that start near the newest one: where the map opens. */
    val focus: List<RoutePoint> = emptyList(),
    /** Rides with a position among those read. */
    val rideCount: Int = 0,
    val isComplete: Boolean = false,
    /** Older rides were left out ([HeatmapConfig.MAX_POINTS]). */
    val isLimited: Boolean = false,
    /** A ride could not be read; the others are still there. */
    val hasFailed: Boolean = false,
)

/**
 * Reads every saved ride for the map of all rides (T27.1), newest first and one at a time (DATA-04). What is there
 * already is given out on the way, so the map does not stay empty while years of rides are read.
 */
public class LoadRideHeatmapUseCase(
    private val repository: HeatmapRepository,
    private val dispatchers: DispatcherProvider,
) {
    public operator fun invoke(): Flow<RideHeatmap> = flow {
        val lines = mutableListOf<List<RoutePoint>>()
        val focus = FocusArea()
        var points = 0
        var rides = 0
        var nextUpdate = HeatmapConfig.FIRST_UPDATE_RIDES
        val found = runCatchingCancellable { repository.rideIds() }
        val ids = found.getOrDefault(emptyList())
        var hasFailed = found.isFailure
        var read = 0
        while (read < ids.size && points < HeatmapConfig.MAX_POINTS) {
            val ride = runCatchingCancellable { repository.line(ids[read], HeatmapConfig.BUCKET_MS).toLines() }
                .onFailure { hasFailed = true }
                .getOrDefault(emptyList())
            read++
            if (ride.isNotEmpty()) rides++
            lines += ride
            focus.add(ride)
            points += ride.sumOf { it.size }
            if (rides == nextUpdate) {
                emit(RideHeatmap(lines.toList(), focus.corners, rides))
                nextUpdate *= 2
            }
        }
        emit(
            RideHeatmap(
                lines = lines.toList(),
                focus = focus.corners,
                rideCount = rides,
                isComplete = true,
                isLimited = read < ids.size,
                hasFailed = hasFailed,
            ),
        )
    }.flowOn(dispatchers.default)

    /** One line per stretch with GPS, without the points that do not change its shape. */
    private fun List<HeatmapPoint>.toLines(): List<List<RoutePoint>> {
        val parts = mutableListOf<MutableList<RoutePoint>>()
        forEachIndexed { index, point ->
            val isGap = index == 0 || point.bucket - this[index - 1].bucket > HeatmapConfig.MAX_GAP_BUCKETS
            if (isGap) parts += mutableListOf<RoutePoint>()
            parts.last() += RoutePoint(point.latDeg, point.lonDeg, elevationM = null, cumDistanceM = 0.0)
        }
        return parts.filter { it.size >= 2 }
            .map { PolylineSimplifier.simplify(it, HeatmapConfig.SIMPLIFY_TOLERANCE_M) }
    }
}

/** Area around the rides that start near the newest one: where the map opens. */
private class FocusArea {
    private var home: RoutePoint? = null
    private var min: RoutePoint? = null
    private var max: RoutePoint? = null

    /** Opposite corners, empty before the first ride. */
    val corners: List<RoutePoint> get() = listOfNotNull(min, max)

    fun add(ride: List<List<RoutePoint>>) {
        val start = ride.firstOrNull()?.first() ?: return
        val center = home ?: start.also { home = it }
        val startM = GeoMath.distanceM(center.latDeg, center.lonDeg, start.latDeg, start.lonDeg)
        if (startM <= HeatmapConfig.FOCUS_RADIUS_M) ride.forEach { line -> line.forEach(::extend) }
    }

    private fun extend(point: RoutePoint) {
        val low = min ?: point
        val high = max ?: point
        min = low.copy(latDeg = minOf(low.latDeg, point.latDeg), lonDeg = minOf(low.lonDeg, point.lonDeg))
        max = high.copy(latDeg = maxOf(high.latDeg, point.latDeg), lonDeg = maxOf(high.lonDeg, point.lonDeg))
    }
}
