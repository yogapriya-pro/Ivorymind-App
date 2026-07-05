package com.example.parentmode.notification

object InsightAlertStore {

    private val alerts = mutableListOf<InsightAlert>()

    fun addAlert(message: String, level: String = "INFO") {
        alerts.add(0, InsightAlert(message, System.currentTimeMillis(), level))
    }

    fun getAll(): List<InsightAlert> {
        return alerts
    }

    fun clear() {
        alerts.clear()
    }
}