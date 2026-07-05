package com.example.parentmode.access

data class UsageRange(
    val startMin: Int,
    val endMin: Int,
    val type: String = "NEUTRAL" // default fallback
)