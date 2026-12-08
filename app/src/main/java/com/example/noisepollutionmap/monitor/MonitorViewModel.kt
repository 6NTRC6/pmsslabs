package com.example.noisepollutionmap.monitor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.noisepollutionmap.NoiseApplication
import com.example.noisepollutionmap.helpers.NoiseReader
import com.example.noisepollutionmap.helpers.DecisionEngine
import com.example.noisepollutionmap.repository.SensorReading
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

class MonitorViewModel(app: Application) : AndroidViewModel(app) {

    private val appInstance = app as NoiseApplication
    private val noiseReader = NoiseReader(app)
    private val repository = appInstance.sensorRepository
    private val actuator = appInstance.smartActuator
    private val decisionEngine = DecisionEngine(criticalThresholdDb = 75f)
    private val _state = MutableStateFlow(
        MonitorState(hasPermission = noiseReader.hasPermission())
    )
    val state: StateFlow<MonitorState> = _state.asStateFlow()

    private val _events = Channel<MonitorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var sensorJob: Job? = null
    private var uploadJob: Job? = null
    private var lastUploadTimeMs: Long = 0L
    private var lastUploadedDb: Float = -100f
    private var offlineNotified: Boolean = false


    fun onAction(action: MonitorAction) {
        when (action) {
            MonitorAction.Start -> startListening()
            MonitorAction.Stop -> stopListening()
            MonitorAction.ResetPeak -> {
                _state.update { it.copy(peakDb = 0f) }
                viewModelScope.launch {
                    _events.send(MonitorEvent.ShowMessage("Пікове значення скинуто"))
                }
            }
            is MonitorAction.PermissionChanged -> {
                _state.update { it.copy(hasPermission = action.granted) }
                if (action.granted) {
                    startListening()
                } else {
                    stopListening()
                    viewModelScope.launch {
                        _events.send(MonitorEvent.ShowMessage("Потрібен дозвіл на мікрофон"))
                    }
                }
            }
        }
    }

    private fun startListening() {
        val granted = noiseReader.hasPermission()
        _state.update { it.copy(hasPermission = granted) }

        if (!granted || sensorJob != null) return

        _state.update { it.copy(isListening = true) }
        sensorJob = viewModelScope.launch {
            noiseReader.readings().collect { db ->
                val zone = classifyNoise(db)
                val decision = decisionEngine.evaluate(db)

                if (decision.shouldTriggerAlarm) {
                    actuator.triggerAlarm()
                    actuator.toggleFlashlight(true)
                    viewModelScope.launch {
                        _events.send(MonitorEvent.ShowMessage("Тривога! Перевищено поріг 75 dB"))
                    }
                } else if (!decision.isThresholdExceeded && _state.value.autoAlertActive) {
                    actuator.toggleFlashlight(false)
                }

                _state.update { current ->
                    current.copy(
                        currentDb = db,
                        peakDb = maxOf(current.peakDb, db),
                        noiseZone = zone,
                        autoAlertActive = decision.isThresholdExceeded
                    )
                }
                maybeSave(db, zone, decision.isThresholdExceeded)
            }
        }
    }

    private fun maybeSave(db: Float, zone: NoiseZone, actionTriggered: Boolean) {
        val now = System.currentTimeMillis()
        val timeElapsed = now - lastUploadTimeMs
        val deltaReached = abs(db - lastUploadedDb) >= 4f && timeElapsed >= 1_000L
        val intervalReached = timeElapsed >= 2_500L

        if ((intervalReached || deltaReached) && uploadJob?.isActive != true) {
            lastUploadTimeMs = now
            lastUploadedDb = db
            saveReading(
                reading = SensorReading(db = db, zone = zone.name),
                actionTriggered = actionTriggered
            )
        }
    }

    private fun saveReading(reading: SensorReading, actionTriggered: Boolean) {
        _state.update { it.copy(syncStatus = SyncStatus.SYNCING) }
        uploadJob = viewModelScope.launch {
            repository.save(reading, actionTriggered)
                .onSuccess {
                    offlineNotified = false
                    _state.update { it.copy(syncStatus = SyncStatus.SYNCED) }
                }
                .onFailure {
                    _state.update { it.copy(syncStatus = SyncStatus.PENDING) }
                    if (!offlineNotified) {
                        offlineNotified = true
                        _events.send(MonitorEvent.ShowMessage("Збережено локально (немає мережі)"))
                    }
                }
        }
    }

    private fun stopListening() {
        sensorJob?.cancel()
        sensorJob = null
        _state.update { it.copy(isListening = false) }
    }

    private fun classifyNoise(db: Float): NoiseZone = when {
        db < 45f -> NoiseZone.QUIET
        db <= 65f -> NoiseZone.MODERATE
        else -> NoiseZone.HAZARDOUS
    }
}