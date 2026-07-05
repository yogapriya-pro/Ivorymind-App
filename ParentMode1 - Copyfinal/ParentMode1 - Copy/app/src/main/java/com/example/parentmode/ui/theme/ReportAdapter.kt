package com.example.parentmode.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.data.DailyReportEntity
import com.example.parentmode.util.formatMillis
import org.json.JSONArray

class ReportAdapter(
    private val items: List<DailyReportEntity>
) : RecyclerView.Adapter<ReportAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvDate: TextView        = view.findViewById(android.R.id.text1)
        val tvSummary: TextView     = view.findViewById(android.R.id.text2)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(android.R.layout.simple_list_item_2, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val report = items[position]

        holder.tvDate.text = "Report — ${report.date}"

        val totalTime = formatMillis(report.totalScreenTimeMillis)

        val exceededCount = try {
            JSONArray(report.exceededLimits).length()
        } catch (e: Exception) { 0 }

        val topApp = try {
            val arr = JSONArray(report.topApps)
            if (arr.length() > 0) arr.getJSONObject(0).getString("appName") else "N/A"
        } catch (e: Exception) { "N/A" }

        holder.tvSummary.text =
            "Total: $totalTime | Top app: $topApp | Over limit: $exceededCount apps"
    }

    override fun getItemCount(): Int = items.size
}