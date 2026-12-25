package com.ridecomp.core.engine.elevation

import com.ridecomp.core.engine.map.StoredPack
import java.nio.ByteBuffer
import java.util.zip.DataFormatException
import java.util.zip.Inflater
import kotlin.math.floor

/** A downloaded pack on this phone. */
public data class StoredElevationPack(override val name: String, override val sizeBytes: Long) : StoredPack

/** Random access to the bytes of a pack. */
public fun interface ElevationBytes {
    /** Null when they cannot be read; fewer than [length] bytes count as unreadable too. */
    public fun read(offset: Long, length: Int): ByteArray?
}

private fun ElevationBytes.readFully(offset: Long, length: Int): ByteArray? =
    read(offset, length)?.takeIf { it.size == length }

/**
 * Terrain heights of one region (T27.3), written by `scripts/dem/pack.js` from Copernicus GLO-30. All big-endian:
 * - header: `RCEL`, version and block size (16 bit), first row, rows, first column, columns (32 bit);
 * - index: offset and length (32 bit) of every block, row by row; length 0 = sea level;
 * - blocks: raw deflate of 256 × 256 values of 0.5 m, each as the zigzag difference from what its left, upper and
 *   upper left neighbours predict, first all low bytes, then all high bytes.
 *
 * Cells are 2 arc seconds (about 60 m) apart, rows counted from the north pole, columns from 180° west.
 * Reads only the blocks it needs and keeps [CACHED_BLOCKS] of them (MEM-05). Not thread-safe.
 */
