package com.example.parentmode.utils

import android.app.usage.UsageStatsManager
import android.content.Context
import com.example.parentmode.models.AppUsage

object UsageStatsHelper {

    fun getUsageStats(context: Context): List<AppUsage> {

        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val endTime = System.currentTimeMillis()
        val startTime = endTime - 1000 * 60 * 60 * 24 // last 24 hours

        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            startTime,
            endTime
        )

        val result = mutableListOf<AppUsage>()

        for (usage in stats) {
            val time = usage.totalTimeInForeground

            if (time > 0) {
                result.add(
                    AppUsage(
                        name = usage.packageName, // simple display
                        time = time
                    )
                )
            }
        }

        return result.sortedByDescending { it.time }
    }
}