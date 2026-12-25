package com.ridecomp.feature.history

import com.ridecomp.core.engine.elevation.TerrainHeights
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.GuideTip
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.RiderProfile
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.usecase.AnalysisSectionKind
import com.ridecomp.core.usecase.AnalysisStatKind
import com.ridecomp.core.usecase.ClimbRecalculation
import com.ridecomp.feature.history.viewmodel.ActivityDetailUiEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** What the ride detail shows (T1.13, T11.2, T27.5). */
class ActivityDetailViewModelTest : ActivityDetailTestBase() {
    @Test
    fun `the climb is worked out again once its data is stored, and the elevation numbers follow`() = runTest {
        val id = repository.create(NewActivity("u1", "Ride", 0))
        repository.appendSamples(
            id,
            (0..400).map {
                RideSample(
                    it * 1_000L,
                    -7.0 + it * 0.0001,
                    110.0,
                    altitudeM = 50.0,
                    distanceM = it * 11.0,
                    speedMps = 11.0,
                )
            },
        )
        repository.finish(id, "Ride", RideTotals(distanceM = 4_400.0, ascentM = 312.0, descentM = 305.0), 400_000)
        val viewModel = detailViewModel(id)
        val state = viewModel.uiState
        assertEquals("Jawa Tengah" to false, state.value.climbData?.let { it.region.name to it.isStored })

        elevation.add("elevation-jawa-tengah", 1_000)
        assertEquals(true, state.value.climbData?.isStored)
        viewModel.onEvent(ActivityDetailUiEvent.RecalculateClimb)
        assertEquals(ClimbRecalculation.OUTSIDE_DATA, state.value.climbResult)
        assertEquals(312.0, state.value.ascent())

        terrain.heights = TerrainHeights { _, _ -> 50.0 }
        viewModel.onEvent(ActivityDetailUiEvent.RecalculateClimb)
        assertFalse(state.value.isClimbCalculating)
        assertEquals(ClimbRecalculation.DONE, state.value.climbResult)
        assertEquals(0.0, state.value.ascent())
        assertEquals(312.0, state.value.activity?.gpsClimb?.ascentM)
    }

    @Test
    fun `detail no longer offers a ride deleted while another screen was open`() = runTest {
        val points = listOf(RoutePoint(0.0, 0.0, null, 0.0))
        val route = routeRepository.save(NewRoute("Loop", null, points, distanceM = 1_000.0, ascentM = 0.0, 0L))
        val (own, other) = listOf(1L, 2L).map { startedAt ->
            val id = repository.create(NewActivity("u$startedAt", "Ride", startedAt, routeId = route))
            repository.appendSamples(id, listOf(RideSample(timeMs = startedAt, latDeg = 0.0, lonDeg = 0.0)))
            repository.finish(id, "Ride", RideTotals(distanceM = 1_000.0), endedAtMs = 2_000L)
            repository.saveRouteTime(id, routeMovingMs = startedAt * 100_000)
            id
        }
        val viewModel = detailViewModel(own)
        viewModel.onEvent(ActivityDetailUiEvent.Shown)
        assertEquals(listOf(other), viewModel.uiState.value.comparable?.others?.map { it.activity.id })

        repository.delete(other)
        viewModel.onEvent(ActivityDetailUiEvent.Shown)

        assertEquals(emptyList(), viewModel.uiState.value.comparable?.others)
    }

    @Test
    fun `detail shows the ride and its sections in display units`() = runTest {
        val id = savedRide(FakeClock.DEFAULT_START_MS)
        repository.appendSamples(id, (1..10).map { RideSample(it * 1_000L, distanceM = it * 1_000.0, speedMps = 10.0) })

        val state = detailViewModel(id).uiState.value

        assertEquals(ActivityStatus.FINISHED, state.activity?.status)
        val speed = state.sections.single { it.kind == AnalysisSectionKind.SPEED }.values
        assertEquals(10, speed.size)
        assertEquals(36.0, speed.first().y)
        assertEquals(1.0, speed.first().x)
        // No altitude or sensor data: those sections are hidden.
        assertEquals(listOf(AnalysisSectionKind.SPEED), state.sections.map { it.kind })
        // Without a barometer the climbing is labelled as a GPS estimate.
        assertTrue(state.isAscentEstimated)
    }

