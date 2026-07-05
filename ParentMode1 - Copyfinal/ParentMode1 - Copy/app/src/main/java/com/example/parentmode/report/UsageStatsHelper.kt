package com.example.parentmode.report

import android.app.AppOpsManager
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import java.util.*
import java.util.concurrent.TimeUnit

object UsageStatsHelper {

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Returns total foreground usage (ms) for each package for the given day */
    fun getDayUsageStats(context: Context, day: Calendar): Map<String, UsageStats> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val start = (day.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, 1)
        }

        return usm.queryAndAggregateUsageStats(start.timeInMillis, end.timeInMillis) ?: emptyMap()
    }

    /** Returns total screen time (hours) for each day of the week containing [weekDay] */
    fun getWeeklyScreenTimeHours(context: Context, weekDay: Calendar): List<Pair<String, Float>> {

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val labels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

        val weekStart = (weekDay.clone() as Calendar).apply {
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        return labels.mapIndexed { index, label ->

            val start = (weekStart.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, index)
            }

            val end = (start.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, 1)
            }

            val stats = usm.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                start.timeInMillis,
                end.timeInMillis
            )

            val totalMs = stats?.sumOf { it.totalTimeInForeground } ?: 0L

            // ✅ ONLY ONE CONVERSION (NO DOUBT)
            val hours = totalMs.toFloat() / 3600000f

            label to hours
        }
    }
    /** Returns per-hour usage (minutes) for a specific app on the given day */
    fun getHourlyUsage(context: Context, packageName: String, day: Calendar): List<Float> {

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val dayStart = (day.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val result = MutableList(24) { 0f }

        val endTime = System.currentTimeMillis()

        val events = usm.queryEvents(dayStart.timeInMillis, endTime)
        val event = android.app.usage.UsageEvents.Event()

        var lastStart: Long = 0L

        while (events.hasNextEvent()) {

            events.getNextEvent(event)

            if (event.packageName != packageName) continue

            when (event.eventType) {

                android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    lastStart = event.timeStamp
                }

                android.app.usage.UsageEvents.Event.MOVE_TO_BACKGROUND -> {

                    val startHour = ((lastStart - dayStart.timeInMillis) / 3600000).toInt()
                    val endHour = ((event.timeStamp - dayStart.timeInMillis) / 3600000).toInt()

                    for (h in startHour..endHour) {
                        if (h in 0..23) {
                            result[h] += ((event.timeStamp - lastStart) / 60000f)
                        }
                    }
                }
            }
        }

        return result
    }
    /** Returns daily usage (hours) for a specific app for current week */
    fun getWeeklyAppUsageHours(
        context: Context,
        packageName: String,
        weekDay: Calendar
    ): List<Pair<String, Float>> {

        val labels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val weekStart = (weekDay.clone() as Calendar).apply {
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        return labels.mapIndexed { index, label ->

            val dayStart = (weekStart.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, index)
            }

            val dayEnd = (dayStart.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, 1)
            }

            val stats = usm.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                dayStart.timeInMillis,
                dayEnd.timeInMillis
            )

            val appStat = stats?.filter { it.packageName == packageName }

            val totalMs = appStat?.sumOf { it.totalTimeInForeground } ?: 0L

            // ✅ FIXED conversion
            val hours = totalMs / (1000f * 60f * 60f)

            label to hours
        }
    }
    fun formatDuration(ms: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(ms)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
        return when {
            hours > 0 && minutes > 0 -> "$hours hr, $minutes min"
            hours > 0 -> "$hours hr"
            minutes > 0 -> "$minutes min"
            else -> "< 1 min"
        }
    }
}