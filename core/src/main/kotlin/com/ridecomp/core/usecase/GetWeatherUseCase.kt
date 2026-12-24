package com.ridecomp.core.usecase

import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.engine.weather.WeatherOutlook
import com.ridecomp.core.repository.SettingsRepository
import com.ridecomp.core.repository.WeatherRepository
import com.ridecomp.core.source.Clock
import com.ridecomp.core.source.WeatherSource

/**
 * Outlook for a ride that starts in an area (T26.1): the last one while it is fresh, else a new one, and without
 * network the last one if it still covers this hour nearby. Switched off, nothing is asked and nothing is kept.
 */
public class GetWeatherUseCase(
    private val settings: SettingsRepository,
    private val repository: WeatherRepository,
    private val source: WeatherSource,
    private val clock: Clock,
) {
    /** Null when switched off. */
    public suspend operator fun invoke(area: WeatherArea): WeatherOutlook? {
        if (!settings.getRideSettings().isWeatherEnabled) {
            repository.set(null)
            return null
        }
        return WeatherOutlook.of(forecast(area), clock.nowMs())
    }

    private suspend fun forecast(area: WeatherArea): WeatherForecast? {
        val last = repository.get()
        val now = clock.nowMs()
        return last?.takeIf { it.area == area && it.isFresh(now) }
            ?: source.fetch(area)?.also { repository.set(it) }
            ?: last?.takeIf { it.area.isNear(area) && it.at(now) != null }
    }
}
