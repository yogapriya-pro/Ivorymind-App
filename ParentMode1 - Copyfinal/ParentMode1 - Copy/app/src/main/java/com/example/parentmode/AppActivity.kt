package com.example.parentmode

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.listener.OnChartValueSelectedListener
import java.util.Calendar

class AppActivity : AppCompatActivity() {

    private lateinit var chart: BarChart
    private lateinit var tvAppName: TextView
    private lateinit var tvTotalTime: TextView
    private lateinit var tvTodayLabel: TextView
    private lateinit var tvUnlockCount: TextView
    private lateinit var tvScreenTimeLabel: TextView
    private lateinit var ivAppIcon: ImageView
    private lateinit var btnScreenTime: CardView
    private lateinit var btnGranularity: CardView
    private lateinit var tvScreenTimeBtn: TextView
    private lateinit var tvGranularityBtn: TextView
    private lateinit var tvNavDate: TextView
    private lateinit var btnNavLeft: TextView
    private lateinit var btnNavRight: TextView
    private lateinit var tvBarTooltip: TextView

    private lateinit var pkgName: String

    // true = screen time, false = unlocks
    private var showingScreenTime = true
    // true = hourly, false = daily (weekly view)
    private var showingHourly = true

    // Day offset: 0 = today, 1 = yesterday, etc.
    private var dayOffset = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_app)

        pkgName = intent.getStringExtra("pkg") ?: ""

        tvAppName       = findViewById(R.id.tvAppName)
        tvTotalTime     = findViewById(R.id.tvTotalTime)
        tvTodayLabel    = findViewById(R.id.tvTodayLabel)
        tvUnlockCount   = findViewById(R.id.tvUnlockCount)
        tvScreenTimeLabel = findViewById(R.id.tvScreenTimeLabel)
        ivAppIcon       = findViewById(R.id.ivAppIcon)
        btnScreenTime   = findViewById(R.id.btnScreenTime)
        btnGranularity  = findViewById(R.id.btnGranularity)
        tvScreenTimeBtn = findViewById(R.id.tvScreenTimeBtn)
        tvGranularityBtn= findViewById(R.id.tvGranularityBtn)
        tvNavDate       = findViewById(R.id.tvNavDate)
        btnNavLeft      = findViewById(R.id.btnNavLeft)
        btnNavRight     = findViewById(R.id.btnNavRight)
        tvBarTooltip    = findViewById(R.id.tvBarTooltip)
        chart           = findViewById(R.id.barChart)

        // Load app icon & name
        tvAppName.text = getAppName(pkgName)
        try {
            ivAppIcon.setImageDrawable(packageManager.getApplicationIcon(pkgName))
        } catch (e: Exception) {
            ivAppIcon.setImageResource(android.R.drawable.sym_def_app_icon)
        }

        // Back button
        findViewById<ImageView>(R.id.ivBack).setOnClickListener { finish() }

        // Screen Time / Unlocks toggle
        btnScreenTime.setOnClickListener {
            showingScreenTime = !showingScreenTime
            tvScreenTimeBtn.text = if (showingScreenTime) "Screen time" else "Unlocks"
            loadData()
        }

        // Hourly / Daily toggle
        btnGranularity.setOnClickListener {
            showingHourly = !showingHourly
            tvGranularityBtn.text = if (showingHourly) "Hourly" else "Daily"
            loadData()
        }

        // Day navigation
        btnNavLeft.setOnClickListener {
            dayOffset++
            updateDateLabel()
            loadData()
        }
        btnNavRight.setOnClickListener {
            if (dayOffset > 0) {
                dayOffset--
                updateDateLabel()
                loadData()
            }
        }

        updateDateLabel()
        loadData()
    }

    // ─────────────────────────────────────────────
    // DATE LABEL
    // ─────────────────────────────────────────────
    private fun updateDateLabel() {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -dayOffset)

        tvNavDate.text = when (dayOffset) {
            0 -> "Today"
            1 -> "Yesterday"
            else -> {
                val sdf = java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.getDefault())
                sdf.format(cal.time)
            }
        }

        tvTodayLabel.text = when (dayOffset) {
            0 -> "Today"
            1 -> "Yesterday"
            else -> {
                val sdf = java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.getDefault())
                sdf.format(cal.time)
            }
        }

        // Hide right arrow when on today
        btnNavRight.alpha = if (dayOffset == 0) 0.3f else 1.0f
    }

    // ─────────────────────────────────────────────
    // MAIN DATA LOADER
    // ─────────────────────────────────────────────
    private fun loadData() {
        if (showingHourly) {
            loadHourlyUsage()
        } else {
            loadDailyUsage()
        }
    }

    // ─────────────────────────────────────────────
    // HOURLY USAGE (selected day, 0–23 HOURS)
    // ─────────────────────────────────────────────
    private fun loadHourlyUsage() {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.add(Calendar.DAY_OF_YEAR, -dayOffset)
        val endTime = cal.timeInMillis

        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        val startTime = cal.timeInMillis

        val events = usm.queryEvents(startTime, endTime)
        val hourlyUsage = LongArray(24)
        val hourlyUnlocks = IntArray(24)

        val event = UsageEvents.Event()
        var lastForegroundTime = 0L

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.packageName != pkgName) continue

            when (event.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    lastForegroundTime = event.timeStamp
                    val hour = Calendar.getInstance().apply {
                        timeInMillis = event.timeStamp
                    }.get(Calendar.HOUR_OF_DAY)
                    if (hour in 0..23) hourlyUnlocks[hour]++
                }
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    if (lastForegroundTime != 0L) {
                        val duration = event.timeStamp - lastForegroundTime
                        val hour = Calendar.getInstance().apply {
                            timeInMillis = event.timeStamp
                        }.get(Calendar.HOUR_OF_DAY)
                        if (hour in 0..23) hourlyUsage[hour] += duration
                        lastForegroundTime = 0L
                    }
                }
            }
        }

        val totalMs = hourlyUsage.sum()
        val totalMins = (totalMs / 60000).toInt()
        tvTotalTime.text = "${totalMins / 60}h ${totalMins % 60}m"

        val totalUnlocks = hourlyUnlocks.sum()
        tvUnlockCount.text = "$totalUnlocks"
        tvScreenTimeLabel.text = "Unlocks"

        val entries = ArrayList<BarEntry>()
        val values = if (showingScreenTime)
            hourlyUsage.map { it / 60000f }.toFloatArray()
        else
            hourlyUnlocks.map { it.toFloat() }.toFloatArray()

        for (i in 0..23) {
            entries.add(BarEntry(i.toFloat(), values[i]))
        }

        val labels = (0..23).map {
            when (it) {
                0 -> "12 AM"
                6 -> "6 AM"
                12 -> "12 PM"
                18 -> "6 PM"
                else -> ""
            }
        }

        renderChart(entries, labels, isHourly = true)
    }

    // ─────────────────────────────────────────────
    // DAILY USAGE (last 7 days)
    // ─────────────────────────────────────────────
    private fun loadDailyUsage() {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val dailyUsage = LongArray(7)
        val dailyUnlocks = IntArray(7)
        val labels = ArrayList<String>()
        val sdf = java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault())

        for (d in 6 downTo 0) {
            val dayCal = Calendar.getInstance()
            dayCal.add(Calendar.DAY_OF_YEAR, -d)

            val dayStart = dayCal.clone() as Calendar
            dayStart.set(Calendar.HOUR_OF_DAY, 0)
            dayStart.set(Calendar.MINUTE, 0)
            dayStart.set(Calendar.SECOND, 0)

            val dayEnd = dayCal.clone() as Calendar
            dayEnd.set(Calendar.HOUR_OF_DAY, 23)
            dayEnd.set(Calendar.MINUTE, 59)
            dayEnd.set(Calendar.SECOND, 59)

            labels.add(sdf.format(dayCal.time))

            val events = usm.queryEvents(dayStart.timeInMillis, dayEnd.timeInMillis)
            val event = UsageEvents.Event()
            var lastFg = 0L
            val idx = 6 - d

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.packageName != pkgName) continue
                when (event.eventType) {
                    UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                        lastFg = event.timeStamp
                        dailyUnlocks[idx]++
                    }
                    UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                        if (lastFg != 0L) {
                            dailyUsage[idx] += (event.timeStamp - lastFg)
                            lastFg = 0L
                        }
                    }
                }
            }
        }

        val totalMs = dailyUsage.sum()
        val totalMins = (totalMs / 60000).toInt()
        tvTotalTime.text = "${totalMins / 60}h ${totalMins % 60}m"
        tvUnlockCount.text = "${dailyUnlocks.sum()}"

        val entries = ArrayList<BarEntry>()
        val values = if (showingScreenTime)
            dailyUsage.map { it / 60000f }.toFloatArray()
        else
            dailyUnlocks.map { it.toFloat() }.toFloatArray()

        for (i in 0..6) {
            entries.add(BarEntry(i.toFloat(), values[i]))
        }

        renderChart(entries, labels, isHourly = false)
    }

    // ─────────────────────────────────────────────
    // RENDER CHART  (Digital Wellbeing style)
    // ─────────────────────────────────────────────
    private fun renderChart(
        entries: List<BarEntry>,
        labels: List<String>,
        isHourly: Boolean
    ) {
        val baseColor  = Color.parseColor("#BDC8FF")   // unselected bar colour
        val hiColor    = Color.parseColor("#4A6CF7")   // selected bar colour

        val colors = entries.map { baseColor }.toMutableList()

        val dataSet = BarDataSet(entries, "")
        dataSet.colors = colors
        dataSet.setDrawValues(false)
        dataSet.highLightColor = hiColor
        dataSet.highLightAlpha = 255

        val barData = BarData(dataSet)
        barData.barWidth = if (isHourly) 0.55f else 0.45f

        chart.data = barData

        chart.apply {
            description.isEnabled = false
            legend.isEnabled       = false
            setTouchEnabled(true)
            setScaleEnabled(false)

            axisRight.isEnabled = false

            axisLeft.apply {
                axisMinimum = 0f
                setDrawGridLines(false)
                setDrawAxisLine(false)
                textColor = Color.parseColor("#AAAAAA")
                textSize  = 10f
            }

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                granularity = 1f
                setDrawGridLines(false)
                setDrawAxisLine(false)
                textColor = Color.parseColor("#AAAAAA")
                textSize  = 10f
                valueFormatter = IndexAxisValueFormatter(labels)
            }

            setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                override fun onValueSelected(e: Entry?, h: Highlight?) {
                    if (e == null || h == null) return
                    val idx   = e.x.toInt()
                    val value = e.y

                    val label = if (isHourly) {
                        val hour = idx
                        val amPm = if (hour < 12) "AM" else "PM"
                        val h12  = if (hour % 12 == 0) 12 else hour % 12
                        if (showingScreenTime)
                            "${value.toInt()} min • $h12:00 $amPm"
                        else
                            "${value.toInt()} opens • $h12:00 $amPm"
                    } else {
                        val day = if (idx < labels.size) labels[idx] else ""
                        if (showingScreenTime)
                            "${value.toInt()} min • $day"
                        else
                            "${value.toInt()} opens • $day"
                    }
                    tvBarTooltip.text = label
                    tvBarTooltip.visibility = android.view.View.VISIBLE

                    // Highlight selected bar colour
                    val newColors = entries.mapIndexed { i, _ ->
                        if (i == idx) hiColor else baseColor
                    }
                    dataSet.colors = newColors
                    chart.data.notifyDataChanged()
                    chart.notifyDataSetChanged()
                    chart.invalidate()
                }

                override fun onNothingSelected() {
                    tvBarTooltip.visibility = android.view.View.GONE
                    dataSet.colors = entries.map { baseColor }.toMutableList()
                    chart.data.notifyDataChanged()
                    chart.notifyDataSetChanged()
                    chart.invalidate()
                }
            })

            animateY(700)
            invalidate()
        }
    }

    // ─────────────────────────────────────────────
    // APP NAME
    // ─────────────────────────────────────────────
    private fun getAppName(pkg: String): String {
        return try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (e: Exception) { pkg }
    }
}