package com.ridecomp.core.usecase

import com.ridecomp.core.config.MonthlyChallengeConfig
import com.ridecomp.core.model.ChallengeType
import com.ridecomp.core.model.PeriodTotals
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** T22.4: monthly challenge progress derived from the current month's totals (no DB, no migration). */
class MonthlyChallengeTest {
    @Test
    fun `below target is not achieved`() {
        val progress = monthlyChallengeProgress(PeriodTotals(rides = 1, distanceM = 10_000.0, ascentM = 100.0))

        val distance = progress.single { it.type == ChallengeType.DISTANCE }
        assertFalse(distance.isAchieved)
        assertEquals(10_000.0, distance.currentValue)
    }

    @Test
    fun `at or above target is achieved`() {
        val progress = monthlyChallengeProgress(
            PeriodTotals(
                rides = MonthlyChallengeConfig.RIDE_COUNT_TARGET,
                distanceM = MonthlyChallengeConfig.DISTANCE_TARGET_M,
                ascentM = MonthlyChallengeConfig.ASCENT_TARGET_M,
            ),
        )

        assertTrue(progress.all { it.isAchieved })
    }

    @Test
    fun `progress ratio is clamped to 1 past the target`() {
        val progress = monthlyChallengeProgress(
            PeriodTotals(distanceM = MonthlyChallengeConfig.DISTANCE_TARGET_M * 2),
        )

        assertEquals(1f, progress.single { it.type == ChallengeType.DISTANCE }.ratio)
    }

    @Test
    fun `returns one entry per challenge type`() {
        val progress = monthlyChallengeProgress(PeriodTotals())

        assertEquals(ChallengeType.entries.toSet(), progress.map { it.type }.toSet())
    }
}
