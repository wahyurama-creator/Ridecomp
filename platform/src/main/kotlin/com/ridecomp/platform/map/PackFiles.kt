package com.ridecomp.platform.map

import android.content.Context
import android.os.storage.StorageManager
import java.io.File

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
