package com.ridecomp.core.usecase

import com.ridecomp.core.config.WeatherConfig
import com.ridecomp.core.engine.map.NetworkStatus
import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.engine.weather.WeatherHour
import com.ridecomp.core.engine.weather.WeatherOutlook
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeNetworkStatusSource
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeWeatherRepository
import com.ridecomp.core.testing.FakeWeatherSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class GetWeatherUseCaseTest {
    private val home = WeatherArea(-780, 11_037)
    private val clock = FakeClock()
    private val repository = FakeWeatherRepository()
    private val source = FakeWeatherSource()
    private val network = FakeNetworkStatusSource()

    private fun getWeather(isOn: Boolean = true): GetWeatherUseCase {
        val settings = FakeSettingsRepository(RideSettings(isWeatherEnabled = isOn))
        return GetWeatherUseCase(settings, repository, source, network, clock)
    }

    private fun forecast(area: WeatherArea = home) = WeatherForecast(
        area,
        clock.nowMs(),
        listOf(WeatherHour(clock.nowMs(), clock.nowMs() + 3 * WeatherConfig.FRESH_MS, 60, 1.0, 2.0, 4.0)),
    )

    @Test
    fun `switched off nothing is asked`() = runTest {
        assertNull(getWeather(isOn = false)(home))
        assertEquals(emptyList(), source.asked)
    }

    @Test
    fun `a fresh forecast is not asked for again, an older one or another place is`() = runTest {
        source.answer = forecast()
        val getWeather = getWeather()

        assertIs<WeatherOutlook.Rain>(getWeather(home))
        assertEquals(source.answer, repository.stored)
        getWeather(home)
        assertEquals(1, source.asked.size)

        clock.advanceBy(WeatherConfig.FRESH_MS)
        getWeather(home)
        assertEquals(2, source.asked.size)

        getWeather(home.copy(lonCentiDeg = 11_100))
        assertEquals(3, source.asked.size)
    }

    @Test
    fun `after a failure it waits longer and longer, and starts over after a reply`() = runTest {
        val getWeather = getWeather()
        repeat(60) {
            getWeather(home)
            clock.advanceBy(WeatherConfig.OUTLOOK_REFRESH_MS)
        }
        // Minutes 0, 1, 2 and 4 of an hour without a reply, then every second one.
        assertEquals(31, source.asked.size)

        clock.advanceBy(WeatherConfig.MAX_RETRY_MS)
        source.answer = forecast()
        assertIs<WeatherOutlook.Rain>(getWeather(home))
        source.answer = null
        clock.advanceBy(WeatherConfig.FRESH_MS)
        getWeather(home)
        clock.advanceBy(WeatherConfig.RETRY_MS)
        getWeather(home)
        assertEquals(34, source.asked.size)
    }

    @Test
    fun `as soon as the network returns it asks, however long the wait was`() = runTest {
        val getWeather = getWeather()
        suspend fun failForAnHour() = repeat(60) {
            assertEquals(WeatherOutlook.Unavailable, getWeather(home))
            clock.advanceBy(WeatherConfig.OUTLOOK_REFRESH_MS)
        }
        failForAnHour()
        network.status.value = NetworkStatus.OFFLINE
        getWeather(home)

        network.status.value = NetworkStatus(isConnected = true, isUnmetered = false)
        source.answer = forecast()
        assertIs<WeatherOutlook.Rain>(getWeather(home))
    }

    @Test
    fun `a network that android cannot confirm is tried too`() = runTest {
        network.status.value = NetworkStatus.OFFLINE
        source.answer = forecast()

        assertIs<WeatherOutlook.Rain>(getWeather()(home))
    }

    @Test
    fun `without network the last forecast counts nearby while it covers this hour`() = runTest {
        repository.stored = forecast()
        clock.advanceBy(WeatherConfig.FRESH_MS)

        assertIs<WeatherOutlook.Rain>(getWeather()(home.copy(latCentiDeg = -775)))
        assertEquals(WeatherOutlook.Unavailable, getWeather()(home.copy(latCentiDeg = -700)))
        clock.advanceBy(2 * WeatherConfig.FRESH_MS)
        assertEquals(WeatherOutlook.Unavailable, getWeather()(home))
    }
}
