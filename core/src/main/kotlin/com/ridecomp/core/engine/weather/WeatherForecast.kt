package com.ridecomp.core.engine.weather

import com.ridecomp.core.config.WeatherConfig
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A place rounded to 0.01° (about 1 km), in hundredths of a degree. Only this leaves the phone: the type cannot
 * hold the rider's exact position (D-244).
 */
public data class WeatherArea(val latCentiDeg: Int, val lonCentiDeg: Int) {
    public fun isNear(other: WeatherArea): Boolean =
        abs(latCentiDeg - other.latCentiDeg) <= WeatherConfig.NEARBY_CENTI_DEG &&
            abs(lonCentiDeg - other.lonCentiDeg) <= WeatherConfig.NEARBY_CENTI_DEG

    /** Not a place in a log (DATA-06). */
    override fun toString(): String = "WeatherArea"

    public companion object {
        private const val CENTI = 100

        public fun of(latDeg: Double, lonDeg: Double): WeatherArea =
            WeatherArea((latDeg * CENTI).roundToInt(), (lonDeg * CENTI).roundToInt())
    }
}

/** What is expected between [startMs] and [endMs]. */
public data class WeatherHour(
    val startMs: Long,
    val endMs: Long,
    val rainChancePct: Int,
    val rainMm: Double,
    val windMps: Double,
    val gustMps: Double,
) {
    val isRainLikely: Boolean
        get() = rainChancePct >= WeatherConfig.RAIN_CHANCE_PCT && rainMm >= WeatherConfig.RAIN_MM
}

/** Forecast of one [area]; [hours] in order of time. */
public data class WeatherForecast(val area: WeatherArea, val fetchedAtMs: Long, val hours: List<WeatherHour>) {
    /** The hour that [nowMs] falls in, null when the forecast does not cover it. */
    public fun at(nowMs: Long): WeatherHour? = hours.firstOrNull { nowMs >= it.startMs && nowMs < it.endMs }

    /** The first rainy hour that is not over and starts within [withinMs]. */
    public fun nextRain(nowMs: Long, withinMs: Long): WeatherHour? =
        hours.firstOrNull { it.endMs > nowMs && it.startMs <= nowMs + withinMs && it.isRainLikely }

    /** False too when the phone's clock was set back since. */
    public fun isFresh(nowMs: Long): Boolean = nowMs - fetchedAtMs in 0 until WeatherConfig.FRESH_MS
}
