package com.ridecomp.core.usecase

import app.cash.turbine.test
import com.ridecomp.core.config.CityConfig
import com.ridecomp.core.engine.cities.City
import com.ridecomp.core.engine.cities.SpotGoal
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.testing.FakeOfflineMapRepository
import com.ridecomp.core.testing.FakeRouteRepository
import com.ridecomp.core.testing.testClimb
import com.ridecomp.core.testing.testPlace
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** The list of cities and the badges of their spots (T39.10): a climb and a place 3 km from each other. */
@OptIn(ExperimentalCoroutinesApi::class)
class CityUseCasesTest : BadgeTestBase() {
    private val gombel = testClimb("semarang.gombel", LAT, LON)
    private val tugu = testPlace("semarang.tugu", LAT, LON + 3 * KM)
    private val kreo = testPlace("semarang.kreo", LAT, LON + 6 * KM)
    private val semarang = City("semarang", "Semarang", listOf(gombel, tugu))
    private val solo = City("solo", "Solo", listOf(testPlace("solo.manahan", LAT + 1, LON + 1)))
    private val requests = AnalysisRequests()
    private val check = CheckCitiesUseCase(cities.book, requests, rides, dispatchers, logger)

    private val planSpotRoute = PlanSpotRouteUseCase(
        cities.book,
        GetPlannerStartUseCase(activities, FakeRouteRepository(), FakeOfflineMapRepository()),
    )

    @BeforeTest
    fun setUp() {
        badges.isMarked = true
    }

    /** A ride from [from] to [to] km east of the climb's foot, which goes up the climb when [isUp]. */
    private fun rideAlong(id: Long, time: String, from: Double, to: Double = from, isUp: Boolean = false) {
        ride(id, time)
        val path = (0..100).map { 0.0 to from + (to - from) * it / 100 } +
            if (isUp) (0..120).map { it / 100.0 to to } else emptyList()
        activities.samples[id] = path.mapIndexed { i, (north, east) ->
            RideSample(at(time) + i * 1_000L, LAT + north * KM, LON + east * KM, distanceM = i * 10.0)
        }.toMutableList()
    }

    private fun up(id: Long, time: String) = rideAlong(id, time, from = -0.5, to = 0.0, isUp = true)
    private fun past(id: Long, time: String, km: Double = 3.0) = rideAlong(id, time, from = km)

    private fun earned() = badges.stored.keys.filter { it.startsWith("spot:") || it.startsWith("city:") }

    @Test
    fun `the site is asked once a week, and a new list wakes the work on the rides`() = runTest(dispatcher) {
        val woken = async { requests.flow.first() }
        runCurrent()
        cities.publish(semarang)
        check()
        runCurrent()
        assertTrue(woken.isCompleted)
        assertEquals(listOf(semarang), cities.book.cities())

        clock.setWallClock(at("2027-01-08T11:59"))
        check()
        assertEquals(1, cities.site.asked.size)
        clock.setWallClock(at("2027-01-08T12:00"))
        check()
        assertEquals(2, cities.site.asked.size)
    }

    @Test
    fun `the same list wakes nothing, and an hour passes after a failure`() = runTest(dispatcher) {
        val woken = async { requests.flow.first() }
        cities.put(semarang)
        cities.site.content[CityConfig.LIST_PATH] = cities.files.content.getValue(CityConfig.LIST_FILE)
        check()
        runCurrent()
        assertTrue(woken.isActive)
        woken.cancel()

        cities.site.content.clear()
        clock.setWallClock(at("2027-01-09T12:00"))
        check()
        clock.setWallClock(at("2027-01-09T12:59"))
        check()
        assertEquals(2, cities.site.asked.size)
        clock.setWallClock(at("2027-01-09T13:00"))
        check()
        assertEquals(3, cities.site.asked.size)
        assertEquals(listOf(semarang), cities.book.cities())
    }

    @Test
    fun `an older or unreadable list changes nothing`() = runTest(dispatcher) {
        cities.publish(semarang, serial = 5)
        check()
        clock.setWallClock(at("2027-02-01T12:00"))
        cities.publish(solo, serial = 4)
        check()
        assertEquals(listOf(semarang), cities.book.cities())

        clock.setWallClock(at("2027-03-01T12:00"))
        cities.site.content[CityConfig.LIST_PATH] = byteArrayOf(1)
        check()
        assertEquals(listOf(semarang), cities.book.cities())
    }

    @Test
    fun `nothing is asked during a ride or while events are off`() = runTest(dispatcher) {
        cities.publish(semarang)
        rides.live.value = LiveRide(status = RideStatus.RECORDING)
        check()
        rides.live.value = LiveRide()
        events.settings.isOn.value = false
        check()

        assertEquals(emptyList(), cities.site.asked)
        assertNull(cities.book.cities())
    }

