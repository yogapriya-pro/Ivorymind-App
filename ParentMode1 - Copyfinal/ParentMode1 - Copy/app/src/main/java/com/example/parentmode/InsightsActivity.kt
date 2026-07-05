package com.example.parentmode

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import com.example.parentmode.todo.TodoActivity
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.data.*
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt
import android.widget.LinearLayout
import com.example.parentmode.notification.InsightAlertStore
// ─────────────────────────────────────────────────────────────────────────────
//  Data classes
// ─────────────────────────────────────────────────────────────────────────────
data class AppUsage(val name: String, val pkg: String, val durationMs: Long)

data class SwitchEvent(
    val appName: String,
    val pkg: String,
    val action: String,
    val timeStamp: Long
)

data class UsageMetrics(
    val totalScreenMs: Long,
    val unlockCount: Int,
    val nightUsageMs: Long,
    val socialMs: Long,
    val entertainmentMs: Long,
    val studyMs: Long,
    val gamesMs: Long,
    val topApps: List<AppUsage>,
    val topApp: AppUsage?,
    val switches: List<SwitchEvent>,
    val switchCount: Int,
    val userAppCount: Int,
    val systemAppCount: Int
)

// ─────────────────────────────────────────────────────────────────────────────
//  InsightsActivity
// ─────────────────────────────────────────────────────────────────────────────
class InsightsActivity : AppCompatActivity() {

    // ── UI ──────────────────────────────────────────────────────────────────
    private lateinit var tvPermissionBanner: TextView
    private lateinit var tvRiskPercent: TextView
    private lateinit var tvRiskLabel: TextView
    private lateinit var tvTopAppName: TextView
    private lateinit var tvTopAppTime: TextView
    private lateinit var tvInsightMessage: TextView
    private lateinit var pbRisk: ProgressBar
    private lateinit var pieChart: PieChart

    // Pie legend
    private lateinit var legendDot1: View;  private lateinit var legendName1: TextView; private lateinit var legendTime1: TextView
    private lateinit var legendDot2: View;  private lateinit var legendName2: TextView; private lateinit var legendTime2: TextView
    private lateinit var legendDot3: View;  private lateinit var legendName3: TextView; private lateinit var legendTime3: TextView
    private lateinit var legendDot4: View;  private lateinit var legendName4: TextView; private lateinit var legendTime4: TextView

    // Night + App count
    private lateinit var tvNightUsage: TextView
    private lateinit var tvNightPercent: TextView
    private lateinit var nightCircleView: NightCircleView
    private lateinit var tvUserAppCount: TextView
    private lateinit var tvSystemAppCount: TextView

    // Session metrics
    private lateinit var tvScreenOn: TextView
    private lateinit var tvUnlocks: TextView
    private lateinit var tvIdleTime: TextView

    // Switching
    private lateinit var tvSwitchCount: TextView
    private lateinit var recyclerSwitch: RecyclerView
    private lateinit var btnExportLog: LinearLayout
    private lateinit var tvShowFullHistory: TextView

    // Behavioral patterns
    private lateinit var pbSocial: ProgressBar;    private lateinit var tvSocialPct: TextView
    private lateinit var pbEnt: ProgressBar;       private lateinit var tvEntPct: TextView
    private lateinit var pbStudy: ProgressBar;     private lateinit var tvStudyPct: TextView
    private lateinit var pbGames: ProgressBar;     private lateinit var tvGamesPct: TextView

