package com.ridecomp.core.engine.weather

import com.ridecomp.core.config.WeatherConfig

/** What the rider is told about the next hours before a ride (T26.1). */
public sealed interface WeatherOutlook {
    /** No forecast that covers the coming hour. */
    public data object Unavailable : WeatherOutlook

    /** Rain is likely, or only possible, in [hour]; [isNow] when that hour has begun. */
    public data class Rain(val hour: WeatherHour, val isNow: Boolean, val isLikely: Boolean = true) : WeatherOutlook

    /** Little chance of rain for [hours] hours; [now] is the current hour. */
    public data class Dry(val now: WeatherHour, val hours: Int) : WeatherOutlook

    public companion object {
        private const val HOUR_MS = 3_600_000L

        /** Promises no more dry hours than the forecast covers without a gap. */
        public fun of(forecast: WeatherForecast?, nowMs: Long): WeatherOutlook =
            forecast?.at(nowMs)?.let { now -> of(forecast, now, nowMs) } ?: Unavailable

        private fun of(forecast: WeatherForecast, now: WeatherHour, nowMs: Long): WeatherOutlook {
            val withinMs = WeatherConfig.OUTLOOK_HOURS * HOUR_MS
            val rain = forecast.nextRain(nowMs, withinMs)
                ?: forecast.next(nowMs, withinMs).filter { it.isRainPossible }.firstThatMatters()
            if (rain != null) return Rain(rain, isNow = rain.startMs <= nowMs, rain.isRainLikely)
            val hours = ((forecast.coveredUntilMs(now) - nowMs) / HOUR_MS).toInt()
            return if (hours >= 1) Dry(now, hours.coerceAtMost(WeatherConfig.OUTLOOK_HOURS)) else Unavailable
        }

        /** The first real rain at a fair chance; without any, the first with a good part of the most to expect. */
        private fun List<WeatherHour>.firstThatMatters(): WeatherHour? {
            firstOrNull { it.rainMm >= WeatherConfig.RAIN_MM && it.rainChancePct >= WeatherConfig.POSSIBLE_CHANCE_PCT }
                ?.let { return it }
            val most = maxOfOrNull { it.rainChancePct * it.rainMm } ?: return null
            return first { it.rainChancePct * it.rainMm >= most * WeatherConfig.MATTERS_SHARE }
        }

        private fun WeatherForecast.coveredUntilMs(from: WeatherHour): Long =
            hours.filter { it.startMs >= from.endMs }.fold(from.endMs) { endMs, next ->
                if (next.startMs == endMs) next.endMs else endMs
            }
    }
}
