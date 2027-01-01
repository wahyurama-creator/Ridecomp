package com.ridecomp.data.repository

import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.badges.Mission
import com.ridecomp.core.engine.badges.MissionDone
import com.ridecomp.core.engine.badges.MissionKind
import com.ridecomp.core.engine.badges.MissionLog
import com.ridecomp.core.engine.badges.PickedMission
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.data.db.DbNames
import com.ridecomp.data.db.RideCompDatabase
import com.ridecomp.data.db.entity.ActivityEntity
import com.ridecomp.data.db.entity.TrackPointEntity
import java.time.LocalDate
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.measureTimedValue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Badges on real SQLite (T39.2). */
@RunWith(AndroidJUnit4::class)
class BadgeRepositoryTest {
    private lateinit var db: RideCompDatabase
    private lateinit var badges: BadgeRepositoryImpl

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), RideCompDatabase::class.java)
            .build()
        badges = BadgeRepositoryImpl(db.badgeDao(), db.settingsDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun ride(
        startedAt: Long,
        status: String = DbNames.ActivityStatus.FINISHED,
        analysisVersion: Int = 5,
        bikeId: Long? = null,
    ): Long = db.activityDao().insert(
        ActivityEntity(
            uuid = "u$startedAt",
            name = "Ride",
            status = status,
            startedAt = startedAt,
            movingS = 600,
            distanceM = 5_000.0,
            ascentM = 40.0,
            lastCheckpointAt = startedAt,
            analysisVersion = analysisVersion,
            bikeId = bikeId,
        ),
    )

    private fun point(ride: Long, t: Long, lat: Double?) =
        TrackPointEntity(ride, t, lat, lat?.let { 110.4 }, null, null, 0.0, null, null, null, null, null, null)

    @Test
    fun rides_come_with_their_first_known_position() = runTest {
        val outdoor = ride(1_000, bikeId = 7)
        db.trackPointDao().insertAll(
            listOf(point(outdoor, 1_000, null), point(outdoor, 2_000, -6.9), point(outdoor, 3_000, -6.8)),
        )
        val indoor = ride(2_000)
        db.trackPointDao().insertAll(listOf(point(indoor, 2_000, null)))
        ride(3_000, status = DbNames.ActivityStatus.PAUSED)
        ride(4_000, analysisVersion = 0)

        assertEquals(
            listOf(
                BadgeRide(outdoor, 1_000, 5_000.0, 40.0, 600, 7, -6.9, 110.4),
                BadgeRide(indoor, 2_000, 5_000.0, 40.0, 600, null, null, null),
            ),
            badges.rides().sortedBy { it.startedAtMs },
        )
    }

    @Test
    fun a_badge_already_there_stays_as_it_is() = runTest {
        val opened = EarnedBadge("rides:1", 10, 1, 20)
        badges.add(listOf(opened))

        badges.add(listOf(EarnedBadge("rides:1", 99, 2, null), EarnedBadge("longest:10", 30, 2, null)))

        assertEquals(listOf(opened, EarnedBadge("longest:10", 30, 2, null)), badges.earned())
        badges.remove(setOf("rides:1", "ascent:132"))
        assertEquals(listOf("longest:10"), badges.earned().map { it.id })
    }

    @Test
    fun the_collection_is_read_live_with_the_names_of_the_rides() = runTest {
        val first = ride(1_000, bikeId = 7)
        db.trackPointDao().insertAll(listOf(point(first, 1_000, -6.9)))
        ride(3_000, status = DbNames.ActivityStatus.PAUSED)
        ride(4_000, analysisVersion = 0)
        badges.add(listOf(EarnedBadge("rides:1", 1_000, first, null), EarnedBadge("longest:10", 900, 99, null)))

        // Without the position, which only the rules need.
        assertEquals(
            listOf(BadgeRide(first, 1_000, 5_000.0, 40.0, 600, 7, null, null)),
            badges.observeRides().first(),
        )
        assertEquals(
            mapOf("rides:1" to "Ride", "longest:10" to null),
            badges.observeEarned().first().associate { it.id to it.rideName },
        )
    }

    @Test
    fun the_first_look_is_remembered() = runTest {
        assertFalse(badges.isStarted())
        assertFalse(badges.observeIsSummaryDue().first())

        badges.markStarted(isSummaryDue = true)
        assertTrue(badges.isStarted())
        assertTrue(badges.observeIsSummaryDue().first())

        badges.markStarted(isSummaryDue = false)
        assertTrue(badges.isStarted())
        assertFalse(badges.observeIsSummaryDue().first())
    }

    @Test
    fun a_badge_is_opened_once() = runTest {
        badges.add(listOf(EarnedBadge("rides:1", 10, 1, null), EarnedBadge("longest:10", 30, 2, 40)))

        badges.markOpened(setOf("rides:1", "longest:10", "ascent:132"), 50)
        badges.markOpened(setOf("rides:1"), 60)

        assertEquals(mapOf("rides:1" to 50L, "longest:10" to 40L), badges.earned().associate { it.id to it.openedAtMs })
    }

    @Test
    fun the_streak_is_shown_once_a_week() = runTest {
        val monday = LocalDate.of(2026, 12, 28)
        assertFalse(badges.isStreakShown(monday))

        badges.markStreakShown(monday)

        assertTrue(badges.isStreakShown(monday))
        assertFalse(badges.isStreakShown(monday.plusWeeks(1)))
    }

    @Test
    fun the_streak_reminder_is_on_until_the_rider_switches_it_off() = runTest {
        assertTrue(badges.observeIsReminderOn().first())

        badges.setReminderOn(false)
        assertFalse(badges.observeIsReminderOn().first())

        badges.setReminderOn(true)
        assertTrue(badges.observeIsReminderOn().first())
    }

    @Test
    fun an_event_badge_keeps_its_name_in_both_languages_and_its_picture() = runTest {
        val ramadan = EarnedBadge("event:ramadan", 10, 1, null, title = EventText("5 ride Ramadan", "5 Ramadan rides"))
        val picture = ByteArray(100 * 1_024) { it.toByte() }
        badges.add(listOf(ramadan, EarnedBadge("rides:1", 20, 1, null)), mapOf("event:ramadan" to picture))

        badges.add(listOf(ramadan.copy(title = EventText("Lain", "Other"))), mapOf("event:ramadan" to ByteArray(1)))

        assertEquals(ramadan, badges.earned().first())
        assertEquals(ramadan, badges.observeEarned().first().first())
        assertContentEquals(picture, badges.picture("event:ramadan"))
        assertNull(badges.picture("rides:1"))
        assertNull(badges.picture("event:other"))
    }

    @Test
    fun a_closed_streak_card_is_kept_by_its_week() = runTest {
        assertNull(badges.observeClosedStreakWeek().first())

        badges.closeStreakWeek(LocalDate.of(2027, 2, 8))

        assertEquals(LocalDate.of(2027, 2, 8), badges.observeClosedStreakWeek().first())
    }

    @Test
    fun the_missions_are_kept_together() = runTest {
        assertEquals(MissionLog(), badges.observeMissions().first())
        val mission = PickedMission(LocalDate.of(2027, 2, 8), Mission(MissionKind.WEEK_KM, 45), MissionDone(12, 47.25))

        badges.saveMissions(MissionLog(3, mission))

        assertEquals(MissionLog(3, mission), badges.observeMissions().first())
    }

    /** 500 rides of ten minutes, half of them indoors, where the search for a position reads every point. */
    @Test
    fun five_hundred_rides_are_read_quickly() = runTest {
        repeat(500) { index ->
            val id = ride(index * 1_000_000L)
            db.trackPointDao().insertAll(
                (0 until 600).map { point(id, index * 1_000_000L + it * 1_000, if (index % 2 == 0) -6.9 else null) },
            )
        }

        val (rides, took) = measureTimedValue { badges.rides() }

        Log.i("BadgeRepositoryTest", "500 rides read in $took")
        assertEquals(500, rides.size)
        assertEquals(250, rides.count { it.startLatDeg != null })
    }
}
