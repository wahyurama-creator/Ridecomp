package com.ridecomp.core.engine.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProvinceTest {
    private val map = part("bali", MB * 16)
    private val climbs = part("elevation-bali", MB, "Kota Denpasar")

    private fun province(map: MapRegionState? = this.map, climbs: MapRegionState? = this.climbs) =
        Province.pair(listOfNotNull(map), listOfNotNull(climbs), hasBarometer = false).single()

    @Test
    fun `map and climb data of a province are one item, the rider's province first`() {
        val here = part("jawa-timur", MB).copy(isHere = true)
        val all = Province.pair(listOf(map, here), listOf(climbs), hasBarometer = false)

        assertEquals(listOf("jawa-timur", "bali"), all.map { it.id })
        assertEquals(Province("bali", "bali", listOf("Kota Denpasar"), isHere = false, map, climbs), all.last())
    }

    @Test
    fun `a barometer hides climb data unless it is stored, cities still find the province`() {
        val hidden = Province.pair(listOf(map), listOf(climbs), hasBarometer = true).single()
        assertNull(hidden.climbs)
        assertEquals(listOf("Kota Denpasar"), hidden.places)
        assertEquals(listOf(map), hidden.nextDownload)

        val stored = climbs.copy(status = MapRegionStatus.INSTALLED)
        assertEquals(stored, Province.pair(listOf(map), listOf(stored), hasBarometer = true).single().climbs)
    }

    @Test
    fun `the rider picks only when nothing is there, and again when the pick was too big`() {
        assertNull(province().nextDownload)
        assertEquals(listOf(map), province(climbs = null).nextDownload)

        val paused = MapDownload.Paused(MB, MB * 16)
        assertEquals(listOf(map.copy(download = paused)), province(map.copy(download = paused)).nextDownload)
        val offline = MapDownload.Failed(MapPackError.NO_NETWORK)
        assertEquals(listOf(map.copy(download = offline)), province(map.copy(download = offline)).nextDownload)
        assertNull(province(map.copy(download = MapDownload.Failed(MapPackError.TOTAL_LIMIT))).nextDownload)
    }

    @Test
    fun `a stored part leaves the other to add, an outdated one is updated alone`() {
        val stored = climbs.copy(status = MapRegionStatus.INSTALLED)
        assertEquals(listOf(map), province(climbs = stored).missing)

        val outdated = climbs.copy(status = MapRegionStatus.UPDATE_AVAILABLE)
        assertEquals(listOf(outdated), province(climbs = outdated).nextDownload)
        assertEquals(listOf(map), province(climbs = outdated).missing)
    }

    @Test
    fun `only a download that had begun leaves something to delete`() {
        fun after(download: MapDownload?) = province(map.copy(download = download)).isCutShort
        assertTrue(after(MapDownload.Paused(MB, MB * 16)))
        assertTrue(after(MapDownload.Failed(MapPackError.DOWNLOAD_FAILED)))
        assertFalse(after(MapDownload.Failed(MapPackError.TOTAL_LIMIT)))
        assertFalse(after(null))
    }

    @Test
    fun `both parts paused add up`() {
        val both = province(
            map.copy(download = MapDownload.Paused(0, MB * 16)),
            climbs.copy(download = MapDownload.Paused(MB / 2, MB)),
        )
        assertEquals(MapDownload.Paused(MB / 2, MB * 17), both.download)
    }

    private fun part(id: String, size: Long, vararg places: String) = MapRegionState(
        MapRegion(
            id,
            id.removePrefix("elevation-"),
            MapBounds(0.0, 0.0, 1.0, 1.0),
            listOf(MapPackFile("$id.pmtiles", "", size, "")),
            places.toList(),
        ),
        MapRegionStatus.NOT_INSTALLED,
        download = null,
        isHere = false,
    )

    private companion object {
        const val MB = 1_000_000L
    }
}
