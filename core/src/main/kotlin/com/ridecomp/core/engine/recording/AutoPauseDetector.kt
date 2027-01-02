package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.AutoPauseConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.model.LocationFix
import kotlin.math.max

/** Input of one auto-pause evaluation, once per second. */
public data class MotionSample(
    val timeMs: Long,
    /** Best current speed (wheel sensor > GPS); null = no data (e.g. GPS lost in a tunnel). */
    val speedMps: Double?,
    val latDeg: Double? = null,
    val lonDeg: Double? = null,
    val accuracyM: Double? = null,
    /** Speed comes from a wheel sensor: reliable at standstill, displacement check not needed. */
    val isFromWheelSensor: Boolean = false,
    /** [speedMps] before smoothing: tells the second of the stop, not whether it is one. */
    val momentarySpeedMps: Double? = speedMps,
    /** The barometer says the rider climbs: then a position that goes on needs no speed to confirm it. */
    val isRising: Boolean = false,
)

/** What the detector asks the ride to do. */
public enum class AutoPauseDecision { NONE, PAUSE, RESUME }

/** Thresholds of one activity profile (12-FEATURE-SPECS §1.1). */
public data class AutoPauseSettings(
    val isEnabled: Boolean = AutoPauseConfig.IS_ENABLED_DEFAULT,
    val speedThresholdMps: Double = AutoPauseConfig.SPEED_THRESHOLD_MPS,
    val delayS: Int = AutoPauseConfig.DELAY_DEFAULT_S,
    val idlePromptMin: Int = AutoPauseConfig.IDLE_PROMPT_DEFAULT_MIN,
)

/**
 * Auto pause/resume (12-FEATURE-SPECS §1, 05-DATA-MODEL §3.4).
 *
 * - Pause: speed < threshold and no meaningful displacement for `delayS`, or for 30 s on a climb so steep that the
 *   rider was hardly faster before (T10.28).
 * - Resume: speed > threshold + hysteresis for ≥ 2 s and, without a wheel sensor, displacement from the
 *   pause point > max(GPS accuracy, 10 m) — so GPS drift while standing never resumes the ride.
 * - Resume at any speed once the position went steadily on for 30 s and the GPS speed or the barometer agrees.
 * - A GPS that is faster at once than anyone sets off has lost its place: that needs 30 s and a clear way.
 * - Only used from RECORDING / AUTO_PAUSED; a manual pause is never resumed (caller does not ask).
 * - Missing speed data never causes a decision.
 */
public class AutoPauseDetector(private val settings: AutoPauseSettings) {
    private val resumeSpeedMps = settings.speedThresholdMps + AutoPauseConfig.RESUME_HYSTERESIS_MPS
    private var slowSince: MotionSample? = null
    private var stillSinceMs: Long? = null

    /** Last time the rider was clearly riding; before that, the start of the recording. */
    private var ridingAtMs: Long? = null
    private var isCreeping = false
    private var pausePoint: MotionSample? = null
    private var autoPausedAtMs: Long? = null
    private val setOff = SetOffCheck(resumeSpeedMps)

    /** Since when the rider is so slow that it may become a pause; null while riding. */
    public val slowSinceMs: Long? get() = listOfNotNull(slowSince?.timeMs, stillSinceMs).minOrNull()

    /** When the rider actually stopped for the last auto pause (start of the slow period). */
    public var lastStopStartedAtMs: Long? = null
        private set

    /** Where the rider went on, when the last resume was one of a slow climb: the way since then was ridden. */
    public var creptFrom: LocationFix? = null
        private set

    /** Evaluates [sample] while recording. Returns [AutoPauseDecision.PAUSE] when the ride should pause. */
    public fun onRecording(sample: MotionSample): AutoPauseDecision {
        val speed = sample.speedMps
        followStill(sample)
        followRiding(sample)
        if (!settings.isEnabled || speed == null) return AutoPauseDecision.NONE
        val start = slowSince
        val decision = when {
            speed >= settings.speedThresholdMps -> null.also { slowSince = null }
            start == null -> null.also {
                slowSince = sample
                isCreeping = sample.timeMs - (ridingAtMs ?: sample.timeMs) >= AutoPauseConfig.CREEP_AFTER_MS
            }
            start.hasMovedTo(sample, AutoPauseConfig.MIN_RESUME_DISPLACEMENT_M) -> null.also {
                slowSince = sample
                stillSinceMs = null
            }
            sample.timeMs - start.timeMs >= delayMs() -> AutoPauseDecision.PAUSE
            else -> null
        }
        if (decision == AutoPauseDecision.PAUSE) enterPause(sample)
        return decision ?: AutoPauseDecision.NONE
    }

    /** Without data nobody knows how fast the rider was. */
    private fun followRiding(sample: MotionSample) {
        val speed = sample.speedMps
        ridingAtMs = when {
            speed == null -> null
            speed < AutoPauseConfig.CREEP_SPEED_MPS -> ridingAtMs ?: sample.timeMs
            else -> sample.timeMs
        }
    }

    private fun delayMs(): Long {
        val chosenMs = settings.delayS * Units.MS_PER_SECOND
        return if (isCreeping) max(chosenMs, AutoPauseConfig.CREEP_DELAY_MS) else chosenMs
    }

    /** Evaluates [sample] while auto-paused. Returns [AutoPauseDecision.RESUME] when riding resumed. */
    public fun onAutoPaused(sample: MotionSample): AutoPauseDecision {
        val isRiding = setOff.isRiding(sample, pausePoint)
        val crept = setOff.creepStart(sample).takeUnless { isRiding }
        if (isRiding || crept != null) reset()
        creptFrom = crept
        return if (isRiding || crept != null) AutoPauseDecision.RESUME else AutoPauseDecision.NONE
    }

    /** True once auto-paused longer than the idle prompt time ("Finish ride?", never auto-stop). */
    public fun isIdlePromptDue(nowMs: Long): Boolean {
        val pausedAt = autoPausedAtMs ?: return false
        return nowMs - pausedAt >= settings.idlePromptMin * Units.MS_PER_MINUTE
    }

    /** Clears all timers, e.g. after a manual pause/resume. */
    public fun reset() {
        slowSince = null
        stillSinceMs = null
        ridingAtMs = null
        pausePoint = null
        autoPausedAtMs = null
        creptFrom = null
        setOff.reset()
    }

    private fun followStill(sample: MotionSample) {
        val isStill = settings.isEnabled && sample.momentarySpeedMps?.let { it < settings.speedThresholdMps } == true
        stillSinceMs = if (isStill) stillSinceMs ?: sample.timeMs else null
    }

    private fun enterPause(sample: MotionSample) {
        lastStopStartedAtMs = slowSinceMs ?: sample.timeMs
        pausePoint = slowSince?.takeIf { it.latDeg != null } ?: sample
        autoPausedAtMs = sample.timeMs
        slowSince = null
        stillSinceMs = null
        setOff.reset(pausedAtMs = sample.timeMs)
    }
}
