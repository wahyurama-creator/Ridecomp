package com.ridecomp.core.usecase

import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.elevation.TerrainClimb
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.Bike
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.testing.FakeActivityAnalysisRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBadgeRepository
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakePressureSource
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeTerrainSource
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** What happens to the badges when rides are saved, recalculated, continued and deleted. */
@OptIn(ExperimentalCoroutinesApi::class)
class BadgeUseCasesTest {
    private val dispatcher = StandardTestDispatcher()
    private val dispatchers = TestDispatcherProvider(dispatcher)
    private val activities = FakeActivityRepository()
    private val analysis = FakeActivityAnalysisRepository(activities)
    private val badges = FakeBadgeRepository(activities)
    private val logger = RecordingLogger()
    private val clock = FakeClock(at("2027-01-01T12:00"))
    private val calendar = TrainingCalendar(clock) { ZoneOffset.UTC }
    private val book = BadgeBook(badges, calendar, dispatchers)
    private val rewards = GetRideRewardsUseCase(
        ObserveBadgesUseCase(badges, FakeBikeRepository(), calendar, dispatchers),
        book,
        badges,
    )
    private val process = ProcessSavedRidesUseCase(
        AnalyzeActivitiesUseCase(
            analysis,
            ReadRideTrackUseCase(activities, dispatchers),
            emptyList(),
            AnalysisRequests(),
            logger,
            CorrectRideClimbUseCase(FakeTerrainSource(), analysis, FakePressureSource()),
        ),
        book,
        logger,
    )

    private fun at(time: String): Long = LocalDateTime.parse(time).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun ride(id: Long, time: String, km: Double = 12.0, ascentM: Double = 0.0) {
        val totals = RideTotals(distanceM = km * 1_000, ascentM = ascentM)
        activities.put(Activity(id, "u$id", "Ride", ActivityStatus.FINISHED, at(time), at(time) + 1, totals, at(time)))
    }

    private fun opened(): Map<String, Long?> = badges.stored.mapValues { it.value.openedAtMs }

    @Test
    fun `badges of rides from before the update are opened on the day they were earned`() = runTest(dispatcher) {
        ride(1, "2026-12-02T07:00", km = 5.0)
        ride(2, "2026-12-03T07:00")

        process()

        assertEquals(
            mapOf("rides:1" to at("2026-12-02T07:00"), "longest:10" to at("2026-12-03T07:00")),
            opened(),
        )
        assertEquals(
            EarnedBadge("longest:10", at("2026-12-03T07:00"), 2, at("2026-12-03T07:00")),
            badges.stored["longest:10"],
        )
    }

    @Test
    fun `a badge of a ride saved later waits to be opened`() = runTest(dispatcher) {
        process()
        ride(1, "2026-12-02T07:00")

        process()

        assertEquals(mapOf("longest:10" to null, "rides:1" to null), opened().toSortedMap().toMap())
        assertEquals(at("2026-12-02T07:00"), badges.stored["rides:1"]?.earnedAtMs)
    }

    @Test
    fun `looking again changes nothing`() = runTest(dispatcher) {
        process()
        ride(1, "2026-12-02T07:00")
        process()
        badges.stored["rides:1"] = requireNotNull(badges.stored["rides:1"]).copy(openedAtMs = 77)
        val before = badges.stored.toMap()

        process()

        assertEquals(before, badges.stored)
    }

    @Test
    fun `a first look cut off after storing still opens the badges`() = runTest(dispatcher) {
        ride(1, "2026-12-02T07:00")
        badges.beforeMark = { error("app closed") }
        assertFailsWith<IllegalStateException> {
            activities.analyzedVersions[1] = 1
            book.update()
        }

        badges.beforeMark = {}
        book.update()
        ride(2, "2026-12-03T07:00", km = 30.0)
        process()

        assertEquals(at("2026-12-02T07:00"), opened()["rides:1"])
        assertNull(opened().getValue("longest:25"))
    }

    @Test
    fun `a ride whose climb is not final yet gives nothing`() = runTest(dispatcher) {
        ride(1, "2026-12-02T07:00", ascentM = 500.0)

        book.update()
        assertEquals(emptyMap(), badges.stored)

        analysis.saveTerrainClimb(1, TerrainClimb(90.0, 90.0))
        process()
        assertEquals(null, badges.stored["ascent:132"])
        assertEquals(true, "rides:1" in badges.stored)
    }

