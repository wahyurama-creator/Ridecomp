package com.ridecomp.core.engine.map

import kotlin.test.Test
import kotlin.test.assertEquals

class MapDetailTest {
    @Test
    fun `the memory is rounded up to the size on the box`() {
        val sizes = mapOf(1.9 to 2, 2.8 to 3, 3.0 to 3, 3.7 to 4, 5.5 to 6, 7.4 to 8)

        assertEquals(sizes, sizes.mapValues { (gib, _) -> MapDetailRule.nominalRamGb((gib * BYTES_PER_GIB).toLong()) })
    }

    @Test
    fun `up to 3 GB names areas only, more memory starts light and never higher`() {
        assertEquals(List(4) { MapDetail.OFF }, listOf(0, 1, 2, 3).map(MapDetailRule::recommended))
        assertEquals(List(5) { MapDetail.LIGHT }, listOf(4, 6, 8, 12, 16).map(MapDetailRule::recommended))
    }

    @Test
    fun `automatic follows the phone and goes down with battery saver`() {
        fun auto(ramGb: Int, isPowerSaveOn: Boolean) = MapDetailRule.resolve(MapDetailChoice.AUTO, ramGb, isPowerSaveOn)

        assertEquals(MapDetail.OFF, auto(3, isPowerSaveOn = false))
        assertEquals(MapDetail.OFF, auto(3, isPowerSaveOn = true))
        listOf(4, 6, 8).forEach { ramGb ->
            assertEquals(MapDetail.LIGHT, auto(ramGb, isPowerSaveOn = false))
            assertEquals(MapDetail.OFF, auto(ramGb, isPowerSaveOn = true))
        }
    }

    @Test
    fun `a level the rider picked stays on any phone, also with battery saver`() {
        val picked = mapOf(
            MapDetailChoice.OFF to MapDetail.OFF,
            MapDetailChoice.LIGHT to MapDetail.LIGHT,
            MapDetailChoice.MEDIUM to MapDetail.MEDIUM,
            MapDetailChoice.FULL to MapDetail.FULL,
        )

        for (ramGb in listOf(3, 8)) {
            for (isPowerSaveOn in listOf(false, true)) {
                assertEquals(picked, picked.mapValues { MapDetailRule.resolve(it.key, ramGb, isPowerSaveOn) })
            }
        }
    }

    @Test
    fun `a level suits a phone from its minimum memory, area names suit any`() {
        fun suited(ramGb: Int) = MapDetail.entries.filter { MapDetailAdvice(ramGb).isSuited(it) == true }

        assertEquals(List(2) { listOf(MapDetail.OFF) }, listOf(2, 3).map(::suited))
        assertEquals(List(2) { listOf(MapDetail.OFF, MapDetail.LIGHT) }, listOf(4, 5).map(::suited))
        assertEquals(List(2) { MapDetail.entries.toList() }, listOf(6, 8).map(::suited))
        assertEquals(listOf(0, 4, 6, 6), MapDetail.entries.map(MapDetailRule::minimumRamGb))
    }

    @Test
    fun `automatic only picks a level that suits the phone`() {
        (0..16).forEach { ramGb ->
            assertEquals(true, MapDetailAdvice(ramGb).run { isSuited(levelOf(MapDetailChoice.AUTO)) }, "$ramGb GB")
        }
    }

    @Test
    fun `the advice says what a choice shows now, area names when the memory is unknown`() {
        assertEquals(MapDetail.LIGHT, MapDetailAdvice(8).levelOf(MapDetailChoice.AUTO))
        assertEquals(MapDetail.FULL, MapDetailAdvice(8).levelOf(MapDetailChoice.FULL))

        val saving = MapDetailAdvice(8, isPowerSaveOn = true)
        assertEquals(MapDetail.OFF, saving.levelOf(MapDetailChoice.AUTO))
        assertEquals(MapDetail.LIGHT, saving.suited)

        val unknown = MapDetailAdvice(ramGb = null)
        assertEquals(MapDetail.OFF, unknown.levelOf(MapDetailChoice.AUTO))
        assertEquals(MapDetail.MEDIUM, unknown.levelOf(MapDetailChoice.MEDIUM))
        assertEquals(List(4) { null }, MapDetail.entries.map(unknown::isSuited))
    }

    private companion object {
        const val BYTES_PER_GIB = 1024.0 * 1024 * 1024
    }
}
