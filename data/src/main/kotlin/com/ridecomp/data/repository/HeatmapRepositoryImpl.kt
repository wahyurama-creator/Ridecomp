package com.ridecomp.data.repository

import com.ridecomp.core.repository.HeatmapPoint
import com.ridecomp.core.repository.HeatmapRepository
import com.ridecomp.data.db.dao.ActivityDao
import com.ridecomp.data.db.dao.TrackPointDao

/** Room implementation of [HeatmapRepository]; the averages are made in the database (DATA-04). */
class HeatmapRepositoryImpl(private val activityDao: ActivityDao, private val trackPointDao: TrackPointDao) :
    HeatmapRepository {
    override suspend fun rideIds(): List<Long> = activityDao.getFinishedIds()

    override suspend fun line(activityId: Long, bucketMs: Long): List<HeatmapPoint> =
        trackPointDao.getBucketedLine(activityId, bucketMs).map { HeatmapPoint(it.bucket, it.lat, it.lon) }
}
