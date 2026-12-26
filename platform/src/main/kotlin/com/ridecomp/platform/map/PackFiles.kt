package com.ridecomp.platform.map

import android.content.Context
import android.os.storage.StorageManager
import com.ridecomp.core.engine.map.PmTilesHeader
import com.ridecomp.core.engine.map.PmTilesInfo
import com.ridecomp.core.util.getOrNull
import java.io.File
import java.io.InputStream

/** Where [AndroidMapPackDownloader] puts packs of one kind. Call on IO. */
internal interface PackFiles {
    /** The partial file of a download, next to the finished ones; kept across app starts so it can resume. */
    fun downloadFile(name: String): File

    /** Checks the header of a complete, checksum-verified [file] and moves it into place; false when refused. */
    suspend fun adopt(file: File, name: String): Boolean

    /** Free space including cache the system can clear for us. */
    fun allocatableBytes(): Long
}

/** A pack download in progress (T11.12). */
internal const val DOWNLOAD_SUFFIX = ".download"

/** Free space for [directory] including cache the system can clear for us (lint UsableSpace). Call on IO. */
internal fun Context.allocatableBytes(directory: File): Long {
    val storage = getSystemService(StorageManager::class.java)
    return storage.getAllocatableBytes(storage.getUuidForPath(directory))
}

/** What the PMTiles header of this file says; null when it is not one this app can draw. Call on IO. */
internal fun File.pmTilesInfo(): PmTilesInfo? =
    PmTilesHeader.parse(inputStream().use { it.readNBytesCompat(PmTilesHeader.SIZE_BYTES) }).getOrNull()

/** Reads up to [count] bytes (InputStream.readNBytes needs API 33). */
internal fun InputStream.readNBytesCompat(count: Int): ByteArray {
    val bytes = ByteArray(count)
    var total = 0
    while (total < count) {
        val read = read(bytes, total, count - total)
        if (read < 0) break
        total += read
    }
    return bytes.copyOf(total)
}
