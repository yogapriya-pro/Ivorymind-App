package com.example.parentmode

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import java.util.Calendar

class DetailedReportActivity : AppCompatActivity() {

    private lateinit var barChart: BarChart
    private lateinit var recyclerApps: RecyclerView

    private val appList = ArrayList<AppItem>()

    // 0 = Mon … 6 = Sun  (mapped to actual offset below)
    private var selectedDayIndex = 0

    // true = screen time, false = unlocks
    private var showingScreenTime = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detailed_report)

        barChart     = findViewById(R.id.barChart)
        recyclerApps = findViewById(R.id.recyclerApps)
        recyclerApps.layoutManager = LinearLayoutManager(this)

        // Screen time / Unlocks toggle
        findViewById<View>(R.id.layoutFilter).setOnClickListener {
            showingScreenTime = !showingScreenTime
            val filterTv = findViewById<TextView>(R.id.txtFilter)
            filterTv.text = if (showingScreenTime) "Screen Time" else "Unlocks"
            loadRealUsageData()
        }

        // Figure out which day-of-week index is "today"
        val todayDow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) // Sun=1..Sat=7
        // Map to Mon=0..Sun=6
        selectedDayIndex = (todayDow + 5) % 7

        setupDayClicks()
        highlightSelectedDay(selectedDayIndex)
        loadRealUsageData()
    }

    // ─────────────────────────────
    // DAY CLICK HANDLING
    // ─────────────────────────────
    private fun setupDayClicks() {
        val dayIds = listOf(
            R.id.dayMon, R.id.dayTue, R.id.dayWed,
            R.id.dayThu, R.id.dayFri, R.id.daySat, R.id.daySun
        )
        dayIds.forEachIndexed { index, id ->
            findViewById<TextView>(id).setOnClickListener {
                selectedDayIndex = index
                highlightSelectedDay(selectedDayIndex)
                loadRealUsageData()
            }
        }
    }

    private fun highlightSelectedDay(selected: Int) {
        val dayIds = listOf(
            R.id.dayMon, R.id.dayTue, R.id.dayWed,
            R.id.dayThu, R.id.dayFri, R.id.daySat, R.id.daySun
        )
        dayIds.forEachIndexed { index, id ->
            val tv = findViewById<TextView>(id)
            if (index == selected) {
                tv.setBackgroundResource(R.drawable.bg_day_selected)
                tv.setTextColor(Color.WHITE)
            } else {
                tv.setBackgroundColor(Color.TRANSPARENT)
                tv.setTextColor(Color.parseColor("#777777"))
            }
        }
    }

    // ─────────────────────────────
    // DAY OFFSET  (0 = today, 1 = yesterday …)
    // ─────────────────────────────
    private fun getDayOffset(): Int {
        val todayDow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        val todayIdx = (todayDow + 5) % 7       // Mon=0..Sun=6
        var offset   = todayIdx - selectedDayIndex
        if (offset < 0) offset += 7
        return offset
    }

    // ─────────────────────────────
    // MAIN DATA LOADER
    // ─────────────────────────────
    private fun loadRealUsageData() {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val dayOffset = getDayOffset()
        val cal       = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -dayOffset)

        val endCal = cal.clone() as Calendar
        endCal.set(Calendar.HOUR_OF_DAY, 23)
        endCal.set(Calendar.MINUTE, 59)
        endCal.set(Calendar.SECOND, 59)

        val startCal = cal.clone() as Calendar
        startCal.set(Calendar.HOUR_OF_DAY, 0)
        startCal.set(Calendar.MINUTE, 0)
        startCal.set(Calendar.SECOND, 0)

        val endTime   = endCal.timeInMillis
        val startTime = startCal.timeInMillis

        // ── screen time per app ──
        val usageMap  = HashMap<String, Long>()
        val unlockMap = HashMap<String, Int>()

        val events    = usm.queryEvents(startTime, endTime)
        val event     = UsageEvents.Event()
        val lastFgMap = HashMap<String, Long>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName

            when (event.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    lastFgMap[pkg] = event.timeStamp
                    unlockMap[pkg] = (unlockMap[pkg] ?: 0) + 1
                }
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    val fg = lastFgMap[pkg] ?: continue
                    usageMap[pkg] = (usageMap[pkg] ?: 0L) + (event.timeStamp - fg)
                    lastFgMap.remove(pkg)
                }
            }
        }

        // Sort by screen time descending
        val sorted = usageMap.entries.sortedByDescending { it.value }
        val maxMs  = sorted.firstOrNull()?.value ?: 1L

        appList.clear()
        val chartEntries = ArrayList<BarEntry>()
        var totalMs = 0L
        var chartIdx = 0

        for ((pkg, ms) in sorted) {
            val mins    = (ms / 60000).toInt()
            val unlocks = unlockMap[pkg] ?: 0
            totalMs += ms

            appList.add(
                AppItem(
                    packageName = pkg,
                    timeMinutes = mins,
                    progress    = ((ms.toFloat() / maxMs) * 100).toInt(),
                    unlockCount = unlocks
                )
            )

            if (chartIdx < 7) {
                val value = if (showingScreenTime) mins.toFloat() else unlocks.toFloat()
                chartEntries.add(BarEntry(chartIdx.toFloat(), value))
                chartIdx++
            }
        }

        val totalMins = (totalMs / 60000).toInt()
        findViewById<TextView>(R.id.txtTotalTime).text =
            "${totalMins / 60}h ${totalMins % 60}m"

        setupChart(chartEntries)
        recyclerApps.adapter = AppAdapter(appList)
    }

    // ─────────────────────────────
    // BAR CHART
    // ─────────────────────────────
    private fun setupChart(entries: List<BarEntry>) {
        val label = if (showingScreenTime) "Screen Time (min)" else "Unlocks"

        val dataSet = BarDataSet(entries, label)
        dataSet.color = Color.parseColor("#4A6CF7")
        dataSet.setDrawValues(false)

        val data = BarData(dataSet)
        data.barWidth = 0.55f
        barChart.data = data

        barChart.apply {
            description.isEnabled = false
            legend.isEnabled      = false
            setFitBars(true)
            animateY(700)

            axisRight.isEnabled = false
            axisLeft.apply {
                setDrawGridLines(false)
                axisMinimum = 0f
                setDrawAxisLine(false)
                textColor = Color.parseColor("#AAAAAA")
            }
            xAxis.apply {
                setDrawGridLines(false)
                setDrawLabels(false)
                setDrawAxisLine(false)
                position = XAxis.XAxisPosition.BOTTOM
            }
        }
        barChart.invalidate()
    }

    // ─────────────────────────────
    // DATA MODEL
    // ─────────────────────────────
    data class AppItem(
        val packageName: String,
        val timeMinutes: Int,
        val progress: Int,
        val unlockCount: Int
    )

    // ─────────────────────────────
    // ADAPTER
    // ─────────────────────────────
    inner class AppAdapter(private val items: List<AppItem>) :
        RecyclerView.Adapter<AppAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val icon     = view.findViewById<android.widget.ImageView>(R.id.ivAppIcon)
            val name     = view.findViewById<TextView>(R.id.tvAppName)
            val time     = view.findViewById<TextView>(R.id.tvAppTime)
            val unlocks  = view.findViewById<TextView>(R.id.tvAppLaunches)
            val bar      = view.findViewById<android.widget.ProgressBar>(R.id.progressBar)
        }

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): VH {
            val view = layoutInflater.inflate(R.layout.item_app_usage, parent, false)
            return VH(view)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]

            holder.name.text    = getAppName(item.packageName)
            holder.time.text    = "${item.timeMinutes / 60}h ${item.timeMinutes % 60}m"
            holder.unlocks.text = "${item.unlockCount} opens"

            try {
                holder.icon.setImageDrawable(
                    packageManager.getApplicationIcon(item.packageName)
                )
            } catch (e: Exception) {
                holder.icon.setImageResource(android.R.drawable.sym_def_app_icon)
            }

            holder.bar?.progress = item.progress

            // Tap → AppActivity (the new Digital Wellbeing detail screen)
            holder.itemView.setOnClickListener {
                val intent = Intent(
                    this@DetailedReportActivity,
                    AppActivity::class.java
                )
                intent.putExtra("pkg", item.packageName)
                startActivity(intent)
            }
        }

        override fun getItemCount() = items.size
    }

    // ─────────────────────────────
    // APP NAME
    // ─────────────────────────────
    private fun getAppName(pkg: String): String {
        return try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (e: Exception) { pkg }
    }
}