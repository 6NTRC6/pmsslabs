package com.example.noisepollutionmap.helpers

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.CombinedVibration
import android.os.VibrationEffect
import android.os.VibratorManager
import android.os.VibrationAttributes
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SmartActuator(private val context: Context) {

    private val vibratorManager = context.getSystemService(VibratorManager::class.java)
    private val cameraManager = context.getSystemService(CameraManager::class.java)

    private val _isFlashOn = MutableStateFlow(false)
    val isFlashOn: StateFlow<Boolean> = _isFlashOn.asStateFlow()

    private val _lastAlarmTimestamp = MutableStateFlow<Long?>(null)
    val lastAlarmTimestamp: StateFlow<Long?> = _lastAlarmTimestamp.asStateFlow()

    fun hasFlashHardware(): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
    }

    fun triggerAlarm() {
        val vibrator = vibratorManager?.defaultVibrator
        if (vibrator == null || !vibrator.hasVibrator()) {
            Log.w("SmartActuator", "Device reports no vibrator hardware")
            return
        }

        val amplitude = if (vibrator.hasAmplitudeControl()) 255 else VibrationEffect.DEFAULT_AMPLITUDE
        val effect = VibrationEffect.createOneShot(500L, amplitude)

        val attributes = VibrationAttributes.Builder()
            .setUsage(VibrationAttributes.USAGE_ALARM)
            .build()

        vibratorManager.vibrate(CombinedVibration.createParallel(effect), attributes)
        _lastAlarmTimestamp.value = System.currentTimeMillis()
        Log.d("SmartActuator", "Alarm triggered: vibration 500ms (USAGE_ALARM, amp=$amplitude)")
    }

    fun toggleFlashlight(status: Boolean) {
        _isFlashOn.value = status

        if (!hasFlashHardware()) {
            Log.d("SmartActuator", "No flash hardware; virtual torch set to $status")
            return
        }

        val camMgr = cameraManager ?: return
        try {
            val flashCameraId = camMgr.cameraIdList.firstOrNull { id ->
                camMgr.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (flashCameraId != null) {
                camMgr.setTorchMode(flashCameraId, status)
                Log.d("SmartActuator", "Hardware torch ($flashCameraId) set to $status")
            } else {
                Log.d("SmartActuator", "No camera with flash found; virtual torch set to $status")
            }
        } catch (e: Exception) {
            Log.w("SmartActuator", "Failed to toggle hardware torch: ${e.message}")
        }
    }
}