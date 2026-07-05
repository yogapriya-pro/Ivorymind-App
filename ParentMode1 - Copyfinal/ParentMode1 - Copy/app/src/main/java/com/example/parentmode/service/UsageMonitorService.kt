package com.example.parentmode.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.parentmode.manager.LimitManager
import com.example.parentmode.manager.UsageManager
import com.example.parentmode.util.SessionPrefs
import kotlinx.coroutines.*

class UsageMonitorService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private lateinit var usageManager: UsageManager
    private lateinit var limitManager: LimitManager
    private lateinit var prefs: SessionPrefs

    companion object {
        private const val CHANNEL_ID      = "parentmode_monitor"
        private const val NOTIFICATION_ID = 1001
        private const val POLL_INTERVAL   = 60_000L
    }

    override fun onCreate() {
        super.onCreate()
        usageManager = UsageManager(this)
        limitManager = LimitManager(this)
        prefs = SessionPrefs(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification())
        startMonitoring()
        return START_STICKY
    }

    private fun startMonitoring() {
        serviceScope.launch {
            while (isActive) {
                val studentId = prefs.getStudentId()
                if (studentId != null) {
                    usageManager.collectAndSaveUsage(studentId)
                    checkLimitsAndNotify(studentId)
                }
                delay(POLL_INTERVAL)
            }
        }
    }

    private suspend fun checkLimitsAndNotify(studentId: String) {
        val usageList = usageManager.getUsageForToday(studentId)
        val limits = limitManager.getAllLimits(studentId)

        limits.forEach { limit ->
            val usedMillis = usageList
                .firstOrNull { it.packageName == limit.packageName }
                ?.usageTimeMillis ?: 0L

            val exceeded = limitManager.hasExceededLimit(
                studentId, limit.packageName, usedMillis
            )

            if (exceeded) {
                sendLimitAlert(limit.packageName, usedMillis, limit.dailyLimitMillis)
            }
        }
    }

    private fun sendLimitAlert(pkg: String, usedMs: Long, limitMs: Long) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val usedMin  = usedMs / 60_000
        val limitMin = limitMs / 60_000
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("App limit reached")
            .setContentText("$pkg: ${usedMin}m used of ${limitMin}m limit")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        nm.notify(pkg.hashCode(), notification)
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("Parent mode active")
            .setContentText("Monitoring screen time")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Screen time monitor",
            NotificationManager.IMPORTANCE_LOW
        )
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}