package com.example.parentmode.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface DailyReportDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: DailyReportEntity)

    @Query("SELECT * FROM daily_reports WHERE studentId = :studentId ORDER BY date DESC")
    suspend fun getReportsForStudent(studentId: String): List<DailyReportEntity>

    @Query("SELECT * FROM daily_reports WHERE studentId = :studentId AND date = :date LIMIT 1")
    suspend fun getReportForDate(studentId: String, date: String): DailyReportEntity?

    @Query("SELECT * FROM daily_reports WHERE parentId = :parentId ORDER BY date DESC")
    suspend fun getReportsForParent(parentId: String): List<DailyReportEntity>

    @Query("DELETE FROM daily_reports WHERE date < :cutoff")
    suspend fun deleteOlderThan(cutoff: String)
}