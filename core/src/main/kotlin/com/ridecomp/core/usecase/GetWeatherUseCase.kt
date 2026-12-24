package com.ridecomp.core.usecase

import com.ridecomp.core.config.WeatherConfig
import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.engine.weather.WeatherOutlook
import com.ridecomp.core.repository.SettingsRepository
import com.ridecomp.core.repository.WeatherRepository
import com.ridecomp.core.source.Clock
import com.ridecomp.core.source.NetworkStatusSource
import com.ridecomp.core.source.WeatherSource
import kotlinx.coroutines.flow.first

/**
 * Outlook for a ride that starts in an area (T26.1): the last one while it is fresh, else a new one, and without
 * network the last one if it still covers this hour nearby. Switched off, nothing is asked;
 * saving the settings then removes the last forecast.
 * After a failed request it waits longer and longer, until the network returns. Not thread-safe: one per screen.
 */
public class GetWeatherUseCase(
    private val settings: SettingsRepository,
    private val repository: WeatherRepository,
    private val source: WeatherSource,
    private val network: NetworkStatusSource,
    private val clock: Clock,
) {
    private var retryWaitMs = 0L
    private var failedAtMs = 0L
    private var wasConnected = false

    /** Null when switched off. */
    public suspend operator fun invoke(area: WeatherArea): WeatherOutlook? {
        if (!settings.getRideSettings().isWeatherEnabled) return null
        return WeatherOutlook.of(forecast(area), clock.nowMs())
    }

    private suspend fun forecast(area: WeatherArea): WeatherForecast? {
        val last = repository.get()
        val now = clock.nowMs()
        return last?.takeIf { it.area == area && it.isFresh(now) }
            ?: fetch(area)?.also { repository.set(it) }
            ?: last?.takeIf { it.area.isNear(area) && it.at(now) != null }
    }

    private suspend fun fetch(area: WeatherArea): WeatherForecast? {
        // Not a condition to ask: some networks work although Android cannot confirm it.
        val isConnected = network.observe().first().isConnected
        if (isConnected && !wasConnected) retryWaitMs = 0
        wasConnected = isConnected
        if (retryWaitMs > 0 && clock.monotonicMs() - failedAtMs < retryWaitMs) return null
        val forecast = source.fetch(area)
        failedAtMs = clock.monotonicMs()
        retryWaitMs = when {
            forecast != null -> 0
            retryWaitMs == 0L -> WeatherConfig.RETRY_MS
            else -> (retryWaitMs * 2).coerceAtMost(WeatherConfig.MAX_RETRY_MS)
        }
        return forecast
    }
}
