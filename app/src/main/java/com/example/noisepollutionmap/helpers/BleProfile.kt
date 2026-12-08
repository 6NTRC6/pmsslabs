package com.example.noisepollutionmap.helpers

object BleProfile {
    // Custom 128-bit UUIDs for NoiseHub-IoT-20
    const val SERVICE_UUID = "7a100001-b5a3-4f93-a0a9-e50e24dcca9e"
    const val CHAR_STATUS_UUID = "7a100002-b5a3-4f93-a0a9-e50e24dcca9e"   // Read / Notify
    const val CHAR_COMMAND_UUID = "7a100003-b5a3-4f93-a0a9-e50e24dcca9e"  // Write
}

enum class BleConnectionState(val label: String) {
    DISCONNECTED("Disconnected"),
    SCANNING("Scanning..."),
    CONNECTING("Connecting..."),
    CONNECTED("Connected"),
    DATA_TRANSFER("Data Transfer")
}

data class VirtualBleDevice(
    val name: String,
    val address: String,
    val rssi: Int
)