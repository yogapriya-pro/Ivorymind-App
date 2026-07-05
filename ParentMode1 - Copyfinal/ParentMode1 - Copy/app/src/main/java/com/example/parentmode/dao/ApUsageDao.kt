package com.example.parentmode.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.parentmode.models.ApUsage
import kotlinx.coroutines.flow.Flow

@Dao
interface ApUsageDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addAppUsage(appUsage: ApUsage)

    @Query("SELECT * FROM app_usage ORDER BY id DESC")
    fun getAppUsages(): Flow<List<ApUsage>>
    @Query("SELECT * FROM app_usage where packageName = :packageName ORDER BY id DESC LIMIT 1")
    suspend fun getMostRecentAppUsage(packageName: String): ApUsage?

    @Update
    suspend fun updateAppUsage(appUsage: ApUsage)

    @Delete
    suspend fun deleteAppUsage(appUsage: ApUsage)

    @Query("DELETE FROM app_usage")
    suspend fun deleteOldAppUsages()
}