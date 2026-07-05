package com.example.parentmode.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.parentmode.R
import com.example.parentmode.helpers.DateTimeHelper
import com.example.parentmode.models.AppDetails

class TopAppsAdapter(private val apps: List<AppDetails>) :
    RecyclerView.Adapter<TopAppsAdapter.AppViewHolder>() {

    class AppViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.txtAppName)
        val category: TextView = view.findViewById(R.id.txtAppCategory)
        val time: TextView = view.findViewById(R.id.txtAppTime)
        val icon: ImageView? = view.findViewById(R.id.app_icon)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_top_app, parent, false)
        return AppViewHolder(view)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val app = apps[position]

        holder.name.text = app.appName
        holder.category.text = app.category

        // ✅ FIX: Convert Long → String
        holder.time.text =
            DateTimeHelper.getRunningDurationBreakdown(app.usageTime, 24)

        holder.icon?.setImageDrawable(app.icon)
    }

    override fun getItemCount() = apps.size
}