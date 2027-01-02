package com.ridecomp.platform.ble

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import com.ridecomp.core.engine.sensors.BleConfig
import com.ridecomp.core.engine.sensors.PowerControlPoint
import com.ridecomp.core.engine.sensors.PowerMeterCalibrator
import com.ridecomp.core.engine.sensors.ZeroOffsetResult
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Sets the zero of a power meter through its control point (T38.6): connect, listen, write the command, wait for the
 * answer, then always `disconnect()` + `close()` (resource table 09 §1), also when the rider cancels.
 */
class AndroidPowerMeterCalibrator(
    private val context: Context,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
) : PowerMeterCalibrator {
    private val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter

    override suspend fun setZero(address: String): ZeroOffsetResult = withContext(dispatchers.io) {
        val device = adapter
            ?.takeIf { it.isEnabled && context.hasBlePermission() && BluetoothAdapter.checkBluetoothAddress(address) }
            ?.getRemoteDevice(address)
            ?: return@withContext ZeroOffsetResult.NoAnswer
        val client = GattClient(context, device)
        try {
            withTimeoutOrNull(BleConfig.ZERO_OFFSET_TIMEOUT_MS) { ask(client) } ?: ZeroOffsetResult.NoAnswer
        } finally {
            client.close()
            logger.debug(TAG) { "Zero offset of a power meter ended" }
        }
    }

    private suspend fun ask(client: GattClient): ZeroOffsetResult? {
        val service = BleUuids.CYCLING_POWER_SERVICE
        val point = BleUuids.CYCLING_POWER_CONTROL_POINT
        return when {
            !client.connect() || !client.discoverServices() -> null
            !client.hasCharacteristic(service, point) -> ZeroOffsetResult.Unsupported
            !client.enableIndications(service, point) ||
                !client.write(service, point, PowerControlPoint.START_OFFSET_COMPENSATION) -> null
            else ->
                client.events.receiveAsFlow()
                    .takeWhile { it != GattEvent.Disconnected }
                    .filterIsInstance<GattEvent.Value>()
                    .filter { it.characteristic == point }
                    .mapNotNull { PowerControlPoint.parseZeroOffset(it.bytes) }
                    .firstOrNull()
        }
    }

    private companion object {
        const val TAG = "PowerMeterCalibrator"
    }
}
