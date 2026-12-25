package com.ridecomp.platform.weather

import com.ridecomp.core.config.WeatherConfig
import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.engine.weather.WeatherHour
import java.util.Locale
import org.json.JSONException
import org.json.JSONObject

/** Request address and reply of the Open-Meteo forecast API. */
internal object OpenMeteoJson {
    private const val TIME = "time"
    private const val RAIN_CHANCE = "precipitation_probability"
    private const val RAIN = "precipitation"
    private const val WIND = "wind_speed_10m"
    private const val GUSTS = "wind_gusts_10m"
    private const val HOURLY = "hourly"
    private const val CENTI = 100.0
    private const val MS_PER_S = 1_000L
    private const val HOUR_MS = 3_600_000L
    private const val MAX_CHANCE_PCT = 100

    /** Far above any record: a value beyond these is an error, not weather. */
    private const val MAX_RAIN_MM = 500.0
    private const val MAX_WIND_MPS = 150.0

    fun url(area: WeatherArea): String = String.format(
        Locale.US,
        "%s?latitude=%.2f&longitude=%.2f&hourly=%s&forecast_hours=%d&timeformat=unixtime&wind_speed_unit=ms",
        WeatherConfig.FORECAST_URL,
        area.latCentiDeg / CENTI,
        area.lonCentiDeg / CENTI,
        listOf(RAIN_CHANCE, RAIN, WIND, GUSTS).joinToString(","),
        WeatherConfig.FORECAST_HOURS,
    )

    /** Null when the reply is not a forecast; an hour with a missing or impossible value is left out. */
    fun forecast(json: String, area: WeatherArea, fetchedAtMs: Long): WeatherForecast? = try {
        val hourly = JSONObject(json).getJSONObject(HOURLY)
        val count = minOf(hourly.getJSONArray(TIME).length(), WeatherConfig.MAX_HOURS)
        (0 until count).mapNotNull { hourly.hour(it) }
            .sortedBy { it.startMs }
            .takeIf { it.isNotEmpty() }
            ?.let { WeatherForecast(area, fetchedAtMs, it) }
    } catch (_: JSONException) {
        null
    }

    /** Rain, its chance and the gusts are those of the hour BEFORE the given time. */
    private fun JSONObject.hour(index: Int): WeatherHour? {
        val endMs = getJSONArray(TIME).optLong(index) * MS_PER_S
        val values = listOf(RAIN_CHANCE, RAIN, WIND, GUSTS).map { getJSONArray(it).optDouble(index) }
        val limits = listOf(MAX_CHANCE_PCT.toDouble(), MAX_RAIN_MM, MAX_WIND_MPS, MAX_WIND_MPS)
        // NaN, for a missing value, is in no range.
        val isValid = endMs > 0 && values.zip(limits).all { (value, limit) -> value in 0.0..limit }
        if (!isValid) return null
        val (chance, rain) = values
        val (wind, gust) = values.drop(2)
        return WeatherHour(endMs - HOUR_MS, endMs, chance.toInt(), rain, wind, gust)
    }
}
