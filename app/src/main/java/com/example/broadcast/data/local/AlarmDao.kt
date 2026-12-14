package com.example.broadcast.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmDao {

    @Query("SELECT * FROM alarms WHERE isDeleted = 0 ORDER BY hour, minute")
    fun observeAlarms(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms WHERE id = :id")
    suspend fun getById(id: Long): AlarmEntity?

    @Query("SELECT * FROM alarms WHERE alarmUid = :alarmUid")
    suspend fun getByAlarmUid(alarmUid: String): AlarmEntity?

    @Insert
    suspend fun insert(entity: AlarmEntity): Long

    @Update
    suspend fun update(entity: AlarmEntity)

    @Query("SELECT * FROM alarms WHERE isSynced = 0")
    suspend fun getPendingSync(): List<AlarmEntity>

    @Query("UPDATE alarms SET isSynced = 1 WHERE alarmUid = :alarmUid")
    suspend fun markSynced(alarmUid: String)

    @Query("DELETE FROM alarms WHERE alarmUid = :alarmUid AND isSynced = 1")
    suspend fun purgeIfSynced(alarmUid: String)
}
