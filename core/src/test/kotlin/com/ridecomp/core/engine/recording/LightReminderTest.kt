package com.ridecomp.core.engine.recording

import com.ridecomp.core.engine.sun.SunCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LightReminderTest {
    private val lat = 0.0
    private val lon = 0.0
    private val sunsetMs = requireNotNull(
        SunCalculator.sunsetUtc(lat, lon, LocalDate.of(2026, 3, 20))?.toInstant()?.toEpochMilli(),
    )
    private val minuteMs = 60_000L

    @Test
    fun `stays silent well before the lead time`() {
        val reminder = LightReminder(isEnabled = true, minutesBefore = 30)
        assertFalse(reminder.onTick(sunsetMs - 60 * minuteMs, lat, lon))
    }

    @Test
    fun `fires once the lead time is reached`() {
        val reminder = LightReminder(isEnabled = true, minutesBefore = 30)
        assertTrue(reminder.onTick(sunsetMs - 29 * minuteMs, lat, lon))
    }

    @Test
    fun `fires on New Year's Eve like on any other day`() {
        val dayMs = 24 * 60 * minuteMs
        val eveSunsetMs = requireNotNull(SunCalculator.sunsetUtc(lat, lon, LocalDate.of(2026, 12, 30)))
            .toInstant().toEpochMilli() + dayMs
        val reminder = LightReminder(isEnabled = true, minutesBefore = 30)

        assertFalse(reminder.onTick(eveSunsetMs - 60 * minuteMs, lat, lon))
        assertTrue(reminder.onTick(eveSunsetMs - 25 * minuteMs, lat, lon))
    }

    @Test
    fun `does not fire again after it already has`() {
        val reminder = LightReminder(isEnabled = true, minutesBefore = 30)
        assertTrue(reminder.onTick(sunsetMs - 29 * minuteMs, lat, lon))
        assertFalse(reminder.onTick(sunsetMs, lat, lon))
    }

    @Test
    fun `fires when the ride starts after sunset`() {
        val reminder = LightReminder(isEnabled = true, minutesBefore = 30)
        assertTrue(reminder.onTick(sunsetMs + 10 * minuteMs, lat, lon))
    }

    @Test
    fun `stays silent when disabled`() {
        val reminder = LightReminder(isEnabled = false, minutesBefore = 30)
        assertFalse(reminder.onTick(sunsetMs + 10 * minuteMs, lat, lon))
    }

    @Test
    fun `stays silent without a GPS fix`() {
        val reminder = LightReminder(isEnabled = true, minutesBefore = 30)
        assertFalse(reminder.onTick(sunsetMs, null, null))
    }

    @Test
    fun `uses the local calendar date at the longitude, not the UTC date`() {
        // lon -120 is roughly UTC-8: the local evening sunset instant already falls on the next UTC
        // calendar date. Feeding that instant's UTC date to SunCalculator would look up the wrong
        // (following) day's sunset, about 24h away, and wrongly stay silent.
        val farWestLat = 0.0
        val farWestLon = -120.0
        val localDate = LocalDate.of(2026, 6, 15)
        val farWestSunsetMs =
            requireNotNull(SunCalculator.sunsetUtc(farWestLat, farWestLon, localDate)?.toInstant()?.toEpochMilli())
        val utcDateOfSunset = Instant.ofEpochMilli(farWestSunsetMs).atZone(ZoneOffset.UTC).toLocalDate()
        assertEquals(localDate.plusDays(1), utcDateOfSunset) // sanity check: this case does cross midnight UTC

        val reminder = LightReminder(isEnabled = true, minutesBefore = 30)
        assertTrue(reminder.onTick(farWestSunsetMs - 10 * minuteMs, farWestLat, farWestLon))
    }
}
