package com.ridecomp.core.usecase

import com.ridecomp.core.engine.efforts.BestEffortKey
import com.ridecomp.core.engine.elevation.TerrainClimb
import com.ridecomp.core.engine.elevation.TerrainHeights
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.testing.FakeActivityAnalysisRepository
import com.ridecomp.core.testing.FakeActivityProfileRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBestEffortRepository
import com.ridecomp.core.testing.FakePressureSource
import com.ridecomp.core.testing.FakeTerrainSource
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest

/** The climb of a ride from the terrain instead of GPS (T27.3c, D-252). */
class ClimbUseCasesTest {
    private val dispatcher = StandardTestDispatcher()
    private val dispatchers = TestDispatcherProvider(dispatcher)
    private val activities = FakeActivityRepository()
    private val analysis = FakeActivityAnalysisRepository(activities)
    private val efforts = FakeBestEffortRepository(activities)
    private val kindOf = GetActivityKindUseCase(FakeActivityProfileRepository())
    private val readTrack = ReadRideTrackUseCase(activities, dispatchers)
    private val records = BestEffortsStep(efforts, EvaluateBestEffortsUseCase(efforts, kindOf, dispatchers), kindOf)
    private val terrain = FakeTerrainSource(HILL)

    private fun correct(hasBarometer: Boolean = false) =
        CorrectRideClimbUseCase(terrain, analysis, FakePressureSource(hasBarometer))

    private fun analyze(hasBarometer: Boolean = false) = AnalyzeActivitiesUseCase(
        analysis,
        readTrack,
        listOf(records),
        AnalysisRequests(),
        RecordingLogger(),
        correct(hasBarometer),
    )

    private val recalculate = RecalculateRideClimbUseCase(activities, readTrack, correct(), records, RecordingLogger())

    /** 4 km north with a climb of 312 m by GPS. */
    private fun ride() {
        activities.put(
            Activity(
                id = ID,
                uuid = "u",
                name = "Ride",
                status = ActivityStatus.FINISHED,
                startedAtMs = 0,
                endedAtMs = 400_000,
                totals = RideTotals(distanceM = 4_000.0, ascentM = GPS.ascentM, descentM = GPS.descentM),
                lastCheckpointAtMs = 0,
            ),
        )
        activities.samples[ID] = (0..400).map {
            RideSample(it * 1_000L, latDeg = START_LAT + it * 10 / M_PER_DEG, lonDeg = 110.0, distanceM = it * 10.0)
        }.toMutableList()
    }

    private suspend fun stored() = requireNotNull(activities.get(ID))

    private fun climbRecord() =
        efforts.stored.value[ID]?.second?.first { it.effort.key == BestEffortKey.MOST_ASCENT }?.effort?.value

    @Test
    fun `a ride just saved gets the climb of the terrain, its record too, and keeps the gps numbers`() =
        runTest(dispatcher) {
            ride()

            analyze()()

            assertEquals(95.0, stored().totals.ascentM, 0.5)
            assertEquals(95.0, stored().totals.descentM, 0.5)
            assertEquals(GPS, stored().gpsClimb)
            assertEquals(stored().totals.ascentM, climbRecord())
        }

    @Test
    fun `an older ride changes only when asked, and a second time keeps the first gps numbers`() = runTest(dispatcher) {
        ride()
        activities.analyzedVersions[ID] = 1

        analyze()()
        assertEquals(GPS.ascentM, stored().totals.ascentM)
        assertNull(stored().gpsClimb)

        assertEquals(ClimbRecalculation.DONE, recalculate(ID))
        assertEquals(ClimbRecalculation.DONE, recalculate(ID))
        assertEquals(95.0, stored().totals.ascentM, 0.5)
        assertEquals(GPS, stored().gpsClimb)
        assertEquals(stored().totals.ascentM, climbRecord())
    }

    @Test
    fun `a barometer, no data or a part without data leaves the ride unchanged`() = runTest(dispatcher) {
        ride()

        analyze(hasBarometer = true)()
        assertEquals(GPS.ascentM, climbRecord())
        terrain.heights = null
        assertEquals(ClimbRecalculation.OUTSIDE_DATA, recalculate(ID))
        terrain.heights = TerrainHeights { latDeg, _ -> if (latDeg > START_LAT + 0.01) null else 10.0 }
        assertEquals(ClimbRecalculation.OUTSIDE_DATA, recalculate(ID))

        assertEquals(GPS.ascentM, stored().totals.ascentM)
        assertNull(stored().gpsClimb)
        assertEquals(ClimbRecalculation.FAILED, recalculate(ID + 1))
    }

    @Test
    fun `unreadable climb data costs a new ride nothing but the correction`() = runTest(dispatcher) {
        ride()
        terrain.heights = TerrainHeights { _, _ -> throw IOException("disk") }

        analyze()()

        assertEquals(GPS.ascentM, climbRecord())
        assertNull(stored().gpsClimb)
        assertEquals(ClimbRecalculation.FAILED, recalculate(ID))
    }

    private companion object {
        const val ID = 1L
        const val START_LAT = -7.5
        const val M_PER_DEG = 111_194.93
        val GPS = TerrainClimb(ascentM = 312.0, descentM = 305.0)

        /** 100 m up and down again. */
        val HILL = TerrainHeights { latDeg, _ ->
            val northM = (latDeg - START_LAT) * M_PER_DEG
            if (northM < 2_000) northM * 0.05 else 200 - northM * 0.05
        }
    }
}
