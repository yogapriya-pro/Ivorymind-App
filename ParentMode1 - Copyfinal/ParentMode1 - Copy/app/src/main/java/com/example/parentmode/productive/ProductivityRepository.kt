package com.example.parentmode.productive

import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import java.util.*

class ProductivityRepository(private val context: Context) {

    private val productiveApps = setOf(
        "com.whatsapp",
        "com.google.android.apps.docs",
        "com.android.chrome"
    )

    private val distractingApps = setOf(
        "com.instagram.android",
        "com.facebook.katana",
        "com.google.android.youtube"
    )

    fun getProductivityData(): ProductivityData {

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }

        val stats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            cal.timeInMillis,
            System.currentTimeMillis()
        ) ?: emptyList()

        var focus = 0L
        var distraction = 0L

        val map = mutableMapOf<String, Long>()

        for (s in stats) {

            val time = s.totalTimeInForeground
            val pkg = s.packageName

            if (time <= 0) continue

            map[pkg] = map.getOrDefault(pkg, 0L) + time

            when (pkg) {
                in productiveApps -> focus += time
                in distractingApps -> distraction += time
            }
        }

        val total = focus + distraction

        val score = if (total > 0)
            ((focus.toDouble() / total) * 100).toInt()
        else 0

        return ProductivityData(focus, distraction, score, map)
    }
}