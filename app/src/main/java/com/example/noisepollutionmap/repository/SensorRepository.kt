package com.example.noisepollutionmap.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class SensorRepository(
    private val api: CloudApi,
    private val dao: SensorDao
) {
    fun history(): Flow<List<SensorRecord>> = dao.latest(50)

    fun observeRemoteLedStatus(): Flow<Boolean> = api.observeLedStatus()

    suspend fun save(reading: SensorReading, actionTriggered: Boolean = false): Result<Unit> =
        withContext(Dispatchers.IO) {
            val id = dao.insert(reading.toRecord(actionTriggered))
            runCatching { api.upload(reading.toPayload()) }
                .onSuccess { dao.markSynced(id) }
        }

    suspend fun syncPending() = withContext(Dispatchers.IO) {
        dao.unsynced().forEach { record ->
            runCatching { api.upload(record.toPayload()) }
                .onSuccess { dao.markSynced(record.id) }
        }
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        dao.clearAll()
    }
}