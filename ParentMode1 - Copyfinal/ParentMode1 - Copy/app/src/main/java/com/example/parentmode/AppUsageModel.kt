package com.example.parentmode

import android.graphics.drawable.Drawable

data class AppUsageModel(
    val appName: String,
    val packageName: String,
    val usageMinutes: Int,
    val icon: Drawable
)