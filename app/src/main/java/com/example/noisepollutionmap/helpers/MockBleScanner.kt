package com.example.noisepollutionmap.helpers

import android.util.Log
import kotlinx.coroutines.delay

class MockBleScanner {

    suspend fun scanDevices(): List<VirtualBleDevice> {
        Log.d("MockBLE", "BLE Scan started (2000 ms)...")
        delay(2000L) // Required 2-second scan simulation

        val found = listOf(
            VirtualBleDevice(
                name = "NoiseHub-IoT-20",
                address = "AA:BB:CC:DD:20:01",
                rssi = -52
            ),
            VirtualBleDevice(
                name = "AcousticRelay-Sensor",
                address = "AA:BB:CC:DD:20:02",
                rssi = -74
            )
        )
        Log.d("MockBLE", "Scan finished. Found ${found.size} virtual devices.")
        return found
    }
}