package com.example.parentmode.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_limits")
data class AppLimitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val studentId: String,
    val packageName: String,
    val dailyLimitMillis: Long,
    val isBlocked: Boolean = false
)
