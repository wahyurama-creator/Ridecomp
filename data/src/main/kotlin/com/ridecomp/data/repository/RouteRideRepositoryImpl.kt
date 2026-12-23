package com.ridecomp.data.repository

import com.ridecomp.core.model.Activity
import com.ridecomp.core.repository.RouteRideRepository
import com.ridecomp.data.db.dao.ActivityDao
import com.ridecomp.data.mapper.toDomain

/** Room implementation of [RouteRideRepository] (T29.1a), kept apart from `ActivityRepository` (TooManyFunctions). */
class RouteRideRepositoryImpl(private val activityDao: ActivityDao) : RouteRideRepository {
    override suspend fun finishedOnRoute(routeId: Long, minDistanceM: Double): List<Activity> =
        activityDao.getFinishedOnRoute(routeId, minDistanceM).mapNotNull { it.toDomain() }
}
