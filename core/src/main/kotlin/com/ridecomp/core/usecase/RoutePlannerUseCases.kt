package com.ridecomp.core.usecase

import com.ridecomp.core.config.GpsConfig
import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.planner.PlannerConfig
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.repository.OfflineMapRepository
import com.ridecomp.core.repository.RouteRepository
import com.ridecomp.core.source.LocationSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull

/** Where the planner's map opens. */
public sealed interface PlannerStart {
    public data class Place(val at: TrailPoint) : PlannerStart

    /** Nowhere ridden yet: the whole downloaded map. */
    public data class Area(val bounds: MapBounds) : PlannerStart
}

/** Around the last ride, else the newest route, else the newest map; null for a new rider. GPS stays off (T31.3). */
public class GetPlannerStartUseCase(
    private val activities: ActivityRepository,
    private val routes: RouteRepository,
    private val maps: OfflineMapRepository,
) {
    public suspend operator fun invoke(): PlannerStart? = lastRide() ?: lastRoute() ?: newestMap()

    /** Indoor rides have no position, so a few are tried. */
    private suspend fun lastRide(): PlannerStart? = activities.observeFinished(RIDES_TRIED, offset = 0).first()
        .firstNotNullOfOrNull { ride ->
            activities.getSamples(ride.id, afterTimeMs = -1, SAMPLES_TRIED).firstNotNullOfOrNull { sample ->
                sample.latDeg?.let { lat -> sample.lonDeg?.let { lon -> PlannerStart.Place(TrailPoint(lat, lon)) } }
            }
        }

    private suspend fun lastRoute(): PlannerStart? = routes.observeAll().first().firstOrNull()
        ?.let { routes.getPoints(it.id).firstOrNull() }
        ?.let { PlannerStart.Place(TrailPoint(it.latDeg, it.lonDeg)) }

    private suspend fun newestMap(): PlannerStart? =
        maps.observeAll().first().maxByOrNull { it.importedAtMs }?.let { PlannerStart.Area(it.info.bounds) }

    private companion object {
        const val RIDES_TRIED = 5
        const val SAMPLES_TRIED = 120
    }
}

public sealed interface PositionResult {
    public data class Found(val at: TrailPoint) : PositionResult

    public data object NoPermission : PositionResult

    public data object GpsOff : PositionResult

    /** No good fix in time, e.g. indoors. */
    public data object NotFound : PositionResult
}

/** The rider's position once: GPS runs until the first good fix, at most 30 s, and stops when cancelled (BAT-01). */
public class FindPositionUseCase(private val location: LocationSource) {
    public suspend operator fun invoke(): PositionResult = when {
        !location.isPermissionGranted() -> PositionResult.NoPermission
        !location.isGpsEnabled() -> PositionResult.GpsOff
        else -> try {
            firstGoodFix()
        } catch (_: SecurityException) {
            // Taken away since the check above.
            PositionResult.NoPermission
        }
    }

    private suspend fun firstGoodFix(): PositionResult = withTimeoutOrNull(PlannerConfig.POSITION_TIMEOUT_MS) {
        location.fixes(GpsConfig.INTERVAL_MS)
            .firstOrNull { fix -> fix.accuracyM.let { it == null || it <= GpsConfig.MAX_ACCURACY_M } }
    }?.let { PositionResult.Found(TrailPoint(it.latDeg, it.lonDeg)) } ?: PositionResult.NotFound
}
