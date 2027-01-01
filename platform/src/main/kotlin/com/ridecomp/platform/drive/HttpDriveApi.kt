package com.ridecomp.platform.drive

import com.ridecomp.core.config.DriveConfig
import com.ridecomp.core.model.DriveAccount
import com.ridecomp.core.model.DriveBackupFile
import com.ridecomp.core.model.DriveError
import com.ridecomp.core.model.DriveUpload
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.DriveApi
import com.ridecomp.core.source.Logger
import com.ridecomp.core.util.Outcome
import com.ridecomp.core.util.asFailure
import com.ridecomp.core.util.asSuccess
import com.ridecomp.core.util.flatMap
import com.ridecomp.core.util.map
import com.ridecomp.platform.system.TrafficTags
import com.ridecomp.platform.system.readTextLimited
import com.ridecomp.platform.system.withTrafficTag
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import javax.net.ssl.HttpsURLConnection
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Google Drive v3 with the platform's `HttpsURLConnection`, as for Strava (no HTTP library, D-79). System
 * trust only, timeouts, no redirects, replies size-limited and validated (SEC-NET-01..04). Tokens, addresses,
 * names and replies are never logged, only the status code.
 */
class HttpDriveApi(private val dispatchers: DispatcherProvider, private val logger: Logger) : DriveApi {
    override suspend fun account(token: String): Outcome<DriveAccount, DriveError> =
        get(token, "about", "fields" to "user(emailAddress),storageQuota(limit,usage)").read(DriveJson::account)

    override suspend fun newId(token: String): Outcome<String, DriveError> =
        get(token, "files/generateIds", "count" to "1", "space" to "drive", "type" to "files").read(DriveJson::newId)

    /** Looked up by its mark, so a renamed or moved folder is found too. Two phones at once: the oldest wins. */
    override suspend fun folder(token: String): Outcome<String, DriveError> = get(
        token,
        FILES,
        "q" to DriveJson.FOLDER_QUERY,
        "orderBy" to "createdTime",
        "pageSize" to "1",
        "fields" to "files(id)",
    ).read(DriveJson::folder).flatMap { found ->
        found.getOrNull()?.asSuccess()
            ?: send(Request(POST, "${DriveConfig.API_URL}/$FILES?fields=id", token, DriveJson.newFolder()))
                .read(DriveJson::createdId)
    }

    @Suppress("ReturnCount") // Last page, no answer, or the page limit.
    override suspend fun list(token: String): Outcome<List<DriveBackupFile>, DriveError> {
        val files = mutableListOf<DriveBackupFile>()
        var next: String? = ""
        repeat(DriveConfig.MAX_LIST_PAGES) {
            val pageToken = next ?: return files.asSuccess()
            val reply = get(
                token,
                FILES,
                "q" to DriveJson.BACKUPS_QUERY,
                "orderBy" to "createdTime desc",
                "pageSize" to DriveConfig.LIST_PAGE_SIZE.toString(),
                "fields" to "nextPageToken,files(${DriveJson.FILE_FIELDS})",
                "pageToken" to pageToken,
            ).read(DriveJson::page)
            when (reply) {
                is Outcome.Failure -> return reply
                is Outcome.Success -> {
                    files += reply.value.files
                    next = reply.value.nextPage
                }
            }
        }
        return files.asSuccess()
    }

    /** Null: no such file. A file that is there but no backup of ours (in the bin) is [DriveError.NOT_FOUND]. */
    override suspend fun find(token: String, id: String): Outcome<DriveBackupFile?, DriveError> {
        val reply = get(token, "$FILES/$id", "fields" to DriveJson.FILE_FIELDS)
        return when {
            reply == Outcome.Failure(DriveError.NOT_FOUND) -> null.asSuccess()
            else -> reply.flatMap { DriveJson.file(it.text)?.asSuccess() ?: DriveError.NOT_FOUND.asFailure() }
        }
    }

    override suspend fun startUpload(token: String, upload: DriveUpload): Outcome<String, DriveError> = send(
        Request(
            POST,
            "${DriveConfig.UPLOAD_URL}?uploadType=resumable",
            token,
            DriveJson.newFile(upload),
            mapOf("X-Upload-Content-Type" to BINARY, "X-Upload-Content-Length" to upload.sizeBytes.toString()),
        ),
    ).flatMap { reply ->
        // The address carries the right to write this file, so it must be Google's own.
        reply.location?.takeIf { it.startsWith("https://${DriveConfig.HOST}/") }?.asSuccess()
            ?: DriveError.BAD_RESPONSE.asFailure()
    }

    /**
     * In parts, so a ride that starts stops it within one part. Asks first how much arrived: a cut connection
     * can leave part of a part behind (T30.0).
     */
    @Suppress("ReturnCount") // One early-out per answer that ends the loop.
    override suspend fun send(session: String, file: File): Outcome<Unit, DriveError> {
        val size = file.length()
        var reply = send(Request(PUT, session, headers = mapOf(CONTENT_RANGE to "bytes */$size"), isUpload = true))
        while (true) {
            coroutineContext.ensureActive()
            val state = when (val current = reply) {
                is Outcome.Failure -> return current
                is Outcome.Success -> current.value
            }
            if (state.status != HTTP_RESUME) return Unit.asSuccess()
            val from = state.received
            if (from >= size) return DriveError.BAD_RESPONSE.asFailure()
            val length = minOf(DriveConfig.CHUNK_BYTES.toLong(), size - from).toInt()
            val range = "bytes $from-${from + length - 1}/$size"
            reply = send(
                Request(
                    PUT,
                    session,
                    headers = mapOf(CONTENT_RANGE to range),
                    isUpload = true,
                    part = Part(file, from, length),
                ),
            )
            val after = (reply as? Outcome.Success)?.value
            // Nothing arrived although Drive answered: stop instead of asking forever.
            if (after?.status == HTTP_RESUME && after.received <= from) return DriveError.SERVER.asFailure()
        }
    }

