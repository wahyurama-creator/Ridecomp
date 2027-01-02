package com.ridecomp.platform.system

import java.io.ByteArrayOutputStream
import java.io.InputStream

private const val BUFFER_BYTES = 8 * 1024

/** All of a reply, and closes it; null when it is larger than [maxBytes] (SEC-IN). */
internal fun InputStream.readLimited(maxBytes: Int): ByteArray? = use { input ->
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(BUFFER_BYTES)
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        out.write(buffer, 0, read)
        if (out.size() > maxBytes) return null
    }
    out.toByteArray()
}

/** As [readLimited], for a reply that is text. */
internal fun InputStream.readTextLimited(maxBytes: Int): String? = readLimited(maxBytes)?.decodeToString()
