package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.WeatherConfig
import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.engine.weather.WeatherHour
import com.ridecomp.core.model.RideEventType

/** Likely rain in [hour], from a forecast asked for at [fetchedAtMs]; [isNow] when that hour has begun. */
public data class RainAlert(val hour: WeatherHour, val isNow: Boolean, val fetchedAtMs: Long)

/**
 * Warns once per ride that rain is likely within the hour, and says when a newer forecast is worth asking for
 * (T26.2, D-248). Runs on the recorder's own seconds: no timer, no extra GPS. Keeps one forecast, and none after the
 * alert. The caller asks for the forecast and hands it over with [onForecast]; the ride never waits for it.
 */
public class RainWatch(private val isEnabled: Boolean) {
    private val banner = OneShotBanner()
    private var hasFired = false
    private var alert: RainAlert? = null
    private var forecast: WeatherForecast? = null

    /** The forecast is old, but there is no newer one: no reply, or none asked for on a low battery. */
    private var isNewestKnown = false
    private var nextLookAtMs = 0L
    private var nextRequestAtMs = 0L

    public val active: ActiveReminder?
        get() = banner.shownAtMs?.let { ActiveReminder(ReminderType.RAIN, it, alert) }

    /** After a crash/kill recovery: not shown again this ride if it already was. */
    public fun restore(hasAlreadyFired: Boolean) {
        hasFired = hasAlreadyFired
    }

    public fun onForecast(forecast: WeatherForecast, nowMs: Long) {
        if (hasFired) return
        this.forecast = forecast
        isNewestKnown = !forecast.isFresh(nowMs)
        // One from before the ride may be nearly an hour old: ask again as soon as it is.
        if (!isNewestKnown) nextRequestAtMs = minOf(nextRequestAtMs, forecast.fetchedAtMs + WeatherConfig.FRESH_MS)
        nextLookAtMs = 0L
    }

    /** Place to ask a forecast for now, else null. The next one comes after [WeatherConfig.RIDE_RETRY_MS] or later. */
    public fun areaToAsk(nowMs: Long, area: WeatherArea, batteryPercent: Int?): WeatherArea? {
        val isWanted = isEnabled && !hasFired && forecast?.isFresh(nowMs) != true
        val isBatteryLow = batteryPercent != null && batteryPercent <= WeatherConfig.RIDE_MIN_BATTERY_PCT
        if (isWanted && isBatteryLow) isNewestKnown = true
        if (!isWanted || isBatteryLow || isBefore(nextRequestAtMs, nowMs, WeatherConfig.RIDE_RETRY_MS)) return null
        nextRequestAtMs = nowMs + WeatherConfig.RIDE_RETRY_MS
        isNewestKnown = false
        return area
    }

    /**
     * Returns the event to log, the one time the alert appears. Call only while nothing else owns the slot, and only
     * while riding: on a break the rider would miss it, see [hold].
     */
    public fun onTick(nowMs: Long, area: WeatherArea?): RideEventType? {
        if (banner.isPending) banner.onTick(nowMs)
        val isDue = !hasFired && !isBefore(nextLookAtMs, nowMs, WeatherConfig.RIDE_LOOK_MS)
        val found = area?.takeIf { isDue }?.let { rainNear(it, nowMs) } ?: return null
        hasFired = true
        alert = found
        forecast = null
        banner.show(nowMs)
        return RideEventType.REMINDER_RAIN
    }

    /** On a break: a banner already due waits for the rider instead of going away. */
    public fun hold(nowMs: Long): Unit = banner.hold(nowMs)

    public fun yieldSlot(): Unit = banner.yieldSlot()

    public fun acknowledge(): Boolean = banner.acknowledge()

    /** Still waiting for [untilMs]; not when it is further away than [waitMs]: then the clock was set back. */
    private fun isBefore(untilMs: Long, nowMs: Long, waitMs: Long): Boolean = untilMs - nowMs in 1..waitMs

    /** A fresh forecast counts along the way; an older one near its place, and only when there is no newer one. */
    private fun rainNear(area: WeatherArea, nowMs: Long): RainAlert? {
        nextLookAtMs = nowMs + WeatherConfig.RIDE_LOOK_MS
        return forecast?.takeIf { it.isFresh(nowMs) || (isNewestKnown && it.area.isNear(area)) }?.let { known ->
            known.next(nowMs, withinMs = WeatherConfig.RIDE_AHEAD_MS)
                .firstOrNull { it.isRainLikely && it.endMs - nowMs >= WeatherConfig.RIDE_RAIN_LEFT_MS }
                ?.let { RainAlert(it, isNow = it.startMs <= nowMs, known.fetchedAtMs) }
        }
    }
}
