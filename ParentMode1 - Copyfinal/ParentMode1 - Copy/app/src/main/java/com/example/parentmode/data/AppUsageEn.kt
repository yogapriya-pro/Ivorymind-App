package com.example.parentmode.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_usage_history")
data class AppUsageEn(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val packageName: String,
    val appName: String,
    val usageTime: Long,
    val launchCount: Int,

    val date: String,   // yyyy-MM-dd
    val month: String   // yyyy-MM
)