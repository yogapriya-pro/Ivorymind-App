package com.example.parentmode.socialapp.adapter

import android.graphics.drawable.Drawable

data class SocialAppModel(
    val packageName: String,
    val appName: String,
    val usageMinutes: Int,
    val limitMinutes: Int,
    val icon: Drawable,
    val appType: String   // 🔥 NEW FIELD

)