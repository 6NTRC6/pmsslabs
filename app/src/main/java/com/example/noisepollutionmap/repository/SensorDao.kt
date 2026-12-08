package com.example.noisepollutionmap.repository

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SensorDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: SensorRecord): Long

    @Query("SELECT * FROM sensor_records ORDER BY timestamp DESC LIMIT :limit")
    fun latest(limit: Int = 50): Flow<List<SensorRecord>>

    @Query("SELECT * FROM sensor_records WHERE synced = 0 ORDER BY timestamp ASC")
    suspend fun unsynced(): List<SensorRecord>

    @Query("UPDATE sensor_records SET synced = 1 WHERE id = :id")
    suspend fun markSynced(id: Long)

    @Query("DELETE FROM sensor_records")
    suspend fun clearAll()
}