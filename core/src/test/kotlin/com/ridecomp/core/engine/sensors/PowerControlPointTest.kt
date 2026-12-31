package com.ridecomp.core.engine.sensors

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a power meter answers to "set your zero" (T38.6, 04-INTEGRATIONS §A.3). */
class PowerControlPointTest {
    private fun answer(vararg bytes: Int) =
        PowerControlPoint.parseZeroOffset(ByteArray(bytes.size) { bytes[it].toByte() })

    @Test
    fun `the new zero of the meter is read, also below 0`() {
        assertEquals(ZeroOffsetResult.Done(842), answer(0x20, 0x0C, 0x01, 0x4A, 0x03))
        assertEquals(ZeroOffsetResult.Done(-12), answer(0x20, 0x0C, 0x01, 0xF4, 0xFF))
    }

    @Test
    fun `a meter that does not tell its zero is done as well`() {
        assertEquals(ZeroOffsetResult.Done(null), answer(0x20, 0x0C, 0x01, 0xFF, 0xFF))
        assertEquals(ZeroOffsetResult.Done(null), answer(0x20, 0x0C, 0x01))
    }

    @Test
    fun `a crank that moves or stands wrong is no zero`() {
        assertEquals(ZeroOffsetResult.Refused, answer(0x20, 0x0C, 0x04))
        // "Incorrect calibration position" comes as a success with one byte.
        assertEquals(ZeroOffsetResult.Refused, answer(0x20, 0x0C, 0x01, 0x01))
    }

    @Test
    fun `a meter that does not know the command says so`() {
        assertEquals(ZeroOffsetResult.Unsupported, answer(0x20, 0x0C, 0x02))
        // The command has no parameter: some answer this instead.
        assertEquals(ZeroOffsetResult.Unsupported, answer(0x20, 0x0C, 0x03))
    }

    @Test
    fun `other answers and broken packets are ignored`() {
        assertNull(answer())
        assertNull(answer(0x20))
        assertNull(answer(0x20, 0x0C))
        assertNull(answer(0x20, 0x05, 0x01, 0x4A, 0x03))
        assertNull(answer(0x21, 0x0C, 0x01, 0x4A, 0x03))
        assertNull(answer(0x20, 0x0C, 0x7F))
        val random = Random(1)
        repeat(1_000) { PowerControlPoint.parseZeroOffset(random.nextBytes(random.nextInt(24))) }
    }
}
