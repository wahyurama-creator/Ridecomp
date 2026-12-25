package com.ridecomp.core.engine.planner

import com.ridecomp.core.engine.wayback.Town
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The numbers are the cases of docs/phase/phase31-route-builder/PHASE-PLAN.md. */
class RoutePlanTest {
    private fun at(eastM: Int, southM: Int = 0) = PlanPoint(Town.at(eastM.toDouble(), southM.toDouble()))

    private val a = at(0)
    private val b = at(500)
    private val c = at(1000)
    private val d = at(1500)
    private val line = RoutePlan(listOf(a, b, c))
    private val loop = line.closed()

    @Test
    fun `6 - a double tap is one point`() {
        assertEquals(line, line.add(at(1004)))
        assertEquals(line, line.insert(1, at(3)))
        assertEquals(line, line.insert(1, at(497)))
        // Back at the start is not a double tap, on a loop it is.
        assertEquals(4, line.add(at(0)).points.size)
        assertEquals(loop, loop.add(at(0)))
    }

    @Test
    fun `8 - no more than 100 points`() {
        val full = (0 until 150).fold(RoutePlan()) { plan, i -> plan.add(at(i * 100)) }

        assertEquals(100, full.points.size)
        assertTrue(full.isFull)
        assertEquals(full, full.insert(1, at(50)))
        assertFalse(full.remove(3).isFull)
    }

    @Test
    fun `10, 11 - any point can be removed`() {
        assertEquals(listOf(a, c), line.remove(1).points)
        assertEquals(listOf(b, c), line.remove(0).points)
        assertEquals(listOf(a, b), line.remove(2).points)
        assertEquals(line, line.remove(3))
        assertEquals(line, line.remove(-1))
    }

    @Test
    fun `12 - down to nothing`() {
        assertEquals(RoutePlan(), line.remove(0).remove(0).remove(0))
        assertEquals(RoutePlan(), RoutePlan().remove(0))
    }

    @Test
    fun `10 - there and back without the far end is one point`() {
        assertEquals(listOf(a), RoutePlan(listOf(a, b, at(2))).remove(1).points)
        assertEquals(listOf(a, d), RoutePlan(listOf(a, b, at(2), d)).remove(1).points)
        // On a loop the neighbours may be the last and the first point.
        assertEquals(RoutePlan(listOf(a, b), isLoop = true), RoutePlan(listOf(a, b, at(2), c), isLoop = true).remove(3))
    }

    @Test
    fun `13 - a point moves, but not onto its neighbour`() {
        assertEquals(listOf(a, d, c), line.move(1, d).points)
        assertEquals(listOf(a, at(505), c), line.move(1, at(505)).points)
        assertEquals(line, line.move(1, at(995)))
        assertEquals(line, line.move(5, d))
        assertEquals(loop, loop.move(2, at(2)))
        assertEquals(listOf(d), RoutePlan(listOf(a)).move(0, d).points)
    }

    @Test
    fun `17 - a loop ends where it starts`() {
        assertTrue(loop.isLoop)
        assertEquals(listOf(a, b, c, d), loop.add(d).points)
        assertEquals(line, loop.opened())
        // A last tap at the start is the way home itself.
        assertEquals(loop, line.add(at(3)).closed())
        assertEquals(RoutePlan(listOf(a)), RoutePlan(listOf(a)).closed())
    }

    @Test
    fun `18 - a loop without its first point starts at the second`() {
        assertEquals(RoutePlan(listOf(b, c), isLoop = true), loop.remove(0))
        assertEquals(RoutePlan(listOf(c), isLoop = false), loop.remove(0).remove(0))
    }

    @Test
    fun `19 - the other way round, a loop from the same start`() {
        assertEquals(listOf(c, b, a), line.reversed().points)
        assertEquals(RoutePlan(listOf(a, c, b), isLoop = true), loop.reversed())
        assertEquals(RoutePlan(), RoutePlan().reversed())
    }

    @Test
    fun `20, 21 - every change can be undone, up to 50 steps`() {
        val history = PlanHistory(line).edit { it.remove(0) }.edit { it.closed() }.edit { RoutePlan() }
        assertEquals(RoutePlan(listOf(b, c), isLoop = true), history.undo().plan)
        assertEquals(line, history.undo().undo().undo().plan)
        assertFalse(history.undo().undo().undo().canUndo)
        assertEquals(line, history.undo().undo().undo().undo().plan)
        // Nothing changed, so nothing to undo.
        assertFalse(PlanHistory(line).edit { it.add(c) }.canUndo)

        var long = (0 until 60).fold(PlanHistory()) { all, i -> all.edit { it.add(at(i * 100)) } }
        while (long.canUndo) long = long.undo()
        assertEquals(10, long.plan.points.size)
    }
}
