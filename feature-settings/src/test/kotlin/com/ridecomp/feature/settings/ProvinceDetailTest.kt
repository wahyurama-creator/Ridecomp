package com.ridecomp.feature.settings

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.MapDownload
import com.ridecomp.core.engine.map.MapPackError
import com.ridecomp.core.engine.map.MapPackFile
import com.ridecomp.core.engine.map.MapRegion
import com.ridecomp.core.engine.map.MapRegionState
import com.ridecomp.core.engine.map.MapRegionStatus
import com.ridecomp.core.engine.map.Province
import com.ridecomp.feature.settings.ui.provinceDetail
import kotlin.test.Test
import kotlin.test.assertEquals

/** The row of a province whose map is stored, by what its place names (T27.7) are doing. */
class ProvinceDetailTest {
    private val names = mapOf(
        R.string.province_map_stored to "map stored",
        R.string.province_places_missing to "place names missing",
        R.string.province_places_stopped to "place names:",
        R.string.maps_regions_failed to "failed",
        R.string.maps_regions_paused to "paused",
        R.string.maps_regions_downloading to "downloading",
        R.string.province_update to "update",
    )

    @Test
    fun `missing, stopped and failed place names keep saying the map is stored`() {
        assertEquals("map stored\nplace names missing 3", row(places()))
        assertEquals("map stored\nplace names: paused 3", row(places(MapDownload.Paused(1, 3))))
        assertEquals("map stored\nplace names: failed 3", row(places(MapDownload.Failed(MapPackError.CHECKSUM))))
    }

    @Test
    fun `running place names show their progress, stored ones and an empty index only the map`() {
        assertEquals("downloading 1 3", row(places(MapDownload.Running(1, 3))))
        assertEquals("map stored", row(places().copy(status = MapRegionStatus.INSTALLED)))
        assertEquals("map stored", row(places = null))
    }

    @Test
    fun `a newer map takes its missing place names along`() {
        assertEquals("update 19", row(places(), MapRegionStatus.UPDATE_AVAILABLE))
    }

    private fun row(places: MapRegionState?, map: MapRegionStatus = MapRegionStatus.INSTALLED): String = provinceDetail(
        Province("bali", "Bali", emptyList(), isHere = false, part("bali", 16, map), climbs = null, places),
        size = Long::toString,
    ) { id, args -> (listOf(names[id]) + args).joinToString(" ") }

    private fun places(download: MapDownload? = null) = part("places-bali", 3, MapRegionStatus.NOT_INSTALLED, download)

    private fun part(id: String, size: Long, status: MapRegionStatus, download: MapDownload? = null) = MapRegionState(
        MapRegion(id, "Bali", MapBounds(0.0, 0.0, 1.0, 1.0), listOf(MapPackFile("$id.pmtiles", "", size, ""))),
        status,
        download,
        isHere = false,
    )
}
