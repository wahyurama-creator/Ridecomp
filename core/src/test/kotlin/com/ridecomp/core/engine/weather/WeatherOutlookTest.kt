package com.ridecomp.core.engine.weather

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class WeatherOutlookTest {
    private val hourMs = 3_600_000L

    private fun hour(index: Int, isRainy: Boolean = false) = WeatherHour(
        index * hourMs,
        (index + 1) * hourMs,
        rainChancePct = if (isRainy) 80 else 10,
        rainMm = if (isRainy) 2.0 else 0.0,
        windMps = 2.0,
        gustMps = 4.0,
    )

    private fun outlook(hours: List<WeatherHour>, nowMs: Long = 0) =
        WeatherOutlook.of(WeatherForecast(WeatherArea(0, 0), 0, hours), nowMs)

    @Test
    fun `rain within the outlook is told, later rain is not`() {
        assertEquals(WeatherOutlook.Rain(hour(3, true), isNow = false), outlook((0..9).map { hour(it, it == 3) }))
        assertEquals(WeatherOutlook.Rain(hour(0, true), isNow = true), outlook((0..9).map { hour(it, it == 0) }))
        assertEquals(WeatherOutlook.Dry(hour(0), hours = 6), outlook((0..9).map { hour(it, it == 9) }))
    }

    @Test
    fun `possible rain is told for the first hour that matters, never as dry`() {
        fun told(vararg rain: Pair<Int, Double>): Int {
            val hours = rain.mapIndexed { i, (chance, mm) -> hour(i).copy(rainChancePct = chance, rainMm = mm) }
            val outlook = outlook(hours)
            assertIs<WeatherOutlook.Rain>(outlook)
            assertEquals(false, outlook.isLikely)
            return hours.indexOf(outlook.hour)
        }

        assertEquals(2, told(0 to 0.0, 0 to 0.0, 45 to 5.0, 46 to 0.0))
        assertEquals(0, told(45 to 2.0, 0 to 0.0, 46 to 0.0))
        assertEquals(0, told(45 to 2.0, 45 to 5.0))
        assertEquals(0, told(45 to 0.9, 5 to 20.0))
        assertEquals(0, told(20 to 5.0, 30 to 0.0))
        assertEquals(1, told(25 to 0.0, 49 to 8.0))
        assertEquals(1, told(5 to 0.4, 49 to 8.0))
        assertEquals(0, told(90 to 0.2, 1 to 0.3))
        assertEquals(0, told(30 to 0.0, 40 to 0.0))
    }

    @Test
    fun `no more dry hours are promised than the forecast covers`() {
        assertEquals(WeatherOutlook.Dry(hour(0), hours = 3), outlook((0..2).map(::hour)))
        assertEquals(WeatherOutlook.Dry(hour(0), hours = 2), outlook(listOf(hour(0), hour(1), hour(3), hour(4))))
    }

    @Test
    fun `without a forecast for this hour there is nothing to tell`() {
        assertEquals(WeatherOutlook.Unavailable, WeatherOutlook.of(null, 0))
        assertEquals(WeatherOutlook.Unavailable, outlook(listOf(hour(0)), nowMs = hourMs))
        assertEquals(WeatherOutlook.Unavailable, outlook(listOf(hour(0)), nowMs = 1))
    }
}
