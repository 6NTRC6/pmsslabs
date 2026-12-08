package com.example.noisepollutionmap.analytics

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.noisepollutionmap.NoiseApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AnalyticsViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = (app as NoiseApplication).sensorRepository

    private val _state = MutableStateFlow(AnalyticsState())
    val state: StateFlow<AnalyticsState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.history().collect { latestDesc ->
                val chronological = latestDesc.reversed()
                val avg = if (chronological.isNotEmpty()) {
                    chronological.map { it.sensorValue }.average().toFloat()
                } else {
                    0f
                }
                val max = chronological.maxOfOrNull { it.sensorValue } ?: 0f
                val triggers = chronological.count { it.actionTriggered }

                _state.update {
                    it.copy(
                        records = chronological,
                        averageDb = avg,
                        maxDb = max,
                        triggerCount = triggers
                    )
                }
            }
        }
    }

    fun onAction(action: AnalyticsAction) {
        when (action) {
            AnalyticsAction.ClearHistory -> {
                viewModelScope.launch {
                    repository.clearHistory()
                }
            }
        }
    }
}