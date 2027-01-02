package com.ridecomp.core.usecase

import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.engine.route.RouteProgress
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.BuiltInPlan
import com.ridecomp.core.model.Intensity
import com.ridecomp.core.model.PlanRef
import com.ridecomp.core.model.PlanSession
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.ActivityRoutePreviewRepository
import com.ridecomp.core.repository.ActivityYearRepository
import com.ridecomp.core.repository.RoutePoint as PreviewPoint
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeRouteRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeTrainingPlanRepository
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** What the home screen widget shows in each of its situations (T33.4, T39.11). */
class WidgetUseCasesTest {
    /** Tuesday 10:00; the plan's first day is a 45 min endurance ride, the second a rest day. */
    private val clock = FakeClock(startOf(TUESDAY) + 10 * HOUR_MS)
    private val calendar = TrainingCalendar(clock) { ZoneOffset.UTC }
    private val plans = FakeTrainingPlanRepository()
    private val activities = FakeActivityRepository()
    private val routes = FakeRouteRepository()
    private val previews = mutableMapOf<Long, List<PreviewPoint>>()
    private val settings = FakeSettingsRepository()

    /** Where each reading of the rides started. */
    private val readFrom = mutableListOf<Long>()
    private val load = LoadWidgetSummaryUseCase(
        ObserveActivePlanUseCase(plans, calendar),
        activities,
        object : ActivityYearRepository by activities {
            override suspend fun finishedBetween(startMs: Long, endMs: Long): List<Activity> {
                readFrom += startMs
                return activities.finishedBetween(startMs, endMs)
            }
        },
        WidgetLineSource(
            routes,
            object : ActivityRoutePreviewRepository {
                override suspend fun getRoutePreview(activityId: Long, maxPoints: Int) = previews[activityId].orEmpty()
            },
        ),
        ObserveRideSettingsUseCase(settings),
        calendar,
    )

    private suspend fun state(live: LiveRide = LiveRide(), activityId: Long? = null) =
        widgetState(live, load(live, activityId))

    private suspend fun followPlan() = StartPlanUseCase(plans, calendar)(PlanRef.BuiltIn(BuiltInPlan.ZONE2_BASE))

    private fun ride(id: Long, date: LocalDate, minutes: Long, distanceM: Double = 10_000.0) = activities.put(
        Activity(
            id = id,
            uuid = "$id",
            name = "Ride",
            status = ActivityStatus.FINISHED,
            startedAtMs = startOf(date) + HOUR_MS,
            endedAtMs = null,
            totals = RideTotals(movingS = minutes * 60, distanceM = distanceM),
            lastCheckpointAtMs = 0,
        ),
    )

