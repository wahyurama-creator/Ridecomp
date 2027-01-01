package com.ridecomp.core.repository

import com.ridecomp.core.engine.cities.RideSpots
import com.ridecomp.core.engine.map.MapBounds

/** The spots of cities that the saved rides reached (T39.10). Implemented in :data. */
public interface CityRepository {
    /** Every analyzed ride, newest first, with what is known of it; null for one not looked at yet. */
    public suspend fun rides(): Map<Long, RideSpots?>

    /** The box of the positions of a ride, null without any. */
    public suspend fun boundsOf(rideId: Long): MapBounds?

    public suspend fun save(spots: RideSpots)

    /** When the site may be asked again for cities; null before the first time. */
    public suspend fun nextCheckMs(): Long?

    public suspend fun setNextCheckMs(atMs: Long)
}
