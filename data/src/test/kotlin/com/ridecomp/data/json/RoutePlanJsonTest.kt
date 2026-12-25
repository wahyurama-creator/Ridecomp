package com.ridecomp.data.json

import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.planner.LegKind
import com.ridecomp.core.engine.planner.PlanPoint
import com.ridecomp.core.engine.planner.RoutePlan
import com.ridecomp.core.engine.planner.SavedLeg
import com.ridecomp.core.engine.planner.SavedPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RoutePlanJsonTest {
    private val saved = SavedPlan(
        RoutePlan(
            listOf(PlanPoint(TrailPoint(-7.0, 110.123456789012345)), PlanPoint(TrailPoint(0.1 + 0.2, 1e-7), 312.5)),
            isLoop = true,
        ),
        listOf(SavedLeg(LegKind.ROAD, 12), SavedLeg(LegKind.NO_MAP, 13)),
    )

    @Test
    fun `a plan comes back to the last digit`() {
        assertEquals(saved, RoutePlanJson.decode(RoutePlanJson.encode(saved)))
    }

    @Test
    fun `anything damaged, foreign or newer is no plan`() {
        val json = RoutePlanJson.encode(saved)
        listOf(
            null,
            "",
            "[]",
            json.dropLast(5),
            json.replace("road", "ferry"),
            json.replace("\"v\":1", "\"v\":2"),
            json.replace("110.", "910."),
        ).forEach { assertNull(RoutePlanJson.decode(it), "$it") }
    }
}
