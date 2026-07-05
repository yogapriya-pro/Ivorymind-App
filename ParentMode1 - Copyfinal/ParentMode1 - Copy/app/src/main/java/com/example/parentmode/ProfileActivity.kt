package com.example.parentmode

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.parentmode.accessibility.AppBlockerService
import com.example.parentmode.data.DBHelper
import com.example.parentmode.helpers.DateTimeHelpers
import com.example.parentmode.notification.AlertManager
import com.example.parentmode.todo.TodoActivity
import com.example.parentmode.utils.UsageUtil

class ProfileActivity : AppCompatActivity() {

    // ─── Views ────────────────────────────────────────────────────────────────
    private lateinit var nameText: TextView
    private lateinit var emailText: TextView
    private lateinit var yearAgeText: TextView
    private lateinit var screenTimeText: TextView
    private lateinit var focusScoreText: TextView
    private lateinit var tasksDoneText: TextView

    private lateinit var editProfileBtn: Button
    private lateinit var signOutBtn: Button
    private lateinit var logoutBtn: Button

    private lateinit var notificationsRow: View
    private lateinit var appBlockerRow: View
    private lateinit var privacyRow: View
    private lateinit var studentDashboardBtn: Button

    companion object {
        const val PREFS_USER    = "UserData"
        const val KEY_NAME      = "name"
        const val KEY_EMAIL     = "email"
        const val KEY_AGE       = "age"
        const val KEY_YEAR      = "year"
        const val KEY_GOAL      = "goal"
        const val KEY_LOGGED_IN = "isLoggedIn"
    }

