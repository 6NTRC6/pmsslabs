package com.example.noisepollutionmap.actuator

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.noisepollutionmap.NoiseApplication
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ActuatorViewModel(app: Application) : AndroidViewModel(app) {

    private val appInstance = app as NoiseApplication
    private val repository = appInstance.sensorRepository
    private val actuator = appInstance.smartActuator

    private val _state = MutableStateFlow(
        ActuatorState(hasFlashHardware = actuator.hasFlashHardware())
    )
    val state: StateFlow<ActuatorState> = _state.asStateFlow()

    private val _events = Channel<ActuatorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        // Observe Cloud-to-Device control/led_status from Firebase
        viewModelScope.launch {
            repository.observeRemoteLedStatus().collect { ledOn ->
                _state.update { it.copy(remoteLedOn = ledOn) }
                actuator.toggleFlashlight(ledOn)
            }
        }

        // Keep local flashlight state synchronized with SmartActuator
        viewModelScope.launch {
            actuator.isFlashOn.collect { flashOn ->
                _state.update { it.copy(isFlashlightOn = flashOn) }
            }
        }
    }

    fun onAction(action: ActuatorAction) {
        when (action) {
            is ActuatorAction.ToggleFlashlight -> {
                actuator.toggleFlashlight(action.enabled)
                viewModelScope.launch {
                    val label = if (action.enabled) "увімкнено" else "вимкнено"
                    _events.send(ActuatorEvent.ShowMessage("Ліхтарик $label"))
                }
            }
            ActuatorAction.TriggerVibrationAlarm -> {
                actuator.triggerAlarm()
                _state.update { it.copy(alarmCount = it.alarmCount + 1) }
                viewModelScope.launch {
                    _events.send(ActuatorEvent.ShowMessage("Вібросигнал активовано"))
                }
            }
        }
    }
}