package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.GpsConfig
import com.ridecomp.core.config.RecordingConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.geo.AlongRoute
import com.ridecomp.core.engine.geo.DistanceTracker
import com.ridecomp.core.engine.geo.GeoMath
import com.ridecomp.core.engine.geo.GpsFilter
import com.ridecomp.core.engine.geo.GpsRejection
import com.ridecomp.core.engine.geo.ZeroSpeedCheck
import com.ridecomp.core.engine.geo.distanceToM
import com.ridecomp.core.engine.metrics.ExponentialSmoother
import com.ridecomp.core.engine.sensors.WheelCount
import com.ridecomp.core.model.LocationFix
import kotlin.math.pow

/** How a fix or tick interval counts toward distance and moving time. */
public enum class CountingMode {
    /** Recording: counted. */
    COUNT,

    /** Auto-paused while a resume is being confirmed: counted only if the resume happens. */
    TENTATIVE,

    /** Paused: not counted. */
    NONE,
}

/** Totals restored from the last checkpoint after a crash/kill (03-ARCHITECTURE §4.5). */
public data class RecoveredTotals(
    val distanceM: Double = 0.0,
    val movingMs: Long = 0,
    val maxSpeedMps: Double = 0.0,
    val ascentM: Double = 0.0,
    val descentM: Double = 0.0,
    val lapIndex: Int = 0,
    /** Where the running lap began (end of the last saved lap, or the ride start); null = now. */
    val lapStart: RideProgress? = null,
)

/**
 * GPS-based distance, moving time and speed (05-DATA-MODEL §3.1–3.3).
 * - Speed: device speed when reported, else derived from consecutive fixes, EMA-smoothed.
 * - Max speed from the smoothed value (no GPS spikes).
 * - Moving time: sum of tick intervals spent recording; an interval longer than
 *   [RecordingConfig.MAX_TICK_INTERVAL_MS] is a stall/gap and is not counted.
 */
public class RideMetricsAccumulator(alongRoute: AlongRoute? = null) {
    private val filter = GpsFilter()
    private val distance = DistanceTracker(alongRoute = alongRoute)
    private val zeroSpeed = ZeroSpeedCheck()
    private val speedSmoother = ExponentialSmoother(GpsConfig.SPEED_EMA_ALPHA)

    /** Speed of the last fix that may count as a maximum, see [peakSpeedMps]. */
    private var fixPeakMps: Double? = null
    private var previousFix: LocationFix? = null
    private var earlierFix: LocationFix? = null
    private var tentativeMovingMs: Long = 0

    // Wheel sensor (05-DATA-MODEL §3.1): when active it is the distance and speed source, GPS the fallback.
    private var wheelSpeedMps: Double? = null
    private var wheelDistanceM = 0.0
    private var tentativeWheelM = 0.0

    /** The count of this second, and the one the distance was last settled with. */
    private var newWheelCount: WheelCount? = null
    private var settledCount: WheelCount? = null

    /** Given since [settledCount] while waiting for the wheel to say how far it really was, by its speed or by GPS. */
    private var advanceM = 0.0
    private var gpsSeenM = 0.0

    /** The sensor was silent in a pause: how much of its next count was rolled then, nobody knows. */
    private var isCountUnsure = false

    /** Interval the GPS is asked for (T28.0): how old a fix may be and how much it weighs depend on it. */
    public var fixIntervalMs: Long = GpsConfig.INTERVAL_MS
        set(value) {
            field = value
            appliedIntervalMs = maxOf(appliedIntervalMs, value)
        }

    /** A shorter interval counts from its first fix on; until then the last one is not suddenly too old. */
    private var appliedIntervalMs = GpsConfig.INTERVAL_MS
        set(value) {
            field = value
            distance.fixIntervalMs = value
        }

    /** Last accepted fix. */
    public var latestFix: LocationFix? = null
        private set
    public var movingMs: Long = 0
        private set
    public var maxSpeedMps: Double = 0.0
        private set
    public val distanceM: Double get() = distance.totalM + wheelDistanceM

    /** [distanceM] with what was ridden since the rider set off, before the resume is confirmed. */
    public val ridingDistanceM: Double get() = distanceM + distance.tentativeM + tentativeWheelM

    /** Wheel-sensor speed of this second (null = no fresh wheel data). Call before [onTickInterval]. */
    public fun updateWheel(speedMps: Double?, count: WheelCount? = null) {
        wheelSpeedMps = speedMps
        newWheelCount = count
    }

    public fun restore(totals: RecoveredTotals) {
        distance.restore(totals.distanceM)
        movingMs = totals.movingMs
        maxSpeedMps = totals.maxSpeedMps
    }

