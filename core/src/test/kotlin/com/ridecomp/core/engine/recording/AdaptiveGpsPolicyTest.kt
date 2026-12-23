package com.ridecomp.core.engine.recording

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** GPS rate that follows the battery on long rides (T28.0, 12-FEATURE-SPECS §3.1). */
class AdaptiveGpsPolicyTest {
    private var minute = 0

    /** One percent less every [minutesPerPercent], read twice a minute; returns the intervals after each drop. */
    private fun AdaptiveGpsPolicy.drain(from: Int, to: Int, minutesPerPercent: Int): List<Long> =
        (from downTo to).map { percent ->
            repeat(minutesPerPercent) { read(percent) }
            intervalMs
        }

    private fun AdaptiveGpsPolicy.read(percent: Int, isCharging: Boolean = false): Boolean {
        val now = minute++ * MINUTE_MS
        return update(BatteryStatus(percent, isCharging), elapsedMs = now, nowMs = now)
    }

    @Test
    fun `without a planned length nothing changes`() {
        val policy = AdaptiveGpsPolicy(null)

        assertEquals(setOf(1_000L), policy.drain(from = 100, to = 5, minutesPerPercent = 2).toSet())
    }

    @Test
    fun `a battery that lasts keeps the normal rate`() {
        // 5 minutes a percent: 90 % last 7.5 h, the ride takes 6.
        val policy = AdaptiveGpsPolicy(6)

        assertEquals(setOf(1_000L), policy.drain(from = 100, to = 30, minutesPerPercent = 5).toSet())
    }

    @Test
    fun `a battery that does not last slows the gps down step by step`() {
        // 5 minutes a percent: 90 % last 7.5 h, the ride takes 16.
        val policy = AdaptiveGpsPolicy(16)

        val intervals = policy.drain(from = 100, to = 60, minutesPerPercent = 5)

        assertEquals(listOf(1_000L, 3_000L, 5_000L), intervals.distinct())
        // Measured from the first drop (99 %), 20 minutes before each step.
        assertEquals(5, intervals.indexOf(3_000L))
        assertEquals(9, intervals.indexOf(5_000L))
    }

    @Test
    fun `the normal rate returns once the battery lasts again`() {
        val policy = AdaptiveGpsPolicy(10)
        policy.drain(from = 100, to = 80, minutesPerPercent = 3)
        assertEquals(5_000L, policy.intervalMs)

        val intervals = policy.drain(from = 79, to = 40, minutesPerPercent = 15)

        assertEquals(1_000L, intervals.last())
        assertTrue(3_000L in intervals)
    }

    @Test
    fun `charging returns to the normal rate at once`() {
        val policy = AdaptiveGpsPolicy(24)
        policy.drain(from = 100, to = 80, minutesPerPercent = 5)

        assertTrue(policy.read(80, isCharging = true))
        assertEquals(1_000L, policy.intervalMs)
        assertFalse(policy.read(81, isCharging = true))
    }

    @Test
    fun `following a route the gps slows down less`() {
        val policy = AdaptiveGpsPolicy(24, isFollowingRoute = true)

        assertEquals(3_000L, policy.drain(from = 100, to = 20, minutesPerPercent = 5).last())
    }

    @Test
    fun `a level that rises without a charger starts the measurement anew`() {
        val policy = AdaptiveGpsPolicy(10)
        policy.drain(from = 100, to = 80, minutesPerPercent = 3)
        assertEquals(5_000L, policy.intervalMs)

        // The gauge corrects itself to 83 % and falls back slowly at first: too short to judge.
        policy.read(83)
        assertEquals(listOf(5_000L, 5_000L), policy.drain(from = 82, to = 81, minutesPerPercent = 15))
    }

    @Test
    fun `a long break does not count as a battery that lasts`() {
        val policy = AdaptiveGpsPolicy(16)
        policy.drain(from = 100, to = 80, minutesPerPercent = 5)
        assertEquals(5_000L, policy.intervalMs)

        // Two hours of lunch use 3 %.
        (79 downTo 77).forEach { percent ->
            repeat(40) {
                val now = minute++ * MINUTE_MS
                policy.update(BatteryStatus(percent, isCharging = false), now, now, isOnBreak = true)
            }
        }

        assertEquals(setOf(5_000L), policy.drain(from = 76, to = 66, minutesPerPercent = 5).toSet())
    }

    @Test
    fun `past the planned length an hour more is kept in mind`() {
        val policy = AdaptiveGpsPolicy(6)
        minute = 7 * 60

        // 2 minutes a percent: from 40 % one more hour just fits, from 38 % on it does not.
        val intervals = policy.drain(from = 60, to = 20, minutesPerPercent = 2)

        assertEquals(1_000L, intervals[60 - 45])
        assertEquals(3_000L, intervals[60 - 35])
    }

    private companion object {
        const val MINUTE_MS = 60_000L
    }
}
