package com.ridecomp.core.engine.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProvinceTest {
    private val map = part("bali", MB * 16)
    private val climbs = part("elevation-bali", MB, "Kota Denpasar")

    private val places = part("places-bali", MB * 3)
    private val storedMap = map.copy(status = MapRegionStatus.INSTALLED)

    private fun province(
        map: MapRegionState? = this.map,
        climbs: MapRegionState? = this.climbs,
        places: MapRegionState? = null,
    ) = Province.pair(listOfNotNull(map), listOfNotNull(climbs), listOfNotNull(places)).single()

    @Test
    fun `map and climb data of a province are one item, the rider's province first`() {
        val here = part("jawa-timur", MB).copy(isHere = true)
        val all = Province.pair(listOf(map, here), listOf(climbs), listOf(places))

        assertEquals(listOf("jawa-timur", "bali"), all.map { it.id })
        assertEquals(Province("bali", "bali", listOf("Kota Denpasar"), isHere = false, map, climbs, places), all.last())
        assertNull(all.first().places)
    }

    @Test
    fun `a province with only climb data is offered too`() {
        val only = Province.pair(emptyList(), listOf(climbs), listOf(places)).single()
        assertNull(only.map)
        assertEquals(climbs, only.climbs)
        assertNull(only.places)
        assertEquals(listOf("Kota Denpasar"), only.cities)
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
    fun `place names come with the map, after it, and not with climb data alone`() {
        val all = province(places = places)
        assertEquals(listOf(climbs, map, places), all.partsFor(ProvinceDownload.MAP_AND_CLIMBS))
        assertEquals(listOf(map, places), all.partsFor(ProvinceDownload.MAP))
        assertEquals(listOf(climbs), all.partsFor(ProvinceDownload.CLIMBS))
        assertNull(all.nextDownload)
        assertEquals(listOf(map, places), province(climbs = null, places = places).nextDownload)

        val climbsOnly = province(climbs = climbs.copy(status = MapRegionStatus.INSTALLED), places = places)
        assertEquals(listOf(map, places), climbsOnly.missing)
    }

    @Test
    fun `a stored map is offered only its place names, climb data stays a choice of its own`() {
        val old = province(storedMap, places = places)
        assertTrue(old.lacksPlaces)
        assertEquals(listOf(places), old.nextDownload)
        assertEquals(listOf(climbs), old.missing)

        val refused = places.copy(download = MapDownload.Failed(MapPackError.TOTAL_LIMIT))
        assertEquals(listOf(refused), province(storedMap, places = refused).nextDownload)

        val complete = province(storedMap, places = places.copy(status = MapRegionStatus.INSTALLED))
        assertFalse(complete.lacksPlaces)
        assertEquals(emptyList(), complete.unfinished)
        assertFalse(province(storedMap).lacksPlaces)
    }

    @Test
    fun `a map cut short is resumed with its place names`() {
        val paused = map.copy(download = MapDownload.Paused(MB, MB * 16))
        assertEquals(listOf(paused, places), province(paused, places = places).nextDownload)
    }

    @Test
    fun `a paused map is resumed at once although its place names did not fit`() {
        val paused = MapDownload.Paused(MB, MB * 16)
        val refused = places.copy(download = MapDownload.Failed(MapPackError.TOTAL_LIMIT))
        val stopped = province(map.copy(download = paused), places = refused)
        assertEquals(paused, stopped.download)
        assertEquals(listOf(map.copy(download = paused), refused), stopped.nextDownload)
        assertEquals(refused.download, province(storedMap, places = refused).download)
    }

    @Test
    fun `place names left without their map do not hide the download`() {
        val alone = province(places = places.copy(status = MapRegionStatus.INSTALLED))
        assertTrue(alone.isEmpty)
        assertNull(alone.nextDownload)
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
            id.removePrefix("elevation-").removePrefix("places-"),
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
