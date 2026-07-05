package com.example.parentmode.classification

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// =====================================================
// ENUMS
// =====================================================

enum class AppCategory {
    STUDY, SOCIAL_MEDIA, ENTERTAINMENT, PRODUCTIVITY,
    GAMING, COMMUNICATION, SYSTEM, BROWSER,
    HEALTH, SHOPPING, UNKNOWN
}

enum class RiskLevel { LOW, MODERATE, HIGH }

enum class ProductivityType {
    PRODUCTIVE,
    NON_PRODUCTIVE,
    NEUTRAL
}

// =====================================================
// DATA MODELS (for ML future use)
// =====================================================

data class AppUsageInfo(
    val packageName: String,
    val appName: String,
    val totalMinutes: Long,
    val category: AppCategory,
    val subCategory: String,
    val riskLabel: String
)

data class BehaviorFeatures(
    val totalScreenMinutes: Long,
    val socialMediaMinutes: Long,
    val studyMinutes: Long,
    val entertainmentMinutes: Long,
    val gamingMinutes: Long,
    val communicationMinutes: Long,
    val productivityMinutes: Long,
    val nightUsageMinutes: Long,
    val unlockCount: Int,
    val appSwitchCount: Int,
    val breakFrequency: Int,
    val screenOnOffCount: Int,
    val todoCompletionRate: Float,
    val sleepTimeHour: Int,
    val youtubeStudyMinutes: Long,
    val youtubeEntertainmentMinutes: Long,
    val avgSessionLengthMinutes: Float,
    val peakUsageHour: Int
)

// =====================================================
// APP CLASSIFIER
// =====================================================

object AppClassifier {

    private val STUDY_PACKAGES = setOf(
        "com.google.android.apps.classroom",
        "org.khanacademy.android",
        "com.coursera.android",
        "com.udemy.android"
    )

    private val SOCIAL_PACKAGES = setOf(
        "com.instagram.android",
        "com.facebook.katana",
        "com.snapchat.android",
        "com.twitter.android",
        "com.zhiliaoapp.musically",
        "com.whatsapp",
        "org.telegram.messenger"
    )

    private val ENTERTAINMENT_PACKAGES = setOf(
        "com.google.android.youtube",
        "com.netflix.mediaclient",
        "com.spotify.music"
    )

    private val GAMING_PACKAGES = setOf(
        "com.pubg.krmobile",
        "com.tencent.ig",
        "com.dts.freefireth"
    )

    private val PRODUCTIVITY_PACKAGES = setOf(
        "com.google.android.gm",
        "com.microsoft.office.word",
        "com.google.android.apps.docs",
        "com.google.android.keep"
    )

    private val COMMUNICATION_PACKAGES = setOf(
        "com.whatsapp",
        "org.telegram.messenger"
    )

    private val BROWSER_PACKAGES = setOf(
        "com.android.chrome",
        "org.mozilla.firefox"
    )

    private val HEALTH_PACKAGES = setOf(
        "com.google.android.apps.fitness"
    )

    // =====================================================
    // MAIN CLASSIFICATION
    // =====================================================

    fun classify(pkg: String): AppCategory {
        val lower = pkg.lowercase()

        return when {

            STUDY_PACKAGES.contains(lower) ||
                    lower.contains("study") ||
                    lower.contains("edu") -> AppCategory.STUDY

            SOCIAL_PACKAGES.contains(lower) ||
                    lower.contains("instagram") ||
                    lower.contains("facebook") ||
                    lower.contains("snapchat") ||
                    lower.contains("twitter") ||
                    lower.contains("whatsapp") ||
                    lower.contains("telegram") -> AppCategory.SOCIAL_MEDIA

            GAMING_PACKAGES.contains(lower) ||
                    lower.contains("game") ||
                    lower.contains("pubg") ||
                    lower.contains("freefire") -> AppCategory.GAMING

            PRODUCTIVITY_PACKAGES.contains(lower) ||
                    lower.contains("docs") ||
                    lower.contains("office") ||
                    lower.contains("notion") ||
                    lower.contains("keep") -> AppCategory.PRODUCTIVITY

            ENTERTAINMENT_PACKAGES.contains(lower) ||
                    lower.contains("youtube") ||
                    lower.contains("netflix") ||
                    lower.contains("music") ||
                    lower.contains("video") -> AppCategory.ENTERTAINMENT

            COMMUNICATION_PACKAGES.contains(lower) ||
                    lower.contains("message") -> AppCategory.COMMUNICATION

            BROWSER_PACKAGES.contains(lower) ||
                    lower.contains("chrome") ||
                    lower.contains("browser") -> AppCategory.BROWSER

            HEALTH_PACKAGES.contains(lower) ||
                    lower.contains("fitness") -> AppCategory.HEALTH

            lower.contains("camera") ||
                    lower.contains("settings") ||
                    lower.contains("system") ||
                    lower.contains("launcher") ||
                    lower.contains("playstore") -> AppCategory.SYSTEM

            else -> AppCategory.UNKNOWN
        }
    }

