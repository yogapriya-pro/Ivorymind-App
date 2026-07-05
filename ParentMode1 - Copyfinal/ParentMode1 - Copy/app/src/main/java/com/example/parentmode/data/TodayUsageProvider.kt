package com.example.parentmode.data

import android.app.usage.UsageStatsManager
import android.content.Context
import java.util.Calendar

class TodayUsageProvider(private val context: Context) {

    fun getTodayUsageMap(): Map<String, Int> {

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE)
                as UsageStatsManager

        val calendar = Calendar.getInstance()
        val endTime = calendar.timeInMillis

        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)

        val startTime = calendar.timeInMillis

        val stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            startTime,
            endTime
        )

        return stats
            .filter { it.totalTimeInForeground > 0 }
            .associate {
                it.packageName to (it.totalTimeInForeground / 1000 / 60).toInt()
            }
    }

    fun getTotalTodayMinutes(): Int {
        return getTodayUsageMap().values.sum()
    }
}