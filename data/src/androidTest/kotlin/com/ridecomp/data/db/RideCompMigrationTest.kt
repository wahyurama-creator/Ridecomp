package com.ridecomp.data.db

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ridecomp.core.config.ProfileDefaults
import com.ridecomp.core.engine.badges.BadgeRide
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.planner.LegKind
import com.ridecomp.core.engine.planner.PlanPoint
import com.ridecomp.core.engine.planner.RoutePlan
import com.ridecomp.core.engine.planner.SavedLeg
import com.ridecomp.core.engine.planner.SavedPlan
import com.ridecomp.core.engine.route.NewRoute
import com.ridecomp.core.engine.route.RoutePoint
import com.ridecomp.core.model.Bike
import com.ridecomp.core.model.SentRide
import com.ridecomp.core.model.StravaUpload
import com.ridecomp.core.model.StravaUploadState
import com.ridecomp.core.model.Tyre
import com.ridecomp.data.repository.BadgeRepositoryImpl
import com.ridecomp.data.repository.BikeRepositoryImpl
import com.ridecomp.data.repository.CityRepositoryImpl
import com.ridecomp.data.repository.RouteRepositoryImpl
import com.ridecomp.data.repository.RouteRideRepositoryImpl
import com.ridecomp.data.repository.StravaUploadRepositoryImpl
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Migration tests (TEST-07, DATA-02): each migration runs on a database of the previous version filled with
 * data, Room validates the resulting schema against the exported one, and user data must survive.
 */
