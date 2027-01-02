package com.ridecomp.platform.system

import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.source.SiteSource
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.withContext

/**
 * Reads public files of the project's own site over HTTPS (T39.5, D-374): no account, no cookie, nothing about the
 * rider is sent, and no redirect is followed.
 */
class HttpSiteSource(private val dispatchers: DispatcherProvider, private val logger: Logger) : SiteSource {
    override suspend fun read(path: String, maxBytes: Int): ByteArray? = withContext(dispatchers.io) {
        require(PATH.matches(path)) { "Not a file of the site" }
        withTrafficTag(TrafficTags.SITE) { request(path, maxBytes) }
    }

    private fun request(path: String, maxBytes: Int): ByteArray? {
        val connection = URL(SITE_URL + path).openConnection() as HttpsURLConnection
        return try {
            connection.apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
            }
            val isFound = connection.responseCode == HttpURLConnection.HTTP_OK
            val content = if (isFound) connection.inputStream.readLimited(maxBytes) else null
            if (content == null) logger.info(TAG) { "$path replied ${connection.responseCode} or is too large" }
            content
        } catch (error: IOException) {
            logger.info(TAG) { "$path not read: ${error.javaClass.simpleName}" }
            null
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TAG = "Site"
        const val SITE_URL = "https://ridecomp.ai.id/"
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 15_000

        /** One folder and a plain name; part of a path may come from a file of the site (SEC-IN-04). */
        val PATH = Regex("[a-z0-9-]+/[a-z0-9-]+\\.(signed|webp)")
    }
}
