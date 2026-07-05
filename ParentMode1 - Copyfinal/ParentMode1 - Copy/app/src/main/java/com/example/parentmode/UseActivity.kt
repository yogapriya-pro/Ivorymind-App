package com.example.parentmode

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.helpers.DateTimeHelpers
import com.example.parentmode.utils.UsageUtil
import com.example.parentmode.todo.TodoActivity
import androidx.activity.addCallback  // ✅ add this


class UseActivity : AppCompatActivity() {

    private lateinit var totalTimeText: TextView
    private lateinit var recyclerView: RecyclerView

    private val compiledList = ArrayList<AppItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_use)

        totalTimeText = findViewById(R.id.totalTime)
        recyclerView  = findViewById(R.id.appRecycler)
        recyclerView.layoutManager = LinearLayoutManager(this)

        loadScreenTime()
        setupFooter()

        // ✅ ADD THIS HERE
    }
    // ✅ ADD HERE — outside onCreate, inside the class
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        super.onBackPressed()  // ✅ add this line
        val intent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        finish()
    }
    // ─────────────────────────────────────────────
    // LOAD SCREEN TIME
    // ─────────────────────────────────────────────
    private fun loadScreenTime() {
        val statsMap = UsageUtil(this)
            .Usage()
            .loadGeneralAppEvents(DateTimeHelpers.getMinutesFromBeginningOfDay())

        // Total screen time
        val totalMs      = statsMap.values.sumOf { it.totalTimeSpent }
        val totalMinutes = (totalMs / 60000).toInt()
        totalTimeText.text = "${totalMinutes / 60}h ${totalMinutes % 60}m"

        // Sort descending
        val sorted = statsMap.entries
            .sortedByDescending { it.value.totalTimeSpent }

        // Max for progress bar percentage
        val maxMs = sorted.firstOrNull()?.value?.totalTimeSpent ?: 1L

        compiledList.clear()
        var rank = 1

        for ((pkg, usage) in sorted) {
            val mins     = (usage.totalTimeSpent / 60000).toInt()
            val progress = ((usage.totalTimeSpent.toFloat() / maxMs) * 100).toInt()
            compiledList.add(
                AppItem(
                    rank        = rank++,
                    packageName = pkg,
                    time        = mins,
                    launches    = 0,        // ← changed from usage.launchCount
                    progress    = progress
                )
            )
        }

        recyclerView.adapter = AppUsageAdapter(compiledList)
    }

    // ─────────────────────────────────────────────
    // DATA MODEL
    // ─────────────────────────────────────────────
    data class AppItem(
        val rank        : Int,
        val packageName : String,
        val time        : Int,
        val launches    : Int,
        val progress    : Int     // 0–100 relative to top app
    )

    // ─────────────────────────────────────────────
    // ADAPTER
    // ─────────────────────────────────────────────
    inner class AppUsageAdapter(private val items: List<AppItem>) :
        RecyclerView.Adapter<AppUsageAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val icon        : ImageView  = view.findViewById(R.id.ivAppIcon)
            val rank        : TextView   = view.findViewById(R.id.tvAppRank)
            val name        : TextView   = view.findViewById(R.id.tvAppName)
            val category    : TextView   = view.findViewById(R.id.tvAppCategory)
            val progressBar : ProgressBar = view.findViewById(R.id.progressAppUsage)
            val time        : TextView   = view.findViewById(R.id.tvAppTime)
            val launches    : TextView   = view.findViewById(R.id.tvAppLaunches)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val view = layoutInflater.inflate(R.layout.item_app_usage, parent, false)
            return VH(view)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]

            // Rank
            holder.rank.text = item.rank.toString()

            // Name
            holder.name.text = getAppName(item.packageName)

            // Category
            holder.category.text = getAppCategory(item.packageName)

            // Progress bar
            holder.progressBar.progress = item.progress

            // Time
            val h = item.time / 60
            val m = item.time % 60
            holder.time.text = "${h}h ${m}m"

            // Launches
            holder.launches.text = "${item.launches} opens"

            // Icon
            try {
                holder.icon.setImageDrawable(
                    packageManager.getApplicationIcon(item.packageName)
                )
            } catch (e: Exception) {
                holder.icon.setImageResource(android.R.drawable.sym_def_app_icon)
            }
        }

        override fun getItemCount() = items.size
    }

    // ─────────────────────────────────────────────
    // APP NAME HELPER
    // ─────────────────────────────────────────────
    private fun getAppName(pkg: String): String {
        return try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (e: Exception) {
            pkg
        }
    }

    // ─────────────────────────────────────────────
    // APP CATEGORY HELPER
    // ─────────────────────────────────────────────
    private fun getAppCategory(pkg: String): String {
        val lower = pkg.lowercase()
        return when {
            lower.contains("instagram") ||
                    lower.contains("facebook") ||
                    lower.contains("twitter")  ||
                    lower.contains("snapchat") ||
                    lower.contains("tiktok")   ||
                    lower.contains("whatsapp") -> "SOCIAL MEDIA"

            lower.contains("youtube")  ||
                    lower.contains("netflix")  ||
                    lower.contains("spotify")  ||
                    lower.contains("prime")    ||
                    lower.contains("hotstar")  -> "ENTERTAINMENT"

            lower.contains("chrome")   ||
                    lower.contains("browser")  ||
                    lower.contains("firefox")  -> "BROWSER"

            lower.contains("gmail")    ||
                    lower.contains("outlook")  ||
                    lower.contains("mail")     -> "EMAIL"

            lower.contains("maps")     ||
                    lower.contains("uber")     ||
                    lower.contains("ola")      -> "NAVIGATION"

            lower.contains("game")     ||
                    lower.contains("play")     -> "GAMING"

            lower.contains("camera")   ||
                    lower.contains("gallery")  ||
                    lower.contains("photos")   -> "PHOTOS"

            else -> "APP"
        }
    }

    // ─────────────────────────────────────────────
    // FOOTER NAVIGATION
    // ─────────────────────────────────────────────
    private fun setupFooter() {
        findViewById<View>(R.id.nav_home).setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java))
        }
        findViewById<View>(R.id.nav_todo).setOnClickListener {
            startActivity(Intent(this, TodoActivity::class.java))
        }
        findViewById<View>(R.id.nav_usage).setOnClickListener {
            // already on this screen
        }
        findViewById<View>(R.id.nav_productive).setOnClickListener {
            startActivity(Intent(this, ProductiveActivity::class.java))
        }
        findViewById<View>(R.id.nav_insights).setOnClickListener {
            startActivity(Intent(this, InsightsActivity::class.java))
        }
        findViewById<View>(R.id.nav_rewards).setOnClickListener {
            startActivity(Intent(this, RewardsActivity::class.java))
        }
        findViewById<View>(R.id.nav_profile).setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }
    }
}