@RunWith(AndroidJUnit4::class)
class RideCompMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        RideCompDatabase::class.java,
    )

    @Test
    fun migrate_1_to_2_keeps_rides_and_adds_sensors() {
        helper.createDatabase(TEST_DB, 1).apply {
            execSQL(
                "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                    "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at) " +
                    "VALUES (1, 'u1', 'Morning ride', 'finished', 1000, 60, 50, 400.0, 3.0, 2.0, 8.0, 10.0, 2000)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 2, true, RideCompMigrations.MIGRATION_1_2)

        db.query("SELECT name FROM activities WHERE id = 1").use { cursor ->
            cursor.moveToFirst()
            assertEquals("Morning ride", cursor.getString(0))
        }
        db.execSQL(
            "INSERT INTO sensors (remote_id, name, services, auto_connect, created_at) VALUES ('AA:BB', 'HRM', 'hr', 1, 5)",
        )
        db.query("SELECT COUNT(*) FROM sensors").use { cursor ->
            cursor.moveToFirst()
            assertEquals(1, cursor.getInt(0))
        }
    }

    @Test
    fun migrate_2_to_3_seeds_the_built_in_profiles() {
        helper.createDatabase(TEST_DB_3, 2).close()

        val db = helper.runMigrationsAndValidate(TEST_DB_3, 3, true, RideCompMigrations.MIGRATION_2_3)

        db.query("SELECT kind FROM activity_profiles ORDER BY sort_order").use { cursor ->
            val kinds = buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
            assertEquals(listOf("road", "gravel", "mtb", "indoor", "commute"), kinds)
        }
    }

    @Test
    fun migrate_5_to_6_keeps_rides_marks_them_for_analysis_and_adds_phase_4_tables() {
        helper.createDatabase(TEST_DB_6, 5).apply {
            execSQL(
                "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                    "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at) " +
                    "VALUES (1, 'u1', 'Evening ride', 'finished', 1000, 60, 50, 400.0, 3.0, 2.0, 8.0, 10.0, 2000)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB_6, 6, true, RideCompMigrations.MIGRATION_5_6)

        db.query("SELECT name, analysis_version FROM activities WHERE id = 1").use { cursor ->
            cursor.moveToFirst()
            assertEquals("Evening ride", cursor.getString(0))
            assertEquals(0, cursor.getInt(1))
        }
        db.execSQL(
            "INSERT INTO best_efforts (activity_id, profile_kind, type, `key`, value, is_pr) " +
                "VALUES (1, 'road', 'other', 'longest_ride', 400.0, 1)",
        )
        // Room turns foreign keys on when it opens the app database; the test helper does not.
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("DELETE FROM activities WHERE id = 1")
        db.query("SELECT COUNT(*) FROM best_efforts").use { cursor ->
            cursor.moveToFirst()
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test
    fun migrate_6_to_7_adds_strava_uploads_deleted_with_the_ride() {
        helper.createDatabase(TEST_DB_7, 6).apply {
            execSQL(
                "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                    "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at, analysis_version) " +
                    "VALUES (1, 'u1', 'Evening ride', 'finished', 1000, 60, 50, 400.0, 3.0, 2.0, 8.0, 10.0, 2000, 3)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB_7, 7, true, RideCompMigrations.MIGRATION_6_7)

        db.execSQL("INSERT INTO strava_uploads (activity_id, state, updated_at) VALUES (1, 'queued', 5)")
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("DELETE FROM activities WHERE id = 1")
        db.query("SELECT COUNT(*) FROM strava_uploads").use { cursor ->
            cursor.moveToFirst()
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test
    fun migrate_7_to_8_makes_the_first_bike_from_the_profile_and_last_used_type() {
        helper.createDatabase(TEST_DB_8, 7).apply {
            insertProfiles()
            execSQL(
                "INSERT INTO profile (id, weight_kg, bike_weight_kg, wheel_circumference_mm, riding_position, " +
                    "surface) VALUES (1, 68.0, 11.5, 2136, 'hoods', 'road')",
            )
            execSQL("INSERT INTO settings (`key`, value) VALUES ('app.last_profile_id', '3')")
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB_8, 8, true, RideCompMigrations.MIGRATION_7_8)

        db.query("SELECT name, profile_id, weight_kg, wheel_circumference_mm FROM bikes").use { cursor ->
            assertEquals(1, cursor.count)
            cursor.moveToFirst()
            assertEquals("", cursor.getString(0))
            assertEquals(3L, cursor.getLong(1))
            assertEquals(11.5, cursor.getDouble(2), 0.0)
            assertEquals(2_136, cursor.getInt(3))
        }
    }

    @Test
    fun migrate_7_to_8_without_a_profile_uses_the_defaults_and_road() {
        helper.createDatabase(TEST_DB_8_EMPTY, 7).apply {
            insertProfiles()
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB_8_EMPTY, 8, true, RideCompMigrations.MIGRATION_7_8)

        db.query("SELECT profile_id, weight_kg, wheel_circumference_mm FROM bikes").use { cursor ->
            assertEquals(1, cursor.count)
            cursor.moveToFirst()
            assertEquals(1L, cursor.getLong(0))
            assertEquals(ProfileDefaults.BIKE_WEIGHT_KG, cursor.getDouble(1), 0.0)
            assertEquals(ProfileDefaults.WHEEL_CIRCUMFERENCE_MM, cursor.getInt(2))
        }
    }

    @Test
    fun migrate_8_to_9_gives_old_rides_the_first_bike_and_parts_go_with_their_bike() {
        helper.createDatabase(TEST_DB_9, 8).apply {
            execSQL(
                "INSERT INTO bikes (id, name, profile_id, weight_kg, wheel_circumference_mm) VALUES (4, '', 1, 9.0, 2105)",
            )
            execSQL(
                "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                    "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at, analysis_version) " +
                    "VALUES (1, 'u1', 'Ride', 'finished', 1000, 60, 50, 400.0, 3.0, 2.0, 8.0, 10.0, 2000, 3)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB_9, 9, true, RideCompMigrations.MIGRATION_8_9)

        db.query("SELECT bike_id FROM activities WHERE id = 1").use { cursor ->
            cursor.moveToFirst()
            assertEquals(4L, cursor.getLong(0))
        }
        db.execSQL(
            "INSERT INTO bike_components (bike_id, type, name, installed_at, initial_distance_m, limit_m) " +
                "VALUES (4, 'chain', '', 0, 0.0, 3000000.0)",
        )
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("DELETE FROM bikes WHERE id = 4")
        db.query("SELECT COUNT(*) FROM bike_components").use { cursor ->
            cursor.moveToFirst()
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test
    fun migrate_10_to_11_adds_training_goal_and_daily_plan_deleted_with_their_profile() {
        helper.createDatabase(TEST_DB_11, 10).apply {
            insertProfiles()
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB_11, 11, true, RideCompMigrations.MIGRATION_10_11)

        db.execSQL(
            "INSERT INTO training_goals (activity_profile_id, goal, updated_at) VALUES (1, 'endurance', 5)",
        )
        db.execSQL(
            "INSERT INTO daily_plans (activity_profile_id, date_epoch_day, day_type, target_duration_s, " +
                "generated_at) VALUES (1, 20000, 'easy', 2700, 5)",
        )
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("DELETE FROM activity_profiles WHERE id = 1")
        db.query("SELECT COUNT(*) FROM training_goals").use { cursor ->
            cursor.moveToFirst()
            assertEquals(0, cursor.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM daily_plans").use { cursor ->
            cursor.moveToFirst()
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test
    fun migrate_11_to_12_adds_source_ride_id_and_keeps_existing_routes() {
        helper.createDatabase(TEST_DB_12, 11).apply {
            execSQL(
                "INSERT INTO routes (id, name, distance_m, ascent_m, created_at) " +
                    "VALUES (1, 'Imported', 3000.0, 30.0, 5)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB_12, 12, true, RideCompMigrations.MIGRATION_11_12)

        db.query("SELECT name, source_ride_id FROM routes WHERE id = 1").use { cursor ->
            cursor.moveToFirst()
            assertEquals("Imported", cursor.getString(0))
            assertTrue(cursor.isNull(1))
        }
        db.execSQL(
            "INSERT INTO routes (id, name, distance_m, ascent_m, created_at, source_ride_id) " +
                "VALUES (2, 'From ride', 1000.0, 10.0, 6, 42)",
        )
        db.query("SELECT source_ride_id FROM routes WHERE id = 2").use { cursor ->
            cursor.moveToFirst()
            assertEquals(42L, cursor.getLong(0))
        }
    }

    @Test
    fun migrate_12_to_13_adds_notified_due_defaulting_to_false() {
        helper.createDatabase(TEST_DB_13, 12).apply {
            execSQL(
                "INSERT INTO bikes (id, name, profile_id, weight_kg, wheel_circumference_mm) VALUES (1, '', 1, 9.0, 2105)",
            )
            execSQL(
                "INSERT INTO bike_components (id, bike_id, type, name, installed_at, initial_distance_m, limit_m) " +
                    "VALUES (1, 1, 'chain', '', 0, 0.0, 3000000.0)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB_13, 13, true, RideCompMigrations.MIGRATION_12_13)

        db.query("SELECT notified_due FROM bike_components WHERE id = 1").use { cursor ->
            cursor.moveToFirst()
            assertEquals(0, cursor.getInt(0))
        }
        db.execSQL("UPDATE bike_components SET notified_due = 1 WHERE id = 1")
        db.query("SELECT notified_due FROM bike_components WHERE id = 1").use { cursor ->
            cursor.moveToFirst()
            assertEquals(1, cursor.getInt(0))
        }
    }

    @Test
    fun migrate_13_to_14_adds_an_empty_workouts_table_and_keeps_rides() {
        helper.createDatabase(TEST_DB_14, 13).apply {
            execSQL(
                "INSERT INTO bikes (id, name, profile_id, weight_kg, wheel_circumference_mm) VALUES (1, '', 1, 9.0, 2105)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB_14, 14, true, RideCompMigrations.MIGRATION_13_14)

        db.query("SELECT COUNT(*) FROM bikes").use { cursor ->
            cursor.moveToFirst()
            assertEquals(1, cursor.getInt(0))
        }
        db.execSQL("INSERT INTO workouts (name, items_json, updated_at_ms) VALUES ('Tempo', '{}', 1)")
        db.query("SELECT name FROM workouts").use { cursor ->
            cursor.moveToFirst()
            assertEquals("Tempo", cursor.getString(0))
        }
    }

    @Test
    fun migrate_14_to_15_keeps_rides_and_leaves_their_workout_empty() {
        helper.createDatabase(TEST_DB_15, 14).apply {
            execSQL(
                "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                    "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at, analysis_version) " +
                    "VALUES (1, 'u', 'Ride', 'finished', 1, 60, 60, 500.0, 0, 0, 8.3, 9.0, 1, 0)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB_15, 15, true, RideCompMigrations.MIGRATION_14_15)

        db.query("SELECT name, distance_m, workout_json FROM activities").use { cursor ->
            cursor.moveToFirst()
            assertEquals("Ride", cursor.getString(0))
            assertEquals(500.0, cursor.getDouble(1), 0.0)
            assertTrue(cursor.isNull(2))
        }
    }

    @Test
    fun migrate_15_to_16_keeps_rides_and_finds_those_that_can_be_a_ghost() = runTest {
        helper.createDatabase(TEST_DB_16, 15).apply {
            // 1 can be raced; 2 is too short, 3 has no position (indoor), 4 is on another route, 5 is not saved.
            listOf(
                "1, 'a', 'finished', 9600.0, 7",
                "2, 'b', 'finished', 9400.0, 7",
                "3, 'c', 'finished', 9900.0, 7",
                "4, 'd', 'finished', 9900.0, 8",
                "5, 'e', 'recording', 9900.0, 7",
            ).forEach { values ->
                val (id, uuid, status, distance, route) = values.split(", ")
                execSQL(
                    "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                        "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at, analysis_version, route_id) " +
                        "VALUES ($id, $uuid, 'Ride', $status, 1, 60, 60, $distance, 0, 0, 8.3, 9.0, 1, 0, $route)",
                )
                val lat = if (id == "3") "NULL" else "-7.0"
                execSQL(
                    "INSERT INTO track_points (activity_id, t, lat, lon, distance_m) VALUES ($id, 1, $lat, $lat, 0)",
                )
            }
            close()
        }

        helper.runMigrationsAndValidate(TEST_DB_16, 16, true, RideCompMigrations.MIGRATION_15_16)
            .query("SELECT COUNT(*) FROM activities WHERE ghost_activity_id IS NULL").use { cursor ->
                cursor.moveToFirst()
                assertEquals(5, cursor.getInt(0))
            }

        val db = openLatest(TEST_DB_16)
        val rides = RouteRideRepositoryImpl(db.activityDao())
        val unmeasured = rides.finishedOnRoute(routeId = 7, minDistanceM = 9500.0).single()
        rides.saveRouteTime(1, 42_000)
        val measured = rides.finishedOnRoute(routeId = 7, minDistanceM = 9500.0).single()
        rides.saveRouteTime(1, null)
        val notCovered = rides.finishedOnRoute(routeId = 7, minDistanceM = 9500.0).single()
        db.close()
        assertEquals(1L, unmeasured.activity.id)
        assertEquals(listOf(false, true, true), listOf(unmeasured, measured, notCovered).map { it.isMeasured })
        assertEquals(listOf(null, 42_000L, null), listOf(unmeasured, measured, notCovered).map { it.routeMovingMs })
    }

    @Test
    fun migrate_16_to_17_keeps_the_climb_and_correcting_twice_keeps_the_gps_numbers() = runTest {
        helper.createDatabase(TEST_DB_17, 16).apply {
            execSQL(
                "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                    "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at, analysis_version) " +
                    "VALUES (1, 'u', 'Ride', 'finished', 1, 60, 60, 500.0, 312.0, 305.0, 8.3, 9.0, 1, 4)",
            )
            close()
        }
        helper.runMigrationsAndValidate(TEST_DB_17, 17, true, RideCompMigrations.MIGRATION_16_17).close()

        val db = openLatest(TEST_DB_17)
        val before = db.activityDao().getById(1)
        db.activityDao().setTerrainClimb(1, ascentM = 119.0, descentM = 118.0)
        db.activityDao().setTerrainClimb(1, ascentM = 120.0, descentM = 121.0)
        db.activityDao().setDetails(1, "Renamed", bikeId = null, note = "")
        db.activityDao().setFitExported(1, "ride.fit", atMs = 9)
        val after = db.activityDao().getById(1)
        db.close()
        assertEquals(listOf(312.0, 305.0, null), listOf(before?.ascentM, before?.descentM, before?.gpsAscentM))
        assertEquals(listOf(120.0, 121.0), listOf(after?.ascentM, after?.descentM))
        assertEquals(listOf(312.0, 305.0), listOf(after?.gpsAscentM, after?.gpsDescentM))
        assertEquals(listOf("Renamed", "ride.fit", 9L), listOf(after?.name, after?.fitPath, after?.fitExportedAt))
    }

    @Test
    fun migrate_17_to_18_keeps_routes_and_a_drawn_one_can_be_replaced() = runTest {
        helper.createDatabase(TEST_DB_18, 17).apply {
            execSQL("INSERT INTO routes (id, name, distance_m, ascent_m, created_at) VALUES (1, 'Old', 900.0, 5.0, 7)")
            execSQL(
                "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                    "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at, analysis_version, route_id, " +
                    "route_moving_ms) VALUES (1, 'u', 'Ride', 'finished', 1, 60, 60, 900.0, 5.0, 5.0, 8.3, 9.0, 1, " +
                    "4, 1, 42000)",
            )
            close()
        }
        helper.runMigrationsAndValidate(TEST_DB_18, 18, true, RideCompMigrations.MIGRATION_17_18).close()

        val db = openLatest(TEST_DB_18)
        val routes = RouteRepositoryImpl(db.routeDao())
        val before = routes.observe(1).first()
        val plan = SavedPlan(
            RoutePlan(listOf(PlanPoint(TrailPoint(1.0, 1.0)), PlanPoint(TrailPoint(1.0, 1.01)))),
            listOf(SavedLeg(LegKind.ROAD, 1)),
        )
        val points = listOf(RoutePoint(1.0, 1.0, 3.0, 0.0), RoutePoint(1.0, 1.01, 4.0, 1_112.0))
        val route = NewRoute("New", null, points, 1_112.0, 1.0, createdAtMs = 99, plan = plan)
        routes.replace(1, route, isSameLine = true)
        val timeOnSameLine = db.activityDao().getById(1)?.routeMovingMs
        repeat(2) { routes.replace(1, route) }
        val after = routes.observe(1).first()
        val stored = listOf(routes.getPoints(1), routes.getPlan(1))
        val time = db.activityDao().getById(1)?.routeMovingMs
        db.close()

        assertEquals(listOf("Old", false), listOf(before?.name, before?.isDrawn))
        assertEquals(
            listOf("New", true, 7L, 1_112.0),
            listOf(after?.name, after?.isDrawn, after?.createdAtMs, after?.distanceM),
        )
        assertEquals(listOf(points, plan), stored)
        assertEquals(listOf(42_000L, null), listOf(timeOnSameLine, time))
    }

    @Test
    fun migrate_18_to_19_knows_what_strava_has_of_a_ride_sent_before() = runTest {
        helper.createDatabase(TEST_DB_19, 18).apply {
            execSQL(
                "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                    "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at, analysis_version) " +
                    "VALUES (1, 'u', 'Ride', 'finished', 1, 60, 50, 500.5, 5.0, 5.0, 8.3, 9.0, 1, 4)",
            )
            execSQL(
                "INSERT INTO strava_uploads (activity_id, state, upload_id, strava_activity_id, updated_at) " +
                    "VALUES (1, 'done', 77, 900, 9)",
            )
            close()
        }
        helper.runMigrationsAndValidate(TEST_DB_19, 19, true, RideCompMigrations.MIGRATION_18_19).close()

        val db = openLatest(TEST_DB_19)
        val uploads = StravaUploadRepositoryImpl(db.stravaUploadDao())
        val migrated = uploads.get(1)
        uploads.save(StravaUpload(1, StravaUploadState.QUEUED, 77, 900, null, 10, SentRide(800.0, 70)))
        val saved = uploads.get(1)
        db.close()
        assertEquals(StravaUpload(1, StravaUploadState.DONE, 77, 900, null, 9, SentRide(500.5, 50)), migrated)
        assertEquals(SentRide(800.0, 70), saved?.sent)
    }

    @Test
    fun migrate_19_to_20_keeps_every_bike_as_it_was() = runTest {
        helper.createDatabase(TEST_DB_20, 19).apply {
            execSQL(
                "INSERT INTO bikes (id, name, profile_id, weight_kg, wheel_circumference_mm) " +
                    "VALUES (4, 'MTB', 3, 13.5, 2273)",
            )
            close()
        }
        helper.runMigrationsAndValidate(TEST_DB_20, 20, true, RideCompMigrations.MIGRATION_19_20).close()

        val db = openLatest(TEST_DB_20)
        val bikes = BikeRepositoryImpl(db.bikeDao(), db.settingsDao())
        val migrated = bikes.get(4)
        bikes.save(Bike(4, "MTB", 3, 13.5, 2_273, Tyre.PUNCTURE_PROOF, 0.45))
        val saved = bikes.get(4)
        db.close()
        assertEquals(Bike(4, "MTB", 3, 13.5, 2_273), migrated)
        assertEquals(Bike(4, "MTB", 3, 13.5, 2_273, Tyre.PUNCTURE_PROOF, 0.45), saved)
    }

    @Test
    fun migrate_20_to_21_starts_without_badges_and_keeps_the_rides() = runTest {
        helper.createDatabase(TEST_DB_21, 20).apply {
            execSQL(
                "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                    "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at, analysis_version) " +
                    "VALUES (1, 'u', 'Ride', 'finished', 7, 60, 50, 500.5, 5.0, 4.0, 8.3, 9.0, 1, 5)",
            )
            close()
        }
        helper.runMigrationsAndValidate(TEST_DB_21, 21, true, RideCompMigrations.MIGRATION_20_21).close()

        val db = openLatest(TEST_DB_21)
        val badges = BadgeRepositoryImpl(db.badgeDao(), db.settingsDao())
        val started = badges.isStarted()
        val earned = badges.earned()
        val rides = badges.rides()
        db.close()
        assertEquals(false, started)
        assertEquals(emptyList(), earned)
        assertEquals(listOf(BadgeRide(1, 7, 500.5, 5.0, 50, null, null, null)), rides)
    }

    @Test
    fun migrate_21_to_22_starts_without_spots_and_keeps_rides_and_badges() = runTest {
        helper.createDatabase(TEST_DB_22, 21).apply {
            execSQL(
                "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                    "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at, analysis_version) " +
                    "VALUES (1, 'u', 'Ride', 'finished', 7, 60, 50, 500.5, 5.0, 4.0, 8.3, 9.0, 1, 5)",
            )
            execSQL("INSERT INTO badges (id, earned_at, activity_id) VALUES ('rides:1', 7, 1)")
            close()
        }
        helper.runMigrationsAndValidate(TEST_DB_22, 22, true, RideCompMigrations.MIGRATION_21_22).close()

        val db = openLatest(TEST_DB_22)
        val rides = CityRepositoryImpl(db.rideSpotsDao(), db.settingsDao()).rides()
        val badges = BadgeRepositoryImpl(db.badgeDao(), db.settingsDao()).earned().map { it.id }
        db.close()
        assertEquals(mapOf(1L to null), rides)
        assertEquals(listOf("rides:1"), badges)
    }

    @Test
    fun migrate_22_to_23_keeps_the_ride_and_lets_it_be_edited() = runTest {
        helper.createDatabase(TEST_DB_23, 22).apply {
            execSQL(
                "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                    "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at, analysis_version, bike_id) " +
                    "VALUES (1, 'u', 'Ride', 'finished', 7, 60, 50, 500.5, 5.0, 4.0, 8.3, 9.0, 1, 5, 2)",
            )
            close()
        }
        helper.runMigrationsAndValidate(TEST_DB_23, 23, true, RideCompMigrations.MIGRATION_22_23).close()

        val db = openLatest(TEST_DB_23)
        val before = requireNotNull(db.activityDao().getById(1))
        db.activityDao().setDetails(1, "Gombel", bikeId = 3, note = "Rem bunyi")
        val after = db.activityDao().getById(1)
        db.close()
        assertEquals("Ride" to "", before.name to before.note)
        assertEquals(before.copy(name = "Gombel", bikeId = 3, note = "Rem bunyi"), after)
    }

    /** Opens a migrated database with the DAOs of the newest version, whatever version the test went to. */
    private fun openLatest(name: String): RideCompDatabase = Room.databaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        RideCompDatabase::class.java,
        name,
    ).apply { RideCompMigrations.ALL.forEach { addMigrations(it) } }.build()

    /** Road (id 1) and MTB (id 3), as seeded on a real install. */
    private fun SupportSQLiteDatabase.insertProfiles() {
        listOf(1 to "road", 3 to "mtb").forEachIndexed { order, (id, kind) ->
            execSQL(
                "INSERT INTO activity_profiles (id, name, kind, gps_enabled, surface, riding_position, fit_sport, " +
                    "fit_sub_sport, sort_order) VALUES ($id, '', '$kind', 1, 'road', 'hoods', 2, 0, $order)",
            )
        }
    }

    @Test
    fun all_migrations_open_on_latest_schema() {
        helper.createDatabase(TEST_DB_ALL, 1).close()

        openLatest(TEST_DB_ALL).apply {
            openHelper.writableDatabase.close()
            close()
        }
    }

    private companion object {
        const val TEST_DB = "migration-test.db"
        const val TEST_DB_ALL = "migration-all-test.db"
        const val TEST_DB_3 = "migration-3-test.db"
        const val TEST_DB_7 = "migration-7-test.db"
        const val TEST_DB_6 = "migration-6-test.db"
        const val TEST_DB_8 = "migration-8-test.db"
        const val TEST_DB_8_EMPTY = "migration-8-empty-test.db"
        const val TEST_DB_9 = "migration-9-test.db"
        const val TEST_DB_11 = "migration-11-test.db"
        const val TEST_DB_12 = "migration-12-test.db"
        const val TEST_DB_13 = "migration-13-test.db"
        const val TEST_DB_14 = "migration-14-test.db"
        const val TEST_DB_15 = "migration-15-test.db"
        const val TEST_DB_16 = "migration-16-test.db"
        const val TEST_DB_17 = "migration-17-test.db"
        const val TEST_DB_18 = "migration-18-test.db"
        const val TEST_DB_19 = "migration-19-test.db"
        const val TEST_DB_20 = "migration-20-test.db"
        const val TEST_DB_21 = "migration-21-test.db"
        const val TEST_DB_22 = "migration-22-test.db"
        const val TEST_DB_23 = "migration-23-test.db"
    }
}
