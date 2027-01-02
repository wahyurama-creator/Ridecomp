package com.ridecomp.core.engine.metrics

import com.ridecomp.core.config.ElevationConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.elevation.ClimbCounter
import com.ridecomp.core.engine.elevation.HeightCounter
import com.ridecomp.core.engine.elevation.StepCounter
import com.ridecomp.core.util.RingBuffer
import com.ridecomp.core.util.RollingAverage
import com.ridecomp.core.util.RollingMedian
import kotlin.math.pow

/** Where an altitude value came from; decides the ascent hysteresis (05-DATA-MODEL §3.5). */
public enum class AltitudeSource { BAROMETER, GPS }

/** Elevation state exposed to the ride. */
public data class ElevationSnapshot(
    /** Smoothed altitude, null until GPS gave a height. */
    val altitudeM: Double?,
    val ascentM: Double,
    val descentM: Double,
    /** Grade over the last ~50 m in percent, null until enough distance was covered. */
    val gradePercent: Double?,
)

/** Converts barometric pressure to altitude with the standard atmosphere formula; null for an impossible pressure. */
public object BarometricAltitude {
    public fun altitudeM(pressureHpa: Double): Double? {
        if (pressureHpa !in ElevationConfig.MIN_PRESSURE_HPA..ElevationConfig.MAX_PRESSURE_HPA) return null
        return ElevationConfig.BAROMETRIC_SCALE_M *
            (1.0 - (pressureHpa / ElevationConfig.SEA_LEVEL_PRESSURE_HPA).pow(ElevationConfig.BAROMETRIC_EXPONENT))
    }
}

/**
 * Smoothed altitude, total ascent/descent with hysteresis and grade (05-DATA-MODEL §3.5).
 *
 * - Source: barometer when present (height from the GPS, slowly: [BarometerCalibration]), else GPS.
 * - Smoothing: barometer 10 s moving average; GPS 30 s median, then at most 0.5 m per sample (D-148).
 * - Ascent: changes of ≥ threshold (2 m barometer / 10 m GPS), so noise is never counted. What the weather or a
 *   lift changes during a pause is no climb.
 * - Grade: Δalt / Δdist over the last ~50 m (≥ 30 m covered), clamped to ±30 %.
 *
 * Feed one value per second; all buffers are bounded (MEM-05).
 */
public class ElevationTracker(private val source: AltitudeSource) {
    private val smoother = RollingAverage(ElevationConfig.SMOOTHING_WINDOW_S)
    private val gpsMedian = RollingMedian(ElevationConfig.GPS_SMOOTHING_WINDOW_S)
    private var gpsFilteredM: Double? = null
    private val gradeWindow = RingBuffer<Pair<Double, Double>>(ElevationConfig.GRADE_BUFFER_SIZE)
    private val calibration = BarometerCalibration()
    private var restoredAscentM = 0.0
    private var restoredDescentM = 0.0
    private var lastSmoothedM: Double? = null
    private var pausedS = 0

    /** What the height changed in the last seconds of a pause, in case the rider was climbing after all. */
    private val pausedChanges = ArrayDeque<Double>()

    /** Heights of the barometer of the last seconds, also in a pause. */
    private val recentM = RingBuffer<Double>(ElevationConfig.PAUSED_CHANGES_S + 1)
    private var altitudeM: Double? = null
    private var gradePercent: Double? = null

    private val climbs: HeightCounter = when (source) {
        AltitudeSource.BAROMETER -> ClimbCounter(ElevationConfig.HYSTERESIS_BAROMETER_M)
        AltitudeSource.GPS -> StepCounter(ElevationConfig.HYSTERESIS_GPS_M)
    }
    private val smoothingS = when (source) {
        AltitudeSource.BAROMETER -> ElevationConfig.SMOOTHING_WINDOW_S
        AltitudeSource.GPS -> ElevationConfig.GPS_SMOOTHING_WINDOW_S
    }

    /** Real meters in one meter of the barometer, also for climb rates. */
    public val barometerScale: Double get() = calibration.scale

    /** The barometer rises steadily. The height of the GPS is too rough to tell. */
    public val isRising: Boolean
        get() = source == AltitudeSource.BAROMETER &&
            recentM.isFull &&
            recentM[recentM.size / 2] - recentM[0] >= ElevationConfig.CLIMBING_HALF_M &&
            recentM[recentM.size - 1] - recentM[recentM.size / 2] >= ElevationConfig.CLIMBING_HALF_M

