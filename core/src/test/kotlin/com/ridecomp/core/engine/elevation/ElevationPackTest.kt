package com.ridecomp.core.engine.elevation

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ElevationPackTest {
    /** A slope of 1 m per cell to the south and 2 m to the east, over more than one block. */
    private val slope = packBytes(rows = 300, cols = 300) { row, col -> row + 2.0 * col - 50 }

    @Test
    fun `heights are read between the cells and across blocks`() {
        val pack = assertNotNull(ElevationPack.open(source(slope)))

        assertEquals(-50.0, pack.at(row = 0.0, col = 0.0), 0.01)
        assertEquals(10.5 + 2 * 20.25 - 50, pack.at(row = 10.5, col = 20.25), 0.01)
        assertEquals(255.5 + 2 * 255.5 - 50, pack.at(row = 255.5, col = 255.5), 0.01)
        assertEquals(290 + 2 * 290.0 - 50, pack.at(row = 290.0, col = 290.0), 0.01)
    }

    @Test
    fun `outside the pack there is no height`() {
        val pack = assertNotNull(ElevationPack.open(source(slope)))

        assertNull(pack.heightM(latOf(-1.0), lonOf(5.0)))
        assertNull(pack.heightM(latOf(5.0), lonOf(299.5)))
        assertNull(pack.heightM(Double.NaN, lonOf(5.0)))
        assertNull(pack.heightM(-200.0, 500.0))
    }

    @Test
    fun `an empty block is sea level`() {
        val pack = assertNotNull(ElevationPack.open(source(packBytes(rows = 10, cols = 10) { _, _ -> 0.0 })))

        assertEquals(0.0, pack.at(row = 4.0, col = 4.0))
    }

    @Test
    fun `anything that is not a sound pack is refused`() {
        fun changed(at: Int, value: Byte) = slope.copyOf().also { it[at] = value }

        assertNull(ElevationPack.open(source(ByteArray(0))))
        assertNull(ElevationPack.open(source(slope.copyOf(10))))
        assertNull(ElevationPack.open(source(changed(at = 0, value = 0))), "magic")
        assertNull(ElevationPack.open(source(changed(at = 5, value = 9))), "version")
        assertNull(ElevationPack.open(source(changed(at = 14, value = 0x7F))), "rows")
        assertNull(ElevationPack.open(source(changed(at = 14, value = -1))), "negative rows")
        assertNull(ElevationPack.open(source(slope.copyOf(HEADER_BYTES + 4))), "index cut off")
    }

    @Test
    fun `a damaged block gives no height instead of a wrong one`() {
        val cutOff = assertNotNull(ElevationPack.open(source(slope.copyOf(slope.size - 5))))
        val garbage = slope.copyOf().also { it.fill(0x55, fromIndex = HEADER_BYTES + 4 * INDEX_ENTRY_BYTES) }

        assertNull(cutOff.heightM(latOf(290.0), lonOf(290.0)))
        assertNull(assertNotNull(ElevationPack.open(source(garbage))).heightM(latOf(4.0), lonOf(4.0)))
    }

    @Test
    fun `a file that ends too early is not read past its end`() {
        fun cutOffAt(size: Int) = ElevationPack.open { offset, length ->
            slope.copyOf(size).let { it.copyOfRange(minOf(offset.toInt(), size), minOf(offset.toInt() + length, size)) }
        }

        assertNull(cutOffAt(10))
        assertNull(cutOffAt(HEADER_BYTES + 4))
        assertNull(assertNotNull(cutOffAt(slope.size - 5)).heightM(latOf(290.0), lonOf(290.0)))
    }

    @Test
    fun `differences beyond 16 bits come back right`() {
        val cliffs = packBytes(rows = 20, cols = 20) { row, col -> if ((row + col) % 2 == 0) 8_800.0 else -400.0 }
        val pack = assertNotNull(ElevationPack.open(source(cliffs)))

        assertEquals(8_800.0, pack.at(row = 6.0, col = 6.0), 0.1)
        assertEquals(-400.0, pack.at(row = 6.0, col = 7.0), 0.1)
    }

    private fun ElevationPack.at(row: Double, col: Double): Double = assertNotNull(heightM(latOf(row), lonOf(col)))

    private fun source(bytes: ByteArray) = ElevationBytes { offset, length ->
        if (offset + length <= bytes.size) bytes.copyOfRange(offset.toInt(), offset.toInt() + length) else null
    }

    private fun latOf(row: Double) = 90 - (FIRST_ROW + row + CENTER) / CELLS_PER_DEG

    private fun lonOf(col: Double) = (FIRST_COL + col + CENTER) / CELLS_PER_DEG - 180

    /** The same layout as `scripts/dem/pack.js` writes. */
    private fun packBytes(rows: Int, cols: Int, heightM: (Int, Int) -> Double): ByteArray {
        val blocks = (0 until rows step BLOCK).flatMap { top ->
            (0 until cols step BLOCK).map { left ->
                block { y, x ->
                    val isInside = top + y < rows && left + x < cols
                    if (isInside) (heightM(top + y, left + x) * 2).roundToInt() else 0
                }
            }
        }
        val header = ByteBuffer.allocate(HEADER_BYTES + blocks.size * INDEX_ENTRY_BYTES)
            .put("RCEL".toByteArray()).putShort(1).putShort(BLOCK.toShort())
            .putInt(FIRST_ROW).putInt(rows).putInt(FIRST_COL).putInt(cols)
        var offset = header.capacity()
        blocks.forEach {
            header.putInt(offset).putInt(it.size)
            offset += it.size
        }
        return blocks.fold(header.array()) { all, block -> all + block }
    }

    private fun block(value: (Int, Int) -> Int): ByteArray {
        val raw = ByteArray(BLOCK * BLOCK * 2)
        for (y in 0 until BLOCK) {
            for (x in 0 until BLOCK) {
                val predicted = when {
                    x > 0 && y > 0 -> value(y, x - 1) + value(y - 1, x) - value(y - 1, x - 1)
                    x > 0 -> value(y, x - 1)
                    y > 0 -> value(y - 1, x)
                    else -> 0
                }
                val delta = value(y, x) - predicted
                val zigzag = (delta shl 1) xor (delta shr 31)
                raw[y * BLOCK + x] = zigzag.toByte()
                raw[BLOCK * BLOCK + y * BLOCK + x] = (zigzag shr 8).toByte()
            }
        }
        if (raw.all { it == 0.toByte() }) return ByteArray(0)
        val out = ByteArrayOutputStream()
        DeflaterOutputStream(out, Deflater(Deflater.BEST_COMPRESSION, true)).use { it.write(raw) }
        return out.toByteArray()
    }

    private companion object {
        const val BLOCK = 256
        const val HEADER_BYTES = 24
        const val INDEX_ENTRY_BYTES = 8
        const val CELLS_PER_DEG = 1_800.0
        const val CENTER = 0.25
        const val FIRST_ROW = 175_000
        const val FIRST_COL = 522_000
    }
}
