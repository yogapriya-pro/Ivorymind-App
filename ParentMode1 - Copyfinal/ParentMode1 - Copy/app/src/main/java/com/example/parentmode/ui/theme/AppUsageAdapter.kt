package com.example.parentmode.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.data.AppUsageEntity
import com.example.parentmode.util.formatMillis

class AppUsageAdapter(
    private val items: List<AppUsageEntity>
) : RecyclerView.Adapter<AppUsageAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvAppName: TextView  = view.findViewById(android.R.id.text1)
        val tvUsageTime: TextView = view.findViewById(android.R.id.text2)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(android.R.layout.simple_list_item_2, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.tvAppName.text   = item.appName
        holder.tvUsageTime.text = formatMillis(item.usageTimeMillis)
    }

    override fun getItemCount(): Int = items.size
}