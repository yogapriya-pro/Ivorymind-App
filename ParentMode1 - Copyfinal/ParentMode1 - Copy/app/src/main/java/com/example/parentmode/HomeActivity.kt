package com.example.parentmode

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import com.github.mikephil.charting.listener.OnChartValueSelectedListener
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.data.Entry
import com.example.parentmode.socialapp.adapter.SocialAppAdapter
import com.example.parentmode.socialapp.SocialAppScanner
import com.example.parentmode.helpers.DateTimeHelpers
import com.example.parentmode.utils.UsageUtil
import com.example.parentmode.socialapp.SocialUsageEngine
import com.example.parentmode.socialapp.SocialDashboardActivity
import androidx.appcompat.app.AlertDialog
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.access.HorizontalUsageView
import com.example.parentmode.access.UsageRange
import com.example.parentmode.adapters.TotalTimeUsedAdapter
import com.example.parentmode.models.AppCategory
import com.example.parentmode.models.AppDetails
import com.example.parentmode.todo.TodoActivity
import com.example.parentmode.utils.AutoClassifier
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import java.util.Calendar
import com.example.parentmode.models.AppTimeline
import com.example.parentmode.adapters.PerAppTimelineAdapter
import kotlin.math.abs

class HomeActivity : AppCompatActivity() {

    // ── Views ──────────────────────────────────────────────────────────────
    private lateinit var helloText: TextView
    private lateinit var screenTimeText: TextView
    private lateinit var scoreText: TextView
    private lateinit var compareText: TextView
    private lateinit var focusStreakText: TextView
    private lateinit var digitalWellbeingText: TextView
    private lateinit var pieChart: PieChart
    private lateinit var switchBlocker: Switch
    private lateinit var seekBarThreshold: SeekBar
    private lateinit var thresholdTime: TextView
    private lateinit var tvProductive: TextView
    private lateinit var tvNeutral: TextView
    private lateinit var tvUnproductive: TextView
    private lateinit var usageRecyclerView: RecyclerView
    private lateinit var usageTimeline: HorizontalUsageView
    private lateinit var perAppRecycler: RecyclerView
    private lateinit var tvManageAll: TextView
    private lateinit var socialRecycler: RecyclerView
    private lateinit var tvViewAllSocial: TextView

    // ── Data ───────────────────────────────────────────────────────────────
    private var compiledAppList: ArrayList<AppDetails> = ArrayList()
    private val handler = Handler(Looper.getMainLooper())
    private var lastKnownDay: Int = -1

