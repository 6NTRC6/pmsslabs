package com.example.noisepollutionmap.ble

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.noisepollutionmap.helpers.BleConnectionState
import com.example.noisepollutionmap.helpers.BleServiceLocator
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BleViewModel : ViewModel() {

    private val scanner = BleServiceLocator.scanner
    private val connector = BleServiceLocator.connector

    private val _state = MutableStateFlow(BleState())
    val state: StateFlow<BleState> = _state.asStateFlow()

    private val _events = Channel<BleEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            combine(
                connector.connectionState,
                connector.connectedDevice,
                connector.logs
            ) { connState, device, logs ->
                Triple(connState, device, logs)
            }.collect { (connState, device, logs) ->
                _state.update { current ->
                    current.copy(
                        connectionState = if (current.isScanning) BleConnectionState.SCANNING else connState,
                        connectedDevice = device,
                        logs = logs
                    )
                }
            }
        }
    }

    fun onAction(action: BleAction) {
        when (action) {
            BleAction.ScanDevices -> scan()
            is BleAction.ConnectTo -> {
                connector.selectDevice(action.device)
                connector.connect()
            }
            BleAction.Disconnect -> connector.disconnect()
            is BleAction.CommandChanged -> {
                _state.update { it.copy(commandInput = action.text) }
            }
            is BleAction.SendCommand -> {
                val payload = action.data.trim()
                if (payload.isEmpty()) {
                    viewModelScope.launch {
                        _events.send(BleEvent.ShowMessage("Введіть команду для відправки"))
                    }
                    return
                }
                if (_state.value.connectionState != BleConnectionState.CONNECTED) {
                    viewModelScope.launch {
                        _events.send(BleEvent.ShowMessage("Спочатку підключіться до пристрою"))
                    }
                    return
                }
                connector.sendData(payload)
                if (payload == _state.value.commandInput.trim()) {
                    _state.update { it.copy(commandInput = "") }
                }
            }
        }
    }

    private fun scan() {
        if (_state.value.isScanning) return

        viewModelScope.launch {
            _state.update {
                it.copy(
                    isScanning = true,
                    connectionState = BleConnectionState.SCANNING,
                    discoveredDevices = emptyList()
                )
            }
            val devices = scanner.scanDevices()
            _state.update {
                it.copy(
                    isScanning = false,
                    discoveredDevices = devices,
                    connectionState = connector.connectionState.value
                )
            }
            _events.send(BleEvent.ShowMessage("Знайдено пристроїв: ${devices.size}"))
        }
    }
}