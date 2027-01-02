package com.ridecomp.core.engine.cities

import com.ridecomp.core.config.CityConfig
import com.ridecomp.core.engine.geo.GeoMath
import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.segments.Segment
import com.ridecomp.core.engine.segments.SegmentMatcher
import com.ridecomp.core.engine.segments.SegmentPoint
import com.ridecomp.core.engine.segments.SegmentSource
import com.ridecomp.core.engine.track.RideTrack

/**
 * What is known of a saved ride: the box of its positions (null without GPS), the ids of the [spots] it reached, and
 * the [SpotMatcher.markOf] the spots it was compared with.
 */
public data class RideSpots(val rideId: Long, val bounds: MapBounds?, val spots: Set<String>, val mark: Int)

/** Finds the spots of a ride (T39.10). Near ones are picked by the box of the ride, so that few tracks are read. */
public object SpotMatcher {
    /** The [spots] that a ride within [bounds] may have reached. */
    public fun near(spots: List<CitySpot>, bounds: MapBounds?): List<CitySpot> =
        if (bounds == null) emptyList() else spots.filter { it.bounds.touches(bounds) }

    /** Stays the same as long as these are the same spots at the same positions, also in a later version of the app. */
    public fun markOf(spots: List<CitySpot>): Int = spots.map { it.mark }.hashCode()

    /** Whether [ride] was compared with everything near it among [spots]. */
    public fun isLookedAt(ride: RideSpots, spots: List<CitySpot>): Boolean =
        ride.mark == markOf(near(spots, ride.bounds))

    /** The ids of the [spots] that [track] reached. */
    public fun reached(spots: List<CitySpot>, track: RideTrack): Set<String> = spots.filter { spot ->
        when (val goal = spot.goal) {
            is SpotGoal.Climb -> SegmentMatcher.match(
                goal.asSegment(spot.bounds),
                track,
                CityConfig.CLIMB_RADIUS_M,
            ).isNotEmpty()
            is SpotGoal.Place -> (0 until track.size).any { i ->
                track.hasPosition(i) &&
                    GeoMath.distanceM(track.latDeg(i), track.lonDeg(i), goal.at.latDeg, goal.at.lonDeg) <= goal.radiusM
            }
        }
    }.map { it.id }.toSet()

    private fun SpotGoal.Climb.asSegment(bounds: MapBounds): Segment {
        var atM = 0.0
        val points = line.mapIndexed { i, point ->
            if (i > 0) atM += GeoMath.distanceM(line[i - 1].latDeg, line[i - 1].lonDeg, point.latDeg, point.lonDeg)
            SegmentPoint(point.latDeg, point.lonDeg, atM)
        }
        val source = SegmentSource.CLIMB
        return Segment(id = 0, name = "", atM, gainM, gradePercent, points, bounds, source, createdAtMs = 0)
    }
}