    /**
     * Handles a raw fix, counted by the [modeFor] its reported speed (null = none, or a wrong 0); returns the rejection
     * reason when it was dropped (to log, ERR-04). [isRising]: the barometer says the rider climbs.
     */
    public fun onFix(
        rawFix: LocationFix,
        isRising: Boolean = false,
        modeFor: (Double?) -> CountingMode,
    ): GpsRejection? {
        val rejection = filter.check(rawFix)
        if (rejection == null) {
            val fix = zeroSpeed.check(rawFix.withPlausibleSpeed(), isRising)
            distance.isGoingOn = zeroSpeed.isGoingOn
            val mode = modeFor(fix.speedMps)
            zeroSpeed.movingSince?.let(distance::moveAnchorBack)
            // With a wheel sensor GPS only moves its anchor; distance comes from the wheel.
            when (if (wheelSpeedMps != null) CountingMode.NONE else mode) {
                CountingMode.COUNT -> distance.add(fix, isCounting = true)
                CountingMode.TENTATIVE -> distance.addTentative(fix)
                CountingMode.NONE -> distance.add(fix, isCounting = false)
            }
            (fix.speedMps ?: derivedSpeedMps(fix))?.let { addSpeed(it, fix, mode) }
            earlierFix = previousFix
            previousFix = fix
            latestFix = fix
            appliedIntervalMs = fixIntervalMs
        }
        return rejection
    }

    /** Drops an impossible reported speed (NaN, negative, > 120 km/h); the position can still be right. */
    private fun LocationFix.withPlausibleSpeed(): LocationFix =
        if (speedMps == null || speedMps in 0.0..GpsConfig.MAX_PLAUSIBLE_SPEED_MPS) this else copy(speedMps = null)

    private fun addSpeed(speedMps: Double, fix: LocationFix, mode: CountingMode) {
        val smoothed = speedSmoother.add(speedMps, speedAlpha(fix))
        // One fix of a slow GPS weighs a lot: the way since the previous one has to confirm its speed. Without a
        // reported speed the way is all there is, so there the fix before that has to: a wrong position makes both
        // the way to it and the way back too long, but not the way past it.
        val confirming = if (fix.speedMps != null) derivedSpeedMps(fix) else speedAroundPreviousMps(fix)
        val peak = if (isSlowGps) confirming?.let { minOf(it, smoothed) } else smoothed
        fixPeakMps = peak
        if (mode == CountingMode.COUNT && peak != null) maxSpeedMps = maxOf(maxSpeedMps, peak)
    }

    /**
     * Adds the interval since the previous tick to moving time ([CountingMode.TENTATIVE]: kept aside until
     * the resume is confirmed). Returns true when the interval was a gap (not counted).
     */
    public fun onTickInterval(intervalMs: Long, mode: CountingMode): Boolean {
        val isGap = intervalMs > RecordingConfig.MAX_TICK_INTERVAL_MS
        if (isGap) settledCount = null
        if (!isGap && intervalMs > 0) countInterval(intervalMs, mode)
        return isGap
    }

    /** What the wheel rolled in this interval (05-DATA-MODEL §3.1); 0 while the sensor is silent and GPS counts. */
    private fun wheelIntervalM(intervalMs: Long, mode: CountingMode): Double {
        val gpsM = distance.totalM + distance.tentativeM
        // Less than before when a start was none after all and its way is dropped again.
        advanceM += gpsM - gpsSeenM
        gpsSeenM = gpsM
        val speed = wheelSpeedMps
        if (speed == null && mode == CountingMode.NONE) isCountUnsure = true
        return if (speed == null) 0.0 else settleWheelM(speed * intervalMs / Units.MS_PER_SECOND)
    }

    /**
     * A new count settles the way since the one before; until it comes, [bySpeedM] stands in. What that gave too much
     * is taken off what follows, so the distance never goes back.
     */
    private fun settleWheelM(bySpeedM: Double): Double {
        val count = newWheelCount
        val isWaiting = count != null && count == settledCount
        val earlier = settledCount?.takeIf { !isWaiting && count?.continues(it) == true }
        val rolledM = if (count != null && earlier != null) {
            val sinceSettledM = count.distanceM - earlier.distanceM - advanceM
            // Not farther than the count in any case, so what was given too much is sure even then.
            if (isCountUnsure) minOf(sinceSettledM, bySpeedM) else sinceSettledM
        } else {
            bySpeedM
        }
        advanceM = if (isWaiting) advanceM + bySpeedM else (-rolledM).coerceAtLeast(0.0)
        isCountUnsure = isCountUnsure && isWaiting
        settledCount = count
        return rolledM.coerceAtLeast(0.0)
    }

    private fun countInterval(intervalMs: Long, mode: CountingMode) {
        val wheelM = wheelIntervalM(intervalMs, mode)
        when (mode) {
            CountingMode.COUNT -> {
                movingMs += intervalMs
                wheelDistanceM += wheelM
                wheelSpeedMps?.let { maxSpeedMps = maxOf(maxSpeedMps, it) }
            }
            CountingMode.TENTATIVE -> {
                tentativeMovingMs += intervalMs
                tentativeWheelM += wheelM
            }
            CountingMode.NONE -> Unit
        }
    }

