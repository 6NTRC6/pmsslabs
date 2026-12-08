package com.example.noisepollutionmap.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class SensorRepository(private val api: CloudApi) {

    suspend fun save(reading: SensorReading): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching { api.upload(reading.toPayload()) }
        }

    fun observeRemoteLedStatus(): Flow<Boolean> = api.observeLedStatus()
}