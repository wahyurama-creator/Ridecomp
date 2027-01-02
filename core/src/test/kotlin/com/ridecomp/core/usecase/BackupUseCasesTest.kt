package com.ridecomp.core.usecase

import com.ridecomp.core.config.DriveConfig
import com.ridecomp.core.engine.backup.BackupError
import com.ridecomp.core.engine.backup.BackupKey
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.model.DriveBackupInfo
import com.ridecomp.core.model.DriveBackupState
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBackupDatabase
import com.ridecomp.core.testing.FakeBackupFiles
import com.ridecomp.core.testing.FakeBackupManifestCodec
import com.ridecomp.core.testing.FakeBackupStateRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeDriveBackupStore
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.util.Outcome
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class BackupUseCasesTest {
    private val root: File = Files.createTempDirectory("backup-uc").toFile()
    private val clock = FakeClock()
    private val activities = FakeActivityRepository()
    private val database = FakeBackupDatabase(root)
    private val files = FakeBackupFiles(root)
    private val state = FakeBackupStateRepository()
    private val controller = FakeRideController()
    private val codec = FakeBackupManifestCodec()
    private val writer = BackupWriter(database, files, activities, codec, clock)

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    private fun create(dispatchers: TestDispatcherProvider) =
        CreateBackupUseCase(writer, files, state, controller, CoroutineScope(dispatchers.io), RecordingLogger())

    private suspend fun CreateBackupUseCase.result(uri: String, password: CharArray?): Outcome<Int, BackupError> {
        resultShown()
        invoke(uri, password)
        return status.filterIsInstance<FileBackupStatus.Finished>().first().result
    }

    private suspend fun finishedRides(count: Int) = repeat(count) {
        val id = activities.create(NewActivity("u$it", "Ride", it.toLong()))
        activities.finish(id, "Ride", RideTotals(), it + 1L)
    }

    @Test
    fun `encrypted backup round trip restores the database and fit files`() = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        finishedRides(2)
        File(files.fitDir, "Morning ride (1).fit").writeText("fit-a")
        val create = create(dispatchers)

        assertEquals(Outcome.Success(2), create.result(DOC, PASSWORD.toCharArray()))
        assertEquals(clock.nowMs(), state.lastBackupAtMs.value)

        val read = ReadBackupSummaryUseCase(files, codec, dispatchers)
        assertTrue(read.isEncrypted(DOC))
        assertEquals(Outcome.Failure(BackupError.WRONG_PASSWORD_OR_DAMAGED), read(DOC, "wrong".toCharArray()))
        val summary = assertNotNull((read(DOC, PASSWORD.toCharArray()) as? Outcome.Success)?.value)
        assertEquals(2, summary.manifest.activityCount)

        database.content = "current data"
        val restore = RestoreBackupUseCase(writer, database, files, codec, controller, dispatchers)
        assertTrue(restore(DOC, PASSWORD.toCharArray()) is Outcome.Success)
        assertEquals("rides", database.staged)
        assertEquals(listOf("fit-a"), files.restoredFit)
        // An emergency copy of the data before the restore exists, and temp folders are gone (SEC-BK-04).
        assertTrue(files.emergencyBackupFile().length() > 0)
        assertTrue(
            root.listFiles().orEmpty().none {
                it.name.startsWith("work") && it.listFiles().orEmpty().isNotEmpty()
            },
        )
    }

    @Test
    fun `a backup runs on its own, one at a time, and its result waits until it is shown`() = runTest {
        val create = create(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        finishedRides(2)
        val large = CompletableDeferred<Unit>().also { database.gate = it }
        create(DOC, null)
        create(OTHER_DOC, null)
        runCurrent()
        assertEquals(FileBackupStatus.Running, create.status.value)

        large.complete(Unit)
        runCurrent()
        assertEquals(FileBackupStatus.Finished(Outcome.Success(2)), create.status.value)
        assertFalse(File(root, OTHER_DOC).exists())
        create.resultShown()
        assertEquals(FileBackupStatus.Idle, create.status.value)
    }

    @Test
    fun `a ride that starts stops the backup, and nothing broken stays behind`() = runTest {
        val create = create(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        database.gate = CompletableDeferred()
        create(DOC, null)
        runCurrent()
        assertTrue(File(root, DOC).exists())

        controller.live.value = LiveRide(status = RideStatus.RECORDING)
        runCurrent()
        val stopped = FileBackupStatus.Finished(Outcome.Failure(BackupError.RIDE_IN_PROGRESS))
        assertEquals(stopped, create.status.value)
        assertFalse(File(root, DOC).exists())
        assertNull(state.lastBackupAtMs.value)
        assertTrue(root.listFiles().orEmpty().none { it.name.startsWith("work") })
    }

    @Test
    fun `a backup that fails removes its file, or says that it could not`() = runTest {
        val create = create(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        database.snapshotError = IOException("full")
        assertEquals(Outcome.Failure(BackupError.WRITE_FAILED), create.result(DOC, null))
        assertFalse(File(root, DOC).exists())

        files.canDelete = false
        assertEquals(Outcome.Failure(BackupError.BROKEN_FILE_LEFT), create.result(DOC, null))
    }

    @Test
    fun `any error of the chosen place is a message, not a crash`() = runTest {
        val create = create(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        files.openError = SecurityException("not yours any more")
        assertEquals(Outcome.Failure(BackupError.WRITE_FAILED), create.result(DOC, null))

        files.openError = null
        database.snapshotError = IllegalStateException("place is gone")
        assertEquals(Outcome.Failure(BackupError.WRITE_FAILED), create.result(DOC, null))
        assertFalse(File(root, DOC).exists())
    }

    @Test
    fun `a backup that cannot start removes the empty file of the picker, never an older backup`() = runTest {
        val create = create(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        controller.live.value = LiveRide(status = RideStatus.PAUSED)
        val picked = File(root, DOC).apply { createNewFile() }
        assertEquals(Outcome.Failure(BackupError.RIDE_IN_PROGRESS), create.result(DOC, null))
        assertFalse(picked.exists())

        controller.live.value = LiveRide()
        files.free = database.size
        picked.createNewFile()
        assertEquals(Outcome.Failure(BackupError.PHONE_FULL), create.result(DOC, null))
        assertFalse(picked.exists())

        picked.writeText("older backup")
        assertEquals(Outcome.Failure(BackupError.PHONE_FULL), create.result(DOC, null))
        assertEquals("older backup", picked.readText())
    }

    @Test
    fun `the last restore can be undone from its safety copy`() = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val create = create(dispatchers)
        val restore = RestoreBackupUseCase(writer, database, files, codec, controller, dispatchers)
        val find = FindSafetyCopyUseCase(files, dispatchers)
        assertNull(find())
        database.content = "old"
        create.result(DOC, null)
        database.content = "new rides"
        assertTrue(restore(DOC, null) is Outcome.Success)
        database.content = "old"

        val copy = assertNotNull(find())
        assertTrue(restore(copy.uri, null) is Outcome.Success)
        assertEquals("new rides", database.staged)
        // And that undo can be undone.
        assertTrue(restore(copy.uri, null) is Outcome.Success)
        assertEquals("old", database.staged)
    }

    @Test
    fun `a file that is gone is a message, not a crash`() = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val read = ReadBackupSummaryUseCase(files, codec, dispatchers)

        assertFalse(read.isEncrypted("gone"))
        assertEquals(Outcome.Failure(BackupError.WRITE_FAILED), read("gone", null))
    }

    @Test
    fun `no backup or restore during a ride, newer schemas and bad databases are refused`() = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val create = create(dispatchers)
        val restore = RestoreBackupUseCase(writer, database, files, codec, controller, dispatchers)
        assertTrue(create.result(DOC, null) is Outcome.Success)

        controller.live.value = LiveRide(status = RideStatus.RECORDING)
        assertEquals(Outcome.Failure(BackupError.RIDE_IN_PROGRESS), create.result(DOC, null))
        assertEquals(Outcome.Failure(BackupError.RIDE_IN_PROGRESS), restore(DOC, null))
        controller.live.value = LiveRide()

        val older =
            RestoreBackupUseCase(
                writer,
                FakeBackupDatabase(root, schemaVersion = 3),
                files,
                codec,
                controller,
                dispatchers,
            )
        assertEquals(Outcome.Failure(BackupError.NEWER_SCHEMA), older(DOC, null))

        database.stageError = BackupError.INVALID_DATABASE
        assertEquals(Outcome.Failure(BackupError.INVALID_DATABASE), restore(DOC, null))
        assertNull(database.staged)
    }

    @Test
    fun `reminder after 30 days and 5 new rides, snoozed for 7 days`() = runTest {
        val observe = ObserveBackupReminderUseCase(state, activities, clock, FakeDriveBackupStore(), controller)
        finishedRides(4)
        assertNull(observe().first())

        finishedRides(1)
        assertEquals(BackupReminder.File(daysSinceBackup = null, newActivities = 5), observe().first())

        state.recordBackup(clock.nowMs(), 5)
        finishedRides(5)
        assertNull(observe().first())
        clock.advanceBy((BackupReminderConfig.MIN_DAYS_SINCE_BACKUP + 1) * BackupReminderConfig.MS_PER_DAY)
        assertEquals(31, (observe().first() as? BackupReminder.File)?.daysSinceBackup)

        SnoozeBackupReminderUseCase(state, clock)()
        assertNull(observe().first())
        clock.advanceBy(BackupReminderConfig.SNOOZE_DAYS * BackupReminderConfig.MS_PER_DAY)
        assertNotNull(observe().first())
    }

    @Test
    fun `during a ride the saved rides are read once, and closing the card still works`() =
        runTest(UnconfinedTestDispatcher()) {
            finishedRides(5)
            val seen = mutableListOf<BackupReminder?>()
            val observe = ObserveBackupReminderUseCase(state, activities, clock, FakeDriveBackupStore(), controller)
            backgroundScope.launch { observe().collect { seen += it } }

            controller.live.value = LiveRide(status = RideStatus.RECORDING)
            finishedRides(3)
            assertEquals(BackupReminder.File(daysSinceBackup = null, newActivities = 5), seen.last())
            controller.live.value = LiveRide()
            assertEquals(BackupReminder.File(daysSinceBackup = null, newActivities = 8), seen.last())

            controller.live.value = LiveRide(status = RideStatus.PAUSED)
            SnoozeBackupReminderUseCase(state, clock)()
            assertNull(seen.last())
        }

    @Test
    fun `with Drive the card is about rides that are not there for a week, and the password once`() = runTest {
        val store =
            FakeDriveBackupStore(
                DriveBackupState(
                    "a@example.com",
                    BackupKey(ByteArray(1), ByteArray(1), 1),
                    "me",
                    passwordSetAtMs = clock.nowMs(),
                ),
            )
        val observe = ObserveBackupReminderUseCase(state, activities, clock, store, controller)
        finishedRides(6)
        assertNull(observe().first())

        store.update { it.copy(unsafeSinceMs = clock.nowMs(), last = DriveBackupInfo(1, 4, 1)) }
        assertNull(observe().first())
        clock.advanceBy(DriveConfig.OVERDUE_DAYS * BackupReminderConfig.MS_PER_DAY)
        assertEquals(BackupReminder.DriveBehind(2), observe().first())

        store.update { it.copy(unsafeSinceMs = null) }
        clock.advanceBy(DriveConfig.PASSWORD_CHECK_DAYS * BackupReminderConfig.MS_PER_DAY)
        assertEquals(BackupReminder.DrivePassword, observe().first())
        store.update { it.copy(isPasswordChecked = true) }
        assertNull(observe().first())
    }

    private companion object {
        const val DOC = "backup.rcbackup"
        const val OTHER_DOC = "other.rcbackup"
        const val PASSWORD = "kata-sandi-kuat"
    }
}
