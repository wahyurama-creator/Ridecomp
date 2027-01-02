package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.AutoPauseConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.geo.GeoMath
import com.ridecomp.core.engine.geo.SteadyMove
import com.ridecomp.core.model.LocationFix
import kotlin.math.max

/**
 * Tells during an automatic pause whether the rider really set off (T10.28). Stateful, for one pause.
 * Confine to one coroutine (CONC-01).
 */
internal class SetOffCheck(private val resumeSpeedMps: Double) {
    private val steadyMove = SteadyMove(AutoPauseConfig.CREEP_DELAY_MS, AutoPauseConfig.CREEP_MIN_MOVE_M)
    private var fastSinceMs: Long? = null
    private var standingAtMs: Long? = null

    /** Since when the GPS is faster than a rider can be, until its speed calms down. */
    private var leapSinceMs: Long? = null

    /** [pausedAtMs]: a pause begins, so the rider stands at that time. */
    fun reset(pausedAtMs: Long? = null) {
        steadyMove.clear()
        fastSinceMs = null
        standingAtMs = pausedAtMs
        leapSinceMs = null
    }

    /** Faster than the resume speed for long enough, and really away from [pausePoint]. */
    fun isRiding(sample: MotionSample, pausePoint: MotionSample?): Boolean {
        // Missing data keeps the timers as they are.
        val speed = sample.speedMps ?: return false
        val momentary = sample.momentarySpeedMps ?: speed
        if (speed <= resumeSpeedMps) leapSinceMs = null
        if (momentary <= resumeSpeedMps) standingAtMs = sample.timeMs
        // The smoothed speed stays up for seconds after a single jump; a slow second restarts the confirmation.
        val since = (fastSinceMs ?: sample.timeMs).takeIf { minOf(speed, momentary) > resumeSpeedMps }
        fastSinceMs = since
        if (since != null && leapSinceMs == null && isLeap(sample, momentary)) leapSinceMs = sample.timeMs
        return since != null && isConfirmed(sample, pausePoint, since)
    }

    private fun isConfirmed(sample: MotionSample, pausePoint: MotionSample?, sinceMs: Long): Boolean {
        val leapMs = leapSinceMs
        return when {
            leapMs != null ->
                sample.timeMs - leapMs >= AutoPauseConfig.LEAP_CONFIRM_MS &&
                    pausePoint?.hasMovedTo(sample, AutoPauseConfig.LEAP_MIN_MOVE_M) != false
            sample.timeMs - sinceMs < AutoPauseConfig.RESUME_CONFIRM_MS -> false
            else ->
                sample.isFromWheelSensor ||
                    pausePoint?.hasMovedTo(sample, AutoPauseConfig.MIN_RESUME_DISPLACEMENT_M) != false
        }
    }

    private fun isLeap(sample: MotionSample, speedMps: Double): Boolean {
        val stoodAtMs = standingAtMs
        if (sample.isFromWheelSensor || stoodAtMs == null) return false
        val seconds = (sample.timeMs - stoodAtMs).toDouble() / Units.MS_PER_SECOND
        return speedMps > AutoPauseConfig.SET_OFF_SPEED_MPS + AutoPauseConfig.SET_OFF_ACCELERATION_MPS2 * seconds
    }

    /** Where a rider began who goes on too slowly for [isRiding], once that is certain. */
    fun creepStart(sample: MotionSample): LocationFix? {
        // A wheel sensor measures a slow start itself, and its distance counts.
        val fix = sample.takeUnless { it.isFromWheelSensor }?.toFix() ?: return null
        // The way back from a leap is none either.
        if (leapSinceMs != null) steadyMove.clear()
        // Asked first: it drops what is older than the half minute.
        val isMoving = steadyMove.isMoving(fix)
        val start = steadyMove.start.takeIf { isMoving }
        val reported = steadyMove.averageSpeedMps()
        steadyMove.add(fix)
        val wayMps = start?.let {
            GeoMath.distanceM(it.latDeg, it.lonDeg, fix.latDeg, fix.lonDeg) * Units.MS_PER_SECOND /
                (fix.timeMs - it.timeMs)
        }
        // A position that wanders off while the receiver reports (almost) no speed is no ride (D-278),
        // unless the barometer climbs along (D-446).
        val isReported = reported == null || reported >= (wayMps ?: 0.0) * AutoPauseConfig.CREEP_MIN_SPEED_SHARE
        return start.takeIf { isReported || sample.isRising }
    }
}

/** The position went more than max(GPS accuracy, [minimumM]) from here to [sample]; false when one is unknown. */
internal fun MotionSample.hasMovedTo(sample: MotionSample, minimumM: Double): Boolean {
    val from = toFix()
    val to = sample.toFix()
    if (from == null || to == null) return false
    return GeoMath.distanceM(from.latDeg, from.lonDeg, to.latDeg, to.lonDeg) > max(sample.accuracyM ?: 0.0, minimumM)
}

private fun MotionSample.toFix(): LocationFix? {
    val lat = latDeg
    val lon = lonDeg
    return if (lat != null && lon != null) LocationFix(timeMs, lat, lon, null, accuracyM, momentarySpeedMps) else null
}
