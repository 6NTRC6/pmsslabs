package com.example.noisepollutionmap.analytics

import com.example.noisepollutionmap.repository.SensorRecord

data class AnalyticsState(
    val records: List<SensorRecord> = emptyList(),
    val averageDb: Float = 0f,
    val maxDb: Float = 0f,
    val triggerCount: Int = 0
)

sealed interface AnalyticsAction {
    data object ClearHistory : AnalyticsAction
}