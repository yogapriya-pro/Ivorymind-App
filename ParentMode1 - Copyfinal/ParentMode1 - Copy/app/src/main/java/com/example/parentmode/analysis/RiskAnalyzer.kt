package com.example.parentmode.analysis

import com.example.parentmode.models.AppUsage

object RiskAnalyzer {

    data class RiskResult(
        val riskLevel: String,
        val message: String,
        val score: Int
    )

    fun analyzeUsage(appList: List<AppUsage>): RiskResult {

        val totalTime = appList.sumOf { it.time }

        // convert to hours
        val hours = totalTime / (1000 * 60 * 60)

        return when {
            hours < 2 -> RiskResult(
                riskLevel = "LOW",
                message = "Healthy usage 👍",
                score = 20
            )

            hours in 2..4 -> RiskResult(
                riskLevel = "MEDIUM",
                message = "Moderate usage ⚠️",
                score = 50
            )

            hours in 5..7 -> RiskResult(
                riskLevel = "HIGH",
                message = "Too much screen time 🚨",
                score = 75
            )

            else -> RiskResult(
                riskLevel = "CRITICAL",
                message = "Addiction risk 🔥",
                score = 100
            )
        }
    }
}