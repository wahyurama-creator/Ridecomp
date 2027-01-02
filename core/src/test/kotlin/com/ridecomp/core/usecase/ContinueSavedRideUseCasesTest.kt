package com.ridecomp.core.usecase

import com.ridecomp.core.config.RecordingConfig
import com.ridecomp.core.engine.elevation.TerrainClimb
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.recording.RideAction
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.StravaUpload
import com.ridecomp.core.model.StravaUploadState
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.source.RideController
import com.ridecomp.core.testing.FakeActivityAnalysisRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeLocationSource
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeStravaUploadRepository
import com.ridecomp.core.testing.RecordingLogger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

private const val T0 = 1_767_225_600_000L
private const val ENDED = T0 + 3_600_000L

class ContinueSavedRideUseCasesTest {
    private val repository = FakeActivityRepository()
    private val analysis = FakeActivityAnalysisRepository(repository)
    private val uploads = FakeStravaUploadRepository()
    private val controller = FakeRideController()
    private val clock = FakeClock(ENDED + 60_000)
    private val location = FakeLocationSource()
    private val canContinue = ObserveCanContinueRideUseCase(repository, uploads, controller, clock)

    /** The service: the ride records as soon as it is told to resume. */
    private val service = object : RideController by controller {
        override fun perform(action: RideAction) {
            controller.perform(action)
            if (action == RideAction.RESUME) controller.live.value = LiveRide(status = RideStatus.RECORDING)
        }
    }

    private fun continueSaved(target: RideController = service) = ContinueSavedRideUseCase(
        canContinue,
        location,
        analysis,
        ContinueFinishedRideUseCase(target),
        RecordingLogger(),
    )

    private suspend fun savedRide(startedAtMs: Long = T0, endedAtMs: Long = ENDED): Long {
        val id = repository.create(NewActivity("u$startedAtMs", "Morning ride", startedAtMs))
        repository.finish(id, "Morning ride", RideTotals(distanceM = 24_410.0, ascentM = 200.0), endedAtMs)
        return id
    }

    @Test
    fun `the last ride can go on until 12 hours after it was saved`() = runTest {
        val id = savedRide()
        assertTrue(canContinue(id).first())

        clock.setWallClock(ENDED + RecordingConfig.CONTINUE_WINDOW_MS)
        assertTrue(canContinue(id).first())

        clock.setWallClock(ENDED + RecordingConfig.CONTINUE_WINDOW_MS + 1)
        assertFalse(canContinue(id).first())
    }

    @Test
    fun `a clock set back hides it`() = runTest {
        val id = savedRide()
        clock.setWallClock(ENDED - 1)

        assertFalse(canContinue(id).first())
    }

    @Test
    fun `only the last ride can go on`() = runTest {
        val older = savedRide()
        val last = savedRide(startedAtMs = ENDED + 1_000, endedAtMs = ENDED + 2_000)

        assertFalse(canContinue(older).first())
        assertTrue(canContinue(last).first())
    }

    @Test
    fun `not while another ride runs or waits to be saved`() = runTest {
        val id = savedRide()
        controller.live.value = LiveRide(status = RideStatus.PAUSED)
        assertFalse(canContinue(id).first())

        controller.live.value = LiveRide()
        repository.create(NewActivity("unsaved", "Unsaved", ENDED + 1_000))
        assertFalse(canContinue(id).first())
    }

    @Test
    fun `a ride on Strava can go on, except while its new version is on the way there`() = runTest {
        val id = savedRide()
        suspend fun allowed(stravaActivityId: Long?) = StravaUploadState.entries.filter { state ->
            uploads.save(StravaUpload(id, state, stravaActivityId = stravaActivityId, updatedAtMs = ENDED))
            canContinue(id).first()
        }

        assertEquals(StravaUploadState.entries.toList(), allowed(stravaActivityId = null))
        assertEquals(StravaUploadState.entries.filter { !it.isActive }, allowed(stravaActivityId = 900))
    }

    @Test
    fun `continuing opens the ride again as it was recorded and starts its timer`() = runTest {
        val id = savedRide()
        analysis.saveTerrainClimb(id, TerrainClimb(218.0, 210.0))
        analysis.markAnalyzed(id, version = 5, expectedVersion = 0)
        repository.markFitExported(id, "/files/ride.fit", ENDED)

        assertEquals(ContinueRideResult.CONTINUED, continueSaved()(id))

        val ride = assertNotNull(repository.get(id))
        assertEquals(ActivityStatus.PAUSED, ride.status)
        assertTrue(ride.isReopened)
        // The GPS climb goes on; the terrain's comes back when the ride is saved again.
        assertEquals(200.0, ride.totals.ascentM)
        assertNull(ride.gpsClimb)
        assertNull(ride.fitPath)
        assertNull(ride.fitExportedAtMs)
        assertEquals(listOf("${FakeRideController.RESUME_PREFIX}$id", "RESUME"), controller.commands)

        repository.finish(id, ride.name, ride.totals, ENDED + 120_000)
        assertEquals(listOf(id to 0), analysis.getPendingAnalysis(5, 10).map { it.activity.id to it.doneVersion })
        assertFalse(assertNotNull(repository.get(id)).isReopened)
    }

    @Test
    fun `a ride that may not go on is not touched`() = runTest {
        val id = savedRide()
        clock.setWallClock(ENDED + RecordingConfig.CONTINUE_WINDOW_MS + 1)

        assertEquals(ContinueRideResult.NOT_ALLOWED, continueSaved()(id))

        assertEquals(ActivityStatus.FINISHED, repository.get(id)?.status)
        assertTrue(controller.commands.isEmpty())
    }

    @Test
    fun `without the location permission the ride stays saved`() = runTest {
        val id = savedRide()
        location.isPermissionGrantedValue = false

        assertEquals(ContinueRideResult.NO_LOCATION, continueSaved()(id))

        assertEquals(ActivityStatus.FINISHED, repository.get(id)?.status)
        assertTrue(controller.commands.isEmpty())
    }

    @Test
    fun `a ride that does not record in time waits on the home page`() = runTest {
        val id = savedRide()

        assertEquals(ContinueRideResult.FAILED, continueSaved(controller)(id))

        assertEquals(id, repository.findRecoverable()?.id)
    }

    @Test
    fun `a service that cannot start is a failure, not a crash`() = runTest {
        val id = savedRide()
        val broken = object : RideController by controller {
            override fun resumeRecovered(activityId: Long) = error("simulated start failure")
        }

        assertEquals(ContinueRideResult.FAILED, continueSaved(broken)(id))
    }
}
