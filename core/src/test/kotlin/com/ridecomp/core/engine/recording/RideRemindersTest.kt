package com.ridecomp.core.engine.recording

import com.ridecomp.core.engine.sun.SunCalculator
import com.ridecomp.core.model.RideEventType
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** [RideReminders] combining the scheduled drink/eat reminders with the one-shot light alert (T21.3). */
class RideRemindersTest {
    private val lat = 0.0
    private val lon = 0.0

    // Just past the lead time (well within it), so the light alert is due as soon as it is evaluated.
    private val lightDueMs = requireNotNull(
        SunCalculator.sunsetUtc(lat, lon, LocalDate.of(2026, 3, 20))?.toInstant()?.toEpochMilli(),
    )

    @Test
    fun `a scheduled reminder owns the banner, the light alert waits its turn`() {
        val reminders = RideReminders(
            intervalsMin = mapOf(ReminderType.DRINK to 1, ReminderType.EAT to null),
            isLightReminderEnabled = true,
            lightReminderMinutesBefore = 30,
        )

        // Drink is already due (60_000 ms of moving time); the light alert's own condition is true too
        // (right at sunset), but it must not even be evaluated while drink owns the slot.
        val firstEvent = reminders.onTick(nowMs = lightDueMs, movingMs = 70_000, latDeg = lat, lonDeg = lon)
        assertEquals(RideEventType.REMINDER_DRINK, firstEvent)
        assertEquals(ReminderType.DRINK, reminders.active?.type)

        assertTrue(reminders.acknowledge(movingMs = 70_000))
        assertNull(reminders.active)

        // Only now, with nothing scheduled, does the light alert get its turn and fire exactly once.
        val secondEvent = reminders.onTick(nowMs = lightDueMs + 1_000, movingMs = 70_001, latDeg = lat, lonDeg = lon)
        assertEquals(RideEventType.REMINDER_LIGHT, secondEvent)
        assertEquals(ReminderType.LIGHT, reminders.active?.type)

        assertTrue(reminders.acknowledge(movingMs = 70_001))
        assertNull(reminders.active)

        // It never comes back, even though its condition is still true and nothing is scheduled.
        assertNull(reminders.onTick(nowMs = lightDueMs + 2_000, movingMs = 70_002, latDeg = lat, lonDeg = lon))
    }

    @Test
    fun `acknowledging the light alert does not touch an unrelated later drink reminder`() {
        val reminders = RideReminders(
            intervalsMin = mapOf(ReminderType.DRINK to 1, ReminderType.EAT to null),
            isLightReminderEnabled = true,
            lightReminderMinutesBefore = 30,
        )
        // Light fires first (drink not due yet).
        reminders.onTick(nowMs = lightDueMs, movingMs = 0, latDeg = lat, lonDeg = lon)
        assertEquals(ReminderType.LIGHT, reminders.active?.type)
        assertTrue(reminders.acknowledge(movingMs = 0))

        // Drink becomes due later; acknowledging it must still work normally.
        val event = reminders.onTick(nowMs = lightDueMs + 60_000, movingMs = 60_000, latDeg = lat, lonDeg = lon)
        assertEquals(RideEventType.REMINDER_DRINK, event)
        assertTrue(reminders.acknowledge(movingMs = 60_000))
        assertNull(reminders.active)
    }

    @Test
    fun `a light alert pre-empted before it was seen reappears once the slot frees up, without a new event`() {
        val reminders = RideReminders(
            intervalsMin = mapOf(ReminderType.DRINK to 1, ReminderType.EAT to null),
            isLightReminderEnabled = true,
            lightReminderMinutesBefore = 30,
        )
        // Light fires first.
        val firstEvent = reminders.onTick(nowMs = lightDueMs, movingMs = 0, latDeg = lat, lonDeg = lon)
        assertEquals(RideEventType.REMINDER_LIGHT, firstEvent)
        assertEquals(ReminderType.LIGHT, reminders.active?.type)

        // Drink becomes due immediately after and takes over the slot before the rider saw the light alert.
        val event = reminders.onTick(nowMs = lightDueMs + 1_000, movingMs = 60_000, latDeg = lat, lonDeg = lon)
        assertEquals(RideEventType.REMINDER_DRINK, event)
        assertEquals(ReminderType.DRINK, reminders.active?.type)

        reminders.snooze(movingMs = 60_000)
        assertNull(reminders.active)

        // The light alert is not lost: it reappears once nothing else owns the slot, but without logging
        // REMINDER_LIGHT a second time (it was already shown once, just not seen).
        assertNull(reminders.onTick(nowMs = lightDueMs + 2_000, movingMs = 60_001, latDeg = lat, lonDeg = lon))
        assertEquals(ReminderType.LIGHT, reminders.active?.type)
    }

    @Test
    fun `restore seeds the light alert as already fired, from a recovered ride's past events`() {
        val reminders = RideReminders(
            intervalsMin = mapOf(ReminderType.DRINK to null, ReminderType.EAT to null),
            isLightReminderEnabled = true,
            lightReminderMinutesBefore = 30,
        )
        reminders.restore(movingMs = 0, logged = setOf(RideEventType.REMINDER_LIGHT))

        assertNull(reminders.onTick(nowMs = lightDueMs, movingMs = 0, latDeg = lat, lonDeg = lon))
        assertNull(reminders.active)
    }

    @Test
    fun `light alert stays off when disabled, even past sunset`() {
        val reminders = RideReminders(intervalsMin = mapOf(ReminderType.DRINK to null, ReminderType.EAT to null))
        assertNull(reminders.onTick(nowMs = lightDueMs, movingMs = 0, latDeg = lat, lonDeg = lon))
        assertFalse(reminders.acknowledge(movingMs = 0))
    }
}
