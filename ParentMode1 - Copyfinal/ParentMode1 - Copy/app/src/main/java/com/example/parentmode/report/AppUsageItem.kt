package com.example.parentmode.report

import android.graphics.drawable.Drawable

data class AppUsageItem(
    val packageName: String,
    val appName: String,
    val icon: Drawable?,
    val usageTimeMs: Long,
    val usageTimeFormatted: String
)