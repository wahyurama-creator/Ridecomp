package com.ridecomp.feature.settings

import androidx.lifecycle.viewModelScope
import com.ridecomp.core.engine.backup.BackupError
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeAppRestarter
import com.ridecomp.core.testing.FakeBackupDatabase
import com.ridecomp.core.testing.FakeBackupFiles
import com.ridecomp.core.testing.FakeBackupManifestCodec
import com.ridecomp.core.testing.FakeBackupStateRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.RecordingLogger
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.BackupWriter
import com.ridecomp.core.usecase.CreateBackupUseCase
import com.ridecomp.core.usecase.FindSafetyCopyUseCase
import com.ridecomp.core.usecase.ObserveHistoryCountUseCase
import com.ridecomp.core.usecase.ObserveLastBackupUseCase
import com.ridecomp.core.usecase.ReadBackupSummaryUseCase
import com.ridecomp.core.usecase.RestartAfterRestoreUseCase
import com.ridecomp.core.usecase.RestoreBackupUseCase
import com.ridecomp.core.usecase.SuggestBackupFileNameUseCase
import com.ridecomp.feature.settings.viewmodel.BackupMessage
import com.ridecomp.feature.settings.viewmodel.BackupUiEvent
import com.ridecomp.feature.settings.viewmodel.BackupUseCases
import com.ridecomp.feature.settings.viewmodel.BackupViewModel
import com.ridecomp.feature.settings.viewmodel.RestoreStep
import java.io.File
import java.nio.file.Files
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class BackupViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val root: File = Files.createTempDirectory("backup-vm").toFile()
    private val database = FakeBackupDatabase(root)
    private val restarter = FakeAppRestarter()
    private val files = FakeBackupFiles(root)
    private val codec = FakeBackupManifestCodec()
    private val clock = FakeClock()
    private val dispatchers = TestDispatcherProvider(dispatcher)
    private val controller = FakeRideController()
    private val writer = BackupWriter(database, files, FakeActivityRepository(), codec, clock)
    private val state = FakeBackupStateRepository()
    private val create =
        CreateBackupUseCase(writer, files, state, controller, CoroutineScope(dispatcher), RecordingLogger())

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        root.deleteRecursively()
    }

    private fun viewModel() = BackupViewModel(
        BackupUseCases(
            ObserveLastBackupUseCase(state),
            SuggestBackupFileNameUseCase(clock, ZoneOffset.UTC),
            create,
            ReadBackupSummaryUseCase(files, codec, dispatchers),
            RestoreBackupUseCase(writer, database, files, codec, controller, dispatchers),
            RestartAfterRestoreUseCase(restarter),
            ObserveHistoryCountUseCase(FakeActivityRepository()),
            FindSafetyCopyUseCase(files, dispatchers),
        ),
    )

    /** Starts a backup without a password that lasts until [FakeBackupDatabase.gate] opens, and leaves the page. */
    private fun startAndLeave() {
        database.gate = CompletableDeferred()
        val page = viewModel()
        page.onEvent(BackupUiEvent.PasswordEnabled(false))
        page.onEvent(BackupUiEvent.CreateTo(DOC))
        assertTrue(page.uiState.value.isWorking)
        page.viewModelScope.cancel()
    }

    @Test
    fun `a backup goes on when its page is left, and the page opened again shows it once`() {
        startAndLeave()
        val again = viewModel()
        assertTrue(again.uiState.value.isWorking)
        assertEquals(BackupMessage.Creating, again.uiState.value.message)

        database.gate?.complete(Unit)
        assertEquals(BackupMessage.Created(0), again.uiState.value.message)
        assertFalse(again.uiState.value.isWorking)
        assertEquals(null, viewModel().uiState.value.message)
    }

    @Test
    fun `a backup from Drive is opened after the one that runs`() {
        File(root, "drive").writeText("no backup")
        startAndLeave()
        val page = viewModel()
        page.onEvent(BackupUiEvent.OpenFrom("drive"))
        assertEquals(BackupMessage.Creating, page.uiState.value.message)

        database.gate?.complete(Unit)
        assertEquals(BackupMessage.Failed(BackupError.NOT_A_BACKUP), page.uiState.value.message)
    }

    @Test
    fun `password must be long enough and repeated, then backup, unlock and two-step restore`() {
        val viewModel = viewModel()
        assertTrue(viewModel.suggestedFileName.startsWith("RideComp_backup_"))
        assertFalse(viewModel.uiState.value.canCreate)

        viewModel.onEvent(BackupUiEvent.Password("rahasia1"))
        viewModel.onEvent(BackupUiEvent.PasswordConfirm("rahasia2"))
        assertFalse(viewModel.uiState.value.canCreate)
        viewModel.onEvent(BackupUiEvent.PasswordConfirm("rahasia1"))
        viewModel.onEvent(BackupUiEvent.CreateTo(DOC))
        assertEquals(BackupMessage.Created(0), viewModel.uiState.value.message)
        assertEquals("", viewModel.uiState.value.password)

        viewModel.onEvent(BackupUiEvent.OpenFrom(DOC))
        assertIs<RestoreStep.NeedsPassword>(viewModel.uiState.value.restore)
        viewModel.onEvent(BackupUiEvent.RestorePassword("rahasia1"))
        viewModel.onEvent(BackupUiEvent.Unlock)
        val summary = assertIs<RestoreStep.Summary>(viewModel.uiState.value.restore)
        assertFalse(summary.isFinalConfirm)

        viewModel.onEvent(BackupUiEvent.ConfirmRestore)
        assertEquals(null, database.staged)
        viewModel.onEvent(BackupUiEvent.ConfirmRestore)
        assertEquals(RestoreStep.Done, viewModel.uiState.value.restore)
        assertEquals("rides", database.staged)

        viewModel.onEvent(BackupUiEvent.Restart)
        assertEquals(1, restarter.restarts)
    }

    private companion object {
        const val DOC = "vm.rcbackup"
    }
}
