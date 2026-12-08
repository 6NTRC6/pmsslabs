package com.example.noisepollutionmap.helpers

import kotlinx.coroutines.flow.StateFlow

interface IBleConnector {
    val connectionState: StateFlow<BleConnectionState>
    val connectedDevice: StateFlow<VirtualBleDevice?>
    val logs: StateFlow<List<String>>

    fun selectDevice(device: VirtualBleDevice)
    fun connect()
    fun disconnect()
    fun sendData(data: String)
}