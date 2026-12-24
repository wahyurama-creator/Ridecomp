package com.ridecomp.core.engine.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MapRegionSearchTest {
    private val regions = listOf(
        region("Jawa Tengah", "Kab. Pemalang", "Kab. Semarang", "Kota Semarang", "Solo", "Jateng"),
        region("Jawa Timur", "Kab. Malang", "Kota Malang"),
        region("Sulawesi Tenggara", "Kota Baubau"),
        region("Sulawesi Tengah", "Kab. Tojo Una-Una"),
        region("Bali", "Kab. Badung"),
        region("Kepulauan Riau", "Kota Batam"),
        region("Riau", "Kota Dumai"),
        region("Kalimantan Timur", "Kota Balikpapan"),
    )

    private fun find(query: String) = MapRegionSearch.find(query, regions).map { it.state.region.name to it.places }

    @Test
    fun `a city finds its province`() {
        assertEquals(listOf("Jawa Tengah" to listOf("Kab. Semarang", "Kota Semarang")), find(" semarang "))
        assertEquals(listOf("Jawa Tengah" to listOf("Kab. Semarang")), find("Kabupaten Semarang"))
        assertEquals(listOf("Jawa Tengah" to listOf("Solo")), find("solo"))
    }

    @Test
    fun `spelling with spaces, dashes and capitals does not matter`() {
        assertEquals("Sulawesi Tenggara", find("BAU-BAU").single().first)
        assertEquals("Sulawesi Tengah", find("tojo una una").single().first)
    }

    @Test
    fun `the province itself comes first, then places starting with the text`() {
        assertEquals(listOf("Bali" to emptyList(), "Kalimantan Timur" to listOf("Kota Balikpapan")), find("bali"))
        assertEquals(listOf("Riau", "Kepulauan Riau"), find("riau").map { it.first })
        assertEquals(listOf("Jawa Timur", "Jawa Tengah"), find("malang").map { it.first })
    }

    @Test
    fun `nothing found and nothing typed give nothing`() {
        assertTrue(find("semarnag").isEmpty())
        assertTrue(find(" - ").isEmpty())
    }

    private fun region(name: String, vararg places: String) = MapRegionState(
        MapRegion(name, name, MapBounds(0.0, 0.0, 1.0, 1.0), emptyList(), places.toList()),
        MapRegionStatus.NOT_INSTALLED,
        download = null,
        isHere = false,
    )
}
