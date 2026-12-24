package com.ridecomp.feature.ride

import com.ridecomp.feature.ride.model.TrainingTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrainingTargetTest {
    @Test
    fun `the ring fills up to the target and not past it`() {
        val half = TrainingTarget(targetMin = 40, riddenMin = 10)
        assertEquals(0.25f, half.fraction)
        assertEquals(30, half.leftMin)
        assertFalse(half.isReached)

        val over = TrainingTarget(targetMin = 40, riddenMin = 55)
        assertEquals(1f, over.fraction)
        assertEquals(0, over.leftMin)
        assertTrue(over.isReached)
    }

    @Test
    fun `a rest day has no target to reach`() {
        val rest = TrainingTarget(targetMin = 0, riddenMin = 25)
        assertEquals(0f, rest.fraction)
        assertFalse(rest.isReached)
    }
}
