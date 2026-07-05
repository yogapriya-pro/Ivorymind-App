package com.example.parentmode

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.adapter.AppUsageAdapter
import com.example.parentmode.datas.AppUsageData
import com.example.parentmode.manager.PairingManager
import com.example.parentmode.uploader.MetricsUploader
import com.example.parentmode.uploader.StudentUsageUploader
import com.example.parentmode.util.SessionPrefs
import com.example.parentmode.util.UsageDataSource
import com.example.parentmode.util.formatMillis
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

@RequiresApi(Build.VERSION_CODES.LOLLIPOP)
class StudentDashboardActivity : AppCompatActivity() {

    // ── Session / managers ────────────────────────────────────────────
    private lateinit var prefs: SessionPrefs
    private lateinit var pairingManager: PairingManager

    // ── Core views ────────────────────────────────────────────────────
    private lateinit var btnLogout: Button
    private lateinit var recyclerUsage: RecyclerView
    private lateinit var tvTotalTime: TextView
    private lateinit var tvPairingStatus: TextView
    private lateinit var etPairCode: EditText
    private lateinit var btnConnect: Button
    private lateinit var btnRefresh: Button
    private lateinit var btnGoHome: Button
    private lateinit var usageAdapter: AppUsageAdapter

    // ── Metric label views (nullable — present only if added to XML) ──
    private var tvRiskLabel: TextView? = null
    private var tvFocusScore: TextView? = null
    private var tvProductivityLabel: TextView? = null

    // ── Firestore listener ────────────────────────────────────────────
    private var metricsListener: ListenerRegistration? = null

    // ── Misc ──────────────────────────────────────────────────────────
    private val localPrefs by lazy { getSharedPreferences("StudentData", MODE_PRIVATE) }
    private var isCheckingConnection = false

