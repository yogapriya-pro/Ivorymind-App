package com.example.parentmode.utils

import android.content.Context

object ManualStorage {
    fun save(context: Context, packageName: String, category: String) {
        val prefs = context.getSharedPreferences("ManualCategories", Context.MODE_PRIVATE)
        prefs.edit().putString(packageName, category).apply()
    }

    fun get(context: Context, packageName: String): String? {
        val prefs = context.getSharedPreferences("ManualCategories", Context.MODE_PRIVATE)
        return prefs.getString(packageName, null)
    }
}