package com.example.parentmode.todo

import kotlinx.coroutines.flow.Flow

class TodoRepository(private val dao: TodoDao) {

    val allTasks: Flow<List<TodoEntity>> = dao.getAllTasks()

    suspend fun insert(task: TodoEntity): Long = dao.insert(task)  // ← returns Long

    suspend fun update(task: TodoEntity) = dao.update(task)

    suspend fun delete(task: TodoEntity) = dao.delete(task)
}