package com.ridecomp.core.engine.recording

import com.ridecomp.core.config.ReminderConfig
import com.ridecomp.core.config.WeatherConfig
import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.engine.weather.WeatherHour
import com.ridecomp.core.model.RideEventType
import com.ridecomp.core.model.RideSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val MINUTE_MS = 60_000L
private const val HOUR_MS = 60 * MINUTE_MS

/** [RainWatch] alone and inside [RideRecorder] (T26.2, D-248). */
class RainWatchTest {
    private val home = WeatherArea(-700, 11_000)
    private val far = WeatherArea(-650, 11_000)

    /** Dry hours from [fetchedAtMs] on, with likely rain in hour [rainHour]. */
    private fun forecast(fetchedAtMs: Long, rainHour: Int?) = WeatherForecast(
        home,
        fetchedAtMs,
        (0 until 24).map { i ->
            val start = fetchedAtMs + i * HOUR_MS
            WeatherHour(start, start + HOUR_MS, if (i == rainHour) 73 else 0, if (i == rainHour) 1.2 else 0.0, 3.0, 8.0)
        },
    )

    /** Rides [hours] with a look at the watch every second; returns the minutes at which it asked. */
    private fun RainWatch.askedMinutes(hours: Int, batteryPercent: Int? = 80, reply: (Long) -> WeatherForecast?) =
        (0 until hours * HOUR_MS step 1_000).mapNotNull { nowMs ->
            onTick(nowMs, home)
            areaToAsk(nowMs, home, batteryPercent)?.let {
                reply(nowMs)?.let(::onForecast)
                nowMs / MINUTE_MS
            }
        }

    @Test
    fun `a five hour ride asks five times`() {
        val asked = RainWatch(isEnabled = true).askedMinutes(hours = 5) { forecast(it, rainHour = null) }
        assertEquals(listOf(0L, 60L, 120L, 180L, 240L), asked)
    }

    @Test
    fun `without a reply it asks every quarter of an hour`() {
        assertEquals(listOf(0L, 15L, 30L, 45L), RainWatch(isEnabled = true).askedMinutes(hours = 1) { null })
    }

    @Test
    fun `switched off, on a low battery and after the alert it never asks`() {
        assertEquals(emptyList(), RainWatch(isEnabled = false).askedMinutes(hours = 2) { null })
        assertEquals(emptyList(), RainWatch(isEnabled = true).askedMinutes(hours = 2, batteryPercent = 20) { null })

        val asked = RainWatch(isEnabled = true).askedMinutes(hours = 6) { forecast(it, rainHour = 1) }
        assertEquals(listOf(0L), asked)
    }

    @Test
    fun `rain is told once, within the hour before it, and goes away by itself`() {
        val watch = RainWatch(isEnabled = true)
        watch.onForecast(forecast(0, rainHour = 3))

        val shown = (0 until 6 * HOUR_MS step 1_000).filter { watch.onTick(it, home) == RideEventType.REMINDER_RAIN }

        assertEquals(listOf(2 * HOUR_MS), shown)
        assertNull(watch.active)
    }

    @Test
    fun `an old forecast does not count far from its place, a fresh one does`() {
        val watch = RainWatch(isEnabled = true)
        watch.onForecast(forecast(0, rainHour = 2))
        assertNull(watch.onTick(WeatherConfig.FRESH_MS, far))
        assertNotNull(watch.onTick(WeatherConfig.FRESH_MS + WeatherConfig.RIDE_LOOK_MS, home))

        val other = RainWatch(isEnabled = true)
        other.onForecast(forecast(0, rainHour = 1))
        assertNotNull(other.onTick(MINUTE_MS, far))
    }

    @Test
    fun `it waits while another banner has the slot and is not repeated after a recovery`() {
        val watch = RainWatch(isEnabled = true)
        watch.onForecast(forecast(0, rainHour = 0))
        watch.onTick(0, home)
        assertEquals(true, watch.active?.rain?.isNow)
        watch.yieldSlot()
        assertNull(watch.active)
        watch.onTick(HOUR_MS, home)
        assertNotNull(watch.active)
        watch.onTick(HOUR_MS + ReminderConfig.AUTO_DISMISS_MS, home)
        assertNull(watch.active)

        val recovered = RainWatch(isEnabled = true)
        recovered.restore(hasAlreadyFired = true)
        recovered.onForecast(forecast(0, rainHour = 0))
        assertNull(recovered.onTick(0, home))
        assertNull(recovered.areaToAsk(0, home, batteryPercent = null))
    }

    @Test
    fun `the recorder asks for the rounded place only while recording, and OK ends the alert`() {
        val sim = RideSimulator(RideSettings(drinkIntervalMin = null, eatIntervalMin = null, isWeatherEnabled = true))
        sim.action(RideAction.START)
        assertNull(sim.recorder.tick(sim.nowMs).forecastArea)
        sim.action(RideAction.PAUSE)
        sim.ride(5, kmh = 0.0)
        assertNull(sim.recorder.tick(sim.nowMs).forecastArea)

        sim.action(RideAction.RESUME)
        assertEquals(home, sim.recorder.tick(sim.nowMs).forecastArea)
        assertNull(sim.recorder.tick(sim.nowMs).forecastArea)

        sim.recorder.onForecast(forecast(sim.nowMs - MINUTE_MS, rainHour = 1))
        sim.ride(1, kmh = 20.0)
        assertEquals(ReminderType.RAIN, sim.live().reminder?.type)
        sim.action(RideAction.ACK_REMINDER)
        assertNull(sim.live().reminder)
        assertTrue(sim.events.containsAll(listOf(RideEventType.REMINDER_RAIN, RideEventType.REMINDER_ACK)))
    }
}
