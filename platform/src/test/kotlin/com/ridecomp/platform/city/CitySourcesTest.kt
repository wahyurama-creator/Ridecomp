package com.ridecomp.platform.city

import com.ridecomp.core.config.CityConfig
import com.ridecomp.core.engine.cities.City
import com.ridecomp.core.engine.cities.SpotGoal
import com.ridecomp.core.engine.cities.SpotMatcher
import com.ridecomp.core.engine.geo.GeoMath
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.site.SignedFiles
import com.ridecomp.core.engine.track.RideTrack
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestSigner
import java.io.File
import kotlin.math.cos
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Checks the cities of `site/kota-sumber` with the app's own reader, and that a ride up each road, with the error that
 * GPS has between hills, gets the badge of that road alone.
 */
class CitySourcesTest {
    private val files = File("../site/kota-sumber").listFiles { file -> file.extension == "json" }.orEmpty().sorted()

    private fun read(file: File): City {
        val problems = mutableListOf<String>()
        val json = """{"format":${CityConfig.FORMAT},"cities":[${file.readText()}]}"""
        val cities = CitiesJson(SignedFiles(TestSigner().publicKey), RecordingLogger())
            .read(json) { _, reason -> problems += reason.message.orEmpty() }
        assertEquals(emptyList(), problems, file.name)
        return assertNotNull(cities).single()
    }

    @Test
    fun `every city is right in every part and has the name of its file`() {
        assertEquals(files.map { it.nameWithoutExtension }, files.map { read(it).id })
    }

    @Test
    fun `a ride up a climb gets its badge, a ride down does not`() {
        files.map { read(it) }.forEach { city ->
            city.spots.forEach { spot ->
                val line = (spot.goal as? SpotGoal.Climb)?.line ?: return@forEach
                repeat(RIDES) { seed ->
                    val up = SpotMatcher.reached(city.spots, ride(line, Random(seed)))
                    assertEquals(setOf(spot.id), up, "${spot.id}, ride $seed")
                }
                assertEquals(emptySet(), SpotMatcher.reached(city.spots, ride(line.asReversed(), Random(0))), spot.id)
            }
        }
    }

    /** Along [line] with a position every [STEP_M], wandering about [DRIFT_M] from the road as GPS does. */
    private fun ride(line: List<TrailPoint>, random: Random) = RideTrack().apply {
        var (north, east) = 0.0 to 0.0
        line.zipWithNext { from, to ->
            val steps = 1 + (GeoMath.distanceM(from.latDeg, from.lonDeg, to.latDeg, to.lonDeg) / STEP_M).toInt()
            for (step in 0..steps) {
                north = north * KEPT + (random.nextDouble() - 0.5) * DRIFT_M
                east = east * KEPT + (random.nextDouble() - 0.5) * DRIFT_M
                val part = step.toDouble() / steps
                val lat = from.latDeg + (to.latDeg - from.latDeg) * part + north / M_PER_DEG
                val lonPerM = 1 / (M_PER_DEG * cos(Math.toRadians(lat)))
                val lon = from.lonDeg + (to.lonDeg - from.lonDeg) * part + east * lonPerM
                add(RideSample(timeMs = size * 1_000L, latDeg = lat, lonDeg = lon, distanceM = size * STEP_M))
            }
        }
    }

    private companion object {
        const val RIDES = 50
        const val STEP_M = 3.0
        const val DRIFT_M = 12.0

        /** Of the last error in the next one, so that it changes slowly. */
        const val KEPT = 0.95
        const val M_PER_DEG = 111_195.0
    }
}
