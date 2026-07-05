package com.example.parentmode.utils

enum class RiskLevel {
    LOW,
    MEDIUM,
    HIGH
}

object RiskCalculator {

    fun calculateRisk(minutes: Long): RiskLevel {
        return when {
            minutes < 30 -> RiskLevel.LOW
            minutes < 120 -> RiskLevel.MEDIUM
            else -> RiskLevel.HIGH
        }
    }
}