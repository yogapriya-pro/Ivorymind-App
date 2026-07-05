package com.example.parentmode.todo

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(notification: NotificationEntity)

    @Query("SELECT * FROM notification_table ORDER BY timestamp DESC")
    fun getAll(): Flow<List<NotificationEntity>>

    @Delete
    suspend fun delete(notification: NotificationEntity)

    @Query("DELETE FROM notification_table")
    suspend fun clearAll()
}