package com.ridecomp.core.usecase

import com.ridecomp.core.config.WeatherConfig
import com.ridecomp.core.engine.recording.ForecastRequest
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

class GetRideForecastUseCaseTest {
    private val start = WeatherArea(-780, 11_037)
    private val nearby = WeatherArea(-775, 11_037)
    private val far = WeatherArea(-700, 11_037)
    private val clock = FakeClock()
    private val repository = FakeWeatherRepository()
    private val source = FakeWeatherSource()

    private fun getForecast(isOn: Boolean = true) =
        GetRideForecastUseCase(FakeSettingsRepository(RideSettings(isWeatherEnabled = isOn)), repository, source, clock)

    private fun forecast(area: WeatherArea): WeatherForecast {
        val now = clock.nowMs()
        return WeatherForecast(area, now, listOf(WeatherHour(now, now + 3 * WeatherConfig.FRESH_MS, 0, 0.0, 2.0, 4.0)))
    }

    @Test
    fun `the forecast from before the ride is used again nearby while it is fresh`() = runTest {
        val known = forecast(start)
        repository.stored = known
        assertEquals(known, getForecast()(ForecastRequest(nearby, mayFetch = true)))
        assertEquals(emptyList(), source.asked)
    }

    @Test
    fun `an older one is replaced, and without a reply it still counts nearby only`() = runTest {
        val known = forecast(start)
        repository.stored = known
        clock.advanceBy(WeatherConfig.FRESH_MS)
        assertEquals(known, getForecast()(ForecastRequest(nearby, mayFetch = true)))
        assertNull(getForecast()(ForecastRequest(far, mayFetch = true)))

        val newer = forecast(far)
        source.answer = newer
        assertEquals(newer, getForecast()(ForecastRequest(far, mayFetch = true)))
        assertEquals(newer, repository.stored)
        assertEquals(listOf(nearby, far, far), source.asked)
    }

    @Test
    fun `on a low battery only the stored one is used`() = runTest {
        val known = forecast(start)
        repository.stored = known
        source.answer = forecast(far)
        assertEquals(known, getForecast()(ForecastRequest(nearby, mayFetch = false)))
        clock.advanceBy(WeatherConfig.FRESH_MS)
        assertEquals(known, getForecast()(ForecastRequest(nearby, mayFetch = false)))
        assertNull(getForecast()(ForecastRequest(far, mayFetch = false)))
        assertEquals(emptyList(), source.asked)
    }

    @Test
    fun `switched off nothing is asked`() = runTest {
        assertNull(getForecast(isOn = false)(ForecastRequest(start, mayFetch = true)))
        assertEquals(emptyList(), source.asked)
    }
}
