package com.example.parentmode.report

import android.content.Context
import java.util.Calendar

object UsageReportStore {

    private const val PREF = "usage_reports"

    // ---------------- DAILY ----------------
    fun saveDaily(context: Context, pkg: String, minutes: Int) {

        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

        val dayKey = System.currentTimeMillis() / 86400000

        prefs.edit()
            .putInt("daily_${pkg}_$dayKey", minutes)
            .apply()
    }

    fun getDaily(context: Context, pkg: String): Int {

        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

        val dayKey = System.currentTimeMillis() / 86400000

        return prefs.getInt("daily_${pkg}_$dayKey", 0)
    }

    // ---------------- WEEKLY ----------------
    fun saveWeekly(context: Context, pkg: String, minutes: Int) {

        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

        val weekKey = getWeekKey()

        prefs.edit()
            .putInt("weekly_${pkg}_$weekKey", minutes)
            .apply()
    }

    fun getWeekly(context: Context, pkg: String): Int {

        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

        val weekKey = getWeekKey()

        return prefs.getInt("weekly_${pkg}_$weekKey", 0)
    }

    fun getDailyByDay(context: Context, pkg: String, dayOffset: Int): Int {

        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -dayOffset)
        }

        val dayKey = cal.timeInMillis / 86400000

        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

        return prefs.getInt("daily_${pkg}_$dayKey", 0)
    }

    private fun getWeekKey(): String {
        val cal = Calendar.getInstance()
        return "${cal.get(Calendar.YEAR)}_${cal.get(Calendar.WEEK_OF_YEAR)}"
    }
}