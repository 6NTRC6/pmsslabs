package com.example.noisepollutionmap.monitor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.noisepollutionmap.NoiseApplication
import com.example.noisepollutionmap.helpers.AiNoiseState
import com.example.noisepollutionmap.helpers.CircularAudioBuffer
import com.example.noisepollutionmap.helpers.DecisionEngine
import com.example.noisepollutionmap.helpers.NoiseClassifier
import com.example.noisepollutionmap.helpers.NoiseReader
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
    private val audioBuffer = CircularAudioBuffer(capacity = 15_600)
    private val noiseClassifier = NoiseClassifier(app)

    private val _state = MutableStateFlow(
        MonitorState(hasPermission = noiseReader.hasPermission())
    )
    val state: StateFlow<MonitorState> = _state.asStateFlow()

    private val _events = Channel<MonitorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var sensorJob: Job? = null
    private var uploadJob: Job? = null
    private var inferenceJob: Job? = null
    private var lastUploadTimeMs: Long = 0L
    private var lastUploadedDb: Float = -100f
    private var lastInferenceTimeMs: Long = 0L
    private var lastAiAnomalyTriggerMs: Long = 0L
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

        audioBuffer.clear()
        _state.update { it.copy(isListening = true) }
        sensorJob = viewModelScope.launch {
            noiseReader.readings().collect { frame ->
                val db = frame.db
                val zone = classifyNoise(db)
                val decision = decisionEngine.evaluate(db)

                audioBuffer.append(frame.pcmFloat)
                maybeRunInference()

                val aiAnomaly = _state.value.aiPrediction.state == AiNoiseState.ANOMALY
                val alertActive = decision.isThresholdExceeded || aiAnomaly

                if (decision.shouldTriggerAlarm) {
                    actuator.triggerAlarm()
                    actuator.toggleFlashlight(true)
                    viewModelScope.launch {
                        _events.send(MonitorEvent.ShowMessage("Тривога! Перевищено поріг 75 dB"))
                    }
                } else if (!alertActive && _state.value.autoAlertActive) {
                    actuator.toggleFlashlight(false)
                }

                _state.update { current ->
                    current.copy(
                        currentDb = db,
                        peakDb = maxOf(current.peakDb, db),
                        noiseZone = zone,
                        autoAlertActive = alertActive
                    )
                }
                maybeSave(db, zone, alertActive)
            }
        }
    }

    private fun maybeRunInference() {
        val now = System.currentTimeMillis()
        if (!audioBuffer.isReady() || now - lastInferenceTimeMs < 1_000L || inferenceJob?.isActive == true) {
            return
        }
        lastInferenceTimeMs = now
        val window = audioBuffer.snapshot()

        inferenceJob = viewModelScope.launch {
            runCatching { noiseClassifier.classify(window) }
                .onSuccess { prediction ->
                    val newIntervalMs = when (prediction.state) {
                        AiNoiseState.DYNAMIC_NOISE, AiNoiseState.ANOMALY -> 1_000L
                        AiNoiseState.CALM -> 2_500L
                    }

                    if (prediction.state == AiNoiseState.ANOMALY &&
                        prediction.confidence >= 0.25f &&
                        System.currentTimeMillis() - lastAiAnomalyTriggerMs >= 3_000L
                    ) {
                        lastAiAnomalyTriggerMs = System.currentTimeMillis()
                        actuator.triggerAlarm()
                        actuator.toggleFlashlight(true)
                        _events.send(MonitorEvent.ShowMessage("AI виявив аномалію: ${prediction.topLabel}"))
                    }

                    _state.update { current ->
                        current.copy(
                            aiPrediction = prediction,
                            saveIntervalMs = newIntervalMs
                        )
                    }
                }
        }
    }

    private fun maybeSave(db: Float, zone: NoiseZone, actionTriggered: Boolean) {
        val now = System.currentTimeMillis()
        val timeElapsed = now - lastUploadTimeMs
        val intervalMs = _state.value.saveIntervalMs
        val deltaReached = abs(db - lastUploadedDb) >= 4f && timeElapsed >= 1_000L
        val intervalReached = timeElapsed >= intervalMs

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
        inferenceJob?.cancel()
        inferenceJob = null
        _state.update { it.copy(isListening = false) }
    }

    private fun classifyNoise(db: Float): NoiseZone = when {
        db < 50f -> NoiseZone.QUIET
        db <= 75f -> NoiseZone.MODERATE
        else -> NoiseZone.HAZARDOUS
    }

    override fun onCleared() {
        noiseClassifier.close()
        super.onCleared()
    }
}