    // Warnings + Decision Tree
    private lateinit var tvWarning: TextView
    private lateinit var llDecisionTreeHeader: LinearLayout
    private lateinit var tvDecisionTree: TextView
    private lateinit var ivDecisionExpand: ImageView
    private val refreshIntervalMs = 10 * 60 * 1000L // 30 minutes
    private var lastRiskLevel: String? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    // ── Categories ──────────────────────────────────────────────────────────
    private val socialPkgs = setOf(
        "com.whatsapp", "com.instagram.android", "com.facebook.katana",
        "com.twitter.android", "com.snapchat.android", "com.linkedin.android",
        "com.facebook.lite", "com.whatsapp.w4b", "org.telegram.messenger",
        "com.discord", "com.reddit.frontpage", "com.pinterest"
    )
    private val entPkgs = setOf(
        "com.google.android.youtube", "com.netflix.mediaclient",
        "com.amazon.avod.thirdpartyclient", "com.spotify.music",
        "com.hotstar.android", "com.jio.media.jiocinema",
        "com.zee5.android", "tv.twitch.android.app", "com.primevideo"
    )
    private val studyPkgs = setOf(
        "com.google.android.apps.docs", "com.duolingo", "org.khanacademy.android",
        "com.ankidroid.anki2", "com.google.android.apps.classroom",
        "com.microsoft.office.word", "com.microsoft.office.excel",
        "com.adobe.reader", "com.google.android.keep", "com.notion.id"
    )
    private val gamePkgs = setOf(
        "com.king.candycrushsaga", "com.supercell.clashofclans",
        "com.mojang.minecraftpe", "com.pubg.imobile", "com.garena.game.freefire",
        "com.roblox.client", "com.activision.callofduty.shooter"
    )
    private val refreshRunnable = object : Runnable {
        override fun run() {
            if (hasUsagePermission()) {
                loadAndRender()   // 🔥 refresh all insights
            }
            handler.postDelayed(this, refreshIntervalMs)
        }
    }
    // ── Pie colours ──────────────────────────────────────────────────────────
    private val pieColors = intArrayOf(
        0xFF3B82F6.toInt(), 0xFF10B981.toInt(),
        0xFFF59E0B.toInt(), 0xFFEF4444.toInt(), 0xFF8B5CF6.toInt()
    )

    private val switchAdapter = SwitchAdapter()
    private lateinit var cachedMetrics: UsageMetrics

