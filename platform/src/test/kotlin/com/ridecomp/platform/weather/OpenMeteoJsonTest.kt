package com.ridecomp.platform.weather

import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherHour
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OpenMeteoJsonTest {
    private val area = WeatherArea.of(-7.795612, 110.369478)

    @Test
    fun `only the rounded place is sent, whatever the phone's language`() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("id-ID"))
            assertTrue("latitude=-7.80&longitude=110.37&" in OpenMeteoJson.url(area))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun `rain belongs to the hour before the given time`() {
        val json = """{"hourly":{"time":[1798063200,1798066800],"precipitation_probability":[10,70],
            "precipitation":[0.0,1.2],"wind_speed_10m":[2.5,3.0],"wind_gusts_10m":[5.0,8.1]}}"""

        val forecast = OpenMeteoJson.forecast(json, area, fetchedAtMs = 5)

        assertEquals(5, forecast?.fetchedAtMs)
        assertEquals(WeatherHour(1798063200_000, 1798066800_000, 70, 1.2, 3.0, 8.1), forecast?.hours?.last())
    }

    @Test
    fun `hours with a missing or impossible value are left out`() {
        val json = """{"hourly":{"time":[3600,7200,10800],"precipitation_probability":[null,40,50],
            "precipitation":[0,0,-1],"wind_speed_10m":[1,1,1],"wind_gusts_10m":[1,1,1]}}"""

        assertEquals(listOf(40), OpenMeteoJson.forecast(json, area, 0)?.hours?.map { it.rainChancePct })
    }

    @Test
    fun `an unreadable reply is no forecast`() {
        assertNull(OpenMeteoJson.forecast("not json", area, 0))
        assertNull(OpenMeteoJson.forecast("""{"error":true,"reason":"x"}""", area, 0))
        assertNull(OpenMeteoJson.forecast("""{"hourly":{"time":[3600]}}""", area, 0))
        assertNull(OpenMeteoJson.forecast("""{"hourly":{"time":[]}}""", area, 0))
    }
}
