package com.ridecomp.platform.weather

import com.ridecomp.core.config.WeatherConfig
import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.source.Clock
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.source.WeatherSource
import com.ridecomp.platform.system.TrafficTags
import com.ridecomp.platform.system.withTrafficTag
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.withContext

/**
 * Reads the forecast from Open-Meteo over HTTPS (T26.1, D-244): no account, no key. Only the rounded area is
 * sent, and it is not logged (DATA-06). The reply is untrusted input: size-limited, and read by [OpenMeteoJson].
 */
class OpenMeteoSource(
    private val dispatchers: DispatcherProvider,
    private val clock: Clock,
    private val logger: Logger,
) : WeatherSource {
    override suspend fun fetch(area: WeatherArea): WeatherForecast? = withContext(dispatchers.io) {
        withTrafficTag(TrafficTags.WEATHER) { request(area) }
    }

    private fun request(area: WeatherArea): WeatherForecast? {
        val connection = URL(OpenMeteoJson.url(area)).openConnection() as HttpsURLConnection
        return try {
            connection.apply {
                connectTimeout = WeatherConfig.CONNECT_TIMEOUT_MS
                readTimeout = WeatherConfig.READ_TIMEOUT_MS
                instanceFollowRedirects = false
            }
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                connection.inputStream.readLimited()?.let { OpenMeteoJson.forecast(it, area, clock.nowMs()) }
            } else {
                logger.info(TAG) { "Forecast replied ${connection.responseCode}" }
                null
            }
        } catch (error: IOException) {
            // The type only: a message may hold the address, and with it the area.
            logger.info(TAG) { "Forecast failed: ${error.javaClass.simpleName}" }
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun InputStream.readLimited(): String? = use { input ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            if (out.size() > WeatherConfig.MAX_RESPONSE_BYTES) return null
        }
        out.toString(StandardCharsets.UTF_8.name())
    }

    private companion object {
        const val TAG = "Weather"
        const val BUFFER_BYTES = 8 * 1024
    }
}
