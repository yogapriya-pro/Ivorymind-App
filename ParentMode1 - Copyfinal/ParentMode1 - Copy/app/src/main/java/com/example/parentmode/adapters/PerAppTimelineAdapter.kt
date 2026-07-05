package com.example.parentmode.adapters


import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.R
import com.example.parentmode.access.HorizontalUsageView
import com.example.parentmode.models.AppTimeline
class PerAppTimelineAdapter(
    private val list: List<AppTimeline>,
    private val onClick: (AppTimeline) -> Unit
) : RecyclerView.Adapter<PerAppTimelineAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val appName: TextView = view.findViewById(R.id.appName)
        val timeline: HorizontalUsageView = view.findViewById(R.id.timelineView)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_app_timeline, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = list[position]

        holder.appName.text = item.appName
        holder.timeline.setRanges(item.sessions)

        // 🔥 CLICK EVENT
        holder.itemView.setOnClickListener {
            onClick(item)
        }
    }

    override fun getItemCount() = list.size
}