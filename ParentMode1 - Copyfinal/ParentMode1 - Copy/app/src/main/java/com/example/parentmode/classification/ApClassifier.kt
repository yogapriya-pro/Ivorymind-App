package com.example.parentmode.classification

import android.content.Context

class ApClassifier(private val context: Context) {

    fun classify(packageName: String): String {

        return when {
            packageName.contains("instagram") -> "Entertainment"
            packageName.contains("facebook") -> "Social"
            packageName.contains("whatsapp") -> "Communication"
            packageName.contains("youtube") -> "Entertainment"
            packageName.contains("chrome") -> "Productivity"
            else -> "Other"
        }
    }
}