package com.ridecomp.data.repository

import com.ridecomp.core.engine.elevation.TerrainClimb
import com.ridecomp.core.repository.ActivityAnalysisRepository
import com.ridecomp.core.repository.PendingAnalysis
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.data.db.dao.ActivityDao
import com.ridecomp.data.mapper.toDomain
import java.io.File
import kotlinx.coroutines.withContext

/** Room implementation of [ActivityAnalysisRepository] (`activities.analysis_version`, D-67). */
class ActivityAnalysisRepositoryImpl(
    private val activityDao: ActivityDao,
    private val dispatchers: DispatcherProvider,
) : ActivityAnalysisRepository {
    override suspend fun getPendingAnalysis(version: Int, limit: Int): List<PendingAnalysis> =
        activityDao.getPendingAnalysis(version, limit).mapNotNull { entity ->
            entity.toDomain()?.let { PendingAnalysis(it, entity.analysisVersion) }
        }

    override suspend fun markAnalyzed(activityId: Long, version: Int, expectedVersion: Int) {
        activityDao.setAnalysisVersion(activityId, version, expectedVersion)
    }

    override suspend fun resetAnalysis(toVersion: Int) {
        activityDao.lowerAnalysisVersion(toVersion)
    }

    override suspend fun saveTerrainClimb(activityId: Long, climb: TerrainClimb) {
        activityDao.setTerrainClimb(activityId, climb.ascentM, climb.descentM)
    }

    override suspend fun reopen(activityId: Long): Boolean {
        val fitPath = activityDao.getById(activityId)?.fitPath
        // First: cut off in between, they are only looked up once more.
        activityDao.forgetSpots(activityId)
        val isReopened = activityDao.reopen(activityId) > 0
        if (isReopened && fitPath != null) withContext(dispatchers.io) { File(fitPath).delete() }
        return isReopened
    }
}
