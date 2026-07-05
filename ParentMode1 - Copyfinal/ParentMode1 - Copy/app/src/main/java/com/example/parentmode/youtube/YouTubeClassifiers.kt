package com.example.parentmode.youtube

import com.example.parentmode.youtube.RetrofitClient

object YouTubeClassifiers {

    private const val API_KEY = "YOUR_API_KEY_HERE"

    suspend fun classifyYouTubeUsage(
        query: String
    ): Pair<Long, Long> {

        return try {

            val response = RetrofitClient.api.searchVideos(
                query = query,
                apiKey = API_KEY
            )

            var studyCount = 0
            var entertainmentCount = 0

            for (video in response.items) {

                val title = video.snippet.title.lowercase()

                if (
                    title.contains("tutorial") ||
                    title.contains("lecture") ||
                    title.contains("course") ||
                    title.contains("programming") ||
                    title.contains("math")
                ) {
                    studyCount++
                } else {
                    entertainmentCount++
                }
            }

            // convert counts → minutes (approximation)
            val total = studyCount + entertainmentCount

            if (total == 0) return Pair(0, 0)

            val studyMinutes = (studyCount * 100L / total)
            val entertainmentMinutes = (entertainmentCount * 100L / total)

            Pair(studyMinutes, entertainmentMinutes)

        } catch (e: Exception) {
            Pair(30, 70) // fallback
        }
    }
}