    @Test
    fun `a badge stays when a new formula lowers the ride`() = runTest(dispatcher) {
        ride(1, "2026-12-02T07:00", ascentM = 140.0)
        process()

        ride(1, "2026-12-02T07:00", ascentM = 120.0)
        process()

        assertEquals(true, "ascent:132" in badges.stored)
    }

    @Test
    fun `a ride the rider goes on with keeps its badges`() = runTest(dispatcher) {
        ride(1, "2026-12-02T07:00")
        process()
        val before = badges.stored.toMap()

        analysis.reopen(1)
        process()
        assertEquals(before, badges.stored)

        ride(1, "2026-12-02T07:00", km = 26.0)
        process()
        assertEquals(before.keys + "longest:25", badges.stored.keys)
    }

    @Test
    fun `a deleted ride takes only the badges that needed it`() = runTest(dispatcher) {
        ride(1, "2026-12-02T07:00", km = 11.0)
        ride(2, "2026-12-03T07:00", km = 51.0, ascentM = 130.0)
        process()
        // From an older formula: the rides of today do not reach it with or without the ride.
        badges.stored["ascent:132"] = EarnedBadge("ascent:132", 1, 2, 1)

        book.deleteRide(2) { activities.delete(2) }

        assertEquals(setOf("rides:1", "longest:10", "ascent:132"), badges.stored.keys)
        assertNull(activities.get(2))
        process()
        assertEquals(setOf("rides:1", "longest:10", "ascent:132"), badges.stored.keys)
    }

    @Test
    fun `deleting while the badges are looked at leaves none of that ride behind`() = runTest(dispatcher) {
        process()
        ride(1, "2026-12-02T07:00")
        activities.analyzedVersions[1] = 1
        val gate = CompletableDeferred<Unit>()
        badges.beforeAdd = { gate.await() }
        val looking = launch { book.update() }
        runCurrent()

        val deleting = launch { book.deleteRide(1) { activities.delete(1) } }
        runCurrent()
        gate.complete(Unit)
        looking.join()
        deleting.join()

        assertEquals(emptyMap(), badges.stored)
    }

    @Test
    fun `a failing database does not stop the app`() = runTest(dispatcher) {
        ride(1, "2026-12-02T07:00")
        badges.beforeAdd = { error("disk full") }

        process()
        assertEquals(1, logger.entries.size)

        badges.beforeAdd = {}
        process()
        assertEquals(setOf("rides:1", "longest:10"), badges.stored.keys)
    }

    @Test
    fun `the badges that go with a ride are known before it is deleted`() = runTest(dispatcher) {
        ride(1, "2026-12-02T07:00")
        ride(2, "2026-12-03T07:00", km = 60.0)
        ride(3, "2027-01-01T07:00", km = 60.0)
        process()

        // The others still earn the distances and the first ride.
        assertEquals(emptyList(), book.lostWith(1).badges)
        // 72 km is not enough for the stamp at 111 km.
        assertEquals(
            setOf("stamp:sigli", "moment:new_year"),
            book.lostWith(3).badges.mapNotNull {
                it.earned?.id
            }.toSet(),
        )
        assertEquals(true, "moment:new_year" in badges.stored)
    }

    @Test
    fun `a month is lost once, with the most it reached`() = runTest(dispatcher) {
        // 300 km and 3,000 m in one ride: two of the three challenges.
        ride(1, "2026-12-02T07:00", km = 300.0, ascentM = 3_000.0)
        process()
        assertEquals(setOf("month:2026-12:1", "month:2026-12:2"), badges.stored.keys.filter { "month" in it }.toSet())

        assertEquals(
            listOf("2026-12:2"),
            book.lostWith(1).badges.filter {
                it.group == BadgeGroup.MONTH
            }.map { it.key },
        )
    }

    @Test
    fun `a badge the rider does not have is not lost`() = runTest(dispatcher) {
        ride(1, "2027-01-01T07:00")
        activities.analyzedVersions[1] = 1

        assertEquals(emptyList(), book.lostWith(1).badges)
    }

    @Test
    fun `a deleted ride says what is left of the streak`() = runTest(dispatcher) {
        ride(1, "2026-12-10T07:00")
        ride(2, "2026-12-17T07:00")
        ride(3, "2026-12-24T07:00")
        ride(4, "2026-12-31T07:00")
        ride(5, "2026-12-31T17:00")
        process()

        // Another ride of the same week keeps it.
        assertNull(book.lostWith(4).streak)
        // The week off of December is free, so the streak only loses the week.
        assertEquals(StreakLoss(from = 4, to = 3), book.lostWith(3).streak)
        activities.delete(5)
        activities.delete(3)
        assertEquals(StreakLoss(from = 3, to = 2), book.lostWith(4).streak)
        activities.delete(2)
        activities.delete(1)
        assertEquals(StreakLoss(from = 1, to = 0), book.lostWith(4).streak)
    }

