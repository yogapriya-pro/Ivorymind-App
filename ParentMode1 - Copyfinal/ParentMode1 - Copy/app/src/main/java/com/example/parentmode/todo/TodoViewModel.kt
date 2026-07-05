package com.example.parentmode.todo

import android.content.Context
import androidx.lifecycle.*
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.*

class TodoViewModel(
    private val repository: TodoRepository,
    private val context: Context
) : ViewModel() {

    val tasks: LiveData<List<TodoEntity>> = repository.allTasks.asLiveData()

    val pendingTasks: LiveData<List<TodoEntity>> = repository.allTasks
        .map { list ->
            val today = todayKey()
            list.map { task ->
                // ✅ Auto-reset daily tasks at the start of a new day
                if (task.isDaily && task.isCompleted && task.lastResetDate != today) {
                    val reset = task.copy(isCompleted = false, completedAt = null, lastResetDate = today)
                    repository.update(reset)
                    reset
                } else task
            }.filter { !it.isCompleted }
        }
        .asLiveData()

    val completedTasks: LiveData<List<TodoEntity>> = repository.allTasks
        .map { list -> list.filter { it.isCompleted } }
        .asLiveData()

    val currentStreak: LiveData<Int> = repository.allTasks
        .map { StreakManager.calculateStreak(context) }
        .asLiveData()

    fun addTask(
        title: String,
        app: String,
        start: Long,
        end: Long,
        priority: String,
        isDaily: Boolean = false       // ← NEW param
    ) {
        if (title.isEmpty() || start == 0L || end == 0L) return
        val task = TodoEntity(
            title      = title,
            trackedApp = app,
            startTime  = start,
            endTime    = end,
            priority   = priority,
            isDaily    = isDaily
        )
        viewModelScope.launch {
            val newId = repository.insert(task)
            TaskReminderScheduler.schedule(context, newId.toInt(), title, start)
        }
    }

    fun completeTask(task: TodoEntity) {
        viewModelScope.launch {
            repository.update(
                task.copy(
                    isCompleted = true,
                    completedAt = System.currentTimeMillis()
                )
            )
            TaskReminderScheduler.cancelPendingReminder(context, task.id)
        }
    }

    fun deleteTask(task: TodoEntity) {
        viewModelScope.launch {
            repository.delete(task)
            TaskReminderScheduler.cancelPendingReminder(context, task.id)
        }
    }

    fun updateTask(task: TodoEntity) {
        viewModelScope.launch { repository.update(task) }
    }

    private fun todayKey(): String {
        val cal = Calendar.getInstance()
        return "%04d-%02d-%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }
}