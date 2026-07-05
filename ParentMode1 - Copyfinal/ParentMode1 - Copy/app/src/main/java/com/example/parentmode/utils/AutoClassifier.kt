package com.example.parentmode.utils

import com.example.parentmode.models.AppCategory

object AutoClassifier {

    fun classifyApp(
        packageName: String,
        usageMinutes: Int = 0
    ): AppCategory {

        val pkg = packageName.lowercase()

        return when {

            // =========================
            // PRODUCTIVE APPS
            // =========================

            pkg.contains("edu") ||
                    pkg.contains("classroom") ||
                    pkg.contains("meet") ||
                    pkg.contains("zoom") ||
                    pkg.contains("teams") ||
                    pkg.contains("notion") ||
                    pkg.contains("docs") ||
                    pkg.contains("word") ||
                    pkg.contains("excel") ||
                    pkg.contains("powerpoint") ||
                    pkg.contains("drive") ||
                    pkg.contains("keep") ||
                    pkg.contains("calendar") ||
                    pkg.contains("coursera") ||
                    pkg.contains("udemy") ||
                    pkg.contains("khanacademy") ||
                    pkg.contains("leetcode") ||
                    pkg.contains("github") ||
                    pkg.contains("stack") ||
                    pkg.contains("code") ||
                    pkg.contains("learning")
                -> AppCategory.PRODUCTIVE

            // =========================
            // NEUTRAL APPS
            // =========================

            // =========================
// NEUTRAL APPS
// =========================

            pkg.contains("whatsapp") ||
                    pkg.contains("telegram") ||
                    pkg.contains("gmail") ||
                    pkg.contains("message") ||
                    pkg.contains("messages") ||
                    pkg.contains("phone") ||
                    pkg.contains("dialer") ||
                    pkg.contains("camera") ||
                    pkg.contains("maps") ||
                    pkg.contains("gallery") ||
                    pkg.contains("photos") ||
                    pkg.contains("files") ||
                    pkg.contains("filemanager") ||
                    pkg.contains("calculator") ||
                    pkg.contains("clock") ||
                    pkg.contains("contacts") ||
                    pkg.contains("settings") ||
                    pkg.contains("chrome") ||
                    pkg.contains("browser") ||
                    pkg.contains("opera") ||
                    pkg.contains("firefox") ||
                    pkg.contains("edge") ||
                    pkg.contains("vending") ||      // Play Store
                    pkg.contains("playstore") ||
                    pkg.contains("parentmode") ||
                    pkg.contains("ivorymind") ||
                    pkg.contains("truecaller") ||
                    pkg.contains("paytm") ||
                    pkg.contains("phonepe") ||
                    pkg.contains("gpay") ||
                    pkg.contains("googlepay") ||
                    pkg.contains("amazonpay") ||
                    pkg.contains("bhim") ||
                    pkg.contains("scanner") ||
                    pkg.contains("drive") ||
                    pkg.contains("pdf") ||
                    pkg.contains("weather") ||
                    pkg.contains("calendar")

                -> AppCategory.NEUTRAL
            // =========================
            // YOUTUBE SPECIAL LOGIC
            // =========================

            // =========================
// YOUTUBE SPECIAL LOGIC
// =========================

            pkg.contains("youtube") -> {

                // 🔥 Example video title
                // Later you can get REAL title from Accessibility Service
                val currentVideoTitle = YouTubeVideoTracker.currentVideoTitle

                YouTubeClassifier.classifyVideo(currentVideoTitle)
            }

            // =========================
            // UNPRODUCTIVE APPS
            // =========================

            pkg.contains("instagram") ||
                    pkg.contains("facebook") ||
                    pkg.contains("Telegram") ||
                    pkg.contains("snapchat") ||
                    pkg.contains("tiktok") ||
                    pkg.contains("twitter") ||
                    pkg.contains("x") ||
                    pkg.contains("netflix") ||
                    pkg.contains("primevideo") ||
                    pkg.contains("hotstar") ||
                    pkg.contains("amazon") ||
                    pkg.contains("flipkart") ||
                    pkg.contains("meesho") ||
                    pkg.contains("blinkit") ||
                    pkg.contains("zepto") ||
                    pkg.contains("swiggy") ||
                    pkg.contains("zomato") ||
                    pkg.contains("spotify") ||
                    pkg.contains("wynk") ||
                    pkg.contains("jiosaavn") ||
                    pkg.contains("pubg") ||
                    pkg.contains("freefire") ||
                    pkg.contains("candycrush") ||
                    pkg.contains("game")||
                    pkg.contains("blinkit")


                -> AppCategory.UNPRODUCTIVE

            // =========================
            // DEFAULT
            // =========================

            else -> AppCategory.NEUTRAL
        }
    }
}