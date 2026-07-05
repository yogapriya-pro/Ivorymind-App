package com.example.parentmode.worker.services

import android.annotation.SuppressLint
import android.app.*
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.IBinder
import androidx.annotation.Nullable
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.parentmode.R
import com.example.parentmode.constants.StatsTypeMap
import com.example.parentmode.helpers.DateTimeHelper
import com.example.parentmode.models.AppDetails
import com.example.parentmode.utils.GeneralUtils
import com.example.parentmode.utils.UsageUtils
import kotlinx.coroutines.runBlocking
import java.util.*
import java.util.concurrent.TimeUnit
import java.util.stream.Collectors

class AppUsageService : Service() {

    @Nullable
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    private fun loadLastUsedStats() {
        val usm = baseContext.getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager
        var appList = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_BEST,
            System.currentTimeMillis() - TimeUnit.HOURS.toMillis(1),
            System.currentTimeMillis()
        )

        appList = appList.stream()
            .filter { it.lastTimeUsed > 0 }
            .collect(Collectors.toList())

        if (appList.isNotEmpty()) {
            val mySortedMap: MutableMap<String, UsageStats> = TreeMap()
            for (usageStats in appList) {
                mySortedMap[usageStats.packageName] = usageStats
            }
            handleAppsLastUsage(mySortedMap)
        }
    }

    private fun handleAppsLastUsage(mySortedMap: Map<String, UsageStats>) {
        val appsList: ArrayList<AppDetails> = ArrayList()
        val usageStatsList: List<UsageStats> = ArrayList(mySortedMap.values)
        val totalTime: Long = usageStatsList.sumOf { it.lastTimeUsed }

        for (usageStats in usageStatsList) {
            try {
                val packageName = usageStats.packageName
                var icon = ContextCompat.getDrawable(baseContext, R.drawable.ic_launcher_background)
                var appName = packageName.substringAfterLast(".")

                if (GeneralUtils().Utils().isAppInformationAvailable(applicationContext, packageName)) {
                    val ai: ApplicationInfo = applicationContext.packageManager.getApplicationInfo(packageName, 0)
                    icon = applicationContext.packageManager.getApplicationIcon(ai)
                    appName = applicationContext.packageManager.getApplicationLabel(ai).toString()
                }

                if (appName.trim().isNotEmpty()) {
                    val lastTimeUsedStr = DateTimeHelper.getDateTimeBreakdown(usageStats.lastTimeUsed)
                    val usagePercentage = if (totalTime > 0) (usageStats.lastTimeUsed * 100 / totalTime).toInt() else 0

                    val usageStatDTO = AppDetails(
                        id = packageName.hashCode().toLong(),
                        appIcon = icon,
                        appName = appName,
                        packageName = packageName,
                        usagePercentage = usagePercentage,
                        category = "",
                        totalTimeInForeground = usageStats.lastTimeUsed,
                        statType = StatsTypeMap().LAST_TIME_OPENED,
                        usageCount = 0,
                        lastTimeUsed = lastTimeUsedStr
                    )

                    appsList.add(usageStatDTO)

                    // ✅ Correct UsageUtils call
                    runBlocking {
                        UsageUtils(applicationContext).insertAppUsage(usageStatDTO)
                    }
                }

            } catch (e: PackageManager.NameNotFoundException) {
                e.printStackTrace()
            }
        }
    }

    private val delayTime: Long = TimeUnit.SECONDS.toMillis(5)
    private val usageCountHandler: Handler = Handler()
    private val timerRunnable: Runnable = object : Runnable {
        override fun run() {
            try {
                println("USAGE SERVICE RUNNING")
                loadLastUsedStats()
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                usageCountHandler.postDelayed(this, delayTime)
            }
        }
    }

    private val cleanupDelayTime: Long = TimeUnit.HOURS.toMillis(24)
    private val usageCountCleanupHandler: Handler = Handler()
    private val cleanupTimerRunnable: Runnable = object : Runnable {
        override fun run() {
            try {
                cleanupLastUsedStats()
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                usageCountCleanupHandler.postDelayed(this, cleanupDelayTime)
            }
        }
    }

    private fun cleanupLastUsedStats() {
        runBlocking {
            UsageUtils(applicationContext).syncTodayUsageToDB() // or cleanUp logic
        }
    }

    @SuppressLint("ForegroundServiceType")
    override fun onCreate() {
        super.onCreate()
        startForeground(62318, buildNotification())
        usageCountHandler.postDelayed(timerRunnable, 0)
        usageCountCleanupHandler.postDelayed(cleanupTimerRunnable, 0)
    }

    private fun buildNotification(): Notification {
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val builder: NotificationCompat.Builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("ID", "App Usage Service", NotificationManager.IMPORTANCE_LOW)
            notificationManager.createNotificationChannel(channel)
            NotificationCompat.Builder(this, channel.id)
        } else {
            NotificationCompat.Builder(this)
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        launchIntent?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        val contentIntent = PendingIntent.getActivity(this, 0, launchIntent!!, PendingIntent.FLAG_IMMUTABLE)

        return builder
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Analysing your app usages")
            .setColor(Color.parseColor("#0f9595"))
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setPriority(Notification.PRIORITY_MIN)
            .setContentIntent(contentIntent)
            .build().apply {
                flags = flags or Notification.FLAG_ONLY_ALERT_ONCE
            }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onDestroy() {
        super.onDestroy()
        // Restart if needed
        // ForegroundServiceLauncher().Foreground().getInstance()?.startService(this)
    }
}