package com.example.parentmode.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_reports")
data class DailyReportEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val studentId: String,
    val parentId: String,
    val date: String,               // "yyyy-MM-dd"
    val totalScreenTimeMillis: Long,
    val topApps: String,            // JSON string of top 5 apps
    val exceededLimits: String,     // JSON string of apps that exceeded limits
    val reportSentAt: Long = System.currentTimeMillis()
)