package com.example.parentmode

import android.content.Context
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.appblocker.BlockedAppAdapter
import com.example.parentmode.appblocker.BlockedAppModel
import com.example.parentmode.socialapp.SocialAppScanner
import java.util.Calendar

class AppBlockerActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var tvBlockedCount: TextView

    private val BLOCK_TIME_MS = 10 * 60 * 1000L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_app_blocker)

        recyclerView = findViewById(R.id.recyclerBlockedApps)
        tvBlockedCount = findViewById(R.id.tvBlockedCount)

        recyclerView.layoutManager = LinearLayoutManager(this)

        loadBlockedApps()
    }

    override fun onResume() {
        super.onResume()
        loadBlockedApps()
    }

    private fun loadBlockedApps() {

        val pm = packageManager
        val socialApps = SocialAppScanner(this).getSocialApps().toSet()

        val prefs = getSharedPreferences("social_block", Context.MODE_PRIVATE)

        val list = mutableListOf<BlockedAppModel>()

        for ((pkg, value) in prefs.all) {

            val packageName = pkg
            val startTime = value as Long

            if (packageName !in socialApps) continue

            val elapsed = System.currentTimeMillis() - startTime

            if (elapsed < BLOCK_TIME_MS) {

                val appName = try {
                    val ai = pm.getApplicationInfo(packageName, 0)
                    pm.getApplicationLabel(ai).toString()
                } catch (e: Exception) {
                    packageName
                }

                val icon = try {
                    pm.getApplicationIcon(packageName)
                } catch (e: Exception) {
                    resources.getDrawable(android.R.drawable.sym_def_app_icon, null)
                }

                val usedMinutes = getTodayUsage(packageName)

                val remaining = ((BLOCK_TIME_MS - elapsed) / 60000).toInt()

                list.add(
                    BlockedAppModel(
                        appName = appName,
                        packageName = packageName,
                        icon = icon,
                        usedMinutes = usedMinutes,
                        remainingBlockedMinutes = remaining
                    )
                )
            }
        }

        tvBlockedCount.text = "${list.size} Apps Blocked"

        recyclerView.adapter = BlockedAppAdapter(list)
    }

    private fun getTodayUsage(pkg: String): Int {

        val usageStatsManager =
            getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager

        val calendar = Calendar.getInstance()
        val end = calendar.timeInMillis

        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)

        val start = calendar.timeInMillis

        val stats = usageStatsManager.queryUsageStats(
            android.app.usage.UsageStatsManager.INTERVAL_DAILY,
            start,
            end
        )

        val usage = stats.find { it.packageName == pkg }?.totalTimeInForeground ?: 0L

        return (usage / 60000).toInt()
    }
}