    // ─────────────────────────────────────────────────────────────────
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_student_dashboard)

        prefs = SessionPrefs(this)

        val studentId = prefs.getStudentId()
        Log.d("SESSION",
            "studentId=$studentId  firebaseUser=${FirebaseAuth.getInstance().currentUser?.uid}")

        if (studentId == null) {
            Toast.makeText(this, "Session expired. Please log in again.", Toast.LENGTH_SHORT).show()
            navigateToLogin()
            return
        }
        if (FirebaseAuth.getInstance().currentUser == null) {
            Toast.makeText(this, "Authentication error. Please log in again.", Toast.LENGTH_SHORT).show()
            navigateToLogin()
            return
        }

        pairingManager = PairingManager(this)

        bindViews()
        setupListeners(studentId)

        showAccurateTotalTime()
        loadData(studentId)
        checkRealConnectionStatus()

        // Upload data FIRST, then start Firestore listener so the listener
        // sees fresh values immediately after upload completes.
        uploadAllDataThenListen(studentId)
    }

    // ─────────────────────────────────────────────────────────────────
    override fun onResume() {
        super.onResume()
        showAccurateTotalTime()
        checkRealConnectionStatus()
        val studentId = prefs.getStudentId() ?: return
        uploadAllDataThenListen(studentId)
    }

    override fun onDestroy() {
        super.onDestroy()
        metricsListener?.remove()
    }

    // ─────────────────────────────────────────────────────────────────
    //  Bind views
    // ─────────────────────────────────────────────────────────────────
    private fun bindViews() {
        recyclerUsage   = findViewById(R.id.recyclerUsage)
        tvTotalTime     = findViewById(R.id.tvTotalTime)
        tvPairingStatus = findViewById(R.id.tvPairingStatus)
        etPairCode      = findViewById(R.id.etPairCode)
        btnConnect      = findViewById(R.id.btnConnect)
        btnRefresh      = findViewById(R.id.btnRefresh)
        btnLogout       = findViewById(R.id.btnLogout)
        btnGoHome       = findViewById(R.id.btnGoHome)

        // Optional metric views — won't crash if absent from layout
        tvRiskLabel         = findViewById(R.id.tvRiskLabel)
        tvFocusScore        = findViewById(R.id.tvFocusScore)
        tvProductivityLabel = findViewById(R.id.tvProductivityLabel)

        usageAdapter = AppUsageAdapter(onAppClick = {})
        recyclerUsage.layoutManager = LinearLayoutManager(this)
        recyclerUsage.adapter = usageAdapter
    }

    // ─────────────────────────────────────────────────────────────────
    //  Total screen time from UsageStatsManager
    // ─────────────────────────────────────────────────────────────────
    private fun showAccurateTotalTime() {
        try {
            val totalMs = UsageDataSource.getTodayTotalMs(this)
            tvTotalTime.text = "Screen time today: ${formatMillis(totalMs)}"
        } catch (e: Exception) {
            Log.e("STUDENT", "getTodayTotalMs failed: ${e.message}")
            tvTotalTime.text = "Screen time today: —"
        }
    }

    // ─────────────────────────────────────────────────────────────────
    //  Upload usage + metrics, THEN attach Firestore listener.
    //  This ensures the listener always sees the freshly written values
    //  instead of stale or missing data.
    // ─────────────────────────────────────────────────────────────────
    private fun uploadAllDataThenListen(studentId: String) {
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    StudentUsageUploader(this@StudentDashboardActivity)
                        .uploadTodayUsage(studentId)
                    MetricsUploader(this@StudentDashboardActivity)
                        .uploadTodayMetrics(studentId)
                }
                Log.d("SYNC", "✅ Upload complete for $studentId")
            } catch (e: Exception) {
                Log.e("SYNC", "Upload failed: ${e.message}", e)
            } finally {
                // Attach listener after upload (success or fail) so we always
                // show whatever is in Firestore — fresh write or previous value.
                observeOwnMetrics(studentId)
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────
    //  Per-app usage list → RecyclerView
    // ─────────────────────────────────────────────────────────────────
    private fun loadData(studentId: String) {
        lifecycleScope.launch {
            try {
                val stats = withContext(Dispatchers.IO) {
                    UsageDataSource.getTodayStats(this@StudentDashboardActivity)
                }

                val appList: List<AppUsageData> = stats.map { stat ->
                    val appName = try {
                        val info = packageManager.getApplicationInfo(stat.packageName, 0)
                        packageManager.getApplicationLabel(info).toString()
                    } catch (e: Exception) {
                        stat.packageName.substringAfterLast(".")
                    }
                    val icon = try {
                        packageManager.getApplicationIcon(stat.packageName)
                    } catch (e: Exception) { null }

                    AppUsageData(
                        packageName     = stat.packageName,
                        appName         = appName,
                        icon            = icon,
                        usageTimeMillis = stat.totalMs
                    )
                }
                usageAdapter.updateList(appList)
            } catch (e: Exception) {
                Log.e("STUDENT", "loadData failed: ${e.message}", e)
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────
    //  Live Firestore listener for risk / productivity labels.
    //  Re-attaches safely (removes previous listener first).
    // ─────────────────────────────────────────────────────────────────
    private fun observeOwnMetrics(studentId: String) {
        // Remove any existing listener before re-attaching
        metricsListener?.remove()

        val cal     = Calendar.getInstance()
        val dateKey = "%d-%02d-%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )

        metricsListener = FirebaseFirestore.getInstance()
            .collection("studentMetrics")
            .document(studentId)
            .collection("daily")
            .document(dateKey)
            .addSnapshotListener { doc, error ->
                if (error != null) {
                    Log.e("STUDENT", "metrics listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (doc == null || !doc.exists()) {
                    Log.w("STUDENT", "No metrics doc yet for $dateKey")
                    // Show placeholder so user knows it's loading
                    tvRiskLabel?.apply {
                        text = "Syncing…"
                        setTextColor(getColor(android.R.color.darker_gray))
                    }
                    tvFocusScore?.text        = "Focus Score: —"
                    tvProductivityLabel?.text = "—"
                    return@addSnapshotListener
                }

                // ── Risk label — from 7-tree forest (MetricsUploader v3) ─
                val risk      = doc.getString("riskLabel")         ?: "LOW RISK"
                val focus     = doc.getLong("focusScore")          ?: 0L
                val prodLabel = doc.getString("productivityLabel") ?: "—"

                Log.d("STUDENT",
                    "metrics received: risk=$risk focus=$focus prod=$prodLabel")

                val riskColor = when {
                    risk.startsWith("HIGH")   -> getColor(android.R.color.holo_red_dark)
                    risk.startsWith("MEDIUM") -> getColor(android.R.color.holo_orange_dark)
                    else                      -> getColor(android.R.color.holo_green_dark)
                }

                tvRiskLabel?.apply {
                    text = risk
                    setTextColor(riskColor)
                }
                tvFocusScore?.apply {
                    text = "Focus Score: $focus"
                    setTextColor(riskColor)
                }
                tvProductivityLabel?.apply {
                    text = prodLabel
                    val prodColor = when {
                        prodLabel.startsWith("Good")    ->
                            getColor(android.R.color.holo_green_dark)
                        prodLabel.startsWith("Average") ->
                            getColor(android.R.color.holo_orange_dark)
                        else ->
                            getColor(android.R.color.holo_red_dark)
                    }
                    setTextColor(prodColor)
                }
            }
    }

    // ─────────────────────────────────────────────────────────────────
    //  Button listeners
    // ─────────────────────────────────────────────────────────────────
    private fun setupListeners(studentId: String) {

        btnLogout.setOnClickListener { confirmLogout() }

        btnGoHome.setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java))
        }

        btnRefresh.setOnClickListener {
            showAccurateTotalTime()
            loadData(studentId)
            uploadAllDataThenListen(studentId)
            checkRealConnectionStatus()
            Toast.makeText(this, "Refreshed and syncing…", Toast.LENGTH_SHORT).show()
        }

        btnConnect.setOnClickListener {
            val code = etPairCode.text.toString().trim()
            if (code.length != 6) {
                Toast.makeText(this, "Enter the 6-digit pairing code", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnConnect.isEnabled = false
            btnConnect.text = "Connecting…"

            lifecycleScope.launch {
                try {
                    val success = pairingManager.redeemPairCode(code, studentId)
                    runOnUiThread {
                        if (success) {
                            setPairingStatus(true)
                            etPairCode.setText("")
                            localPrefs.edit().putString("linkedParentCode", code).apply()
                            Toast.makeText(
                                this@StudentDashboardActivity,
                                "Connected to parent!", Toast.LENGTH_SHORT
                            ).show()
                            loadData(studentId)
                            uploadAllDataThenListen(studentId)
                        } else {
                            setPairingStatus(false)
                            Toast.makeText(
                                this@StudentDashboardActivity,
                                "Invalid or used code. Ask parent for a new one.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        Toast.makeText(
                            this@StudentDashboardActivity,
                            "Error: ${e.message}", Toast.LENGTH_SHORT
                        ).show()
                    }
                } finally {
                    runOnUiThread {
                        btnConnect.isEnabled = true
                        btnConnect.text = "Connect to Parent"
                    }
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────
    //  Firestore pairing-status check
    // ─────────────────────────────────────────────────────────────────
    private fun checkRealConnectionStatus() {
        if (isCheckingConnection) return
        isCheckingConnection = true

        if (FirebaseAuth.getInstance().currentUser == null) {
            isCheckingConnection = false
            navigateToLogin()
            return
        }

        val studentId = prefs.getStudentId() ?: run {
            isCheckingConnection = false
            tvPairingStatus.text = "⚠️ Not connected to any parent"
            tvPairingStatus.setTextColor(getColor(android.R.color.holo_orange_dark))
            return
        }

        FirebaseFirestore.getInstance()
            .collection("studentParentLinks")
            .document(studentId)
            .get()
            .addOnSuccessListener { doc ->
                isCheckingConnection = false
                setPairingStatus(doc != null && doc.exists())
                if (doc == null || !doc.exists())
                    localPrefs.edit().remove("linkedParentCode").apply()
            }
            .addOnFailureListener { e ->
                isCheckingConnection = false
                Log.e("SESSION", "Connection check failed: ${e.message}")
                tvPairingStatus.text = "⚠️ Could not check connection"
                tvPairingStatus.setTextColor(getColor(android.R.color.holo_orange_dark))
            }
    }

    // ─────────────────────────────────────────────────────────────────
    private fun setPairingStatus(connected: Boolean) {
        if (connected) {
            tvPairingStatus.text = "✅ Connected to parent"
            tvPairingStatus.setTextColor(getColor(android.R.color.holo_green_dark))
        } else {
            tvPairingStatus.text = "❌ Not connected to any parent"
            tvPairingStatus.setTextColor(getColor(android.R.color.holo_red_dark))
        }
    }

    // ─────────────────────────────────────────────────────────────────
    private fun confirmLogout() {
        AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Are you sure you want to log out?")
            .setPositiveButton("Logout") { _, _ ->
                metricsListener?.remove()
                prefs.clearSession()
                localPrefs.edit().clear().apply()
                FirebaseAuth.getInstance().signOut()
                navigateToLogin()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun navigateToLogin() {
        startActivity(
            Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )
        finish()
    }
}