package com.example.parentmode.socialapp

data class UsageStatus(
    val appName: String,
    val packageName: String,
    val usageMinutes: Int,
    val limitMinutes: Int,
    val state: UsageState
)