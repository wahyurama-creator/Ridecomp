package com.ridecomp.core.usecase

import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.badges.WeekStreak
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.share.LinePoint
import com.ridecomp.core.engine.share.ShareCardLine
import com.ridecomp.core.engine.share.SharePoint
import com.ridecomp.core.model.PlanSession
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.TrainingPlan
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.repository.ActivityRoutePreviewRepository
import com.ridecomp.core.repository.ActivityYearRepository
import com.ridecomp.core.repository.RouteRepository
import com.ridecomp.core.util.downsample
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.first

/** Stored data behind one widget update (T9.2, T33.4). */
public data class WidgetSummary(
    val plan: ActivePlan?,
    val unitSystem: UnitSystem,
    /** Whole minutes ridden today, over all rides. */
    val riddenMin: Int,
    val week: WidgetWeek,
    /** Null without one, and during a ride. */
    val streak: WidgetStreak?,
    val lastRideM: Double?,
    /** The line the situation needs: the followed route, the unsaved ride or the last ride; empty for the others. */
    val line: List<SharePoint>,
)

/** The days of this week (from Monday) with a saved ride. */
public data class WidgetWeek(val today: DayOfWeek, val ridden: Set<DayOfWeek>)

/** The weekly streak (T39.11); [week] has only the days with a ride that counts for it. */
public data class WidgetStreak(
    val weeks: Int,
    val week: WidgetWeek,
    /** On Saturday and Sunday while this week is empty, today included. */
    val daysLeft: Int?,
) {
    val isRiddenThisWeek: Boolean get() = week.ridden.isNotEmpty()
}

/** Numbers of the running or unsaved ride. */
public data class WidgetRide(val distanceM: Double, val movingMs: Long)

/** The situations of the widget (T33.4, D-290); :app only draws them. */
public sealed interface WidgetState {
    public data class NotStarted(val session: PlanSession, val week: WidgetWeek) : WidgetState

    public data class Partial(val session: PlanSession, val leftMin: Int, val fraction: Float) : WidgetState

    public data class Reached(val session: PlanSession, val riddenMin: Int, val week: WidgetWeek) : WidgetState

    public data object RestDay : WidgetState

    /** [lastRideM] is null before the first ride. */
    public data class NoPlan(val lastRideM: Double?, val line: List<SharePoint>) : WidgetState

    /** Without a plan; beside one the streak is a small number in the corner (D-379). */
    public data class Streak(val streak: WidgetStreak) : WidgetState

    public data class PlanDone(val plan: TrainingPlan) : WidgetState

    /** [progress] is the part of the route behind the rider, 0..1. */
    public data class RouteRide(
        val ride: WidgetRide,
        val remainingM: Double,
        val progress: Float,
        val line: List<SharePoint>,
    ) : WidgetState

    public data class FreeRide(val ride: WidgetRide, val avgSpeedMps: Double) : WidgetState

    public data class Paused(val ride: WidgetRide, val sinceMs: Long?) : WidgetState

    /** [routeProgress] is null without a route. */
    public data class AutoPaused(val ride: WidgetRide, val sinceMs: Long?, val routeProgress: Float?) : WidgetState

    public data class Unsaved(val ride: WidgetRide, val line: List<SharePoint>) : WidgetState

    /** The stored data could not be read in time. */
    public data object Unknown : WidgetState
}

/** A ride always wins, also when the stored data ([summary]) could not be read. */
public fun widgetState(live: LiveRide, summary: WidgetSummary?): WidgetState {
    val ride = WidgetRide(live.distanceM, live.movingMs)
    val line = summary?.line.orEmpty()
    return when (live.status) {
        RideStatus.IDLE -> summary?.let(::restingState) ?: WidgetState.Unknown
        RideStatus.RECORDING -> live.route?.let {
            WidgetState.RouteRide(ride, it.distanceRemainingM, it.fractionDone, line)
        } ?: WidgetState.FreeRide(ride, live.avgSpeedMps)
        RideStatus.PAUSED -> WidgetState.Paused(ride, live.pausedSinceMs)
        RideStatus.AUTO_PAUSED -> WidgetState.AutoPaused(ride, live.pausedSinceMs, live.route?.fractionDone)
        RideStatus.FINISHED -> WidgetState.Unsaved(ride, line)
    }
}

private fun restingState(summary: WidgetSummary): WidgetState {
    val plan = summary.plan
    val today = plan?.today
    val session = today?.session
    val ridden = summary.riddenMin
    return when {
        plan == null ->
            summary.streak?.let(WidgetState::Streak) ?: WidgetState.NoPlan(summary.lastRideM, summary.line)
        today == null -> WidgetState.PlanDone(plan.plan)
        session == null -> WidgetState.RestDay
        ridden == 0 -> WidgetState.NotStarted(session, summary.week)
        ridden < session.durationMin ->
            WidgetState.Partial(session, session.durationMin - ridden, ridden.toFloat() / session.durationMin)
        else -> WidgetState.Reached(session, ridden, summary.week)
    }
}

