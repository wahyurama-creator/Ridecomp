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
    private var nextLookAtMs = 0L
    private var nextRequestAtMs = 0L

    public val active: ActiveReminder?
        get() = banner.shownAtMs?.let { ActiveReminder(ReminderType.RAIN, it, alert) }

    /** After a crash/kill recovery: not shown again this ride if it already was. */
    public fun restore(hasAlreadyFired: Boolean) {
        hasFired = hasAlreadyFired
    }

    public fun onForecast(forecast: WeatherForecast) {
        if (hasFired) return
        this.forecast = forecast
        nextLookAtMs = 0L
    }

    /** Place to ask a forecast for now, else null. The next one comes after [WeatherConfig.RIDE_RETRY_MS] or later. */
    public fun areaToAsk(nowMs: Long, area: WeatherArea, batteryPercent: Int?): WeatherArea? {
        val isWanted = isEnabled && !hasFired && forecast?.isFresh(nowMs) != true
        val isBatteryLow = batteryPercent != null && batteryPercent <= WeatherConfig.RIDE_MIN_BATTERY_PCT
        if (!isWanted || isBatteryLow || nowMs < nextRequestAtMs) return null
        nextRequestAtMs = nowMs + WeatherConfig.RIDE_RETRY_MS
        return area
    }

    /** Returns the event to log, the one time the alert appears. Call only while nothing else owns the slot. */
    public fun onTick(nowMs: Long, area: WeatherArea?): RideEventType? {
        if (banner.isPending) banner.onTick(nowMs)
        val found = area?.takeIf { !hasFired && nowMs >= nextLookAtMs }?.let { rainNear(it, nowMs) } ?: return null
        hasFired = true
        alert = found
        forecast = null
        banner.show(nowMs)
        return RideEventType.REMINDER_RAIN
    }

    public fun yieldSlot(): Unit = banner.yieldSlot()

    public fun acknowledge(): Boolean = banner.acknowledge()

    /** A fresh forecast counts along the way; an older one only near the place it is for. */
    private fun rainNear(area: WeatherArea, nowMs: Long): RainAlert? {
        nextLookAtMs = nowMs + WeatherConfig.RIDE_LOOK_MS
        return forecast?.takeIf { it.isFresh(nowMs) || it.area.isNear(area) }?.let { known ->
            known.nextRain(nowMs, withinMs = WeatherConfig.RIDE_AHEAD_MS)
                ?.let { RainAlert(it, isNow = it.startMs <= nowMs, known.fetchedAtMs) }
        }
    }
}
