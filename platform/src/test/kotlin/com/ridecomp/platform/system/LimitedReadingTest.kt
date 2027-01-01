package com.ridecomp.platform.system

import java.io.ByteArrayInputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNull

class LimitedReadingTest {
    @Test
    fun `a reply is read whole up to the limit and refused beyond it`() {
        val reply = ByteArray(20_000) { it.toByte() }

        assertContentEquals(reply, ByteArrayInputStream(reply).readLimited(reply.size))
        assertNull(ByteArrayInputStream(reply).readLimited(reply.size - 1))
        assertContentEquals(ByteArray(0), ByteArrayInputStream(ByteArray(0)).readLimited(10))
    }
}
