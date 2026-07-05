package com.example.parentmode.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface AppUsageDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(entity: AppUsageEntity)

    // Unique index prevents duplicates per app per day per student
    @Query("""
        INSERT OR REPLACE INTO app_usage (studentId, packageName, appName, usageTimeMillis, date)
        VALUES (:studentId, :packageName, :appName, :usageTimeMillis, :date)
    """)
    suspend fun upsertUsage(
        studentId: String,
        packageName: String,
        appName: String,
        usageTimeMillis: Long,
        date: String
    )

    @Query("DELETE FROM app_usage WHERE studentId = :studentId AND date = :date")
    suspend fun clearUsageForDate(studentId: String, date: String)

    @Query("""
        SELECT * FROM app_usage
        WHERE studentId = :studentId AND date = :date
        ORDER BY usageTimeMillis DESC
    """)
    suspend fun getUsageForDate(studentId: String, date: String): List<AppUsageEntity>

    @Query("""
        SELECT * FROM app_usage
        WHERE studentId = :studentId AND date BETWEEN :from AND :to
        ORDER BY date ASC
    """)
    suspend fun getUsageRange(
        studentId: String,
        from: String,
        to: String
    ): List<AppUsageEntity>

    @Query("SELECT SUM(usageTimeMillis) FROM app_usage WHERE studentId = :studentId AND date = :date")
    suspend fun getTotalUsageForDate(studentId: String, date: String): Long?

    @Query("DELETE FROM app_usage WHERE date < :cutoff")
    suspend fun deleteOlderThan(cutoff: String)
}