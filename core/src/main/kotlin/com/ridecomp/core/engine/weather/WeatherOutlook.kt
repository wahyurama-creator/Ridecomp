package com.ridecomp.core.engine.weather

import com.ridecomp.core.config.WeatherConfig

/** What the rider is told about the next hours before a ride (T26.1). */
public sealed interface WeatherOutlook {
    /** No forecast that covers the coming hour. */
    public data object Unavailable : WeatherOutlook

    /** Rain is likely in [hour]; [isNow] when that hour has begun. */
    public data class Rain(val hour: WeatherHour, val isNow: Boolean) : WeatherOutlook

    /**
     * No likely rain, but some chance from the hour [from] on, with the most to expect in the hour [peak];
     * [isOneHour] when no other hour has any.
     */
    public data class Possible(
        val from: WeatherHour,
        val isNow: Boolean,
        val peak: WeatherHour,
        val isOneHour: Boolean,
    ) : WeatherOutlook

    /** Little chance of rain for [hours] hours; [now] is the current hour. */
    public data class Dry(val now: WeatherHour, val hours: Int) : WeatherOutlook

    public companion object {
        private const val HOUR_MS = 3_600_000L

        /** Promises no more dry hours than the forecast covers without a gap. */
        public fun of(forecast: WeatherForecast?, nowMs: Long): WeatherOutlook =
            forecast?.at(nowMs)?.let { now -> of(forecast, now, nowMs) } ?: Unavailable

        private fun of(forecast: WeatherForecast, now: WeatherHour, nowMs: Long): WeatherOutlook {
            val withinMs = WeatherConfig.OUTLOOK_HOURS * HOUR_MS
            return forecast.nextRain(nowMs, withinMs)?.let { Rain(it, isNow = it.startMs <= nowMs) }
                ?: forecast.next(nowMs, withinMs).filter { it.isRainPossible }.toPossible(nowMs)
                ?: dry(forecast, now, nowMs)
        }

        private fun List<WeatherHour>.toPossible(nowMs: Long): Possible? = firstOrNull()?.let { first ->
            val peak = maxWith(compareBy({ it.rainChancePct * it.rainMm }, { it.rainChancePct }))
            Possible(first, isNow = first.startMs <= nowMs, peak, isOneHour = size == 1)
        }

        private fun dry(forecast: WeatherForecast, now: WeatherHour, nowMs: Long): WeatherOutlook {
            val hours = ((forecast.coveredUntilMs(now) - nowMs) / HOUR_MS).toInt()
            return if (hours >= 1) Dry(now, hours.coerceAtMost(WeatherConfig.OUTLOOK_HOURS)) else Unavailable
        }

        private fun WeatherForecast.coveredUntilMs(from: WeatherHour): Long =
            hours.filter { it.startMs >= from.endMs }.fold(from.endMs) { endMs, next ->
                if (next.startMs == endMs) next.endMs else endMs
            }
    }
}
