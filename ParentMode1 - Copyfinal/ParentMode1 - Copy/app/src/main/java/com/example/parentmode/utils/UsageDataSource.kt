package com.example.parentmode.util

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import com.example.parentmode.helpers.DateTimeHelpers
import com.example.parentmode.utils.UsageUtil

/**
 * UsageDataSource — Single Source of Truth
 * ─────────────────────────────────────────
 * Delegates DIRECTLY to UsageUtil.Usage().loadGeneralAppEvents()
 * which is the EXACT same call UseActivity (the Usage page) makes.
 *
 * This guarantees:
 *   • StudentDashboardActivity  shows the same total as the Usage page
 *   • ParentDashboardActivity   shows the same total (via Firestore)
 *   • MetricsUploader           computes risk/focus from the same numbers
 *   • StudentUsageUploader      uploads the same app list the Usage page shows
 *
 * Never call UsageUtil or UsageStatsManager directly in any other file.
 */
@RequiresApi(Build.VERSION_CODES.LOLLIPOP)
object UsageDataSource {

    data class AppStat(
        val packageName: String,
        val totalMs:     Long
    )

    // ─────────────────────────────────────────────────────────────────
    //  Core: same query as UseActivity.loadScreenTime()
    //  Returns list sorted by usage descending, system/own-app excluded
    //  by UsageUtil itself.
    // ─────────────────────────────────────────────────────────────────
    fun getTodayStats(context: Context): List<AppStat> {
        return try {
            val minutesFromMidnight = DateTimeHelpers.getMinutesFromBeginningOfDay()
            val statsMap = UsageUtil(context)
                .Usage()
                .loadGeneralAppEvents(minutesFromMidnight)

            statsMap.entries
                .map { (pkg, usage) -> AppStat(pkg, usage.totalTimeSpent) }
                .filter { it.totalMs > 0L }
                .sortedByDescending { it.totalMs }
        } catch (e: Exception) {
            android.util.Log.e("UsageDataSource", "getTodayStats failed: ${e.message}", e)
            emptyList()
        }
    }

    // ─────────────────────────────────────────────────────────────────
    //  Total screen time — exactly what the Usage page header shows
    // ─────────────────────────────────────────────────────────────────
    fun getTodayTotalMs(context: Context): Long =
        getTodayStats(context).sumOf { it.totalMs }

    // ─────────────────────────────────────────────────────────────────
    //  Unlock count via UsageEvents (no equivalent in UsageUtil)
    // ─────────────────────────────────────────────────────────────────
    fun getTodayUnlockCount(context: Context): Int {
        return try {
            val usm   = context.getSystemService(Context.USAGE_STATS_SERVICE)
                    as android.app.usage.UsageStatsManager
            val start = todayStartMs()
            val end   = System.currentTimeMillis()
            val ev    = usm.queryEvents(start, end) ?: return 0
            val e     = android.app.usage.UsageEvents.Event()
            var n     = 0
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e)
                if (e.eventType == android.app.usage.UsageEvents.Event.SCREEN_INTERACTIVE) n++
            }
            n
        } catch (e: Exception) { 0 }
    }

    // ─────────────────────────────────────────────────────────────────
    //  App switch count via UsageEvents
    // ─────────────────────────────────────────────────────────────────
    fun getTodayAppSwitchCount(context: Context): Int {
        return try {
            val usm    = context.getSystemService(Context.USAGE_STATS_SERVICE)
                    as android.app.usage.UsageStatsManager
            val start  = todayStartMs()
            val end    = System.currentTimeMillis()
            val ev     = usm.queryEvents(start, end) ?: return 0
            val e      = android.app.usage.UsageEvents.Event()
            val ownPkg = context.packageName
            var n      = 0
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e)
                if (e.eventType == android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED
                    && e.packageName != ownPkg) n++
            }
            n
        } catch (e: Exception) { 0 }
    }

    // ─────────────────────────────────────────────────────────────────
    private fun todayStartMs(): Long =
        java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
}