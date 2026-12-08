package com.example.noisepollutionmap

import android.app.Application
import com.example.noisepollutionmap.helpers.SmartActuator
import com.example.noisepollutionmap.repository.CloudApi
import com.example.noisepollutionmap.repository.SensorRepository

class NoiseApplication : Application() {
    val sensorRepository: SensorRepository by lazy {
        SensorRepository(CloudApi(applicationContext))
    }

    val smartActuator: SmartActuator by lazy {
        SmartActuator(applicationContext)
    }
}