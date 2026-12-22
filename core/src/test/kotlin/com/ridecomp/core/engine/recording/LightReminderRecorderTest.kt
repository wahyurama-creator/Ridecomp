package com.ridecomp.core.engine.recording

import com.ridecomp.core.model.RideEventType
import com.ridecomp.core.model.RideSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** [RideRecorder] driving [LightReminderGate] end to end, through GPS fixes (T21.3). */
class LightReminderRecorderTest {
    @Test
    fun `light reminder fires once near sunset and can be acknowledged`() {
        val sim = RideSimulator(
            RideSettings(
                drinkIntervalMin = null,
                eatIntervalMin = null,
                isLightReminderEnabled = true,
                lightReminderMinutesBefore = 700,
            ),
        )
        sim.action(RideAction.START)
        sim.ride(1, kmh = 20.0)

        assertNotNull(sim.live().reminder)
        assertEquals(ReminderType.LIGHT, sim.live().reminder?.type)
        sim.action(RideAction.ACK_REMINDER)
        assertNull(sim.live().reminder)
        assertTrue(sim.events.containsAll(listOf(RideEventType.REMINDER_LIGHT, RideEventType.REMINDER_ACK)))

        // It does not come back once dismissed, even though the condition is still true.
        sim.ride(5, kmh = 20.0)
        assertNull(sim.live().reminder)
    }

    @Test
    fun `light reminder stays off when disabled`() {
        val sim = RideSimulator(RideSettings(drinkIntervalMin = null, eatIntervalMin = null))
        sim.action(RideAction.START)
        sim.ride(5, kmh = 20.0)

        assertNull(sim.live().reminder)
        assertFalse(sim.events.contains(RideEventType.REMINDER_LIGHT))
    }
}
