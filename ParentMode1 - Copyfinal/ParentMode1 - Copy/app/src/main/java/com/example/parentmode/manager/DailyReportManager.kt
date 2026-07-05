package com.example.parentmode.manager

import android.content.Context
import com.example.parentmode.data.AppUsageEntity
import com.example.parentmode.data.DailyReportEntity
import com.example.parentmode.repository.ParentRepository
import com.example.parentmode.util.formatMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class DailyReportManager(private val context: Context) {

    private val repository: ParentRepository = ParentRepository(context)
    private val usageManager: UsageManager   = UsageManager(context)
    private val limitManager: LimitManager   = LimitManager(context)
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    suspend fun generateAndSendReport(
        studentId: String,
        parentId: String
    ): DailyReportEntity = withContext(Dispatchers.IO) {

        val today = dateFormat.format(Date())

        // Collect fresh usage data
        usageManager.collectAndSaveUsage(studentId)

        // Get today's usage sorted by most used
        val usageList: List<AppUsageEntity> = usageManager.getUsageForToday(studentId)
            .sortedByDescending { it.usageTimeMillis }

        // Total screen time
        val totalTime: Long = usageList.sumOf { it.usageTimeMillis }

        // Top 5 apps as JSON
        val topAppsJson: String = buildTopAppsJson(usageList.take(5))

        // Apps that exceeded their limits
        val exceededJson: String = buildExceededLimitsJson(studentId, usageList)

        val report = DailyReportEntity(
            studentId = studentId,
            parentId = parentId,
            date = today,
            totalScreenTimeMillis = totalTime,
            topApps = topAppsJson,
            exceededLimits = exceededJson
        )

        repository.insertDailyReport(report)
        sendNotificationToParent(report)

        report
    }

    private suspend fun buildExceededLimitsJson(
        studentId: String,
        usageList: List<AppUsageEntity>
    ): String {
        val array = JSONArray()
        usageList.forEach { usage ->
            val exceeded = limitManager.hasExceededLimit(
                studentId, usage.packageName, usage.usageTimeMillis
            )
            if (exceeded) {
                val obj = JSONObject()
                obj.put("appName", usage.appName)
                obj.put("usageTime", formatMillis(usage.usageTimeMillis))
                array.put(obj)
            }
        }
        return array.toString()
    }

    private fun buildTopAppsJson(apps: List<AppUsageEntity>): String {
        val array = JSONArray()
        apps.forEach { app ->
            val obj = JSONObject()
            obj.put("appName", app.appName)
            obj.put("packageName", app.packageName)
            obj.put("usageTime", formatMillis(app.usageTimeMillis))
            obj.put("usageMillis", app.usageTimeMillis)
            array.put(obj)
        }
        return array.toString()
    }

    private fun sendNotificationToParent(report: DailyReportEntity) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE)
                as android.app.NotificationManager

        val channelId = "daily_report_channel"
        val channel = android.app.NotificationChannel(
            channelId,
            "Daily Reports",
            android.app.NotificationManager.IMPORTANCE_HIGH
        )
        nm.createNotificationChannel(channel)

        val exceededCount = try {
            JSONArray(report.exceededLimits).length()
        } catch (e: Exception) { 0 }

        val totalTime = formatMillis(report.totalScreenTimeMillis)

        val notification = androidx.core.app.NotificationCompat
            .Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Daily Report — ${report.date}")
            .setContentText("Total screen time: $totalTime")
            .setStyle(
                androidx.core.app.NotificationCompat.BigTextStyle()
                    .bigText(
                        "Total screen time: $totalTime\n" +
                                "Apps over limit: $exceededCount\n" +
                                "Tap to view full report"
                    )
            )
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        nm.notify(report.date.hashCode(), notification)
    }

    suspend fun getReportsForParent(parentId: String): List<DailyReportEntity> =
        withContext(Dispatchers.IO) {
            repository.getReportsForParent(parentId)
        }

    suspend fun getTodayReport(studentId: String): DailyReportEntity? =
        withContext(Dispatchers.IO) {
            val today = dateFormat.format(Date())
            repository.getReportForDate(studentId, today)
        }
}