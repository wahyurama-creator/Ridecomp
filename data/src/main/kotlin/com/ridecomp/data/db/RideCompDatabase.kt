package com.ridecomp.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ridecomp.core.model.BuiltInProfiles
import com.ridecomp.data.db.dao.ActivityDao
import com.ridecomp.data.db.dao.ActivityProfileDao
import com.ridecomp.data.db.dao.BadgeDao
import com.ridecomp.data.db.dao.BestEffortDao
import com.ridecomp.data.db.dao.BikeComponentDao
import com.ridecomp.data.db.dao.BikeDao
import com.ridecomp.data.db.dao.DailyPlanDao
import com.ridecomp.data.db.dao.EmergencyContactDao
import com.ridecomp.data.db.dao.EventDao
import com.ridecomp.data.db.dao.IncidentDao
import com.ridecomp.data.db.dao.LapDao
import com.ridecomp.data.db.dao.ProfileDao
import com.ridecomp.data.db.dao.RideSpotsDao
import com.ridecomp.data.db.dao.RouteDao
import com.ridecomp.data.db.dao.SegmentDao
import com.ridecomp.data.db.dao.SensorDao
import com.ridecomp.data.db.dao.SettingsDao
import com.ridecomp.data.db.dao.StravaUploadDao
import com.ridecomp.data.db.dao.TrackPointDao
import com.ridecomp.data.db.dao.TrainingDao
import com.ridecomp.data.db.dao.TrainingGoalDao
import com.ridecomp.data.db.dao.WorkoutDao
import com.ridecomp.data.db.entity.ActivityEntity
import com.ridecomp.data.db.entity.ActivityProfileEntity
import com.ridecomp.data.db.entity.BadgeEntity
import com.ridecomp.data.db.entity.BestEffortEntity
import com.ridecomp.data.db.entity.BikeComponentEntity
import com.ridecomp.data.db.entity.BikeEntity
import com.ridecomp.data.db.entity.DailyPlanEntity
import com.ridecomp.data.db.entity.DailyTrainingEntity
import com.ridecomp.data.db.entity.EmergencyContactEntity
import com.ridecomp.data.db.entity.EventEntity
import com.ridecomp.data.db.entity.IncidentEntity
import com.ridecomp.data.db.entity.LapEntity
import com.ridecomp.data.db.entity.ProfileEntity
import com.ridecomp.data.db.entity.RideSpotsEntity
import com.ridecomp.data.db.entity.RouteClimbEntity
import com.ridecomp.data.db.entity.RouteEntity
import com.ridecomp.data.db.entity.RoutePointEntity
import com.ridecomp.data.db.entity.RouteTurnEntity
import com.ridecomp.data.db.entity.SegmentEffortEntity
import com.ridecomp.data.db.entity.SegmentEntity
import com.ridecomp.data.db.entity.SegmentPointEntity
import com.ridecomp.data.db.entity.SensorEntity
import com.ridecomp.data.db.entity.SettingEntity
import com.ridecomp.data.db.entity.StravaUploadEntity
import com.ridecomp.data.db.entity.TrackPointEntity
import com.ridecomp.data.db.entity.TrainingGoalEntity
import com.ridecomp.data.db.entity.WorkoutEntity

/**
 * The app database. Every schema change bumps [RideCompDatabase.VERSION], adds an explicit migration to
 * [RideCompMigrations.ALL] and a migration test (DATA-02). Schemas are exported to `data/schemas/`.
 */
