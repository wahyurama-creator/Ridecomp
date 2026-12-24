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
            request(nowMs, home, batteryPercent)?.takeIf { it.mayFetch }?.let {
                reply(nowMs)?.let { forecast -> onForecast(forecast, nowMs) }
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

        val shown = (0 until 6 * HOUR_MS step 1_000).filter { nowMs ->
            val hoursToRain = 3 - (nowMs / HOUR_MS).toInt()
            if (nowMs % HOUR_MS == 0L) watch.onForecast(forecast(nowMs, hoursToRain), nowMs)
            watch.onTick(nowMs, home) == RideEventType.REMINDER_RAIN
        }

        assertEquals(listOf(2 * HOUR_MS), shown)
        assertNull(watch.active)
    }

    @Test
    fun `an old forecast counts only near its place and when there is no newer one`() {
        val old = WeatherConfig.FRESH_MS
        val watch = RainWatch(isEnabled = true)
        watch.onForecast(forecast(0, rainHour = 2), nowMs = 0)
        assertNull(watch.onTick(old, home))

        watch.onForecast(forecast(0, rainHour = 2), nowMs = old)
        assertNull(watch.onTick(old, far))
        assertNotNull(watch.onTick(old + WeatherConfig.RIDE_LOOK_MS, home))

        val other = RainWatch(isEnabled = true)
        other.onForecast(forecast(0, rainHour = 1), nowMs = 0)
        assertNotNull(other.onTick(MINUTE_MS, far))
    }

    @Test
    fun `on a low battery the forecast in hand still counts after an hour`() {
        val watch = RainWatch(isEnabled = true)
        val stored = forecast(0, rainHour = 3)
        val shown = (0 until 4 * HOUR_MS step 1_000).filter { nowMs ->
            watch.request(nowMs, home, batteryPercent = 20)?.let {
                assertEquals(false, it.mayFetch)
                watch.onForecast(stored, nowMs)
            }
            watch.onTick(nowMs, home) == RideEventType.REMINDER_RAIN
        }
        assertEquals(listOf(2 * HOUR_MS), shown)
    }

    @Test
    fun `a forecast from before the ride is replaced as soon as it is an hour old`() {
        val watch = RainWatch(isEnabled = true)
        val start = HOUR_MS - MINUTE_MS
        assertNotNull(watch.request(start, home, batteryPercent = 80))
        watch.onForecast(forecast(0, rainHour = null), nowMs = start)
        assertNull(watch.request(HOUR_MS - 1_000, home, batteryPercent = 80))
        assertNotNull(watch.request(HOUR_MS, home, batteryPercent = 80))
        assertNull(watch.request(HOUR_MS + 1_000, home, batteryPercent = 80))
    }

    @Test
    fun `an hour of rain that is almost over does not take the alert`() {
        val watch = RainWatch(isEnabled = true)
        watch.onForecast(forecast(0, rainHour = 0), nowMs = 0)
        assertNull(watch.onTick(HOUR_MS - 2 * MINUTE_MS, home))

        watch.onForecast(forecast(HOUR_MS, rainHour = 1), nowMs = HOUR_MS)
        assertEquals(false, watch.also { it.onTick(HOUR_MS, home) }.active?.rain?.isNow)
    }

    @Test
    fun `a clock set back does not stop it`() {
        val watch = RainWatch(isEnabled = true)
        val wrong = 3 * HOUR_MS
        assertNotNull(watch.request(wrong, home, batteryPercent = 80))
        assertNull(watch.onTick(wrong, home))

        assertNotNull(watch.request(MINUTE_MS, home, batteryPercent = 80))
        watch.onTick(wrong, home)
        watch.onForecast(forecast(0, rainHour = 0), nowMs = MINUTE_MS)
        assertNotNull(watch.onTick(MINUTE_MS, home))
    }

    @Test
    fun `on a break nothing is told, back on the bike it is`() {
        val sim = RideSimulator(RideSettings(drinkIntervalMin = null, eatIntervalMin = null, isWeatherEnabled = true))
        sim.action(RideAction.START)
        sim.ride(2, kmh = 20.0)
        sim.action(RideAction.PAUSE)
        sim.recorder.onForecast(forecast(sim.nowMs, rainHour = 0), sim.nowMs)
        sim.ride(5, kmh = 0.0)
        assertNull(sim.live().reminder)

        sim.action(RideAction.RESUME)
        sim.ride(1, kmh = 20.0)
        assertEquals(ReminderType.RAIN, sim.live().reminder?.type)
    }

    @Test
    fun `it waits while another banner has the slot and is not repeated after a recovery`() {
        val watch = RainWatch(isEnabled = true)
        watch.onForecast(forecast(0, rainHour = 0), nowMs = 0)
        watch.onTick(0, home)
        assertEquals(true, watch.active?.rain?.isNow)
        watch.yieldSlot()
        assertNull(watch.active)
        watch.onTick(MINUTE_MS, home)
        assertNotNull(watch.active)
        watch.onTick(MINUTE_MS + ReminderConfig.AUTO_DISMISS_MS, home)
        assertNull(watch.active)

        val recovered = RainWatch(isEnabled = true)
        recovered.restore(hasAlreadyFired = true)
        recovered.onForecast(forecast(0, rainHour = 0), nowMs = 0)
        assertNull(recovered.onTick(0, home))
        assertNull(recovered.request(0, home, batteryPercent = null))
    }

    @Test
    fun `a stop keeps the alert on screen until the rider has gone on for a while`() {
        val sim = RideSimulator(RideSettings(drinkIntervalMin = null, eatIntervalMin = null, isWeatherEnabled = true))
        sim.action(RideAction.START)
        sim.ride(2, kmh = 20.0)
        sim.recorder.onForecast(forecast(sim.nowMs, rainHour = 0), sim.nowMs)
        sim.ride(1, kmh = 20.0)
        sim.action(RideAction.PAUSE)
        val shown = sim.live().reminder
        sim.ride(60, kmh = 0.0)
        assertEquals(ReminderType.RAIN, shown?.type)
        assertEquals(shown, sim.live().reminder, "a changing reminder keeps the screen from dimming")

        sim.action(RideAction.RESUME)
        sim.ride(5, kmh = 20.0)
        assertEquals(ReminderType.RAIN, sim.live().reminder?.type)
        sim.ride(10, kmh = 20.0)
        assertNull(sim.live().reminder)
        assertEquals(1, sim.events.count { it == RideEventType.REMINDER_RAIN })
    }

    @Test
    fun `a break longer than the hour told about drops the alert, and later rain is told`() {
        val watch = RainWatch(isEnabled = true)
        watch.onForecast(forecast(0, rainHour = 1), nowMs = 0)
        watch.onTick(0, home)
        assertEquals(false, watch.active?.rain?.isNow)
        watch.hold(HOUR_MS)
        assertEquals(true, watch.active?.rain?.isNow)
        watch.hold(2 * HOUR_MS)
        assertNull(watch.active)

        assertNotNull(watch.request(2 * HOUR_MS, home, batteryPercent = 80))
        watch.onForecast(forecast(2 * HOUR_MS, rainHour = 1), nowMs = 2 * HOUR_MS)
        assertNotNull(watch.onTick(2 * HOUR_MS, home))
    }

    @Test
    fun `a second tap on another banner does not dismiss the alert behind it`() {
        val watch = RainWatch(isEnabled = true)
        watch.onForecast(forecast(0, rainHour = 0), nowMs = 0)
        watch.onTick(0, home)
        watch.yieldSlot()
        assertEquals(false, watch.acknowledge())
        watch.onTick(1_000, home)
        assertNotNull(watch.active)
        assertEquals(true, watch.acknowledge())
        assertNull(watch.active)
    }

    @Test
    fun `the recorder asks for the rounded place only while recording, and OK ends the alert`() {
        val sim = RideSimulator(RideSettings(drinkIntervalMin = null, eatIntervalMin = null, isWeatherEnabled = true))
        sim.action(RideAction.START)
        assertNull(sim.recorder.tick(sim.nowMs).forecastRequest)
        sim.action(RideAction.PAUSE)
        sim.ride(5, kmh = 0.0)
        assertNull(sim.recorder.tick(sim.nowMs).forecastRequest)

        sim.action(RideAction.RESUME)
        assertEquals(ForecastRequest(home, mayFetch = true), sim.recorder.tick(sim.nowMs).forecastRequest)
        assertNull(sim.recorder.tick(sim.nowMs).forecastRequest)

        sim.recorder.onForecast(forecast(sim.nowMs - MINUTE_MS, rainHour = 1), sim.nowMs)
        sim.ride(1, kmh = 20.0)
        assertEquals(ReminderType.RAIN, sim.live().reminder?.type)
        sim.action(RideAction.ACK_REMINDER)
        assertNull(sim.live().reminder)
        assertTrue(sim.events.containsAll(listOf(RideEventType.REMINDER_RAIN, RideEventType.REMINDER_ACK)))
    }
}
