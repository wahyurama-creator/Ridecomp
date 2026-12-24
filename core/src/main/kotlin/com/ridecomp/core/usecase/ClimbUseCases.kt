package com.ridecomp.core.usecase

import com.ridecomp.core.engine.elevation.TerrainClimb
import com.ridecomp.core.engine.map.MapRegion
import com.ridecomp.core.engine.map.MapRegionStatus
import com.ridecomp.core.engine.track.RideTrack
import com.ridecomp.core.model.Activity
import com.ridecomp.core.repository.ActivityAnalysisRepository
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.source.PressureSource
import com.ridecomp.core.source.TerrainSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Replaces a ride's climb and descent from GPS with those of the terrain under it (T27.3c, D-252), keeping the
 * GPS numbers. Null and unchanged on a phone with a barometer or when any position has no known height.
 */
public class CorrectRideClimbUseCase(
    private val terrain: TerrainSource,
    private val analysis: ActivityAnalysisRepository,
    private val pressure: PressureSource,
) {
    public suspend operator fun invoke(activity: Activity, track: RideTrack): Activity? {
        // A full track is cut off: its climb would be that of a part of the ride.
        val climb = if (pressure.hasBarometer || track.isFull) null else terrain.read { TerrainClimb.of(track, it) }
        return climb?.let {
            analysis.saveTerrainClimb(activity.id, it)
            activity.withTerrainClimb(it)
        }
    }
}

/** The ride with the terrain's climb as its official one; the first GPS numbers stay. */
public fun Activity.withTerrainClimb(climb: TerrainClimb): Activity = copy(
    totals = totals.copy(ascentM = climb.ascentM, descentM = climb.descentM),
    gpsClimb = gpsClimb ?: TerrainClimb(totals.ascentM, totals.descentM),
)

/** "Hitung ulang tanjakan" on a saved ride: corrects it and its climb record. False when that was not possible. */
public class RecalculateRideClimbUseCase(
    private val activities: ActivityRepository,
    private val readTrack: ReadRideTrackUseCase,
    private val correct: CorrectRideClimbUseCase,
    private val records: BestEffortsStep,
) {
    public suspend operator fun invoke(activityId: Long): Boolean {
        val activity = activities.get(activityId) ?: return false
        val track = readTrack(activityId)
        val corrected = correct(activity, track)
        corrected?.let { records.analyze(it, track) }
        return corrected != null
    }
}

/** The climb data for a place: [region] to download, [stored] = ids of all provinces on this phone. */
public data class ClimbData(val region: MapRegion, val isStored: Boolean, val stored: Set<String>)

/** Climb data where a ride started; null where there is none to download. */
public class ObserveClimbDataUseCase(private val regions: ObserveElevationRegionsUseCase) {
    public operator fun invoke(latDeg: Double, lonDeg: Double): Flow<ClimbData?> = regions().map { all ->
        val stored = all.regions.filter { it.status != MapRegionStatus.NOT_INSTALLED }.map { it.region }
        MapRegion.at(all.regions.map { it.region }, latDeg, lonDeg)?.let { region ->
            // The boxes of neighbouring provinces overlap: either one will do.
            ClimbData(region, stored.any { it.bounds.contains(latDeg, lonDeg) }, stored.map { it.id }.toSet())
        }
    }.distinctUntilChanged()
}
