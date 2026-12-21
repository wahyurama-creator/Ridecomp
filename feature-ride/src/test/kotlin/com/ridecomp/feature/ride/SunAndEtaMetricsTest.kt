package com.ridecomp.feature.ride

import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.route.RouteProgress
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.model.RideMetric
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class SunAndEtaMetricsTest {
    private val format = UnitFormatter(unitSystem = com.ridecomp.core.model.UnitSystem.METRIC)
    private val zone = ZoneId.of("Asia/Jakarta")

    @Test
    fun `sunset shows no value without a GPS fix`() {
        val live = LiveRide(latDeg = null, lonDeg = null)
        assertEquals(UnitFormatter.NO_VALUE, RideMetric.SUNSET.value(live, format, zone))
    }

    @Test
    fun `sunset shows a clock time with a GPS fix`() {
        val nowMs = ZonedDateTime.of(2026, 7, 15, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val live = LiveRide(nowMs = nowMs, latDeg = -6.2088, lonDeg = 106.8456)
        val text = RideMetric.SUNSET.value(live, format, zone)
        assertEquals(true, Regex("""\d{2}:\d{2}""").matches(text))
    }

    @Test
    fun `arrival eta shows no value without an active route`() {
        val live = LiveRide(route = null)
        assertEquals(UnitFormatter.NO_VALUE, RideMetric.ARRIVAL_ETA.value(live, format, zone))
    }

    @Test
    fun `arrival eta is now plus the route's remaining time`() {
        val nowMs = ZonedDateTime.of(2026, 7, 15, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val route = RouteProgress(
            distanceAlongM = 0.0,
            distanceRemainingM = 10_000.0,
            distanceFromRouteM = 0.0,
            isOffRoute = false,
            etaMs = 2 * 60 * 60 * 1000L,
            remainingAscentM = null,
        )
        val live = LiveRide(nowMs = nowMs, route = route)
        assertEquals("12:00", RideMetric.ARRIVAL_ETA.value(live, format, zone))
    }

    @Test
    fun `arrival eta shows no value when the route has no eta yet`() {
        val route = RouteProgress(
            distanceAlongM = 0.0,
            distanceRemainingM = 10_000.0,
            distanceFromRouteM = 0.0,
            isOffRoute = false,
            etaMs = null,
            remainingAscentM = null,
        )
        val live = LiveRide(route = route)
        assertEquals(UnitFormatter.NO_VALUE, RideMetric.ARRIVAL_ETA.value(live, format, zone))
    }
}
