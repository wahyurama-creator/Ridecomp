package com.ridecomp.core.source

import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast

/** Asks the weather service once. */
public fun interface WeatherSource {
    /** Null on any failure: no network, an error reply or an unreadable one. */
    public suspend fun fetch(area: WeatherArea): WeatherForecast?
}
