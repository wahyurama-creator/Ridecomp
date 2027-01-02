package com.ridecomp.feature.sensors

import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.sensors.BleConfig
import com.ridecomp.core.engine.sensors.DiscoveredSensor
import com.ridecomp.core.engine.sensors.HeartRateMeasurement
import com.ridecomp.core.engine.sensors.SavedSensor
import com.ridecomp.core.engine.sensors.SensorCheck
import com.ridecomp.core.engine.sensors.SensorCheckMetric
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.core.engine.sensors.SensorProbeResult
import com.ridecomp.core.engine.sensors.SensorReading
import com.ridecomp.core.engine.sensors.ZeroOffsetResult
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.testing.FakeBleScanner
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakePowerMeterCalibrator
import com.ridecomp.core.testing.FakeRideController
import com.ridecomp.core.testing.FakeSensorConnector
import com.ridecomp.core.testing.FakeSensorProbe
import com.ridecomp.core.testing.FakeSensorRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.usecase.CalibratePowerMeterUseCase
import com.ridecomp.core.usecase.CheckSensorUseCase
import com.ridecomp.core.usecase.ForgetSensorUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveSavedSensorsUseCase
import com.ridecomp.core.usecase.PairSensorUseCase
import com.ridecomp.core.usecase.ScanBlocker
import com.ridecomp.core.usecase.ScanSensorsUseCase
import com.ridecomp.feature.sensors.viewmodel.Calibration
import com.ridecomp.feature.sensors.viewmodel.CheckedSensor
import com.ridecomp.feature.sensors.viewmodel.SavedSensorUseCases
import com.ridecomp.feature.sensors.viewmodel.SensorsUiEvent
import com.ridecomp.feature.sensors.viewmodel.SensorsViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class SensorsViewModelTest {
    private val repository = FakeSensorRepository()
    private val scanner = FakeBleScanner()
    private val probe = FakeSensorProbe()
    private val connector = FakeSensorConnector()
    private val calibrator = FakePowerMeterCalibrator()
    private val controller = FakeRideController()
    private val clock = FakeClock()
    private val gtr3 = DiscoveredSensor("11:22", "GTR 3", emptySet(), -55)
    private val hrm = DiscoveredSensor("AA:BB", "HRM-Dual", setOf(SensorKind.HEART_RATE), -70)
    private val powerMeter = DiscoveredSensor("CC:DD", null, setOf(SensorKind.POWER), -50)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = SensorsViewModel(
        SavedSensorUseCases(
            ObserveSavedSensorsUseCase(repository),
            ForgetSensorUseCase(repository),
            CalibratePowerMeterUseCase(calibrator, controller),
        ),
        ScanSensorsUseCase(scanner),
        PairSensorUseCase(repository, FakeClock()),
        CheckSensorUseCase(probe, connector, clock),
        ObserveRideSettingsUseCase(FakeSettingsRepository()),
    )

    private fun connect(sensor: DiscoveredSensor) {
        val now = clock.nowMs()
        sensor.kinds.forEach {
            connector.readingsFlow.tryEmit(SensorReading.Connection(it, isConnected = true, now, sensor.address))
        }
        connector.readingsFlow.tryEmit(
            SensorReading.HeartRate(HeartRateMeasurement(96, emptyList()), now, sensor.address),
        )
    }

    @Test
    fun `checking shows the live value and saves nothing until the rider says so`() = runTest {
        scanner.results = listOf(hrm)
        scanner.isEndless = true
        val viewModel = viewModel()
        viewModel.onEvent(SensorsUiEvent.StartScan)

        viewModel.onEvent(SensorsUiEvent.Check(hrm, fallbackName = "Unnamed"))
        assertEquals(CheckedSensor(hrm, "HRM-Dual"), viewModel.uiState.value.checking)
        // Scanning and connecting would compete for the radio.
        assertFalse(viewModel.uiState.value.isScanning)

        connect(hrm)
        advanceTimeBy(1_001)
        val live = SensorCheck.Live(hrm, SensorCheckMetric.HEART_RATE, 96.0, isConnected = true)
        assertEquals(live, viewModel.uiState.value.checking?.check)
        assertTrue(viewModel.uiState.value.saved.isEmpty())

        viewModel.onEvent(SensorsUiEvent.SaveChecked)
        assertNull(viewModel.uiState.value.checking)
        assertEquals(listOf("HRM-Dual"), viewModel.uiState.value.saved.map { it.name })
        assertEquals(0, connector.activeCollectors)
    }

    private val meter = SavedSensor("CC:DD", "Power Meter", setOf(SensorKind.POWER))

    @Test
    fun `the zero of a power meter is set after the steps, and again when it did not work`() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(SensorsUiEvent.AskCalibration(meter))
        assertEquals(Calibration(meter), viewModel.uiState.value.calibration)
        assertNull(calibrator.connected)

        viewModel.onEvent(SensorsUiEvent.StartCalibration)
        // A second tap does not start a second one.
        viewModel.onEvent(SensorsUiEvent.StartCalibration)
        assertEquals(Calibration(meter, isRunning = true), viewModel.uiState.value.calibration)
        assertEquals("CC:DD", calibrator.connected)
        calibrator.answer.complete(ZeroOffsetResult.Refused)
        assertEquals(Calibration(meter, result = ZeroOffsetResult.Refused), viewModel.uiState.value.calibration)

        calibrator.answer = CompletableDeferred()
        viewModel.onEvent(SensorsUiEvent.StartCalibration)
        calibrator.answer.complete(ZeroOffsetResult.Done(842))
        assertEquals(Calibration(meter, result = ZeroOffsetResult.Done(842)), viewModel.uiState.value.calibration)
    }

    @Test
    fun `closing the sheet lets the power meter go`() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(SensorsUiEvent.AskCalibration(meter))
        viewModel.onEvent(SensorsUiEvent.StartCalibration)

        viewModel.onEvent(SensorsUiEvent.CloseCalibration)

        assertNull(calibrator.connected)
        calibrator.answer.complete(ZeroOffsetResult.Done(842))
        assertNull(viewModel.uiState.value.calibration)
    }

    @Test
    fun `during a ride the power meter stays with the ride`() = runTest {
        val viewModel = viewModel()
        for (status in listOf(RideStatus.RECORDING, RideStatus.PAUSED, RideStatus.AUTO_PAUSED)) {
            controller.live.value = LiveRide(status = status)
            assertFalse(viewModel.uiState.value.canCalibrate, "$status")
            viewModel.onEvent(SensorsUiEvent.AskCalibration(meter))
            assertNull(viewModel.uiState.value.calibration, "$status")
        }

        controller.live.value = LiveRide()
        assertTrue(viewModel.uiState.value.canCalibrate)
        viewModel.onEvent(SensorsUiEvent.AskCalibration(meter))
        assertEquals(Calibration(meter), viewModel.uiState.value.calibration)
    }

    @Test
    fun `without bluetooth the rider is told so instead`() = runTest {
        scanner.isEnabled = false
        val viewModel = viewModel()

        viewModel.onEvent(SensorsUiEvent.AskCalibration(meter))

        assertEquals(ScanBlocker.BLUETOOTH_OFF, viewModel.uiState.value.blocker)
        assertNull(viewModel.uiState.value.calibration)
    }

    @Test
    fun `not mine lets the sensor go and keeps the list`() = runTest {
        scanner.results = listOf(hrm, powerMeter)
        val viewModel = viewModel()
        viewModel.onEvent(SensorsUiEvent.StartScan)
        viewModel.onEvent(SensorsUiEvent.Check(hrm, fallbackName = "Unnamed"))
        assertEquals(1, connector.activeCollectors)

        viewModel.onEvent(SensorsUiEvent.CloseCheck)

        assertNull(viewModel.uiState.value.checking)
        assertEquals(0, connector.activeCollectors)
        assertEquals(listOf("AA:BB", "CC:DD"), viewModel.uiState.value.discovered.map { it.address })
        assertTrue(viewModel.uiState.value.saved.isEmpty())
    }

    @Test
    fun `a sensor out of reach can be tried again`() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(SensorsUiEvent.Check(hrm, fallbackName = "Unnamed"))
        clock.advanceBy(BleConfig.CONNECT_TIMEOUT_MS)
        advanceTimeBy(1_001)
        assertEquals<SensorCheck?>(SensorCheck.Unreachable, viewModel.uiState.value.checking?.check)

        viewModel.onEvent(SensorsUiEvent.Check(hrm, fallbackName = "Unnamed"))
        assertEquals<SensorCheck?>(SensorCheck.Connecting, viewModel.uiState.value.checking?.check)
        assertEquals(1, connector.activeCollectors)

        // The test clock stands still: left open, this check would wait forever.
        viewModel.onEvent(SensorsUiEvent.CloseCheck)
        assertEquals(0, connector.activeCollectors)
    }

    @Test
    fun `a device from the wide scan is saved as what it turns out to be`() = runTest {
        scanner.results = listOf(hrm)
        scanner.wideResults = listOf(gtr3)
        probe.results[gtr3.address] =
            SensorProbeResult.Supported(setOf(SensorKind.HEART_RATE), isTrainer = false, isGloryFitWatch = true)
        val viewModel = viewModel()
        viewModel.onEvent(SensorsUiEvent.WideScan(isOn = true))
        viewModel.onEvent(SensorsUiEvent.StartScan)
        assertEquals(setOf("AA:BB", "11:22"), viewModel.uiState.value.discovered.map { it.address }.toSet())

        viewModel.onEvent(SensorsUiEvent.Check(gtr3, fallbackName = "Unnamed"))
        connect(gtr3.copy(kinds = setOf(SensorKind.HEART_RATE)))
        advanceTimeBy(1_001)
        viewModel.onEvent(SensorsUiEvent.SaveChecked)

        val saved = repository.getAutoConnect().single()
        assertEquals(setOf(SensorKind.HEART_RATE), saved.kinds)
        assertTrue(saved.isGloryFitWatch)
    }

    @Test
    fun `a watch that keeps its heart rate to its own app is not saved, and the rider is told why`() = runTest {
        probe.results[gtr3.address] = SensorProbeResult.NoSupportedService
        val viewModel = viewModel()

        viewModel.onEvent(SensorsUiEvent.Check(gtr3, fallbackName = "Unnamed"))

        assertNull(viewModel.uiState.value.checking)
        assertEquals("GTR 3", viewModel.uiState.value.unsupportedName)
        assertTrue(viewModel.uiState.value.saved.isEmpty())
    }

    @Test
    fun `scan lists found sensors in the order they appear and ends by itself`() {
        scanner.results = listOf(hrm, powerMeter, hrm)
        val viewModel = viewModel()

        viewModel.onEvent(SensorsUiEvent.StartScan)

        val state = viewModel.uiState.value
        assertEquals(listOf("AA:BB", "CC:DD"), state.discovered.map { it.address })
        assertFalse(state.isScanning)
        assertNull(state.blocker)
    }

    @Test
    fun `a scan that finds nothing says so, the next scan clears it`() {
        val viewModel = viewModel()

        viewModel.onEvent(SensorsUiEvent.StartScan)
        assertTrue(viewModel.uiState.value.hasFoundNothing)

        scanner.results = listOf(hrm)
        viewModel.onEvent(SensorsUiEvent.StartScan)
        assertFalse(viewModel.uiState.value.hasFoundNothing)
    }

    @Test
    fun `switching to all devices during a scan restarts it, stopping ends it`() {
        scanner.isEndless = true
        val viewModel = viewModel()

        viewModel.onEvent(SensorsUiEvent.StartScan)
        viewModel.onEvent(SensorsUiEvent.WideScan(isOn = true))
        assertTrue(viewModel.uiState.value.isScanning)
        assertTrue(viewModel.uiState.value.isWideScan)

        viewModel.onEvent(SensorsUiEvent.StopScan)
        assertFalse(viewModel.uiState.value.isScanning)
        assertFalse(viewModel.uiState.value.hasFoundNothing)
    }

    @Test
    fun `missing permission or bluetooth off blocks the scan`() {
        scanner.isPermitted = false
        val viewModel = viewModel()

        viewModel.onEvent(SensorsUiEvent.StartScan)
        assertEquals(ScanBlocker.NO_PERMISSION, viewModel.uiState.value.blocker)

        scanner.isPermitted = true
        scanner.isEnabled = false
        viewModel.onEvent(SensorsUiEvent.StartScan)
        assertEquals(ScanBlocker.BLUETOOTH_OFF, viewModel.uiState.value.blocker)
        assertTrue(viewModel.uiState.value.discovered.isEmpty())
    }

    @Test
    fun `saving moves the sensor from found to saved and forget asks first`() = runTest {
        scanner.results = listOf(hrm, powerMeter)
        val viewModel = viewModel()
        viewModel.onEvent(SensorsUiEvent.StartScan)

        viewModel.onEvent(SensorsUiEvent.Check(powerMeter, fallbackName = "Unnamed"))
        viewModel.onEvent(SensorsUiEvent.SaveChecked)

        assertEquals(listOf("Unnamed"), viewModel.uiState.value.saved.map { it.name })
        assertEquals(listOf("AA:BB"), viewModel.uiState.value.discovered.map { it.address })

        val saved = viewModel.uiState.value.saved.single()
        viewModel.onEvent(SensorsUiEvent.AskForget(saved))
        viewModel.onEvent(SensorsUiEvent.DismissForget)
        assertEquals(1, viewModel.uiState.value.saved.size)

        viewModel.onEvent(SensorsUiEvent.AskForget(saved))
        viewModel.onEvent(SensorsUiEvent.ConfirmForget)
        assertTrue(viewModel.uiState.value.saved.isEmpty())
        assertNull(viewModel.uiState.value.forgetCandidate)
    }
}
