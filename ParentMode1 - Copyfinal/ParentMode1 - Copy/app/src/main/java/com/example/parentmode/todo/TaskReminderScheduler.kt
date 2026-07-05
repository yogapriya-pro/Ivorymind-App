package com.example.parentmode.todo

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

object TaskReminderScheduler {

    private const val FIVE_MINUTES_MS = 5 * 60 * 1000L

    /**
     * Call this after inserting a task.
     * taskId   — the Room primary key of the inserted task
     * taskTitle — shown in notification
     * startTime — epoch millis of task start
     */
    fun schedule(context: Context, taskId: Int, taskTitle: String, startTime: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)

        val beforeTime = startTime - FIVE_MINUTES_MS   // 5 min BEFORE
        val afterTime  = startTime + FIVE_MINUTES_MS   // 5 min AFTER

        // Only schedule if the trigger time is in the future
        val now = System.currentTimeMillis()

        if (beforeTime > now) {
            setAlarm(context, alarmManager, taskId, taskTitle,
                beforeTime, TodoReminderReceiver.TYPE_BEFORE)
        }

        if (afterTime > now) {
            setAlarm(context, alarmManager, taskId, taskTitle,
                afterTime, TodoReminderReceiver.TYPE_AFTER)
        }
    }

    /**
     * Call this when a task is completed — cancels the "still pending" alarm.
     */
    fun cancelPendingReminder(context: Context, taskId: Int) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, TodoReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode(taskId, TodoReminderReceiver.TYPE_AFTER),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    // ── private helpers ──────────────────────────────────────────────────────

    private fun setAlarm(
        context: Context,
        alarmManager: AlarmManager,
        taskId: Int,
        taskTitle: String,
        triggerAtMillis: Long,
        type: String
    ) {
        val intent = Intent(context, TodoReminderReceiver::class.java).apply {
            putExtra(TodoReminderReceiver.EXTRA_TASK_ID,    taskId)
            putExtra(TodoReminderReceiver.EXTRA_TASK_TITLE, taskTitle)
            putExtra(TodoReminderReceiver.EXTRA_TYPE,       type)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode(taskId, type),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Use setExactAndAllowWhileIdle so it fires even in Doze mode
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12+ requires SCHEDULE_EXACT_ALARM permission
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                // Fallback — slightly less precise
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    // Unique request code: taskId * 100 + (type offset)
    private fun requestCode(taskId: Int, type: String): Int =
        if (type == TodoReminderReceiver.TYPE_BEFORE) taskId * 100 + 1
        else taskId * 100 + 2
}