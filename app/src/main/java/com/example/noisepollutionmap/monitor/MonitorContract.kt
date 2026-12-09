package com.example.noisepollutionmap.monitor

import com.example.noisepollutionmap.helpers.AiPrediction
enum class NoiseZone(val label: String) {
    QUIET("Тихо (Норма)"),
    MODERATE("Помірний шум"),
    HAZARDOUS("Високий рівень шуму!")
}

enum class SyncStatus(val label: String) {
    IDLE("Очікування"),
    SYNCING("Синхронізація..."),
    SYNCED("Синхронізовано"),
    PENDING("Pending (Немає мережі)")
}

data class MonitorState(
    val currentDb: Float = 0f,
    val peakDb: Float = 0f,
    val noiseZone: NoiseZone = NoiseZone.QUIET,
    val isListening: Boolean = false,
    val hasPermission: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.IDLE,
    val autoAlertActive: Boolean = false,
    val aiPrediction: AiPrediction = AiPrediction(),
    val saveIntervalMs: Long = 2_500L
)

sealed interface MonitorAction {
    data object Start : MonitorAction
    data object Stop : MonitorAction
    data object ResetPeak : MonitorAction
    data class PermissionChanged(val granted: Boolean) : MonitorAction
}

sealed interface MonitorEvent {
    data class ShowMessage(val text: String) : MonitorEvent
}