    /** Auto-resume confirmed: movement measured during the confirmation becomes real. */
    public fun commitTentative() {
        distance.commitTentative()
        movingMs += tentativeMovingMs
        wheelDistanceM += tentativeWheelM
        tentativeMovingMs = 0
        tentativeWheelM = 0.0
    }

    /** The way from [start] up to now was ridden, so slowly that it did not count until now (T10.28). */
    public fun addCrept(start: LocationFix, nowMs: Long) {
        discardTentative()
        latestFix?.let { distance.addRidden(start.distanceToM(it)) }
        movingMs += nowMs - start.timeMs
    }

    /** Removes moving time counted while the rider had in fact already stopped (auto-pause delay). */
    public fun removeMovingMs(ms: Long) {
        movingMs = (movingMs - ms).coerceAtLeast(0)
    }

    /** The rider stopped again while auto-paused: drop the tentative movement. */
    public fun discardTentative() {
        distance.discardTentative()
        tentativeMovingMs = 0
        tentativeWheelM = 0.0
    }

    /** Smoothed speed, or null when the last fix is too old (see [isFixFresh]). */
    public fun currentSpeedMps(nowMs: Long): Double? =
        wheelSpeedMps ?: speedSmoother.value?.takeIf { isFixFresh(nowMs) }

    /** Speed of the last second as measured: a stop and a start show in it at once, but so does every wrong value. */
    public fun momentarySpeedMps(nowMs: Long): Double? =
        wheelSpeedMps ?: latestFix?.takeIf { isFixFresh(nowMs) }?.speedMps ?: currentSpeedMps(nowMs)

    /** Speed of this second that may become a maximum: [currentSpeedMps] without a single wrong fix of a slow GPS. */
    public fun peakSpeedMps(nowMs: Long): Double? = wheelSpeedMps ?: fixPeakMps?.takeIf { isFixFresh(nowMs) }

    /**
     * [distanceM] moved on at the last confirmed speed since the last fix of a slow GPS, so it grows every second
     * like the altitude does. For the grade only; the next fix corrects it.
     */
    public fun estimatedDistanceM(nowMs: Long): Double {
        val fix = latestFix
        if (fix == null || !isSlowGps || isWheelSpeed) return distanceM
        val sinceFixMs = (nowMs - fix.timeMs).coerceIn(0, maxFixAgeMs)
        return distanceM + (fixPeakMps ?: 0.0) * sinceFixMs / Units.MS_PER_SECOND
    }

    /** True when this second's speed comes from a wheel sensor (reliable at standstill). */
    public val isWheelSpeed: Boolean get() = wheelSpeedMps != null

    /** The GPS runs slower than once a second (T28.0). */
    public val isSlowGps: Boolean get() = appliedIntervalMs > GpsConfig.INTERVAL_MS

    /** True when the last accepted fix is recent enough to use. */
    public fun isFixFresh(nowMs: Long): Boolean = latestFix?.let { nowMs - it.timeMs <= maxFixAgeMs } == true

    private val maxFixAgeMs: Long
        get() = RecordingConfig.SAMPLE_MAX_AGE_MS + appliedIntervalMs - GpsConfig.INTERVAL_MS

    /** A slower GPS gives each fix the weight of the seconds it stands for, so a stop is seen just as fast. */
    private fun speedAlpha(fix: LocationFix): Double {
        val alpha = GpsConfig.speedAlphaFor(fix.accuracyM)
        return 1 - (1 - alpha).pow((appliedIntervalMs / GpsConfig.INTERVAL_MS).toInt())
    }

    /** distance / moving time (05-DATA-MODEL §3.2). */
    public fun averageSpeedMps(): Double =
        if (movingMs > 0) distanceM / (movingMs.toDouble() / Units.MS_PER_SECOND) else 0.0

    /** After a long pause, forget the old fix so the first new one is not treated as a spike. */
    public fun resetGpsHistory() {
        filter.reset()
        previousFix = null
        earlierFix = null
    }

    private fun derivedSpeedMps(fix: LocationFix): Double? {
        val previous = previousFix ?: return null
        return speedBetweenMps(previous, fix)
    }

    /** The slower of the way to the previous fix and the way past it, both from the fix before. */
    private fun speedAroundPreviousMps(fix: LocationFix): Double? {
        val earlier = earlierFix ?: return null
        return listOfNotNull(previousFix, fix).mapNotNull { speedBetweenMps(earlier, it) }.minOrNull()
    }

    private fun speedBetweenMps(from: LocationFix, to: LocationFix): Double? {
        val seconds = (to.timeMs - from.timeMs).toDouble() / Units.MS_PER_SECOND
        val meters = GeoMath.distanceM(from.latDeg, from.lonDeg, to.latDeg, to.lonDeg)
        return if (seconds > 0) meters / seconds else null
    }
}
