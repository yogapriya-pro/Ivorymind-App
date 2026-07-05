package com.example.parentmode

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.parentmode.manager.PairingManager
import com.example.parentmode.model.AppUsageInfo
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private lateinit var pairingManager: PairingManager
private lateinit var sessionPrefs: com.example.parentmode.util.SessionPrefs

@RequiresApi(Build.VERSION_CODES.LOLLIPOP)
class ParentDashboardActivity : AppCompatActivity() {

    private lateinit var tvHeader: TextView
    private lateinit var tvDate: TextView
    private lateinit var btnLogout: Button
    private lateinit var tvTotalUsage: TextView
    private lateinit var tvUsageStatus: TextView
    private lateinit var tvIdleTime: TextView
    private lateinit var tvSocialTime: TextView
    private lateinit var tvEntertainmentTime: TextView
    private lateinit var tvSleepStatus: TextView
    private lateinit var progressSocial: ProgressBar
    private lateinit var progressEntertainment: ProgressBar
    private lateinit var tvConnectCode: TextView
    private lateinit var btnGenerateCode: Button
    private lateinit var lvAppUsage: ListView
    private lateinit var spinnerStudent: Spinner
    private lateinit var etParentEmail: EditText
    private lateinit var btnSendReport: Button
    private lateinit var tvReportStatus: TextView
    private lateinit var btnViewFullReport: Button
    private lateinit var prefs: SharedPreferences

    // Insight card
    private lateinit var tvRiskLabel: TextView
    private lateinit var tvRiskScore: TextView
    private lateinit var tvDominantFactor: TextView
    private lateinit var tvUnlockCount: TextView
    private lateinit var tvSwitchCount: TextView
    private lateinit var tvWarnings: TextView
    private lateinit var pbSocial: ProgressBar
    private lateinit var pbEntertainment: ProgressBar
    private lateinit var pbStudy: ProgressBar
    private lateinit var pbGames: ProgressBar
    private lateinit var tvSocialPct: TextView
    private lateinit var tvEntPct: TextView
    private lateinit var tvStudyPct: TextView
    private lateinit var tvGamesPct: TextView

    // Productivity card
    private lateinit var tvProductivityScore: TextView
    private lateinit var tvProductivityLabel: TextView
    private lateinit var tvProductiveTime: TextView
    private lateinit var tvDistractingTime: TextView
    private lateinit var progressProductivity: ProgressBar

    // Firestore listeners
    private var usageListener:   ListenerRegistration? = null
    private var metricsListener: ListenerRegistration? = null

    // Cached values
    private var cachedAppList           = listOf<AppUsageInfo>()
    private var cachedTotalMins         = 0
    private var cachedSocialMins        = 0
    private var cachedEntMins           = 0
    private var cachedProductiveMins    = 0
    private var cachedDistractingMins   = 0
    private var cachedRiskLabel         = "—"
    private var cachedFocusScore        = 0
    private var cachedProductivityLabel = "—"
    private val linkedStudentIds        = mutableListOf<String>()

    // ── App category sets (for classifyApp only) ──────────────────────
    private val socialApps = setOf(
        "com.instagram.android", "com.facebook.katana", "com.twitter.android",
        "com.whatsapp", "com.snapchat.android", "com.zhiliaoapp.musically",
        "com.linkedin.android", "org.telegram.messenger", "com.facebook.orca"
    )
    private val entertainmentApps = setOf(
        "com.google.android.youtube", "com.netflix.mediaclient",
        "com.spotify.music", "com.amazon.avod.thirdpartyclient",
        "com.hotstar.android", "com.disney.disneyplus", "com.jio.jioplay.tv"
    )
    private val gamingApps = setOf(
        "com.roblox.client", "com.mojang.minecraftpe", "com.supercell.clashofclans",
        "com.king.candycrushsaga", "com.ea.game.fifa14_row", "com.pubg.imobile"
    )

