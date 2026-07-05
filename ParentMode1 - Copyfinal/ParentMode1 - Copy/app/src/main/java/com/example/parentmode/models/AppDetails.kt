package com.example.parentmode.models

import android.graphics.drawable.Drawable

data class AppDetails(
    var id: Long,
    var appIcon: Drawable?,
    var appName: String,
    var packageName: String,

    var usagePercentage: Int,
    var category: String,
    var totalTimeInForeground: Long,   // ✅ ALWAYS Long

    var statType: String,
    var usageCount: Int,

    var lastTimeUsed: String = ""
) {

    val icon: Drawable?
        get() = appIcon

    val usagePercent: Int
        get() = usagePercentage

    val usageTime: Long
        get() = totalTimeInForeground

    val lastUsed: String
        get() = lastTimeUsed
}