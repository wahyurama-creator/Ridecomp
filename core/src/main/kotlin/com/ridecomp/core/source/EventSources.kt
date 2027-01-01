package com.ridecomp.core.source

import com.ridecomp.core.engine.cities.CityList
import com.ridecomp.core.engine.events.EventList

/** Small public files of the project's own site. Nothing about the rider is sent. Implemented in :platform. */
public interface SiteSource {
    /** The file at [path], e.g. "events/events.signed"; null when it cannot be read or is larger than [maxBytes]. */
    public suspend fun read(path: String, maxBytes: Int): ByteArray?
}

/**
 * Reads the signed list of events; null when the project did not sign it, or when it has a format this app does not
 * know.
 */
public fun interface EventListReader {
    public fun read(file: ByteArray): EventList?
}

/** As [EventListReader], for the list of cities (T39.10). */
public fun interface CityListReader {
    public fun read(file: ByteArray): CityList?
}

/** A folder of the app's own for files of the site, outside every backup. Implemented in :platform. */
public interface SiteFiles {
    public suspend fun names(): Set<String>

    public suspend fun read(name: String): ByteArray?

    /** Replaces the whole file or nothing; false when it could not be written. */
    public suspend fun write(name: String, bytes: ByteArray): Boolean

    public suspend fun delete(name: String)
}
