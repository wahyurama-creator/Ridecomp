package com.ridecomp.core.engine.sensors

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScanResultsTest {
    private fun found(address: String, rssiDbm: Int) =
        DiscoveredSensor(address, name = null, kinds = setOf(SensorKind.HEART_RATE), rssiDbm = rssiDbm)

    private fun List<DiscoveredSensor>.heard(vararg results: DiscoveredSensor, maxSize: Int = 20) =
        results.fold(this) { list, result -> list.withScanResult(result, emptySet(), maxSize) }

    @Test
    fun `a sensor keeps its place while signals change, a new one goes to the bottom`() {
        val list = emptyList<DiscoveredSensor>().heard(
            found("A", -80),
            found("B", -60),
            found("A", -50),
            found("C", -40),
        )

        assertEquals(listOf("A" to -50, "B" to -60, "C" to -40), list.map { it.address to it.rssiDbm })
    }

    @Test
    fun `paired devices are left out`() {
        val list = emptyList<DiscoveredSensor>().withScanResult(found("A", -40), pairedAddresses = setOf("A"))

        assertTrue(list.isEmpty())
    }

    @Test
    fun `in a full list a stronger sensor takes the place of the weakest, the others do not move`() {
        val full = emptyList<DiscoveredSensor>().heard(found("A", -50), found("B", -90), found("C", -60), maxSize = 3)

        assertEquals(listOf("A", "D", "C"), full.heard(found("D", -55), maxSize = 3).map { it.address })
        assertEquals(listOf("A", "B", "C"), full.heard(found("E", -95), maxSize = 3).map { it.address })
    }

    @Test
    fun `only names that more than one device carries need a code`() {
        assertEquals(setOf("HRM-Dual"), sharedNames(listOf("HRM-Dual", "KICKR", "HRM-Dual")))
        assertEquals(setOf<String?>(null), sharedNames(listOf(null, "KICKR", null)))
        assertEquals("4F2A", shortSensorCode("C0:11:22:33:4f:2a"))
    }

    @Test
    fun `battery is low only below the threshold`() {
        val sensor = SavedSensor("A", "HRM", setOf(SensorKind.HEART_RATE))

        assertFalse(sensor.isBatteryLow)
        assertFalse(sensor.copy(lastBatteryPercent = SensorLimits.LOW_BATTERY_PERCENT).isBatteryLow)
        assertTrue(sensor.copy(lastBatteryPercent = SensorLimits.LOW_BATTERY_PERCENT - 1).isBatteryLow)
    }
}
