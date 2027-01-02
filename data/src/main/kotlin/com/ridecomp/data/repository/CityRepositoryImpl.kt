package com.ridecomp.data.repository

import com.ridecomp.core.engine.cities.RideSpots
import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.repository.CityRepository
import com.ridecomp.data.db.dao.RideSpotsDao
import com.ridecomp.data.db.dao.SettingsDao
import com.ridecomp.data.db.entity.RideSpotsEntity
import com.ridecomp.data.db.entity.SettingEntity
import com.ridecomp.data.mapper.SettingsKeys

/** Room implementation of [CityRepository] (T39.10). */
class CityRepositoryImpl(private val dao: RideSpotsDao, private val settings: SettingsDao) : CityRepository {
    override suspend fun rides(): Map<Long, RideSpots?> = dao.getRides().associate { it.rideId to it.known?.toDomain() }

    override suspend fun boundsOf(rideId: Long): MapBounds? =
        dao.getBounds(rideId).run { boundsOf(minLat, minLon, maxLat, maxLon) }

    override suspend fun save(spots: RideSpots) {
        val bounds = spots.bounds
        dao.save(
            RideSpotsEntity(
                activityId = spots.rideId,
                minLat = bounds?.minLat,
                minLon = bounds?.minLon,
                maxLat = bounds?.maxLat,
                maxLon = bounds?.maxLon,
                spots = spots.spots.joinToString(SEPARATOR),
                mark = spots.mark,
            ),
        )
    }

    override suspend fun nextCheckMs(): Long? = settings.get(SettingsKeys.CITIES_NEXT_CHECK_MS)?.toLongOrNull()

    override suspend fun setNextCheckMs(atMs: Long) {
        settings.upsert(SettingEntity(SettingsKeys.CITIES_NEXT_CHECK_MS, atMs.toString()))
    }

    private fun RideSpotsEntity.toDomain() = RideSpots(
        rideId = activityId,
        bounds = boundsOf(minLat, minLon, maxLat, maxLon),
        spots = spots.split(SEPARATOR).filter(String::isNotEmpty).toSet(),
        mark = mark,
    )

    /** All four are there, or none. */
    private fun boundsOf(minLat: Double?, minLon: Double?, maxLat: Double?, maxLon: Double?): MapBounds? =
        if (minLat == null || minLon == null) null else MapBounds(minLon, minLat, maxLon ?: minLon, maxLat ?: minLat)

    private companion object {
        /** Not part of the id of a spot. */
        const val SEPARATOR = ","
    }
}
