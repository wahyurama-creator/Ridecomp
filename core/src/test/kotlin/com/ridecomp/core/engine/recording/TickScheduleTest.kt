package com.ridecomp.core.engine.recording

import kotlin.test.Test
import kotlin.test.assertEquals

/** Once per second of the clock, however long the work of a second takes (T38.3e). */
class TickScheduleTest {
    /** Seconds in which the recorder worked, when each time takes [workMs] and waking up is [lateMs] off. */
    private fun seconds(count: Int, workMs: (Int) -> Long, lateMs: (Int) -> Long = { 0 }): List<Long> {
        var nowMs = 10_000_123L
        return List(count) { tick ->
            nowMs += TickSchedule.delayMs(nowMs) + lateMs(tick)
            (nowMs / 1_000).also { nowMs += workMs(tick) }
        }
    }

    private fun assertEverySecond(seconds: List<Long>) =
        assertEquals(List(seconds.size) { seconds.first() + it }, seconds)

    @Test
    fun `slow work misses no second`() {
        assertEverySecond(seconds(1_000, workMs = { 20 }))
        assertEverySecond(seconds(1_000, workMs = { if (it % 2 == 0) 900 else 5 }))
    }

    @Test
    fun `waking up early or late stays in its own second`() {
        assertEverySecond(seconds(1_000, workMs = { 15 }, lateMs = { (it % 5 - 2) * 20L }))
    }

    @Test
    fun `work longer than a second skips to the next one`() {
        val seconds = seconds(100, workMs = { if (it == 50) 1_600 else 10 })

        assertEquals(listOf(1L, 2L), seconds.zipWithNext { a, b -> b - a }.distinct())
        assertEquals(1, seconds.zipWithNext { a, b -> b - a }.count { it == 2L })
    }
}
