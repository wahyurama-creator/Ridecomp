package com.ridecomp.core.engine.badges

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The badge rules of the Phase 39 plan, one group at a time. Rides are in Semarang, in its time zone. */
class BadgeRulesTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private val rides = mutableListOf<BadgeRide>()

    private fun ride(
        at: String,
        km: Double = 2.0,
        ascentM: Double = 0.0,
        movingS: Long = 0,
        bikeId: Long? = null,
        hasGps: Boolean = true,
    ): Long {
        val id = rides.size + 1L
        rides += BadgeRide(
            id = id,
            startedAtMs = LocalDateTime.parse(at).atZone(zone).toInstant().toEpochMilli(),
            distanceM = km * 1_000,
            ascentM = ascentM,
            movingS = movingS,
            bikeId = bikeId,
            startLatDeg = LAT.takeIf { hasGps },
            startLonDeg = LON.takeIf { hasGps },
        )
        return id
    }

    private fun dateOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    private fun earned(): Map<String, Long> = BadgeRules.earned(rides, ::dateOf).mapValues { it.value.id }

    /** Keys of a group, "10" for "longest:10". */
    private fun keys(prefix: String): List<String> =
        earned().keys.filter { it.startsWith("$prefix:") }.map { it.removePrefix("$prefix:") }

    @Test
    fun `no rides give no badges`() {
        assertEquals(emptyMap(), earned())
    }

    @Test
    fun `the longest ride gives every distance it reached`() {
        val short = ride("2026-12-01T07:00", km = 12.0)
        val long = ride("2026-12-02T07:00", km = 51.0)

        assertEquals(listOf("10", "25", "50"), keys("longest"))
        assertEquals(short, earned()["longest:10"])
        assertEquals(long, earned()["longest:25"])
    }

    @Test
    fun `a distance counts as the app shows it`() {
        ride("2026-12-01T07:00", km = 9.994)
        assertEquals(emptyList(), keys("longest"))

        // Shown as 10.00 km.
        ride("2026-12-02T07:00", km = 9.996)
        assertEquals(listOf("10"), keys("longest"))
    }

    @Test
    fun `climbing adds up over all rides`() {
        ride("2026-12-01T07:00", ascentM = 100.0)
        val monas = ride("2026-12-02T07:00", ascentM = 32.0)
        val bromo = ride("2026-12-03T07:00", ascentM = 2_200.0)

        assertEquals(listOf("132", "2329"), keys("ascent"))
        assertEquals(listOf(monas, bromo), listOf(earned()["ascent:132"], earned()["ascent:2329"]))
    }

    @Test
    fun `a ride counts from 1 km or ten minutes`() {
        ride("2026-12-01T07:00", km = 0.999, movingS = 599)
        assertNull(earned()["rides:1"])

        // Indoors: no distance, no GPS.
        val indoor = ride("2026-12-02T07:00", km = 0.0, movingS = 600, hasGps = false)
        assertEquals(indoor, earned()["rides:1"])
    }

    @Test
    fun `the tenth ride gives the badge for ten`() {
        (1..9).forEach { ride("2026-12-0${it}T07:00") }
        assertEquals(listOf("1"), keys("rides"))

        val tenth = ride("2026-12-10T07:00")
        assertEquals(tenth, earned()["rides:10"])
    }

    @Test
    fun `rides are taken in the order they were ridden`() {
        ride("2026-12-05T07:00")
        val earlier = ride("2026-12-01T07:00")

        assertEquals(earlier, earned()["rides:1"])
    }

    @Test
    fun `the first ride of the fourth week gives the streak badge`() {
        ride("2026-12-07T07:00")
        ride("2026-12-15T07:00")
        ride("2026-12-27T07:00")
        assertEquals(emptyList(), keys("streak"))

        val first = ride("2026-12-28T07:00")
        ride("2026-12-30T07:00")
        assertEquals(first, earned()["streak:4"])
    }

    @Test
    fun `each monthly challenge raises the badge of that month`() {
        val hundredKm = ride("2026-12-05T07:00", km = 100.0)
        val thousandM = ride("2026-12-06T07:00", ascentM = 1_000.0)
        assertEquals(listOf("2026-12:1", "2026-12:2"), keys("month"))
        assertEquals(listOf(hundredKm, thousandM), listOf(earned()["month:2026-12:1"], earned()["month:2026-12:2"]))

        // January starts from zero.
        ride("2027-01-05T07:00", km = 99.0)
        assertEquals(listOf("2026-12:1", "2026-12:2"), keys("month"))
    }

    @Test
    fun `a month takes every ride the challenge card takes`() {
        repeat(8) { ride("2026-12-0${it + 1}T07:00", km = 0.5) }

        assertEquals(listOf("2026-12:1"), keys("month"))
    }

    @Test
    fun `the month follows the time of the phone`() {
        // Still December in UTC.
        ride("2027-01-01T05:00", km = 100.0)

        assertEquals(listOf("2027-01:1"), keys("month"))
    }

    /** Sunrise in Semarang on that day is at 05:28, sunset at 17:53. */
    @Test
    fun `a dawn ride starts within two hours before sunrise`() {
        ride("2027-01-05T03:20", km = 6.0)
        ride("2027-01-05T05:40", km = 6.0)
        ride("2027-01-05T05:00", km = 4.9)
        ride("2027-01-05T05:00", km = 6.0, hasGps = false)
        assertNull(earned()["moment:dawn"])

        val dawn = ride("2027-01-05T03:40", km = 5.0)
        assertEquals(dawn, earned()["moment:dawn"])
    }

    @Test
    fun `a night ride starts between sunset and midnight`() {
        ride("2027-01-05T17:40", km = 6.0)
        ride("2027-01-06T00:10", km = 6.0)
        ride("2027-01-05T19:00", km = 6.0, hasGps = false)
        assertNull(earned()["moment:night"])

        val night = ride("2027-01-05T18:10", km = 6.0)
        assertEquals(night, earned()["moment:night"])
    }

    @Test
    fun `a start without a sunrise that day is no dawn and no night`() {
        rides +=
            BadgeRide(
                1,
                LocalDateTime.parse("2026-12-21T05:00").atZone(zone).toInstant().toEpochMilli(),
                9_000.0,
                0.0,
                0,
                null,
                78.2,
                15.6,
            )

        assertEquals(emptyList(), keys("moment"))
    }

    @Test
    fun `new year and the first anniversary are moments`() {
        ride("2026-12-31T23:00")
        assertEquals(emptyList(), keys("moment") - "night")

        val newYear = ride("2027-01-01T00:30")
        ride("2027-12-30T07:00")
        assertFalse("moment:one_year" in earned())
        val year = ride("2028-01-09T07:00")

        assertEquals(newYear, earned()["moment:new_year"])
        assertEquals(year, earned()["moment:one_year"])
    }

    @Test
    fun `a thousand km on one bike gives the badge of that bike`() {
        ride("2026-12-01T07:00", km = 999.0, bikeId = 1)
        ride("2026-12-02T07:00", km = 600.0, bikeId = 2)
        ride("2026-12-03T07:00", km = 600.0)
        assertEquals(emptyList(), keys("bike"))

        val last = ride("2026-12-04T07:00", km = 1.0, bikeId = 1)
        assertEquals(mapOf("bike:1" to last), earned().filterKeys { it.startsWith("bike:") })
    }

    @Test
    fun `the secrets are 42 km, three rides in a day and twin digits`() {
        ride("2026-12-01T07:00", km = 41.99)
        ride("2026-12-01T12:00", km = 42.41)
        ride("2026-12-02T07:00", km = 11.2)
        assertEquals(emptyList(), keys("secret"))

        val third = ride("2026-12-01T18:00", km = 42.2)
        val twin = ride("2026-12-03T07:00", km = 22.27)
        assertEquals(
            mapOf("secret:marathon" to third, "secret:three_rides" to third, "secret:twin" to twin),
            earned().filterKeys { it.startsWith("secret:") },
        )
    }

    @Test
    fun `the total distance collects the stamps of the cities passed`() {
        ride("2026-12-01T07:00", km = 30.0)
        assertEquals(emptyList(), keys("stamp"))

        val aceh = ride("2026-12-02T07:00", km = 10.0)
        ride("2026-12-03T07:00", km = 80.0)
        assertEquals(listOf("banda_aceh", "sigli"), keys("stamp"))
        assertEquals(aceh, earned()["stamp:banda_aceh"])
        assertEquals(emptyList(), keys("passport"))
    }

    @Test
    fun `Merauke completes the passport`() {
        ride("2026-12-01T07:00", km = 13_000.0)

        assertEquals(PassportRoute.cities.size - 1, keys("stamp").size)
        assertTrue("passport:merauke" in earned())
    }

    private companion object {
        const val LAT = -6.99
        const val LON = 110.42
    }
}
