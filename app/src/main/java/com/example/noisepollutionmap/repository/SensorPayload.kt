package com.example.noisepollutionmap.repository

data class SensorPayload(
    val deviceId: String = "",
    val sensorType: String = "MICROPHONE_DB",
    val value: Float = 0f,
    val zone: String = "",
    val timestamp: Long = System.currentTimeMillis()
)