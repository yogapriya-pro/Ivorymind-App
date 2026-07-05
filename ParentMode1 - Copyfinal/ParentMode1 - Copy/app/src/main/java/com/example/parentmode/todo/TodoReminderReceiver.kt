package com.example.parentmode.todo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.runBlocking

class TodoReminderReceiver : BroadcastReceiver() {

    companion object {
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_TASK_TITLE = "task_title"
        const val EXTRA_TYPE = "reminder_type"

        const val TYPE_BEFORE = "before"
        const val TYPE_AFTER = "after"
    }

    override fun onReceive(context: Context, intent: Intent) {

        val taskId = intent.getIntExtra(EXTRA_TASK_ID, -1)
        val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: "Task"
        val type = intent.getStringExtra(EXTRA_TYPE) ?: TYPE_BEFORE

        if (taskId == -1) return

        if (type == TYPE_BEFORE) {

            TodoNotificationHelper.sendNotification(
                context,
                taskId * 10 + 1,
                "⏰ Starting Soon",
                "$taskTitle starts in 5 minutes!"
            )

        } else {

            Thread {
                val dao = TodoDatabase.getInstance(context).todoDao()

                val task = runBlocking {
                    dao.getTaskById(taskId)
                }

                if (task != null && !task.isCompleted) {
                    TodoNotificationHelper.sendNotification(
                        context,
                        taskId * 10 + 2,
                        "📋 Pending Task",
                        "$taskTitle is still not completed!"
                    )
                }
            }.start()
        }
    }
}