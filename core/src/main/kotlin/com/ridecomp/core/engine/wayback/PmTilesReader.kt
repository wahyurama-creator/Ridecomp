package com.ridecomp.core.engine.wayback

import com.ridecomp.core.engine.map.PmTilesHeader
import com.ridecomp.core.util.Outcome
import java.io.ByteArrayInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream

/** Random access to the bytes of a file; null when they cannot be read in full. */
public fun interface FileBytes {
    public fun read(offset: Long, length: Int): ByteArray?
}

/** The tiles of one zoom level, unpacked. */
public fun interface RoadTiles {
    /** Null when there is no such tile or it is damaged. */
    public fun tile(x: Int, y: Int): ByteArray?
}

/** A file that does not follow its format (SEC-IN-01): imported maps are untrusted. */
internal class TileFormatException(message: String) : IOException(message)

/**
 * Reads single tiles from a PMTiles v3 file (github.com/protomaps/PMTiles) without the map renderer (T27.0).
 * Every size is capped before memory is taken. Not thread-safe.
 */
public class PmTilesReader private constructor(private val bytes: FileBytes, private val header: ByteBuffer) :
    RoadTiles {
    private val directories = HashMap<Long, Directory>()

    override fun tile(x: Int, y: Int): ByteArray? = try {
        find(tileId(x, y), header.getLong(ROOT_OFFSET), header.getLong(ROOT_LENGTH), depth = 0)
    } catch (_: IOException) {
        // A damaged tile or directory: this part of the map is unknown.
        null
    }

    private fun find(id: Long, offset: Long, length: Long, depth: Int): ByteArray? {
        val directory = directories.getOrPut(offset) { Directory(ProtoReader(unpack(offset, length, INTERNAL))) }
        val at = directory.indexOf(id)
        return when {
            at < 0 || depth > MAX_DEPTH -> null
            directory.runs[at] == 0L -> find(
                id,
                header.getLong(LEAVES_OFFSET) + directory.offsets[at],
                directory.lengths[at],
                depth + 1,
            )
            id < directory.ids[at] + directory.runs[at] ->
                unpack(header.getLong(DATA_OFFSET) + directory.offsets[at], directory.lengths[at], TILE)
            else -> null
        }
    }

    private fun unpack(offset: Long, length: Long, compressionField: Int): ByteArray {
        val isReadable = offset >= 0 && length in 1..MAX_PACKED_BYTES
        val packed = (if (isReadable) bytes.read(offset, length.toInt()) else null)
            ?: throw TileFormatException("Unreadable part")
        return when (header.get(compressionField).toInt()) {
            COMPRESSION_NONE -> packed
            COMPRESSION_GZIP -> gunzip(packed)
            else -> throw TileFormatException("Unknown compression")
        }
    }

    private fun gunzip(packed: ByteArray): ByteArray = GZIPInputStream(ByteArrayInputStream(packed)).use { input ->
        val out = java.io.ByteArrayOutputStream(packed.size * 2)
        val buffer = ByteArray(BUFFER_BYTES)
        var read = input.read(buffer)
        while (read >= 0) {
            out.write(buffer, 0, read)
            if (out.size() > MAX_UNPACKED_BYTES) throw TileFormatException("Too large")
            read = input.read(buffer)
        }
        out.toByteArray()
    }

    /** Entries sorted by tile id; a run of 0 points to another directory. */
    private class Directory(reader: ProtoReader) {
        private val size = reader.varint().toInt().also {
            if (it !in 0..reader.remaining / NUMBERS_PER_ENTRY) throw TileFormatException("Bad directory")
        }
        val ids = LongArray(size)
        val runs = LongArray(size)
        val lengths = LongArray(size)
        val offsets = LongArray(size)

        init {
            var id = 0L
            for (i in ids.indices) {
                id += reader.varint()
                ids[i] = id
            }
            for (i in runs.indices) runs[i] = reader.varint()
            for (i in lengths.indices) lengths[i] = reader.varint()
            for (i in offsets.indices) {
                val value = reader.varint()
                // 0 = right after the entry before it.
                offsets[i] = if (value == 0L && i > 0) offsets[i - 1] + lengths[i - 1] else value - 1
            }
        }

        fun indexOf(id: Long): Int {
            val found = ids.binarySearch(id)
            return if (found >= 0) found else -found - 2
        }
    }

    public companion object {
        /** The zoom the roads are read at: every alley is in it, and all province packs have it. */
        public const val ZOOM: Int = 14

        private const val ROOT_OFFSET = 8
        private const val ROOT_LENGTH = 16
        private const val LEAVES_OFFSET = 40
        private const val DATA_OFFSET = 56
        private const val INTERNAL = 97
        private const val TILE = 98
        private const val COMPRESSION_NONE = 1
        private const val COMPRESSION_GZIP = 2
        private const val MAX_DEPTH = 3

        /** Each takes at least one byte. */
        private const val NUMBERS_PER_ENTRY = 4
        private const val MAX_PACKED_BYTES = 4L * 1024 * 1024
        private const val MAX_UNPACKED_BYTES = 16 * 1024 * 1024
        private const val BUFFER_BYTES = 16 * 1024

        /** Null when [bytes] are not a vector map with tiles at [ZOOM]. */
        public fun open(bytes: FileBytes): PmTilesReader? {
            val header = bytes.read(0, PmTilesHeader.SIZE_BYTES) ?: return null
            val info = (PmTilesHeader.parse(header) as? Outcome.Success)?.value
            return if (info != null && ZOOM in info.minZoom..info.maxZoom) {
                PmTilesReader(bytes, ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN))
            } else {
                null
            }
        }

        /** Position on the Hilbert curve after all tiles of the lower zooms. */
        internal fun tileId(tileX: Int, tileY: Int): Long {
            var x = tileX
            var y = tileY
            var id = ((1L shl 2 * ZOOM) - 1) / LOWER_ZOOMS_DIVISOR
            var side = 1 shl ZOOM - 1
            while (side > 0) {
                val isRight = x and side != 0
                val isLow = y and side != 0
                val quarter = if (isRight) (if (isLow) 2L else LAST_QUARTER) else (if (isLow) 1L else 0L)
                id += side.toLong() * side * quarter
                if (!isLow) {
                    if (isRight) {
                        x = (1 shl ZOOM) - 1 - x
                        y = (1 shl ZOOM) - 1 - y
                    }
                    x = y.also { y = x }
                }
                side = side shr 1
            }
            return id
        }

        private const val LOWER_ZOOMS_DIVISOR = 3
        private const val LAST_QUARTER = 3L
    }
}
