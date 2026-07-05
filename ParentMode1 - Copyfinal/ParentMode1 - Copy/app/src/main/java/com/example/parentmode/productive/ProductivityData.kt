package com.example.parentmode.productive

data class ProductivityData(
    val focusTime: Long,
    val distractionTime: Long,
    val score: Int,
    val appUsage: Map<String, Long>
)