    fun isProductive(category: AppCategory) =
        category == AppCategory.STUDY || category == AppCategory.PRODUCTIVITY

    fun isDistracting(category: AppCategory) =
        category == AppCategory.SOCIAL_MEDIA ||
                category == AppCategory.ENTERTAINMENT ||
                category == AppCategory.GAMING

    fun riskLabel(mins: Long, cat: AppCategory): String {
        return when (cat) {

            AppCategory.SOCIAL_MEDIA ->
                if (mins < 30) "Low" else if (mins < 90) "Medium" else "High"

            AppCategory.GAMING ->
                if (mins < 30) "Low" else if (mins < 60) "Medium" else "High"

            AppCategory.ENTERTAINMENT ->
                if (mins < 45) "Low" else if (mins < 120) "Medium" else "High"

            AppCategory.STUDY, AppCategory.PRODUCTIVITY -> "Productive"

            AppCategory.HEALTH -> "Healthy"

            else -> "Neutral"
        }
    }

    fun mapToProductivity(category: AppCategory): ProductivityType {
        return when (category) {

            AppCategory.STUDY,
            AppCategory.PRODUCTIVITY -> ProductivityType.PRODUCTIVE

            AppCategory.SOCIAL_MEDIA,
            AppCategory.GAMING,
            AppCategory.ENTERTAINMENT -> ProductivityType.NON_PRODUCTIVE

            AppCategory.COMMUNICATION,
            AppCategory.BROWSER,
            AppCategory.HEALTH,
            AppCategory.SYSTEM,
            AppCategory.SHOPPING,
            AppCategory.UNKNOWN -> ProductivityType.NEUTRAL
        }
    }

    fun getUsageRisk(minutes: Long, category: AppCategory): String {
        return when (category) {

            AppCategory.SOCIAL_MEDIA -> when {
                minutes < 30 -> "Low"
                minutes < 90 -> "Moderate"
                else -> "High"
            }

            AppCategory.GAMING -> when {
                minutes < 45 -> "Low"
                minutes < 120 -> "Moderate"
                else -> "High"
            }

            AppCategory.ENTERTAINMENT -> when {
                minutes < 60 -> "Low"
                minutes < 180 -> "Moderate"
                else -> "High"
            }

            AppCategory.STUDY,
            AppCategory.PRODUCTIVITY -> "Good"

            AppCategory.HEALTH -> "Healthy"

            else -> when {
                minutes < 30 -> "Low"
                minutes < 120 -> "Moderate"
                else -> "High"
            }
        }
    }

    fun isYouTube(pkg: String) = pkg == "com.google.android.youtube"
}

// =====================================================
// YOUTUBE CLASSIFIER (API READY)
// =====================================================

object YouTubeClassifier {

    private const val API_KEY = "YOUR_YOUTUBE_DATA_API_KEY"

    suspend fun classifyYouTubeUsage(totalMinutes: Long): Pair<Long, Long> {
        return withContext(Dispatchers.IO) {

            // TODO: Replace with real YouTube API call
            val study = (totalMinutes * 0.3).toLong()
            val entertainment = (totalMinutes * 0.7).toLong()

            Pair(study, entertainment)
        }
    }
}

// =====================================================
// DECISION TREE (RULE BASED)
// =====================================================

object DecisionTrees {

    fun screenTimeRisk(totalMinutes: Long) = when {
        totalMinutes < 60 -> 5
        totalMinutes < 180 -> 25
        totalMinutes < 300 -> 50
        totalMinutes < 600 -> 80
        else -> 95
    }

    fun socialMediaRisk(mins: Long) = when {
        mins < 30 -> 10
        mins < 90 -> 50
        else -> 90
    }

    fun nightUsageRisk(mins: Long) = when {
        mins < 15 -> 10
        mins < 60 -> 60
        else -> 95
    }
}

// =====================================================
// RANDOM FOREST (SIMULATED ML)
// =====================================================

object RandomForest {

    data class ForestResult(
        val score: Int,
        val riskLevel: RiskLevel
    )

    fun predict(features: BehaviorFeatures): ForestResult {

        val score =
            DecisionTrees.screenTimeRisk(features.totalScreenMinutes) +
                    DecisionTrees.socialMediaRisk(features.socialMediaMinutes) +
                    DecisionTrees.nightUsageRisk(features.nightUsageMinutes)

        val finalScore = (score / 3).coerceIn(0, 100)

        val risk = when {
            finalScore > 70 -> RiskLevel.HIGH
            finalScore > 40 -> RiskLevel.MODERATE
            else -> RiskLevel.LOW
        }

        return ForestResult(finalScore, risk)
    }
}