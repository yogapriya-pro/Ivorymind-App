package com.example.parentmode.todo

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TodoDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TodoEntity): Long

    @Update
    suspend fun update(task: TodoEntity)

    @Delete
    suspend fun delete(task: TodoEntity)

    @Query("SELECT * FROM todo_table ORDER BY id DESC")
    fun getAllTasks(): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todo_table WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: Int): TodoEntity?

    // ✅ Get all completed tasks (for streak calculation)
    @Query("SELECT * FROM todo_table WHERE isCompleted = 1 ORDER BY completedAt ASC")
    suspend fun getAllCompletedTasks(): List<TodoEntity>

    // ✅ Count completed tasks between two timestamps
    @Query("""
        SELECT COUNT(*) FROM todo_table 
        WHERE isCompleted = 1 
        AND completedAt >= :startOfDay 
        AND completedAt <= :endOfDay
    """)
    suspend fun countCompletedTasksForDay(startOfDay: Long, endOfDay: Long): Int

    @Query("SELECT * FROM todo_table")
    fun getAllTasksSync(): List<TodoEntity>
}