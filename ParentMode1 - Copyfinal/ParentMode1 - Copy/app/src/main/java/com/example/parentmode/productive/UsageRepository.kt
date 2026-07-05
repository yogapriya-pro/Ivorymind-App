package com.example.parentmode.productive

import android.app.usage.UsageStatsManager
import android.content.Context
import com.example.parentmode.*
import java.util.*
import com.example.parentmode.classification.AppUsageInfo
import com.example.parentmode.classification.AppClassifier

class UsageRepository(private val context: Context) {

    fun getTodayUsage(): List<AppUsageInfo> {

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)

        val start = cal.timeInMillis
        val end = System.currentTimeMillis()

        val stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            start,
            end
        )

        val pm = context.packageManager
        val result = mutableListOf<AppUsageInfo>()

        stats?.forEach {
            if (it.totalTimeInForeground > 0) {

                val minutes = it.totalTimeInForeground / 1000 / 60
                val pkg = it.packageName

                val appName = try {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                } catch (e: Exception) {
                    pkg
                }

                val category = AppClassifier.classify(pkg)

                result.add(
                    AppUsageInfo(
                        packageName = pkg,
                        appName = appName,
                        totalMinutes = minutes,
                        category = category,
                        subCategory = "",
                        riskLabel = AppClassifier.riskLabel(minutes, category)
                    )
                )
            }
        }

        return result
    }
}