    @Test
    fun `a planned ride goes from not started to partly done to reached`() = runTest {
        followPlan()
        val session = PlanSession(Intensity.ENDURANCE, 45)
        ride(1, TUESDAY.minusDays(1), minutes = 30)
        ride(2, TUESDAY.minusDays(2), minutes = 30)

        assertEquals(WidgetState.NotStarted(session, WidgetWeek(DayOfWeek.TUESDAY, setOf(DayOfWeek.MONDAY))), state())

        ride(3, TUESDAY, minutes = 20)
        assertEquals(WidgetState.Partial(session, leftMin = 25, fraction = 20 / 45f), state())

        ride(4, TUESDAY, minutes = 25)
        val week = WidgetWeek(DayOfWeek.TUESDAY, setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY))
        assertEquals(WidgetState.Reached(session, riddenMin = 45, week), state())
    }

    @Test
    fun `the next day starts over, and the plan ends`() = runTest {
        followPlan()
        ride(1, TUESDAY, minutes = 45)

        clock.advanceBy(DAY_MS)
        assertEquals(WidgetState.RestDay, state())

        clock.advanceBy(DAY_MS * 60)
        assertEquals(PlanRef.BuiltIn(BuiltInPlan.ZONE2_BASE), assertIs<WidgetState.PlanDone>(state()).plan.ref)
    }

    @Test
    fun `without a plan the last ride shows, if there is one`() = runTest {
        assertEquals(WidgetState.NoPlan(lastRideM = null, line = emptyList()), state())

        ride(1, TUESDAY.minusDays(30), minutes = 60, distanceM = 32_400.0)
        previews[1] = listOf(
            PreviewPoint(-7.0, 110.0),
            PreviewPoint(-7.1, 110.1),
        )
        val noPlan = assertIs<WidgetState.NoPlan>(state())
        assertEquals(32_400.0, noPlan.lastRideM)
        assertEquals(2, noPlan.line.size)
        assertTrue(noPlan.line.all { it.x in 0f..1f && it.y in 0f..1f })
    }

    @Test
    fun `without a plan a running streak shows, with the days of this week that count`() = runTest {
        ride(1, TUESDAY.minusWeeks(1), minutes = 60)
        assertEquals(streak(1, DayOfWeek.TUESDAY), state())
        assertNull(load(LiveRide(), null).lastRideM, "nothing is read that does not show")

        ride(2, TUESDAY.minusDays(1), minutes = 2, distanceM = 400.0)
        assertEquals(streak(1, DayOfWeek.TUESDAY), state(), "too short to count")

        ride(3, TUESDAY, minutes = 60)
        assertEquals(streak(2, DayOfWeek.TUESDAY, ridden = setOf(DayOfWeek.TUESDAY)), state())
    }

    @Test
    fun `an empty week asks for a ride on its last two days`() = runTest {
        ride(1, TUESDAY.minusWeeks(1), minutes = 60)

        clock.advanceBy(DAY_MS * 3)
        assertEquals(streak(1, DayOfWeek.FRIDAY), state())
        clock.advanceBy(DAY_MS)
        assertEquals(streak(1, DayOfWeek.SATURDAY, daysLeft = 2), state())
        clock.advanceBy(DAY_MS)
        assertEquals(streak(1, DayOfWeek.SUNDAY, daysLeft = 1), state())

        ride(2, TUESDAY, minutes = 60)
        assertEquals(streak(2, DayOfWeek.SUNDAY, ridden = setOf(DayOfWeek.TUESDAY)), state())
    }

    @Test
    fun `a plan keeps its card, with the streak beside it`() = runTest {
        followPlan()
        ride(1, TUESDAY.minusWeeks(1), minutes = 60)

        assertIs<WidgetState.NotStarted>(state())
        assertEquals(streak(1, DayOfWeek.TUESDAY).streak, load(LiveRide(), null).streak)
    }

    @Test
    fun `during a ride only the rides of this week are read`() = runTest {
        ride(1, TUESDAY.minusWeeks(1), minutes = 60)
        ride(2, TUESDAY, minutes = 60)

        assertNull(load(RIDING, null).streak)
        assertEquals(listOf(startOf(TUESDAY.minusDays(1))), readFrom)
    }

    private fun streak(weeks: Int, today: DayOfWeek, ridden: Set<DayOfWeek> = emptySet(), daysLeft: Int? = null) =
        WidgetState.Streak(WidgetStreak(weeks, WidgetWeek(today, ridden), daysLeft))

    @Test
    fun `a ride on a route shows the whole route and how far along it is`() = runTest {
        // Only the very last point lies to the east.
        val points = List(1_000) { RoutePoint(-7.0 - it * 0.0001, if (it == 999) 110.01 else 110.0, null, it * 11.0) }
        val routeId = routes.save(NewRoute("R", null, points, 10_989.0, 0.0, 0))

        val state = assertIs<WidgetState.RouteRide>(
            state(RIDING.copy(routeId = routeId, route = progress(alongM = 2_000.0, remainingM = 6_000.0))),
        )
        assertEquals(WidgetRide(24_600.0, 4_328_000), state.ride)
        assertEquals(6_000.0, state.remainingM)
        assertEquals(0.25f, state.progress)
        assertTrue(state.line.size in 2..WidgetLineSource.MAX_POINTS + 1)
        assertTrue(state.line.last().x > state.line.first().x, "the finish belongs to the shape")
    }

    @Test
    fun `the followed route is read once per ride`() = runTest {
        fun line(from: Double, to: Double) =
            listOf(RoutePoint(from, 110.0, null, 0.0), RoutePoint(to, 110.0, null, 11_000.0))
        val routeId = routes.save(NewRoute("R", null, line(-7.0, -7.1), 11_000.0, 0.0, 0))
        val onRoute = RIDING.copy(routeId = routeId, route = progress(0.0, 1.0), startedAtMs = 1)
        val first = assertIs<WidgetState.RouteRide>(state(onRoute)).line

        routes.replace(routeId, NewRoute("R", null, line(-7.1, -7.0), 11_000.0, 0.0, 0))
        assertEquals(first, assertIs<WidgetState.RouteRide>(state(onRoute)).line)
        val nextRide = assertIs<WidgetState.RouteRide>(state(onRoute.copy(startedAtMs = 2))).line
        assertEquals(first.reversed(), nextRide)
    }

    @Test
    fun `no line is drawn when the rider switched it off`() = runTest {
        ride(1, TUESDAY.minusDays(30), minutes = 60, distanceM = 32_400.0)
        previews[1] = listOf(PreviewPoint(-7.0, 110.0), PreviewPoint(-7.1, 110.1))
        settings.saveRideSettings(RideSettings(isWidgetLineEnabled = false))

        assertEquals(WidgetState.NoPlan(lastRideM = 32_400.0, line = emptyList()), state())
    }

    @Test
    fun `a ride without a route, and one waiting for its first fix, shows numbers`() = runTest {
        followPlan()
        val expected = WidgetState.FreeRide(WidgetRide(24_600.0, 4_328_000), avgSpeedMps = 5.7)

        assertEquals(expected, state(RIDING))
        assertEquals(expected, state(RIDING.copy(routeId = 1)))
    }

    @Test
    fun `pauses keep the time they started`() = runTest {
        val ride = WidgetRide(24_600.0, 4_328_000)

        assertEquals(
            WidgetState.Paused(ride, sinceMs = 5),
            state(RIDING.copy(status = RideStatus.PAUSED, pausedSinceMs = 5)),
        )
        assertEquals(
            WidgetState.AutoPaused(ride, sinceMs = 5, routeProgress = null),
            state(RIDING.copy(status = RideStatus.AUTO_PAUSED, pausedSinceMs = 5)),
        )
        val onRoute = RIDING.copy(
            status = RideStatus.AUTO_PAUSED,
            pausedSinceMs = 5,
            route = progress(alongM = 3_000.0, remainingM = 1_000.0),
        )
        assertEquals(WidgetState.AutoPaused(ride, sinceMs = 5, routeProgress = 0.75f), state(onRoute))
    }

    @Test
    fun `a finished ride waits to be saved with its own line`() = runTest {
        previews[7] = listOf(
            PreviewPoint(-7.0, 110.0),
            PreviewPoint(-7.1, 110.1),
        )
        val state = assertIs<WidgetState.Unsaved>(state(RIDING.copy(status = RideStatus.FINISHED), activityId = 7))

        assertEquals(24_600.0, state.ride.distanceM)
        assertEquals(2, state.line.size)
    }

    @Test
    fun `unread data shows only a start button, but never hides a ride`() {
        assertEquals(WidgetState.Unknown, widgetState(LiveRide(), summary = null))
        assertIs<WidgetState.FreeRide>(widgetState(RIDING, summary = null))
        val onRoute = RIDING.copy(route = progress(alongM = 0.0, remainingM = 0.0))
        val state = assertIs<WidgetState.RouteRide>(widgetState(onRoute, summary = null))
        assertEquals(0f, state.progress)
        assertEquals(emptyList(), state.line)
    }

    private fun progress(alongM: Double, remainingM: Double) = RouteProgress(
        distanceAlongM = alongM,
        distanceRemainingM = remainingM,
        distanceFromRouteM = 0.0,
        isOffRoute = false,
        etaMs = null,
        remainingAscentM = null,
    )

    private companion object {
        val TUESDAY: LocalDate = LocalDate.of(2026, 11, 17)
        const val HOUR_MS = 3_600_000L
        const val DAY_MS = 24 * HOUR_MS
        val RIDING = LiveRide(
            status = RideStatus.RECORDING,
            distanceM = 24_600.0,
            movingMs = 4_328_000,
            avgSpeedMps = 5.7,
        )

        fun startOf(date: LocalDate): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
}
