package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.CalorieConfig
import com.ridecomp.core.config.EstimatedPowerConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.metrics.AverageMax
import com.ridecomp.core.engine.metrics.CalorieProfile
import com.ridecomp.core.engine.metrics.EstimatedPowerModel
import com.ridecomp.core.engine.metrics.ExponentialSmoother
import com.ridecomp.core.engine.metrics.KeytelCalories
import com.ridecomp.core.engine.metrics.PowerMetrics
import com.ridecomp.core.engine.metrics.PowerModelInput
import com.ridecomp.core.engine.metrics.RollingPower
import com.ridecomp.core.engine.metrics.Zones
import com.ridecomp.core.engine.sensors.SensorFusion
import com.ridecomp.core.engine.sensors.SensorReading
import com.ridecomp.core.engine.sensors.SensorSnapshot
import com.ridecomp.core.engine.track.SampleSeconds
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.RiderProfile
import kotlin.math.roundToInt

/** Sensor values shown on the ride screen. */
public data class LiveSensors(
    val heartRateBpm: Int? = null,
    val heartRateZone: Int? = null,
    val avgHeartRateBpm: Int? = null,
    val maxHeartRateBpm: Int? = null,
    val cadenceRpm: Int? = null,
    val avgCadenceRpm: Int? = null,
    val powerW: Int? = null,
    val power3sW: Int? = null,
    val power10sW: Int? = null,
    val avgPowerW: Int? = null,
    val maxPowerW: Int? = null,
    val normalizedPowerW: Int? = null,
    val powerZone: Int? = null,
    val wattsPerKg: Double? = null,
    val estimatedPowerW: Int? = null,
    /** Average of the estimate over moving time (summary "POWER EST", never written to FIT power). */
    val avgEstimatedPowerW: Int? = null,
    val calories: Int? = null,
    val snapshot: SensorSnapshot = SensorSnapshot(),
)

/**
 * What the sensors said in one second; it counts once the second was ridden ([SensorRideMetrics.add]).
 * [estimatedW]: the power a rider needs at this speed and grade, also when there is a power meter: it fills in for the
 * calories when that is lost. [seconds]: more than one when the phone was too busy for the ones before.
 */
public data class SensorSecond(
    val heartRateBpm: Int?,
    val cadenceRpm: Int?,
    val powerW: Int?,
    val estimatedW: Int?,
    val hasPowerMeter: Boolean,
    val seconds: Double,
) {
    /** The estimate to show and store: only without a power meter. */
    val estPowerW: Int? get() = estimatedW.takeUnless { hasPowerMeter }
}

/**
 * Sensor-based metrics of one ride (T2.5–T2.7): fusion, power (3 s/10 s/avg/max/NP, W/kg, zones), HR
 * (avg/max/zone), cadence (avg of pedalling seconds), estimated power without a power meter (never written
 * as `power`), and calories, per second from the power meter, else HR (Keytel), else estimated power
 * (05-DATA-MODEL §3.10).
 */
public class SensorRideMetrics(private val profile: RiderProfile, private val ageYears: Int?) {
    private val fusion = SensorFusion(profile.wheelCircumferenceMm / Units.MM_PER_METER)
    private val power = PowerMetrics()
    private val rollingPower = RollingPower()
    private val heartRate = AverageMax()
    private val cadence = AverageMax()

    /** Coasting is 0 W, as with a power meter. */
    private val estimated = PowerMetrics()
    private val acceleration = ExponentialSmoother(EstimatedPowerConfig.ACCELERATION_EMA_ALPHA)
    private var previousSpeedMps: Double? = null
    private var kcal = 0.0
    private var hasMeasuredCalories = false
    private var lastEstimateW: Int? = null
    private val calorieProfile = CalorieProfile(profile.weightKg, ageYears, profile.sex)
    private val storedSeconds = SampleSeconds()

    public fun onReading(reading: SensorReading) {
        fusion.onReading(reading)
    }

    /** A ride recovered with power stays a power-meter ride, also before the power meter is back. */
    public fun snapshot(nowMs: Long): SensorSnapshot =
        fusion.snapshot(nowMs).let { if (power.hasData) it.copy(hasPowerMeter = true) else it }

    /** Every second, riding or not: the power of the last seconds on the screen. */
    public fun onSecond(snapshot: SensorSnapshot) {
        rollingPower.add(snapshot.powerW)
    }

    /** The values of a second that is, or may be, ridden; [seconds] long. */
    public fun measure(
        snapshot: SensorSnapshot,
        speedMps: Double?,
        gradePercent: Double?,
        altitudeM: Double? = null,
        seconds: Double = 1.0,
    ): SensorSecond = SensorSecond(
        heartRateBpm = snapshot.heartRateBpm,
        cadenceRpm = snapshot.cadenceRpm,
        powerW = snapshot.powerW,
        estimatedW = estimate(snapshot, speedMps, gradePercent, altitudeM),
        hasPowerMeter = snapshot.hasPowerMeter,
        seconds = seconds,
    ).also { lastEstimateW = it.estPowerW }

