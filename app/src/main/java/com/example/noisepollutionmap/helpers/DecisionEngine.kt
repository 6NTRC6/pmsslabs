package com.example.noisepollutionmap.helpers

class DecisionEngine(
    val criticalThresholdDb: Float = 75f,
    private val cooldownMs: Long = 3_000L
) {
    private var lastTriggerTimeMs: Long = 0L

    data class Evaluation(
        val isThresholdExceeded: Boolean,
        val shouldTriggerAlarm: Boolean
    )

    fun evaluate(noiseDb: Float, nowMs: Long = System.currentTimeMillis()): Evaluation {
        val exceeded = noiseDb > criticalThresholdDb
        if (!exceeded) {
            return Evaluation(isThresholdExceeded = false, shouldTriggerAlarm = false)
        }

        val canTrigger = (nowMs - lastTriggerTimeMs) >= cooldownMs
        if (canTrigger) {
            lastTriggerTimeMs = nowMs
        }
        return Evaluation(isThresholdExceeded = true, shouldTriggerAlarm = canTrigger)
    }
}