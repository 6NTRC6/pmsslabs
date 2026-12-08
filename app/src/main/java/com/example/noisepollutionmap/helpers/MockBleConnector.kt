package com.example.noisepollutionmap.helpers

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class MockBleConnector : IBleConnector {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    private var pendingDevice: VirtualBleDevice = VirtualBleDevice(
        name = "NoiseHub-IoT-20",
        address = "AA:BB:CC:DD:20:01",
        rssi = -52
    )

    private val _connectionState = MutableStateFlow(BleConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val _connectedDevice = MutableStateFlow<VirtualBleDevice?>(null)
    override val connectedDevice: StateFlow<VirtualBleDevice?> = _connectedDevice.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    override val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private var connectJob: Job? = null

    override fun selectDevice(device: VirtualBleDevice) {
        pendingDevice = device
    }

    override fun connect() {
        if (_connectionState.value == BleConnectionState.CONNECTED ||
            _connectionState.value == BleConnectionState.CONNECTING
        ) return

        connectJob?.cancel()
        connectJob = scope.launch {
            _connectionState.value = BleConnectionState.CONNECTING
            appendLog("GATT: Connecting to ${pendingDevice.name} (${pendingDevice.address})...")
            delay(800L)

            _connectedDevice.value = pendingDevice
            _connectionState.value = BleConnectionState.CONNECTED
            appendLog("GATT: Connected! Service ${BleProfile.SERVICE_UUID.take(8)}... discovered")
            appendLog("NOTIFY: Subscribed to Status Char (${BleProfile.CHAR_STATUS_UUID.take(8)}...)")
        }
    }

    override fun disconnect() {
        connectJob?.cancel()
        val prevName = _connectedDevice.value?.name ?: "Device"
        _connectedDevice.value = null
        _connectionState.value = BleConnectionState.DISCONNECTED
        appendLog("GATT: Disconnected from $prevName")
    }

    override fun sendData(data: String) {
        if (_connectionState.value != BleConnectionState.CONNECTED &&
            _connectionState.value != BleConnectionState.DATA_TRANSFER
        ) {
            appendLog("ERROR: Cannot send '$data' — device not connected")
            return
        }

        scope.launch {
            _connectionState.value = BleConnectionState.DATA_TRANSFER
            appendLog("TX -> [${BleProfile.CHAR_COMMAND_UUID.take(8)}]: $data")
            delay(300L) // Simulate BLE packet round-trip

            appendLog("RX <- [Notify ${BleProfile.CHAR_STATUS_UUID.take(8)}]: ACK($data)")
            if (_connectedDevice.value != null) {
                _connectionState.value = BleConnectionState.CONNECTED
            }
        }
    }

    private fun appendLog(message: String) {
        val timestamp = LocalTime.now().format(timeFormatter)
        val line = "[$timestamp] $message"
        Log.d("MockBLE", line)
        _logs.update { current -> (current + line).takeLast(50) }
    }
}

object BleServiceLocator {
    val scanner = MockBleScanner()
    val connector: IBleConnector = MockBleConnector()
}