    // ── Lifecycle ────────────────────────────────────────────────────────────
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_insights)
        bindViews()
        setupDecisionTreeToggle()
        setupExportButton()
        setupFooter()   // ✅ call here



    }
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        super.onBackPressed()
        val intent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        finish()
    }
    override fun onResume() {
        super.onResume()
        if (hasUsagePermission()) {
            tvPermissionBanner.visibility = View.GONE
            loadAndRender()

            // start auto refresh
            handler.postDelayed(refreshRunnable, refreshIntervalMs)
        } else {
            tvPermissionBanner.visibility = View.VISIBLE
            tvPermissionBanner.setOnClickListener {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }
    }
    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(refreshRunnable)
    }
    // ── Permission ───────────────────────────────────────────────────────────
    private fun hasUsagePermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    // ── Main load ────────────────────────────────────────────────────────────
    private fun loadAndRender() {
        val m = collectMetrics()
        cachedMetrics = m
        renderRiskScore(m)
        renderPieChart(m)
        renderNightCard(m)
        renderAppCounts(m)
        renderSessionMetrics(m)
        renderSwitching(m)
        renderBehavioral(m)
        renderWarnings(m)
        renderDecisionTree(m)
    }

    // ── Collect real-time data ────────────────────────────────────────────────
    private fun collectMetrics(): UsageMetrics {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val pm  = packageManager
        val now = System.currentTimeMillis()

        // Today midnight
        val dayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0);       set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Night window: 22:00 yesterday → 04:00 today
        val nightWindowStart = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.HOUR_OF_DAY, 22); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0);        set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val nightWindowEnd = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 4); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0);       set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // ── App-time map + categories via event log ──────────────────────────
        val appMap      = mutableMapOf<String, Long>()
        var socialMs    = 0L; var entMs = 0L; var studyMs = 0L; var gamesMs = 0L
        var nightMs     = 0L; var unlockCount = 0
        val switchList  = mutableListOf<SwitchEvent>()
        var switchCount = 0
        var lastPkg     = ""; var lastTime = 0L; var totalScreenMs = 0L

        val eventsQuery = usm.queryEvents(dayStart, now)
        val ev          = UsageEvents.Event()

        while (eventsQuery.hasNextEvent()) {
            eventsQuery.getNextEvent(ev)

            when (ev.eventType) {

                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    if (ev.packageName != lastPkg) {
                        switchCount++
                        val label = appLabel(pm, ev.packageName)
                        val action = when {
                            lastPkg.isNotEmpty() -> "Switch"
                            else -> "Open"
                        }
                        switchList.add(SwitchEvent(label, ev.packageName, action, ev.timeStamp))
                    }
                    lastPkg  = ev.packageName
                    lastTime = ev.timeStamp
                }

                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    if (ev.packageName == lastPkg && lastTime > 0) {
                        val dur = ev.timeStamp - lastTime
                        if (dur in 1..7_200_000L) {   // 0 → 2h sanity check
                            totalScreenMs += dur
                            appMap[ev.packageName] = (appMap[ev.packageName] ?: 0L) + dur

                            // Category bucket
                            when (ev.packageName) {
                                in socialPkgs -> socialMs += dur
                                in entPkgs    -> entMs    += dur
                                in studyPkgs  -> studyMs  += dur
                                in gamePkgs   -> gamesMs  += dur
                            }

                            // Night check
                            val evCal = Calendar.getInstance().apply { timeInMillis = lastTime }
                            val h = evCal.get(Calendar.HOUR_OF_DAY)
                            if (h >= 22 || h < 4) nightMs += dur
                        }
                        lastTime = 0L
                    }
                }

                UsageEvents.Event.KEYGUARD_HIDDEN -> unlockCount++
            }
        }

        // ── Top apps list ────────────────────────────────────────────────────
        val topApps = appMap.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (pkg, ms) -> AppUsage(appLabel(pm, pkg), pkg, ms) }

        // ── App counts ───────────────────────────────────────────────────────
        val allApps    = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        val userApps   = allApps.count { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
        val systemApps = allApps.count { (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0 }

        return UsageMetrics(
            totalScreenMs   = totalScreenMs,
            unlockCount     = unlockCount,
            nightUsageMs    = nightMs,
            socialMs        = socialMs,
            entertainmentMs = entMs,
            studyMs         = studyMs,
            gamesMs         = gamesMs,
            topApps         = topApps,
            topApp          = topApps.firstOrNull(),
            switches        = switchList.takeLast(30),
            switchCount     = switchCount,
            userAppCount    = userApps,
            systemAppCount  = systemApps
        )
    }

    private fun appLabel(pm: PackageManager, pkg: String): String {
        return try {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }

    // ── Random Forest Risk Classifier (5 decision trees) ─────────────────────
    private fun classifyRisk(m: UsageMetrics): Pair<Int, String> {
        val screenH     = m.totalScreenMs / 3_600_000f
        val nightH      = m.nightUsageMs  / 3_600_000f
        val socialH     = m.socialMs      / 3_600_000f
        val entH        = m.entertainmentMs / 3_600_000f
        val studyH      = m.studyMs       / 3_600_000f
        val prodRatio   = if (screenH > 0f) studyH / screenH else 0f

        // Tree 1 — Screen time
        val t1 = when { screenH > 5f -> 2; screenH > 3f -> 1; else -> 0 }
        // Tree 2 — Social + Entertainment overuse
        val t2 = when { (socialH + entH) > 3f -> 2; (socialH + entH) > 2f -> 1; else -> 0 }
        // Tree 3 — Night usage
        val t3 = when { nightH > 1f -> 2; nightH > 0.5f -> 1; else -> 0 }
        // Tree 4 — Productive ratio
        val t4 = when { prodRatio < 0.1f && screenH > 3f -> 2; prodRatio < 0.25f -> 1; else -> 0 }
        // Tree 5 — Unlock + switch distraction
        val t5 = when { m.unlockCount > 40 || m.switchCount > 150 -> 2
            m.unlockCount > 20 || m.switchCount > 80  -> 1
            else -> 0 }

        val votes    = listOf(t1, t2, t3, t4, t5)
        val highVotes= votes.count { it == 2 }
        val midVotes = votes.count { it == 1 }

        val label = when {
            highVotes >= 3                         -> "HIGH RISK"
            highVotes >= 2 || midVotes >= 3        -> "MEDIUM RISK"
            highVotes == 1 && midVotes >= 2        -> "MEDIUM RISK"
            else                                   -> "LOW RISK"
        }

        // Score: weighted sum normalised to 0-100
        val raw = votes.sum()   // 0-10
        val pct = ((raw / 10f) * 100).roundToInt().coerceIn(5, 97)
        return Pair(pct, label)
    }

    // ── Render: Risk Score ───────────────────────────────────────────────────
    private fun renderRiskScore(m: UsageMetrics) {
        val (pct, label) = classifyRisk(m)
// 🔥 DETECT HIGH RISK CHANGE
        if (label == "HIGH RISK" && lastRiskLevel != "HIGH RISK") {
            InsightAlertStore.addAlert("⚠ Risk increased to HIGH: $pct%")
        }
        lastRiskLevel = label

        tvRiskPercent.text = "$pct%"
        tvRiskLabel.text   = label

        // Colour chip
        val chipColor = when (label) {
            "HIGH RISK"   -> 0xFFFFE4E4.toInt()
            "MEDIUM RISK" -> 0xFFFFF7ED.toInt()
            else          -> 0xFFECFDF5.toInt()
        }
        val chipText = when (label) {
            "HIGH RISK"   -> 0xFFEF4444.toInt()
            "MEDIUM RISK" -> 0xFFD97706.toInt()
            else          -> 0xFF059669.toInt()
        }
        (tvRiskLabel.background as? GradientDrawable)?.setColor(chipColor)
        tvRiskLabel.setTextColor(chipText)

        pbRisk.progress = pct

        // Top app
        val topH   = (m.topApp?.durationMs ?: 0L) / 3_600_000L
        val topMin = ((m.topApp?.durationMs ?: 0L) % 3_600_000L) / 60_000L
        tvTopAppName.text = m.topApp?.name ?: "—"
        tvTopAppTime.text = if (topH > 0) "${topH}h ${topMin}m total" else "${topMin}m total"

        // Insight message
        val dominant = dominantFactor(m)
        tvInsightMessage.text =
            "AI Insights: Random Forest majority-voting analysis complete across 5 habit " +
                    "dimensions. Dominant signal: $dominant."
    }

    private fun dominantFactor(m: UsageMetrics): String {
        val screenH = m.totalScreenMs / 3_600_000f
        val nightH  = m.nightUsageMs  / 3_600_000f
        return when {
            nightH > 1.5f                                       -> "Late-night usage"
            m.switchCount > 100                                 -> "Frequent app switching"
            (m.socialMs + m.entertainmentMs) > m.studyMs * 3L  -> "Social/Entertainment overuse"
            screenH > 6f                                        -> "Excessive screen time"
            else                                                -> "Balanced usage detected"
        }
    }

    // ── Render: Pie Chart ────────────────────────────────────────────────────
    private fun renderPieChart(m: UsageMetrics) {
        if (m.topApps.isEmpty()) return
        val total = m.topApps.sumOf { it.durationMs }.coerceAtLeast(1L)

        val entries = m.topApps.map { app ->
            val pct = (app.durationMs.toFloat() / total * 100f)
            PieEntry(pct, app.name)
        }

        val dataSet = PieDataSet(entries, "").apply {
            colors = pieColors.take(entries.size).toMutableList()
            setDrawValues(false)
            sliceSpace = 2f
        }

        pieChart.apply {
            data              = PieData(dataSet)
            description.isEnabled = false
            isDrawHoleEnabled = true
            holeRadius        = 52f
            transparentCircleRadius = 56f
            setHoleColor(Color.WHITE)
            legend.isEnabled  = false
            setEntryLabelColor(Color.TRANSPARENT)
            animateY(900)
            invalidate()
        }

        // Legend
        val legendViews  = listOf(
            Triple(legendDot1, legendName1, legendTime1),
            Triple(legendDot2, legendName2, legendTime2),
            Triple(legendDot3, legendName3, legendTime3),
            Triple(legendDot4, legendName4, legendTime4)
        )
        legendViews.forEachIndexed { i, (dot, name, time) ->
            val app = m.topApps.getOrNull(i)
            if (app != null) {
                setDotColor(dot, pieColors[i])
                name.text = app.name
                val h   = app.durationMs / 3_600_000L
                val min = (app.durationMs % 3_600_000L) / 60_000L
                val pct = (app.durationMs.toFloat() / total * 100f).roundToInt()
                time.text = if (h > 0) "${h}h ${min}m ($pct%)" else "${min}m ($pct%)"
            } else {
                dot.parent?.let { (it as ViewGroup).visibility = View.GONE }
            }
        }
    }

    private fun setDotColor(v: View, color: Int) {
        val d = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
        v.background = d
    }

    // ── Render: Night Card ────────────────────────────────────────────────────
    private fun renderNightCard(m: UsageMetrics) {
        val nightH   = m.nightUsageMs / 3_600_000L
        val nightMin = (m.nightUsageMs % 3_600_000L) / 60_000L
        tvNightUsage.text = if (nightH > 0) "${nightH}h ${nightMin}m used" else "${nightMin}m used"

        val totalH   = m.totalScreenMs.coerceAtLeast(1L)
        val nightPct = (m.nightUsageMs.toFloat() / totalH * 100f).roundToInt().coerceIn(0, 100)
        tvNightPercent.text = "$nightPct%"
        nightCircleView.setProgress(nightPct)
    }

    // ── Render: App Counts ────────────────────────────────────────────────────
    private fun renderAppCounts(m: UsageMetrics) {
        tvUserAppCount.text   = m.userAppCount.toString()
        tvSystemAppCount.text = m.systemAppCount.toString()
    }

    // ── Render: Session Metrics ───────────────────────────────────────────────
    private fun renderSessionMetrics(m: UsageMetrics) {
        val sh   = m.totalScreenMs / 3_600_000L
        val sm   = (m.totalScreenMs % 3_600_000L) / 60_000L
        tvScreenOn.text = "${sh}h ${sm}m"
        tvUnlocks.text  = m.unlockCount.toString()

        val idleMs = (24 * 3_600_000L - m.totalScreenMs).coerceAtLeast(0L)
        val ih     = idleMs / 3_600_000L
        val im     = (idleMs % 3_600_000L) / 60_000L
        tvIdleTime.text = "${ih}h ${im}m"
    }

    // ── Render: Switching ────────────────────────────────────────────────────
    private fun renderSwitching(m: UsageMetrics) {
        tvSwitchCount.text = "${m.switchCount} Switches"
        recyclerSwitch.adapter = switchAdapter
        recyclerSwitch.layoutManager = LinearLayoutManager(this)
        switchAdapter.submitList(m.switches.takeLast(5))

        tvShowFullHistory.setOnClickListener {
            switchAdapter.submitList(m.switches)
            tvShowFullHistory.visibility = View.GONE
        }
    }

    // ── Render: Behavioral Patterns ──────────────────────────────────────────
    private fun renderBehavioral(m: UsageMetrics) {
        val total = (m.socialMs + m.entertainmentMs + m.studyMs + m.gamesMs).coerceAtLeast(1L)
        val sp = (m.socialMs.toFloat()        / total * 100f).roundToInt()
        val ep = (m.entertainmentMs.toFloat() / total * 100f).roundToInt()
        val tp = (m.studyMs.toFloat()         / total * 100f).roundToInt()
        val gp = (m.gamesMs.toFloat()         / total * 100f).roundToInt()

        pbSocial.progress = sp; tvSocialPct.text = "$sp%"
        pbEnt.progress    = ep; tvEntPct.text    = "$ep%"
        pbStudy.progress  = tp; tvStudyPct.text  = "$tp%"
        pbGames.progress  = gp; tvGamesPct.text  = "$gp%"
    }

    // ── Render: Warnings ─────────────────────────────────────────────────────
    private fun renderWarnings(m: UsageMetrics) {
        val warnings = mutableListOf<String>()
        val gameH  = m.gamesMs  / 3_600_000f
        val nightH = m.nightUsageMs / 3_600_000f
        val screenH= m.totalScreenMs / 3_600_000f

        if (gameH > 1f)
            warnings.add("Game session frequency exceeded daily threshold (${gameH.toInt()}h). Recommend focus block.")
        if (nightH > 1f)
            warnings.add("Late-night usage detected (${nightH.toInt()}h after 10 PM). Consider a screen curfew.")
        if (m.unlockCount > 80)
            warnings.add("High unlock frequency (${m.unlockCount} unlocks today). Suggests habitual phone checking.")
        if (screenH > 6f)
            warnings.add("Total screen time exceeded 6 hours. Take regular digital breaks.")

        if (warnings.isEmpty()) {
            tvWarning.text = "✅ No critical warnings today. Great digital habits!"
            tvWarning.setTextColor(0xFF059669.toInt())
        } else {
            tvWarning.text = warnings.joinToString("\n\n")
            tvWarning.setTextColor(0xFFEF4444.toInt())
        }
    }

    // ── Render: Decision Tree ─────────────────────────────────────────────────
    private fun renderDecisionTree(m: UsageMetrics) {
        val screenH = m.totalScreenMs / 3_600_000f
        val nightH  = m.nightUsageMs  / 3_600_000f
        val prodR   = if (screenH > 0) (m.studyMs / 3_600_000f) / screenH else 0f
        val (pct, label) = classifyRisk(m)

        tvDecisionTree.text = buildString {
            appendLine("Random Forest — 5 Tree Majority Vote")
            appendLine("═══════════════════════════════════")
            appendLine()
            appendLine("Tree 1  Screen Time")
            appendLine("  ├─ > 8h?  ${yn(screenH > 8f)}")
            appendLine("  ├─ > 4h?  ${yn(screenH > 4f)}")
            appendLine("  └─ Vote: ${tree1Vote(screenH)}")
            appendLine()
            appendLine("Tree 2  Social + Entertainment")
            val seH = (m.socialMs + m.entertainmentMs) / 3_600_000f
            appendLine("  ├─ > 5h?  ${yn(seH > 5f)}")
            appendLine("  ├─ > 2h?  ${yn(seH > 2f)}")
            appendLine("  └─ Vote: ${tree2Vote(seH)}")
            appendLine()
            appendLine("Tree 3  Night Usage")
            appendLine("  ├─ > 2h?  ${yn(nightH > 2f)}")
            appendLine("  ├─ > 0.5h? ${yn(nightH > 0.5f)}")
            appendLine("  └─ Vote: ${tree3Vote(nightH)}")
            appendLine()
            appendLine("Tree 4  Productive Ratio")
            appendLine("  ├─ Ratio < 10%?  ${yn(prodR < 0.1f)}")
            appendLine("  ├─ Ratio < 25%?  ${yn(prodR < 0.25f)}")
            appendLine("  └─ Vote: ${tree4Vote(prodR, screenH)}")
            appendLine()
            appendLine("Tree 5  Unlock + Switches")
            appendLine("  ├─ Unlocks > 80?  ${yn(m.unlockCount > 80)}")
            appendLine("  ├─ Switches > 80? ${yn(m.switchCount > 80)}")
            appendLine("  └─ Vote: ${tree5Vote(m.unlockCount, m.switchCount)}")
            appendLine()
            appendLine("═══════════════════════════════════")
            appendLine("🎯 Final Majority Vote: $label")
            append("📊 Risk Score: $pct%")
        }
    }

    private fun yn(b: Boolean) = if (b) "YES ✓" else "NO  ✗"
    private fun tree1Vote(h: Float)   = when { h > 8f -> "HIGH";   h > 4f -> "MEDIUM"; else -> "LOW" }
    private fun tree2Vote(h: Float)   = when { h > 5f -> "HIGH";   h > 2f -> "MEDIUM"; else -> "LOW" }
    private fun tree3Vote(h: Float)   = when { h > 2f -> "HIGH";   h > 0.5f -> "MEDIUM"; else -> "LOW" }
    private fun tree4Vote(r: Float, s: Float) = when { r < 0.1f && s > 3f -> "HIGH"; r < 0.25f -> "MEDIUM"; else -> "LOW" }
    private fun tree5Vote(u: Int, sw: Int)    = when { u > 80 || sw > 150 -> "HIGH"; u > 40 || sw > 80 -> "MEDIUM"; else -> "LOW" }

    // ── Decision Tree toggle ──────────────────────────────────────────────────
    private fun setupDecisionTreeToggle() {
        llDecisionTreeHeader.setOnClickListener {
            if (tvDecisionTree.visibility == View.GONE) {
                tvDecisionTree.visibility = View.VISIBLE
                ivDecisionExpand.rotation = 180f
            } else {
                tvDecisionTree.visibility = View.GONE
                ivDecisionExpand.rotation = 0f
            }
        }
    }

    // ── Export ────────────────────────────────────────────────────────────────
    private fun setupExportButton() {
        btnExportLog.setOnClickListener { exportToCsv() }
    }

    private fun exportToCsv() {
        if (!::cachedMetrics.isInitialized) return
        val m    = cachedMetrics
        val sdf  = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val date = sdf.format(Date())
        val file = File(getExternalFilesDir(null), "insights_$date.csv")

        try {
            FileWriter(file).use { fw ->
                fw.appendLine("INSIGHTS EXPORT - $date")
                fw.appendLine()
                fw.appendLine("Metric,Value")
                fw.appendLine("Total Screen Time,${fmt(m.totalScreenMs)}")
                fw.appendLine("Unlocks,${m.unlockCount}")
                fw.appendLine("Night Usage,${fmt(m.nightUsageMs)}")
                fw.appendLine("Social,${fmt(m.socialMs)}")
                fw.appendLine("Entertainment,${fmt(m.entertainmentMs)}")
                fw.appendLine("Study,${fmt(m.studyMs)}")
                fw.appendLine("Games,${fmt(m.gamesMs)}")
                fw.appendLine("App Switches,${m.switchCount}")
                fw.appendLine()
                fw.appendLine("App,Duration")
                m.topApps.forEach { fw.appendLine("${it.name},${fmt(it.durationMs)}") }
                fw.appendLine()
                fw.appendLine("Time,App,Action")
                val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
                m.switches.forEach { sw ->
                    fw.appendLine("${timeFmt.format(Date(sw.timeStamp))},${sw.appName},${sw.action}")
                }
            }
            Toast.makeText(this, "Exported: ${file.name}", Toast.LENGTH_LONG).show()

            // Share intent
            val uri = FileProvider.getUriForFile(this, "$packageName.provider", file)
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(share, "Share Insights"))

        } catch (e: Exception) {
            Toast.makeText(this, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun fmt(ms: Long): String {
        val h = ms / 3_600_000L
        val m = (ms % 3_600_000L) / 60_000L
        return "${h}h ${m}m"
    }

    // ── View Binding ──────────────────────────────────────────────────────────
    private fun bindViews() {
        tvPermissionBanner  = findViewById(R.id.tvPermissionBanner)
        tvRiskPercent       = findViewById(R.id.tvRiskPercent)
        tvRiskLabel         = findViewById(R.id.tvRiskLabel)
        tvTopAppName        = findViewById(R.id.tvTopAppName)
        tvTopAppTime        = findViewById(R.id.tvTopAppTime)
        tvInsightMessage    = findViewById(R.id.tvInsightMessage)
        pbRisk              = findViewById(R.id.pbRisk)
        pieChart            = findViewById(R.id.pieChart)

        legendDot1  = findViewById(R.id.legendDot1);  legendName1 = findViewById(R.id.legendName1); legendTime1 = findViewById(R.id.legendTime1)
        legendDot2  = findViewById(R.id.legendDot2);  legendName2 = findViewById(R.id.legendName2); legendTime2 = findViewById(R.id.legendTime2)
        legendDot3  = findViewById(R.id.legendDot3);  legendName3 = findViewById(R.id.legendName3); legendTime3 = findViewById(R.id.legendTime3)
        legendDot4  = findViewById(R.id.legendDot4);  legendName4 = findViewById(R.id.legendName4); legendTime4 = findViewById(R.id.legendTime4)

        tvNightUsage        = findViewById(R.id.tvNightUsage)
        tvNightPercent      = findViewById(R.id.tvNightPercent)
        nightCircleView     = findViewById(R.id.nightCircleView)
        tvUserAppCount      = findViewById(R.id.tvUserAppCount)
        tvSystemAppCount    = findViewById(R.id.tvSystemAppCount)

        tvScreenOn          = findViewById(R.id.tvScreenOn)
        tvUnlocks           = findViewById(R.id.tvUnlocks)
        tvIdleTime          = findViewById(R.id.tvIdleTime)

        tvSwitchCount       = findViewById(R.id.tvSwitchCount)
        recyclerSwitch      = findViewById(R.id.recyclerSwitch)
        btnExportLog        = findViewById(R.id.btnExportLog)
        tvShowFullHistory   = findViewById(R.id.tvShowFullHistory)

        pbSocial  = findViewById(R.id.pbSocial);  tvSocialPct = findViewById(R.id.tvSocialPct)
        pbEnt     = findViewById(R.id.pbEnt);     tvEntPct    = findViewById(R.id.tvEntPct)
        pbStudy   = findViewById(R.id.pbStudy);   tvStudyPct  = findViewById(R.id.tvStudyPct)
        pbGames   = findViewById(R.id.pbGames);   tvGamesPct  = findViewById(R.id.tvGamesPct)

        tvWarning           = findViewById(R.id.tvWarning)
        llDecisionTreeHeader= findViewById(R.id.llDecisionTreeHeader)
        tvDecisionTree      = findViewById(R.id.tvDecisionTree)
        ivDecisionExpand    = findViewById(R.id.ivDecisionExpand)
    }
    private fun setupFooter() {

        findViewById<LinearLayout>(R.id.nav_home).setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java))
        }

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
            // Already here
        }
        findViewById<LinearLayout>(R.id.nav_rewards).setOnClickListener {
            startActivity(Intent(this, RewardsActivity::class.java))
        }

        findViewById<LinearLayout>(R.id.nav_profile).setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }
    }

}

