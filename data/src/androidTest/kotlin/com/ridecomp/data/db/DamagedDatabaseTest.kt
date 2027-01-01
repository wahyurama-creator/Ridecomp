package com.ridecomp.data.db

import android.database.sqlite.SQLiteDatabaseCorruptException
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ridecomp.core.model.BuiltInProfiles
import com.ridecomp.core.repository.DamageNoticeRepository
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.data.backup.PendingRestore
import com.ridecomp.data.repository.DamageNoticeRepositoryImpl
import java.io.File
import java.io.RandomAccessFile
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Device test (T10.22): Android deletes a database it finds damaged; the rides in it must not go with it. */
@RunWith(AndroidJUnit4::class)
class DamagedDatabaseTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), RideCompDatabase::class.java)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val live = context.getDatabasePath(DbNames.DATABASE_FILE)

    @Before
    @After
    fun removeFiles() {
        live.parentFile?.listFiles { file -> file.name.startsWith(live.name) }?.forEach { it.delete() }
    }

    @Test
    fun a_damaged_page_costs_no_rides_wherever_it_is() {
        // Before that come the pages that say which tables there are.
        for (percent in 40..95 step 5) {
            removeFiles()
            use { fill(it) }
            damage(pages() * percent / 100)

            readEverything()

            use {
                assertEquals(RIDES, it.count("activities"), "rides, page at $percent%")
                assertTrue(it.count("track_points") > RIDES * POINTS * 9 / 10, "points, page at $percent%")
                assertEquals("ok", it.text("PRAGMA integrity_check"))
                assertEquals(0, it.query("PRAGMA foreign_key_check").use { rows -> rows.count })
            }
            assertTrue(damaged(1).exists(), "the damaged file is kept, page at $percent%")
        }
    }

    @Test
    fun without_a_bike_a_profile_or_the_mark_of_room_the_rides_still_open() {
        val lost = use { db ->
            fill(db)
            listOf("bikes", "activity_profiles", "room_master_table").map {
                db.text("SELECT rootpage FROM sqlite_master WHERE name = '$it'").toInt()
            }
        }
        // SQLite counts its pages from 1.
        lost.forEach { damage(it - 1) }

        readEverything()

        use {
            assertEquals(RIDES, it.count("activities"))
            assertEquals(1, it.count("bikes"))
            assertEquals(BuiltInProfiles.ALL.size, it.count("activity_profiles"))
        }
    }

    @Test
    fun a_file_that_cannot_be_read_is_kept_as_it_was() {
        use { fill(it) }
        damage(0)
        val before = live.readBytes()

        readEverything()

        use { assertEquals(0, it.count("activities")) }
        assertContentEquals(before, damaged(1).readBytes())
    }

    @Test
    fun a_rescue_that_was_cut_off_is_done_again() {
        use { fill(it) }
        damage(pages() / 2)
        File(live.path + ".rescue").writeBytes(ByteArray(PAGE) { 1 })

        readEverything()

        use { assertEquals(RIDES, it.count("activities")) }
        assertEquals(setOf(live.name, live.name + ".damaged1", live.name + ".notice"), files())
    }

    @Test
    fun damage_found_while_writing_costs_no_rides() {
        use { fill(it) }
        damage(pages() / 2)

        try {
            use { db ->
                db.beginTransaction()
                db.execSQL("UPDATE activities SET name = 'half' WHERE id = 1")
                db.query("SELECT * FROM track_points ORDER BY rowid").use { while (it.moveToNext()) it.getString(0) }
            }
        } catch (_: SQLiteDatabaseCorruptException) {
            // Expected.
        }
        readEverything()

        use {
            assertEquals(RIDES, it.count("activities"))
            assertEquals("Ride 1", it.text("SELECT name FROM activities WHERE id = 1"))
        }
    }

    @Test
    fun a_ride_goes_on_when_damage_is_found_during_it() {
        use { fill(it) }
        damage(rowsPage())

        use { db ->
            assertFailsWith<SQLiteDatabaseCorruptException> { db.readAll("track_points") }
            db.execSQL(
                "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                    "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at, analysis_version) " +
                    "VALUES (99, 'u99', 'Now', 'finished', 99, 60, 50, 400.0, 3.0, 2.0, 8.0, 10.0, 2, 0)",
            )
            db.execSQL("INSERT INTO track_points (activity_id, t, lat, distance_m) VALUES (99, 1, -7.5, 1)")
        }

        use {
            assertEquals(RIDES + 1, it.count("activities"))
            assertEquals("Now", it.text("SELECT name FROM activities WHERE id = 99"))
            assertEquals("1", it.text("SELECT COUNT(*) FROM track_points WHERE activity_id = 99"))
            assertEquals("ok", it.text("PRAGMA integrity_check"))
        }
        assertTrue(hasNotice())
    }

    @Test
    fun the_first_damaged_file_is_never_written_over() {
        use { fill(it) }
        damage(0)
        val first = live.readBytes()
        readEverything()
        repeat(TIMES) {
            damage(0)
            readEverything()
        }

        // The last place is used again, without what is left of the file before it.
        File(damaged(MAX_KEPT).path + "-wal").writeBytes(first)
        damage(0)
        readEverything()

        assertFalse(File(damaged(MAX_KEPT).path + "-wal").exists())
        assertContentEquals(first, damaged(1).readBytes())
        assertTrue(live.parentFile!!.listFiles { file -> "damaged" in file.name }!!.size <= MAX_KEPT)
    }

    @Test
    fun damage_found_during_an_update_from_0_10_2_costs_no_rides() {
        helper.createDatabase(DbNames.DATABASE_FILE, VERSION_0_10_2).use(::fill)
        damage(pages() / 2)

        readEverything()

        use {
            assertEquals(RIDES, it.count("activities"))
            assertEquals(RideCompDatabase.VERSION, it.version)
        }
    }

    @Test
    fun a_sound_database_is_left_alone() {
        use { fill(it) }
        readEverything()
        use { assertEquals(RIDES, it.count("activities")) }
        assertFalse(damaged(1).exists())
        assertFalse(hasNotice())
    }

    @Test
    fun the_rider_is_told_once_for_each_damage() {
        use { fill(it) }
        repeat(2) {
            damage(pages() / 2)
            readEverything()
            assertTrue(hasNotice())
            assertTrue(hasNotice(), "still there at the next start")

            notice { it.dismiss() }

            assertFalse(hasNotice())
        }
    }

    @Test
    fun a_restored_backup_takes_the_notice_away() {
        use { fill(it) }
        val backup = File(context.cacheDir, "backup.db")
        live.copyTo(backup, overwrite = true)
        damage(pages() / 2)
        readEverything()
        assertTrue(hasNotice())

        PendingRestore.stage(context, backup)

        assertFalse(hasNotice())
        backup.delete()
    }

    @Test
    fun a_rescue_that_cannot_be_done_now_waits_for_the_next_start() {
        use { fill(it) }
        damage(pages() / 2)
        readEverything()
        // Nothing can be written there, as on a full phone.
        val inTheWay = File(live.path + ".rescue").apply { mkdir() }
        File(inTheWay, "file").createNewFile()

        use { assertEquals(RIDES, it.count("activities")) }
        assertFalse(damaged(1).exists())

        inTheWay.deleteRecursively()
        use { assertEquals("ok", it.text("PRAGMA integrity_check")) }
        assertTrue(damaged(1).exists())
    }

    @Test
    fun a_backup_restored_before_the_rescue_takes_its_place() {
        use { fill(it) }
        val backup = File(context.cacheDir, "backup.db")
        live.copyTo(backup, overwrite = true)
        damage(pages() / 2)
        readEverything()

        PendingRestore.stage(context, backup)

        assertFalse(hasNotice())
        use { assertEquals(RIDES * POINTS, it.count("track_points")) }
        assertEquals(setOf(live.name), files())
        backup.delete()
    }

    private fun hasNotice(): Boolean = notice { it.isPending() }

    private fun <T> notice(block: suspend (DamageNoticeRepository) -> T): T {
        val database = RideCompDatabase.build(context)
        return try {
            runBlocking { block(DamageNoticeRepositoryImpl(context, database, TestDispatchers)) }
        } finally {
            database.close()
        }
    }

    private object TestDispatchers : DispatcherProvider {
        override val main = Dispatchers.Unconfined
        override val default = Dispatchers.Unconfined
        override val io = Dispatchers.Unconfined
    }

    /** Without what SQLite keeps next to an open database. */
    private fun files() = live.parentFile!!.list { _, name -> name.startsWith(live.name) }!!
        .filterNot { it.endsWith("-wal") || it.endsWith("-shm") || it.endsWith("-journal") }.toSet()

    private fun damaged(number: Int) = File(live.path + ".damaged$number")

    private fun <T> use(block: (SupportSQLiteDatabase) -> T): T {
        val database = RideCompDatabase.build(context)
        return try {
            block(database.openHelper.writableDatabase)
        } finally {
            database.close()
        }
    }

    /** As the app does; where the damage is found the app stops, and the next start opens the file again. */
    private fun readEverything() {
        try {
            use { db ->
                listOf("activities", "track_points").forEach { table ->
                    db.readAll(table)
                    db.query("SELECT * FROM $table ORDER BY 1, 2").use { while (it.moveToNext()) it.getString(0) }
                }
            }
        } catch (_: SQLiteDatabaseCorruptException) {
            // Expected.
        }
    }

    private fun SupportSQLiteDatabase.readAll(table: String) =
        query("SELECT * FROM $table ORDER BY rowid").use { while (it.moveToNext()) it.getString(0) }

    private fun fill(db: SupportSQLiteDatabase) {
        db.beginTransaction()
        for (ride in 1..RIDES) {
            db.execSQL(
                "INSERT INTO activities (id, uuid, name, status, started_at, elapsed_s, moving_s, distance_m, " +
                    "ascent_m, descent_m, avg_speed, max_speed, last_checkpoint_at, analysis_version) " +
                    "VALUES ($ride, 'u$ride', 'Ride $ride', 'finished', $ride, 60, 50, 400.0, 3.0, 2.0, 8.0, 10.0, 2, 0)",
            )
        }
        for (ride in 1..RIDES) {
            for (t in 1..POINTS) {
                db.execSQL("INSERT INTO track_points (activity_id, t, lat, distance_m) VALUES ($ride, $t, -7.5, $t)")
            }
        }
        db.setTransactionSuccessful()
        db.endTransaction()
    }

    private fun pages(): Int = (live.length() / PAGE).toInt()

    /** In the middle of the file, among the track points; every other page there is their index. */
    private fun rowsPage(): Int = RandomAccessFile(live, "r").use { file ->
        (pages() / 2 until pages()).first { page ->
            file.seek(page.toLong() * PAGE)
            file.read() == TABLE_LEAF
        }
    }

    private fun damage(page: Int) = RandomAccessFile(live, "rw").use {
        it.seek(page.toLong() * PAGE)
        it.write(ByteArray(PAGE) { i -> (i * 31 + 7).toByte() })
    }

    private fun SupportSQLiteDatabase.count(table: String) = text("SELECT COUNT(*) FROM $table").toInt()

    private fun SupportSQLiteDatabase.text(sql: String): String = query(sql).use {
        it.moveToFirst()
        it.getString(0)
    }

    private companion object {
        const val RIDES = 40
        const val POINTS = 300
        const val PAGE = 4096

        /** First byte of a page with the rows of a table. */
        const val TABLE_LEAF = 13
        const val TIMES = 5
        const val MAX_KEPT = 3
        const val VERSION_0_10_2 = 10
    }
}