    @Test
    fun `a ride up the climb brings its badge, the last spot also that of the city`() = runTest(dispatcher) {
        cities.put(semarang, solo)
        up(1, "2027-01-02T07:00")
        process()
        assertEquals(listOf("spot:semarang.gombel"), earned())
        val badge = badges.stored.getValue("spot:semarang.gombel")
        assertEquals(EventText("Tanjakan semarang.gombel", "semarang.gombel climb"), badge.title)
        assertEquals(1, badge.rideId)
        assertNull(badge.openedAtMs)

        past(2, "2027-01-03T07:00")
        process()
        assertEquals(listOf("spot:semarang.gombel", "spot:semarang.tugu", "city:semarang"), earned())
        assertEquals(2, badges.stored.getValue("city:semarang").rideId)
        assertEquals(EventText("Semarang", "Semarang"), badges.stored.getValue("city:semarang").title)
    }

    @Test
    fun `old rides are looked at when the list comes, the first one that was there gets the badge`() =
        runTest(dispatcher) {
            past(2, "2026-05-02T07:00")
            past(1, "2026-05-01T07:00")
            up(3, "2026-05-03T07:00")
            process()
            assertEquals(emptyList(), earned())

            cities.put(semarang)
            process()

            assertEquals(3, earned().size)
            assertEquals(1, badges.stored.getValue("spot:semarang.tugu").rideId)
            assertEquals(3, badges.stored.getValue("city:semarang").rideId)
        }

    @Test
    fun `a track is read again only for a new spot near it`() = runTest(dispatcher) {
        cities.put(semarang)
        past(1, "2026-05-01T07:00")
        rideAlong(2, "2026-05-02T07:00", from = 6.0)
        rideAlong(3, "2026-05-03T07:00", from = 50.0)
        process()
        // The analysis reads each once; of the spots only ride 1 is near one.
        assertEquals(listOf(1L, 1L, 2L, 3L), activities.sampleReads.sorted())
        activities.sampleReads.clear()

        process()
        cities.put(semarang, solo)
        process()
        assertEquals(emptyList(), activities.sampleReads)

        cities.put(semarang.copy(spots = semarang.spots + kreo), solo)
        process()
        assertEquals(listOf(2L), activities.sampleReads)
        assertTrue("spot:semarang.kreo" in earned())
    }

    @Test
    fun `a finished city stays finished when it gets another spot`() = runTest(dispatcher) {
        cities.put(semarang)
        up(1, "2027-01-02T07:00")
        past(2, "2027-01-03T07:00")
        process()

        cities.put(semarang.copy(spots = semarang.spots + kreo))
        process()

        assertEquals(3, earned().size)
        assertEquals(1, earned().count { it == "city:semarang" })
    }

    @Test
    fun `a deleted ride takes its badges along unless another ride was there too`() = runTest(dispatcher) {
        cities.put(semarang)
        up(1, "2027-01-02T07:00")
        past(2, "2027-01-03T07:00")
        past(3, "2027-01-04T07:00")
        process()

        book.deleteRide(2) { activities.delete(2) }
        assertEquals(3, earned().size)

        book.deleteRide(3) { activities.delete(3) }
        assertEquals(listOf("spot:semarang.gombel"), earned())
    }

    @Test
    fun `without the list, as after restoring a backup, badges and visits stay`() = runTest(dispatcher) {
        cities.put(semarang)
        up(1, "2027-01-02T07:00")
        process()
        val visits = cities.repository.stored.toMap()

        cities.files.content.clear()
        process()

        assertEquals(visits, cities.repository.stored)
        assertEquals(listOf("spot:semarang.gombel"), earned())
    }

    @Test
    fun `a new ride makes the look at old rides wait`() = runTest(dispatcher) {
        cities.put(semarang)
        (1L..5L).forEach { past(it, "2026-05-0${it}T07:00") }
        activities.onSampleRead = { id ->
            // The analysis reads first; the second read of a ride is for its spots.
            if (id == 4L && activities.sampleReads.count { it == 4L } == 2) {
                rides.live.value = LiveRide(status = RideStatus.RECORDING)
            }
        }
        process()
        assertEquals(setOf(5L, 4L), cities.repository.stored.keys)
        assertEquals(emptyList(), earned())

        rides.live.value = LiveRide()
        process()
        assertEquals(setOf(1L, 2L, 3L, 4L, 5L), cities.repository.stored.keys)
        assertEquals(1, badges.stored.getValue("spot:semarang.tugu").rideId)
    }

    @Test
    fun `a ride whose track cannot be read does not hold up the others`() = runTest(dispatcher) {
        cities.put(semarang)
        past(1, "2026-05-01T07:00")
        past(2, "2026-05-02T07:00")
        activities.onSampleRead = { id ->
            if (id == 2L && activities.sampleReads.count { it == 2L } > 1) error("unreadable")
        }
        process()

        assertEquals(1, badges.stored.getValue("spot:semarang.tugu").rideId)
        assertEquals(emptySet(), cities.repository.stored.getValue(2).spots)
    }

