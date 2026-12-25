package com.ridecomp.data.mapper

import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.engine.weather.WeatherHour
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The last forecast as one small JSON value (T26.1). */
internal object WeatherJson {
    private const val LAT = "lat_centi"
    private const val LON = "lon_centi"
    private const val FETCHED_AT = "fetched_at"
    private const val HOURS = "hours"
    private const val START = "start"
    private const val END = "end"
    private const val CHANCE = "rain_pct"
    private const val RAIN = "rain_mm"
    private const val WIND = "wind_mps"
    private const val GUST = "gust_mps"

    fun encode(forecast: WeatherForecast): String = JSONObject()
        .put(LAT, forecast.area.latCentiDeg)
        .put(LON, forecast.area.lonCentiDeg)
        .put(FETCHED_AT, forecast.fetchedAtMs)
        .put(HOURS, JSONArray(forecast.hours.map(::encodeHour)))
        .toString()

    private fun encodeHour(hour: WeatherHour): JSONObject = JSONObject()
        .put(START, hour.startMs)
        .put(END, hour.endMs)
        .put(CHANCE, hour.rainChancePct)
        .put(RAIN, hour.rainMm)
        .put(WIND, hour.windMps)
        .put(GUST, hour.gustMps)

    /** Null when unreadable: the forecast is asked for again. */
    fun decode(json: String): WeatherForecast? = try {
        val root = JSONObject(json)
        val hours = root.getJSONArray(HOURS)
        WeatherForecast(
            area = WeatherArea(root.getInt(LAT), root.getInt(LON)),
            fetchedAtMs = root.getLong(FETCHED_AT),
            hours = (0 until hours.length()).map { decodeHour(hours.getJSONObject(it)) },
        )
    } catch (_: JSONException) {
        null
    }

    private fun decodeHour(json: JSONObject) = WeatherHour(
        startMs = json.getLong(START),
        endMs = json.getLong(END),
        rainChancePct = json.getInt(CHANCE),
        rainMm = json.getDouble(RAIN),
        windMps = json.getDouble(WIND),
        gustMps = json.getDouble(GUST),
    )
}
