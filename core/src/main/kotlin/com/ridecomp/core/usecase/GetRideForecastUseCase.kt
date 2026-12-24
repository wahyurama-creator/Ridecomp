package com.ridecomp.core.usecase

import com.ridecomp.core.engine.recording.ForecastRequest
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.repository.SettingsRepository
import com.ridecomp.core.repository.WeatherRepository
import com.ridecomp.core.source.Clock
import com.ridecomp.core.source.WeatherSource

/**
 * Forecast for a place on the way (T26.2): a fresh one of nearby (as asked for before the ride) is used again, else a
 * new one. When to call is up to [com.ridecomp.core.engine.recording.RainWatch].
 */
public class GetRideForecastUseCase(
    private val settings: SettingsRepository,
    private val repository: WeatherRepository,
    private val source: WeatherSource,
    private val clock: Clock,
) {
    /** Null when switched off, or without a reply and nothing usable stored. */
    public suspend operator fun invoke(request: ForecastRequest): WeatherForecast? {
        if (!settings.getRideSettings().isWeatherEnabled) return null
        val now = clock.nowMs()
        val nearby = repository.get()?.takeIf { it.area.isNear(request.area) }
        return nearby?.takeIf { it.isFresh(now) }
            ?: request.takeIf { it.mayFetch }?.let { source.fetch(it.area) }?.also { repository.set(it) }
            ?: nearby?.takeIf { it.at(now) != null }
    }
}