    @Test
    fun `what a saved ride brings is known once its badges are`() = runTest(dispatcher) {
        process()
        ride(1, "2026-12-30T07:00", km = 7.0)
        val found = async { rewards(1) }
        runCurrent()
        assertEquals(false, found.isCompleted)

        process()

        val got = found.await()
        assertEquals(listOf("rides:1"), got.badges.map { it.group.id(it.key) })
        assertEquals(1, got.streak?.streak?.weeks)
        assertEquals("10", got.almostThere?.slot?.key)
        assertEquals(false, got.isEmpty)
    }

    @Test
    fun `the streak comes once a week, with the first ride that counts`() = runTest(dispatcher) {
        process()
        ride(1, "2026-12-29T07:00", km = 0.5)
        ride(2, "2026-12-30T07:00")
        ride(3, "2026-12-31T07:00")
        process()

        assertNull(rewards(1).streak)
        assertNull(rewards(3).streak)
        val streak = requireNotNull(rewards(2).streak)

        MarkStreakShownUseCase(badges)(streak.monday)
        assertNull(rewards(2).streak)
        clock.advanceBy(4 * 24 * 60 * 60 * 1_000L)
        ride(4, "2027-01-05T07:00")
        process()
        assertEquals(2, rewards(4).streak?.streak?.weeks)
    }

    @Test
    fun `an opened badge does not come back, one left closed waits`() = runTest(dispatcher) {
        process()
        ride(1, "2026-12-30T07:00", km = 12.0)
        process()
        val open = OpenBadgesUseCase(badges, clock)

        open(rewards(1).badges.filter { it.group == BadgeGroup.RIDES })

        assertEquals(mapOf("rides:1" to clock.nowMs(), "longest:10" to null), opened())
        assertEquals(listOf("longest:10"), rewards(null).badges.map { it.group.id(it.key) })
        assertNull(rewards(null).streak)
        clock.advanceBy(1)
        open(rewards(null).badges + BadgeSlot(BadgeGroup.RIDES, "1"))
        assertEquals(clock.nowMs() - 1, opened()["rides:1"])
        assertEquals(emptyList(), rewards(1).badges)
    }

    @Test
    fun `badges from before the update are told of once`() = runTest(dispatcher) {
        ride(1, "2026-12-02T07:00")
        assertEquals(false, badges.observeIsSummaryDue().first())
        process()
        assertEquals(true, badges.observeIsSummaryDue().first())
        process()
        assertEquals(true, badges.observeIsSummaryDue().first())

        MarkBadgeSummaryShownUseCase(badges)()
        ride(2, "2026-12-03T07:00", km = 30.0)
        process()

        assertEquals(false, badges.observeIsSummaryDue().first())
    }

    @Test
    fun `badges from before wait until the ride is over`() = runTest(dispatcher) {
        val rides = FakeRideController()
        val isDue = ObserveBadgeSummaryDueUseCase(badges, rides)
        ride(1, "2026-12-02T07:00")
        process()
        assertEquals(true, isDue().first())

        rides.live.value = LiveRide(status = RideStatus.RECORDING)

        assertEquals(false, isDue().first())
    }

    @Test
    fun `a new rider is told of no badges from before`() = runTest(dispatcher) {
        process()
        ride(1, "2026-12-02T07:00")
        process()

        assertEquals(false, badges.observeIsSummaryDue().first())
    }

    @Test
    fun `the collection follows the rides and the badges`() = runTest(dispatcher) {
        val observe = ObserveBadgesUseCase(
            badges,
            FakeBikeRepository(listOf(Bike(id = 1, name = "Strattos", profileId = 1))),
            TrainingCalendar(FakeClock(at("2026-12-02T12:00"))) { ZoneOffset.UTC },
            dispatchers,
        )
        ride(1, "2026-12-02T07:00")
        process()

        val page = observe().first()

        assertEquals(setOf("longest:10", "rides:1"), page.earned.map { it.group.id(it.key) }.toSet())
        assertEquals("Ride", page.earned.first().earned?.rideName)
        assertEquals(1, page.streak.streak.weeks)
        assertEquals("Strattos", page.bikeNames["1"])
    }
}
