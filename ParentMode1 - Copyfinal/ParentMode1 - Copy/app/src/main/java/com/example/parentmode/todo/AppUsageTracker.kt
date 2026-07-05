package com.example.parentmode.todo

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process

class AppUsageTracker(private val context: Context) {

    // ✅ Check permission safely
    fun hasUsagePermission(): Boolean {

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.KITKAT) {
            return false
        }

        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager

        val mode = appOps.checkOpNoThrow(
            "android:get_usage_stats",
            Process.myUid(),
            context.packageName
        )

        return mode == AppOpsManager.MODE_ALLOWED
    }

    // ✅ Accurate usage tracking
    fun getUsageTime(packageName: String, start: Long, end: Long): Long {

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            return 0L
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val events = usm.queryEvents(start, end)
        val event = UsageEvents.Event()

        var totalTime = 0L
        var startTime = 0L

        while (events.hasNextEvent()) {
            events.getNextEvent(event)

            if (event.packageName == packageName) {

                when (event.eventType) {

                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        startTime = event.timeStamp
                    }

                    UsageEvents.Event.ACTIVITY_PAUSED -> {
                        if (startTime != 0L) {
                            totalTime += event.timeStamp - startTime
                            startTime = 0L
                        }
                    }
                }
            }
        }

        return totalTime
    }
}