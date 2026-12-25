package com.ridecomp.feature.ride

import com.ridecomp.core.engine.ghost.GhostPhase
import com.ridecomp.core.engine.ghost.GhostStatus
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.model.GhostLead
import com.ridecomp.feature.ride.model.deltaText
import com.ridecomp.feature.ride.model.gap
import com.ridecomp.feature.ride.model.lead
import com.ridecomp.feature.ride.model.shownGapM
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GhostViewTest {
    private val formatter = UnitFormatter(UnitSystem.METRIC, Locale.US)

    private fun status(phase: GhostPhase, deltaMs: Long?, gapM: Double? = null) =
        GhostStatus(activityId = 1, startedAtMs = 0, phase = phase, deltaMs = deltaMs, gapM = gapM)

    @Test
    fun `ahead, behind and level within a second`() {
        val ahead = status(GhostPhase.RACING, -12_300)
        assertEquals(GhostLead.AHEAD, ahead.lead())
        assertEquals(formatter.signedDuration(-12_300), ahead.deltaText(formatter))
        val behind = status(GhostPhase.FINISHED, 24_000)
        assertEquals(GhostLead.BEHIND, behind.lead())
        assertEquals("+0:24", behind.deltaText(formatter))
        val level = status(GhostPhase.RACING, -999)
        assertEquals(GhostLead.LEVEL, level.lead())
        assertEquals("0:00", level.deltaText(formatter))
    }

    @Test
    fun `nothing is compared before the route or off it`() {
        listOf(status(GhostPhase.WAITING, null), status(GhostPhase.OFF_ROUTE, -12_000, gapM = -90.0)).forEach {
            assertNull(it.lead())
            assertNull(it.shownGapM())
            assertEquals(UnitFormatter.NO_VALUE, it.deltaText(formatter))
        }
    }

    @Test
    fun `the gap is in meters up to a kilometer and gone side by side`() {
        assertEquals("90 m", formatter.gap(-90.0))
        assertEquals("1.20 km", formatter.gap(1_200.0))
        assertEquals(-90.0, status(GhostPhase.RACING, 0, gapM = -90.0).shownGapM())
        assertNull(status(GhostPhase.RACING, 0, gapM = 0.4).shownGapM())
    }
}