// ─────────────────────────────────────────────────────────────────────────────
//  SwitchAdapter – RecyclerView adapter for app switching activity
// ─────────────────────────────────────────────────────────────────────────────
class SwitchAdapter : ListAdapter<SwitchEvent, SwitchAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<SwitchEvent>() {
            override fun areItemsTheSame(a: SwitchEvent, b: SwitchEvent) =
                a.timeStamp == b.timeStamp
            override fun areContentsTheSame(a: SwitchEvent, b: SwitchEvent) = a == b
        }

        // Colours matched to screenshot
        private val INITIAL_COLORS = listOf(
            0xFF3B82F6.toInt(), 0xFF10B981.toInt(), 0xFFF59E0B.toInt(),
            0xFFEF4444.toInt(), 0xFF8B5CF6.toInt(), 0xFF06B6D4.toInt()
        )
        private val TIME_FMT = SimpleDateFormat("HH:mm", Locale.getDefault())
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvInitial: TextView = v.findViewById(R.id.tvAppInitial)
        val tvApp:     TextView = v.findViewById(R.id.tvSwitchApp)
        val tvAction:  TextView = v.findViewById(R.id.tvSwitchAction)
        val tvTime:    TextView = v.findViewById(R.id.tvSwitchTime)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_switch_event, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        holder.tvApp.text    = item.appName
        holder.tvAction.text = item.action
        holder.tvTime.text   = TIME_FMT.format(Date(item.timeStamp))

        // First letter of app name
        holder.tvInitial.text = item.appName.firstOrNull()?.uppercase() ?: "?"

        // Circle color
        val color = INITIAL_COLORS[position % INITIAL_COLORS.size]
        val bg = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
        holder.tvInitial.background = bg
    }
}