package com.example.broadcast.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {

    @Query("SELECT * FROM favorites WHERE isDeleted = 0 ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites WHERE channelId = :channelId")
    suspend fun getByChannelId(channelId: String): FavoriteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FavoriteEntity)

    @Query("SELECT * FROM favorites WHERE isSynced = 0")
    suspend fun getPendingSync(): List<FavoriteEntity>

    @Query("UPDATE favorites SET isSynced = 1 WHERE channelId = :channelId")
    suspend fun markSynced(channelId: String)

    @Query("DELETE FROM favorites WHERE channelId = :channelId AND isSynced = 1")
    suspend fun purgeIfSynced(channelId: String)
}
