package com.ridecomp.core.engine.cities

import com.ridecomp.core.config.CityConfig
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.testing.testClimb
import com.ridecomp.core.testing.testEmblem
import com.ridecomp.core.testing.testPlace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What the app refuses of a city from the network. */
class CityTest {
    private val climb = testClimb("semarang.gombel", -7.03, 110.42)
    private val place = testPlace("semarang.tugu-muda", -6.98, 110.41)
    private val city = City("semarang", "Semarang", listOf(climb, place))

    private fun refuses(spot: CitySpot) = assertNotNull(city.copy(spots = listOf(spot, place)).problem())

    @Test
    fun `a city that is right has no problem`() {
        assertNull(city.problem())
        val goal = climb.goal as SpotGoal.Climb
        assertEquals(1_000.0, goal.lengthM, absoluteTolerance = 1.0)
        assertEquals(8.0, goal.gradePercent, absoluteTolerance = 0.1)
    }

    @Test
    fun `ids belong to the city and are used once`() {
        assertNotNull(city.copy(id = "Semarang").problem())
        assertNotNull(city.copy(id = "solo").problem())
        assertNotNull(city.copy(spots = listOf(climb, climb)).problem())
        refuses(climb.copy(id = "semarang.Gombel"))
        refuses(climb.copy(id = "semarang"))
        refuses(climb.copy(id = "semarang.a.b"))
    }

    @Test
    fun `texts are one short line`() {
        assertNotNull(city.copy(name = "").problem())
        assertNotNull(city.copy(name = "x".repeat(CityConfig.MAX_NAME_CHARS + 1)).problem())
        refuses(climb.copy(name = "Gom\nbel"))
        refuses(climb.copy(title = EventText("Tanjakan Gombel", "")))
        refuses(climb.copy(area = "Candi\u202Esari"))
    }

    @Test
    fun `a city has some spots, and not too many`() {
        assertNotNull(city.copy(spots = emptyList()).problem())
        val many = (0..CityConfig.MAX_SPOTS).map { place.copy(id = "semarang.spot$it") }
        assertNotNull(city.copy(spots = many).problem())
        assertNull(city.copy(spots = many.drop(1)).problem())
    }

    @Test
    fun `a climb is a road of some length that goes up`() {
        fun climb(vararg line: TrailPoint, gainM: Double = 80.0) =
            climb.copy(goal = SpotGoal.Climb(line.toList(), gainM))
        val foot = TrailPoint(-7.03, 110.42)
        refuses(climb(foot))
        refuses(climb(foot, TrailPoint(-7.0299, 110.42)))
        refuses(climb(foot, TrailPoint(-7.53, 110.42)))
        refuses(climb(foot, TrailPoint(-91.0, 110.42)))
        refuses(climb(foot, TrailPoint(-7.02, 110.42), gainM = 0.0))
        refuses(climb(foot, TrailPoint(-7.02, 110.42), gainM = 900.0))
        refuses(climb(foot, TrailPoint(-7.02, 110.42), gainM = Double.NaN))
        refuses(climb(*Array(CityConfig.MAX_LINE_POINTS + 1) { TrailPoint(-7.03 + it * 0.0001, 110.42) }))
    }

    @Test
    fun `a place is a position with a radius that GPS can meet`() {
        fun place(latDeg: Double = -6.98, radiusM: Double = 100.0) = testPlace("semarang.x", latDeg, 110.41, radiusM)
        refuses(place(latDeg = Double.NaN))
        refuses(place(radiusM = CityConfig.MIN_RADIUS_M - 1))
        refuses(place(radiusM = CityConfig.MAX_RADIUS_M + 1))
        refuses(place(radiusM = Double.NaN))
    }

    @Test
    fun `an emblem has every colour and plain shapes`() {
        val emblem = testEmblem()
        refuses(climb.copy(emblem = emblem.copy(colors = emblem.colors - EmblemColor.INK)))
        refuses(climb.copy(emblem = emblem.copy(shapes = emptyList())))
        refuses(climb.copy(emblem = testEmblem("L10 10")))
        refuses(climb.copy(emblem = testEmblem("M10 10Lx")))
        refuses(climb.copy(emblem = testEmblem("M10 10" + "L10 10".repeat(CityConfig.MAX_PATH_CHARS))))
        refuses(climb.copy(emblem = emblem.copy(shapes = List(CityConfig.MAX_SHAPES + 1) { emblem.shapes.first() })))
        refuses(climb.copy(emblem = emblem.copy(shapes = emblem.shapes.map { it.copy(strokeWidth = 0f) })))
    }
}