    private val runnable = object : Runnable {
        override fun run() {
            checkAndResetForNewDay()
            loadUsageData()
            loadSocialAppsPreview()
            handler.postDelayed(this, 30000)
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  LIFECYCLE
    // ══════════════════════════════════════════════════════════════════════
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        val btnNotifications = findViewById<ImageView>(R.id.btnNotifications)
        btnNotifications.setOnClickListener {
            startActivity(Intent(this, NotificationActivity::class.java))
        }

        bindViews()
        setGreeting()
        setupPieChartStyle()
        setupAppBlockerToggle()
        setupThresholdSlider()
        setupShortcuts()
        setupManageAll()
        setupFooter()
    }

    override fun onResume() {
        super.onResume()
        handler.post(runnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(runnable)
    }

    // ══════════════════════════════════════════════════════════════════════
    //  BIND ALL VIEWS
    // ══════════════════════════════════════════════════════════════════════
    private fun bindViews() {
        helloText            = findViewById(R.id.helloText)
        screenTimeText       = findViewById(R.id.screen_time_text)
        scoreText            = findViewById(R.id.scoreText)
        compareText          = findViewById(R.id.compareText)
        focusStreakText       = findViewById(R.id.tv_focus_streak)
        digitalWellbeingText = findViewById(R.id.tv_digital_wellbeing)
        pieChart             = findViewById(R.id.pieChart)
        switchBlocker        = findViewById(R.id.switch_blocker)
        seekBarThreshold     = findViewById(R.id.seekBar_threshold)
        thresholdTime        = findViewById(R.id.tv_threshold_time)
        tvProductive         = findViewById(R.id.tv_productive)
        tvNeutral            = findViewById(R.id.tv_neutral)
        tvUnproductive       = findViewById(R.id.tv_unproductive)
        tvManageAll          = findViewById(R.id.tv_manage_all)
        usageTimeline        = findViewById(R.id.usageTimeline)

        usageRecyclerView = findViewById(R.id.usage_recycler_view)
        usageRecyclerView.layoutManager = LinearLayoutManager(this)
        usageRecyclerView.isNestedScrollingEnabled = false
        usageRecyclerView.visibility = View.GONE

        perAppRecycler = findViewById(R.id.per_app_timeline_recycler)
        perAppRecycler.layoutManager = LinearLayoutManager(this)

        socialRecycler  = findViewById(R.id.recycler_social_preview)
        tvViewAllSocial = findViewById(R.id.tv_view_all_social)
    }

    // ══════════════════════════════════════════════════════════════════════
    //  GREETING
    // ══════════════════════════════════════════════════════════════════════
    private fun setGreeting() {
        val prefs    = getSharedPreferences("UserData", MODE_PRIVATE)
        val username = prefs.getString("name", "User") ?: "User"
        helloText.text = "Hello, $username 👋"
    }

    // ══════════════════════════════════════════════════════════════════════
    //  MIDNIGHT RESET
    // ══════════════════════════════════════════════════════════════════════
    private fun checkAndResetForNewDay() {
        val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)

        if (lastKnownDay == -1) {
            lastKnownDay = today
            return
        }

        if (lastKnownDay != today) {
            lastKnownDay = today

            val prefs = getSharedPreferences("UserData", MODE_PRIVATE)
            prefs.edit()
                .putBoolean("limit_warned", false)
                .putInt("yesterday_screen_time", prefs.getInt("today_screen_time", 0))
                .putInt("today_screen_time", 0)
                .putInt("saved_day", today)
                .apply()

            setupPieChart(emptyMap())
            tvProductive.text    = "0h 0m"
            tvNeutral.text       = "0h 0m"
            tvUnproductive.text  = "0h 0m"
            screenTimeText.text  = "0h 0m"
            scoreText.text       = "100%"
            compareText.text     = "New day — start fresh! 🌅"
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  SINGLE SOURCE OF TRUTH — queryEvents from exact midnight
    //  This is the SAME logic as UseActivity.loadScreenTime()
    //  Both HomeActivity and UseActivity now read identical data.
    //  Returns: pkg → total milliseconds used today
    // ══════════════════════════════════════════════════════════════════════
    private fun getTodayUsageMs(): Map<String, Long> {

        val usm = getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startTime = calendar.timeInMillis
        val endTime   = System.currentTimeMillis()

        val events   = usm.queryEvents(startTime, endTime)
        val event    = UsageEvents.Event()
        val startMap = mutableMapOf<String, Long>()
        val usageMap = mutableMapOf<String, Long>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue

            // Same system-app filter as UseActivity
            if (pkg.contains("system", true)               ||
                pkg.contains("launcher", true)             ||
                pkg.contains("inputmethod", true)          ||
                pkg.contains("permissioncontroller", true) ||
                pkg.contains("googlequicksearchbox", true)) continue

            when (event.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    startMap[pkg] = event.timeStamp
                }
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    val start    = startMap[pkg] ?: continue
                    val duration = event.timeStamp - start
                    if (duration > 5000) {
                        usageMap[pkg] = usageMap.getOrDefault(pkg, 0L) + duration
                    }
                    startMap.remove(pkg)
                }
            }
        }

        // Handle currently open app
        // Handle currently open app
        val now = System.currentTimeMillis()
        for ((pkg, start) in startMap) {
            val effectiveStart = maxOf(start, startTime) // ✅ clamp to midnight
            val duration = now - effectiveStart
            if (duration > 5000) {
                usageMap[pkg] = usageMap.getOrDefault(pkg, 0L) + duration
            }
        }

        return usageMap.filterValues { it > 0 }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  LOAD ALL USAGE DATA
    // ══════════════════════════════════════════════════════════════════════
    private fun loadUsageData() {

        // ✅ ONE source — same as UseActivity — feeds everything
        val statsMap = UsageUtil(this)
            .Usage()
            .loadGeneralAppEvents(DateTimeHelpers.getMinutesFromBeginningOfDay())

        val appUsageMap  = statsMap.mapValues { (_, usage) -> (usage.totalTimeSpent / 60000).toInt() }
        val todayUsageMs = statsMap.mapValues { it.value.totalTimeSpent }
        val totalMinutes = appUsageMap.values.sum()

        val prefs     = getSharedPreferences("UserData", MODE_PRIVATE)
        val threshold = prefs.getInt("threshold_progress", 120)

        // ── Score ─────────────────────────────────────────────────────────
        val score = calculateScore(totalMinutes)
        scoreText.text = "$score%"
        scoreText.setTextColor(
            when {
                score >= 80 -> Color.GREEN
                score >= 50 -> Color.YELLOW
                else        -> Color.RED
            }
        )

        // ── Threshold / limit warning ─────────────────────────────────────
        if (totalMinutes >= threshold) {
            thresholdTime.text = "Limit Exceeded ⚠️"
            thresholdTime.setTextColor(Color.RED)
            scoreText.setTextColor(Color.RED)
            digitalWellbeingText.text = "Over Limit 🔴"

            val alreadyWarned = prefs.getBoolean("limit_warned", false)
            if (!alreadyWarned) {
                Toast.makeText(this, "⚠️ Daily limit exceeded!", Toast.LENGTH_SHORT).show()
                prefs.edit().putBoolean("limit_warned", true).apply()
            }
        } else {
            thresholdTime.text = formatTime(threshold)
            thresholdTime.setTextColor(Color.GREEN)
            digitalWellbeingText.text = getWellbeingLabel(totalMinutes)
            prefs.edit().putBoolean("limit_warned", false).apply()
        }

        // ── Screen time header ────────────────────────────────────────────
        val totalScreenTime = statsMap.values.sumOf { it.totalTimeSpent }
        screenTimeText.text =
            DateTimeHelpers.getTimeInHoursAndMinuteBreakdown(totalScreenTime, false)

        // ── Yesterday comparison ──────────────────────────────────────────
        val yesterday = handleDailyStorage(totalMinutes)
        compareText.text = calculateComparison(totalMinutes, yesterday)

        // ── Focus streak & wellbeing ──────────────────────────────────────
        focusStreakText.text      = "⚡ ${getFocusStreak()} Days"
        digitalWellbeingText.text = getWellbeingLabel(totalMinutes)

        // ── Pie chart ─────────────────────────────────────────────────────
        setupPieChart(appUsageMap)

        // ── Per-app timeline ──────────────────────────────────────────────
        val perAppTimelines = getPerAppUsageTimelines()
        perAppRecycler.adapter = PerAppTimelineAdapter(perAppTimelines) { app ->
            showAppSessions(app)
        }

        // ── Overall horizontal timeline bar ───────────────────────────────
        val overallTimeline = buildOverallTimeline(perAppTimelines)
        val safeTimeline = overallTimeline.ifEmpty {
            listOf(UsageRange(startMin = 0, endMin = totalMinutes.coerceAtLeast(1), type = "APP"))
        }
        usageTimeline.setRanges(safeTimeline)

        // ── Manage Apps top 5 ─────────────────────────────────────────────
        loadManageApps(todayUsageMs)
    }
    // ══════════════════════════════════════════════════════════════════════
    //  PIE CHART STYLE
    // ══════════════════════════════════════════════════════════════════════
    private fun setupPieChartStyle() {
        pieChart.apply {
            description.isEnabled   = false
            setUsePercentValues(false)
            setDrawEntryLabels(false)
            isDrawHoleEnabled       = true
            holeRadius              = 62f
            transparentCircleRadius = 66f
            setHoleColor(Color.TRANSPARENT)
            setCenterTextSize(14f)
            setCenterTextColor(Color.WHITE)
            legend.isEnabled        = false
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  PIE CHART DATA
    // ══════════════════════════════════════════════════════════════════════
    private fun setupPieChart(appUsageMap: Map<String, Int>) {

        var productive   = 0
        var neutral      = 0
        var unproductive = 0

        for ((pkg, mins) in appUsageMap) {
            when (AutoClassifier.classifyApp(pkg, mins)) {
                AppCategory.PRODUCTIVE   -> productive   += mins
                AppCategory.NEUTRAL      -> neutral      += mins
                AppCategory.UNPRODUCTIVE -> unproductive += mins
            }
        }

        val entries = ArrayList<PieEntry>().apply {
            add(PieEntry(productive.toFloat(),   "Productive"))
            add(PieEntry(neutral.toFloat(),      "Neutral"))
            add(PieEntry(unproductive.toFloat(), "Unproductive"))
        }

        val dataSet = PieDataSet(entries, "").apply {
            colors = listOf(
                Color.parseColor("#4CAF50"),
                Color.parseColor("#FFC107"),
                Color.parseColor("#F44336")
            )
            sliceSpace     = 2f
            valueTextSize  = 12f
            valueTextColor = Color.WHITE
        }

        pieChart.apply {
            data                    = PieData(dataSet)
            setUsePercentValues(false)
            description.isEnabled   = false
            isDrawHoleEnabled       = true
            holeRadius              = 65f
            transparentCircleRadius = 70f
            setHoleColor(Color.TRANSPARENT)
            setEntryLabelColor(Color.WHITE)
            setEntryLabelTextSize(10f)
            legend.isEnabled        = false
            centerText              = "Usage\nSplit"
            setCenterTextSize(14f)
            setCenterTextColor(Color.WHITE)
            animateY(1000)
            invalidate()

            setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                override fun onValueSelected(e: Entry?, h: Highlight?) {
                    val label = (e as? PieEntry)?.label ?: return
                    val filteredApps = mutableListOf<String>()

                    for ((pkg, mins) in appUsageMap) {
                        val category = AutoClassifier.classifyApp(pkg, mins)
                        val match = when (label) {
                            "Productive"   -> category == AppCategory.PRODUCTIVE
                            "Neutral"      -> category == AppCategory.NEUTRAL
                            "Unproductive" -> category == AppCategory.UNPRODUCTIVE
                            else           -> false
                        }
                        if (match) {
                            try {
                                val ai      = packageManager.getApplicationInfo(pkg, 0)
                                val appName = packageManager.getApplicationLabel(ai).toString()
                                filteredApps.add("$appName  -  ${formatTime(mins)}")
                            } catch (ex: Exception) { }
                        }
                    }

                    if (filteredApps.isEmpty()) filteredApps.add("No Apps")

                    AlertDialog.Builder(this@HomeActivity)
                        .setTitle("$label Apps")
                        .setMessage(filteredApps.joinToString("\n\n"))
                        .setPositiveButton("OK", null)
                        .show()
                }
                override fun onNothingSelected() {}
            })
        }

        tvProductive.text   = formatTime(productive)
        tvNeutral.text      = formatTime(neutral)
        tvUnproductive.text = formatTime(unproductive)
    }

    // ══════════════════════════════════════════════════════════════════════
    //  MANAGE APPS — top 5
    //  ✅ Receives raw ms from getTodayUsageMs() — same data UseActivity uses
    //  So Home top-5 will ALWAYS match UseActivity list exactly
    // ══════════════════════════════════════════════════════════════════════
    private fun loadManageApps(usageMs: Map<String, Long>) {
        compiledAppList.clear()

        // ✅ Use SAME source as UseActivity
        val statsMap = UsageUtil(this)
            .Usage()
            .loadGeneralAppEvents(DateTimeHelpers.getMinutesFromBeginningOfDay())

        val sorted = statsMap.entries
            .filter { it.value.totalTimeSpent > 0 }
            .sortedByDescending { it.value.totalTimeSpent }
            .take(5)

        val totalMs = sorted.sumOf { it.value.totalTimeSpent }.coerceAtLeast(1L)

        for ((pkg, usage) in sorted) {
            try {
                val ai      = packageManager.getApplicationInfo(pkg, 0)
                val appName = packageManager.getApplicationLabel(ai).toString()
                val icon    = packageManager.getApplicationIcon(ai)
                val ms      = usage.totalTimeSpent
                val mins    = (ms / 60000).toInt()
                val percent = ((ms.toFloat() / totalMs) * 100).toInt()

                compiledAppList.add(
                    AppDetails(
                        id                    = pkg.hashCode().toLong(),
                        appIcon               = icon,
                        appName               = appName,
                        packageName           = pkg,
                        usagePercentage       = percent,
                        category              = AutoClassifier.classifyApp(pkg, mins).name,
                        totalTimeInForeground = ms,
                        statType              = "TOTAL_TIME_USED",
                        usageCount            = 0
                    )
                )
            } catch (e: Exception) { }
        }

        if (compiledAppList.isNotEmpty()) {
            usageRecyclerView.visibility = View.VISIBLE
            usageRecyclerView.adapter    = TotalTimeUsedAdapter(compiledAppList)
        } else {
            usageRecyclerView.visibility = View.GONE
        }
    }
    // ══════════════════════════════════════════════════════════════════════
    //  PER-APP TIMELINE
    // ══════════════════════════════════════════════════════════════════════
    private fun getPerAppUsageTimelines(): List<AppTimeline> {

        val usm = getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startTime = calendar.timeInMillis
        val endTime   = System.currentTimeMillis()

        val events       = usm.queryEvents(startTime, endTime)
        val event        = UsageEvents.Event()
        val lastStartMap = mutableMapOf<String, Long>()
        val sessionMap   = mutableMapOf<String, MutableList<UsageRange>>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue

            when (event.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    lastStartMap[pkg] = event.timeStamp
                }
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    val start    = lastStartMap[pkg] ?: continue
                    val startMin = ((start - startTime) / 60000).toInt()
                    val endMin   = ((event.timeStamp - startTime) / 60000).toInt()
                    if (endMin > startMin) {
                        sessionMap.getOrPut(pkg) { mutableListOf() }
                            .add(UsageRange(startMin, endMin))
                    }
                    lastStartMap.remove(pkg)
                }
            }
        }

        // Handle currently open app
        val currentTime = System.currentTimeMillis()
        for ((pkg, start) in lastStartMap) {
            val startMin = ((start - startTime) / 60000).toInt()
            val endMin   = ((currentTime - startTime) / 60000).toInt()
            if (endMin > startMin) {
                sessionMap.getOrPut(pkg) { mutableListOf() }
                    .add(UsageRange(startMin, endMin))
            }
        }

        return sessionMap.map { (pkg, ranges) ->
            val appName = try {
                val ai = packageManager.getApplicationInfo(pkg, 0)
                packageManager.getApplicationLabel(ai).toString()
            } catch (e: Exception) { pkg }

            AppTimeline(
                packageName = pkg,
                appName     = appName,
                sessions    = mergeRanges(ranges)
            )
        }
    }

    private fun mergeRanges(ranges: List<UsageRange>): List<UsageRange> {
        if (ranges.isEmpty()) return ranges
        val sorted  = ranges.sortedBy { it.startMin }
        val merged  = mutableListOf<UsageRange>()
        var current = sorted[0]
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            current = if (next.startMin <= current.endMin)
                UsageRange(current.startMin, maxOf(current.endMin, next.endMin))
            else { merged.add(current); next }
        }
        merged.add(current)
        return merged
    }

    private fun buildOverallTimeline(appTimelines: List<AppTimeline>): List<UsageRange> {
        val allRanges = appTimelines.flatMap { it.sessions }.toMutableList()
        if (allRanges.isEmpty()) return emptyList()

        val sorted  = allRanges.sortedBy { it.startMin }
        val merged  = mutableListOf<UsageRange>()
        var current = sorted[0]

        for (i in 1 until sorted.size) {
            val next = sorted[i]
            current = if (next.startMin <= current.endMin)
                UsageRange(current.startMin, maxOf(current.endMin, next.endMin), "APP")
            else { merged.add(current); next }
        }
        merged.add(current)
        return merged
    }

    // ══════════════════════════════════════════════════════════════════════
    //  APP BLOCKER TOGGLE
    // ══════════════════════════════════════════════════════════════════════
    private fun setupAppBlockerToggle() {
        val prefs = getSharedPreferences("UserData", MODE_PRIVATE)
        switchBlocker.isChecked = prefs.getBoolean("app_blocker_enabled", true)

        switchBlocker.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("app_blocker_enabled", isChecked).apply()
            Toast.makeText(
                this,
                if (isChecked) "App Blocker ON ✅" else "App Blocker OFF ❌",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  THRESHOLD SEEKBAR
    // ══════════════════════════════════════════════════════════════════════
    private fun setupThresholdSlider() {
        val prefs         = getSharedPreferences("UserData", MODE_PRIVATE)
        val savedProgress = prefs.getInt("threshold_progress", 120)
        seekBarThreshold.progress = savedProgress
        updateThresholdDisplay(savedProgress)

        seekBarThreshold.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                updateThresholdDisplay(progress)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {
                prefs.edit().putInt("threshold_progress", sb?.progress ?: 120).apply()
            }
        })
    }

    private fun updateThresholdDisplay(progress: Int) {
        val h = progress / 60
        val m = progress % 60
        thresholdTime.text = "${h}h ${String.format("%02d", m)}m"
        thresholdTime.setTextColor(
            when {
                progress >= 360 -> Color.parseColor("#F44336")
                progress >= 180 -> Color.parseColor("#FFC107")
                else            -> Color.parseColor("#4CAF50")
            }
        )
    }

    // ══════════════════════════════════════════════════════════════════════
    //  SHORTCUTS
    // ══════════════════════════════════════════════════════════════════════
    private fun setupShortcuts() {
        findViewById<LinearLayout>(R.id.btn_detailed_report).setOnClickListener {
            startActivity(Intent(this, DetailedReportActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.btn_add_task).setOnClickListener {
            startActivity(Intent(this, TodoActivity::class.java))
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  MANAGE ALL
    // ══════════════════════════════════════════════════════════════════════
    private fun setupManageAll() {
        tvManageAll.setOnClickListener {
            startActivity(Intent(this, UseActivity::class.java))
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  FOOTER NAVIGATION
    // ══════════════════════════════════════════════════════════════════════
    private fun setupFooter() {
        findViewById<LinearLayout>(R.id.nav_home).setOnClickListener {}
        findViewById<LinearLayout>(R.id.nav_todo).setOnClickListener {
            startActivity(Intent(this, TodoActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_usage).setOnClickListener {
            startActivity(Intent(this, UseActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_productive).setOnClickListener {
            startActivity(Intent(this, ProductiveActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_insights).setOnClickListener {
            startActivity(Intent(this, InsightsActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_rewards).setOnClickListener {
            startActivity(Intent(this, RewardsActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.nav_profile).setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  SOCIAL APPS PREVIEW
    // ══════════════════════════════════════════════════════════════════════
    private fun loadSocialAppsPreview() {
        val scanner      = SocialAppScanner(this)
        val socialEngine = SocialUsageEngine(this)
        val socialApps   = scanner.getSocialApps()

        // ✅ Same source — convert ms → minutes for social engine
        val usageMap = getTodayUsageMs().mapValues { (it.value / 60000).toInt() }
        val list     = socialEngine.buildSocialUsageList(socialApps, usageMap)

        socialRecycler.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        socialRecycler.adapter = SocialAppAdapter(list)

        tvViewAllSocial.setOnClickListener {
            startActivity(Intent(this, SocialDashboardActivity::class.java))
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  SESSION DIALOG
    // ══════════════════════════════════════════════════════════════════════
    private fun showAppSessions(app: AppTimeline) {
        val builder = StringBuilder().append("${app.appName}\n\n")
        app.sessions.forEach { session ->
            builder.append(
                "${formatMinutes(session.startMin)} - ${formatMinutes(session.endMin)}\n"
            )
        }
        AlertDialog.Builder(this)
            .setTitle("Usage Sessions")
            .setMessage(builder.toString())
            .setPositiveButton("OK", null)
            .show()
    }

    // ══════════════════════════════════════════════════════════════════════
    //  DAILY STORAGE
    // ══════════════════════════════════════════════════════════════════════
    private fun handleDailyStorage(todayMinutes: Int): Int {
        val prefs     = getSharedPreferences("UserData", MODE_PRIVATE)
        val todayDate = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val savedDate = prefs.getInt("saved_day", -1)
        var yesterday = prefs.getInt("yesterday_screen_time", -1)

        if (savedDate != todayDate) {
            yesterday = prefs.getInt("today_screen_time", 0)
            prefs.edit()
                .putBoolean("limit_warned", false)
                .putInt("yesterday_screen_time", yesterday)
                .putInt("today_screen_time", todayMinutes)
                .putInt("saved_day", todayDate)
                .apply()
        } else {
            prefs.edit().putInt("today_screen_time", todayMinutes).apply()
        }
        return yesterday
    }

    // ══════════════════════════════════════════════════════════════════════
    //  HELPERS
    // ══════════════════════════════════════════════════════════════════════
    private fun formatTime(mins: Int)    = "${mins / 60}h ${mins % 60}m"
    private fun formatMinutes(min: Int)  = String.format("%02d:%02d", min / 60, min % 60)

    private fun calculateScore(totalMinutes: Int): Int {
        return when {
            totalMinutes <= 120 -> 100 - (totalMinutes / 12)
            totalMinutes <= 240 -> 90 - ((totalMinutes - 120) / 6)
            totalMinutes <= 360 -> 70 - ((totalMinutes - 240) / 4)
            else                -> (40 - ((totalMinutes - 360) / 3)).coerceAtLeast(0)
        }
    }

    private fun calculateComparison(today: Int, yesterday: Int): String {
        if (yesterday <= 0) return "👋 Welcome! Start tracking your screen time today"
        val diff = today - yesterday
        val pct  = (abs(diff) * 100 / yesterday)
        return when {
            diff > 0 -> "⚠️ You used $pct% more screen time than yesterday — worse 📉"
            diff < 0 -> "✅ You used $pct% less screen time than yesterday — better 📈"
            else     -> "😐 Same usage as yesterday"
        }
    }

    private fun getWellbeingLabel(totalMins: Int) = when {
        totalMins <= 120 -> "Excellent 🌟"
        totalMins <= 240 -> "Good 👍"
        totalMins <= 360 -> "Fair ⚠️"
        else             -> "Poor 🔴"
    }

    private fun getFocusStreak(): Int {
        val prefs   = getSharedPreferences("TodoData", MODE_PRIVATE)
        val lastDay = prefs.getInt("lastCompletedDay", -1)
        val streak  = prefs.getInt("streakCount", 0)
        val today   = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        return if (lastDay == today || lastDay == today - 1) streak else 0
    }
}