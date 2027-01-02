package com.ridecomp.core.usecase

import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeRideController
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveSavedRidesUseCaseTest {
    private val activities = FakeActivityRepository()
    private val rides = FakeRideController()
    private var signals = 0

    private fun TestScope.observe() {
        backgroundScope.launch { ObserveSavedRidesUseCase(activities, rides)().collect { signals++ } }
    }

    private suspend fun save(uuid: String): Long =
        activities.create(NewActivity(uuid, "Ride", 1)).also { activities.finish(it, "Ride", RideTotals(), 2) }

    @Test
    fun `a signal at the start and for each ride saved or deleted`() = runTest(UnconfinedTestDispatcher()) {
        observe()
        assertEquals(1, signals)
        val id = save("a")
        assertEquals(2, signals)
        activities.create(NewActivity("unfinished", "Ride", 1))
        assertEquals(2, signals)
        activities.delete(id)
        assertEquals(3, signals)
    }

    @Test
    fun `nothing during a ride and one signal after it, also when the count is the same again`() =
        runTest(UnconfinedTestDispatcher()) {
            save("a")
            observe()

            // A saved ride that is continued: one less during the ride, the same number after it.
            rides.live.value = LiveRide(status = RideStatus.RECORDING)
            val other = save("b")
            activities.delete(other)
            rides.live.value = LiveRide(status = RideStatus.PAUSED)
            assertEquals(1, signals)

            rides.live.value = LiveRide()
            assertEquals(2, signals)
        }
}
