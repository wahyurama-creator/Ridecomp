package com.ridecomp.core.usecase

import com.ridecomp.core.engine.training.RainAdvice
import com.ridecomp.core.repository.WeatherRepository
import com.ridecomp.core.source.Clock

/**
 * Rain advice for today's planned ride (T26.3, D-251). The place is that of the last forecast, so no GPS is needed;
 * without one there is no advice. When to ask for a new forecast is up to [GetWeatherUseCase]: one per screen.
 */
public class GetTrainingRainAdviceUseCase(
    private val getWeather: GetWeatherUseCase,
    private val repository: WeatherRepository,
    private val clock: Clock,
) {
    public suspend operator fun invoke(rideS: Int): RainAdvice? {
        val area = repository.get()?.area ?: return null
        return RainAdvice.of(getWeather(area), rideS, clock.nowMs())
    }
}
