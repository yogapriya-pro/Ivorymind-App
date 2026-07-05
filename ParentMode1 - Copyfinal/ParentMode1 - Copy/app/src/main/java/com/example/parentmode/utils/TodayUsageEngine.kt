package com.example.parentmode.utils

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.example.parentmode.access.UsageRange
import java.util.Calendar

data class TodayUsageData(
    val totalMinutes: Int,
    val appUsage: Map<String, Int>,
    val timeline: List<UsageRange>
)

class TodayUsageEngine(private val context: Context) {

    private val usm =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    fun getTodayData(): TodayUsageData {

        val calendar = Calendar.getInstance()
        val endTime = calendar.timeInMillis

        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)

        val startTime = calendar.timeInMillis

        // =====================================================
        // APP USAGE (CORRECT METHOD)
        // =====================================================

        val appUsage = mutableMapOf<String, Int>()

        val stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            startTime,
            endTime
        )

        stats.forEach {

            val pkg = it.packageName

            // Skip system apps
            if (
                pkg.contains("system", true) ||
                pkg.contains("launcher", true) ||
                pkg.contains("inputmethod", true) ||
                pkg.contains("googlequicksearchbox", true) ||
                pkg.contains("permissioncontroller", true)
            ) {
                return@forEach
            }

            val mins =
                (it.totalTimeInForeground / 1000 / 60).toInt()

// 🔥 Ignore tiny/background usage
            if (mins >= 2) {
                appUsage[pkg] = mins
            }
        }

        // =====================================================
        // TOTAL SCREEN TIME
        // =====================================================

        val totalMinutes = appUsage.values.sum()

        // =====================================================
        // TIMELINE (FOR GRAPH ONLY)
        // =====================================================

        val timeline = mutableListOf<UsageRange>()

        val events = usm.queryEvents(startTime, endTime)
        val event = UsageEvents.Event()

        val lastStartMap = mutableMapOf<String, Long>()

        while (events.hasNextEvent()) {

            events.getNextEvent(event)

            val pkg = event.packageName ?: continue

            if (
                pkg.contains("system", true) ||
                pkg.contains("launcher", true) ||
                pkg.contains("inputmethod", true) ||
                pkg.contains("googlequicksearchbox", true) ||
                pkg.contains("permissioncontroller", true)
            ) {
                continue
            }

            when (event.eventType) {

                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    lastStartMap[pkg] = event.timeStamp
                }

                UsageEvents.Event.MOVE_TO_BACKGROUND -> {

                    val start = lastStartMap[pkg] ?: continue

                    val startMin =
                        ((start - startTime) / 60000).toInt()

                    val endMin =
                        ((event.timeStamp - startTime) / 60000).toInt()

                    if (endMin > startMin) {

                        timeline.add(
                            UsageRange(
                                startMin = startMin,
                                endMin = endMin,
                                type = "APP"
                            )
                        )
                    }

                    lastStartMap.remove(pkg)
                }
            }
        }

        // =====================================================
        // HANDLE CURRENTLY RUNNING APP
        // =====================================================

        val now = System.currentTimeMillis()

        for ((_, start) in lastStartMap) {

            val startMin =
                ((start - startTime) / 60000).toInt()

            val endMin =
                ((now - startTime) / 60000).toInt()

            if (endMin > startMin) {

                timeline.add(
                    UsageRange(
                        startMin = startMin,
                        endMin = endMin,
                        type = "APP"
                    )
                )
            }
        }

        // =====================================================
        // FINAL RETURN
        // =====================================================

        return TodayUsageData(
            totalMinutes = totalMinutes,
            appUsage = appUsage,
            timeline = timeline
        )
    }
}