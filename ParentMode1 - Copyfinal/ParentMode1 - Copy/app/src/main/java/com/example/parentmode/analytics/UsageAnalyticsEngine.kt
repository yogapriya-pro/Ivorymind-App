package com.example.parentmode.analytics

import android.app.usage.UsageStatsManager
import android.content.Context
import java.util.*

data class AppUsage(val packageName: String, val minutes: Int)

data class DayReport(
    val day: String,
    val totalMinutes: Int,
    val apps: List<AppUsage>
)

class UsageAnalyticsEngine(private val context: Context) {

    private val usm =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    fun getToday(): DayReport {

        val cal = Calendar.getInstance()
        val end = System.currentTimeMillis()

        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)

        return buildDay("Today", cal.timeInMillis, end)
    }

    fun getWeek(): List<DayReport> {

        val list = mutableListOf<DayReport>()

        for (i in 6 downTo 0) {

            val calEnd = Calendar.getInstance()
            calEnd.add(Calendar.DAY_OF_YEAR, -i)
            calEnd.set(Calendar.HOUR_OF_DAY, 23)

            val calStart = Calendar.getInstance()
            calStart.add(Calendar.DAY_OF_YEAR, -i)
            calStart.set(Calendar.HOUR_OF_DAY, 0)

            val name = when (i) {
                6 -> "Mon"
                5 -> "Tue"
                4 -> "Wed"
                3 -> "Thu"
                2 -> "Fri"
                1 -> "Sat"
                else -> "Sun"
            }

            list.add(buildDay(name, calStart.timeInMillis, calEnd.timeInMillis))
        }

        return list
    }

    private fun buildDay(name: String, start: Long, end: Long): DayReport {

        val stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            start,
            end
        )

        val map = mutableMapOf<String, Int>()
        var total = 0

        for (s in stats) {
            val mins = (s.totalTimeInForeground / 1000 / 60).toInt()
            if (mins > 0) {
                map[s.packageName] = mins
                total += mins
            }
        }

        return DayReport(
            name,
            total,
            map.map { AppUsage(it.key, it.value) }
        )
    }
}