/** Shapes for the widget, 0..1 without coordinates; empty when there is nothing to draw. */
public class WidgetLineSource(
    private val routes: RouteRepository,
    private val previews: ActivityRoutePreviewRepository,
) {
    private data class RouteLine(val routeId: Long, val rideStartedAtMs: Long?, val line: List<SharePoint>)

    @Volatile private var lastRoute: RouteLine? = null

    /** Read once per ride: a long route has tens of thousands of points, and the widget asks every minute. */
    public suspend fun ofRoute(routeId: Long, rideStartedAtMs: Long?): List<SharePoint> {
        lastRoute?.takeIf { it.routeId == routeId && it.rideStartedAtMs == rideStartedAtMs }?.let { return it.line }
        val points = routes.getPoints(routeId)
        // The last point is kept: without it the shape stops short of the finish.
        val kept = (points.downsample(MAX_POINTS) + points.takeLast(1)).distinct()
        val line = shape(kept.map { LinePoint(it.latDeg, it.lonDeg, it.cumDistanceM) })
        lastRoute = RouteLine(routeId, rideStartedAtMs, line)
        return line
    }

    public suspend fun ofRide(activityId: Long): List<SharePoint> =
        shape(previews.getRoutePreview(activityId, MAX_POINTS).map { LinePoint(it.latDeg, it.lonDeg, 0.0) })

    private fun shape(points: List<LinePoint>) = ShareCardLine.of(points, isEndsHidden = false)

    public companion object {
        /** Enough for a drawing of a few centimeters. */
        public const val MAX_POINTS: Int = 80
    }
}

/** One read for a widget update. */
public class LoadWidgetSummaryUseCase(
    private val observeActivePlan: ObserveActivePlanUseCase,
    private val activities: ActivityRepository,
    private val ridesByDate: ActivityYearRepository,
    private val lines: WidgetLineSource,
    private val observeSettings: ObserveRideSettingsUseCase,
    private val calendar: TrainingCalendar,
) {
    public suspend operator fun invoke(live: LiveRide, activityId: Long?): WidgetSummary {
        val plan = observeActivePlan().first()
        val settings = observeSettings().first()
        val today = calendar.today()
        val isIdle = live.status == RideStatus.IDLE
        val weekStartMs = calendar.startOfDayMs(calendar.weekStart())
        // A streak goes back as far as the rides do. During a ride the widget updates every minute and has no streak.
        val rides = ridesByDate.finishedBetween(
            if (isIdle) 0 else weekStartMs,
            calendar.startOfDayMs(today.plusDays(1)),
        )
        val week = rides.filter { it.startedAtMs >= weekStartMs }
        val streak = if (isIdle) streakOf(rides.streakDates(calendar), today) else null
        val lastRide = if (isIdle && plan == null && streak == null) {
            activities.observeFinished(limit = 1, offset = 0).first().firstOrNull()
        } else {
            null
        }
        val lineRideId = if (live.status == RideStatus.FINISHED) activityId else lastRide?.id
        val routeId = live.routeId?.takeIf { live.status == RideStatus.RECORDING }
        return WidgetSummary(
            plan = plan,
            unitSystem = settings.unitSystem,
            riddenMin = week.filter { calendar.dateOf(it.startedAtMs) == today }
                .sumOf { it.totals.movingS }.div(Units.SECONDS_PER_MINUTE).toInt(),
            week = WidgetWeek(today.dayOfWeek, week.map { calendar.dateOf(it.startedAtMs).dayOfWeek }.toSet()),
            streak = streak,
            lastRideM = lastRide?.totals?.distanceM,
            line = when {
                !settings.isWidgetLineEnabled -> emptyList()
                routeId != null -> lines.ofRoute(routeId, live.startedAtMs)
                lineRideId != null -> lines.ofRide(lineRideId)
                else -> emptyList()
            },
        )
    }

    private fun streakOf(dates: List<LocalDate>, today: LocalDate): WidgetStreak? {
        val weeks = WeekStreak.of(dates, today).weeks
        if (weeks == 0) return null
        val ridden = dates.filter { it >= calendar.weekStart() }.map { it.dayOfWeek }.toSet()
        val isAsking = ridden.isEmpty() && today.dayOfWeek >= BadgeConfig.REMINDER_DAY
        return WidgetStreak(
            weeks = weeks,
            week = WidgetWeek(today.dayOfWeek, ridden),
            daysLeft = (DayOfWeek.SUNDAY.value - today.dayOfWeek.value + 1).takeIf { isAsking },
        )
    }
}
