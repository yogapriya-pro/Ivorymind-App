package com.example.parentmode.todo

import android.content.Context
import android.content.SharedPreferences
import java.util.*

object StreakManager {

    private const val PREFS_NAME      = "streak_prefs"
    private const val KEY_STREAK      = "current_streak"
    private const val KEY_LAST_DATE   = "last_completed_date"   // stores day start millis
    private const val KEY_LONGEST     = "longest_streak"

    // ── Calculate streak from completed tasks in DB ───────────────────────────
    suspend fun calculateStreak(context: Context): Int {
        val dao = TodoDatabase.getInstance(context).todoDao()
        val completed = dao.getAllCompletedTasks()

        if (completed.isEmpty()) return 0

        // Collect all unique days that had at least 1 completed task
        val completedDays = mutableSetOf<String>()
        val cal = Calendar.getInstance()

        for (task in completed) {
            val ts = task.completedAt ?: continue
            cal.timeInMillis = ts
            // Key = "YYYY-MM-DD"
            val key = "%04d-%02d-%02d".format(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
            completedDays.add(key)
        }

        if (completedDays.isEmpty()) return 0

        // Sort days ascending
        val sortedDays = completedDays.sorted()

        // Count consecutive days ending at today (or yesterday)
        val today     = dayKey(Calendar.getInstance())
        val yesterday = dayKey(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) })

        // Streak must include today or yesterday (otherwise it's broken)
        if (!completedDays.contains(today) && !completedDays.contains(yesterday)) {
            saveStreak(context, 0)
            return 0
        }

        // Walk backwards from today counting consecutive days
        var streak = 0
        val checkCal = Calendar.getInstance()

        // Start from today and go back
        while (true) {
            val key = dayKey(checkCal)
            if (completedDays.contains(key)) {
                streak++
                checkCal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }

        saveStreak(context, streak)
        return streak
    }

    // ── Check if user completed at least 1 task today ────────────────────────
    suspend fun hasCompletedTaskToday(context: Context): Boolean {
        val dao   = TodoDatabase.getInstance(context).todoDao()
        val cal   = Calendar.getInstance()
        val start = getStartOfDay(cal)
        val end   = getEndOfDay(cal)
        return dao.countCompletedTasksForDay(start, end) > 0
    }

    // ── Get next milestone ────────────────────────────────────────────────────
    fun getNextMilestone(streak: Int): Int {
        val milestones = listOf(3, 7, 14, 21, 30, 60, 90, 180, 365)
        return milestones.firstOrNull { it > streak } ?: (streak + 10)
    }

    // ── Save / load from SharedPreferences ───────────────────────────────────
    private fun saveStreak(context: Context, streak: Int) {
        val prefs = getPrefs(context)
        val longest = prefs.getInt(KEY_LONGEST, 0)
        prefs.edit()
            .putInt(KEY_STREAK, streak)
            .putInt(KEY_LONGEST, maxOf(longest, streak))
            .apply()
    }

    fun getSavedStreak(context: Context): Int =
        getPrefs(context).getInt(KEY_STREAK, 0)

    fun getLongestStreak(context: Context): Int =
        getPrefs(context).getInt(KEY_LONGEST, 0)

    // ── Helpers ───────────────────────────────────────────────────────────────
    private fun dayKey(cal: Calendar): String =
        "%04d-%02d-%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )

    private fun getStartOfDay(cal: Calendar): Long {
        val c = cal.clone() as Calendar
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    private fun getEndOfDay(cal: Calendar): Long {
        val c = cal.clone() as Calendar
        c.set(Calendar.HOUR_OF_DAY, 23)
        c.set(Calendar.MINUTE, 59)
        c.set(Calendar.SECOND, 59)
        c.set(Calendar.MILLISECOND, 999)
        return c.timeInMillis
    }

    private fun getPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}