@Database(
    entities = [
        ProfileEntity::class,
        SettingEntity::class,
        ActivityEntity::class,
        TrackPointEntity::class,
        EventEntity::class,
        LapEntity::class,
        SensorEntity::class,
        ActivityProfileEntity::class,
        EmergencyContactEntity::class,
        IncidentEntity::class,
        RouteEntity::class,
        RoutePointEntity::class,
        RouteClimbEntity::class,
        RouteTurnEntity::class,
        BestEffortEntity::class,
        SegmentEntity::class,
        SegmentPointEntity::class,
        SegmentEffortEntity::class,
        DailyTrainingEntity::class,
        StravaUploadEntity::class,
        BikeEntity::class,
        BikeComponentEntity::class,
        TrainingGoalEntity::class,
        DailyPlanEntity::class,
        WorkoutEntity::class,
        BadgeEntity::class,
        RideSpotsEntity::class,
    ],
    version = RideCompDatabase.VERSION,
    exportSchema = true,
)
@Suppress("TooManyFunctions") // Room needs one abstract accessor per DAO; nothing else lives here.
abstract class RideCompDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao

    abstract fun trackPointDao(): TrackPointDao

    abstract fun eventDao(): EventDao

    abstract fun lapDao(): LapDao

    abstract fun profileDao(): ProfileDao

    abstract fun settingsDao(): SettingsDao

    abstract fun sensorDao(): SensorDao

    abstract fun activityProfileDao(): ActivityProfileDao

    abstract fun emergencyContactDao(): EmergencyContactDao

    abstract fun incidentDao(): IncidentDao

    abstract fun routeDao(): RouteDao

    abstract fun bestEffortDao(): BestEffortDao

    abstract fun segmentDao(): SegmentDao

    abstract fun trainingDao(): TrainingDao

    abstract fun stravaUploadDao(): StravaUploadDao

    abstract fun bikeDao(): BikeDao

    abstract fun bikeComponentDao(): BikeComponentDao

    abstract fun trainingGoalDao(): TrainingGoalDao

    abstract fun dailyPlanDao(): DailyPlanDao

    abstract fun workoutDao(): WorkoutDao

    abstract fun badgeDao(): BadgeDao

    abstract fun rideSpotsDao(): RideSpotsDao

    companion object {
        const val VERSION = 23

        /**
         * Builds the database in internal storage (SEC-STO-01). Destructive migration is never enabled:
         * users' rides must survive every update (DATA-02).
         */
        fun build(context: Context): RideCompDatabase =
            Room.databaseBuilder(context.applicationContext, RideCompDatabase::class.java, DbNames.DATABASE_FILE)
                // A restore staged by the previous run replaces the data before the first open (§12.5),
                // on Room's background thread rather than here (often the main thread, STB-01).
                .openHelperFactory(RestoringOpenHelperFactory(context))
                .apply { RideCompMigrations.ALL.forEach { addMigrations(it) } }
                .addCallback(SeedCallback)
                .build()
    }
}

