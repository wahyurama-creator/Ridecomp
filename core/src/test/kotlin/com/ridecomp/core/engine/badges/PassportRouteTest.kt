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
}
