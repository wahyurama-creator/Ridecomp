package com.ridecomp.core.usecase

import com.ridecomp.core.engine.elevation.RouteProfile
import com.ridecomp.core.engine.export.GpxWriter
import com.ridecomp.core.engine.planner.DrawnRoute
import com.ridecomp.core.engine.planner.RouteLeg
import com.ridecomp.core.engine.planner.RoutePlan
import com.ridecomp.core.engine.planner.legsIn
import com.ridecomp.core.engine.route.ClimbDetector
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.RouteConfig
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
            val route = withContext(dispatchers.default) {
                NewRoute(
                    name = name.trim().take(RouteConfig.MAX_NAME_LENGTH),
                    sourceLabel = null,
                    points = drawn.points,
                    distanceM = drawn.distanceM,
                    ascentM = drawn.ascentM ?: 0.0,
                    createdAtMs = clock.nowMs(),
                    plan = drawn.saved,
                ).withDetections()
            }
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

/** Hands a drawn route to another app as GPX, saved or not (T31.5). False when the file could not be written. */
public class ShareDrawnRouteUseCase(
    private val store: ExportFileStore,
    private val handler: ExportedFileHandler,
    private val logger: Logger,
) {
    public suspend operator fun invoke(drawn: DrawnRoute, name: String): Boolean = runCatchingCancellable {
        val path = store.stream(ExportFileNames.DRAWN_ROUTE) { sink ->
            val writer = GpxWriter(sink)
            writer.beginRoute(name.trim().take(RouteConfig.MAX_NAME_LENGTH))
            drawn.points.forEach(writer::addPoint)
            writer.end()
        }
        handler.share(ExportedFile(path, ExportFileNames.DRAWN_ROUTE, ExportFormat.GPX))
    }.onFailure { logger.error(TAG, it) { "Drawn route not shared" } }.isSuccess

    private companion object {
        const val TAG = "ShareDrawnRoute"
    }
}