    @Test
    fun `section numbers use the ride totals and the route follows the gps points`() = runTest {
        val id = repository.create(NewActivity("u1", "Ride", FakeClock.DEFAULT_START_MS))
        val totals = RideTotals(distanceM = 5_000.0, movingS = 1_000, avgSpeedMps = 5.0, maxSpeedMps = 10.0)
        repository.finish(id, "Ride", totals, FakeClock.DEFAULT_START_MS + 1_000)
        repository.appendSamples(
            id,
            (1..5).map {
                RideSample(
                    it * 1_000L,
                    latDeg = -7.0 + it * 0.001,
                    lonDeg = 110.0,
                    distanceM = it * 10.0,
                    speedMps = 4.0,
                )
            } + RideSample(6_000L, distanceM = 60.0, speedMps = 4.0),
        )

        val state = detailViewModel(id).uiState.value

        val stats = state.sections.single { it.kind == AnalysisSectionKind.SPEED }.stats
        assertEquals(
            listOf(AnalysisStatKind.AVG, AnalysisStatKind.MAX, AnalysisStatKind.MOVING_TIME),
            stats.map { it.kind },
        )
        assertEquals(18.0, stats[0].value, DELTA)
        assertEquals(36.0, stats[1].value, DELTA)
        // Times stay in seconds: not converted like the speeds (T11.3).
        assertEquals(1_000.0, stats[2].value, DELTA)
        // The last sample has no fix: left out of the route.
        assertEquals(5, state.route.size)
    }

    @Test
    fun `speed by kilometer is in display units and cadence keeps its ranges`() = runTest {
        val id = savedRide(FakeClock.DEFAULT_START_MS)
        repository.appendSamples(
            id,
            (0..500).map {
                RideSample(it * 1_000L, distanceM = it * 10.0, speedMps = 10.0, cadenceRpm = if (it < 400) 85 else 0)
            },
        )

        val state = detailViewModel(id).uiState.value

        // 5 km: a bar every 0.5 km.
        assertEquals(0.5, state.speedSplits?.step)
        assertEquals(List(10) { 36.0 }, state.speedSplits?.speeds?.map { it?.let(Math::rint) })
        assertEquals(400L, state.cadence.single { it.low == 80 }.seconds)
    }

    @Test
    fun `a ride without heart rate shows the sensor card until it is closed`() = runTest {
        val id = savedRide(FakeClock.DEFAULT_START_MS)
        repository.appendSamples(id, (1..5).map { RideSample(it * 1_000L, distanceM = it * 10.0, speedMps = 5.0) })
        val viewModel = detailViewModel(id)
        assertTrue(viewModel.uiState.value.isHeartRateTipShown)

        viewModel.onEvent(ActivityDetailUiEvent.DismissHeartRateTip)

        assertFalse(viewModel.uiState.value.isHeartRateTipShown)
        assertTrue(GuideTip.HEART_RATE_ZONES in guide.observe().first().dismissed)
    }

    @Test
    fun `a ride with heart rate shows its zones, or asks for hr max`() = runTest {
        val id = savedRide(FakeClock.DEFAULT_START_MS)
        repository.appendSamples(id, (1..5).map { RideSample(it * 1_000L, distanceM = it * 10.0, heartRateBpm = 150) })

        val viewModel = detailViewModel(id)
        val missing = viewModel.uiState.value
        assertTrue(missing.isHrMaxMissing)
        assertFalse(missing.isHeartRateTipShown)

        // Filled in from this page: the zones appear without opening the ride again.
        profiles.save(RiderProfile(hrMaxBpm = 200))
        val zones = assertNotNull(viewModel.uiState.value.heartRateZones)
        assertEquals(200, zones.hrMaxBpm)
        assertFalse(zones.isEstimated)
        assertEquals(5L, zones.zones[2].seconds)
    }

    @Test
    fun `sensor sections appear when the ride has sensor data`() = runTest {
        val id = savedRide(FakeClock.DEFAULT_START_MS)
        repository.appendSamples(
            id,
            (1..5).map {
                RideSample(it * 1_000L, distanceM = it * 10.0, heartRateBpm = 140, cadenceRpm = 85, powerW = 200)
            },
        )

        val sections = detailViewModel(id).uiState.value.sections

        // Page order (T11.2): heart rate, power, cadence; no speed or elevation data, so those are hidden.
        assertEquals(
            listOf(AnalysisSectionKind.HEART_RATE, AnalysisSectionKind.POWER, AnalysisSectionKind.CADENCE),
            sections.map { it.kind },
        )
        assertEquals(200.0, sections.single { it.kind == AnalysisSectionKind.POWER }.values.first().y)
    }
}

private const val DELTA = 1e-9
