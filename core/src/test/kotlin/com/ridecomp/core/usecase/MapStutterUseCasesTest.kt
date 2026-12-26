package com.ridecomp.core.usecase

import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.engine.map.MapStutter
import com.ridecomp.core.engine.map.MapStutterOffer
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeSettingsRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class MapStutterUseCasesTest {
    private val settings = FakeSettingsRepository()
    private val rides = FakeRideController()
    private val shown = MutableStateFlow(listOf(MapDetail.FULL))
    private val observeOffer = ObserveMapStutterOfferUseCase(settings, rides, OfferedOnce())
    private val report = ReportMapStutterUseCase(settings)
    private val setDetail = SetMapDetailUseCase(settings)

    private suspend fun offer() = observeOffer(shown).first()

    @Test
    fun `a stuttering map offers the lighter level until the rider answers`() = runTest {
        assertNull(offer())

        report(MapDetail.FULL)
        assertEquals(MapStutterOffer(MapDetail.FULL, MapDetail.LIGHT), offer())

        KeepMapDetailUseCase(settings)(MapDetail.FULL)
        assertNull(offer())
        report(MapDetail.FULL)
        assertNull(offer())
        assertEquals(setOf(MapDetail.FULL), ObserveMapStutterUseCase(settings)().first().seen)
    }

    @Test
    fun `changing the level answers the offer, turns automatic off and is what the next map reads`() = runTest {
        shown.value = listOf(MapDetail.LIGHT)
        report(MapDetail.LIGHT)

        setDetail(MapDetailChoice.of(MapDetail.OFF))

        assertNull(offer())
        assertEquals(MapDetailChoice.OFF, settings.getRideSettings().mapDetail)
    }

    @Test
    fun `automatic keeps the answer only when it gives the level it was about`() = runTest {
        val kept = MapStutter(setOf(MapDetail.LIGHT), kept = MapDetail.LIGHT)

        settings.mapStutter.value = kept
        setDetail(MapDetailChoice.AUTO, MapDetail.LIGHT)
        assertEquals(kept, settings.mapStutter.value)

        setDetail(MapDetailChoice.AUTO, MapDetail.OFF)
        assertNull(settings.mapStutter.value.kept)
        assertEquals(MapDetailChoice.AUTO, settings.getRideSettings().mapDetail)
    }

    @Test
    fun `nothing is offered during a ride, and what stuttered then is offered after it`() = runTest {
        RideStatus.entries.filter { it != RideStatus.IDLE }.forEach { status ->
            rides.live.value = LiveRide(status = status)
            report(MapDetail.FULL)
            assertNull(offer(), "$status")
        }

        rides.live.value = LiveRide()
        assertEquals(MapStutterOffer(MapDetail.FULL, MapDetail.LIGHT), offer())
    }

    @Test
    fun `the offer waits for a map of the level that stuttered`() = runTest {
        report(MapDetail.FULL)

        shown.value = emptyList()
        assertNull(offer())
        shown.value = listOf(MapDetail.LIGHT)
        assertNull(offer())
        shown.value = listOf(MapDetail.LIGHT, MapDetail.FULL)
        assertEquals(MapDetail.LIGHT, offer()?.to)
    }
}
