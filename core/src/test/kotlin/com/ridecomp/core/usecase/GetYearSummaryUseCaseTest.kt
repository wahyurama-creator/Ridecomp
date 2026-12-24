package com.ridecomp.core.usecase

import com.ridecomp.core.engine.efforts.BestEffortKey
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.MonthTotals
import com.ridecomp.core.model.RideHighlight
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.YearSummary
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBestEffortRepository
import com.ridecomp.core.testing.FakeClock
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/** T22.3: "Year in Ride" recap — totals, best month and longest ride of a calendar year. */
class GetYearSummaryUseCaseTest {
    private val jakarta = ZoneId.of("Asia/Jakarta")

    private fun ms(year: Int, month: Int, day: Int, hour: Int = 12) =
        ZonedDateTime.of(year, month, day, hour, 0, 0, 0, jakarta).toInstant().toEpochMilli()

    private fun ride(id: Long, startedAtMs: Long, distanceM: Double, movingS: Long = 0, ascentM: Double = 0.0) =
        Activity(
            id = id,
            uuid = "u$id",
            name = "Ride $id",
            status = ActivityStatus.FINISHED,
            startedAtMs = startedAtMs,
            endedAtMs = startedAtMs,
            totals = RideTotals(distanceM = distanceM, movingS = movingS, ascentM = ascentM),
            lastCheckpointAtMs = startedAtMs,
        )

    @Test
    fun `only finished rides within the calendar year count, in the phone's zone`() = runTest {
        val activities = FakeActivityRepository().apply {
            put(ride(1, ms(2025, 12, 31, hour = 23), distanceM = 1_000.0)) // previous year
            put(ride(2, ms(2026, 1, 1, hour = 0), distanceM = 10_000.0, movingS = 1_000, ascentM = 50.0))
            put(ride(3, ms(2026, 6, 15), distanceM = 20_000.0, movingS = 2_000, ascentM = 100.0))
            put(ride(4, ms(2027, 1, 1, hour = 0), distanceM = 1_000.0)) // next year
            put(
                ride(5, ms(2026, 3, 1), distanceM = 5_000.0).copy(status = ActivityStatus.RECORDING),
            ) // unfinished
        }
        val efforts = FakeBestEffortRepository(activities)
        val useCase = GetYearSummaryUseCase(activities, efforts, FakeClock(ms(2026, 7, 1)), { jakarta })

        val summary = useCase(2026)

        assertEquals(2, summary.rideCount)
        assertEquals(30_000.0, summary.totalDistanceM)
        assertEquals(3_000L, summary.totalMovingS)
        assertEquals(150.0, summary.totalAscentM)
    }

    @Test
    fun `best month is the one with the most distance ridden`() = runTest {
        val activities = FakeActivityRepository().apply {
            put(ride(1, ms(2026, 1, 10), distanceM = 10_000.0, movingS = 1_000, ascentM = 50.0))
            put(ride(2, ms(2026, 3, 5), distanceM = 15_000.0, movingS = 1_500, ascentM = 80.0))
            put(ride(3, ms(2026, 3, 20), distanceM = 10_000.0, movingS = 900, ascentM = 40.0))
        }
        val efforts = FakeBestEffortRepository(activities)
        val useCase = GetYearSummaryUseCase(activities, efforts, FakeClock(ms(2026, 7, 1)), { jakarta })

        val summary = useCase(2026)

        assertEquals(MonthTotals(month = 3, distanceM = 25_000.0, movingS = 2_400, ascentM = 120.0), summary.bestMonth)
        assertEquals(mapOf(1 to 10_000.0, 3 to 25_000.0), summary.months.associate { it.month to it.distanceM })
    }

    @Test
    fun `longest ride of the year is highlighted`() = runTest {
        val activities = FakeActivityRepository().apply {
            put(ride(1, ms(2026, 1, 10), distanceM = 10_000.0))
            put(ride(2, ms(2026, 5, 5), distanceM = 42_000.0))
        }
        val efforts = FakeBestEffortRepository(activities)
        val useCase = GetYearSummaryUseCase(activities, efforts, FakeClock(ms(2026, 7, 1)), { jakarta })

        val summary = useCase(2026)

        val expected = RideHighlight(
            activityId = 2,
            name = "Ride 2",
            startedAtMs = ms(2026, 5, 5),
            distanceM = 42_000.0,
        )
        assertEquals(expected, summary.longestRide)
    }

    @Test
    fun `pr count only includes records set within the year`() = runTest {
        val activities = FakeActivityRepository().apply {
            put(ride(1, ms(2025, 12, 1), distanceM = 1_000.0))
            put(ride(2, ms(2026, 2, 1), distanceM = 1_000.0))
        }
        val efforts = FakeBestEffortRepository(activities)
        efforts.replace(1, com.ridecomp.core.model.ActivityKind.ROAD, listOf(effort(true)))
        efforts.replace(2, com.ridecomp.core.model.ActivityKind.ROAD, listOf(effort(true), effort(false)))
        val useCase = GetYearSummaryUseCase(activities, efforts, FakeClock(ms(2026, 7, 1)), { jakarta })

        val summary = useCase(2026)

        assertEquals(1, summary.prCount)
    }

    @Test
    fun `an empty year has zero totals and no highlights`() = runTest {
        val activities = FakeActivityRepository()
        val efforts = FakeBestEffortRepository(activities)
        val useCase = GetYearSummaryUseCase(activities, efforts, FakeClock(ms(2026, 7, 1)), { jakarta })

        val summary = useCase(2026)

        assertEquals(YearSummary(year = 2026), summary)
        assertNull(summary.bestMonth)
        assertNull(summary.longestRide)
    }

    @Test
    fun `the default year is the current one in the phone's zone`() = runTest {
        val activities = FakeActivityRepository()
        val efforts = FakeBestEffortRepository(activities)
        val useCase = GetYearSummaryUseCase(activities, efforts, FakeClock(ms(2026, 7, 1)), { jakarta })

        assertEquals(2026, useCase().year)
    }

    private fun effort(isPr: Boolean) = com.ridecomp.core.repository.RideEffort(
        com.ridecomp.core.engine.efforts.BestEffort(BestEffortKey.FASTEST_1_KM, 100.0, 0, 100),
        isPr,
    )
}
