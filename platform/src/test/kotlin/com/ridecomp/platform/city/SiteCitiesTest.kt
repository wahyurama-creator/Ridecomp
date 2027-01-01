package com.ridecomp.platform.city

import com.ridecomp.core.config.CityConfig
import com.ridecomp.core.config.SiteConfig
import com.ridecomp.core.engine.cities.City
import com.ridecomp.core.engine.cities.CitySpot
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

/**
 * Checks `site/cities` with the app's own reader before it goes to the site (scripts/check-site.sh), and that a ride up
 * each road, with the error that GPS has, gets the badge.
 */
class SiteCitiesTest {
    private val signer = TestSigner()

    @Test
    fun `the cities made for the site are right in every part`() {
        val folder = File("../site/cities")
        if (!folder.exists()) return
        val signed = File(folder, CityConfig.LIST_FILE).readBytes()
        assertEquals(
            emptyList(),
            problemsIn(File(folder, "cities.json").readText(), signed, SignedFiles(SiteConfig.PUBLIC_KEY)),
        )
    }

    @Test
    fun `the check finds what the app would refuse`() {
        assertEquals(emptyList(), problemsIn(sample()))

        assertEquals(listOf("city 1: solo.hill: a climb of 0.0 %"), problemsIn(sample(gainM = 0)))
        assertEquals(listOf("cities.json is no list of format 1"), problemsIn("{}"))
    }

    @Test
    fun `the check finds a climb that a ride down gets too`() {
        val upAndBack = sample("[-7.0, 110.0], [-7.01, 110.0], [-7.0, 110.0]")

        assertEquals(listOf("solo.hill: a ride down gets it"), problemsIn(upAndBack))
    }

    @Test
    fun `the check wants the signature of exactly this list`() {
        val notSigned = listOf("cities.signed is not this cities.json signed by the project: run scripts/sign-site.sh")

        assertEquals(notSigned, problemsIn(sample(), signer.sign(CityConfig.LIST_PATH, sample(gainM = 30))))
        assertEquals(notSigned, problemsIn(sample(), TestSigner().sign(CityConfig.LIST_PATH, sample())))
    }

    private fun problemsIn(
        json: String,
        signed: ByteArray = signer.sign(CityConfig.LIST_PATH, json),
        key: SignedFiles = SignedFiles(signer.publicKey),
    ): List<String> {
        val problems = mutableListOf<String>()
        if (signed.size > CityConfig.MAX_LIST_BYTES) problems += "cities.signed is larger than the app reads"
        if (key.open(CityConfig.LIST_PATH, signed)?.text != json) {
            problems += "cities.signed is not this cities.json signed by the project: run scripts/sign-site.sh"
        }
        val cities = CitiesJson(key, RecordingLogger()).read(json) { index, reason ->
            problems += "city ${index + 1}: ${reason.message}"
        } ?: return listOf("cities.json is no list of format ${CityConfig.FORMAT}")
        return problems + cities.flatMap(City::spots).mapNotNull(::problemOfRides)
    }

    private fun problemOfRides(spot: CitySpot): String? {
        val line = (spot.goal as? SpotGoal.Climb ?: return null).line
        fun isReached(points: List<TrailPoint>, seed: Int) =
            SpotMatcher.reached(listOf(spot), ride(points, Random(seed))).isNotEmpty()
        return when {
            (0 until RIDES).any { !isReached(line, it) } -> "${spot.id}: a ride up does not get it"
            isReached(line.asReversed(), 0) -> "${spot.id}: a ride down gets it"
            else -> null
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

    private fun sample(line: String = "[-7.0, 110.0], [-7.01, 110.0]", gainM: Int = 60) = """
        {"format": 1, "cities": [{"id": "solo", "name": "Solo", "spots": [{
            "id": "hill", "name": "Hill", "title": {"id": "Bukit", "en": "Hill"}, "area": "Solo",
            "climb": {"line": [$line], "gainM": $gainM},
            "emblem": {
                "colors": {"sky": "#7CC7E8", "ground": "#5D6B3A", "ink": "#2B3319", "light": "#F4F7E6", "accent": "#8B9C58"},
                "shapes": [{"path": "M16 62L64 31Z", "color": "ground"}]
            }
        }]}]}
    """.trimIndent()

    private companion object {
        const val RIDES = 50
        const val STEP_M = 3.0
        const val DRIFT_M = 12.0

        /** Of the last error in the next one, so that it changes slowly. */
        const val KEPT = 0.95
        const val M_PER_DEG = 111_195.0
    }
}
