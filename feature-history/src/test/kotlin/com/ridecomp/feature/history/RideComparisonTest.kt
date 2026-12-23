package com.ridecomp.feature.history

import com.ridecomp.core.engine.ghost.RidePart
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeRouteRepository
import com.ridecomp.core.testing.FakeSegmentRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.CompareRidesUseCase
import com.ridecomp.core.usecase.GetComparableRidesUseCase
import com.ridecomp.core.usecase.GetGhostCandidatesUseCase
import com.ridecomp.core.usecase.LoadRouteTimelineUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.history.model.ComparisonCells
import com.ridecomp.feature.history.model.ComparisonMetric
import com.ridecomp.feature.history.model.Verdict
import com.ridecomp.feature.history.model.compareParts
import com.ridecomp.feature.history.viewmodel.RideComparisonArgs
import com.ridecomp.feature.history.viewmodel.RideComparisonUiEvent
import com.ridecomp.feature.history.viewmodel.RideComparisonViewModel
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

private const val METER_IN_LAT_DEG = 1.0 / 111_320.0
private const val ROUTE_M = 2_000.0

/** T29.2: the comparison screen and the values in its tables. */
@OptIn(ExperimentalCoroutinesApi::class)
class RideComparisonTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val activities = FakeActivityRepository()
    private val routes = FakeRouteRepository()
    private val formatter = UnitFormatter(UnitSystem.METRIC, Locale.ROOT)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(id: Long, otherId: Long?): RideComparisonViewModel {
        val loadTimeline = LoadRouteTimelineUseCase(activities)
        return RideComparisonViewModel(
            RideComparisonArgs(id, otherId),
            GetComparableRidesUseCase(activities, routes, GetGhostCandidatesUseCase(routes, activities, loadTimeline)),
            CompareRidesUseCase(activities, routes, FakeSegmentRepository(activities), loadTimeline),
            ObserveRideSettingsUseCase(FakeSettingsRepository()),
            TestDispatcherProvider(dispatcher),
        )
    }

    private suspend fun saveRoute(): Long {
        val points = (0..20).map { RoutePoint(-7.0 + it * 100 * METER_IN_LAT_DEG, 110.0, null, it * 100.0) }
        return routes.save(NewRoute("Loop", null, points, ROUTE_M, ascentM = 0.0, createdAtMs = 0))
    }

    private suspend fun ride(routeId: Long, mps: Double, heartRateBpm: Int? = null): Long {
        val id = activities.create(NewActivity("u", "Ride", startedAtMs = 0, routeId = routeId))
        val seconds = (ROUTE_M / mps).toInt()
        val samples = (0..seconds).map {
            RideSample(
                timeMs = it * 1_000L,
                latDeg = -7.0 + it * mps * METER_IN_LAT_DEG,
                lonDeg = 110.0,
                gpsAccuracyM = 5.0,
                heartRateBpm = heartRateBpm,
            )
        }
        activities.appendSamples(id, samples)
        activities.finish(id, "Ride", RideTotals(movingS = seconds.toLong(), distanceM = ROUTE_M), seconds * 1_000L)
        return id
    }

    @Test
    fun `two rides are compared and the tables follow the chosen metric`() = runTest {
        val route = saveRoute()
        val own = ride(route, mps = 8.0, heartRateBpm = 140)
        val other = ride(route, mps = 10.0)
        val viewModel = viewModel(own, other)

        val state = viewModel.uiState.value
        assertEquals("Loop", state.rides?.route?.name)
        assertEquals(other, state.other?.activity?.id)
        assertEquals(2, assertNotNull(state.comparison).splits.size)
        assertTrue(state.hasHeartRate)
        assertFalse(state.isAlone)

        viewModel.onEvent(RideComparisonUiEvent.ShowMetric(ComparisonMetric.SPEED))
        assertEquals(ComparisonMetric.SPEED, viewModel.uiState.value.metric)
    }

    @Test
    fun `the only ride on its route has nothing to compare with`() = runTest {
        val state = viewModel(ride(saveRoute(), mps = 8.0), otherId = null).uiState.value

        assertTrue(state.isAlone)
        assertNull(state.comparison)
    }

    @Test
    fun `a deleted ride ends in the error, not in the empty state`() = runTest {
        val state = viewModel(id = 99, otherId = 98).uiState.value

        assertTrue(state.isLoaded)
        assertFalse(state.isAlone)
        assertNull(state.rides)
    }

    @Test
    fun `the difference fits the two values as they are shown`() {
        // 2:20.1 and 2:16.9 are 3.2 s apart but shown four apart.
        val own = RidePart(140_100, speedMps = 7.0, heartRateBpm = 141)
        val other = RidePart(136_900, speedMps = 7.3, heartRateBpm = 144)

        assertEquals(
            ComparisonCells("2:20", "2:16", "+0:04", Verdict.SLOWER),
            compareParts(own, other, ComparisonMetric.TIME, formatter),
        )
        assertEquals(
            ComparisonCells("25.2", "26.3", "−1.1", Verdict.SLOWER),
            compareParts(own, other, ComparisonMetric.SPEED, formatter),
        )
        assertEquals(
            ComparisonCells("141", "144", "−3", Verdict.NEUTRAL),
            compareParts(own, other, ComparisonMetric.HEART_RATE, formatter),
        )
        assertEquals(Verdict.FASTER, compareParts(other, own, ComparisonMetric.SPEED, formatter).verdict)
    }

    @Test
    fun `equal values have no sign and missing ones no difference`() {
        val part = RidePart(60_000, speedMps = 8.0, heartRateBpm = null)

        assertEquals("0:00", compareParts(part, part, ComparisonMetric.TIME, formatter).delta)
        assertEquals("0.0", compareParts(part, part, ComparisonMetric.SPEED, formatter).delta)
        assertEquals("--", compareParts(part, part, ComparisonMetric.HEART_RATE, formatter).delta)
    }
}
