package com.example.parentmode.notification

data class InsightAlert(
    val message: String,
    val time: Long = System.currentTimeMillis(),
    val level: String = "INFO" // LOW, MEDIUM, HIGH
)