/** Ordered list of all migrations (DATA-02). SQL is copied from the exported schemas. */
object RideCompMigrations {
    /** v2: paired BLE sensors (T2.1). */
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_SENSORS}` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`remote_id` TEXT NOT NULL, `name` TEXT NOT NULL, `services` TEXT NOT NULL, " +
                    "`last_battery` INTEGER, `auto_connect` INTEGER NOT NULL, `created_at` INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_sensors_remote_id` " +
                    "ON `${DbNames.TABLE_SENSORS}` (`remote_id`)",
            )
        }
    }

    /** v3: activity profiles (T2.13), seeded with the built-ins. */
    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_ACTIVITY_PROFILES}` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, " +
                    "`gps_enabled` INTEGER NOT NULL, `data_pages_json` TEXT, `auto_pause_enabled` INTEGER, " +
                    "`auto_pause_speed_mps` REAL, `auto_pause_delay_s` INTEGER, `idle_prompt_min` INTEGER, " +
                    "`drink_interval_min` INTEGER, `eat_interval_min` INTEGER, `reminder_by_distance_m` REAL, " +
                    "`auto_lap_m` REAL, `screen_mode` TEXT, `surface` TEXT NOT NULL, " +
                    "`riding_position` TEXT NOT NULL, " +
                    "`fit_sport` INTEGER NOT NULL, `fit_sub_sport` INTEGER NOT NULL, `sort_order` INTEGER NOT NULL)",
            )
            ProfileSeed.insertBuiltIns(db, BuiltInProfiles.FIRST)
        }
    }

    /** v4: emergency contacts and incidents (T2.14–T2.16). */
    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_EMERGENCY_CONTACTS}` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `display_name` TEXT NOT NULL, " +
                    "`phone_e164` TEXT NOT NULL, `sort_order` INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_INCIDENTS}` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `activity_id` INTEGER NOT NULL, " +
                    "`detected_t` INTEGER NOT NULL, `peak_g` REAL, `speed_before_mps` REAL, " +
                    "`outcome` TEXT NOT NULL, `sms_sent_count` INTEGER NOT NULL, `last_status` TEXT, " +
                    "FOREIGN KEY(`activity_id`) REFERENCES `activities`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_incidents_activity_id` " +
                    "ON `${DbNames.TABLE_INCIDENTS}` (`activity_id`)",
            )
        }
    }

    /** v5: imported routes, their points, climbs and turns (T3.1, T3.11, T3.12). */
    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val cascade = "REFERENCES `${DbNames.TABLE_ROUTES}`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_ROUTES}` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `source_file` TEXT, " +
                    "`distance_m` REAL NOT NULL, `ascent_m` REAL NOT NULL, `created_at` INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_ROUTE_POINTS}` (" +
                    "`route_id` INTEGER NOT NULL, `seq` INTEGER NOT NULL, `lat` REAL NOT NULL, `lon` REAL NOT NULL, " +
                    "`ele` REAL, `cum_dist_m` REAL NOT NULL, PRIMARY KEY(`route_id`, `seq`), " +
                    "FOREIGN KEY(`route_id`) $cascade",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_ROUTE_CLIMBS}` (" +
                    "`route_id` INTEGER NOT NULL, `idx` INTEGER NOT NULL, `start_dist_m` REAL NOT NULL, " +
                    "`end_dist_m` REAL NOT NULL, `length_m` REAL NOT NULL, `gain_m` REAL NOT NULL, " +
                    "`avg_grade` REAL NOT NULL, `max_grade` REAL NOT NULL, `grade_profile_json` TEXT NOT NULL, " +
                    "PRIMARY KEY(`route_id`, `idx`), FOREIGN KEY(`route_id`) $cascade",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_ROUTE_TURNS}` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `route_id` INTEGER NOT NULL, " +
                    "`dist_m` REAL NOT NULL, `angle_deg` REAL NOT NULL, `direction` TEXT NOT NULL, " +
                    "`severity` TEXT NOT NULL, `source` TEXT NOT NULL, FOREIGN KEY(`route_id`) $cascade",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_route_turns_route_id_dist_m` " +
                    "ON `${DbNames.TABLE_ROUTE_TURNS}` (`route_id`, `dist_m`)",
            )
        }
    }

    /**
     * v6: every Phase 4 table at once (D-66) — best efforts (T4.1), segments (T4.2), daily training (T4.4) —
     * and `activities.analysis_version` so rides saved before Phase 4 are analyzed once (D-67).
     */
    val MIGRATION_5_6: Migration = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `${DbNames.TABLE_ACTIVITIES}` ADD COLUMN `analysis_version` INTEGER NOT NULL DEFAULT 0",
            )
            createBestEfforts(db)
            createSegments(db)
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_DAILY_TRAINING}` (" +
                    "`date` TEXT NOT NULL, `load` REAL NOT NULL, `ctl` REAL NOT NULL, `atl` REAL NOT NULL, " +
                    "`tsb` REAL NOT NULL, PRIMARY KEY(`date`))",
            )
        }
    }

    /** v7: the Strava upload of each ride (Phase 5, T5.3, D-79). */
    val MIGRATION_6_7: Migration = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_STRAVA_UPLOADS}` (" +
                    "`activity_id` INTEGER NOT NULL, `state` TEXT NOT NULL, `upload_id` INTEGER, " +
                    "`strava_activity_id` INTEGER, `error` TEXT, `updated_at` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`activity_id`), FOREIGN KEY(`activity_id`) $CASCADE_ACTIVITIES )",
            )
        }
    }

    /** v8: saved bikes (D-89); the first one is made from the profile's bike weight and wheel size. */
    val MIGRATION_7_8: Migration = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_BIKES}` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                    "`profile_id` INTEGER NOT NULL, `weight_kg` REAL NOT NULL, " +
                    "`wheel_circumference_mm` INTEGER NOT NULL)",
            )
            BikeSeed.insertFirstBike(db)
        }
    }

    /**
     * v9: the bike of each ride and the parts of each bike (T7.3, D-93). Rides recorded before are given
     * the first bike (the only one most riders have).
     */
    val MIGRATION_8_9: Migration = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `${DbNames.TABLE_ACTIVITIES}` ADD COLUMN `bike_id` INTEGER")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_activities_bike_id` ON `${DbNames.TABLE_ACTIVITIES}` (`bike_id`)",
            )
            db.execSQL(
                "UPDATE `${DbNames.TABLE_ACTIVITIES}` SET `bike_id` = (SELECT MIN(`id`) FROM `${DbNames.TABLE_BIKES}`)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_BIKE_COMPONENTS}` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `bike_id` INTEGER NOT NULL, " +
                    "`type` TEXT NOT NULL, `name` TEXT NOT NULL, `installed_at` INTEGER NOT NULL, " +
                    "`initial_distance_m` REAL NOT NULL, `limit_m` REAL, " +
                    "FOREIGN KEY(`bike_id`) REFERENCES `${DbNames.TABLE_BIKES}`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_bike_components_bike_id` " +
                    "ON `${DbNames.TABLE_BIKE_COMPONENTS}` (`bike_id`)",
            )
        }
    }

    /** v10: the folding bike profile for existing installs (D-102); no schema change. */
    val MIGRATION_9_10: Migration = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            ProfileSeed.insertBuiltIns(db, BuiltInProfiles.FOLDING)
        }
    }

    /** v11: training objective and daily plan per activity profile (Phase 16, T16.1). */
    val MIGRATION_10_11: Migration = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_TRAINING_GOALS}` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `activity_profile_id` INTEGER NOT NULL, " +
                    "`goal` TEXT NOT NULL, `event_date` INTEGER, `updated_at` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`activity_profile_id`) $CASCADE_ACTIVITY_PROFILES )",
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_training_goals_activity_profile_id` " +
                    "ON `${DbNames.TABLE_TRAINING_GOALS}` (`activity_profile_id`)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_DAILY_PLANS}` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `activity_profile_id` INTEGER NOT NULL, " +
                    "`date_epoch_day` INTEGER NOT NULL, `day_type` TEXT NOT NULL, " +
                    "`target_duration_s` INTEGER NOT NULL, `reason` TEXT, `generated_at` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`activity_profile_id`) $CASCADE_ACTIVITY_PROFILES )",
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_daily_plans_date_epoch_day_activity_profile_id` " +
                    "ON `${DbNames.TABLE_DAILY_PLANS}` (`date_epoch_day`, `activity_profile_id`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_daily_plans_activity_profile_id` " +
                    "ON `${DbNames.TABLE_DAILY_PLANS}` (`activity_profile_id`)",
            )
        }
    }

    /** v12: routes can be derived from a ride ("Jadikan rute", T22.1). */
    val MIGRATION_11_12: Migration = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `${DbNames.TABLE_ROUTES}` ADD COLUMN `source_ride_id` INTEGER")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_routes_source_ride_id` " +
                    "ON `${DbNames.TABLE_ROUTES}` (`source_ride_id`)",
            )
        }
    }

    /** v13: components track whether a service notification was already sent (T22.2). */
    val MIGRATION_12_13: Migration = object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `${DbNames.TABLE_BIKE_COMPONENTS}` ADD COLUMN `notified_due` " +
                    "INTEGER NOT NULL DEFAULT 0",
            )
        }
    }

    /** v14: saved structured workouts (T23.2a). */
    val MIGRATION_13_14: Migration = object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_WORKOUTS}` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                    "`items_json` TEXT NOT NULL, `updated_at_ms` INTEGER NOT NULL)",
            )
        }
    }

    /** v15: the workout a ride followed, copied into the ride (T23.3a). */
    val MIGRATION_14_15: Migration = object : Migration(14, 15) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `${DbNames.TABLE_ACTIVITIES}` ADD COLUMN `workout_json` TEXT")
        }
    }

    /** v16 (T29.1a): the earlier ride a ride raced and its own time over the route; empty for every ride before it. */
    val MIGRATION_15_16: Migration = object : Migration(15, 16) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `${DbNames.TABLE_ACTIVITIES}` ADD COLUMN `ghost_activity_id` INTEGER")
            db.execSQL("ALTER TABLE `${DbNames.TABLE_ACTIVITIES}` ADD COLUMN `route_moving_ms` INTEGER")
        }
    }

    /** v17 (T27.3c): a ride's climb by GPS, kept when the terrain's replaces it; empty for every ride before it. */
    val MIGRATION_16_17: Migration = object : Migration(16, 17) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `${DbNames.TABLE_ACTIVITIES}` ADD COLUMN `gps_ascent_m` REAL")
            db.execSQL("ALTER TABLE `${DbNames.TABLE_ACTIVITIES}` ADD COLUMN `gps_descent_m` REAL")
        }
    }

    /** v18 (T31.5): the planner's points of a drawn route; empty for every route before it. */
    val MIGRATION_17_18: Migration = object : Migration(17, 18) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `${DbNames.TABLE_ROUTES}` ADD COLUMN `plan_json` TEXT")
        }
    }

    /** v19 (T37.4): what Strava got of a ride; a saved ride never changed before, so its own numbers. */
    val MIGRATION_18_19: Migration = object : Migration(18, 19) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val uploads = DbNames.TABLE_STRAVA_UPLOADS
            fun ofRide(column: String) =
                "(SELECT $column FROM `${DbNames.TABLE_ACTIVITIES}` WHERE id = `$uploads`.activity_id)"
            db.execSQL("ALTER TABLE `$uploads` ADD COLUMN `sent_distance_m` REAL")
            db.execSQL("ALTER TABLE `$uploads` ADD COLUMN `sent_moving_s` INTEGER")
            db.execSQL(
                "UPDATE `$uploads` SET sent_distance_m = ${ofRide("distance_m")}, " +
                    "sent_moving_s = ${ofRide("moving_s")}",
            )
        }
    }

    /** v20 (T38.5): tyre and air drag of a bike; empty = as estimated power was before. */
    val MIGRATION_19_20: Migration = object : Migration(19, 20) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `${DbNames.TABLE_BIKES}` ADD COLUMN `tyre` TEXT")
            db.execSQL("ALTER TABLE `${DbNames.TABLE_BIKES}` ADD COLUMN `cda_m2` REAL")
        }
    }

    /** v21 (T39.2): the badges the rider has. Empty: the app fills it from the rides at its next start. */
    val MIGRATION_20_21: Migration = object : Migration(20, 21) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_BADGES}` (`id` TEXT NOT NULL, " +
                    "`earned_at` INTEGER NOT NULL, `activity_id` INTEGER, `opened_at` INTEGER, `title` TEXT, " +
                    "`image` BLOB, PRIMARY KEY(`id`))",
            )
        }
    }

    /** v22 (T39.10): the spots each ride reached. Empty: the app fills it once it has the list of cities. */
    val MIGRATION_21_22: Migration = object : Migration(21, 22) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_RIDE_SPOTS}` (`activity_id` INTEGER NOT NULL, " +
                    "`min_lat` REAL, `min_lon` REAL, `max_lat` REAL, `max_lon` REAL, `spots` TEXT NOT NULL, " +
                    "`mark` INTEGER NOT NULL, PRIMARY KEY(`activity_id`), " +
                    "FOREIGN KEY(`activity_id`) $CASCADE_ACTIVITIES )",
            )
        }
    }

    /** v23 (T10.32): the rider's note on a ride. */
    val MIGRATION_22_23: Migration = object : Migration(22, 23) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `${DbNames.TABLE_ACTIVITIES}` ADD COLUMN `note` TEXT NOT NULL DEFAULT ''")
        }
    }

    private const val CASCADE_ACTIVITY_PROFILES =
        "REFERENCES `${DbNames.TABLE_ACTIVITY_PROFILES}`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE"
    private const val CASCADE_ACTIVITIES =
        "REFERENCES `${DbNames.TABLE_ACTIVITIES}`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE"
    private const val CASCADE_SEGMENTS =
        "REFERENCES `${DbNames.TABLE_SEGMENTS}`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE"

    private fun createBestEfforts(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_BEST_EFFORTS}` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `activity_id` INTEGER NOT NULL, " +
                "`profile_kind` TEXT NOT NULL, `type` TEXT NOT NULL, `key` TEXT NOT NULL, `value` REAL NOT NULL, " +
                "`start_t` INTEGER, `end_t` INTEGER, `is_pr` INTEGER NOT NULL, " +
                "FOREIGN KEY(`activity_id`) $CASCADE_ACTIVITIES )",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_best_efforts_activity_id` " +
                "ON `${DbNames.TABLE_BEST_EFFORTS}` (`activity_id`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_best_efforts_profile_kind_type_key_value` " +
                "ON `${DbNames.TABLE_BEST_EFFORTS}` (`profile_kind`, `type`, `key`, `value`)",
        )
    }

    private fun createSegments(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_SEGMENTS}` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`length_m` REAL NOT NULL, `gain_m` REAL NOT NULL, `avg_grade` REAL NOT NULL, " +
                "`start_lat` REAL NOT NULL, `start_lon` REAL NOT NULL, `end_lat` REAL NOT NULL, " +
                "`end_lon` REAL NOT NULL, `min_lat` REAL NOT NULL, `min_lon` REAL NOT NULL, " +
                "`max_lat` REAL NOT NULL, `max_lon` REAL NOT NULL, `created_from` TEXT NOT NULL, " +
                "`created_at` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_SEGMENT_POINTS}` (" +
                "`segment_id` INTEGER NOT NULL, `seq` INTEGER NOT NULL, `lat` REAL NOT NULL, " +
                "`lon` REAL NOT NULL, `cum_dist_m` REAL NOT NULL, PRIMARY KEY(`segment_id`, `seq`), " +
                "FOREIGN KEY(`segment_id`) $CASCADE_SEGMENTS )",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `${DbNames.TABLE_SEGMENT_EFFORTS}` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `segment_id` INTEGER NOT NULL, " +
                "`activity_id` INTEGER NOT NULL, `start_t` INTEGER NOT NULL, `end_t` INTEGER NOT NULL, " +
                "`elapsed_s` REAL NOT NULL, `avg_speed` REAL NOT NULL, `avg_hr` INTEGER, `avg_power` INTEGER, " +
                "`is_pr` INTEGER NOT NULL, FOREIGN KEY(`segment_id`) $CASCADE_SEGMENTS , " +
                "FOREIGN KEY(`activity_id`) $CASCADE_ACTIVITIES )",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_segment_efforts_segment_id_elapsed_s` " +
                "ON `${DbNames.TABLE_SEGMENT_EFFORTS}` (`segment_id`, `elapsed_s`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_segment_efforts_activity_id` " +
                "ON `${DbNames.TABLE_SEGMENT_EFFORTS}` (`activity_id`)",
        )
    }

    val ALL: List<Migration> =
        listOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
            MIGRATION_16_17,
            MIGRATION_17_18,
            MIGRATION_18_19,
            MIGRATION_19_20,
            MIGRATION_20_21,
            MIGRATION_21_22,
            MIGRATION_22_23,
        )
}

/** New installs get the built-in profiles and the first bike too (existing ones get them from migrations). */
private object SeedCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        ProfileSeed.insertBuiltIns(db)
        BikeSeed.insertFirstBike(db)
    }
}
