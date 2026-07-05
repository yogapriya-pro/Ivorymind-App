package com.example.parentmode.report

import com.example.parentmode.R
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class AppUsageAdapter(
    private val items: List<AppUsageItem>,
    private val onItemClick: (AppUsageItem) -> Unit
) : RecyclerView.Adapter<AppUsageAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivAppIcon: ImageView = view.findViewById(R.id.ivAppIcon)
        val tvAppName: TextView = view.findViewById(R.id.tvAppName)
        val tvUsageTime: TextView = view.findViewById(R.id.tvUsageTime)
        val ivTimerIcon: ImageView = view.findViewById(R.id.ivTimerIcon)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_app_usage_report, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]

        holder.tvAppName.text = item.appName
        holder.tvUsageTime.text = item.usageTimeFormatted

        holder.ivAppIcon.setImageDrawable(
            item.icon ?: holder.itemView.context.getDrawable(android.R.drawable.sym_def_app_icon)
        )

        holder.itemView.setOnClickListener {
            onItemClick(item)
        }
    }

    override fun getItemCount() = items.size
}