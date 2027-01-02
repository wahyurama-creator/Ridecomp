package com.ridecomp.core.usecase

import com.ridecomp.core.engine.elevation.RouteProfile
import com.ridecomp.core.engine.export.GpxWriter
import com.ridecomp.core.engine.planner.DrawnRoute
import com.ridecomp.core.engine.planner.PlannedRoute
import com.ridecomp.core.engine.planner.RouteLeg
import com.ridecomp.core.engine.planner.RoutePlan
import com.ridecomp.core.engine.planner.legsIn
import com.ridecomp.core.engine.route.ClimbDetector
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.Route
import com.ridecomp.core.engine.route.RouteConfig
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.repository.RouteRepository
import com.ridecomp.core.source.Clock
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.util.runCatchingCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Saves a drawn route as a new one, or in the place of the one being edited (T31.5). Null = not saved, e.g. full. */
public class SaveDrawnRouteUseCase(
    private val routes: RouteRepository,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) {
    public suspend operator fun invoke(drawn: DrawnRoute, name: String, replacedId: Long?): Long? =
        runCatchingCancellable {
            val route = withContext(dispatchers.default) { drawn.toNewRoute(name, clock.nowMs()) }
            if (replacedId == null) routes.save(route) else replacedId.also { routes.replace(it, route) }
        }.onFailure { logger.error(TAG, it) { "Drawn route not saved" } }.getOrNull()

    private companion object {
        const val TAG = "SaveDrawnRoute"
    }
}

/** A saved route opened in the planner; [legs] are the lines it was saved with, [profile] its heights if known. */
public data class EditableRoute(
    val name: String,
    val plan: RoutePlan,
    val legs: List<RouteLeg>,
    val profile: RouteProfile?,
)

/** Null when the route is gone, or was not drawn here. */
public class GetEditableRouteUseCase(private val routes: RouteRepository) {
    public suspend operator fun invoke(id: Long): EditableRoute? {
        val route = routes.observe(id).first()
        val saved = routes.getPlan(id)
        val points = routes.getPoints(id)
        val legs = saved?.legsIn(points)
        if (route == null || legs == null) return null
        val profile = if (points.any { it.elevationM != null }) {
            RouteProfile(points, route.ascentM, ClimbDetector.detect(points))
        } else {
            null
        }
        return EditableRoute(route.name, saved.plan, legs, profile)
    }
}

/**
 * Heights and climbs for a route that was drawn before its climb data was on the phone (T10.25). True when they were
 * added; the line stays the same, so the times of rides over it do too.
 */
public class FillRouteHeightsUseCase(
    private val routes: RouteRepository,
    private val getProfile: GetRouteProfileUseCase,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) {
    private val getEditable = GetEditableRouteUseCase(routes)

    public suspend operator fun invoke(id: Long): Boolean = runCatchingCancellable {
        val route = routes.observe(id).first()
        val flat = getEditable(id)?.takeIf { it.profile == null }
        if (route == null || flat == null) false else fill(route, flat)
    }.onFailure { logger.error(TAG, it) { "Heights of a saved route not added" } }.getOrDefault(false)

    private suspend fun fill(route: Route, flat: EditableRoute): Boolean = withContext(dispatchers.default) {
        val line = PlannedRoute(flat.plan.points.map { it.tap }, flat.legs)
        val profile = getProfile(line.line())
        // Renamed or drawn anew meanwhile: that stays, the heights come the next time.
        val hasHeights = profile.ascentM != null && getEditable(route.id) == flat
        if (hasHeights) {
            val drawn = DrawnRoute.of(flat.plan, line, profile)
            routes.replace(route.id, drawn.toNewRoute(route.name, route.createdAtMs), isSameLine = true)
        }
        hasHeights
    }

    private companion object {
        const val TAG = "FillRouteHeights"
    }
}

private fun DrawnRoute.toNewRoute(name: String, createdAtMs: Long): NewRoute = NewRoute(
    name = name.trim().take(RouteConfig.MAX_NAME_LENGTH),
    sourceLabel = null,
    points = points,
    distanceM = distanceM,
    ascentM = ascentM ?: 0.0,
    createdAtMs = createdAtMs,
    plan = saved,
).withDetections()

/** Hands a drawn route to another app as GPX, saved or not (T31.5). False when the file could not be written. */
public class ShareDrawnRouteUseCase(
    private val store: ExportFileStore,
    private val handler: ExportedFileHandler,
    private val logger: Logger,
) {
    public suspend operator fun invoke(drawn: DrawnRoute, name: String): Boolean = runCatchingCancellable {
        handler.share(store.writeRoute(name, drawn.points))
    }.onFailure { logger.error(TAG, it) { "Drawn route not shared" } }.isSuccess

    private companion object {
        const val TAG = "ShareDrawnRoute"
    }
}

/** Copies a saved route as GPX to a place the rider picked (T31.7). False when it is gone or could not be written. */
public class SaveRouteGpxUseCase(
    private val routes: RouteRepository,
    private val store: ExportFileStore,
    private val handler: ExportedFileHandler,
    private val logger: Logger,
) {
    public suspend operator fun invoke(routeId: Long, destinationUri: String): Boolean = runCatchingCancellable {
        val route = routes.observe(routeId).first()
        route != null && handler.copyTo(store.writeRoute(route.name, routes.getPoints(routeId)), destinationUri)
    }.onFailure { logger.error(TAG, it) { "Route not saved as GPX" } }.getOrDefault(false)

    private companion object {
        const val TAG = "SaveRouteGpx"
    }
}

private suspend fun ExportFileStore.writeRoute(name: String, points: List<RoutePoint>): ExportedFile {
    val path = stream(ExportFileNames.DRAWN_ROUTE) { sink ->
        val writer = GpxWriter(sink)
        writer.beginRoute(name.trim().take(RouteConfig.MAX_NAME_LENGTH))
        points.forEach(writer::addPoint)
        writer.end()
    }
    return ExportedFile(path, ExportFileNames.DRAWN_ROUTE, ExportFormat.GPX)
}
