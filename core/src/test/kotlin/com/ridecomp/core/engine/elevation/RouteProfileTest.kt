package com.ridecomp.core.engine.elevation

import com.ridecomp.core.engine.map.TrailPoint
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Along the equator, 0.01° is 1,112 m. The numbers are cases of the Fase 31 plan. */
class RouteProfileTest {
    private val line = listOf(TrailPoint(0.0, 0.0), TrailPoint(0.0, 0.01), TrailPoint(0.0, 0.03))

    /** Up 100 m over the first 2,224 m (4.5%), then down again as steeply. */
    private val hill = TerrainHeights { _, lon -> 100.0 - abs(lon - 0.02) * 5_000 }

    @Test
    fun `a hill gives its climb, its grade and its place`() {
        val profile = RouteProfile.of(line, hill)

        assertEquals(3_336.0, profile.points.last().cumDistanceM, 5.0)
        assertEquals(95.0, assertNotNull(profile.ascentM), 5.0)
        assertFalse(profile.isPartial)
        val climb = profile.climbs.single()
        assertEquals(2_224.0, climb.endDistanceM, 150.0)
        assertEquals(4.5, climb.avgGradePercent, 0.5)

        val sections = profile.sections(maxCount = 10)
        assertEquals(10, sections.size)
        assertEquals(4.5, assertNotNull(sections[2].gradePercent), 0.1)
        assertEquals(-4.5, assertNotNull(sections[8].gradePercent), 0.1)
        assertEquals(1_112.0, assertNotNull(profile.at(1_112.0)).cumDistanceM, 10.0)
        assertEquals(0.03, assertNotNull(profile.at(99_999.0)).lonDeg, 1e-9)
    }

    @Test
    fun `25 - without data nothing is known, not zero`() {
        val profile = RouteProfile.of(line) { _, _ -> null }

        assertNull(profile.ascentM)
        assertFalse(profile.isPartial)
        assertTrue(profile.climbs.isEmpty())
        assertTrue(profile.sections(maxCount = 10).all { it.gradePercent == null })
    }

    @Test
    fun `26 - an unknown part stays a gap and marks the total`() {
        // Unknown from 1,112 m to 1,223 m: half way up.
        val profile = RouteProfile.of(line) { lat, lon -> hill.heightM(lat, lon).takeIf { lon !in 0.01..0.011 } }

        assertTrue(profile.isPartial)
        assertEquals(88.0, assertNotNull(profile.ascentM), 8.0)
        assertNull(assertNotNull(profile.at(1_160.0)).elevationM)
        // Nothing is made up across the gap: one climb on each side, at its own place.
        assertEquals(2, profile.climbs.size)
        assertEquals(listOf(0, 1), profile.climbs.map { it.index })
        assertTrue(profile.climbs[1].startDistanceM > 1_200)
        assertEquals(2_224.0, profile.climbs[1].endDistanceM, 150.0)
    }

    @Test
    fun `27 - a very short or empty line`() {
        val short = RouteProfile.of(listOf(TrailPoint(0.0, 0.0), TrailPoint(0.0, 0.0002)), hill)
        assertEquals(1, short.sections(maxCount = 10).size)
        assertEquals(0.0, short.ascentM)

        val none = RouteProfile.of(emptyList(), hill)
        assertNull(none.ascentM)
        assertNull(none.at(0.0))
        assertTrue(none.sections(maxCount = 10).isEmpty())
    }
}
