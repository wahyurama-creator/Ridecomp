package com.ridecomp.core.engine.wayback

/** Protocol buffer fields of [bytes] from [position] to [end]; throws [TileFormatException] past the end. */
internal class ProtoReader(private val bytes: ByteArray, var position: Int = 0, private val end: Int = bytes.size) {
    val remaining: Int get() = end - position
    val hasMore: Boolean get() = position < end

    /** Wire type of the field last returned by [nextField]. */
    private var wireType = 0

    fun varint(): Long {
        var result = 0L
        var shift = 0
        while (true) {
            if (position >= end || shift >= Long.SIZE_BITS) throw TileFormatException("Bad number")
            val byte = bytes[position++].toInt()
            result = result or ((byte and LOW_BITS).toLong() shl shift)
            if (byte >= 0) return result
            shift += BITS_PER_BYTE
        }
    }

    fun zigzag(): Int {
        val value = varint()
        return ((value ushr 1) xor -(value and 1)).toInt()
    }

    fun nextField(): Int {
        val key = varint().toInt()
        wireType = key and WIRE_TYPE_MASK
        return key ushr WIRE_TYPE_BITS
    }

    /** The length-delimited field as its own reader. */
    fun message(): ProtoReader {
        if (wireType != LENGTH_DELIMITED) throw TileFormatException("Unexpected type")
        val length = varint()
        if (length !in 0..remaining) throw TileFormatException("Past the end")
        val from = position
        position += length.toInt()
        return ProtoReader(bytes, from, position)
    }

    fun text(): String = message().let { String(bytes, it.position, it.remaining, Charsets.UTF_8) }

    fun skip() {
        when (wireType) {
            VARINT -> varint()
            LENGTH_DELIMITED -> message()
            FIXED_64 -> advance(Long.SIZE_BYTES)
            FIXED_32 -> advance(Int.SIZE_BYTES)
            else -> throw TileFormatException("Unknown type")
        }
    }

    private fun advance(count: Int) {
        if (count > remaining) throw TileFormatException("Past the end")
        position += count
    }

    private companion object {
        const val LOW_BITS = 0x7F
        const val BITS_PER_BYTE = 7
        const val WIRE_TYPE_BITS = 3
        const val WIRE_TYPE_MASK = 7
        const val VARINT = 0
        const val FIXED_64 = 1
        const val LENGTH_DELIMITED = 2
        const val FIXED_32 = 5
    }
}
