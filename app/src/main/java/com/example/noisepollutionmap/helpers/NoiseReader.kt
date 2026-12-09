package com.example.noisepollutionmap.helpers

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

data class NoiseFrame(
    val db: Float,
    val pcmFloat: FloatArray
)

class NoiseReader(private val context: Context) {

    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun readings(): Flow<NoiseFrame> = flow {
        if (!hasPermission()) return@flow

        val sampleRate = 48000 // Matches native PC/device mic rate (prevents attenuation & drift)
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val audioFormat = AudioFormat.ENCODING_PCM_16BIT

        val minBufferBytes = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
        if (minBufferBytes <= 0) return@flow

        val internalBufferBytes = maxOf(minBufferBytes * 4, 16384)
        val readBuffer = ShortArray(2048)

        while (currentCoroutineContext().isActive) {
            val audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                audioFormat,
                internalBufferBytes
            )

            if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                audioRecord.release()
                delay(500L)
                continue
            }

            try {
                audioRecord.startRecording()
                var lastEmitTime = 0L
                var consecutiveZeroChunks = 0

                // 3:1 downsampling state (48 kHz -> 16 kHz for YAMNet)
                var sum3 = 0f
                var count3 = 0
                val pending16k = ArrayList<Float>(2048)

                while (currentCoroutineContext().isActive) {
                    val readCount = audioRecord.read(readBuffer, 0, readBuffer.size)

                    if (readCount > 0) {
                        val hasSignal = (0 until readCount).any { abs(readBuffer[it].toInt()) > 0 }
                        if (!hasSignal) {
                            consecutiveZeroChunks++
                            if (consecutiveZeroChunks >= 50) {
                                Log.w("NoiseReader", "Silent stream detected (emulator HAL stall), restarting AudioRecord...")
                                break
                            }
                        } else {
                            consecutiveZeroChunks = 0
                        }

                        // Accumulate continuous 16 kHz audio without dropping frames between UI emits
                        for (i in 0 until readCount) {
                            sum3 += readBuffer[i] / 32768f
                            count3++
                            if (count3 == 3) {
                                pending16k.add((sum3 / 3f).coerceIn(-1f, 1f))
                                sum3 = 0f
                                count3 = 0
                            }
                        }

                        val now = System.currentTimeMillis()
                        if (now - lastEmitTime >= 100L) {
                            lastEmitTime = now
                            val chunk16k = pending16k.toFloatArray()
                            pending16k.clear()
                            emit(
                                NoiseFrame(
                                    db = calculateDecibels(readBuffer, readCount),
                                    pcmFloat = chunk16k
                                )
                            )
                        }
                    } else if (readCount < 0) {
                        Log.w("NoiseReader", "AudioRecord read error: $readCount")
                        break
                    }
                }
            } finally {
                if (audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    audioRecord.stop()
                }
                audioRecord.release()
            }

            delay(150L)
        }
    }.flowOn(Dispatchers.IO)

    private fun calculateDecibels(buffer: ShortArray, readCount: Int): Float {
        var sumSquares = 0.0
        for (i in 0 until readCount) {
            val sample = buffer[i].toDouble()
            sumSquares += sample * sample
        }
        val rms = sqrt(sumSquares / readCount)
        if (rms < 1.0) return 0f

        val dbFs = 20.0 * log10(rms / 32767.0)
        return (dbFs + 90.0).toFloat().coerceIn(0f, 100f)
    }
}