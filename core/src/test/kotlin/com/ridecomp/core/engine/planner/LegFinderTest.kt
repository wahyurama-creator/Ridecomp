package com.ridecomp.core.engine.planner

import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.wayback.TestRoad
import com.ridecomp.core.engine.wayback.Town
import com.ridecomp.core.testing.FakeRoadTileSource
import com.ridecomp.core.testing.TestDispatcherProvider
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

/** A block of 1000 × 1000 m: corners (500, 500) to (1500, 1500), south is down. */
@OptIn(ExperimentalCoroutinesApi::class)
class LegFinderTest {
    private val north = TestRoad(500 to 500, 1500 to 500)
    private val south = TestRoad(500 to 1500, 1500 to 1500)
    private val west = TestRoad(500 to 500, 500 to 1500)
    private val east = TestRoad(1500 to 500, 1500 to 1500)
    private val nearM = PlannerConfig.MIN_TO_ROAD_M

    private fun TestScope.finder(source: FakeRoadTileSource) =
        LegFinder(source, TestDispatcherProvider(UnconfinedTestDispatcher(testScheduler)))

    private fun TestScope.finder(vararg roads: TestRoad) = finder(FakeRoadTileSource(Town.tiles(*roads)))

    private suspend fun LegFinder.legBetween(from: Pair<Double, Double>, to: Pair<Double, Double>) = leg(
        place(Town.at(from.first, from.second), nearM),
        place(Town.at(to.first, to.second), nearM),
    )

    private fun assertNear(expected: TrailPoint, actual: TrailPoint) {
        assertTrue(abs(expected.latDeg - actual.latDeg) < 0.00002, "$actual, not $expected")
        assertTrue(abs(expected.lonDeg - actual.lonDeg) < 0.00002, "$actual, not $expected")
    }

    @Test
    fun `a tap near a road lands on it, a tap far from roads stays`() = runTest {
        val finder = finder(north, west)

        assertNear(Town.at(800.0, 500.0), finder.place(Town.at(800.0, 540.0), nearM))
        assertEquals(Town.at(800.0, 700.0), finder.place(Town.at(800.0, 700.0), nearM))
        assertNear(Town.at(800.0, 500.0), finder.place(Town.at(800.0, 700.0), maxM = 250.0))
    }

    @Test
    fun `a bit of road that leads nowhere is passed over`() = runTest {
        val alley = TestRoad(780 to 520, 820 to 520)

        assertNear(Town.at(800.0, 500.0), finder(north, west, alley).place(Town.at(800.0, 525.0), nearM))
    }

    @Test
    fun `the shortest way round the block is found`() = runTest {
        val leg = finder(north, east, south, west).legBetween(700.0 to 500.0, 500.0 to 900.0)

        assertEquals(LegKind.ROAD, leg.kind)
        assertEquals(600.0, leg.distanceM, 4.0)
        assertNear(Town.at(700.0, 500.0), leg.points.first())
        assertNear(Town.at(500.0, 900.0), leg.points.last())
    }

    @Test
    fun `two places on one road are joined along it, a one-way road only its way`() = runTest {
        assertEquals(400.0, finder(north, west).legBetween(700.0 to 500.0, 1100.0 to 500.0).distanceM, 3.0)

        val oneWay = TestRoad(500 to 500, 1500 to 500, tags = mapOf("oneway" to "yes"))
        val finder = finder(oneWay, east, south, west)
        assertEquals(400.0, finder.legBetween(700.0 to 500.0, 1100.0 to 500.0).distanceM, 3.0)
        // Against the arrow: all the way round.
        assertEquals(3_600.0, finder.legBetween(1100.0 to 500.0, 700.0 to 500.0).distanceM, 15.0)
    }

    @Test
    fun `without a road between them the places are joined straight, with the reason`() = runTest {
        // Two roads that never meet: a river between them.
        val split = finder(north, south).legBetween(700.0 to 500.0, 700.0 to 1500.0)
        assertEquals(LegKind.NO_WAY, split.kind)
        assertEquals(2, split.points.size)
        assertEquals(1_000.0, split.distanceM, 5.0)

        assertEquals(LegKind.OFF_ROAD, finder(north, west).legBetween(700.0 to 500.0, 1000.0 to 1000.0).kind)
        assertEquals(LegKind.NO_MAP, finder(FakeRoadTileSource()).legBetween(700.0 to 500.0, 900.0 to 500.0).kind)
        assertEquals(LegKind.TOO_FAR, finder(north, west).legBetween(700.0 to 500.0, 30_000.0 to 500.0).kind)
    }

    @Test
    fun `more roads than the phone can hold count as too far apart`() = runTest {
        val ladder = Town.tile(*Array(40) { TestRoad(*Array(1_500) { i -> (i + 1) to it * 20 + i % 2 * 5 }) })
        // The same crowded tile everywhere.
        val finder = finder(FakeRoadTileSource { _, _ -> ladder })

        assertEquals(LegKind.TOO_FAR, finder.leg(Town.at(700.0, 500.0), Town.at(5_000.0, 500.0)).kind)
    }

    @Test
    fun `a damaged map gives a straight line instead of failing`() = runTest {
        val broken = finder(FakeRoadTileSource { _, _ -> ByteArray(50) { 0x55 } })

        assertEquals(LegKind.NO_MAP, broken.legBetween(700.0 to 500.0, 900.0 to 500.0).kind)
    }

    @Test
    fun `the roads are read once while the taps stay in the area`() = runTest {
        val source = FakeRoadTileSource(Town.tiles(north, east, south, west))
        val finder = finder(source)
        repeat(3) { finder.legBetween(700.0 to 500.0, 1100.0 to 500.0) }
        assertEquals(1, source.reads)

        finder.release()
        finder.legBetween(700.0 to 500.0, 1100.0 to 500.0)
        assertEquals(2, source.reads)
    }
}