    // ─────────────────────────────────────────────────────────────────
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_parent_dashboard)

        prefs        = getSharedPreferences("UserData", MODE_PRIVATE)
        pairingManager = PairingManager(this)
        sessionPrefs   = com.example.parentmode.util.SessionPrefs(this)

        bindViews()
        setCurrentDate()
        loadStudentSpinner()
        ensureUsagePermission()
        loadSavedEmail()
        checkSleepViolation()
        restoreOrGenerateCode()

        btnLogout.setOnClickListener         { confirmLogout() }
        btnSendReport.setOnClickListener     { sendDailyReport() }
        btnViewFullReport.setOnClickListener { showFullReportDialog() }
        btnGenerateCode.setOnClickListener   { generateAndSaveCode() }
    }

    override fun onDestroy() {
        super.onDestroy()
        usageListener?.remove()
        metricsListener?.remove()
    }

    // ─────────────────────────────────────────────────────────────────
    private fun bindViews() {
        tvHeader              = findViewById(R.id.tvHeader)
        tvDate                = findViewById(R.id.tvDate)
        btnLogout             = findViewById(R.id.btnLogout)
        tvTotalUsage          = findViewById(R.id.tvTotalUsage)
        tvUsageStatus         = findViewById(R.id.tvUsageStatus)
        tvIdleTime            = findViewById(R.id.tvIdleTime)
        tvSocialTime          = findViewById(R.id.tvSocialTime)
        tvEntertainmentTime   = findViewById(R.id.tvEntertainmentTime)
        tvSleepStatus         = findViewById(R.id.tvSleepStatus)
        progressSocial        = findViewById(R.id.progressSocial)
        progressEntertainment = findViewById(R.id.progressEntertainment)
        tvConnectCode         = findViewById(R.id.tvConnectCode)
        btnGenerateCode       = findViewById(R.id.btnGenerateCode)
        lvAppUsage            = findViewById(R.id.lvAppUsage)
        spinnerStudent        = findViewById(R.id.spinnerStudent)
        etParentEmail         = findViewById(R.id.etParentEmail)
        btnSendReport         = findViewById(R.id.btnSendReport)
        tvReportStatus        = findViewById(R.id.tvReportStatus)
        btnViewFullReport     = findViewById(R.id.btnViewFullReport)

        tvRiskLabel       = findViewById(R.id.tvRiskLabel)
        tvRiskScore       = findViewById(R.id.tvRiskScore)
        tvDominantFactor  = findViewById(R.id.tvDominantFactor)
        tvUnlockCount     = findViewById(R.id.tvUnlockCount)
        tvSwitchCount     = findViewById(R.id.tvSwitchCount)
        tvWarnings        = findViewById(R.id.tvWarnings)
        pbSocial          = findViewById(R.id.pbSocial)
        pbEntertainment   = findViewById(R.id.pbEntertainment)
        pbStudy           = findViewById(R.id.pbStudy)
        pbGames           = findViewById(R.id.pbGames)
        tvSocialPct       = findViewById(R.id.tvSocialPct)
        tvEntPct          = findViewById(R.id.tvEntPct)
        tvStudyPct        = findViewById(R.id.tvStudyPct)
        tvGamesPct        = findViewById(R.id.tvGamesPct)

        tvProductivityScore  = findViewById(R.id.tvProductivityScore)
        tvProductivityLabel  = findViewById(R.id.tvProductivityLabel)
        tvProductiveTime     = findViewById(R.id.tvProductiveTime)
        tvDistractingTime    = findViewById(R.id.tvDistractingTime)
        progressProductivity = findViewById(R.id.progressProductivity)
    }

    private fun setCurrentDate() {
        tvDate.text = "Report for: ${
            SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(Date())
        }"
    }

    // ─────────────────────────────────────────────────────────────────
    //  Student spinner
    // ─────────────────────────────────────────────────────────────────
    private fun loadStudentSpinner() {
        val parentId = sessionPrefs.getParentId() ?: return
        lifecycleScope.launch {
            val students = pairingManager.getLinkedStudents(parentId)
            if (students.isEmpty()) {
                spinnerStudent.adapter = ArrayAdapter(
                    this@ParentDashboardActivity,
                    android.R.layout.simple_spinner_item, listOf("No students linked")
                )
                tvTotalUsage.text  = "No student linked"
                tvUsageStatus.text = "⚠️ Share the connect code with student device"
                return@launch
            }

            linkedStudentIds.clear()
            val displayNames = mutableListOf<String>()
            students.forEachIndexed { i, s ->
                val id   = s["studentId"] as? String ?: return@forEachIndexed
                val name = s["deviceName"] as? String ?: "Student ${i + 1}"
                linkedStudentIds.add(id); displayNames.add(name)
            }

            runOnUiThread {
                val adapter = ArrayAdapter(
                    this@ParentDashboardActivity,
                    android.R.layout.simple_spinner_item, displayNames
                )
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                spinnerStudent.adapter = adapter
                spinnerStudent.onItemSelectedListener =
                    object : AdapterView.OnItemSelectedListener {
                        override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                            usageListener?.remove()
                            metricsListener?.remove()
                            loadUsageAppBreakdown()   // app list from usageReports
                            loadMetrics()             // ALL other data from studentMetrics
                        }
                        override fun onNothingSelected(p: AdapterView<*>?) {}
                    }
                loadUsageAppBreakdown()
                loadMetrics()
            }
        }
    }

    private fun getSelectedStudentId(): String? =
        linkedStudentIds.getOrNull(spinnerStudent.selectedItemPosition)

    // ─────────────────────────────────────────────────────────────────
    //  App breakdown ONLY — reads usageReports for the icon-list.
    //  All totals (totalMs, socialMs, entMs) now come from loadMetrics()
    //  so there is only ONE source document that matters.
    // ─────────────────────────────────────────────────────────────────
    private fun loadUsageAppBreakdown() {
        val studentId = getSelectedStudentId() ?: return

        usageListener = FirebaseFirestore.getInstance()
            .collection("usageReports")
            .document(studentId)
            .collection("daily")
            .document(todayDateKey())
            .addSnapshotListener { doc, error ->
                if (error != null || doc == null || !doc.exists()) return@addSnapshotListener

                @Suppress("UNCHECKED_CAST")
                val breakdown = doc.get("appBreakdown") as? List<Map<String, Any>> ?: emptyList()
                val deduped = breakdown
                    .groupBy { it["packageName"] as? String ?: "" }
                    .filter  { it.key.isNotEmpty() }
                    .map { (pkg, entries) ->
                        val ms = entries.sumOf {
                            when (val v = it["totalMs"]) {
                                is Long -> v; is Int -> v.toLong(); else -> 0L
                            }
                        }
                        mapOf(
                            "packageName" to pkg,
                            "appName"     to (entries.first()["appName"] as? String ?: pkg),
                            "totalMs"     to ms,
                            "iconBase64"  to (entries.first()["iconBase64"] as? String ?: "")
                        )
                    }
                    .sortedByDescending { it["totalMs"] as Long }

                cachedAppList = deduped.map { e ->
                    val pkg = e["packageName"] as? String ?: ""
                    AppUsageInfo(
                        packageName = pkg,
                        appName     = e["appName"]   as? String ?: "",
                        icon        = decodeIcon(e["iconBase64"] as? String ?: "", pkg),
                        totalMs     = e["totalMs"]   as? Long   ?: 0L,
                        category    = classifyApp(pkg)
                    )
                }

                lvAppUsage.adapter = ListViewAppUsageAdapter(
                    this@ParentDashboardActivity, cachedAppList.take(15)
                )
                adjustListViewHeight(lvAppUsage)
            }
    }

    // ─────────────────────────────────────────────────────────────────
    //  KEY FIX: loadMetrics() now reads from studentMetrics AND uses
    //  the raw totalMs/socialMs/entMs fields that MetricsUploader writes
    //  into that SAME document — so summary card + insight card + productivity
    //  card all come from one Firestore document.
    // ─────────────────────────────────────────────────────────────────
    private fun loadMetrics() {
        val studentId = getSelectedStudentId() ?: return

        Log.d("PARENT", "📡 Attaching metrics listener for $studentId / ${todayDateKey()}")

        // Show loading state immediately
        tvTotalUsage.text     = "Loading…"
        tvUsageStatus.text    = "Fetching from student device…"
        tvRiskLabel.text      = "Waiting for student sync…"
        tvProductivityLabel.text = "—"
        tvProductivityScore.text = "—"

        metricsListener = FirebaseFirestore.getInstance()
            .collection("studentMetrics")
            .document(studentId)
            .collection("daily")
            .document(todayDateKey())
            .addSnapshotListener { doc, error ->
                if (error != null) {
                    Log.e("PARENT", "❌ metrics listener error: ${error.message}")
                    tvTotalUsage.text  = "Error loading data"
                    tvUsageStatus.text = "❌ ${error.message}"
                    return@addSnapshotListener
                }

                if (doc == null || !doc.exists()) {
                    Log.w("PARENT", "⚠️ No studentMetrics doc yet for ${todayDateKey()}")
                    tvTotalUsage.text     = "Waiting for sync…"
                    tvUsageStatus.text    = "⚠️ Student app hasn't uploaded yet. Open student app and tap Refresh."
                    tvRiskLabel.text      = "—"
                    tvProductivityLabel.text = "—"
                    tvProductivityScore.text = "—"
                    return@addSnapshotListener
                }

                Log.d("PARENT", "✅ studentMetrics doc received. Fields: ${doc.data?.keys}")

                // ── Summary card — from raw totals in studentMetrics ──
                val totalMs  = doc.getLong("totalMs")         ?: 0L
                val socialMs = doc.getLong("socialMs")        ?: 0L
                val entMs    = doc.getLong("entertainmentMs") ?: 0L

                cachedTotalMins  = (totalMs  / 60_000).toInt()
                cachedSocialMins = (socialMs / 60_000).toInt()
                cachedEntMins    = (entMs    / 60_000).toInt()

                tvTotalUsage.text        = formatTime(cachedTotalMins)
                tvIdleTime.text          = formatTime(maxOf(0, 16 * 60 - cachedTotalMins))
                tvSocialTime.text        = formatTime(cachedSocialMins)
                tvEntertainmentTime.text = formatTime(cachedEntMins)
                progressSocial.progress        = minOf(100, if (cachedSocialMins > 0) cachedSocialMins * 100 / 180 else 0)
                progressEntertainment.progress = minOf(100, if (cachedEntMins > 0)    cachedEntMins    * 100 / 180 else 0)

                // ── Insight card ──────────────────────────────────────
                val riskLabel  = doc.getString("riskLabel")      ?: "LOW RISK"
                val riskScore  = doc.getLong("riskScore")        ?: 0L
                val dominant   = doc.getString("dominantFactor") ?: "—"
                val unlocks    = doc.getLong("unlockCount")      ?: 0L
                val switches   = doc.getLong("switchCount")      ?: 0L
                val socialPct  = doc.getLong("socialPct")        ?: 0L
                val entPct     = doc.getLong("entPct")           ?: 0L
                val studyPct   = doc.getLong("studyPct")         ?: 0L
                val gamesPct   = doc.getLong("gamesPct")         ?: 0L
                @Suppress("UNCHECKED_CAST")
                val warnings   = doc.get("warnings") as? List<String> ?: emptyList()

                cachedRiskLabel = riskLabel

                val (riskEmoji, riskColorRes) = when {
                    riskLabel.startsWith("HIGH")   -> "🔴" to android.R.color.holo_red_dark
                    riskLabel.startsWith("MEDIUM") -> "🟡" to android.R.color.holo_orange_dark
                    else                           -> "🟢" to android.R.color.holo_green_dark
                }

                tvRiskLabel.text      = "$riskEmoji $riskLabel"
                tvRiskLabel.setTextColor(getColor(riskColorRes))
                tvRiskScore.text      = "Risk Score: $riskScore%"
                tvDominantFactor.text = "Signal: $dominant"
                tvUnlockCount.text    = "Unlocks: $unlocks"
                tvSwitchCount.text    = "App switches: $switches"

                pbSocial.progress        = socialPct.toInt()
                pbEntertainment.progress = entPct.toInt()
                pbStudy.progress         = studyPct.toInt()
                pbGames.progress         = gamesPct.toInt()
                tvSocialPct.text         = "$socialPct%"
                tvEntPct.text            = "$entPct%"
                tvStudyPct.text          = "$studyPct%"
                tvGamesPct.text          = "$gamesPct%"

                tvWarnings.text = if (warnings.isEmpty()) "✅ No critical warnings today"
                else warnings.joinToString("\n• ", prefix = "⚠️ ")
                tvWarnings.setTextColor(
                    if (warnings.isEmpty()) getColor(android.R.color.holo_green_dark)
                    else getColor(android.R.color.holo_red_dark)
                )

                // Summary status line with risk
                tvUsageStatus.text = "$riskEmoji $riskLabel (${formatTime(cachedTotalMins)} total)"
                tvUsageStatus.setTextColor(getColor(riskColorRes))

                // ── Productivity card ─────────────────────────────────
                val focusScore   = doc.getLong("focusScore")         ?: 0L
                val prodLabel    = doc.getString("productivityLabel") ?: "—"
                val productiveMs = doc.getLong("productiveMs")        ?: 0L
                val unproducMs   = doc.getLong("unproductiveMs")      ?: 0L

                cachedFocusScore        = focusScore.toInt()
                cachedProductivityLabel = prodLabel
                cachedProductiveMins    = (productiveMs / 60_000).toInt()
                cachedDistractingMins   = (unproducMs   / 60_000).toInt()

                val prodColorRes = when {
                    prodLabel.startsWith("Good")    -> android.R.color.holo_green_dark
                    prodLabel.startsWith("Average") -> android.R.color.holo_orange_dark
                    else                            -> android.R.color.holo_red_dark
                }

                tvProductivityScore.text = "$focusScore"
                tvProductivityScore.setTextColor(getColor(prodColorRes))
                tvProductivityLabel.text = prodLabel
                tvProductivityLabel.setTextColor(getColor(prodColorRes))
                tvProductiveTime.text    = "Productive: ${formatTime(cachedProductiveMins)}"
                tvDistractingTime.text   = "Distracting: ${formatTime(cachedDistractingMins)}"
                progressProductivity.progress = focusScore.toInt()

                Log.d("PARENT", "✅ UI updated — total=${formatTime(cachedTotalMins)} " +
                        "risk=$riskLabel focus=$focusScore prod=$prodLabel")
            }
    }

    // ─────────────────────────────────────────────────────────────────
    //  Helpers
    // ─────────────────────────────────────────────────────────────────
    private fun decodeIcon(b64: String, pkg: String): android.graphics.drawable.Drawable? {
        if (b64.isNotEmpty()) try {
            val bytes = Base64.decode(b64, Base64.NO_WRAP)
            val bmp   = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) return android.graphics.drawable.BitmapDrawable(resources, bmp)
        } catch (_: Exception) {}
        if (pkg.isNotEmpty()) try {
            return packageManager.getApplicationIcon(pkg)
        } catch (_: Exception) {}
        return null
    }

    private fun classifyApp(pkg: String): String = when {
        pkg in socialApps        -> "Social Media"
        pkg in entertainmentApps -> "Entertainment"
        pkg in gamingApps        -> "Games"
        pkg.contains("game", ignoreCase = true) -> "Games"
        pkg.contains("music", ignoreCase = true) -> "Entertainment"
        else -> "Utility"
    }

    private fun adjustListViewHeight(listView: ListView) {
        val adapter = listView.adapter ?: return
        var total = 0
        for (i in 0 until adapter.count) {
            val item = adapter.getView(i, null, listView)
            item.measure(
                View.MeasureSpec.makeMeasureSpec(listView.width, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.UNSPECIFIED
            )
            total += item.measuredHeight
        }
        listView.layoutParams.height = total + listView.dividerHeight * (adapter.count - 1)
        listView.requestLayout()
    }

    private fun ensureUsagePermission() {
        val usm   = getSystemService(USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
        val now   = System.currentTimeMillis()
        val stats = usm.queryUsageStats(
            android.app.usage.UsageStatsManager.INTERVAL_DAILY, now - 60_000, now
        )
        if (stats.isNullOrEmpty()) {
            startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
            Toast.makeText(this, "Please grant Usage Access permission", Toast.LENGTH_LONG).show()
        }
    }

    private fun checkSleepViolation() {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour >= 22 || hour < 6) {
            tvSleepStatus.text = "⚠️ Active during sleep hours!"
            tvSleepStatus.setTextColor(getColor(android.R.color.holo_red_dark))
        } else {
            tvSleepStatus.text = "✅ OK"
            tvSleepStatus.setTextColor(getColor(android.R.color.holo_green_dark))
        }
    }

    private fun restoreOrGenerateCode() {
        val saved = prefs.getString("connectCode", null)
        if (saved != null) tvConnectCode.text = saved else generateAndSaveCode()
    }

    private fun generateAndSaveCode() {
        val parentId = sessionPrefs.getParentId() ?: run {
            Toast.makeText(this, "Parent ID not found. Please re-login.", Toast.LENGTH_LONG).show()
            return
        }
        btnGenerateCode.isEnabled = false
        btnGenerateCode.text      = "Generating..."
        lifecycleScope.launch {
            try {
                val code = pairingManager.generatePairCode(parentId)
                prefs.edit().putString("connectCode", code).apply()
                tvConnectCode.text = code
                Toast.makeText(this@ParentDashboardActivity, "New code: $code", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this@ParentDashboardActivity, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                btnGenerateCode.isEnabled = true
                btnGenerateCode.text      = "Generate New Code"
            }
        }
    }

    private fun showFullReportDialog() {
        val today = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        val sb = StringBuilder()
        sb.appendLine("╔═══════════════════════════╗")
        sb.appendLine("   📊 DAILY SCREEN TIME REPORT")
        sb.appendLine("╚═══════════════════════════╝")
        sb.appendLine("📅 $today")
        sb.appendLine("👤 ${spinnerStudent.selectedItem}")
        sb.appendLine()
        sb.appendLine("━━━ SUMMARY ━━━")
        sb.appendLine("📱 Total    : ${formatTime(cachedTotalMins)}")
        sb.appendLine("📲 Social   : ${formatTime(cachedSocialMins)}")
        sb.appendLine("🎮 Entertain: ${formatTime(cachedEntMins)}")
        sb.appendLine("💤 Sleep    : ${tvSleepStatus.text}")
        sb.appendLine()
        sb.appendLine("━━━ INSIGHTS ━━━")
        sb.appendLine("⚠️  Risk     : $cachedRiskLabel")
        sb.appendLine("🎯 Score    : ${tvRiskScore.text}")
        sb.appendLine("🔔 Signal   : ${tvDominantFactor.text}")
        sb.appendLine("📌 Warnings : ${tvWarnings.text}")
        sb.appendLine()
        sb.appendLine("━━━ PRODUCTIVITY ━━━")
        sb.appendLine("📊 Focus    : $cachedFocusScore")
        sb.appendLine("📈 Grade    : $cachedProductivityLabel")
        sb.appendLine("✅ Productive  : ${formatTime(cachedProductiveMins)}")
        sb.appendLine("❌ Distracting : ${formatTime(cachedDistractingMins)}")
        sb.appendLine()
        sb.appendLine("━━━ APP BREAKDOWN ━━━")
        if (cachedAppList.isEmpty()) sb.appendLine("  No app data.")
        else cachedAppList.take(20).forEachIndexed { i, app ->
            sb.appendLine("  ${i + 1}. ${app.appName.padEnd(20)} ${formatTime((app.totalMs/60_000).toInt())}")
        }
        sb.appendLine("\nGenerated by IvoryMind")

        AlertDialog.Builder(this)
            .setTitle("📋 Full Daily Report")
            .setMessage(sb.toString())
            .setPositiveButton("Send via Email") { _, _ -> sendDailyReport() }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun sendDailyReport() {
        val email = etParentEmail.text.toString().trim()
        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tvReportStatus.text = "❌ Enter a valid email"
            tvReportStatus.setTextColor(getColor(android.R.color.holo_red_dark))
            return
        }
        prefs.edit().putString("parentEmail", email).apply()
        val today = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
        val body  = buildString {
            appendLine("📊 Daily Screen Time Report — $today")
            appendLine("Student: ${spinnerStudent.selectedItem}")
            appendLine()
            appendLine("Total: ${formatTime(cachedTotalMins)}")
            appendLine("Social: ${formatTime(cachedSocialMins)}")
            appendLine("Entertainment: ${formatTime(cachedEntMins)}")
            appendLine("Risk: $cachedRiskLabel")
            appendLine("Focus Score: $cachedFocusScore")
            appendLine("Productivity: $cachedProductivityLabel")
            appendLine()
            appendLine("App Breakdown:")
            cachedAppList.take(15).forEach {
                appendLine("  • ${it.appName} (${it.category}) — ${formatTime((it.totalMs/60_000).toInt())}")
            }
            appendLine("Generated by IvoryMind")
        }
        try {
            startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "message/rfc822"
                    putExtra(Intent.EXTRA_EMAIL,   arrayOf(email))
                    putExtra(Intent.EXTRA_SUBJECT, "📊 Screen Time Report – $today")
                    putExtra(Intent.EXTRA_TEXT,    body)
                }, "Send Report via…"
            ))
            tvReportStatus.text = "✅ Report opened in email app"
            tvReportStatus.setTextColor(getColor(android.R.color.holo_green_dark))
        } catch (e: android.content.ActivityNotFoundException) {
            tvReportStatus.text = "❌ No email app found"
            tvReportStatus.setTextColor(getColor(android.R.color.holo_red_dark))
        }
    }

    private fun loadSavedEmail() {
        prefs.getString("parentEmail", "")?.takeIf { it.isNotEmpty() }
            ?.let { etParentEmail.setText(it) }
    }

    private fun confirmLogout() {
        AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Are you sure you want to log out?")
            .setPositiveButton("Logout") { _, _ ->
                usageListener?.remove(); metricsListener?.remove()
                prefs.edit().clear().apply()
                com.example.parentmode.util.SessionPrefs(this).clearSession()
                com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
                startActivity(Intent(this, LoginActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                })
                finish()
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun formatTime(m: Int): String {
        val h = m / 60; val min = m % 60
        return if (h > 0) "${h}h ${min}m" else "${min}m"
    }

    private fun todayDateKey(): String {
        val c = Calendar.getInstance()
        return "%d-%02d-%02d".format(
            c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  ListView Adapter
// ─────────────────────────────────────────────────────────────────────────────
class ListViewAppUsageAdapter(
    context: Context,
    private val items: List<AppUsageInfo>
) : ArrayAdapter<AppUsageInfo>(context, 0, items) {

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view   = convertView ?: LayoutInflater.from(context)
            .inflate(R.layout.item_app_usage, parent, false)
        val item   = items[position]
        val ivIcon = view.findViewById<ImageView>(R.id.ivAppIcon)
        val tvName = view.findViewById<TextView>(R.id.tvAppName)
        val tvTime = view.findViewById<TextView>(R.id.tvAppTime)
        view.findViewById<TextView?>(R.id.tvAppCategory)?.let {
            it.text = item.category; it.visibility = View.VISIBLE
        }
        tvName.text = item.appName
        val m = (item.totalMs / 60_000).toInt()
        tvTime.text = if (m / 60 > 0) "${m/60}h ${m%60}m" else "${m%60}m"
        when {
            item.icon != null -> ivIcon.setImageDrawable(item.icon)
            item.packageName.isNotEmpty() -> try {
                ivIcon.setImageDrawable(context.packageManager.getApplicationIcon(item.packageName))
            } catch (_: Exception) { ivIcon.setImageResource(android.R.drawable.sym_def_app_icon) }
            else -> ivIcon.setImageResource(android.R.drawable.sym_def_app_icon)
        }
        return view
    }
}