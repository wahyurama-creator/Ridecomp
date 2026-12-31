package com.ridecomp.core.engine.training

import com.ridecomp.core.engine.track.RideTrack
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.Sex
import java.time.LocalDate
import kotlin.math.exp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Reference values for TSS, TRIMP and CTL/ATL (T4.6, 12-FEATURE-SPECS §10). */
class TrainingLoadTest {
    private fun hrTrack(bpm: Int?, minutes: Int): RideTrack = track(minutes) { bpm to null }

    /** One second per sample with the heart rate and power of its minute. */
    private fun track(minutes: Int, stepS: Int = 1, values: (Int) -> Pair<Int?, Int?>): RideTrack = RideTrack().apply {
        for (second in 0 until minutes * SECONDS_PER_MINUTE step stepS) {
            val (bpm, watts) = values(second / SECONDS_PER_MINUTE)
            add(RideSample(timeMs = second * MS, heartRateBpm = bpm, powerW = watts))
        }
    }

    @Test
    fun `power meter and FTP give a TSS-like load`() {
        val load = TrainingLoadCalculator.calculate(
            track(minutes = 60) { 150 to 200 },
            RideTotals(movingS = 3_600, normalizedPowerW = 200),
            LoadInputs(ftpW = 250, hrMaxBpm = 190, hrRestBpm = 60, sex = Sex.MALE),
        )

        assertEquals(LoadMethod.POWER, load?.method)
        assertEquals(0.8, load?.intensityFactor ?: 0.0, TOLERANCE)
        assertEquals(64.0, load?.load ?: 0.0, TOLERANCE)
    }

    @Test
    fun `without FTP heart rate gives Banister TRIMP per minute`() {
        val load = TrainingLoadCalculator.calculate(
            hrTrack(bpm = 150, minutes = 60),
            RideTotals(movingS = 3_600, normalizedPowerW = 200),
            LoadInputs(ftpW = null, hrMaxBpm = 190, hrRestBpm = 60, sex = Sex.MALE),
        )

        val reserve = 90.0 / 130.0
        assertEquals(LoadMethod.HEART_RATE, load?.method)
        assertEquals(60 * reserve * 0.64 * exp(1.92 * reserve), load?.load ?: 0.0, TOLERANCE)
        assertFalse(load?.isEstimatedInputs ?: true)
    }

    private fun load(track: RideTrack, ftpW: Int? = 250): RideLoad? = TrainingLoadCalculator.calculate(
        track,
        RideTotals(movingS = 7_200, normalizedPowerW = 200.takeIf { track.hasPower }),
        LoadInputs(ftpW = ftpW, hrMaxBpm = 190, hrRestBpm = 60, sex = Sex.MALE),
    )

    @Test
    fun `a sensor that was there for half the ride speaks for all of it`() {
        val whole = load(track(minutes = 120) { 150 to null })?.load ?: 0.0

        assertEquals(whole, load(track(minutes = 120) { (if (it < 60) 150 else null) to null })?.load ?: 0.0, 1.0)
        // 2 hours at IF 0.8.
        assertEquals(128.0, load(track(minutes = 120) { null to (if (it < 60) 200 else null) })?.load ?: 0.0, 1.0)
    }

    @Test
    fun `a sensor that was hardly there counts for its own time`() {
        val whole = load(track(minutes = 120) { 150 to null })?.load ?: 0.0

        val heartRate = load(track(minutes = 120) { (if (it < 10) 150 else null) to null })
        val power = load(track(minutes = 120) { null to (if (it < 10) 200 else null) })

        assertEquals(whole / 12, heartRate?.load ?: 0.0, 0.5)
        assertEquals(128.0 / 12, power?.load ?: 0.0, 0.5)
    }

    @Test
    fun `ten minutes of power do not replace two hours of heart rate`() {
        val whole = load(track(minutes = 120) { 150 to null })

        val load = load(track(minutes = 120) { 150 to (if (it < 10) 200 else null) })

        assertEquals(LoadMethod.HEART_RATE, load?.method)
        assertEquals(whole?.load ?: 0.0, load?.load ?: 0.0, TOLERANCE)
    }

    @Test
    fun `seconds the phone did not store count for the load and the zones`() {
        val every = track(minutes = 60) { 150 to null }
        val second = track(minutes = 60, stepS = 2) { 150 to null }

        assertEquals(load(every)?.load ?: 0.0, load(second)?.load ?: 0.0, 0.2)
        assertEquals(
            ZoneTime.heartRate(every, 200).sum().toDouble(),
            ZoneTime.heartRate(second, 200).sum().toDouble(),
            2.0,
        )
    }

    @Test
    fun `unknown sex uses the average coefficients and is marked as an estimate`() {
        val load = TrainingLoadCalculator.calculate(
            hrTrack(bpm = 150, minutes = 10),
            RideTotals(),
            LoadInputs(ftpW = null, hrMaxBpm = 190, hrRestBpm = 60, sex = null),
        )

        val reserve = 90.0 / 130.0
        assertEquals(10 * reserve * 0.75 * exp(1.795 * reserve), load?.load ?: 0.0, TOLERANCE)
        assertTrue(load?.isEstimatedInputs ?: false)
    }

    @Test
    fun `no heart rate and no power means no load`() {
        assertNull(
            TrainingLoadCalculator.calculate(
                hrTrack(bpm = null, minutes = 5),
                RideTotals(),
                LoadInputs(250, 190, 60, null),
            ),
        )
        assertNull(
            TrainingLoadCalculator.calculate(
                hrTrack(bpm = 150, minutes = 5),
                RideTotals(),
                LoadInputs(null, null, 60, null),
            ),
        )
    }

    @Test
    fun `fitness, fatigue and form follow the daily formulas`() {
        val day0 = LocalDate.of(2026, 11, 1)

        val days = TrainingTrend.compute(day0, day0.plusDays(1), dayBefore = null, loadByDate = mapOf(day0 to 100.0))

        assertEquals(100.0 / 42, days[0].ctl, TOLERANCE)
        assertEquals(100.0 / 7, days[0].atl, TOLERANCE)
        assertEquals(0.0, days[0].tsb, TOLERANCE)
        assertEquals(100.0 / 42 - 100.0 / 7, days[1].tsb, TOLERANCE)
        assertEquals(days[0].ctl - days[0].ctl / 42, days[1].ctl, TOLERANCE)
    }

    @Test
    fun `heart rate zone time adds up the seconds`() {
        val zones = ZoneTime.heartRate(hrTrack(bpm = 150, minutes = 2), hrMaxBpm = 200)

        assertEquals(listOf(0L, 0L, 120L, 0L, 0L), zones)
        assertTrue(ZoneTime.heartRate(hrTrack(bpm = null, minutes = 1), 200).isEmpty())
    }

    private companion object {
        const val MS = 1_000L
        const val SECONDS_PER_MINUTE = 60
        const val TOLERANCE = 1e-6
    }
}
