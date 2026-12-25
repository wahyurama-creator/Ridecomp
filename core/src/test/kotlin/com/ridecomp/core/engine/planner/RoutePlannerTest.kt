package com.ridecomp.core.engine.planner

import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.wayback.TestRoad
import com.ridecomp.core.engine.wayback.Town
import com.ridecomp.core.testing.FakeRoadTileSource
import com.ridecomp.core.testing.TestDispatcherProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

/** The block of [LegFinderTest]; the numbers are the cases of PHASE-PLAN.md. */
@OptIn(ExperimentalCoroutinesApi::class)
class RoutePlannerTest {
    private val block = Town.tiles(
        TestRoad(500 to 500, 1500 to 500),
        TestRoad(500 to 1500, 1500 to 1500),
        TestRoad(500 to 500, 500 to 1500),
        TestRoad(1500 to 500, 1500 to 1500),
    )
    private val roads = FakeRoadTileSource(block)
    private val a = at(700, 510)
    private val b = at(1200, 490)
    private val c = at(1490, 900)

    private fun at(eastM: Int, southM: Int) = PlanPoint(place(eastM, southM))

    private fun place(eastM: Int, southM: Int): TrailPoint = Town.at(eastM.toDouble(), southM.toDouble())

    private fun TestScope.planner() =
        RoutePlanner(LegFinder(roads, TestDispatcherProvider(UnconfinedTestDispatcher(testScheduler))))

    private suspend fun RoutePlanner.found(plan: RoutePlan): PlannedRoute {
        searches(plan)
        return now(plan)
    }

    /** How many searches a plan still needs. */
    private suspend fun RoutePlanner.searches(plan: RoutePlan): Int {
        var count = 0
        while (findNext(plan)) count++
        return count
    }

    @Test
    fun `7 - points show at once, the line follows, and an old answer never replaces a new one`() = runTest {
        val planner = planner()
        val first = RoutePlan(listOf(a, b))
        assertEquals(listOf(a.tap, b.tap), planner.now(first).places)
        assertEquals(listOf(null), planner.now(first).legs)
        assertFalse(planner.now(first).canSave)

        // Half found, then edited: the answer for the old plan arrives, the new plan still finds its own.
        planner.findNext(first)
        val edited = first.move(1, c)
        val route = planner.found(edited)
        planner.found(first)
        assertEquals(route, planner.now(edited))
        assertEquals(1_200.0, route.distanceM, 8.0)
        assertTrue(route.canSave)
    }

    @Test
    fun `13, 20 - only the legs beside an edit are searched, undo needs none`() = runTest {
        val planner = planner()
        val d = at(1000, 1500)
        val history = PlanHistory(RoutePlan(listOf(a, b, c, d)))
        // Four places, three legs.
        assertEquals(7, planner.searches(history.plan))

        val moved = history.edit { it.move(3, at(700, 1500)) }
        assertEquals(2, planner.searches(moved.plan))
        assertEquals(0, planner.searches(moved.undo().plan))
        assertEquals(1, planner.searches(history.edit { it.remove(1) }.plan))
    }

    @Test
    fun `12 - one point or none has no line`() = runTest {
        for (plan in listOf(RoutePlan(), RoutePlan(listOf(a)))) {
            val route = planner().found(plan)
            assertEquals(emptyList(), route.line())
            assertFalse(route.canSave)
        }
    }

    @Test
    fun `17 - a loop ends at its start, without double points`() = runTest {
        val route = planner().found(RoutePlan(listOf(a, b, c)).closed())
        val line = route.line()

        assertEquals(3, route.legs.size)
        assertEquals(route.places.first(), line.first())
        assertEquals(line.first(), line.last())
        assertTrue(line.zipWithNext().none { (p, q) -> p == q })
        assertEquals(2_400.0, route.distanceM, 15.0)
    }

    @Test
    fun `15 - a point wins over the line, the line over the ground`() = runTest {
        val route = planner().found(RoutePlan(listOf(a, b, c)))

        assertEquals(TapTarget.Point(1), route.targetAt(place(1190, 520), 50.0))
        val line = assertIs<TapTarget.Line>(route.targetAt(place(1000, 520), 50.0))
        assertEquals(1, line.insertAt)
        assertEquals(place(1000, 500).latDeg, line.at.latDeg, 0.00002)
        assertEquals(2, assertIs<TapTarget.Line>(route.targetAt(place(1480, 700), 50.0)).insertAt)
        assertEquals(TapTarget.Ground, route.targetAt(place(1000, 800), 50.0))
        assertEquals(TapTarget.Ground, PlannedRoute(emptyList(), emptyList()).targetAt(place(1000, 800), 50.0))
    }

    @Test
    fun `15 - the line can be tapped while it is still searched, on a loop also the way home`() = runTest {
        val route = planner().now(RoutePlan(listOf(at(500, 500), at(1500, 500), at(1500, 1500))).closed())

        assertEquals(3, assertIs<TapTarget.Line>(route.targetAt(place(1000, 1000), 50.0)).insertAt)
    }

    @Test
    fun `16 - on a road ridden twice the first pass counts`() = runTest {
        val route = planner().found(RoutePlan(listOf(a, c, at(720, 500))))

        assertEquals(1, assertIs<TapTarget.Line>(route.targetAt(place(1000, 505), 50.0)).insertAt)
    }

    @Test
    fun `22 - after the map is there the straight lines follow the road`() = runTest {
        roads.tiles = null
        val planner = planner()
        val plan = RoutePlan(listOf(a, c))
        assertEquals(LegKind.NO_MAP, planner.found(plan).legs.single()?.kind)

        roads.tiles = block
        planner.retryStraight()
        assertNull(planner.now(plan).legs.single())
        assertEquals(LegKind.ROAD, planner.found(plan).legs.single()?.kind)
    }

    @Test
    fun `24, 35 - without its map a saved line stays, only what is edited turns straight`() = runTest {
        val before = planner().found(RoutePlan(listOf(a, b, c)))
        roads.tiles = null
        val planner = planner()
        val plan = RoutePlan(before.places.map { PlanPoint(it) })
        planner.restore(plan, before.legs.filterNotNull())
        assertEquals(before, planner.found(plan))

        planner.retryStraight()
        assertEquals(before, planner.found(plan))
        val edited = planner.found(plan.move(2, at(1490, 1200)))
        assertEquals(listOf(LegKind.ROAD, LegKind.NO_MAP), edited.legs.map { it?.kind })
    }

    @Test
    fun `8 - a full plan is found completely, a line over the limit cannot be saved`() = runTest {
        val zigzag = (0 until 100).fold(RoutePlan()) { plan, i ->
            plan.add(
                at(
                    600 + i * 8,
                    if (i % 2 ==
                        0
                    ) {
                        500
                    } else {
                        1500
                    },
                ),
            )
        }
        assertEquals(100, zigzag.points.size)
        assertTrue(planner().found(zigzag).canSave)

        val endless = RouteLeg(List(50_001) { place(it, 0) }, 1_000.0, LegKind.ROAD)
        assertFalse(PlannedRoute(listOf(a.tap, b.tap), listOf(endless)).canSave)
    }
}