    /** A second that was ridden: averages, NP and calories. */
    public fun add(second: SensorSecond) {
        power.addMovingSecond(second.powerW)
        heartRate.add(second.heartRateBpm)
        cadence.add(second.cadenceRpm)
        estimated.addMovingSecond(second.estPowerW)
        addCalories(second)
    }

    /**
     * One stored moving second, replayed after a crash/kill so averages, NP, best efforts and calories
     * include the part of the ride before it (03-ARCHITECTURE §4.5).
     */
    public fun restoreSecond(sample: RideSample) {
        add(
            SensorSecond(
                heartRateBpm = sample.heartRateBpm,
                cadenceRpm = sample.cadenceRpm,
                powerW = sample.powerW,
                estimatedW = sample.estPowerW,
                hasPowerMeter = false,
                seconds = storedSeconds.next(sample.timeMs).toDouble(),
            ),
        )
    }

    /** The best source this second has; a sensor that came or went does not decide for the whole ride. */
    private fun addCalories(second: SensorSecond) {
        val measured = second.powerW?.let(::workKcal)
            ?: second.heartRateBpm?.let { KeytelCalories.kcalPerSecond(it, calorieProfile) }
        if (measured != null) hasMeasuredCalories = true
        kcal += (measured ?: second.estimatedW?.let(::workKcal) ?: 0.0) * second.seconds
    }

    private fun workKcal(watts: Int): Double = watts / CalorieConfig.JOULES_PER_KJ * CalorieConfig.KCAL_PER_KJ

    public fun live(snapshot: SensorSnapshot): LiveSensors {
        // Without a value now the rolling averages are the past: no value either.
        val power3sW = rollingPower.threeSecondW().takeIf { snapshot.powerW != null }
        return LiveSensors(
            heartRateBpm = snapshot.heartRateBpm,
            heartRateZone = Zones.heartRate(snapshot.heartRateBpm, profile.hrMaxBpm),
            avgHeartRateBpm = heartRate.average(),
            maxHeartRateBpm = heartRate.max,
            cadenceRpm = snapshot.cadenceRpm,
            avgCadenceRpm = cadence.average(),
            powerW = snapshot.powerW,
            power3sW = power3sW,
            power10sW = rollingPower.tenSecondW().takeIf { snapshot.powerW != null },
            avgPowerW = power.averageW(),
            maxPowerW = power.maxW,
            normalizedPowerW = power.normalizedW(),
            powerZone = Zones.power(power3sW, profile.ftpW),
            wattsPerKg = power3sW?.let { it / profile.weightKg },
            estimatedPowerW = lastEstimateW,
            avgEstimatedPowerW = estimated.averageW(),
            calories = calories(),
            snapshot = snapshot,
        )
    }

    /** Adds the sensor totals to [base] (session/activity). */
    public fun totals(base: RideTotals): RideTotals = base.copy(
        avgHeartRateBpm = heartRate.average(),
        maxHeartRateBpm = heartRate.max,
        avgCadenceRpm = cadence.average(),
        avgPowerW = power.averageW(),
        maxPowerW = power.maxW,
        normalizedPowerW = power.normalizedW(),
        estAvgPowerW = estimated.averageW(),
        calories = calories(),
    )

    private fun estimate(snapshot: SensorSnapshot, speedMps: Double?, gradePercent: Double?, altitudeM: Double?): Int? {
        val previous = previousSpeedMps
        previousSpeedMps = speedMps
        val accel = if (speedMps != null && previous != null) acceleration.add(speedMps - previous) else 0.0
        // Coasting with a cadence sensor: legs are not pushing (05-DATA-MODEL §3.7).
        val isCoasting = snapshot.hasCadenceSensor && snapshot.cadenceRpm == 0
        return when {
            speedMps == null -> null
            isCoasting -> 0
            else -> EstimatedPowerModel.watts(
                PowerModelInput(
                    totalMassKg = profile.weightKg + profile.bikeWeightKg,
                    speedMps = speedMps,
                    accelerationMps2 = accel,
                    gradePercent = gradePercent ?: 0.0,
                    surface = profile.surface,
                    position = profile.ridingPosition,
                    tyre = profile.tyre,
                    cdaM2 = profile.cdaM2,
                    airDensityKgM3 = altitudeM?.let(EstimatedPowerConfig::airDensityKgM3)
                        ?: EstimatedPowerConfig.AIR_DENSITY_KG_M3,
                ),
            )
        }
    }

    private fun calories(): Int? = kcal.takeIf { hasMeasuredCalories || it > 0 }?.roundToInt()
}
