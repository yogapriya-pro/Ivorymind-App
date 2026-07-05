package com.example.parentmode.firebase

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

data class Task(
    val id: String = "",
    val title: String = "",
    val studentId: String = "",
    val isCompleted: Boolean = false,
    val dueDate: Timestamp? = null,
    val category: String = ""
)

data class UsageStats(
    val studentId: String = "",
    val date: String = "",
    val totalMins: Int = 0,
    val socialMins: Int = 0,
    val entertainMins: Int = 0,
    val idleMins: Int = 0,
    val sleepViolation: Boolean = false,
    val topApp: String = ""
)

data class StreakData(
    val currentStreak: Int = 0,
    val lastCompleted: String = "",
    val longestStreak: Int = 0,
    val totalTasks: Int = 0
)

class FirebaseRepository {

    private val db = FirebaseFirestore.getInstance()
    private val todayKey: String
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    // ─── TASKS ──────────────────────────────────────────────

    suspend fun getTodayTasks(studentId: String): List<Task> {
        return db.collection("tasks")
            .whereEqualTo("studentId", studentId)
            .get().await()
            .documents.map { doc ->
                doc.toObject(Task::class.java)!!.copy(id = doc.id)
            }
    }

    suspend fun addTask(task: Task): Boolean {
        return try {
            db.collection("tasks").add(task).await()
            true
        } catch (e: Exception) { false }
    }

    suspend fun markTaskComplete(taskId: String, studentId: String): Boolean {
        return try {
            db.collection("tasks").document(taskId)
                .update("isCompleted", true).await()
            updateStreak(studentId)
            true
        } catch (e: Exception) { false }
    }

    // ─── USAGE STATS ─────────────────────────────────────────

    suspend fun saveUsageStats(stats: UsageStats): Boolean {
        return try {
            val docId = "${stats.studentId}_${stats.date}"
            db.collection("usageStats").document(docId)
                .set(stats).await()
            true
        } catch (e: Exception) { false }
    }

    suspend fun getTodayUsageStats(studentId: String): UsageStats? {
        return try {
            val docId = "${studentId}_${todayKey}"
            db.collection("usageStats").document(docId)
                .get().await()
                .toObject(UsageStats::class.java)
        } catch (e: Exception) { null }
    }

    // ─── STREAKS ─────────────────────────────────────────────

    suspend fun getStreak(userId: String): StreakData {
        return try {
            db.collection("streaks").document(userId)
                .get().await()
                .toObject(StreakData::class.java) ?: StreakData()
        } catch (e: Exception) { StreakData() }
    }

    private suspend fun updateStreak(userId: String) {
        val ref = db.collection("streaks").document(userId)
        val current = ref.get().await().toObject(StreakData::class.java) ?: StreakData()
        val today = todayKey

        val newStreak = if (current.lastCompleted == getPreviousDay()) {
            current.currentStreak + 1
        } else if (current.lastCompleted == today) {
            current.currentStreak // already updated today
        } else {
            1 // streak broken, reset
        }

        ref.set(
            current.copy(
                currentStreak = newStreak,
                lastCompleted = today,
                longestStreak = maxOf(current.longestStreak, newStreak),
                totalTasks = current.totalTasks + 1
            )
        ).await()
    }

    private fun getPreviousDay(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DATE, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(cal.time)
    }
}