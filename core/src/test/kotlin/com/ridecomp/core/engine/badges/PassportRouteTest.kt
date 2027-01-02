package com.ridecomp.core.engine.badges

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PassportRouteTest {
    private val cities = PassportRoute.cities

    @Test
    fun `it goes from Sabang to Merauke`() {
        assertEquals("sabang" to 0.0, cities.first().let { it.id to it.atM })
        assertEquals("merauke", cities.last().id)
        assertEquals(12_603.0, cities.last().atM / 1_000, 5.0)
    }

    @Test
    fun `a stamp is never more than some 300 km away`() {
        val legs = cities.zipWithNext { a, b -> b.atM - a.atM }

        assertEquals(38.0, legs.first() / 1_000, 1.0)
        assertTrue(legs.all { it in 30_000.0..315_000.0 }, legs.toString())
    }

    @Test
    fun `every city is there once and inside Indonesia`() {
        assertEquals(cities.size, cities.map { it.id }.toSet().size)
        assertTrue(cities.all { it.latDeg in -11.1..6.1 && it.lonDeg in 95.0..141.1 })
    }

    @Test
    fun `the way to the next city fills up`() {
        val medan = cities.single { it.id == "medan" }
        val next = cities[cities.indexOf(medan) + 1]

        val start = PassportRoute.progress(0.0)
        assertEquals("sabang" to "banda_aceh", start.last.id to start.next?.id)
        assertEquals(0.0, start.legShare)
        val halfway = PassportRoute.progress((medan.atM + next.atM) / 2)
        assertEquals("medan" to "pematangsiantar", halfway.last.id to halfway.next?.id)
        assertEquals(0.5, halfway.legShare, 0.001)
        assertEquals("medan", PassportRoute.progress(medan.atM).last.id)
    }

    @Test
    fun `the way ends in Merauke`() {
        val end = PassportRoute.progress(20_000_000.0)

        assertEquals("merauke", end.last.id)
        assertEquals(null, end.next)
        assertEquals(cities.last().atM, end.totalM)
    }

    @Test
    fun `a name fits on a stamp`() {
        assertTrue(cities.all { city -> city.shortName.split(' ').size > 1 || city.shortName.length <= 12 })
    }

    @Test
    fun `the kilometres of a leg add up`() {
        val medan = cities.single { it.id == "medan" }
        val leg = PassportRoute.progress(548_700.0)

        assertEquals(490, medan.km)
        assertEquals(548, leg.totalKm)
        assertEquals(82, leg.legKm)
        assertEquals(leg.legKm, leg.legDoneKm + leg.toGoKm)
        assertEquals(24, leg.toGoKm, leg.toString())
        // Almost there is not there yet.
        assertEquals(1, PassportRoute.progress(medan.atM - 1).toGoKm)
        assertEquals(0, PassportRoute.progress(medan.atM).legDoneKm)
        assertEquals(cities.map { it.km }, cities.map { PassportRoute.progress(it.atM).totalKm })
        assertEquals(cities.last().km, PassportRoute.progress(20_000_000.0).totalKm)
        assertEquals(0, PassportRoute.progress(20_000_000.0).toGoKm)
    }
}
