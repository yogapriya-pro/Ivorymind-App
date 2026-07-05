package com.example.parentmode.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// Unique index on studentId + packageName + date
// This prevents duplicate rows for same app on same day

@Entity(
    tableName = "app_usage",
    indices = [Index(value = ["studentId", "packageName", "date"], unique = true)]
)
data class AppUsageEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val studentId: String,
    val packageName: String,
    val appName: String,
    val usageTimeMillis: Long,
    val date: String        // format: "yyyy-MM-dd"
)