package com.ridecomp.core.engine.sun

import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SunCalculatorTest {

    @Test
    fun `equator sunset stays close to 18 00 local solar time`() {
        // At the equator and near the equinox the sun sets close to 18:00 local solar time
        // (longitude 0 = solar time equals UTC) all year round.
        val sunset = SunCalculator.sunsetUtc(latDeg = 0.0, lonDeg = 0.0, date = LocalDate.of(2026, 3, 20))
        assertNotNullWithinMinutesOf(sunset, expectedHourUtc = 18, 0, toleranceMinutes = 20)
    }

    @Test
    fun `jakarta sunset is in the evening`() {
        val sunset = SunCalculator.sunsetUtc(latDeg = -6.2088, lonDeg = 106.8456, date = LocalDate.of(2026, 7, 15))
        requireNotNull(sunset)
        // WIB = UTC+7; Jakarta's sunset is always roughly 17:40-18:10 local.
        val localHour = sunset.withZoneSameInstant(ZoneOffset.ofHours(7)).hour
        assertEquals(17, localHour)
    }

    @Test
    fun `far north has no sunset in local summer`() {
        // Above the Arctic Circle in June the sun does not set (midnight sun).
        val sunset = SunCalculator.sunsetUtc(latDeg = 78.0, lonDeg = 15.0, date = LocalDate.of(2026, 6, 21))
        assertNull(sunset)
    }

    @Test
    fun `far north has no sunset in local winter either`() {
        // Above the Arctic Circle in December the sun never rises (polar night), so there is no sunset.
        val sunset = SunCalculator.sunsetUtc(latDeg = 78.0, lonDeg = 15.0, date = LocalDate.of(2026, 12, 21))
        assertNull(sunset)
    }

    @Test
    fun `mid latitude sunset moves later from winter to summer`() {
        // Jakarta is too close to the equator to show seasonal drift; use a mid-latitude city instead.
        val winter = SunCalculator.sunsetUtc(latDeg = 51.5074, lonDeg = -0.1278, date = LocalDate.of(2026, 12, 21))
        val summer = SunCalculator.sunsetUtc(latDeg = 51.5074, lonDeg = -0.1278, date = LocalDate.of(2026, 6, 21))
        requireNotNull(winter)
        requireNotNull(summer)
        // Compare time-of-day (both dates are UTC = London's own civil zone in winter), not the absolute
        // instant: December's calendar date is later in the year than June's regardless of sunset time.
        assertTrue(summer.toLocalTime().isAfter(winter.toLocalTime()))
    }

    @Test
    fun `equator sunrise stays close to 06 00 local solar time`() {
        val sunrise = SunCalculator.sunriseUtc(latDeg = 0.0, lonDeg = 0.0, date = LocalDate.of(2026, 3, 20))
        assertNotNullWithinMinutesOf(sunrise, expectedHourUtc = 6, 0, toleranceMinutes = 20)
    }

    @Test
    fun `jakarta sunrise is in the morning, before that day's sunset`() {
        val date = LocalDate.of(2026, 7, 15)
        val sunrise = SunCalculator.sunriseUtc(latDeg = -6.2088, lonDeg = 106.8456, date = date)
        val sunset = SunCalculator.sunsetUtc(latDeg = -6.2088, lonDeg = 106.8456, date = date)
        requireNotNull(sunrise)
        requireNotNull(sunset)
        assertTrue(sunrise.isBefore(sunset))
        // WIB = UTC+7; Jakarta's sunrise is always roughly 05:40-06:10 local.
        val localHour = sunrise.withZoneSameInstant(ZoneOffset.ofHours(7)).hour
        assertTrue("expected an early-morning hour, got $localHour", localHour in 5..6)
    }

    @Test
    fun `far north has no sunrise in local winter`() {
        val sunrise = SunCalculator.sunriseUtc(latDeg = 78.0, lonDeg = 15.0, date = LocalDate.of(2026, 12, 21))
        assertNull(sunrise)
    }

    @Test
    fun `honolulu sunset lands on the evening of the requested local date, not the day before in UTC`() {
        // Honolulu is UTC-10 with no sunset-crossing DST; its evening sunset is always the next UTC
        // calendar day. A naive "same UTC date as input" implementation returns a sunset a day too early.
        val requestedDate = LocalDate.of(2026, 7, 15)
        val sunset = SunCalculator.sunsetUtc(latDeg = 21.3069, lonDeg = -157.8583, date = requestedDate)
        requireNotNull(sunset)
        assertEquals(requestedDate.plusDays(1), sunset.toLocalDate())
        // Local civil time (UTC-10, no DST) should read as an evening hour on the requested date.
        val honoluluLocal = sunset.withZoneSameInstant(ZoneOffset.ofHours(-10))
        assertEquals(requestedDate, honoluluLocal.toLocalDate())
        assertTrue("expected an evening hour, got ${honoluluLocal.hour}", honoluluLocal.hour in 18..20)
    }

    @Test
    fun `every day has its own sunrise and sunset, also around New Year`() {
        val cities = mapOf(
            "Jakarta" to (-6.2 to 106.8),
            "London" to (51.5 to -0.1),
            "Honolulu" to (21.3 to -157.9),
            "Auckland" to (-36.8 to 174.8),
        )
        val events = mapOf("sunrise" to SunCalculator::sunriseUtc, "sunset" to SunCalculator::sunsetUtc)
        val days = generateSequence(LocalDate.of(2026, 1, 1)) { it.plusDays(1) }
            .takeWhile { it < LocalDate.of(2030, 1, 1) }.toList()
        cities.forEach { (city, position) ->
            val (lat, lon) = position
            events.forEach { (name, event) ->
                days.zipWithNext { day, next ->
                    val first = requireNotNull(event(lat, lon, day))
                    val second = requireNotNull(event(lat, lon, next))
                    assertEquals("$city $name", day, SunCalculator.localDateAt(first.toInstant().toEpochMilli(), lon))
                    val driftMin = java.time.Duration.between(first, second).toMinutes() - 24 * 60
                    assertTrue("$city $name $day: $driftMin min", driftMin in -4..4)
                }
            }
        }
    }

    private fun assertNotNullWithinMinutesOf(
        actual: ZonedDateTime?,
        expectedHourUtc: Int,
        expectedMinuteUtc: Int,
        toleranceMinutes: Long,
    ) {
        requireNotNull(actual)
        val expected = actual.toLocalDate().atTime(expectedHourUtc, expectedMinuteUtc).atZone(ZoneOffset.UTC)
        val diffMinutes = Math.abs(java.time.Duration.between(expected, actual).toMinutes())
        val message = "expected within $toleranceMinutes min of $expected but was $actual"
        assertTrue(message, diffMinutes <= toleranceMinutes)
    }
}
