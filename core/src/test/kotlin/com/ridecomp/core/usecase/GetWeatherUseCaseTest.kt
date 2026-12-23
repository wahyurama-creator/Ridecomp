package com.ridecomp.core.usecase

import com.ridecomp.core.config.WeatherConfig
import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.engine.weather.WeatherHour
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeWeatherRepository
import com.ridecomp.core.testing.FakeWeatherSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class GetWeatherUseCaseTest {
    private val home = WeatherArea(-780, 11_037)
    private val clock = FakeClock()
    private val repository = FakeWeatherRepository()
    private val source = FakeWeatherSource()

    private fun getWeather(isOn: Boolean = true) =
        GetWeatherUseCase(FakeSettingsRepository(RideSettings(isWeatherEnabled = isOn)), repository, source, clock)

    private fun forecast(area: WeatherArea = home) = WeatherForecast(
        area,
        clock.nowMs(),
        listOf(WeatherHour(clock.nowMs(), clock.nowMs() + 3 * WeatherConfig.FRESH_MS, 60, 1.0, 2.0, 4.0)),
    )

    @Test
    fun `switched off nothing is asked and nothing is kept`() = runTest {
        repository.stored = forecast()

        assertNull(getWeather(isOn = false)(home))
        assertEquals(emptyList(), source.asked)
        assertNull(repository.stored)
    }

    @Test
    fun `a fresh forecast is not asked for again, an older one or another place is`() = runTest {
        source.answer = forecast()
        val getWeather = getWeather()

        assertEquals(source.answer, getWeather(home))
        getWeather(home)
        assertEquals(1, source.asked.size)

        clock.advanceBy(WeatherConfig.FRESH_MS)
        getWeather(home)
        assertEquals(2, source.asked.size)

        getWeather(home.copy(lonCentiDeg = 11_100))
        assertEquals(3, source.asked.size)
    }

    @Test
    fun `without network the last forecast counts nearby while it covers this hour`() = runTest {
        val last = forecast().also { repository.stored = it }
        clock.advanceBy(WeatherConfig.FRESH_MS)

        assertEquals(last, getWeather()(home.copy(latCentiDeg = -775)))
        assertNull(getWeather()(home.copy(latCentiDeg = -700)))
        clock.advanceBy(2 * WeatherConfig.FRESH_MS)
        assertNull(getWeather()(home))
    }
}