public class ElevationPack private constructor(
    private val bytes: ElevationBytes,
    private val header: Header,
    private val index: ByteBuffer,
) : TerrainHeights {
    private val cache = object : LinkedHashMap<Int, ShortArray>(CACHED_BLOCKS, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, ShortArray>): Boolean = size > CACHED_BLOCKS
    }

    /** Between the four cells around the position; null outside the pack or where it is damaged. */
    override fun heightM(latDeg: Double, lonDeg: Double): Double? {
        val row = (NORTH_POLE_DEG - latDeg) * CELLS_PER_DEG - CELL_CENTER - header.firstRow
        val col = (lonDeg + HALF_TURN_DEG) * CELLS_PER_DEG - CELL_CENTER - header.firstCol
        val isInside = row >= 0 && row < header.rows - 1 && col >= 0 && col < header.cols - 1
        if (!isInside) return null
        val top = floor(row).toInt()
        val left = floor(col).toInt()
        val north = between(cell(top, left), cell(top, left + 1), col - left)
        val south = between(cell(top + 1, left), cell(top + 1, left + 1), col - left)
        return between(north, south, row - top)?.times(M_PER_UNIT)
    }

    private fun between(from: Double?, to: Double?, part: Double): Double? =
        if (from == null || to == null) null else from + (to - from) * part

    private fun cell(row: Int, col: Int): Double? = block(row / BLOCK_CELLS * header.blockCols + col / BLOCK_CELLS)
        ?.get(row % BLOCK_CELLS * BLOCK_CELLS + col % BLOCK_CELLS)?.toDouble()

    private fun block(number: Int): ShortArray? = cache[number] ?: read(number)?.also { cache[number] = it }

    private fun read(number: Int): ShortArray? {
        val offset = index.getInt(number * INDEX_ENTRY_BYTES).toLong() and UNSIGNED_INT
        val length = index.getInt(number * INDEX_ENTRY_BYTES + Int.SIZE_BYTES)
        return when (length) {
            0 -> ShortArray(BLOCK_VALUES)
            in 1..MAX_BLOCK_BYTES -> bytes.readFully(offset, length)?.let(::inflate)?.let(::decode)
            else -> null
        }
    }

    private fun inflate(packed: ByteArray): ByteArray? {
        val inflater = Inflater(true)
        return try {
            inflater.setInput(packed)
            ByteArray(BLOCK_VALUES * Short.SIZE_BYTES).takeIf { inflater.inflate(it) == it.size }
        } catch (_: DataFormatException) {
            // A damaged block: its heights are unknown.
            null
        } finally {
            inflater.end()
        }
    }

    private fun decode(raw: ByteArray): ShortArray {
        val values = ShortArray(BLOCK_VALUES)
        for (at in values.indices) {
            val zigzag = (raw[at].toInt() and BYTE) or ((raw[BLOCK_VALUES + at].toInt() and BYTE) shl Byte.SIZE_BITS)
            val delta = (zigzag ushr 1) xor -(zigzag and 1)
            val hasLeft = at % BLOCK_CELLS > 0
            val hasUp = at >= BLOCK_CELLS
            val left = if (hasLeft) values[at - 1].toInt() else 0
            val up = if (hasUp) values[at - BLOCK_CELLS].toInt() else 0
            val predicted = if (hasLeft && hasUp) left + up - values[at - BLOCK_CELLS - 1] else left + up
            values[at] = (predicted + delta).toShort()
        }
        return values
    }

    private class Header(val firstRow: Int, val rows: Int, val firstCol: Int, val cols: Int) {
        val blockCols: Int get() = blocksFor(cols)
        val indexBytes: Int get() = blocksFor(rows) * blockCols * INDEX_ENTRY_BYTES

        /** No bigger than a country, so a damaged file cannot ask for much memory (SEC-IN). */
        val isValid: Boolean get() = rows in 2..MAX_CELLS && cols in 2..MAX_CELLS

        private fun blocksFor(cells: Int) = (cells + BLOCK_CELLS - 1) / BLOCK_CELLS
    }

    public companion object {
        public const val FILE_EXTENSION: String = ".rcel"
        private const val VERSION = 1
        private const val HEADER_BYTES = 24
        private const val INDEX_ENTRY_BYTES = 8
        private const val BLOCK_CELLS = 256
        private const val BLOCK_VALUES = BLOCK_CELLS * BLOCK_CELLS

        /** Deflate never needs more than a little over the raw size. */
        private const val MAX_BLOCK_BYTES = BLOCK_VALUES * Short.SIZE_BYTES + 1_024

        /** 20 degrees. */
        private const val MAX_CELLS = 36_000
        private const val CELLS_PER_DEG = 1_800.0

        /** A cell averages 2 × 2 source points; the first of them lies on the full degree. */
        private const val CELL_CENTER = 0.25
        private const val M_PER_UNIT = 0.5
        private const val NORTH_POLE_DEG = 90.0
        private const val HALF_TURN_DEG = 180.0
        private const val CACHED_BLOCKS = 8
        private const val LOAD_FACTOR = 0.75f
        private const val BYTE = 0xFF
        private const val UNSIGNED_INT = 0xFFFF_FFFFL
        private val MAGIC = "RCEL".toByteArray(Charsets.US_ASCII)

        /** Null when [bytes] are not a pack this app can read. */
        public fun open(bytes: ElevationBytes): ElevationPack? =
            bytes.readFully(0, HEADER_BYTES)?.let(::readHeader)?.let { header ->
                bytes.readFully(HEADER_BYTES.toLong(), header.indexBytes)
                    ?.let { ElevationPack(bytes, header, ByteBuffer.wrap(it)) }
            }

        private fun readHeader(raw: ByteArray): Header? {
            val buffer = ByteBuffer.wrap(raw)
            val magic = ByteArray(MAGIC.size).also(buffer::get)
            val isKnown = magic.contentEquals(MAGIC) &&
                buffer.getShort().toInt() == VERSION &&
                buffer.getShort().toInt() == BLOCK_CELLS
            return if (isKnown) {
                Header(buffer.getInt(), buffer.getInt(), buffer.getInt(), buffer.getInt()).takeIf { it.isValid }
            } else {
                null
            }
        }
    }
}
