package com.ridecomp.data.repository

import com.ridecomp.core.model.Activity
import com.ridecomp.core.repository.ActivityYearRepository
import com.ridecomp.data.db.dao.ActivityDao
import com.ridecomp.data.mapper.toDomain

/** Room implementation of [ActivityYearRepository] (T22.3), kept apart from `ActivityRepository` (TooManyFunctions). */
class ActivityYearRepositoryImpl(private val activityDao: ActivityDao) : ActivityYearRepository {
    override suspend fun finishedBetween(startMs: Long, endMs: Long): List<Activity> =
        activityDao.getFinishedBetween(startMs, endMs).mapNotNull { it.toDomain() }
}
