package com.labix.navirom.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepTriggerEventDao {
    @Insert
    suspend fun insert(event: SleepTriggerEventEntity)

    @Query("SELECT * FROM sleep_trigger_events ORDER BY tappedAt ASC")
    fun observeAll(): Flow<List<SleepTriggerEventEntity>>

    @Query("SELECT * FROM sleep_trigger_events ORDER BY tappedAt ASC")
    suspend fun getAll(): List<SleepTriggerEventEntity>

    @Query("DELETE FROM sleep_trigger_events")
    suspend fun clearAll()
}