    /** Restores totals after a crash/kill recovery. */
    public fun restore(ascentM: Double, descentM: Double) {
        restoredAscentM = ascentM
        restoredDescentM = descentM
    }

    /**
     * Adds one second of data. [rawAltitudeM] is GPS altitude or, for [AltitudeSource.BAROMETER], the
     * altitude computed from pressure; [gpsAltitudeM] and [latDeg] calibrate the barometer.
     * [isMoving] = recording and moving: totals and grade only change then.
     */
    public fun add(
        rawAltitudeM: Double?,
        gpsAltitudeM: Double?,
        distanceM: Double,
        isMoving: Boolean,
        latDeg: Double? = null,
    ): ElevationSnapshot {
        pausedS = if (isMoving) 0 else pausedS + 1
        val raw = rawAltitudeM?.takeIf { it.isFinite() }
        if (raw == null) recentM.clear()
        if (raw != null) {
            calibrate(raw, gpsAltitudeM?.takeIf { it.isFinite() }, latDeg)
            // Climbs and grade from the barometer alone: a better height is not a climb.
            val smoothed = smooth(raw * calibration.scale)
            if (smoothed != null) {
                // The barometer alone can be 100 m off: no height is better than that one.
                altitudeM = if (source == AltitudeSource.GPS) smoothed else calibration.offsetM?.plus(smoothed)
                recentM.add(smoothed)
                updateTotals(smoothed, isMoving)
                if (isMoving) updateGrade(smoothed, distanceM)
            }
        }
        return snapshot()
    }

    /** The last seconds of the pause were ridden (T10.28): their climb counts with the next height. */
    public fun countPausedClimb() {
        climbs.shift(-pausedChanges.sum())
        pausedChanges.clear()
    }

    public fun snapshot(): ElevationSnapshot = ElevationSnapshot(
        altitudeM = altitudeM,
        ascentM = restoredAscentM + climbs.ascentM,
        descentM = restoredDescentM + climbs.descentM,
        gradePercent = gradePercent,
    )

    private fun smooth(valueM: Double): Double? = when (source) {
        AltitudeSource.BAROMETER -> {
            smoother.add(valueM)
            smoother.averageOrNull()
        }
        AltitudeSource.GPS -> {
            gpsMedian.add(valueM)
            gpsMedian.medianOrNull()?.let(::limitGpsStep)
        }
    }

    /** A real climb is slow: a jump larger than [ElevationConfig.GPS_MAX_ALTITUDE_STEP_M] per sample is GPS error. */
    private fun limitGpsStep(medianM: Double): Double {
        val previous = gpsFilteredM
        val step = ElevationConfig.GPS_MAX_ALTITUDE_STEP_M
        val next = if (previous == null) medianM else previous + (medianM - previous).coerceIn(-step, step)
        gpsFilteredM = next
        return next
    }

    private fun calibrate(rawM: Double, gpsAltitudeM: Double?, latDeg: Double?) {
        if (source != AltitudeSource.BAROMETER || gpsAltitudeM == null) return
        if (calibration.add(gpsAltitudeM, rawM, latDeg)) {
            smoother.clear()
            gradeWindow.clear()
            recentM.clear()
            climbs.startStretch()
            lastSmoothedM = null
        }
    }

    private fun updateTotals(smoothedM: Double, isMoving: Boolean) {
        if (isMoving) {
            pausedChanges.clear()
            climbs.add(smoothedM)
        } else if (pausedS > smoothingS) {
            // Before that the smoothing still catches up with the road up to the stop.
            val changeM = smoothedM - (lastSmoothedM ?: smoothedM)
            climbs.shift(changeM)
            pausedChanges.addLast(changeM)
            if (pausedChanges.size > ElevationConfig.PAUSED_CHANGES_S) pausedChanges.removeFirst()
            gradeWindow.clear()
        }
        lastSmoothedM = smoothedM
    }

    private fun updateGrade(smoothedM: Double, distanceM: Double) {
        gradeWindow.add(distanceM to smoothedM)
        val reference = gradeWindow.lastOrNull { distanceM - it.first >= ElevationConfig.GRADE_WINDOW_M }
            ?: gradeWindow.oldestOrNull()?.takeIf { distanceM - it.first >= ElevationConfig.GRADE_MIN_DISTANCE_M }
        gradePercent = reference?.let {
            val grade = (smoothedM - it.second) / (distanceM - it.first) * Units.PERCENT
            grade.coerceIn(-ElevationConfig.GRADE_LIMIT_PERCENT, ElevationConfig.GRADE_LIMIT_PERCENT)
        } ?: gradePercent
    }
}
