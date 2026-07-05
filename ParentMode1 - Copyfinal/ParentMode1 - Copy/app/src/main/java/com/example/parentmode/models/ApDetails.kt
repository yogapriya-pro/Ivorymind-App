package com.example.parentmode.models

import android.graphics.drawable.Drawable

class ApDetails(
    var id: Long,
    var appIcon: Drawable?,
    var appName: String,
    var packageName: String,
    var statPercentage: Int,
    var lastTimeUsed: String,
    var totalTimeInForeground: String,
    var statType: String,
    var frequency: Int
) {
    // Add these getters to match adapter references
    val icon: Drawable?
        get() = appIcon

    val usagePercent: Int
        get() = statPercentage

    val usageTime: String
        get() = totalTimeInForeground
}
