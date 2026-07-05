package com.example.parentmode.appblocker

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.R

class BlockedAppAdapter(
    private val list: List<BlockedAppModel>
) : RecyclerView.Adapter<BlockedAppAdapter.VH>() {

    class VH(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val icon = view.findViewById<android.widget.ImageView>(R.id.imgAppIcon)
        val name = view.findViewById<android.widget.TextView>(R.id.tvAppName)
        val usage = view.findViewById<android.widget.TextView>(R.id.tvUsage)
        val blocked = view.findViewById<android.widget.TextView>(R.id.tvBlockedTime)
    }

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): VH {
        val view = android.view.LayoutInflater.from(parent.context)
            .inflate(R.layout.item_blocked_app, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {

        val item = list[position]

        holder.icon.setImageDrawable(item.icon)
        holder.name.text = item.appName
        holder.usage.text = "Used: ${item.usedMinutes} min"
        holder.blocked.text = "⛔ ${item.remainingBlockedMinutes} min left"
    }

    override fun getItemCount() = list.size
}