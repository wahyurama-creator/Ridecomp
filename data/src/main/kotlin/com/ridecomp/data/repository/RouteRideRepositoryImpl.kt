package com.ridecomp.data.repository

import com.ridecomp.core.repository.RouteRide
import com.ridecomp.core.repository.RouteRideRepository
import com.ridecomp.data.db.dao.ActivityDao
import com.ridecomp.data.mapper.toDomain

/** Room implementation of [RouteRideRepository] (T29.1a), kept apart from `ActivityRepository` (TooManyFunctions). */
class RouteRideRepositoryImpl(private val activityDao: ActivityDao) : RouteRideRepository {
    override suspend fun finishedOnRoute(routeId: Long, minDistanceM: Double): List<RouteRide> =
        activityDao.getFinishedOnRoute(routeId, minDistanceM).mapNotNull { row ->
            row.toDomain()?.let { ride ->
                RouteRide(ride, isMeasured = row.routeMovingMs != null, row.routeMovingMs?.takeIf { it >= 0 })
            }
        }

    override suspend fun saveRouteTime(activityId: Long, routeMovingMs: Long?) {
        activityDao.setRouteMovingMs(activityId, routeMovingMs ?: NOT_COVERED)
    }

    private companion object {
        const val NOT_COVERED = -1L
    }
}