    override suspend fun download(token: String, file: DriveBackupFile, target: File): Outcome<Unit, DriveError> =
        onConnection(Request(GET, "${DriveConfig.API_URL}/$FILES/${file.id}?alt=media", token)) { connection ->
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) return@onConnection refused(status, connection)
            var total = 0L
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (total <= file.sizeBytes) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        total += read
                    }
                }
            }
            if (total == file.sizeBytes) Unit.asSuccess() else DriveError.BAD_RESPONSE.asFailure()
        }

    override suspend fun delete(token: String, id: String): Outcome<Unit, DriveError> =
        send(Request(DELETE, "${DriveConfig.API_URL}/$FILES/$id", token)).map { }

    private suspend fun get(
        token: String,
        path: String,
        vararg query: Pair<String, String>,
    ): Outcome<Reply, DriveError> {
        val text = query.filter { it.second.isNotEmpty() }
            .joinToString("&") { (key, value) -> "$key=${URLEncoder.encode(value, StandardCharsets.UTF_8.name())}" }
        return send(Request(GET, "${DriveConfig.API_URL}/$path?$text", token))
    }

    private fun <T : Any> Outcome<Reply, DriveError>.read(parse: (String) -> T?): Outcome<T, DriveError> =
        flatMap { parse(it.text)?.asSuccess() ?: DriveError.BAD_RESPONSE.asFailure() }

    private suspend fun send(request: Request): Outcome<Reply, DriveError> = onConnection(request) { connection ->
        val status = connection.responseCode
        if (status in HTTP_OK_RANGE || (request.isUpload && status == HTTP_RESUME)) {
            // 308 has no body worth reading.
            val text = if (status ==
                HTTP_RESUME
            ) {
                ""
            } else {
                connection.inputStream.readTextLimited(DriveConfig.MAX_RESPONSE_BYTES)
            }
            text?.let {
                Reply(status, it, connection.getHeaderField("Location"), connection.getHeaderField("Range")).asSuccess()
            } ?: DriveError.BAD_RESPONSE.asFailure()
        } else {
            refused(status, connection)
        }
    }

    private fun refused(status: Int, connection: HttpsURLConnection): Outcome.Failure<DriveError> {
        logger.info(TAG) { "Drive replied $status" }
        val text = connection.errorStream?.readTextLimited(DriveConfig.MAX_RESPONSE_BYTES).orEmpty()
        return Outcome.Failure(DriveJson.error(status, text))
    }

    private suspend fun <T> onConnection(
        request: Request,
        block: CoroutineScope.(HttpsURLConnection) -> Outcome<T, DriveError>,
    ): Outcome<T, DriveError> = withContext(dispatchers.io) {
        withTrafficTag(TrafficTags.DRIVE) {
            var connection: HttpsURLConnection? = null
            try {
                val opened = URL(request.url).openConnection() as HttpsURLConnection
                connection = opened
                opened.prepare(request)
                block(opened)
            } catch (error: IOException) {
                logger.info(TAG) { "Drive request failed: ${error.javaClass.simpleName}" }
                DriveError.OFFLINE.asFailure()
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun HttpsURLConnection.prepare(request: Request) {
        requestMethod = request.method
        connectTimeout = DriveConfig.CONNECT_TIMEOUT_MS
        readTimeout = DriveConfig.READ_TIMEOUT_MS
        instanceFollowRedirects = false
        useCaches = false
        request.token?.let { setRequestProperty("Authorization", "Bearer $it") }
        request.headers.forEach { (name, value) -> setRequestProperty(name, value) }
        val json = request.json?.toByteArray(StandardCharsets.UTF_8)
        when {
            json != null -> {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setFixedLengthStreamingMode(json.size)
                outputStream.use { it.write(json) }
            }
            request.isUpload -> {
                doOutput = true
                setFixedLengthStreamingMode(request.part?.length ?: 0)
                outputStream.use { output -> request.part?.let { output.write(it.read()) } }
            }
        }
    }

    private class Part(private val file: File, private val from: Long, val length: Int) {
        fun read(): ByteArray = ByteArray(length).also { bytes ->
            RandomAccessFile(file, "r").use {
                it.seek(from)
                it.readFully(bytes)
            }
        }
    }

    @Suppress("LongParameterList") // Named arguments of one HTTP request; all but two have a default.
    private class Request(
        val method: String,
        val url: String,
        val token: String? = null,
        val json: String? = null,
        val headers: Map<String, String> = emptyMap(),
        val isUpload: Boolean = false,
        val part: Part? = null,
    )

    private class Reply(val status: Int, val text: String, val location: String?, range: String?) {
        /** `Range: bytes=0-1310719`: what Drive has; without it nothing arrived. */
        val received: Long = range?.substringAfterLast('-')?.toLongOrNull()?.plus(1) ?: 0
    }

    private companion object {
        const val TAG = "DriveBackup"
        const val GET = "GET"
        const val POST = "POST"
        const val PUT = "PUT"
        const val DELETE = "DELETE"
        const val FILES = "files"
        const val CONTENT_RANGE = "Content-Range"
        const val BINARY = "application/octet-stream"
        const val HTTP_RESUME = 308
        const val BUFFER_BYTES = 16 * 1024
        val HTTP_OK_RANGE = 200..299
    }
}
