package com.example.parentmode.todo

object TodoManager {

    fun completeTask(task: TodoEntity): TodoEntity {
        return task.copy(
            isCompleted = true,
            endTime = System.currentTimeMillis()
        )
    }

    // ✅ NEW: Get readable duration
    fun getTaskDuration(task: TodoEntity): String {
        return TimeUtils.duration(task.startTime, task.endTime)
    }

    // ✅ NEW: Get formatted time range
    fun getFormattedTime(task: TodoEntity): String {
        val start = TimeUtils.format(task.startTime)
        val end = TimeUtils.format(task.endTime)
        return "$start - $end"
    }
}