package com.ridecomp.core.usecase

import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.testing.FakeActivityAnalysisRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBadgeRepository
import com.ridecomp.core.testing.FakeBikeRepository
import com.ridecomp.core.testing.FakeCities
import com.ridecomp.core.testing.FakeCityRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeEvents
import com.ridecomp.core.testing.FakePressureSource
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeStreakReminderScheduler
import com.ridecomp.core.testing.FakeTerrainSource
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher

/** Rides and their badges with fakes behind them. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class BadgeTestBase {
    protected val dispatcher = StandardTestDispatcher()
    protected val dispatchers = TestDispatcherProvider(dispatcher)
    protected val activities = FakeActivityRepository()
    protected val analysis = FakeActivityAnalysisRepository(activities)
    protected val badges = FakeBadgeRepository(activities)
    protected val logger = RecordingLogger()
    protected val clock = FakeClock(at("2027-01-01T12:00"))
    protected val calendar = TrainingCalendar(clock) { ZoneOffset.UTC }
    protected val events = FakeEvents(calendar)
    protected val observeEvents = ObserveEventsUseCase(events.book, calendar, dispatchers)
    protected val cities = FakeCities(calendar, FakeCityRepository(activities), events.settings)
    protected val rides = FakeRideController()
    protected val book = BadgeBook(badges, events.book, cities.book, calendar, dispatchers)
    protected val observeBadges =
        ObserveBadgesUseCase(badges, FakeBikeRepository(), observeEvents, cities.book, calendar, dispatchers)
    protected val rewards = GetRideRewardsUseCase(observeBadges, book, badges)
    protected val scheduler = FakeStreakReminderScheduler()
    protected val weekStreak = GetWeekStreakUseCase(activities, calendar, dispatchers)
    protected val rearm = RearmStreakReminderUseCase(badges, weekStreak, calendar, scheduler)
    private val readTrack = ReadRideTrackUseCase(activities, dispatchers)
    protected val process = ProcessSavedRidesUseCase(
        AnalyzeActivitiesUseCase(
            analysis,
            readTrack,
            emptyList(),
            AnalysisRequests(),
            logger,
            CorrectRideClimbUseCase(FakeTerrainSource(), analysis, FakePressureSource()),
        ),
        FindRideSpotsUseCase(cities.book, cities.repository, readTrack, rides, dispatchers, logger),
        book,
        rearm,
        logger,
    )

    protected fun at(time: String): Long = LocalDateTime.parse(time).toInstant(ZoneOffset.UTC).toEpochMilli()

    protected fun ride(id: Long, time: String, km: Double = 12.0, ascentM: Double = 0.0) {
        val totals = RideTotals(distanceM = km * 1_000, ascentM = ascentM)
        activities.put(Activity(id, "u$id", "Ride", ActivityStatus.FINISHED, at(time), at(time) + 1, totals, at(time)))
    }

    protected fun opened(): Map<String, Long?> = badges.stored.mapValues { it.value.openedAtMs }
}
