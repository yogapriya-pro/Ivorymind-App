package com.example.parentmode.utils

object AppCategoryUtils {

    /**
     * Returns the category of an app as a string:
     * "Productive", "Neutral", or "Unproductive"
     */
    fun getAppCategory(packageName: String): String {
        // You can replace this with AutoClassifier logic if available
        return when (packageName) {
            // Productive apps
            "com.whatsapp",
            "com.gmail",
            "com.example.todo" -> "Productive"

            // Neutral apps
            "com.chrome",
            "com.android.browser" -> "Neutral"

            // Unproductive apps
            "com.youtube.android",
            "com.tiktok.android" -> "Unproductive"

            // Default category
            else -> "Neutral"
        }
    }
}