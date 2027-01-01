package com.ridecomp.core.repository

import kotlinx.coroutines.flow.Flow

/** Settings of the seasonal events (T39.5). Implemented in :data. */
public interface EventRepository {
    /** On until the rider switches the events off. */
    public fun observeIsOn(): Flow<Boolean>

    public suspend fun setOn(isOn: Boolean)

    /** When the site may be asked again; null before the first time. */
    public suspend fun nextCheckMs(): Long?

    public suspend fun setNextCheckMs(atMs: Long)
}
