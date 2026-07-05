package com.example.parentmode.models

enum class AppCategory {
    PRODUCTIVE,
    NEUTRAL,
    UNPRODUCTIVE
}

data class AppInfo(
    val packageName: String,
    val appName: String,
    var usageMinutes: Int = 0,
    var autoCategory: AppCategory = AppCategory.NEUTRAL
)