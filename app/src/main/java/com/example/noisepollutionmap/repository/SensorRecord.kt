package com.example.noisepollutionmap.repository

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sensor_records")
data class SensorRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val timestamp: Long,
    val sensorValue: Float,
    val actionTriggered: Boolean,
    val synced: Boolean = false
) {
    fun toPayload(): SensorPayload = SensorPayload(
        deviceId = "android-noise-20",
        sensorType = "MICROPHONE_DB",
        value = sensorValue,
        zone = if (actionTriggered) "HAZARDOUS" else "NORMAL",
        timestamp = timestamp
    )
}