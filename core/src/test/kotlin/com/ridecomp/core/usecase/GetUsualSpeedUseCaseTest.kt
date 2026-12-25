package com.ridecomp.core.usecase

import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeActivityRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class GetUsualSpeedUseCaseTest {
    private val activities = FakeActivityRepository()
    private val speed = GetUsualSpeedUseCase(activities)

    private suspend fun ride(distanceM: Double, movingS: Long) {
        val id = activities.create(NewActivity("u$distanceM", "Ride", startedAtMs = 1))
        activities.finish(id, "Ride", RideTotals(movingS = movingS, distanceM = distanceM), endedAtMs = 2)
    }

    @Test
    fun `15 km per hour until there is a real ride, then the rider's own`() = runTest {
        ride(distanceM = 0.0, movingS = 2)
        assertEquals(15 / 3.6, speed(), 0.001)

        ride(distanceM = 10_000.0, movingS = 2_000)
        ride(distanceM = 20_000.0, movingS = 2_000)
        assertEquals(7.5, speed(), 0.001)
    }
}
