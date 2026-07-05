package com.example.parentmode

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import java.text.SimpleDateFormat
import java.util.*

class AppDetailActivity : AppCompatActivity() {

    // ✅ FIX: Add constants here
    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_APP_NAME = "extra_app_name"
    }

    private lateinit var tvAppName: TextView
    private lateinit var tvTotalTime: TextView
    private lateinit var tvDateLabel: TextView
    private lateinit var chartWeekly: BarChart
    private lateinit var chartHourly: BarChart

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_app_details)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // ✅ FIX: use constants
        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: ""
        val appName = intent.getStringExtra(EXTRA_APP_NAME) ?: ""

        tvAppName = findViewById(R.id.tv_app_name)
        tvTotalTime = findViewById(R.id.tv_total_time)
        tvDateLabel = findViewById(R.id.tv_date_label)
        chartWeekly = findViewById(R.id.chart_weekly)
        chartHourly = findViewById(R.id.chart_hourly)

        tvAppName.text = appName.ifBlank { getAppLabel(packageName) ?: packageName }

        loadAppData(packageName)
    }

    // ================= LOAD DATA =================

    private fun loadAppData(packageName: String) {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()

        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val todayStart = todayCal.timeInMillis

        tvDateLabel.text = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
            .format(Date(todayStart))

        // ===== TODAY TOTAL =====
        val todayStats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY, todayStart, now
        ) ?: emptyList()

        val todayMs = todayStats
            .filter { it.packageName == packageName }
            .sumOf { it.totalTimeInForeground }

        tvTotalTime.text = formatDuration(todayMs)

        // ===== WEEKLY DATA =====
        val weekCal = todayCal.clone() as Calendar
        weekCal.add(Calendar.DAY_OF_YEAR, -6)
        val weekStart = weekCal.timeInMillis

        val weekStats = usm.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY, weekStart, now
        ) ?: emptyList()

        val dayMs = LongArray(7) { 0L }
        val slotMs = 24L * 60 * 60 * 1000

        for (stat in weekStats) {
            if (stat.packageName != packageName) continue
            val offset = ((stat.lastTimeUsed - todayStart + 6 * slotMs) / slotMs).toInt()
            if (offset in 0..6) dayMs[offset] += stat.totalTimeInForeground
        }

        setupWeeklyChart(dayMs)

        // ===== HOURLY DATA =====
        val hourMs = LongArray(24) { 0L }
        val hourSlot = 60L * 60 * 1000

        for (h in 0 until 24) {
            val hStart = todayStart + h * hourSlot
            val hEnd = hStart + hourSlot

            val hStats = usm.queryUsageStats(
                UsageStatsManager.INTERVAL_BEST, hStart, hEnd
            ) ?: emptyList()

            hourMs[h] = hStats
                .filter { it.packageName == packageName }
                .sumOf { it.totalTimeInForeground }
        }

        setupHourlyChart(hourMs)
    }

    // ================= WEEKLY CHART =================

    private fun setupWeeklyChart(dayMs: LongArray) {
        val labels = mutableListOf<String>()
        val cal = Calendar.getInstance()
        val days = arrayOf("Sun","Mon","Tue","Wed","Thu","Fri","Sat")

        val entries = dayMs.mapIndexed { i, ms ->
            val daysAgo = 6 - i
            cal.timeInMillis = System.currentTimeMillis()
            cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
            labels.add(days[cal.get(Calendar.DAY_OF_WEEK) - 1])
            BarEntry(i.toFloat(), ms / 60000f)
        }

        val dataSet = BarDataSet(entries, "").apply {
            colors = entries.indices.map { if (it == 6) 0xFF5C8FDB.toInt() else 0xFF3A5580.toInt() }
            setDrawValues(false)
        }

        chartWeekly.data = BarData(dataSet)
        chartWeekly.invalidate()

        chartWeekly.xAxis.apply {
            position = XAxis.XAxisPosition.BOTTOM
            valueFormatter = IndexAxisValueFormatter(labels)
            granularity = 1f
        }

        chartWeekly.axisRight.isEnabled = false
    }

    // ================= HOURLY CHART =================

    private fun setupHourlyChart(hourMs: LongArray) {
        val entries = hourMs.mapIndexed { i, ms ->
            BarEntry(i.toFloat(), ms / 60000f)
        }

        val dataSet = BarDataSet(entries, "").apply {
            setDrawValues(false)
        }

        chartHourly.data = BarData(dataSet)
        chartHourly.invalidate()

        chartHourly.xAxis.apply {
            position = XAxis.XAxisPosition.BOTTOM
            granularity = 1f
        }

        chartHourly.axisRight.isEnabled = false
    }

    // ================= HELPERS =================

    private fun getAppLabel(pkg: String): String? {
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }

    private fun formatDuration(ms: Long): String {
        val h = ms / 3600000
        val m = (ms % 3600000) / 60000
        return when {
            h > 0 && m > 0 -> "$h hr, $m min"
            h > 0 -> "$h hr"
            m > 0 -> "$m min"
            else -> "< 1 min"
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}