    // ─── Lifecycle ────────────────────────────────────────────────────────────
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        bindViews()
        populateProfile()
        populateStats()
        setupSettingsRows()
        setupButtons()
    }

    override fun onResume() {
        super.onResume()
        populateStats()
    }

    // ─── View Binding ─────────────────────────────────────────────────────────
    private fun bindViews() {
        nameText       = findViewById(R.id.nameText)
        emailText      = findViewById(R.id.emailText)
        yearAgeText    = findViewById(R.id.yearAgeText)
        screenTimeText = findViewById(R.id.screenTimeText)
        focusScoreText = findViewById(R.id.focusScoreText)
        tasksDoneText  = findViewById(R.id.tasksDoneText)

        editProfileBtn      = findViewById(R.id.editProfileBtn)
        signOutBtn          = findViewById(R.id.signOutBtn)
        logoutBtn           = findViewById(R.id.logoutBtn)
        notificationsRow    = findViewById(R.id.notificationsRow)
        appBlockerRow       = findViewById(R.id.appBlockerRow)
        privacyRow          = findViewById(R.id.privacyRow)
        studentDashboardBtn = findViewById(R.id.studentDashboardBtn)
    }

    // ─── Profile Data ─────────────────────────────────────────────────────────
    private fun populateProfile() {
        val prefs = getSharedPreferences(PREFS_USER, MODE_PRIVATE)

        val name  = prefs.getString(KEY_NAME,  "User Name")            ?: "User Name"
        val email = prefs.getString(KEY_EMAIL, "email@student.edu")    ?: "email@student.edu"
        val age   = prefs.getString(KEY_AGE,   "—")                    ?: "—"
        val year  = prefs.getString(KEY_YEAR,  "Student")              ?: "Student"

        nameText.text    = name
        emailText.text   = email
        yearAgeText.text = "$year • $age yrs"
    }

    // ─── Stats ────────────────────────────────────────────────────────────────
    private fun populateStats() {

        // ── 1. Screen Time ── SAME SOURCE AS UseActivity ──────────────────────
        screenTimeText.text = getRealScreenTime()

        // ── 2. Focus score ────────────────────────────────────────────────────
        val riskPrefs  = getSharedPreferences("RiskData", MODE_PRIVATE)
        val riskScore  = riskPrefs.getInt("riskScore", 0)
        val focusScore = (100 - riskScore).coerceIn(0, 100)
        focusScoreText.text = "$focusScore%"

        // ── 3. Tasks done ─────────────────────────────────────────────────────
        val todoPrefs  = getSharedPreferences("TodoData", MODE_PRIVATE)
        val totalTasks = todoPrefs.getInt("totalTasks", 0)
        val doneTasks  = todoPrefs.getInt("doneTasks",  0)
        tasksDoneText.text = if (totalTasks > 0) "$doneTasks/$totalTasks" else "0/0"
    }

    /**
     * Returns today's total screen time formatted as "Xh Ym".
     *
     * ✅ Uses UsageUtil — EXACT same data source as UseActivity.loadScreenTime()
     *    so the number shown here always matches the Usage screen.
     */
    private fun getRealScreenTime(): String {
        if (!hasUsageStatsPermission()) return "—"

        return try {
            val statsMap = UsageUtil(this)
                .Usage()
                .loadGeneralAppEvents(DateTimeHelpers.getMinutesFromBeginningOfDay())

            val totalMs      = statsMap.values.sumOf { it.totalTimeSpent }
            val totalMinutes = (totalMs / 60_000).toInt()
            val h = totalMinutes / 60
            val m = totalMinutes % 60
            "${h}h ${m}m"
        } catch (e: Exception) {
            "0h 0m"
        }
    }

    private fun hasUsageStatsPermission(): Boolean {
        val appOps = getSystemService(APP_OPS_SERVICE) as AppOpsManager
        val mode   = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    // ─── Settings Rows ────────────────────────────────────────────────────────
    private fun setupSettingsRows() {
        configureRow(
            row      = notificationsRow,
            iconRes  = android.R.drawable.ic_dialog_email,
            title    = "Notifications",
            subtitle = "Manage alerts and task reminders",
            onClick  = { startActivity(Intent(this, NotificationActivity::class.java)) }
        )
        configureRow(
            row      = appBlockerRow,
            iconRes  = android.R.drawable.ic_lock_idle_lock,
            title    = "App Blocker Thresholds",
            subtitle = "Set your focus limits",
            onClick  = { startActivity(Intent(this, AppBlockerActivity::class.java)) }
        )
        configureRow(
            row      = privacyRow,
            iconRes  = R.drawable.ic_lock,
            title    = "Privacy & Security",
            subtitle = "Data usage and account access",
            onClick  = { startActivity(Intent(this, PrivacySecurityActivity::class.java)) }
        )
    }

    private fun configureRow(
        row: View,
        iconRes: Int,
        title: String,
        subtitle: String,
        onClick: () -> Unit
    ) {
        row.findViewById<ImageView>(R.id.rowIcon).setImageResource(iconRes)
        row.findViewById<TextView>(R.id.rowTitle).text    = title
        row.findViewById<TextView>(R.id.rowSubtitle).text = subtitle
        row.setOnClickListener { onClick() }
    }

    // ─── Buttons ──────────────────────────────────────────────────────────────
    private fun setupButtons() {

        editProfileBtn.setOnClickListener {
            startActivity(Intent(this, EditProfileActivity::class.java))
        }

        studentDashboardBtn.setOnClickListener {
            startActivity(Intent(this, StudentDashboardActivity::class.java))
        }

        // ── SIGN OUT ──────────────────────────────────────────────────────────
        signOutBtn.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Sign Out")
                .setMessage("This will delete your account data. Continue?")
                .setPositiveButton("Sign Out") { _, _ ->
                    DBHelper(this).deleteAllUsers()
                    getSharedPreferences(PREFS_USER,  MODE_PRIVATE).edit().clear().apply()
                    getSharedPreferences("RiskData",  MODE_PRIVATE).edit().clear().apply()
                    getSharedPreferences("TodoData",  MODE_PRIVATE).edit().clear().apply()
                    Toast.makeText(this, "Account deleted successfully", Toast.LENGTH_SHORT).show()
                    startActivity(
                        Intent(this, LoginActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                    )
                    finish()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        // ── LOG OUT ───────────────────────────────────────────────────────────
        logoutBtn.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Log Out")
                .setMessage("You will be returned to the login screen. Your data will be kept.")
                .setPositiveButton("Log Out") { _, _ ->
                    getSharedPreferences(PREFS_USER, MODE_PRIVATE)
                        .edit()
                        .putBoolean(KEY_LOGGED_IN, false)
                        .apply()
                    startActivity(
                        Intent(this, LoginActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                    )
                    finish()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }
}