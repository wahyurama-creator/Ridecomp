package com.ridecomp.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ridecomp.core.engine.cities.RideSpots
import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.data.db.DbNames
import com.ridecomp.data.db.RideCompDatabase
import com.ridecomp.data.db.entity.ActivityEntity
import com.ridecomp.data.db.entity.TrackPointEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The spots of rides on real SQLite (T39.10). */
@RunWith(AndroidJUnit4::class)
class CityRepositoryTest {
    private lateinit var db: RideCompDatabase
    private lateinit var cities: CityRepositoryImpl

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), RideCompDatabase::class.java)
            .build()
        cities = CityRepositoryImpl(db.rideSpotsDao(), db.settingsDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun ride(
        startedAt: Long,
        status: String = DbNames.ActivityStatus.FINISHED,
        analysisVersion: Int = 5,
    ): Long = db.activityDao().insert(
        ActivityEntity(
            uuid = "u$startedAt",
            name = "Ride",
            status = status,
            startedAt = startedAt,
            lastCheckpointAt = startedAt,
            analysisVersion = analysisVersion,
        ),
    )

    private fun point(ride: Long, t: Long, lat: Double?, lon: Double?) =
        TrackPointEntity(ride, t, lat, lon, null, null, 0.0, null, null, null, null, null, null)

    @Test
    fun rides_come_newest_first_with_what_is_known() = runTest {
        val old = ride(1_000)
        val new = ride(3_000)
        val indoor = ride(2_000)
        ride(4_000, status = DbNames.ActivityStatus.PAUSED)
        ride(5_000, analysisVersion = 0)
        val spots = RideSpots(new, MapBounds(110.3, -7.1, 110.5, -6.9), setOf("semarang.gombel", "semarang.tugu"), -7)
        val none = RideSpots(indoor, null, emptySet(), 1)
        cities.save(spots)
        cities.save(none)

        val rides = cities.rides()

        assertEquals(listOf(new, indoor, old), rides.keys.toList())
        assertEquals(listOf(spots, none, null), rides.values.toList())
        cities.save(spots.copy(spots = emptySet(), mark = 9))
        assertEquals(spots.copy(spots = emptySet(), mark = 9), cities.rides()[new])
    }

    @Test
    fun the_box_leaves_out_samples_without_a_position() = runTest {
        val ride = ride(1_000)
        assertNull(cities.boundsOf(ride))
        db.trackPointDao().insertAll(
            listOf(
                point(ride, 1_000, null, null),
                point(ride, 2_000, -6.9, 110.5),
                point(ride, 3_000, -7.1, 110.3),
                point(ride, 4_000, -7.0, 110.4),
            ),
        )

        assertEquals(MapBounds(110.3, -7.1, 110.5, -6.9), cities.boundsOf(ride))
    }

    @Test
    fun a_ride_that_goes_on_or_is_deleted_loses_its_spots() = runTest {
        val first = ride(1_000)
        val second = ride(2_000)
        listOf(first, second).forEach { cities.save(RideSpots(it, null, setOf("semarang.tugu"), 1)) }

        val dispatchers = object : DispatcherProvider {
            override val main = Dispatchers.Main
            override val default = Dispatchers.Default
            override val io = Dispatchers.IO
        }
        ActivityAnalysisRepositoryImpl(db.activityDao(), dispatchers).reopen(first)
        db.openHelper.writableDatabase.execSQL("UPDATE activities SET status = 'finished', analysis_version = 5")
        assertNull(cities.rides()[first])
        db.activityDao().deleteById(second)
        assertEquals(mapOf(first to null), cities.rides())
        assertEquals(emptyList<Long>(), db.rideSpotsDao().getRides().mapNotNull { it.known?.activityId })
    }
}
