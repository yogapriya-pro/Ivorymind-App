package com.example.parentmode.models
import com.example.parentmode.access.UsageRange
data class AppTimeline(
    val packageName: String,
    val appName: String,
    val sessions: List<UsageRange>
)