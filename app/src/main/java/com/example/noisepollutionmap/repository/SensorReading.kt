package com.example.noisepollutionmap.repository

data class SensorReading(
    val deviceId: String = "android-noise-20",
    val sensorType: String = "MICROPHONE_DB",
    val db: Float,
    val zone: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toPayload(): SensorPayload = SensorPayload(
        deviceId = deviceId,
        sensorType = sensorType,
        value = db,
        zone = zone,
        timestamp = timestamp
    )

    fun toRecord(actionTriggered: Boolean): SensorRecord = SensorRecord(
        timestamp = timestamp,
        sensorValue = db,
        actionTriggered = actionTriggered,
        synced = false
    )
}