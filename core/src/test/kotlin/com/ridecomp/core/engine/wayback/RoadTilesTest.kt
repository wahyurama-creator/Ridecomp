package com.ridecomp.core.engine.wayback

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RoadTilesTest {
    private val tile = Town.tile(TestRoad(0 to 0, 100 to 0))
    private val file = pmTiles(Town.TILE_X, Town.TILE_Y, tile)

    private fun open(bytes: ByteArray) = PmTilesReader.open { offset, length ->
        if (offset + length > bytes.size) null else bytes.copyOfRange(offset.toInt(), offset.toInt() + length)
    }

    @Test
    fun `a tile is found through the directories and unpacked`() {
        val reader = assertNotNull(open(file))

        assertContentEquals(tile, reader.tile(Town.TILE_X, Town.TILE_Y))
        assertNull(reader.tile(Town.TILE_X + 1, Town.TILE_Y))
        assertNull(reader.tile(0, 0))
    }

    @Test
    fun `tiles are numbered along the curve of the PMTiles spec`() {
        // All tiles of zooms 0 to 13 come first.
        assertEquals(89_478_485, PmTilesReader.tileId(0, 0))
        // The curve ends at the top right.
        assertEquals(89_478_485L + (1L shl 28) - 1, PmTilesReader.tileId((1 shl 14) - 1, 0))
    }

    @Test
    fun `a file that is no map or is damaged gives nothing instead of failing`() {
        assertNull(open(ByteArray(10)))
        assertNull(open(ByteArray(500)))
        val cut = assertNotNull(open(file.copyOf(file.size - 5)))
        assertNull(cut.tile(Town.TILE_X, Town.TILE_Y))
        val broken = assertNotNull(open(file.copyOf().also { it.fill(0x55, 127, 150) }))
        assertNull(broken.tile(Town.TILE_X, Town.TILE_Y))
    }

    @Test
    fun `every shortened or changed tile is read without a crash`() {
        val roads = Town.tile(TestRoad(0 to 0, 100 to 0, 100 to 90, tags = mapOf("kind" to "minor_road")))
        for (size in roads.indices) RoadTile.roads(roads.copyOf(size))
        for (at in roads.indices) RoadTile.roads(roads.copyOf().also { it[at] = -1 })
    }

    @Test
    fun `only roads open to bicycles are kept, with their direction and level`() {
        fun road(vararg tags: Pair<String, String>) = TestRoad(0 to 0, 100 to 0, tags = tags.toMap())
        fun read(vararg tags: Pair<String, String>) = RoadTile.roads(Town.tile(road(*tags))).singleOrNull()

        assertEquals(RoadDirection.BOTH, read("kind" to "minor_road")?.direction)
        assertEquals(RoadDirection.FORWARD, read("oneway" to "yes")?.direction)
        assertEquals(RoadDirection.BACKWARD, read("oneway" to "-1")?.direction)
        assertEquals(1, read("is_bridge" to "true")?.level)
        assertEquals(-1, read("is_tunnel" to "true")?.level)
        assertNull(read("kind" to "highway"))
        assertNull(read("kind" to "rail"))
        assertNull(read("kind_detail" to "steps"))
        assertNull(read("access" to "private"))
        assertTrue(RoadTile.roads(ByteArray(0)).isEmpty())
    }
}
