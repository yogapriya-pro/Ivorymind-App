package com.example.parentmode.productive
import com.example.parentmode.classification.AppCategory
object YouTubeClassifier {

    fun classify(title: String): AppCategory {

        val t = title.lowercase()

        return when {
            t.contains("lecture") ||
                    t.contains("tutorial") ||
                    t.contains("course") ||
                    t.contains("study") ->
                AppCategory.STUDY

            t.contains("movie") ||
                    t.contains("song") ||
                    t.contains("trailer") ||
                    t.contains("comedy") ->
                AppCategory.ENTERTAINMENT

            else -> AppCategory.ENTERTAINMENT
        }
    }
}