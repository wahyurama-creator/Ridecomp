package com.ridecomp.core.usecase

import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.elevation.TerrainClimb
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.testing.FakeActivityAnalysisRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBadgeRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakePressureSource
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
    private val book = BadgeBook(badges, TrainingCalendar(FakeClock()) { ZoneOffset.UTC }, dispatchers)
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
}
