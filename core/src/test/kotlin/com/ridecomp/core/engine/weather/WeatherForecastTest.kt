package com.ridecomp.core.engine.weather

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class WeatherForecastTest {
    private val hourMs = 3_600_000L

    private fun hour(index: Int, chance: Int, mm: Double) =
        WeatherHour(index * hourMs, (index + 1) * hourMs, chance, mm, windMps = 2.0, gustMps = 4.0)

    private fun forecast(vararg hours: WeatherHour) = WeatherForecast(WeatherArea(0, 0), 0, hours.toList())

    @Test
    fun `next rain needs both a chance and an amount`() {
        val forecast = forecast(hour(0, 90, 0.1), hour(1, 40, 5.0), hour(2, 60, 0.5))

        assertEquals(2 * hourMs, forecast.nextRain(nowMs = 0, withinMs = 2 * hourMs)?.startMs)
        assertNull(forecast.nextRain(nowMs = 0, withinMs = hourMs))
    }

    @Test
    fun `rain going on now counts, rain that is over does not`() {
        val forecast = forecast(hour(0, 80, 2.0), hour(1, 0, 0.0))

        assertEquals(0, forecast.nextRain(nowMs = hourMs - 1, withinMs = 0)?.startMs)
        assertNull(forecast.nextRain(nowMs = hourMs, withinMs = hourMs))
    }

    @Test
    fun `the place is rounded and never written out`() {
        val area = WeatherArea.of(-7.795612, 110.369478)

        assertEquals(WeatherArea(-780, 11_037), area)
        assertFalse(area.toString().any(Char::isDigit))
    }
}
