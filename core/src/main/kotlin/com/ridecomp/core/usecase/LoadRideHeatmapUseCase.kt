package com.ridecomp.core.usecase

import com.ridecomp.core.config.HeatmapConfig
import com.ridecomp.core.engine.geo.GeoMath
import com.ridecomp.core.engine.route.PolylineSimplifier
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.repository.HeatmapPoint
import com.ridecomp.core.repository.HeatmapRepository
import com.ridecomp.core.source.DispatcherProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/** Lines of the rides read so far; roads ridden often are covered by many of them. */
public data class RideHeatmap(
    val lines: List<List<RoutePoint>> = emptyList(),
    /** Rides with a position among those read. */
    val rideCount: Int = 0,
    val isComplete: Boolean = false,
    /** Older rides were left out ([HeatmapConfig.MAX_POINTS]). */
    val isLimited: Boolean = false,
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
        var points = 0
        var rides = 0
        var nextUpdate = HeatmapConfig.FIRST_UPDATE_RIDES
        val ids = repository.rideIds()
        var read = 0
        while (read < ids.size && points < HeatmapConfig.MAX_POINTS) {
            val ride = repository.line(ids[read], HeatmapConfig.BUCKET_MS).toLines()
            read++
            if (ride.isNotEmpty()) rides++
            lines += ride
            points += ride.sumOf { it.size }
            if (rides == nextUpdate) {
                emit(RideHeatmap(lines.toList(), rides))
                nextUpdate *= 2
            }
        }
        emit(RideHeatmap(lines.toList(), rides, isComplete = true, isLimited = read < ids.size))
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

/** Opposite corners around the rides that start near the newest one: where the map opens. */
public fun RideHeatmap.focusCorners(): List<RoutePoint> {
    val home = lines.firstOrNull()?.first() ?: return emptyList()
    val near = lines.filter { line ->
        val start = line.first()
        GeoMath.distanceM(home.latDeg, home.lonDeg, start.latDeg, start.lonDeg) <= HeatmapConfig.FOCUS_RADIUS_M
    }.flatten()
    return listOf(
        home.copy(latDeg = near.minOf { it.latDeg }, lonDeg = near.minOf { it.lonDeg }),
        home.copy(latDeg = near.maxOf { it.latDeg }, lonDeg = near.maxOf { it.lonDeg }),
    )
}
