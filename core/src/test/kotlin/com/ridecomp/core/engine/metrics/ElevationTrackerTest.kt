package com.ridecomp.core.engine.metrics

import kotlin.math.PI
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ElevationTrackerTest {
    @Test
    fun `gps noise of plus minus 3 m on flat ground adds no ascent`() {
        val tracker = ElevationTracker(AltitudeSource.GPS)
        val noise = listOf(0.0, 3.0, -3.0, 2.5, -2.0, 3.0, -3.0, 1.0, -2.5, 3.0)

        repeat(30) { second ->
            tracker.add(100.0 + noise[second % noise.size], null, distanceM = second * 8.0, isMoving = true)
        }

        assertEquals(0.0, tracker.snapshot().ascentM)
        assertEquals(0.0, tracker.snapshot().descentM)
    }

    @Test
    fun `gps spikes of hundreds of meters on a flat road add no ascent`() {
        // Seen on a phone without a barometer (D-148): single readings 300 m off, and short runs of them.
        val tracker = ElevationTracker(AltitudeSource.GPS)
        repeat(1_800) { second ->
            val spike = when {
                second % 137 == 0 -> 300.0
                second % 211 in 0..4 -> -250.0
                else -> 0.0
            }
            tracker.add(40.0 + spike, null, distanceM = second * 5.0, isMoving = true)
        }

        assertEquals(0.0, tracker.snapshot().ascentM)
    }

    @Test
    fun `steady climb is counted as ascent`() {
        val tracker = ElevationTracker(AltitudeSource.GPS)

        // 0.4 m per second for 120 s = 48 m climb.
        (0..120).forEach { tracker.add(100.0 + it * 0.4, null, distanceM = it * 8.0, isMoving = true) }

        val ascent = tracker.snapshot().ascentM
        assertTrue(ascent in 36.0..48.0, "ascent was $ascent")
    }

    @Test
    fun `descent is counted separately`() {
        val tracker = ElevationTracker(AltitudeSource.BAROMETER)

        (0..120).forEach { tracker.add(200.0 - it * 0.5, null, distanceM = it * 10.0, isMoving = true) }

        assertTrue(tracker.snapshot().descentM > 45.0)
        assertEquals(0.0, tracker.snapshot().ascentM)
    }

    @Test
    fun `altitude changes while paused are not counted`() {
        val tracker = ElevationTracker(AltitudeSource.GPS)

        (0..60).forEach { tracker.add(100.0 + it, null, distanceM = 0.0, isMoving = false) }

        assertEquals(0.0, tracker.snapshot().ascentM)
        assertNotNull(tracker.snapshot().altitudeM)
    }

    @Test
    fun `grade on a steady 5 percent road`() {
        val tracker = ElevationTracker(AltitudeSource.BAROMETER)

        // 6 m/s with 0.3 m/s climb = 5 %.
        (0..60).forEach { tracker.add(50.0 + it * 0.3, null, distanceM = it * 6.0, isMoving = true) }

        assertEquals(5.0, requireNotNull(tracker.snapshot().gradePercent), absoluteTolerance = 0.2)
    }

    @Test
    fun `grade needs at least 30 m of distance`() {
        val tracker = ElevationTracker(AltitudeSource.GPS)

        (0..4).forEach { tracker.add(100.0 + it, null, distanceM = it * 5.0, isMoving = true) }

        assertNull(tracker.snapshot().gradePercent)
    }

    @Test
    fun `grade is clamped to 30 percent`() {
        val tracker = ElevationTracker(AltitudeSource.BAROMETER)

        (0..40).forEach { tracker.add(it * 5.0, null, distanceM = it * 5.0, isMoving = true) }

        assertEquals(30.0, tracker.snapshot().gradePercent)
    }

    @Test
    fun `barometer offset from the first gps altitude never creates a fake climb`() {
        val tracker = ElevationTracker(AltitudeSource.BAROMETER)
        (0..20).forEach { tracker.add(10.0, null, distanceM = it * 5.0, isMoving = true) }

        // GPS says we are at 300 m: the offset is +290 m.
        (21..60).forEach { tracker.add(10.0, gpsAltitudeM = 300.0, distanceM = it * 5.0, isMoving = true) }

        assertEquals(0.0, tracker.snapshot().ascentM)
        assertEquals(300.0, requireNotNull(tracker.snapshot().altitudeM), absoluteTolerance = 0.01)
    }

    @Test
    fun `until gps gives a height the barometer only counts climbs`() {
        val tracker = ElevationTracker(AltitudeSource.BAROMETER)
        repeat(60) { tracker.add(50.0 + it, null, it * 5.0, isMoving = true) }
        val waiting = tracker.snapshot()
        assertNull(waiting.altitudeM)
        assertEquals(54.0, waiting.ascentM, 3.0)

        assertEquals(400.0, assertNotNull(tracker.add(110.0, 400.0, 300.0, isMoving = true).altitudeM), 0.5)
        // Lost again: the height goes on from there.
        assertEquals(400.0, assertNotNull(tracker.add(110.0, null, 305.0, isMoving = true).altitudeM), 0.5)
    }

    @Test
    fun `a hill counts from the valley to the top`() {
        val tracker = ElevationTracker(AltitudeSource.BAROMETER)
        // Ten hills of 20 m, 200 s each.
        (0..2_000).forEach {
            val height = 110.0 - 10 * cos(2 * PI * it / 200)
            tracker.add(height, null, distanceM = it * 6.0, isMoving = true)
        }

        assertEquals(200.0, tracker.snapshot().ascentM, absoluteTolerance = 5.0)
        assertEquals(200.0, tracker.snapshot().descentM, absoluteTolerance = 5.0)
    }

    @Test
    fun `weather during a long stop is no climb`() {
        val tracker = ElevationTracker(AltitudeSource.BAROMETER)
        (0..60).forEach { tracker.add(100.0, null, distanceM = it * 6.0, isMoving = true) }
        (1..3_600).forEach { tracker.add(100.0 + it * 8 / 3_600.0, null, distanceM = 360.0, isMoving = false) }
        (1..60).forEach { tracker.add(108.0, null, distanceM = 360 + it * 6.0, isMoving = true) }

        assertEquals(0.0, tracker.snapshot().ascentM)
        assertEquals(0.0, assertNotNull(tracker.snapshot().gradePercent), absoluteTolerance = 0.1)
    }

    @Test
    fun `a climb up to a stop counts in full`() {
        val tracker = ElevationTracker(AltitudeSource.BAROMETER)
        (0..60).forEach { tracker.add(100.0 + it * 0.5, null, distanceM = it * 6.0, isMoving = true) }
        repeat(120) { tracker.add(130.0, null, distanceM = 360.0, isMoving = false) }
        (1..60).forEach { tracker.add(130.0, null, distanceM = 360 + it * 6.0, isMoving = true) }

        assertEquals(30.0, tracker.snapshot().ascentM, absoluteTolerance = 0.5)
    }

    @Test
    fun `the height follows gps slowly and that is no climb`() {
        val tracker = ElevationTracker(AltitudeSource.BAROMETER)
        // The first GPS heights are 30 m too high.
        (0..3_600).forEach {
            tracker.add(80.0, gpsAltitudeM = if (it < 60) 130.0 else 100.0, distanceM = it * 6.0, isMoving = true)
        }

        assertEquals(100.0, assertNotNull(tracker.snapshot().altitudeM), absoluteTolerance = 2.0)
        assertEquals(0.0, tracker.snapshot().ascentM)
        assertEquals(0.0, tracker.snapshot().descentM)
    }

    @Test
    fun `wild gps heights at the start do not stay`() {
        val tracker = ElevationTracker(AltitudeSource.BAROMETER)
        (0..60).forEach {
            tracker.add(80.0, gpsAltitudeM = if (it < 5) 400.0 else 100.0, distanceM = it * 6.0, isMoving = true)
        }

        assertEquals(100.0, assertNotNull(tracker.snapshot().altitudeM), absoluteTolerance = 0.5)
    }

    @Test
    fun `warm air makes a climb higher than the barometer says`() {
        fun climbAt(latDeg: Double) = ElevationTracker(AltitudeSource.BAROMETER).run {
            (0..1_000).forEach {
                add(it * 0.5, gpsAltitudeM = 20 + it * 0.5, distanceM = it * 6.0, isMoving = true, latDeg = latDeg)
            }
            snapshot().ascentM
        }

        // 28 °C at sea level near the equator, 15 °C or less far from it.
        assertEquals(climbAt(latDeg = 50.0) * 1.046, climbAt(latDeg = -7.0), absoluteTolerance = 1.0)
        assertEquals(500.0, climbAt(latDeg = 50.0), absoluteTolerance = 5.0)
    }

    @Test
    fun `restore continues totals after recovery`() {
        val tracker = ElevationTracker(AltitudeSource.GPS)
        tracker.restore(ascentM = 120.0, descentM = 80.0)

        assertEquals(120.0, tracker.snapshot().ascentM)
        assertEquals(80.0, tracker.snapshot().descentM)
    }

    @Test
    fun `invalid altitude values are ignored`() {
        val tracker = ElevationTracker(AltitudeSource.GPS)

        tracker.add(Double.NaN, null, distanceM = 0.0, isMoving = true)

        assertNull(tracker.snapshot().altitudeM)
    }

    @Test
    fun `standard pressure is sea level and lower pressure is higher`() {
        assertEquals(0.0, assertNotNull(BarometricAltitude.altitudeM(1_013.25)), absoluteTolerance = 1e-6)
        // ISA: 898.76 hPa at 1000 m.
        assertEquals(1_000.0, assertNotNull(BarometricAltitude.altitudeM(898.76)), absoluteTolerance = 2.0)
    }

    @Test
    fun `an impossible pressure gives no altitude`() {
        listOf(0.0, -5.0, 299.0, 1_101.0, Double.NaN).forEach { assertNull(BarometricAltitude.altitudeM(it), "$it") }
    }
}
