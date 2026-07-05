package com.example.parentmode.manager

import android.app.usage.UsageStatsManager
import android.content.Context
import com.example.parentmode.data.AppUsageEntity
import com.example.parentmode.repository.ParentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class UsageManager(private val context: Context) {

    private val repository = ParentRepository(context)
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    suspend fun collectAndSaveUsage(studentId: String) =
        withContext(Dispatchers.IO) {
            val usageStatsManager = context.getSystemService(
                Context.USAGE_STATS_SERVICE
            ) as UsageStatsManager

            val cal = Calendar.getInstance()
            val endTime = cal.timeInMillis

            // Start from midnight today
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val startTime = cal.timeInMillis

            val today = dateFormat.format(Date())

            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            )

            if (stats.isNullOrEmpty()) return@withContext

            // Clear today's existing records first to prevent duplicates
            repository.clearUsageForDate(studentId, today)

            // Group by package name and take max time (avoid duplicates from OS)
            val grouped = stats
                .filter { it.totalTimeInForeground > 0 }
                .groupBy { it.packageName }
                .mapValues { entry ->
                    entry.value.maxByOrNull { it.totalTimeInForeground }!!
                }

            grouped.values.forEach { stat ->
                val appName = runCatching {
                    context.packageManager
                        .getApplicationLabel(
                            context.packageManager.getApplicationInfo(
                                stat.packageName, 0
                            )
                        ).toString()
                }.getOrDefault(stat.packageName)

                repository.saveUsage(
                    AppUsageEntity(
                        studentId = studentId,
                        packageName = stat.packageName,
                        appName = appName,
                        usageTimeMillis = stat.totalTimeInForeground,
                        date = today
                    )
                )
            }
        }

    suspend fun getUsageForToday(studentId: String): List<AppUsageEntity> =
        withContext(Dispatchers.IO) {
            val today = dateFormat.format(Date())
            // Deduplicate in memory as extra safety — keep highest usage per package
            repository.getUsageForDate(studentId, today)
                .groupBy { it.packageName }
                .map { (_, entries) -> entries.maxByOrNull { it.usageTimeMillis }!! }
                .sortedByDescending { it.usageTimeMillis }
        }

    suspend fun getWeeklyUsage(studentId: String): List<AppUsageEntity> =
        withContext(Dispatchers.IO) {
            val cal = Calendar.getInstance()
            val to = dateFormat.format(cal.time)
            cal.add(Calendar.DAY_OF_YEAR, -6)
            val from = dateFormat.format(cal.time)
            repository.getUsageRange(studentId, from, to)
        }

    suspend fun getTotalScreenTimeToday(studentId: String): Long =
        withContext(Dispatchers.IO) {
            val today = dateFormat.format(Date())
            // Sum unique apps only
            repository.getUsageForDate(studentId, today)
                .groupBy { it.packageName }
                .map { (_, entries) -> entries.maxByOrNull { it.usageTimeMillis }!! }
                .sumOf { it.usageTimeMillis }
        }
}