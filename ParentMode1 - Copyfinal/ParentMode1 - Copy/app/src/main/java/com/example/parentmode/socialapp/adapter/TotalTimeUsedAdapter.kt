package com.example.parentmode.socialapp.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.R
import com.example.parentmode.helpers.DateTimeHelper
import com.example.parentmode.models.AppDetails

class TotalTimeUsedAdapter(private val mList: List<AppDetails>) :
    RecyclerView.Adapter<TotalTimeUsedAdapter.ViewHolder>() {

    init {
        setHasStableIds(true)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.total_time_used_list, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount(): Int = mList.size

    override fun getItemViewType(position: Int): Int = 1

    override fun getItemId(position: Int): Long = mList[position].id

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val usageStats: AppDetails = mList[position]

        holder.app_name_tv.text = usageStats.appName
        holder.usage_perc_tv.text = String.format("%d%%", usageStats.usagePercentage)
        holder.icon_img.setImageDrawable(usageStats.appIcon)
        holder.progressBar.progress = usageStats.usagePercentage

        // ✅ FIX: Convert Long → String for display
        holder.usage_duration_tv.text =
            DateTimeHelper.getRunningDurationBreakdown(usageStats.totalTimeInForeground, 24)
    }

    class ViewHolder(convertView: View) : RecyclerView.ViewHolder(convertView) {
        val app_name_tv: TextView = convertView.findViewById(R.id.app_name_tv)
        val usage_duration_tv: TextView = convertView.findViewById(R.id.usage_duration_tv)
        val usage_perc_tv: TextView = convertView.findViewById(R.id.usage_perc_tv)
        val icon_img: ImageView = convertView.findViewById(R.id.icon_img)
        val progressBar: ProgressBar = convertView.findViewById(R.id.progressBar)
    }
}