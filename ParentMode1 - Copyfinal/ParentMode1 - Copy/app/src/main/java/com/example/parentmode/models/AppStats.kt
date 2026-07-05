package com.example.parentmode.models

data class AppStats(
    val packageName: String,
    var totalTimeSpent: Long = 0,
    var lastTimeUsed: Long = 0,
    var usageCount: Int = 0
)