package com.ridecomp.core.engine.events

private const val CHUNK_AT = 12
private const val CHUNK_LENGTH = 4

/** Shortest file that holds a size in every kind of WebP. */
private const val MIN_BYTES = 26

private const val EXTENDED_WIDTH_AT = 24
private const val EXTENDED_HEIGHT_AT = 27
private const val LOSSY_WIDTH_AT = 26
private const val LOSSY_HEIGHT_AT = 28
private const val LOSSY_END = 30
private const val LOSSLESS_SIZE_AT = 21

/** Sizes of 14 bits, in the lossless kind both in one number. */
private const val SIZE_BITS = 14
private const val SIZE_MASK = (1 shl SIZE_BITS) - 1

/** Width and height a WebP file says it has, read before anything decodes it; null when it is no WebP. */
public fun webpSize(bytes: ByteArray): Pair<Int, Int>? {
    val isWebp = bytes.size >= MIN_BYTES && bytes.textAt(0) == "RIFF" && bytes.textAt(2 * CHUNK_LENGTH) == "WEBP"
    val kind = if (isWebp) bytes.textAt(CHUNK_AT) else null
    return when {
        kind == "VP8L" -> bytes.numberAt(LOSSLESS_SIZE_AT, Int.SIZE_BYTES).let { size ->
            (size and SIZE_MASK) + 1 to ((size shr SIZE_BITS) and SIZE_MASK) + 1
        }
        bytes.size < LOSSY_END -> null
        kind == "VP8X" -> bytes.numberAt(EXTENDED_WIDTH_AT, EXTENDED_HEIGHT_AT - EXTENDED_WIDTH_AT) + 1 to
            bytes.numberAt(EXTENDED_HEIGHT_AT, LOSSY_END - EXTENDED_HEIGHT_AT) + 1
        kind == "VP8 " -> (bytes.numberAt(LOSSY_WIDTH_AT, Short.SIZE_BYTES) and SIZE_MASK) to
            (bytes.numberAt(LOSSY_HEIGHT_AT, Short.SIZE_BYTES) and SIZE_MASK)
        else -> null
    }
}

private fun ByteArray.textAt(index: Int): String = String(this, index, CHUNK_LENGTH, Charsets.ISO_8859_1)

/** Little-endian. */
private fun ByteArray.numberAt(index: Int, length: Int): Int =
    (0 until length).fold(0) { number, i -> number or (this[index + i].toUByte().toInt() shl (i * Byte.SIZE_BITS)) }
