package com.example.noisepollutionmap.ble

import com.example.noisepollutionmap.helpers.BleConnectionState
import com.example.noisepollutionmap.helpers.VirtualBleDevice

data class BleState(
    val isScanning: Boolean = false,
    val discoveredDevices: List<VirtualBleDevice> = emptyList(),
    val connectedDevice: VirtualBleDevice? = null,
    val connectionState: BleConnectionState = BleConnectionState.DISCONNECTED,
    val commandInput: String = "",
    val logs: List<String> = emptyList()
)

sealed interface BleAction {
    data object ScanDevices : BleAction
    data class ConnectTo(val device: VirtualBleDevice) : BleAction
    data object Disconnect : BleAction
    data class CommandChanged(val text: String) : BleAction
    data class SendCommand(val data: String) : BleAction
}

sealed interface BleEvent {
    data class ShowMessage(val text: String) : BleEvent
}