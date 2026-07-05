package com.example.parentmode.report


import android.graphics.drawable.Drawable

data class AppItem(
    val pkg: String,
    val name: String,
    val time: Long,
    val icon: Drawable?,
    val unlockCount: Int   // ✅ NEW

)