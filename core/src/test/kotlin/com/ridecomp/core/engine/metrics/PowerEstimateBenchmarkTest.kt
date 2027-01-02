package com.ridecomp.core.engine.metrics

import com.ridecomp.core.config.EstimatedPowerConfig
import com.ridecomp.core.config.ProfileDefaults
import com.ridecomp.core.model.RiderProfile
import com.ridecomp.core.model.RidingPosition
import com.ridecomp.core.model.Surface
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Assume.assumeTrue

/**
 * POWER EST against real power meters (T38.1). Needs the rides of `scripts/power/get_rides.py`:
 * `RIDECOMP_POWER_RIDES=<folder> ./gradlew :core:test --tests '*PowerEstimateBenchmarkTest' --rerun`.
 * The report is written to that folder.
 */
class PowerEstimateBenchmarkTest {
    @Test
    fun `a ride that needs exactly the power of the formula has no error`() {
        val ride = steadyRide(speedMps = 8.0, seconds = 1_800, coastingFromS = Int.MAX_VALUE)

        val result = PowerEstimateBenchmark.measure(ride, hasCadenceSensor = true)

        assertTrue(abs(result.errorPercent) < 1.0, "$result")
        assertTrue(abs(result.shownErrorPercent) < 1.0, "$result")
        assertEquals(setOf(Terrain.FLAT), result.terrain.keys)
    }

    @Test
    fun `high up the air is thinner for the measurement too`() {
        val ride = steadyRide(speedMps = 8.0, seconds = 1_800, coastingFromS = Int.MAX_VALUE, altitudeM = 2_000.0)

        val result = PowerEstimateBenchmark.measure(ride, hasCadenceSensor = true)

        assertTrue(abs(result.errorPercent) < 1.0, "$result")
    }

    @Test
    fun `seconds without pedalling count for the power meter and for the average the app shows`() {
        val ride = steadyRide(speedMps = 8.0, seconds = 1_800, coastingFromS = 900)

        val result = PowerEstimateBenchmark.measure(ride, hasCadenceSensor = true)

        assertTrue(abs(result.errorPercent) < 1.0, "$result")
        assertTrue(abs(result.shownErrorPercent) < 1.0, "$result")
    }

    @Test
    fun `a file of the ride picker is read`() {
        val ride = PowerRide.parse(
            "x",
            "weight,84\nsecs,km,power,hr,cad,alt\n0,0,156,97,79,-20.2\n1,0.0085,121,,80,-20.4\n",
        )

        assertEquals(84.0, ride.weightKg)
        assertEquals(PowerSecond(1, 8.5, powerW = 121, cadenceRpm = 80, altitudeM = -20.4), ride.seconds[1])
    }

    @Test
    fun `measure the sample`() {
        val folder = System.getenv("RIDECOMP_POWER_RIDES")?.let(::File)
        assumeTrue("RIDECOMP_POWER_RIDES is not set", folder != null)
        PowerEstimateBenchmark.report(checkNotNull(folder))
    }

    /** Flat, at the default weights and position; from [coastingFromS] on without pedalling and without power. */
    private fun steadyRide(
        speedMps: Double,
        seconds: Int,
        coastingFromS: Int,
        altitudeM: Double = ALTITUDE_M,
    ): PowerRide {
        val profile = RiderProfile()
        val watts = EstimatedPowerModel.watts(
            PowerModelInput(
                totalMassKg = profile.weightKg + ProfileDefaults.BIKE_WEIGHT_KG,
                speedMps = speedMps,
                accelerationMps2 = 0.0,
                gradePercent = 0.0,
                surface = Surface.ROAD,
                position = RidingPosition.HOODS,
                airDensityKgM3 = EstimatedPowerConfig.airDensityKgM3(altitudeM),
            ),
        )
        return PowerRide(
            name = "steady",
            weightKg = profile.weightKg,
            seconds = (0..seconds).map { s ->
                val (power, cadence) = if (s < coastingFromS) watts to 85 else 0 to 0
                PowerSecond(s.toLong(), s * speedMps, power, cadence, altitudeM)
            },
        )
    }

    private companion object {
        const val ALTITUDE_M = 100.0
    }
}
