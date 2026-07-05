package com.example.parentmode.utils

import com.example.parentmode.models.AppCategory
import kotlin.collections.any
import kotlin.text.contains
import kotlin.text.lowercase

object YouTubeClassifier {

    // =========================================
    // PRODUCTIVE VIDEO KEYWORDS
    // =========================================
    private val productiveKeywords = listOf(
        "tutorial", "course", "lecture", "study", "education",
        "coding", "programming", "android", "kotlin", "java",
        "python", "science", "math", "engineering", "interview",
        "career", "training", "datastructure", "algorithm",
        "machine learning", "ai",
        "how to", "explained", "learn", "development", "project"  // ✅ added
    )

    // =========================================
    // UNPRODUCTIVE VIDEO KEYWORDS
    // =========================================
    private val unproductiveKeywords = listOf(
        "shorts", "prank", "meme", "gaming", "pubg",
        "free fire", "bgmi", "funny", "reaction", "roast",
        "movie clip", "vlog", "song", "music video", "celebrity",
        "entertainment", "comedy", "trailer", "web series",  // ✅ added
        "reels", "status", "trending"                         // ✅ added
    )
    // =========================================
    // VIDEO CLASSIFIER
    // =========================================
    fun classifyVideo(title: String): AppCategory {

        val lower = title.lowercase()

        // PRODUCTIVE
        if (productiveKeywords.any {
                lower.contains(it)
            }) {

            return AppCategory.PRODUCTIVE
        }

        // UNPRODUCTIVE
        if (unproductiveKeywords.any {
                lower.contains(it)
            }) {

            return AppCategory.UNPRODUCTIVE
        }

        // DEFAULT
        return AppCategory.NEUTRAL
    }
}