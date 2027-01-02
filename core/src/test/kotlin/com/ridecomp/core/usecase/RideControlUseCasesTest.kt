package com.ridecomp.core.usecase

import app.cash.turbine.test
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.recording.RideAction
import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeActivityAnalysisRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBatteryLevelSource
import com.ridecomp.core.testing.FakeLocationSource
import com.ridecomp.core.testing.FakeRideController
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class RideControlUseCasesTest {
    private val controller = FakeRideController()

    @Test
    fun `start and actions go to the controller`() {
        StartRideUseCase(controller)(profileId = 3)
        PerformRideActionUseCase(controller)(RideAction.LAP)

        assertEquals(listOf(FakeRideController.START, "LAP"), controller.commands)
        assertEquals(3, controller.startedProfileId)
        assertNull(controller.startedWorkoutId)
    }

    @Test
    fun `a chosen workout is passed to the controller`() {
        StartRideUseCase(controller)(profileId = null, workoutId = 9)

        assertEquals(9, controller.startedWorkoutId)
    }

    @Test
    fun `a chosen ghost is passed to the controller`() {
        StartRideUseCase(controller)(profileId = null, routeId = 2, ghostActivityId = 7)

        assertEquals(7, controller.startedGhostId)
    }

    @Test
    fun `recovery choices`() = runTest {
        val repository = FakeActivityRepository()
        val id = repository.create(NewActivity("u", "Ride", 0))
        val handle = HandleRecoveredRideUseCase(controller, repository)

        handle(id, RecoveryChoice.RESUME)
        handle(id, RecoveryChoice.SAVE)
        handle(id, RecoveryChoice.DISCARD)

        assertEquals(
            listOf(
                "${FakeRideController.RESUME_PREFIX}$id",
                "RESUME",
                "${FakeRideController.RESUME_PREFIX}$id",
                "FINISH",
                "SAVE",
            ),
            controller.commands,
        )
        assertNull(repository.get(id))
    }

    @Test
    fun `a saved ride opened again is never discarded with its old part`() = runTest {
        val repository = FakeActivityRepository()
        val id = repository.create(NewActivity("u", "Ride", 0))
        repository.finish(id, "Ride", RideTotals(), endedAtMs = 10)
        FakeActivityAnalysisRepository(repository).reopen(id)

        HandleRecoveredRideUseCase(controller, repository)(id, RecoveryChoice.DISCARD)

        assertNotNull(repository.get(id))
    }

    @Test
    fun `continuing a finished ride recovers it and starts its timer again`() = runTest {
        assertFalse(ContinueFinishedRideUseCase(controller)(activityId = 4))

        assertEquals(listOf("${FakeRideController.RESUME_PREFIX}4", "RESUME"), controller.commands)
    }

    @Test
    fun `gps status without permission or with gps off never starts gps`() = runTest {
        val noPermission = FakeLocationSource(isPermissionGrantedValue = false)
        ObserveGpsStatusUseCase(noPermission)().test {
            assertEquals(GpsStatus.NoPermission, awaitItem())
            awaitComplete()
        }
        val gpsOff = FakeLocationSource(isGpsEnabledValue = false)
        ObserveGpsStatusUseCase(gpsOff)().test {
            assertEquals(GpsStatus.Disabled, awaitItem())
            awaitComplete()
        }
        assertEquals(0, noPermission.activeCollectors + gpsOff.activeCollectors)
    }

    @Test
    fun `an indoor ride uses no gps but still needs the location permission`() = runTest {
        val source = FakeLocationSource()
        ObserveGpsStatusUseCase(source)(isGpsUsed = false).test {
            assertEquals(GpsStatus.NotUsed, awaitItem())
            awaitComplete()
        }
        source.isPermissionGrantedValue = false
        ObserveGpsStatusUseCase(source)(isGpsUsed = false).test {
            assertEquals(GpsStatus.NoPermission, awaitItem())
            awaitComplete()
        }
        assertEquals(0, source.activeCollectors)
    }

    @Test
    fun `gps availability never starts the gps`() {
        val source = FakeLocationSource()
        assertEquals(GpsAvailability.READY, CheckGpsAvailabilityUseCase(source)())
        assertEquals(
            GpsAvailability.DISABLED,
            CheckGpsAvailabilityUseCase(FakeLocationSource(isGpsEnabledValue = false))(),
        )
        assertEquals(0, source.activeCollectors)
    }

    @Test
    fun `gps status goes from searching to ready and stops gps when not collected`() = runTest {
        val source = FakeLocationSource()

        ObserveGpsStatusUseCase(source)().test {
            assertEquals(GpsStatus.Searching(), awaitItem())
            source.fixesFlow.emit(LocationFix(0, -7.0, 110.0, null, 80.0, null))
            assertEquals(GpsStatus.Searching(80.0), awaitItem())
            source.fixesFlow.emit(LocationFix(1, -7.0, 110.0, null, 6.0, null))
            assertEquals(GpsStatus.Ready(6.0, WeatherArea(-700, 11_000)), awaitItem())
            assertEquals(1, source.activeCollectors)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, source.activeCollectors)
    }

    @Test
    fun `battery and live state are exposed`() {
        assertEquals(80, ReadBatteryUseCase(FakeBatteryLevelSource())()?.percent)
        val observe = ObserveLiveRideUseCase(controller)
        assertFalse(observe().value.isRideInProgress())
        controller.live.value = LiveRide(status = RideStatus.FINISHED)
        assertTrue(observe().value.isRideInProgress())
        assertNull(observe.activeActivityId().value)
    }
}
