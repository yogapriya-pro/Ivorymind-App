package com.example.parentmode

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RewardsActivity : AppCompatActivity() {

    private lateinit var tvPoints: TextView
    private lateinit var tvCoins: TextView
    private lateinit var tvStreak: TextView
    private lateinit var tvAchievements: TextView
    private lateinit var tvAIReward: TextView
    private lateinit var tvRiskLevel: TextView
    private lateinit var btnEarn: Button

    private var points = 0
    private var coins = 0
    private var streak = 0
    private var lastDate = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reward)

        // Bind views
        tvPoints = findViewById(R.id.tvPoints)
        tvCoins = findViewById(R.id.tvCoins)
        tvStreak = findViewById(R.id.tvStreak)
        tvAchievements = findViewById(R.id.tvAchievements)
        tvAIReward = findViewById(R.id.tvAIReward)
        tvRiskLevel = findViewById(R.id.tvRiskLevel)
        btnEarn = findViewById(R.id.btnEarn)

        // Get data from previous activity
        val screenTime = intent.getLongExtra("screenTime", 0L)
        val nightUsage = intent.getLongExtra("nightUsage", 0L)
        val gamesUsage = intent.getLongExtra("gamesUsage", 0L)

        val metrics = UsageMetricsSimple(screenTime, nightUsage, gamesUsage)

        // Logic execution
        updateStreak(metrics)
        val achievements = checkAchievements(metrics)
        rewardUser(metrics, achievements)
        aiReward(metrics)

        // initial UI update
        updateUI()

        // manual earn button
        btnEarn.setOnClickListener {
            points += 10
            updateUI()
        }
    }

    // ---------------- UI UPDATE ----------------
    private fun updateUI() {
        tvPoints.text = "⭐ Points: $points"
        tvCoins.text = "💰 Coins: $coins"
        tvStreak.text = "🔥 Streak: $streak days"
    }

    // ---------------- STREAK SYSTEM ----------------
    private fun updateStreak(m: UsageMetricsSimple) {
        val today = getToday()
        val screenH = m.screenTime / 3600000f

        if (today != lastDate) {
            streak = if (screenH <= 4f) streak + 1 else 0
            lastDate = today
        }
    }

    private fun getToday(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return sdf.format(Date())
    }

    // ---------------- ACHIEVEMENTS ----------------
    private fun checkAchievements(m: UsageMetricsSimple): List<String> {
        val list = mutableListOf<String>()

        val screenH = m.screenTime / 3600000f
        val nightH = m.nightUsage / 3600000f
        val gameH = m.gamesUsage / 3600000f

        if (nightH == 0f) list.add("🌙 No night usage")
        if (screenH < 3f) list.add("📉 Low screen time")
        if (gameH == 0f) list.add("🎮 No gaming today")

        tvAchievements.text = if (list.isEmpty()) {
            "No achievements yet"
        } else {
            list.joinToString("\n")
        }

        return list
    }

    // ---------------- COINS REWARD ----------------
    private fun rewardUser(m: UsageMetricsSimple, achievements: List<String>) {
        val screenH = m.screenTime / 3600000f

        if (screenH < 4f) {
            coins += 10
        }

        coins += achievements.size * 20
    }

    // ---------------- AI REWARD ----------------
    private fun aiReward(m: UsageMetricsSimple) {
        val screenH = m.screenTime / 3600000f
        val nightH = m.nightUsage / 3600000f

        val label = when {
            screenH < 3 && nightH == 0f -> "LOW RISK"
            screenH < 6 -> "MEDIUM RISK"
            else -> "HIGH RISK"
        }

        val bonus = when (label) {
            "LOW RISK" -> 50
            "MEDIUM RISK" -> 20
            else -> 0
        }

        coins += bonus

        tvAIReward.text = "🤖 AI Reward: +$bonus coins"
        tvRiskLevel.text = "AI Analysis: $label"
    }
}

// ---------------- DATA MODEL ----------------
data class UsageMetricsSimple(
    val screenTime: Long,
    val nightUsage: Long,
    val gamesUsage: Long
)