package com.example.parentmode.utils

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.example.parentmode.helpers.DateTimeHelpers
import com.example.parentmode.migrations.ApUsageDatabase
import com.example.parentmode.models.ApDetails
import com.example.parentmode.models.ApStats
import com.example.parentmode.models.ApUsage
import com.example.parentmode.models.CustomActivityMap

class UsageUtil(private val context: Context) {

    private val appUsageDao by lazy {
        ApUsageDatabase.getDatabase(context).appUsageDao()
    }

    inner class Usage {

        /* -------------------- DATABASE SYNC -------------------- */

        suspend fun syncAppUsageInDB(appDetails: ApDetails) {
            val now = DateTimeHelpers.getSystemCurrentTimeNow()

            val newUsage = ApUsage(
                appName = appDetails.appName,
                packageName = appDetails.packageName,
                frequency = 0,
                lastOpenTime = appDetails.lastTimeUsed,
                createdAt = now
            )

            val savedUsage = appUsageDao.getMostRecentAppUsage(appDetails.packageName)

            if (savedUsage == null) {
                appUsageDao.addAppUsage(newUsage)
                return
            }

            val isWithinLastHour =
                DateTimeHelpers.isWithInLastMinutes(savedUsage.createdAt, now, 60)

            if (isWithinLastHour) {
                val isNewOpen =
                    savedUsage.lastOpenTime != appDetails.lastTimeUsed &&
                            !DateTimeHelpers.isWithInLastMinutes(
                                savedUsage.lastOpenTime,
                                now,
                                1
                            )

                if (isNewOpen) {
                    savedUsage.frequency += 1
                    savedUsage.lastOpenTime = appDetails.lastTimeUsed
                    appUsageDao.updateAppUsage(savedUsage)
                }
            } else {
                appUsageDao.addAppUsage(newUsage)
            }
        }

        suspend fun cleanUpAppUsageInDB() {
            appUsageDao.deleteOldAppUsages()
        }

        /* -------------------- USAGE EVENTS -------------------- */

        fun loadGeneralAppEvents(timeInMinutes: Int): HashMap<String, ApStats> {

            val nonSystemApps =
                GeneralUtils().Utils().getNonSystemAppsList(context)

            val usageStatsManager =
                context.getSystemService(AppCompatActivity.USAGE_STATS_SERVICE)
                        as UsageStatsManager

            // ✅ API 24 compatible time calculation
            val startTime = System.currentTimeMillis() -
                    timeInMinutes * 60_000L

            val usageEvents =
                usageStatsManager.queryEvents(startTime, System.currentTimeMillis())

            val appEventMap = HashMap<String, MutableList<UsageEvents.Event>>()

            while (usageEvents.hasNextEvent()) {
                val event = UsageEvents.Event()
                usageEvents.getNextEvent(event)

                if (!event.isLifecycleEvent()) continue
                if (nonSystemApps[event.packageName] == null) continue

                appEventMap
                    .getOrPut(event.packageName) { mutableListOf() }
                    .add(event)
            }

            return calculateStats(appEventMap)
        }

        /* -------------------- STATS CALCULATION -------------------- */

        private fun calculateStats(
            appEventMap: HashMap<String, MutableList<UsageEvents.Event>>
        ): HashMap<String, ApStats> {

            val appStatsMap = HashMap<String, ApStats>()

            for ((packageName, events) in appEventMap) {

                val activityEventMap = HashMap<String, CustomActivityMap>()

                for (event in events) {

                    val className = event.className ?: continue

                    Log.d(
                        "USAGE",
                        "Class=$className Type=${event.eventType} Time=${
                            DateTimeHelpers.getDateTimeBreakdown(event.timeStamp)
                        }"
                    )

                    when (event.eventType) {

                        UsageEvents.Event.ACTIVITY_RESUMED -> {
                            activityEventMap[className] =
                                CustomActivityMap(event.timeStamp, event.eventType)

                            appStatsMap.putIfAbsent(
                                packageName,
                                ApStats(packageName, 0, event.timeStamp, 0)
                            )
                        }

                        UsageEvents.Event.ACTIVITY_PAUSED,
                        UsageEvents.Event.ACTIVITY_STOPPED -> {

                            val startEvent = activityEventMap[className]
                            if (startEvent?.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {

                                val timeSpent = event.timeStamp - startEvent.timeStamp
                                if (timeSpent > 0) {

                                    val stats =
                                        appStatsMap.getOrPut(packageName) {
                                            ApStats(packageName, 0, event.timeStamp, 0)
                                        }

                                    stats.totalTimeSpent += timeSpent
                                    stats.lastTimeUsed = event.timeStamp
                                    stats.usageCount += 1
                                }
                            }

                            activityEventMap[className] =
                                CustomActivityMap(event.timeStamp, event.eventType)
                        }
                    }
                }
            }

            return appStatsMap
        }
    }

    /* -------------------- TOTAL SCREEN TIME -------------------- */

    fun getTotalUsageMinutes(timeInMinutes: Int): Long {
        val statsMap = Usage().loadGeneralAppEvents(timeInMinutes)

        var totalMillis = 0L
        for (stats in statsMap.values) {
            totalMillis += stats.totalTimeSpent
        }

        return totalMillis / 1000 / 60
    }

    fun getTodayUsageMinutes(): Long {
        return getTotalUsageMinutes(24 * 60)
    }
}

/* -------------------- EXTENSION FUNCTION -------------------- */

private fun UsageEvents.Event.isLifecycleEvent(): Boolean {
    return eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
            eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
            eventType == UsageEvents.Event.ACTIVITY_STOPPED
}
