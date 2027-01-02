package com.ridecomp.data.db

import androidx.sqlite.db.SupportSQLiteDatabase
import com.ridecomp.core.model.BuiltInProfiles
import java.io.File
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * JVM check that each migration creates exactly what Room exported for the new version (DATA-02), so a
 * hand-written SQL typo fails the build even without a device. The full migration test with data runs on
 * a device (androidTest/RideCompMigrationTest).
 */
class MigrationSqlTest {
    private fun executedSql(run: (SupportSQLiteDatabase) -> Unit): List<String> {
        val statements = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL") statements += args[0] as String
            null
        } as SupportSQLiteDatabase
        run(db)
        return statements
    }

    private fun exportedCreateSql(version: Int, table: String): List<String> {
        val json = File(SCHEMA_DIR, "$version.json").readText()
        val tableBlock = json.substringAfter("\"tableName\": \"$table\"").substringBefore("\"tableName\"")
        return Regex("\"createSql\": \"(.*?)\"").findAll(tableBlock)
            .map { it.groupValues[1].replace("\${TABLE_NAME}", table).replace("\\\"", "\"") }
            .toList()
    }

    @Test
    fun `migration 1 to 2 matches the exported sensors schema`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_1_2.migrate(it) }

        assertEquals(exportedCreateSql(2, DbNames.TABLE_SENSORS), executed)
    }

    @Test
    fun `migration 2 to 3 creates the exported profiles table and seeds the built-ins`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_2_3.migrate(it) }
        val (creates, inserts) = executed.partition { it.startsWith(CREATE) }

        assertEquals(exportedCreateSql(3, DbNames.TABLE_ACTIVITY_PROFILES), creates)
        assertEquals(BuiltInProfiles.FIRST.size, inserts.size)
    }

    @Test
    fun `migration 3 to 4 matches the exported contacts and incidents schema`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_3_4.migrate(it) }

        assertEquals(
            exportedCreateSql(4, DbNames.TABLE_EMERGENCY_CONTACTS) + exportedCreateSql(4, DbNames.TABLE_INCIDENTS),
            executed,
        )
    }

    @Test
    fun `migration 4 to 5 matches the exported route tables`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_4_5.migrate(it) }

        assertEquals(
            listOf(
                DbNames.TABLE_ROUTES,
                DbNames.TABLE_ROUTE_POINTS,
                DbNames.TABLE_ROUTE_CLIMBS,
                DbNames.TABLE_ROUTE_TURNS,
            ).flatMap { exportedCreateSql(5, it) },
            executed,
        )
    }

    @Test
    fun `migration 5 to 6 adds the analysis version and matches the exported Phase 4 tables`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_5_6.migrate(it) }
        val (alters, creates) = executed.partition { it.startsWith(ALTER) }

        assertEquals(1, alters.size)
        assertTrue(alters.single().contains("`analysis_version` INTEGER NOT NULL DEFAULT 0"))
        val schema = File(SCHEMA_DIR, "6.json").readText()
        assertTrue(schema.contains("\"columnName\": \"analysis_version\""))
        assertEquals(
            listOf(
                DbNames.TABLE_BEST_EFFORTS,
                DbNames.TABLE_SEGMENTS,
                DbNames.TABLE_SEGMENT_POINTS,
                DbNames.TABLE_SEGMENT_EFFORTS,
                DbNames.TABLE_DAILY_TRAINING,
            ).flatMap { exportedCreateSql(6, it) },
            creates,
        )
    }

    @Test
    fun `migration 6 to 7 matches the exported Strava uploads table`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_6_7.migrate(it) }

        assertEquals(exportedCreateSql(7, DbNames.TABLE_STRAVA_UPLOADS), executed)
    }

    @Test
    fun `migration 7 to 8 creates the exported bikes table and seeds the first bike`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_7_8.migrate(it) }
        val (creates, inserts) = executed.partition { it.startsWith(CREATE) }

        assertEquals(exportedCreateSql(8, DbNames.TABLE_BIKES), creates)
        assertEquals(1, inserts.size)
        assertTrue(inserts.single().startsWith("INSERT INTO `${DbNames.TABLE_BIKES}`"))
    }

    @Test
    fun `migration 8 to 9 adds the ride bike and the exported components table`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_8_9.migrate(it) }
        val creates = executed.filter { it.startsWith(CREATE) }

        assertTrue(executed.first().contains("ADD COLUMN `bike_id` INTEGER"))
        assertTrue(executed.any { it.startsWith("UPDATE `${DbNames.TABLE_ACTIVITIES}` SET `bike_id`") })
        assertTrue(exportedCreateSql(9, DbNames.TABLE_ACTIVITIES).contains(creates.first()))
        assertEquals(exportedCreateSql(9, DbNames.TABLE_BIKE_COMPONENTS), creates.drop(1))
    }

    @Test
    fun `migration 9 to 10 adds only the folding bike profile, 2 to 3 never adds it`() {
        val added = executedSql { RideCompMigrations.MIGRATION_9_10.migrate(it) }
        val first = executedSql { RideCompMigrations.MIGRATION_2_3.migrate(it) }
            .filter { it.startsWith("INSERT INTO `${DbNames.TABLE_ACTIVITY_PROFILES}`") }

        assertEquals(1, added.size)
        assertTrue(added.single().startsWith("INSERT INTO `${DbNames.TABLE_ACTIVITY_PROFILES}`"))
        assertEquals(BuiltInProfiles.ALL.size - 1, first.size)
    }

    @Test
    fun `migration 10 to 11 matches the exported training goal and daily plan tables`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_10_11.migrate(it) }

        assertEquals(
            listOf(DbNames.TABLE_TRAINING_GOALS, DbNames.TABLE_DAILY_PLANS).flatMap { exportedCreateSql(11, it) },
            executed,
        )
    }

    @Test
    fun `migration 13 to 14 matches the exported workouts table`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_13_14.migrate(it) }

        assertEquals(exportedCreateSql(14, DbNames.TABLE_WORKOUTS), executed)
    }

    @Test
    fun `migration 14 to 15 adds only the nullable workout copy of a ride`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_14_15.migrate(it) }

        assertEquals(listOf("ALTER TABLE `${DbNames.TABLE_ACTIVITIES}` ADD COLUMN `workout_json` TEXT"), executed)
        assertTrue(exportedCreateSql(15, DbNames.TABLE_ACTIVITIES).first().contains("`workout_json` TEXT"))
    }

    @Test
    fun `migration 15 to 16 adds only the nullable ghost and route time of a ride`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_15_16.migrate(it) }

        assertEquals(
            listOf("ghost_activity_id", "route_moving_ms").map { column ->
                "ALTER TABLE `${DbNames.TABLE_ACTIVITIES}` ADD COLUMN `$column` INTEGER"
            },
            executed,
        )
        assertTrue(exportedCreateSql(16, DbNames.TABLE_ACTIVITIES).first().contains("`route_moving_ms` INTEGER"))
    }

    @Test
    fun `migration 16 to 17 adds only the nullable gps climb of a ride`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_16_17.migrate(it) }

        assertEquals(
            listOf("gps_ascent_m", "gps_descent_m").map { column ->
                "ALTER TABLE `${DbNames.TABLE_ACTIVITIES}` ADD COLUMN `$column` REAL"
            },
            executed,
        )
        assertTrue(exportedCreateSql(17, DbNames.TABLE_ACTIVITIES).first().contains("`gps_descent_m` REAL"))
    }

    @Test
    fun `migration 17 to 18 adds only the nullable plan of a drawn route`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_17_18.migrate(it) }

        assertEquals(listOf("ALTER TABLE `${DbNames.TABLE_ROUTES}` ADD COLUMN `plan_json` TEXT"), executed)
        assertTrue(exportedCreateSql(18, DbNames.TABLE_ROUTES).first().contains("`plan_json` TEXT"))
    }

    @Test
    fun `migration 18 to 19 adds what was sent to Strava and fills it for rides already there`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_18_19.migrate(it) }

        val table = DbNames.TABLE_STRAVA_UPLOADS
        assertEquals(
            listOf(
                "ALTER TABLE `$table` ADD COLUMN `sent_distance_m` REAL",
                "ALTER TABLE `$table` ADD COLUMN `sent_moving_s` INTEGER",
            ),
            executed.filter { it.startsWith(ALTER) },
        )
        assertEquals(1, executed.count { it.startsWith("UPDATE `$table` SET sent_distance_m = ") })
        val created = exportedCreateSql(19, table).first()
        assertTrue(created.contains("`sent_distance_m` REAL") && created.contains("`sent_moving_s` INTEGER"))
    }

    @Test
    fun `migration 19 to 20 adds an empty tyre and CdA to every bike`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_19_20.migrate(it) }

        val table = DbNames.TABLE_BIKES
        assertEquals(
            listOf("ALTER TABLE `$table` ADD COLUMN `tyre` TEXT", "ALTER TABLE `$table` ADD COLUMN `cda_m2` REAL"),
            executed,
        )
        val created = exportedCreateSql(20, table).first()
        assertTrue(created.contains("`tyre` TEXT") && created.contains("`cda_m2` REAL"))
    }

    @Test
    fun `migration 20 to 21 creates the exported badges table`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_20_21.migrate(it) }

        assertEquals(exportedCreateSql(21, DbNames.TABLE_BADGES), executed)
    }

    @Test
    fun `migration 21 to 22 creates the exported ride spots table`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_21_22.migrate(it) }

        assertEquals(exportedCreateSql(22, DbNames.TABLE_RIDE_SPOTS), executed)
    }

    @Test
    fun `migration 22 to 23 gives every ride an empty note`() {
        val executed = executedSql { RideCompMigrations.MIGRATION_22_23.migrate(it) }

        assertEquals(listOf("ALTER TABLE `activities` ADD COLUMN `note` TEXT NOT NULL DEFAULT ''"), executed)
        assertTrue(exportedCreateSql(23, DbNames.TABLE_ACTIVITIES).first().contains("`note` TEXT NOT NULL DEFAULT ''"))
    }

    @Test
    fun `every schema version has a migration path`() {
        val versions = File(SCHEMA_DIR).listFiles().orEmpty().mapNotNull { it.nameWithoutExtension.toIntOrNull() }

        assertEquals(RideCompDatabase.VERSION, versions.max())
        assertTrue(RideCompMigrations.ALL.size == RideCompDatabase.VERSION - 1)
    }

    private companion object {
        const val CREATE = "CREATE"
        const val ALTER = "ALTER"
        const val SCHEMA_DIR = "schemas/com.ridecomp.data.db.RideCompDatabase"
    }
}
