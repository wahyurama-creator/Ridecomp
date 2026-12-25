package com.ridecomp.core.repository

import com.ridecomp.core.engine.weather.WeatherForecast

/** The last forecast, kept for a ride without network (T26.1). */
public interface WeatherRepository {
    /** Null when there is none, or it cannot be read. */
    public suspend fun get(): WeatherForecast?

    /** Replaces the last forecast, unless it was switched off meanwhile: that removes it for good. */
    public suspend fun set(forecast: WeatherForecast)
}
