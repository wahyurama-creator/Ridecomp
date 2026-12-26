package com.ridecomp.core.engine.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MapStutterTest {
    private val moved = mutableListOf<MapMotion>()
    private val meter = MapFrameMeter { moved += it }
    private var nowNanos = 5_000_000_000L

    private fun frames(vararg gapsMs: Double) = gapsMs.forEach {
        nowNanos += (it * NANOS_PER_MS).toLong()
        meter.frameDrawn(nowNanos)
    }

    /** A movement whose first picture comes at once: only the gaps after it are counted. */
    private fun move(vararg gapsMs: Double): MapMotion {
        moved.clear()
        meter.moveStarted()
        frames(1.0, *gapsMs)
        meter.moveEnded()
        return moved.single()
    }

    @Test
    fun `every full refresh is on time on 60, 90 and 120 Hz`() {
        listOf(60, 90, 120).forEach { hz ->
            assertEquals(0, move(*DoubleArray(60) { 1000.0 / hz }).lateFrames, "$hz Hz")
        }
    }

    @Test
    fun `about 30 pictures a second is late on every screen`() {
        // One refresh missed on 60 Hz, two on 90 Hz, three on 120 Hz.
        listOf(60 to 2, 90 to 3, 120 to 4).forEach { (hz, refreshes) ->
            assertEquals(MapMotion(333, 10, 10), move(*DoubleArray(10) { 1000.0 * refreshes / hz }), "$hz Hz")
        }
    }

    @Test
    fun `a fast screen that shows 60 pictures a second is not late`() {
        assertEquals(0, move(*DoubleArray(60) { 1000.0 / 60 }).lateFrames)
    }

    @Test
    fun `small delays add up to a missed refresh`() {
        // Full level on the emulator: 21.9 ms between pictures, which the screen shows as 31% late.
        assertEquals(31, move(*DoubleArray(100) { 21.9 }).lateFrames)
        assertEquals(20, move(*DoubleArray(100) { 1000.0 / 50 }).lateFrames)
        assertEquals(33, move(*DoubleArray(99) { 1000.0 / 45 }).lateFrames)
    }

    @Test
    fun `an uneven clock on a smooth map is not late`() {
        assertEquals(0, move(*DoubleArray(100) { if (it % 2 == 0) 22.0 else 11.3 }).lateFrames)
    }

    @Test
    fun `pictures that come early do not hide a late one`() {
        val gaps = DoubleArray(40) { 1000.0 / 120 } + 33.4 + DoubleArray(40) { 1000.0 / 120 }
        assertEquals(1, move(*gaps).lateFrames)
    }

    @Test
    fun `one long wait is one late picture`() {
        assertEquals(1, move(16.0, 200.0, *DoubleArray(20) { 16.6 }).lateFrames)
    }

    @Test
    fun `a picture is late just above the limit`() {
        assertEquals(MapMotion(57, 2, 1), move(28.0, 29.0))
    }

    @Test
    fun `a still map is not counted, nor the wait before a movement`() {
        frames(16.0, 300.0, 40.0)
        meter.moveStarted()
        meter.moveEnded()
        assertTrue(moved.isEmpty())

        // The first picture of a movement came after an unknown wait.
        meter.moveStarted()
        frames(300.0, 16.0)
        meter.moveEnded()
        frames(100.0)

        assertEquals(listOf(MapMotion(16, 1, 0)), moved)
    }

    @Test
    fun `a finger resting on the map is no late picture`() {
        assertEquals(MapMotion(32, 2, 0), move(16.0, 501.0, 16.0))
        assertEquals(MapMotion(532, 3, 1), move(16.0, 500.0, 16.0))
    }

    @Test
    fun `movements are counted apart, and one that is announced twice once`() {
        assertEquals(MapMotion(16, 1, 0), move(16.0))
        moved.clear()

        meter.moveStarted()
        frames(1.0, 16.0)
        meter.moveStarted()
        frames(16.0)
        meter.moveEnded()
        meter.moveEnded()

        assertEquals(listOf(MapMotion(32, 2, 0)), moved)
    }

    @Test
    fun `stutter needs ten seconds and more than a quarter late`() {
        assertTrue(MapStutterRule.isStutter(MapMotion(10_000, 400, 101)))
        assertFalse(MapStutterRule.isStutter(MapMotion(10_000, 400, 100)))
        assertFalse(MapStutterRule.isStutter(MapMotion(9_999, 400, 400)))
        // Measured on the emulator (EVALUATION.md): light passes, medium does not.
        assertFalse(MapStutterRule.isStutter(MapMotion(60_000, 1000, 94)))
        assertTrue(MapStutterRule.isStutter(MapMotion(60_000, 1000, 406)))
    }

    @Test
    fun `movement adds up per level and starts over after a finding`() {
        val meter = MapStutterMeter()
        val short = MapMotion(5_000, 100, 60)

        assertFalse(meter.add(MapDetail.FULL, short))
        assertFalse(meter.add(MapDetail.MEDIUM, short))
        assertTrue(meter.add(MapDetail.FULL, short))
        assertFalse(meter.add(MapDetail.FULL, short))
        assertTrue(meter.add(MapDetail.MEDIUM, short))
    }

    @Test
    fun `smooth movement counts against a short stutter`() {
        val meter = MapStutterMeter()

        assertFalse(meter.add(MapDetail.LIGHT, MapMotion(9_000, 540, 0)))
        assertFalse(meter.add(MapDetail.LIGHT, MapMotion(4_000, 120, 120)))
    }

    @Test
    fun `a long smooth stretch does not hide later stutter`() {
        val meter = MapStutterMeter()
        repeat(60) { assertFalse(meter.add(MapDetail.FULL, MapMotion(5_000, 300, 0))) }

        // Half of the pictures late: found within one window and the ten seconds after it.
        assertTrue((1..8).any { meter.add(MapDetail.FULL, MapMotion(5_000, 200, 100)) })
    }

    @Test
    fun `medium and full offer light, light offers areas only, areas offer nothing`() {
        assertEquals(MapDetail.LIGHT, MapStutterRule.lighterThan(MapDetail.FULL))
        assertEquals(MapDetail.LIGHT, MapStutterRule.lighterThan(MapDetail.MEDIUM))
        assertEquals(MapDetail.OFF, MapStutterRule.lighterThan(MapDetail.LIGHT))
        assertNull(MapStutterRule.lighterThan(MapDetail.OFF))
    }

    @Test
    fun `a finding asks once, and not again for a level the rider keeps`() {
        val found = MapStutter().found(MapDetail.FULL)
        assertEquals(MapStutter(setOf(MapDetail.FULL), asking = MapDetail.FULL), found)

        val kept = found.keep(MapDetail.FULL)
        assertEquals(MapStutter(setOf(MapDetail.FULL), kept = MapDetail.FULL), kept)
        assertEquals(kept, kept.found(MapDetail.FULL))
    }

    @Test
    fun `another level forgets the answer but not what was seen`() {
        val kept = MapStutter().found(MapDetail.FULL).keep(MapDetail.FULL)

        val light = kept.chose(MapDetail.LIGHT)
        assertEquals(MapStutter(setOf(MapDetail.FULL)), light)
        // Back to full: asked again only when it stutters again.
        assertEquals(light, light.chose(MapDetail.FULL))
        assertEquals(MapDetail.FULL, light.chose(MapDetail.FULL).found(MapDetail.FULL).asking)
    }

    @Test
    fun `choosing the same level keeps the answer and the open question`() {
        val found = MapStutter().found(MapDetail.LIGHT)
        assertEquals(found, found.chose(MapDetail.LIGHT))
        assertEquals(found.keep(MapDetail.LIGHT), found.keep(MapDetail.LIGHT).chose(MapDetail.LIGHT))
        assertNull(found.chose(null).asking)
    }

    @Test
    fun `areas only is remembered when it stutters, but nothing is asked about it`() {
        val found = MapStutter().found(MapDetail.OFF)

        assertEquals(MapStutter(setOf(MapDetail.OFF)), found)
        assertFalse(found.isWorthAsking(MapDetail.OFF))
        assertTrue(MapStutter().found(MapDetail.LIGHT).isWorthAsking(MapDetail.LIGHT))
        assertFalse(MapStutter().found(MapDetail.LIGHT).isWorthAsking(MapDetail.FULL))
    }

    private companion object {
        const val NANOS_PER_MS = 1_000_000
    }
}
