package com.example.noisepollutionmap.helpers

class CircularAudioBuffer(private val capacity: Int = 15_600) {

    private val buffer = FloatArray(capacity)
    private var writeIndex = 0
    private var totalWritten = 0L

    @Synchronized
    fun append(chunk: FloatArray) {
        for (sample in chunk) {
            buffer[writeIndex] = sample
            writeIndex = (writeIndex + 1) % capacity
            totalWritten++
        }
    }

    @Synchronized
    fun isReady(): Boolean = totalWritten >= capacity

    @Synchronized
    fun snapshot(): FloatArray {
        val result = FloatArray(capacity)
        val firstPartLen = capacity - writeIndex
        System.arraycopy(buffer, writeIndex, result, 0, firstPartLen)
        System.arraycopy(buffer, 0, result, firstPartLen, writeIndex)
        return result
    }

    @Synchronized
    fun clear() {
        buffer.fill(0f)
        writeIndex = 0
        totalWritten = 0L
    }
}