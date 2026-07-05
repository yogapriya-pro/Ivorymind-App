package com.example.parentmode

import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.manager.DailyReportManager
import com.example.parentmode.ui.ReportAdapter
import com.example.parentmode.util.SessionPrefs
import kotlinx.coroutines.launch

class DailyReportActivity : AppCompatActivity() {

    private lateinit var prefs: SessionPrefs
    private lateinit var reportManager: DailyReportManager
    private lateinit var recyclerReports: RecyclerView
    private lateinit var tvNoReports: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_daily_report)

        prefs         = SessionPrefs(this)
        reportManager = DailyReportManager(this)

        recyclerReports = findViewById(R.id.recyclerReports)
        tvNoReports     = findViewById(R.id.tvNoReports)

        recyclerReports.layoutManager = LinearLayoutManager(this)

        loadReports()
    }

    private fun loadReports() {
        lifecycleScope.launch {
            try {
                val parentId = prefs.getParentId() ?: return@launch
                val reports  = reportManager.getReportsForParent(parentId)

                if (reports.isEmpty()) {
                    tvNoReports.visibility  = android.view.View.VISIBLE
                    recyclerReports.visibility = android.view.View.GONE
                } else {
                    tvNoReports.visibility     = android.view.View.GONE
                    recyclerReports.visibility = android.view.View.VISIBLE
                    recyclerReports.adapter    = ReportAdapter(reports)
                }
            } catch (e: Exception) {
                Toast.makeText(this@DailyReportActivity, e.message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}