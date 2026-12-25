package com.ridecomp.core.engine.wayback

import com.ridecomp.core.engine.map.TrailPoint
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPOutputStream

/** A road for [townTile]: corners in meters east and south of the tile's corner. */
internal class TestRoad(vararg val corners: Pair<Int, Int>, val tags: Map<String, String> = emptyMap())

/** One map tile, in the middle of nowhere, that holds [roads]. */
internal object Town {
    const val TILE_X = 13_209
    const val TILE_Y = 8_549
    private const val EXTENT = 4_096
    private val corner = TilePlane(-7.79, 110.37)
    private val originX = corner.xInTile(TILE_X, 0.0)
    private val originY = corner.yInTile(TILE_Y, 0.0)
    private val sideM = corner.xInTile(TILE_X, 1.0) - originX

    fun at(eastM: Double, southM: Double): TrailPoint = corner.point(originX + eastM, originY + southM)

    fun tiles(vararg roads: TestRoad): RoadTiles {
        val tile = tile(*roads)
        return RoadTiles { x, y -> tile.takeIf { x == TILE_X && y == TILE_Y } }
    }

    fun tile(vararg roads: TestRoad): ByteArray {
        val keys = roads.flatMap { it.tags.keys }.distinct()
        val values = roads.flatMap { it.tags.values }.distinct()
        val layer = Proto().text(1, "roads")
        roads.forEach { road ->
            val tags = Proto().apply {
                road.tags.forEach { (key, value) ->
                    varint(keys.indexOf(key).toLong())
                    varint(values.indexOf(value).toLong())
                }
            }
            val geometry = Proto().apply {
                var x = 0
                var y = 0
                road.corners.forEachIndexed { i, (east, south) ->
                    if (i == 0) {
                        varint(MOVE_ONCE)
                    } else if (i == 1) {
                        varint((road.corners.size - 1L) shl 3 or 2)
                    }
                    val nextX = (east / sideM * EXTENT).toInt()
                    val nextY = (south / sideM * EXTENT).toInt()
                    zigzag(nextX - x)
                    zigzag(nextY - y)
                    x = nextX
                    y = nextY
                }
            }
            layer.message(2, Proto().message(2, tags).number(3, 2).message(4, geometry))
        }
        keys.forEach { layer.text(3, it) }
        values.forEach { layer.message(4, Proto().text(1, it)) }
        return Proto().message(3, layer.number(5, EXTENT.toLong())).bytes()
    }

    private const val MOVE_ONCE = 9L
}

/** Writes protocol buffer fields. */
internal class Proto {
    private val out = ByteArrayOutputStream()

    fun bytes(): ByteArray = out.toByteArray()

    fun varint(value: Long) {
        var left = value
        while (left > 0x7F) {
            out.write((left and 0x7F or 0x80).toInt())
            left = left ushr 7
        }
        out.write(left.toInt())
    }

    fun zigzag(value: Int) = varint(((value shl 1) xor (value shr 31)).toLong())

    fun number(field: Int, value: Long) = apply {
        varint(field.toLong() shl 3)
        varint(value)
    }

    fun text(field: Int, value: String) = raw(field, value.toByteArray())

    fun message(field: Int, value: Proto) = raw(field, value.bytes())

    private fun raw(field: Int, value: ByteArray) = apply {
        varint(field.toLong() shl 3 or 2)
        varint(value.size.toLong())
        out.write(value)
    }
}

/** A PMTiles file with one tile, found through a leaf directory. */
internal fun pmTiles(tileX: Int, tileY: Int, tile: ByteArray): ByteArray {
    val id = PmTilesReader.tileId(tileX, tileY)
    fun directory(runs: Long, length: Int) = gzip(
        Proto().apply {
            varint(1)
            varint(id)
            varint(runs)
            varint(length.toLong())
            varint(1)
        }.bytes(),
    )
    val data = gzip(tile)
    val leaf = directory(runs = 1, length = data.size)
    val root = directory(runs = 0, length = leaf.size)
    val header = ByteBuffer.allocate(127).order(ByteOrder.LITTLE_ENDIAN)
    header.put("PMTiles".toByteArray()).put(3)
    val leafAt = 127L + root.size
    listOf(127L, root.size.toLong(), 0L, 0L, leafAt, leaf.size.toLong(), leafAt + leaf.size, data.size.toLong())
        .forEach(header::putLong)
    header.put(97, 2).put(98, 2).put(99, 1).put(100, 0).put(101, 14)
    listOf(110.0, -8.0, 111.0, -7.0).forEachIndexed { i, deg -> header.putInt(102 + 4 * i, (deg * 1e7).toInt()) }
    return header.array() + root + leaf + data
}

internal fun gzip(bytes: ByteArray): ByteArray =
    ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(bytes) } }.toByteArray()
