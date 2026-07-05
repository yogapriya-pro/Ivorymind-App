package com.example.parentmode.todo

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "todo_table")
data class TodoEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val title: String,
    val trackedApp: String? = null,
    val startTime: Long = 0L,
    val endTime: Long = 0L,
    val isCompleted: Boolean = false,
    val priority: String = "Medium",
    val completedAt: Long? = null,
    val isDaily: Boolean = false,          // ← NEW: repeats every day
    val lastResetDate: String = ""         // ← NEW: "YYYY-MM-DD" of last reset
)