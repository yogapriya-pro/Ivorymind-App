package com.example.parentmode.productive

enum class AppCategory(
    val isProductive: Boolean,
    val label: String,
    val emoji: String
) {

    STUDY_LEARNING(true, "Study", "📚"),
    WORK_PRODUCTIVITY(true, "Work", "💼"),
    COMMUNICATION(true, "Chat", "💬"),

    SOCIAL_MEDIA(false, "Social", "📱"),
    ENTERTAINMENT(false, "Entertainment", "🎮"),
    GAMING(false, "Gaming", "🎯"),

    NEWS(true, "News", "📰"),
    HEALTH_FITNESS(true, "Health", "💪"),
    UTILITIES(true, "Utility", "⚙️"),
    SHOPPING(false, "Shopping", "🛍️"),

    UNKNOWN(false, "Unknown", "❓")
}