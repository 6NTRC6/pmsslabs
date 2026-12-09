package com.example.noisepollutionmap.helpers

import android.content.Context
import android.util.Log
import com.google.mediapipe.tasks.audio.audioclassifier.AudioClassifier
import com.google.mediapipe.tasks.audio.audioclassifier.AudioClassifier.AudioClassifierOptions
import com.google.mediapipe.tasks.audio.core.RunningMode
import com.google.mediapipe.tasks.components.containers.AudioData
import com.google.mediapipe.tasks.components.containers.AudioData.AudioDataFormat
import com.google.mediapipe.tasks.core.BaseOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class AiNoiseState(val label: String) {
    CALM("Спокійна обстановка"),
    DYNAMIC_NOISE("Динамічний шум (запис 1с)"),
    ANOMALY("АНОМАЛІЯ (Тривожний звук!)")
}

data class AiPrediction(
    val topLabel: String = "Очікування...",
    val confidence: Float = 0f,
    val state: AiNoiseState = AiNoiseState.CALM,
    val topDetails: List<String> = emptyList()
)

class NoiseClassifier(context: Context) {

    private val classifier: AudioClassifier by lazy {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("yamnet.tflite")
            .build()

        val options = AudioClassifierOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.AUDIO_CLIPS)
            .setMaxResults(3)
            .setScoreThreshold(0.15f)
            .build()

        AudioClassifier.createFromOptions(context, options)
    }

    private val audioFormat = AudioDataFormat.builder()
        .setNumOfChannels(1)
        .setSampleRate(16_000f)
        .build()

    suspend fun classify(sensorWindow: FloatArray): AiPrediction = withContext(Dispatchers.Default) {
        val audioData = AudioData.create(audioFormat, sensorWindow.size)
        audioData.load(sensorWindow)

        val result = classifier.classify(audioData)
        val categories = result.classificationResults()
            .firstOrNull()
            ?.classifications()
            ?.firstOrNull()
            ?.categories()
            .orEmpty()

        if (categories.isEmpty()) {
            return@withContext AiPrediction(
                topLabel = "Silence / Background",
                confidence = 0f,
                state = AiNoiseState.CALM
            )
        }

        val top = categories.first()
        val label = top.categoryName().ifBlank { "Sound #${top.index()}" }
        val score = top.score()
        val aiState = mapLabelToState(categories.map { it.categoryName() })

        val details = categories.map { cat ->
            "${cat.categoryName()} (${(cat.score() * 100).toInt()}%)"
        }

        Log.d("NoiseAI", "Top: $label (${(score * 100).toInt()}%) -> $aiState")

        AiPrediction(
            topLabel = label,
            confidence = score,
            state = aiState,
            topDetails = details
        )
    }

    private fun mapLabelToState(labels: List<String>): AiNoiseState {
        val anomalyKeywords = listOf(
            "siren", "alarm", "horn", "honk", "scream", "explosion",
            "gunshot", "glass", "clap", "applause", "knock", "bell", "buzzer", "whistle"
        )
        val dynamicKeywords = listOf(
            "speech", "vehicle", "car", "traffic", "music", "engine",
            "train", "truck", "motorcycle", "crowd", "chatter", "bark"
        )

        val lowerLabels = labels.map { it.lowercase() }
        return when {
            lowerLabels.any { lbl -> anomalyKeywords.any { lbl.contains(it) } } -> AiNoiseState.ANOMALY
            lowerLabels.any { lbl -> dynamicKeywords.any { lbl.contains(it) } } -> AiNoiseState.DYNAMIC_NOISE
            else -> AiNoiseState.CALM
        }
    }

    fun close() {
        runCatching { classifier.close() }
    }
}