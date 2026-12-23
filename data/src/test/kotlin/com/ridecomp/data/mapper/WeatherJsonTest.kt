package com.ridecomp.data.mapper

import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.engine.weather.WeatherHour
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WeatherJsonTest {
    @Test
    fun `a forecast round trips`() {
        val forecast =
            WeatherForecast(WeatherArea(-780, 11_037), 5, listOf(WeatherHour(0, 3_600_000, 70, 1.2, 3.0, 8.1)))

        assertEquals(forecast, WeatherJson.decode(WeatherJson.encode(forecast)))
    }

    @Test
    fun `an empty or damaged value is no forecast`() {
        assertNull(WeatherJson.decode(""))
        assertNull(WeatherJson.decode("""{"lat_centi":1}"""))
    }
}
