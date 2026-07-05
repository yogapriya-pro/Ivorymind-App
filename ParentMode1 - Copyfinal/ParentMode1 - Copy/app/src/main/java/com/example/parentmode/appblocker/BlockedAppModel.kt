package com.example.parentmode.appblocker

import android.graphics.drawable.Drawable

data class BlockedAppModel(
    val appName: String,
    val packageName: String,
    val icon: Drawable,
    val usedMinutes: Int,
    val remainingBlockedMinutes: Int
)