    @Test
    fun `the other badges do not wait for the look at old rides`() = runTest(dispatcher) {
        cities.put(semarang)
        past(1, "2026-05-01T07:00")
        past(2, "2027-01-02T07:00")
        val looked = mutableListOf<Set<Long>>()
        badges.beforeAdd = { looked += cities.repository.stored.keys.toSet() }

        process()

        assertEquals(listOf(setOf(2L), setOf(1L, 2L)), looked)
        assertEquals(1, badges.stored.getValue("spot:semarang.tugu").rideId)
    }

    @Test
    fun `the badge of a new ride is there when its badges are known`() = runTest(dispatcher) {
        cities.put(semarang)
        past(1, "2026-05-01T07:00")
        process()
        up(2, "2027-01-02T07:00")
        val whenKnown = async {
            book.awaitLookedAt(2)
            earned()
        }

        process()

        assertEquals(listOf("spot:semarang.tugu", "spot:semarang.gombel", "city:semarang"), whenKnown.await())
    }

    @Test
    fun `a ride without GPS is looked at once`() = runTest(dispatcher) {
        cities.put(semarang)
        ride(1, "2027-01-02T07:00")
        process()

        assertEquals(emptySet(), cities.repository.stored.getValue(1).spots)
        assertNull(cities.repository.stored.getValue(1).bounds)
    }

    @Test
    fun `the cities follow a new list`() = runTest(dispatcher) {
        cities.publish(semarang)
        cities.book.observe().test {
            assertEquals(emptyList(), awaitItem())
            check()
            assertEquals(listOf(semarang), awaitItem())
        }
    }

    @Test
    fun `the sheet before deleting a ride names the badges of a city`() = runTest(dispatcher) {
        cities.put(solo, semarang.copy(spots = listOf(gombel)))
        up(1, "2027-01-02T07:00")
        process()

        val lost = book.lostWith(1).badges.map { it.group.id(it.key) }

        assertEquals(listOf("spot:semarang.gombel", "city:semarang"), lost.filter { it.contains("semarang") })
    }

    @Test
    fun `the collection has the cities of the list`() = runTest(dispatcher) {
        cities.put(semarang)
        up(1, "2027-01-02T07:00")
        process()

        assertEquals(1, rewards(1).badges.single { it.key == "semarang.gombel" }.place?.earned)
    }

    @Test
    fun `a route to a climb starts where the last ride began and goes up its road`() = runTest(dispatcher) {
        val bend = TrailPoint(LAT + 0.4 / 111, LON + 0.001)
        val line = (gombel.goal as SpotGoal.Climb).line
        // Of its bends the one nearest to halfway is on the route.
        val low = TrailPoint(LAT + 0.1 / 111, LON)
        val high = TrailPoint(LAT + 0.9 / 111, LON)
        val goal = SpotGoal.Climb(listOf(line.first(), low, bend, high, line.last()), gainM = 80.0)
        cities.put(semarang.copy(spots = listOf(gombel.copy(goal = goal), tugu)))
        past(1, "2027-01-02T07:00", km = 5.0)

        val route = planSpotRoute("semarang.gombel")

        assertEquals(listOf(TrailPoint(LAT, LON + 5 * KM), line.first(), bend, line.last()), route?.points())
        assertEquals(true, route?.hasStart)
    }

    @Test
    fun `a route to a place ends on a road within its circle`() = runTest(dispatcher) {
        cities.put(semarang.copy(spots = listOf(testPlace("semarang.simpang", LAT, LON, radiusM = 170.0))))
        past(1, "2027-01-02T07:00", km = 5.0)

        val route = planSpotRoute("semarang.simpang")

        assertEquals(listOf(TrailPoint(LAT, LON + 5 * KM), TrailPoint(LAT, LON)), route?.points())
        assertEquals(170.0, route?.plan?.points?.last()?.snapM)
    }

    @Test
    fun `a ride that began too far away or nowhere is no start`() = runTest(dispatcher) {
        cities.put(semarang)
        assertEquals(false, planSpotRoute("semarang.tugu")?.hasStart)

        past(1, "2027-01-02T07:00", km = 40.0)
        val route = planSpotRoute("semarang.tugu")

        assertEquals(listOf(TrailPoint(LAT, LON + 3 * KM)), route?.points())
        assertEquals(false, route?.hasStart)
    }

    @Test
    fun `a spot that is not on the list has no route`() = runTest(dispatcher) {
        assertNull(planSpotRoute("semarang.tugu"))
        cities.put(solo)
        assertNull(planSpotRoute("semarang.tugu"))
    }

    private fun SpotRoute.points() = plan.points.map { it.tap }

    private companion object {
        /** On the equator a degree is as long both ways. */
        const val LAT = 0.0
        const val LON = 110.0
        const val KM = 1.0 / 111.195
    }
}
