package com.example.noisepollutionmap.actuator

data class ActuatorState(
    val remoteLedOn: Boolean = false,
    val isFlashlightOn: Boolean = false,
    val hasFlashHardware: Boolean = false,
    val alarmCount: Int = 0
)

sealed interface ActuatorAction {
    data class ToggleFlashlight(val enabled: Boolean) : ActuatorAction
    data object TriggerVibrationAlarm : ActuatorAction
}

sealed interface ActuatorEvent {
    data class ShowMessage(val text: String) : ActuatorEvent
}