package com.ridecomp.core.engine.sensors

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val FIRST = "AA:01"
private const val SECOND = "BB:02"
private const val WHEEL_M = 2.0

/** Two devices of the same kind, dropouts and wrong values (T38.3). */
class SeveralSensorsTest {
    private val fusion = SensorFusion(wheelCircumferenceM = WHEEL_M)

    /** One notification a second with [perSecond] revolutions, counted from the device's own [offset]. */
    private fun wheel(second: Int, perSecond: Int, offset: Long, address: String) = SensorReading.SpeedCadence(
        CscMeasurement(RevolutionData(offset + second * perSecond, second * TICKS, TICKS), null),
        second * MS,
        address,
    )

    private fun crank(second: Int, perSecond: Int, offset: Long, address: String) = SensorReading.SpeedCadence(
        CscMeasurement(null, RevolutionData(offset + second * perSecond, second * TICKS, TICKS)),
        second * MS,
        address,
    )

    private fun power(watts: Int, atMs: Long, address: String? = FIRST) =
        SensorReading.Power(PowerMeasurement(watts, null, null, null), atMs, address)

    private fun link(isConnected: Boolean, atMs: Long, address: String, kind: SensorKind = SensorKind.POWER) =
        SensorReading.Connection(kind, isConnected, atMs, address)

    @Test
    fun `two cadence sensors keep their own counters and the first one is used`() {
        for (second in 0..5) {
            fusion.onReading(crank(second, perSecond = 1, offset = 100, FIRST))
            fusion.onReading(crank(second, perSecond = 2, offset = 40_000, SECOND))
        }

        assertEquals(60, fusion.snapshot(5 * MS).cadenceRpm)
    }

    @Test
    fun `the second wheel sensor takes over while the first is away`() {
        for (second in 0..20) {
            if (second !in 5..15) fusion.onReading(wheel(second, perSecond = 4, offset = 100, FIRST))
            fusion.onReading(wheel(second, perSecond = 3, offset = 900_000, SECOND))
            when (second) {
                5 -> fusion.onReading(link(false, second * MS, FIRST, SensorKind.SPEED_CADENCE))
                15 -> fusion.onReading(link(true, second * MS, FIRST, SensorKind.SPEED_CADENCE))
            }
            val expected = if (second in 5..16) 6.0 else 8.0
            if (second > 0) assertEquals(expected, fusion.snapshot(second * MS).wheelSpeedMps, "second $second")
        }
    }

    @Test
    fun `one of two sensors lost is warned about while the other still gives values`() {
        val kind = SensorKind.SPEED_CADENCE
        fusion.onReading(link(true, 0, FIRST, kind))
        fusion.onReading(link(true, 0, SECOND, kind))
        fusion.onReading(link(false, 1_000, FIRST, kind))
        // The other one connects again after a short loss of its own: the first is still away.
        fusion.onReading(link(true, 2_000, SECOND, kind))

        val snapshot = fusion.snapshot(2_000)
        assertEquals(listOf(SensorAlert(kind, SensorAlertType.LOST)), snapshot.alerts())
        assertTrue(assertNotNull(snapshot.states[kind]).isConnected)

        fusion.onReading(link(true, 3_000, FIRST, kind))
        assertTrue(fusion.snapshot(3_000).alerts().isEmpty())
    }

    @Test
    fun `the lowest battery of two sensors is the one warned about`() {
        listOf(FIRST to 9, SECOND to 80).forEach { (address, percent) ->
            fusion.onReading(link(true, 0, address))
            fusion.onReading(SensorReading.Battery(SensorKind.POWER, percent, 0, address))
        }

        assertEquals(
            listOf(SensorAlert(SensorKind.POWER, SensorAlertType.LOW_BATTERY, batteryPercent = 9)),
            fusion.snapshot(0).alerts(),
        )
    }

    @Test
    fun `a connected power meter that went silent at 0 W means coasting`() {
        fusion.onReading(link(true, 0, FIRST))
        fusion.onReading(power(0, 1_000))

        assertEquals(0, fusion.snapshot(60_000).powerW)
    }

    @Test
    fun `a power meter that went silent while pushing is a lost signal`() {
        fusion.onReading(link(true, 0, FIRST))
        fusion.onReading(power(200, 1_000))

        assertEquals(200, fusion.snapshot(4_000).powerW)
        assertNull(fusion.snapshot(5_000).powerW)
    }

    @Test
    fun `a disconnected power meter has no value, not 0 W`() {
        fusion.onReading(link(true, 0, FIRST))
        fusion.onReading(power(0, 1_000))
        fusion.onReading(link(false, 2_000, FIRST))

        assertNull(fusion.snapshot(6_000).powerW)
        assertTrue(fusion.snapshot(6_000).hasPowerMeter)

        // Back, but the 0 W is from before the loss.
        fusion.onReading(link(true, 7_000, FIRST))
        assertNull(fusion.snapshot(7_000).powerW)
    }

    @Test
    fun `a value of the second power meter wins over the silence of the first`() {
        fusion.onReading(power(0, 1_000, FIRST))
        fusion.onReading(power(210, 10_000, SECOND))

        assertEquals(210, fusion.snapshot(10_000).powerW)
    }

    @Test
    fun `off the skin counts once the sensor has reported contact`() {
        fun heartRate(bpm: Int, hasContact: Boolean?, atMs: Long) =
            fusion.onReading(SensorReading.HeartRate(HeartRateMeasurement(bpm, emptyList(), hasContact), atMs, FIRST))

        // A cheap strap that never sets the flag right stays usable.
        heartRate(140, hasContact = false, atMs = 0)
        assertEquals(140, fusion.snapshot(0).heartRateBpm)

        heartRate(142, hasContact = true, atMs = 1_000)
        heartRate(170, hasContact = false, atMs = 2_000)
        assertNull(fusion.snapshot(2_000).heartRateBpm)

        heartRate(141, hasContact = true, atMs = 3_000)
        assertEquals(141, fusion.snapshot(3_000).heartRateBpm)
    }

    @Test
    fun `an impossible cadence or wheel speed never reaches the ride`() {
        // 10 revolutions in a second: 600 rpm, 20 m/s; then 40: 80 m/s.
        fusion.onReading(crank(0, perSecond = 10, offset = 0, FIRST))
        fusion.onReading(crank(1, perSecond = 10, offset = 0, FIRST))
        fusion.onReading(wheel(0, perSecond = 40, offset = 0, SECOND))
        fusion.onReading(wheel(1, perSecond = 40, offset = 0, SECOND))

        assertNull(fusion.snapshot(1_000).cadenceRpm)
        assertNull(fusion.snapshot(1_000).wheelSpeedMps)
    }

    private companion object {
        const val MS = 1_000L
        const val TICKS = 1_024
    }
}
