package com.ridecomp.core.testing

import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.repository.WeatherRepository
import com.ridecomp.core.source.WeatherSource

/** [WeatherRepository] in memory. */
public class FakeWeatherRepository(public var stored: WeatherForecast? = null) : WeatherRepository {
    override suspend fun get(): WeatherForecast? = stored

    override suspend fun set(forecast: WeatherForecast?) {
        stored = forecast
    }
}

/** [WeatherSource] answering [answer] (null = no network); keeps the areas it was asked for. */
public class FakeWeatherSource(public var answer: WeatherForecast? = null) : WeatherSource {
    public val asked: MutableList<WeatherArea> = mutableListOf()

    override suspend fun fetch(area: WeatherArea): WeatherForecast? {
        asked += area
        return answer
    }
}
