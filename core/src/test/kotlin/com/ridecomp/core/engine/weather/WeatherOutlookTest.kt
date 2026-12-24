package com.ridecomp.core.engine.weather

import kotlin.test.Test
import kotlin.test.assertEquals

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
    fun `possible rain is told from its first hour on, with the hour of the most rain`() {
        val drizzle = hour(1).copy(rainChancePct = 40, rainMm = 0.2)
        val heavy = hour(3).copy(rainChancePct = 20, rainMm = 5.0)

        assertEquals(
            WeatherOutlook.Possible(drizzle, isNow = false, peak = heavy, isOneHour = false),
            outlook(listOf(hour(0), drizzle, hour(2), heavy)),
        )
        val now = hour(0).copy(rainChancePct = 90, rainMm = 0.2)
        assertEquals(
            WeatherOutlook.Possible(now, isNow = true, peak = now, isOneHour = true),
            outlook(listOf(now, hour(1))),
        )
        val (weak, stronger) = listOf(hour(0).copy(rainChancePct = 25), hour(1).copy(rainChancePct = 49))
        assertEquals(
            WeatherOutlook.Possible(weak, isNow = true, peak = stronger, isOneHour = false),
            outlook(listOf(weak, stronger)),
        )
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
