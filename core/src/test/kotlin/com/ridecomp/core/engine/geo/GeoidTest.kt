package com.ridecomp.core.engine.geo

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GeoidTest {
    /** The grid in the app. */
    private val geoid = Geoid(File("../app/src/main/assets/elevation/geoid.bin").readBytes())

    @Test
    fun `sea level against the gps ellipsoid at known places`() {
        // EGM96 values of the 15 minute grid.
        val places = mapOf(
            (3.59 to 98.67) to -16.4,
            (-6.2 to 106.8) to 18.1,
            (-7.8 to 110.37) to 25.3,
            (-7.25 to 112.75) to 29.2,
            (-5.15 to 119.43) to 52.7,
            (-2.53 to 140.7) to 75.8,
            (51.5 to -0.12) to 46.0,
            (39.74 to -104.99) to -17.0,
        )
        places.forEach { (place, expected) ->
            assertEquals(expected, geoid.heightM(place.first, place.second), absoluteTolerance = 1.0, "$place")
        }
    }

    @Test
    fun `between two grid points it changes evenly, also over the date line`() {
        val west = geoid.heightM(0.0, 179.5)
        val east = geoid.heightM(0.0, -180.0)

        assertEquals((west + east) / 2, geoid.heightM(0.0, 179.75), absoluteTolerance = 1e-9)
        assertEquals(east, geoid.heightM(0.0, 180.0), absoluteTolerance = 1e-9)
    }

    @Test
    fun `the poles are inside the grid`() {
        assertEquals(13.6, geoid.heightM(90.0, 0.0), absoluteTolerance = 1.0)
        assertEquals(-29.5, geoid.heightM(-90.0, 0.0), absoluteTolerance = 1.0)
    }

    @Test
    fun `a grid of another size is refused`() {
        assertFailsWith<IllegalArgumentException> { Geoid(ByteArray(10)) }
    }
}
