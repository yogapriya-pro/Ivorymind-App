package com.example.parentmode.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.parentmode.models.AppUsageEntity

@Dao
interface AppUsageDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsage(usage: AppUsageEntity)

    @Query("SELECT SUM(usageTime) FROM app_usage WHERE date BETWEEN :start AND :end")
    suspend fun getTotalUsageBetween(start: Long, end: Long): Long?

    @Query("SELECT * FROM app_usage WHERE date BETWEEN :start AND :end")
    suspend fun getUsagesBetween(start: Long, end: Long): List<AppUsageEntity>
}