package com.ridecomp.core.engine.recording

import com.ridecomp.core.engine.metrics.AltitudeSource
import com.ridecomp.core.engine.sensors.HeartRateMeasurement
import com.ridecomp.core.engine.sensors.PowerMeasurement
import com.ridecomp.core.engine.sensors.SensorReading
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.RiderProfile
import com.ridecomp.core.model.Sex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Calories when sensors come and go (T38.3e): every second counts with the best source it has. */
class RideCaloriesTest {
    private val stored = mutableListOf<RideSample>()

    private fun recorder() = RideRecorder(
        RideSettings(isAutoPauseEnabled = false, drinkIntervalMin = null, eatIntervalMin = null),
        AltitudeSource.GPS,
        RiderProfile(weightKg = 70.0, sex = Sex.MALE),
        ageYears = 35,
    )

    private fun at(second: Int) = RIDE_SIM_START_MS + second * 1_000L

    /** An hour at 8 m/s; the phone gets to every [stepS]th second. */
    private fun ride(
        heartRate: IntRange = IntRange.EMPTY,
        power: IntRange = IntRange.EMPTY,
        stepS: Int = 1,
        seconds: IntRange = 1..HOUR_S,
        recorder: RideRecorder = recorder().also { it.handle(RideAction.START, at(0)) },
    ): Int {
        for (second in seconds step stepS) {
            recorder.onLocation(
                LocationFix(at(second), -7.0 + second * 8.0 * RIDE_SIM_METER_IN_LAT_DEG, 110.0, 100.0, 5.0, 8.0),
            )
            if (second in heartRate) {
                recorder.onSensor(SensorReading.HeartRate(HeartRateMeasurement(150, emptyList()), at(second), "HR"))
            }
            if (second in power) {
                recorder.onSensor(SensorReading.Power(PowerMeasurement(200, null, null, null), at(second), "POWER"))
            }
            stored += recorder.tick(at(second)).seconds.map { it.sample }
        }
        return assertNotNull(recorder.totals(at(seconds.last)).calories)
    }

    private val whole = 1..HOUR_S
    private val first = 1..HOUR_S / 6

    @Test
    fun `a heart rate strap that stops leaves the rest to the estimate`() {
        val byHeartRate = ride(heartRate = whole)
        val byEstimate = ride()

        assertEquals((byHeartRate + 5 * byEstimate) / 6.0, ride(heartRate = first).toDouble(), absoluteTolerance = 5.0)
    }

    @Test
    fun `a power meter that stops leaves the rest to the heart rate`() {
        val byHeartRate = ride(heartRate = whole)
        val byPower = ride(power = whole)

        assertEquals(720.0, byPower.toDouble(), absoluteTolerance = 1.0)
        assertEquals(
            (byPower + 5 * byHeartRate) / 6.0,
            ride(heartRate = whole, power = first).toDouble(),
            absoluteTolerance = 5.0,
        )
    }

    @Test
    fun `without heart rate the estimate fills in for a lost power meter`() {
        val expected = (ride(power = whole) + 5 * ride()) / 6.0

        assertEquals(expected, ride(power = first).toDouble(), absoluteTolerance = 5.0)
    }

    @Test
    fun `seconds the phone was too busy for burn calories too`() {
        assertEquals(ride(power = whole).toDouble(), ride(power = whole, stepS = 2).toDouble(), absoluteTolerance = 3.0)
        assertEquals(
            ride(heartRate = whole).toDouble(),
            ride(heartRate = whole, stepS = 3).toDouble(),
            absoluteTolerance = 5.0,
        )
    }

    @Test
    fun `a recovered ride has the same calories`() {
        val expected = ride(heartRate = whole, power = first, stepS = 2)
        stored.clear()
        val half = HOUR_S / 2
        ride(heartRate = whole, power = first, stepS = 2, seconds = 1..half)

        val recovered = recorder().also { recorder ->
            recorder.restore(at(0), RecoveredTotals(movingMs = half * 1_000L), RideStatus.RECORDING, at(half - 1))
            stored.toList().forEach { recorder.replay(it, at(0)) }
        }

        val actual = ride(whole, first, stepS = 2, seconds = half + 1..HOUR_S, recorder = recovered)
        assertEquals(expected.toDouble(), actual.toDouble(), absoluteTolerance = 3.0)
    }

    private companion object {
        const val HOUR_S = 3_600
    }
}
