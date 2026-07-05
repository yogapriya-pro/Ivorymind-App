package com.example.parentmode.utils

import android.content.Context
import com.example.parentmode.migrations.AppUsageDatabase
import com.example.parentmode.models.AppUsage
import com.example.parentmode.models.AppUsageEntity
import com.example.parentmode.models.AppStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.*
import kotlin.collections.HashMap

class UsageUtils(private val context: Context) {

    /** Get today's usage from UsageStatsManager, formatted as AppUsage list */
    fun getFormattedUsage(): List<AppUsage> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
        val end = System.currentTimeMillis()
        val start = end - 24 * 60 * 60 * 1000
        val stats = usm.queryUsageStats(android.app.usage.UsageStatsManager.INTERVAL_DAILY, start, end)

        return stats.filter { it.totalTimeInForeground > 0 }
            .map { AppUsage(it.packageName, it.totalTimeInForeground) }
            .sortedByDescending { it.time }
    }

    /** Sync today's usage to Room database */
    suspend fun syncTodayUsageToDB() {
        withContext(Dispatchers.IO) {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
            val end = System.currentTimeMillis()
            val start = end - 24 * 60 * 60 * 1000
            val stats = usm.queryUsageStats(android.app.usage.UsageStatsManager.INTERVAL_DAILY, start, end)

            val dao = AppUsageDatabase.getDatabase(context).appUsageDao()

            stats.forEach { usage ->
                if (usage.totalTimeInForeground > 0) {
                    val entity = AppUsageEntity(
                        appName = usage.packageName,
                        packageName = usage.packageName,
                        usageTime = usage.totalTimeInForeground,
                        date = System.currentTimeMillis(),
                        openCount = 1
                    )
                    dao.insertUsage(entity)
                }
            }
        }
    }

    /** Insert single app usage into DB */
    suspend fun insertAppUsage(appDetails: com.example.parentmode.models.AppDetails) {
        val dao = AppUsageDatabase.getDatabase(context).appUsageDao()
        val entity = AppUsageEntity(
            appName = appDetails.appName,
            packageName = appDetails.packageName,
            usageTime = appDetails.totalTimeInForeground,
            date = System.currentTimeMillis(),
            openCount = appDetails.usageCount
        )
        withContext(Dispatchers.IO) { dao.insertUsage(entity) }
    }

    /** Helper: Get total usage between start and end timestamps */
    private suspend fun getUsageBetween(timestamp: Long, days: Int): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        val start = cal.timeInMillis
        val end = start + days * 24 * 60 * 60 * 1000 - 1

        val dao = AppUsageDatabase.getDatabase(context).appUsageDao()
        return withContext(Dispatchers.IO) { dao.getTotalUsageBetween(start, end) ?: 0L }
    }

    /** Daily, weekly, yearly usage in milliseconds */
    suspend fun getUsageForDay(timestamp: Long) = getUsageBetween(timestamp, 1)
    suspend fun getUsageForWeek(timestamp: Long) = getUsageBetween(timestamp, 7)

    suspend fun getUsageForYear(timestamp: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        cal.set(Calendar.DAY_OF_YEAR, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        val startOfYear = cal.timeInMillis
        val endOfYear = startOfYear + cal.getActualMaximum(Calendar.DAY_OF_YEAR) * 24 * 60 * 60 * 1000 - 1

        val dao = AppUsageDatabase.getDatabase(context).appUsageDao()
        return withContext(Dispatchers.IO) { dao.getTotalUsageBetween(startOfYear, endOfYear) ?: 0L }
    }

    /** Daily/weekly/yearly usage in minutes */
    suspend fun getTodayUsageMinutes(): Long = getUsageForDay(System.currentTimeMillis()) / (1000 * 60)
    suspend fun getWeeklyUsageMinutes(): Long = getUsageForWeek(System.currentTimeMillis()) / (1000 * 60)
    suspend fun getYearlyUsageMinutes(): Long = getUsageForYear(System.currentTimeMillis()) / (1000 * 60)

    /** Top apps usage for today */
    suspend fun getTopAppsForToday(): List<AppUsage> {
        val dao = AppUsageDatabase.getDatabase(context).appUsageDao()
        val start = System.currentTimeMillis() - 24 * 60 * 60 * 1000
        val end = System.currentTimeMillis()
        val entities = withContext(Dispatchers.IO) { dao.getUsagesBetween(start, end) }
        return entities.map { AppUsage(it.appName, it.usageTime) }
            .sortedByDescending { it.time }
    }

    /** Load general app events for UsageActivity, returns Map<packageName, AppStats> */
    suspend fun loadGeneralAppEvents(minutes: Int): Map<String, AppStats> {
        val dao = AppUsageDatabase.getDatabase(context).appUsageDao()
        val now = System.currentTimeMillis()
        val start = now - minutes * 60 * 1000L
        val entities = withContext(Dispatchers.IO) { dao.getUsagesBetween(start, now) }

        val statsMap = HashMap<String, AppStats>()
        entities.forEach { entity ->
            val existing = statsMap[entity.packageName]
            if (existing != null) {
                existing.totalTimeSpent += entity.usageTime
                existing.usageCount += entity.openCount
                existing.lastTimeUsed = maxOf(existing.lastTimeUsed, entity.date)
            } else {
                statsMap[entity.packageName] = AppStats(
                    packageName = entity.packageName,
                    totalTimeSpent = entity.usageTime,
                    usageCount = entity.openCount,
                    lastTimeUsed = entity.date
                )
            }
        }
        return statsMap
    }
    suspend fun getYesterdayUsageMinutes(): Long {
        val cal = Calendar.getInstance()

        // Move to yesterday
        cal.add(Calendar.DAY_OF_YEAR, -1)

        // Start of yesterday
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        val start = cal.timeInMillis
        val end = start + 24 * 60 * 60 * 1000 - 1

        val dao = AppUsageDatabase.getDatabase(context).appUsageDao()

        val total = withContext(Dispatchers.IO) {
            dao.getTotalUsageBetween(start, end) ?: 0L
        }

        return total / (1000 * 60)
    }
}