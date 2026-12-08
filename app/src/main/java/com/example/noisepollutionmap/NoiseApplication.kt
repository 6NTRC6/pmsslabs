package com.example.noisepollutionmap

import android.app.Application
import com.example.noisepollutionmap.helpers.SmartActuator
import com.example.noisepollutionmap.repository.AppDatabase
import com.example.noisepollutionmap.repository.CloudApi
import com.example.noisepollutionmap.repository.SensorRepository

class NoiseApplication : Application() {
    val database: AppDatabase by lazy {
        AppDatabase.getInstance(applicationContext)
    }

    val sensorRepository: SensorRepository by lazy {
        SensorRepository(
            api = CloudApi(applicationContext),
            dao = database.sensorDao()
        )
    }

    val smartActuator: SmartActuator by lazy {
        SmartActuator(applicationContext)
    }
}