package com.ridecomp.app.map

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapLabels
import com.ridecomp.core.engine.map.PlacePack
import com.ridecomp.ui.map.MapLabelLevel
import com.ridecomp.ui.map.PlaceSource
import kotlin.test.Test
import kotlin.test.assertEquals

class MapLabelSourcesExtTest {
    @Test
    fun `every level keeps its meaning`() {
        val levels = MapDetail.entries.associateWith { MapLabels(it, emptyList()).toSources().level }

        val expected = mapOf(
            MapDetail.OFF to MapLabelLevel.OFF,
            MapDetail.LIGHT to MapLabelLevel.LIGHT,
            MapDetail.MEDIUM to MapLabelLevel.MEDIUM,
            MapDetail.FULL to MapLabelLevel.FULL,
        )
        assertEquals(expected, levels)
        assertEquals(MapDetail.entries, levels.values.map { it.toDetail() })
    }

    @Test
    fun `a place file keeps its path and its box`() {
        val pack =
            PlacePack("places-bali", 1L, MapBounds(114.4, -9.1, 115.8, -7.4), "/files/places/places-bali.pmtiles")

        val source = MapLabels(MapDetail.LIGHT, listOf(pack)).toSources().places.single()

        assertEquals(PlaceSource("/files/places/places-bali.pmtiles", 114.4, -9.1, 115.8, -7.4), source)
    }
}
