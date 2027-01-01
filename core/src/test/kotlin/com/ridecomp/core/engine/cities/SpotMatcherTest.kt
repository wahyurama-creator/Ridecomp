package com.ridecomp.core.engine.cities

import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.track.RideTrack
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.testing.testClimb
import com.ridecomp.core.testing.testPlace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Which spots a ride reached: a 1 km climb to the north, and a place 3 km east of its foot. */
class SpotMatcherTest {
    private val climb = testClimb("semarang.gombel", LAT, LON)
    private val place = testPlace("semarang.tugu", LAT, LON + 3 * KM)
    private val spots = listOf(climb, place)

    /** One sample every [everyM] metres through [points] (km north and km east of the foot). */
    private fun ride(vararg points: Pair<Double, Double>, everyM: Double = 5.0): RideTrack {
        val track = RideTrack()
        var distance = 0.0
        points.toList().zipWithNext().forEach { (from, to) ->
            val north = (to.first - from.first) * M_PER_KM
            val east = (to.second - from.second) * M_PER_KM
            val steps = (maxOf(kotlin.math.hypot(north, east), everyM) / everyM).toInt()
            for (step in 0 until steps) {
                val f = step.toDouble() / steps
                val lat = LAT + (from.first + (to.first - from.first) * f) * KM
                val lon = LON + (from.second + (to.second - from.second) * f) * KM
                track.add(RideSample(timeMs = track.size * 1_000L, latDeg = lat, lonDeg = lon, distanceM = distance))
                distance += kotlin.math.hypot(north, east) / steps
            }
        }
        return track
    }

    private fun reached(track: RideTrack) = SpotMatcher.reached(spots, track)

    @Test
    fun `a climb counts from its foot to its top`() {
        assertEquals(setOf(climb.id), reached(ride(-0.2 to 0.0, 1.2 to 0.0)))
    }

    @Test
    fun `a stop on the way and a few steps back do not matter`() {
        assertEquals(
            setOf(climb.id),
            reached(ride(-0.2 to 0.0, 0.6 to 0.0, 0.6 to 0.0, 0.5 to 0.0, 1.2 to 0.0)),
        )
    }

    @Test
    fun `down, from halfway or not to the top is not a climb`() {
        assertEquals(emptySet(), reached(ride(1.2 to 0.0, -0.2 to 0.0)))
        assertEquals(emptySet(), reached(ride(0.5 to 0.3, 0.5 to 0.0, 1.2 to 0.0)))
        assertEquals(emptySet(), reached(ride(-0.2 to 0.0, 0.8 to 0.0, -0.2 to 0.0)))
    }

    @Test
    fun `down and up again is a climb`() {
        assertEquals(setOf(climb.id), reached(ride(1.2 to 0.0, -0.2 to 0.0, 1.2 to 0.0)))
    }

    @Test
    fun `another road to the same top is not the climb`() {
        assertEquals(emptySet(), reached(ride(0.0 to 0.0, 0.0 to 0.3, 1.0 to 0.3, 1.0 to 0.0)))
    }

    @Test
    fun `a track 35 metres beside the road still counts, 60 metres does not`() {
        assertEquals(setOf(climb.id), reached(ride(-0.2 to 0.035, 1.2 to 0.035)))
        assertEquals(emptySet(), reached(ride(-0.2 to 0.06, 1.2 to 0.06)))
    }

    @Test
    fun `a place counts within its radius, either way`() {
        assertEquals(setOf(place.id), reached(ride(-0.5 to 3.09, 0.5 to 3.09)))
        assertEquals(setOf(place.id), reached(ride(0.5 to 3.09, -0.5 to 3.09)))
        assertEquals(emptySet(), reached(ride(-0.5 to 3.11, 0.5 to 3.11)))
    }

    @Test
    fun `samples without a position are skipped`() {
        val track = RideTrack()
        track.add(RideSample(timeMs = 0, latDeg = null, lonDeg = null, distanceM = 0.0))

        assertEquals(emptySet(), reached(track))
    }

    @Test
    fun `only spots within reach of the ride are near`() {
        val besideThePlace = MapBounds(LON + 3.09 * KM, LAT - KM, LON + 4 * KM, LAT + KM)
        assertEquals(listOf(place), SpotMatcher.near(spots, besideThePlace))
        assertEquals(emptyList(), SpotMatcher.near(spots, MapBounds(LON + 4 * KM, LAT, LON + 5 * KM, LAT)))
        assertEquals(emptyList(), SpotMatcher.near(spots, null))
    }

    @Test
    fun `the mark changes with where a spot is, not with its name or picture`() {
        val mark = SpotMatcher.markOf(spots)

        assertEquals(mark, SpotMatcher.markOf(listOf(climb.copy(name = "Other"), place.copy(area = "Other"))))
        assertNotEquals(mark, SpotMatcher.markOf(listOf(climb)))
        assertNotEquals(mark, SpotMatcher.markOf(listOf(climb, testPlace(place.id, LAT, LON + 3 * KM, radiusM = 90.0))))
        assertNotEquals(mark, SpotMatcher.markOf(emptyList()))
    }

    private companion object {
        /** On the equator a degree is as long both ways. */
        const val LAT = 0.0
        const val LON = 110.0
        const val KM = 1.0 / 111.195
        const val M_PER_KM = 1_000.0
    }
}
