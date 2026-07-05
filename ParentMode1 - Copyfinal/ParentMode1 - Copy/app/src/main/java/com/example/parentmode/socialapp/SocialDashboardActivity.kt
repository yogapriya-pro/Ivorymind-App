package com.example.parentmode.socialapp

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.R
import com.example.parentmode.socialapp.adapter.SocialAppAdapter

class SocialDashboardActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView

    private val LIMIT_MINUTES = 60

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_social_dashboard)

        recyclerView = findViewById(R.id.recycler_social_full)

        loadAllSocialApps()
    }

    override fun onResume() {
        super.onResume()
        loadAllSocialApps()
    }

    private fun loadAllSocialApps() {

        val scanner = SocialAppScanner(this)
        val usageProvider = UsageStatsProvider(this)
        val engine = SocialUsageEngine(this)

        // ✅ Step 1: get apps + usage
        val socialApps = scanner.getSocialApps()
        val usageMap = usageProvider.getTodayUsageMinutes()

        val list = engine.buildSocialUsageList(socialApps, usageMap)

        // ✅ Step 2: BLOCK LOGIC (FIXED)
        for (pkg in socialApps) {

            val usageMinutes = usageMap[pkg] ?: 0

            // 🔥 if usage exceeds limit → block for 10 min
            if (usageMinutes >= LIMIT_MINUTES) {
                SocialBlockManager.block(this, pkg)
            }
        }

        // ✅ Step 3: show list in UI
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = SocialAppAdapter(list)
    }
}