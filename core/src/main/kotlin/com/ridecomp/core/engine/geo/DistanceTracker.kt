package com.ridecomp.core.engine.geo

import com.ridecomp.core.config.AdaptiveGpsConfig
import com.ridecomp.core.config.GpsConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.model.LocationFix
import kotlin.math.max

/**
 * Accumulates GPS distance (05-DATA-MODEL §3.1, 03-ARCHITECTURE §5) while ignoring jitter when standing
 * still:
 * - when the receiver reports a speed (Doppler, reliable near zero), a segment counts only if that speed
 *   is at least [stationarySpeedMps]; a few slower seconds on a climb are made up for by the next one (T10.28);
 * - otherwise a segment counts only once the position moved more than max(accuracy, [jitterFloorM]) from
 *   the last counted point (the anchor stays put until then, so slow riding is still counted).
 *
 * While not [isCounting][add] (paused) the anchor follows the rider, so movement during a pause is never
 * added after resume. After a stretch without GPS the segment follows [alongRoute] when a route is
 * followed (D-150), so a winding trail is not measured as its straight shortcut.
 */
public class DistanceTracker(
    private val stationarySpeedMps: Double = GpsConfig.STATIONARY_SPEED_MPS,
    private val jitterFloorM: Double = GpsConfig.JITTER_FLOOR_M,
    private val alongRoute: AlongRoute? = null,
) {
    private var anchor: LocationFix? = null

    /** The way up to here is counted, or was not to be counted. */
    private var settled: LocationFix? = null

    /** The anchor waits at a slow second, see [isBrieflySlow]. */
    private var isHeld = false

    /** The position went on for half a minute, see [ZeroSpeedCheck.isGoingOn]: no wandering around a standing rider. */
    internal var isGoingOn: Boolean = false

    /** The way since the anchor by the reported speeds, and the fix it goes up to. */
    private var reportedM = 0.0
    private var lastFixMs = 0L

    /** Normal time between fixes; only a clearly longer one is a stretch without GPS (T28.0). */
    internal var fixIntervalMs: Long = GpsConfig.INTERVAL_MS

    /** Total counted distance in meters. */
    public var totalM: Double = 0.0
        private set

    /** Restores the total after a crash/kill recovery. */
    public fun restore(totalM: Double) {
        this.totalM = totalM
        anchor = null
        settled = null
    }

    /**
     * Movement measured while auto-paused, kept aside until the resume is confirmed: committed on
     * resume, discarded when the rider stops again (so the first meters after a stop are not lost).
     */
    public var tentativeM: Double = 0.0
        private set

    /** Adds the movement up to [fix] (already accepted by [GpsFilter]). Returns the meters added. */
    public fun add(fix: LocationFix, isCounting: Boolean): Double = measure(fix, isCounting).also { totalM += it }

    /** Like [add] but the movement goes to [tentativeM] (auto-paused, resume not yet confirmed). */
    public fun addTentative(fix: LocationFix): Double = measure(fix, isCounting = true).also { tentativeM += it }

    /** Ridden after all, though it was too slow to be counted (T10.28). */
    public fun addRidden(meters: Double) {
        totalM += meters
    }

    /** Resume confirmed: the tentative movement becomes real distance. */
    public fun commitTentative() {
        totalM += tentativeM
        tentativeM = 0.0
    }

    /** Rider stopped again: the tentative movement is dropped. */
    public fun discardTentative() {
        tentativeM = 0.0
    }

    /** The rider moved since [start] though the GPS said otherwise: the next fix adds what was not counted yet. */
    public fun moveAnchorBack(start: LocationFix) {
        anchor = settled?.takeIf { it.timeMs > start.timeMs } ?: start
    }

    private fun measure(fix: LocationFix, isCounting: Boolean): Double {
        val previous = anchor
        if (previous == null || !isCounting) {
            anchor = fix
            settled = fix
            isHeld = false
            restartReported(fix)
            return 0.0
        }
        val segmentM = segment(previous, fix)
        reportedM += (fix.speedMps ?: 0.0) * (fix.timeMs - lastFixMs) / Units.MS_PER_SECOND
        lastFixMs = fix.timeMs
        val isDrift = isHeld && !isGoingOn && reportedM < segmentM * GpsConfig.HELD_WAY_MIN_SHARE
        isHeld = isBrieflySlow(previous, fix, segmentM)
        val isRidden = !isHeld && !isDrift && isMovement(segmentM, fix, isStillStanding(previous, fix))
        if (isRidden || (fix.speedMps != null && !isHeld)) {
            anchor = fix
            restartReported(fix)
        }
        if (isRidden) settled = fix
        return if (isRidden) segmentM else 0.0
    }

    private fun restartReported(fix: LocationFix) {
        reportedM = 0.0
        lastFixMs = fix.timeMs
    }

    private fun isMovement(segmentM: Double, fix: LocationFix, isStanding: Boolean): Boolean {
        // With a slow GPS a stop ends a stretch that was still ridden (T28.0): then the length decides too.
        val isLengthDeciding = fix.speedMps == null || fixIntervalMs > GpsConfig.INTERVAL_MS
        val factor = if (isStanding) AdaptiveGpsConfig.STANDING_ACCURACY_FACTOR else 1.0
        return !isStationary(fix) || (isLengthDeciding && segmentM > factor * max(fix.accuracyM ?: 0.0, jitterFloorM))
    }

    /**
     * The next seconds tell whether this one was ridden; once they do, the way since [previous] counts as one, so the
     * error of each position does not add up. At 1 fix per second; a slow GPS has its own rule in [isMovement].
     */
    private fun isBrieflySlow(previous: LocationFix, fix: LocationFix, segmentM: Double): Boolean {
        val isTooShort = isHeld && segmentM <= jitterFloorM
        return fix.speedMps != null &&
            fixIntervalMs <= GpsConfig.INTERVAL_MS &&
            fix.timeMs - previous.timeMs <= GpsConfig.SLOW_HOLD_MS &&
            (isStationary(fix) || isTooShort)
    }

    /** Standing still at two fixes of a slow GPS in a row: only a clear move in between was ridden. */
    private fun isStillStanding(previous: LocationFix, fix: LocationFix): Boolean =
        fixIntervalMs > GpsConfig.INTERVAL_MS &&
            fix.speedMps != null &&
            isStationary(previous) &&
            isStationary(fix)

    /** No speed reported counts as stationary: only the length of the move tells then. */
    private fun isStationary(fix: LocationFix): Boolean = (fix.speedMps ?: 0.0) < stationarySpeedMps

    /** Straight line, or along the route after a gap when that is plausible (never shorter, ≤ 3×, ≤ 120 km/h). */
    private fun segment(from: LocationFix, to: LocationFix): Double {
        val straightM = GeoMath.distanceM(from.latDeg, from.lonDeg, to.latDeg, to.lonDeg)
        val gapMs = to.timeMs - from.timeMs
        val routeM = alongRoute?.takeIf { gapMs >= GpsConfig.ROUTE_GAP_MIN_MS + fixIntervalMs - GpsConfig.INTERVAL_MS }
            ?.distanceM(from.latDeg, from.lonDeg, to.latDeg, to.lonDeg)
            ?.takeIf { route ->
                route >= straightM &&
                    route <= straightM * GpsConfig.ROUTE_GAP_MAX_FACTOR &&
                    route / gapMs * Units.MS_PER_SECOND <= GpsConfig.MAX_PLAUSIBLE_SPEED_MPS
            }
        return routeM ?: straightM
    }
}
