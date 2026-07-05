package com.example.parentmode.todo

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.parentmode.R
import com.example.parentmode.notification.NotificationModel
import com.example.parentmode.notification.NotificationStore

object TodoNotificationHelper {

    const val CHANNEL_ID = "task_reminder_channel"
    const val CHANNEL_NAME = "Task Reminders"

    // ─────────────────────────────────────────────
    // CREATE CHANNEL (CALL ONCE IN APP START)
    // ─────────────────────────────────────────────
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminders for your scheduled tasks"
                enableVibration(true)
            }

            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    // ─────────────────────────────────────────────
    // SEND NOTIFICATION + SAVE TO STORE
    // ─────────────────────────────────────────────
    fun sendNotification(
        context: Context,
        notifId: Int,
        title: String,
        message: String
    ) {

        val intent = Intent(context, TodoActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_schedule)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(notifId, notification)

        // ─────────────────────────────────────────────
        // SAVE TO SHARED PREF STORE (FIXED TYPE)
        // ─────────────────────────────────────────────
        NotificationStore.add(
            context,
            NotificationModel(
                title = title,
                message = message,
                type = "TODO", // 🔥 IMPORTANT FIX (NOT REMINDER)
                packageName = "TODO",
                category = "TASK",
                tag = "URGENT",
                iconType = "ALERT"
            )
        )
    }
}