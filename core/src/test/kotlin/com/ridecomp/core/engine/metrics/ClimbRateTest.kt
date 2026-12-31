package com.ridecomp.core.engine.metrics

import java.util.Random
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The grade for POWER EST from the last seconds of the barometer (T38.3b). */
class ClimbRateTest {
    private val climb = ClimbRate()

    private fun feed(seconds: IntRange, altitudeM: (Int) -> Double) =
        seconds.forEach { climb.add(altitudeM(it), it * 1_000L) }

    @Test
    fun `steady climb`() {
        feed(0..20) { it * 0.3 }

        assertEquals(5.0, assertNotNull(climb.gradePercent(20_000, speedMps = 6.0)), absoluteTolerance = 1e-6)
    }

    @Test
    fun `most of a hill is known five seconds after it began`() {
        feed(0..20) { 0.0 }
        feed(21..25) { (it - 20) * 0.3 }

        assertTrue(assertNotNull(climb.gradePercent(25_000, speedMps = 6.0)) > 2.5)
    }

    @Test
    fun `missed readings do not make it steeper`() {
        (0..20).filter { it % 3 != 0 }.forEach { climb.add(it * 0.3, it * 1_000L) }

        assertEquals(5.0, assertNotNull(climb.gradePercent(20_000, speedMps = 6.0)), absoluteTolerance = 1e-6)
    }

    @Test
    fun `the noise of a phone barometer stays below one percent`() {
        val random = Random(1)
        val grades = (0..2_000).mapNotNull {
            climb.add(random.nextGaussian() * 0.15, it * 1_000L)
            climb.gradePercent(it * 1_000L, speedMps = 7.0)
        }

        assertTrue(grades.map(::abs).average() < 0.4)
        assertTrue(abs(grades.average()) < 0.02)
    }

    @Test
    fun `a wrong reading is not steeper than any road`() {
        feed(0..20) { 0.0 }
        climb.add(500.0, 21_000L)

        assertEquals(30.0, climb.gradePercent(21_000, speedMps = 6.0))
        assertEquals(-30.0, ClimbRate().apply { repeat(9) { add(-9.0 * it, it * 1_000L) } }.gradePercent(8_000, 6.0))
    }

    @Test
    fun `nothing without enough fresh readings or speed`() {
        assertNull(climb.gradePercent(0, speedMps = 6.0))
        feed(0..2) { 1.0 }
        assertNull(climb.gradePercent(2_000, speedMps = 6.0))
        feed(3..20) { 1.0 }
        assertNotNull(climb.gradePercent(20_000, speedMps = 6.0))
        assertNull(climb.gradePercent(20_000, speedMps = 0.0))
        assertNull(climb.gradePercent(29_000, speedMps = 6.0))
    }

    @Test
    fun `a phone that reports many times a second keeps the same window`() {
        (0..2_000).forEach { climb.add(it * 0.003, it * 10L) }

        assertEquals(5.0, assertNotNull(climb.gradePercent(20_000, speedMps = 6.0)), absoluteTolerance = 1e-6)
    }

    @Test
    fun `a clock set back starts over`() {
        feed(100..120) { 5.0 }
        feed(0..3) { 9.0 }

        assertEquals(0.0, climb.gradePercent(3_000, speedMps = 6.0))
    }
}
